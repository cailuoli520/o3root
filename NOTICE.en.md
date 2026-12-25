# NOTICE — third-party components

> Chinese primary: [`NOTICE.md`](NOTICE.md). If the two versions differ, the Chinese primary document is authoritative.

This repository is security research tooling. Run it only on hardware you own.
Several bundled or build-time components are third-party software with their own
licenses and redistribution terms.

> **Status baseline (v4.4.4, 2026-12-25):** v4.4.3 adds HyperOS `OS4.0.100.1` beta Wacom-only candidate support (`o3w` `36,792 B`, `a0cc2e94…`), upgrades the status companion (`o3selhide.ko` `262,304 B`, `7a98a707…`, adding `selinux_inode_setxattr` label normalization and a user-visible toggle), and reverts bundled `tiann/KernelSU` LKM (`375,328 B`) and manager APK (`v3.3.1` / `32680`, `13,637,206 B`) back to stable `v3.3.1` due to upstream `tiann/KernelSU#4093`. Other third-party LKMs, O1 shim, and license scopes are unchanged.

## Prior-art credits (research; no code bundled)

- **V4bel / InfinityCore** — CVE-2026-98260 research and the public Ubuntu
  proof-of-concept. Our chain is an independent re-implementation for kernel
  6.18.21; no source code is copied.
- **EAEdward/xiaomi9pmroot** (MIT) — the tracepoint slide measurement,
  PFN-verified reclaim prototype, three-tree write experiment, and the
  unaligned `selinux_state-7` zero are adapted from that project's write-up and
  code (ideas, re-implemented here). See [`docs/tech/PRIOR_ART.en.md`](docs/tech/PRIOR_ART.en.md) for the itemised
  comparison and the snapshot date.
- **HID wacom use-after-free research / CVE-2026-99491 area** — background for
  the optional wacom chain added in v4.2.0 (`docs/research/CVE-2026-99491.en.md`). That chain (`payload/o3w/`) is
  self-developed for this project; it is not a port of the public `exp.c` and
  bundles no third-party source or binary content.
- KernelSU / KernelSU-Next / SukiSU-Ultra / SukiSU-Nova — see the GPL-3.0 sections below.

## KernelSU (GPL-3.0)

- Project: KernelSU — https://github.com/tiann/KernelSU
- Version used: v3.3.1 (kernel API 32680)
- Files in this repository derived from KernelSU release artifacts:
  - `payload/lkm/lkm-aarch64-android17-6.18_kernelsu.ko` — official prebuilt LKM
    for GKI `android17-6.18` (release asset, aarch64).
  - `app/assets/ksu-manager.apk` — KernelSU manager APK from the same release.
  - The release APKs (current `release/o3root2-v4.2.0.apk`; previous
    `release/o3root2-v4.1.2.apk`, `release/o3root2-v4.1.1.apk`,
    `release/o3root2-v4.1.0.apk`, `release/o3root2-v4.0.1.apk` and
    `release/o3root2-v4.0.0.0.apk`; earlier
    `release/o3root2-v3.3.6.apk` / `release/o3root2-v3.3.5.apk` /
    `release/o3root2-v3.3.apk`, the O1 test builds under `release/test/`, and
    v3.3.7.4 / v3.3.7.3 kept in git history at tags `v3.3.7.4` / `v3.3.7.3`)
    embed the manager APK and the bundled KernelSU-family LKM set; the payload
    generates a *runtime copy* with rebased symbols (via `/proc/kallsyms`);
    v3 applies no init patch by default (legacy `O3P_CODEPATCH=1` restores it),
    then loads that copy. On O1 in shadow mode the runtime copy of the tiann LKM
    additionally has two `CALL26` sites in `.init.text` rewritten to `mov w0,#0`
    with their relocations cleared — its `tracepoint_probe_register_prio` call
    (deferred to the shim) and its own late-load `setenforce(true)` call; the
    committed LKM file is still unmodified. The offline `payload/ksu/relink_ksu.py` does the same rebasing.
- The runtime/offline rebasing only rewrites ELF symbol values (and, only in
  legacy mode, one `mov` immediate in `.init.text`); it does not modify KernelSU source code. KernelSU itself is not
  vendored here — fetch it from the project if you need the sources, as
  required by GPL-3.0 when redistributing binaries.

## KernelSU-Next (GPL-3.0)

- Project: KernelSU-Next — https://github.com/KernelSU-Next/KernelSU-Next
- Version used: v3.4.2
- Files in this repository derived from KernelSU-Next release artifacts:
  - `payload/lkm/aarch64-next-android17-6.18_kernelsu.ko` — official prebuilt
    LKM for GKI `android17-6.18` (release asset, aarch64, 473,552 bytes).
- The same runtime rebasing (and, only under legacy `O3P_CODEPATCH=1`, the
  one-instruction init patch described above) is applied to a generated copy;
  the file in this repository is unmodified.

## SukiSU-Ultra (legacy) (GPL-3.0)

- Project: SukiSU-Ultra — https://github.com/SukiSU-Ultra/SukiSU-Ultra
  (upstream renamed to **SukiSU-Nova**; this legacy generation stays frozen
  for the old manager)
- Version used: v4.2.1-r2 (manager 41068, kernel UAPI 5)
- Files in this repository derived from SukiSU-Ultra release artifacts:
  - `payload/lkm/sukisu-aarch64-android17-6.18.ko` — official prebuilt LKM for
    GKI `android17-6.18` (release asset, aarch64, 569,752 bytes).
- Same runtime rebasing (legacy `O3P_CODEPATCH=1`: init patch) on the generated copy.

## SukiSU-Nova (GPL-3.0)

- Project: SukiSU-Nova — https://github.com/SukiSU-Nova/SukiSU-Nova
- Version used: v3.0.0 (released 2026-11-15; manager package
  `com.sukisu.nova`, manager versionCode 30000; kernel UAPI 6)
- Files in this repository derived from SukiSU-Nova release artifacts:
  - `payload/lkm/sukisu-nova-aarch64-android17-6.18.ko` — official prebuilt LKM
    for GKI `android17-6.18` (release asset, aarch64, 619,984 bytes, sha256
    `823a82a7…`).
- The Nova manager only enables full features/module installation when the
  kernel UAPI version matches its own (6); it is therefore incompatible with
  the legacy SukiSU-Ultra LKM (UAPI 5), and vice versa. Bundle each LKM with
  its matching manager generation. Same runtime rebasing is applied to a
  generated copy; the file in this repository is unmodified.

## Shizuku client libraries (Apache-2.0)

- Project: Shizuku — https://github.com/RikkaApps/Shizuku-API
- Artifacts: `dev.rikka.shizuku:api`, `:provider`, `:aidl`, `:shared` (13.1.5),
  fetched from Maven Central by `scripts/fetch-toolchain.sh`.
- Not committed to this repository; compiled classes from these jars are
  embedded in the release APKs (current `release/o3root2-v4.2.0.apk`; previous
  `release/o3root2-v4.1.2.apk`, `release/o3root2-v4.1.1.apk`,
  `release/o3root2-v4.1.0.apk`, `release/o3root2-v4.0.1.apk` and
  `release/o3root2-v4.0.0.0.apk`; earlier
  `release/o3root2-v3.3.6.apk` / `release/o3root2-v3.3.5.apk` / `release/o3root2-v3.3.apk`,
  the O1 test builds under `release/test/`, and v3.3.7.4 / v3.3.7.3 in git history).

## Android SDK (Android SDK License)

- `android.jar` (platform 34) and build-tools (`aapt2`, `d8`, `zipalign`,
  `apksigner`) are fetched by `scripts/fetch-toolchain.sh` and are not
  committed here.

## Python dependencies

- `pyelftools` (public domain / Unlicense) is required by
  `payload/ksu/mksymtab.py` and `payload/ksu/relink_ksu.py`.

## License scope (MIT)

`LICENSE` contains only the standard MIT text, so code hosts and license
scanners identify this repository as MIT. The note that used to follow it is
kept here:

- The MIT license covers the original code in this repository; bundled or
  fetched third-party components carry their own licenses (see above).
- `payload/shadow/o3ksu_shadow.c` (the O1 KernelSU shadow syscall-table shim)
  and `payload/companion/o3selhide.c` (the SELinux status companion LKM) are
  original GPL-2.0 code written for this project; they contain no third-party
  source or binary content and are compiled as separate modules. The companion
  is staged into the APK as `assets/o3selhide.ko` and loaded by the payload
  before KernelSU.
- The optional wacom chain (v4.2.0) is also original project code:
  `payload/o3w/o3w.c` plus the committed prebuilts `o3w`, `fixcred.ko`,
  `fsfix.ko` and `ksu_relink` contain no third-party source or binary content.
  At runtime the chain relinks the bundled upstream KernelSU LKM and loads it
  with `finit_module`, so the GPL-3.0 terms above apply to that redistributed
  binary.
- This project is security research tooling for devices you own. Using it may
  violate warranties, service terms, or local law depending on jurisdiction.
  No warranty of any kind is provided.

---

## Disclaimer

Published for security research and education only; use it only on hardware you
own. The software is provided **as is, without warranty of any kind**, and the
authors accept **no liability** for device damage, data loss, warranty
invalidation, or legal consequences. You are responsible for complying with the
laws and contracts that apply to you. See the full disclaimer in
[`README.en.md`](README.en.md#limitations--disclaimer).

*(For the Chinese authoritative notice, see [`NOTICE.md`](NOTICE.md).)*
