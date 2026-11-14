# Testing the O1 (XRING) profile (v3.3.6)

> 中文版：[`TESTING_O1.zh-CN.md`](TESTING_O1.zh-CN.md)

This is the tester guide for Xiaomi **O1 (XRING) SoC** devices — `dijun`,
`jinghu`, `violin`. The O1 profile is included in the **v3.3.6 stable APK**;
there is no separate O1 build for this release. v3.3.6 supports **two O1
kernel generations** and picks the matching `selinux_state` constant at runtime.

The O1 profile has been **community-tested once** on the legacy generation (see
below); the maintainer has **not** independently verified it, and the current
generation (OS4.0.5.0 / OS4.0.6.0) has **no hardware run yet** — only static
analysis. Treat every test as potentially boot-breaking, and only test a device
you own and can recover.

## Verification status

| what | status |
|---|---|
| O1 end-to-end root, legacy `6.18.21-…-g1d099fcb35e0-…` (OS4.0.0.x) | **community-tested once**: GitHub issue #2 on a Xiaomi Pad 7 Ultra `jinghu` — HyperOS `OS4.0.0.16.XOXCNXM`, Android 17 / API 37, kernel `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`, **locked bootloader / vbmeta green**. Two clean boots reached `uid=0` with `@o3p_rootd` running in under 10 s (attempts 1–2). |
| O1 end-to-end root, current `6.18.21-…-g284297031c53-…` (OS4.0.5.0 / OS4.0.6.0) | **not run on hardware**. Only static analysis on 2026-11-14: the kernel was compared with the legacy image, and only the `selinux_state` offset changed. The v3.3.6 fix has not yet been exercised on a device. |
| maintainer reproduction | **not done** — the maintainer has not independently reproduced any O1 result. |
| `dijun` / `violin` | **not tested**. They ship the same analysed kernels but no run has been reported. |
| relaxed-gate builds | not tested. The gate also accepts other `6.18.21-android17…-4k` builds in the series; those get no per-build comparison and default to the current `selinux_state` address, so a shifted static can panic the device. |

Do not read this as support for every O1 device. A report from one `jinghu`
unit says the chain applies on the legacy generation; different O1 models, OEM
builds or other OTA builds may lay out the kernel differently.

## v3.3.5 (and older) fails on the new OTA generation

Testers reported that v3.3.5 failed on OS4.0.5.0 / OS4.0.6.0 O1 devices. Its
payload carried only the legacy O1 `selinux_state` constant, so the stage-0
write landed at the wrong address — inside `selinux_avc` instead of clearing
`enforcing` — and the chain could not reach `uid=0`.

**Always use v3.3.6 on these OTAs.** The historical `v3.3.5-o1-test` APK under
`release/test/` has the same stale payload and must not be used on the new
generation either; it remains in the tree only as history. The unreleased
`3.3.6-o1-shadow-test` staging build (versionCode 27, `o1-ksu-shadow` branch)
is not a release and is not the APK to test.

## Two O1 kernel generations

| generation | kernel release | image | `selinux_state` | verification |
|---|---|---|---|---|
| legacy OS4.0.0.x | `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` | 42,936,832 B, `sha256 0d9917ca00657798e258889e258931b8b1fb0b2bbb8c0ad90e8c89ce517da0ac` | `0xffffffc082958630` | community-tested once (`jinghu` / OS4.0.0.16) |
| current OS4.0.5.0 / OS4.0.6.0 | `6.18.21-android17-5-g284297031c53-abogki553682993-4k` | 42,940,928 B, `sha256 1a971c836ff10b7f237adb01e2a0e30bfe72e43fb4fe7f460e7a9ad8067c267d` | `0xffffffc082959630` | static analysis only (2026-11-14), no hardware run |

`init_user_ns` is identical on both, so the KASLR slide formula is unchanged.
On O1 the app also accepts any other kernel in the `6.18.21-android17…-4k`
series in relaxed mode (it logs `固件门禁通过（O1 宽松模式：…）`); that path has
no per-build analysis and defaults to the **current** address.

## What v3.3.6 changes on O1

- The payload now carries **both** O1 `selinux_state` constants
  (`SELINUX_STATE_O1_LEGACY_STATIC` `0xffffffc082958630` and
  `SELINUX_STATE_O1_CURRENT_STATIC` `0xffffffc082959630`) and selects one from
  the kernel release string. `O3P_SELINUX_PROFILE=o1` no longer forces the
  legacy constant.
- The app's firmware gate accepts both analysed O1 kernel build strings
  (`O1_KERNELS[]`) and shows either as analysed.
- The O1 skip-KernelSU policy is unchanged from v3.3.5: the app exports
  `O3P_NOKSU=1` together with `O3P_SELINUX_PROFILE=o1`, so the payload **skips
  the built-in KernelSU LKM** and root is provided by the payload's own
  `@o3p_rootd` daemon. This is deliberate, not a fallback (see below).
- UI: the module row shows `内核模块: O1 模式不加载 LKM（@o3p_rootd 提供 root）`
  and **选择 .ko** becomes **O1 不支持**; picking a custom `.ko` is rejected with
  `O1 模式不支持自定义内核模块`. The KernelSU-manager install prompt is
  skipped, and success is judged by `uid=0` + `@o3p_rootd` even without
  KernelSU, so the button becomes **再次运行**, not **打开 KernelSU**.
- The run log gains two O1 lines:
  - start: `O1 模式：跳过内置 KernelSU LKM（sys_call_table 受 EL2 保护），root 由 @o3p_rootd 提供`
  - success: `✔ 已获得 UID 0（O1 模式：@o3p_rootd 常驻；KernelSU 未加载）`
- The payload binary **changed** in v3.3.6 (`libo3p.so` 1,496,860 B, sha256
  `36a56153…`) because of the dual-constant selection; that is the only payload
  change relative to v3.3.5. The v3.3.6 stable APK has **no** hidden root
  console.

## Why the LKM is skipped

On XRING O1 the kernel's `sys_call_table` sits in the `Kernel code` physical
range `00200000-023bffff` (the legacy analysed build maps it at PA `0x01560d60`),
which the EL2 XHEE hypervisor holds read-only (`kmod_protect`). The KernelSU
LKM's `stop_machine` page patch therefore cannot land. Its `sys_enter`
tracepoint hook still rewrites `pt_regs->syscallno` to a `ksu_dispatcher_nr`
slot, but that slot remains `__arm64_sys_ni_syscall` — so `execve`, `newfstatat`
and friends for pid1 / zygote / uid2000 start returning `-ENOSYS` after the
second run until reboot. The first `v3.3.4-o1-test` run hit exactly this.
v3.3.5 therefore skips the LKM on O1 and relies on `@o3p_rootd`, which needs no
`sys_call_table` write.

## Requirements

1. Device unlocked for ADB and **Shizuku** (or ShizukuX) running in
   **shell mode**: `shizuku_plus_server` must be `uid=2000`, `u:r:shell:s0`.
   A root-mode Shizuku (`u:r:ksu:s0`) cannot exec the payload.
2. USB debugging or working `adb`; a PC you can use to reinstall/unbrick.
3. A full backup of anything you care about. The chain does **not** write
   partitions and is boot-only, but the exploit touches kernel memory; a panic
   or a boot loop is possible and needs a recovery path.
4. **Android 17 / Shizuku 13.5.4 known issue**: Shizuku 13.5.4 crashes there
   with `java.lang.AbstractMethodError: IProcessObserver.onProcessStarted(int,int,int,String,String)`.
   Testers need a patched Shizuku server; this project does not ship or fix
   Shizuku.

## Install and run

```bash
adb install -r release/o3root2-v3.3.6.apk
# or, if MIUI refuses: allow "Install via USB" in Developer options first
```

Check the artifact first: 14,243,344 B, sha256
`c53bc16bf52f874aa5392463d91c7a263dc25884141dc85bdc1fc53ca550bf1d`
(versionCode 28 / versionName `3.3.6`). It installs over v3.3.5 (versionCode
25) and the older test builds; if a locally built test variant with a higher
version code (for example `3.3.6-o1-test`, versionCode 29) is installed,
uninstall it first.

1. Open **O3 Root**. The version line must read `v3.3.6`; the module row must
   read `内核模块: O1 模式不加载 LKM（@o3p_rootd 提供 root）` and **选择 .ko**
   must say **O1 不支持**. No KernelSU-manager prompt should appear.
2. Press **Continue to UID 0**. Before anything runs, a two-step warning
   appears: a risk dialog, then a checkbox that enables **开始提权**. Nothing
   starts unless you accept both; cancel leaves the device untouched. The risk
   dialog mentions that the OS4.0.5.0 / 4.0.6.0 kernel was statically compared
   (only the `selinux_state` offset changed).
3. Check the log. An analysed O1 kernel prints
   `固件门禁通过（O1 实验性：<codename> / <kernel release>）`; another build in
   the series prints `固件门禁通过（O1 宽松模式：<codename> / <kernel release>）`.
   If it says `固件门禁未通过`, stop and report the log — do not retry blindly.
4. Grant the Shizuku permission when asked; the payload starts after the
   confirmation above. Wait 20–120 s.
5. Success markers (exact expected sequence in the next section):
   `★ UIDNOW uid=0`, the `ROOTD` lines, `FULLROOT armed=1`, then
   `CLIENT`/`SHELL`, and the success line
   `✔ 已获得 UID 0（O1 模式：@o3p_rootd 常驻；KernelSU 未加载）`.
   **`★ KSU_MODULE LIVE` and a KernelSU manager are absent on O1 and that is
   expected** — there is no KernelSU to load in this mode.
6. Verify root from the log: the payload's armed tail runs `id; echo ---;
   getenforce` through `@o3p_rootd`, so the log should show
   `uid=0(root) …` and `Permissive` after the `ROOTD` lines. The stable build
   has no hidden console, and O1 has no `su` (no KernelSU), so the log is the
   evidence — there is no second shell path by design.
7. Tap **导出日志** (or **复制**) and keep the raw log file.

## Expected log (O1)

In order, the O1 profile should print:

1. `固件门禁通过（O1 实验性：<codename> / <kernel release>）` (or
   `O1 宽松模式` on an unanalysed build in the series)
2. `SELINUX_PROFILE kernel=… base=0x… src=env` — on the current generation
   expect `base=0xffffffc082959630`; on legacy expect
   `base=0xffffffc082958630`. The app always exports the profile hint, so
   `src=env`; a bare payload run without the hint prints `src=default`, and the
   edge values `env-default-current` / `uname-fail-current` appear when the
   release string cannot be recognised or `uname()` fails
3. `SLIDE_CALC …`, then the stage-0 line `SELWRITE target=0x…959629 … SEL_OK`
   on the current generation, or `SELWRITE target=0x…958629 … SEL_OK` on
   legacy (the target is `selinux_state - 7`), followed by `ENFORCE:[0]`
4. `CREDPTR … PTR_OK`
5. `★ UIDNOW uid=0 euid=0 gid=0`
6. `ROOTD … fork` / `ROOTD … sock ready` / `ROOTD … FULLROOT armed=1`
7. `CLIENT` / `SHELL`, then the `id; echo ---; getenforce` output from rootd

Expected to be **absent**: `KSU_MODULE LIVE`, `KSU_INSMOD_OUT`, a KernelSU
manager in the foreground, and any `su`. SELinux ends Permissive (see above).

The legacy community report saw two clean boots, with `uid=0` reached in under
10 s. The current generation has no hardware data yet — record your own attempt
count and time instead of assuming that number.

## What to report

Open a GitHub issue (or comment on the release) with:

- **the APK file name and its sha256** (`c53bc16b…` for
  `o3root2-v3.3.6.apk`) — this pins the exact artifact;
- **which kernel generation** you are on (the `uname -r` / kernel line from the
  log: `g1d099fcb35e0` legacy vs `g284297031c53` current) and the OS4 build
  number, plus device codename and full `Build.FINGERPRINT`;
- app version (`v3.3.6`), Shizuku version and mode (`shell` vs root), and
  whether the Shizuku 13.5.4 Android 17 crash above appeared;
- the **raw exported log file** (attach it — a summary is not enough), including
  the `固件门禁` / `SELINUX_PROFILE` / `SELWRITE` / `ENFORCE` / `UIDNOW` /
  `ROOTD` lines;
- outcome: success, repeated `VERDICT NO_RECLAIM`, panic/reboot, or a missing
  step from the expected sequence; number of attempts and time to root;
- whether a **second run in the same boot** still behaves normally (no dead
  `execve`/`newfstatat`), and whether `getenforce` ends Permissive with a
  working network.

Please do not report the absence of KernelSU or its manager on O1 as a defect:
that is the intended v3.3.5+ behaviour. Report it only if the O1 start/success
lines are missing or root is not obtained. Likewise do not report the
`SELWRITE target=0x…959629` line as unexpected on a current-OTA device — it is
the whole point of the v3.3.6 fix.

## Rollback

Reboot. The chain is boot-only; nothing is written to partitions, and a reboot
also restores SELinux Enforcing. If the device boot-loops, use your normal
fastboot/EDL recovery path.

## Known risks (read before running)

- The current O1 generation (OS4.0.5.0 / OS4.0.6.0) has **no hardware
  verification at all** — the fix is based on static analysis only, and this
  release is the first that targets it. The legacy generation has one
  community report on `jinghu`; `dijun` / `violin` have never run the chain.
- The older v3.3.5 payload fails on the new OTAs (wrong `selinux_state`
  constant); do not test `v3.3.5` / `v3.3.5-o1-test` there.
- O1 kernels use an older `posix_cpu_timer_del` than yingtian; the UAF timing
  may differ, so more retries or a failure are possible.
- On a relaxed (unverified) kernel in the series the address is a guess:
  v3.3.6 defaults to the current-generation address, other statics may have
  moved, and a wrong address can panic the device. Prefer the two analysed
  builds when you can.
- O1 ends in **Permissive** SELinux (no KernelSU re-enables Enforcing): MAC is
  off system-wide until reboot. This is not a daily-driver posture; reboot when
  done.
- No KernelSU on O1 means no manager, no `su`, no KSU allow-list. Root is
  `@o3p_rootd` only and disappears at reboot.
