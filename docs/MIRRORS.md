# Mirrors and distribution

The public GitHub repository (`zsw125/o3root`) is temporarily unavailable while the
platform reviews the account. The full git history, all branches and tags are
preserved locally and in the mirrors below.

## Code

| Location | Access | Notes |
|---|---|---|
| `https://gitlab.com/125-group1/o3rrrr` | private | primary mirror, 3 branches + 11 tags |
| `https://codeberg.org/zsw125/1` | public (switch to private recommended) | second mirror, 3 branches + 11 tags |
| Offline bundle | local | `o3root-all-2026-11-09.bundle` (3 branches, 11 tags) |

Restore the repository from the bundle:

```bash
git clone o3root-all-2026-11-09.bundle o3root
cd o3root
git remote set-url origin <mirror-url>
git push --mirror origin
```

## Builds and APKs

Release APKs are committed under `release/` in this repository and recorded in
`release/SHA256SUMS.txt` (historical builds and test builds under `release/test/`
and `release/beta/`). Netdisk packages mirror the same artifacts with their own
SHA256 manifests; see the pinned post in the community channel. The source and
build instructions are in `docs/BUILD.md` / `docs/BUILD.zh-CN.md`.


## History

Issue #2 and #3 contents (tester reports, attachments index) are archived in
`ISSUE-HISTORY.md` next to the offline bundle. They are not reproduced in the
repository itself because they contain third-party uploaded data.
