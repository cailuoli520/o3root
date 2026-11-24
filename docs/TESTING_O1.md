# Testing the O1 (XRING) profile (v4.2.0)

> Chinese translation: [`TESTING_O1.zh-CN.md`](TESTING_O1.zh-CN.md) — a translation of this file; if the two disagree, this English file is authoritative.

The v4.2.0 **stable** APK (display name **Oxygen Root**) includes the O1
profile for Xiaomi `dijun` / `jinghu` / `violin` (XRING O1 SoC) and is the
tester build for O1. O1 devices have two analysed kernel generations. On the
two analysed kernels the app enables the **KernelSU shadow syscall-table mode**
(it loads a KernelSU-family LKM behind `o3ksu_shadow.ko`); on any other O1
build, or if the shim fails, it falls back to the v3.3.5 rootd-only path
(`O3P_NOKSU=1`, root from `@o3p_rootd`). v4.1.0 adds three things on top of
v4.0.1: the **Traditional / Adaptive** module-mode choice (Traditional is the
default tiann v3.3.1 path; Adaptive is experimental and picks tiann /
KernelSU-Next / SukiSU-Ultra / SukiSU-Nova from the installed manager after a
warning checkbox), a custom `.ko` accepted by the new `O1LkmValidator`
(OK/WARN/FAIL; FAIL can be forced), and the **status companion v4**
(`hide_self` + `filter_ksu`, loaded before KernelSU). v4.1.2 fixes the
app-side O1 custom-`.ko` picker (the shadow flow now reaches the validator
instead of a stale "not supported" interception). v4.2.0 adds the optional
wacom chain, hardware-verified on `yingtian` only. On the analysed O1 current
kernel (`g284297031c53`) the app shows its toggle behind an **extra O1
warning** — the profile is static-calibrated (O1 symbols, struct offsets
cross-checked) but **has never run on O1 hardware**; legacy OS4.0.0.x keeps it
hidden. Otherwise the O1 flow is unchanged. The shared reclaim stage
and the `SAFE_ABORT` configuration are unchanged from v3.3.7.4. **Neither the
Adaptive mode nor the custom-`.ko` path has run on O1 hardware yet** — default
to Traditional when testing.

> **Read this first:** the Traditional shadow path has **one community run** —
> on `jinghu` / OS4.0.5.0 (2026-11-15, v3.3.7.2): SELinux Enforcing and the
> KernelSU manager showed the LKM working. The maintainer has **not**
> independently repeated it; `dijun` / `violin`, the legacy generation, a
> reboot-retest and manager `su` / authorization / module operations are
> untested. v4.1.0's Adaptive module mode and custom-`.ko` path (app-side picker
> fixed in v4.1.2, unchanged in v4.2.0) have **no** O1
> hardware run, and the status companion's measurements (v4.1.0 8→6; v4.1.1
> 6 = clean-boot baseline) are on `yingtian`
> (OS4.0.21), not O1. Do not present any O1 result as verified. The other O1
> hardware evidence is one community report on the legacy generation and the
> rootd-only path (`jinghu` / OS4.0.0.16, two clean boots). Treat every run as a
> potential panic/boot-loop and only test devices you own and can recover.

## Verification status

| path | kernels | status |
|---|---|---|
| **Shadow mode** — Traditional (default: KernelSU LKM + `o3ksu_shadow.ko`) | the two analysed kernels only | **community-tested once** (`jinghu` / OS4.0.5.0, 2026-11-15, v3.3.7.2: Enforcing, manager shows the LKM working); maintainer has not repeated it; legacy generation untested — see `evidence/o1-shadow-success-2026-11-15/` |
| **Shadow mode** — Adaptive (fork picked from the installed manager) | the two analysed kernels only | **no O1 hardware run** (experimental; Traditional is the default) |
| **Shadow mode** — custom `.ko` (`O1LkmValidator`) | the two analysed kernels only | **no O1 hardware run** (validator checked offline only) |
| **Status companion v4** (`hide_self` + `filter_ksu`) | staged on every run | maintainer-measured on `yingtian` / OS4.0.21 only (check-Eros **8 → 6**, `o3selhide` absent from `/proc/modules` and `/sys/module`); **no O1 run** |
| **Rootd-only fallback** (`O3P_NOKSU=1`, `@o3p_rootd`) | any accepted O1 build | legacy generation: community-tested **once** (`jinghu` / OS4.0.0.16, two clean boots, `uid=0` + `@o3p_rootd` in under 10 s); current generation: **no hardware run** |
| v4.1.0 / v4.1.1 / v4.1.2 | both | v4.1.0 added Traditional/Adaptive module modes, the `O1LkmValidator` custom-`.ko` path and companion v4; v4.1.1 changed only the companion asset; v4.1.2 fixed the app-side O1 `.ko` picker — **no new O1 hardware run** for any of them |
| v4.2.0 (optional wacom chain) | both | O1 flow unchanged; the wacom toggle appears only on the analysed O1 current kernel behind an extra warning (static profile, **no O1 hardware run**); legacy O1 hides it |
| v4.0.0.0 / v4.0.1 | both | v4.0.0.0 payload byte-identical to v3.3.7.4; v4.0.1 added the status-only companion (payload sizes unchanged) — **no new O1 run** for either |
| v3.3.7.4 (reclaim v2 + Oxygen Root UI) | both | O1 flow unchanged; the new reclaim stage (`SAFE_ABORT` / `BAD_OFFSET_REPAIR`) has **no O1 hardware run**; the 8/10 cold-boot measurement is yingtian-only |
| v3.3.6 (both O1 `selinux_state` constants, no shadow) | both | static analysis only; not run as its own build — its fix is carried by v3.3.7.2 and later releases, and was exercised by the 2026-11-15 run |
| v3.3.5 and older (incl. `v3.3.5-o1-test`) | — | **fail on OS4.0.5.0 / OS4.0.6.0** (legacy constant only) |

The maintainer has **not** independently verified any O1 result, `dijun` /
`violin` remain untested, the relaxed gate (an O1 build outside the two analysed
kernels) has never run, and the Traditional shadow path has one community run
only (no second cold boot, no reboot-retest); the v4.1.0 Adaptive/custom-`.ko`
paths (app-side picker fixed in v4.1.2, unchanged in v4.2.0) and the status
companion have no O1 run at all.

## First hardware run (2026-11-15)

The shadow path has been run once, on community hardware: Xiaomi Pad 7 Ultra
(`jinghu`, model 25032RP42C), HyperOS `OS4.0.5.0.XOXCNXM` (Android 17),
kernel `6.18.21-android17-5-g284297031c53-abogki553682993-4k` (current
generation), app v3.3.7.2 / versionCode 31. The run ended with SELinux
**Enforcing**, KernelSU manager v3.3.1 (32680-5) reporting 工作中 [越狱模式] /
LKM, and the final app line
`✔ O1 影子模式成功：KernelSU LKM 工作中，@o3p_rootd 常驻；正在打开 KernelSU 管理器…`.
One run only — the maintainer has not repeated it, and there was no
reboot-retest, no manager `su`/authorization/module-install test and no second
cold boot. Evidence (screenshots + transcribed log):
[`evidence/o1-shadow-success-2026-11-15/`](evidence/o1-shadow-success-2026-11-15/README.md).
Treat this as one data point, not as verification.

## Why v3.3.5 and older fail on the new OTA generation

v3.3.5 and `v3.3.5-o1-test` embed only the **legacy** O1 `selinux_state`
constant (`0xffffffc082958630`). Testers reported that on OS4.0.5.0 / OS4.0.6.0
the 8-byte stage-0 write at that address lands inside `selinux_avc` instead of
clearing `enforcing`, so the run fails. v3.3.6 fixed the constants (it carries
both and selects one from the kernel release string); v3.3.7.3 kept that fix and
added shadow mode, and v3.3.7.4, v4.0.1, v4.1.0, v4.1.1, v4.1.2 and v4.2.0
keep the same Traditional O1 behaviour (v4.1.2 additionally fixes the app-side
custom-`.ko` picker). Use **v4.2.0** for both generations; do not test with
v3.3.5-o1-test on the new OTAs.

## Two O1 kernel generations

| generation | kernel release string | image | `selinux_state` | verification |
|---|---|---|---|---|
| legacy OS4.0.0.x | `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` | 42,936,832 B, `sha256 0d9917ca00657798e258889e258931b8b1fb0b2bbb8c0ad90e8c89ce517da0ac` | `0xffffffc082958630` | rootd path community-tested once (`jinghu` / OS4.0.0.16); shadow mode untested |
| current OS4.0.5.0 / OS4.0.6.0 | `6.18.21-android17-5-g284297031c53-abogki553682993-4k` | 42,940,928 B, `sha256 1a971c836ff10b7f237adb01e2a0e30bfe72e43fb4fe7f460e7a9ad8067c267d` | `0xffffffc082959630` | shadow mode community-tested once (`jinghu` / OS4.0.5.0, 2026-11-15); rootd path not hardware-tested |

Both are `6.18.21-android17` images; `init_user_ns` is identical
(`0xffffffc0826d10d8`), only `selinux_state` moved. The legacy build is the one
in the single community report; the current build is the new OTA generation.
Check yours on the device with `uname -r`.

## What v3.3.7.4 changed on O1 (carried into v4.1.0/v4.1.1/v4.1.2/v4.2.0)

v4.2.0 keeps this section's flow; v4.1.0 added the module-mode/custom-`.ko`
options and the status companion on top and rebuilt the payload for that
plumbing (see "Payload" below), v4.1.1 changed only the companion, v4.1.2 fixed
the app-side custom-`.ko` picker and v4.2.0 adds the optional wacom chain, hardware-verified only on `yingtian`
(O1 current: shown behind an extra warning, static profile; legacy O1: hidden),
so the shared reclaim stage and the O1 flow are
unchanged.

The O1 shadow flow and the rootd fallback are the **same as v3.3.7.3**; only the
shared reclaim stage and the app UI moved in v3.3.7.4. The shadow flow (analysed kernels)
is unchanged:

- **Shadow mode** (analysed kernels): the app runs the payload with
  `O3P_SELINUX_PROFILE=o1 O3P_O1_SHADOW=1 O3P_O1_SHADOW_UID=<manager uid>
  O3P_SHADOW_KO=<staged path>`, plus the fork: **Traditional** (default) sets
  `O3P_KSU_FORK=tiann` and requires the tiann KernelSU manager (the app installs
  the bundled manager APK if it is missing); **Adaptive** passes the fork that
  matches the installed manager; a custom `.ko` goes through `O1LkmValidator`
  first. The payload:
  1. neutralises two `CALL26` calls in the stock tiann v3.3.1 LKM's in-memory
     copy — its `sys_enter` registration (the `CALL26` at `.init.text+0x420`)
     and its own late-load `setenforce(true)` (`.init.text+0x148`) — the
     committed LKM file is unchanged;
  2. loads the LKM;
  3. loads `o3ksu_shadow.ko`, which copies the 469-entry `sys_call_table` into
     module memory, puts KSU's dispatcher in the `ksu_dispatcher_nr` slot,
     redirects `invoke_syscall` through a kprobe, and only then registers KSU's
     static `sys_enter` handler via
     `tracepoint_probe_register_prio(…, INT_MIN)`. The real `sys_call_table`
     page is never written, so there is no `-ENOSYS` window;
  4. on any shim failure, calls `delete_module("kernelsu")`
     (`O3SHADOW_ROLLBACK`) and continues on the rootd fallback.
  The status companion (if staged) is loaded with `finit_module` **before** the
  KernelSU steps, so `COMPANION load rc=0 …` plus `o3selhide:` lines appear
  before `KSU_TP_NOP` / `KSU_MODULE LIVE`. On success the manager opens, the LKM
  is `Live`, and SELinux ends **Enforcing**.
- **Rootd-only fallback** (any other O1 build, missing shim asset, or a shadow
  failure): `O3P_NOKSU=1`, no LKM, root only from `@o3p_rootd`, no manager, no
  `/system/bin/su`, SELinux **Permissive**, custom `.ko` rejected.
- **Unchanged:** the v3.3.6 gate (both analysed kernels exact; other
  `6.18.21-android17…-4k` builds accepted in relaxed mode), the dual
  `selinux_state` selection, the exploit logic and the rootd protocol.
- **New in v3.3.7.4 — reclaim v2 (shared exploit stage):** the reclaim phase is
  a multi-round engine (`O3P_ROUNDS`, `O3P_ROUNDMS`, `O3P_CHURN_ROUND`) with
  the pipe engine behind `BAD_OFFSET_REPAIR`, and an unverified reap now ends
  in **`SAFE_ABORT`** instead of a possible panic. On O1 this changes the
  timing/reclaim behaviour of the shared stage (O1's older
  `posix_cpu_timer_del` may still make the race behave differently), so expect
  the two documented non-failure outcomes:
  `BAD_OFFSET_REPAIR … -> pipe coverage` (attempt switched to the pipe engine)
  and `SAFE_ABORT reason=… zombie=1 reboot_required=1` (zombie held until
  reboot; the app shows `重启设备后重试` and blocks runs until `boot_id`
  changes — one abnormal reboot may appear, expected). A held zombie is **not**
  failure-free if the payload is killed manually (init's `wait4` can panic), so
  let the reboot sequence complete.
- **Four-fork container:** the fourth bundled LKM (SukiSU-Nova) and its
  manager-package selection apply to the regular yingtian/lhasa flow; on O1 the
  default Traditional shadow path remains tiann-v3.3.1, the experimental
  Adaptive path can select another embedded fork (no O1 hardware run), and the
  fallback loads no LKM. The status companion is loaded before KSU and is not a
  fork.
- **Payload:** v4.1.0 rebuilt it for the companion staging and the O1
  fork-selection plumbing; v4.1.1 and v4.1.2 kept that binary, and v4.2.0
  rebuilds the same default-chain source: `libo3p.so` 2,135,876 B (`sha256
  59b396a8…`), `o3p.bin` 97,152 B (`sha256 00cea326…`). v4.1.0/v4.1.1/v4.1.2
  had `libo3p.so` 2,134,284 B (`sha256 4af538d9…`) / `o3p.bin` 95,560 B
  (`sha256 d565ac11…`); v4.0.1 had the same sizes for the status-only
  companion; v3.3.7.4/v4.0.0.0 had `libo3p.so` 2,132,836 B (`sha256
  9f174f12…`) / `o3p.bin` 94,112 B (`sha256 fb296b0c…`). The APK also embeds
  `assets/o3ksu_shadow.ko` (19,288 B, `sha256 1acab527…`, unchanged) and
  `assets/o3selhide.ko` (224,496 B, `sha256 4c6eb682…`, companion v4 with the
  v4.1.1 access-seqno rewrite).
- **App:** the display name is **Oxygen Root**; the header shows marketing name
  + codename + Android version, the support line and the kernel line, the
  LogBox has the display-only filter `日志: 全部 / 重要 / 关键`, `导出日志`
  opens the system share sheet, and a `SAFE_ABORT` sets the button to
  `重启设备后重试`. These are display changes and add no O1 risk.

## Static compatibility (v4.2.0)

v4.2.0 does not change the O1 flow: v4.1.1 changed only the companion asset,
v4.1.2 fixed the app-side O1 `.ko` picker, and v4.2.0 adds the optional wacom
chain as a default-off branch: on the O1 current kernel it is shown behind an
**extra warning** (static-calibrated profile, never run on O1 hardware) and on
legacy O1 it stays hidden. The app-side O1 gates, the default-chain payload
and the device matrix are otherwise identical to v4.1.0 (which kept the
v4.0.0.0 / v3.3.7.4 gates), so the risk profile does not change. On this
guide's scope:

- **O1** (`dijun` / `jinghu` / `violin`): only the two analysed kernels (legacy
  `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` and current
  `6.18.21-android17-5-g284297031c53-abogki553682993-4k`) enable shadow mode.
  v4.2.0 keeps v4.1.0's default **Traditional** (tiann; v4.1.2 fixed the
  custom-`.ko` picker) and its experimental **Adaptive**/custom `.ko` path;
  they are not O1-hardware-verified. `jinghu` / OS4.0.5.0 has
  one community run (2026-11-15); the maintainer has not independently verified
  O1. Any other `6.18.21-android17…-4k` kernel on an O1 codename falls back to
  the rootd-only "loose" profile (no KernelSU, SELinux may stay Permissive,
  best-effort offsets) — documented risk, not a v4 regression.
- **Anything else** (e.g. OS3 / `6.6` kernels) is rejected by the firmware gate
  before the payload runs.

The O3 side is unchanged too: the yingtian gate requires the kernel exactly
`6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`, and OS4.0.16 / 4.0.19 /
4.0.21 all ship that same kernel blob (`sha256 cde87cd7…`) — all three are
supported and OS4.0.21 is the maintainer-tested one. lhasa (OS4.0.26.0) has the
same kernel blob and version string, so the gate passes and every static offset
applies; it is not device-tested (unchanged claim).

## Why the LKM used to be skipped

The O1 kernel's `sys_call_table` page is mapped read-only and protected by the
EL2 hypervisor, so KernelSU's table patch cannot land; the dispatcher slot stays
`__arm64_sys_ni_syscall`, KSU's `sys_enter` host handler then returns `-ENOSYS`
for everything, and the device is effectively unusable until reboot. The first
O1 run (`v3.3.4-o1-test`) showed this, so v3.3.5 skipped the LKM entirely on
O1. v3.3.7.2+ avoids the window (v3.3.7.4, v4.0.1, v4.1.0, v4.1.1, v4.1.2 and
v4.2.0 keep the same Traditional flow): KSU's handler is
not registered until the shadow table is live, so a failure rolls back cleanly to
the rootd path.

## Requirements

- An owned O1 device (`dijun` / `jinghu` / `violin`) that you can reboot and
  recover; bootloader/AVB state must be the stock one (the chain does not touch
  partitions).
- **Shizuku in shell mode** (`uid=2000`, `u:r:shell:s0`); for the Traditional
  shadow path the tiann KernelSU manager package `me.weishu.kernelsu` (the app
  can install the bundled manager APK); the Adaptive path expects the fork it
  will load.
- The v4.2.0 stable APK: `release/o3root2-v4.2.0.apk`, 14,661,512 B,
  `sha256 a7e9746acd94303e4c98bfa8d6e87630247f0140db8e0b2b66e0b0fa2d5e3f85`,
  versionCode 40200.
- **Manager/fork note (v4.1.0; unchanged in v4.1.1/v4.1.2/v4.2.0):** the APK bundles four KernelSU-family LKMs
  (tiann, KernelSU-Next, legacy SukiSU-Ultra, SukiSU-Nova). The default
  **Traditional** O1 shadow path uses **tiann v3.3.1** only (this guide); the
  experimental **Adaptive** mode can select another embedded fork from the
  installed manager, but has no O1 hardware run, and the regular O1 fallback
  loads no LKM at all. The Nova manager requires kernel UAPI 6 and is
  incompatible with the legacy Ultra LKM (UAPI 5); that pairing explains why
  the stable APK carries both.
- Android 17 note: Shizuku 13.5.4 crashes on Android 17
  (`AbstractMethodError: IProcessObserver.onProcessStarted`). O1 testers need a
  patched/working Shizuku server; we do not ship or fix Shizuku.

## Install and run

1. Check Shizuku is running in shell mode:

   ```sh
   adb shell 'ps -A -o UID,LABEL,ARGS | grep shizuku_plus_server'
   # 2000  u:r:shell:s0  ...shizuku_plus_server
   ```

2. Install and verify the APK:

   ```sh
   adb install -r release/o3root2-v4.2.0.apk
   adb shell dumpsys package o3.st.root1 | grep -E 'versionCode|versionName'
   # versionCode=40200  versionName=4.2.0
   sha256sum release/o3root2-v4.2.0.apk   # a7e9746a…528b38
   ```

   Older builds install straight over: v4.1.2 is 40102, v4.1.1 is 40101,
   v4.1.0 is 40100, v4.0.1 is code 40001, v4.0.0.0 is 40000, v3.3.5 is 25,
   v3.3.6 is 28, v3.3.7.2 is 31, v3.3.7.3 is 32 and v3.3.7.4 is 33 (all lower
   than 40200, so `adb install -r` over them is a normal upgrade); a locally
   built `4.2.0-o1-test` (code 40201) installs over 40200 but must be
   uninstalled before installing the release APK again.
   `release/o3root2-v3.3.5.apk` remains available if you need to reproduce the
   old failure on purpose.

3. Open the app, grant the Shizuku permission and accept the **two-step O1
   warning** (risk dialog, then the checkbox that enables 开始提权). Nothing
   starts before both are accepted. On the analysed kernels the warning states
   that shadow mode is used and that O1 support is community-tested only /
   statically analysed. The O1 module-mode row then shows **Traditional**
   (default) or, if enabled through its warning dialog plus checkbox,
   **Adaptive**; a custom `.ko` picked in shadow mode is first run through
   `O1LkmValidator` (OK/WARN/FAIL, with a forced-try option for FAIL).
4. Press **开始提权 / Continue** and wait 20–120 s. `VERDICT NO_RECLAIM` may
   repeat early on — the race is probabilistic; press again (1–6 attempts is
   typical), reboot only if it stops progressing. If the run stops with
   `SAFE_ABORT reason=… zombie=1 reboot_required=1`, do **not** press again:
   reboot the device (the app switches the button to `重启设备后重试` and blocks
   runs until `boot_id` changes; one abnormal reboot may appear while
   rebooting, expected). `BAD_OFFSET_REPAIR … -> pipe coverage` is an automatic
   engine switch within the same attempt, not a failure.
5. Watch the gate and path in the app log:
   - analysed kernel → `固件门禁通过（O1 影子模式：<dev> / <kernel>)`;
   - any other `6.18.21-android17…-4k` build → `固件门禁通过（O1 宽松模式：…)`
     (shadow mode is **not** used — rootd fallback only);
   - anything else → `固件门禁未通过` (do not proceed).
6. With root, verify without relying on the app console (the stable build has
   none). `@o3p_rootd` accepts `uid 0`/`2000` and one command per connection,
   so the app's staged payload client works from `adb shell`:

   ```sh
   adb shell 'ls /data/local/tmp/o3p_*.bin'
   adb shell '/data/local/tmp/o3p_<millis>.bin --shell "id; echo ---; getenforce"'
   ```

   In shadow mode the KernelSU manager should also open on success; in the
   fallback there is no manager and no `/system/bin/su`.

## Expected log: shadow mode (analysed kernels)

Numbered order (the app LogBox prefixes stage lines):

```text
SELINUX_PROFILE kernel=6.18.21-android17-5-g284297031c53-abogki553682993-4k base=0xffffffc082959630 src=env
固件门禁通过（O1 影子模式：jinghu / 6.18.21-android17-5-g284297031c53-abogki553682993-4k）
... exploit stages: RECLAIM / RB write / CREDPTR ...
SELWRITE target=0xffffffc082959629 want=0x0 val=0x0 SEL_OK state=0x0
ENFORCE:[0]
KALLSYMS_PATCH found=4 missing=0
O3SHADOW_PREP got=6 uid=<manager uid> table=... inv=... suid=... tp=... treg=... tunreg=...
KSU_TP_NOP n=1 off=0x22420
KSU_SE_NOP n=1 off=0x22148
KSU_MODULE LIVE
O3SHADOW_SYM got=5 disp=... nr=... fd=... patch=... handler=...
O3SHADOW_CFG rc=0
O3SHADOW_FINIT done=1 status=0x0 rc=0 shim=1
O3SHADOW_LOAD rc=0 target_uid=<manager uid> shim=1
SELINUX_RESTORE rc=0 enforce=1
★ UIDNOW uid=0 euid=0 gid=0
ROOTD start pid=<pid> uid=0 euid=0 sock=@o3p_rootd
ROOTD_OUT:[uid=0(root) ...]
FULLROOT armed=1
payload exit=0
✔ O1 影子模式成功：KernelSU LKM 工作中，@o3p_rootd 常驻；正在打开 KernelSU 管理器…
```

`KSU_TP_NOP` / `KSU_SE_NOP` print the patched `CALL26` offsets; the exact value
depends on the in-memory LKM copy (the 2026-11-15 run printed `0x22420` and
`0x22148`) — `n=1` is the check that exactly one site was patched, and
`pattern_not_found` means the site moved. The lines above were the ones observed
in the 2026-11-15 run (see `evidence/o1-shadow-success-2026-11-15/`); timing and
attempt counts vary.

## Expected log: rootd fallback (other O1 builds / shim failure)

```text
SELINUX_PROFILE kernel=... base=0xffffffc082959630 src=env
固件门禁通过（O1 宽松模式：...）        # or 影子模式 followed by a rollback
SELWRITE target=0xffffffc082959629 want=0x0 val=0x0 SEL_OK state=0x0
ENFORCE:[0]
CREDPTR ... PTR_OK
★ UIDNOW uid=0 euid=0 gid=0
ROOTD start / ROOTD sock ready / FULLROOT armed=1
CLIENT ... / SHELL ...
```

End state: `getenforce` = `Permissive`, no KernelSU manager, no
`/system/bin/su`, root only through `@o3p_rootd`. If shadow mode was attempted,
the lines before the fallback show why:

```text
O3SHADOW_PREP_FAIL ...          # cfg symbols missing (unexpected LKM/hardening)
O3SHADOW_SYM_MISSING ...        # KSU symbol mismatch (not the stock tiann v3.3.1 LKM)
KSU_TP_NOP pattern_not_found    # CALL26 site moved — do not force shadow mode
O3SHADOW_ROLLBACK delete_module rc=... errno=...
```

The last one is the designed fallback: KernelSU was unloaded again, so there is
no `-ENOSYS` window and the run continues on rootd.

## Failure modes

| symptom | meaning / action |
|---|---|
| `固件门禁未通过` | kernel/fingerprint not accepted by this build — check `uname -r` and the device codename, or update the app/profile |
| `VERDICT NO_RECLAIM` repeated | race is probabilistic; retry (1–6 attempts typical), reboot if stuck |
| `SAFE_ABORT reason=… zombie=1 reboot_required=1` | v3.3.7.4 `SAFE_ABORT` contract in the shared reclaim stage (unchanged in v4.1.1/v4.1.2/v4.2.0): the payload refused to reap a task whose timer tree references a page it does not own. The zombie is held until reboot and the app blocks runs (`重启设备后重试`) until `boot_id` changes. Reboot, then retry — one abnormal reboot may appear, expected; do not kill the holding payload |
| `BAD_OFFSET_REPAIR … -> pipe coverage` | the forged node landed outside the skb window; that attempt switched to the pipe engine automatically. Not a failure |
| `O3SHADOW_PREP_FAIL` | shim cfg symbols were not found (unexpected LKM/hardening) — the run falls back to rootd; export the log |
| `O3SHADOW_SYM_MISSING` | KSU symbol mismatch (manager/LKM not the stock tiann v3.3.1) — install the tiann manager, do not use another fork in shadow mode |
| `KSU_TP_NOP pattern_not_found` | the in-memory `CALL26` site moved — shadow mode must not be forced; report the image hash |
| `O3SHADOW_LOAD rc!=0` (check `dmesg` for the shim's own error) | `finit_module` rejected; the payload rolls back and continues on rootd |
| `CFI failure at init_module` / `Oops - CFI` | stale shim (old 19,256 B build) — install the current release (v4.2.0; shim 19,288 B, type id `0x687e7b47`); the prototype must use `struct tracepoint *` |
| `O3SHADOW_ROLLBACK` | designed fallback after a shim failure; KernelSU unloaded, no `-ENOSYS` window; report the preceding `O3SHADOW_*` line |
| device returns `-ENOSYS` for everything | should not happen on v4.2.0 (same Traditional flow as v3.3.7.4/v4.0.1; handler is registered last and rollback unloads the LKM); reboot immediately and report |
| manager not opening in shadow mode | the app needs `me.weishu.kernelsu`; it installs the bundled manager APK if missing — accept the installer prompt |
| Shizuku restarted in root mode (`u:r:ksu:s0`) after a KSU grant | its bounded domain refuses to exec the payload — restart the Shizuku server in shell mode (or reboot) before retrying |
| network dead after the run | not expected on O1 (stage 0 keeps `policycap` clean); the fallback leaves SELinux Permissive, which is what this path has always done |
| Shizuku `AbstractMethodError` on Android 17 | use a patched/working Shizuku server; we do not ship or fix Shizuku |

## What to report

- Device codename (`dijun` / `jinghu` / `violin`), OTA build fingerprint, and
  `uname -r`; the O1 generation from the table above. If you have the image,
  its `sha256` (`tools/` can extract it from the OTA).
- APK `sha256` (or at least versionCode 40200 / v4.2.0), manager package/version
  (`me.weishu.kernelsu`), the O1 module mode used (Traditional / Adaptive /
  custom `.ko` after `O1LkmValidator`), and Shizuku version.
- The full app log — **Export log** writes
  `Android/data/o3.st.root1/files/o3root-log-*.log` (v3.3.7.4+ can also share it
  through the system share sheet); also
  `/data/local/tmp/o3shadow_report.txt` on a shadow attempt, `dmesg` around the
  insmod, `/proc/modules`, `getenforce`, `id`, and the rootd `--shell` output.
- Which shape the run took (shadow success / `O3SHADOW_ROLLBACK` fallback /
  relaxed-gate fallback / `SAFE_ABORT`) and the end SELinux state; whether the
  next reboot was clean.
- Do **not** include device serials, account names or other personal data.

## Rollback

A reboot removes root, KernelSU, the shim and the status companion (nothing
persists, no partition is touched). Optional cleanup:

```sh
adb shell 'su -c "rm -f /data/local/tmp/o3p* /data/local/tmp/o3p_safe_abort /data/local/tmp/o3ksu_shadow.ko /data/local/tmp/o3selhide.ko /data/local/tmp/o3shadow_report.txt"' 2>/dev/null \
  || adb shell 'rm -f /data/local/tmp/o3p* /data/local/tmp/o3p_safe_abort /data/local/tmp/o3ksu_shadow.ko /data/local/tmp/o3selhide.ko /data/local/tmp/o3shadow_report.txt'
adb uninstall o3.st.root1
```

Uninstall the KernelSU manager you installed for shadow mode (or reboot: the
LKM is gone, the manager is a normal app). If the fallback left SELinux
Permissive, reboot to restore Enforcing.

## Known risks and limits

- **One community run only.** The kprobe redirect, the 469-entry table copy,
  the deferred `sys_enter` registration and the in-memory LKM NOP have run once
  on `jinghu` / OS4.0.5.0 (2026-11-15). The maintainer has not repeated it: the
  legacy generation, `dijun` / `violin`, reboot-retest and manager
  `su`/module operations are untested, and a bug can still panic the kernel.
  Always keep a recovery path (reboot; nothing is persistent).
- **Exact kernels only.** Shadow mode is limited to the two analysed release
  strings; other `6.18.21-android17…-4k` builds take the relaxed gate and the
  rootd fallback, and a shifted static can make even that path write the wrong
  page.
- **Traditional tiann KernelSU v3.3.1 by default.** The shim depends on that
  LKM's `ksu_syscall_dispatcher` / `ksu_dispatcher_nr` / `ksu_install_fd` /
  `ksu_patch_text` / `ksu_sys_enter_handler` symbols and its table-write
  behaviour; other forks or a different LKM break the Traditional shadow path
  (and trigger the rollback). v4.1.0's **Adaptive** mode (unchanged in
  v4.1.1/v4.1.2/v4.2.0) deliberately loads a
  different bundled fork when the installed manager is not tiann, and a custom
  `.ko` is accepted only after `O1LkmValidator` — **neither path has an O1
  hardware run yet**, so treat a failure there as unmeasured rather than a
  confirmed regression.
- **Status companion limits.** `hide_self` hides the module from
  `/proc/modules` and `/sys/module`, and `filter_ksu` only rewrites
  `context`/`access` writes from app uids ≥ 10000 that contain "ksu"; the fake
  is still status-only, and the module must be loaded before KernelSU. The
  maintainer's check-Eros 8 → 6 measurement is on `yingtian` / OS4.0.21 — no O1
  device has run the companion v4 yet.
- **UAF timing:** O1's `posix_cpu_timer_del` is the older implementation, so
  the reclaim race may behave differently from yingtian; expect more
  `VERDICT NO_RECLAIM` retries. The reclaim-v2 multi-round/pipe engine and
  `SAFE_ABORT` (v3.3.7.4, unchanged in v4.1.1/v4.1.2/v4.2.0) apply to this shared stage,
  and the 8/10 cold-boot measurement is **yingtian-only** — it says nothing about O1 reclaim rates.
- **`SAFE_ABORT` is a barrier, not failure-free:** if the holding payload is
  killed manually (reboot command/OOM) init's `wait4` can hit the broken timer
  tree and panic. Let the app's reboot-required flow finish; do not claim the
  failure path is always safe.
- **No console in the stable build:** use the rootd `--shell` client shown
  above; do not expect the test-build console.
- The single legacy community report covered the **rootd path only** and the
  maintainer has not reproduced it; the current generation and the Traditional
  shadow path have one community run (2026-11-15). v4.2.0 keeps that status —
  the Traditional flow, reclaim stage and v4.1.0 options are unchanged (v4.1.1
  changed only the companion, v4.1.2 only the app-side `.ko` picker, and v4.2.0
  only adds the default-off wacom chain outside O1) — never call O1 KernelSU or
  shadow mode verified.
