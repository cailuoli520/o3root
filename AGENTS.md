# AGENTS.md — entry point for automated contributors

> 中文版：[`AGENTS.zh-CN.md`](AGENTS.zh-CN.md)。若中英文不一致，以英文版为准。

This repository delivers **Oxygen Root** (formerly "O3 Root"): a Shizuku-driven
Android app that exploits `CVE-2026-98260` on Xiaomi `yingtian` (Pad 9 Pro Max) /
`lhasa` (Xiaomi 18 Fold, HyperOS 4.0.26) with kernel `6.18.21`, loads a KernelSU
LKM, and leaves a root daemon for the current boot. Read this file first, then
`README.md`, `docs/AGENT_HANDOFF.md`, `docs/ARCHITECTURE.md`.

## State

- Release **v4.2.0** (latest stable, 2026-11-25),
  `release/o3root2-v4.2.0.apk` (`14,661,512 B`, sha256
  `a7e9746acd94303e4c98bfa8d6e87630247f0140db8e0b2b66e0b0fa2d5e3f85`,
  versionCode 40200 / `4.2.0`, display name **Oxygen Root**; package id
  `o3.st.root1`, upgrades in place). Headline: a **second, optional,
  experimental root chain** — the self-developed **wacom UAF chain**
  (`payload/o3w/o3w.c`, based on the HID wacom use-after-free family /
  CVE-2026-99491 area, **not** a port of the public `exp.c`). Chain: wacom HID
  UAF → 8-byte kernel write → `/proc/filesystems` arbitrary read (fake
  `file_system_type` in the uhid anchor) → `task->cred`/`real_cred` =
  `init_cred` → root daemon → kallsyms-relinked KernelSU LKM; helpers
  `fixcred.ko` (repairs the cred pair), `fsfix.ko` (restores the hijacked
  `file_systems`) and `ksu_relink` (ELF relink + `finit_module`). No zombie
  process and no POSIX timers, so the default chain's zombie-reap `rb_next`
  panic failure mode does not exist on this path. The chain sets
  `panic_on_oops=0` + SELinux permissive first, always restores
  `/proc/filesystems` before continuing (verified; a reboot clears everything),
  and the **default chain is unchanged** — it still runs unless the user enables
  the new App toggle (**"Experimental Wacom kernel chain"**, default **OFF**,
  warning confirmation dialog (hidden on legacy O1; shown on the analysed O1 current kernel behind an extra O1 warning - static profile, no O1 hardware run); success is detected by
  `WACOM_CHAIN rc=0` and `WACOM_KSU_LIVE=1`). Bundled assets: `o3w` 34,056 B
  sha256 `feca62b745524d00a7b6161c5e4303e23a6680355862325cf3062b0cdcf806a2`,
  `fixcred.ko` 192,960 B sha256
  `f4f34e530975a94a440625107b555de014be7e324301d0b9a610f0b11799cfc9`,
  `fsfix.ko` 189,280 B sha256
  `d4f618a1fec0a575e6768bbe57a3e54efcd88adb1ddffc7474c2f77ede25e6a8`,
  `ksu_relink` 11,768 B sha256
  `5e1dffc0aa4e5f3c0241ae31f865cc05235a4af692cbd0bf70231661fd4fd0fe`;
  payload `libo3p.so` 2,135,876 B sha256
  `59b396a86f69058486d9b3b6ce4d77cf1e4f4adeabbfd4d8895fba7cffbac5cd`
  (`o3p.bin` 97,152 B sha256 `00cea326…2e05`) — default-chain code unchanged
  from v4.1.2, rebuilt; companion `o3selhide.ko` unchanged (224,496 B,
  `4c6eb682…0be213`); shadow shim unchanged (19,288 B, `1acab527…`). Verified
  scope: **`yingtian` only** for the wacom chain — clean boot + App E2E
  (Enforcing, no KernelSU, no Shizuku auto-start; toggle on, one Continue tap:
  `WACOM_CHAIN rc=0`, `WACOM_KSU_LIVE=1`, KernelSU live, Enforcing, `boot_id`
  unchanged, `/proc/filesystems` normal, `COMPANION_MODULE_LIVE=1`). O1
  (`dijun`/`jinghu`/`violin`, legacy OS4.0.0.x) and `lhasa` are **not adapted** to the wacom chain; the O1 current kernel (`g284297031c53`) gets a **static-calibrated** profile (O1 vmlinux symbols, struct offsets cross-checked with O3 BTF/disassembly) behind an **extra O1 warning** and has never run on O1 hardware; `lhasa` needs per-kernel constants/symbols. Known limits: experimental and
  default OFF, per-boot root, one clean-boot E2E (not a success-rate run);
  default-chain coverage unchanged (yingtian verified, lhasa untested, O1
  shadow mode unchanged, O1 custom-`.ko` hardware-unverified). Includes
  v4.1.2's O1 custom-`.ko` picker fix.
- **Previous release v4.1.2** (2026-11-21),
  `release/o3root2-v4.1.2.apk` (`14,456,469 B`, sha256
  `5b6db51f73cfcd49e8f943731c674e87a20dc4eb53bd43e936017706943a62b8`,
  versionCode 40102 / `4.1.2`, display name **Oxygen Root**; package id
  `o3.st.root1`, upgrades in place). An **O1 custom-`.ko` picker fix** over
  v4.1.1: it removes the stale `pickKo()` interception left by the v3.3.6 O1
  shadow staging, so the O1 shadow flow can pick a custom KernelSU-family `.ko`
  through the v4.1.0 `O1LkmValidator` validate / forced-try / automatic-fallback
  flow, and Traditional mode follows the selected module's actual manager
  package (`o1ShadowUid`) instead of forcing tiann. Payload, companion, shadow
  shim, and the experimental (still O1-hardware-unverified) Adaptive /
  custom-`.ko` status are unchanged from v4.1.1.
- **Previous release v4.1.1** (2026-11-18),
  `release/o3root2-v4.1.1.apk` (`14,456,469 B`, sha256
  `8abf0f26a02902a4d7ef5be4b6eccbb07680690d88f60db9c13aa440f92a465b`,
  versionCode 40101 / `4.1.1`, display name **Oxygen Root**; package id
  `o3.st.root1`, upgrades in place). A **companion-only patch** on v4.1.0: no
  app UI/behaviour changes and no payload-loader changes. The SELinux status
  companion (`assets/o3selhide.ko`, 224,496 B, sha256
  `4c6eb682ca93efa851c7555b5066cb446b97c3fdb3d525e0709ec1fe7b0be213`, built
  from `payload/companion/o3selhide.c`) now rewrites the seqno field of
  `/sys/fs/selinux/access` av_decision responses from the post-injection policy
  value (**2** after KernelSU rule injection) back to the clean-boot value **1**
  for app uids (≥ 10000), while keeping the fake status page
  (version=1, sequence=4, enforcing=1, policyload=1, deny_unknown=1), the
  app-uid `context`/`access` "ksu" filter and module self-hiding. Root cause:
  KernelSU's own "hide SELinux modifications" feature is non-functional on
  XRING kernels — `ksu_patch_text` silently fails to write `.rodata` under EL2
  stage-2 protection — so v4.1.0's status-only fake left `access` responses
  carrying the post-injection seqno (2) against the fake status values, and
  春秋 check-Eros flagged `status.sequence/policyload、access seqno`. Upstream
  KernelSU computes access decisions against the pre-injection backup policy
  (seqno=1), so its values match; our companion cannot reach that backup
  policy, so it rewrites the response token instead. Payload unchanged from
  v4.1.0 (`libo3p.so` 2,134,284 B sha256 `4af538d9…`, `o3p.bin` 95,560 B
  sha256 `d565ac11…`), shadow shim unchanged (19,288 B, sha256 `1acab527…`)
  and the reclaim / `SAFE_ABORT` configuration stays **frozen**.
  Maintainer-measured on `yingtian` / `OS4.0.21.0.XBMCNXM` / kernel
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`: with KernelSU + the
  shipped companion, 春秋 Native **check-Eros 4.6.3** shows **6** anomaly
  items, identical to the clean-boot baseline with no KernelSU loaded, and the
  "检测 SELinux Policy" card (`status.sequence/policyload、access seqno`) is
  gone (before the fix: 7 items with that card). App E2E was not re-run because
  only the companion asset changed; the shipped asset was verified
  byte-identical inside the APK and loaded through the payload path. v4.1.0's
  three changes remain in this release: the O1 Traditional/Adaptive module
  modes, the O1 `O1LkmValidator` custom-`.ko` path and companion v4.
- **Previous stable v4.1.0** (2026-11-17),
  `release/o3root2-v4.1.0.apk` (`14,456,469 B`, sha256
  `b21f0fa902190950fd2ce4a3d813833f71fe23678b75b786b03813c8f976f409`,
  versionCode 40100 / `4.1.0`, display name **Oxygen Root**; the package id
  stays `o3.st.root1`, so it upgrades in place). Three changes on top of
  v4.0.1: **(1) O1 KernelSU module mode** — the analysed-kernel shadow flow now
  offers **Traditional** (default: tiann v3.3.1 LKM + shadow syscall table, the
  v3.3.7.2 design) and **Adaptive** (experimental: the payload picks tiann /
  KernelSU-Next / SukiSU-Ultra / SukiSU-Nova from the installed manager;
  enabling needs a warning dialog plus an explicit checkbox, the choice is
  persisted in `SharedPreferences` as `o1_adaptive`, and the mode is not yet
  verified on O1 hardware). **(2) O1 custom `.ko`** — the shadow mode accepts a
  user-picked KernelSU-family `.ko` after the new `O1LkmValidator` check
  (ELF64/AArch64 `ET_REL`, `name=kernelsu`, the five required symbols
  `ksu_syscall_dispatcher` / `ksu_dispatcher_nr` / `ksu_install_fd` /
  `ksu_sys_enter_handler` / `ksu_patch_text`, `CALL26` call sites to
  `setenforce` and `tracepoint_probe_register_prio`, the `ksu_install_fd` magic
  `0x6fbb3035`, same-series vermagic), reported **OK / WARN / FAIL** with a
  forced-try option for FAIL; `PayloadRunner` no longer hardcodes `tiann`.
  **(3) status companion v4** — `assets/o3selhide.ko` (222,256 B, sha256
  `e0413879…c8561`) gains `hide_self` (removes itself from `/proc/modules` and
  `/sys/module`) and `filter_ksu` (kprobe redirect of
  `selinux_transaction_write`'s write-op calls: app-uid ≥ 10000 writes of
  `context`/`access` buffers containing "ksu" return `EINVAL`), and also works
  under the official KernelSU LKM when loaded **before** KSU. Payload rebuilt
  for the companion staging — `libo3p.so` 2,134,284 B sha256 `4af538d9…6a08`,
  `o3p.bin` 95,560 B sha256 `d565ac11…fe328` — while
  `assets/o3ksu_shadow.ko` is unchanged (19,288 B, `1acab527…`) and the
  reclaim / `SAFE_ABORT` configuration stays **frozen**. Maintainer-measured on
  `yingtian` / OS4.0.21: the 春秋 Native **check-Eros** run drops from **8 to
  6** flagged items — "设备取得ROOT权限/异常模块" and "检测 SELinux Policy 时发现
  可疑问题" disappear, `o3selhide` is absent from `/proc/modules` and
  `/sys/module`, and the remaining 6 items are unrelated (USB debugging,
  `mount_path` mask, Download/advanced, MT2 folder, risk apps,
  `Found property=persist.logd.size`). Known limits: Adaptive and the O1
  custom-`.ko` path are **not** O1-hardware-verified (Traditional is the
  default); `filter_ksu` only covers "ksu"-containing writes from app uids
  ≥ 10000; self-hide is status-only; `SAFE_ABORT` is still not absolutely safe
  if the holding payload is killed; O1 Traditional behaviour equals v4.0.1.
- **Previous stable v4.0.1** (2026-11-17),
  `release/o3root2-v4.0.1.apk` (`14,444,181 B`, sha256 `fc129599…44cc1e`,
  versionCode 40001 / `4.0.1`): first bundled **status companion**; the
  companion only faked the SELinux status page (`assets/o3selhide.ko`
  211,440 B, sha256 `3dcbe41b…`), was staged by the app
  (`O3P_COMPANION_KO=` / `O3P_COMPANION_PARAM=min_uid=10000`) and loaded by
  the payload with `finit_module` after the root proof and before KernelSU.
  Payload `libo3p.so` 2,134,284 B sha256 `4af538d9…`, `o3p.bin` 95,560 B
  sha256 `d565ac11…`; four-LKM container, shadow shim and the reclaim /
  `SAFE_ABORT` configuration unchanged (repeat cold-boot run on
  `yingtian` / OS4.0.21: **8/10**, maintainer-measured).
- **Previous stable v4.0.0.0** (2026-11-17),
  `release/o3root2-v4.0.0.0.apk` (`14,341,716 B`, sha256
  `0068c417d69ca3cd752f1619b6ef185844501c00a28065bf782cc62d3a2bc939`,
  versionCode 40000 / `4.0.0.0`, display name **Oxygen Root**; package id stays
  `o3.st.root1`). A **packaging/identity release**: the payload is
  **byte-identical** to v3.3.7.4 (`libo3p.so` 2,132,836 B sha256
  `9f174f12…`, `o3p.bin` 94,112 B sha256 `fb296b0c…`, shadow shim
  `assets/o3ksu_shadow.ko` 19,288 B sha256 `1acab527…`) and the app-side device
  gates are unchanged. It adds the launcher icon (frosted near-white tile,
  liquid-oxygen gradient "O" ring `#CFEFFF → #7CC8F0`, azure "2" `#2AA8E8`,
  white monochrome layer), the liquid-oxygen in-app palette (`#060B12` /
  `#F2FAFF`) and the major jump to 4.0.0.0 / code 40000 because the
  accumulated behavioural surface (Oxygen Root rebrand + device header /
  LogBox filter / log sharing / auto-scroll fix, reclaim v2, SukiSU-Nova
  detection, measured 8/10) became release-sized; the success-rate
  optimisation stays frozen. Kept in `release/` and at tag `v4.0.0.0`.
  The older v3.3.7.4 APK (`14,415,444 B`, sha256 `6d36561d…`) was withdrawn
  from `release/` and stays in git history at tag `v3.3.7.4`.
- **Previous stable v3.3.7.4** (2026-11-16), `release/o3root2-v3.3.7.4.apk`
  (`14,415,444 B`, `sha256 6d36561d3c271838315a4019d7feaf6cb2383791215327a4331c40b0b68e31d0`,
  versionCode 33 / `3.3.7.4`, display name **Oxygen Root**; the package id stays
  `o3.st.root1`, so it upgrades in place). This is the **reclaim v2** payload
  release plus the Oxygen Root UI. Payload: the reclaim phase is a multi-round
  engine (`O3P_ROUNDS`, default 32; `O3P_ROUNDMS`, default 80; per-round churn
  `O3P_CHURN_ROUND`, default 1500) whose default engine is still the
  socket-pair skb spray, plus a new **pipe engine** for whole-8 KiB page
  coverage (`O3P_RECLAIM=1`, `O3P_PIPES=1024`, two pages per pipe per round);
  when the forged node lies outside the skb window the payload prints
  `BAD_OFFSET_REPAIR ... -> pipe coverage` and switches that attempt to the
  pipe engine instead of aborting. The new **SAFE_ABORT** contract never
  `release_task()`s a task whose timer tree references a page it does not own:
  it prints `SAFE_ABORT reason=... zombie=1 reboot_required=1`, writes
  `/data/local/tmp/o3p_safe_abort`, and holds the zombie until reboot;
  `O3P_LEGACY_REAP=1` restores the old (unsafe) behaviour for debugging only,
  and `QUEUE_EMPTY` race variants are retried safely (benign reap). The trace
  probe lifecycle was fixed so `free_slab` statistics are accurate. Payload
  binaries: `libo3p.so` 2,132,836 B sha256
  `9f174f122d474bd133665805681dea451f6aaaacc45045d0aa1555e49d8364fd`,
  `o3p.bin` 94,112 B sha256
  `fb296b0c16b7b5b5305d501183a05dc6aafbac296600adb0f2897642ce799ed1`. The APK
  bundles that payload plus the unchanged four LKMs and
  `assets/o3ksu_shadow.ko` (19,288 B, sha256 `1acab527…`). App: display name,
  launcher label, title, log header and clipboard label are **Oxygen Root**;
  the header shows marketing name + codename + Android version
  (`Xiaomi Pad 9 Pro Max · yingtian · Android 17`) plus the supported-range
  (`适配：O3：Pad 9 Pro Max（yingtian）/18 Fold（lhasa） · O1：Pad 7 Ultra（jinghu）/15S Pro（dijun）/Pad 7S Pro（violin）`) and kernel
  lines; the LogBox has a three-level **display-only** verbosity filter
  (`日志: 全部 / 重要 / 关键`, tap to cycle; 复制/export stay full) and
  `导出日志` opens the system share sheet through a read-only `ContentProvider`
  (`o3.st.root1.logs`); the LogBox auto-scroll pin fix (commit 43e26dc) is in.
  SAFE_ABORT UX: on the marker the app sets the button to `重启设备后重试`,
  disables further runs until the reboot changes `boot_id`, and warns that the
  reboot may show one abnormal system reboot (expected protection behaviour).
  Measured 2026-11-16 on `yingtian` / OS4.0.21 / kernel
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`: 10 cold boots,
  **8/10 success**, 2 `SAFE_ABORT` (both `NO_RECLAIM`), 0 panic observed,
  attempts avg 1.9 (2.12 on success), slowest whole cycle 81 s including the
  55 s boot wait; the app end-to-end run hit a first-boot `SAFE_ABORT`,
  correctly demanded a reboot, then loaded KernelSU within 6 s on the second
  boot (Enforcing, SukiSU Nova manager `LKM / 自定义 / 越狱模式`, hook
  `Tracepoint Syscall Redirect`). Known open gap (now frozen): **80 % per cold boot vs a ≥ 90 % target**; the
  root cause is the victim page not returning to the buddy allocator (not spray
  capacity). The optimisation stayed frozen through v4.0.1/v4.1.0/v4.1.1 —
  SLUB analysis showed the remaining `NO_RECLAIM` aborts come from allocator
  page retention (`cpu_partial`/`min_partial`), and longer waits, more rounds,
  multi-CPU churn and a churn refactor measured within noise or worse; no code
  change was adopted (the churn-refactor experiment is research-note-only).
  `SAFE_ABORT` is **not** failure-free: if the holding payload is killed
  (manual reboot/OOM) before a controlled reboot, init's `wait4` can hit the
  broken timer tree and panic — the documented mitigation is the reboot-required
  UX. O1 shadow mode and the O1 rootd fallback are behaviourally unchanged from
  v3.3.7.3 (same tiann LKM + shim design, four embedded LKMs, skip-KSU
  fallback); only the reclaim stage and the app UI moved. v4.1.0 adds the
  optional Adaptive module mode and the custom-`.ko` path on top of that same
  Traditional flow (both experimental; see the v4.1.0 bullet). v4.1.1 changes
  only the companion (access-seqno rewrite), so the v4.1.0 options are unchanged.
- **Previous stable v3.3.7.3** (2026-11-16, versionCode 32, `14,407,252 B`,
  sha256 `069c6d9ff95122fc2202c7983c0bc2950156aa672912d744fa2430fa14e19a51`):
  removed from `release/`, preserved in git history at tag `v3.3.7.3`. It
  expanded the KernelSU LKM set from three to **four forks** — KernelSU v3.3.1
  (tag 1), KernelSU-Next v3.4.2 (tag 2), legacy SukiSU-Ultra v4.2.1-r2 (tag 3)
  and **SukiSU-Nova v3.0.0** (tag 4; 619,984 B, sha256 `823a82a7…`). SukiSU
  upstream was renamed to SukiSU-Nova; v3.0.0 (2026-11-15) moves the manager
  package to `com.sukisu.nova` (manager versionCode 30000) and the kernel UAPI
  to version 6. Detection scans `/data/app` in the order tiann → KernelSU-Next
  → `com.sukisu.nova` → `com.sukisu.ultra`; with both SukiSU managers installed
  Nova wins (`O3P_KSU_FORK=sukisu` selects the legacy Ultra LKM,
  `sukisu-nova`/`nova` the Nova one), and the legacy Ultra LKM (UAPI 5) and the
  Nova manager (UAPI 6) cannot be mixed; spoofed/random manager package names
  are not auto-detected and need `O3P_KSU_FORK`. The Nova LKM is **statically
  verified only**: 259 undefined symbols all present in the three 6.18.21
  kernel symbol tables (`missing=0`), vermagic flags matching 6.18.32 — it has
  **not** been loaded on hardware. Its payload was `libo3p.so` 2,128,828 B
  sha256 `ef581602…`, `o3p.bin` 90,104 B sha256 `7cd3bb5c…`. It also carried
  the unchanged v3.3.7.2 O1 KernelSU shadow path, the v3.3.6 dual O1
  `selinux_state` constants, the v3.3.5 skip-KSU fallback, the two-step
  confirmation and the v3.3.4 LogBox + custom-LKM loader fixes; no console.
  Older releases: v3.3.6 (`release/o3root2-v3.3.6.apk`, `14,243,344 B`, sha256
  `c53bc16b…`, versionCode 28; O1 dual constants, no shadow mode) remains
  available; v3.3.5 (`14,243,344 B`, sha256 `28dd6652…`, versionCode 25) stays
  at tag `v3.3.5`; v3.3 (`release/o3root2-v3.3.apk`, 14,243,344 B, sha256
  `c98a9ced675abd5086da3c0bd05ff8fd836ae948e3bcaf1895a73414ad3bd21e`) remains
  in git history at tag `v3.3`; v3.2 (`14,239,248 B`, sha256 `64bbc654…`)
  remains at tag `v3.2`.
- **O1 test build v3.3.5-o1-test** (historical),
  `release/test/o3root2-v3.3.5-o1-test.apk`
  (`14,247,440 B`, `sha256 405158cc9fbbd140da1ef38a83d8590e47a09b5480265554c54c3fa18a5ee6a8`,
  versionCode 26 / `3.3.5-o1-test`): v3.3.5 plus the hidden root console. It is
  superseded for O1 by v3.3.6+ because it embeds only the **legacy** O1
  `selinux_state` constant (`0xffffffc082958630`): on OS4.0.5.0 / OS4.0.6.0
  the stale address lands inside `selinux_avc` instead of clearing `enforcing`,
  so this build **fails on the new OTA generation** and remains useful only on
  legacy OS4.0.0.x. It is **not** the O1 tester build for v4.1.1 (that is the
  stable v4.1.1 APK; see `docs/TESTING_O1.md`). The legacy O1 rootd-only path — the
  v3.3.7.4 fallback when shadow mode does not apply — is **community-tested
  once** (GitHub issue #2: `jinghu` / OS4.0.0.16, two clean boots with `uid=0` +
  `@o3p_rootd` in under 10 s); the maintainer has **not** independently
  verified it, and `dijun` / `violin` remain untested. The current O1 generation
  and the v3.3.7.4 shadow path have one community run on 2026-11-15 (`jinghu` /
  OS4.0.5.0: SELinux Enforcing, manager shows the LKM working); the maintainer
  has not repeated it, and the legacy generation's shadow path, reboot-retest
  and manager `su`/module operations are untested. Previous O1 test build
  `release/test/o3root2-v3.3.4-o1-test.apk` (`14,247,440 B`, sha256
  `1a298929…`, versionCode 24) remains in the tree as history.
  Previous test build `release/beta/o3root2-v3.2.1-console.apk`
  (`14,243,344 B`, `sha256 9cba365a…`) remains in the tree as history.
  v2.0 added the multi-LKM blob (KernelSU / KernelSU-Next / SukiSU) with
  manager-based selection; v2.1 makes the probe permission-aware (local manager
  detection, probe-then-payload after granting, unique payload path); v3.0
  replaces the single-reap write with two reaps — an unaligned enforcing-only
  zero at `selinux_state-7` plus the cred swap — and drops the KernelSU init
  patch (KSU's own `setenforce(1)` is safe because `policycap` stays clean).
  v3.1 adds a user-supplied LKM path ("选择 .ko"): the app checks the ELF and
  `.modinfo` (AArch64 `ET_REL`, `name=kernelsu`, same 6.18 series) before the
  run, warns and offers a fallback to the adaptive built-in LKM, and the payload
  re-validates and automatically falls back when the file is unreadable or the
  load fails. v3.1.1 persists that choice in the app files dir (`custom-ko.ko` +
  `custom-ko.meta`), restores it on launch, drops a stale file that no longer
  validates, and clears it on a long press of the module row. v3.2 makes the
  LogBox selectable and copyable (a "复制" link copies the whole log; the output
  view is selectable, and it only auto-scrolls while the reader is already at
  the bottom). The test builds additionally hide a root console
  behind a long press of the version row: three non-skippable confirmations
  (risk dialog, checkbox, then typing `I ACCEPT ROOT RISK`) plus a one-shot
  token guard the activity, and each command goes through the rootd socket
  (uid 0/2000 accepted) after the payload has started. The stable build does
  not compile the console classes at all. v3.3 added a second kernel profile for
  the O1 (XRING) SoC: the payload chooses the `selinux_state` link address at
  runtime from `O3P_SELINUX_PROFILE` (exported by the app for any recognised O1
  device) or `uname().release` (`SELINUX_PROFILE kernel=… base=… src=…`), and
  `Main.checkFirmware()` accepts `dijun` / `jinghu` / `violin`. The v3.3-era
  analysis covered the legacy OS4.0.0.x kernel
  `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` (`sha256 0d9917ca…`,
  `selinux_state 0xffffffc082958630`); the profile first shipped without an O1
  hardware run. The first O1 run (`v3.3.4-o1-test`) showed that the KernelSU
  LKM cannot land under the O1 EL2 hypervisor, so v3.3.5 makes the O1 profile
  skip it (`O3P_NOKSU=1`) and rely on `@o3p_rootd` — no manager, no custom
  `.ko`, Permissive end state. v3.3.6 added the current O1 generation:
  `6.18.21-android17-5-g284297031c53-abogki553682993-4k` (`sha256 1a971c83…`,
  `selinux_state 0xffffffc082959630`) on OS4.0.5.0 / 4.0.6.0, while keeping the
  legacy `g1d099fcb35e0` build (`sha256 0d9917ca…`, `0xffffffc082958630`). The
  v3.3.6 payload carries both constants and selects one from the release
  string (`O3P_SELINUX_PROFILE=o1` no longer forces the legacy one), and the
  gate accepts either analysed build string plus any other
  `6.18.21-android17…-4k` build on an O1 codename in relaxed mode; testers
  reported that v3.3.5 failed on the new OTAs because the stale legacy constant
  lands inside `selinux_avc`. v3.3.7.2 fixes the kCFI type-id mismatch in the shadow shim's tracepoint prototypes (the first hardware run hit `CFI failure at init_module`, `expected type: 0x5a76993b`; the prototypes now use `struct tracepoint *`, matching the kernel's `0x687e7b47`). v3.3.7.2 adds the shadow syscall-table mode on the
  two analysed kernels (KernelSU LKM loads behind the `o3ksu_shadow.ko` shim;
  the rootd-only `O3P_NOKSU=1` path stays as the fallback). The legacy O1
  rootd-only path has one community report (`jinghu`, issue #2) and the
  maintainer has not independently verified it; the current generation and the
  shadow path have one community run on 2026-11-15 (`jinghu` / OS4.0.5.0:
  SELinux Enforcing, manager shows the LKM working). On a recognised O1 device the app shows
  a two-step warning before any payload run (risk dialog, then a
  checkbox that enables 开始提权); nothing starts until both are accepted. The
  bundled LKM set grew to four forks in v3.3.7.3 (SukiSU-Nova v3.0.0 added;
  legacy SukiSU-Ultra stays frozen for the old manager) — see
  `python3 tools/check_lkm_updates.py`. v3.3.7.4 adds the reclaim-v2 payload
  (multi-round engine, pipe coverage, SAFE_ABORT zombie hold) and renames the
  app to **Oxygen Root** (device header lines, display-only LogBox filter,
  log share sheet); O1 behaviour is unchanged. v1.8 (relink-only) and v1.9
  remain in the git history.
- Hardware-verified on `yingtian` / `OS4.0.16.0.XBMCNXM` (cold boot, end-to-end);
  the v3.3.7.4 reclaim-v2 payload was measured by the maintainer on
  `yingtian` / OS4.0.21 (10 cold boots: 8/10 root, 2 `SAFE_ABORT`, 0 panic —
  see `docs/research/SUCCESS-RATE.md`); the v4.0.1 repeat run measured the same
  **8/10** (maintainer-measured), and v4.1.0's payload rebuild only adds the
  companion staging and fork-selection plumbing, so the measurement carries
  over unchanged. v4.1.1/v4.1.2 ship the same payload (they change only the
  companion asset and the app picker), and v4.2.0 rebuilds the same reclaim
  code, so the 8/10 measurement still stands for the default chain. v4.1.0 also has a
  maintainer-measured **status-companion** result on `yingtian` / OS4.0.21: the
  春秋 Native check-Eros run dropped from **8 to 6** flagged items,
  `o3selhide` is absent from `/proc/modules` and `/sys/module`, and the
  remaining 6 items are unrelated to this project. v4.1.1's access-seqno fix
  has a similar single-device measurement: on `yingtian` /
  OS4.0.21.0.XBMCNXM, with KernelSU + the shipped companion, check-Eros 4.6.3
  shows **6** items — the same count as a clean boot with no KernelSU — and
  the "检测 SELinux Policy" card is gone (7 items before the fix). These are
  single-device measurements, not general anti-detection guarantees.
- `lhasa` / `OS4.0.26.0.XPNCNXM` ships the **bit-identical kernel**
  (`sha256 cde87cd7…`); not device-tested.
- Optional **wacom chain** (v4.2.0, default OFF): hardware-verified on
  `yingtian` only — clean-boot App E2E on OS4.0.21 / kernel
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` (Enforcing, no KSU
  before the run; toggle on, one Continue: `WACOM_CHAIN rc=0`,
  `WACOM_KSU_LIVE=1`, KSU live, Enforcing, `boot_id` unchanged, normal
  `/proc/filesystems`, `COMPANION_MODULE_LIVE=1`). legacy O1 and `lhasa` are not adapted (the O1 current kernel is a static profile behind an extra warning); one clean boot is a single data point for this chain, not a rate.
- Boot-only: a reboot removes root and KernelSU (legacy `O3P_SELDIRTY=1`
  paths also lose the permissive SELinux state; the v3 default ends in Enforcing).

## Static compatibility (v4.2.0)

v4.2.0 keeps the v4.0.0.0 / v3.3.7.4 default-chain gate: the app-side gates and
device matrix are unchanged from v4.1.0 (v4.1.1 changed only the companion and
v4.1.2 only the O1 picker), so the compatibility statement below carries over
unchanged for the default chain. The optional wacom chain has a **narrower**
scope — hardware-verified on `yingtian` only; the O1 current kernel has a static-calibrated profile behind an extra warning (no O1 hardware run); legacy O1 and `lhasa` are not adapted:

- **yingtian** (O3): the gate requires the kernel exactly
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`; OS4.0.16, OS4.0.19
  and OS4.0.21 all ship that same kernel blob (`sha256 cde87cd7…`), so all
  three are supported; maintainer-tested on OS4.0.21. Also the only device hardware-tested for the optional wacom chain (clean-boot App E2E, 2026-11-25).
- **lhasa** (Xiaomi 18 Fold, OS4.0.26.0): the same kernel blob
  (`sha256 cde87cd7…`) and the same version string → the gate passes and every
  static offset applies; not device-tested (unchanged claim). The wacom chain
  is **not adapted** to it (per-kernel constants/symbols needed).
- **O1** (`dijun` / `jinghu` / `violin`): only the two analysed kernels (legacy
  `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` and current
  `6.18.21-android17-5-g284297031c53-abogki553682993-4k`) enable shadow mode.
  v4.2.0 keeps v4.1.0's default **Traditional** (tiann manager + shadow table;
  v4.1.2 fixed the custom-`.ko` picker) and its **Adaptive** option (experimental: tiann / KernelSU-Next /
  SukiSU-Ultra / SukiSU-Nova chosen from the installed manager) plus a custom
  `.ko` accepted after `O1LkmValidator`; the Traditional path has one community
  run on
  `jinghu` / OS4.0.5.0 (2026-11-15), the maintainer has not independently
  verified O1, the adaptive/custom-`.ko` paths have no O1 hardware run, and the wacom chain is not adapted on legacy O1 (toggle hidden); the O1 current kernel shows it only behind the extra static-profile warning. Any
  other `6.18.21-android17…-4k` kernel on an O1 codename falls back to the
  rootd-only "loose" profile (no KernelSU, SELinux may stay Permissive,
  best-effort offsets) — documented risk, not a v4 regression.
- **wacom chain (v4.2.0, optional)**: `yingtian` only. The chain needs its
  own per-kernel constants/symbols (KASLR leak source, `input_dev` /
  `input_handle` / `input_handler` offsets, `file_systems`, `init_task` /
  `task_struct`, `init_cred`, `ksu_relink` symbol resolution), so O1 and
  `lhasa` are not adapted (legacy O1 hides the toggle; O1 current shows it behind an extra warning). Never claim the
  wacom chain on a device without a clean-boot App E2E.
- Anything else (e.g. OS3 / `6.6` kernels) is rejected by the firmware gate.

## Fast commands

```bash
bash scripts/verify.sh            # static checks + optional builds (run before commit)
bash scripts/fetch-toolchain.sh   # android.jar, build-tools r34, Shizuku jars, pyelftools

# payload  (needs an NDK clang)
NDK_CC=/path/to/ndk/.../aarch64-linux-android35-clang bash payload/build-payload.sh
# reference result: 97,152 B payload (o3p.bin, sha256 00cea326…2e05);
# libo3p.so 2,135,876 B, sha256 59b396a8…c5cd
# (wacom assets are committed prebuilts in payload/o3w/prebuilt/ and are staged
# into the APK by app/build.sh; no extra toolchain step)

# O1 shadow shim (needs the DDK android17-6.18 kdir; app/build.sh copies it by default)
make -C /path/to/ddk/kdir/android17-6.18 M="$PWD/payload/shadow" \
     ARCH=arm64 LLVM=1 LLVM_IAS=1 CC=clang modules
# -> payload/shadow/o3ksu_shadow.ko (19,288 B, sha256 1acab527…)

# status companion (same DDK tree; app/build.sh requires it by default)
make -C /path/to/ddk/kdir/android17-6.18 M="$PWD/payload/companion" \
     ARCH=arm64 LLVM=1 LLVM_IAS=1 CC=clang modules
# -> payload/companion/o3selhide.ko (224,496 B, sha256 4c6eb682…0be213)

# app (needs SDK + Shizuku jars + your keystore; see docs/BUILD.md)
ANDROID_JAR=... BUILD_TOOLS=... SHIZUKU_JARS=... \
KEYSTORE=... KS_PASS=... KEY_ALIAS=... KEY_PASS=... bash app/build.sh

# test build (hidden root console; version/versionCode are overridable)
ANDROID_JAR=... BUILD_TOOLS=... SHIZUKU_JARS=... \
KEYSTORE=... KS_PASS=... KEY_ALIAS=... KEY_PASS=... \
PAYLOAD=... BETA=1 BETA_VERSION=4.2.0-o1-test BETA_CODE=40201 bash app/build.sh
```

## Map

| path | what lives there |
|---|---|
| `payload/o3p.c` | the exploit payload (C): UAF trigger, multi-round page reclaim (skb spray default + pipe engine, `O3P_RECLAIM`/`O3P_PIPES`/`O3P_ROUNDS`/`O3P_ROUNDMS`/`O3P_CHURN_ROUND`), SAFE_ABORT zombie hold, RB write primitive, two stages, KASLR slide, KernelSU runtime loader (kallsyms first, relink fallback), O1 shadow-shim loader (`O3P_O1_SHADOW`), O1 fork selection (`O3P_KSU_FORK`), legacy init patch (`O3P_CODEPATCH=1`), status-companion staging + `finit_module` load (`O3P_COMPANION_KO` / `O3P_COMPANION_PARAM`), optional `O3P_ROOT_CHAIN=wacom` branch for the wacom chain, rootd |
| `payload/o3w/` | optional self-developed wacom chain: `o3w.c` (HID wacom UAF → 8-byte writes → `file_systems` arbitrary read → `cred`/`real_cred` → root daemon), committed `prebuilt/{o3w,fixcred.ko,fsfix.ko,ksu_relink}` staged into the APK assets by `app/build.sh`; design + M5 result in `docs/research/CVE-2026-99491.md` |
| `payload/ksu/` | `ksu_symtab.h` (union of 248 KernelSU symbols from upstream forks), `mksymtab.py` (regen single-LKM table), `relink_ksu.py` (offline relinker reference) |
| `payload/lkm/` | official `android17-6.18` LKMs (GPL-3.0, unmodified): KernelSU v3.3.1, KernelSU-Next v3.4.2, legacy SukiSU-Ultra v4.2.1-r2 and SukiSU-Nova v3.0.0 (619,984 B) |
| `payload/shadow/` | `o3ksu_shadow.c` (GPL-2.0 shadow syscall-table shim: kprobe redirection, KSU dispatcher slot, deferred `sys_enter` registration), `Makefile`, committed `o3ksu_shadow.ko`, `README.md` (cfg v3 + build) |
| `payload/companion/` | `o3selhide.c` (GPL-2.0 status companion: SELinux status-page fake, `/sys/fs/selinux/access` av_decision seqno rewrite 2→1 for app uids ≥ 10000 (v4.1.1), `hide_self` from `/proc/modules` + `/sys/module`, `filter_ksu` kprobe/transaction filter), `Makefile`, committed `o3selhide.ko` (224,496 B) |
| `app/src/o3/st/root1/` | Java: `Main` (UI/state machine, O1 shadow gate + risk dialog + Traditional/Adaptive module-mode row, custom-`.ko` adoption dialog, wacom-chain toggle, SAFE_ABORT reboot gate), `PayloadRunner` (stages the shadow shim, the status companion, a custom `.ko` and the wacom assets), `WacomWarning` (wacom-chain warning dialog), `CustomKo`+`KoResult` (O3 ELF/.modinfo validation), `O1LkmValidator` (O1 shadow custom-`.ko` validator: ELF/.modinfo/symbols/CALL26/magic/vermagic → OK/WARN/FAIL), `O1Warning`, `LongClearKo` (long-press clear), `StateProbe`, `RecoverRunner` (legacy guard; disabled in v3), `ManagerInstaller`, listeners; `BuildInfo` (version + console + `O1_SHADOW` switches), `ClickCopyLog`, `ClickLogFilter` (display-only verbosity cycle), `DeviceNames` (header marketing/codename/support lines), `LogShareProvider` (read-only `content://o3.st.root1.logs/…` for `导出日志`), `SafeAbortTask` (posts the reboot-required UI); beta-only `ConsoleEntry` (reflective entry), `ConsoleGate` (three-step gate), `ConsoleActivity`+`ConsoleTask` (terminal) |
| `app/build.sh`, `payload/build-payload.sh`, `scripts/*` | build entry points |
| `docs/` | ARCHITECTURE (design + porting), SECURITY (risks/cleanup), BUILD, TESTING_O1 (tester guide), O1_KERNELSU_SHADOW (shadow design), PROFILES (O3/O1 release policy), APP_O3_ROOT (dev log), MIRRORS, OTA/kernel report, wacom chain research + M5 result (`docs/research/CVE-2026-99491.md`), CVE feasibility, evidence PNGs, research notes (SUCCESS-RATE) |
| `tools/` | OTA extraction / boot image unpack / BTF+disasm checks / `check_lkm_updates.py` |
| `release/` | prebuilt APK + SHA256SUMS |

## Invariants — do not "clean up"

1. **Kernel profile constants are load-bearing.** `INIT_USER_NS_STATIC`,
   `SELINUX_STATE_STATIC`, probe offsets, BTF offsets and `ksu_symtab.h` are
   tied to this exact kernel build. Don't reformat or "simplify" them; changing
   them without a matching image = kernel oops. The O1 profile carries two
   `selinux_state` constants — `SELINUX_STATE_O1_LEGACY_STATIC`
   (`0xffffffc082958630`, OS4.0.0.x) and `SELINUX_STATE_O1_CURRENT_STATIC`
   (`0xffffffc082959630`, OS4.0.5.0 / OS4.0.6.0) — and picks one from the
   release string; do not collapse them back to a single address. Shadow mode
   applies **only** to the two analysed kernels; a new generation needs an
   entry in `O1Profile.KERNELS[]`, a matching release-string detection in the payload,
   and its own validation before it may enable shadow mode.
2. **v3 applies no KernelSU init patch by default — keep it that way.**
   The network break is fixed at the source: stage 0 zeroes only the
   `enforcing` byte (8-byte unaligned zero at `selinux_state-7`, leaving
   `initialized`/`policycap` intact), so when KernelSU restores Enforcing the
   Wi-Fi path stays healthy. `KSU_CODEPATCH skip` is the expected line.
   `O3P_CODEPATCH=1` restores the legacy patch (dynamic `.rela.init.text`
   rewrite, offsets `0x144` tiann / KernelSU-Next, `0x178` SukiSU) for
   comparison only. Do **not** patch the `bl setenforce` slot with a literal
   NOP: that slot carries a `CALL26` relocation, the loader rewrites it, and
   the result is `Undefined instruction` with the module stuck in `coming` (see
   `docs/APP_O3_ROOT.md`). The O1 shadow flow patches two CALL26 sites in the
   **in-memory copy** of the tiann LKM with the safe rewrite (`mov w0,#0` plus
   an `R_AARCH64_NONE` relocation): its `tracepoint_probe_register_prio` call
   (`.init.text+0x420`), so the shim can register KSU's `sys_enter` handler
   last; and KSU's own late-load `setenforce(true)` (`.init.text+0x148`) —
   otherwise KSU restores Enforcing before the payload can resolve the module
   symbols through `/proc/kallsyms`. Once the shadow table is live the payload
   writes `1` to `/sys/fs/selinux/enforce` itself (`SELINUX_RESTORE`), so the
   device still ends in Enforcing. The committed LKM file stays unmodified and
   this applies only with `O3P_O1_SHADOW=1`.
3. **The write primitive can only write `0` or a controlled-page pointer.**
   It writes `[forged_node]` and dereferences `parent = value & ~3`, so `0x100`
   would be dereferenced. Don't "just write 0x0100".
4. **`real_cred` is not replaced.** Never call `finit_module` in-process — a
   fresh exec is required (`fork` + `sh -c insmod`). In-process load BUGs in
   `commit_creds` (`task->cred != task->real_cred`).
5. **v3 stage 0 no longer pollutes `policycap`.** The 8-byte unaligned zero at
   `selinux_state-7` clears `enforcing` (and the adjacent `notif_lock`
   pending/tail bytes), so Enforcing is safe and the app
   ships no recovery guard. Only the legacy `O3P_SELDIRTY=1` path dirties
   `policycap[]`; if used, any `setenforce 1` freezes Wi-Fi TX until
   `setenforce 0` or reboot.
6. **rootd protocol**: abstract socket `@o3p_rootd`, `SO_PEERCRED` only accepts
   uid 0/2000, one command per connection, terminated by `__EXIT=<n>`. Do not
   reintroduce world-writable command files in `/data/local/tmp`.
7. **Shizuku must be in shell mode** (`uid=2000`, `u:r:shell:s0`). Root-mode
   Shizuku runs in `u:r:ksu:s0`, and KSU's bounded domain rejects exec of the
   payload.
8. **Release hygiene**: `android:debuggable` stays off; the firmware gate in
   `Main.checkFirmware()` must match the kernel/branch the payload was built
   for (`yingtian`/`lhasa`).
9. **A custom `.ko` is untrusted input.** `CustomKo.java` (O3) /
   `O1LkmValidator.java` (O1 shadow) in the app and `ko_validate()` (payload)
   are the only gates: keep them in sync, never remove the automatic fallback to
   the embedded blob when the custom file is unreadable, rejected or fails to
   load, and keep the O1 validator's forced-FAIL path explicit (`仍然尝试`).
   The checks are compatibility checks, not a security boundary — a module that
   passes still runs in the kernel.

10. **KernelSU loading is runtime-resolved by default.** `kallsyms_patch()`
   collects the module's UNDEF names, temporarily writes `0` to
   `/proc/sys/kernel/kptr_restrict`, resolves addresses through
   `/proc/kallsyms`, and always restores the old value before `insmod`.
   `O3P_RELINK_ONLY=1` forces the embedded 248-symbol table + slide path
   (offline fallback if kallsyms ever stops exposing addresses). Upstream LKMs
   (tiann, KernelSU-Next, legacy SukiSU-Ultra, SukiSU-Nova) all load; their
   manager packages and ksud differ, so swapping forks also means swapping the
   manager APK/ksud. SukiSU Nova needs the `com.sukisu.nova` manager with kernel
   UAPI 6; the legacy `com.sukisu.ultra` manager (UAPI 5) cannot enable module
   features against the Nova LKM and vice versa.
   The O1 shadow shim was designed for tiann v3.3.1 (`O3P_KSU_FORK=tiann`,
   still the Traditional default): it depends on that LKM's
   `ksu_syscall_dispatcher` / `ksu_dispatcher_nr` / `ksu_install_fd` /
   `ksu_sys_enter_handler` symbols and its `ksu_patch_text` table-write
   behaviour. Missing symbols make the payload unload the LKM
   (`O3SHADOW_ROLLBACK`) rather than leave it broken. v4.1.0 can
   also pick the fork through the experimental Adaptive mode or a validated
   custom `.ko` (both unchanged in v4.1.1), but the same shim contract binds every fork — a fork that lacks
   these symbols must take the rollback path, not a half-applied shadow. The
   status companion (`o3selhide.ko`) is **not** a KernelSU fork: it loads
   before KSU and must stay independent of the fork choice.

11. **SAFE_ABORT semantics are load-bearing.** Never reintroduce
   `release_task()` on a task whose timer tree still references a reclaimed
   page: the payload must hold the zombie until reboot when it cannot prove
   ownership (`SAFE_ABORT reason=… zombie=1 reboot_required=1`,
   `/data/local/tmp/o3p_safe_abort`). `O3P_LEGACY_REAP=1` is a debugging escape
   hatch only — do not make it the default and do not document failure as safe.
   The app-side boot_id gate (button `重启设备后重试`, runs blocked until
   `readBootId()` changes) is part of the contract; don't soften it. The LogBox
   filter is **display-only**: 复制 and 导出 must keep the complete log, and
   `LogShareProvider` must stay read-only/non-exported.

12. **The wacom chain is an optional branch — keep the default path untouched.**
    `O3P_ROOT_CHAIN=wacom` is the only switch: when it is unset the payload must
    behave exactly as v4.1.2. The App must keep the toggle default-OFF, warning-gated, hidden on legacy O1
    and shown on the O1 current kernel only behind the extra static-profile
    warning, and must fall back to the default chain when
    asset staging fails. The safety contract is load-bearing — set
    `panic_on_oops=0` + permissive before the triggers, restore `file_systems`
    with `fsfix.ko` and verify `/proc/filesystems` before continuing, and never
    hold or reap a zombie (the chain has no `SAFE_ABORT` / `release_task()`
    path).

## Verified / not verified

Verified on hardware (v3.0): full cold-boot chain (`uid=0` + full caps),
KernelSU `Live` with **no init patch**, manager auto-open, Enforcing end state
with healthy network (`ping`/`nc`) and unchanged `boot_id`. v3.1 and v3.1.1 were re-verified on the same device on
2026-11-01: adaptive cold boot (`KSU_BLOB v2 tag=3 matched=1`,
`KSU_MODULE LIVE`), custom tiann v3.3.1 picker (warning accepted, persisted
across force-stop/restart), forced 6.6.000-vermagic module (`CUSTOM_KO force
reason=kernel_series_mismatch` -> relink -> `KSU_MODULE LIVE`), and long-press
clear. v3.2 and v3.2.1-console were verified on the same device on 2026-11-01:
the stable build shows the selectable LogBox with the 复制 action and no
console entry on a long press, while the beta build passed all three gate
steps, opened the console with its one-shot token, and ran `id` as uid 0
through the rootd socket (`[exit 0]`); copying the console output into the
clipboard was verified by pasting it back. The automatic fallback branch was
not exercised on hardware (the forced
module still loaded) and remains desktop-tested. The v3.3 O1 profile was
compared with the yingtian kernel symbol-by-symbol/BTF/config/instruction-wise
(see `docs/AGENT_HANDOFF.md`); the legacy O1 rootd-only path is now
**community-tested once**, not maintainer-verified: issue #2 reported two
clean boots on `jinghu` (OS4.0.0.16) with `uid=0` + `@o3p_rootd`. The first
O1 run (`v3.3.4-o1-test`) showed the KernelSU LKM cannot land under the O1 EL2
hypervisor, so `v3.3.5-o1-test` sets `O3P_NOKSU=1` on O1 and serves root only
through `@o3p_rootd` (no manager, no custom `.ko`, Permissive end state).
v3.3.6 adds the current O1 generation (`g284297031c53`, `sha256 1a971c83…`,
`selinux_state 0xffffffc082959630`): it was statically compared with the
legacy build on 2026-11-14 (only the `selinux_state` offset differs), so the
payload and gate know about it, but its fix has not been run on hardware as its
own build — v3.3.7.2 carries it and the 2026-11-15 run exercised the
current-generation constants.
v3.3.7.2 adds the O1 shadow syscall-table mode: it changes kernel dispatch
behaviour (the shim redirects `invoke_syscall` and defers KSU's `sys_enter`
registration). The shadow path succeeded once on community hardware
(`jinghu` / OS4.0.5.0, 2026-11-15: SELinux Enforcing, KernelSU manager shows
the LKM working; `docs/evidence/o1-shadow-success-2026-11-15/`); the maintainer
has not repeated it. Do not describe v3.3.7.2 O1 KernelSU as maintainer-verified.
v3.3.7.3 adds the SukiSU-Nova LKM as the fourth bundled fork (tag 4) and the
`com.sukisu.nova` manager-package detection; it is **statically checked only** —
259 undefined symbols all resolve in the three 6.18.21 kernel symbol tables
(`missing=0`), vermagic flags match `6.18.32`, and it has **not** been loaded on
hardware. O1 behaviour is unchanged in v3.3.7.3 (shadow mode stays tiann-only;
rootd remains the fallback).
v3.3.7.4 (2026-11-16) is **maintainer-verified on yingtian** for the reclaim-v2
payload: 10 cold boots on OS4.0.21 / kernel
`6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` gave **8/10 root** with
2 `SAFE_ABORT` (`NO_RECLAIM`), 0 observed panic, 1.9 attempts on average and an
81 s slowest cycle including the 55 s boot wait; the app end-to-end run hit a
first-boot `SAFE_ABORT`, required a reboot, and the second boot brought KernelSU
up in ~6 s (Enforcing, SukiSU Nova manager `LKM / 自定义 / 越狱模式`, hook
`Tracepoint Syscall Redirect`). That is a success-rate measurement on one
device/build, not a guarantee: the 80 % vs ≥ 90 % gap is open (page retention),
and `SAFE_ABORT` failure is not panic-free if the holding payload is killed.
The v3.3.7.4 UI changes (Oxygen Root rename, device header lines, LogBox filter
and log share sheet) were exercised on the same run; the LogBox filter and the
share-sheet path are app-level checks, not kernel verification. O1 behaviour is
unchanged in v3.3.7.4 and the O1 verification status above still applies
verbatim — do not describe O1 as maintainer-verified.
v4.0.0.0 (2026-11-17) was a **packaging/identity release** with a payload
byte-identical to v3.3.7.4 and unchanged app-side gates, so the v3.3.7.4
maintainer measurements carried over verbatim; it added only the launcher icon,
the liquid-oxygen palette and the 4.0.0.0 / code 40000 version identity, and
`scripts/verify.sh` checked APK sha256 `0068c417…2bc939`, versionName
`4.0.0.0`, versionCode 40000, no console activity, the payload hashes and the
shim hash. v4.0.1 (2026-11-17) added the **status-only** companion LKM
(`assets/o3selhide.ko` 211,440 B) plus the payload staging for it
(`O3P_COMPANION_KO`); its repeat cold-boot run on `yingtian` / OS4.0.21
measured **8/10** (maintainer-measured), same as v3.3.7.4. v4.1.0 (2026-11-17)
adds companion v4 (`hide_self` + `filter_ksu`), the O1 Traditional/Adaptive
module mode and the O1 custom-`.ko` validator, and rebuilds the payload
(`libo3p.so` `4af538d9…`, `o3p.bin` `d565ac11…`) while keeping the reclaim /
`SAFE_ABORT` configuration frozen — so the 8/10 success-rate measurement still
stands unchanged. `scripts/verify.sh` checks the v4.1.0 packaging: APK sha256
`b21f0fa9…f976f409`, versionName `4.1.0`, versionCode 40100, no console
activity, the payload/shim hashes and the release SHA256SUMS. v4.1.1
(2026-11-18) is a companion-only patch over v4.1.0 — the payload, shim and app
are unchanged — and `scripts/verify.sh` checks the v4.1.1 packaging (APK sha256
`8abf0f26…f92a465b`, versionName `4.1.1`, versionCode 40101, the payload/shim
hashes and the new companion hash `4c6eb682…`). v4.1.2 (2026-11-21) is the O1
custom-`.ko` picker fix (APK sha256 `5b6db51f…943a62b8`, versionCode 40102;
payload/companion/shim unchanged). v4.2.0 (2026-11-25) is the
optional-wacom-chain release (APK sha256 `a7e9746a…528b38`, versionName `4.2.0`,
versionCode 40200; payload rebuilt `libo3p.so` `59b396a8…` / `o3p.bin`
`00cea326…` with the default-chain code unchanged, plus the wacom assets `o3w`
34,416 B, `fixcred.ko` 192,960 B, `fsfix.ko` 189,280 B, `ksu_relink`
11,768 B; companion/shim unchanged). The status
companion's 8→6 check-Eros result and the v4.1.1 access-seqno result (6 items =
clean-boot baseline, SELinux-policy card gone) are **maintainer-measured
single-device** runs, not independent verification; O1 hardware status is
unchanged
(`community-tested once` on `jinghu` / OS4.0.5.0, maintainer not independently
verified), the 8/10 figure remains yingtian-only, and the O1
adaptive/custom-`.ko` paths have no O1 hardware run.
v3.3.4 was re-checked on yingtian (2026-11-05): a 65-section SukiSU 4.3.0 LKM loads via
the kallsyms path (`KSU_LOADER kallsyms found=251 missing=0`, `KSU_INSMOD_OUT:
[rc=0`, `KSU_MODULE LIVE`), and the LogBox keeps the newest line pinned at the
bottom while leaving a manually scrolled-up view alone. v1.8–v2.1 had
additionally verified the old guard/recovery UI and network health while
Permissive (both removed in v3.0). The v2.0 release APK was cold-boot tested; v2.1 was cold-boot tested with a revoked Shizuku permission (grant → probe → automatic payload)
end-to-end on three images (only the tiann manager, only KernelSU-Next, only
SukiSU): each time the app detected the manager, the payload selected the
matching embedded LKM and the matching manager came to the foreground;
`O3P_RELINK_ONLY=1` still falls back to the 248-symbol union.

Not verified (independently): **O1 hardware** beyond two community reports —
the legacy rootd path (`jinghu`, issue #2) and one shadow run on the current
generation (`jinghu` / OS4.0.5.0, 2026-11-15). The v3.3.6 constant fix has not
been run as its own build (v3.3.7.2 carries it), the rootd path on the current
generation, the shadow path on the legacy generation, `dijun`/`violin`, reboot
stability, and manager `su`/authorization/module install remain unverified; the
maintainer has not repeated the shadow run. The v4.1.0 Adaptive module mode and
the O1 custom-`.ko` path (unchanged through v4.2.0) have never been run on O1
hardware, and the status companion has only the maintainer's single-device
check-Eros measurements (no independent evidence bundle). The SukiSU-Nova LKM (v3.3.7.3,
tag 4) is static-checked only and has never been loaded on hardware. The v4.2.0
wacom chain has exactly one clean-boot App E2E (`yingtian`) and no independent
reproduction; legacy O1 / `lhasa` are not adapted (the O1 current kernel is static-only behind an extra warning) and the chain is default-off. The maintainer has not reproduced issue #2 (see
`docs/TESTING_O1.md`); `dijun` / `violin` untested; `lhasa` hardware;
**original Shizuku** (we use the official `dev.rikka.shizuku` API,
but only ShizukuX 13.7 was exercised); `/system/bin/su`
appears only after KernelSU's first root request.

Negative results — don't repeat without a new idea (details in
`docs/AGENT_HANDOFF.md`):

- io_uring ring pages **cannot** reclaim the freed order-1 `posix_timers` slab
  (setup allocates order-0/vmalloc; measured 0 hits).
- `AF_PACKET` `PACKET_TX_RING` (8 KB blocks) **does** reclaim order-1 pages at
  93.5% — but needs `CAP_NET_RAW`, which the pre-root shell/App domain lacks.
- Forging `cred_security_struct.sid = 1` gives `unlabeled`, and KernelSU's
  `hook_file_open` dereferences the fake blob → oops (SID route unusable with
  KSU loaded).

## Build traps

- `d8` chokes on **anonymous/inner classes** (internal NPE) and doesn't accept
  directories; keep top-level classes and pass `build/classes/**/*.class`.
- Git Bash + `javac`: classpath wildcard `build/cp/*`; `;` does not work.
- Windows: pass `E:/forward/slash` paths to `java`/`aapt2`/`zipalign`
  (`/e/...` is bash-only). The scripts auto-add `.exe`.
- Python-generated C/Java: heredoc turns `\n` into a real newline — build such
  strings with `chr(92)+'n'`, or write the file with the editor tool.
- `aapt2 link` needs a prior `aapt2 compile --dir res`; `-A assets` ships the
  bundled KernelSU manager and the shadow shim.
- Don't commit CRLF churn for `payload/*.c`; the index normalizes to LF.
- `BETA=1` writes `build/gen/BuildInfo.java` (`CONSOLE=true`,
  `O1_SHADOW=$SHADOWBOOL`, `VERSION=$BETA_VERSION`, default `3.2.1-console`) and
  a generated `build/AndroidManifest.xml` (versionCode `$BETA_CODE`, default 18,
  `ConsoleActivity` entry). The stable build compiles the tracked
  `BuildInfo.java` (`CONSOLE=false`, `O1_SHADOW=true`, `4.2.0`) and excludes
  `ConsoleActivity.java`/`ConsoleGate.java`; `Main` reaches the gate only
  via `ConsoleEntry` reflection, so never link `ConsoleGate` from stable
  code.
- `SHADOW=1` is the default for both variants: `app/build.sh` requires the shim
  (`payload/shadow/o3ksu_shadow.ko`, or `SHADOW_KO=…`) and copies it to
  `build/assets/o3ksu_shadow.ko`. `SHADOW=0` builds an app without the asset;
  the O1 shadow path then logs the missing-asset fallback and uses the rootd
  path. Do not delete the shim from the repo without keeping `SHADOW=0` builds
  in mind.
- `app/build.sh` also requires the **status companion** by default:
  `payload/companion/o3selhide.ko` (or `COMPANION_KO=…`) is copied to
  `build/assets/o3selhide.ko`. Keep the committed `.ko` and its source in sync
  and rebuild it with `make KDIR=…` in `payload/companion/`; removing the asset
   is a release change, not a build cleanup.
- `app/build.sh` stages the optional wacom assets when `payload/o3w/prebuilt`
  exists (`WACOM_PRE=…` default): `o3w`, `fixcred.ko`, `fsfix.ko` and
  `ksu_relink` are copied to `build/assets/`. Keep the committed prebuilts in
  sync with the APK; if the directory is missing the build still succeeds but
  the App reports the assets as missing and the wacom toggle is unavailable.
- Keep the log box selectable and copyable: don't drop
  `setTextIsSelectable(true)`; auto-scroll must stay conditional on being
  near the bottom. The v3.3.7.4 verbosity filter (unchanged through v4.2.0) is display-only —
  never make it drop lines from 复制 or 导出, and keep `LogShareProvider` read-only
  (external-files-dir files only, `exported="false"`).

## Device testing checklist

1. Shizuku running in shell mode: `ps -A -o UID,LABEL,ARGS | grep shizuku_plus_server`
   → `2000 u:r:shell:s0`.
2. Install: `adb install -r release/o3root2-v4.2.0.apk`; if MIUI says
   `INSTALL_FAILED_USER_RESTRICTED`, allow install-via-USB or, with root,
   `pm install -r -d`. Version code 40200 installs over v4.1.2 (40102), v4.1.1
   (40101), v4.1.0 (40100), v4.0.1 (40001), v4.0.0.0 (40000), v3.3.7.4 (33) and
   every older build; the older APKs still in `release/` are v3.3.6 (28),
   v3.3.5 (25) and v3.3, which need an uninstall before installing them over
   v4.2.0. A locally built verify variant (`4.2.0-o1-test`, code 40201) installs
   over 40200 and must be uninstalled before returning to the release.
3. Open the app, grant Shizuku permission, press Continue; wait 20–120 s.
   The default chain runs. The optional **Experimental Wacom kernel chain**
   row (below the version row, default off, warning confirmation) switches
   Continue to the wacom chain — `yingtian` only, experimental.
4. Success markers: `★ UIDNOW uid=0`, `KSU_INSMOD_OUT:[rc=0]`,
   `★ KSU_MODULE LIVE`, manager in foreground (`am start` log + `top ->`).
   On O1 the shape depends on the path: shadow mode shows
   `KSU_TP_NOP n=1 off=0x…` → `KSU_MODULE LIVE` → `O3SHADOW_PREP got=6` →
   `O3SHADOW_SYM got=5` →    `O3SHADOW_LOAD rc=0` and opens the manager
   (Enforcing); the status companion loads before KernelSU (`COMPANION load
   rc=0 …` plus `o3selhide:` lines); if you see `O3SHADOW_ROLLBACK`, KernelSU was unloaded again and
   success is judged on the rootd lines instead (see `docs/TESTING_O1.md`).
   With the **Experimental Wacom kernel chain** toggle on (v4.2.0, `yingtian`
   only) the success shape is different and shorter: `WACOM_CHAIN rc=0` then
   `WACOM_KSU_LIVE=1`, KernelSU live, and `/proc/filesystems` must still start
   with `nodev sysfs` (the default-chain KSU/reclaim markers do not appear).
   Two reclaim-stage outcomes are documented, not failures (introduced in
   v3.3.7.4, unchanged in v4.1.1): `SAFE_ABORT reason=…
   zombie=1 reboot_required=1` means the payload refused to reap an unowned
   timer tree — the app shows `重启设备后重试` and blocks runs until the reboot
   changes `boot_id` (one abnormal reboot may appear; expected), and
   `BAD_OFFSET_REPAIR … -> pipe coverage` means the attempt switched to the pipe
   engine automatically.
5. Health: `getenforce` = Enforcing (v3; legacy dirty write ends Permissive), `ping <gateway>`, `nc 223.5.5.5 443`,
   `cat /proc/sys/kernel/random/boot_id` unchanged.
5.5 If the run failed and you want to retry: check `shizuku_plus_server` is
   still `2000 u:r:shell:s0`. After any KernelSU grant ShizukuX may restart in
   root mode (`u:r:ksu:s0`), whose bounded-transition domain refuses to exec the
   payload — restart the Shizuku server (or reboot) back to shell mode before
   pressing Continue again.
6. Rollback: reboot; optional `rm -f /data/local/tmp/o3p* /data/local/tmp/o3ksu_shadow.ko /data/local/tmp/o3shadow_report.txt`
   and uninstall.
7. Test console (test build only): install the test APK, start the payload
   once so rootd is running, long-press the version row, and pass the three
   confirmations; `id` must print `uid=0`. Stable must show no console entry
   on the same long press.
8. O1 (`dijun` / `jinghu` / `violin`): follow `docs/TESTING_O1.md`. The two
   analysed kernel builds are legacy OS4.0.0.x
   `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` and current
   OS4.0.5.0 / OS4.0.6.0
   `6.18.21-android17-5-g284297031c53-abogki553682993-4k`. On these builds the
   app enables **shadow mode** and logs `固件门禁通过（O1 影子模式：…）`; the
   default **Traditional** mode requires the tiann KernelSU manager (the app
   installs the bundled manager APK if missing), the experimental **Adaptive**
   mode expects the fork it will load, and a custom `.ko` is accepted only after
   `O1LkmValidator` approves it. Another
   `6.18.21-android17…-4k` build logs `固件门禁通过（O1 宽松模式：…）` and cannot
   use the shadow path (warning: the build was not statically analysed). Expect
   `SELINUX_PROFILE kernel=… base=0xffffffc082959630 src=env` on the current
   build, or `base=0xffffffc082958630 src=env` on legacy, then the shadow
   markers above and `ENFORCE:[1]`/Enforcing at the end. Fallback (loose
   kernel, missing shim asset, `O3SHADOW_ROLLBACK`): the run continues on the
   rootd-only path — `SELWRITE target=0x…959629` (`0x…958629` on legacy),
   `ENFORCE:[0]`, `★ UIDNOW uid=0 euid=0 gid=0`, `ROOTD`/`@o3p_rootd`,
   `FULLROOT armed=1`, SELinux Permissive, no manager and no
   `/system/bin/su`; report the export even when it fails. v3.3.5 and older
   (including `v3.3.5-o1-test`) embed only the legacy constant and **fail on
   OS4.0.5.0 / OS4.0.6.0**; v3.3.6 fixes the constants but has no shadow mode —
   use v4.2.0 for the shadow path (the Traditional O1 flow is unchanged from
   v3.3.7.4; v4.1.0 added the experimental Adaptive/custom-`.ko` options,
   v4.1.2 fixed the custom-`.ko` picker, and v4.2.0 keeps that unchanged and hides the wacom-chain toggle on legacy O1
   (the O1 current kernel shows it behind the extra static-profile warning)). The legacy rootd path has one community
   report (`jinghu`, issue #2); the shadow path succeeded once on the current
   generation (`jinghu` / OS4.0.5.0, 2026-11-15) but has not been repeated and
   is untested on the legacy generation and on `dijun`/`violin` — never claim
   maintainer verification.

| symptom | meaning / action |
|---|---|
| `VERDICT NO_RECLAIM` repeated | race is probabilistic; retry (1–6 attempts typical), reboot if stuck |
| `SAFE_ABORT reason=… zombie=1 reboot_required=1` | v3.3.7.4 `SAFE_ABORT` contract (unchanged in v4.1.1): the payload refused to reap a task whose timer tree references a page it does not own. The zombie is held until reboot; the app blocks runs (`重启设备后重试`) until `boot_id` changes. Reboot, then retry — one abnormal reboot may appear, expected |
| `BAD_OFFSET_REPAIR … -> pipe coverage` | the forged node landed outside the skb window; the payload switched that attempt to the pipe engine. Automatic recovery, not a failure |
| `固件门禁未通过` | kernel/fingerprint mismatch — new profile needed |
| `O3SHADOW_ROLLBACK` | shim load/report failed and KernelSU was unloaded again; expected fallback to rootd, check the preceding `O3SHADOW_*` line |
| network dead after KernelSU | only with legacy `O3P_SELDIRTY=1`: polluted policycap + Enforcing → `setenforce 0` or reboot |
| `KSU_CODEPATCH … -2` | only with legacy `O3P_CODEPATCH=1`: the `setenforce` relocation was not found (unique-scan fallback failed) — check the LKM |
| manager not opening | check the app install path/package, and that KSU manager package exists |

## Hygiene before commit

```bash
bash scripts/verify.sh
```

It checks: shell/Python syntax, required files, `ksu_symtab.h` count, release
APK checksum, tracked secrets, and scans every file (including binaries) for
device serials, host paths, keystore names/passwords, packet-capture-style
identifiers (MAC/BSSID/SSID/IP). If it fails, fix the match — do not weaken the
check.

Rules: never commit `tools/` (SDK/NDK/Shizuku jars), `app/build`,
`payload/build`, `*.p12/*.jks`, `env.sh`, OTA zips, `.img`, or real device
identifiers. Third-party licenses (`NOTICE.md`, `third_party/NOTICE.md`) must
stay accurate — KernelSU (LKM + manager APK) is GPL-3.0, and both the shadow
shim and the status companion are original GPL-2.0 code with no third-party
binary content.

## Where to start for a task

- **Port to another kernel/device**: `docs/ARCHITECTURE.md` → "Porting"; then
  regenerate `payload/ksu/ksu_symtab.h`, update constants, re-locate the KSU
  patch offset (only if you keep the legacy `O3P_CODEPATCH=1` path), update the
  app gate and the shadow-mode opt-in, and test cold boot.
- **App/UI/feature work**: `app/src/o3/st/root1/*.java`; build with
  `app/build.sh`; keep the class set free of anonymous classes.
- **Payload behavior**: `payload/o3p.c`; rebuild with
  `payload/build-payload.sh` and compare `libo3p.so` sha against the reference.
- **O1 shadow shim**: `payload/shadow/o3ksu_shadow.c` + `payload/o3p.c`
  `o3_shadow_*()`; build with `payload/shadow/Makefile`; design and cfg
  contract in `docs/O1_KERNELSU_SHADOW.md`.
- **Optional wacom chain**: `payload/o3w/o3w.c` (self-contained chain) and
  `payload/o3w/prebuilt/{o3w,fixcred.ko,fsfix.ko,ksu_relink}`; the App toggle,
  `WacomWarning` and staging live in `Main` / `PayloadRunner`; design + M5
  result in `docs/research/CVE-2026-99491.md`.
- **Open ideas / history of experiments**: `docs/AGENT_HANDOFF.md`.

### v3 (current)

v3 keeps the two-stage exploit but changes both writes: stage 0 is an
**enforcing-only** zero (8-byte unaligned write at `selinux_state-7`), stage 1
is the usual `task_cred` swap. KernelSU is then loaded with the runtime
kallsyms loader and **no init patch**; its own `setenforce(1)` is harmless
because `policycap` stayed clean, so the device ends in Enforcing with working
Wi-Fi. A single-reap three-write variant was tried and continuously panicked;
it is kept only behind `O3P_D3V3` for analysis. Cold-boot tested on yingtian
(`KSU_CODEPATCH skip`, `KALLSYMS_PATCH found=225`, `KSU_MODULE LIVE`,
Enforcing, `ping`/`nc` OK, manager opened). On O1, v3.3.5–v3.3.6 kept a rootd-only
profile (`O3P_NOKSU=1`) because the KernelSU LKM could not patch
`sys_call_table` under the EL2 hypervisor; v3.3.6 added the current O1 kernel
generation (both `selinux_state` constants selected from the release string);
v3.3.7.2 adds the shadow syscall-table mode, which loads the tiann LKM behind
`o3ksu_shadow.ko` on the two analysed kernels and keeps the rootd-only path as
the fallback; v3.3.7.3 adds the SukiSU-Nova LKM (four-fork container) without
changing the exploit, O1 or rootd behaviour. v3.3.7.4 replaces the reclaim
stage (multi-round engine + pipe coverage + `SAFE_ABORT` zombie hold) and
renames the app to **Oxygen Root**; the exploit writes, O1 shadow flow and
rootd protocol are unchanged. See `docs/TESTING_O1.md` and
`docs/O1_KERNELSU_SHADOW.md`.

v4.0.0.0 did not change any of that (packaging/identity release, byte-identical
payload, frozen success rate, launcher icon + version identity only). v4.0.1
added the status-only companion LKM (`assets/o3selhide.ko`, staged before KSU);
v4.1.0 upgrades it to companion v4 (self-hide + ksu-transaction filter) and adds
the O1 Traditional/Adaptive module mode plus the O1 custom-`.ko` validator,
keeping the exploit, reclaim and `SAFE_ABORT` stages unchanged. v4.1.1 keeps
all of that and changes only the SELinux-hide companion (the access-seqno
rewrite), so the exploit, reclaim, O1 and loader behaviour are unchanged.
v4.1.2 fixes the O1 custom-`.ko` picker (app-only change; payload/companion
unchanged), and v4.2.0 adds the optional wacom chain as a second, default-off
payload branch while the default chain keeps its v4.1.2 behaviour. See
`docs/AGENT_HANDOFF.md` for the release rationale and the static compatibility
summary.
