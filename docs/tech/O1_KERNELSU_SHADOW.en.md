# O1 KernelSU shadow syscall table (v3.3.7.2+)

> Chinese primary: [`O1_KERNELSU_SHADOW.md`](O1_KERNELSU_SHADOW.md). If the two versions differ, the Chinese primary document is authoritative.

**Status:** introduced in **v3.3.7.2** and carried unchanged through
**v4.4.3** (`19,288 B`, sha256 `1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50`; bundled `tiann` LKM reverted to `v3.3.1` in v4.4.3 restoring the exact `v4.4.1` O1 baseline; see [`PROFILES.en.md`](PROFILES.en.md) for current Traditional/Adaptive/custom-`.ko` options and note that Wacom is explicitly disabled in O1 shadow mode since v4.3.3).
It is enabled automatically only on the two analysed O1 kernels; the v3.3.5
rootd-only path (`O3P_NOKSU=1`, `@o3p_rootd`) remains the fallback. The path has
been **community-tested once** on `jinghu` / OS4.0.5.0 (2026-11-15, v3.3.7.2:
SELinux Enforcing, KernelSU manager showed the LKM working — see
[`../evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md)); the maintainer has **not**
independently repeated it, and `dijun` / `violin`, the legacy generation,
reboot-retest and manager `su` / module operations remain untested. Do not
describe it as verified.

## First hardware run (2026-11-15)

The first run of the shadow path was on `jinghu` (Xiaomi Pad 7 Ultra, model
25032RP42C), HyperOS `OS4.0.5.0.XOXCNXM` (Android 17), kernel
`6.18.21-android17-5-g284297031c53-abogki553682993-4k` (current generation),
app v3.3.7.2 / versionCode 31. Observed markers: `O3SHADOW_PREP got=6`,
`KSU_TP_NOP n=1 off=0x22420`, `KSU_SE_NOP n=1 off=0x22148`,
`KSU_MODULE LIVE`, `O3SHADOW_SYM got=5`, `O3SHADOW_CFG rc=0`,
`O3SHADOW_FINIT done=1 status=0x0 rc=0 shim=1`, `O3SHADOW_LOAD rc=0 shim=1`,
`SELINUX_RESTORE rc=0 enforce=1`, `ROOTD start … uid=0 euid=0
sock=@o3p_rootd`, `FULLROOT armed=1`, then
`✔ O1 影子模式成功：KernelSU LKM 工作中，@o3p_rootd 常驻…`. End state: SELinux
Enforcing; manager v3.3.1 (32680-5) reported 工作中 [越狱模式] / LKM. This is a
single data point: no reboot-retest, no manager `su`/authorization/module-install
test, no second cold boot. Screenshots and the transcribed log:
[`../evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md).

## The problem

On O1 (XRING) the KernelSU LKM's `sys_call_table` page patch cannot land: the
hypervisor maps the page read-only. The LKM still loads, but its dispatcher slot
in the real table stays `__arm64_sys_ni_syscall`, so the first syscall that KSU
routes through its host handler returns `-ENOSYS`, and the device is effectively
unusable until reboot. That is why v3.3.5 skipped the LKM on O1 entirely.

Two properties matter for a fix:

1. the real table page must never be written, and
2. KSU's `sys_enter` host handler must not be registered before a working
   dispatch path exists (otherwise any failure opens the `-ENOSYS` window).

## Approach: a private table, registered last

v3.3.7.2 builds a **shadow `sys_call_table`** inside a small GPL-2.0 shim module
and redirects dispatch to it, then registers KSU's handler only after everything
else is live:

1. **Prepare (before the LKM load).** `o3_shadow_prepare()` resolves
   `sys_call_table`, `invoke_syscall`, `__arm64_sys_setresuid`,
   `__tracepoint_sys_enter`, `tracepoint_probe_register_prio` and
   `tracepoint_probe_unregister` through kallsyms, fills a cfg block
   (`struct o3_shadow_cfg`, v3), and stages the shim from `O3P_SHADOW_KO`
   (default `/data/local/tmp/o3ksu_shadow.ko`).
2. **Neutralise the in-memory LKM copy.** Before `insmod`, the payload
   rewrites the stock tiann v3.3.1 LKM's deferred registration — the `CALL26`
   at `.init.text+0x420` (its `tracepoint_probe_register_prio` call) — to
   `mov w0, #0` (`0x52800000`) and clears that relocation entry to
   `R_AARCH64_NONE` **in the runtime copy only**. Both steps are mandatory: a
   literal `NOP` (`0xd503201f`) would be re-relocated by `apply_relocate_add()`
   as `(0xd503201f & ~0x03ffffff) | imm26` = `0xd4000000`-class BRK/exception
   instruction, and even an untouched `w0` (the low 32 bits of
   `__tracepoint_sys_enter`) would make the following `cbnz w0` take the error
   path and fail `insmod`. `mov w0,#0` reports success and the shim registers
   the real handler later. The committed `payload/lkm/` file stays
   byte-identical. The same safe rewrite is applied to KSU's own
   `setenforce(true)` call at `.init.text+0x148`: KSU's late-load path would
   otherwise restore SELinux Enforcing before step 3 can read the module
   symbols through `/proc/kallsyms`. Once the shim is live the payload writes
   `1` to `/sys/fs/selinux/enforce` (`SELINUX_RESTORE`) so the device still
   ends in Enforcing. Then it loads the LKM.
3. **Install the shim.** `o3_shadow_install()` resolves the KSU symbols
   (`ksu_syscall_dispatcher`, `ksu_dispatcher_nr`, `ksu_install_fd`,
   `ksu_patch_text`, `ksu_sys_enter_handler`), writes the cfg and
   `finit_module`s the shim. The shim's init:
   - validates the cfg (magic `0x4f335348`, version 3) and the required
     pointers;
   - reads the dispatcher slot number from `*ksu_dispatcher_nr` (rejects 0 or
     `>= 469`);
   - copies all 469 entries of the real `sys_call_table` into its own
     `o3_shadow[469]` array in module `.bss`;
   - writes KSU's dispatcher into that slot of the shadow copy;
   - installs a kprobe on `invoke_syscall` that redirects syscall-number lookups
     from the real table to the shadow one;
   - mirrors KSU's `ksu_patch_text` 8-byte table writes into the shadow copy
     (so the real page is never touched);
   - optionally delivers the manager fd via a `__arm64_sys_setresuid` kprobe
     (`O3_FLAG_INSTALL_FD`, native magic `0x6fbb3035`);
   - **only then** registers KSU's static `sys_enter` handler:
     `tp_register(tracepoint_sys_enter, ksu_sys_enter_handler, NULL, INT_MIN)`.
4. **Failure = clean rollback.** If anything fails, the payload calls
   `syscall(SYS_delete_module, "kernelsu", O_NONBLOCK)` and continues on the
   v3.3.5 rootd-only path. Because the handler is registered last and removed
   first on unload, the `-ENOSYS` window never opens.

On success the payload writes `1` to `/sys/fs/selinux/enforce`
(`SELINUX_RESTORE rc=0 enforce=1`) once the shim is live — the LKM's own
late-load `setenforce(true)` was neutralised in step 2 — KernelSU's manager
works, and `@o3p_rootd` is still started as a second path.

## Payload loader sequence

The app exports `O3P_SELINUX_PROFILE=o1 O3P_KSU_FORK=tiann O3P_O1_SHADOW=1
O3P_O1_SHADOW_UID=<manager uid> O3P_SHADOW_KO=<staged path>` on the analysed
kernels. In `armed_tail`, after the cred swap:

```text
if (O3P_O1_SHADOW) o3_shadow_prepare();     # 6 symbols; O3SHADOW_PREP got=6
ksu_try_load();                              # rewrites the CALL26 to `mov w0,#0`, clears its relocation; KSU_TP_NOP
if (shadow && ksu load failed) -> O3SHADOW_KSU_LOAD_FAIL
else if (o3_shadow_install() != 0) -> o3_ksu_rollback()   # O3SHADOW_ROLLBACK
```

Markers, in order:

| stage | marker |
|---|---|
| NOP applied | `KSU_TP_NOP n=1 off=0x...` |
| LKM loaded | `KSU_MODULE LIVE` |
| cfg prepared | `O3SHADOW_PREP got=6 uid=... table=... inv=... suid=... tp=... treg=... tunreg=...` |
| shim symbols | `O3SHADOW_SYM got=5 disp=... nr=... fd=... patch=... handler=...` |
| shim loaded | `O3SHADOW_LOAD rc=0 target_uid=...` |
| rollback | `O3SHADOW_ROLLBACK delete_module rc=... errno=...` |
| report | `/data/local/tmp/o3shadow_report.txt` (modules / enforce / uptime) |

## cfg v3 contract

`struct o3_shadow_cfg` is `aligned(8)` in the shim's `.data`, 17 fields,
**0x78 bytes**:

| offset | field | meaning |
|---|---|---|
| `0x00` | `u32 magic` | `0x4f335348` (`"O3SH"`) |
| `0x04` | `u32 version` | `3` |
| `0x08` | `u32 target_uid` | manager uid (`O3P_O1_SHADOW_UID`) |
| `0x0c` | `u32 dispatcher_slot` | unused; the slot is read from `dispatcher_nr` |
| `0x10` | `u32 flags` | bit 0 = `O3_FLAG_INSTALL_FD` |
| `0x14` | `u32 reserved` | 0 |
| `0x18` | `u64 sys_call_table` | real `sys_call_table` |
| `0x20` | `u64 dispatcher` | KSU `ksu_syscall_dispatcher` |
| `0x28` | `u64 dispatcher_nr` | address of KSU `ksu_dispatcher_nr` (u32 slot) |
| `0x30` | `u64 install_fd` | KSU `ksu_install_fd` |
| `0x38` | `u64 ksu_patch_text` | KSU table-write mirror target |
| `0x40` | `u64 invoke_syscall` | redirect kprobe target |
| `0x48` | `u64 setresuid` | `__arm64_sys_setresuid` (fd delivery) |
| `0x50` | `u64 setprocattr` | `__arm64_sys_setprocattr` (reserved for the same path) |
| `0x58` | `u64 tracepoint_sys_enter` | `__tracepoint_sys_enter` |
| `0x60` | `u64 tp_register` | kernel `tracepoint_probe_register_prio` |
| `0x68` | `u64 tp_unregister` | kernel `tracepoint_probe_unregister` |
| `0x70` | `u64 ksu_sys_enter_handler` | KSU static `sys_enter` callback |

Required pointers (init refuses without them): `sys_call_table`, `dispatcher`,
`dispatcher_nr`, `invoke_syscall`, `ksu_sys_enter_handler`, `tp_register`,
`tracepoint_sys_enter`. `install_fd` / `setresuid` / `setprocattr` /
`ksu_patch_text` / `tp_unregister` are optional per flag/feature, but the
payload's `O3SHADOW_SYM` requires `ksu_install_fd` and `ksu_sys_enter_handler`
for the normal flow.

## Compatibility locks

- **Exact kernels only:** legacy
  `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`
  (`sha256 0d9917ca…`, `selinux_state 0xffffffc082958630`, 42,936,832 B) and
  current `6.18.21-android17-5-g284297031c53-abogki553682993-4k`
  (`sha256 1a971c83…`, `selinux_state 0xffffffc082959630`, 42,940,928 B). The
  app's `O1_KERNELS[]` match drives the opt-in; the payload also detects the
  release string. Any other O1 build gets the relaxed gate and the rootd
  fallback, never shadow mode.
- **tiann KernelSU v3.3.1 only:** the shim needs that LKM's symbols and its
  `.init.text` layout (the `CALL26` site at `+0x420`) plus the
  `ksu_patch_text` table-write behaviour. KernelSU-Next / SukiSU managers are
  not supported in this mode (the payload requests `O3P_KSU_FORK=tiann`).
- **469-entry table:** `o3_shadow[469]`; the slot is read from
  `ksu_dispatcher_nr` and rejected if 0 or `>= 469`.
- **cfg magic/version** reject a stale staging shim; `MODULE_VERSION "0.3.0"`.
- **The real table page is never written** — the shim only writes its own
  `.bss`, the hook registrations and the task_work for the manager fd.

## Failure modes and rollback

| failure | behaviour |
|---|---|
| shim asset missing / `SHADOW=0` app build | payload does not enter shadow mode; rootd path |
| prepared cfg misses a symbol | `O3SHADOW_PREP_FAIL`; rootd path |
| KSU LKM load fails | `O3SHADOW_KSU_LOAD_FAIL`; rootd path |
| KSU symbols missing (`O3SHADOW_SYM_MISSING`) | payload calls `o3_ksu_rollback()` (`O3SHADOW_ROLLBACK`), rootd path |
| `finit_module` rejects the shim | same rollback; check `dmesg` |
| the shim loads but a later step fails | shim's own init unwinds probes; `O3SHADOW_ROLLBACK` unloads the LKM |
| `-ENOSYS` after a partial failure | not expected: the handler is registered last and removed first; if seen, reboot and report |

`delete_module("kernelsu")` only works because the LKM was loaded by the
payload and the module is not in use; the report file records the state before
rollback.

## Test plan (all on owned hardware)

- **T0** stock boot: `getenforce` = Enforcing, no `kernelsu` in
  `/proc/modules`, baseline `uname -r`.
- **T1** shadow load on the **current** generation: expect `KSU_TP_NOP n=1
  off=0x420` → `KSU_MODULE LIVE` → `O3SHADOW_PREP got=6` →
  `O3SHADOW_SYM got=5` → `O3SHADOW_LOAD rc=0`; manager opens; `getenforce` =
  Enforcing; `insmod`/`rmmod`-free steady state; check `dmesg` for shim
  warnings. **Passed once** in the 2026-11-15 community run (see above); repeat
  it on more hardware to confirm.
- **T2** shadow load on the **legacy** generation: same markers with
  `base=0xffffffc082958630` / `SELWRITE target=0x…958629`.
- **T3** forced failure: remove `assets/o3ksu_shadow.ko` (or use `SHADOW=0`
  build) and confirm `O3SHADOW_ROLLBACK` → rootd fallback, no `-ENOSYS`, and a
  clean reboot.
- **T4** reboot/recovery: after T1/T2, reboot and confirm no root, no
  `kernelsu` module, Enforcing, and no leftover files.

Record raw logs, the kernel build string, and the APK `sha256`; see
[`../guides/TESTING_O1.en.md`](../guides/TESTING_O1.en.md) for the full report checklist.

## Artifacts and build

- Embedded `assets/o3ksu_shadow.ko`: `19,288 B`,
  `sha256 1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50`
  (carried unchanged from v3.3.7.2 through v4.4.0; see [`../evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md) for the original v3.3.7.2 tester evidence).
- Build (DDK `android17-6.18` kdir required):

  ```bash
  make -C /path/to/ddk/kdir/android17-6.18 M="$PWD/payload/shadow" \
       ARCH=arm64 CROSS_COMPILE=aarch64-linux-gnu- LLVM=1 LLVM_IAS=1 CC=clang modules
  llvm-strip --strip-debug payload/shadow/o3ksu_shadow.ko
  ```

  The app build copies the shim by default (`SHADOW=1`, `SHADOW_KO=…` override).

## Licensing / clean-room note

`payload/shadow/o3ksu_shadow.c` is original GPL-2.0 code written for this
project; it contains **no** third-party binary or source content. It links
against kernel and KernelSU symbols at runtime (kallsyms), like the LKM loader,
and is not derived from KernelSU sources. The bundled LKMs and manager APK
remain unmodified upstream GPL-3.0 (see [`../../NOTICE.en.md`](../../NOTICE.en.md)).

## Known issue fixed in v3.3.7.2: kCFI type ids

The first v3.3.7.x hardware build declared `tracepoint_probe_register_prio` and
`tracepoint_probe_unregister` with `void *` arguments. kCFI checks the type id of
every indirect call, and `void *` vs `struct tracepoint *` is a different type, so
the kernel raised `CFI failure at init_module` (`expected type: 0x5a76993b`) and
oopsed. The prototypes must be exactly:

```c
struct tracepoint;
typedef int (*o3_tp_reg_fn)(struct tracepoint *tp, void *probe, void *data, int prio);
typedef int (*o3_tp_unreg_fn)(struct tracepoint *tp, void *probe, void *data);
```

With that, the call-site id is `0x687e7b47`, which equals the kernel's
`tracepoint_probe_register_prio` entry hash on the analysed O1 builds (the
2026-11-15 run used the fixed 19,288 B shim, `sha256 1acab527…`). Do not
"simplify" these prototypes back to `void *`.

## Open items

1. **Hardware validation** (T1/T2 above) — T1 passed **once** on `jinghu` /
   OS4.0.5.0 (2026-11-15); the maintainer has not repeated it, and T2 (legacy
   generation), T3 (forced failure), T4 (reboot/recovery), `dijun`/`violin` and
   manager `su`/module operations remain open.
2. Per-image re-derivation if a third O1 generation appears: the `CALL26` site
   in the tiann LKM, `ksu_dispatcher_nr` slot/offset and the table size must be
   re-checked against the new image before enabling shadow mode.
3. KernelSU fork/version lock: only tiann v3.3.1 is supported; other LKMs need
   a new cfg symbol set and probably a different NOP site.
4. Long-session stability: kprobe + shadow table under load, and repeated
   unload/reload (`O3SHADOW_ROLLBACK` then retry) have not been exercised.
5. No concealment layer: both `kernelsu` and `o3ksu_shadow` appear in
   `/proc/modules`; this project does not hide them.
6. A future KernelSU version that changes `ksu_patch_text` behaviour will
   desynchronise the shadow copy; the mirror kprobe must be re-validated.
