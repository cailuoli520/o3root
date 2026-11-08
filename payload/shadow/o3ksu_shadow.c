// SPDX-License-Identifier: GPL-2.0
/*
 * o3ksu_shadow - O1/XRING KernelSU "shadow syscall table" shim (skeleton)
 *
 * On XRING O1 the real sys_call_table page cannot be written by the
 * KernelSU LKM's fixmap text-poke path, so the stock LKM registers its
 * sys_enter tracepoint but its dispatcher slot never lands and hooked
 * processes get -ENOSYS.
 *
 * This module keeps a read-only copy of the real table in its own .bss,
 * puts the KSU dispatcher into the copied free slot, and installs a
 * kprobe on invoke_syscall() to redirect dispatch through the shadow
 * table.  The real table is never written.
 *
 * The userspace loader patches `o3_cfg` in .data before finit_module()
 * (addresses from /proc/kallsyms, target manager uid, dispatcher slot).
 * See docs/O1_KERNELSU_SHADOW.md and payload/shadow/README.md.
 *
 * Skeleton status: invoke_syscall swap, tracepoint defuse/restore and the
 * manager setresuid -> ksu_install_fd path are implemented.  The
 * ksu_patch_text redirection and the SELinux hide layer are TODO.
 */

#include <linux/module.h>
#include <linux/kernel.h>
#include <linux/kprobes.h>
#include <linux/sched.h>
#include <linux/task_work.h>
#include <linux/tracepoint.h>
#include <linux/types.h>
#include <linux/errno.h>
#include <asm/ptrace.h>

#define O3_SHADOW_MAGIC    0x4f335348u /* "O3SH" */
#define O3_SHADOW_VERSION  1u

/* O1 sys_call_table: 469 entries (3752 bytes / 8). */
#define O3_SHADOW_NR       469

#define O3_KSU_INSTALL_FD_OFF       0x11500ul
#define O3_KSU_INSTALL_FD_MAGIC     0x6fbb3035u
#define O3_KSU_INSTALL_FD_MAGIC_OFF (O3_KSU_INSTALL_FD_OFF - 4)

/* Filled by the loader before finit_module(). */
struct o3_shadow_cfg {
	u32 magic;
	u32 version;
	u32 target_uid;
	u32 dispatcher_slot;
	u32 flags;
	u32 reserved;
	u64 sys_call_table;
	u64 dispatcher;
	u64 ksu_base;
	u64 ksu_patch_text;
	u64 invoke_syscall;
	u64 setresuid;
	u64 setprocattr;
	u64 tracepoint_sys_enter;
} __aligned(8);

struct o3_shadow_cfg o3_cfg __section(".data") = {
	.magic = O3_SHADOW_MAGIC,
	.version = O3_SHADOW_VERSION,
};

static unsigned long o3_shadow[O3_SHADOW_NR] __aligned(64);
static bool o3_ready;
static void *o3_saved_tp_funcs;
static void __rcu **o3_tp_funcs_slot;

static struct kprobe o3_kp_invoke;
static struct kprobe o3_kp_patch;
static struct kprobe o3_kp_setresuid;
static bool o3_kp_invoke_ok;
static bool o3_kp_patch_ok;
static bool o3_kp_setresuid_ok;

static struct callback_head o3_install_cb;
static atomic_t o3_install_queued = ATOMIC_INIT(0);

/* ---------- tracepoint defuse/restore ---------- */

static void o3_tp_write(void *funcs)
{
	if (o3_tp_funcs_slot)
		WRITE_ONCE(*o3_tp_funcs_slot, funcs);
}

static void o3_tp_restore(void)
{
	if (o3_saved_tp_funcs) {
		o3_tp_write(o3_saved_tp_funcs);
		pr_info("O3SHADOW: tracepoint funcs restored\n");
	}
}

/* ---------- KSU install fd ---------- */

static int o3_call_install_fd(void)
{
	u32 magic;
	int (*install_fd)(void);

	if (!o3_cfg.ksu_base)
		return -EINVAL;
	magic = READ_ONCE(*(volatile u32 *)(o3_cfg.ksu_base +
					    O3_KSU_INSTALL_FD_MAGIC_OFF));
	if (magic != O3_KSU_INSTALL_FD_MAGIC) {
		pr_err("O3SHADOW: KSU magic mismatch %#x, skip install_fd\n",
		       magic);
		return -EINVAL;
	}
	install_fd = (int (*)(void))(o3_cfg.ksu_base + O3_KSU_INSTALL_FD_OFF);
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
 * ksu_patch_text(addr, src, len, flags).  TODO: for len == 8 writes that
 * target sys_call_table[nr], redirect them into the shadow table instead
 * of letting KSU patch the read-only real page.  Log-only for now.
 */
static int o3_patch_pre(struct kprobe *p, struct pt_regs *regs)
{
	unsigned long addr = regs->regs[0];
	unsigned long src = regs->regs[1];
	unsigned long len = regs->regs[2];

	if (len == sizeof(unsigned long) && addr && src)
		pr_info("O3SHADOW: ksu_patch_text %#lx len=%lu deferred\n",
			addr, len);
	return 0;
}

/* Manager uid setresuid -> queue install fd in that task context. */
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
	int ret;

	if (o3_cfg.magic != O3_SHADOW_MAGIC ||
	    o3_cfg.version != O3_SHADOW_VERSION) {
		pr_err("O3SHADOW: bad cfg magic/version\n");
		return -EINVAL;
	}
	pr_info("O3SHADOW: init table=%#llx disp=%#llx slot=%u uid=%u\n",
		o3_cfg.sys_call_table, o3_cfg.dispatcher,
		o3_cfg.dispatcher_slot, o3_cfg.target_uid);

	if (!o3_cfg.sys_call_table || !o3_cfg.dispatcher ||
	    o3_cfg.dispatcher_slot >= O3_SHADOW_NR)
		return -EINVAL;

	/* 1. defuse KSU's sys_enter tracepoint while building the shadow. */
	if (o3_cfg.tracepoint_sys_enter) {
		o3_tp_funcs_slot = (void __rcu **)(o3_cfg.tracepoint_sys_enter +
				offsetof(struct tracepoint, funcs));
		o3_saved_tp_funcs = READ_ONCE(*o3_tp_funcs_slot);
		pr_info("O3SHADOW: tracepoint funcs %#lx (defuse)\n",
			(unsigned long)o3_saved_tp_funcs);
		o3_tp_write(NULL);
	}

	/* 2. copy real table; put dispatcher into the free slot. */
	for (i = 0; i < O3_SHADOW_NR; i++)
		o3_shadow[i] = READ_ONCE(
			((const unsigned long *)o3_cfg.sys_call_table)[i]);
	o3_shadow[o3_cfg.dispatcher_slot] = o3_cfg.dispatcher;
	WRITE_ONCE(o3_ready, true);

	/* 3. redirect invoke_syscall() to the shadow table. */
	o3_kp_invoke.pre_handler = o3_invoke_pre;
	o3_kp_invoke.addr = (kprobe_opcode_t *)o3_cfg.invoke_syscall;
	ret = register_kprobe(&o3_kp_invoke);
	if (ret) {
		pr_err("O3SHADOW: register invoke_syscall failed: %d\n", ret);
		goto err;
	}
	o3_kp_invoke_ok = true;

	/* 4. dispatch works now: restore KSU's sys_enter hook. */
	o3_tp_restore();

	/* 5. log KSU's later patch_text attempts. */
	if (o3_cfg.ksu_patch_text) {
		o3_kp_patch.pre_handler = o3_patch_pre;
		o3_kp_patch.addr = (kprobe_opcode_t *)o3_cfg.ksu_patch_text;
		if (!register_kprobe(&o3_kp_patch))
			o3_kp_patch_ok = true;
		else
			pr_warn("O3SHADOW: ksu_patch_text kprobe failed\n");
	}

	/* 6. manager setresuid -> ksu_install_fd. */
	if (o3_cfg.setresuid) {
		o3_kp_setresuid.pre_handler = o3_setresuid_pre;
		o3_kp_setresuid.addr = (kprobe_opcode_t *)o3_cfg.setresuid;
		if (!register_kprobe(&o3_kp_setresuid))
			o3_kp_setresuid_ok = true;
		else
			pr_warn("O3SHADOW: setresuid kprobe failed\n");
	}

	pr_info("O3SHADOW: ready slot=%u probes=%d\n",
		o3_cfg.dispatcher_slot,
		(int)o3_kp_invoke_ok + (int)o3_kp_patch_ok +
		(int)o3_kp_setresuid_ok);
	return 0;

err:
	WRITE_ONCE(o3_ready, false);
	o3_tp_restore();
	return ret;
}

static void __exit o3_shadow_exit(void)
{
	WRITE_ONCE(o3_ready, false);
	if (o3_kp_setresuid_ok)
		unregister_kprobe(&o3_kp_setresuid);
	if (o3_kp_patch_ok)
		unregister_kprobe(&o3_kp_patch);
	if (o3_kp_invoke_ok)
		unregister_kprobe(&o3_kp_invoke);
	o3_tp_restore();
	pr_info("O3SHADOW: exit\n");
}

module_init(o3_shadow_init);
module_exit(o3_shadow_exit);

MODULE_LICENSE("GPL v2");
MODULE_DESCRIPTION("o3root O1 shadow syscall table shim for KernelSU (skeleton)");
MODULE_VERSION("0.1.0");
