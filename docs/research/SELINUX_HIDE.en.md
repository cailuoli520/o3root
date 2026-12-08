# Root-Cause Analysis of KernelSU `selinux_hide` Failure and Companion Design

> Chinese primary: [`SELINUX_HIDE.md`](SELINUX_HIDE.md). If the two versions differ, the Chinese primary document is authoritative.
>
> Note: Sections 1–10 preserve the 2026-11-17 root-cause investigation and companion PoC on XRING EL2; Section 11 records the v4.1.1 `access` `seqno` rewrite resolution (2026-11-18). For the current v4.4.0 baseline (carrying the v4.3.2 `enable_lsp`-gated companion and `system_server/self` single-bit `execmem` fix), see [`../tech/COMPANION.en.md`](../tech/COMPANION.en.md).

Status: Historical analysis (2026-11-17) + v4.1.1 fix verification (2026-11-18); superseded at the feature level by the shipped v4.3.2+ companion documented in [`../tech/COMPANION.en.md`](../tech/COMPANION.en.md).

## 1–7. Upstream mechanism and XRING failure mode

KernelSU's upstream `selinux_hide` (`kernel/feature/selinux_hide.c`, shared across tiann 3.3.1 and SukiSU Nova 3.0.0) attempts to spoof `/sys/fs/selinux/status`, `sel_handle_status_ops.open`, `write_op[SEL_CONTEXT]`, `write_op[SEL_ACCESS]`, and two LSM hooks for app UIDs `>= 10000`. All four patch sites target `.rodata` (`const` `write_op[]` / `file_operations`) via `ksu_patch_text()`.

Diagnostic LKM testing on `yingtian` (O3 / XRING, `OS4.0.21`) confirmed why the UI toggle appeared ON while detector checks still flagged SELinux policy changes:

1. **Silent `.rodata` drop under EL2**: `ksu_patch_text()` returns `0`, yet immediate pointer readback shows the original address unchanged (`EL2/XHEE` drops fixmap writes to `.rodata`), causing `hook_selinux_status_open()` to return `-EIO` and `ksu_lsm_hook(setprocattr)` to return `-14` (`-EFAULT`).
2. **Upstream "false ON" state**: `selinux_hide_feature_set()` sets `ksu_selinux_hide_enabled = enable` before patching and ignores `hook_selinux_status_open()` failures, leaving the UI switch ON with no hooks installed.

## 8–10. Kprobe fallback and status-only companion PoC

Unlike `.rodata` writes, **kprobe/kretprobe text patches succeed on O3 XRING**:

- A `kretprobe` on `sel_open_handle_status` swaps `filp->private_data` with a zeroed, late-load spoofed status page (`version=1`, `sequence=4`, `enforcing=1`, `policyload=1`, `deny_unknown=1`) for callers with `uid >= min_uid`.
- An indirect-call `kprobe` on `selinux_transaction_write` redirects `write_op` calls cleanly via register redirection.
- **Loading constraints discovered in PoC v1**: GKI 6.18 no longer exports `filp_open`, and `CONFIG_MODULE_SIG_PROTECT=y` rejects unsigned modules referencing protected exports such as `kernel_write` (`-EACCES`). Moving all file I/O out of the kernel module (using `printk` diagnostics) allows `o3selhide.ko` to load cleanly via `finit_module`.
- **SELinuxfs access boundaries**: `untrusted_app` cannot directly `open("/sys/fs/selinux/status")` due to stock SELinux (`EACCES`); spoofing targets domains allowed to open selinuxfs (such as system/privileged components or detectors), verified via `min_uid=2000` equivalence (`uid 0` reads stock `1/4/1/1`; `uid 2000` reads spoofed page).
- **Why backup-policy conversion was deferred in v4.1.1**: `struct selinux_state` uses `RANDSTRUCT` (`__randomize_layout`) and device DDK `Module.symvers` does not export `security_context_to_sid*`.

## 11. v4.1.1 resolution: rewriting `access` `seqno` in-place

Faking only `/sys/fs/selinux/status` (`v4.0.1` / `v4.1.0`) left a mismatch: `/sys/fs/selinux/access` still returned `seqno=2` (post-KSU rule injection) while clean boot is `1`, triggering check-Eros "检测 SELinux Policy".

- **Fix (`payload/companion/o3selhide.c`, v4.1.1)**: On `write_op[SEL_ACCESS]` completion when `uid >= min_uid`, parse `"%x %x %x %x %u %x"` and rewrite token 5 (`seqno`) in-place to `FAKE_ACCESS_SEQ = 1` without touching policy decisions or `.rodata`.
- **Single-device verification (`yingtian`, `OS4.0.21`, check-Eros 4.6.3)**:
  - Clean boot baseline (no KernelSU): **6** items
  - KernelSU + old status-only companion: **7** items (flagged SELinux Policy card)
  - KernelSU + v4.1.1 companion (`seqno` rewrite): **6** items (matching clean-boot baseline)
- **Evolution through v4.4.0**: Wacom loading of the companion was added in v4.2.0 ([`CVE-2026-99491.en.md`](CVE-2026-99491.en.md) M5); **v4.3.2** added the `enable_lsp`-gated LSPosed entry rewrite, `apk_data` `FILE__EXECUTE` clear, and `system_server/self` single-bit `PROCESS__EXECMEM` clear (`256,344 B`); **v4.4.0** carries that v4.3.2 companion unchanged with app-side gating centralized in [`CompanionPolicy.java`](../../app/src/o3/st/root1/CompanionPolicy.java) — see [`../tech/COMPANION.en.md`](../tech/COMPANION.en.md).
