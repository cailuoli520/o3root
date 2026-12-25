# Architecture

> Chinese primary: [`ARCHITECTURE.md`](ARCHITECTURE.md). If the two versions differ, the Chinese primary document is authoritative.

This document describes the exploit chains and the Android/KernelSU packaging
baseline as of **v4.4.4** (versionCode `40404`). Everything here is specific to
the target profiles below; see [Kernel profile](#kernel-profile) for the
constants and porting steps.

- **Default CVE-2026-98260 chain & reclaim v2**: frozen since v3.3.7.4 (`8/10` on
  `yingtian`); O1 dual-constant selection and shadow mode follow the same core
  design. Automatically disabled with no silent fallback on HyperOS Beta kernel
  `gc3cd730ba182` (upstream fix applied).
- **Optional Wacom HID UAF chain (`v4.2.0+`; Beta extended in `v4.4.3`)**:
  supports legacy O3 `yingtian` (default OFF) and HyperOS `OS4.0.100.1` Beta
  kernel `gc3cd730ba182` (sole feasible path via `o3w` `36,792 B` `O3B_PROFILE`
  with `O3W_ALLOW_UNVERIFIED=1`; locally hardware-tested on `yingtian` beta,
  static-only on `lhasa` beta); ignores custom `.ko` when enabled; explicitly
  disabled in O1 shadow mode since v4.3.3.
- **Status companion (`o3selhide.ko`)**: updated in v4.4.3 (`262,304 B / 7a98a707…`,
  adding `selinux_inode_setxattr` label normalization kretprobe on top of v4.3.2
  `enable_lsp` + `system_server/self` single-bit `execmem` clear); app-side
  user-visible toggle and boundary dialog live in `CompanionPolicy` + `CompanionWarning`.
- **App architecture (`v4.3.3–v4.4.4`)**: `KernelPolicy` joint kernel/chain gate, synchronized single-source `RunStatus`, process-wide `PayloadCoordinator` preserving execution/logs/`logFilter` across Activity recreation and deduplicating status lines, probe-based `AssetStore`, lock-guarded `LogStore` / on-demand `LogWriter`, `CustomKoStore`, `CompanionPolicy` / `CompanionWarning`, async `DiagnosticsTask`, `ClickSupportedDevices` popup, symmetric dual-chain & Beta header badges, tablet landscape 42/58 two-column UI + portrait `640dp` max-width centering with `WindowInsets`, and bundled `tiann/KernelSU` reverted to `v3.3.1 (32680)` (see [App packaging](#app-packaging)).

## Target profile

| item | value |
|---|---|
| device | Xiaomi `yingtian` (Pad 9 Pro Max, M367FC); `lhasa` (Xiaomi 18 Fold) shares the same kernel |
| firmware | Legacy O3: HyperOS `OS4.0.16.0`–`4.0.21.0.XBMCNXM` (yingtian) / `OS4.0.26.0.XPNCNXM` (lhasa); Beta: HyperOS `OS4.0.100.1` (Android 17) |
| kernel | Legacy O3: `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`; Beta: `6.18.21-android17-5-gc3cd730ba182-abogki587179908-4k` (arm64, 4 KB pages) |
| bootloader | locked, verified boot green |
| entry point | Shizuku server in **shell mode** (`uid=2000`, `u:r:shell:s0`), driven by the app |

The kernel image hashes to
`cde87cd70206f21db4359aa1148f5f68e693ffefb11108dffde99c07c8c5ad88`
(identical on both firmwares). See [`../history/exploration/OTA_4.0.16_KERNEL_REPORT.md`](../history/exploration/OTA_4.0.16_KERNEL_REPORT.md).

## Vulnerability: CVE-2026-98260

Missing upstream fix `acb03d388181` ("exec: Cleanup POSIX timers right after
de_thread()"). In this kernel the POSIX-timer cleanup in `begin_new_exec()`
still happens **after** `exec_task_namespaces()` instead of right after
`de_thread()`.

Trigger:

1. A **non-leader** thread `B` creates a `CLOCK_THREAD_CPUTIME_ID` POSIX timer
   (`timer_create` + `timer_settime`).
2. `B` calls `execve()`; `de_thread()` swaps the PIDs (`exchange_tids`) and
   releases the old leader, then the timer is unhashed while its RB node stays
   linked in the (now stale) `timerqueue`.
3. The exec path is interrupted before `exit_itimers()`/`posix_cpu_timers_exit()`
   completes, so the `k_itimer` is freed (`kfree_rcu`) but the node remains.
4. The parent catches `B` as a zombie (`waitid(P_PID, ..., WEXITED|WNOWAIT)`)
   and reclaims the freed order-1 slab page with user-controlled content.
5. Reaping the zombie (`release_task` → `posix_cpu_timers_exit` →
   `cleanup_timerqueue` → `timerqueue_del` → `rb_erase`) performs the second
   `timerqueue_del` on a node inside the reclaimed page.

### Reclaim v2 and SAFE_ABORT (v3.3.7.4)

v3.3.7.4 introduced this configuration; v4.0.0.0, v4.0.1, v4.1.0, v4.1.1,
v4.1.2 and v4.2.0 ship the reclaim engine unchanged (v4.0.1 added only the
companion staging, v4.1.0 the O1 fork plumbing, v4.1.1 only the companion
asset, v4.1.2 only the O1 app-side picker and v4.2.0 adds the optional wacom
chain as a separate payload branch) and the
success-rate optimisation stays **frozen** after SLUB
analysis showed the remaining misses are allocator page retention
(`cpu_partial`/`min_partial`), not the reclaim engine — see "v4.0.0.0 —
identity/packaging release" and "v4.1.0 — O1 module modes…" below.

Through v3.3.7.3 the reclaim was a single spray/settle pass and an unverified
reap could hit the broken timer tree and panic. v3.3.7.4 changes both halves:

- **Multi-round engine:** `O3P_ROUNDS` (default 32) rounds × `O3P_ROUNDMS`
  (default 80 ms) with `O3P_CHURN_ROUND` (default 1500) per round; the default
  engine remains the socket-pair skb spray and the zombie is held throughout.
- **Pipe engine:** `O3P_RECLAIM=1` (with `O3P_PIPES=1024`, two pages per pipe per
  round) covers whole 8 KiB pages. When the forged node lies outside the skb
  window the payload prints `BAD_OFFSET_REPAIR ... -> pipe coverage` and
  switches that attempt to the pipe engine instead of aborting.
- **SAFE_ABORT:** the payload only reaps a task whose timer tree it can prove it
  owns. Otherwise it prints `SAFE_ABORT reason=… zombie=1 reboot_required=1`,
  writes `/data/local/tmp/o3p_safe_abort`, and leaves the zombie in place until
  reboot (never `release_task()` on an unowned tree). `O3P_LEGACY_REAP=1`
  restores the old unsafe behaviour for debugging; `QUEUE_EMPTY` race variants
  are retried safely (benign reap). The app treats the marker as a
  reboot-required stop: button `重启设备后重试`, runs blocked until the
  `boot_id` changes.
- This is a safety barrier, not a failure-free guarantee: if the holding
  payload is killed before the controlled reboot, init's `wait4` can still hit
  the broken timer tree and panic. The trace-probe lifetime was fixed so
  `free_slab` statistics are accurate.

## Write primitive

`rb_erase()` case "left child exists, right child does not":

```
ldr  x9, [x0]        ; pc = node->__rb_parent_color
ands x8, x9, #-4     ; parent = pc & ~3
str  x9, [x10]       ; *(node->rb_left) = pc        <-- arbitrary 8-byte write
...
ldr  x9, [x8, #0x10] ; dereference parent->rb_left
```

The forged node gives:

- `[N]      = V`  (the value to write)
- `[N+0x08] = 0`  (no right child → case above)
- `[N+0x10] = S`  (the target address)

Constraints:

- `parent = V & ~3` is dereferenced. To stay alive, `V` must be `0` (parent 0 →
  early return) or a readable address under our control (e.g. the perf page VA).
  Therefore the primitive can write **0** or **a pointer into a controlled page
  safely** — not an arbitrary constant such as `0x100`.
- The first erase also updates `rb_next`/`head->rb_leftmost`; `[N+8] = 0` and
  `[N+0x10] = S` make the second deletion land on the fake node with a
  tolerable `WARN` (requires `panic_on_warn=0`).

## Two stages

The payload repeats the whole UAF/reclaim cycle per stage (`g_ntg = 2`):

### Stage 0 — SELinux state

- v3 default (two-reap): `S = SELINUX_STATE_STATIC + slide - 7`, value `0` —
  an 8-byte unaligned zero that clears `enforcing` (and the adjacent
  `notif_lock` pending/tail bytes) while keeping `initialized`/`policycap[]`
  intact (observed `state=0x0100000101010100`).
- Legacy `O3P_SELDIRTY=1` keeps the old dirty write (`S = ...`,
  `V = fakekva | 0x100`), which also zeroes `enforcing` but leaves address
  garbage in `policycap[]` — inert while Permissive, breaks socket checks once
  Enforcing returns.

### Stage 1 — credentials

- `S = task_struct.cred (PTASK + 0x908)`, `V = perf_page_va`
- the perf page contains a fake `struct cred`: uid/gid/euid/fsuid = 0, full
  caps (`0x1ffffffffff`), `security` = the process's original SELinux blob
  (keeping `u:r:shell:s0`), valid `user_ns`, `group_info`, `ucounts`.
- After the reap, the payload repairs the page (`repair_fake_cred`) and becomes
  root with full capabilities.

`real_cred` (0x900) is **not** replaced. Any in-process `commit_creds()` would
BUG (`task->cred != task->real_cred`), which is why the module is loaded by a
**forked `sh`** running `insmod` (a fresh exec gives consistent creds) instead
of `finit_module` in-process.

## KASLR slide

A kretprobe on `__arm64_sys_getpid` reads the parent's `task_struct.cred`
pointer; from the cred it reads `user_ns`, and:

```
slide = leaked_user_ns - 0xffffffc0826d10d8   (INIT_USER_NS_STATIC)
```

The slide is validated against the alignment of kernel VAs and reused for all
static addresses, including the embedded KernelSU LKM.

## KernelSU loading

1. Four prebuilt LKMs ride after the payload in one v2 container (per-entry
   table + `O3KSKM02`/count trailer; the legacy single-LKM `O3KSKO01` trailer
   is still read): KernelSU v3.3.1 (375,328 B, tag 1), KernelSU-Next v3.4.2
   (473,552 B, tag 2), legacy SukiSU-Ultra v4.2.1-r2 (569,752 B, tag 3) and
   **SukiSU-Nova v3.0.0** (619,984 B, tag 4, sha256 `823a82a7…`). SukiSU
   upstream was renamed to SukiSU-Nova in 2026-11; the Nova manager package is
   `com.sukisu.nova` (manager versionCode 30000) and its kernel UAPI version is
   6, versus 5 for the legacy Ultra build. The Nova manager only enables full
   features/module install when the LKM's UAPI version matches, so each LKM is
   compatible only with its own manager generation. Before loading, the payload
   scans `/data/app` in the order tiann → KernelSU-Next → `com.sukisu.nova` →
   `com.sukisu.ultra` (`me.weishu.kernelsu` → 1, `com.rifsxd.ksunext` → 2,
   `com.sukisu.nova` → 4, `com.sukisu.ultra` → 3); when both SukiSU managers
   are installed Nova wins. `O3P_KSU_FORK` overrides the choice (`tiann` /
   `next` / `sukisu` / `sukisu-nova`|`nova`); spoofed or non-standard manager
   package names are not auto-detected and need that override. The app performs
   the same probe (including `com.sukisu.nova`) and passes the fork to the
   payload. The Nova LKM is additionally a **static-check only** candidate: its
   259 undefined symbols all resolve in the three `6.18.21` kernel symbol tables
   (`missing=0`) and its vermagic flags match `6.18.32`, but it has not been
   loaded on hardware.
2. Primary path — **runtime kallsyms resolution**: `kallsyms_patch()` walks the
   LKM's `.symtab`, collects every undefined symbol name, saves and zeroes
   `/proc/sys/kernel/kptr_restrict`, resolves each name through
   `/proc/kallsyms`, and rewrites the symbol to `SHN_ABS` with the runtime
   address. The old `kptr_restrict` value is always restored before loading.
   This removes the build-time dependency on `vmlinux.elf`; the measured runs
   resolved 225 (tiann), 227 (KernelSU-Next) and 245 (SukiSU) undefined
   symbols with zero misses.
3. Fallback path — **offline relink table**: `O3P_RELINK_ONLY=1` (or a
   kallsyms miss) uses the embedded union of 248 KernelSU symbols from the
   upstream forks and rewrites each undefined symbol to `vmlinux_addr + slide`.
   It also bypasses module symbol-namespace checks, `TRIM_UNUSED_KSYMS`
   exports, protected symbols and CRCs.
4. **Legacy only (`O3P_CODEPATCH=1`)**: one instruction is patched. The loader
   parses `.rela.init.text`, finds the relocation whose symbol is `setenforce`,
   and rewrites the 4 bytes at `r_offset - 4` (`mov w0,#1` → `mov w0,#0`;
   section-relative `.init.text+0x144` for tiann/KernelSU-Next and `+0x178` for
   SukiSU — the log prints absolute file offsets 0x22144 / 0x37144 / 0x3e178
   for these builds). A unique-scan fallback covers LKMs whose relocations cannot
   be resolved. The v3 default skips this entirely, so KernelSU's own
   `setenforce(1)` runs and is safe (clean `policycap`).
   (Patching the `bl setenforce` call site instead is not possible: the CALL26
   relocation rewrites those 4 bytes at load time, causing an undefined
   instruction / module stuck in `coming`.)
5. Write the (legacy: patched; v3: unmodified) LKM to `/data/local/tmp/o3p_ksu.ko`, then
   `fork()` + `exec("/system/bin/sh","-c","insmod ...")`, wait, and verify
   `/proc/modules` contains `kernelsu`.

Validated on `6.18.21` with three manager images (only KernelSU v3.3.1, only
KernelSU-Next v3.4.2, only SukiSU v4.2.1-r2 installed): in each cold boot the
app detected the manager, the blob yielded the matching LKM (the file written to
`/data/local/tmp/o3p_ksu.ko` was 375,328 / 473,552 / 569,752 bytes), the module
ended `Live` with SELinux still Permissive (v2.x era) and Wi-Fi working, and
the matching manager was brought to the foreground.

### v3 default (two-reap, no init patch)

Since 3.0 the exploit uses two independent reaps (one for `selinux_state-7`,
one for `task_cred`) and loads KernelSU with the runtime kallsyms loader and
**no init patch**. `policycap` stays clean, so KernelSU's own `setenforce(1)`
is harmless: the device ends in Enforcing with working Wi-Fi and the manager
opens. `KSU_CODEPATCH skip` is the expected log line; `O3P_CODEPATCH=1`
restores the legacy patch.

### v3.1 — user-supplied LKM

The app can load a `.ko` chosen by the operator instead of the embedded blob:

1. `Main` opens a document picker (`ACTION_OPEN_DOCUMENT`, any MIME type),
   reads up to 8 MB, and `CustomKo.validate()` parses the ELF header and
   `.modinfo`: 64-bit little-endian AArch64 `ET_REL`, `name=kernelsu`, and a
   `vermagic` kernel series equal to `System.getProperty("os.version")`
   (6.18). A different series is a hard failure; a different 6.18.x build is a
   warning (the shipped LKMs are built for 6.18.32 and run on 6.18.21).
2. On failure the app shows a dialog with "退回自适应" (clear the selection,
   recommended), "仍然尝试" (force, still re-checked by the payload) and
   "取消". A warning is accepted with a note in the log.
3. `PayloadRunner` writes the bytes to
   `/sdcard/Android/data/o3.st.root1/files/custom-ko.ko`; the Shizuku shell
   copies that to `/data/local/tmp/o3p_custom_<millis>.ko` (stdin-pipe fallback
   when the external copy is unreadable) and exports `O3P_CUSTOM_KO`.
4. `ksu_load()` reads the file, repeats `ko_validate()` and, if it is accepted,
   runs the normal relink/`insmod` path. If the file is unreadable, rejected,
   or the module does not appear in `/proc/modules`, it logs `CUSTOM_KO
   fallback` and loads the embedded adaptive LKM instead.

Since v3.1.1 the selection is persisted: `Main` writes the bytes to
`<files>/custom-ko.ko` and a two-line `<files>/custom-ko.meta` (force flag and
display name), restores them in `onCreate`, deletes a file that no longer
validates (unless it was forced), and clears both on a long press of the row
(`LongClearKo`). A `.ko` left selected is executed again on the next run.

The module name must stay `kernelsu` (all three forks use it). The check is
about compatibility, not a security boundary — see [`../guides/SECURITY.en.md`](../guides/SECURITY.en.md).

### v3.2 — log box and the beta root console

`Main` calls `logView.setTextIsSelectable(true)` and adds a 复制 link
(`ClickCopyLog`) that copies the whole accumulated log to the clipboard;
`scrollBottomNow()` only auto-scrolls while the reader is within about one
screen of the bottom, so reading older output is not interrupted.

The test build (`BETA=1`) compiles a terminal and hides its entry behind a long
press of the version row (`ConsoleEntry` -> `ConsoleGate.start` via reflection,
so the stable build never links the gate). `ConsoleGate` runs three
non-skippable dialogs — a non-cancelable risk dialog, a checkbox dialog, and a
dialog that only enables its button when the text is exactly
`I ACCEPT ROOT RISK` — then passes a one-shot token in the intent;
`ConsoleActivity` finishes immediately without it. `ConsoleTask` sends each
command through `PayloadRunner.newProcess` (Shizuku shell, uid 2000):
`o3p --shell <cmd>` reaches `@o3p_rootd` (which accepts uid 0/2000), and the
output plus `__EXIT=<n>` comes back; the activity strips the marker and shows
`[exit n]`. The console therefore requires a successful payload run earlier in
the same boot and opens no new privilege path — it is a thin client of rootd.
The stable build contains no console classes and its manifest has no
`ConsoleActivity`.

### v3.3 / v3.3.6 — O1 (XRING) kernel generations

`dijun`, `jinghu` and `violin` (Xiaomi's O1 SoC) now have **two kernel
generations**:

| generation | release string | image | `selinux_state` | status |
|---|---|---|---|---|
| legacy OS4.0.0.x | `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` | 42,936,832 B, `sha256 0d9917ca…` | `0xffffffc082958630` | rootd path community-tested once (`jinghu` / OS4.0.0.16); shadow mode not hardware-tested |
| current OS4.0.5.0 / OS4.0.6.0 | `6.18.21-android17-5-g284297031c53-abogki553682993-4k` | 42,940,928 B, `sha256 1a971c83…` | `0xffffffc082959630` | shadow mode community-tested once (`jinghu` / OS4.0.5.0, 2026-11-15); rootd path not hardware-tested; maintainer has not repeated it |

The legacy image was compared with the yingtian image used by v3.0–v3.2: BTF
layouts (`task_struct`, `cred`, `k_itimer`, `selinux_state`), the config (only
`CONFIG_DPM_WATCHDOG` differs), and the 128-call `begin_new_exec` order (the
POSIX-timer cleanup still happens after `exec_task_namespaces`, so the
CVE-2026-98260 fix `acb03d388181` from 6.18.54+ is absent) are identical.
`init_user_ns` is at the same address; only `selinux_state` moved one page down.
The current image was statically compared with the legacy one on 2026-11-14:
the exploit-relevant layout is unchanged apart from the `selinux_state` offset
(one page up, equal to yingtian's address), and `init_user_ns` is still the
same.

The payload selects the base at runtime: `selinux_state_static()` first honours
`O3P_SELINUX_PROFILE` (the app exports `o1` for any recognised O1 device), then
falls back to `uname().release`. In v3.3.6 it carries both constants —
`SELINUX_STATE_O1_LEGACY_STATIC` (`0xffffffc082958630`) and
`SELINUX_STATE_O1_CURRENT_STATIC` (`0xffffffc082959630`) — picks the legacy one
when the release contains `g1d099fcb35e0` or `abogki538445360`, the current one
when it contains `g284297031c53` or `abogki553682993`, and the current one for
an unknown O1 build reached through the app's relaxed gate. (In v3.3/v3.3.5
`O3P_SELINUX_PROFILE=o1` forced the legacy constant; that is exactly why
v3.3.5 failed on OS4.0.5.0 / OS4.0.6.0 — the stale address lands inside
`selinux_avc` instead of clearing `enforcing`.) It prints
`SELINUX_PROFILE kernel=… base=0x… src=env|uname`. The slide is still derived
from `init_user_ns`, so no other constant changes. `Main.checkFirmware()`
accepts the three codenames with either analysed O1 kernel (experimental path,
`O1_KERNELS[]`) or with any `6.18.21-android17…-4k` kernel in the series
(relaxed path: no per-build comparison, and the UI shows a stronger warning).
Kernels outside the series still hit the normal gate.

The legacy generation has one community report (`jinghu` / OS4.0.0.16, two
clean boots with `uid=0` + `@o3p_rootd`); the maintainer has not independently
verified it. The current generation has one community shadow run (2026-11-15,
`jinghu` / OS4.0.5.0: SELinux Enforcing, KernelSU manager shows the LKM
working); the rootd path has not been run there and the maintainer has not
repeated it. The main open
risks are the older `posix_cpu_timer_del` (O1 uses `__rcu_read_lock` +
`pid_task` + `__lock_task_sighand`, yingtian uses `timer_lock_sighand`), which
can change UAF timing, and the fact that the KernelSU LKM route could not land
before v3.3.7.2 (`v3.3.4-o1-test` showed its `sys_call_table` patch cannot land
under the EL2 hypervisor), so v3.3.5 skipped it (`O3P_NOKSU=1`); v3.3.7.2's
shadow mode supersedes that on the two analysed kernels while keeping rootd as
the fallback. [`../guides/TESTING_O1.en.md`](../guides/TESTING_O1.en.md) is the tester guide.

### v3.3.7.2 — O1 KernelSU shadow syscall table

On the two analysed O1 kernels v3.3.7.2 loads the tiann KernelSU LKM again,
without ever writing the real `sys_call_table` page. The sequence is built to
avoid any window in which KSU's host syscall handler is registered while
`sys_call_table` is still the stock one (the v3.3.5 failure: the dispatcher slot
stays `__arm64_sys_ni_syscall`, so every syscall returns `-ENOSYS` until
reboot):

1. `o3_shadow_prepare()` (before the LKM load) resolves `sys_call_table`,
   `invoke_syscall`, `__arm64_sys_setresuid`, `__tracepoint_sys_enter`,
   `tracepoint_probe_register_prio` and `tracepoint_probe_unregister`, fills
   the cfg block, and stages the shim from `O3P_SHADOW_KO` (default
   `/data/local/tmp/o3ksu_shadow.ko`).
2. `ksu_try_load()` neutralises two `CALL26` sites in the in-memory copy of the
   stock tiann v3.3.1 LKM — its deferred registration (`CALL26` at
   `.init.text+0x420` -> `mov w0,#0` with the relocation cleared) and its own
   late-load `setenforce(true)` (`+0x148`) — and insmods it. Markers:
   `KSU_TP_NOP n=1 off=0x…`, `KSU_SE_NOP n=1 off=0x…`, then `KSU_MODULE LIVE`.
3. `o3_shadow_install()` resolves `ksu_syscall_dispatcher`, `ksu_dispatcher_nr`,
   `ksu_install_fd`, `ksu_patch_text` and `ksu_sys_enter_handler`, writes the
   cfg and `finit_module`s the shim. The shim copies the 469-entry
   `sys_call_table` into its `.bss`, puts KSU's dispatcher into the
   `ksu_dispatcher_nr` slot of that copy, redirects `invoke_syscall` to the
   copy through a kprobe, and only then registers KSU's static `sys_enter`
   handler with `tracepoint_probe_register_prio(…, INT_MIN)`. It also mirrors
   KSU's `ksu_patch_text` table writes into the shadow copy and, if
   `O3_FLAG_INSTALL_FD` is set, delivers the manager fd through a
   `__arm64_sys_setresuid` kprobe. Markers: `O3SHADOW_PREP got=6`,
   `O3SHADOW_SYM got=5`, `O3SHADOW_LOAD rc=0`, followed by the manager opening
   and the payload's `SELINUX_RESTORE` returning SELinux to Enforcing.
4. On any shim failure the payload calls `delete_module("kernelsu")`
   (`O3SHADOW_ROLLBACK delete_module rc=… errno=…`) and continues on the
   v3.3.5 rootd-only path — a clean fallback, no `-ENOSYS` window.

The cfg block (v3, `struct o3_shadow_cfg`, 0x78 bytes) is documented in
[`O1_KERNELSU_SHADOW.en.md`](O1_KERNELSU_SHADOW.en.md); it is tiann-v3.3.1-specific (symbol set and KSU's
`ksu_patch_text` behaviour) — Traditional mode keeps using that pair, while
the experimental Adaptive mode and custom `.ko` modules must satisfy the same
shim contract (see `O1LkmValidator`). Shadow mode is enabled only for the two
analysed O1 kernel release strings, with `O3P_SELINUX_PROFILE=o1
O3P_O1_SHADOW=1 O3P_O1_SHADOW_UID=<manager uid> O3P_SHADOW_KO=<staged path>`
and `O3P_KSU_FORK=tiann` for Traditional (Adaptive passes the installed-manager
fork); the exact-kernel requirement keeps the LKM offsets valid. **It has one
community run** (2026-11-15, `jinghu` / OS4.0.5.0: SELinux Enforcing, KernelSU
manager shows the LKM working — [`../evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md)); the
maintainer has not repeated it, and the legacy generation, reboot-retest and
manager `su`/module operations remain untested. The rootd path remains the
community-tested-once fallback.

### v3.3.7.3 — SukiSU-Nova LKM (four-fork container)

v3.3.7.3 does not change the exploit, rootd or O1 code paths; it expands the
bundled LKM set to four forks so the app can pair a manager with its matching
kernel module. SukiSU upstream was renamed to SukiSU-Nova and shipped v3.0.0 on
2026-11-15: the manager package is now `com.sukisu.nova` (manager versionCode
30000) and the kernel UAPI version is 6, while the legacy SukiSU-Ultra LKM is
UAPI 5. The Nova manager only enables full features/module installation when
`kernelUAPIVersion == managerUAPIVersion`, so the legacy Ultra LKM is
incompatible with the Nova manager and vice versa — each LKM is paired with its
own manager generation.

- Container tags: 1 KernelSU v3.3.1 (375,328 B), 2 KernelSU-Next v3.4.2
  (473,552 B), 3 legacy SukiSU-Ultra v4.2.1-r2 (569,752 B, frozen) and
  4 SukiSU-Nova v3.0.0 (619,984 B, sha256 `823a82a7…`).
- Detection order: tiann → KernelSU-Next → `com.sukisu.nova` → `com.sukisu.ultra`
  (Nova wins when both SukiSU managers are installed); `O3P_KSU_FORK` overrides
  (`sukisu` = legacy, `sukisu-nova`/`nova` = Nova). The app state probe also
  recognises `com.sukisu.nova`.
- Nova LKM compatibility was checked **statically only**: 259 undefined symbols
  all resolve in the three `6.18.21` kernel symbol tables (`missing=0`); vermagic
  flags match `6.18.32`; not loaded on hardware.
- Artifacts (previous release; superseded by v3.3.7.4): `release/o3root2-v3.3.7.3.apk`
  14,407,252 B, sha256 `069c6d9f…`, versionCode 32; payload `libo3p.so`
  2,128,828 B sha256 `ef581602…`, `o3p.bin` 90,104 B sha256 `7cd3bb5c…`; the
  O1 shadow shim is unchanged. O1 behaviour is unchanged (shadow mode
  tiann-only, rootd fallback). The APK was withdrawn from `release/` when
  v3.3.7.4 shipped and stays in git history at tag `v3.3.7.3`.

### v3.3.7.4 — reclaim v2 + Oxygen Root packaging

v3.3.7.4 replaces the reclaim/teardown stage (see "Reclaim v2 and SAFE_ABORT"
above) and renames the app to **Oxygen Root**; the exploit writes, KASLR slide,
KernelSU loader, O1 shadow flow and rootd protocol are unchanged.

- Payload: `libo3p.so` 2,132,836 B sha256 `9f174f12…`; `o3p.bin` 94,112 B
  sha256 `fb296b0c…`; the O1 shim is unchanged (19,288 B, sha256 `1acab527…`).
- App packaging: `android:label="Oxygen Root"` (display name / launcher / title
  / log header / clipboard label), the log header gains the marketing name +
  codename + Android version line, the support line
  (`适配：O3：Pad 9 Pro Max（yingtian）/18 Fold（lhasa） · O1：Pad 7 Ultra（jinghu）/15S Pro（dijun）/Pad 7S Pro（violin）`) and the
  kernel line. LogBox gains a display-only three-level filter
  (`日志: 全部 / 重要 / 关键`, tap cycles; 复制/导出 keep the full log) and
  `导出日志` opens the system share sheet through the read-only provider
  `o3.st.root1.logs` (`exported=false`, `grantUriPermissions=true`). The
  LogBox auto-scroll pin fix (43e26dc) is included.
- SAFE_ABORT UX: the app sets the button to `重启设备后重试`, warns that the
  reboot may show one abnormal system reboot, and blocks runs until the
  `boot_id` changes; after the reboot it logs `重启后已清除安全中止状态`.
- Artifacts: `release/o3root2-v3.3.7.4.apk` 14,415,444 B, sha256
  `6d36561d3c271838315a4019d7feaf6cb2383791215327a4331c40b0b68e31d0`, versionCode
  33; the previous v3.3.7.3 APK is withdrawn from `release/` (tag `v3.3.7.3`);
  `release/SHA256SUMS.txt` lists v3.3.7.4, v3.3.6, v3.3.5 and v3.3.
- Measured by the maintainer on `yingtian` / OS4.0.21 / kernel
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`: 10 cold boots, 8/10
  root, 2 `SAFE_ABORT` (both `NO_RECLAIM`), 0 panic, 1.9 attempts on average
  (2.12 on success), slowest cycle 81 s including the 55 s boot wait; app
  end-to-end: first boot `SAFE_ABORT` → reboot → KernelSU within 6 s,
  Enforcing, SukiSU Nova manager `LKM / 自定义 / 越狱模式`. The 80 % vs ≥ 90 %
  target gap is open: the victim page never returns to the buddy allocator
  (retention, not spray capacity), and a variant comparison was running.
- O1: behaviourally unchanged (shadow mode tiann-only on the two analysed
  kernels, rootd fallback otherwise); the shared reclaim stage is new, so O1 can
  also produce `SAFE_ABORT` / `BAD_OFFSET_REPAIR` — the 8/10 numbers are
  yingtian-only. Evidence status is unchanged: O1 shadow has one community run
  (`jinghu` / OS4.0.5.0, 2026-11-15), maintainer not verified.

### v4.0.0.0 — identity/packaging release (2026-11-17)

v4.0.0.0 changes no exploit, payload, host-gate or O1 code: it is a
**packaging/identity release**. App-side gates are identical to v3.3.7.4 and the
payload is byte-identical, so the supported-device matrix and risk profile do
not change.

- Icon/identity: new launcher icon — frosted near-white rounded tile with a liquid-oxygen gradient "O" ring (`#CFEFFF → #7CC8F0`), a
  bright azure subscript "2" (`#2AA8E8`) and a white monochrome layer; the app
  palette moves to the same liquid-oxygen scheme (dark UI background `#060B12`,
  light `#F2FAFF`). Label stays `Oxygen Root`, package `o3.st.root1`,
  versionCode 40000 / versionName 4.0.0.0.
- Why the major jump: the accumulated behaviour surface is release-sized (the
  v3.3.7.4 Oxygen Root UI + reclaim v2 + SukiSU-Nova detection + the measured
  8/10 cold-boot result), so the release identity moves to 4.0.0.0.
- Frozen success rate: SLUB analysis showed the remaining `NO_RECLAIM` aborts
  come from the allocator retaining ~20 % of the victim slab pages
  (`cpu_partial`/`min_partial` defaults); longer waits, more rounds, multi-CPU
  churn and a churn refactor were all measured within noise or worse, so no
  code change was adopted. The churn refactor is research-note-only.
- Static compatibility: yingtian — the gate still requires kernel exactly
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`; OS4.0.16 / 4.0.19 /
  4.0.21 all ship the same kernel blob (`sha256 cde87cd7…`), all supported,
  maintainer-tested on 4.0.21. lhasa (OS4.0.26.0) — same kernel blob and
  version string, so the gate passes and every static offset applies; not
  device-tested (unchanged claim). O1 — only the two analysed kernels
  (`g1d099fcb35e0` legacy / `g284297031c53` current) enable shadow mode (needs
  the tiann manager), unchanged from v3.3.7.3/v3.3.7.4; `jinghu` / OS4.0.5.0 has
  one community run (2026-11-15), maintainer not independently verified; any
  other `6.18.21-android17…-4k` kernel on an O1 codename takes the rootd-only
  "loose" profile (no KernelSU, SELinux may stay Permissive, best-effort
  offsets) — documented risk, not a v4 regression. Any other device (OS3 /
  `6.6` kernels) is rejected by the firmware gate.
- Artifacts: `release/o3root2-v4.0.0.0.apk` 14,341,716 B, sha256
  `0068c417d69ca3cd752f1619b6ef185844501c00a28065bf782cc62d3a2bc939`,
  versionCode 40000, tag `v4.0.0.0`; payload `libo3p.so` 2,132,836 B sha256
  `9f174f12…`, `o3p.bin` 94,112 B sha256 `fb296b0c…`; O1 shim 19,288 B sha256
  `1acab527…` (all unchanged from v3.3.7.4). The v3.3.7.4 APK was withdrawn from
  `release/` and stays in git history at tag `v3.3.7.4`; at the time
  `release/SHA256SUMS.txt` listed v4.0.0.0, v3.3.6, v3.3.5 and v3.3 (the
  v3.3.7.4 line was removed with its APK). Later releases added v4.0.1, v4.1.0,
  v4.1.1, v4.1.2 and v4.2.0 to the same file.

### v4.0.1 — status companion LKM (2026-11-17)

v4.0.1 keeps the v4.0.0.0 exploit and adds the first **status companion**: the
app ships `assets/o3selhide.ko` (211,440 B, `sha256 3dcbe41b…`), copies it to
`/data/local/tmp/o3selhide.ko` through the Shizuku shell and exports
`O3P_COMPANION_KO=<path>` plus `O3P_COMPANION_PARAM=min_uid=10000`. The
payload's `companion_load()` calls `finit_module` right after the root proof and
**before** the KernelSU/shadow install. The companion was status-only: it
hooked `sel_open_handle_status` and faked the SELinux status file for app uids,
but did not hide the module or touch Policy writes. The payload was rebuilt for
the staging: `libo3p.so` 2,134,284 B (`sha256 4af538d9…`) / `o3p.bin` 95,560 B
(`sha256 d565ac11…`). The maintainer repeated the cold-boot run on `yingtian` /
OS4.0.21 and measured **8/10**, the same as v3.3.7.4. Artifacts:
`release/o3root2-v4.0.1.apk` 14,444,181 B, `sha256
fc1295996f0219096e90eadeb57f44d3bc81b4e3e4a1dca16e5e74d11244cc1e`,
versionCode 40001, tag `v4.0.1`.

### v4.1.0 — O1 module modes, custom-LKM validator, companion v4 (2026-11-17)

Three changes on top of v4.0.1; the exploit, reclaim engine, `SAFE_ABORT`,
device gates and rootd protocol are unchanged.

- **O1 KernelSU module mode.** On the two analysed O1 kernels the shadow flow
  now offers **Traditional** (default; exactly the v3.3.7.2 design: tiann
  v3.3.1 LKM + `o3ksu_shadow.ko`) and **Adaptive** (experimental: the payload
  receives `O3P_KSU_FORK` for the fork matching the installed manager —
  tiann / KernelSU-Next / SukiSU-Ultra / SukiSU-Nova — instead of the hardcoded
  `tiann`). Enabling Adaptive needs a warning dialog plus an explicit checkbox,
  and the choice is persisted in `SharedPreferences` (`o3root` /
  `o1_adaptive`). The app resolves the manager uid from the selected fork; the
  shim contract and the `O3SHADOW_{PREP,SYM,LOAD,ROLLBACK}` sequence are
  unchanged.
- **O1 custom `.ko`.** While shadow mode is active the O1 `.ko` picker is
  validated by the new pure-Java `O1LkmValidator` instead of being disabled:
  ELF64 little-endian AArch64 `ET_REL`, `.modinfo name=kernelsu`, the five
  required symbols (`ksu_syscall_dispatcher`, `ksu_dispatcher_nr`,
  `ksu_install_fd`, `ksu_sys_enter_handler`, `ksu_patch_text`), `CALL26`
  relocations to `setenforce` and `tracepoint_probe_register_prio`, the
  `ksu_install_fd` magic `0x6fbb3035` and a same-series `vermagic`. The report
  is **OK / WARN / FAIL**; FAIL can still be adopted through the explicit
  forced-try path (`customKoForced`). `PayloadRunner` stages it via
  `O3P_CUSTOM_KO` and the payload re-validates before load (`ko_validate()`).
- **Status companion v4.** `payload/companion/o3selhide.c` gains `hide_self`
  (default 1: `kobject_del(&THIS_MODULE->mkobj.kobj)` +
  `list_del_init(&THIS_MODULE->list)`, so the module disappears from
  `/proc/modules` and `/sys/module`) and `filter_ksu` (default 1: kprobes the
  `blr x8` write-op call site in `selinux_transaction_write`, redirects
  `sel_write_context`/`sel_write_access` through a per-CPU dispatcher, and
  returns `-EINVAL` for uid ≥ `min_uid` writes whose buffer contains "ksu").
  The status-page fake is unchanged (still status-only); the module loads
  before KernelSU, so it also works under the official LKM. Companion v4 is
  222,256 B, `sha256 e0413879…`.
- **Verification status.** Maintainer-measured on `yingtian` / OS4.0.21: the
  春秋 Native check-Eros run drops from **8 to 6** flagged items (the
  root-module and SELinux-policy items disappear, `o3selhide` is absent from
  `/proc/modules` and `/sys/module`; the remaining six are unrelated). That is
  a single-device measurement, not an anti-detection guarantee. The Adaptive
  mode and the O1 custom-`.ko` path have **no O1 hardware run**; the Traditional
  O1 flow and the 8/10 cold-boot result are unchanged from v4.0.1.
- **Artifacts:** `release/o3root2-v4.1.0.apk` 14,456,469 B, `sha256
  b21f0fa902190950fd2ce4a3d813833f71fe23678b75b786b03813c8f976f409`,
  versionCode 40100 / versionName `4.1.0`, tag `v4.1.0`; payload `libo3p.so`
  2,134,284 B `sha256 4af538d9…`, `o3p.bin` 95,560 B `sha256 d565ac11…`;
  `assets/o3ksu_shadow.ko` 19,288 B `sha256 1acab527…` (unchanged);
  `assets/o3selhide.ko` 222,256 B `sha256 e0413879…`. `release/SHA256SUMS.txt`
  lists v4.1.0, v4.0.1, v4.0.0.0, v3.3.6, v3.3.5 and v3.3.

### v4.1.1 — SELinux-hide companion access-seqno fix (2026-11-18)

A companion-only patch on v4.1.0; the app, payload, LKM container, shadow shim,
device gates and rootd protocol are unchanged (payload `libo3p.so` 2,134,284 B
`sha256 4af538d9…`, `o3p.bin` 95,560 B `sha256 d565ac11…`; reclaim /
`SAFE_ABORT` configuration frozen). The SELinux status companion
(`assets/o3selhide.ko`, 224,496 B, `sha256 4c6eb682…`) now also rewrites the
`seqno` field of `/sys/fs/selinux/access` `av_decision` responses from the
post-KernelSU-injection policy value (2) back to the clean-boot value (1) for
app uids (≥ 10000), so the fake status page (version=1, sequence=4,
enforcing=1, policyload=1, deny_unknown=1) and the access responses agree; the
`hide_self` and `filter_ksu` behaviour is unchanged. Root cause: KernelSU's own
SELinux-hide writes to `.rodata` are silently dropped under the XRING EL2
stage-2 protection, and v4.1.0's companion faked only the status page, leaving
`access` seqno 2 against the fake late-load values — 春秋 check-Eros flagged
`status.sequence/policyload、access seqno`. Upstream KernelSU answers access
queries from its pre-injection backup policy (seqno=1); the companion cannot
reach that backup policy, so it rewrites the response token instead (see
[`../research/SELINUX_HIDE.en.md`](../research/SELINUX_HIDE.en.md) §11).

- **Verification status.** Maintainer-measured on `yingtian` /
  OS4.0.21.0.XBMCNXM: with KernelSU + the shipped companion, 春秋
  check-Eros 4.6.3 shows **6** anomaly items — the same count as a clean boot
  with no KernelSU — and the "检测 SELinux Policy" card is gone (7 items before
  the fix). Single-device measurement, not an anti-detection guarantee; the app
  E2E was not re-run because only the companion asset changed (the asset was
  verified byte-identical inside the APK and loaded through the payload path).
- **Artifacts:** `release/o3root2-v4.1.1.apk` 14,456,469 B, `sha256
  8abf0f26a02902a4d7ef5be4b6eccbb07680690d88f60db9c13aa440f92a465b`,
  versionCode 40101 / versionName `4.1.1`, tag `v4.1.1`; companion 224,496 B
  `sha256 4c6eb682…`; `scripts/verify.sh` checks the v4.1.1 packaging and
  `VERIFY_BETA=1` builds the local-only `4.1.1-o1-test` (versionCode 40102).

### v4.1.2 — O1 custom-.ko picker fix (2026-11-21)

An app-only patch over v4.1.1: it removes the stale `pickKo()` interception
left behind by the v3.3.6 O1 shadow staging, so the O1 shadow flow's `.ko`
picker reaches the v4.1.0 `O1LkmValidator` validate / forced-try /
automatic-fallback path instead of answering "custom kernel modules are not
supported"; Traditional mode now also uses the selected module's actual
manager package (`o1ShadowUid`) instead of forcing tiann. The payload,
companion, shadow shim, device gates and rootd protocol are unchanged
(`libo3p.so` 2,134,284 B `sha256 4af538d9…`, `o3p.bin` 95,560 B `sha256
d565ac11…`; companion 224,496 B `sha256 4c6eb682…`). Adaptive and the
custom-`.ko` path remain O1-hardware-unverified. Artifacts:
`release/o3root2-v4.1.2.apk` 14,456,469 B, `sha256
5b6db51f73cfcd49e8f943731c674e87a20dc4eb53bd43e936017706943a62b8`,
versionCode 40102 / versionName `4.1.2`, tag `v4.1.2`; at release time
`scripts/verify.sh` expected versionName `4.1.2` and `VERIFY_BETA=1` built the
local-only `4.2.0-o1-test` (versionCode 40201).

### v4.2.0 — optional wacom HID UAF chain (2026-11-25)

The default chain is unchanged (same source, rebuilt): payload `libo3p.so`
2,135,876 B `sha256 59b396a8…`, `o3p.bin` 97,152 B `sha256 00cea326…`;
companion `o3selhide.ko` 224,496 B `sha256 4c6eb682…` and shadow shim
19,288 B `sha256 1acab527…` are the same binaries. The release adds a
**second, optional, experimental root chain**: the self-developed **wacom
chain** (`payload/o3w/o3w.c`), based on the public HID wacom use-after-free
family / CVE-2026-99491 area — it is **not** a port of the public `exp.c`.
Chain: wacom HID UAF → controlled 8-byte kernel writes → `/proc/filesystems`
arbitrary read (a fake `file_system_type` planted in the uhid anchor, with the
read pointer advanced by rewriting the anchor payload) → current task
`cred`/`real_cred` = `init_cred` → root daemon → kallsyms-relinked KernelSU
LKM. Three helpers accompany it: `fixcred.ko` (repairs the `cred`/`real_cred`
pair from kernel context; the write clobbers two bytes of `real_cred`), and
`fsfix.ko` (restores the temporarily hijacked `file_systems` global to
`sysfs_fs_type`), both loaded with `finit_module`, plus `ksu_relink` (ELF
relink + `finit_module` of the KernelSU blob). The chain uses **no zombie
process and no POSIX timers**, so the default chain's zombie-reap
`timerqueue_del`/`rb_erase` panic failure mode does not exist on this path.
It sets `panic_on_oops=0` and SELinux permissive before triggering, verifies
`/proc/filesystems` is back to normal (`nodev sysfs`) before continuing, and
a reboot clears everything. Integration: `payload/o3p.c`'s `wacom_chain()`
stages `o3w` + helpers under `/data/local/tmp/o3w` (`O3P_WACOM_DIR`), writes
the selected KernelSU blob to `<dir>/ksu.ko` and forwards
`O3W_{FIXCRED,FSFIX,RELINK,KSU,LOG,COMPANION}`; the branch only runs with
`O3P_ROOT_CHAIN=wacom`, and a staging failure falls back to the default chain.
Success is judged from `WACOM_CHAIN rc=0` and `WACOM_KSU_LIVE=1` (the payload
scans `/proc/modules` for `kernelsu`). The App adds the **"Experimental Wacom
kernel chain"** toggle (default OFF, warning confirmation dialog, hidden on
O1); enabling it makes Continue run the wacom chain instead of the default
one. Verified scope: **`yingtian` only** — one clean-boot App E2E on OS4.0.21
/ kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` (Enforcing,
no KernelSU, no Shizuku auto-start; toggle on, one Continue tap → KernelSU
live, Enforcing, `boot_id` unchanged, normal `/proc/filesystems`,
`COMPANION_MODULE_LIVE=1`). O1 (`dijun`/`jinghu`/`violin`) and `lhasa` are
**not adapted** — the chain needs its own per-kernel constants/symbols (HID
object offsets, `file_systems`, `init_task`/`task_struct`, `init_cred` and
the relink symbol set), so the toggle is hidden on legacy O1; on the analysed O1 current kernel it appears behind an extra warning and documented
unsupported elsewhere. Root is per-boot. Artifacts:
`release/o3root2-v4.2.0.apk` 14,661,512 B, `sha256
a7e9746acd94303e4c98bfa8d6e87630247f0140db8e0b2b66e0b0fa2d5e3f85`,
versionCode 40200 / versionName `4.2.0`, tag `v4.2.0`; wacom assets `o3w`
34,416 B `sha256 5aeaa02b…`, `fixcred.ko` 192,960 B `sha256 f4f34e53…`,
`fsfix.ko` 192,024 B `sha256 008d958a…`, `ksu_relink` 11,768 B `sha256
5e1dffc0…`; design, porting log and the M5 result are in
[`../research/CVE-2026-99491.en.md`](../research/CVE-2026-99491.en.md).

### v4.3.2 — public build of the v4.3 companion line (2026-12-04)

v4.3.0 and v4.3.1 were internal iterations; v4.3.2 is the first public build.
Compared with v4.2.1 (companion v9, 237,752 B — the previous public baseline),
the public delta is confined to the status companion and the wacom chain's
companion parameter plumbing; the default CVE-2026-98260 chain, payload loader,
device gates and O1 paths are unchanged.

- **Companion line.** `payload/companion/o3selhide.c` merges the v31 audit
  logic: exact token parsing, LSPosed entry rewriting, and clearing of the
  apk_data `FILE__EXECUTE` bit (0x4000), all behind a load-time
  `enable_lsp` gate (default 0; the app sets 1 only on the exact
  `yingtian`/`lhasa` kernel
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`). The
  `system_server/self` path clears only `PROCESS__EXECMEM` (0x02000000) and
  preserves the other self bits. The access and context kprobes register as one
  unit and roll back to the v9 status/seqno behaviour (`lsp_state=-1`) if the
  tx filter or either registration fails.
- **v4.3.1 fix.** The wacom chain now passes `O3P_COMPANION_PARAM` (default
  `min_uid=10000`) as the third module-args argument to `ksu_relink`, so the
  companion loads with `enable_lsp=1` on the verified kernel instead of
  falling back to the default 0; `o3w` logs `COMPANION_PARAM=`.
- **v4.3.2 fix.** v4.3.1's `system_server -> system_server` class-2 rewrite
  substituted `u:r:untrusted_app:s0` as the target, which also zeroed
  legitimate self bits; v4.3.2 keeps the target, clears only
  `PROCESS__EXECMEM`, and pads the hex response back to its original width so
  the six-field response keeps its shape.
- **Artifacts.** `release/o3root2-v4.3.2.apk` 14,673,800 B, `sha256
  ec852e3872e6c995f1b161e1c04e0d13888d3f1e00f4fde2285afa56f3066538`,
  versionCode 40302 / versionName `4.3.2`, signed with the same project
  certificate as v4.2.1 (`CN=Ennea O3V2 Patched`, certificate SHA-256
  `454260ca9c4d6b5b5b457acff29344c29f4ca559c594860347e861c6f1c09953`), so it
  upgrades in place; companion 256,344 B
  `sha256 a3989ffcc8b11cca60c6c26d066bef59d0189f8448d5f47b63df49532b43ff40`;
  `o3w` 34,056 B
  `sha256 feca62b745524d00a7b6161c5e4303e23a6680355862325cf3062b0cdcf806a2`;
  `release/SHA256SUMS.txt` includes the APK.
- **Verification and boundary.** One `yingtian` run (2026-12-04: cold boot →
  manual Shizuku → wacom → LSPosed soft reboot): `o3w.log` shows
  `COMPANION_PARAM=min_uid=10000 enable_lsp=1` and
  `COMPANION_MODULE_LIVE=1`; Duck Build 1159 reports **2 DANGER (Dangerous
  Apps, TEE) / 2 WARNING / 20 READY**, SELinux and LSPosed CLEAR,
  `system_server/self execmem` and `apk_data execute` both DENIED/DENIED,
  DirtySepolicy `compatibility=OK` / `Invalid=0`; 春秋 Native check-Eros
  4.6.4 leaves only the USB-debugging warning and the earlier `dsp_bypass
  system_server/self scrubbed verdict` is gone; Maple was observed at 335/335.
  TEE and Dangerous Apps are third-party/device findings — do not claim the
  detectors are CLEAN overall; this is one device and one cold boot + soft
  reboot, not a success rate or independent reproduction.

## rootd

After success the payload forks a detached daemon (`o3p --rootd`) and keeps it
alive for the rest of the boot:

- abstract unix socket `@o3p_rootd`; the daemon's own log is
  `/data/local/tmp/o3p_rootd.log` (mode 0600)
- `SO_PEERCRED` check: only `uid 0` or `uid 2000` may connect
- protocol: one command per connection, executed via `/system/bin/sh -c`, the
  combined stdout/stderr streamed back, terminated by `__EXIT=<code>`
- client: `/data/local/tmp/o3p_<millis>.bin --shell "<command>"`

## App packaging

- **Core packaging (`v4.4.4` / versionCode `40404`)**: The app (`o3root2.apk`,
  package `o3.st.root1`, display name `Oxygen Root`) talks to Shizuku via
  `dev.rikka.shizuku:api/provider/aidl/shared`. The payload ships as
  `lib/arm64-v8a/libo3p.so` (`extractNativeLibs=true` keeps it executable) and is
  copied to `/data/local/tmp/o3p_<millis>.bin` on launch; bundled `tiann/KernelSU`
  is reverted to `v3.3.1 (32680)` in v4.4.3 due to upstream `#4093`.
- **Process-level coordination & Activity rebinding (`v4.3.3–v4.4.4`)**:
  - `KernelPolicy` decides legacy O3 (default + optional Wacom) vs. HyperOS Beta
    `gc3cd730ba182` (Wacom-only, default chain blocked with no silent fallback),
    driving badges, gate hints, and explicit `O3W_ALLOW_UNVERIFIED=1`.
  - `PayloadCoordinator` is a process-wide singleton holding synchronized `RunStatus`,
    `LogStore`, an on-demand `LogWriter` (`gate.wait()` / `notifyAll()`), status log
    dedup, persistent `logFilter`, asset readiness state, `o1Profile`, and running state. Once launched, a payload run is **never
    cancelled** when the Activity finishes or goes to background; `onCreate` is
    idempotent and `bindAndSnapshot()` atomically re-attaches state and replays
    logs without duplicate headers.
  - `AssetStore` probes each of the 6 bundled assets directly with `open()` /
    `close()` (avoiding incremental-install issues with `AssetManager.list("")`)
    and loads asset bytes on the background worker rather than pinning large
    `byte[]` buffers in `Main`.
  - `CustomKoStore` centralizes custom `.ko` and sidecar metadata handling;
    enabling the optional Wacom chain ignores any custom `.ko`.
  - `CompanionPolicy` + `CompanionWarning` manage the user-visible companion
    hiding toggle and per-generation persistence (`enable_lsp=1` default ON on
    legacy O3 and toggleable OFF; default OFF on Beta and user opt-in; locked
    OFF on O1 and unknown builds; `o3selhide.ko` `262,304 B / 7a98a707…`, see
    [`COMPANION.en.md`](COMPANION.en.md)).
  - `DiagnosticsTask` builds the diagnostic archive off the UI thread and shares
    it through the read-only `ContentProvider` (`o3.st.root1.logs`,
    `exported=false`).
- **Two-column tablet UI & `WindowInsets` (`v4.4.0–v4.4.4`)**:
  `screenWidthDp >= 720 && screenWidthDp > screenHeightDp` switches to a full-width
  header + left-42% control panel + right-58% full-height log panel; portrait
  tablets (`>= 600dp`) center within a `640dp` max width and narrow phones stay
  single-column. Root padding follows system bars and display cutouts via
  `RootInsetsListener`, recreating cleanly across width buckets, while
  `dialogBuilder()` tracks light/dark alert dialog themes.
- **Status probing & safety gates**: Standard probing runs via `StateProbe`
  (routing missing-permission refreshes back to the UI thread via `probeNoPerm()`)
  and reflects Wacom's `selinux enforce=0` state during execution.
  `SAFE_ABORT reason=…` persists a lock keyed by `boot_id` until reboot.
- **Firmware gate**: `KernelPolicy` + `O1Profile` accept legacy O3
  (`6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` on `/yingtian/` or
  `/lhasa/`, default + optional Wacom) and Beta O3
  (`6.18.21-android17-5-gc3cd730ba182-abogki587179908-4k`, Wacom-only);
  `/dijun/`, `/jinghu/`, `/violin/` with the two analysed O1 kernels
  (`O1Profile.O1_KERNELS`) enable O1 shadow mode (Traditional default tiann v3.3.1 /
  Adaptive / `O1LkmValidator` custom `.ko`; Wacom explicitly disabled since
  v4.3.3); relaxed `6.18.21-android17…-4k` builds fall back to skip-KSU rootd.
  Evidence: [`../evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md).

## Kernel profile

### Constants (this kernel)

| symbol / field | value |
|---|---|
| `init_user_ns` | `0xffffffc0826d10d8` |
| `selinux_state` | `0xffffffc082959630` |
| `begin_new_exec` | `0xffffffc0802cf910` |
| `posix_cpu_timers_exit` | `0xffffffc08014bfbc` |
| `exit_itimers` | `0xffffffc0802a603c` |
| `timerqueue_del` | `0xffffffc080149ec0` |
| `rb_erase` | `0xffffffc080149f34` |
| `task_struct.cred` | `0x908` |
| `task_struct.real_cred` | `0x900` |
| `task_struct.posix_cputimers` | `0x868` |
| `task_struct.signal` / `sighand` | `0x960` / `0x968` |
| `cred` size / uid / euid / fsuid | `0xb8` / `0x08` / `0x18` / `0x20` |
| `cred.cap_*` | `0x30`..`0x50` |
| `cred.security` / `user_ns` / `group_info` | `0x80` / `0x90` / `0xa0` |
| `cred_security_struct` (osid, sid, …) | `0x18`, sid at `+0x04` |
| `k_itimer` size / `it` / `elist` / `handling` | `0x180` / `0xe0` / `0x110` / `0x128` |
| `selinux_state` (enforcing, initialized, policycap, policy) | `0` / `1` / `2` / `0x40` |
| `selinux_state - 7` adjacent object | bytes 1..3 of `avc_latest_notif_update.notif_lock` (`0xffffffc082959629..962b`) + the next 4 bytes of the same static object (`0x…962c..962f`); the lock reads 0 (unlocked) here — re-verify per kernel image |
| page constants | `PAGE_OFFSET=0xffffff8000000000`, `VMEMAP_BASE=0xfffffffec0000000`, `struct page=0x40` |

### O1 profile (v3.3 / v3.3.6 / v3.3.7.2 / v3.3.7.3 / v3.3.7.4; unchanged through v4.3.2, experimental)

The O1 devices have two analysed generations. The legacy one (OS4.0.0.x,
42,936,832 B, `sha256 0d9917ca…`) differs from the yingtian table only in the
legacy column below; the current one (OS4.0.5.0 / OS4.0.6.0, 42,940,928 B,
`sha256 1a971c83…`) was statically compared with it on 2026-11-14 and only
`selinux_state` changed.

| symbol | legacy OS4.0.0.x | current OS4.0.5.0 / OS4.0.6.0 |
|---|---|---|
| `selinux_state` | `0xffffffc082958630` | `0xffffffc082959630` (same as yingtian) |
| `selinux_state - 7` neighbour | `avc_latest_notif_update.notif_lock` (verified with `neighbor_lookup.py`) | same static object by the static comparison; re-verify with `neighbor_lookup.py` on the image |
| kernel image sha256 | `0d9917ca00657798e258889e258931b8b1fb0b2bbb8c0ad90e8c89ce517da0ac` | `1a971c836ff10b7f237adb01e2a0e30bfe72e43fb4fe7f460e7a9ad8067c267d` |
| status | rootd path community-tested once (`jinghu` / OS4.0.0.16); shadow mode not hardware-tested | shadow mode community-tested once (`jinghu` / OS4.0.5.0, 2026-11-15); rootd path not hardware-tested; maintainer has not repeated it |

`init_user_ns` is identical (`0xffffffc0826d10d8`) in both, so the slide formula
and `INIT_USER_NS_STATIC` stay valid. The payload only swaps the
`selinux_state` base; all structure offsets match, and the `do_timer_create+0x68`
probe lands on the same `cbz` instruction. On O1 the plain KernelSU LKM route is
unusable (v3.3.4-o1-test showed its `sys_call_table` patch cannot land), so
v3.3.5–v3.3.6 set `O3P_NOKSU=1`; v3.3.7.2+ uses the shadow path on the two
analysed kernels and keeps the rootd path as the fallback. v3.3.7.4 does not
change the O1 profile or the shadow flow; only the shared reclaim stage follows
the new reclaim-v2/SAFE_ABORT contract. v4.0.0.0 kept all of it
byte-identically, v4.0.1 added the status-companion load after the root proof,
v4.1.0 added the Traditional/Adaptive module mode and the custom-`.ko`
validator, v4.1.1 changes only the companion asset, v4.1.2 only the app-side
`.ko` picker, and v4.2.0 adds the optional wacom chain without touching them —
none of them touched the constants or the Traditional shadow sequence.
`posix_cpu_timer_del`
differs from yingtian (see above).

### Porting to another kernel

1. Get the boot image from the matching OTA and extract the kernel
   (`tools/extract_payload.py`, `tools/unpack_boot.py`).
2. Convert the raw `Image` with `vmlinux-to-elf` to recover symbols.
3. Dump BTF (`tools/kernel_cfg_btf.py` or `bpftool btf dump`) to confirm the
   `task_struct`, `cred`, `k_itimer`, `selinux_state` offsets above.
4. Regenerate `payload/ksu/ksu_symtab.h` with `mksymtab.py` (`VMLINUX=...`) for
   the relink fallback (the default kallsyms path needs no table).
5. Update the static addresses and constants in `payload/o3p.c`
   (`INIT_USER_NS_STATIC`, `SELINUX_STATE_STATIC`, the `selinux_state - 7`
   stage-0 write offset, probe offsets). The v3 stage-0 primitive writes 8
   bytes starting at `selinux_state - 7`; before trusting it, dump the 8 bytes
   before `selinux_state` in the new image and confirm the overlapped object
   (here bytes 1..3 of `avc_latest_notif_update.notif_lock` plus the next four
   bytes of the same static object) is zero/unlocked, then record it in the
   profile table above. Confirm the object's *identity*, not only its value:
   `PYELFTOOLS=... python3 tools/neighbor_lookup.py selinux_state --delta -7
   --elf vmlinux.elf --require avc_latest_notif_update.notif_lock`
   prints the owning symbols, their ranges and a `name source` line (`.symtab`
   as emitted — member-qualified names are not BTF-synthesized), and exits
   non-zero if the nearest symbol is not the expected one. When the symbol has
   a `st_size`, `--require` is validated by a real
   `st_value <= target < st_value+size` containment check; when `st_size` is 0
   (as for `notif_lock` in this image) the tool falls back to nearest-symbol
   matching and prints a warning — add `--strict` to refuse that fallback. A
   zero read alone proves nothing — another object can be zero too. If the
   neighbour or the lock's size/field layout differs, re-derive the write offset
   from the new image instead of reusing `-7`.
6. Only the legacy `O3P_CODEPATCH=1` path patches KernelSU: the instruction is
   located at runtime from `.rela.init.text` (the `setenforce` relocation minus
   4 bytes), so no per-build constant is required; the unique-scan fallback logs
   `KSU_CODEPATCH … -2` if it cannot find the sequence. The v3 default skips
   the patch entirely.
7. Update the firmware gate (`Main.checkFirmware`) and rebuild the APK —
   v3.3.6's O1 profile is the reference for adding kernel generations
   (`O1_KERNELS[]` in the gate, a constant pair selected from the release
   string in the payload) instead of replacing the yingtian one. If the new
   build should also use the shadow mode (v3.3.7.2+), add its release string to the
   app's shadow opt-in and to the payload's O1 detection, and re-verify the
   tiann-LKM `CALL26` site and the shim cfg symbols against that image first —
   shadow mode is currently limited to the two analysed kernels. For the
   v4.1.0-era options, also extend `O1LkmValidator`'s symbol / `CALL26` /
   magic / vermagic checks to any new embedded LKM and keep the Adaptive
   fork→manager-package mapping explicit.

KASLR itself needs no per-device work: the slide is derived at runtime.
