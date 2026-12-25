# Testing the O1 (XRING) profile (v4.4.4)

> Chinese primary: [`TESTING_O1.md`](TESTING_O1.md). If the two versions differ, the Chinese primary document is authoritative.

The **v4.4.4** stable APK (display name **Oxygen Root**, package `o3.st.root1`, versionCode `40404`) includes the O1 profile for Xiaomi `dijun` / `jinghu` / `violin` (XRING O1 SoC) and serves as the tester build for O1. No separate test APK is needed, and stable builds ship no hidden root console (see [`../tech/O1_KERNELSU_SHADOW.en.md`](../tech/O1_KERNELSU_SHADOW.en.md) for shadow-table internals).

> **v4.4.4 summary:**
> - **Bundled `tiann/KernelSU` reverted to `v3.3.1 (32680)`:** fixes the upstream `tiann/KernelSU#4093` O1 panic / Xiaomi 18 Fold soft-reboot regression introduced by `v3.3.2` in `v4.4.2`, restoring the exact `v4.4.1` O1 shadow LKM baseline. If upgrading from `v4.4.2` with `v3.3.2 (32767)` manager installed, uninstall `v3.3.2` first and install the bundled `v3.3.1` manager.
> - On the two analysed O1 kernels the app enables **KernelSU shadow syscall-table mode** (Traditional tiann v3.3.1 default, experimental Adaptive, or `O1LkmValidator` custom `.ko`); other same-series builds or a shim rollback (`O3SHADOW_ROLLBACK`) fall back to `O3P_NOKSU=1` + `@o3p_rootd` (Permissive, no manager).
> - **Wacom chain disabled on O1 shadow mode (since v4.3.3):** O1 shadow mode explicitly disables the Experimental Wacom kernel chain toggle (explaining why on tap and ignoring any saved `wacom_chain` preference); v4.4.3's user-visible companion toggle stays locked OFF (`enable_lsp=0`) on O1.
> - **v4.3.3–v4.4.4 status & diagnostics:** the 5-row status card reports `影子表已加载` / `影子表未加载`, `StateProbe` checks `@o3p_rootd` in `/proc/net/unix`, granting Shizuku permission refreshes state only (tap again to run), and **诊断包** bundles logs plus `o3shadow_report.txt` for sharing.
> - **Verification limits:** only two early community runs exist (`jinghu` / OS4.0.5.0 shadow once; `jinghu` / OS4.0.0.16 rootd once), **not** repeated by the maintainer; Adaptive mode, custom `.ko`, `dijun`/`violin`, and reboot-retest remain untested.

## Verification status

| path | kernels | status |
|---|---|---|
| **Shadow mode** — Traditional (default: KernelSU LKM + `o3ksu_shadow.ko`) | two analysed kernels only | **community-tested once** (`jinghu` / OS4.0.5.0, 2026-11-15: Enforcing, manager shows LKM working — [`../evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md)); not maintainer-repeated; legacy generation untested |
| **Shadow mode** — Adaptive / custom `.ko` (`O1LkmValidator`) | two analysed kernels only | **no O1 hardware run** (experimental; picker fixed in v4.1.2; Traditional stays default) |
| **Status companion** (`o3selhide.ko`, v4.4.3, 262,304 B, `7a98a707…`) | staged on every run | locked `enable_lsp=0` on O1 (status fake + access seqno + filter + `ksu`/`ksu_file` label normalization + self-hide); Duck/Maple/check-Eros runs were on `yingtian`, **not O1** |
| **Optional Wacom chain** | O1 shadow | **Disabled since v4.3.3** (unsupported on O1 shadow; ignored) |
| **Rootd-only fallback** (`O3P_NOKSU=1`, `@o3p_rootd`) | any accepted O1 build | legacy: community-tested once (`jinghu` / OS4.0.0.16); current / `dijun` / `violin` / relaxed gate: **no hardware run** |
| v3.3.5 and older / v4.4.2 | — | v3.3.5 fails on OS4.0.5.0 / 4.0.6.0; v4.4.2 carries KSU v3.3.2 (`#4093` panic risk); use **v4.4.4** |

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
[`../evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md).
Treat this as one data point, not as verification.

## Why v3.3.5 and older fail on the new OTA generation

v3.3.5 and `v3.3.5-o1-test` embed only the **legacy** O1 `selinux_state`
constant (`0xffffffc082958630`). Testers reported that on OS4.0.5.0 / OS4.0.6.0
the 8-byte stage-0 write at that address lands inside `selinux_avc` instead of
clearing `enforcing`, so the run fails. v3.3.6+ carries both constants and selects
from `uname().release`; use **v4.4.4** for both generations.

## Two O1 kernel generations

| generation | kernel release string | image | `selinux_state` | verification |
|---|---|---|---|---|
| legacy OS4.0.0.x | `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` | 42,936,832 B, `sha256 0d9917ca00657798e258889e258931b8b1fb0b2bbb8c0ad90e8c89ce517da0ac` | `0xffffffc082958630` | rootd path community-tested once (`jinghu` / OS4.0.0.16); shadow mode untested |
| current OS4.0.5.0 / OS4.0.6.0 | `6.18.21-android17-5-g284297031c53-abogki553682993-4k` | 42,940,928 B, `sha256 1a971c836ff10b7f237adb01e2a0e30bfe72e43fb4fe7f460e7a9ad8067c267d` | `0xffffffc082959630` | shadow mode community-tested once (`jinghu` / OS4.0.5.0, 2026-11-15); rootd path not hardware-tested |

Both are `6.18.21-android17` images; `init_user_ns` is identical
(`0xffffffc0826d10d8`), only `selinux_state` moved. The legacy build is the one
in the single community report; the current build is the new OTA generation.
Check yours on the device with `uname -r`.

## O1 shadow flow & runtime components (v4.4.4)

The Traditional/Adaptive shadow flow and `@o3p_rootd` fallback stay unchanged: on analysed O1 kernels, the payload runs with `O3P_O1_SHADOW=1` (Wacom disabled since v4.3.3), loads the status companion (`o3selhide.ko`, `262,304 B`, `7a98a707…`, locked `enable_lsp=0` on O1) before KSU, patches two `CALL26` sites in the in-memory LKM copy, loads `o3ksu_shadow.ko` (`19,288 B`, `1acab527…`), and restores Enforcing (`SELINUX_RESTORE rc=0 enforce=1`). Reclaim v2 (`libo3p.so`, `2,137,860 B`, `f164cca6…`, reverted to KernelSU v3.3.1) applies unchanged.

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
- **Payload (v4.4.4 baseline):** `libo3p.so` `2,137,860 B` (`sha256 f164cca6…`), `assets/o3ksu_shadow.ko` (`19,288 B`, `sha256 1acab527…`), and `assets/o3selhide.ko` (`262,304 B`, `sha256 7a98a707…`).

## Static compatibility (v4.4.4)

The v4.4.4 release keeps the O1 gates and Traditional/Adaptive shadow logic identical (O1 shadow disables the Wacom toggle since v4.3.3; bundled tiann LKM reverted to `v3.3.1`, bit-identical to `v4.4.1`, with O1 symbols & `CALL26` verified statically):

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
- The **v4.4.4** stable APK: `release/o3root2-v4.4.4.apk`, 14,702,472 B,
  `sha256 c99d215a64fd0c4ee344192b9e8758204b7c214f248c0a8eb8091a4c46ada58b`,
  versionCode `40404`.
- **Manager/fork note:** the APK bundles four KernelSU-family LKMs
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
   adb install --no-incremental -r release/o3root2-v4.4.4.apk
   adb shell dumpsys package o3.st.root1 | grep -E 'versionCode|versionName'
   # versionCode=40404  versionName=4.4.4
   sha256sum release/o3root2-v4.4.4.apk   # c99d215a…da58b
   ```

   versionCode `40404` upgrades in place over all older official builds; a locally
   built `4.4.4-o1-test` (code `40404`) must be uninstalled before returning to release.
   If upgrading from `v4.4.2` with the `v3.3.2 (32767)` manager installed, uninstall `v3.3.2` first and install the bundled `v3.3.1 (32680)` manager via Oxygen Root.

3. Open **Oxygen Root**, grant the Shizuku permission (granting refreshes status only — **tap the button again** to start), and accept the **two-step O1 warning** (risk dialog, then the checkbox that enables 开始提权). Notice that the Wacom toggle is disabled on O1 shadow mode. The O1 module-mode row shows **Traditional** (default) or **Adaptive**; custom `.ko` goes through `O1LkmValidator`.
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
in the 2026-11-15 run (see [`../evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md)); timing and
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
| `SAFE_ABORT reason=… zombie=1 reboot_required=1` | Reclaim-v2 safety stop (carried since v3.3.7.4): the payload refused to reap a task whose timer tree references an unowned page and holds the zombie until reboot (`重启设备后重试`). Reboot, then retry; do not kill the holding payload |
| `BAD_OFFSET_REPAIR … -> pipe coverage` | the forged node landed outside the skb window; that attempt switched to the pipe engine automatically. Not a failure |
| `O3SHADOW_PREP_FAIL` | shim cfg symbols were not found (unexpected LKM/hardening) — the run falls back to rootd; export diagnostics |
| `O3SHADOW_SYM_MISSING` | KSU symbol mismatch (manager/LKM not the stock tiann v3.3.1) — install the tiann manager, do not use another fork in shadow mode |
| `KSU_TP_NOP pattern_not_found` | the in-memory `CALL26` site moved — shadow mode must not be forced; report the image hash |
| `O3SHADOW_LOAD rc!=0` (check `dmesg` for the shim's own error) | `finit_module` rejected; the payload rolls back and continues on rootd |
| `CFI failure at init_module` / `Oops - CFI` | stale shim (old 19,256 B build) — install the current release (**v4.4.4**; shim 19,288 B, type id `0x687e7b47`); the prototype must use `struct tracepoint *` |
| `O3SHADOW_ROLLBACK` | designed fallback after a shim failure; KernelSU unloaded, no `-ENOSYS` window; report the preceding `O3SHADOW_*` line |
| device returns `-ENOSYS` for everything | should not happen on v4.4.4 (handler is registered last and rollback unloads the LKM); reboot immediately and report |
| manager not opening in shadow mode | the app needs `me.weishu.kernelsu`; it installs the bundled manager APK if missing — accept the installer prompt |
| Shizuku restarted in root mode (`u:r:ksu:s0`) after a KSU grant | its bounded domain refuses to exec the payload — restart the Shizuku server in shell mode (or reboot) before retrying |
| network dead after the run | not expected on O1 (stage 0 keeps `policycap` clean); the fallback leaves SELinux Permissive, which is what this path has always done |
| Shizuku `AbstractMethodError` on Android 17 | use a patched/working Shizuku server; we do not ship or fix Shizuku |

## What to report

- Device codename (`dijun` / `jinghu` / `violin`), OTA build fingerprint, and
  `uname -r`; the O1 generation from the table above. If you have the image,
  its `sha256` (`tools/` can extract it from the OTA).
- APK `sha256` (or versionCode `40404` / `v4.4.4`), manager package/version
  (`me.weishu.kernelsu`), O1 module mode (Traditional / Adaptive / custom `.ko`), and Shizuku version.
- The **diagnostics bundle** (**诊断包**, includes in-memory logs, full `run.log`, and `/data/local/tmp/o3shadow_report.txt`) or **导出日志** (`Android/data/o3.st.root1/files/o3root-log-*.log`), plus `dmesg`, `/proc/modules`, `getenforce`, `id`, and rootd `--shell` output.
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
- **Traditional shadow flow unchanged since v3.3.7.2:** Wacom is disabled on O1 shadow mode (v4.3.3+), Adaptive mode and custom `.ko` still lack O1 hardware runs, and the single 2026-11-15 community run remains the only O1 shadow data point — never call O1 shadow mode verified.
