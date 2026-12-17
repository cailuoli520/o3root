# Profiles: O3 stable vs O1 (experimental)

> Chinese primary: [`PROFILES.md`](PROFILES.md). If the two versions differ, the Chinese primary document is authoritative.

Oxygen Root (`v4.4.2` / versionCode `40402`) ships one APK for two very different
flows. This note records where they diverge, which one is verified, and when
(not) to split them into separate build flavors or branches. Since v4.2.0 the O3
flow also has a second, **optional, experimental, default-OFF** root chain (the
wacom chain); since v4.3.3 O1 shadow mode explicitly disables the wacom chain
and the wacom chain validates custom `.ko` modules before loading (falling back to the built-in LKM on failure).

## Two profiles

| | O3 (`yingtian` / `lhasa`) | O1 (`dijun` / `jinghu` / `violin`) |
|---|---|---|
| Gate | exact model fingerprint **and** exact kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` | O1 codename + one of the two analysed kernels, or the same series in relaxed mode |
| Kernel profile | single `selinux_state` constant | two constants, selected from `uname().release` (legacy OS4.0.0.x / current OS4.0.5.0–4.0.6.0) |
| KernelSU | stock tiann LKM loads directly; manager opens | shadow syscall table: NOP the LKM's `sys_enter` registration, load shim, register the handler last; rollback unloads the LKM. v4.1.0 adds **Traditional** (default, tiann) and **Adaptive** (experimental, fork picked from the installed manager) module modes |
| Custom `.ko` | supported on default CVE-2026-98260 chain (`CustomKoStore` + `CustomKo`); also supported on the wacom chain (validated first, falls back to the built-in LKM on failure) | supported in shadow mode since v4.1.0, after `O1LkmValidator` (OK/WARN/FAIL; FAIL can be forced); the v4.1.2 picker fix routes the shadow flow to that validator again |
| Expected end state | `uid=0`, `KSU_MODULE LIVE`, Enforcing, network OK | shadow: `O3SHADOW_LOAD rc=0` + Enforcing, status companion loaded before KSU; fallback: rootd only, Permissive |
| Hardware status | verified on `yingtian` (default reclaim-v2 payload: 8/10 cold boots on `OS4.0.21`, 2 `SAFE_ABORT`, 0 panic; default + wacom chains + v4.3.2 companion (`enable_lsp=1`) + KernelSU v3.3.2 verified E2E on `yingtian` through v4.4.2 including mid-run Activity recreation) | shadow mode: community-tested once (`jinghu` / OS4.0.5.0, 2026-11-15; maintainer has not repeated it); the v4.1.0 Adaptive/custom-`.ko` paths are not O1-hardware-verified; legacy rootd: one community report (issue #2). The wacom chain is explicitly disabled in O1 shadow mode since v4.3.3 |
| Code | default chain frozen since v3.3.7.4; v4.3.2 updates companion (`enable_lsp`); v4.3.3 tightens `RunStatus` and O1/wacom guards; v4.4.0–v4.4.2 extract `PayloadCoordinator`, `AssetStore`, `LogStore`, `LogWriter`, `CustomKoStore`, `CompanionPolicy`, `DiagnosticsTask`, and `ClickSupportedDevices`, unify dual-chain UI labels, and bump bundled KernelSU to v3.3.2 | payload `o3_shadow_*()`, `payload/shadow/`, `payload/companion/`, app O1 gate (`O1Profile`) + module-mode / `O1LkmValidator` UI |

## Paths and their markers

1. **O3 stable** — gate passes, normal payload → `KSU_MODULE LIVE` → manager.
   Since v3.3.7.4 (unchanged through v4.1.1/v4.1.2 and on the v4.2.0 default
   chain) the reclaim stage may also print `BAD_OFFSET_REPAIR … ->
   pipe coverage` (automatic switch to the pipe engine) or `SAFE_ABORT
   reason=… zombie=1 reboot_required=1` (documented safety stop: the app
   demands a reboot and blocks runs until `boot_id` changes).
2. **O3 wacom chain (v4.2.0+, optional)** — `yingtian` with the App toggle on:
   the App stages `o3w` + `fixcred.ko`/`fsfix.ko`/`ksu_relink`, validates and loads custom `.ko` (falling back to the built-in LKM on failure),
   and runs `WACOM_CHAIN rc=0` → `WACOM_KSU_LIVE=1` → manager; SELinux Enforcing and
   `/proc/filesystems` starts with `nodev sysfs` on success. Experimental,
   default OFF, and no O1/`lhasa` support (explicitly disabled on O1 shadow mode since v4.3.3).
3. **O1 shadow** — analysed kernel: companion first (`COMPANION load rc=0`,
   before KernelSU) → `KSU_TP_NOP n=1` → `KSU_MODULE LIVE` →
   `O3SHADOW_PREP got=6` → `O3SHADOW_SYM got=5` → `O3SHADOW_LOAD rc=0` → manager.
4. **O1 fallback (rootd)** — loose 6.18.21 O1 kernel, missing shim asset or
   `O3SHADOW_ROLLBACK`: stage 0/1 still run, `@o3p_rootd` provides root, no
   manager, end state Permissive.
5. **Rejected** — anything else: firmware gate stops before the payload.

## Version and channel policy

- **One stable APK** (`v4.4.2`, versionCode `40402`) carries all five paths; the
  gate decides automatically, so users never pick a profile. The optional wacom
  chain is the only operator-selected path (App toggle, default OFF, `yingtian`
  only; explicitly disabled on O1 shadow mode since v4.3.3; validates custom
  `.ko` before loading (falling back to the built-in LKM on failure)). The reclaim stage / `SAFE_ABORT` configuration has remained frozen
  since v3.3.7.4 (`8/10` on `yingtian`), while v4.3.2 updated the status
  companion (`enable_lsp`), and v4.3.3–v4.4.2 hardened status synchronization,
  service-free `PayloadCoordinator` execution across Activity recreation,
  tablet two-column / `WindowInsets` / dialog UI, unified dual-chain labels, and
  bundled KernelSU v3.3.2.
- O1 status is stated per path in [`../../README.en.md`](../../README.en.md),
  [`../guides/TESTING_O1.en.md`](../guides/TESTING_O1.en.md), and the release
  notes. One community run exists for O1 shadow (`jinghu` / OS4.0.5.0,
  2026-11-15), but do not describe O1 shadow as verified — the maintainer has not
  repeated it, and `dijun`/`violin` and the legacy generation remain untested.
  The v4.1.0 Adaptive module mode and custom-`.ko` path have no O1 hardware run;
  keep them labelled experimental. Status-companion detector checks are
  maintainer-measured on one device, not an anti-detection guarantee. Evidence:
  [`../evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md).
- Feature branches (`o1-ksu-shadow`, `o1-shadow-integration`) are squashed into
  `main` and deleted after the release tag; keep only tags.
- A separate O1 tester build is only produced when a tester needs extra logging
  or a hidden console; it uses `BETA=1 BETA_VERSION=…-o1-test BETA_CODE=…` and
  is never the stable artifact.

## When to split

- **Now: no split.** The exploit core, cred swap, rootd, manager install and
  docs are shared; splitting would duplicate maintenance while the shadow path
  has only one community run.
- **After O1 shadow is repeated on more hardware:** build two flavors from the same
  commit (`FLAVOR=o3` / `FLAVOR=o1`) if the O3 APK should stop carrying the
  shadow code and shim asset. Same signature, separate versionCodes.
- **Only with a real O1 user base:** consider a separate product/repo, sharing
  the exploit core. Do not fork the repository before that.

## Files

- App policy: [`app/src/o3/st/root1/O1Profile.java`](../../app/src/o3/st/root1/O1Profile.java) (codename, analysed kernels,
  series rule) + [`Main.java`](../../app/src/o3/st/root1/Main.java) / [`PayloadCoordinator.java`](../../app/src/o3/st/root1/PayloadCoordinator.java) state machine.
- Payload policy: [`payload/o3p.c`](../../payload/o3p.c) `selinux_state_static()`, `o3_shadow_*()`.
- Shim: [`payload/shadow/o3ksu_shadow.c`](../../payload/shadow/o3ksu_shadow.c), [`O1_KERNELSU_SHADOW.en.md`](O1_KERNELSU_SHADOW.en.md).
- Companion: [`payload/companion/o3selhide.c`](../../payload/companion/o3selhide.c) (status page fake, `hide_self`,
  `filter_ksu`, `enable_lsp`); policy helper in [`CompanionPolicy.java`](../../app/src/o3/st/root1/CompanionPolicy.java).
- O1 custom-`.ko` validation: [`app/src/o3/st/root1/O1LkmValidator.java`](../../app/src/o3/st/root1/O1LkmValidator.java).
- Optional wacom chain (v4.2.0+, O3 only, custom `.ko` ignored): [`payload/o3w/o3w.c`](../../payload/o3w/o3w.c) + committed
  `payload/o3w/prebuilt/` (`o3w`, `fixcred.ko`, `fsfix.ko`, `ksu_relink`),
  `payload/o3p.c` `wacom_chain()`, app toggle [`Main.java`](../../app/src/o3/st/root1/Main.java)/[`WacomWarning.java`](../../app/src/o3/st/root1/WacomWarning.java)/staging in
  `PayloadRunner.java`; design and M5 result in [`../research/CVE-2026-99491.en.md`](../research/CVE-2026-99491.en.md).
- Tester guide: [`../guides/TESTING_O1.en.md`](../guides/TESTING_O1.en.md).
