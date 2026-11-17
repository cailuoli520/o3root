# Profiles: O3 stable vs O1 (experimental)

> 中文版：[`PROFILES.zh-CN.md`](PROFILES.zh-CN.md).

Oxygen Root ships one APK for two very different flows. This note records where
they diverge, which one is verified, and when (not) to split them into separate
build flavors or branches.

## Two profiles

| | O3 (`yingtian` / `lhasa`) | O1 (`dijun` / `jinghu` / `violin`) |
|---|---|---|
| Gate | exact model fingerprint **and** exact kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` | O1 codename + one of the two analysed kernels, or the same series in relaxed mode |
| Kernel profile | single `selinux_state` constant | two constants, selected from `uname().release` (legacy OS4.0.0.x / current OS4.0.5.0–4.0.6.0) |
| KernelSU | stock tiann LKM loads directly; manager opens | shadow syscall table: NOP the LKM's `sys_enter` registration, load shim, register the handler last; rollback unloads the LKM. v4.1.0 adds **Traditional** (default, tiann) and **Adaptive** (experimental, fork picked from the installed manager) module modes |
| Custom `.ko` | supported | supported in shadow mode since v4.1.0, after `O1LkmValidator` (OK/WARN/FAIL; FAIL can be forced) |
| Expected end state | `uid=0`, `KSU_MODULE LIVE`, Enforcing, network OK | shadow: `O3SHADOW_LOAD rc=0` + Enforcing, status companion loaded before KSU; fallback: rootd only, Permissive |
| Hardware status | verified on `yingtian` (v3.0–v3.2.1, re-checked on v3.3.4); the v3.3.7.4 reclaim-v2 payload (carried into v4.0.1/v4.1.0/v4.1.1) was measured by the maintainer on `yingtian` / OS4.0.21 (10 cold boots: 8/10 root, 2 `SAFE_ABORT`, 0 panic); v4.1.0 added a maintainer-measured status-companion run (check-Eros 8 → 6) and v4.1.1's access-seqno fix brings it to 6 items — the clean-boot baseline — on the same device | shadow mode: community-tested once (`jinghu` / OS4.0.5.0, 2026-11-15; maintainer has not repeated it); the v4.1.0 Adaptive/custom-`.ko` paths (unchanged in v4.1.1) are not O1-hardware-verified; legacy rootd: one community report (issue #2) |
| Code | mostly unchanged since v3.3; v3.3.7.4 changes the reclaim stage and the app UI; v4.0.0.0 only re-packages; v4.0.1 adds the status-companion staging; v4.1.0 rebuilds the payload for companion v4 and adds `O1LkmValidator` + Adaptive mode | payload `o3_shadow_*()`, `payload/shadow/`, `payload/companion/`, app O1 gate + module-mode/custom-`.ko` UI |

## Paths and their markers

1. **O3 stable** — gate passes, normal payload → `KSU_MODULE LIVE` → manager.
   Since v3.3.7.4 (unchanged in v4.1.1) the reclaim stage may also print `BAD_OFFSET_REPAIR … ->
   pipe coverage` (automatic switch to the pipe engine) or `SAFE_ABORT
   reason=… zombie=1 reboot_required=1` (documented safety stop: the app
   demands a reboot and blocks runs until `boot_id` changes).
2. **O1 shadow** — analysed kernel: companion first (`COMPANION load rc=0`,
   before KernelSU) → `KSU_TP_NOP n=1` → `KSU_MODULE LIVE` →
   `O3SHADOW_PREP got=6` → `O3SHADOW_SYM got=5` → `O3SHADOW_LOAD rc=0` → manager.
3. **O1 fallback (rootd)** — loose 6.18.21 O1 kernel, missing shim asset or
   `O3SHADOW_ROLLBACK`: stage 0/1 still run, `@o3p_rootd` provides root, no
   manager, end state Permissive.
4. **Rejected** — anything else: firmware gate stops before the payload.

## Version and channel policy

- **One stable APK** (`v4.1.1`, versionCode 40101) carries all four paths; the
  gate decides automatically, so users never pick a profile. v4.1.0 added the
  companion v4 (`hide_self` + `filter_ksu`), the O1 Traditional/Adaptive module
  mode and the O1 custom-`.ko` validator, and rebuilt the payload; v4.1.1 ships
  the same payload and changes only the companion, so the reclaim
  stage / `SAFE_ABORT` configuration stays frozen, so the 8/10 measurement still
  stands. v4.0.1 had added the status-only companion LKM; v4.0.0.0 had been a
  packaging/identity release: its payload was byte-identical to v3.3.7.4 and the
  gates were unchanged, so the profile matrix did not move. v3.3.7.4 had added
  the reclaim-v2 payload stage (multi-round engine + pipe coverage + `SAFE_ABORT`
  zombie hold), the **Oxygen Root** UI and the frozen 8/10 measurement;
  v3.3.7.3 had added the fourth bundled LKM (SukiSU-Nova) for the O3 flow, so
  the same four-fork set still ships.
- O1 status is stated per path in `README.md`, `docs/TESTING_O1.md` and the
  support table in the release post. The tester report with the markers above is
  in (one community run on `jinghu` / OS4.0.5.0, 2026-11-15), but do not
  describe O1 shadow as verified — the maintainer has not repeated it, and
  `dijun`/`violin` and the legacy generation remain untested. The v4.1.0
  Adaptive module mode and custom-`.ko` path (unchanged in v4.1.1) have no O1
  hardware run; keep them labelled experimental. The status companion's
  check-Eros results (8 → 6 in v4.1.0; 6 = clean-boot baseline in v4.1.1) are
  maintainer-measured on one device, not an anti-detection guarantee. Evidence:
  `evidence/o1-shadow-success-2026-11-15/`.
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

- App policy: `app/src/o3/st/root1/O1Profile.java` (codename, analysed kernels,
  series rule) + `Main.java` state machine.
- Payload policy: `payload/o3p.c` `selinux_state_static()`, `o3_shadow_*()`.
- Shim: `payload/shadow/o3ksu_shadow.c`, `docs/O1_KERNELSU_SHADOW.md`.
- Companion: `payload/companion/o3selhide.c` (status page fake, `hide_self`,
  `filter_ksu`).
- O1 custom-`.ko` validation: `app/src/o3/st/root1/O1LkmValidator.java`.
- Tester guide: `docs/TESTING_O1.md`.
