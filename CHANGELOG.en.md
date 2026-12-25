# Changelog

> Chinese primary: [`CHANGELOG.md`](CHANGELOG.md). If the two versions differ, the Chinese primary document is authoritative.
> This file is the **sole chronological record** of releases and verification artifacts across the project (strictly reverse-chronological). Technical deep dives live in [`docs/tech/`](docs/tech/ARCHITECTURE.en.md) and [`docs/research/`](docs/research/README.en.md).

## v4.4.4 — 2026-12-25 (public release)

> Short diff (v4.4.3 → v4.4.4): [`release/SHORT_CHANGELOG_v4.4.4.md`](release/SHORT_CHANGELOG_v4.4.4.md)

- **Fixed AVF Linux Terminal `vsock` creation failure (`-13 Permission denied`) after the Wacom chain (`a8c5bcb`)**: clearing `selinux_state.enforcing` with an 8-byte write inadvertently zeroed adjacent cached `selinux_state.policycap[0..4]` entries (including `extended_socket_class`, `open_perms`, and `network_peer_controls`), while KernelSU only restored `enforcing=1`, causing new `AF_VSOCK` sockets to fall back to generic `socket`. `o3w` (`36,792 B` / `a0cc2e94…`) now reads all 14 `/sys/fs/selinux/policy_capabilities/*` entries and passes `sel_addr`/`polcap_mask`/`polcap_valid` to `fsfix.ko` (`192,024 B` / `008d958a…`), synchronizing `selinux_state.policycap[0..13]` with zero kCFI risk and emitting `POLCAP_RESTORE` (UI log filter also allows `POLCAP_RESTORE` and `FS_RESTORE`).
- **Promoted `yingtian` beta (`OS4.0.100.1` / `gc3cd730ba182`) Wacom to primary chain while keeping `lhasa` beta opt-in (`d08ece0`, `a8c5bcb`)**: `o3w` adds a `ro.product.device` check promoting only `yingtian` on the beta kernel to `O3-beta-gc3cd730ba182-yingtian-wacom` (`verified=1`, no `O3W_ALLOW_UNVERIFIED=1`), while `lhasa`/others stay `verified=0`; App UI (`KernelPolicy`, `DeviceNames`, `WacomWarning`, `PayloadRunner`, `Main`) promotes `yingtian` beta to default-ON primary Wacom (`v4.4.4 · 99491 主链`, default chain disabled) and keeps `lhasa` beta on a separate opt-in preference key; `m3sh` passes `log_file=0` to avoid truncating `o3w.log`.
- **Artifact**: `release/o3root2-v4.4.4.apk` `14,702,472 B`, sha256 `c99d215a64fd0c4ee344192b9e8758204b7c214f248c0a8eb8091a4c46ada58b`, versionCode `40404` / `4.4.4`, official signer `454260ca…09953`; `libo3p.so` (`f164cca6…`), `ksu-manager.apk` (`b4a059ac…`), `o3selhide.ko` (`7a98a707…`), `ksu_relink` (`5e1dffc0…`), and `o3ksu_shadow.ko` (`1acab527…`) match `v4.4.3` bit-for-bit. `KernelPolicyTest` 29/29, `PayloadRunnerGateTest`, `WacomPromotionPolicyTest` 15/15, and full `VERIFY_BETA=1` (`4.4.4-o1-test / 40405`) checks passed.
- **Hardware check (2026-12-25, `yingtian` beta, `OS4.0.100.1` / `gc3cd730ba182`)**: official in-place upgrade preserved `firstInstallTime` and `enable_lsp=1` with byte-identical `base.apk` readback; cold boot `371efe01-…` logged `O3W_PROFILE name=O3-beta-gc3cd730ba182-yingtian-wacom device=yingtian is_o1=0 verified=1`, `POLCAP_RESTORE valid=0x3fff mask=0x3a27`, `FS_RESTORE OK`, `COMPANION_MODULE_LIVE=1`, `kernelsu` loaded, `SukiSU Nova` working, `Enforcing`, `boot_id` unchanged; AVF Linux Terminal launch #1 → `force-stop` (2 s exit) → launch #2 all reached `droid@debian: ~` with `crosvm_debian` alive and `errors_13=0` in `Enforcing` mode.
- **Boundary**: unprivileged `adb shell` lacked `su`/`klogctl` permission so the kernel `o3fsfix:` `dmesg` line was not captured directly; `lhasa` beta stays `verified=0` static-only; legacy O3 (`g805aa6adea19`), full `enable_lsp=0` Wacom run, and O1 were not re-tested on `v4.4.4`.

## v4.4.3 — 2026-12-18 (public release)

> Short diff (v4.4.2 → v4.4.3): [`release/SHORT_CHANGELOG_v4.4.3.md`](release/SHORT_CHANGELOG_v4.4.3.md)

- **HyperOS Beta kernel (`gc3cd730ba182`) Wacom-only support (`ebdedb6`, `09d1510`, `b18deed`, `c50a57c`)**: added `KernelPolicy` and `O3B_PROFILE` (`verified=0`, `o3w` updated to `34,720 B` / `12066516…`) for HyperOS `OS4.0.100.1` (`6.18.21-android17-5-gc3cd730ba182-abogki587179908-4k`); the patched `CVE-2026-98260` default chain is fail-closed with no fallback, permitting only the opt-in `CVE-2026-99491` Wacom chain; header pill (`v4.4.3 · 仅 99491 链` / `v4.4.3 · 99491 实验`), gate prompts, and supported-device details distinguish locally tested `yingtian` beta from unverified `lhasa` beta.
- **Upgraded status companion & user-visible toggle (`81ecc1c`, `08f2834`)**: `payload/companion/o3selhide.ko` updated to `262,304 B` (`7a98a70737ee7270ab9dd39d65e3e26964e7f1b0e6a4850706c99f3fa1a0a543`) with a `selinux_inode_setxattr` kretprobe normalizing live socket label probes (`ksu`/`ksu_file` always handled; `lsposed_file` plus selinuxfs probes handled when `enable_lsp=1`), clearing SELinux/LSPosed alerts on Duck Build 1200 and Maple on `yingtian` beta (third-party Zygisk/HMA/accessibility/ADB items remain out of scope); added a user-visible `伴生 LSPosed / SELinux 隐藏` switch (`CompanionPolicy` / `CompanionWarning`) with per-kernel persistence (legacy O3 defaults ON with opt-out, beta O3 defaults safe OFF with opt-in, O1/unknown fail-closed OFF).
- **Bundled `tiann/KernelSU` reverted to official `v3.3.1 (32680)` (`0ee9e73`)**: due to upstream `tiann/KernelSU#4093` (`v3.3.2` `selinux_hide` causing O1 kernel panics and Xiaomi 18 Fold soft-reboot loops), reverted bundled `tiann` LKM (`375,328 B` / `d848bcbe…`), manager APK (`13,637,206 B` / `b4a059ac…` / `32680`), and `ksu_symtab.h` (248 entries) back to `v3.3.1`; `libo3p.so` rebuilt via NDK r28c API 28 matches `v4.4.1` bit-for-bit (`2,137,860 B` / `f164cca6…`).
- **Artifact**: `release/o3root2-v4.4.3.apk` `14,698,376 B`, sha256 `603fbf683029048e4d2fca0870bb82fe06e0f2f6d4ac2093fc32cd762177b2b2`, versionCode `40403` / `4.4.3`, official signer `454260ca…09953`; full `VERIFY_BETA=1` (`4.4.3-o1-test / 40404`) `scripts/verify.sh` and `KernelPolicyTest` 29/29 passed.
- **Hardware check (2026-12-18, `yingtian` beta, `OS4.0.100.1` / `gc3cd730ba182`)**: official `v4.4.2 → v4.4.3` overwrite upgrade preserved `firstInstallTime` and Wacom pref with byte-identical `base.apk`; new UI/gates verified; clean boot `89e4a4bf…` passed Wacom + `enable_lsp=1` (~55s, `KSU_BLOB v2 tag=1 len=375328`, `FS_RESTORE OK`, `RELINK found=225 missing=0`, `COMPANION_MODULE_LIVE=1`, `WACOM_CHAIN rc=0`, `WACOM_KSU_LIVE=1`, final `Enforcing`). **Mixed-manager finding**: keeping `v3.3.2 (32767)` manager with `v3.3.1` LKM shows a red "update kernel" banner with no navigation tabs; uninstalling `v3.3.2` manager and installing the bundled `v3.3.1 (32680)` manager via Oxygen Root restores all tabs (Home / Superuser / Modules / Settings).
- **Boundary**: `/proc/sys/kernel/tainted = 0x1080` (`OOT_MODULE + DIE`, `boot_id` unchanged, no panic) indicates an early non-fatal Oops whose stack was overwritten in the `dmesg` ring buffer by `tp_marker` logs (0 Oops/panic/WARNING/`avc: denied` in the retained 146–558 s window); `lhasa` beta, legacy O3 (`g805aa6adea19`), full `enable_lsp=0` Wacom run, and O1 were not re-tested on hardware in `v4.4.3`.

## v4.4.2 — 2026-12-12 (public release)

> Short diff (v4.4.1 → v4.4.2): [`release/SHORT_CHANGELOG_v4.4.2.md`](release/SHORT_CHANGELOG_v4.4.2.md)

- **Unified dual-chain UI labels & header pill (`2f3cdb7`)**: the header pill now uses symmetric tags `v4.4.2 · 98260 默认` (blue `ACCENT`) and `v4.4.2 · 99491 实验` (amber `WARN`, matching O1 adaptive shadow); the status card chain row uses `CVE-2026-98260 · 默认链` / `CVE-2026-99491 · Wacom 实验链`; the options toggle, O3/O1 Wacom dialogs, and `DeviceNames.supportedDetail()` include `CVE-2026-99491`; startup banner simplifies to `Oxygen Root v4.4.2`.
- **Bundled KernelSU updated to official v3.3.2 (`c41ac67`, `451a2cc`)**: `payload/lkm/lkm-aarch64-android17-6.18_kernelsu.ko` updated to official `v3.3.2` (`437,176 B`, sha256 `0da628fe6f8b240bf2c17421d7d1af24293e9220497bc485baf2126f5f755d12`, 242 UNDEF symbols with 0 misses on target O3/O1 `vmlinux`); `app/assets/ksu-manager.apk` updated to `v3.3.2 / 32767` (`14,877,611 B`, sha256 `6ec8cf9be90b88328e9298702b43be42c1d12f8843c34dddf8de6bee38115790`); `payload/ksu/ksu_symtab.h` expanded to **265** entries (0 address drift on prior 248); `KernelSU-Next v3.4.2`, `SukiSU-Nova v3.0.0`, and frozen `SukiSU-Ultra v4.2.1-r2` unchanged.
- **Artifact**: `release/o3root2-v4.4.2.apk` `15,955,848 B`, sha256 `64d22ff9d63850ffbb7cecd71d68467f888c6c92d5db2f7b1bfbd3bc18713fd0`, versionCode `40402` / `4.4.2`, official signer `454260ca…09953`; `libo3p.so` rebuilt with the new LKM and 265-symbol table (`2,200,868 B`, sha256 `515159c8053517f49ef0a4948f56ea020153a13761ab9d43ffadfd4b1d368a97`, exploit logic unchanged); `o3selhide.ko` (`256,344 B` / `a3989ffc…ff40`), `o3ksu_shadow.ko`, and `o3w` unchanged; full `VERIFY_BETA=1` `scripts/verify.sh` passed.
- **Hardware check (2026-12-12, `yingtian`)**: official `v4.4.1 → v4.4.2` in-place upgrade preserved `firstInstallTime` and Wacom preference with byte-identical `base.apk`; cold boot (`1916600c…`) confirmed `v4.4.2 · 98260 默认` / `Oxygen Root v4.4.2` and dark/light/portrait/landscape UI checks passed; same payload passed `v3.3.2` default-chain (clean boot `f8657ab9…`: `KALLSYMS_PATCH found=242 missing=0`, `KSU_INSMOD_OUT:[rc=0]`, `KSU_MODULE LIVE`, `COMPANION load rc=0 param=min_uid=10000 enable_lsp=1`, `Enforcing`, network OK) and Wacom-chain (boot `a230ecd6…`: `FS_RESTORE OK`, `RELINK found=242 missing=0`, `FINIT rc=0`, `COMPANION_MODULE_LIVE=1`, `WACOM_CHAIN rc=0`, `WACOM_KSU_LIVE=1`) E2E runs with manager `v3.3.2 (32767-7)` in LKM working mode.
- **Boundary**: single `yingtian` upgrade + one default and one Wacom cold-boot run; Duck/Maple/Chunqiu not re-run (unchanged `o3selhide.ko` binary); default-chain `8/10` rate and `lhasa`/O1 boundaries unchanged.

## v4.4.1 — 2026-12-09 (public release)

> Short diff (v4.4.0 → v4.4.1): [`release/SHORT_CHANGELOG_v4.4.1.md`](release/SHORT_CHANGELOG_v4.4.1.md)

- **App UI hierarchy polish**: landscape widths now use a 42/58 split (status/actions/options left, full-height log right) with the device title back at full width; portrait tablets use a `640dp` centered single column; status dividers and a separate options `Card`; log text raised to `10.5sp` with pill-style actions.
- **Status & log consolidation**: `RunStatus` is fully synchronized and `StateProbe` returns to the UI thread; Shizuku not-installed/not-running/authorized/non-shell states are distinguished; the primary button follows state; Wacom uses a `Switch` with the confirmation dialog; the O1 skip-KSU terminal message is explicit; duplicate `binder`/`probe`/`manager` lines are deduplicated while exports remain complete.
- **Dialogs & Console**: unified `dialog` theme; test-only `Console` colors and `Insets` aligned.
- **Artifact**: `release/o3root2-v4.4.1.apk` 14,690,184 B, sha256 `6afd4069930edfbf3253cd5b49a2451e8a435aeb56a9ae710068988d93a9acda`, versionCode `40401` / `4.4.1`, official signer `454260ca…09953`; `scripts/verify.sh` stable + beta passed. `companion`/`o3w`/`payload` unchanged (`companion` 256,344 B / `a3989ffc…ff40`).
- **Hardware check (2026-12-09, `yingtian`)**: official RC overwrite install left the device `base.apk` hash identical to the release file; clean boot (boot `9789ddb6…`) → Shizuku shell → Wacom chain passed in ~50s with `WACOM_CHAIN rc=0`, `WACOM_KSU_LIVE=1`, `COMPANION_PARAM=min_uid=10000 enable_lsp=1`, `COMPANION_MODULE_LIVE=1`, `payload exit=0`, final `Enforcing` and manager opened; dark/light, landscape two-column, and portrait single-column checks passed and state survived orientation/theme changes.
- **Boundary**: the first clean-boot default-chain attempt hit `VERDICT NO_RECLAIM` / `SAFE_ABORT zombie=1 reboot_required=1`; this is the existing payload reclaim failure path (payload unchanged in 4.4.1), so the default chain keeps its `8/10` rate and reboot-before-retry rule. Single `yingtian`, single Wacom E2E; `lhasa`/O1 boundaries unchanged.

## v4.4.0 — 2026-12-08 (public release)

- **App runtime modularization**: extracted `CustomKoStore`, `LogStore`, `AssetStore`, and `PayloadCoordinator`; payload assets are read lazily on the worker thread instead of retaining byte arrays in `Main`; `LogWriter` batches disk writes with condition-variable wakeups (`run.log` capped at 2 MiB).
- **Process-level lifecycle & Activity rebind**: `PayloadCoordinator` owns `RunStatus`, `LogStore`, `LogWriter`, and run flags across Activity recreation/teardown (no ForegroundService added).
- **Rebind hardening (`81189ed`)**: fixed headless `SAFE_ABORT` `boot_id` recording and end-state handling, made `onCreate` idempotent without duplicate banner/asset/gate logs, made `bindAndSnapshot` atomic, synced the KSU-loaded phase row, and kept the running button locked on rebind. Verified on `yingtian` by forcing `wm density 420` mid-run during Wacom execution and restoring after `payload exit=0`.
- **Direct asset probing & SELinux status (`463f76b`)**: `AssetStore` probes the six fixed assets via `open()`/`close()` instead of `AssetManager.list("")` (fixing missing-asset false positives after incremental `adb install -r`); `PayloadCoordinator` parses `selinux enforce=0` so `Permissive` shows live mid-run; removed `RunStatus.Snapshot/restore` and made `Main.onLine()` delegate state parsing solely to `PayloadCoordinator`.
- **Responsive two-column UI & safe areas (`72f2904`, `736e4de`)**: landscape layout with `screenWidthDp >= 720 && screenWidthDp > screenHeightDp` renders a 40/60 split (controls left, full-height LogBox right), while portrait tablets and phones keep single-column; root uses `WindowInsets` (`systemBars | displayCutout`) via named `RootInsetsListener`; secondary log/KO/Wacom controls raised to 48dp touch height with 12dp label-value gaps.
- **Release artifact & E2E checks**: `release/o3root2-v4.4.0.apk` (14,686,088 B, sha256 `F582317A4302FBD023988110DA6B53025EBBAF795177BC969D72F69E37782A9A`, versionCode `40400`, official signer `454260ca…09953`). `scripts/verify.sh` stable + beta passed; official RC cold-boot default-chain E2E (`UID 0`, `KSU_MODULE LIVE`, `payload exit=0`, final `Enforcing`), Wacom mid-run rebind, and `v4.3.3 -> v4.4.0` in-place upgrade (`firstInstallTime` and Wacom pref preserved) all verified. Companion, `o3w`, and payload unchanged from v4.3.3.

## v4.3.3 — 2026-12-07 (public release)

- **Unified 5-row status model**: introduced `RunStatus` + single `renderStatus()` for Shizuku, kernel chain, SELinux/companion, KernelSU, and phase/gate; late probes cannot overwrite firmware gates or UID 0 results.
- **Status semantics & companion visibility**: separated Shizuku not-running vs not-installed; accurate O1 shadow status (`影子表已加载/未加载`); Enforcing normal vs Permissive warning tones; priority-owned warnings; parsed actual `COMPANION_PARAM=`, `COMPANION_MODULE_LIVE=`, `COMPANION load rc=` cached per `boot_id`; rootd probe checks `/proc/net/unix` `@o3p_rootd`; added single-file diagnostics bundle; explicit custom-`.ko` clear and Wacom/O1-shadow mutual-exclusion messaging.
- **Artifact & hardware check**: `release/o3root2-v4.3.3.apk` (14,681,992 B, sha256 `67f10aa8f11955a900d6f06006d377f9e63bf629615c2f186705c9f5869ff8ce`, versionCode `40303`); `v4.3.2 -> v4.3.3` in-place upgrade and `yingtian` Wacom run verified; companion/o3w/payload unchanged.

## v4.3.2 — 2026-12-04 (public release)

- **Single-bit `system_server/self` fix & fixed-width rewrite**: cleared only `PROCESS__EXECMEM` (`0x02000000`) while keeping legitimate self bits (`fork`/`getsched`/`setrlimit`/etc.), preserving fixed-width hex response length.
- **Artifact & detector run**: `payload/companion/o3selhide.ko` (256,344 B, sha256 `a3989ffc…ff40`) and `release/o3root2-v4.3.2.apk` (14,673,800 B, sha256 `ec852e3872e6c995f1b161e1c04e0d13888d3f1e00f4fde2285afa56f3066538`, versionCode `40302`). Verified `v4.2.1 -> v4.3.2` upgrade and `yingtian` cold-boot/Wacom/LSPosed regression (Duck SELinux & LSPosed CLEAR, `execmem` & `apk_data execute` DENIED/DENIED, DirtySepolicy OK, Chunqiu `dsp_bypass` gone, Maple 335/335).

## v4.3.1 — 2026-12-04 (internal, unreleased)

- Fixed Wacom `o3w` forwarding `O3P_COMPANION_PARAM` as the third argument to `ksu_relink` (`o3w` 34,056 B, sha256 `feca62b7…`); verified `COMPANION_PARAM=min_uid=10000 enable_lsp=1` on `yingtian`.

## v4.3.0 — 2026-12-04 (internal, unreleased)

- Merged load-time gated `enable_lsp` companion (`o3selhide.ko` 255,816 B) with rollback on kprobe registration failure.

## v4.2.1 — 2026-11-30 (public release)

- **Companion v9**: normalized KSU SELinux contexts on `security_setprocattr`; `release/o3root2-v4.2.1.apk` (14,665,608 B, sha256 `3ddfe6e10778d0b3f4637f5c9df37b0d7605bc8c5d64aeb3c8c5a6eca150b4fa`, versionCode `40210`).

## v4.2.0 — 2026-11-25 (public release)

- **Optional experimental Wacom HID UAF chain (`payload/o3w/`)**: self-developed chain without zombie processes or POSIX timers (`fixcred.ko` + `fsfix.ko` + `ksu_relink`); hardware-verified on `yingtian` (including ADB Root under Wacom); `release/o3root2-v4.2.0.apk` (14,661,512 B, sha256 `a7e9746a…3f85`, versionCode `40200`). *(Since v4.3.3, Wacom is disabled under O1 shadow mode.)*

## v4.1.2 — 2026-11-21 (public release)

- Fixed stale `pickKo()` guard blocking custom `.ko` selection in O1 shadow mode and paired Traditional mode with the selected module's actual manager package (`release/o3root2-v4.1.2.apk`, sha256 `5b6db51f…62b8`, versionCode `40102`).

## v4.1.1 — 2026-11-18 (public release)

- Companion-only patch rewriting `/sys/fs/selinux/access` `av_decision` `seqno` from 2 back to 1 for app UIDs ≥ 10000 (`o3selhide.ko` 224,496 B; `release/o3root2-v4.1.1.apk`, sha256 `8abf0f26…465b`, versionCode `40101`).

## v4.1.0 — 2026-11-17 (public release)

- Added O1 Traditional/Adaptive module mode, `O1LkmValidator` custom `.ko` check, and companion v4 (`hide_self` + `filter_ksu`, `release/o3root2-v4.1.0.apk`, sha256 `b21f0fa9…f409`, versionCode `40100`).

## v4.0.1 — 2026-11-17 (public release)

- First release bundling status-only `o3selhide.ko` (211,440 B; `release/o3root2-v4.0.1.apk`, sha256 `fc129599…cc1e`, versionCode `40001`).

## v4.0.0.0 — 2026-11-17 (public release)

- Packaging/identity release with Oxygen Root launcher icon & liquid-oxygen palette; payload byte-identical to v3.3.7.4 (`release/o3root2-v4.0.0.0.apk`, 14,341,716 B, sha256 `0068c417…bc939`, versionCode `40000`).

## v3.3.7.4 — 2026-11-16

- Renamed UI to **Oxygen Root**; multi-round reclaim v2 + 8 KiB pipe engine + `BAD_OFFSET_REPAIR` + `SAFE_ABORT` zombie contract; LogBox filter & log sharing; 8/10 measured cold-boot rate on `yingtian`.

## v3.3.7.3 — 2026-11-16

- Expanded bundled LKMs to 4 forks with SukiSU-Nova v3.0.0 (tag 4, static-checked).

## v3.3.7.2 — 2026-11-15

- Integrated O1 shadow syscall-table mode (`o3ksu_shadow.ko`); first community success on `jinghu` / OS4.0.5.0.

## v3.3.7.1 / v3.3.7 / v3.3.6 / v3.3.5 / v3.3 and earlier

- Dual-generation O1 `selinux_state` constants (`v3.3.6`), O1 `O3P_NOKSU=1` `@o3p_rootd` fallback (`v3.3.5`), two-stage `selinux_state-7` zero-write & no-init-patch runtime kallsyms KernelSU loader (`v3.0`), and adaptive multi-LKM container + custom `.ko` (`v2.x`).
