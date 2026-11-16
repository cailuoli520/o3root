# Oxygen Root

> Since v3.3.7.4 the app and release are named **Oxygen Root**; the current
> release is **v4.0.0.0** (2026-11-17). The Android package id stays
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
| release | **v4.0.0.0** (`release/o3root2-v4.0.0.0.apk`, 14,341,716 B, sha256 `0068c417…2bc939`, versionCode 40000, display name **Oxygen Root**; package `o3.st.root1` is unchanged, so it upgrades in place). A **packaging/identity release**: the payload is **byte-identical** to v3.3.7.4 — `libo3p.so` 2,132,836 B sha256 `9f174f12…`, `o3p.bin` 94,112 B sha256 `fb296b0c…`, the unchanged four-LKM container and `assets/o3ksu_shadow.ko` (19,288 B, sha256 `1acab527…`) — and the app-side device gates are identical, so the supported-device matrix and the risk profile do not change (see "Why v4.0.0.0" and "Static compatibility" below). New: a launcher icon (frosted near-white rounded tile (`#FAFEFF`), liquid-oxygen gradient "O" ring (`#CFEFFF → #7CC8F0`), bright azure subscript "2" (`#2AA8E8`), white monochrome layer) and a matching liquid-oxygen in-app palette, plus the major version jump to 4.0.0.0/code 40000 because the accumulated behavioural surface is release-sized (Oxygen Root rebrand + device header / LogBox verbosity filter / log sharing / auto-scroll fix, reclaim v2 engine, SukiSU-Nova detection, measured 8/10). The success-rate optimisation is **frozen** at the v3.3.7.4 configuration. See the `previous release` row for the v3.3.7.4 and older artifacts |
| previous release (v3.3.7.4) | **v3.3.7.4** (`release/o3root2-v3.3.7.4.apk`, 14,415,444 B, sha256 `6d36561d…`, versionCode 33, display name **Oxygen Root**; package `o3.st.root1` is unchanged, so it upgrades in place). Adds the **reclaim v2** success-rate engine: the reclaim phase is now multi-round (`O3P_ROUNDS`, default 32; `O3P_ROUNDMS`, default 80; per-round churn `O3P_CHURN_ROUND`, default 1500) and the default engine is still the socket-pair skb spray; a new **pipe engine** (`O3P_RECLAIM=1`, `O3P_PIPES=1024`, two 8 KiB pages per pipe per round) covers whole pages when the forged node lands outside the skb window, and `BAD_OFFSET_REPAIR … -> pipe coverage` switches that attempt to it instead of aborting. The new **SAFE_ABORT** contract never `release_task()`s a task whose timer tree references a page the payload does not own: it prints `SAFE_ABORT reason=… zombie=1 reboot_required=1`, writes `/data/local/tmp/o3p_safe_abort`, and holds the zombie until reboot (`O3P_LEGACY_REAP=1` restores the old unsafe behaviour for debugging only). The app detects the marker, disables the run button as "重启设备后重试" and refuses to run again until the reboot changes `boot_id`; the reboot that clears it may look like one abnormal system reboot (expected protection behaviour, not a second exploit). UI: app renamed **Oxygen Root** (title, launcher label, log header, clipboard label; package unchanged); header shows marketing name + codename + Android version (`Xiaomi Pad 9 Pro Max · yingtian · Android 17`) plus the supported-range (`适配：O3：Pad 9 Pro Max（yingtian）/18 Fold（lhasa） · O1：Pad 7 Ultra（jinghu）/15S Pro（dijun）/Pad 7S Pro（violin）`) and kernel lines; LogBox gains a display-only verbosity filter (`日志: 全部 / 重要 / 关键`, tap to cycle; copy/export stay complete) and `导出日志` opens the system share sheet through a read-only `ContentProvider` (`o3.st.root1.logs`). Payload: `libo3p.so` 2,132,836 B sha256 `9f174f12…`, `o3p.bin` 94,112 B sha256 `fb296b0c…`. Still carries the v3.3.7.3 four-fork LKM container — KernelSU v3.3.1, KernelSU-Next v3.4.2, legacy SukiSU-Ultra v4.2.1-r2 and **SukiSU-Nova v3.0.0** (619,984 B, `sha256 823a82a7…`; Nova is **static-checked only**: 259 undefined symbols all resolve in the three 6.18.21 kernel symbol tables, vermagic matches 6.18.32, **not hardware-tested**; manager scans tiann → KernelSU-Next → `com.sukisu.nova` → `com.sukisu.ultra`; legacy Ultra LKM (UAPI 5) and Nova manager (UAPI 6) are mutually incompatible, `O3P_KSU_FORK` overrides) and the unchanged v3.3.7.2 O1 KernelSU shadow path (tiann v3.3.1 LKM + `o3ksu_shadow.ko`, community-tested once — see the O1 row). Previous stable v3.3.7.3 (`release/o3root2-v3.3.7.3.apk`, 14,407,252 B, sha256 `069c6d9f…`, versionCode 32) is no longer shipped; it remains in git history at tag `v3.3.7.3`. The superseded v3.3.7.2 APK is not shipped either. v3.3.6 (`release/o3root2-v3.3.6.apk`, 14,243,344 B, sha256 `c53bc16b…`, versionCode 28) stays at tag `v3.3.6`; v3.3.5 (`14,243,344 B`, sha256 `28dd6652…`, versionCode 25) at tag `v3.3.5`; v3.3 (`14,243,344 B`, sha256 `c98a9ced…`) at tag `v3.3`. The v3.3.7.4 APK itself was withdrawn from `release/` when v4.0.0.0 shipped and stays in git history at tag `v3.3.7.4` |
| measured success rate (v3.3.7.4 payload; frozen in v4.0.0.0) | 10 cold boots on `yingtian` / OS4.0.21 / kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` with the reclaim-v2 payload: **8/10 success**, 2 `SAFE_ABORT` (both `NO_RECLAIM`), **0 panic observed**, 1.9 attempts on average (2.12 on the success boots), slowest whole cycle 81 s including the 55 s boot wait. The misses are page-retention failures — the victim page never returns to the buddy allocator — not a spray-capacity limit. The target is ≥ 90 % per cold boot, so the 8/10 gap remains open — but the optimisation is **frozen** at this v3.3.7.4 configuration: v4.0.0.0 ships the same payload, and SLUB analysis showed the remaining `NO_RECLAIM` aborts come from the allocator retaining ~20 % of the victim slab pages (`cpu_partial`/`min_partial` defaults); longer waits, more rounds, multi-CPU churn and a churn refactor were all measured to be within noise or worse, so no code change was adopted and the churn-refactor experiment is research-note-only. `SAFE_ABORT` is a safety barrier, not a failure-free guarantee — see Limitations. Full numbers: [`docs/research/SUCCESS-RATE.md`](docs/research/SUCCESS-RATE.md) |
| O1 KernelSU shadow (v3.3.7.2) | experimental: automatic only on the two **analysed** O1 kernels (legacy `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` and current `6.18.21-android17-5-g284297031c53-abogki553682993-4k`). Requires the **tiann** KernelSU manager (the app can install the bundled manager APK); it is not optional and other forks are not supported. The payload neutralises the stock tiann v3.3.1 LKM's `sys_enter` registration, loads the LKM, then loads `o3ksu_shadow.ko`, which copies the 469-entry table into module memory, puts KSU's dispatcher in the `ksu_dispatcher_nr` slot, and only then registers KSU's static `sys_enter` handler. Fallback (missing shim asset, loose O1 kernel, or shim load/rollback): the legacy `O3P_NOKSU=1` `@o3p_rootd` path (uid 0 only, no KernelSU). Community-tested once (`jinghu` / OS4.0.5.0, 2026-11-15; maintainer not independent); `dijun`/`violin` and the legacy generation untested |
| O1 test build (historical) | **v3.3.5-o1-test** (`release/test/o3root2-v3.3.5-o1-test.apk`, 14,247,440 B, sha256 `405158cc…`, versionCode 26): v3.3.5 plus the hidden root console. Its payload predates the v3.3.6 dual-constant fix, so it **fails on the OS4.0.5.0/4.0.6.0 OTAs**; it is kept only as history and is **not** the O1 tester build for v4.0.0.0. Root came from `@o3p_rootd` only (no `KSU_MODULE LIVE`, no manager) |
| previous O1 test build | **v3.3.4-o1-test** (`release/test/o3root2-v3.3.4-o1-test.apk`, 14,247,440 B, sha256 `1a298929…`, versionCode 24): first O1 run build; it exposed the EL2 `sys_call_table` problem that v3.3.5 worked around, kept as history |
| previous test build | **v3.2.1-console** (`release/beta/o3root2-v3.2.1-console.apk`, 14,243,344 B, sha256 `9cba365a…`): stable v3.2 plus a hidden root console (long-press the version row; three confirmations) |
| O1 devices | Xiaomi O1 SoC `dijun` / `jinghu` / `violin` ship **two kernel generations**: legacy OS4.0.0.x (`6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`, 42,936,832 B, `sha256 0d9917ca…`, `selinux_state 0xffffffc082958630`) and current OS4.0.5.0/4.0.6.0 (`6.18.21-android17-5-g284297031c53-abogki553682993-4k`, 42,940,928 B, `sha256 1a971c83…`, `selinux_state 0xffffffc082959630`). The legacy generation has one community report (GitHub issue #2: `jinghu` / OS4.0.0.16, rootd-only path); the current generation was statically analysed on 2026-11-14, and its shadow path was **community-tested once** on 2026-11-15 (`jinghu` / OS4.0.5.0, v3.3.7.2: SELinux Enforcing, KernelSU manager shows the LKM working). The maintainer has **not** independently verified any O1 result; `dijun`/`violin`, the legacy generation's shadow path, reboot-retest and manager `su`/module operations remain untested |
| custom LKM | optional user-supplied KernelSU-family .ko (basic compatibility check; falls back to the built-in adaptive module; the choice is saved and restored on launch — long-press the row to clear). Not available on O1: the shadow mode requires the tiann module and the fallback profile loads no LKM |
| bundled LKMs | four KernelSU-family LKMs in the `libo3p.so` container: KernelSU v3.3.1 (tag 1), KernelSU-Next v3.4.2 (tag 2), legacy SukiSU-Ultra v4.2.1-r2 (tag 3, old `com.sukisu.ultra` manager) and **SukiSU-Nova v3.0.0** (tag 4, new `com.sukisu.nova` manager, 619,984 B, `sha256 823a82a7…`). Selection scans tiann → KernelSU-Next → `com.sukisu.nova` → `com.sukisu.ultra` (Nova wins if both SukiSU managers are present; `O3P_KSU_FORK` overrides). The Nova manager requires kernel UAPI 6 and is incompatible with the legacy Ultra LKM (UAPI 5). Nova is **static-checked only** — not hardware-tested. O1 paths are separate: shadow mode is tiann-only and the rootd fallback loads no LKM |
| chain | Shizuku shell → CVE-2026-98260 → `uid=0` + full caps → KernelSU LKM (KernelSU / KernelSU-Next / SukiSU) → rootd. On the analysed O1 kernels v4.0.0.0 uses the shadow table path (unchanged from v3.3.7.4) (tiann LKM + shim, Enforcing); the fallback O1 path skips the LKM (`O3P_NOKSU=1`) and `@o3p_rootd` alone provides root |
| persistence | none (current boot only) |
| tested device | Xiaomi Pad 9 Pro Max `yingtian`, HyperOS `OS4.0.16.0.XBMCNXM` (v3 chain) and `OS4.0.21` (reclaim-v2 measurements, kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`; the v4.0.0.0 gate is unchanged — OS4.0.16, OS4.0.19 and OS4.0.21 all ship the same kernel blob (`sha256 cde87cd7…`), so all three are supported; 4.0.21 is the maintainer-tested one) |
| second device | `lhasa` (Xiaomi 18 Fold, `OS4.0.26.0.XPNCNXM`): the boot kernel is **bit-identical** to yingtian's (`sha256 cde87cd7…`), so every static offset applies and the gate passes; not device-tested (unchanged claim in v4.0.0.0) |

## Why v4.0.0.0 (current release)

v4.0.0.0 is the first major bump since the v3 line and — unlike v3.x — it is a
**packaging/identity release**: the exploit payload is **byte-identical** to
v3.3.7.4 and the app-side device gates are unchanged, so the supported-device
matrix and the risk profile do not change. Three things justify the jump:

1. **New launcher icon and liquid-oxygen palette** — the icon is a frosted near-white
   rounded tile, a liquid-oxygen gradient "O" ring
   (`#CFEFFF → #7CC8F0`) and a bright azure subscript "2" (`#2AA8E8`), plus a white
   monochrome layer for themed-icon support; the in-app palette moves to the
   same liquid-oxygen scheme (dark UI background `#060B12`, light `#F2FAFF`).
   The label
   stays **Oxygen Root** and the package id stays `o3.st.root1`.
2. **The accumulated behavioural surface is now release-sized** — the version
   moves from 3.3.7.4 / versionCode 33 to 4.0.0.0 / versionCode 40000 because the
   v3.3.7.x line had accumulated: the Oxygen Root rebrand (device header,
   display-only LogBox verbosity filter, log sharing, auto-scroll fix), reclaim
   v2 (multi-round reclaim, whole-8-KiB pipe engine, `BAD_OFFSET_REPAIR`,
   `SAFE_ABORT` zombie contract, trace-probe lifecycle fix), SukiSU-Nova
   detection (tag 4 LKM, `com.sukisu.nova`, UAPI 6) and the measured
   10-cold-boot **8/10** result.
3. **The success-rate optimisation is frozen at the v3.3.7.4 configuration.**
   SLUB analysis showed the remaining `NO_RECLAIM` aborts come from the
   allocator retaining ~20 % of the victim slab pages
   (`cpu_partial`/`min_partial` defaults); longer waits, more rounds, multi-CPU
   churn and a churn refactor were all measured to be within noise or worse, so
   **no code change was adopted**. v4.0.0.0 ships the validated v3.3.7.4 payload
   unchanged; the churn-refactor experiment is a research note only (see
   [`docs/research/SUCCESS-RATE.md`](docs/research/SUCCESS-RATE.md)).

## Static compatibility (v4.0.0.0)

Because the app-side gates are identical to v3.3.7.4 and the payload is
byte-identical, v4.0.0.0 changes no compatibility boundary. The matrix:

| device | situation in v4.0.0.0 |
|---|---|
| **yingtian** (Xiaomi Pad 9 Pro Max, O3) | the gate requires the kernel exactly `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`; OS4.0.16, OS4.0.19 and OS4.0.21 all ship that same kernel blob (`sha256 cde87cd7…`), so all three are supported. Maintainer-tested on OS4.0.21 |
| **lhasa** (Xiaomi 18 Fold, `OS4.0.26.0.XPNCNXM`) | same kernel blob `sha256 cde87cd7…` and same version string → the gate passes and every static offset applies; **not device-tested** (unchanged claim) |
| **O1** (`dijun` / `jinghu` / `violin`) | only the two analysed kernels (legacy `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` and current `6.18.21-android17-5-g284297031c53-abogki553682993-4k`) enable shadow mode, which needs the tiann manager; unchanged from v3.3.7.3/v3.3.7.4. `jinghu` / OS4.0.5.0 has one community run (2026-11-15) and the maintainer has not independently verified O1 |
| **other O1 codename kernels** | any other `6.18.21-android17…-4k` kernel on an O1 codename falls back to the rootd-only "loose" profile (no KernelSU, SELinux may stay Permissive, best-effort offsets) — documented risk, not a v4 regression |
| **anything else** | e.g. OS3 / `6.6` kernels are rejected by the firmware gate |

## How it works (short version)

1. The app spawns `/system/bin/sh -c …` through Shizuku's `newProcess`, so the
   payload runs in `u:r:shell:s0` (`uid=2000`).
2. The payload triggers the `CLOCK_THREAD_CPUTIME_ID` + `execve`/`de_thread`
   race (CVE-2026-98260), reclaims the freed `posix_timers_cache` order-1 slab
   page with a sprayed `kmalloc-8k` buffer containing a forged RB-tree node, and
   uses the second `timerqueue_del → rb_erase` to write one 8-byte value to an
   arbitrary kernel address. Since v3.3.7.4 (unchanged in v4.0.0.0) the reclaim phase is **multi-round**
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
   `ContentProvider`. v4.0.0.0 adds the new launcher icon (frosted near-white tile with
   a `#FAFEFF` background, liquid-oxygen gradient "O" ring (`#CFEFFF → #7CC8F0`), pale-cyan
   "2" `#2AA8E8`, white monochrome layer) and the liquid-oxygen palette on top
   of that UI.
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
   `O3P_NOKSU=1`, root from `@o3p_rootd`, SELinux Permissive, no manager. See
   [`docs/O1_KERNELSU_SHADOW.md`](docs/O1_KERNELSU_SHADOW.md) and
   [`docs/TESTING_O1.md`](docs/TESTING_O1.md). The **test** build additionally
   hides a root console behind a long press of the version row: three
   non-skippable confirmations, then commands run as root through the `rootd`
   socket (requires one payload run in the current boot). The stable build does
   not contain the console classes.

See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for offsets, the write
primitive, the KernelSU patch, the shadow-table design and the porting guide.

## Quick start

1. On the device: enable Developer options → Wireless debugging (or ADB).
   Install **Shizuku** / ShizukuX and start it in **shell mode**:
   `shizuku_plus_server` must run as `uid=2000`, `u:r:shell:s0`.
2. Install `release/o3root2-v4.0.0.0.apk` (MIUI may need "Install via USB" allowed).
3. Open **Oxygen Root**, grant the Shizuku permission, press
   **Continue to UID 0**. The log shows `★ UIDNOW uid=0`,
   `★ KSU_MODULE LIVE`, and the KernelSU manager opens (on O1 see the
   paragraph below — the shadow mode needs the tiann manager, and the fallback
   path has no KernelSU at all).

Testing on an O1 device (`dijun` / `jinghu` / `violin`)? Install
[`release/o3root2-v4.0.0.0.apk`](release/o3root2-v4.0.0.0.apk) and follow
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

**Shadow path (analysed kernels, tiann manager present).** Expected log order:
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
payload). No O1 test APK was published for v3.3.6–v4.0.0.0 — the verify-only
`4.0.0.0-o1-test` variant (versionCode 40001) is built locally by
`VERIFY_BETA=1` and is not a release. For O1 the stable `v4.0.0.0` APK is the
tester build: v4.0.0.0 is a packaging/identity release with a byte-identical
payload and identical O1 gates, so the O1 shadow and rootd flows are exactly
the v3.3.7.4/v3.3.7.3 design (only the O3 reclaim stage and the app UI changed
in v3.3.7.4).

No manager installed? In shadow mode the app installs the bundled tiann manager
APK (accept the system prompts); the rootd-only fallback does not need one.

## Repository layout

```
AGENTS.md   entry point for automated contributors (invariants, traps, checks)
app/        Android app sources (Java), manifest, res, build.sh
payload/    o3p.c (exploit payload + runtime KernelSU loader), 248-symbol
            fallback table / relinker, mk_payload.py, build-payload.sh,
            shadow/ (o3ksu_shadow.ko shim: source, Makefile, README),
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

The companion shim is built separately against the DDK `android17-6.18` tree:
`make -C <kdir> M="$PWD/payload/shadow" ARCH=arm64 LLVM=1 LLVM_IAS=1 CC=clang modules`,
then `llvm-strip --strip-debug payload/shadow/o3ksu_shadow.ko`. `app/build.sh`
takes `SHADOW=1` by default and copies `SHADOW_KO` (default
`payload/shadow/o3ksu_shadow.ko`) into `assets/o3ksu_shadow.ko`; `SHADOW=0`
builds an app without the shim asset (shadow mode then falls back immediately).

Full prerequisites and troubleshooting: [`docs/BUILD.md`](docs/BUILD.md).

## Limitations

- **Boot-only**: reboot removes root and KernelSU. Persistence would require
  patching `boot`/`init_boot` (blocked by the locked bootloader) and is out of
  scope.
- **Probabilistic**: the UAF race needs 1–6 attempts (occasionally more). The
  app retries; a reboot usually helps. With the reclaim-v2 payload (introduced in
  v3.3.7.4 and shipped byte-identically in v4.0.0.0) the measured cold-boot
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
  and v4.0.0.0 ships the v3.3.7.4 configuration unchanged (the churn-refactor
  experiment is research-note-only). Do not copy the 8/10 figure to another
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
  restore Enforcing.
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
  compatibility claim. Reboot if anything behaves unexpectedly.
- **O1 fallback has no KernelSU**: when the shadow path does not apply (loose
  kernel, missing shim, shim failure) root is `@o3p_rootd` only — no KernelSU
  manager, no `su`, no KSU allow-list; root disappears at reboot. The legacy
  OS4.0.0.x generation has one community report (`jinghu`, issue #2) for that
  path and the maintainer has not independently verified it; on the current
  OS4.0.5.0/4.0.6.0 generation the rootd-only path has **no hardware run** (the
  2026-11-15 run exercised shadow mode, not the fallback). v3.3.5 fails on the
  current generation; use the current stable v4.0.0.0 there.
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
  tables; vermagic matches `6.18.32`). Do not treat this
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
  is independently verified by the maintainer.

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
success-rate optimisation is frozen at that configuration in v4.0.0.0 (see
[Why v4.0.0.0](#why-v4000-current-release)). Detailed logs
and the write-up live in [`docs/APP_O3_ROOT.md`](docs/APP_O3_ROOT.md).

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
