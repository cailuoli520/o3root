# Companion Compatibility and Fallbacks (`v4.4.3` Baseline / `262,304 B` Binary)

> Chinese primary: [`COMPANION.md`](COMPANION.md). If the two versions differ, the Chinese primary document is authoritative.
>
> This document covers the mainline status companion [`payload/companion/o3selhide.c`](../../payload/companion/o3selhide.c) and its app-side policy & user switch ([`CompanionPolicy.java`](../../app/src/o3/st/root1/CompanionPolicy.java), [`CompanionWarning.java`](../../app/src/o3/st/root1/CompanionWarning.java)).
>
> **Status**: **v4.4.3** (`release/o3root2-v4.4.3.apk`, `14,698,376 B`, sha256 `603fbf683029048e4d2fca0870bb82fe06e0f2f6d4ac2093fc32cd762177b2b2`, versionCode `40403`) updates the status companion to **`262,304 B`** (sha256 `7a98a70737ee7270ab9dd39d65e3e26964e7f1b0e6a4850706c99f3fa1a0a543`), adding a `selinux_inode_setxattr` label-normalization kretprobe and exposing `enable_lsp` as a user-visible switch with per-generation persistence. Signed with the official project certificate (`CN=Ennea O3V2 Patched`, SHA-256 `454260ca9c4d6b5b5b457acff29344c29f4ca559c594860347e861c6f1c09953`) for in-place upgrades; see [`../../release/RELEASE_NOTES_v4.3.2.md`](../../release/RELEASE_NOTES_v4.3.2.md) and [`../../release/RELEASE_NOTES_v4.4.3.md`](../../release/RELEASE_NOTES_v4.4.3.md).

## 1. Design boundaries

v4.3.1 integrated the v31 audit logic behind a load-time `enable_lsp` gate; v4.3.2 refined `system_server/self` from target substitution to clearing only the single `PROCESS__EXECMEM` bit; **v4.4.3** adds a `selinux_inode_setxattr` kretprobe for real-time label probes and turns `enable_lsp` into a **user-visible toggle** with per-generation defaults:

- **Default module parameter `enable_lsp=0`**: preserves v9 behaviour (SELinux status page fake, `access` `seqno` rewrite, KSU context filtering, module self-hiding) plus unconditional `ksu`/`ksu_file` normalization in `selinux_inode_setxattr`, without registering the two LSPosed/`access` entry kprobes, parsing `apk_data`, or handling `lsposed_file`.
- **App policy & switch (`CompanionPolicy` + `CompanionWarning`)**: legacy O3 (`g805aa6adea19`) defaults to `enable_lsp=1` and allows manual opt-out; HyperOS Beta (`gc3cd730ba182`) defaults safely to `enable_lsp=0` and allows user opt-in after an explicit boundary dialog; O1 and unknown devices/kernels stay locked at `enable_lsp=0`.
- **Fail-closed to v9**: even when `enable_lsp=1` is passed, the module requires the tx filter and both kprobes to initialize cleanly; any failure rolls back cleanly to v9 behaviour (`lsp_state=-1`) without partial rewrites.

## 2. Compatibility matrix

| Device / Kernel | App policy & default | Basis & evidence |
|---|---|---|
| `yingtian`, legacy O3 `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` | **Default ON** (toggleable OFF) | Hardware-tested across v29/v30, v4.3.1–v4.4.2 (cold boot, default + Wacom, LSPosed soft reboot); v4.3.2 single-bit `execmem` fix eliminated the earlier check-Eros `dsp_bypass` verdict. |
| `lhasa`, legacy O3 same kernel | **Default ON** (toggleable OFF) | Same kernel image hash recorded as `yingtian`; static kernel equality (`lhasa` not independently device-tested). |
| `yingtian`, Beta `6.18.21-android17-5-gc3cd730ba182-abogki587179908-4k` | **Default OFF** (user opt-in ON) | Locally hardware-tested in v4.4.3 (`OS4.0.100.1`, Wacom + `enable_lsp=1`): `o3selhide.ko` (`262,304 B / 7a98a707…`) cleared SELinux/LSPosed alerts in Duck Build 1200 and Maple (third-party Zygisk/HMA/accessibility/ADB items are out of scope). |
| `lhasa`, Beta same kernel | **Default OFF** (user opt-in ON) | Static kernel equality with `yingtian` beta; no independent `lhasa` beta hardware test. |
| Other O3 kernels / unknown fingerprint | **Locked OFF**, `enable_lsp=0` | Preserves base behaviour only; avoids rewriting uncalibrated `selinuxfs` response layouts. |
| O1 (`dijun` / `jinghu` / `violin`) | **Locked OFF**, `enable_lsp=0` | Different `selinuxfs`/policy paths from O3; switch locked OFF (restricted). |
| User toggle OFF / manual `enable_lsp=0` | **OFF**, `enable_lsp=0` | Explicit rollback / minimal-rewrite troubleshooting mode. |

Matching is an **exact string check**: any extra kernel release suffix, different OEM build, or fingerprint without `/yingtian/` or `/lhasa/` falls back to `OFF`.

## 3. Runtime initialization & fallback sequence

1. Register status kretprobe; failure aborts companion load without interrupting root payload execution (root does not depend on the companion).
2. With `filter_ksu=1`, set up tx filter and record `tx_ret`.
3. `enable_lsp=0`: `lsp_state=0` (`disabled`), no LSPosed entry probes registered.
4. `enable_lsp=1` but tx filter unavailable: `lsp_state=-1` (`unavailable`), v9 path preserved.
5. `enable_lsp=1` and tx filter available: register `access` kprobe first, then `context` kprobe. If the second fails, `unregister_kprobe` cleans up the first, `lsp_state=-1`, while the companion remains loaded in v9 mode.
6. Only when `lsp_state=1` do `sp_pre` LSPosed branches, `ctxlsp_pre`/`acc_pre`, `o3_wr_dispatch` `apk_data` execute clearing, and `system_server/self` process `execmem` clearing execute.

## 4. Response format safety checks

- Every rewrite validates field count, length, and token contents first; malformed or unexpected shapes pass through untouched.
- `apk_data` clears `0x4000` (`FILE__EXECUTE`) only when field 1 equals `u:r:system_server:s0`, field 2 is `apk_data`, class is `file`, and the first hex allowed field contains `0x4000` without collapsing token width to unusable shapes.
- `system_server/self` (`request_is_ss_self_process()`) clears only `PROCESS__EXECMEM` (`0x02000000U`, `DDK security/selinux/av_permissions.h:43`), preserving target context and legitimate self permissions (`fork`, `getsched`, `setsched`, `getcap`, `setcap`, `getattr`, `setrlimit`), padded to fixed hex width via `%0*lx` (`clear_first_hex_bit_keep_width()`).
- `enable_lsp` is a read-only load-time module parameter (`0444`).

## 5. Verification summary & known boundaries

- **Build & integrity checks**: `scripts/verify.sh` verifies companion sha256, APK version/manifest, and bundled assets.
- **Maintainer host unit tests** (local test suite, unmerged helper harnesses `v30_unit_test.c`, `v31_field_test.c`, `v432_unit_test.c`): verify single-bit `0x4000` / `0x02000000U` clearing, width preservation, boundary/NUL safety, and non-regression on `apk_data` and non-target bits.
- **v4.3.1 → v4.3.2 → v4.4.0 hardware checks (`yingtian`)**:
  - `o3w.log` confirms `COMPANION_PARAM=min_uid=10000 enable_lsp=1` and `COMPANION_MODULE_LIVE=1` (fixed in v4.3.1 after v4.3.0 missed passing the 3rd arg to `ksu_relink`).
  - v4.3.2 on Duck Build 1159 (`2026-12-04`): SELinux & LSPosed `CLEAR`, `system_server/self execmem` & `apk_data execute` both `DENIED/DENIED`, DirtySepolicy `compatibility=OK` / `Invalid=0`, overall Duck report `2 DANGER (Dangerous Apps, TEE) / 2 WARNING / 20 READY` (third-party/device items, not clean overall). check-Eros 4.6.4 left only the USB debugging warning with no `dsp_bypass system_server/self scrubbed verdict`; Maple observed `335/335`.
  - v4.4.0 verified mid-run Activity recreation preserves final `COMPANION_PARAM=min_uid=10000 enable_lsp=1` and `COMPANION_MODULE_LIVE=1`.
- **v4.4.3 hardware check (`yingtian` beta, `OS4.0.100.1`, `gc3cd730ba182`, 2026-12-18)**:
  - Wacom + `enable_lsp=1` + reverted `v3.3.1` LKM passed with `o3selhide.ko` (`262,304 B / 7a98a707…`), `COMPANION_MODULE_LIVE=1`, and SELinux `Enforcing`, clearing SELinux/LSPosed alerts in Duck Build 1200 and Maple (`KernelSU 内核与 SELinux 标记` PASS; remaining accessibility/HMA/ADB items are third-party or user settings outside companion scope).
  - Legacy O3, `lhasa`, and a standalone `enable_lsp=0` E2E run were not separately re-run on v4.4.3.
- **Known boundaries**:
  - Side channels across LSPosed / KernelSU / Magica cannot be assumed permanently absent, and third-party detectors cannot be claimed completely CLEAN across all devices.
  - Because the companion self-hides, `rmmod` cannot unload it — reboot to clear.
  - `lhasa` lacks independent hardware validation for `enable_lsp=1`, `enable_lsp=0` was not separately E2E re-tested in v4.3.2+, and positive runtime checks on unaffected `self` bits rely on unit tests rather than per-bit runtime probes.
  - Background analysis notes: [`../research/SELINUX_HIDE.en.md`](../research/SELINUX_HIDE.en.md).
