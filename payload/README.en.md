# payload

> Chinese primary: [`README.md`](README.md). If the two versions differ, the Chinese primary document is authoritative.

Native aarch64 exploit payload (C, NDK) that is packaged into the APK as
`lib/arm64-v8a/libo3p.so` — an executable ELF disguised as a shared library.
The app copies it to `/data/local/tmp` and runs it inside a Shizuku-spawned
shell-domain process.

## Build

```bash
export NDK_CC=/path/to/ndk/toolchains/llvm/prebuilt/<host>/bin/aarch64-linux-android35-clang
bash build-payload.sh
# -> build/o3p.bin      (payload executable)
# -> build/libo3p.so    (payload + four KernelSU-family LKMs + table/trailer; current source 2,220,908 B, sha256 41288162…; v4.4.2 release was 2,200,868 B)
```

The current **v4.4.2** release carries `libo3p.so` (`2,200,868 B`, sha256
`515159c8053517f49ef0a4948f56ea020153a13761ab9d43ffadfd4b1d368a97`) together with
the **v4.3.2** status companion (`256,344 B`, `a3989ffc…`), shadow shim
(`19,288 B`, `1acab527…`), and optional Wacom prebuilts (`o3w` `34,056 B`,
`fixcred.ko` `192,960 B`, `fsfix.ko` `189,280 B`, `ksu_relink` `11,768 B`).
See [`../CHANGELOG.en.md`](../CHANGELOG.en.md) for earlier payload/container
deltas (`v3.3.7.2`–`v4.2.0`).

`mk_payload.py` writes a v2 container: the payload, four LKMs — KernelSU v3.3.2
(tag 1), KernelSU-Next v3.4.2 (tag 2), legacy SukiSU-Ultra v4.2.1-r2 (tag 3)
and **SukiSU-Nova v3.0.0** (tag 4, 619,984 B) — a 24-byte-per-entry tag table
and a `O3KSKM02` + `u32 count` trailer. SukiSU upstream renamed itself to
SukiSU-Nova; the Nova manager is `com.sukisu.nova` (UAPI 6) and is incompatible
with the legacy Ultra LKM (UAPI 5), so each tag must be paired with the matching
manager generation. The payload reads the trailer from `/proc/self/exe`,
detects the installed manager in the order tiann → KernelSU-Next →
`com.sukisu.nova` → `com.sukisu.ultra` (or honours `O3P_KSU_FORK`), slices out
the matching LKM and loads it; the same file can still be executed directly
(`./libo3p.so`). The legacy single-LKM `O3KSKO01` layout remains readable.
The status companion is **not** in this container: the app stages
`assets/o3selhide.ko` separately and the payload loads it from
`O3P_COMPANION_KO` (see below).

## What the payload does

1. **Trace setup**: kprobes/ftrace on `do_timer_create`, `__set_task_comm`,
   `posix_timer_unhash_and_free`, `exit_itimers`, `release_task`,
   `timerqueue_del`, `posix_cpu_timers_exit` (tracefs, 0777; shell domain is
   allowed to write it).
2. **KASLR slide**: leaks `init_user_ns` by reading the parent's `cred` through
   a kprobe (`__arm64_sys_getpid`), then `slide = leaked - INIT_USER_NS_STATIC`.
3. **CVE-2026-98260**: arms a `CLOCK_THREAD_CPUTIME_ID` POSIX timer in a
   non-leader thread, races `execve` through `de_thread`/`exit_itimers`, keeps
   the zombie (waitid WNOWAIT), then reclaims the freed order-1
   `posix_timers_cache` slab page with a kmalloc-8k (`send(...,7872)`) spray
   containing a forged `k_itimer` RB-tree node. Since v3.3.7.4 the reclaim
   stage is a bounded **multi-round** loop (`O3P_ROUNDS`, default 32;
   `O3P_ROUNDMS`, default 80; per-round release churn `O3P_CHURN_ROUND`,
   default 1500) whose default engine is still the socket-pair skb spray. A
   second **pipe engine** covers whole 8-KiB pages (`O3P_RECLAIM=1`,
   `O3P_PIPES=1024`: two pages per pipe per round); when the forged node lies
   outside the skb window the payload prints
   `BAD_OFFSET_REPAIR off=0x… k=… -> pipe coverage` and switches that attempt
   to the pipe engine instead of aborting (a `BAD_OFFSET` beyond the repair
   window still takes the SAFE_ABORT path). v4.0.1/v4.1.0/v4.1.1/v4.1.2 and
   the v4.2.0 default chain ship this reclaim-v2 configuration unchanged; the
   success-rate optimisation is frozen at it
   (see [`../docs/research/SUCCESS_RATE.en.md`](../docs/research/SUCCESS_RATE.en.md)).
4. **Write primitive**: the reap (`release_task` → `posix_cpu_timers_exit` →
   `cleanup_timerqueue` → `timerqueue_del` → `rb_erase`) writes the forged
   node's `__rb_parent_color` into an arbitrary target address. The payload
   uses it to clear `selinux_state.enforcing` (stage 0, an unaligned zero at
   `selinux_state-7`) and to rewrite `task_struct.cred` (stage 1).
5. **SAFE_ABORT (v3.3.7.4; unchanged through v4.1.1/v4.1.2 and on the v4.2.0
   default chain)**: the payload never `release_task()`s a task whose
   timer tree references a page it does not own. If it cannot prove ownership
   it prints `SAFE_ABORT reason=… zombie=1 reboot_required=1`, writes the
   status file `/data/local/tmp/o3p_safe_abort` (mode 0600), and holds the
   zombie until reboot. `O3P_LEGACY_REAP=1` restores the pre-v3.3.7.4 unsafe
   reap for debugging only. This is a safety barrier, not a
   "failure is always safe" guarantee: if the holding payload is killed
   (manual reboot, OOM), init's `wait4` can still hit the broken timer tree and
   panic — which is why the app requires the reboot.
6. **Fake cred** (`stage 1`): a perf ring page (kernel VA leaked via kretprobe)
   holds a fake `struct cred` with uid/euid/fsuid=0, full caps, and the
   original SELinux blob pointer.
7. **KernelSU LKM (adaptive)**: before loading, the payload scans `/data/app`
   for the installed manager — `me.weishu.kernelsu` (KernelSU, tag 1),
   `com.rifsxd.ksunext` (KernelSU-Next, tag 2), `com.sukisu.nova`
   (SukiSU-Nova, tag 4) or `com.sukisu.ultra` (legacy SukiSU-Ultra, tag 3) —
   and picks that LKM from the embedded blob (`O3P_KSU_FORK` overrides). If
   both SukiSU managers are installed Nova wins; the legacy Ultra and Nova
   managers/LKMs use different kernel UAPI versions (5 vs 6) and cannot be
   mixed. It then resolves the LKM's undefined symbols at
   runtime via `/proc/kallsyms` (temporarily lowering `kptr_restrict`, then
   restoring it); `O3P_RELINK_ONLY=1` falls back to the 266-symbol union +
   address+slide. With the v3 default the module is loaded **unmodified** (no
   init patch): `policycap` stays clean, so KernelSU's own `setenforce(1)` is
   harmless (`O3P_CODEPATCH=1` restores the legacy patch). It writes
   `/data/local/tmp/o3p_ksu.ko` and `insmod`s it from a forked `/system/bin/sh`.
   On analyzed O1 kernels the app enables `O3P_O1_SHADOW=1` and passes the
   module mode through `O3P_KSU_FORK`: **Traditional** (default) forces `tiann`
   (the v3.3.7.2 design); **Adaptive** uses the fork matching the installed
   manager, or a validated custom `.ko` via `O3P_CUSTOM_KO`. The shadow flow
   then neutralises the LKM's `sys_enter` tracepoint registration, loads the LKM, then
   loads the shadow shim, which redirects `invoke_syscall` through a private
   copy of the syscall table and registers KernelSU's handler when that table
   is live — see [`../docs/tech/O1_KERNELSU_SHADOW.en.md`](../docs/tech/O1_KERNELSU_SHADOW.en.md).
8. **Status companion (v4.0.1+; v4.3.2 `enable_lsp` & single-bit `execmem`, carried in v4.4.0)**:
   when the app ([`CompanionPolicy.java`](../app/src/o3/st/root1/CompanionPolicy.java))
   stages `assets/o3selhide.ko` (`256,344 B`, sha256 `a3989ffc…`) to
   `/data/local/tmp/o3selhide.ko`, the payload loads it via `finit_module` after
   root proof and **before** KernelSU (`min_uid=10000`, `enable_lsp=1` only on
   exact `yingtian` / `lhasa` kernels). It preserves v9 status spoofing,
   `access` `seqno` rewrite (`2 → 1`), `hide_self`, and `filter_ksu`, and with
   `enable_lsp=1` adds LSPosed entry rewrites plus single-bit `FILE__EXECUTE`
   (`apk_data`) and `PROCESS__EXECMEM` (`system_server/self`) clearing; any
   probe failure falls back to v9 (`lsp_state=-1`). See
   [`../docs/tech/COMPANION.en.md`](../docs/tech/COMPANION.en.md).
9. **rootd**: forks a detached root daemon; the parent execs the payload with
   `--rootd`, which listens on the abstract unix socket `@o3p_rootd` and only
   accepts peers with uid 0 or 2000 (SO_PEERCRED). Clients: `--shell "<cmd>"`.

## Optional wacom chain (v4.2.0+, default OFF; disabled in O1 shadow mode)

`payload/o3w/o3w.c` is a second, self-developed root chain (HID wacom UAF →
controlled 8-byte kernel writes → `/proc/filesystems` arbitrary read → `cred`/
`real_cred` set to `init_cred` → root daemon → kallsyms-relinked KernelSU LKM),
based on the public HID wacom use-after-free family / CVE-2026-99491 area and
**not** a port of the public `exp.c`. It is optional and experimental: the
payload only runs it when `O3P_ROOT_CHAIN=wacom` (`yingtian` only, default OFF;
explicitly disabled in O1 shadow mode since v4.3.3; a custom `.ko` is validated before loading and falls back to the built-in LKM on failure).
The default chain is untouched when the variable is unset.

- `wacom_chain()` (in `o3p.c`) reads `O3P_WACOM_DIR` (default
  `/data/local/tmp/o3w`). If `O3P_CUSTOM_KO` is set, it runs the same
  `ko_validate()` as the default chain: on success it writes the custom file
  to `<dir>/ksu.ko` and the built-in blob to `<dir>/ksu_builtin.ko`, and
  exports `O3W_KSU_SOURCE=custom` / `O3W_KSU_FALLBACK=<dir>/ksu_builtin.ko`
  (`WACOM staging custom ...`); otherwise it writes the selected built-in
  KernelSU blob to `<dir>/ksu.ko` as before. It then forks and execs
  `<dir>/o3w` as root, forwarding `O3W_FIXCRED`, `O3W_FSFIX`, `O3W_RELINK`,
  `O3W_KSU`, `O3W_LOG` (default `<dir>/o3w.log`), `O3W_COMPANION`, the
  optional `O3P_WACOM_ROOTD`, and for a custom `.ko` also `O3W_KSU_SOURCE`
  / `O3W_KSU_FALLBACK`. It prints `WACOM_CHAIN rc=<n>` and, when it sees
  `kernelsu` in `/proc/modules`, `WACOM_KSU_LIVE=1` — the App treats both as
  the success markers. `o3w` first tries `O3W_KSU` via `ksu_relink`; if it
  is not live and `O3W_KSU_FALLBACK` is set, it logs
  `KSU_FALLBACK from=custom to=builtin reason=load_failed` and retries with
  `<dir>/ksu_builtin.ko` (`KSU_LOAD source=... rc=... live=...`).
- The helper modules are committed prebuilts staged from the APK assets:
  `o3w` 34,584 B (`sha256 7758d584…`), `fixcred.ko` 192,960 B (`sha256
  f4f34e53…`), `fsfix.ko` 189,280 B (`sha256 d4f618a1…`) and `ksu_relink`
  11,768 B (`sha256 5e1dffc0…`). The App (`PayloadRunner`) stages them into
  `/data/local/tmp/o3w`; if staging fails, the run falls back to the default
  chain.
- Safety: the chain sets `panic_on_oops=0` and SELinux permissive before
  triggering, restores the hijacked `file_systems` global with `fsfix.ko` and
  verifies `/proc/filesystems` (`nodev sysfs`) before continuing; a reboot
  clears everything. It uses no zombie process and no POSIX timers, so there is
  no `SAFE_ABORT`/`release_task()` path on this branch. Hardware-tested on
  `yingtian` only; O1 and `lhasa` are not adapted. See
  [`../docs/research/CVE-2026-99491.en.md`](../docs/research/CVE-2026-99491.en.md).

## Environment switches

All are optional; production usage (the APK or `--shell`) should leave them
unset.

| variable | value | effect |
|---|---|---|
| `O3P_SELDIRTY` | `1` | legacy stage-0 write: 8 bytes at `selinux_state` (dirties `policycap[]`, ends Permissive, network breaks once Enforcing returns). v3 default is the clean unaligned zero at `selinux_state-7`. |
| `O3P_CODEPATCH` | `1` | legacy KernelSU init patch (`mov w0,#1` → `#0`); v3 default loads the LKM unmodified. |
| `O3P_NOSEL` | `1` | skip stage 0 (SELinux) entirely — debugging only. |
| `O3P_RECLAIM` | `1` | select the **pipe engine** for reclaim instead of the default socket-pair skb spray (whole-8-KiB page coverage). Set automatically for an attempt after `BAD_OFFSET_REPAIR`; `0`/`skb` forces the skb spray. |
| `O3P_PIPES` | number | pipe-engine pipes per round (default `1024`; each pipe covers two 8-KiB pages per round). |
| `O3P_ROUNDS` | number | multi-round reclaim rounds (default `32`, clamped to 1–64). |
| `O3P_ROUNDMS` | ms | delay between reclaim rounds (default `80`). |
| `O3P_CHURN_ROUND` | number | per-round release churn (default `1500`, clamped to 0–6000). |
| `O3P_LEGACY_REAP` | `1` | **unsafe, debugging only**: disable the SAFE_ABORT zombie hold and restore the pre-v3.3.7.4 reap behaviour (can panic the kernel). |
| `O3P_TRACE_RECLAIM` | `1` | trace `free_slab`/reclaim counters over the churn and reclaim rounds (diagnostic; the v3.3.7.4 trace-probe lifecycle fix keeps `free_slab` statistics accurate). |
| `O3P_NO_ROTATE` | `1` | keep reclaim allocations on one CPU instead of rotating them across CPUs (comparison/debug runs). |
| `O3P_NOKSU` | `1` | skip the KernelSU blob load. The legacy O1 fallback sets it for loose kernels or when the shadow shim asset is missing; in that mode root comes only from `@o3p_rootd`. |
| `O3P_SELINUX_PROFILE` | `o1` | request the O1 profile explicitly (the payload also auto-detects O1 kernels from `uname`). It no longer forces one address: the payload picks the legacy or current O1 `selinux_state` constant from the kernel release string. |
| `O3P_O1_SHADOW` | `1` | O1 shadow mode (the app enables it automatically on analyzed O1 kernels): before `insmod` the payload NOPs the stock tiann LKM's `sys_enter` tracepoint registration, loads the LKM, then loads the shadow shim, which registers KernelSU's handler only after the shadow syscall table is live. The real `sys_call_table` is never written. |
| `O3P_SHADOW_KO` | path | shadow shim module path (default `/data/local/tmp/o3ksu_shadow.ko`; the app stages it from its assets). |
| `O3P_O1_SHADOW_UID` | uid | KernelSU manager uid (auto-detected from known manager dirs; the app passes it too). |
| `O3P_COMPANION_KO` | path | status companion module path (the app stages `assets/o3selhide.ko` and passes `/data/local/tmp/o3selhide.ko`); loaded with `finit_module` after the root proof and before KernelSU. Unset = skip. |
| `O3P_COMPANION_PARAM` | string | companion module parameters; default `min_uid=10000` (the app passes it explicitly). |
| `O3P_ROOT_CHAIN` | `wacom` | **v4.2.0, optional/experimental**: run the wacom chain instead of the default CVE-2026-98260 chain. Unset/empty = default chain; any other value is ignored. The App sets it only when the "Experimental Wacom kernel chain" toggle is on (`yingtian` only, default OFF). |
| `O3P_WACOM_DIR` | path | wacom staging directory (default `/data/local/tmp/o3w`): `o3w`, `fixcred.ko`, `fsfix.ko`, `ksu_relink`, the generated `ksu.ko` / `ksu_builtin.ko` and `o3w.log`. The App stages the assets there. |
| `O3P_RELINK_ONLY` | `1` | bypass `/proc/kallsyms`; relink with the built-in 266-symbol table + slide. |
| `O3P_KSU_FORK` | `tiann` / `next` / `sukisu` / `sukisu-nova`\|`nova` | force one embedded LKM instead of manager-based selection (`sukisu` = legacy Ultra, `sukisu-nova`/`nova` = SukiSU-Nova). |
| `O3P_CUSTOM_KO` | path | load this user-supplied `.ko` instead of the built-in blob (v3.1). The payload validates it first (ELF64 AArch64 `ET_REL`, `.modinfo` `name=kernelsu`, same kernel series); an unreadable/rejected file or a failed `insmod` falls back to the built-in adaptive LKM automatically. The Wacom chain works the same way (same `ko_validate()`, custom `.ko` first, automatic fallback to the built-in LKM). On O1 shadow mode the app additionally runs `O1LkmValidator` (OK/WARN/FAIL; a FAIL verdict can be force-tried). |
| `O3P_D3` | `1` | lab demo of the three-timerqueue single reap (D); no KernelSU, shell domain only. |
| `O3P_D3V3` | `1` | **unsafe**: single-reap cred+enforcing+no-op experiment (v3a–v3c); panics on this kernel. |
| `O3P_SDLOG` | `1` | mirror progress to `/sdcard/o3p_sd.log` (debugging; FUSE writes may be lost on panic). |
| `O3P_SIDFORGE` | `1` | **abandoned**: forge `cred_security_struct.sid=1`; yields `unlabeled` and KernelSU `hook_file_open` oops. |

## Files

| file | role |
|---|---|
| `o3p.c` | complete payload (≈55 KB of C; generated from the t32/t34 lineage) |
| `ksu/ksu_symtab.h` | union of 266 KernelSU symbols (upstream forks) → vmlinux addresses; used by the relink fallback |
| `ksu/mksymtab.py` | regenerate `ksu_symtab.h` from `vmlinux.elf` (+ env `VMLINUX`) |
| `ksu/relink_ksu.py` | offline relinker, reference for the runtime `ksu_patch` |
| `mk_payload.py` | pack payload + four LKMs + tag table/trailer → `libo3p.so` |
| `shadow/o3ksu_shadow.c` | O1 shadow syscall-table shim (GPL-2.0): copies the 469-entry `sys_call_table` into module memory, kprobes `invoke_syscall` to swap in the shadow table, and registers KernelSU's `sys_enter` handler after the table is live. |
| `shadow/o3ksu_shadow.ko` | prebuilt shim for `android17-6.18` (19,288 B); the payload loads it in shadow mode. |
| `shadow/Makefile`, [`shadow/README.en.md`](shadow/README.en.md) | shim build recipe and integration notes. |
| `companion/o3selhide.c` | SELinux status companion (GPL-2.0): status-page fake, `hide_self` from `/proc/modules` + `/sys/module`, `filter_ksu` kprobe/transaction filter, `enable_lsp` gate; loaded before KernelSU. |
| `companion/o3selhide.ko` | `android17-6.18` prebuilt companion (`v4.3.2+`, `256,344 B`, sha256 `a3989ffc…b43ff40`); bundled in `assets/` of `release/o3root2-v4.4.2.apk` (`15,955,848 B`, versionCode `40402`). |
| `companion/Makefile` | companion build recipe (`make KDIR=…` with the DDK `android17-6.18` tree). |
| `o3w/o3w.c` | optional wacom chain (v4.2.0+, self-developed): HID wacom UAF → 8-byte kernel writes → `/proc/filesystems` arbitrary read → `cred`/`real_cred` → root daemon → relinked KernelSU LKM. Only runs with `O3P_ROOT_CHAIN=wacom`; design + M5 result in [`../docs/research/CVE-2026-99491.en.md`](../docs/research/CVE-2026-99491.en.md). |
| `o3w/prebuilt/{o3w,fixcred.ko,fsfix.ko,ksu_relink}` | committed wacom-chain prebuilts staged into the APK assets by `app/build.sh`: `o3w` 34,584 B (sha256 `7758d584…`), `fixcred.ko` 192,960 B, `fsfix.ko` 189,280 B, `ksu_relink` 11,768 B. |
| `lkm/lkm-aarch64-…kernelsu.ko` | official KernelSU v3.3.2 LKM for `android17-6.18` (GPL-3.0) |
| `lkm/aarch64-next-…kernelsu.ko` | official KernelSU-Next v3.4.2 LKM for `android17-6.18` (GPL-3.0) |
| `lkm/sukisu-aarch64-…ko` | official SukiSU-Ultra v4.2.1-r2 LKM for `android17-6.18` (GPL-3.0; legacy/frozen, UAPI 5) |
| `lkm/sukisu-nova-aarch64-…ko` | official SukiSU-Nova v3.0.0 LKM for `android17-6.18` (GPL-3.0, 619,984 B, sha256 `823a82a7…`, UAPI 6; static-check only) |
| `legacy/t32.c`, `legacy/t34.c`, `legacy/mk_o3p.py` | earlier exploit revisions; `mk_o3p.py` shows how `o3p.c` was derived from `t34.c` |

## Notes

- The payload is **device/profile specific**: offsets and static addresses are
  compiled for `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` on
  yingtian/lhasa. See [`../docs/tech/ARCHITECTURE.en.md`](../docs/tech/ARCHITECTURE.en.md) for the constants and how to
  re-derive them for another kernel.
- The v3 default is an unaligned zero at `selinux_state-7`: it clears
  `enforcing` (and the adjacent lock's pending/tail bytes), so
  `initialized`/`policycap[]` stay intact and re-enabling
  Enforcing is safe; the app therefore ships no recovery guard. Only the legacy
  `O3P_SELDIRTY=1` path corrupts `policycap[]` (bytes 2..7) and can break the
  network once Enforcing returns; see [`../docs/guides/SECURITY.en.md`](../docs/guides/SECURITY.en.md).
- **v4.4.2 reference outputs**: `libo3p.so` `2,200,868 B` (`515159c8053517f49ef0a4948f56ea020153a13761ab9d43ffadfd4b1d368a97`), status companion `256,344 B` (`a3989ffc…`), shadow shim `19,288 B` (`1acab527…`), Wacom prebuilts `o3w` `34,056 B` / `fixcred.ko` `192,960 B` / `fsfix.ko` `189,280 B` / `ksu_relink` `11,768 B`. Earlier payload revisions (`v3.3.7.2`–`v4.2.0`) are recorded in [`../CHANGELOG.en.md`](../CHANGELOG.en.md).
- For O1 shadow-mode details, see [`../docs/guides/TESTING_O1.en.md`](../docs/guides/TESTING_O1.en.md) and [`../docs/tech/O1_KERNELSU_SHADOW.en.md`](../docs/tech/O1_KERNELSU_SHADOW.en.md).
