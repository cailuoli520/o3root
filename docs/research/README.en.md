# Research and Analysis Notes

> Chinese primary: [`README.md`](README.md). If the two versions differ, the Chinese primary document is authoritative.

This directory collects focused research notes covering alternative root paths,
page-reclaim determinism, and SELinux companion design (separated from the live
architectural contracts in [`../tech/ARCHITECTURE.en.md`](../tech/ARCHITECTURE.en.md) and
[`../tech/PROFILES.en.md`](../tech/PROFILES.en.md)).

## Research index

| Document | Topic | Status as of `v4.4.0` |
|---|---|---|
| [`CVE-2026-99491.md`](CVE-2026-99491.md) ([`en`](CVE-2026-99491.en.md)) | Wacom HID UAF alternative chain feasibility, panic-model comparison, and M5/M5b integration | Integrated since v4.2.0 as the optional experimental `o3w` chain (O3 `yingtian` only, default OFF, supports a validated custom `.ko` (fallback to built-in on failure); explicitly disabled in O1 shadow mode since v4.3.3); covers ADB Root findings under `o3w` |
| [`SELINUX_HIDE.md`](SELINUX_HIDE.md) ([`en`](SELINUX_HIDE.en.md)) | Root cause of upstream `selinux_hide` silent drops under XRING EL2 and the v4.1.1 companion seqno fix | Documents upstream analysis and v4.1.1 seqno rewrite; for current v4.3.2 `enable_lsp` gating and v4.4.0 policy see [`../tech/COMPANION.en.md`](../tech/COMPANION.en.md) |
| [`SUCCESS_RATE.md`](SUCCESS_RATE.md) ([`en`](SUCCESS_RATE.en.md)) | Page-reclaim determinism, reclaim-v2 implementation, and 10-cold-boot harness data | Reclaim v2 shipped in v3.3.7.4 (`8/10` root, `2` `SAFE_ABORT`, `0` panic); further churn optimization remains frozen |

## Related archives

- Earlier exploratory paths, CVE-2026-98260 feasibility notes, and OTA kernel reports live in [`../history/README.md`](../history/README.md).
- Frozen kernel-side experimental probes live in [`../../experiments/README.md`](../../experiments/README.md).
