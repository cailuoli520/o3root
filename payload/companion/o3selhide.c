// SPDX-License-Identifier: GPL-2.0
#include <linux/module.h>
#include <linux/kernel.h>
#include <linux/kprobes.h>
#include <linux/fs.h>
#include <linux/mm.h>
#include <linux/slab.h>
#include <linux/sched.h>

static struct page *fake_status;
static bool fake_ready;
static int fake_all;
static int min_uid = 10000;
static int swaps;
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
    if (ret)
        __free_page(fake_status);
    return ret;
}

static void __exit o3selhide_exit(void)
{
    unregister_kretprobe(&krp);
    if (fake_status)
        __free_page(fake_status);
    pr_info("o3selhide: exit\n");
}

module_init(o3selhide_init);
module_exit(o3selhide_exit);
MODULE_LICENSE("GPL");
MODULE_DESCRIPTION("O3 SELinux status-hide companion (kretprobe fallback)");
