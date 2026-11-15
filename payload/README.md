# payload

> Chinese translation: [`README.zh-CN.md`](README.zh-CN.md) — a translation of this file; if the two disagree, this English file is authoritative.

Native aarch64 exploit payload (C, NDK) that is packaged into the APK as
`lib/arm64-v8a/libo3p.so` — an executable ELF disguised as a shared library.
The app copies it to `/data/local/tmp` and runs it inside a Shizuku-spawned
shell-domain process.

## Build

```bash
export NDK_CC=/path/to/ndk/toolchains/llvm/prebuilt/<host>/bin/aarch64-linux-android35-clang
bash build-payload.sh
# -> build/o3p.bin      (payload executable)
# -> build/libo3p.so    (payload + four KernelSU-family LKMs + table/trailer)
```

`mk_payload.py` writes a v2 container: the payload, four LKMs — KernelSU v3.3.1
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
   containing a forged `k_itimer` RB-tree node.
4. **Write primitive**: the reap (`release_task` → `posix_cpu_timers_exit` →
   `cleanup_timerqueue` → `timerqueue_del` → `rb_erase`) writes the forged
   node's `__rb_parent_color` into an arbitrary target address. The payload
   uses it to clear `selinux_state.enforcing` (stage 0, an unaligned zero at
   `selinux_state-7`) and to rewrite `task_struct.cred` (stage 1).
5. **Fake cred** (`stage 1`): a perf ring page (kernel VA leaked via kretprobe)
   holds a fake `struct cred` with uid/euid/fsuid=0, full caps, and the
   original SELinux blob pointer.
6. **KernelSU LKM (adaptive)**: before loading, the payload scans `/data/app`
   for the installed manager — `me.weishu.kernelsu` (KernelSU, tag 1),
   `com.rifsxd.ksunext` (KernelSU-Next, tag 2), `com.sukisu.nova`
   (SukiSU-Nova, tag 4) or `com.sukisu.ultra` (legacy SukiSU-Ultra, tag 3) —
   and picks that LKM from the embedded blob (`O3P_KSU_FORK` overrides). If
   both SukiSU managers are installed Nova wins; the legacy Ultra and Nova
   managers/LKMs use different kernel UAPI versions (5 vs 6) and cannot be
   mixed. It then resolves the LKM's undefined symbols at
   runtime via `/proc/kallsyms` (temporarily lowering `kptr_restrict`, then
   restoring it); `O3P_RELINK_ONLY=1` falls back to the 248-symbol union +
   address+slide. With the v3 default the module is loaded **unmodified** (no
   init patch): `policycap` stays clean, so KernelSU's own `setenforce(1)` is
   harmless (`O3P_CODEPATCH=1` restores the legacy patch). It writes
   `/data/local/tmp/o3p_ksu.ko` and `insmod`s it from a forked `/system/bin/sh`.
   On analyzed O1 kernels the app enables `O3P_O1_SHADOW=1`: the payload first
   neutralises the LKM's `sys_enter` tracepoint registration, loads the LKM, then
   loads the shadow shim, which redirects `invoke_syscall` through a private
   copy of the syscall table and registers KernelSU's handler when that table
   is live — see `docs/O1_KERNELSU_SHADOW.md`.
7. **rootd**: forks a detached root daemon; the parent execs the payload with
   `--rootd`, which listens on the abstract unix socket `@o3p_rootd` and only
   accepts peers with uid 0 or 2000 (SO_PEERCRED). Clients: `--shell "<cmd>"`.

## Environment switches

All are optional; production usage (the APK or `--shell`) should leave them
unset.

| variable | value | effect |
|---|---|---|
| `O3P_SELDIRTY` | `1` | legacy stage-0 write: 8 bytes at `selinux_state` (dirties `policycap[]`, ends Permissive, network breaks once Enforcing returns). v3 default is the clean unaligned zero at `selinux_state-7`. |
| `O3P_CODEPATCH` | `1` | legacy KernelSU init patch (`mov w0,#1` → `#0`); v3 default loads the LKM unmodified. |
| `O3P_NOSEL` | `1` | skip stage 0 (SELinux) entirely — debugging only. |
| `O3P_NOKSU` | `1` | skip the KernelSU blob load. The legacy O1 fallback sets it for loose kernels or when the shadow shim asset is missing; in that mode root comes only from `@o3p_rootd`. |
| `O3P_SELINUX_PROFILE` | `o1` | request the O1 profile explicitly (the payload also auto-detects O1 kernels from `uname`). It no longer forces one address: the payload picks the legacy or current O1 `selinux_state` constant from the kernel release string. |
| `O3P_O1_SHADOW` | `1` | O1 shadow mode (the app enables it automatically on analyzed O1 kernels): before `insmod` the payload NOPs the stock tiann LKM's `sys_enter` tracepoint registration, loads the LKM, then loads the shadow shim, which registers KernelSU's handler only after the shadow syscall table is live. The real `sys_call_table` is never written. |
| `O3P_SHADOW_KO` | path | shadow shim module path (default `/data/local/tmp/o3ksu_shadow.ko`; the app stages it from its assets). |
| `O3P_O1_SHADOW_UID` | uid | KernelSU manager uid (auto-detected from known manager dirs; the app passes it too). |
| `O3P_RELINK_ONLY` | `1` | bypass `/proc/kallsyms`; relink with the embedded 248-symbol table + slide. |
| `O3P_KSU_FORK` | `tiann` / `next` / `sukisu` / `sukisu-nova`\|`nova` | force one embedded LKM instead of manager-based selection (`sukisu` = legacy Ultra, `sukisu-nova`/`nova` = SukiSU-Nova). |
| `O3P_CUSTOM_KO` | path | load this user-supplied `.ko` instead of the embedded blob (v3.1). The payload validates it first (ELF64 AArch64 `ET_REL`, `.modinfo` `name=kernelsu`, same kernel series); an unreadable/rejected file or a failed `insmod` falls back to the embedded adaptive LKM automatically. |
| `O3P_D3` | `1` | lab demo of the three-timerqueue single reap (D); no KernelSU, shell domain only. |
| `O3P_D3V3` | `1` | **unsafe**: single-reap cred+enforcing+no-op experiment (v3a–v3c); panics on this kernel. |
| `O3P_SDLOG` | `1` | mirror progress to `/sdcard/o3p_sd.log` (debugging; FUSE writes may be lost on panic). |
| `O3P_SIDFORGE` | `1` | **abandoned**: forge `cred_security_struct.sid=1`; yields `unlabeled` and KernelSU `hook_file_open` oops. |

## Files

| file | role |
|---|---|
| `o3p.c` | complete payload (≈55 KB of C; generated from the t32/t34 lineage) |
| `ksu/ksu_symtab.h` | union of 248 KernelSU symbols (upstream forks) → vmlinux addresses; used by the relink fallback |
| `ksu/mksymtab.py` | regenerate `ksu_symtab.h` from `vmlinux.elf` (+ env `VMLINUX`) |
| `ksu/relink_ksu.py` | offline relinker, reference for the runtime `ksu_patch` |
| `mk_payload.py` | pack payload + four LKMs + tag table/trailer → `libo3p.so` |
| `shadow/o3ksu_shadow.c` | O1 shadow syscall-table shim (GPL-2.0): copies the 469-entry `sys_call_table` into module memory, kprobes `invoke_syscall` to swap in the shadow table, and registers KernelSU's `sys_enter` handler after the table is live. |
| `shadow/o3ksu_shadow.ko` | prebuilt shim for `android17-6.18` (19,288 B); the payload loads it in shadow mode. |
| `shadow/Makefile`, `shadow/README.md` | shim build recipe and integration notes. |
| `lkm/lkm-aarch64-…kernelsu.ko` | official KernelSU v3.3.1 LKM for `android17-6.18` (GPL-3.0) |
| `lkm/aarch64-next-…kernelsu.ko` | official KernelSU-Next v3.4.2 LKM for `android17-6.18` (GPL-3.0) |
| `lkm/sukisu-aarch64-…ko` | official SukiSU-Ultra v4.2.1-r2 LKM for `android17-6.18` (GPL-3.0; legacy/frozen, UAPI 5) |
| `lkm/sukisu-nova-aarch64-…ko` | official SukiSU-Nova v3.0.0 LKM for `android17-6.18` (GPL-3.0, 619,984 B, sha256 `823a82a7…`, UAPI 6; static-check only) |
| `legacy/t32.c`, `legacy/t34.c`, `legacy/mk_o3p.py` | earlier exploit revisions; `mk_o3p.py` shows how `o3p.c` was derived from `t34.c` |

## Notes

- The payload is **device/profile specific**: offsets and static addresses are
  compiled for `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` on
  yingtian/lhasa. See `docs/ARCHITECTURE.md` for the constants and how to
  re-derive them for another kernel.
- The v3 default is an unaligned zero at `selinux_state-7`: it clears
  `enforcing` (and the adjacent lock's pending/tail bytes), so
  `initialized`/`policycap[]` stay intact and re-enabling
  Enforcing is safe; the app therefore ships no recovery guard. Only the legacy
  `O3P_SELDIRTY=1` path corrupts `policycap[]` (bytes 2..7) and can break the
  network once Enforcing returns; see `docs/SECURITY.md`.
- The binary changed in v3.3.7.3 (`libo3p.so` 2,128,828 B, sha256
  `ef58160220b194c49c2edaa858fb4a3d6b213d1a7bfb8fb8ae0a57d4663c3944`;
  `o3p.bin` 90,104 B, sha256 `7cd3bb5c…`): it adds the fourth LKM
  (SukiSU-Nova, tag 4) and the `com.sukisu.nova` detection/selection order.
  The v3.3.7.2 payload was `libo3p.so` 1,508,628 B (`sha256 7dbef710…`) /
  `o3p.bin` 89,912 B and introduced the O1 shadow-shim integration. The
  payload still carries both O1 `selinux_state` constants (legacy
  `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` ->
  `0xffffffc082958630`, current OS4.0.5.0 / OS4.0.6.0
  `6.18.21-android17-5-g284297031c53-abogki553682993-4k` ->
  `0xffffffc082959630`, selected from `uname`) and the O1 shadow syscall-table
  integration. In shadow mode the payload first patches the embedded tiann
  v3.3.1 LKM so its `tracepoint_probe_register_prio` call is a NOP (`KSU_TP_NOP
  n=1`), loads the LKM, then loads the shim: the shim copies the 469-entry
  table into module memory, points the dispatcher slot at KernelSU's
  dispatcher, kprobes `invoke_syscall` to swap in the shadow table, and only
  then registers KernelSU's `sys_enter` handler through
  `tracepoint_probe_register_prio(..., INT_MIN)`. The real `sys_call_table` is
  never written, so the EL2 stage-2 read-only page is not an obstacle. If the
  shim cannot be installed the payload unloads the LKM again
  (`delete_module("kernelsu")`), so the device never stays in the `-ENOSYS`
  state; the legacy skip-KSU fallback (loose kernels or a missing shim asset)
  still provides uid 0 through `@o3p_rootd`. SELinux returns to Enforcing after
  the LKM's late-load `setenforce(true)`, and the manager fd comes from
  KernelSU's native `ksu_install_fd` path. See `docs/TESTING_O1.md` and
  `docs/O1_KERNELSU_SHADOW.md`.
