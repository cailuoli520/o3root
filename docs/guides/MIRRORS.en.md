# Mirrors and distribution

> Chinese primary: [`MIRRORS.md`](MIRRORS.md). If the two versions differ, the Chinese primary document is authoritative.

The public GitHub repository (`zsw125/o3root`) is suspended. The full git history, branches, and tags are preserved locally and in the mirrors below.

## Code

| Location | Access | Notes |
|---|---|---|
| `https://gitlab.com/125-group1/o3rrrr` | private | primary mirror (note: not auto-pushed during v4.3.2–v4.4.1) |
| `https://codeberg.org/zsw125/1` | release mirror | primary public release host for v4.3.2 / v4.3.3 / v4.4.0 / v4.4.1 |
| Offline bundle | local | `o3root-all-*.bundle` (full branches and tags) |

Restore the repository from an offline bundle:

```bash
git clone o3root-all-*.bundle o3root
cd o3root
git remote set-url origin <mirror-url>
git push --mirror origin
```

## Builds and APKs

Release APKs are committed under `release/` alongside `release/SHA256SUMS.txt` and `release/RELEASE_NOTES_v*.md` (historical test builds stay under `release/test/` and `release/beta/`). Netdisk bundles mirror the same artifacts with their own SHA-256 manifests. Source build and verification instructions live in [`BUILD.en.md`](BUILD.en.md).

## History

Early GitHub Issue #2 and #3 records (community tester reports and attachment index) are archived in `ISSUE-HISTORY.md` next to the offline bundle; they are not committed here because they contain third-party uploaded data.
