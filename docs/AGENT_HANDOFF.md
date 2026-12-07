# Agent handoff — state, history, and open work

> 中文版：[`AGENT_HANDOFF.zh-CN.md`](AGENT_HANDOFF.zh-CN.md)。若中英文不一致，以英文版为准。

This is the second document an automated contributor should read after
`AGENTS.md`. It records what has actually been verified on hardware, the
experiments that already failed (so they are not repeated), and the remaining
work with rough effort estimates.

## Internal 4.4.0 test build (not released)

The 2026-12-08 internal build `work/ktool/o3root2-v4.4.0-internal.apk` (14,681,990 B, sha256 `F582317A4302FBD023988110DA6B53025EBBAF795177BC969D72F69E37782A9A` (official-cert RC; internal test-signed build `C58AB8E…`), versionCode 40400 / versionName 4.4.0, test signer) extracts `CustomKoStore`, `LogStore`, `AssetStore` and `PayloadCoordinator`. Payload assets are read on the payload thread; the Activity may be destroyed and rebound while the run continues, with status/log replay. Commit `81189ed` fixes the audited headless `SAFE_ABORT` boot-id/final-state, `onCreate` idempotence, atomic `bindAndSnapshot`, loaded-KSU phase line and running-state button. Commit `463f76b` probes the six fixed assets with `open()` instead of `AssetManager.list("")`, matches `selinux enforce=0` for the transient Wacom permissive state, removes the `RunStatus.Snapshot` rollback, guards firmware status writes with `coordinator.hasRunState()`, and removes the duplicate `Main.onLine` status parsing (`StatusTask`/`statusNow`/`cacheCompanion`). `scripts/verify.sh` stable + beta passed. A cold-boot Wacom run loaded KSU, reached `uid=0`, kept `COMPANION_PARAM=min_uid=10000 enable_lsp=1` and `COMPANION_MODULE_LIVE=1`, and exited 0. A `wm density 420` change during the payload forced an Activity rebuild: the rebound UI still showed `Permissive` and the run in progress, and the payload completed; after restoring density the Activity rebuilt again, and the UI dump had exactly one startup version/asset/firmware header and one `payload exit=0`, with final `Enforcing`. Incremental install now shows all assets ready; the first frame can still be slow under IncrementalFS. The 4.4.0 UI now uses a 40/60 two-column layout on landscape `screenWidthDp >= 720` (single column below), `WindowInsets` safe-area padding, and 48dp log/config action targets; wide and narrow layouts were screenshot-tested on yingtian. The official-cert RC (`F582317A…82A9A`, 14,686,088 B, cert `454260ca…09953`) was installed after uninstalling the test-signed build; the device base.apk hash matches and the wide/portrait layouts passed. A cold boot (`3ed72bed…`) then ran the default chain on the RC itself: `UID 0`, `KSU_MODULE LIVE`, `payload exit=0`, final Enforcing, manager opened. A v4.3.3→4.4.0 RC update was also verified by installing v4.3.3, enabling Wacom, then installing the RC in place: versionCode 40400, `firstInstallTime` preserved, Wacom preference inherited. Direct downgrade to v4.3.3 is refused by the system (`INSTALL_FAILED_VERSION_DOWNGRADE`). Public release remains v4.3.3; companion/o3w/payload and `release/` are unchanged, and this RC is not pushed or tagged. See `work/ktool/APP-4.4.0-REBIND-TEST.md`, `work/ktool/APP-4.4.0-AUDIT-FIX.md` and `work/ktool/UI-4.4.0-WIDE-INSETS.md`.

## Project state

| item | value |
|---|---|
| release | v4.3.2 (**Oxygen Root**), `release/o3root2-v4.3.2.apk` (14,673,800 B, sha256 `ec852e3872e6c995f1b161e1c04e0d13888d3f1e00f4fde2285afa56f3066538`, versionCode 40302; package id stays `o3.st.root1`, same official signer as v4.2.1 so it upgrades in place). First public build of the v4.3 companion line: `enable_lsp` is gated to the exact verified yingtian/lhasa kernel; the wacom chain forwards `O3P_COMPANION_PARAM`; `system_server -> system_server:process` clears only `PROCESS__EXECMEM` (0x02000000), preserving the other self permissions. Companion KO 256,344 B / `a3989ffcc8b11cca60c6c26d066bef59d0189f8448d5f47b63df49532b43ff40`. One yingtian cold-boot/wacom/LSPosed run: Duck Build 1159 SELinux/LSPosed CLEAR, `system_server/self execmem` and `apk_data execute` DENIED/DENIED, DirtySepolicy compatibility=OK; 春秋 only USB-debug warning; Maple 335/335 (user observation). TEE and Dangerous Apps remain third-party/device findings. `release/SHA256SUMS.txt` updated; the official v4.2.1→v4.3.2 in-place upgrade is verified (same signer, versionCode 40302, firstInstallTime preserved), and the release is pushed to Codeberg `main` + tag `v4.3.2` (GitLab not updated, GitHub suspended). |
| local release (v4.3.3, not yet pushed) | Local official package `release/o3root2-v4.3.3.apk` 14,681,992 B, sha256 `67f10aa8f11955a900d6f06006d377f9e63bf629615c2f186705c9f5869ff8ce`, versionCode 40303 / versionName 4.3.3, official signer (CN=Ennea O3V2 Patched, same cert as v4.3.2). App-only status/log/diagnostics pass: single `RunStatus` model and 5-row card, all 5 review bugs + 3 omissions, dynamic subtitle, stale Shizuku reminder hidden when connected, Shizuku entry, exact companion parameter parsing and boot-id cache, rootd probe switched to `@o3p_rootd`, LogWriter, single-file diagnostics. Companion/o3w/payload unchanged; `release/SHA256SUMS.txt` and `release/RELEASE_NOTES_v4.3.3.md` are updated. Commits `ace3c38`, `eba4a90`, `34fcbe5`; `scripts/verify.sh` stable + beta passed. On 2026-12-07 the RC was installed in place over official v4.3.2 on yingtian (`firstInstallTime` preserved); after cold boot `a9813081-a771-4fff-b488-3854cb11f679` the wacom chain loaded KSU, final SELinux was Enforcing, companion showed loaded with actual `min_uid=10000 enable_lsp=1`, and both `COMPANION_PARAM` and `COMPANION_MODULE_LIVE` were kept. Wacom toggle, diagnostics and the five-row card were smoke-tested. The ROOTD start/answer in diagnostics came from an earlier default-chain run; this wacom run did not start rootd, so `rootd=0` is accurate; rootd lifecycle is left to a payload iteration; no new Duck/Maple/春秋 run; pushed to Codeberg `main` + tag `v4.3.3`; remote release created (id 14308862, three assets; downloaded APK hash matches; GitLab/GitHub not updated). |
| previous release (v4.2.1) | v4.2.1 (**Oxygen Root**), `release/o3root2-v4.2.1.apk` (14,665,608 B, sha256 `3ddfe6e10778d0b3f4637f5c9df37b0d7605bc8c5d64aeb3c8c5a6eca150b4fa`, versionCode 40210; package id stays `o3.st.root1`). Companion-only v9 patch over v4.2.0: companion LKM v9 normalizes KSU SELinux types on `security_setprocattr`; the KSU selinuxfs query timing side-channel remains. It was the last public baseline before v4.3.2. |
| internal build (v4.3.1, not released) | v4.3.1 (**Oxygen Root internal**, versionCode 40301; local `app/o3root2.apk` 14,669,702 B, sha256 `72e72e624a3214367e3cfd891106d65f224ac785974f63cbb1b0dda3afae2028`). Merges the audited v31 companion into `payload/companion/o3selhide.c`: precise token parsing, LSPosed entry rewrites, and clearing only `FILE__EXECUTE` (0x4000) in the apk_data av_decision. A load-time gate (`enable_lsp`, default 0) keeps the v9 status/seqno/KSU behavior everywhere; the app passes 1 only for the exact yingtian/lhasa kernel build (lhasa has no independent device run), and O1/unknown kernels stay off. Both entrance kprobes register as one unit: tx-filter unavailability or either kprobe failure rolls back to `lsp_state=-1` without partial rewrite. Companion KO 255,816 B, sha256 `ea0e2aa8f3d5027cf2f1e0ff5818d83771e39f95dd8cde431c2663a9d51926a4`. v4.3.1 fixes the wacom path: `payload/o3w/o3w.c` now passes `O3P_COMPANION_PARAM` (default `min_uid=10000`) as the third `ksu_relink` argument, so `enable_lsp` reaches `finit_module`; v4.3.0's wacom path silently loaded the companion with `enable_lsp=0` and behaved like v9. The rebuilt `o3w` is 34,056 B, sha256 `feca62b745524d00a7b6161c5e4303e23a6680355862325cf3062b0cdcf806a2`. **Not** in `release/`, not tagged, public SHA256SUMS unchanged. One yingtian cold-boot/wacom/LSPosed run passed on 2026-12-04: `o3w.log` shows `COMPANION_PARAM=min_uid=10000 enable_lsp=1` and `COMPANION_MODULE_LIVE=1`; Duck Build 1159 reports SELinux/LSPosed CLEAR, `apk_data_file` execute DENIED/DENIED and DirtySepolicy compatibility=OK; Maple v3.2.0 reports 335/335 perfect. TEE remains Duck's only DANGER; lhasa still lacks an independent device run. See `docs/COMPANION-COMPATIBILITY.md`. |
| previous release (v4.2.0) | v4.2.0 (**Oxygen Root**), `release/o3root2-v4.2.0.apk` (14,661,512 B, sha256 `a7e9746acd94303e4c98bfa8d6e87630247f0140db8e0b2b66e0b0fa2d5e3f85`, versionCode 40200; package id stays `o3.st.root1`, upgrades in place). Adds a second, **optional and experimental** root chain: the self-developed **wacom HID UAF chain** (`payload/o3w/`; based on the public HID wacom use-after-free family / CVE-2026-99491 area, not a port of the upstream `exp.c`). Chain: wacom HID UAF -> 8-byte kernel write -> `/proc/filesystems` arbitrary read -> `task->cred`/`real_cred` = `init_cred` (`fixcred.ko` repairs both pointers in kernel context) -> root daemon -> kallsyms-relinked KernelSU LKM load (`ksu_relink`; `fsfix.ko` restores the temporarily hijacked `file_systems` global). It uses no zombie process and no POSIX timers, so it does not have the default CVE-2026-98260 chain's zombie-reap `rb_next` panic failure mode; it sets `panic_on_oops=0` and SELinux permissive first and always restores `/proc/filesystems` before continuing (verified; a reboot clears everything). App: new **"Experimental Wacom kernel chain"** toggle, default **OFF**, with a warning confirmation dialog (hidden on legacy O1; shown on the analysed O1 current kernel behind an extra O1 warning - static-calibrated profile, no O1 hardware run); when enabled, "Continue" runs the wacom chain instead of the default one. Success markers `WACOM_CHAIN rc=0` / `WACOM_KSU_LIVE=1`. The **default chain is unchanged** and is still what runs unless the toggle is enabled (same source as v4.1.2, rebuilt: `libo3p.so` 2,135,876 B sha256 `59b396a86f69058486d9b3b6ce4d77cf1e4f4adeabbfd4d8895fba7cffbac5cd`, `o3p.bin` 97,152 B sha256 `00cea326195635c3b7fc304134e9b4e7c80ce2da95b5123c7f4cc0a70ca02e05`, companion 224,496 B `4c6eb682…`, shadow shim 19,288 B `1acab527…`). Bundled wacom assets: `assets/o3w` 34,416 B sha256 `5aeaa02b379c013c0a27de10bdc8a9916c593af79a4161250e3df4aeeb720b42`, `assets/fixcred.ko` 192,960 B sha256 `f4f34e530975a94a440625107b555de014be7e324301d0b9a610f0b11799cfc9`, `assets/fsfix.ko` 189,280 B sha256 `d4f618a1fec0a575e6768bbe57a3e54efcd88adb1ddffc7474c2f77ede25e6a8`, `assets/ksu_relink` 11,768 B sha256 `5e1dffc0aa4e5f3c0241ae31f865cc05235a4af692cbd0bf70231661fd4fd0fe`. **Verified scope:** only `yingtian` was hardware-tested for the wacom chain, via a clean-boot App E2E (boot `bf093b15…`, Enforcing, no KernelSU, no Shizuku auto-start; user tapped "Continue" once) -> `WACOM_CHAIN rc=0`, `WACOM_KSU_LIVE=1`, KernelSU live, Enforcing, boot id unchanged, `/proc/filesystems` normal (`nodev sysfs`), `COMPANION_MODULE_LIVE=1`; the SukiSU Nova manager opened. **Known limits:** hardware-verified only on `yingtian`; the O1 current-kernel wacom profile is static-calibrated (symbols/offsets) with **no O1 hardware run** and an extra warning; legacy O1 and `lhasa` are not adapted (need per-kernel constants/symbols), per-boot root only, experimental/default OFF; O1 Adaptive/custom-`.ko` remain hardware-unverified. v4.2.0 also carries the v4.1.2 O1 custom-`.ko` picker fix. |
| previous release (v4.1.2) | v4.1.2 (**Oxygen Root**), `release/o3root2-v4.1.2.apk` (14,456,469 B, sha256 `5b6db51f73cfcd49e8f943731c674e87a20dc4eb53bd43e936017706943a62b8`, versionCode 40102; package id stays `o3.st.root1`, upgrades in place). O1 custom-`.ko` UI fix on top of v4.1.1: the stale `pickKo()` guard left over from the v3.3.6 O1-shadow staging no longer blocks selecting a custom KernelSU-family `.ko` in the analysed-kernel shadow mode; the picker now reaches the v4.1.0 `O1LkmValidator` flow (five shadow symbols, CALL26 to setenforce / tracepoint_probe_register_prio, `ksu_install_fd` magic `0x6fbb3035`, same-series vermagic) with OK/WARN/FAIL + forced-try and automatic fallback to the built-in blob. A selected custom `.ko` no longer forces the tiann manager in Traditional mode, and `o1ShadowUid` uses the actual manager package instead of hardcoded `me.weishu.kernelsu`. Payload, loader and companion are unchanged from v4.1.1 (`libo3p.so` 2,134,284 B sha256 `4af538d9…`, `o3selhide.ko` 224,496 B sha256 `4c6eb682…`, shadow shim 19,288 B `1acab527…`). O1 Adaptive/custom-`.ko` remain hardware-unverified (no O1 hardware run). Known limits unchanged. |
| previous release (v4.1.1) (**Oxygen Root**), `release/o3root2-v4.1.1.apk` (14,456,469 B, sha256 `8abf0f26a02902a4d7ef5be4b6eccbb07680690d88f60db9c13aa440f92a465b`, versionCode 40101; package id stays `o3.st.root1`, upgrades in place). A **companion-only patch** on v4.1.0: no app UI/behaviour changes and no payload-loader changes. The SELinux status companion (`assets/o3selhide.ko`, 224,496 B, sha256 `4c6eb682ca93efa851c7555b5066cb446b97c3fdb3d525e0709ec1fe7b0be213`, built from `payload/companion/o3selhide.c`) now rewrites the seqno field of `/sys/fs/selinux/access` av_decision responses from the post-injection policy value (**2** after KernelSU rule injection) back to the clean-boot value **1** for app uids (≥ 10000), while keeping the fake status page used by upstream KernelSU late-load (version=1, sequence=4, enforcing=1, policyload=1, deny_unknown=1), the app-uid `context`/`access` "ksu" filter and module self-hiding. **Root cause:** KernelSU's own "hide SELinux modifications" feature is non-functional on XRING kernels — `ksu_patch_text` silently fails to write `.rodata` under EL2 stage-2 protection — so v4.1.0's status-only fake left `access` responses carrying the post-injection seqno (2) against the fake status values and 春秋 check-Eros flagged `status.sequence/policyload、access seqno`; upstream KernelSU computes access decisions against the pre-injection backup policy (seqno=1) so its values match, but the companion cannot reach that backup policy, so it rewrites the response token instead. **Maintainer-measured** on `yingtian` / `OS4.0.21.0.XBMCNXM` / kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`: with KernelSU + the shipped companion, 春秋 Native **check-Eros 4.6.3** shows **6** anomaly items, identical to the clean-boot baseline with no KernelSU loaded; the "检测 SELinux Policy" card is gone (before the fix: **7** items with that card). Evidence screenshots `work/selhide_companion_seqno/det_baseline.png` (clean boot, 6) and `det_apk2.png` (KSU + shipped companion, 6), earlier failing `det_v9.png` (7). App E2E was not re-run because only the companion asset changed; the shipped asset was verified byte-identical inside the APK and loaded through the payload path. Payload unchanged (`libo3p.so` 2,134,284 B sha256 `4af538d9…`, `o3p.bin` 95,560 B sha256 `d565ac11…`), shadow shim unchanged (19,288 B `1acab527…`), reclaim/`SAFE_ABORT` frozen. Known limits unchanged: companion hiding is status/access-token/ksu-write filtering only (not general anti-detection); O1 Adaptive/custom-`.ko` remain hardware-unverified; `SAFE_ABORT` is still not panic-free. |
| previous release (v4.1.0) | v4.1.0 (**Oxygen Root**), `release/o3root2-v4.1.0.apk` (14,456,469 B, sha256 `b21f0fa902190950fd2ce4a3d813833f71fe23678b75b786b03813c8f976f409`, versionCode 40100; package id stays `o3.st.root1`, upgrades in place). Three changes on top of v4.0.1: (1) **O1 KernelSU module mode** — the analysed-kernel shadow flow now offers **Traditional** (default: tiann v3.3.1 LKM + shadow syscall table, the v3.3.7.2 design) and **Adaptive** (experimental: the payload picks tiann / KernelSU-Next / SukiSU-Ultra / SukiSU-Nova from the installed manager; enabling needs a warning dialog plus an explicit checkbox, persisted in `SharedPreferences` as `o1_adaptive`; not O1-hardware-verified); (2) **O1 custom `.ko`** — the new `O1LkmValidator` (ELF64/AArch64 `ET_REL`, `name=kernelsu`, the five required symbols, `CALL26` to `setenforce` and `tracepoint_probe_register_prio`, `ksu_install_fd` magic `0x6fbb3035`, same-series vermagic) reports OK/WARN/FAIL with a forced-try path; `PayloadRunner` no longer hardcodes tiann; (3) **status companion v4** — `assets/o3selhide.ko` (222,256 B, sha256 `e0413879…`) gains `hide_self` (absent from `/proc/modules` and `/sys/module`) and `filter_ksu` (kprobe redirect of `selinux_transaction_write`'s write ops; app uid ≥ 10000 `context`/`access` writes containing "ksu" return `EINVAL`), and works under the official KernelSU LKM when loaded **before** KSU. Payload rebuilt: `libo3p.so` 2,134,284 B sha256 `4af538d9…`, `o3p.bin` 95,560 B sha256 `d565ac11…`; shadow shim unchanged (19,288 B `1acab527…`); reclaim/`SAFE_ABORT` frozen. Maintainer-measured on `yingtian` / OS4.0.21: 春秋 Native check-Eros **8 → 6** (root-module and SELinux-policy items gone, `o3selhide` absent from `/proc/modules` and `/sys/module`, remaining six unrelated). Known limits: Adaptive and the O1 custom `.ko` are not O1-verified; `filter_ksu` only covers "ksu"-containing app-uid writes; self-hide stays status-only; `SAFE_ABORT` is still not panic-free; Traditional O1 behaviour equals v4.0.1. |
| previous release (v4.0.1) | v4.0.1 (**Oxygen Root**), `release/o3root2-v4.0.1.apk` (14,444,181 B, sha256 `fc129599…44cc1e`, versionCode 40001): first bundled **status-only** companion LKM (`assets/o3selhide.ko` 211,440 B, sha256 `3dcbe41b…`), staged by the app (`O3P_COMPANION_KO=` / `O3P_COMPANION_PARAM=min_uid=10000`) and loaded by the payload after the root proof and before KernelSU. Payload `libo3p.so` 2,134,284 B sha256 `4af538d9…`, `o3p.bin` 95,560 B sha256 `d565ac11…`; four-LKM container, O1 shadow flow, rootd, reclaim/`SAFE_ABORT` unchanged. Repeat cold-boot run on `yingtian` / OS4.0.21: **8/10** (maintainer-measured). |
| previous stable (v4.0.0.0) | v4.0.0.0 (**Oxygen Root**), `release/o3root2-v4.0.0.0.apk` (14,341,716 B, sha256 `0068c417d69ca3cd752f1619b6ef185844501c00a28065bf782cc62d3a2bc939`, versionCode 40000; package id stays `o3.st.root1`, upgrades in place). A **packaging/identity release**: the payload is **byte-identical** to v3.3.7.4 (`libo3p.so` 2,132,836 B sha256 `9f174f12…`, `o3p.bin` 94,112 B sha256 `fb296b0c…`, shadow shim 19,288 B sha256 `1acab527…`) and the app-side gates are identical, so the supported-device matrix and the risk profile do not change. New: (1) launcher icon — frosted near-white rounded tile (`#FAFEFF`), liquid-oxygen gradient "O" ring (`#CFEFFF → #7CC8F0`), bright azure subscript "2" (`#2AA8E8`), white monochrome layer; the in-app palette follows the same liquid-oxygen scheme (dark UI background `#060B12`, light `#F2FAFF`); (2) the version jumps to 4.0.0.0 / versionCode 40000 because the accumulated behavioural surface is release-sized: Oxygen Root rebrand + device header / LogBox filter / log sharing / auto-scroll fix, reclaim v2 (multi-round engine, 8-KiB pipe engine, `BAD_OFFSET_REPAIR`, `SAFE_ABORT` zombie contract, probe-lifecycle fix), SukiSU-Nova detection (tag 4 LKM, `com.sukisu.nova`, UAPI 6) and the measured 10-cold-boot 8/10 result; (3) the success-rate optimisation is **frozen** at the v3.3.7.4 configuration after SLUB analysis showed the remaining `NO_RECLAIM` aborts come from the allocator retaining ~20 % of the victim slab pages (`cpu_partial`/`min_partial` defaults); longer waits, more rounds, multi-CPU churn and a churn refactor were all within noise or worse, so no code change was adopted and the churn-refactor experiment is research-note-only (`docs/research/SUCCESS-RATE.md`). Static compatibility: see "Static compatibility (v4.0.0.0)" below. The `previous release (v4.1.0)` row keeps v4.1.0, `previous release (v4.0.1)` keeps v4.0.1, the `previous stable (v4.0.0.0)` row keeps the packaging release and the `previous release (v3.3.7.4)` row keeps v3.3.7.4 and the older artifacts |
| previous release (v3.3.7.4) | v3.3.7.4 (**Oxygen Root**), `release/o3root2-v3.3.7.4.apk` (14,415,444 B, sha256 `6d36561d…`, versionCode 33; package id stays `o3.st.root1`). This is the **reclaim v2** payload release plus the Oxygen Root UI: a multi-round reclaim engine (`O3P_ROUNDS` 32, `O3P_ROUNDMS` 80, `O3P_CHURN_ROUND` 1500; the default engine is still the socket-pair skb spray), a new whole-8-KiB **pipe engine** (`O3P_RECLAIM=1`, `O3P_PIPES=1024`, two pages per pipe per round) used by `BAD_OFFSET_REPAIR ... -> pipe coverage`, and the **SAFE_ABORT** contract — never `release_task()` a task whose timer tree references a page it does not own: `SAFE_ABORT reason=… zombie=1 reboot_required=1`, writes `/data/local/tmp/o3p_safe_abort`, holds the zombie until reboot; `O3P_LEGACY_REAP=1` is the unsafe debug escape hatch, `QUEUE_EMPTY` races are retried safely, and the trace-probe lifecycle was fixed so `free_slab` statistics are accurate. App: renamed **Oxygen Root** (label/title/log header/clipboard label), device header shows marketing name + codename + Android version (`Xiaomi Pad 9 Pro Max · yingtian · Android 17`) plus support and kernel lines, display-only LogBox filter `日志: 全部 / 重要 / 关键` (tap to cycle; 复制/export stay full), `导出日志` shares the file through the read-only `o3.st.root1.logs` provider, SAFE_ABORT reboot-required UX (`重启设备后重试`, runs blocked until `boot_id` changes), and the LogBox auto-scroll pin fix (43e26dc). Payload `libo3p.so` 2,132,836 B sha256 `9f174f12…`, `o3p.bin` 94,112 B sha256 `fb296b0c…`. Measured by the maintainer on `yingtian` / OS4.0.21 / kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`: 10 cold boots, **8/10 root**, 2 `SAFE_ABORT` (both `NO_RECLAIM`), 0 panic observed, 1.9 attempts on average (2.12 on success), slowest whole cycle 81 s including the 55 s boot wait; app E2E: first boot `SAFE_ABORT` → reboot → KernelSU loaded within 6 s, SELinux Enforcing, SukiSU Nova manager `LKM / 自定义 / 越狱模式` (`v3.0.0`, hook `Tracepoint Syscall Redirect`). Open gap: 80 % per cold boot vs a ≥ 90 % target (victim page not returned to the buddy allocator — not spray capacity); `SAFE_ABORT` is **not** panic-free if the holding payload is killed (init's `wait4` can hit the broken timer tree) — the mitigation is the reboot-required UX. O1 shadow flow and rootd fallback are behaviourally unchanged from v3.3.7.3 (same tiann LKM + shim, four embedded LKMs incl. SukiSU-Nova tag 4). Previous stable v3.3.7.3 (14,407,252 B, sha256 `069c6d9f…`, versionCode 32; four-fork LKM set) was withdrawn from `release/` and stays in git history at tag `v3.3.7.3`; v3.3.6 (`release/o3root2-v3.3.6.apk`, 14,243,344 B, sha256 `c53bc16b…`) stays available; v3.3.5 (14,243,344 B, sha256 `28dd6652…`) stays at tag `v3.3.5`; v3.3 (14,243,344 B, sha256 `c98a9ced…`) stays at tag `v3.3`, v3.2 at `v3.2`. The v3.3.7.4 APK itself was withdrawn from `release/` when v4.0.0.0 shipped and stays in git history at tag `v3.3.7.4`. |
| test build | v3.2.1-console, `release/beta/o3root2-v3.2.1-console.apk` (14,243,344 B, sha256 `9cba365a…`; hidden root console). The next test variant `4.2.0-o1-test` (versionCode 40201) is built locally only by `VERIFY_BETA=1` and is not published. The O1 shadow staging build `3.3.6-o1-shadow-test` (versionCode 27) lived only on the `o1-ksu-shadow` branch; its work was merged into v3.3.7.2, so it is history, not a release |
| O1 test build | v3.3.5-o1-test, `release/test/o3root2-v3.3.5-o1-test.apk` (14,247,440 B, sha256 `405158cc…`; v3.3.5 + hidden console; **historical** — it embeds only the legacy O1 `selinux_state` constant (`0xffffffc082958630`), so it fails on OS4.0.5.0 / OS4.0.6.0). The O1 tester build for v4.2.0 is the **stable APK** (shadow mode on the two analysed kernels with Traditional/Adaptive module modes and the `O1LkmValidator` custom-`.ko` option, rootd fallback otherwise; the Traditional O1 flow is unchanged from v3.3.7.3/v3.3.7.4/v4.0.1 and the optional wacom chain is hidden on legacy O1; on the analysed O1 current kernel it appears behind an extra warning because it is not adapted there). The legacy rootd path is community-tested on `jinghu` (OS4.0.0.16), maintainer not independently verified; the current O1 generation and the v3.3.7.2-era shadow path have one community run (2026-11-15, `jinghu` / OS4.0.5.0) — the v3.3.7.4 maintainer numbers are for the O3 `yingtian` payload flow, not O1. Previous O1 test build v3.3.4-o1-test stays at `release/test/o3root2-v3.3.4-o1-test.apk` (14,247,440 B, sha256 `1a298929…`) |
| verified device | Xiaomi Pad 9 Pro Max `yingtian`, HyperOS `OS4.0.16.0.XBMCNXM`, kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`; the v3.3.7.4 reclaim-v2 payload was measured by the maintainer on `yingtian` / OS4.0.21 (10 cold boots: 8/10 root, 2 `SAFE_ABORT`, 0 panic — see `docs/research/SUCCESS-RATE.md`), and v4.0.1's companion-staging rebuild repeated the same **8/10** on the same device (maintainer-measured). v4.1.0 added only companion v4 plus the O1 module-mode/validator plumbing and kept the reclaim/`SAFE_ABORT` configuration frozen; v4.1.1 ships the same payload (companion-only change), so that measurement still stands. The companion check-Eros results are single-device maintainer measurements on `yingtian` / OS4.0.21: v4.1.0 dropped the run from 8 to 6 items, and v4.1.1's access-seqno fix (measured 2026-11-18 on `OS4.0.21.0.XBMCNXM`) brings it to 6 items — identical to the clean-boot baseline — with the SELinux-policy card gone (7 items before that fix). OS4.0.16 / OS4.0.19 / OS4.0.21 all ship the same kernel blob (`sha256 cde87cd7…`) for the same required release string. v4.2.0's optional wacom chain was verified on the same device with a clean-boot App E2E on 2026-11-25 (boot `bf093b15…`, Enforcing, no KernelSU; KSU live, Enforcing, boot id unchanged, `/proc/filesystems` normal) — single-device, single-run evidence, and the chain is not adapted to O1 or `lhasa` |
| second target | `lhasa` (Xiaomi 18 Fold) `OS4.0.26.0.XPNCNXM` — same kernel sha256 `cde87cd7…` (boot header/ramdisk differ); **not device-tested**; not adapted to the optional wacom chain in v4.2.0 (needs per-kernel constants/symbols) |
| persistence | none (current boot only) |
| entry path | Shizuku **shell** server (`uid=2000`, `u:r:shell:s0`) → app → payload |
| optional wacom chain (v4.2.0, experimental) | default OFF, O3 only (hidden on legacy O1; on the analysed O1 current kernel it appears behind an extra warning). wacom HID UAF → 8-byte kernel write → `/proc/filesystems` arbitrary read → `task->cred`/`real_cred` = `init_cred` (`fixcred.ko`) → root daemon → `ksu_relink` KernelSU LKM load (`fsfix.ko` restores the hijacked `file_systems`). No zombie process, no POSIX timers, no `SAFE_ABORT`; sets `panic_on_oops=0` + permissive, restores `/proc/filesystems` before continuing, reboot clears state. Verified on `yingtian` only (clean-boot App E2E 2026-11-25: KSU live, Enforcing, boot id unchanged, `/proc/filesystems` normal); O1 / `lhasa` not adapted. Per-boot root. |

Success markers in the app log (in order):
`★ UIDNOW uid=0` → `KSU_INSMOD_OUT:[rc=0]` → `★ KSU_MODULE LIVE` →
`✔ 全部完成，正在打开 KernelSU…` → `top -> …me.weishu.kernelsu/.ui.MainActivity`.
The expected default-chain happy path is unchanged in v4.2.0 (same rootd/reclaim flow;
introduced in v3.3.7.4) (`ROOT PROOF` → `UIDNOW uid=0` → `FULLROOT armed=1`
covers the O3 rootd side).
With the optional **Experimental Wacom kernel chain** toggle on (O3 only), the default chain is skipped and the app log shows
`wacom chain: 本次使用实验性 wacom 路径` (staging) ->
`WACOM_CHAIN rc=0` -> `WACOM_KSU_LIVE=1` -> the manager opens with SELinux `Enforcing`, `/proc/filesystems` restored and `boot_id` unchanged; no
`SAFE_ABORT` zombie exists on this path (there is no held zombie). The o3w
log (staged under `/data/local/tmp/o3w/o3w.log`) carries the per-stage
markers `uaf0..uaf3`, `fixcred finit=0`, `verify cred=… real=… uid=0`,
`FS_RESTORE OK`, `COMPANION_MODULE_LIVE=1` and `KSU_MODULE_LIVE=1`.
On the two analysed O1 kernels v4.2.0 keeps the v3.3.7.2 shadow design, with
**Traditional** as the default module mode (`Adaptive` and a custom `.ko` go
through the warning/validator paths and have no O1 hardware run). The status
companion loads before KernelSU, so `COMPANION load rc=0 …` appears before
`KSU_TP_NOP`:
`SELINUX_PROFILE kernel=… base=0x…959630|958630` →
`KSU_TP_NOP n=1 off=0x…` → `KSU_MODULE LIVE` → `O3SHADOW_PREP got=6` →
`O3SHADOW_SYM got=5` → `O3SHADOW_LOAD rc=0` → the manager opens and SELinux
ends `Enforcing`. On a shim failure expect `O3SHADOW_ROLLBACK` and the rootd
fallback: `SELWRITE target=0x…959629` (`0x…958629` on the legacy kernel) →
`ENFORCE:[0]` → `CREDPTR … PTR_OK` → `★ UIDNOW uid=0 euid=0 gid=0` → rootd
(`fork` / `sock ready` / `FULLROOT armed=1`) → `CLIENT …` / `SHELL …`; there is
no manager and SELinux stays Permissive (see `docs/TESTING_O1.md`). The shadow
sequence above was confirmed on the first hardware run (2026-11-15, `jinghu` /
OS4.0.5.0), including `KSU_SE_NOP`, `O3SHADOW_CFG rc=0`,
`O3SHADOW_FINIT done=1`, `SELINUX_RESTORE rc=0 enforce=1` and the final
`✔ O1 影子模式成功…` line; evidence:
`evidence/o1-shadow-success-2026-11-15/`.
v3.3.7.4 introduced two reclaim-stage outcomes that v4.0.1/v4.1.0/v4.1.1/v4.1.2/v4.2.0 keep unchanged
and that are **not** failures:
`SAFE_ABORT reason=… zombie=1 reboot_required=1` (the payload refused to reap
a task whose timer tree references a page it does not own; it writes
`/data/local/tmp/o3p_safe_abort`, holds the zombie until reboot, and the app
blocks runs with `重启设备后重试` until `boot_id` changes — the reboot may show
one abnormal system reboot, expected) and `BAD_OFFSET_REPAIR … -> pipe
coverage` (the forged node was outside the skb window, so that attempt switched
to the pipe engine). `VERDICT NO_RECLAIM` remains a retryable probabilistic
failure.
Health: `getenforce` = `Enforcing` on yingtian/lhasa (v3; legacy
`O3P_SELDIRTY=1` ends Permissive); on O1 it is `Enforcing` in shadow mode and
`Permissive` in the rootd fallback; network works, `boot_id` unchanged. The
v4.1.1 companion additionally rewrites the `/sys/fs/selinux/access`
av_decision seqno back to the clean-boot value (1) for app uids (≥ 10000),
which is what removes the 春秋 check-Eros SELinux-policy item.
Dates/commits/credits: `docs/PRIOR-ART.md` §5–7; superseded reports:
`docs/history/README.md`.

## How it got here (compressed timeline)

1. **Shell-domain payload** (`payload/legacy/t32.c`, `t34.c`): CVE-2026-98260
   UAF → order-1 slab reclaim via kmalloc-8k spray → forged RB node → single
   8-byte write. Stage 0 wrote `selinux_state.enforcing=0`; stage 1 replaced
   `task_struct.cred` with a fake cred (uid 0, full caps) → `uid=0`, rootd.
2. **KernelSU**: official LKM for `android17-6.18`; the loader resolves all
   undefined symbols at runtime via `/proc/kallsyms` (no embedded table needed),
   falling back to the 248-symbol union + KASLR slide from `init_user_ns`, then
   `insmod` from a forked shell.
3. **APK**: Shizuku `newProcess` runs the payload in the shell domain; status
   probes (`/proc/modules`, `getenforce`, `pm path`); firmware gate; bundled
   KernelSU manager APK + `PackageInstaller` flow; themed UI; log export.
4. **v1.7 fix (network)**: KernelSU's init called `getenforce()==0 →
   setenforce(1)`; combined with the polluted `policycap[]` this froze Wi-Fi TX.
   The loader patches that immediate (`mov w0,#1`→`#0`) at the `setenforce`
   relocation in `.init.text` minus 4 (0x144 tiann/Next, 0x178 SukiSU), so KSU
   does not re-enable enforcing. Cold-boot verified: KSU Live, manager opens,
   network OK. (v3.0 no longer patches — see item 7.)
5. **v1.8 guard (historical; removed in v3.0)**: v1.8–v2.1 warned when KSU
   was loaded and SELinux had rebounded to Enforcing, offering one-click
   `su -c setenforce 0`. v3 removes it: stage 0 clears `enforcing` (and the
   adjacent `notif_lock` pending/tail bytes), so Enforcing is a safe end state
   (see §5 and the v3.0 notes).
6. **v1.9 runtime loader**: the payload resolves KernelSU symbols through
   `/proc/kallsyms` at load time (fallback: 248-symbol union relink + slide),
   locates the `setenforce` patch point from `.rela.init.text`, and works with
   tiann, KernelSU-Next and SukiSU LKMs; the v1.9 APK was cold-boot verified.

7. **v3.0 (shipped 2026-10-25; the app/LKM path was extended in v3.1)**: two reaps instead of one. Stage 0 is an
   unaligned 8-byte zero at `selinux_state-7` (clears `enforcing` and the
   adjacent `notif_lock` pending/tail bytes; keeps `initialized`/`policycap`),
   stage 1 is the `task_cred` swap; KernelSU loads
   through the runtime kallsyms loader with **no init patch**, so its own
   `setenforce(1)` leaves the network healthy and the device in Enforcing. The
   single-reap three-write variant (v3a–v3c) panicked three times and stays
   only behind `O3P_D3V3`. See `docs/V3-DESIGN.md` and the "v3.0" section below.

The full narrative with logs is in `docs/APP_O3_ROOT.md` (Chinese, original dev
log; directory names there are historical: `work/`→`payload/`, `app5/`→`app/`).

## Experiments already done — do not repeat

### 1. io_uring ring pages as an order-1 reclaim source — **negative**

Goal: replace the kmalloc-8k spray (which needs 8 KB of controlled content)
with `io_uring` mmap'able ring pages, which are unmovable `GFP_KERNEL` pages.

- `io_uring_setup` succeeds from the shell domain (no seccomp, `io_uring_disabled=0`).
- kprobes on `io_allocate_scq_urings`, `__alloc_pages_noprof`,
  `__alloc_frozen_pages_noprof`, `__vmalloc_node_range_noprof`,
  `vm_area_alloc_pages` saw **zero** calls during setup.
- buddy tracepoint `kmem:mm_page_alloc` with filter `order>=1`: **zero** events
  for 100 rings of 128 entries.
- Full reclaim test (4000 leaked timers + 1500 rings of nr=64, MAGIC fill):
  0/4000 hits; ring pages are order-0/vmalloc.
- Conclusion: io_uring ring pages cannot reclaim the freed `posix_timers`
  order-1 slab. The current spray path (`send(...,7872)` → kmalloc-8k) already
  has the right order.

### 2. `AF_PACKET` TX ring — **positive but unusable pre-root**

600 sockets × `tp_block_size=8192` mmap'ed and filled: reclaim hit **3738/4000
(93.5%)**, the strongest order-1 writable-page primitive found. But:

- shell domain `CapEff=0`; `socket(AF_PACKET)` → `EPERM`.
- So it is only available after root is already obtained — no help for the
  pre-root reclaim step; could still be useful for a second-stage write or as a
  faster post-root primitive.

### 3. Forged `cred_security_struct.sid=1` (kernel SID route) — **negative**

Goal: avoid writing `selinux_state` at all; make the payload process kernel
domain (sid=1) through a fake SELinux blob, then `setenforce 0` via sysfs.

- SID 1 maps to `u:object_r:unlabeled:s0` in this policy (not kernel).
- KernelSU's `hook_file_open` dereferenced the fake blob and oopsed:
  `pc : hook_file_open.cold+0x4`, `Comm: yt2-parent`, avc shows
  `scontext=u:object_r:unlabeled:s0`.
- With KSU loaded the route is unusable. Without KSU it might not crash, but it
  still grants at most `unlabeled`, not kernel.

### 4. Zero-write to `selinux_state` (avoid policycap pollution) — **negative**

Writing 8 zero bytes gives `enforcing=0, initialized=0, policycap=0`. Network
stays fine and KernelSU loads, but `initialized=0` breaks `zygote`'s
`selinux_android_setcontext` for new apps (`com.xiaomi.bluetooth` fatal), so the
KSU manager cannot start and the device is unusable until reboot.

Why not write `0x0100` (initialized=1, policycap=0)? The primitive writes
`[node]` and dereferences `parent = value & ~3`; only `0` keeps parent 0. A
pointer value is the only other safe option, and its high bytes land in
`policycap` anyway.

### 5. Legacy `policycap` side effect (pre-v3 paths) — **historical**

The old stage 0 wrote 8 bytes at `selinux_state`, so `policycap[]` received
address garbage; any later `setenforce 1` froze `wlan0` TX (RX kept working) and
the shell domain could not `setenforce 0` (no `mac_admin`) — recovery was
KernelSU `su -c setenforce 0`, or reboot. **v3 default avoids all of this** by
zeroing a single byte at `selinux_state-7` (see the v3.0 notes); the old
behaviour survives only behind `O3P_SELDIRTY=1`.

### 6. Label repair — **positive, operational note**

`/data/local/tmp` files created during the abandoned zero-write boot were
`u:object_r:unlabeled:s0` and blocked shell access. With root + non-enforcing:
`chcon -R u:object_r:shell_data_file:s0 /data/local/tmp` works (labels are
persistent xattrs); `restorecon -R` skips the directory itself. Normal v1.7+ (including v3.0)
runs create correctly labeled `shell_data_file` files.

## Environment notes (device work)

- adb: `adb -s <serial> ...`; on Windows-bash `export MSYS2_ARG_CONV_EXCL='*'`
  before remote paths.
- Shizuku must be **shell mode**; with `su` present ShizukuX restarts in root
  mode (`uid=0`, `u:r:ksu:s0`) and the chain cannot exec the payload from that
  bounded domain. Test cold boots that way.
- Shizuku **13.5.4** crashes on Android 17 with
  `java.lang.AbstractMethodError: IProcessObserver.onProcessStarted(int,int,int,String,String)`;
  O1 testers need a patched Shizuku server. This project ships no Shizuku
  fix and does not control that release.
- `/system/bin/su` appears only after KernelSU's first root request (manager
  "superuser" grant); absence before that is expected.
- MIUI: `adb install` may return `INSTALL_FAILED_USER_RESTRICTED`; allow
  install-via-USB or use root `pm install -r -d`.
- tracefs: `kprobe_events` is 0777 but `events/*/enable` is root-only; probes
  must be enabled by a root process.
- memlock default 64 KB limits `io_uring` contexts (`ulimit -l` needed);
  irrelevant for the shipped payload.
- seccomp (clean cold boot): init/adbd/zygote/shizuku/rootd 0/0; system_server,
  systemui, apps 2/1. The app's own seccomp is not changed by the exploit.
- kernel flags relevant here: `CONFIG_MODULES=y`, `MODULE_SIG_FORCE` unset,
  `MODVERSIONS`, `CFI`, `TRIM_UNUSED_KSYMS`, `KALLSYMS_ALL`, `DEBUG_INFO_BTF`,
  `kptr_restrict=2`, `panic_on_warn=0`, `panic_on_oops=0`.

## Open work / candidates

Ordered by value per effort. None are required for v3.0 to work; all are
research-grade improvements.

1. **Eliminate the second `timerqueue_del`** (easy → medium). Currently the
   fake tree causes a second deletion that runs as a `WARN` (oops with
   `panic_on_warn=0` tolerated). Design a tree shape where the first erase is
   terminal (e.g. write 0 with `[N]=0`, `[V]=0` invariants) so the reap never
   touches the corrupted queue again. This reduces crash surface and may allow
   `panic_on_warn=1` scenarios.
2. **rootd hardening** (easy): random socket suffix + a token in the first
   message in addition to `SO_PEERCRED`; restrict to the calling app's uid
   instead of all of 0/2000; keep logs 0600.
3. **Validate original Shizuku** (easy-medium): the code uses the official
   `dev.rikka.shizuku` 13.1.5 API (api/provider/aidl/shared + `newProcess`);
   only ShizukuX 13.7 was exercised. Test on a device with stock Shizuku in
   shell mode, both as provider and permission flows.
4. **Cold-boot success-rate harness** (medium): script N reboots + taps; record
   attempts-to-success, `VERDICT` failure distribution, time-to-root, network
   health. Useful to tune `g_att`, spray sizing and `g_mode`. *Status
   2026-11-16*: executed with the reclaim-v2 payload (10 cold boots, 8/10
   success, 2 `SAFE_ABORT` — both `NO_RECLAIM`, 0 panic; 1.9 attempts on
   average, 2.12 on success; slowest whole cycle 81 s; app E2E success on the
   second boot after a first-boot `SAFE_ABORT`). Details in
   `docs/research/SUCCESS-RATE.md` 'Measured results'. The v4.0.1
   companion-staging payload repeated the same **8/10** on 2026-11-17
   (maintainer-measured), and v4.1.0/v4.1.1 keep that configuration frozen. Remaining: the 80 % vs
   ≥ 90 % target gap (page retention, not spray capacity) and the running
   variant comparison; the two-cold-boot ≥ 90 % target is still unproven.
5. **Kernel profile JSON** (medium): move constants/offsets out of `o3p.c` into
   a generated header keyed by `(kernel release, fingerprint)`, and generate
   `ksu_symtab.h` per profile. This is the main prerequisite for supporting
   more devices (e.g. other XRING O3 products) instead of a rebuild per kernel.
6. **KSU userspace reliability** (medium): manager auto-open and `su` work in
   the normal flow, but with `initialized=0` (not shipped) they break; also the
   first `su` installation is lazy. Consider making the app explicitly run
   `ksud install` (or trigger a root request) as part of setup.
7. **App features** (easy): in-app root shell (the rootd socket already
   supports `--shell`), KSU allow-list shortcut, copy/share exported log,
   i18n, tablet two-pane layout, "restart required" guidance after failures.
8. **Crash forensics** (blocked): pstore/ramoops is empty and only readable
   from a kernel-domain context; our kernel-SID route is blocked (see above).
   Without a new way to read `/sys/fs/pstore`, panics cannot be captured.
9. **LKM ABI risk** (hard): the upstream LKMs were built for `6.18.32-4k`; they
   are relinked and loaded on `6.18.21`. Building modules from KernelSU source
   against this kernel's config (or a matching GKI) would remove the ABI
   mismatch and the "modified module" concern; needs kernel sources/config. The
   SukiSU-Nova LKM added in v3.3.7.3 is additionally a **static-check only**
   candidate: 259 undefined symbols all resolve in the three `6.18.21` kernel
   symbol tables (`missing=0` columns) and its vermagic flags match `6.18.32`,
   but it has not been loaded on a device yet.
10. **O1 hardware verification** (needs owned hardware, medium). First shadow
    success is in: 2026-11-15, `jinghu` / OS4.0.5.0 (`g284297031c53`), v3.3.7.2
    — SELinux Enforcing, KernelSU manager shows the LKM working, one community
    run (`evidence/o1-shadow-success-2026-11-15/`); the maintainer has not
    repeated it. Still open: T2 shadow load on the legacy OS4.0.0.x generation,
    T3 forced shim failure (`O3SHADOW_ROLLBACK`, then rootd fallback, no
    `-ENOSYS`), T4 reboot/recovery, a second cold boot on the current
    generation, `dijun`/`violin`, the relaxed gate, the rootd-only path on the
    current generation, and manager `su`, KSU authorization and module install.
    The v3.3.6 dual-constant fix has not been run as its own build (v3.3.7.2
    carries it; v3.3.7.3 keeps O1 behaviour unchanged). v4.1.0 added the
    Traditional/Adaptive module-mode choice, the `O1LkmValidator` custom-`.ko`
    path and companion v4, v4.1.1 changes only the companion (access-seqno
    rewrite) and v4.1.2 fixes the stale custom-`.ko` picker guard — **none**
    of the new options has an O1 hardware run; v4.2.0 adds the optional
    wacom chain but hides it on O1 (not adapted, per-kernel
    constants/symbols needed), so that limitation is unchanged,
    and the companion check-Eros results (8 → 6 in v4.1.0; 6 vs the 6-item
    clean-boot baseline in v4.1.1) are single `yingtian` measurements. Record
    the raw log and
    the kernel build string; the tester is
    non-technical, so a maintainer run with full logs is the main remaining gap.

11. **Success-rate root cause and reclaim research**: see
    `docs/research/SUCCESS-RATE.md`. Attempt-level statistics from an exported
    log (UAF race ~94 %, reclaim hit ~24 %), the failure taxonomy that turns an
    unverified reap into a kernel panic, and the ranked plan (skip-stage-0,
    SAFE_ABORT, shorter pre-spray window, pipe-buffer cross-cache reclaim,
    multi-round reclaim, cold-boot harness, tree-shape hardening).
    **v3.3.7.4 shipped the first batch**: multi-round reclaim
    (`O3P_ROUNDS`/`O3P_ROUNDMS`/`O3P_CHURN_ROUND`), the whole-8-KiB pipe
    engine (`O3P_RECLAIM`/`O3P_PIPES`) behind `BAD_OFFSET_REPAIR`, the
    SAFE_ABORT zombie hold, the trace-probe lifecycle fix, and the cold-boot
    harness result (8/10, 0 panic, 80 % per cold boot). **v4.0.0.0 shipped that
    same validated configuration and froze the optimisation** (v4.0.1,
    v4.1.0 and v4.1.1 keep it frozen): SLUB analysis
    showed the remaining `NO_RECLAIM` aborts come from the allocator retaining
    ~20 % of the victim slab pages (`cpu_partial`/`min_partial` defaults);
    longer waits, more rounds, multi-CPU churn and a churn refactor were all
    within noise or worse, so no code change was adopted and the churn
    refactor is research-note-only. Still open: skip-stage-0 and tree-shape
    hardening. If a future variant changes defaults, only the numbers/default
    table (here and in `SUCCESS-RATE.md`) needs a follow-up sweep.

12. **Wacom chain porting** (medium/hard, device work): v4.2.0's optional
    wacom chain is integrated and hardware-verified on `yingtian` only. It
    needs a per-kernel profile (KASLR leak source, `input_dev` /
    `input_handle` / `input_handler` offsets, `file_systems`,
    `init_task`/`task_struct` offsets, `init_cred`, `ksu_relink` symbol
    resolution) before it can be offered on `lhasa` or the O1 family; until
    then the app hides the toggle on O1 and `lhasa` has no hardware run.
    Remaining work: build the lhasa profile and test the O1 kernels' `.data`
    write paths (their `selinux_state`/`init_cred` addresses are already
    known), then validate a clean-boot App E2E per device.

## Reproduction workflow (dev loop)

```bash
# payload
NDK_CC=... bash payload/build-payload.sh          # -> libo3p.so (sha must match)
# app
ANDROID_JAR=... BUILD_TOOLS=... SHIZUKU_JARS=... \
KEYSTORE=... KS_PASS=... KEY_ALIAS=... KEY_PASS=... bash app/build.sh
# device
adb install -r app/o3root2.apk
adb shell 'am start -n o3.st.root1/.Main'
# (UI tap) then watch log:
adb shell 'tail -f /data/data/o3.st.root1/files/run.log'   # only with debuggable builds
# or use the in-app "Export log" -> /sdcard/Android/data/o3.st.root1/files/
```

The payload can be tested standalone (root or shell): push `libo3p.so` as
`o3p.bin`, `chmod 755`, run with `10000 14000 300 1 6 1 8000 800`.

## Do not

- Do not commit `tools/` toolchain, `app/build`, `payload/build`, keystores,
  `env.sh`, OTA zips, `.img` files, or device identifiers.
- Do not patch the KernelSU `bl setenforce` call site (CALL26 relocation).
- Do not "fix" the write value to `0x100` (dereference crash).
- Do not use the legacy `O3P_SELDIRTY=1` path on a device you cannot reboot or
  `su`-recover; the v3 default ends Enforcing and is safe.
- Do not run this on devices you don't own; see `docs/SECURITY.md`.

## v2.0 — adaptive LKM (2026-10-25)

- The blob now carries three LKMs (KernelSU v3.3.1 375,328 B, KernelSU-Next
  v3.4.2 473,552 B, SukiSU v4.2.1-r2 569,752 B) in a v2 container (per-entry
  tag table + `O3KSKM02`/count trailer; legacy `O3KSKO01` still readable).
- The payload detects the installed manager (`me.weishu.kernelsu` → tag 1,
  `com.rifsxd.ksunext` → 2, `com.sukisu.ultra` → 3; `O3P_KSU_FORK`
  overrides), slices out that LKM and loads it; the app probes the same manager,
  passes the fork to the payload and opens the matching manager through a
  resolved activity.
- Cold-boot verified on three images (only KernelSU / only KernelSU-Next / only
  SukiSU installed); `/data/local/tmp/o3p_ksu.ko` sizes and manager foregrounds
  matched the selection every time; SELinux Permissive (v2.x era) and Wi-Fi
  working.

## v2.1 — permission-aware probe (2026-10-25)

- The probe runs only after Shizuku is authorized (`checkSelfPermission`),
  detects the manager through a Shizuku `pm path` probe for the three packages, and
  re-probes after a successful `PackageInstaller` install; payload files get a
  unique `o3p_<millis>.bin` name to avoid `ETXTBSY`.
- Fixes the 18 Fold deadlock (`ERR java.lang.reflect.InvocationTargetException`
  was parsed as a normal probe result, so "install manager" looped).

## v3.0 — two-reap, no KernelSU init patch (2026-10-25)

- Stage 0 now zeroes a single byte: 8-byte unaligned write at
  `selinux_state-7` (clears `enforcing`, keeps `initialized`/`policycap`); the
  old dirty write remains behind `O3P_SELDIRTY=1`.
- Stage 1 is still the `task_cred` swap; the two stages use two independent
  reaps (single-reap three-write panicked three times — kept only behind
  `O3P_D3V3`).
- KernelSU loads through the runtime kallsyms loader with **no init patch**
  (`KSU_CODEPATCH skip`); its `setenforce(1)` leaves Wi-Fi healthy because
  `policycap` stayed clean. The app therefore drops the v1.8 guard/recovery UI.
- Cold-boot verified (yingtian): `KALLSYMS_PATCH found=225 missing=0`,
  `KSU_INSMOD_OUT:[rc=0]`, `KSU_MODULE LIVE`, Enforcing, `ping` 22 ms,
  `nc 443` rc=0, manager auto-opened, `boot_id` unchanged.

## v3.1 — user-supplied LKM + built-in LKM check (2026-11-01)

- App: a "选择 .ko" row under the main button. The picker feeds
  `CustomKo.validate()` (64-bit AArch64 `ET_REL`, `.modinfo` with
  `name=kernelsu`, kernel series vs `os.version`); on failure an AlertDialog
  offers 退回自适应 (recommended) / 仍然尝试 / 取消, and warnings are accepted
  with a log line. The chosen module is copied to the app's external files dir,
  staged to `/data/local/tmp/o3p_custom_<millis>.ko` by the Shizuku shell
  (stdin-pipe fallback) and exported as `O3P_CUSTOM_KO`.
- Payload: `ko_validate()` repeats the check; `ksu_load()` tries the custom
  module first and falls back to the embedded adaptive blob when the file is
  unreadable, rejected or fails to load (`CUSTOM_KO fallback`). The relink /
  `insmod` path is shared, so a custom module still gets runtime kallsyms
  resolution.
- Built-in LKM check (`python3 tools/check_lkm_updates.py`, 2026-10-29): tiann
  v3.3.1 and KernelSU-Next v3.4.2 have no newer release; SukiSU-Ultra v4.3.0 is
  newer than the bundled v4.2.1-r2. The bundled files were **not** swapped:
  without a device run the SukiSU path would lose its verified status. To try
  v4.3.0, use the new custom-.ko path (same `android17-6.18` build/vermagic as
  the bundled module).
- Release: `release/o3root2-v3.1.apk` (14,235,152 B, sha256 `6d9041a9…`;
  superseded the same day by v3.1.1); payload `libo3p.so` 1,496,044 B sha256
  `e479e539…`; versionCode 14 / versionName 3.1.
- Verified on hardware (2026-11-01, yingtian): adaptive cold boot loads the
  embedded SukiSU blob (`KSU_BLOB v2 tag=3 matched=1`, `KSU_MODULE LIVE`) and
  opens the manager; picking a tiann v3.3.1 `.ko` (same 6.18 series, different
  build) warns, persists and survives force-stop/restart; a patched
  6.6.000-vermagic copy triggers the validation dialog and, after the force
  button, logs `CUSTOM_KO force reason=kernel_series_mismatch`, relinks the
  module and reaches `KSU_MODULE LIVE`. The automatic fallback branch was not
  exercised on hardware because the forced module still loaded; it remains
  desktop-tested (`CustomKo` against the three bundled LKMs, a 6.18.21
  vermagic copy, wrong-arch / wrong-type / truncated / non-ELF files).

## v3.1.1 — persist the custom .ko choice (2026-11-01)

- `Main` saves the selected module as `<files>/custom-ko.ko` plus
  `<files>/custom-ko.meta` (`forced` flag + display name) and restores it in
  `onCreate`; a file that no longer validates (and was not forced) is deleted
  with a log line, and a forced selection is restored as such.
- Long-pressing the module row (`LongClearKo`, a top-level class because `d8`
  rejects anonymous/inner classes) clears the choice and deletes both files.
- versionCode 15 / versionName 3.1.1; payload unchanged (`libo3p.so` sha256
  `e479e539…`). APK `release/o3root2-v3.1.1.apk`, 14,239,248 B, sha256
  `a013cbff…`. Built-in LKM decision unchanged (SukiSU v4.3.0 not swapped).
- Hardware-verified: stale-file cleanup on first launch, warning accepted and
  restored after force-stop, long-press clear, forced selection surviving a
  reboot, and a clean-boot adaptive run (`KSU_BLOB v2 tag=3 matched=1`,
  `KSU_MODULE LIVE`, manager opened, Enforcing).
- Device-side note: after that reboot the Shizuku server had to be started by
  hand (the bundled starter fails with `librish.so` not found from
  `base.apk!/lib/arm64-v8a`); the working command sets
  `CLASSPATH=<apk>/lib/arm64:<apk>` and `LD_LIBRARY_PATH=<apk>/lib/arm64`
  before `app_process ... rikka.shizuku.server.ShizukuService`. This is a
  device workaround, not an app change.


## v3.2 — selectable/copyable log box + beta root console (2026-11-01)

- Stable (versionCode 17 / versionName 3.2): `Main` calls
  `logView.setTextIsSelectable(true)` and the log header gets a 复制 link
  (`ClickCopyLog`) that copies the whole log (when the clipboard is
  unavailable it says so and the user can select and copy by hand);
  `scrollBottomNow()` only auto-scrolls while the view is near the bottom.
- Test build `BETA=1` (versionCode 18 / versionName 3.2.1-console,
  `release/beta/o3root2-v3.2.1-console.apk`): a root console hidden behind a long
  press of the version row (`ConsoleEntry` -> `ConsoleGate.start` via
  reflection; the stable build excludes `ConsoleGate`/`ConsoleActivity` and
  links only `ConsoleEntry`). Three non-skippable confirmations (non-cancelable
  risk dialog; checkbox dialog; exact text `I ACCEPT ROOT RISK`) then a
  one-shot token; `ConsoleActivity` exits without it. `ConsoleTask` runs
  `o3p --shell <cmd>` through `PayloadRunner.newProcess` (uid 2000) and
  `@o3p_rootd` returns the output plus `__EXIT=n`, shown as `[exit n]`. It
  needs a payload run in the same boot and opens no new privilege path.
- Hardware-verified (yingtian, 2026-11-01): stable long-press shows no console;
  the beta passes all three dialogs and runs `id` as uid 0 through rootd
  (`[exit 0]`); console output copy/paste verified; stable LogBox selection,
  copy and conditional auto-scroll checked.
- Build: `build.sh` gained the `BETA` switch (see `docs/BUILD.md`);
  `scripts/verify.sh` gained `VERIFY_BETA=1`. Artifacts: stable 14,239,248 B
  sha256 `64bbc654…`; beta 14,243,344 B sha256 `9cba365a…`. APK rebuilds are
  not bit-reproducible (fresh zip timestamps + re-sign); compare
  dex/resources/`libo3p.so` instead.
- Test-harness note: the default iFlytek IME swallows `adb shell input text`
  letters; switch with `ime set com.dsharnessmobile.shell/.AdbKeyboardService`
  and restore `com.iflytek.inputmethod.miui/.FlyIME` afterwards. Dialogs shift
  up when the keyboard opens, so re-dump coordinates.

## v3.3 — experimental O1 (XRING) profile + test build (2026-11-03)

- Research: the `dijun`, `jinghu` and `violin` OTAs analysed at the time
  (OS4.0.0.x) all ship one kernel
  (42,936,832 B, `sha256 0d9917ca…`, built 2026-07-28,
  `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`). Compared with
  yingtian (`cde87cd7…`): BTF layouts identical, config differs only in
  `CONFIG_DPM_WATCHDOG`, `begin_new_exec` has the same 128-call order (the
  `acb03d388181` POSIX-timer cleanup fix from 6.18.54+ is absent in both, so the
  vulnerability path exists), `selinux_state - 7` still lands on
  `avc_latest_notif_update.notif_lock`, `do_timer_create+0x68` lands on the same
  `cbz`, and every KernelSU UNDEF symbol needed by the three LKMs exists in the
  O1 image (`__versions` empty, `MODULE_SIG_FORCE` unset). Only `selinux_state`
  differs (`0xffffffc082958630` vs `…959630`); `init_user_ns` is identical.
- Payload: `SELINUX_STATE_O1_STATIC` + `selinux_state_static()`; the base is
  chosen at runtime from `O3P_SELINUX_PROFILE` (app hint) or `uname().release`
  and logged as `SELINUX_PROFILE kernel=… base=0x… src=env|uname`. Payload
  77,952 B; `libo3p.so` 1,496,668 B sha256 `fef5e065…`. (v3.3.6 later split
  this single constant into two and made the release string authoritative —
  see the v3.3.6 section.)
- App: `Main.checkFirmware()` accepts the three codenames with the analysed O1
  kernel (`固件门禁通过（O1 实验性：…）`) or with any OS4.0.0.x
  `6.18.21-android17…-4k` kernel (`固件门禁通过（O1 宽松模式：…）`); both show
  a warning, and kernels outside the series fail closed. Stable 3.3: 14,243,344 B
  sha256 `0153846d…` (not published).
- Test build: `BETA=1 BETA_VERSION=3.3.4-o1-test BETA_CODE=24` →
  `release/test/o3root2-v3.3.4-o1-test.apk`, 14,247,440 B, sha256 `1a298929…`,
  versionCode 24, includes the hidden console (previous O1 test build;
  superseded by `v3.3.5-o1-test`).
- App (v3.3.3): before any payload run on a recognised O1 device, a two-step
  confirmation appears (risk dialog, then a checkbox that enables 开始提权);
  cancelling leaves the device untouched. Implemented in `Main` +
  `O1Warning.java` (top-level listeners).
- v3.3.3 fixes a gate regression introduced by the relaxed series match: the
  verified yingtian/lhasa kernel is itself `6.18.21-android17…-4k`, so the O1
  branch was entered without an O1 codename and reported
  `固件门禁未通过：O1 内核但设备代号未知` on a verified O3 device. The branch is
  now gated by `o1Gate = o1Dev != null && (o1Kernel || o1Series)`, so the
  yingtian/lhasa paths are reached first; a known O1 kernel on an unknown
  codename still fails (with an explicit hint line). Reported from a device
  screenshot (v3.3.2); no O3 device was attached here to re-run it.
- Supersedes v3.3.1 (same relaxed gate, plus the two-step O1 confirmation) and
  v3.3-o1-test (which accepted only the exact O1 kernel). The older tags and
  GitHub releases were removed.
- **Not hardware-validated at the time**: the profile was built before any O1
  run; the main risk is the older O1 `posix_cpu_timer_del` (`__rcu_read_lock` +
  `pid_task` + `__lock_task_sighand` instead of `timer_lock_sighand`), which can
  change UAF timing. Tester guide: `docs/TESTING_O1.md`. (Later superseded —
  see the v3.3.4 and v3.3.5 sections.)

## v3.3.4 — LogBox scroll direction + modern custom LKMs (2026-11-05)

- LogBox: `appendNow()` used `fullScroll(FOCUS_DOWN)` after every line. With a
  selectable `TextView` some builds move that call to the focused view's *top*,
  so the box appeared to jump upwards. The view now records `nearBottom()`
  before the text change and scrolls explicitly with
  `scrollTo(0, logView.getBottom() - logScroll.getHeight())` (posted twice so
  the first layout pass counts); no `fullScroll` remains.
- Custom-LKM loader, two independent defects fixed:
  1. `kallsyms_patch()` and `ksu_patch()` rejected section counts above 64, so
     SukiSU 4.3.0's LKM (65 sections) fell through to the relink path
     (`KSU_LOADER relink (kallsyms r=-2 …)`). Both limits are now 512.
  2. The relink path was a silent no-op whenever `O3P_CODEPATCH` was unset:
     `ksu_patch()` returned at the `KSU_CODEPATCH skip` guard before rewriting
     any UNDEF symbol, so the module was written with unresolved symbols and
     `insmod` failed with `No such file or directory` (kernel `-ENOENT`).
     `ksu_patch()` now takes an explicit `relink` flag: the guard only applies
     to the codepatch-only call, symbol rewriting happens only in relink mode,
     and the return value is `relink ? (found>0?0:-6) : 0`. The kallsyms-success
     call passes 0; the fallback passes 1. `KSU_PATCH … relink=%d` is logged.
- Payload 77,952 B; `libo3p.so` 1,496,668 B sha256 `fef5e065…`. Stable 3.3 APK
  14,243,344 B sha256 `0153846d…` (not published). Test build
  `BETA=1 BETA_VERSION=3.3.4-o1-test BETA_CODE=24` →
  `release/test/o3root2-v3.3.4-o1-test.apk`, 14,247,440 B, sha256 `1a298929…`
  (previous O1 test build; superseded by `v3.3.5-o1-test`).
- Reported by the device owner: (a) auto-scroll jumped to the top; (b) a
  user-selected SukiSU 4.3.0 LKM logged `CUSTOM_KO fallback reason=load_failed`
  after `insmod … No such file or directory`.
- Hardware re-check on yingtian (2026-11-05, cold boot, payload run directly
  from adb shell with `O3P_CUSTOM_KO=/data/local/tmp/ksu430.ko`):
  `KSU_LOADER kallsyms found=251 missing=0`, `KSU_CODEPATCH skip`,
  `KSU_WROTE /data/local/tmp/o3p_ksu.ko 614424`, `KSU_INSMOD_OUT:[rc=0`,
  `KSU_MODULE LIVE`, `/proc/modules` shows `kernelsu 503808 … Live`, Enforcing.
  The same run needed 9 attempts (`VERDICT NO_RECLAIM` is normal/retryable).
  LogBox: 50 appends kept the newest line pinned to the bottom; after
  scrolling up, a further append did not jump the view.

## v3.3.5 — O1 skips the KernelSU LKM + O1 community test (2026-11-08)

- Why: the first O1 run (v3.3.4-o1-test, `jinghu`) hit `-ENOSYS` on
  `execve`/`newfstatat` for pid 1, zygote and uid 2000 after the second run.
  The O1 `sys_call_table` VA → PA (e.g. `…ffee40d60d60` → `0x01560d60`) sits
  in the `Kernel code` physical range `00200000-023bffff`, which the EL2 XHEE
  hypervisor (`kmod_protect`) keeps read-only, so the LKM's `stop_machine`
  text patch cannot land. The `sys_enter` tracepoint hook then still rewrites
  `pt_regs->syscallno` to the dispatcher slot, which remains
  `__arm64_sys_ni_syscall`, hence `-ENOSYS` until reboot.
- App (`PayloadRunner`): when the SELinux profile is `o1`, export
  `O3P_NOKSU=1`; skip the manager-install prompt and judge success by
  `uid=0` + rootd. UI on O1: custom `.ko` rejected
  (`O1 模式不支持自定义内核模块`), module row
  `内核模块: O1 模式不加载 LKM（@o3p_rootd 提供 root）`, KSU state
  `O1 不加载` / `O1 模式`, button `再次运行`.
- Log lines: start
  `O1 模式：跳过内置 KernelSU LKM（sys_call_table 受 EL2 保护），root 由 @o3p_rootd 提供`;
  success `✔ 已获得 UID 0（O1 模式：@o3p_rootd 常驻；KernelSU 未加载）`;
  warning `⚠ O1 支持为社区实测（jinghu / OS4.0.0.16）反馈可用，维护者未独立复验；…`.
- Payload binary unchanged **for v3.3.5** (`libo3p.so` 1,496,668 B sha256
  `fef5e065…`; `o3p.bin` 77,952 B; only app-side Java changed). v3.3.6 changes
  the payload again — see below.
- Releases: stable v3.3.5 `release/o3root2-v3.3.5.apk` 14,243,344 B
  sha256 `28dd6652…`, versionCode 25, tag `v3.3.5`, Latest at the time (the
  GitHub host is since suspended); O1 test
  `release/test/o3root2-v3.3.5-o1-test.apk` 14,247,440 B sha256 `405158cc…`,
  versionCode 26, tag `v3.3.5-o1-test`, pre-release.
- Community report: GitHub issue #2 (2026-11-07), Xiaomi Pad 7
  Ultra `jinghu`, HyperOS `OS4.0.0.16.XOXCNXM`, Android 17 / API 37, kernel
  `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`, locked bootloader /
  vbmeta green: two clean boots reached `uid=0` + `@o3p_rootd` in under 10 s
  (attempts 1–2). The maintainer has **not** independently reproduced it;
  `dijun`/`violin` and the relaxed OS4.0.0.x gate are untested.
- O1 end state: no KernelSU manager or `/system/bin/su`, custom `.ko`
  rejected, SELinux Permissive (stage 0 clears `enforcing`; `policycap`
  untouched), root only through `@o3p_rootd`. Expected markers are listed in
  `docs/TESTING_O1.md`.
- Upstream note: Shizuku 13.5.4 crashes on Android 17
  (`AbstractMethodError: IProcessObserver.onProcessStarted`); O1 testers need
  a patched Shizuku server. We do not ship or fix Shizuku.
- Open: maintainer independent O1 verification; `dijun`/`violin`; the relaxed
  gate; second-run behaviour and long-session stability on O1.

## v3.3.6 — O1 dual-generation `selinux_state` (2026-11-14)

- Why: XRING O1 devices moved from OS4.0.0.x to OS4.0.5.0 / OS4.0.6.0, whose
  images ship a different kernel build,
  `6.18.21-android17-5-g284297031c53-abogki553682993-4k` (42,940,928 B,
  `sha256 1a971c83…`), versus the legacy
  `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` (42,936,832 B,
  `sha256 0d9917ca…`). Static comparison on 2026-11-14 found the same object
  layout with one moved symbol: `selinux_state` is `0xffffffc082959630` on the
  current build and `0xffffffc082958630` on the legacy one (`init_user_ns`
  unchanged; `selinux_state - 7` still lands on
  `avc_latest_notif_update.notif_lock`). Testers reported that v3.3.5 and
  `v3.3.5-o1-test` failed on the new OTAs: they embed only the legacy constant,
  so the `selinux_state-7` write lands inside `selinux_avc` instead of
  clearing `enforcing`.
- Payload: both constants are compiled in —
  `SELINUX_STATE_O1_LEGACY_STATIC` (`0xffffffc082958630`) and
  `SELINUX_STATE_O1_CURRENT_STATIC` (`0xffffffc082959630`) — and
  `selinux_state_static()` selects one from `uname().release`
  (`g284297031c53` / `abogki553682993` → current; `g1d099fcb35e0` /
  `abogki538445360` → legacy). `O3P_SELINUX_PROFILE=o1` still requests the O1
  profile but no longer forces the legacy constant: with the hint and no
  recognised release it defaults to the current address
  (`src=env-default-current`), and a failed `uname()` with the hint does the
  same (`src=uname-fail-current`). Log line:
  `SELINUX_PROFILE kernel=… base=0x… src=env|default|env-default-current|uname-fail-current`.
  Payload binary changed: `o3p.bin` 78,144 B; `libo3p.so` 1,496,860 B sha256
  `36a56153a9e201e2a5d9a40856d705497e1d2ef86c8e47235ff19b3fa03b5e3f`.
- App: `Main.checkFirmware()` keeps a two-entry analysed list (`O1_KERNELS`:
  `g1d099fcb35e0` + `g284297031c53`); both log
  `固件门禁通过（O1 实验性：…）`, and any other `6.18.21-android17…-4k` build on
  an O1 codename still goes through the relaxed
  `固件门禁通过（O1 宽松模式：…）` path. The O1 risk dialog now states that the
  OS4.0.5.0 / 4.0.6.0 kernels were statically compared and only
  `selinux_state` moved; the warning still records the single legacy community
  report and the maintainer's non-verification. Skip-KSU is unchanged:
  `PayloadRunner` exports `O3P_NOKSU=1` on O1, root comes only from
  `@o3p_rootd`, and there is no manager or custom `.ko`.
- Unchanged: the exploit logic, the yingtian/lhasa profile, the KernelSU LKM
  loader and the O1 skip-KSU policy. Only the O1 address table, the O1 gate
  strings, and the versions changed.
- Releases: stable v3.3.6 `release/o3root2-v3.3.6.apk` 14,243,344 B sha256
  `c53bc16b…`, versionCode 28, tag `v3.3.6` (Latest at the time; the GitHub
  host is since suspended); v3.3.5
  (`release/o3root2-v3.3.5.apk`, 14,243,344 B, sha256 `28dd6652…`, versionCode
  25) remains available as the previous stable. No new O1 test APK was
  published: `VERIFY_BETA=1` builds `3.3.6-o1-test` (versionCode 29) locally
  only, and the O1 shadow staging build `3.3.6-o1-shadow-test` (versionCode 27)
  lives on the `o1-ksu-shadow` branch — neither is a release.
- Expected markers on O1 after the fix: current build
  `SELWRITE target=0x…959629` (`0x…958629` on legacy) → `ENFORCE:[0]` →
  `★ UIDNOW uid=0 euid=0 gid=0` → `ROOTD` socket ready → `FULLROOT armed=1`;
  the legacy community report saw two clean boots in under 10 s; the current
  generation's shadow path has one community run on 2026-11-15 (see below), its
  rootd path has no hardware data.
- Verification status: the current generation's v3.3.6 constants fix has **not**
  been run as its own build (v3.3.7.2 carries it, and its 2026-11-15 shadow run
  exercised the current-generation constants). The legacy
  generation still has the single community report (`jinghu`, issue #2); the
  maintainer has not independently verified either generation. Tester guide:
  `docs/TESTING_O1.md`.

## v3.3.7.2 — O1 KernelSU shadow syscall table (2026-11-14; first hardware run 2026-11-15)

- Why: on O1 the KernelSU LKM's `sys_call_table` page patch cannot land under
  the EL2 hypervisor (the page is read-only; the dispatcher slot stays
  `__arm64_sys_ni_syscall`, so KSU-registered syscalls return `-ENOSYS` until
  reboot). v3.3.5 worked around it by skipping the LKM on O1 (`O3P_NOKSU=1`,
  root via `@o3p_rootd`, no manager, Permissive). v3.3.7.2 makes the LKM work
  without writing the real table.
- Mechanism (no-window sequence):
  1. `o3_shadow_prepare()` runs **before** the LKM load: resolves
     `sys_call_table`, `invoke_syscall`, `__arm64_sys_setresuid`,
     `__tracepoint_sys_enter`, `tracepoint_probe_register_prio` and
     `tracepoint_probe_unregister`; fills the shim cfg and stages the shim from
     `O3P_SHADOW_KO` (default `/data/local/tmp/o3ksu_shadow.ko`; marker
     `O3SHADOW_PREP got=6`).
  2. `ksu_try_load()` neutralises two `CALL26` sites in the stock tiann v3.3.1
     LKM's `.init.text` **in-memory copy**: its deferred registration call at
     `.init.text+0x420` (so the shim can register KSU's `sys_enter` handler last)
     and its own late-load `setenforce(true)` at `.init.text+0x148` (so the
     payload can still resolve module symbols through `/proc/kallsyms`). Both are
     rewritten to `mov w0, #0` (`0x52800000`) with the relocation cleared to
     `R_AARCH64_NONE`; the committed LKM file is unchanged; markers
     `KSU_TP_NOP n=1 off=0x…` and `KSU_SE_NOP n=1 off=0x…`, then `KSU_MODULE
     LIVE`.
  3. `o3_shadow_install()` resolves `ksu_syscall_dispatcher`,
     `ksu_dispatcher_nr`, `ksu_install_fd`, `ksu_patch_text` and
     `ksu_sys_enter_handler` (`O3SHADOW_SYM got=5`), then `finit_module`s the
     shim (`O3SHADOW_LOAD rc=0`). The shim validates cfg (magic `0x4f335348`,
     version 3) and the required pointers; reads the dispatcher slot from
     `*ksu_dispatcher_nr`; copies all 469 `sys_call_table` entries into its
     `.bss` shadow table; writes KSU's dispatcher into that slot; installs a
     kprobe on `invoke_syscall` that redirects syscall-number lookups to the
     shadow table; mirrors KSU's `ksu_patch_text` 8-byte table writes into the
     shadow copy (the real page is never touched); optionally delivers the
     manager fd through a `__arm64_sys_setresuid` kprobe (`O3_FLAG_INSTALL_FD`,
     magic `0x6fbb3035`); and only then registers KSU's static `sys_enter`
     handler with `tracepoint_probe_register_prio(…, INT_MIN)`.
  4. Any failure → the payload calls `delete_module("kernelsu")`
     (`O3SHADOW_ROLLBACK delete_module rc=… errno=…`) and continues on the
     v3.3.5 rootd-only path; SELinux then stays Permissive. On success the
     payload writes `1` to `/sys/fs/selinux/enforce` itself
     (`SELINUX_RESTORE rc=0 enforce=1`) once the shim is live, so the device
     ends in Enforcing.
- App: shadow mode only for `O1_KERNELS[]` (legacy `g1d099fcb35e0`, current
  `g284297031c53`); the gate log is `固件门禁通过（O1 影子模式：…）`; the
  warning says staging build; the module row shows the shadow table + bundled
  tiann KernelSU; the custom `.ko` picker is disabled; the risk dialog warns
  and expects `O3SHADOW_PREP got=6` / `O3SHADOW_SYM got=5`; the app installs
  the bundled tiann manager APK if missing and auto-opens it after
  `O3SHADOW_LOAD rc=0`. Payload env: `O3P_SELINUX_PROFILE=o1
  O3P_KSU_FORK=tiann O3P_O1_SHADOW=1 O3P_O1_SHADOW_UID=<manager uid>
  O3P_SHADOW_KO=<staged path>`.
- Artifacts: stable `release/o3root2-v3.3.7.2.apk` 14,255,700 B, sha256
  `4ec1564431832e0e866e1b2a6a1bd4a64a03027e8624ad3289752612581912a5`,
  versionCode 31, tag `v3.3.7.2` (Latest on the mirror); the APK embeds
  `assets/o3ksu_shadow.ko` (19,288 B, sha256
  `1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50`) and
  `lib/arm64-v8a/libo3p.so` 1,508,628 B, sha256 `7dbef710…`; `o3p.bin`
  89,912 B, sha256 `c6a9ff18…`. The shim is original GPL-2.0
  (`payload/shadow/o3ksu_shadow.c`); the LKM file ships unmodified.
- Unchanged: the exploit logic, the yingtian/lhasa profile, the O1 dual
  `selinux_state` constants and gate (v3.3.6), and the rootd protocol; the
  rootd-only path remains the fallback.
- First hardware run (2026-11-15, community): `jinghu` (Xiaomi Pad 7 Ultra,
  model 25032RP42C), HyperOS `OS4.0.5.0.XOXCNXM`, Android 17,
  `6.18.21-android17-5-g284297031c53-abogki553682993-4k`, app v3.3.7.2 /
  versionCode 31 (APK `sha256 4ec15644…`). Markers observed:
  `KALLSYMS_PATCH found=4 missing=0`, `O3SHADOW_PREP got=6`,
  `KSU_TP_NOP n=1 off=0x22420`, `KSU_SE_NOP n=1 off=0x22148`,
  `KSU_MODULE LIVE`, `O3SHADOW_SYM got=5`, `O3SHADOW_CFG rc=0`,
  `O3SHADOW_FINIT done=1 status=0x0 rc=0 shim=1`, `O3SHADOW_LOAD rc=0 shim=1`,
  `SELINUX_RESTORE rc=0 enforce=1`, `ROOTD start … uid=0 euid=0
  sock=@o3p_rootd`, `ROOTD_OUT:[uid=0(root) …]`, `FULLROOT armed=1`,
  `payload exit=0`, and the final `✔ O1 影子模式成功…` line; manager v3.3.1
  (32680-5) reported 工作中 [越狱模式] / LKM and SELinux was Enforcing. One run
  only: no reboot-retest, no manager `su`/authorization/module-install test, no
  second cold boot; `dijun`/`violin` and the legacy generation remain untested.
  Evidence: `evidence/o1-shadow-success-2026-11-15/`. One additional community
  tester relayed a verbal "test passed" for v3.3.7.2 (2026-11-15) without any
  screenshot/log; the device was not restated, and the pre-fix log in that
  thread came from `violin` / OS4.0.6.0. It is recorded as an unverified verbal
  report only and does not change the "community-tested once" status.
- Verification status: the shadow path is **community-tested once** (2026-11-15,
  `jinghu` / OS4.0.5.0) — the maintainer has **not** independently verified or
  repeated it, so do not call O1 KernelSU or shadow mode verified. Design and
  cfg reference: `docs/O1_KERNELSU_SHADOW.md`; tester guide:
  `docs/TESTING_O1.md`.

## v3.3.7.3 — SukiSU-Nova LKM + four-fork container (2026-11-16)

The bundled KernelSU-family LKM set grows from three to **four forks**; the
exploit, rootd and O1 behaviour are unchanged.

- **Why:** SukiSU upstream (the project behind the `com.sukisu.ultra` manager)
  renamed itself to **SukiSU-Nova** and shipped **v3.0.0** on 2026-11-15. The
  manager package moved to `com.sukisu.nova` (manager versionCode 30000) and the
  kernel UAPI version is now **6** (the legacy Ultra LKM is UAPI 5). The Nova
  manager only enables full features/module installation when
  `kernelUAPIVersion == managerUAPIVersion`, so the two SukiSU generations are
  mutually incompatible — each LKM must be paired with its own manager.
- **Container:** tag 1 KernelSU v3.3.1 (375,328 B), tag 2 KernelSU-Next v3.4.2
  (473,552 B), tag 3 legacy SukiSU-Ultra v4.2.1-r2 (569,752 B, frozen for the
  old manager) and tag 4 **SukiSU-Nova v3.0.0**
  (`payload/lkm/sukisu-nova-aarch64-android17-6.18.ko`, 619,984 B, sha256
  `823a82a7a40c46ef3ff19fa3ec58356af794a149399cece09c93ab0ae97d48a2`).
- **Detection/selection:** the app and the payload scan `/data/app` in the order
  tiann → KernelSU-Next → `com.sukisu.nova` → `com.sukisu.ultra`; when both
  SukiSU managers are installed Nova wins. `O3P_KSU_FORK=sukisu` selects the
  legacy Ultra LKM, `sukisu-nova`/`nova` the Nova one; spoofed or non-standard
  manager package names are not auto-detected. The app's manager detection and
  state probe also recognise `com.sukisu.nova`. `tools/check_lkm_updates.py`
  now tracks the SukiSU-Nova upstream; the legacy Ultra LKM is intentionally
  frozen.
- **Verification:** the Nova LKM has 259 undefined symbols, all present in all
  three `6.18.21` kernel symbol tables (`missing=0`), and its vermagic flags
  match `6.18.32` — a **static compatibility check only**; it has **not** been
  loaded on hardware, and no manager-pairing / module-install run has been done.
- **O1 unchanged:** shadow mode remains tiann-only and the regular O1 profile
  still uses the rootd fallback.
- **Artifacts:** stable `release/o3root2-v3.3.7.3.apk` 14,407,252 B, sha256
  `069c6d9ff95122fc2202c7983c0bc2950156aa672912d744fa2430fa14e19a51`,
  versionCode 32, tag `v3.3.7.3` (previous stable; superseded by v3.3.7.4); payload `libo3p.so` 2,128,828 B
  sha256 `ef581602…`, `o3p.bin` 90,104 B sha256 `7cd3bb5c…`; the shadow shim is
  unchanged (19,288 B, sha256 `1acab527…`). The v3.3.7.2 APK was withdrawn from
  `release/`; `release/SHA256SUMS.txt` lists v3.3.7.3, v3.3.6, v3.3.5 and v3.3.
  The verify-only variant `3.3.7.3-o1-test` (versionCode 33) is built locally by
  `VERIFY_BETA=1` and never published.
- **Unchanged:** the exploit logic, the yingtian/lhasa profile, the O1 dual
  `selinux_state` constants + gate, the O1 shadow path, and the rootd protocol.

## v3.3.7.4 — reclaim v2 + Oxygen Root (2026-11-16)

The first success-rate release: the reclaim stage is rebuilt for whole-8-KiB
coverage and an unverified reap becomes a SAFE_ABORT instead of a possible
panic; the app is renamed **Oxygen Root** and gains the device header, the
display-only LogBox filter and log sharing. O1 behaviour is unchanged.

- **Multi-round reclaim:** the payload no longer does a single spray/settle
  pass. `O3P_ROUNDS` (default 32) rounds × `O3P_ROUNDMS` (default 80 ms) with
  `O3P_CHURN_ROUND` (default 1500) per-round churn keep the socket-pair skb
  spray as the default engine; the zombie is held throughout.
- **Pipe engine:** `O3P_RECLAIM=1` selects the pipe engine explicitly and
  `O3P_PIPES=1024` gives two pages per pipe per round (whole-8-KiB page
  coverage). When the forged node lies outside the skb window the payload now
  prints `BAD_OFFSET_REPAIR ... -> pipe coverage` and switches that attempt to
  the pipe engine instead of aborting.
- **SAFE_ABORT:** the payload never `release_task()`s a task whose timer tree
  references a page it does not own. On that path it prints
  `SAFE_ABORT reason=... zombie=1 reboot_required=1`, writes
  `/data/local/tmp/o3p_safe_abort`, and holds the zombie until reboot;
  `O3P_LEGACY_REAP=1` restores the old unsafe behaviour for debugging only,
  and `QUEUE_EMPTY` race variants are retried safely (benign reap). The app
  reacts by setting the button to `重启设备后重试`, refusing to run until
  `boot_id` changes, and warning that one abnormal system reboot may appear
  while rebooting (expected protection behaviour). This is a safety barrier,
  **not** a failure-free guarantee: if the holding payload is killed (manual
  reboot / OOM), init's `wait4` can still hit the broken timer tree and panic.
- **Trace probe:** the probe lifecycle was fixed so `free_slab` statistics are
  accurate (a stale probe could hide the page-retention signal).
- **App:** display name / launcher label / title / log header / clipboard label
  are **Oxygen Root** (package `o3.st.root1` unchanged). The header now shows
  marketing name + codename + Android version
  (`Xiaomi Pad 9 Pro Max · yingtian · Android 17`), the supported range
  (`适配：O3：Pad 9 Pro Max（yingtian）/18 Fold（lhasa） · O1：Pad 7 Ultra（jinghu）/15S Pro（dijun）/Pad 7S Pro（violin）`) and the
  kernel line. LogBox has a three-level display-only filter
  (`日志: 全部 / 重要 / 关键`, tap to cycle; 复制 and 导出 keep the full log)
  and `导出日志` now opens the system share sheet with the log file through a
  read-only `ContentProvider` (`o3.st.root1.logs`, `exported=false`). The
  LogBox auto-scroll pin fix (43e26dc) is included.
- **Measured (maintainer, `yingtian`):** 10 cold boots on OS4.0.21 / kernel
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` with the v2 payload:
  **8/10 success**, 2 `SAFE_ABORT` (both `NO_RECLAIM`), 0 panic observed,
  attempts average 1.9 (2.12 on success), slowest whole cycle 81 s including
  the 55 s boot wait. The app end-to-end run hit `SAFE_ABORT` on the first boot
  (the app demanded the reboot), then loaded KernelSU within 6 s on the second
  boot (SELinux Enforcing, SukiSU Nova manager `LKM / 自定义 / 越狱模式`
  `v3.0.0`, hook `Tracepoint Syscall Redirect`).
- **Open gap:** 80 % per cold boot vs a ≥ 90 % target. Root cause is the victim
  page never returning to the buddy allocator — a retention problem, not spray
  capacity; a variant comparison was running. If it changes defaults, only the
  numbers/default table needs a follow-up sweep.
- **Verification status:** this is **maintainer-verified on `yingtian`** for the
  reclaim-v2 payload and the app flow. It is one device/build, not a guarantee;
  O1 status is unchanged (`community-tested once` on `jinghu`, maintainer not
  verified) and the SukiSU-Nova static-only statement still holds. These
  numbers do **not** make O1 maintainer-verified.
- **Artifacts:** stable `release/o3root2-v3.3.7.4.apk` 14,415,444 B, sha256
  `6d36561d3c271838315a4019d7feaf6cb2383791215327a4331c40b0b68e31d0`,
  versionCode 33, tag `v3.3.7.4` (Latest); payload `libo3p.so` 2,132,836 B
  sha256 `9f174f12…`, `o3p.bin` 94,112 B sha256 `fb296b0c…`; the O1 shim is
  unchanged (19,288 B, sha256 `1acab527…`). The v3.3.7.3 APK was withdrawn from
  `release/` and stays in git history at tag `v3.3.7.3`;
  `release/SHA256SUMS.txt` lists v3.3.7.4, v3.3.6, v3.3.5 and v3.3. The
  verify-only variant `3.3.7.4-o1-test` (versionCode 34) is built locally by
  `VERIFY_BETA=1` and never published.
- **Unchanged:** the exploit stages, the yingtian/lhasa profile, the O1 dual
  `selinux_state` constants + gate, the O1 shadow path and rootd protocol.

## v4.0.0.0 — identity/packaging release (2026-11-17)

The first major version since the v3 line is a **packaging/identity release**:
no exploit, payload, gate or O1 code changed. It exists to give the accumulated
release surface a new major identity (new launcher icon + versionCode 40000) and
to publish the frozen success-rate configuration.

- **New launcher icon:** frosted near-white rounded tile with a liquid-oxygen gradient "O" ring (`#CFEFFF → #7CC8F0`), a bright azure subscript "2"
  (`#2AA8E8`), plus a white monochrome layer for themed icons. The in-app
  palette moves to the same liquid-oxygen scheme (dark UI background `#060B12`,
  light `#F2FAFF`). The label stays **Oxygen Root** and the
  package id stays `o3.st.root1`.
- **Why the major jump:** v3.3.7.4 / versionCode 33 had accumulated a
  release-sized behaviour surface — the Oxygen Root rebrand (device header,
  display-only LogBox verbosity filter, log sharing, auto-scroll pin fix),
  reclaim v2 (multi-round engine, whole-8-KiB pipe engine, `BAD_OFFSET_REPAIR`,
  `SAFE_ABORT` zombie contract, trace-probe lifecycle fix), SukiSU-Nova
  detection (tag 4 LKM, `com.sukisu.nova`, UAPI 6) and the measured
  10-cold-boot 8/10 result. The version moves to 4.0.0.0 / versionCode 40000 so
  the release identity matches that surface.
- **Success-rate freeze:** after SLUB analysis showed the remaining
  `NO_RECLAIM` aborts come from the allocator retaining ~20 % of the victim
  slab pages (`cpu_partial`/`min_partial` defaults), longer waits, more rounds,
  multi-CPU churn and a churn refactor were all measured within noise or worse.
  No code change was adopted; v4.0.0.0 ships the validated v3.3.7.4 payload
  byte-for-byte and the churn-refactor experiment stays a research note
  (`docs/research/SUCCESS-RATE.md`).
- **Static compatibility:** the app-side gates are identical to v3.3.7.4 and
  the payload is byte-identical → the supported-device matrix and risk profile
  do not change. **yingtian:** OS4.0.16 / OS4.0.19 / OS4.0.21 all ship the same
  kernel blob (`sha256 cde87cd7…`) for the exact required release string, so all
  three are supported; maintainer-tested on OS4.0.21. **lhasa** (OS4.0.26.0):
  same kernel blob and same version string → the gate passes and every static
  offset applies; not device-tested (unchanged claim). **O1:** only the two
  analysed kernels (`g1d099fcb35e0` legacy / `g284297031c53` current) enable
  shadow mode (needs the tiann manager), unchanged from v3.3.7.3/v3.3.7.4;
  `jinghu` / OS4.0.5.0 has one community run (2026-11-15) and the maintainer has
  not independently verified O1. Any other `6.18.21-android17…-4k` kernel on an
  O1 codename falls back to the rootd-only "loose" profile (no KernelSU,
  SELinux may stay Permissive, best-effort offsets) — documented risk, not a v4
  regression; any other device (OS3 / `6.6` kernels) is rejected by the firmware
  gate.
- **Verification scope:** `scripts/verify.sh` checks the release APK
  `sha256 0068c417…2bc939`, versionName 4.0.0.0 / versionCode 40000, no console
  activity, the unchanged payload hashes and the shim hash. There is no new
  hardware run: the v3.3.7.4 yingtian measurements remain the only
  maintainer-verified numbers and carry over because the payload is identical.
  The O1 status is unchanged (`community-tested once` on `jinghu` / OS4.0.5.0,
  maintainer not independently verified).
- **Artifacts:** stable `release/o3root2-v4.0.0.0.apk` 14,341,716 B, sha256
  `0068c417d69ca3cd752f1619b6ef185844501c00a28065bf782cc62d3a2bc939`,
  versionCode 40000, tag `v4.0.0.0` (Latest); payload `libo3p.so` 2,132,836 B
  sha256 `9f174f12…`, `o3p.bin` 94,112 B sha256 `fb296b0c…`, O1 shim 19,288 B
  sha256 `1acab527…` (all unchanged from v3.3.7.4). The v3.3.7.4 APK was
  withdrawn from `release/` and stays in git history at tag `v3.3.7.4`;
  `release/SHA256SUMS.txt` lists v4.0.0.0, v3.3.6, v3.3.5 and v3.3 (the
  v3.3.7.4 line was removed with its APK). The verify-only variant `4.0.0.0-o1-test`
  (versionCode 40001) is built locally by `VERIFY_BETA=1` and never published.
- **Unchanged:** the exploit stages, the yingtian/lhasa profile, the O1 dual
  `selinux_state` constants + gate, the O1 shadow path, the rootd protocol, all
  reclaim-v2 defaults and the `SAFE_ABORT` contract.

## v4.0.1 — status companion LKM (2026-11-17)

The first patch release after the 4.0 identity jump bundles the SELinux status
companion. The app ships `assets/o3selhide.ko` (211,440 B, sha256
`3dcbe41b…`), copies it to `/data/local/tmp/o3selhide.ko` through the Shizuku
shell, and exports `O3P_COMPANION_KO` / `O3P_COMPANION_PARAM=min_uid=10000`;
the payload's `companion_load()` calls `finit_module` right after the root proof
and **before** KernelSU. The module only faked `sel_open_handle_status` for app
uids (the SELinux status page), so the 春秋 Native SELinux-policy item
disappeared while the module stayed visible in `/proc/modules`/`/sys/module` and
Policy writes were untouched. The payload was rebuilt for the staging
(`libo3p.so` 2,134,284 B sha256 `4af538d9…`, `o3p.bin` 95,560 B sha256
`d565ac11…`); the exploit, four-LKM container, shadow shim, O1 flow, gates and
rootd were unchanged. The maintainer repeated the cold-boot run on `yingtian` /
OS4.0.21: **8/10**. Artifacts: `release/o3root2-v4.0.1.apk` 14,444,181 B, sha256
`fc1295996f0219096e90eadeb57f44d3bc81b4e3e4a1dca16e5e74d11244cc1e`,
versionCode 40001, tag `v4.0.1`. Open: self-hide, Policy-write filtering and any
O1 run (all addressed or explicitly scoped in v4.1.0).

## v4.1.0 — O1 module modes, custom-LKM validator, companion v4 (2026-11-17)

The previous release (superseded by v4.1.1 on 2026-11-18). Three changes on
top of v4.0.1 (see the `previous release (v4.1.0)` row above
for the full detail): the O1 **Traditional/Adaptive** module modes, the
`O1LkmValidator` **custom-`.ko`** path, and **companion v4**
(`hide_self` + `filter_ksu`). The exploit, reclaim engine, `SAFE_ABORT` contract,
four-LKM container, shadow shim, device gates and rootd protocol are unchanged;
the payload was rebuilt for the companion staging and the O1 fork-selection
plumbing (`libo3p.so` 2,134,284 B sha256 `4af538d9…`, `o3p.bin` 95,560 B sha256
`d565ac11…`). `scripts/verify.sh` checks the v4.1.0 packaging: APK sha256
`b21f0fa9…f976f409`, versionName `4.1.0`, versionCode 40100, no console
activity, the payload/shim/companion hashes and the release SHA256SUMS;
`VERIFY_BETA=1` builds the local-only `4.1.0-o1-test` (versionCode 40101).
Maintainer-measured: `yingtian` / OS4.0.21 cold boots stay **8/10**, and the
status companion drops the 春秋 Native check-Eros run from **8 to 6** items
(`o3selhide` absent from `/proc/modules` and `/sys/module`; the remaining six
are unrelated). Not verified: the Adaptive mode and the O1 custom-`.ko` path
have **no O1 hardware run** (Traditional remains the default); `filter_ksu`
only covers "ksu"-containing app-uid (≥ 10000) `context`/`access` writes; self-
hide remains status-only; and `SAFE_ABORT` is still not panic-free if the
holding payload is killed. O1 evidence status is unchanged: the Traditional
shadow path has one community run (`jinghu` / OS4.0.5.0, 2026-11-15) and the
maintainer has not independently reproduced it. Artifacts:
`release/o3root2-v4.1.0.apk` 14,456,469 B, sha256
`b21f0fa902190950fd2ce4a3d813833f71fe23678b75b786b03813c8f976f409`,
versionCode 40100, tag `v4.1.0`; `assets/o3ksu_shadow.ko` 19,288 B
sha256 `1acab527…` (unchanged); `assets/o3selhide.ko` 222,256 B sha256
`e0413879…`; `release/SHA256SUMS.txt` lists v4.1.0, v4.0.1, v4.0.0.0, v3.3.6,
v3.3.5 and v3.3. v4.0.0.0 and v4.0.1 remain in `release/` as history.

## v4.1.1 — access-seqno rewrite in the SELinux-hide companion (2026-11-18)

v4.1.1 is a **companion-only patch** on v4.1.0 (see the `previous release
(v4.1.1)` row above; superseded by v4.1.2 and v4.2.0). No app UI/behaviour
change, no payload-loader change; `libo3p.so`,
`o3p.bin`, `assets/o3ksu_shadow.ko` and the reclaim/`SAFE_ABORT` configuration
are unchanged from v4.1.0.

Root cause: KernelSU's own "hide SELinux modifications" feature is
non-functional on XRING kernels because `ksu_patch_text` silently fails to
write `.rodata` under EL2 stage-2 protection. v4.1.0's companion faked only the
SELinux status page, so `/sys/fs/selinux/access` av_decision responses still
carried the real post-injection policy seqno (**2**, after KernelSU rule
injection) while the status page reported the upstream late-load values
(sequence=4, policyload=1). 春秋 check-Eros flagged that mismatch as the
"检测 SELinux Policy" card (`status.sequence/policyload、access seqno`).
Upstream KernelSU computes access decisions against the pre-injection backup
policy (seqno=1), so its responses agree with the late-load status values; our
companion cannot access that backup policy, so it rewrites the response token
instead: the seqno field of the av_decision line is changed from 2 back to the
clean-boot value **1** for app uids (≥ 10000), while the fake status page
(version=1, sequence=4, enforcing=1, policyload=1, deny_unknown=1), the app-uid
`context`/`access` "ksu" filter and module self-hiding are kept unchanged. The
committed module and asset move to 224,496 B / sha256 `4c6eb682…`.

Maintainer verification (`yingtian`, Xiaomi Pad 9 Pro Max,
`OS4.0.21.0.XBMCNXM`, kernel
`6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`): with KernelSU + the
shipped companion loaded, 春秋 Native **check-Eros 4.6.3** reports **6**
anomaly items — identical to a clean boot with no KernelSU loaded (baseline
6) — and the "检测 SELinux Policy" card is gone. Before the fix the same setup
reported **7** items, including that card. Evidence screenshots:
`work/selhide_companion_seqno/det_baseline.png` (clean boot, 6),
`det_apk2.png` (KernelSU + shipped companion, 6) and the earlier failing
`det_v9.png` (7). The app end-to-end run was not re-run for v4.1.1 because only
the companion asset changed; the shipped `assets/o3selhide.ko` was verified
byte-identical inside the APK and loaded through the payload path.

Artifacts: `release/o3root2-v4.1.1.apk` 14,456,469 B, sha256
`8abf0f26a02902a4d7ef5be4b6eccbb07680690d88f60db9c13aa440f92a465b`,
versionCode 40101, tag `v4.1.1`; `assets/o3selhide.ko` 224,496 B sha256
`4c6eb682ca93efa851c7555b5066cb446b97c3fdb3d525e0709ec1fe7b0be213`.
`scripts/verify.sh` expects the v4.1.1 packaging (versionName `4.1.1`,
versionCode 40101 and the updated companion hash), and `VERIFY_BETA=1` builds
the local-only `4.1.1-o1-test` (versionCode 40102). v4.1.0 remains in
`release/` as history (its record above is unchanged).


## v4.1.2 — O1 custom-.ko picker fix (2026-11-21)

v4.1.0 already shipped the O1 custom-.ko feature (validator + payload
`O3P_CUSTOM_KO` plumbing), but a stale `pickKo()` guard left over from the
v3.3.6 O1-shadow staging still rejected "选择 .ko" in analysed-kernel shadow
mode, so the picker never reached `O1LkmValidator`; Traditional mode also kept
forcing the tiann manager and `o1ShadowUid` stayed pinned to
`me.weishu.kernelsu`. v4.1.2 removes the guard (selection now runs the
validator flow with OK/WARN/FAIL + forced-try + fallback to the built-in blob)
and relaxes the pairing (a selected custom `.ko` may use another installed
manager; `o1ShadowUid` uses the actual manager package). Payload, loader,
companion and shadow shim are unchanged from v4.1.1 (`libo3p.so` `4af538d9…`,
`o3selhide.ko` `4c6eb682…`, shadow shim `1acab527…`). Artifacts:
`release/o3root2-v4.1.2.apk` 14,456,469 B sha256
`5b6db51f73cfcd49e8f943731c674e87a20dc4eb53bd43e936017706943a62b8`,
versionCode 40102, tag `v4.1.2`. O1 Adaptive/custom-.ko remain
hardware-unverified (no O1 hardware run).

## v4.2.0 — optional wacom HID UAF chain (2026-11-25)

v4.2.0 keeps the CVE-2026-98260 zombie chain and its payload code exactly as in
v4.1.2 (same source, rebuilt: `libo3p.so` 2,135,876 B sha256 `59b396a8…`,
`o3p.bin` 97,152 B sha256 `00cea326…`) and adds a second, **optional and
experimental** root chain behind a default-OFF app toggle. The new chain is
self-developed (`payload/o3w/o3w.c`) from the public HID wacom use-after-free
family (CVE-2026-99491 area); it is not a port of the upstream `exp.c`.

Chain: wacom HID UAF -> 8-byte kernel write -> `/proc/filesystems` arbitrary read
(a fake `struct file_system_type` planted in the uhid anchor; re-writing the
anchor payload moves the read pointer) -> `task->cred` and `task->real_cred` =
`init_cred`. The cred write's 2-byte record prefix clobbers `real_cred+6..7`,
so `fixcred.ko` is loaded through a memfd `finit_module` from the same task
context and repairs both pointers; `getuid()/geteuid() == 0` is verified before
continuing. A root daemon then runs `ksu_relink` (ELF relink of undefined
symbols to `/proc/kallsyms` SHN_ABS addresses, `finit_module`) for the selected
KernelSU blob and, when configured, the status companion. Four UAF writes are
used in order: `panic_on_oops=0`, SELinux permissive, hijack
`file_systems`, `task->cred`. `fsfix.ko` restores the hijacked list head to
`sysfs_fs_type` and the chain verifies `/proc/filesystems` (`FS_RESTORE OK`)
before loading anything else. No zombie process and no POSIX timers, so the
default chain's zombie-reap `rb_next` panic class does not exist on this path
and there is no `SAFE_ABORT` zombie; the failure mode is "retry/reboot". A
reboot clears all temporary state.

App/build: the "Experimental Wacom kernel chain" row is shown only on O3
(hidden on legacy O1; on the analysed O1 current kernel it appears behind an extra warning), default OFF; enabling requires the warning dialog. The app
stages `o3w`, `fixcred.ko`, `fsfix.ko`, `ksu_relink` into
`/data/local/tmp/o3w/` over stdin, then passes `O3P_ROOT_CHAIN=wacom` and
`O3P_WACOM_DIR` to the payload; `payload/o3p.c` `wacom_chain()` writes the
selected KernelSU blob to `<dir>/ksu.ko` and execs `o3w root`, forwarding
`O3W_FIXCRED`/`O3W_FSFIX`/`O3W_RELINK`/`O3W_KSU`/`O3W_COMPANION`. Asset staging
failure falls back to the default chain. Success detection in the app:
`WACOM_CHAIN rc=0` -> root OK, `WACOM_KSU_LIVE=1` -> KernelSU OK. Assets:
`assets/o3w` 34,416 B sha256 `5aeaa02b…`, `assets/fixcred.ko` 192,960 B
sha256 `f4f34e53…`, `assets/fsfix.ko` 189,280 B sha256 `d4f618a1…`,
`assets/ksu_relink` 11,768 B sha256 `5e1dffc0…`.

Verified (maintainer, 2026-11-25): only `yingtian`
(`6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`, OS4.0.21) was
hardware-tested for the wacom chain, with a clean-boot App E2E (boot
`bf093b15…`, Enforcing, no KernelSU, no Shizuku auto-start; the user started
Shizuku by hand and tapped "Continue" once with the toggle on):
`WACOM_CHAIN rc=0`, `WACOM_KSU_LIVE=1`, `COMPANION_MODULE_LIVE=1`,
`/proc/filesystems` first line `nodev sysfs`, boot id unchanged, Enforcing,
KernelSU live, and the SukiSU Nova manager opened with `LKM / 越狱模式`.
Evidence: `work/cve99491_self/M5_APP_E2E.log` and `app_e2e_final.png` in the
maintainer tree (local only; not committed). Standalone chain runs are
`M4_STANDALONE_OK.log` and `M5_COMPANION_OK.log`.

Known limits: the wacom chain is `yingtian`-only — O1 (`dijun` / `jinghu` /
`violin`) and `lhasa` are not adapted (per-kernel constants and symbols are
needed) and the toggle is hidden on legacy O1; on the analysed O1 current kernel it appears behind an extra warning; root is per-boot and non-persistent;
the path is experimental even on yingtian. Default-chain coverage is unchanged
(`yingtian` verified, `lhasa` untested, O1 shadow mode unchanged, O1
Adaptive/custom-`.ko` still hardware-unverified). The success-rate 8/10 number
is still the frozen default-chain measurement and says nothing about the wacom
chain (single E2E run). `scripts/verify.sh` checks the v4.2.0 packaging
(versionName `4.2.0`, versionCode 40200, APK sha256, new payload/asset hashes)
and builds the local-only `4.2.0-o1-test` (versionCode 40201). Tag: `v4.2.0`.

## Might-Do (archived ideas, not planned)

### M1. Runtime LKM loader for same-kernel `.ko` (2026-11-21)

Idea: expose the existing load path (rootd + `kallsyms_patch()` SHN_ABS
relink + `finit_module`) as a general "load any `.ko` compiled for this exact
kernel" tool. Analysis only; not needed now, keep as a future option.

- Capability already exists in practice: four KernelSU LKM forks, the SELinux
  companion and the shadow shim all load unsigned at runtime through this
  route; `O3P_CUSTOM_KO` is the user-supplied entry point.
- Same-kernel scope removes vermagic / RANDSTRUCT / BTF mismatch; remaining
  sharp edges are KCFI (module must be built with the same clang/CFI config),
  `MODULE_SIG_FORCE` (off on our devices), SELinux domain (`finit_module`
  allowed from shell here), and EL2 stage-2 (modules that hook via
  kprobe/tracepoint work; modules that patch kernel text or `.rodata` fail
  silently).
- The SHN_ABS relink also bypasses the loader's protected-symbol rejection
  (observed with `kernel_write` when not relinked), so "same-version arbitrary"
  is a packaging problem, not a loader wall.
- If ever productised: developer-only rootd `loadko`/`lsmod`/`rmmod`
  subcommand, validator relaxed to ELF64/AArch64/ET_REL/vermagic-series,
  optional signature/hash whitelist, automatic `delete_module` on init failure,
  explicit per-boot warning. Not to be shipped as a default public capability.
