// SPDX-License-Identifier: GPL-2.0
/*
 * v4.3.2 internal companion: v4.3.1 plus a single-bit system_server/self
 * process fix.  v4.3.0 added the v31 audit candidate and a load-time
 * compatibility gate.  enable_lsp defaults to 0; the app opts in only on the
 * verified yingtian kernel profile (lhasa shares the build but has no
 * independent device run).  Any probe-registration failure
 * keeps the v9 status/seqno path and disables the LSPosed rewrite atomically.
 */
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
MODULE_PARM_DESC(filter_ksu, "scrub app-uid selinuxfs context/access writes that mention ksu");
static int norm_setprocattr = 1;
module_param(norm_setprocattr, int, 0644);
MODULE_PARM_DESC(norm_setprocattr,
                 "rewrite app-uid /proc/*/attr writes that mention ksu to an invalid type");
static int norm_inode_xattr = 1;
module_param(norm_inode_xattr, int, 0644);
MODULE_PARM_DESC(norm_inode_xattr,
                 "hide app-uid security.selinux setxattr probes for KSU/LSPosed types");
static int debug_proc;
module_param(debug_proc, int, 0644);
MODULE_PARM_DESC(debug_proc, "expose read-only counters at /proc/o3sh (test only)");
module_param(fake_all, int, 0644);
MODULE_PARM_DESC(fake_all, "apply the fake status page for every uid (test only)");
module_param(min_uid, int, 0644);
MODULE_PARM_DESC(min_uid, "lowest uid that receives the filters (default 10000)");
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

static bool is_sep(char c)
{
    return c == ' ' || c == '\t' || c == '\n' || c == '\r';
}

static bool has_substr_ci(const char *b, size_t n, const char *needle);

static bool field_token(const char *b, size_t n, int field,
                        const char **out, size_t *outlen)
{
    size_t i = 0;
    int f = 0;

    if (!b || n == 0 || !out || !outlen || field < 0)
        return false;
    while (i < n && is_sep(b[i]))
        i++;
    while (i < n && f < field) {
        while (i < n && !is_sep(b[i]) && b[i] != '\0')
            i++;
        while (i < n && is_sep(b[i]))
            i++;
        f++;
    }
    if (f != field || i >= n || b[i] == '\0')
        return false;
    *out = b + i;
    while (i < n && b[i] != '\0' && !is_sep(b[i]))
        i++;
    *outlen = (size_t)(b + i - *out);
    return *outlen != 0;
}

static bool field_equals_ci(const char *b, size_t n, int field, const char *want)
{
    const char *tok;
    size_t len, i, m = strlen(want);

    if (!field_token(b, n, field, &tok, &len) || len != m)
        return false;
    for (i = 0; i < m; i++) {
        char c = tok[i], d = want[i];
        if (c >= 'A' && c <= 'Z') c += 32;
        if (d >= 'A' && d <= 'Z') d += 32;
        if (c != d)
            return false;
    }
    return true;
}

static bool field_contains_ci(const char *b, size_t n, int field, const char *needle)
{
    const char *tok;
    size_t len;

    if (!field_token(b, n, field, &tok, &len))
        return false;
    return has_substr_ci(tok, len, needle);
}

/* sel_write_access/context only parse the first three whitespace-separated
 * fields ("<scon> <tcon> <tclass>"); trailing text is ignored by the kernel.
 * Only those fields may influence the filtering decision. */
static bool buf_has_ksu(const char *b, size_t n)
{
    size_t i, field = 0;
    bool intok = false;
    if (!b || n == 0)
        return false;
    for (i = 0; i < n && field <= 3; ) {
        if (b[i] == '\0')
            break;
        if (is_sep(b[i])) {
            intok = false;
            i++;
            continue;
        }
        if (!intok) {
            intok = true;
            field++;
        }
        if (field <= 3 && i + 3 <= n &&
            (b[i] | 0x20) == 'k' && (b[i + 1] | 0x20) == 's' &&
            (b[i + 2] | 0x20) == 'u')
            return true;
        i++;
    }
    return false;
}

static void scrub_ksu_fields(char *b, size_t n)
{
    size_t i, field = 0;
    bool intok = false;
    if (!b)
        return;
    for (i = 0; i < n && field <= 3; ) {
        if (b[i] == '\0')
            break;
        if (is_sep(b[i])) {
            intok = false;
            i++;
            continue;
        }
        if (!intok) {
            intok = true;
            field++;
        }
        if (field <= 3 && i + 3 <= n &&
            (b[i] | 0x20) == 'k' && (b[i + 1] | 0x20) == 's' &&
            (b[i + 2] | 0x20) == 'u') {
            b[i] = 'z'; b[i + 1] = 'z'; b[i + 2] = 'z';
            i += 3;
            continue;
        }
        i++;
    }
}

/* Load-time compatibility gate.  Default off: the v9 status/seqno behavior
 * stays active unless the app explicitly opts in on a verified profile.  The
 * LSPosed entry probes are registered only when enable_lsp=1 at load time. */
#define LSP_DISABLED 0
#define LSP_ACTIVE 1
#define LSP_UNAVAILABLE (-1)
static int enable_lsp = 0;
module_param(enable_lsp, int, 0444);
MODULE_PARM_DESC(enable_lsp,
                 "enable app-uid selinuxfs LSPosed/access rewrite at load time (default 0)");
static int lsp_state = LSP_DISABLED;
static int lsp_reg_ret = -999;
module_param(lsp_state, int, 0444);
MODULE_PARM_DESC(lsp_state, "0 off, 1 active, -1 unavailable (v9 fallback)");
module_param(lsp_reg_ret, int, 0444);
MODULE_PARM_DESC(lsp_reg_ret, "first LSPosed entry-probe registration error");
static bool acc_kp_ok, ctxlsp_kp_ok;
static unsigned long lsp_hits;

static bool has_substr_ci(const char *b, size_t n, const char *needle)
{
    size_t i, k, m = strlen(needle);
    if (!b || !m || n < m)
        return false;
    for (i = 0; i + m <= n; i++) {
        for (k = 0; k < m; k++) {
            char c = b[i + k], d = needle[k];
            if (c >= 'A' && c <= 'Z') c += 32;
            if (d >= 'A' && d <= 'Z') d += 32;
            if (c != d) break;
        }
        if (k == m) return true;
    }
    return false;
}

static bool replace_second_token(char *buf, size_t size, const char *newtok)
{
    size_t n = strnlen(buf, size);
    size_t p1, p2, p3, oldlen, newlen;
    if (n == 0) return false;
    if (n == size) n = size; /* request need not be NUL-terminated */
    for (p1 = 0; p1 < n && buf[p1] != ' '; p1++);
    if (p1 >= n) return false;
    p2 = p1 + 1;
    for (p3 = p2; p3 < n && buf[p3] != ' '; p3++);
    oldlen = p3 - p2;
    newlen = strlen(newtok);
    if (newlen > oldlen || newlen == 0) return false;
    memmove(buf + p2 + newlen, buf + p3, n - p3);
    memcpy(buf + p2, newtok, newlen);
    if (p2 + newlen + (n - p3) < size)
        buf[p2 + newlen + (n - p3)] = 0;
    return true;
}

static int third_token_int(const char *buf, size_t size)
{
    size_t n = strnlen(buf, size), i = 0, start;
    if (n == 0) return -1;
    int tok = 0;
    while (i < n && tok < 2) {
        while (i < n && buf[i] != ' ') i++;
        if (i < n) i++;
        tok++;
    }
    start = i;
    {
        unsigned long v = 0;
        while (i < n && buf[i] >= '0' && buf[i] <= '9') {
            v = v * 10 + (unsigned)(buf[i] - '0');
            if (v > 0xffff) return -1;
            i++;
        }
        return i == start ? -1 : (int)v;
    }
}

static unsigned long sp_seen, sp_hits, tx_filtered;
static unsigned long xattr_seen, xattr_hits;
static int sp_reg_ret = -999;
static int xattr_reg_ret = -999;
module_param(sp_seen, ulong, 0444);
module_param(sp_hits, ulong, 0444);
module_param(tx_filtered, ulong, 0444);
module_param(sp_reg_ret, int, 0444);
module_param(xattr_seen, ulong, 0444);
module_param(xattr_hits, ulong, 0444);
module_param(xattr_reg_ret, int, 0444);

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
    for (i = 0; i < n; i++) {
        if (i + 3 <= n && (v[i] | 0x20) == 'k' &&
            (v[i + 1] | 0x20) == 's' && (v[i + 2] | 0x20) == 'u') {
            v[i] = 'z'; v[i + 1] = 'z'; v[i + 2] = 'z';
            hits++;
        } else if (lsp_state == LSP_ACTIVE && i + 7 <= n && (v[i] | 0x20) == 'l' &&
                   (v[i + 1] | 0x20) == 's' && (v[i + 2] | 0x20) == 'p' &&
                   (v[i + 3] | 0x20) == 'o' && (v[i + 4] | 0x20) == 's' &&
                   (v[i + 5] | 0x20) == 'e' && (v[i + 6] | 0x20) == 'd') {
            v[i] = 'z'; v[i + 1] = 'z'; v[i + 2] = 'z';
            v[i + 3] = 'z'; v[i + 4] = 'z'; v[i + 5] = 'z'; v[i + 6] = 'z';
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

/* Duck Build 1200 and Maple v3.6.0 also probe policy labels without touching
 * selinuxfs: they setxattr("security.selinux") on a fresh NETLINK_SELINUX
 * socket in app_zygote.  selinux_inode_setxattr() parses a real type as EACCES
 * and an unknown type as EINVAL.  For app-uid attempts only, turn the former
 * into EINVAL in the return path.  Do not alter the value pointer (it is
 * const and may be read-only); the stock app_zygote control remains EACCES. */
struct o3sh_inode_inst { bool target; };

static int inode_entry(struct kretprobe_instance *ri, struct pt_regs *regs)
{
    struct o3sh_inode_inst *d = (struct o3sh_inode_inst *)ri->data;
    const char *name = (const char *)regs->regs[2];
    const char *val = (const char *)regs->regs[3];
    size_t size = (size_t)regs->regs[4];
    size_t len;

    d->target = false;
    if (!norm_inode_xattr)
        return 0;
    if (!fake_all && (int)current_uid().val < min_uid)
        return 0;
    if (!name || !val || size < 3 || size > 256)
        return 0;
    if (strcmp(name, "security.selinux") != 0)
        return 0;
    if (val[0] != 'u' || val[1] != ':')
        return 0;
    xattr_seen++;
    len = strnlen(val, size);
    if (has_substr_ci(val, len, "ksu") ||
        (lsp_state == LSP_ACTIVE && has_substr_ci(val, len, "lsposed")))
        d->target = true;
    return 0;
}

static int inode_ret(struct kretprobe_instance *ri, struct pt_regs *regs)
{
    struct o3sh_inode_inst *d = (struct o3sh_inode_inst *)ri->data;

    if (d->target && (long)regs->regs[0] == -EACCES) {
        regs->regs[0] = (unsigned long)(long)-EINVAL;
        xattr_hits++;
    }
    return 0;
}

static struct kretprobe inode_krp = {
    .kp.symbol_name = "selinux_inode_setxattr",
    .entry_handler = inode_entry,
    .handler = inode_ret,
    .data_size = sizeof(struct o3sh_inode_inst),
    .maxactive = 64,
};
static bool inode_krp_ok;

static int o3sh_show(struct seq_file *m, void *v)
{
    seq_printf(m,
               "o3selhide sp_seen=%lu sp_hits=%lu sp_reg=%d tx_filtered=%lu lsp=%d lsp_reg=%d lsp_hits=%lu swaps=%d fake=%d xattr_seen=%lu xattr_hits=%lu xattr_reg=%d\n",
               sp_seen, sp_hits, sp_reg_ret, tx_filtered, lsp_state, lsp_reg_ret,
               lsp_hits, swaps, fake_ready, xattr_seen, xattr_hits, xattr_reg_ret);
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

static bool request_is_apk_data(const char *buf, size_t size)
{
    return field_equals_ci(buf, size, 0, "u:r:system_server:s0") &&
           field_equals_ci(buf, size, 1, "u:object_r:apk_data_file:s0") &&
           third_token_int(buf, size) == 6;
}

/* `system_server -> system_server:process` carries the server's legitimate
 * self permissions.  Replacing the target with untrusted_app would zero all of
 * them; only execmem is the LSPosed addition we need to hide. */
static bool request_is_ss_self_process(const char *buf, size_t size)
{
    return field_equals_ci(buf, size, 0, "u:r:system_server:s0") &&
           field_equals_ci(buf, size, 1, "u:r:system_server:s0") &&
           third_token_int(buf, size) == 2;
}

/* selinuxfs returns the whole allowed mask for the class.  v28 swapped the
 * target type, which zeroed read/getattr/open as well as execute.  Clear only
 * FILE__EXECUTE in the returned mask, keeping the rest of the response intact. */
#define FILE_EXECUTE_BIT 0x00004000UL
#define PROCESS_EXECMEM_BIT 0x02000000UL

static bool clear_first_hex_bit_ex(char *buf, ssize_t rv, unsigned long bit,
                                   bool keep_width)
{
    ssize_t i = 0;
    unsigned long v = 0;
    int w = 0, k;
    char tmp[9];

    if (!buf || rv <= 0)
        return false;
    while (i < rv && buf[i] != ' ') {
        char c = buf[i];
        unsigned int d;

        if (c >= '0' && c <= '9')
            d = (unsigned int)(c - '0');
        else if (c >= 'a' && c <= 'f')
            d = (unsigned int)(c - 'a' + 10);
        else if (c >= 'A' && c <= 'F')
            d = (unsigned int)(c - 'A' + 10);
        else
            return false;
        if (w >= 8)
            return false;
        v = (v << 4) | d;
        w++;
        i++;
    }
    if (w == 0 || i >= rv || buf[i] != ' ')
        return false;
    v &= ~bit;
    if (!keep_width) {
        unsigned long t = v;
        int digits = 1;

        while (t >>= 4)
            digits++;
        if (digits < w)
            return false;
    }
    if (keep_width)
        k = scnprintf(tmp, sizeof(tmp), "%0*lx", w, v);
    else
        k = scnprintf(tmp, sizeof(tmp), "%lx", v);
    if (k != w)
        return false;
    memcpy(buf, tmp, (size_t)w);
    return true;
}

static bool clear_first_hex_bit(char *buf, ssize_t rv, unsigned long bit)
{
    return clear_first_hex_bit_ex(buf, rv, bit, false);
}

static bool clear_first_hex_bit_keep_width(char *buf, ssize_t rv,
                                           unsigned long bit)
{
    return clear_first_hex_bit_ex(buf, rv, bit, true);
}

static void maybe_rewrite_access(char *buf, size_t size)
{
    bool hit = false;
    if (!buf || size == 0)
        return;
    if (field_contains_ci(buf, size, 1, "lsposed_file")) {
        hit = replace_second_token(buf, size, "u:object_r:zzzzzzz:s0");
    }
    if (hit)
        lsp_hits++;
}

static size_t replace_lsposed_ci(char *b, size_t n)
{
    size_t i, hits = 0;
    if (!b || n < 7)
        return 0;
    for (i = 0; i + 7 <= n; i++) {
        if ((b[i] | 0x20) == 'l' && (b[i + 1] | 0x20) == 's' &&
            (b[i + 2] | 0x20) == 'p' && (b[i + 3] | 0x20) == 'o' &&
            (b[i + 4] | 0x20) == 's' && (b[i + 5] | 0x20) == 'e' &&
            (b[i + 6] | 0x20) == 'd') {
            b[i] = 'z'; b[i + 1] = 'z'; b[i + 2] = 'z'; b[i + 3] = 'z';
            b[i + 4] = 'z'; b[i + 5] = 'z'; b[i + 6] = 'z';
            hits++;
        }
    }
    return hits;
}

static int ctxlsp_pre(struct kprobe *p, struct pt_regs *regs)
{
    unsigned int uid = current_uid().val;
    if (lsp_state != LSP_ACTIVE || (!fake_all && (int)uid < min_uid))
        return 0;
    if (replace_lsposed_ci((char *)regs->regs[1], (size_t)regs->regs[2]))
        lsp_hits++;
    return 0;
}

static struct kprobe ctxlsp_kp = {
    .symbol_name = "sel_write_context",
    .pre_handler = ctxlsp_pre,
};

static int acc_pre(struct kprobe *p, struct pt_regs *regs)
{
    unsigned int uid = current_uid().val;
    if (lsp_state != LSP_ACTIVE || (!fake_all && (int)uid < min_uid))
        return 0;
    maybe_rewrite_access((char *)regs->regs[1], (size_t)regs->regs[2]);
    return 0;
}

static struct kprobe acc_kp = {
    .symbol_name = "sel_write_access",
    .pre_handler = acc_pre,
};

static ssize_t o3_wr_dispatch(struct file *file, char *buf, size_t size)
{
    unsigned long tgt = this_cpu_read(wr_target);
    unsigned int uid = current_uid().val;

    if (!fake_all && (int)uid < min_uid)
        goto pass;
    if (buf_has_ksu(buf, size)) {
        scrub_ksu_fields(buf, size);
        tx_filtered++;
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
        bool apk_data = (lsp_state == LSP_ACTIVE) && request_is_apk_data(buf, size);
        bool ss_self = (lsp_state == LSP_ACTIVE) && request_is_ss_self_process(buf, size);
        ssize_t rv = orig_acc(file, buf, size);
        int before = access_seqno_of(buf, rv);
        if (rv > 0 && apk_data &&
            (fake_all || (int)uid >= min_uid) &&
            clear_first_hex_bit(buf, rv, FILE_EXECUTE_BIT))
            lsp_hits++;
        if (rv > 0 && ss_self &&
            (fake_all || (int)uid >= min_uid) &&
            clear_first_hex_bit_keep_width(buf, rv, PROCESS_EXECMEM_BIT))
            lsp_hits++;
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

/* Register both LSPosed entry probes as one unit.  A partial registration is
 * rolled back; the status/seqno path stays live and lsp_state stays -1. */
static int register_lsp_probes(void)
{
    int ret;

    lsp_state = LSP_UNAVAILABLE;
    ret = register_kprobe(&acc_kp);
    if (ret) {
        lsp_reg_ret = ret;
        pr_info("o3selhide: lsp access kprobe ret=%d, fallback\n", ret);
        return ret;
    }
    acc_kp_ok = true;
    ret = register_kprobe(&ctxlsp_kp);
    if (ret) {
        lsp_reg_ret = ret;
        unregister_kprobe(&acc_kp);
        acc_kp_ok = false;
        pr_info("o3selhide: lsp context kprobe ret=%d, fallback\n", ret);
        return ret;
    }
    ctxlsp_kp_ok = true;
    lsp_state = LSP_ACTIVE;
    lsp_reg_ret = 0;
    pr_info("o3selhide: lsp active acc=%px ctx=%px\n",
            (void *)acc_kp.addr, (void *)ctxlsp_kp.addr);
    return 0;
}

static int __init o3selhide_init(void)
{
    int ret;
    int tx_ret = -1;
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
        tx_ret = setup_tx_filter();
        ret = tx_ret;
        pr_info("o3selhide: tx filter ret=%d ctx=%px acc=%px\n", tx_ret,
                (void *)orig_ctx, (void *)orig_acc);
    }
    if (norm_setprocattr) {
        ret = register_kprobe(&sp_kp);
        sp_reg_ret = ret;
        pr_info("o3selhide: setprocattr normalizer ret=%d addr=%px\n", ret,
                (void *)sp_kp.addr);
    }
    if (norm_inode_xattr) {
        ret = register_kretprobe(&inode_krp);
        xattr_reg_ret = ret;
        inode_krp_ok = (ret == 0);
        pr_info("o3selhide: inode xattr normalizer ret=%d addr=%px\n", ret,
                (void *)inode_krp.kp.addr);
    }
    if (!enable_lsp) {
        lsp_state = LSP_DISABLED;
        lsp_reg_ret = 0;
        pr_info("o3selhide: lsp disabled at load\n");
    } else if (tx_ret) {
        lsp_state = LSP_UNAVAILABLE;
        lsp_reg_ret = tx_ret;
        pr_info("o3selhide: lsp unavailable (tx filter ret=%d), fallback\n", tx_ret);
    } else {
        register_lsp_probes();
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
    if (inode_krp_ok)
        unregister_kretprobe(&inode_krp);
    if (acc_kp_ok)
        unregister_kprobe(&acc_kp);
    if (ctxlsp_kp_ok)
        unregister_kprobe(&ctxlsp_kp);
    if (debug_proc)
        remove_proc_entry("o3sh", NULL);
    if (fake_status)
        __free_page(fake_status);
    pr_info("o3selhide: exit\n");
}

module_init(o3selhide_init);
module_exit(o3selhide_exit);
MODULE_LICENSE("GPL");
MODULE_DESCRIPTION("O3 SELinux status-hide companion (v4.3.2, execmem single-bit)");
