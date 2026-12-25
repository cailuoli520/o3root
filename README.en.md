# Oxygen Root

> Chinese primary: [`README.md`](README.md). If the two versions differ, the Chinese primary document is authoritative.
>
> Since v3.3.7.4 the app and release name are **Oxygen Root**; the current release is **v4.4.4** (2026-12-25), while the Android package ID remains `o3.st.root1`.
>
> Private primary mirror: <https://gitlab.com/125-group1/o3rrrr>; public mirror: <https://codeberg.org/zsw125/1>. The earlier GitHub repository is suspended (treat old GitHub links as historical). See [`docs/guides/MIRRORS.en.md`](docs/guides/MIRRORS.en.md).

[![license](https://img.shields.io/badge/license-MIT-3DA639)](LICENSE)
[![platform](https://img.shields.io/badge/Android%2017-kernel%206.18.21-3DDC84)](docs/tech/ARCHITECTURE.en.md)
[![devices](https://img.shields.io/badge/devices-yingtian%20%7C%20lhasa-3DDC84)](docs/tech/ARCHITECTURE.en.md)

Boot-only local privilege escalation and KernelSU loader for Xiaomi **yingtian** (Pad 9 Pro Max) and **lhasa** (Xiaomi 18 Fold) on HyperOS 4 (Android 17, kernel `6.18.21`). Delivered as a normal Android APK that drives [Shizuku](https://github.com/RikkaApps/Shizuku) in **shell mode**, runs the on-device payload, and loads the KernelSU-family LKM matching the installed manager — no PC, no unlocked bootloader, and no partition writes.

> **Security research / education / own-device maintenance only.** Changes live strictly in kernel memory for the current boot; a reboot clears everything. Only run on hardware you own, and read [`docs/guides/SECURITY.en.md`](docs/guides/SECURITY.en.md) first.
>
> **Agents / automated contributors:** start with [`AGENTS.md`](AGENTS.md) and [`docs/ops/AGENT_HANDOFF.md`](docs/ops/AGENT_HANDOFF.md) (Chinese primary internal docs), and run `bash scripts/verify.sh` before committing.

## Current status (v4.4.4)

| Item | Summary |
|---|---|
| **Latest release** | **v4.4.4** ([`release/o3root2-v4.4.4.apk`](release/o3root2-v4.4.4.apk), 14,702,472 B, sha256 `c99d215a64fd0c4ee344192b9e8758204b7c214f248c0a8eb8091a4c46ada58b`, versionCode `40404`, official signer `CN=Ennea O3V2 Patched`). Fixes AVF Linux Terminal `vsock` creation failures under the Wacom chain (`fsfix.ko` restores `selinux_state.policycap[]`) and promotes `yingtian` beta Wacom to the primary chain (`o3w` gates `verified=1` by `ro.product.device`; `lhasa` beta remains opt-in). Upgrades cleanly over v4.4.3 (if the `v3.3.2` manager is installed, uninstall it and install the bundled `v3.3.1` manager so tabs appear). |
| **Default root chain** | Shizuku shell → CVE-2026-98260 → `o3selhide` companion → KernelSU LKM (tiann v3.3.1 / Next / Ultra / Nova) → `@o3p_rootd`. Legacy O3 kernel (`g805aa6adea19`) only (patched & disabled on beta `gc3cd730ba182`). Cold-boot measured rate is **8/10** (frozen; `SAFE_ABORT` requires a reboot before retrying). Full history lives in [`CHANGELOG.en.md`](CHANGELOG.en.md). |
| **Optional Wacom chain** | Default-**OFF** experimental second path (`CVE-2026-99491` area; no zombie process or POSIX timers). Supports legacy O3 and beta `gc3cd730ba182` (the sole permitted path on beta); uses the built-in adaptive LKM (custom `.ko` is skipped while enabled); **disabled on O1 shadow mode**. |
| **Status companion** | `assets/o3selhide.ko` (v4.4.3–v4.4.4, 262,304 B, `7a98a707…`) loads before KernelSU, providing SELinux status faking, `access` seqno rewrite, module self-hide, `selinux_inode_setxattr` label normalization, and user-toggleable LSPosed / `execmem` / `apk_data` handling (legacy O3 defaults ON with opt-out, beta O3 defaults safe OFF with opt-in, O1/unknown OFF). |
| **Target & test coverage** | • **yingtian** (Pad 9 Pro Max): legacy (`OS4.0.16`–`OS4.0.21`) default + Wacom chains verified; beta (`OS4.0.100.1` / `gc3cd730ba182`) verified with `v4.4.4` Wacom primary (`verified=1`) overwrite upgrade, cold-boot run, and AVF Linux Terminal start/stop/restart under `Enforcing` (SELinux alerts cleared on Duck Build 1200 & Maple).<br>• **lhasa** (Xiaomi 18 Fold, `OS4.0.26.0` / `OS4.0.100.1`): bit-identical kernel blob to yingtian; gate passes, **not independently hardware-tested**.<br>• **O1** (`dijun` / `jinghu` / `violin`): experimental. Two analysed kernels enable the shadow syscall table with tiann v3.3.1 LKM (one community report on `jinghu` OS4.0.5.0, not maintainer-repeated); other same-series builds fall back to `@o3p_rootd` (Permissive, no KSU). |
| **Persistence** | **None** (partitions, `vbmeta`, and Verified Boot state stay untouched; reboot restores stock state). |

## Quick start

1. **Start Shizuku in shell mode**: enable Wireless Debugging and launch Shizuku (`shizuku_plus_server` must run as `uid=2000 u:r:shell:s0`, never root mode).
2. **Install the APK and manager**: install [`release/o3root2-v4.4.4.apk`](release/o3root2-v4.4.4.apk) alongside KernelSU v3.3.1 / KernelSU-Next / SukiSU-Nova (the App installs the bundled `v3.3.1` manager if none is present; **when upgrading from `v4.4.2`, uninstall the `v3.3.2` manager first and install the bundled `v3.3.1` manager**).
3. **Grant permission and run**: open **Oxygen Root**, tap the main button to grant Shizuku permission (status refreshes automatically), then **tap the button again** to start the payload (20–120 s typical).
4. **Verify & roll back**: on success the 5-row status card shows KernelSU loaded and `getenforce` ends `Enforcing` with `o3selhide` hidden from `/proc/modules`. **Reboot the device to revert completely.**

## Limitations & disclaimer

- **Probabilistic reclaim & `SAFE_ABORT`**: the default chain succeeds ~80% per cold boot on `yingtian` (8/10); if victim pages do not return to the allocator, the payload halts safely (`重启设备后重试`) and blocks retries until `boot_id` changes (force-killing the holding process may still panic).
- **Do not enable ADB Root on the default chain**: enabling ADB Root under the default zombie chain hangs XRING kernels; only the Wacom chain has been verified safe with ADB Root.
- **ABI & hardware boundaries**: bundled LKMs are built for `android17-6.18.32` and relinked onto `6.18.21`; O1 Adaptive mode, O1 custom `.ko`, and `lhasa` lack independent device runs. Run only on devices you own and can re-flash.
- **No warranty**: project code is licensed under [MIT](LICENSE); bundled upstream KernelSU LKMs and manager APK are GPL-3.0, while the shadow shim, companion module, and `o3w` are GPL-2.0 (see [`NOTICE.en.md`](NOTICE.en.md) and [`third_party/NOTICE.en.md`](third_party/NOTICE.en.md)). Provided "as is", without warranty or liability.

## Documentation index

| Group | Documents | Purpose |
|---|---|---|
| **Root & Releases** | [`CHANGELOG.en.md`](CHANGELOG.en.md) ([ZH](CHANGELOG.md))<br>[`SECURITY.en.md`](SECURITY.en.md) ([ZH](SECURITY.md))<br>[`NOTICE.en.md`](NOTICE.en.md) ([ZH](NOTICE.md)) | Full chronological release history & hashes, private security reporting, third-party notices |
| **User & Build Guides** | [`docs/guides/BUILD.en.md`](docs/guides/BUILD.en.md) ([ZH](docs/guides/BUILD.md))<br>[`docs/guides/SECURITY.en.md`](docs/guides/SECURITY.en.md) ([ZH](docs/guides/SECURITY.md))<br>[`docs/guides/TESTING_O1.en.md`](docs/guides/TESTING_O1.en.md) ([ZH](docs/guides/TESTING_O1.md))<br>[`docs/guides/MIRRORS.en.md`](docs/guides/MIRRORS.en.md) ([ZH](docs/guides/MIRRORS.md)) | Gradle-free build & verify guide, threat model & cleanup checklist, O1 testing guide, mirrors & offline bundles |
| **Technical Architecture** | [`docs/tech/ARCHITECTURE.en.md`](docs/tech/ARCHITECTURE.en.md) ([ZH](docs/tech/ARCHITECTURE.md))<br>[`docs/tech/PROFILES.en.md`](docs/tech/PROFILES.en.md) ([ZH](docs/tech/PROFILES.md))<br>[`docs/tech/O1_KERNELSU_SHADOW.en.md`](docs/tech/O1_KERNELSU_SHADOW.en.md) ([ZH](docs/tech/O1_KERNELSU_SHADOW.md))<br>[`docs/tech/COMPANION.en.md`](docs/tech/COMPANION.en.md) ([ZH](docs/tech/COMPANION.md))<br>[`docs/tech/PRIOR_ART.en.md`](docs/tech/PRIOR_ART.en.md) ([ZH](docs/tech/PRIOR_ART.md)) | Exploit & v4.4.4 App architecture, O3/O1 profile policy, O1 shadow syscall table, companion compatibility, prior art |
| **Research Notes** | [`docs/research/README.en.md`](docs/research/README.en.md) ([ZH](docs/research/README.md)) | CVE-2026-99491 (Wacom), KernelSU `selinux_hide` root cause, reclaim success-rate analysis |
| **Module Docs** | [`payload/README.en.md`](payload/README.en.md) ([ZH](payload/README.md))<br>[`payload/shadow/README.en.md`](payload/shadow/README.en.md) ([ZH](payload/shadow/README.md))<br>[`tools/README.en.md`](tools/README.en.md) ([ZH](tools/README.md))<br>[`third_party/NOTICE.en.md`](third_party/NOTICE.en.md) ([ZH](third_party/NOTICE.md)) | Native payload options, O1 shadow shim, OTA/BTF helper scripts, third-party inventory |
| **Ops & Agents (ZH)** | [`AGENTS.md`](AGENTS.md) · [`docs/ops/AGENT_HANDOFF.md`](docs/ops/AGENT_HANDOFF.md) · [`docs/ops/PUBLISH.md`](docs/ops/PUBLISH.md) | Contributor invariants, verified state & open tasks, Codeberg/GitLab publishing manual |
| **Archive & Evidence** | [`docs/history/README.md`](docs/history/README.md) · [`docs/evidence/o1-shadow-success-2026-11-15/README.md`](docs/evidence/o1-shadow-success-2026-11-15/README.md) · [`experiments/README.md`](experiments/README.md) | Frozen historical reports, community O1 shadow evidence, archived v3 prototypes |
