// SPDX-License-Identifier: GPL-2.0
#include <linux/module.h>
#include <linux/kernel.h>
#include <linux/kprobes.h>
#include <linux/fs.h>
#include <linux/mm.h>
#include <linux/slab.h>
#include <linux/sched.h>
#include <linux/kobject.h>
#include <linux/list.h>
#include <linux/ptrace.h>

static struct page *fake_status;
static bool fake_ready;
static int fake_all;
static int min_uid = 10000;
static int swaps;
static int hide_self = 1;
module_param(hide_self, int, 0644);
MODULE_PARM_DESC(hide_self, "remove this module from /proc/modules and /sys/module after init");
static int filter_ksu = 1;
module_param(filter_ksu, int, 0644);
MODULE_PARM_DESC(filter_ksu, "reject app-uid selinuxfs context/access writes that mention ksu");
module_param(fake_all, int, 0644);
MODULE_PARM_DESC(fake_all, "apply the fake status page for every uid (test only)");
module_param(min_uid, int, 0644);
MODULE_PARM_DESC(min_uid, "lowest uid that receives the fake status page (default 10000)");

struct selh_inst { struct file *filp; };

static int selh_entry(struct kretprobe_instance *ri, struct pt_regs *regs)
{
    struct selh_inst *d = (struct selh_inst *)ri->data;
    d->filp = (struct file *)regs->regs[1];
    return 0;
}

static int selh_ret(struct kretprobe_instance *ri, struct pt_regs *regs)
{
    struct selh_inst *d = (struct selh_inst *)ri->data;
    struct file *f = d->filp;
    struct page *real;
    void *fp;
    u32 *p;
    unsigned int uid = current_uid().val;

    if (!f)
        return 0;
    if (!fake_all && (int)uid < min_uid)
        return 0;
    real = (struct page *)f->private_data;
    if (!real || !page_address(real) || real == fake_status)
        return 0;
    if (!fake_status) {
        fake_status = alloc_page(GFP_KERNEL | __GFP_ZERO);
        if (!fake_status) {
            pr_err("o3selhide: fake page alloc failed\n");
            return 0;
        }
    }
    fp = page_address(fake_status);
    if (!fake_ready) {
        memcpy(fp, page_address(real), PAGE_SIZE);
        p = (u32 *)fp;
        p[0] = 1; /* version */
        p[1] = 4; /* sequence: match upstream late-load */
        p[2] = 1; /* enforcing */
        p[3] = 1; /* policyload: match upstream late-load */
        fake_ready = true;
    }
    f->private_data = fake_status;
    swaps++;
    pr_info("o3selhide: status swapped uid=%u swaps=%d fake_all=%d\n", uid, swaps, fake_all);
    return 0;
}

/* --- SELinux transaction-write filter (context/access) --- */
static unsigned long ctx_fn, acc_fn;
static ssize_t (*orig_ctx)(struct file *, char *, size_t);
static ssize_t (*orig_acc)(struct file *, char *, size_t);
static DEFINE_PER_CPU(unsigned long, wr_target);

static bool buf_has_ksu(const char *b, size_t n)
{
    size_t i, len;
    if (!b || n == 0)
        return false;
    len = strnlen(b, n);
    for (i = 0; i + 3 <= len; i++) {
        if ((b[i] | 0x20) == 'k' && (b[i + 1] | 0x20) == 's' && (b[i + 2] | 0x20) == 'u')
            return true;
    }
    return false;
}

static ssize_t o3_wr_dispatch(struct file *file, char *buf, size_t size)
{
    unsigned long tgt = this_cpu_read(wr_target);
    unsigned int uid = current_uid().val;

    if (!fake_all && (int)uid < min_uid)
        goto pass;
    if (buf_has_ksu(buf, size)) {
        pr_info("o3selhide: filtered ksu transaction uid=%u size=%zu\n", uid, size);
        return -EINVAL;
    }
pass:
    if (tgt == (unsigned long)orig_ctx)
        return orig_ctx(file, buf, size);
    if (tgt == (unsigned long)orig_acc)
        return orig_acc(file, buf, size);
    return -EINVAL;
}

static int wr_pre(struct kprobe *p, struct pt_regs *regs)
{
    unsigned long tgt = regs->regs[8];
    if (tgt != (unsigned long)orig_ctx && tgt != (unsigned long)orig_acc)
        return 0;
    this_cpu_write(wr_target, tgt);
    regs->regs[8] = (unsigned long)o3_wr_dispatch;
    return 0;
}

static struct kprobe wr_kp = { .pre_handler = wr_pre };

static unsigned long resolve_sym(const char *name)
{
    struct kprobe kp = { .symbol_name = name };
    unsigned long a = 0;
    if (!register_kprobe(&kp)) {
        a = (unsigned long)kp.addr;
        unregister_kprobe(&kp);
    }
    return a;
}

static int setup_tx_filter(void)
{
    unsigned long fn;
    u32 *ins;
    int i;
    fn = resolve_sym("selinux_transaction_write");
    if (!fn)
        return -ENOENT;
    ctx_fn = resolve_sym("sel_write_context");
    acc_fn = resolve_sym("sel_write_access");
    if (!ctx_fn || !acc_fn)
        return -ENOENT;
    orig_ctx = (ssize_t (*)(struct file *, char *, size_t))ctx_fn;
    orig_acc = (ssize_t (*)(struct file *, char *, size_t))acc_fn;
    ins = (u32 *)fn;
    for (i = 0; i < 64; i++) {
        u32 w = ins[i];
        if ((w & 0xfffffc1f) == 0xd63f0000 && ((w >> 5) & 0x1f) == 8)
            break;
    }
    if (i >= 64)
        return -ENOENT;
    wr_kp.addr = (void *)(fn + (unsigned long)i * 4);
    return register_kprobe(&wr_kp);
}

static struct kretprobe krp = {
    .kp.symbol_name = "sel_open_handle_status",
    .entry_handler = selh_entry,
    .handler = selh_ret,
    .data_size = sizeof(struct selh_inst),
    .maxactive = 64,
};

static int __init o3selhide_init(void)
{
    int ret;
    fake_status = alloc_page(GFP_KERNEL | __GFP_ZERO);
    if (!fake_status) {
        pr_err("o3selhide: init page alloc failed\n");
        return -ENOMEM;
    }
    ret = register_kretprobe(&krp);
    pr_info("o3selhide: init ret=%d fake_all=%d\n", ret, fake_all);
    if (ret) {
        __free_page(fake_status);
        return ret;
    }
    if (filter_ksu) {
        ret = setup_tx_filter();
        pr_info("o3selhide: tx filter ret=%d ctx=%px acc=%px\n", ret,
                (void *)orig_ctx, (void *)orig_acc);
    }
    if (hide_self) {
        kobject_del(&THIS_MODULE->mkobj.kobj);
        list_del_init(&THIS_MODULE->list);
        pr_info("o3selhide: hidden from /proc/modules and /sys/module\n");
    }
    return 0;
}

static void __exit o3selhide_exit(void)
{
    unregister_kretprobe(&krp);
    if (filter_ksu && wr_kp.addr)
        unregister_kprobe(&wr_kp);
    if (fake_status)
        __free_page(fake_status);
    pr_info("o3selhide: exit\n");
}

module_init(o3selhide_init);
module_exit(o3selhide_exit);
MODULE_LICENSE("GPL");
MODULE_DESCRIPTION("O3 SELinux status-hide companion (kretprobe fallback)");
