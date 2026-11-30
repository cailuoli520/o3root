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
#include <linux/string.h>
#include <linux/stdarg.h>
#include <linux/proc_fs.h>
#include <linux/seq_file.h>

#define O3SH_DBG 0
#if O3SH_DBG
static void dbg(const char *fmt, ...)
{
    char b[192];
    va_list ap;
    int n;
    va_start(ap, fmt);
    n = vsnprintf(b, sizeof(b), fmt, ap);
    va_end(ap);
    if (n > 0)
        __trace_puts(_THIS_IP_, b, n);
}
#else
static inline void dbg(const char *fmt, ...) { }
#endif

static void buf_preview(const char *b, size_t n, char *out, int cap)
{
    int i, k = 0;

    for (i = 0; i < (int)n && i < cap - 1; i++) {
        char c = b ? b[i] : '!';
        out[k++] = (c >= 32 && c < 127) ? c : '.';
    }
    out[k] = 0;
}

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
static int norm_setprocattr = 1;
module_param(norm_setprocattr, int, 0644);
MODULE_PARM_DESC(norm_setprocattr,
                 "rewrite app-uid /proc/*/attr writes that mention ksu to an invalid type");
static int debug_proc;
module_param(debug_proc, int, 0644);
MODULE_PARM_DESC(debug_proc, "expose read-only counters at /proc/o3sh (test only)");
module_param(fake_all, int, 0644);
MODULE_PARM_DESC(fake_all, "apply the fake status page for every uid (test only)");
module_param(min_uid, int, 0644);
MODULE_PARM_DESC(min_uid, "lowest uid that receives the fake status page (default 10000)");
#define FAKE_SEQ 4u
#define FAKE_ACCESS_SEQ 1u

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
        dbg("o3selhide: real seq=%u pol=%u", p[1], p[3]);
        p[0] = 1; /* version */
        p[1] = FAKE_SEQ; /* sequence: match upstream late-load */
        p[2] = 1; /* enforcing */
        p[3] = 1; /* policyload: match upstream late-load */
        fake_ready = true;
    }
    f->private_data = fake_status;
    dbg("o3selhide: swap uid=%u seq=%u", uid, FAKE_SEQ);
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

static unsigned long sp_seen, sp_hits, tx_filtered;
static int sp_reg_ret = -999;
module_param(sp_seen, ulong, 0444);
module_param(sp_hits, ulong, 0444);
module_param(tx_filtered, ulong, 0444);
module_param(sp_reg_ret, int, 0444);

/*
 * security_setprocattr() is the shared entry for /proc/<pid>/attr writes and
 * runs before the LSM hooks, including KernelSU's setprocattr wrapper.  If an
 * app writes a KSU-specific context, rewrite the "ksu" type token in place to
 * an invalid type.  SELinux then answers EINVAL like it does for any unknown
 * type, instead of the EACCES that proves a ksu type exists.  The original
 * buffer is a kernel allocation from proc_pid_attr_write(), so in-place
 * mutation is safe; the length stays untouched.
 */
static int sp_pre(struct kprobe *p, struct pt_regs *regs)
{
    unsigned int uid = current_uid().val;
    /* security_setprocattr(lsmid, name, value, size): x2=value, x3=size */
    char *v = (char *)regs->regs[2];
    size_t n = (size_t)regs->regs[3];
    size_t i;
    int hits = 0;

    sp_seen++;
    if (!v || n < 3 || n > 4096)
        return 0;
    if (!fake_all && (int)uid < min_uid)
        return 0;
    for (i = 0; i + 3 <= n; i++) {
        if ((v[i] | 0x20) == 'k' && (v[i + 1] | 0x20) == 's' &&
            (v[i + 2] | 0x20) == 'u') {
            v[i] = 'z';
            v[i + 1] = 'z';
            v[i + 2] = 'z';
            hits++;
        }
    }
    if (hits) {
        sp_hits += (unsigned long)hits;
        dbg("o3selhide: setprocattr normalized uid=%u hits=%d", uid, hits);
    }
    return 0;
}

static struct kprobe sp_kp = {
    .symbol_name = "security_setprocattr",
    .pre_handler = sp_pre,
};

static int o3sh_show(struct seq_file *m, void *v)
{
    seq_printf(m,
               "o3selhide sp_seen=%lu sp_hits=%lu sp_reg=%d tx_filtered=%lu swaps=%d fake=%d\n",
               sp_seen, sp_hits, sp_reg_ret, tx_filtered, swaps, fake_ready);
    return 0;
}

static int o3sh_open(struct inode *inode, struct file *file)
{
    return single_open(file, o3sh_show, NULL);
}

static const struct proc_ops o3sh_pops = {
    .proc_open = o3sh_open,
    .proc_read = seq_read,
    .proc_lseek = seq_lseek,
    .proc_release = single_release,
};

/* The selinuxfs "access" transaction returns an ASCII av_decision:
 * "%x %x %x %x %u %x" = allowed, 0xffffffff, auditallow, auditdeny, seqno, flags.
 * Upstream KernelSU computes it against the pre-injection backup policy so the
 * seqno matches the fake status page; without that backup we rewrite the seqno
 * token to FAKE_SEQ (detectors compare access seqno with status sequence). */
static int access_seqno_of(const char *buf, ssize_t rv)
{
    int tok = 0, i = 0, n = (int)rv;
    unsigned long v = 0;

    if (n <= 0 || n > 128)
        return -1;
    while (i < n) {
        int st = i;
        while (i < n && buf[i] != ' ')
            i++;
        if (tok == 4) {
            int j;
            for (j = st; j < i && buf[j] >= '0' && buf[j] <= '9'; j++)
                v = v * 10 + (unsigned)(buf[j] - '0');
            return (int)v;
        }
        tok++;
        if (i < n)
            i++;
    }
    return -1;
}

static ssize_t o3_fix_access_seqno(char *buf, ssize_t rv)
{
    char out[160];
    int oi = 0, tok = 0, i = 0, n = (int)rv;

    if (n <= 0 || n > 128)
        return rv;
    while (i < n && oi < (int)sizeof(out) - 16) {
        int st = i, len;
        while (i < n && buf[i] != ' ')
            i++;
        len = i - st;
        if (tok == 4) {
            oi += scnprintf(out + oi, sizeof(out) - oi, "%u", FAKE_ACCESS_SEQ);
        } else if (len > 0) {
            if (oi + len >= (int)sizeof(out))
                return rv;
            memcpy(out + oi, buf + st, len);
            oi += len;
        }
        tok++;
        if (i < n && buf[i] == ' ') {
            if (oi < (int)sizeof(out) - 1)
                out[oi++] = ' ';
            i++;
        }
    }
    if (oi <= n) {
        memcpy(buf, out, oi);
        return oi;
    }
    return rv;
}

static ssize_t o3_wr_dispatch(struct file *file, char *buf, size_t size)
{
    unsigned long tgt = this_cpu_read(wr_target);
    unsigned int uid = current_uid().val;

    if (!fake_all && (int)uid < min_uid)
        goto pass;
    if (buf_has_ksu(buf, size)) {
        tx_filtered++;
        pr_info("o3selhide: filtered ksu transaction uid=%u size=%zu\n", uid, size);
        return -EINVAL;
    }
pass:
    if (tgt == (unsigned long)orig_ctx) {
        if ((int)uid >= 10000) {
            char pv[65];
            buf_preview(buf, size, pv, sizeof(pv));
            dbg("o3selhide: ctx uid=%u size=%zu req=%s", uid, size, pv);
        }
        return orig_ctx(file, buf, size);
    }
    if (tgt == (unsigned long)orig_acc) {
        ssize_t rv = orig_acc(file, buf, size);
        int before = access_seqno_of(buf, rv);
        if (rv > 0 && (fake_all || (int)uid >= min_uid))
            rv = o3_fix_access_seqno(buf, rv);
        if ((int)uid >= 10000) {
            char pv[65];
            buf_preview(buf, rv > 0 ? (size_t)rv : size, pv, sizeof(pv));
            dbg("o3selhide: acc uid=%u rv=%zd seq=%d->%d resp=%s", uid, rv, before,
                access_seqno_of(buf, rv), pv);
        }
        return rv;
    }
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
    if (norm_setprocattr) {
        ret = register_kprobe(&sp_kp);
        sp_reg_ret = ret;
        pr_info("o3selhide: setprocattr normalizer ret=%d addr=%px\n", ret,
                (void *)sp_kp.addr);
    }
    if (debug_proc)
        proc_create("o3sh", 0444, NULL, &o3sh_pops);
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
    if (norm_setprocattr && sp_kp.addr)
        unregister_kprobe(&sp_kp);
    if (debug_proc)
        remove_proc_entry("o3sh", NULL);
    if (fake_status)
        __free_page(fake_status);
    pr_info("o3selhide: exit\n");
}

module_init(o3selhide_init);
module_exit(o3selhide_exit);
MODULE_LICENSE("GPL");
MODULE_DESCRIPTION("O3 SELinux status-hide companion (kretprobe fallback)");
