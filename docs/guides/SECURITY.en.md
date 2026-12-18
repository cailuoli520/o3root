# Security notes and threat model

> Chinese primary: [`SECURITY.md`](SECURITY.md). If the two versions differ, the Chinese primary document is authoritative.

**Scope:** current public release **v4.4.3** (2026-12-18, `release/o3root2-v4.4.3.apk`, 14,698,376 B, sha256 `603fbf683029048e4d2fca0870bb82fe06e0f2f6d4ac2093fc32cd762177b2b2`, versionCode `40403`, official signer `CN=Ennea O3V2 Patched`). v4.4.3 adds HyperOS `OS4.0.100.1` Beta (`gc3cd730ba182`) Wacom-only candidate support, updates `o3selhide.ko` (`262,304 B`, `7a98a707…`, adding `selinux_inode_setxattr` label normalization) and exposes `enable_lsp` as a user-visible switch (see [`../tech/COMPANION.en.md`](../tech/COMPANION.en.md)), and reverts bundled `tiann/KernelSU` to official `v3.3.1` (`32680`) due to upstream `tiann/KernelSU#4093`. Earlier release deltas live in [`../../CHANGELOG.en.md`](../../CHANGELOG.en.md).

> **v4.3.3–v4.4.3 UI & safety clarifications:**
> - On HyperOS Beta kernel `gc3cd730ba182` (default `CVE-2026-98260` patched upstream), the app disables the default chain with zero silent fallback and runs only via the user-enabled Wacom chain (`O3B_PROFILE`, `verified=0`, explicit `O3W_ALLOW_UNVERIFIED=1`);
> - A user-visible companion hiding switch + confirmation dialog is now exposed per kernel generation (legacy O3 default ON, Beta default OFF, O1 locked OFF);
> - O1 shadow mode **explicitly disables the Wacom chain toggle** (ignores any saved `wacom_chain` preference without clearing it);
> - Wacom mode uses the built-in adaptive LKM only (custom `.ko` selection is disabled while Wacom is on);
> - Granting Shizuku permission refreshes state only — the payload runs only after the user taps the button again;
> - Diagnostics bundles share merged logs through the read-only `o3.st.root1.logs` `ContentProvider`; redact sensitive IDs before sharing.

## Read this first

This repository contains a **working local privilege-escalation exploit** for a
specific, fully-patched-at-release Android device and firmware. It is published
for research, education and for owners of the affected device who want to
understand/repair it.

- Only run it on devices **you own** and are willing to wipe/reset.
- Do not use it on shared, corporate or third-party devices.
- The exploit is **not persistent**: a reboot removes everything it did. This
  includes the optional wacom chain (v4.2.0), which is per-boot and default OFF.
- The v4.2.0 **wacom chain** is a second, default-OFF experimental path with
  its own kernel-write risk profile; read "Optional wacom chain" below before
  enabling the App toggle.
- Nothing here writes to partitions, changes `vbmeta`, or unlocks the
  bootloader. The device's verified boot state is not modified.

## Custom KernelSU modules (v3.1)

v3.1 lets the operator load a `.ko` of their choice. That file is **executed in
the kernel**, so treat it as code, not data:

- The app performs a basic compatibility check before the run (64-bit AArch64
  `ET_REL`, `.modinfo` present, `name=kernelsu`, same 6.18 kernel series) and
  the payload repeats it before `insmod`. Passing the check says "this looks
  like a module for this kernel", **not** "this module is safe or benign".
- Only load modules whose provenance you trust (your own build, or an official
  asset from the KernelSU / KernelSU-Next / SukiSU projects). A hostile module
  can do anything root can, and a buggy one can panic the device.
- When the custom module is rejected, unreadable or fails to load, the payload
  automatically falls back to the adaptive built-in LKM; the app also offers
  the fallback before the run.
- On a recognised O1 device the app requires a two-step risk confirmation
  before starting the payload; enabling the experimental **Adaptive** module
  mode needs an additional warning checkbox. These are guards against accidental
  runs, not a safety proof.
- Since v3.1.1 the selected module is persisted in the app-specific files
  directory (`custom-ko.ko` + `custom-ko.meta`, external storage under
  `Android/data/o3.st.root1/files`) and restored on the next
  launch, so a module you once selected is executed again — clear the row
  (long press) after trying an untrusted build.
- The test builds (v3.2.1-console, v3.3.5-o1-test, and the verify-only
  `4.2.0-o1-test` variant) also ship a hidden root console (long press the
  version row): after three non-skippable confirmations it runs arbitrary
  commands through the rootd socket. This adds no privilege (the stable build
  can start the payload anyway), but it puts root command execution one gesture
  away; the hidden entry is not a security boundary, and the stable build
  contains no console code at all.
- v3.3.7.3 added a fourth bundled LKM, **SukiSU-Nova v3.0.0** (tag 4), for
  manager-based selection in the regular yingtian/lhasa flow; v3.3.7.4, v4.0.1,
  v4.1.0, v4.1.1, v4.1.2 and v4.2.0 ship the same four-fork set. It is checked
  statically only: 259 undefined symbols all resolve in the three `6.18.21`
  kernel symbol tables (`missing=0`), vermagic flags match `6.18.32`, and it
  has **not** been loaded on hardware. The legacy SukiSU-Ultra LKM (UAPI 5) and
  the Nova manager (UAPI 6) are mutually incompatible — pair each LKM with its
  own manager. O1 behaviour is unchanged by this LKM.
- v3.3 adds an experimental O1 (XRING) kernel profile for `dijun` / `jinghu` /
  `violin`, based on a comparison of the O1 kernel with the yingtian kernel
  (same 6.18.21 series, identical BTF/config, same `begin_new_exec` timer
  cleanup order). v3.3.6 covers two O1 kernel generations and carries both
  `selinux_state` constants: legacy OS4.0.0.x
  (`6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`, `sha256 0d9917ca…`)
  -> `0xffffffc082958630`, and OS4.0.5.0 / OS4.0.6.0
  (`6.18.21-android17-5-g284297031c53-abogki553682993-4k`, `sha256
  1a971c83…`) -> `0xffffffc082959630`, selected from the kernel release
  string. The legacy generation is **community-tested once** — GitHub issue
  #2, `jinghu` / OS4.0.0.16, two clean boots with `uid=0` + `@o3p_rootd` — but
  the maintainer has **not** independently reproduced it and `dijun`/`violin`
  are untested. The current generation was statically analysed on 2026-11-14
  and its shadow path has one community run on 2026-11-15 (see below); its
  rootd path has no hardware verification. Testers reported v3.3.5 failed on
  those OTAs because its payload only had the stale legacy constant (the wrong
  address lands inside `selinux_avc`). The O1 `posix_cpu_timer_del` is the
  older implementation and may change UAF timing.
- On O1, v4.1.1 keeps v4.1.0's two runtime shapes (unchanged since v3.3.7.4)
  and its experimental module-mode customisations:
  * **shadow mode** — only on the two analysed kernel builds. The payload
    neutralises two `CALL26` calls in the in-memory copy of the stock tiann
    v3.3.1 LKM — its `tracepoint_probe_register_prio` call (deferred to the
    shim) and its own late-load `setenforce(true)` (so module symbols can still
    be resolved; the payload restores Enforcing itself afterwards) — loads that
    LKM, then loads
    `o3ksu_shadow.ko`, which copies the 469-entry `sys_call_table` into module
    memory, redirects `invoke_syscall` through a kprobe, and only then registers
    KSU's static `sys_enter` handler; the real table page is never written. It
    needs the tiann KernelSU manager (the app installs the bundled manager APK
    if missing) in the default **Traditional** mode; the experimental
    **Adaptive** mode picks tiann / KernelSU-Next / SukiSU-Ultra / SukiSU-Nova
    from the installed manager (warning checkbox in the app), and a custom
    `.ko` is accepted after `O1LkmValidator` (OK/WARN/FAIL; FAIL can be forced).
    The status companion loads before KernelSU in every fork path. If the shim is
    missing or fails, the payload calls `delete_module("kernelsu")`
    (`O3SHADOW_ROLLBACK`) and falls back to the next bullet — there is no
    `-ENOSYS` window. On success SELinux ends **Enforcing**.
  * **rootd-only fallback** — other O1 kernels, or any shadow failure. The
    profile sets `O3P_NOKSU=1`: no LKM is loaded, root comes only from
    `@o3p_rootd`, SELinux ends **Permissive**, and a custom `.ko` is rejected.
  The shadow path has one community run (`jinghu` / OS4.0.5.0, 2026-11-15:
  Enforcing, KernelSU manager shows the LKM working — `evidence/o1-shadow-success-2026-11-15/`);
  the maintainer has not repeated it — do not describe it as verified. The
  relaxed gate also accepts other
  `6.18.21-android17…-4k` builds without a per-build comparison, but such builds
  cannot use shadow mode (they take the rootd fallback); for an unknown O1 build
  the payload defaults to the current `selinux_state` address, so a shifted
  static can still turn a run into a kernel write to the wrong page. Treat every
  run as a potential panic/boot-loop and only test devices you own and can
  recover; see [`TESTING_O1.en.md`](TESTING_O1.en.md).

### Status companion (v4.0.1 → v4.3.2 → v4.4.3 `selinux_inode_setxattr` + user toggle)

The APK embeds a second, optional module: `assets/o3selhide.ko`
(`payload/companion/o3selhide.c`, GPL-2.0, project code; v4.4.3 ships `262,304 B`, sha256 `7a98a707…`; v4.3.2–v4.4.2 shipped `256,344 B`, `a3989ffc…`; v4.2.1 shipped v9). The app stages it and
the payload loads it with `finit_module` **before** KernelSU
(`O3P_COMPANION_KO`, parameters via `O3P_COMPANION_PARAM`, default
`min_uid=10000 enable_lsp=0`). It is **not** a KernelSU fork and loads independently of the
Traditional/Adaptive choice.

- `access seqno` (v4.1.1) rewrites the seqno token of
  `/sys/fs/selinux/access` `av_decision` responses from the post-KernelSU
  injection policy value (2) back to the clean-boot value (1) for app uids
  ≥ 10000, so the fake status page and the access responses agree. It does not
  change the policy itself and is not a general anti-forensics measure.
- `hide_self` (default on) removes the module from `/proc/modules` and
  `/sys/module`; it does not hide the kprobe, the code pages or the SELinux
  hooks from a determined in-kernel check.
- `filter_ksu` (default on) kprobes the `blr x8` write-op call inside
  `selinux_transaction_write` and redirects it: writes from app uids
  ≥ `min_uid` whose first three fields contain "ksu" are scrubbed in place to
  `"zzz"` (same length, so the response shape is preserved); all other writes
  go to the original function.
- **v4.3.0–v4.4.3 `enable_lsp` switch & `selinux_inode_setxattr` normalization:**
  `enable_lsp` defaults to 0 at module load. v4.4.3 adds a `selinux_inode_setxattr` kretprobe that normalizes `ksu`/`ksu_file` label probes unconditionally and `lsposed_file` when `enable_lsp=1`, while exposing a user-visible switch (`CompanionPolicy` + `CompanionWarning`) with per-generation persistence: default ON on legacy O3 (`g805aa6adea19`, manually disableable), default OFF on HyperOS Beta (`gc3cd730ba182`, user opt-in), and locked OFF on O1 and unknown devices/kernels. With `enable_lsp=1`, the
  module also rewrites the LSPosed entry queries, clears only the
  `FILE__EXECUTE` bit (0x4000) in apk_data av_decision responses, and clears only
  `PROCESS__EXECMEM` (0x02000000) in system_server/self process responses while
  preserving the other self bits. The access and
  context kprobes register as one unit; tx-filter unavailability or either
  registration failure rolls back to the v9 status/seqno behavior
  (`lsp_state=-1`), never a half-applied rewrite. See [`../tech/COMPANION.en.md`](../tech/COMPANION.en.md).
- Limits: the KSU filter only covers the first three fields of app-uid
  `context`/`access` writes, the LSPosed rewrite is gated and itself still
  leaves timing/side-channel evidence, and the fake status page plus the
  access-seqno rewrite remain the baseline disguised surface. This is
  hardening/anti-detection work, not a security boundary: a kernel-level
  observer can still see the module and the hooks, and the companion changes
  kernel control flow (kprobe redirection) with the usual panic risk.
- Measured (maintainer, `yingtian` / OS4.0.21, one device): the 春秋 Native
  check-Eros result dropped from 8 to 6 flagged items with companion v4,
  `o3selhide` absent from `/proc/modules` and `/sys/module`; with the v4.1.1
  companion the run is 6 items — the same count as a clean boot with no
  KernelSU — and the "检测 SELinux Policy" card is gone (7 before the fix). The
  remaining items are unrelated. Treat these as one device's measurements, not
  a guarantee.
- **v4.4.3 measured (`yingtian` beta, `OS4.0.100.1`, `gc3cd730ba182`, Wacom + `enable_lsp=1` + reverted `v3.3.1` LKM):** `COMPANION_MODULE_LIVE=1` with `o3selhide.ko` at `262,304 B / 7a98a707…`, clearing SELinux/LSPosed alerts in Duck Build 1200 and Maple (third-party Zygisk, HMA, accessibility, and ADB alerts remain out of scope); `/proc/sys/kernel/tainted=4224 (0x1080)` confirms an early non-fatal Oops occurred without panic (`boot_id` unchanged), though the original stack was overwritten in the `dmesg` ring by `KernelSU: tp_marker: unmark process` before capture. Earlier **v4.3.2 measured (2026-12-04, one legacy O3 `yingtian`, one cold boot → manual Shizuku → wacom → LSPosed soft reboot):** `o3w.log` shows
  `COMPANION_PARAM=min_uid=10000 enable_lsp=1` and
  `COMPANION_MODULE_LIVE=1`, with the companion `.ko` on disk at `a3989ffc…`. Duck Build
  1159 reports **2 DANGER (Dangerous Apps, TEE) / 2 WARNING / 20 READY**;
  SELinux and LSPosed are CLEAR, `system_server/self execmem` and `apk_data
  execute` are both DENIED/DENIED, DirtySepolicy `compatibility=OK` /
  `Invalid=0`. 春秋 Native check-Eros 4.6.4 leaves only the USB-debugging
  warning; the earlier `dsp_bypass system_server/self scrubbed verdict` did
  not reappear. Maple was observed at 335/335. **Boundary:** single-device observations; TEE and Dangerous Apps are third-party/device findings, not caused by the companion — do not claim detectors are CLEAN overall.


## Threat model

| attacker starting point | capability |
|---|---|
| any installed app | cannot run the chain directly (App domain is seccomp-filtered and has no `CAP_NET_RAW`; tracefs is denied) |
| Shizuku **shell** server (`uid=2000`, `u:r:shell:s0`) | can run the chain end-to-end (this repo's APK does exactly that) |
| ADB shell (USB debugging) | same as above |
| root already present | full kernel/userland control; this repo is unnecessary |

The intended flow on a clean device: install Shizuku, start it in shell mode
(wireless-debugging / ADB), install this app, press Continue. The app runs the
payload inside a Shizuku-spawned shell process, which becomes root and loads
KernelSU.

## What the exploit changes at runtime

The payload modifies kernel memory only:

1. `selinux_state` (stage 0): an 8-byte unaligned zero at `selinux_state-7`
   clears `enforcing` (and the adjacent `notif_lock` pending/tail bytes);
   `initialized` and `policycap[]` stay intact (the
   legacy `O3P_SELDIRTY=1` path still writes the old dirty value and dirties
   `policycap[]`).
2. `task_struct.cred` of the payload process (stage 1) → a fake cred page with
   uid 0, full capabilities and the original SELinux blob (still shell domain).
3. Loads a KernelSU LKM (relinked at runtime for the current KASLR slide) with
   **no init patch** by default; because `policycap` is clean, KernelSU's own
   `setenforce(1)` does not break networking. `O3P_CODEPATCH=1` restores the
   legacy patch (which then needs the old dirty-write caveats below). On O1
   (v3.3.5+) the rootd-only fallback skips this step entirely (`O3P_NOKSU=1`):
   no LKM is loaded and root exists only through rootd. In the O1 shadow
   mode (introduced in v3.3.7.2; unchanged in v3.3.7.4, v4.1.0, v4.1.1 and
   v4.1.2, and on the v4.2.0 default chain) the tiann LKM *is* loaded, but two `CALL26`
   sites in its in-memory `.init.text` copy are rewritten (`mov w0,#0` with the
   relocation cleared) — deferred `sys_enter` registration and its own
   late-load `setenforce(true)` — and the shim supplies the shadow table — see
   "O1 KernelSU shadow table" below.
4. The reclaim stage (introduced in v3.3.7.4; unchanged through
   v4.1.1/v4.1.2 and on the v4.2.0 default chain) is a
   multi-round engine with a pipe engine for whole-8-KiB coverage; the
   optimisation is frozen at this configuration
   (`../research/SUCCESS_RATE.en.md`). If it cannot prove it owns the timer
   tree it is about to
   reap, it takes the **SAFE_ABORT** path instead: `SAFE_ABORT reason=…
   zombie=1 reboot_required=1`, writes `/data/local/tmp/o3p_safe_abort`, and
   holds the zombie until reboot. `O3P_LEGACY_REAP=1` restores the old unsafe
   debug behaviour only.

Nothing is written to disk except:
- `/data/local/tmp/o3p_<millis>.bin` (the app's copy of the payload, mode 0755)
  and `/data/local/tmp/o3p_ksu.ko` (the runtime-rebased LKM, mode 0644; the
  embedded LKM ships unmodified and v3 patches neither `.init.text` nor its
  bytes — only its UNDEF symbols are rebased for the current slide. On O1 in
  shadow mode one `CALL26` in the *in-memory copy* is rewritten to a NOP; the
  committed LKM file is still unchanged),
- in O1 shadow mode also `/data/local/tmp/o3ksu_shadow.ko` (the staged shim,
  embedded in the APK as `assets/o3ksu_shadow.ko`) and
  `/data/local/tmp/o3shadow_report.txt` (module/enforce/uptime report),
- v4.0.1+ also stages the status companion as `/data/local/tmp/o3selhide.ko`
  (mode 0644, embedded as `assets/o3selhide.ko`; loaded with `finit_module`
  before KernelSU),
- v4.2.0 with the wacom toggle on also creates `/data/local/tmp/o3w/`: the
  staged `o3w` binary, `fixcred.ko`, `fsfix.ko`, `ksu_relink`, the `ksu.ko`
  written from the selected KernelSU blob, and `o3w.log`,
- `/data/local/tmp/o3p_rootd.log` (mode 0600) and the proof file
  `/data/local/tmp/o3p_proof.txt` (written through `sh` redirection, so mode
  0666 before umask), plus `/data/local/tmp/o3p_stage.txt` (mode 0644),
- `/data/local/tmp/o3p_safe_abort` (status file written by a SAFE_ABORT; the
  held zombie itself is kernel state, not a file),
- diagnostics on demand: `/data/local/tmp/o3p_insmod.out`,
  `/data/local/tmp/canary_t34` (mode 0666, stage-0 probe), and optionally
  `o3p_sd.log`, `o3p_post.sh` / `o3p_post.out`,
- optional app logs under the app's external files dir.

### SAFE_ABORT: a held zombie, not a cleared failure (v3.3.7.4; unchanged through v4.1.1/v4.1.2 and on the v4.2.0 default chain)

The SAFE_ABORT contract (v3.3.7.4, unchanged through v4.1.1/v4.1.2 and on the
v4.2.0 default chain) exists because
reaping a task whose timer tree
references a page the payload does not own is exactly the operation that can
panic the kernel. On abort the payload does **not** `release_task()`; it keeps
the zombie and asks for a reboot. Two consequences:

- The app treats it as a hard stop: it shows `重启设备后重试`, disables further
  runs until the reboot changes `boot_id`, and warns that one abnormal system
  reboot may appear (expected — the held zombie is torn down by the reboot).
- The guarantee is conditional. If the holding payload is killed before a
  controlled reboot (manual `reboot`, OOM killer, force-stop that kills the
  process tree), init's `wait4` can still hit the broken timer tree and panic.
  Do not treat `SAFE_ABORT` as "the failure path is always safe": follow the
  reboot-required flow and do not kill the payload while it holds the zombie.

### O1 KernelSU shadow table (v3.3.7.2+; first hardware run 2026-11-15)

On the two analysed O1 kernels the app loads the tiann KernelSU manager and runs
the payload with `O3P_O1_SHADOW=1`. The payload first rewrites two `CALL26`
sites (`mov w0,#0` with the relocation cleared) in its in-memory copy of the
stock tiann v3.3.1 LKM — the `tracepoint_probe_register_prio` call at
`.init.text+0x420` and its own late-load `setenforce(true)` — loads that LKM,
then loads
`o3ksu_shadow.ko`. The shim copies the 469-entry `sys_call_table` into module
memory, writes KSU's dispatcher into the `ksu_dispatcher_nr` slot there,
redirects `invoke_syscall` to the shadow copy through a kprobe, and only then
registers KSU's static `sys_enter` handler with
`tracepoint_probe_register_prio(…, INT_MIN)`. The real table is never written,
so there is no `-ENOSYS` window; on a shim failure the payload unloads the LKM
(`delete_module("kernelsu")`) and continues on the rootd fallback. LKM and shim
are GPL code and live only in kernel memory; nothing persists across a reboot.
This path has one community run (2026-11-15, `jinghu` / OS4.0.5.0: SELinux
Enforcing, manager shows the LKM working); the maintainer has **not**
independently repeated it and the legacy generation, reboot-retest and manager
`su`/module operations remain untested — so treat it as experimental and do not
call it verified. Evidence:
[`../evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md).

## Optional wacom chain (v4.2.0, default OFF)

v4.2.0 adds a second, **optional, experimental** root chain alongside the
default CVE-2026-98260 chain: the self-developed **wacom chain**
(`payload/o3w/o3w.c`), based on the public HID wacom use-after-free family /
CVE-2026-99491 area — it is **not** a port of the public `exp.c`. It is off
unless the operator enables the App's **"Experimental Wacom kernel chain"**
toggle (a warning confirmation is required; **disabled on O1 shadow mode** since v4.3.3 with an explanation dialog, and custom `.ko` selection is disabled while enabled). The
default chain, its covered devices and its risk profile are unchanged.

- **Mechanics:** wacom HID UAF → controlled 8-byte kernel write →
  `/proc/filesystems` arbitrary read (a fake `file_system_type` planted in the
  uhid anchor) → the payload process's `cred`/`real_cred` set to `init_cred` →
  root daemon → kallsyms-relinked KernelSU LKM load (`ksu_relink`). Two helper
  modules run from kernel context: `fixcred.ko` repairs the `cred`/`real_cred`
  pair after the write, and `fsfix.ko` restores the hijacked `file_systems`
  global. The chain uses no zombie process and no POSIX timers, so the default
  chain's zombie-reap `timerqueue_del`/`rb_erase` panic mode does not exist on
  this path.
- **Safety design:** before triggering, the chain sets `panic_on_oops=0` and
  makes SELinux permissive; it verifies `/proc/filesystems` is normal again
  (`nodev sysfs`) before continuing, so a failed attempt does not leave the
  hijack in place. A reboot clears all kernel state. There is **no
  SAFE_ABORT/zombie contract on this path** — a failed run is retried or the
  device is rebooted, and a bad landing can still crash/lock up the kernel
  (treat every run as a potential panic/boot-loop).
- **Kernel risk:** the chain uses an 8-byte kernel write primitive and
  temporarily corrupts a kernel global (`file_systems`) and the current task's
  credential pointers. A wrong landing can corrupt unrelated kernel memory;
  `panic_on_oops=0` only prevents an automatic panic on a recoverable Oops, it
  is not a safety net against arbitrary corruption.
- **Userspace artifact:** `/data/local/tmp/o3w/` as listed above, and the
  `/data/local/tmp/o3p_*` files of the normal run. A reboot removes root and
  the LKM; the staging directory can be deleted.
- **Verification and scope:** hardware-tested on `yingtian` only (one
  clean-boot App E2E on OS4.0.21 / kernel
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`: KSU live, Enforcing,
  `boot_id` unchanged, `/proc/filesystems` normal, `COMPANION_MODULE_LIVE=1`).
  O1 (`dijun`/`jinghu`/`violin`) and `lhasa` are **not adapted** and the App
  disables/hides the toggle on O1; do not claim support on any other device.
- **Supply chain:** `o3w`, `fixcred.ko`, `fsfix.ko` and `ksu_relink` are
  committed prebuilts built from this project's source (no third-party binary
  content); the KernelSU LKM it relinks is the bundled upstream fork (GPL-3.0).
  Loading these out-of-tree modules taints the kernel (`(O)`), like the default
  chain.

## Known side effects

### Legacy policycap corruption (`O3P_SELDIRTY=1` only) → network loss

The v3 default does not touch `policycap[]`. Only the legacy dirty write
(`O3P_SELDIRTY=1`) cannot preserve it, and then re-enabling SELinux enforcement
(any `setenforce 1`) makes the Wi-Fi transmit path stall: `wlan0` TX freezes,
RX continues, all traffic dies. Recovery:

- `setenforce 0` (from a context with `CAP_MAC_ADMIN`, e.g. KernelSU `su`), or
- reboot (clears the corruption; root/KSU are lost).

v1.8–v2.1 shipped a probe/warning and a one-click `su -c setenforce 0`; v3.0
removed them because the default no longer corrupts `policycap`.

### Global permissive SELinux (legacy paths, and the O1 rootd fallback)

The v3 default ends in Enforcing with MAC on. Three cases leave the device
Permissive: the legacy `O3P_SELDIRTY=1` path (or a manual `setenforce 0`) on
yingtian/lhasa, the O1 **rootd-only fallback** (a kernel outside the analysed
pair, a missing shim asset, or `O3SHADOW_ROLLBACK`), and the O1 profile on an
older build that cannot load the LKM. In shadow mode the LKM's late-load
`setenforce(true)` restores Enforcing. With MAC off:

- SELinux domain isolation is gone; a local app compromise is much easier to
  turn into root (tracefs/kprobe interfaces are 0777 and only SELinux stops
  them).
- Some system components behave differently (e.g. zygote/`powerkeeper`
  `selinux_android_setcontext` failures observed in logs).
- Detection: `getenforce` (in the O1 rootd fallback there is no KernelSU
  manager; `getenforce` prints `Permissive` and nothing restores Enforcing
  until reboot; the shadow path restores Enforcing itself).

The v4.2.0 wacom chain also makes SELinux permissive while it runs (it sets
`panic_on_oops=0` and permissive before triggering) and restores Enforcing on
success; a failed run leaves the device permissive until reboot.

This is not a normal daily-driver posture. Reboot when done.

### Kernel taint / ABI mismatch

The KernelSU LKM was built by upstream for `android17-6.18`
(`6.18.32-4k-g47cc22554442-dirty`) but is loaded on `6.18.21-…`. The runtime
relink bypasses symbol/CRC namespace checks; the module is tainted (`(O)` in
`/proc/modules`). Treat this as a research setup, not a production root. On O1
the rootd-only fallback loads no LKM, so this taint does not apply there;
shadow mode loads the tiann LKM and the shim, so it does. Since v4.0.1 the
GPL-2.0 status companion (`o3selhide.ko`) is also loaded from the same
out-of-tree kernel tree and taints the kernel in every run that stages it.

### Leftover files and labels

On normal runs, files created in `/data/local/tmp` get
`u:object_r:shell_data_file:s0` and are fine. Files created during the abandoned
"zero-write" experiment (`initialized=0`) stay `u:object_r:unlabeled:s0` and
cannot be read/deleted by shell while enforcing. With root in a non-enforcing
boot they can be repaired in bulk:

```sh
chcon -R u:object_r:shell_data_file:s0 /data/local/tmp
```

or deleted/recreated; the label is a persistent `security.selinux` xattr.

### Seccomp observation

Measured on the target (clean cold boot): `init`, `adbd`, `zygote64`, the
Shizuku server and rootd have **no seccomp filter**; `system_server`,
`systemui` and ordinary apps have 2/1. This repo does not change any process's
seccomp state — it is an Android-side design property, reported here only
because it affects exploitability.

## Recovery / cleanup checklist

1. `setenforce 0` if the network is broken (or reboot).
2. Remove test artifacts: `rm -f /data/local/tmp/o3p* /data/local/tmp/o3p_safe_abort /data/local/tmp/o3ksu_shadow.ko /data/local/tmp/o3shadow_report.txt /data/local/tmp/o3selhide.ko`
   (root), and uninstall the APK and, if installed by the app, the KernelSU
   manager.
3. Reboot: SELinux returns to Enforcing, `selinux_state` is intact, no root.
4. If you granted KSU superuser to apps, `ksud`/manager allow-list lives in
   `/data/adb` and survives reboots — remove it with the manager or
   `rm -rf /data/adb/ksu /data/adb/modules` if you installed them.

## Reporting

Please do not file this as a vulnerability against Xiaomi's bounty program
without reading [`../history/exploration/CVE-2026-98260_FEASIBILITY.md`](../history/exploration/CVE-2026-98260_FEASIBILITY.md); the underlying bugs
(`CVE-2026-98260`, and the earlier `CVE-2026-64560`/`CVE-2026-49881`) are
documented there with upstream fix references.
The optional Wacom chain (`payload/o3w/`) is an independent implementation in the CVE-2026-99491 area; see [`../research/CVE-2026-99491.en.md`](../research/CVE-2026-99491.en.md).
