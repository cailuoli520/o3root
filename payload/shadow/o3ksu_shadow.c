// SPDX-License-Identifier: GPL-2.0
/*
 * o3ksu_shadow - O1/XRING KernelSU "shadow syscall table" shim
 *
 * On XRING O1 the real sys_call_table page cannot be written by the
 * KernelSU LKM's fixmap text-poke path.  The stock LKM therefore fails to
 * install its dispatcher and, if it registers its sys_enter tracepoint,
 * hooked syscalls (setresuid/execve/execveat/newfstatat/faccessat) return
 * -ENOSYS for every process.
 *
 * This module keeps a copy of the real syscall table in its own .bss, puts
 * the KSU dispatcher into the copied free slot, and installs a kprobe on
 * invoke_syscall() to redirect dispatch through the shadow table.  The
 * real table is never written.
 *
 * The loader also binary-patches the stock KernelSU LKM before insmod so
 * that its own tracepoint registration call is a NOP: the LKM still
 * initialises (dispatcher slot, hook table, manager fd code), but it
 * cannot open the -ENOSYS window.  Once the shadow table is live this
 * module registers the very same KSU handler with the same priority
 * (INT_MIN), reproducing the stock registration order safely.
 *
 * The userspace loader patches `o3_cfg` in .data before finit_module();
 * see docs/O1_KERNELSU_SHADOW.md and payload/shadow/README.md.
 */

#include <linux/module.h>
#include <linux/kernel.h>
#include <linux/kprobes.h>
#include <linux/sched.h>
#include <linux/task_work.h>
#include <linux/types.h>
#include <linux/errno.h>
#include <asm/ptrace.h>

#define O3_SHADOW_MAGIC    0x4f335348u /* "O3SH" */
#define O3_SHADOW_VERSION  3u

/* O1 sys_call_table: 469 entries (3752 bytes / 8). */
#define O3_SHADOW_NR       469

#define O3_KSU_INSTALL_FD_MAGIC 0x6fbb3035u
#define O3_FLAG_INSTALL_FD      0x1u

/* Filled by the loader before finit_module(). Keep in sync with README. */
struct o3_shadow_cfg {
	u32 magic;
	u32 version;
	u32 target_uid;
	u32 dispatcher_slot;	/* unused; slot is read from dispatcher_nr */
	u32 flags;		/* bit0: also install the KSU fd from setresuid */
	u32 reserved;
	u64 sys_call_table;
	u64 dispatcher;
	u64 dispatcher_nr;	/* address of KSU's u32 ksu_dispatcher_nr */
	u64 install_fd;		/* KSU ksu_install_fd address */
	u64 ksu_patch_text;	/* optional, for shadow redirection */
	u64 invoke_syscall;
	u64 setresuid;
	u64 setprocattr;
	u64 tracepoint_sys_enter;
	u64 tp_register;	/* kernel tracepoint_probe_register_prio */
	u64 tp_unregister;	/* kernel tracepoint_probe_unregister */
	u64 ksu_sys_enter_handler;	/* KSU static sys_enter callback */
} __aligned(8);

struct o3_shadow_cfg o3_cfg __section(".data") = {
	.magic = O3_SHADOW_MAGIC,
	.version = O3_SHADOW_VERSION,
};

static unsigned long o3_shadow[O3_SHADOW_NR] __aligned(64);
static bool o3_ready;
static bool o3_tp_registered;

static struct kprobe o3_kp_invoke;
static struct kprobe o3_kp_patch;
static struct kprobe o3_kp_setresuid;
static bool o3_kp_invoke_ok;
static bool o3_kp_patch_ok;
static bool o3_kp_setresuid_ok;

static struct callback_head o3_install_cb;
static atomic_t o3_install_queued = ATOMIC_INIT(0);

struct tracepoint;

/* Must match the kernel prototype exactly: kCFI hashes the argument types,
 * and `void *` vs `struct tracepoint *` is a different type id. */
typedef int (*o3_tp_reg_fn)(struct tracepoint *tp, void *probe, void *data, int prio);
typedef int (*o3_tp_unreg_fn)(struct tracepoint *tp, void *probe, void *data);

/* ---------- helpers ---------- */

static u32 o3_read_u32(u64 addr)
{
	if (!addr)
		return 0;
	return READ_ONCE(*(volatile u32 *)(uintptr_t)addr);
}

static int o3_call_install_fd(void)
{
	u32 magic;
	int (*install_fd)(void);

	if (!o3_cfg.install_fd)
		return -EINVAL;
	magic = o3_read_u32(o3_cfg.install_fd - 4);
	if (magic != O3_KSU_INSTALL_FD_MAGIC) {
		pr_err("O3SHADOW: KSU magic mismatch %#x, skip install_fd\n",
		       magic);
		return -EINVAL;
	}
	install_fd = (int (*)(void))(uintptr_t)o3_cfg.install_fd;
	pr_info("O3SHADOW: install fd -> %d\n", install_fd());
	return 0;
}

static void o3_install_tw_func(struct callback_head *cb)
{
	atomic_set(&o3_install_queued, 0);
	o3_call_install_fd();
}

/* ---------- kprobes ---------- */

/* invoke_syscall(regs, scno, table): redirect table argument to shadow. */
static int o3_invoke_pre(struct kprobe *p, struct pt_regs *regs)
{
	if (!READ_ONCE(o3_ready))
		return 0;
	if (regs->regs[2] != (unsigned long)o3_cfg.sys_call_table)
		return 0;
	regs->regs[2] = (unsigned long)o3_shadow;
	return 0;
}

/*
 * ksu_patch_text(addr, src, len, flags): mirror KSU's sys_call_table writes
 * into the shadow copy.  The real read-only page is untouched.
 */
static int o3_patch_pre(struct kprobe *p, struct pt_regs *regs)
{
	unsigned long addr = regs->regs[0];
	unsigned long src = regs->regs[1];
	unsigned long len = regs->regs[2];
	unsigned long tbl = (unsigned long)o3_cfg.sys_call_table;
	unsigned long idx;

	if (len != sizeof(unsigned long) || !addr || !src || !tbl)
		return 0;
	if (addr < tbl || addr >= tbl + O3_SHADOW_NR * sizeof(unsigned long))
		return 0;
	if (addr & (sizeof(unsigned long) - 1))
		return 0;
	idx = (addr - tbl) / sizeof(unsigned long);
	WRITE_ONCE(o3_shadow[idx], READ_ONCE(*(unsigned long *)(uintptr_t)src));
	pr_info("O3SHADOW: patch %#lx -> shadow[%lu]=%#lx\n", addr, idx,
		o3_shadow[idx]);
	return 0;
}

/* Optional legacy path: manager uid setresuid -> queue install fd. */
static int o3_setresuid_pre(struct kprobe *p, struct pt_regs *regs)
{
	u32 uid = (u32)regs->regs[0];

	if (!o3_cfg.target_uid || uid != o3_cfg.target_uid)
		return 0;
	if (atomic_xchg(&o3_install_queued, 1))
		return 0;
	init_task_work(&o3_install_cb, o3_install_tw_func);
	if (task_work_add(current, &o3_install_cb, TWA_RESUME)) {
		atomic_set(&o3_install_queued, 0);
		pr_err("O3SHADOW: task_work_add failed for uid %u\n", uid);
	}
	return 0;
}

/* ---------- init/exit ---------- */

static int __init o3_shadow_init(void)
{
	unsigned int i;
	u32 slot;
	int ret;

	if (o3_cfg.magic != O3_SHADOW_MAGIC ||
	    o3_cfg.version != O3_SHADOW_VERSION) {
		pr_err("O3SHADOW: bad cfg magic/version\n");
		return -EINVAL;
	}
	if (!o3_cfg.sys_call_table || !o3_cfg.dispatcher ||
	    !o3_cfg.dispatcher_nr || !o3_cfg.invoke_syscall ||
	    !o3_cfg.ksu_sys_enter_handler || !o3_cfg.tp_register ||
	    !o3_cfg.tracepoint_sys_enter)
		return -EINVAL;

	slot = o3_read_u32(o3_cfg.dispatcher_nr);
	pr_info("O3SHADOW: init table=%#llx disp=%#llx slot=%u uid=%u handler=%#llx\n",
		o3_cfg.sys_call_table, o3_cfg.dispatcher, slot,
		o3_cfg.target_uid, o3_cfg.ksu_sys_enter_handler);
	pr_info("O3SHADOW: S1 cfg ok, slot check next\n");
	if (!slot || slot >= O3_SHADOW_NR)
		return -EINVAL;

	/* 1. copy the real table; put the dispatcher into the free slot. */
	for (i = 0; i < O3_SHADOW_NR; i++)
		o3_shadow[i] = READ_ONCE(
			((const unsigned long *)(uintptr_t)o3_cfg.sys_call_table)[i]);
	o3_shadow[slot] = o3_cfg.dispatcher;
	WRITE_ONCE(o3_ready, true);
	pr_info("O3SHADOW: S2 table copied (slot=%u)\n", slot);

	/* 2. redirect invoke_syscall() to the shadow table. */
	o3_kp_invoke.pre_handler = o3_invoke_pre;
	o3_kp_invoke.addr = (kprobe_opcode_t *)(uintptr_t)o3_cfg.invoke_syscall;
	ret = register_kprobe(&o3_kp_invoke);
	if (ret) {
		pr_err("O3SHADOW: register invoke_syscall failed: %d\n", ret);
		goto err;
	}
	o3_kp_invoke_ok = true;
	pr_info("O3SHADOW: S3 invoke kprobe ok\n");

	/* 3. mirror any later KSU table writes into the shadow (optional). */
	if (o3_cfg.ksu_patch_text) {
		o3_kp_patch.pre_handler = o3_patch_pre;
		o3_kp_patch.addr =
			(kprobe_opcode_t *)(uintptr_t)o3_cfg.ksu_patch_text;
		if (!register_kprobe(&o3_kp_patch))
			o3_kp_patch_ok = true;
		else
			pr_warn("O3SHADOW: ksu_patch_text kprobe failed\n");
		pr_info("O3SHADOW: S4 patch kprobe %d\n", o3_kp_patch_ok);
	}

	/* 4. optional legacy manager fd path (native KSU path is preferred). */
	if ((o3_cfg.flags & O3_FLAG_INSTALL_FD) && o3_cfg.setresuid) {
		o3_kp_setresuid.pre_handler = o3_setresuid_pre;
		o3_kp_setresuid.addr =
			(kprobe_opcode_t *)(uintptr_t)o3_cfg.setresuid;
		if (!register_kprobe(&o3_kp_setresuid))
			o3_kp_setresuid_ok = true;
		else
			pr_warn("O3SHADOW: setresuid kprobe failed\n");
	}

	/*
	 * 5. The shadow table is live: register KSU's own sys_enter handler.
	 *    The loader patched the LKM so this registration is the only one
	 *    and happens after the dispatcher slot exists - no -ENOSYS window.
	 */
	{
		o3_tp_reg_fn reg = (o3_tp_reg_fn)(uintptr_t)o3_cfg.tp_register;

		pr_info("O3SHADOW: S5 tp register begin tp=%#llx fn=%#llx\n",
			(u64)o3_cfg.tracepoint_sys_enter, (u64)o3_cfg.ksu_sys_enter_handler);
		ret = reg((struct tracepoint *)(uintptr_t)o3_cfg.tracepoint_sys_enter,
			  (void *)(uintptr_t)o3_cfg.ksu_sys_enter_handler,
			  NULL, INT_MIN);
		pr_info("O3SHADOW: S5 tp register ret=%d\n", ret);
		if (ret) {
			pr_err("O3SHADOW: register sys_enter failed: %d\n", ret);
			goto err;
		}
		o3_tp_registered = true;
		pr_info("O3SHADOW: sys_enter hook registered (slot=%u)\n", slot);
	}

	pr_info("O3SHADOW: ready slot=%u probes=%d\n", slot,
		(int)o3_kp_invoke_ok + (int)o3_kp_patch_ok +
		(int)o3_kp_setresuid_ok);
	return 0;

err:
	WRITE_ONCE(o3_ready, false);
	if (o3_kp_setresuid_ok)
		unregister_kprobe(&o3_kp_setresuid);
	if (o3_kp_patch_ok)
		unregister_kprobe(&o3_kp_patch);
	if (o3_kp_invoke_ok)
		unregister_kprobe(&o3_kp_invoke);
	o3_kp_invoke_ok = false;
	o3_kp_patch_ok = false;
	o3_kp_setresuid_ok = false;
	return ret;
}

static void __exit o3_shadow_exit(void)
{
	WRITE_ONCE(o3_ready, false);

	if (o3_tp_registered && o3_cfg.tp_unregister) {
		o3_tp_unreg_fn unreg =
			(o3_tp_unreg_fn)(uintptr_t)o3_cfg.tp_unregister;

		unreg((struct tracepoint *)(uintptr_t)o3_cfg.tracepoint_sys_enter,
		      (void *)(uintptr_t)o3_cfg.ksu_sys_enter_handler, NULL);
		o3_tp_registered = false;
	}
	if (o3_kp_setresuid_ok)
		unregister_kprobe(&o3_kp_setresuid);
	if (o3_kp_patch_ok)
		unregister_kprobe(&o3_kp_patch);
	if (o3_kp_invoke_ok)
		unregister_kprobe(&o3_kp_invoke);
	pr_info("O3SHADOW: exit\n");
}

module_init(o3_shadow_init);
module_exit(o3_shadow_exit);

MODULE_LICENSE("GPL v2");
MODULE_DESCRIPTION("o3root O1 shadow syscall table shim for KernelSU");
MODULE_VERSION("0.3.1");
