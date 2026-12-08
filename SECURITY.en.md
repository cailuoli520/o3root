# Security Policy

> Chinese primary: [`SECURITY.md`](SECURITY.md). If the two versions differ, the Chinese primary document is authoritative.

## Scope

This repository **intentionally ships security-research tooling** for a specific firmware family, so achieving local root on that target is expected rather than a vulnerability by itself. Security issues we care about include:

- **Unintended persistence**: any root, KernelSU, or permissive SELinux state surviving a reboot (by design, a reboot clears all temporary kernel state);
- **Out-of-scope corruption**: data loss or filesystem/kernel corruption outside the documented per-boot memory writes;
- **`@o3p_rootd` exposure**: the daemon must stay bound to the abstract socket `@o3p_rootd` and accept only `SO_PEERCRED` uid `0` or `2000`;
- **Sensitive leaks**: secrets, device serial numbers, Wi-Fi identifiers, or maintainer host paths leaking into tracked files or logs.

## Reporting

The earlier GitHub repository is suspended — **do not use GitHub's Security tab**, and **do not** disclose unredacted logs or security vulnerability details in public issues:

1. Request a private channel via the active mirror (Codeberg: <https://codeberg.org/zsw125/1>) or direct maintainer contact without posting technical details publicly.
2. Include the app version, device codename, firmware fingerprint, kernel version (`uname -r`), and minimal reproduction steps, with serial numbers, SSIDs/BSSIDs, and credentials redacted.

## Supported versions

Only the latest public release (v4.4.0) is supported. See [`docs/guides/SECURITY.en.md`](docs/guides/SECURITY.en.md) for the full threat model, runtime changes, and cleanup checklist.
