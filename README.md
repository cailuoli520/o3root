# Oxygen Root

> Since v3.3.7.4 the app and release are named **Oxygen Root**; the current
> release is **v4.4.0** (2026-12-08). The Android package id stays
> `o3.st.root1` (project/repo history still says "O3 Root").

> Primary mirror (private): <https://gitlab.com/125-group1/o3rrrr>; public mirror:
> <https://codeberg.org/zsw125/1>. The public GitHub page is suspended — treat old
> GitHub links and issues as historical. See [`docs/MIRRORS.md`](docs/MIRRORS.md)
> for distribution details.
[![license](https://img.shields.io/badge/license-MIT-3DA639)](LICENSE)
[![platform](https://img.shields.io/badge/Android%2017-kernel%206.18.21-3DDC84)](docs/ARCHITECTURE.md)
[![devices](https://img.shields.io/badge/devices-yingtian%20%7C%20lhasa-3DDC84)](docs/ARCHITECTURE.md)

> Chinese translation: [`README.zh-CN.md`](README.zh-CN.md) — a translation of this file; if the two disagree, this English file is authoritative.

Local privilege escalation + KernelSU for the Xiaomi **yingtian** (Pad 9 Pro
Max) and **lhasa** (Xiaomi 18 Fold) family on HyperOS 4 (Android 17, kernel
`6.18.21`). The whole chain is delivered as a normal Android app that drives
[Shizuku](https://github.com/RikkaApps/Shizuku) in shell mode, exploits
**CVE-2026-98260**, and loads the KernelSU-family LKM that matches the installed manager
(KernelSU / KernelSU-Next / SukiSU) — no PC, no unlocked bootloader, no
partition changes.

> Research / education / device-repair project. Boot-only (a reboot removes
> it). Only run on devices you own. Read [`docs/SECURITY.md`](docs/SECURITY.md)
> before using it.

**Agents / automated contributors:** start with [`AGENTS.md`](AGENTS.md) (entry
point: invariants, build/test recipes, traps, hygiene), then
[`docs/AGENT_HANDOFF.md`](docs/AGENT_HANDOFF.md) (verified state, failed
experiments, open work). Run `bash scripts/verify.sh` before committing; it also
rebuilds the payload/APK when the toolchain environment is set.

中文版： [`AGENTS.zh-CN.md`](AGENTS.zh-CN.md) /
[`docs/AGENT_HANDOFF.zh-CN.md`](docs/AGENT_HANDOFF.zh-CN.md)

## Status

| | |
|---|---|
| release | **v4.4.0** (`release/o3root2-v4.4.0.apk`, 14,686,088 B, sha256 `F582317A4302FBD023988110DA6B53025EBBAF795177BC969D72F69E37782A9A`, versionCode 40400, versionName `4.4.0`, 2026-12-08; package `o3.st.root1` and the official signer are unchanged from v4.3.3, so it upgrades in place). App-only runtime/status/UI release: process-level PayloadCoordinator with rebind/replay, AssetStore direct asset probing, LogStore/LogWriter, CustomKoStore, RunStatus fixes, landscape two-column UI with WindowInsets safe areas and 48dp action targets, single-file diagnostics. companion, o3w and payload are unchanged. Official RC cold-boot default-chain E2E: UID 0, KSU_MODULE LIVE, payload exit=0, final Enforcing; v4.3.3 -> v4.4.0 upgrade verified (versionCode 40400, firstInstallTime preserved, Wacom preference inherited). No new Duck/Maple/Chunqiu run; v4.3.2 detector evidence still applies to the same companion. |
| previous release (v4.3.3) | **v4.3.3** (`release/o3root2-v4.3.3.apk`, 14,681,992 B, sha256 `67f10aa8f11955a900d6f06006d377f9e63bf629615c2f186705c9f5869ff8ce`, versionCode 40303, versionName `4.3.3`; package `o3.st.root1` and the official signer are unchanged from v4.3.2, so it upgrades in place). App-only status/diagnostics release: one RunStatus model with a 5-row card (Shizuku, kernel chain, SELinux/companion, KernelSU, phase/gate), actual companion params cached per boot, correct Permissive/Enforcing colors, mode/KO refresh, O1-shadow KSU detection, diagnostics package, 2 MiB LogWriter and lifecycle cleanup. companion, o3w and payload are unchanged. Official v4.3.2 -> v4.3.3 in-place upgrade was verified; no new Duck/Maple/春秋 run, so v4.3.2 detector evidence still applies to the same companion. |
| previous release (v4.3.2) | **v4.3.2** (`release/o3root2-v4.3.2.apk`, 14,673,800 B, sha256 `ec852e3872e6c995f1b161e1c04e0d13888d3f1e00f4fde2285afa56f3066538`, versionCode 40302, versionName `4.3.2`; package `o3.st.root1` and the official signer are unchanged from v4.2.1, so it upgrades in place). First public build of the v4.3 companion line: `enable_lsp` is gated to the verified `yingtian`/`lhasa` kernel, the wacom chain passes `O3P_COMPANION_PARAM`, and `system_server -> system_server:process` clears only `PROCESS__EXECMEM` (0x02000000). One yingtian cold-boot/wacom/LSPosed run: Duck Build 1159 SELinux/LSPosed CLEAR, `execmem` and `apk_data execute` DENIED/DENIED, DirtySepolicy compatibility=OK; 春秋 `dsp_bypass ... scrubbed verdict` is gone. Remaining Duck DANGERs (Dangerous Apps/TEE) are third-party/device findings. |
| previous release (v4.2.1) | **v4.2.1** (`release/o3root2-v4.2.1.apk`, 14,665,608 B, sha256 `3ddfe6e10778d0b3f4637f5c9df37b0d7605bc8c5d64aeb3c8c5a6eca150b4fa`, versionCode 40210). Companion-only v9 patch over v4.2.0; last public baseline before v4.3.2. |
| previous release (v4.1.2) | **v4.1.2** (`release/o3root2-v4.1.2.apk`, 14,456,469 B, sha256 `5b6db51f…943a62b8`, versionCode 40102, versionName `4.1.2`, display name **Oxygen Root**; package `o3.st.root1` is unchanged, so it upgrades in place). An **O1 custom-`.ko` picker fix** over v4.1.1: it removes the stale `pickKo()` interception left by the v3.3.6 O1 shadow staging, which made "选择 .ko" answer "custom kernel modules are not supported" on O1 shadow mode even though v4.1.0 had added `O1LkmValidator` and the payload path — the O1 shadow flow can now select a custom KernelSU-family `.ko` through the v4.1.0 validate / forced-try / automatic-fallback flow. It also pairs Traditional mode with the selected module's actual manager package instead of forcing the tiann manager (`o1ShadowUid`). Payload, companion, shadow shim and the experimental O1 Adaptive/custom-`.ko` status are unchanged from v4.1.1; those paths are still **not O1-hardware-verified**. See "Why v4.1.2" below |
| previous release (v4.1.1) | **v4.1.1** (`release/o3root2-v4.1.1.apk`, 14,456,469 B, sha256 `8abf0f26…f92a465b`, versionCode 40101, versionName `4.1.1`, display name **Oxygen Root**; package `o3.st.root1` is unchanged, so it upgrades in place). A **companion-only patch** on v4.1.0: no app UI/behaviour changes and no payload-loader changes. The SELinux status companion (`assets/o3selhide.ko`, 224,496 B, sha256 `4c6eb682…0be213`, built from `payload/companion/o3selhide.c`) now rewrites the seqno field of `/sys/fs/selinux/access` av_decision responses from the post-injection policy value (**2** after KernelSU rule injection) back to the clean-boot value **1** for app uids (≥ 10000), while keeping the fake status page used by upstream KernelSU late-load (version=1, sequence=4, enforcing=1, policyload=1, deny_unknown=1), the app-uid `context`/`access` "ksu" filter and module self-hiding. Root cause: KernelSU's own "hide SELinux modifications" is non-functional on XRING kernels — `ksu_patch_text` silently fails to write `.rodata` under EL2 stage-2 protection — so v4.1.0's status-only fake left `access` responses carrying the post-injection seqno 2 against the fake status values, and 春秋 check-Eros flagged `status.sequence/policyload、access seqno`. Upstream KernelSU computes access decisions against the pre-injection backup policy (seqno=1) so its values match; the companion cannot reach that backup policy, so it rewrites the response token instead. Maintainer-verified on `yingtian` / `OS4.0.21.0.XBMCNXM` / kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`: with KernelSU + the shipped companion, 春秋 Native **check-Eros 4.6.3** shows **6** anomaly items, identical to the clean-boot baseline with no KernelSU loaded; the "检测 SELinux Policy" card (`status.sequence/policyload、access seqno`) is gone (the pre-fix state showed **7** items with that card). Evidence screenshots `work/selhide_companion_seqno/det_baseline.png` (clean boot, 6) and `det_apk2.png` (KSU + shipped companion, 6); earlier failing state `det_v9.png` (7). App E2E was not re-run because only the companion asset changed; the shipped asset was verified byte-identical inside the APK and loaded through the payload path. Payload unchanged (`libo3p.so` 2,134,284 B sha256 `4af538d9…`, `o3p.bin` 95,560 B sha256 `d565ac11…`); `assets/o3ksu_shadow.ko` unchanged (19,288 B, `1acab527…`); reclaim/`SAFE_ABORT` frozen. See "Why v4.1.1" and "Static compatibility" below, and the `previous release (v4.1.0)` row for the v4.1.0 feature set |
| previous release (v4.1.0) | **v4.1.0** (`release/o3root2-v4.1.0.apk`, 14,456,469 B, sha256 `b21f0fa9…f976f409`, versionCode 40100, versionName `4.1.0`, display name **Oxygen Root**; package `o3.st.root1` is unchanged, so it upgrades in place). Three changes on top of v4.0.1: **(1) O1 KernelSU module mode** — the analysed-kernel shadow flow now offers **Traditional** (default: tiann LKM + shadow syscall table, the v3.3.7.2 design) and **Adaptive** (experimental: pick tiann / KernelSU-Next / SukiSU-Ultra / SukiSU-Nova from the installed manager; warning dialog + explicit checkbox, persisted in `SharedPreferences`, not yet verified on O1 hardware). **(2) O1 custom `.ko`** — shadow mode accepts a user-picked KernelSU-family `.ko` after the new `O1LkmValidator` check (ELF64/AArch64 `ET_REL`, `name=kernelsu`, the five required symbols, the `setenforce` / `tracepoint_probe_register_prio` `CALL26` call sites, the `ksu_install_fd` magic `0x6fbb3035`, vermagic series), reported as **OK / WARN / FAIL**; a FAIL can still be forced. `PayloadRunner` no longer hardcodes `tiann`. **(3) status companion v4** — `assets/o3selhide.ko` (222,256 B, sha256 `e0413879…c8561`) adds `hide_self` (drops itself from `/proc/modules` and `/sys/module`) and `filter_ksu` (kprobe redirect of `selinux_transaction_write`'s write-op calls; app-uid ≥ 10000 writes of `context`/`access` buffers containing `ksu` return `EINVAL`), and also works under the official KernelSU LKM as long as it is loaded **before** KSU. The payload was rebuilt for the companion staging — `libo3p.so` 2,134,284 B sha256 `4af538d9…6a08`, `o3p.bin` 95,560 B sha256 `d565ac11…fe328` — while `assets/o3ksu_shadow.ko` is unchanged (19,288 B, `1acab527…`) and the reclaim/`SAFE_ABORT` configuration is **frozen**. Maintainer-measured on `yingtian` / OS4.0.21: the 春秋 Native **check-Eros** run drops from **8 to 6** flagged items — "设备取得ROOT权限/异常模块" and "检测 SELinux Policy 时发现可疑问题" disappear, and `o3selhide` is absent from `/proc/modules` and `/sys/module`; the remaining 6 items are unrelated (USB debugging, `mount_path` mask, Download/advanced, MT2 folder, risk apps, `Found property=persist.logd.size`). See "Why v4.1.0" and "Static compatibility" below, and the `previous release` row for v4.0.1 / v4.0.0.0 / v3.3.7.4 artifacts |
| previous release (v4.0.1) | **v4.0.1** (`release/o3root2-v4.0.1.apk`, 14,444,181 B, sha256 `fc129599…44cc1e`, versionCode 40001, versionName `4.0.1`, display name **Oxygen Root**): the first bundled **status companion** release. Adds `assets/o3selhide.ko` (211,440 B, sha256 `3dcbe41b…`) and stages it from the app (`O3P_COMPANION_KO` / `O3P_COMPANION_PARAM=min_uid=10000`) so the payload loads it through `finit_module` after the root proof and **before** KernelSU; that companion fakes only the SELinux **status page** (`selinuxfs` status reads still look like a clean device), which is why no detection improvement is claimed for this version. Payload `libo3p.so` 2,134,284 B sha256 `4af538d9…`, `o3p.bin` 95,560 B sha256 `d565ac11…`; the four-LKM container and `assets/o3ksu_shadow.ko` are unchanged and the reclaim/`SAFE_ABORT` configuration is unchanged (the v4.0.1 repeat cold-boot run measured **8/10** on `yingtian` / OS4.0.21). Package unchanged → upgrades in place |
| previous stable (v4.0.0.0) | **v4.0.0.0** (`release/o3root2-v4.0.0.0.apk`, 14,341,716 B, sha256 `0068c417…2bc939`, versionCode 40000, display name **Oxygen Root**): a **packaging/identity release** — the payload is **byte-identical** to v3.3.7.4 (`libo3p.so` 2,132,836 B sha256 `9f174f12…`, `o3p.bin` 94,112 B sha256 `fb296b0c…`, unchanged four-LKM container and `assets/o3ksu_shadow.ko` 19,288 B `1acab527…`) and the app-side gates are identical; it adds the launcher icon and liquid-oxygen palette and the major jump to 4.0.0.0/code 40000 because the accumulated behavioural surface became release-sized. The success-rate optimisation is **frozen** at that configuration. Kept in `release/` and git history at tag `v4.0.0.0` |
| older releases (v3.3.7.4 and earlier) | **v3.3.7.4** (`release/o3root2-v3.3.7.4.apk`, 14,415,444 B, sha256 `6d36561d…`, versionCode 33, display name **Oxygen Root**; package `o3.st.root1` is unchanged, so it upgrades in place). Adds the **reclaim v2** success-rate engine: the reclaim phase is now multi-round (`O3P_ROUNDS`, default 32; `O3P_ROUNDMS`, default 80; per-round churn `O3P_CHURN_ROUND`, default 1500) and the default engine is still the socket-pair skb spray; a new **pipe engine** (`O3P_RECLAIM=1`, `O3P_PIPES=1024`, two 8 KiB pages per pipe per round) covers whole pages when the forged node lands outside the skb window, and `BAD_OFFSET_REPAIR … -> pipe coverage` switches that attempt to it instead of aborting. The new **SAFE_ABORT** contract never `release_task()`s a task whose timer tree references a page the payload does not own: it prints `SAFE_ABORT reason=… zombie=1 reboot_required=1`, writes `/data/local/tmp/o3p_safe_abort`, and holds the zombie until reboot (`O3P_LEGACY_REAP=1` restores the old unsafe behaviour for debugging only). The app detects the marker, disables the run button as "重启设备后重试" and refuses to run again until the reboot changes `boot_id`; the reboot that clears it may look like one abnormal system reboot (expected protection behaviour, not a second exploit). UI: app renamed **Oxygen Root** (title, launcher label, log header, clipboard label; package unchanged); header shows marketing name + codename + Android version (`Xiaomi Pad 9 Pro Max · yingtian · Android 17`) plus the supported-range (`适配：O3：Pad 9 Pro Max（yingtian）/18 Fold（lhasa） · O1：Pad 7 Ultra（jinghu）/15S Pro（dijun）/Pad 7S Pro（violin）`) and kernel lines; LogBox gains a display-only verbosity filter (`日志: 全部 / 重要 / 关键`, tap to cycle; copy/export stay complete) and `导出日志` opens the system share sheet through a read-only `ContentProvider` (`o3.st.root1.logs`). Payload: `libo3p.so` 2,132,836 B sha256 `9f174f12…`, `o3p.bin` 94,112 B sha256 `fb296b0c…`. Still carries the v3.3.7.3 four-fork LKM container — KernelSU v3.3.1, KernelSU-Next v3.4.2, legacy SukiSU-Ultra v4.2.1-r2 and **SukiSU-Nova v3.0.0** (619,984 B, `sha256 823a82a7…`; Nova is **static-checked only**: 259 undefined symbols all resolve in the three 6.18.21 kernel symbol tables, vermagic matches 6.18.32, **not hardware-tested**; manager scans tiann → KernelSU-Next → `com.sukisu.nova` → `com.sukisu.ultra`; legacy Ultra LKM (UAPI 5) and Nova manager (UAPI 6) are mutually incompatible, `O3P_KSU_FORK` overrides) and the unchanged v3.3.7.2 O1 KernelSU shadow path (tiann v3.3.1 LKM + `o3ksu_shadow.ko`, community-tested once — see the O1 row). Previous stable v3.3.7.3 (`release/o3root2-v3.3.7.3.apk`, 14,407,252 B, sha256 `069c6d9f…`, versionCode 32) is no longer shipped; it remains in git history at tag `v3.3.7.3`. The superseded v3.3.7.2 APK is not shipped either. v3.3.6 (`release/o3root2-v3.3.6.apk`, 14,243,344 B, sha256 `c53bc16b…`, versionCode 28) stays at tag `v3.3.6`; v3.3.5 (`14,243,344 B`, sha256 `28dd6652…`, versionCode 25) at tag `v3.3.5`; v3.3 (`14,243,344 B`, sha256 `c98a9ced…`) at tag `v3.3`. The v3.3.7.4 APK itself was withdrawn from `release/` when v4.0.0.0 shipped and stays in git history at tag `v3.3.7.4` |
| measured success rate (reclaim-v2 payload; frozen) | 10 cold boots on `yingtian` / OS4.0.21 / kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` with the reclaim-v2 payload: **8/10 success**, 2 `SAFE_ABORT` (both `NO_RECLAIM`), **0 panic observed**, 1.9 attempts on average (2.12 on the success boots), slowest whole cycle 81 s including the 55 s boot wait. The misses are page-retention failures — the victim page never returns to the buddy allocator — not a spray-capacity limit. The target is ≥ 90 % per cold boot, so the 8/10 gap remains open — but the optimisation is **frozen**: v3.3.7.4 introduced this measurement, v4.0.1 repeated it (10 cold boots, **8/10**, maintainer-measured, same configuration) and v4.1.0 keeps the reclaim/`SAFE_ABORT` configuration unchanged — its payload rebuild adds only the companion staging and the O1 module-selection plumbing — and v4.1.1 ships the same payload (it changes only the companion asset). SLUB analysis showed the remaining `NO_RECLAIM` aborts come from the allocator retaining ~20 % of the victim slab pages (`cpu_partial`/`min_partial` defaults); longer waits, more rounds, multi-CPU churn and a churn refactor were all measured to be within noise or worse, so no code change was adopted and the churn-refactor experiment is research-note-only. `SAFE_ABORT` is a safety barrier, not a failure-free guarantee — see Limitations. Full numbers: [`docs/research/SUCCESS-RATE.md`](docs/research/SUCCESS-RATE.md) |
| O1 KernelSU shadow (v4.2.0; unchanged since v4.1.1 except the v4.1.2 picker fix) | experimental: automatic only on the two **analysed** O1 kernels (legacy `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` and current `6.18.21-android17-5-g284297031c53-abogki553682993-4k`). v4.1.0 adds a **KernelSU module mode** choice: **Traditional** (default — tiann v3.3.1 LKM + shadow syscall table, the v3.3.7.2 design; required for the standard flow) and **Adaptive** (experimental — the payload picks tiann / KernelSU-Next / SukiSU-Ultra / SukiSU-Nova from the installed manager; enabling it requires a warning dialog plus an explicit checkbox, the choice is persisted in `SharedPreferences`, and it is not yet verified on O1 hardware). In Traditional mode the app installs the bundled tiann manager if missing; Adaptive expects the manager whose fork it will load. The payload neutralises the LKM's `sys_enter` registration, loads the LKM, then loads `o3ksu_shadow.ko`, which copies the 469-entry table into module memory, puts KSU's dispatcher in the `ksu_dispatcher_nr` slot, and only then registers KSU's static `sys_enter` handler. A custom `.ko` is accepted after `O1LkmValidator` compatibility approval (see the `custom LKM` row). Fallback (missing shim asset, loose O1 kernel, or shim load/rollback): the legacy `O3P_NOKSU=1` `@o3p_rootd` path (uid 0 only, no KernelSU). Shadow design: community-tested once (`jinghu` / OS4.0.5.0, 2026-11-15; maintainer not independent); `dijun`/`violin`, the legacy generation and the v4.1.0 adaptive/custom-`.ko` paths remain untested (v4.1.1 does not change them) |
| O1 test build (historical) | **v3.3.5-o1-test** (`release/test/o3root2-v3.3.5-o1-test.apk`, 14,247,440 B, sha256 `405158cc…`, versionCode 26): v3.3.5 plus the hidden root console. Its payload predates the v3.3.6 dual-constant fix, so it **fails on the OS4.0.5.0/4.0.6.0 OTAs**; it is kept only as history and is **not** the O1 tester build for v4.2.0. No O1 test APK is published for v4.0.1–v4.2.0 — the stable v4.2.0 APK is the O1 tester build and `VERIFY_BETA=1` builds a local verify-only `4.2.0-o1-test` (versionCode 40201). Root came from `@o3p_rootd` only (no `KSU_MODULE LIVE`, no manager) |
| previous O1 test build | **v3.3.4-o1-test** (`release/test/o3root2-v3.3.4-o1-test.apk`, 14,247,440 B, sha256 `1a298929…`, versionCode 24): first O1 run build; it exposed the EL2 `sys_call_table` problem that v3.3.5 worked around, kept as history |
| previous test build | **v3.2.1-console** (`release/beta/o3root2-v3.2.1-console.apk`, 14,243,344 B, sha256 `9cba365a…`): stable v3.2 plus a hidden root console (long-press the version row; three confirmations) |
| O1 devices | Xiaomi O1 SoC `dijun` / `jinghu` / `violin` ship **two kernel generations**: legacy OS4.0.0.x (`6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`, 42,936,832 B, `sha256 0d9917ca…`, `selinux_state 0xffffffc082958630`) and current OS4.0.5.0/4.0.6.0 (`6.18.21-android17-5-g284297031c53-abogki553682993-4k`, 42,940,928 B, `sha256 1a971c83…`, `selinux_state 0xffffffc082959630`). The legacy generation has one community report (GitHub issue #2: `jinghu` / OS4.0.0.16, rootd-only path); the current generation was statically analysed on 2026-11-14, and its shadow path was **community-tested once** on 2026-11-15 (`jinghu` / OS4.0.5.0, v3.3.7.2: SELinux Enforcing, KernelSU manager shows the LKM working). The maintainer has **not** independently verified any O1 result; `dijun`/`violin`, the legacy generation's shadow path, reboot-retest and manager `su`/module operations remain untested |
| custom LKM | optional user-supplied KernelSU-family .ko. On O3 the app keeps the v3.1 basic ELF/`.modinfo` compatibility check. On the O1 **shadow** path v4.1.0 accepts a custom `.ko` through the new `O1LkmValidator` (ELF64/AArch64 `ET_REL`, `name=kernelsu`, the five required symbols `ksu_syscall_dispatcher` / `ksu_dispatcher_nr` / `ksu_install_fd` / `ksu_sys_enter_handler` / `ksu_patch_text`, `CALL26` call sites to `setenforce` and `tracepoint_probe_register_prio`, the `ksu_install_fd` magic `0x6fbb3035`, same-series vermagic), reported as **OK / WARN / FAIL** with a forced-try option for FAIL; it works in both Traditional and Adaptive mode, and `PayloadRunner` no longer hardcodes `tiann`. Selection falls back to the built-in module when the file is rejected or fails to load; the choice is saved and restored on launch — long-press the row to clear. The O1 rootd fallback still loads no LKM. The O1 adaptive/custom-`.ko` paths are **not yet verified on O1 hardware**; v4.1.2 fixed the picker and v4.2.0 does not change them, and the wacom chain toggle is hidden on legacy O1; on the analysed O1 current kernel it appears behind an extra warning |
| bundled LKMs | four KernelSU-family LKMs in the `libo3p.so` container: KernelSU v3.3.1 (tag 1), KernelSU-Next v3.4.2 (tag 2), legacy SukiSU-Ultra v4.2.1-r2 (tag 3, old `com.sukisu.ultra` manager) and **SukiSU-Nova v3.0.0** (tag 4, new `com.sukisu.nova` manager, 619,984 B, `sha256 823a82a7…`). Selection scans tiann → KernelSU-Next → `com.sukisu.nova` → `com.sukisu.ultra` (Nova wins if both SukiSU managers are present; `O3P_KSU_FORK` overrides). The Nova manager requires kernel UAPI 6 and is incompatible with the legacy Ultra LKM (UAPI 5). Nova is **static-checked only** — not hardware-tested. O1 paths are separate: the Traditional shadow mode uses the tiann LKM, the experimental Adaptive mode can pick any of these four forks from the installed manager, and the rootd fallback loads no LKM |
| chain | Shizuku shell → CVE-2026-98260 → `uid=0` + full caps → KernelSU LKM (KernelSU / KernelSU-Next / SukiSU) → rootd. v4.2.0 adds an optional second chain (wacom HID UAF, default OFF; see the `optional wacom chain` row) while the default chain is unchanged. The status companion (`assets/o3selhide.ko`) is loaded **before** KernelSU on O3 and O1 so its SELinux-transaction filter and self-hide are active when KSU comes up. The status companion (`assets/o3selhide.ko`) is loaded **before** KernelSU on O3 and O1 so its SELinux-transaction filter and self-hide are active when KSU comes up. On the analysed O1 kernels v4.1.1 keeps the v4.1.0 shadow table path — Traditional (default): tiann LKM + shim, Enforcing; Adaptive (experimental): the fork matching the installed manager. The fallback O1 path skips the LKM (`O3P_NOKSU=1`) and `@o3p_rootd` alone provides root |
| optional wacom chain (v4.2.0, experimental) | second root chain, default **OFF**, App row **"Experimental Wacom kernel chain"** (warning dialog; hidden on legacy O1; on the analysed O1 current kernel it appears behind an extra warning). wacom HID UAF → 8-byte kernel write → `/proc/filesystems` arbitrary read → `task->cred`/`real_cred` = `init_cred` (`fixcred.ko`) → root daemon → `ksu_relink` KernelSU LKM load (`fsfix.ko` restores the hijacked `file_systems`). No zombie, no POSIX timer, no `SAFE_ABORT`. Sets `panic_on_oops=0` + permissive, restores `/proc/filesystems` before continuing; reboot clears state. Success markers `WACOM_CHAIN rc=0` / `WACOM_KSU_LIVE=1`. **Hardware-verified on `yingtian` only** (clean-boot App E2E 2026-11-25); O1 and `lhasa` not adapted; per-boot root |
| persistence | none (current boot only) |
| tested device | Xiaomi Pad 9 Pro Max `yingtian`, HyperOS `OS4.0.16.0.XBMCNXM` (v3 chain) and `OS4.0.21` (reclaim-v2 measurements, kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`; the v4.2.0 default-chain gate is unchanged — OS4.0.16, OS4.0.19 and OS4.0.21 all ship the same kernel blob (`sha256 cde87cd7…`), so all three are supported; 4.0.21 is the maintainer-tested one). It is also the only device hardware-tested for the optional wacom chain (clean-boot App E2E, 2026-11-25). The v4.1.0 status-companion result (春秋 Native check-Eros 8→6 items) was maintainer-measured on this device on 2026-11-17; the v4.1.1 access-seqno fix was measured on `OS4.0.21.0.XBMCNXM` on 2026-11-18, where 春秋 Native check-Eros 4.6.3 shows **6** anomaly items with KernelSU + the shipped companion — the same count as a clean boot with no KernelSU — and the "检测 SELinux Policy" card is gone; v4.2.0 adds the wacom-chain E2E (KernelSU live, Enforcing, unchanged `boot_id`) |
| second device | `lhasa` (Xiaomi 18 Fold, `OS4.0.26.0.XPNCNXM`): the boot kernel is **bit-identical** to yingtian's (`sha256 cde87cd7…`), so every static offset applies and the gate passes; not device-tested (unchanged claim in v4.2.0); the optional wacom chain is **not adapted** to it (needs per-kernel constants/symbols) |

## Why v4.4.0 (current release)

v4.4.0 is an App-only runtime/status/UI release: a process-level PayloadCoordinator survives Activity teardown, AssetStore probes the six fixed payload assets directly, LogStore/LogWriter bound disk usage, CustomKoStore owns custom-KO persistence, and the status/UI layer gets the reviewed rebind, Permissive, wide-screen and safe-area fixes. The v4.3.3 companion, `o3w` and payload are byte-identical, and the official signer is unchanged, so this release focuses on runtime robustness and observability rather than kernel behavior. See `CHANGELOG.md` for evidence and boundaries.

## Why v4.2.0 (previous release)

v4.2.0 adds a **second, optional, experimental root chain** and keeps the
v4.1.2 default path unchanged.

- **What it is.** A self-developed chain based on the public HID wacom
  use-after-free family (`CVE-2026-99491` area) — it does **not** port the public
  `exp.c` and shares no code with the default CVE-2026-98260 chain: wacom HID UAF
  → 8-byte kernel write → `/proc/filesystems` arbitrary read (a fake
  `file_system_type` planted in the uhid anchor) → current task
  `cred`/`real_cred` = `init_cred` → root daemon → kallsyms-relinked KernelSU
  LKM load. It creates **no zombie process** and uses **no POSIX timers**, so the
  default chain's "init reaps the zombie → `rb_next` panic" failure mode does not
  exist here.
- **Helpers.** `fixcred.ko` repairs the `cred`/`real_cred` pair in kernel context
  (the 8-byte write leaves a 2-byte record prefix), `fsfix.ko` restores the
  temporarily hijacked `file_systems` global, and `ksu_relink` relinks the
  selected KernelSU LKM's undefined symbols to `/proc/kallsyms` addresses and
  loads it with `finit_module`.
- **How to use it.** The App has an **"Experimental Wacom kernel chain"** toggle
  (default **OFF**, warning confirmation dialog); the default chain still runs
  unless it is enabled. When enabled, Continue stages `o3w`, `fixcred.ko`,
  `fsfix.ko` and `ksu_relink` under `/data/local/tmp/o3w/`, sets
  `O3P_ROOT_CHAIN=wacom`, and the payload forks the `o3w` helper instead of
  running the default exploit. Success is `WACOM_CHAIN rc=0` (root) plus
  `WACOM_KSU_LIVE=1` (KernelSU).
- **Safety.** The chain first sets `panic_on_oops=0` and SELinux permissive; the
  `file_systems` hijack is always reversed by `fsfix.ko` and verified
  (`/proc/filesystems` first line back to `nodev sysfs`) before the
  companion/KernelSU load, and a reboot clears every temporary state. A failed
  run is a retry or a reboot, not a held zombie.
- **Verified.** Only `yingtian` / OS4.0.21 / kernel
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` has a hardware run: a
  clean boot (Enforcing, no KernelSU, no Shizuku auto-start) with the toggle on
  and one Continue tap ended with KernelSU live, SELinux Enforcing, the same
  `boot_id`, `/proc/filesystems` normal and the companion loaded. O1
  (`dijun` / `jinghu` / `violin`) and `lhasa` need per-kernel constants and
  symbols and are **not adapted** (the App hides the toggle on O1). This is a
  single clean-boot E2E, not a success-rate measurement; the chain is per-boot
  root only.
- **Artifacts.** `release/o3root2-v4.2.0.apk`, 14,661,512 B, sha256
  `a7e9746acd94303e4c98bfa8d6e87630247f0140db8e0b2b66e0b0fa2d5e3f85`,
  versionCode 40200 / `4.2.0`; payload `libo3p.so` 2,135,876 B sha256
  `59b396a8…` (`o3p.bin` 97,152 B sha256 `00cea326…`; the default-chain code is
  unchanged from v4.1.2, rebuilt); wacom assets `o3w` 34,416 B,
  `fixcred.ko` 192,960 B, `fsfix.ko` 189,280 B, `ksu_relink` 11,768 B;
  companion `o3selhide.ko` unchanged (224,496 B, `4c6eb682…`). Full hashes are in the
  release table above. v4.1.2's O1 custom-`.ko` picker fix is included.

## Why v4.1.2 (previous release)

v4.1.2 is an **O1 custom-`.ko` picker fix** over v4.1.1; the payload, companion
and shadow shim are unchanged.

- **Root cause.** The v3.3.6 O1 shadow staging code still intercepted the
  module-row action, so on an analysed O1 kernel "选择 .ko" answered "custom
  kernel modules are not supported" even though v4.1.0 had added
  `O1LkmValidator` and the payload path. The picker therefore only worked on O3.
- **Fix.** The stale `pickKo()` interception is removed: on O1 shadow mode the
  picker now goes through the v4.1.0 validate / forced-try / automatic-fallback
  flow, and the app pairs Traditional mode with the actual manager package of
  the selected module instead of forcing the tiann manager (`o1ShadowUid`).
- **Still experimental.** The O1 Adaptive mode and the O1 custom-`.ko` path
  remain **not O1-hardware-verified**; Traditional stays the default.
- **Artifacts.** `release/o3root2-v4.1.2.apk`, 14,456,469 B, sha256
  `5b6db51f73cfcd49e8f943731c674e87a20dc4eb53bd43e936017706943a62b8`,
  versionCode 40102; payload/companion/shim identical to v4.1.1
  (`libo3p.so` 2,134,284 B `4af538d9…`, `o3p.bin` 95,560 B `d565ac11…`,
  `o3selhide.ko` 224,496 B `4c6eb682…`, `o3ksu_shadow.ko` 19,288 B
  `1acab527…`).

## Why v4.1.1 (previous release)

v4.1.1 is a **companion-only patch** on v4.1.0: no app UI or behaviour changes
and no payload-loader changes. It closes the last SELinux-hide signal that
v4.1.0's status companion left in 春秋 check-Eros.

- **Root cause.** KernelSU's own "hide SELinux modifications" feature is
  non-functional on XRING kernels: `ksu_patch_text` silently fails to write
  `.rodata` under EL2 stage-2 protection, so the hooks that would hide the
  injected policy never install. v4.1.0's companion faked only the SELinux
  status page, so `/sys/fs/selinux/access` av_decision responses still carried
  the post-injection policy seqno (**2**, KernelSU rules applied) while the fake
  status page reported the upstream late-load values (sequence=4,
  policyload=1). check-Eros flagged that mismatch as the "检测 SELinux Policy"
  item (`status.sequence/policyload、access seqno`).
- **Fix.** `payload/companion/o3selhide.c` now rewrites the seqno field of
  `/sys/fs/selinux/access` av_decision responses from **2** back to the
  clean-boot value **1** for app uids (≥ 10000), while keeping the fake status
  page (version=1, sequence=4, enforcing=1, policyload=1, deny_unknown=1), the
  app-uid `context`/`access` "ksu" filter and module self-hiding. Upstream
  KernelSU computes access decisions against the pre-injection backup policy
  (seqno=1), so its values match; our companion cannot reach that backup
  policy, so it rewrites the response token instead.
- **Verified.** Maintainer-measured on `yingtian` / `OS4.0.21.0.XBMCNXM` /
  kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`: with
  KernelSU + the shipped companion loaded, 春秋 Native **check-Eros 4.6.3**
  shows **6** anomaly items — identical to a clean boot with no KernelSU
  loaded (baseline 6) — and the "检测 SELinux Policy" card is gone (before
  v4.1.1: **7** items including that card). App end-to-end was not re-run
  because only the companion asset changed; the shipped `assets/o3selhide.ko`
  was verified byte-identical inside the APK and loaded through the payload
  path.
- **Artifacts.** `release/o3root2-v4.1.1.apk`, 14,456,469 B, sha256
  `8abf0f26a02902a4d7ef5be4b6eccbb07680690d88f60db9c13aa440f92a465b`,
  versionCode 40101; companion `assets/o3selhide.ko` 224,496 B, sha256
  `4c6eb682ca93efa851c7555b5066cb446b97c3fdb3d525e0709ec1fe7b0be213`. The
  payload (`libo3p.so` 2,134,284 B sha256 `4af538d9…`, `o3p.bin` 95,560 B
  sha256 `d565ac11…`), the shadow shim (19,288 B `1acab527…`) and the
  reclaim/`SAFE_ABORT` configuration are unchanged from v4.1.0.

v4.1.0's three changes remain in v4.1.2 and v4.2.0: companion v4 (status
page, self-hide, "ksu" write filter — now extended with the access-seqno
rewrite), the O1 Traditional/Adaptive module modes and the O1
`O1LkmValidator` custom-`.ko` path; the "Why v4.1.0" section below keeps that
release's notes.

## Why v4.1.0 (previous release)

v4.1.0 is the first release since v3.3.7.4 that changes kernel-side behaviour:
it bundles a **status companion** and expands the O1 shadow mode. Three things
define it:

1. **Status companion v4 (`assets/o3selhide.ko`)** — v4.0.1 started bundling a
   companion that only faked the SELinux status page. v4.1.0 adds `hide_self`
   (the module drops itself from `/proc/modules` and `/sys/module` with
   `list_del_init` / `kobject_del`) and `filter_ksu` (a kprobe redirect of
   `selinux_transaction_write`'s write-op calls: `context`/`access` writes from
   app uids ≥ 10000 whose buffer contains "ksu" return `EINVAL`, everything
   else passes through). Both default on; the companion does **not** change the
   SELinux posture and is loaded **before** KernelSU, so it also works under
   the official KernelSU LKM. Maintainer-measured on `yingtian` / OS4.0.21:
   the 春秋 Native check-Eros run dropped from **8 to 6** flagged items —
   "设备取得ROOT权限/异常模块" and "检测 SELinux Policy 时发现可疑问题" no
   longer appear, `o3selhide` is absent from `/proc/modules` and `/sys/module`,
   and the remaining 6 items are unrelated (USB debugging, `mount_path` mask,
   Download/advanced, MT2 folder, risk apps, `Found property=persist.logd.size`).
   This is a single-device measurement, not an anti-detection guarantee — see
   Limitations.
2. **O1 KernelSU module mode: Traditional / Adaptive** — the shadow flow keeps
   **Traditional** (tiann + shadow syscall table) as the default because it is
   the only design with a community run, and adds **Adaptive** (pick the fork
   from the installed manager: tiann / KernelSU-Next / SukiSU-Ultra /
   SukiSU-Nova) as an experiment behind a warning dialog + explicit checkbox,
   persisted in `SharedPreferences`; `PayloadRunner` now passes the chosen fork
   instead of hardcoding tiann. The app shows the active mode in the O1 row and
   refuses a non-tiann manager in Traditional mode with a hint to switch.
3. **O1 custom `.ko` in shadow mode** — a user-picked KernelSU-family `.ko` is
   checked by `O1LkmValidator` (ELF64/AArch64 `ET_REL`, `name=kernelsu`, the
   five required symbols, `CALL26` call sites to `setenforce` /
   `tracepoint_probe_register_prio`, `ksu_install_fd` magic `0x6fbb3035`,
   same-series vermagic) and reported as **OK / WARN / FAIL** with a forced-try
   option for FAIL; the built-in blob remains the fallback and `tiann` is no
   longer hardcoded. The payload and app were rebuilt for the companion staging
   and selection plumbing (`libo3p.so` 2,134,284 B sha256 `4af538d9…`,
   `o3p.bin` 95,560 B sha256 `d565ac11…`, versionCode 40100), while
   `o3ksu_shadow.ko` is unchanged and the reclaim / `SAFE_ABORT` configuration
   stays frozen (v4.0.1 repeated the 8/10 measurement).

The O1 adaptive mode and the O1 custom-`.ko` path have **not** been run on O1
hardware; Traditional stays the default and the only path with a community run
(2026-11-15). See Limitations.

## Static compatibility (v4.2.0)

v4.2.0 keeps the v4.0.0.0 / v3.3.7.4 device gate for the **default** chain, so
that supported-device matrix does not shrink; v4.1.0's O1 row gained
module-mode and custom-`.ko` options (picker fixed in v4.1.2), which are
app/payload behaviour rather than new device support, and v4.2.0 changes only
the payload build and adds the optional wacom chain. The default-chain matrix:

| device | situation in v4.2.0 |
|---|---|
| **yingtian** (Xiaomi Pad 9 Pro Max, O3) | the gate requires the kernel exactly `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`; OS4.0.16, OS4.0.19 and OS4.0.21 all ship that same kernel blob (`sha256 cde87cd7…`), so all three are supported. Maintainer-tested on OS4.0.21 (the v4.1.1 check-Eros run used OS4.0.21.0.XBMCNXM). The only device hardware-tested for the optional wacom chain (clean-boot App E2E, 2026-11-25) |
| **lhasa** (Xiaomi 18 Fold, `OS4.0.26.0.XPNCNXM`) | same kernel blob `sha256 cde87cd7…` and same version string → the gate passes and every static offset applies; **not device-tested** (unchanged claim) |
| **O1** (`dijun` / `jinghu` / `violin`) | only the two analysed kernels (legacy `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` and current `6.18.21-android17-5-g284297031c53-abogki553682993-4k`) enable shadow mode. v4.2.0 keeps the v4.1.0 **Traditional** default (tiann manager + shadow syscall table; v4.1.2 fixed the custom-`.ko` picker) and the experimental **Adaptive** option (tiann / KernelSU-Next / SukiSU-Ultra / SukiSU-Nova selected from the installed manager) plus a custom `.ko` accepted after `O1LkmValidator`. `jinghu` / OS4.0.5.0 has one community run (2026-11-15) of the Traditional path; the maintainer has not independently verified O1, and the adaptive/custom-`.ko` paths have no O1 hardware run; the wacom chain is not adapted and its toggle is hidden here |
| **other O1 codename kernels** | any other `6.18.21-android17…-4k` kernel on an O1 codename falls back to the rootd-only "loose" profile (no KernelSU, SELinux may stay Permissive, best-effort offsets) — documented risk, not a v4 regression |
| **anything else** | e.g. OS3 / `6.6` kernels are rejected by the firmware gate |

### Wacom chain support (v4.2.0, optional and experimental)

The wacom chain has a **narrower** device scope than the default chain and is
never started unless the App toggle is on:

| device | wacom chain in v4.2.0 |
|---|---|
| **yingtian** | **hardware-verified** once: clean-boot App E2E on OS4.0.21 / kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` (KernelSU live, Enforcing, unchanged `boot_id`, normal `/proc/filesystems`). Toggle visible |
| **lhasa** | **not adapted**: the chain needs per-kernel constants/symbols that have not been built or tested for it; the toggle is present but the chain is not claimed to work |
| **O1** (`dijun` / `jinghu` / `violin`) | **not adapted**; the App hides the wacom toggle on O1. The default O1 flows above are unaffected |
| anything else | not supported |

## How it works (short version)

1. The app spawns `/system/bin/sh -c …` through Shizuku's `newProcess`, so the
   payload runs in `u:r:shell:s0` (`uid=2000`).
2. The payload triggers the `CLOCK_THREAD_CPUTIME_ID` + `execve`/`de_thread`
   race (CVE-2026-98260), reclaims the freed `posix_timers_cache` order-1 slab
   page with a sprayed `kmalloc-8k` buffer containing a forged RB-tree node, and
   uses the second `timerqueue_del → rb_erase` to write one 8-byte value to an
   arbitrary kernel address. Since v3.3.7.4 (unchanged in v4.0.1/v4.1.0/v4.1.1/v4.1.2/v4.2.0) the reclaim phase is **multi-round**
   (`O3P_ROUNDS`, default 32; `O3P_ROUNDMS`, default 80) and can switch to a
   **pipe engine** (`O3P_RECLAIM=1`, `O3P_PIPES=1024`) that covers whole 8 KiB
   pages when the forged node lands outside the skb spray window; if the payload
   cannot prove it owns the page the timer tree references, the new
   `SAFE_ABORT` path holds the zombie instead of reaping it (see Limitations).
3. Stage 0 clears `enforcing` with an 8-byte unaligned write at
   `selinux_state-7` (this also clears the adjacent `notif_lock` pending/tail
   bytes; `initialized`/`policycap` stay intact); stage 1 writes
   `task_struct.cred` to a fake cred page (uid 0, full caps).
4. The payload loads the embedded KernelSU LKM: undefined symbols are resolved
   at runtime through `/proc/kallsyms` (fallback: 248-symbol union relink + the
   current KASLR slide), with **no init patch** — because `policycap` stayed
   clean, KernelSU's own `setenforce(1)` is harmless and the device ends in
   Enforcing. Then it is `insmod`ed and a `rootd` daemon is left behind
   (abstract socket `@o3p_rootd`, peer-uid 0/2000). The v2 container carries
   four LKMs — KernelSU v3.3.1, KernelSU-Next v3.4.2, legacy SukiSU-Ultra
   v4.2.1-r2 and SukiSU-Nova v3.0.0 — and the payload loads the one matching
   the installed manager (tiann → next → `com.sukisu.nova` → `com.sukisu.ultra`;
   Nova wins when both SukiSU managers are present, `O3P_KSU_FORK` overrides;
   legacy `O3P_CODEPATCH=1` patches the `setenforce` immediate). Since v3.1 the app can instead load a `.ko` you pick
   (basic ELF/.modinfo compatibility check, automatic fallback to the built-in
   LKM when it is rejected or fails to load). Since v3.1.1 that selection is
   persisted (`files/custom-ko.ko` + `custom-ko.meta`) and restored on launch;
   a stale file that no longer validates is dropped, and a long press on the
   module row clears it. Since v3.2 the log box is selectable and has a
   **复制** action that copies the whole log; it only auto-scrolls while you
   are already near the bottom. Since v3.3.7.4 the app is called **Oxygen
   Root**, the header names the device (`Xiaomi Pad 9 Pro Max · yingtian ·
   Android 17`) and the supported range, the LogBox has a display-only
   verbosity filter (`日志: 全部 / 重要 / 关键`), and **导出日志** opens the
   system share sheet with the full log file through a read-only
   `ContentProvider`. v4.0.0.0 added the new launcher icon (frosted near-white tile with
   a `#FAFEFF` background, liquid-oxygen gradient "O" ring (`#CFEFFF → #7CC8F0`), pale-cyan
   "2" `#2AA8E8`, white monochrome layer) and the liquid-oxygen palette on top
   of that UI. Since v4.0.1 the payload also stages and loads a bundled
   **status companion** (`assets/o3selhide.ko` → `/data/local/tmp`,
   `finit_module`) right after the root proof and **before** KernelSU. Since
   v4.1.0 that companion hides its own module from `/proc/modules` and
   `/sys/module` and filters `ksu`-containing `context`/`access` writes from app
   uids ≥ 10000; v4.1.1 extends it to rewrite the `/sys/fs/selinux/access`
   av_decision seqno from the post-injection policy value (2) back to the
   clean-boot value (1) for those uids, so the fake status page and the access
   responses agree. It changes only this detection surface, not the SELinux
   posture or the KernelSU feature set.
5. **O1 (XRING) profile.** A recognised O1 device always runs a two-step risk
   confirmation first. The payload carries both O1 `selinux_state` constants and
   picks the legacy (OS4.0.0.x) or current-OTA (OS4.0.5.0/4.0.6.0) one from the
   kernel release string; `O3P_SELINUX_PROFILE=o1` no longer forces the legacy
   constant (v3.3.6). On the two analysed kernels (v3.3.7.2) the profile also
   enables **shadow mode**: the payload patches the in-memory copy of the stock
   tiann v3.3.1 LKM to NOP its `tracepoint_probe_register_prio` call, loads that
   LKM so its dispatcher exists but its `sys_enter` hook is not yet registered,
   and then loads `o3ksu_shadow.ko`. The shim copies the 469-entry
   `sys_call_table` into its own `.bss`, places KSU's dispatcher in the
   `ksu_dispatcher_nr` slot, installs a kprobe on `invoke_syscall` that
   redirects dispatch to the shadow copy, and only at the end registers KSU's
   static `sys_enter` handler with `tracepoint_probe_register_prio(…, INT_MIN)`.
   The real `sys_call_table` page is never written, so O1's EL2 read-only
   protection no longer matters. The payload also neutralises the LKM's own
   late-load `setenforce(true)` call in the in-memory copy and restores Enforcing
   itself (`SELINUX_RESTORE`) once the shim is live. If the shim fails (or the kernel is not one of
   the analysed builds, or the shim asset is missing) the payload unloads
   KernelSU (`O3SHADOW_ROLLBACK`) and the legacy rootd-only O1 path is used:
   `O3P_NOKSU=1`, root from `@o3p_rootd`, SELinux Permissive, no manager. v4.1.0
   keeps this Traditional flow as the default and adds the app-side module-mode
   choice — **Adaptive** (experimental) feeds the payload a fork selected from
   the installed manager instead of `tiann`, gated by a warning dialog and a
   mandatory checkbox and persisted in `SharedPreferences` — plus a custom
   `.ko` that passes `O1LkmValidator` (OK/WARN/FAIL; a FAIL can be forced).
   Both new paths use the same shadow shim and the same rollback. See
   [`docs/O1_KERNELSU_SHADOW.md`](docs/O1_KERNELSU_SHADOW.md) and
   [`docs/TESTING_O1.md`](docs/TESTING_O1.md). The **test** build additionally
   hides a root console behind a long press of the version row: three
   non-skippable confirmations, then commands run as root through the `rootd`
   socket (requires one payload run in the current boot). The stable build does
   not contain the console classes.

**Optional wacom chain (v4.2.0).** With the App's **Experimental Wacom kernel
chain** toggle on, the payload takes a different branch: it stages `o3w`,
`fixcred.ko`, `fsfix.ko` and `ksu_relink` under `/data/local/tmp/o3w/` and forks
the `o3w` helper as root, leaving the CVE-2026-98260 chain untouched. The helper
uses a HID wacom use-after-free to write 8-byte values, hijacks the
`file_systems` global for an arbitrary read through `/proc/filesystems`, points
the current task's `cred`/`real_cred` at `init_cred` (`fixcred.ko` repairs the
pair), then leaves a root daemon and reloads a kallsyms-relinked KernelSU LKM
(`ksu_relink`); `fsfix.ko` restores the hijacked `file_systems` list before the
companion/KernelSU load. It sets `panic_on_oops=0` and SELinux permissive before
the triggers, creates no zombie and uses no POSIX timer, and a reboot clears all
temporary state. The path is experimental, default off, and hardware-verified on
`yingtian` only — see Limitations.

See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for offsets, the write
primitive, the KernelSU patch, the shadow-table design and the porting guide.

## Quick start

1. On the device: enable Developer options → Wireless debugging (or ADB).
   Install **Shizuku** / ShizukuX and start it in **shell mode**:
   `shizuku_plus_server` must run as `uid=2000`, `u:r:shell:s0`.
2. Install `release/o3root2-v4.2.0.apk` (MIUI may need "Install via USB" allowed).
3. Open **Oxygen Root**, grant the Shizuku permission, press
   **Continue to UID 0**. The log shows `★ UIDNOW uid=0`,
   `★ KSU_MODULE LIVE`, and the KernelSU manager opens (on O1 see the
   paragraph below — the shadow mode defaults to the tiann manager, Adaptive
   can use another installed fork but is experimental, and the fallback path
   has no KernelSU at all). The default chain is unchanged. The optional
   **Experimental Wacom kernel chain** toggle (default off) switches Continue
   to the wacom chain; it is experimental, hardware-verified on `yingtian` only,
   and covered by the Limitations below.

Testing on an O1 device (`dijun` / `jinghu` / `violin`)? Install
[`release/o3root2-v4.2.0.apk`](release/o3root2-v4.2.0.apk) and follow
[docs/TESTING_O1.md](docs/TESTING_O1.md). O1 has two kernel generations:

- **legacy OS4.0.0.x** — `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`,
  42,936,832 B, `sha256 0d9917ca…`, `selinux_state 0xffffffc082958630`. This is
  the generation that was **community-tested once** (issue #2: `jinghu` /
  OS4.0.0.16, two clean boots with `uid=0` + `@o3p_rootd` in under 10 s, attempts
  1–2); the maintainer has **not** independently verified it, and `dijun` /
  `violin` remain untested. That report exercised the rootd-only path, **not**
  the v3.3.7.2 shadow path.
- **current OS4.0.5.0 / OS4.0.6.0** — `6.18.21-android17-5-g284297031c53-abogki553682993-4k`,
  42,940,928 B, `sha256 1a971c83…`, `selinux_state 0xffffffc082959630`. This
  generation was **statically analysed on 2026-11-14** (the two images differ
  only in `selinux_state`), and its **shadow path was community-tested once on
  2026-11-15** (`jinghu` / OS4.0.5.0: SELinux Enforcing, KernelSU manager shows
  the LKM working — see
  [`docs/evidence/o1-shadow-success-2026-11-15/`](docs/evidence/o1-shadow-success-2026-11-15/)).
  The rootd-only path has still not been run on this generation, the run has not
  been repeated (no second cold boot), and the maintainer has not independently
  verified it. v3.3.5
  failed on these OTAs because its payload still used the legacy constant — the
  stale address lands inside `selinux_avc` instead of clearing `enforcing` —
  v3.3.6 fixed that with a dual-constant payload, and v3.3.7.2 adds the shadow
  path.

The gate accepts both analysed kernels
(`固件门禁通过（O1 影子模式：…）` in shadow mode; `固件门禁通过（O1 实验性：…）`
when the build cannot use the shadow path); any other `6.18.21-android17…-4k`
kernel on an O1 codename is admitted in relaxed mode
(`固件门禁通过（O1 宽松模式：…）`) and uses the rootd-only fallback.

**Shadow path (analysed kernels; Traditional default, Adaptive experimental).**
The status companion loads **before** KernelSU, so expect
`COMPANION load rc=0 errno=0 param=min_uid=10000` from the payload plus
`o3selhide: init ret=0 …`, `o3selhide: tx filter ret=0 …` and
`o3selhide: hidden from /proc/modules and /sys/module` from the module.
Expected shadow log order:
`KSU_TP_NOP n=1 off=0x…` → `KSU_SE_NOP n=1 off=0x…` → `KSU_MODULE LIVE` →
`O3SHADOW_PREP got=6` → `O3SHADOW_SYM got=5` → `O3SHADOW_CFG rc=0` →
`O3SHADOW_FINIT done=1 status=0x0 rc=0 shim=1` → `O3SHADOW_LOAD rc=0` →
`SELINUX_RESTORE rc=0 enforce=1`, then the KernelSU manager shows the LKM
working and SELinux ends **Enforcing**. These markers are **confirmed on one
community run** (2026-11-15, `jinghu` / OS4.0.5.0, v3.3.7.2): full sequence in
[`docs/evidence/o1-shadow-success-2026-11-15/README.md`](docs/evidence/o1-shadow-success-2026-11-15/README.md).
If you see `O3SHADOW_ROLLBACK`, the
shim did not load, KernelSU was unloaded again, and the run continues on the
rootd-only path (success markers then are `SELWRITE target=0x…959629`
(current OTA; `0x…958629` on legacy), `ENFORCE:[0]`, `UIDNOW uid=0 euid=0 gid=0`,
`ROOTD … socket ready` and `FULLROOT armed=1`, with SELinux Permissive and no
manager). Both paths print `SELINUX_PROFILE kernel=… base=… src=…`. The single
2026-11-15 shadow run was not repeated (no second cold boot), so do not treat
attempt counts or timings on the shadow path as established; the ~2-attempt /
<10 s figure is the legacy rootd community number.

The historical `v3.3.5-o1-test` APK is **not** a tester build any more: it only
works on the legacy generation and must not be used on OS4.0.5/4.0.6 (stale
payload). No O1 test APK was published for v3.3.6–v4.2.0 — the verify-only
`4.2.0-o1-test` variant (versionCode 40201) is built locally by
`VERIFY_BETA=1` and is not a release. For O1 the stable `v4.2.0` APK is the
tester build: it keeps the v3.3.7.4 Traditional shadow/rootd flows, the
v4.1.0 experimental Adaptive module mode and custom `.ko` path (the picker was
fixed in v4.1.2), and v4.2.0 adds the optional wacom chain but hides its toggle
on O1 (not adapted). The default-chain payload keeps the v4.1.0 exploit and
reclaim stages (rebuilt for v4.2.0), so those stages are unchanged.

No manager installed? In Traditional shadow mode the app installs the bundled
tiann manager APK (accept the system prompts); Adaptive mode expects the
manager whose fork it will load; the rootd-only fallback does not need one.

## Repository layout

```
AGENTS.md   entry point for automated contributors (invariants, traps, checks)
app/        Android app sources (Java), manifest, res, build.sh
payload/    o3p.c (exploit payload + runtime KernelSU loader), 248-symbol
            fallback table / relinker, mk_payload.py, build-payload.sh,
            shadow/ (o3ksu_shadow.ko shim: source, Makefile, README),
            companion/ (o3selhide.ko status companion: source, Makefile),
            o3w/ (optional wacom chain source + prebuilt o3w / fixcred.ko /
                  fsfix.ko / ksu_relink),
            legacy/ (earlier revisions)
tools/      OTA/kernel extraction + verification scripts
docs/       architecture, security, build, OTA analysis, O1 shadow design,
            tester guide, evidence screenshots
scripts/    toolchain fetcher, env template, build-all
release/    prebuilt APK + checksums
third_party/ notices for bundled third-party components
```

## Build

```bash
bash scripts/fetch-toolchain.sh
cp scripts/env.example.sh env.sh && . ./env.sh   # edit paths
bash payload/build-payload.sh                    # -> payload/build/libo3p.so
bash app/build.sh                                # -> app/o3root2.apk (bundles the shadow shim by default)
```

The shadow shim is built separately against the DDK `android17-6.18` tree:
`make -C <kdir> M="$PWD/payload/shadow" ARCH=arm64 LLVM=1 LLVM_IAS=1 CC=clang modules`,
then `llvm-strip --strip-debug payload/shadow/o3ksu_shadow.ko`. `app/build.sh`
takes `SHADOW=1` by default and copies `SHADOW_KO` (default
`payload/shadow/o3ksu_shadow.ko`) into `assets/o3ksu_shadow.ko`; `SHADOW=0`
builds an app without the shim asset (shadow mode then falls back immediately).

The status companion is built separately too, in `payload/companion/`:
`make KDIR=<kdir> ARCH=arm64 LLVM=1 LLVM_IAS=1 CC=clang modules`, then
`llvm-strip --strip-debug payload/companion/o3selhide.ko` (committed as
224,496 B, sha256 `4c6eb682…`). `app/build.sh` requires it by default
(`COMPANION_KO=…`) and copies it to `assets/o3selhide.ko`.

The optional wacom chain helper is `payload/o3w/o3w.c`; `app/build.sh` stages
its prebuilt artifacts from `payload/o3w/prebuilt/` (`o3w`, `fixcred.ko`,
`fsfix.ko`, `ksu_relink`) into the APK assets. The default build needs no
separate toolchain for it.

Full prerequisites and troubleshooting: [`docs/BUILD.md`](docs/BUILD.md).

## Limitations

- **Boot-only**: reboot removes root and KernelSU. Persistence would require
  patching `boot`/`init_boot` (blocked by the locked bootloader) and is out of
  scope.
- **The wacom chain is experimental and device-bound**: it is a second,
  optional chain (App toggle, default off) and is **not** part of the default
  path. It was hardware-verified only on `yingtian` (one clean-boot App E2E);
  O1 and `lhasa` need per-kernel constants/symbols and are not adapted (the App
  hides the toggle on O1). It is per-boot root like the default chain, sets
  `panic_on_oops=0` + SELinux permissive during the run, and restores
  `/proc/filesystems` before continuing; a failed run is a retry or a reboot.
  Treat one passing E2E as a single data point, not a success-rate claim.
- **Probabilistic**: the UAF race needs 1–6 attempts (occasionally more). The
  app retries; a reboot usually helps. With the reclaim-v2 payload (introduced in
  v3.3.7.4 and carried into v4.0.1/v4.1.0/v4.1.1/v4.1.2/v4.2.0) the measured cold-boot
  rate on `yingtian` is **8/10** (1.9 attempts on average),
  so treat a cold boot as a retryable probability, not a guaranteed root.
- **Reclaim rate is not yet at target, and the optimisation is frozen**:
  **80 % per cold boot vs a ≥ 90 % target** (10 cold boots, 2 misses, both
  `SAFE_ABORT reason=NO_RECLAIM`). The root cause is that the victim page is
  not returned to the buddy allocator, not a spray-capacity limit. SLUB
  analysis showed the remaining `NO_RECLAIM` aborts come from the allocator
  retaining ~20 % of the victim slab pages (`cpu_partial`/`min_partial`
  defaults); longer waits, more rounds, multi-CPU churn and a churn refactor
  were all measured within noise or worse, so **no code change was adopted**
  and v4.1.0 keeps the v3.3.7.4 configuration unchanged (v4.0.1 repeated the
  8/10 run; v4.1.1/v4.1.2 ship the same payload and v4.2.0 keeps the same
  reclaim code (rebuilt); the churn-refactor experiment is research-note-only). Do not copy the 8/10 figure to another
  kernel or device as a guarantee. `BAD_OFFSET_REPAIR … -> pipe coverage`
  means the payload switched that attempt to the pipe engine automatically —
  that is a recovery path, not a failure.
- **`SAFE_ABORT` is a safety barrier, not a failure-free guarantee**: on an
  unverified timer page the payload stops, keeps the zombie (so the timer tree
  stays referenced), writes `/data/local/tmp/o3p_safe_abort`, and the app
  requires a reboot before the next run. If the holding payload is killed
  instead (manual reboot, OOM killer) before that controlled reboot, init's
  `wait4` can still walk the broken timer tree and panic. The reboot-required
  UX is the documented mitigation; do not claim that failure is always safe.
- **SELinux posture**: on yingtian/lhasa v3 ends in **Enforcing** with a clean
  `selinux_state` (`policycap` untouched), so MAC stays on. Only the legacy
  `O3P_SELDIRTY=1` path ends Permissive (MAC off system-wide); see the security
  notes. On O1 the default outcome depends on the path: the v3.3.7.2 shadow path
  ends **Enforcing** (the payload restores it with `SELINUX_RESTORE` after the
  shim is live; the LKM's own late-load `setenforce(true)` is neutralised); the
  rootd-only fallback ends **Permissive** by design and needs a reboot to
  restore Enforcing. The v4 status companion does **not** alter any of this: it
  only fakes the status page, hides its own module and filters `ksu`-containing
  app writes to `context`/`access`.
- **O1 shadow path has one community run**: v3.3.7.2's shadow syscall table was
  run successfully once on 2026-11-15 (`jinghu` / OS4.0.5.0: SELinux Enforcing,
  KernelSU manager shows the LKM working — see
  [`docs/evidence/o1-shadow-success-2026-11-15/`](docs/evidence/o1-shadow-success-2026-11-15/)).
  The maintainer has **not** independently repeated it; there was no
  reboot-retest, no manager `su`/authorization/module-install test and no second
  cold boot, and `dijun` / `violin` and the legacy OS4.0.0.x generation have not
  tried the shadow path. It exists only for the two analysed kernels and the
  tiann v3.3.1 manager/LKM
  pair; there is no per-build fallback other than unloading KernelSU and using
  the rootd path. Treat one success as a single data point, not as a broad
  compatibility claim. Reboot if anything behaves unexpectedly. v4.1.0's
  Adaptive module mode and custom-`.ko` path (unchanged in v4.1.1/v4.1.2/v4.2.0)
  add **no**
  O1 hardware evidence; Traditional remains the default and the only path with
  a community run.
- **O1 fallback has no KernelSU**: when the shadow path does not apply (loose
  kernel, missing shim, shim failure) root is `@o3p_rootd` only — no KernelSU
  manager, no `su`, no KSU allow-list; root disappears at reboot. The legacy
  OS4.0.0.x generation has one community report (`jinghu`, issue #2) for that
  path and the maintainer has not independently verified it; on the current
  OS4.0.5.0/4.0.6.0 generation the rootd-only path has **no hardware run** (the
  2026-11-15 run exercised shadow mode, not the fallback). v3.3.5 fails on the
  current generation; use the current stable v4.2.0 there.
- **Status hiding is status-only**: the companion removes its own module from
  `/proc/modules` and `/sys/module` and filters `ksu`-containing
  `context`/`access` writes from app uids ≥ 10000; since **v4.1.1** it also
  rewrites the `/sys/fs/selinux/access` av_decision seqno from the
  post-injection policy value (2) back to the clean-boot value (1) for those
  uids (unchanged in v4.1.2/v4.2.0). It fakes the status page, the access-response seqno and the "ksu"
  writes — not the policy itself: privileged readers (root, uid < 10000) can
  still see the module through kallsyms/`dmesg`/other module-visible state,
  writes that do not contain "ksu" are untouched, and this is not a general
  anti-detection or anti-forensics guarantee.
- **Legacy policycap side effect**: only with `O3P_SELDIRTY=1`. That path
  still writes the old dirty value, so any `setenforce 1` stalls Wi-Fi TX until
  `setenforce 0` or reboot. The v3 default avoids it and ships no recovery UI
  (v1.8–v2.1 had a guard and a recovery button).
- **KernelSU LKM ABI**: upstream built the module for `6.18.32-4k`; it is
  relinked for this `6.18.21` kernel and therefore taints the kernel. On O1
  shadow mode additionally patches two `CALL26` sites in the **in-memory** LKM
  copy (`mov w0,#0` with the relocation cleared, not a literal `NOP`): its
  `sys_enter` registration and its own late-load `setenforce(true)`, so the shim
  registers KSU's handler last and the payload can still resolve symbols; the
  committed LKM file is unmodified. The four bundled LKMs were not all
  exercised on hardware: the SukiSU-Nova module is statically checked only
  (259 undefined symbols, all resolved in the three 6.18.21 kernel symbol
  tables; vermagic matches `6.18.32`). The status companion is a **separate**
  project-authored GPL-2.0 module (not another KernelSU fork) loaded before
  KSU; it does not change the LKM ABI picture. Do not treat this
  as a production root solution.
- **Profile-bound**: offsets/addresses are compiled for this exact kernel. A
  different build needs a new profile (see the porting section in
  `docs/ARCHITECTURE.md`). The O1 profile is the guarded exception: it carries
  `selinux_state` constants for the two analysed O1 generations and selects one
  from the kernel release string, and it also accepts any other
  `6.18.21-android17…-4k` build on an O1 codename in relaxed mode — that mode
  defaults to the current-OTA address and uses the rootd-only fallback (no
  shadow path), because the shadow design is only validated against the two
  analysed kernels. The legacy generation is community-tested on `jinghu` only
  and the current generation has one community shadow run (2026-11-15); neither
  is independently verified by the maintainer. The v4.1.0 Adaptive path
  (unchanged in v4.1.1/v4.1.2/v4.2.0) loads a **different fork's** LKM, which the shim was
  not validated against; it remains experimental and off by default.

## Evidence

`docs/evidence/` contains device screenshots: the v3 app success log
(`v3_app_log.png`) and KernelSU running in Enforcing (`v3_ksu.png`); the older
v1.8 guard/recovery screenshots (`v18risk.png`, `v18rec.png`) are kept as
history. The first successful O1 shadow run is archived under
[`docs/evidence/o1-shadow-success-2026-11-15/`](docs/evidence/o1-shadow-success-2026-11-15/)
(App LogBox + KernelSU manager screenshots, full transcribed log, device/build
facts and scope limits). The v3.3.7.4 reclaim-v2 cold-boot harness numbers and
the 2026-11-16 app end-to-end run are recorded in
[`docs/research/SUCCESS-RATE.md`](docs/research/SUCCESS-RATE.md); the
success-rate optimisation stays frozen at that configuration in v4.2.0 (see
[Why v4.2.0](#why-v420-current-release), [Why v4.1.2](#why-v412-previous-release),
[Why v4.1.1](#why-v411-previous-release) and
[Why v4.1.0](#why-v410-previous-release)). The v4.1.0 status-companion result
(春秋 Native check-Eros 8→6 items, `o3selhide` absent from `/proc/modules` and
`/sys/module`) is a maintainer-measured single-device run on `yingtian` /
OS4.0.21 (2026-11-17). The v4.1.1 access-seqno fix was measured on the same
device on 2026-11-18: check-Eros 4.6.3 shows **6** items with KernelSU + the
shipped companion, the same as the 6-item clean-boot baseline, and the
"检测 SELinux Policy" card is gone (7 items before the fix). The screenshots
(`work/selhide_companion_seqno/det_baseline.png`, `det_apk2.png`, `det_v9.png`)
live in the maintainer workspace, not in this tree, so neither companion result
has a separate in-repo evidence bundle. The v4.2.0 optional wacom chain has one
clean-boot App E2E PASS on `yingtian` (2026-11-25): Enforcing, no KernelSU and
no Shizuku auto-start before the run, toggle on, one Continue tap — then
`WACOM_CHAIN rc=0`, `WACOM_KSU_LIVE=1`, KernelSU live, Enforcing, unchanged
`boot_id`, normal `/proc/filesystems` and `COMPANION_MODULE_LIVE=1`. The logs
and screenshots (`work/cve99491_self/M5_APP_E2E.log`, `app_e2e_final.png`, …)
live in the maintainer workspace, not in this tree; the chain and the M5 result
are written up in [`docs/research/CVE-2026-99491.md`](docs/research/CVE-2026-99491.md).
Detailed logs and the write-up live in
[`docs/APP_O3_ROOT.md`](docs/APP_O3_ROOT.md).

## Docs

| file | content |
|---|---|
| `docs/AGENT_HANDOFF.md` | handoff for automated contributors: verified state, failed experiments, open work, repro workflow |
| `docs/AGENT_HANDOFF.zh-CN.md` | 交接说明（中文版） |
| `docs/ARCHITECTURE.md` | exploit chain, write primitive, KernelSU loading (runtime kallsyms, no init patch), O1 shadow syscall table, constants, porting |
| `docs/ARCHITECTURE.zh-CN.md` | 架构说明（中文版） |
| `docs/SECURITY.md` | threat model, side effects, recovery/cleanup |
| `docs/SECURITY.zh-CN.md` | 安全说明（中文版） |
| `docs/BUILD.md` | build + install + verification (payload, O1 shim, app) |
| `docs/BUILD.zh-CN.md` | 构建说明（中文版） |
| `docs/TESTING_O1.md` | O1 tester guide: shadow mode, both kernel generations, expected logs, fallbacks |
| `docs/TESTING_O1.zh-CN.md` | O1 测试指南（中文版） |
| `docs/O1_KERNELSU_SHADOW.md` | O1 KernelSU shadow syscall-table design: no-window sequence, cfg v3, compatibility, failure modes |
| `docs/APP_O3_ROOT.md` | full development log / validation report |
| `docs/research/CVE-2026-99491.md` | wacom HID UAF feasibility note + the optional v4.2.0 wacom chain (M5 result) |
| `docs/MIRRORS.md` | mirrors and distribution (GitLab / Codeberg, offline bundle) |
| `docs/V3-DESIGN.md` | v3 design analysis; why the single-reap variant was abandoned |
| `docs/PRIOR-ART.md` | prior art, credits, adoption matrix (sources + commits) |
| `docs/PRIOR-ART.zh-CN.md` | 先前工作与致谢（中文版） |
| `docs/history/README.md` | index of superseded reports (dates + why they are historical) |
| `docs/history/OTA_4.0.16_kernel_report.md` | OTA extraction, kernel analysis, KASLR constants |
| `docs/history/CVE-2026-98260_FEASIBILITY.md` | vulnerability analysis and upstream fix references |
| `docs/history/CVE-2026-98260_FEASIBILITY.zh-CN.md` | 可行性报告（中文版） |
| `docs/history/ROOT_ACHIEVED_OS4.0.16.md` | first end-to-end run notes |
| `docs/history/ALTERNATIVE_ROOT_DIRECTIONS.md` | directions considered before this chain |
| `AGENTS.zh-CN.md` | 自动化贡献者入口（中文版） |
| `README.zh-CN.md` | 本 README 的中文版 |
| `payload/README.md` / `payload/README.zh-CN.md` | payload internals (EN / 中文) |
| `payload/shadow/README.md` | `o3ksu_shadow.ko`: cfg v3, build, runtime sequence |
| `tools/README.md` / `tools/README.zh-CN.md` | OTA/kernel tooling (EN / 中文) |
| `NOTICE.zh-CN.md` | 第三方组件说明（中文版） |
| `third_party/NOTICE.zh-CN.md` | 第三方组件明细（中文版） |

## Disclaimer

This project is published for **security research and education** only.

- Use it **only on devices you own** and can afford to lose or reset. Do not use it on shared, corporate, or third-party devices.
- Running it can **crash, reboot, or soft-brick** the device, cause **data loss**, and **void warranties**. It modifies kernel memory and loads an unsigned kernel module; until the next reboot the device is in a non-standard, tainted state.
- It may be **illegal or contractually prohibited** in your jurisdiction or under your device/carrier terms. You are responsible for compliance.
- The software is provided **as is, without warranty of any kind**, express or implied, including merchantability, fitness for a particular purpose, and non-infringement. The authors and contributors are **not liable** for any claim, damage, or other liability arising from its use.
- Not affiliated with, endorsed by, or supported by Xiaomi, KernelSU, Shizuku, or Google. All trademarks belong to their owners.
- If you do not accept these terms, do not use the software.

## License

MIT — see [`LICENSE`](LICENSE). Bundled third-party components keep their own
licenses; see [`NOTICE.md`](NOTICE.md) and
[`third_party/NOTICE.md`](third_party/NOTICE.md).

---

[![](https://img.shields.io/badge/powered_by-dsh-4D6BFE?style=flat-square&logo=deepseek&logoColor=white)](https://github.com/deepseek-ai/deepseek-harness)
