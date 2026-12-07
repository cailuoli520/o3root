# Publishing the repository (GitLab / Codeberg; GitHub suspended)

This tree is publish-ready: `main` branch, MIT license, third-party notices,
`scripts/verify.sh`, and no secrets or device identifiers — the script scans
both text and binaries. The earlier GitHub host is suspended: treat old GitHub
URLs, releases and issue numbers as historical and publish to the current
mirrors — **GitLab private primary** (`https://gitlab.com/125-group1/o3rrrr`)
and **Codeberg second mirror** (`https://codeberg.org/zsw125/1`). See
`docs/MIRRORS.md` for the mirror map and the offline bundle.

## Current publication state (2026-12-08)

- **v4.4.0 is the current release**, published from `main` with tag `v4.4.0` and Codeberg release <https://codeberg.org/zsw125/1/releases/tag/v4.4.0>. Artifacts: `o3root2-v4.4.0.apk` (14,686,088 B, sha256 `F582317A4302FBD023988110DA6B53025EBBAF795177BC969D72F69E37782A9A`, versionCode 40400 / 4.4.0, official signer `454260ca…09953`), `SHA256SUMS.txt` and `RELEASE_NOTES_v4.4.0.md`.
- Official RC validation: cold-boot default-chain E2E reached `UID 0`, `KSU_MODULE LIVE`, `payload exit=0`, final `Enforcing`, and the manager opened; v4.3.3 -> 4.4.0 upgrade preserved `firstInstallTime` and the Wacom preference. Direct downgrade to v4.3.3 is rejected by the system (`INSTALL_FAILED_VERSION_DOWNGRADE`).
- The v4.4.0 APK is an App-only runtime/status/UI release; companion, `o3w` and payload are byte-identical to v4.3.3. No new Duck/Maple/Chunqiu run; v4.3.2 detector evidence applies to the same companion.
- GitLab and GitHub are not updated for this release. The public mirror remains Codeberg. The netdisk 05 update package and 04 source bundle are generated for v4.4.0.

### v4.3.2 (published 2026-12-04)

- **v4.3.2 is published from `main` with tag `v4.3.2`.** The release source is
  the Codeberg mirror `ssh://git@codeberg.org/zsw125/1.git`. This is the first
  public release of the v4.3 companion line (LSPosed/apk_data gating, wacom
  `O3P_COMPANION_PARAM`, and the `system_server/self` single-bit execmem fix).
- Release artifact: `release/o3root2-v4.3.2.apk` (14,673,800 B, sha256
  `ec852e3872e6c995f1b161e1c04e0d13888d3f1e00f4fde2285afa56f3066538`,
  versionCode 40302) and `release/SHA256SUMS.txt`; official signer unchanged
  from v4.2.1 (certificate SHA-256 `454260ca…09953`). Release notes:
  `release/RELEASE_NOTES_v4.3.2.md`.
- Upgrade verification: official v4.2.1 → v4.3.2 `adb install -r` returned
  `Success`; same signature, versionCode 40302, `firstInstallTime` preserved
  (2026-12-04 19:01:38), app launches and shows v4.3.2. The test device had a
  test-signed build first, so it was uninstalled before this check; normal
  official v4.2.1 users upgrade in place without uninstalling. Detail:
  `work/ktool/V432-UPGRADE-TEST.md`.
- The GitLab private mirror was **not** updated in this publish step; GitHub
  remains suspended. Push only to Codeberg unless a separate authorization
  names GitLab.
- The Codeberg release **v4.3.2** is live at
  `https://codeberg.org/zsw125/1/releases/tag/v4.3.2` with three assets:
  `o3root2-v4.3.2.apk` (14,673,800 B, sha256
  `ec852e3872e6c995f1b161e1c04e0d13888d3f1e00f4fde2285afa56f3066538`),
  `SHA256SUMS.txt` (946 B) and `RELEASE_NOTES_v4.3.2.md` (3,707 B). The
  downloaded release APK was re-hashed after upload and matches. The Codeberg
  API reports the repository as private; release/download access follows repo
  visibility and should not be changed without explicit owner authorization.
  The command examples in the historical sections use v4.2.0; substitute
  v4.3.2. The detailed v4.2.0 text below is historical.

## Historical publication state (2026-11-25; v4.2.0)

- `main` head: the v4.2.0 release commit (`git log -1`); tag `v4.2.0` → that
  commit. Tags `v4.1.2` (previous release; its APK stays in `release/`),
  `v4.1.1` (previous release; its APK stays in `release/`),
  `v4.1.0` (older stable; its APK stays in `release/`),
  `v4.0.1` (older stable; its APK stays in `release/`),
  `v4.0.0.0` (packaging/identity release; APK stays in `release/`),
  `v3.3.7.4` (older stable; its APK was withdrawn from the tree),
  `v3.3.7.3` (withdrawn earlier), `v3.3.7.2` (withdrawn earlier), `v3.3.6`,
  `v3.3.5`, `v3.3`, `v3.2`,
  `v3.2.1-console`, `v3.3.5-o1-test` and
  `v3.3.4-o1-test` (experimental O1) point at their own commits; earlier tags
  `v3.1.1` (`93618ac`) and `v3.1` (`db24088`) stay where they are.
- Releases: **v4.2.0** (**Oxygen Root**) is marked **Latest** with
  `o3root2-v4.2.0.apk` (14,661,512 B, sha256 `a7e9746a…528b38`) and
  `SHA256SUMS.txt`. Its headline is a **second, optional, default-OFF
  experimental root chain** — the self-developed **wacom chain**
  (`payload/o3w/`, based on the public HID wacom use-after-free family /
  CVE-2026-99491 area; **not** a port of the public `exp.c`): wacom HID UAF →
  controlled 8-byte kernel write → `/proc/filesystems` arbitrary read →
  `task->cred`/`real_cred` = `init_cred` → root daemon → kallsyms-relinked
  KernelSU LKM, with `fixcred.ko` (cred repair), `fsfix.ko` (`file_systems`
  restore) and `ksu_relink` (ELF relink + `finit_module`). It uses no zombie
  process and no POSIX timers, sets `panic_on_oops=0` + SELinux permissive
  first, always restores `/proc/filesystems` before continuing (verified;
  reboot clears everything), and is hardware-tested on **`yingtian` only**
  (one clean-boot App E2E on OS4.0.21: KernelSU live, Enforcing, `boot_id`
  unchanged, normal `/proc/filesystems`, `COMPANION_MODULE_LIVE=1`). O1 and
  `lhasa` are **not adapted**; the App toggle (**"Experimental Wacom kernel
  chain"**) is default OFF, warning-gated and hidden on legacy O1; on the analysed O1 current kernel it appears behind an extra warning. The default chain
  is unchanged (same source, rebuilt: `libo3p.so` 2,135,876 B sha256
  `59b396a8…`, `o3p.bin` 97,152 B sha256 `00cea326…`; companion 224,496 B
  sha256 `4c6eb682…` and shim 19,288 B sha256 `1acab527…` unchanged;
  reclaim/`SAFE_ABORT` frozen). Bundled wacom assets: `o3w` 34,416 B,
  `fixcred.ko` 192,960 B, `fsfix.ko` 189,280 B, `ksu_relink` 11,768 B.
  **v4.1.2** (14,456,469 B, sha256 `5b6db51f…943a62b8`, versionCode 40102) is
  the previous release: an app-only O1 custom-`.ko` picker fix (it removes the
  stale `pickKo()` interception left by the v3.3.6 O1 shadow staging, so the
  v4.1.0 `O1LkmValidator` validate / forced-try / automatic-fallback path is
  reachable again, and Traditional mode follows the selected module's actual
  manager package); payload, companion, shadow shim and payload-loader are
  unchanged. **v4.1.1** (14,456,469 B, sha256 `8abf0f26…f92a465b`) is the
  previous-but-one release: a **companion-only patch** on v4.1.0 — no app
  UI/behaviour changes and no payload-loader changes. The SELinux status
  companion (`assets/o3selhide.ko` 224,496 B, sha256 `4c6eb682…0be213`) now
  rewrites the seqno field of `/sys/fs/selinux/access` av_decision responses
  from the post-injection policy value (**2**, after KernelSU rule injection)
  back to the clean-boot value **1** for app uids (≥ 10000), while keeping the
  fake status page (version=1, sequence=4, enforcing=1, policyload=1,
  deny_unknown=1), the app-uid `context`/`access` "ksu" filter and module
  self-hiding. Root cause: KernelSU's own "hide SELinux modifications" is
  non-functional on XRING kernels — `ksu_patch_text` silently fails to write
  `.rodata` under EL2 stage-2 protection — so v4.1.0's status-only fake left
  `access` responses carrying seqno 2 against the fake status values and
  春秋 check-Eros flagged `status.sequence/policyload、access seqno`; upstream
  KernelSU computes access decisions against the pre-injection backup policy
  (seqno=1), but the companion cannot reach that backup policy, so it rewrites
  the response token instead. Payload unchanged from v4.1.0 (`libo3p.so`
  2,134,284 B sha256 `4af538d9…`, `o3p.bin` 95,560 B sha256 `d565ac11…`);
  shadow shim unchanged (19,288 B sha256 `1acab527…`); reclaim/`SAFE_ABORT`
  **frozen**. Maintainer-measured on `yingtian` / `OS4.0.21.0.XBMCNXM` /
  kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`: with
  KernelSU + the shipped companion, 春秋 Native check-Eros 4.6.3 shows **6**
  anomaly items, identical to the clean-boot baseline with no KernelSU (6);
  the "检测 SELinux Policy" card is gone (7 items before the fix). App E2E was
  not re-run because only the companion asset changed; the shipped asset was
  verified byte-identical inside the APK and loaded through the payload path.
  **v4.1.0** (14,456,469 B, sha256 `b21f0fa9…f976f409`) is an older stable and
  adds three changes on top of v4.0.1: the O1
  **Traditional/Adaptive** module modes (Traditional default = tiann v3.3.1 +
  shadow syscall table; Adaptive experimental, picks tiann / KernelSU-Next /
  SukiSU-Ultra / SukiSU-Nova from the installed manager behind a warning plus
  checkbox, persisted in `SharedPreferences`), the `O1LkmValidator` custom-`.ko`
  path (ELF/symbols/`CALL26`/magic/vermagic → OK/WARN/FAIL with a forced try;
  `PayloadRunner` no longer hardcodes tiann), and **companion v4**
  (`assets/o3selhide.ko` 222,256 B sha256 `e0413879…`, `hide_self` +
  `filter_ksu`, loaded before KernelSU). Payload rebuilt: `libo3p.so` 2,134,284 B
  sha256 `4af538d9…`, `o3p.bin` 95,560 B sha256 `d565ac11…`; shadow shim
  unchanged (19,288 B sha256 `1acab527…`); reclaim/`SAFE_ABORT` configuration
  **frozen**. Maintainer-measured on `yingtian` / OS4.0.21: the cold-boot result
  stays **8/10**, and the companion drops the 春秋 Native check-Eros run from
  **8 to 6** items (`o3selhide` absent from `/proc/modules` and `/sys/module`;
  the remaining six are unrelated). Limits: Adaptive and the O1 custom `.ko` are
  **not O1-hardware-verified**; `filter_ksu` only covers "ksu"-containing
  app-uid (≥ 10000) `context`/`access` writes; self-hide remains status-only;
  `SAFE_ABORT` is still not panic-free if the holding payload is killed.
  **v4.0.1** (14,444,181 B, sha256 `fc129599…44cc1e`, versionCode 40001) is the
  previous stable: it bundled the first **status-only** companion LKM
  (`assets/o3selhide.ko` 211,440 B, sha256 `3dcbe41b…`), loaded before KernelSU;
  its payload has the same sizes as v4.1.0, and the maintainer repeated the
  cold-boot run (**8/10**). **v4.0.0.0** (14,341,716 B, sha256 `0068c417…2bc939`,
  versionCode 40000) is the previous identity/packaging release: the payload was
  **byte-identical** to v3.3.7.4 (`libo3p.so` 2,132,836 B sha256 `9f174f12…`,
  `o3p.bin` 94,112 B sha256 `fb296b0c…`) and the app-side device gates were
  identical. It added a launcher icon (frosted near-white rounded tile
  (`#FAFEFF`), icy white-blue "O" ring `#CFEFFF → #7CC8F0`, bright azure
  subscript "2" (`#2AA8E8`), white monochrome layer), the liquid-oxygen in-app
  palette, and the major version jump to 4.0.0.0 / versionCode 40000; the
  success-rate optimisation stays **frozen** (SLUB analysis: allocator page
  retention, no code change adopted, the churn refactor is research-note-only;
  see `docs/research/SUCCESS-RATE.md`). **v3.3.7.4** (14,415,444 B, sha256
  `6d36561d…`) was the stable before v4.0.0.0: its APK was withdrawn from
  `release/`
  and `SHA256SUMS.txt` when v4.0.0.0 shipped — it stays in git history at tag
  `v3.3.7.4`, do not re-upload it as Latest. **v3.3.7.3** (14,407,252 B,
  sha256 `069c6d9f…`) was the stable before that: it expanded the bundled
  KernelSU LKM
  set to four forks (adding SukiSU-Nova v3.0.0, tag 4) and selects the LKM by
  installed manager package; its APK was withdrawn from `release/` and
  `SHA256SUMS.txt` when v3.3.7.4 shipped — it stays in git history at tag
  `v3.3.7.3`, do not re-upload it as Latest. **v3.3.6** (14,243,344 B,
  sha256 `c53bc16b…`) is an older stable release still shipped (O1 dual
  `selinux_state` constants), with **v3.3.5** (14,243,344 B, sha256
  `28dd6652…`), **v3.3** (14,243,344 B, sha256 `c98a9ced…`) and **v3.2**
  (14,239,248 B, sha256 `64bbc654…`) before it; **v3.2.1-console** is a
  **pre-release** with `release/beta/o3root2-v3.2.1-console.apk` (14,243,344 B,
  sha256 `9cba365a…`) and `release/beta/SHA256SUMS.txt`;
  **v3.3.5-o1-test** is a historical **pre-release** with
  `release/test/o3root2-v3.3.5-o1-test.apk` (14,247,440 B, sha256
  `405158cc…`) and `release/test/SHA256SUMS.txt`, superseding
  **v3.3.4-o1-test** (14,247,440 B, sha256 `1a298929…`), which stays as
  history; `v3.1` (notes only) and `v3.1.1` remain as history. The v3.3.7.2
  APK was withdrawn from `release/` and `SHA256SUMS.txt` when v3.3.7.3 shipped —
  do not re-upload it as Latest.
- v3.3.5-o1-test is no longer the O1 testers' build: it embeds only the
  **legacy** O1 `selinux_state` constant and fails on OS4.0.5.0 / OS4.0.6.0.
  O1 testers should run the **v4.2.0 stable APK**, which carries both O1
  constants and the shadow mode for the two analysed kernels; the Traditional
  shadow flow is unchanged from v3.3.7.3/v3.3.7.4/v4.0.1, v4.1.0 added the
  experimental Adaptive module mode plus the `O1LkmValidator` custom-`.ko` path
  (neither has an O1 hardware run) and the companion v4, v4.1.1 changed only
  the companion, v4.1.2 fixed the app-side custom-`.ko` picker, and v4.2.0
  keeps O1 unchanged (the optional wacom chain is hidden on legacy O1; on the analysed O1 current kernel it appears behind an extra warning). The shadow staging build
  `3.3.6-o1-shadow-test` (versionCode 27) existed only on the unreleased
  `o1-ksu-shadow` branch; its work was merged into v3.3.7.2, so it is not a
  separate publication.
- The v3.1.1 APK moved out of the tree (it stays in git history at tag
  `v3.1.1`); v3.0 and v2.1 keep their APKs attached to their releases.
- `scripts/verify.sh` covers the v4.2.0 tree (versionName `4.2.0`,
  versionCode 40200, no console activity, the release APK sha256 check, and the
  payload/shim/companion hashes — the payload rebuild pin still reflects the
  v4.1.x binary, so do not treat that one as a v4.2.0 assertion); with
  `VERIFY_BETA=1` it also builds and checks a test variant (`4.2.0-o1-test`,
  versionCode 40201, not published).
- The four-LKM change is **not hardware-tested**: the SukiSU-Nova LKM (259
  undefined symbols) was checked only statically against the three 6.18.21
  kernel symbol tables (all symbols present, `missing=0`; vermagic flags match
  6.18.32); no manager pairing, load or module-install run has been done. The
  Nova manager requires kernel UAPI 6, so it is incompatible with the legacy
  SukiSU-Ultra LKM (UAPI 5) and vice versa — keep each LKM paired with its own
  manager generation.
- The O1 shadow path keeps its status: **community-tested once** (`jinghu` /
  OS4.0.5.0, 2026-11-15, v3.3.7.2: SELinux Enforcing, KernelSU manager shows
  the LKM working; evidence in
  `docs/evidence/o1-shadow-success-2026-11-15/`). The maintainer has not
  independently repeated it, and `dijun`/`violin`, the legacy generation and
  reboot/stability are untested — never claim it is maintainer-verified. The
  v3.3.7.4 maintainer measurements above are for the O3 (`yingtian`) payload
  flow, not for O1; v4.0.0.0 and v4.0.1 added no O1 code, and v4.1.0's new
  Adaptive/custom-`.ko` options have no O1 run (default remains Traditional),
  v4.1.1 changes only the companion, v4.1.2 only the picker, and v4.2.0 keeps
  O1 unchanged (wacom toggle hidden). The companion check-Eros results
  (8 → 6 in v4.1.0; 6 against the 6-item clean-boot baseline in v4.1.1) are
  single `yingtian` measurements, not O1 evidence. The other O1 hardware evidence is the legacy rootd-only
  community report (`TESTING_O1.md`).

## 1. Create an empty repository

Create `o3root` on GitLab (private primary) and/or Codeberg (public second
mirror) **without** a README/license/gitignore (this repo already has them),
then push `main` once and add the other host as a second remote:

```bash
cd o3root
git remote add origin git@gitlab.com:<group>/o3root.git    # or the https URL
git push -u origin main

git remote add codeberg git@codeberg.org:<you>/o3root.git # optional mirror
git push codeberg main --tags
```

No SSH key? Use HTTPS with a personal access token (GitLab: `write_repository`
scope; Codeberg: an access token with repository write permission):

```bash
git push https://<user>:<token>@gitlab.com/<group>/o3root.git main
```

Old GitHub URLs in the history are inert; do not resurrect them as the
publishing target.

## 2. Publish the release

The built APKs are committed at `release/o3root2-v4.2.0.apk`,
`release/o3root2-v4.1.2.apk`, `release/o3root2-v4.1.1.apk`,
`release/o3root2-v4.1.0.apk`, `release/o3root2-v4.0.1.apk`,
`release/o3root2-v4.0.0.0.apk`,
`release/o3root2-v3.3.6.apk`, `release/o3root2-v3.3.5.apk`,
`release/o3root2-v3.3.apk`, `release/beta/o3root2-v3.2.1-console.apk` and
`release/test/o3root2-v3.3.5-o1-test.apk` (the previous
`release/test/o3root2-v3.3.4-o1-test.apk` stays as history, and v3.3.7.4 /
v3.3.7.3 stay in git history at tags `v3.3.7.4` / `v3.3.7.3`), each next to its
own `SHA256SUMS.txt`. Tag and push first:

```bash
git tag -a v4.2.0 -m "v4.2.0: optional experimental wacom HID UAF chain"
git push origin main v4.2.0
```

Earlier tags (`v4.1.2`, `v4.1.1`, `v4.1.0`, `v4.0.1`, `v4.0.0.0`, `v3.3.7.4`, `v3.3.7.3`, `v3.3.6`, `v3.3.5`, `v3.3`, `v3.2.1-console`,
`v3.3.5-o1-test`, `v3.3.4-o1-test`) were pushed with their own releases and
stay where they are. Create the new release in the web UI, or with `glab`
(GitLab) / `gh` (a GitHub mirror, if one ever returns) — files are positional,
and the channel flag marks it Latest/pre-release:

```bash
glab release create v4.2.0 --name "Oxygen Root v4.2.0" --notes-file notes.md \
  release/o3root2-v4.2.0.apk release/SHA256SUMS.txt
# GitHub equivalent: gh release create v4.2.0 --title "Oxygen Root v4.2.0" \
#   --notes-file notes.md --verify-tag --latest \
#   release/o3root2-v4.2.0.apk release/SHA256SUMS.txt
```

The historical `v3.3.5-o1-test` pre-release and its files under `release/test/`
stay as they are; do not re-upload it as Latest, and do not publish the
verify-only `4.2.0-o1-test` test build.

The test APKs have versionCode 18 (console) and 26 (O1 test), the merged
shadow staging build had 27, the withdrawn v3.3.7.2 was 31, v3.3.7.3 was 32 and
the withdrawn v3.3.7.4 was 33 — all are **below** v4.0.0.0 (40000) and v4.0.1
(40001), so they do not install over those as a normal upgrade
(`adb install -r` fails with `INSTALL_FAILED_VERSION_DOWNGRADE`). The published
stable v4.2.0 is 40200 (v4.1.2 is 40102 and v4.1.1 is 40101); the verify-only
`4.2.0-o1-test` variant (code 40201) does install over it, but uninstall it
before returning to the release build. Uninstall the stable
build first for the older variants, or wait for the next test variant built by
`VERIFY_BETA=1` (not published). Keeping the committed copies makes
`scripts/verify.sh` reproducible; if you prefer Releases-only, delete the
`release/**/*.apk` files from git and relax that check first. Older releases:
`v3.1.1`, `v3.0` and `v2.1` have their APKs attached; `v3.1` has notes only.

## 3. Repository settings

- Description: `Shizuku-driven CVE-2026-98260 root + KernelSU loader for Xiaomi
  yingtian / lhasa (kernel 6.18.21); optional experimental HID wacom UAF chain
  (CVE-2026-99491 area) on yingtian since v4.2.0`
- Topics: `android`, `security-research`, `kernel`, `kernelsu`, `shizuku`,
  `cve-2026-98260`, `cve-2026-99491`, `xiaomi`
- Enable Issues; keep CI on (GitLab CI / Forgejo Actions should run
  `scripts/verify.sh` like the old workflow did).
- Don't mark it as a template repository unless you want forks to carry history.

## 4. Licensing

- Our code: MIT (`LICENSE`).
- `payload/lkm/*.ko` and `app/assets/ksu-manager.apk` are unmodified upstream
  KernelSU-family builds (GPL-3.0); `NOTICE.md` and `third_party/NOTICE.md`
  link the corresponding sources. Keep these files accurate. The O1 shadow shim
  (`payload/shadow/o3ksu_shadow.c`) and the status companion
  (`payload/companion/o3selhide.c`) are original GPL-2.0 code with no
  third-party binary content. The optional wacom chain (v4.2.0) is also
  original project code: `payload/o3w/o3w.c` and the committed prebuilts
  `o3w`, `fixcred.ko`, `fsfix.ko`, `ksu_relink`; at runtime it relinks and
  loads the bundled upstream KernelSU LKM, so the GPL-3.0 terms apply to that
  redistributed binary.
- Shizuku client libraries (Apache-2.0) are compiled into the APK; the jars are
  not vendored.

## 5. Safety

This is a working local-privilege-escalation exploit for one firmware family.
Use it only on devices you own. The CVE is public; the README and
`docs/SECURITY.md` carry the disclaimer — keep it.

## 中文摘要

1. 主发布位置改为 GitLab 私有主镜像（`gitlab.com/125-group1/o3rrrr`）与
   Codeberg 公开副镜像（`codeberg.org/zsw125/1`）；旧 GitHub 账号已停用，
   历史 GitHub 链接仅作存档，不要当作发布目标。镜像说明见 `docs/MIRRORS.md`。
2. 在目标平台建**空**仓库 `o3root`（不要初始化 README）：
   `git remote add origin <url>` → `git push -u origin main`。
3. `git tag v4.2.0 && git push origin v4.2.0`；在 Releases 上传
   `release/o3root2-v4.2.0.apk` + `release/SHA256SUMS.txt`（勾选 Latest）。
   v4.2.0（**Oxygen Root**，14,661,512 B、sha256 `a7e9746a…`、code 40200）
   的亮点是**第二条可选、默认关闭的实验性 root 链**——自研 wacom HID UAF 链
   （`payload/o3w/`，基于公开 HID wacom UAF 家族 / CVE-2026-99491 方向，
   **不是**移植公开 `exp.c`）：wacom HID UAF → 8 字节内核写 → 通过
   `/proc/filesystems` 任意读 → 当前任务 `cred`/`real_cred` 改为 `init_cred`
   → root daemon → kallsyms 重链 KernelSU LKM，配套 `fixcred.ko`（修复
   cred）、`fsfix.ko`（恢复被劫持的 `file_systems`）与 `ksu_relink`。
   该链不依赖僵尸进程/POSIX 定时器，先置 `panic_on_oops=0` 与 SELinux
   permissive，继续前总会恢复 `/proc/filesystems`（已验证，重启清空一切）。
   仅 **`yingtian`** 真机验证（一次干净启动 App E2E：KSU live、Enforcing、
   `boot_id` 不变、`/proc/filesystems` 正常）；O1 与 `lhasa` **未适配**，
   App 开关默认关闭、需警告确认、在 O1 上隐藏。默认链不变（同源码重编：
   `libo3p.so` 2,135,876 B、`o3p.bin` 97,152 B；companion 与 shim 不变；
   reclaim / `SAFE_ABORT` 冻结）。上一版 v4.1.2（14,456,469 B、sha256
   `5b6db51f…`、code 40102）是仅 App 的 O1 自定义 `.ko` 选择器修复；上一版
   v4.1.1（**Oxygen Root**，14,456,469 B、sha256 `8abf0f26…`、code 40101）
   是 v4.1.0 之上的**仅 companion 补丁**：不改 App UI/行为，也不改 payload
   加载器。SELinux 隐藏 companion（`assets/o3selhide.ko` 224,496 B、
   sha256 `4c6eb682…`）把 `/sys/fs/selinux/access` av_decision 响应中的
   seqno 从注入后策略值 **2** 改写回干净启动值 **1**（仅 app uid ≥ 10000），
   同时保留伪装的 status 页（version=1、sequence=4、enforcing=1、
   policyload=1、deny_unknown=1）、app uid 的 "ksu" context/access 过滤与
   模块自隐藏。根因：KernelSU 自带的「隐藏 SELinux 修改」在玄戒内核上失效
   （`ksu_patch_text` 对 `.rodata` 的写入被 EL2 stage-2 保护静默丢弃），
   v4.1.0 的 companion 只伪造 status 页，access 响应仍带注入后的 seqno 2，
   与伪装的 status 值不一致，春秋 check-Eros 因此报
   `status.sequence/policyload、access seqno`。上游 KernelSU 用注入前备份策略
   （seqno=1）计算 access 决策所以自洽；我们的 companion 拿不到该备份策略，
   因此改为改写响应 token。载荷与 v4.1.0 相同（`libo3p.so` 2,134,284 B、
   `o3p.bin` 95,560 B）、影子 shim 不变（19,288 B）、reclaim / `SAFE_ABORT`
   配置冻结。维护者在 `yingtian` / OS4.0.21.0.XBMCNXM 实测：KernelSU +
   随包 companion 下春秋 Native check-Eros 4.6.3 为 **6** 项异常，与无
   KernelSU 干净启动基线（6 项）完全一致，"检测 SELinux Policy" 卡片消失
   （修复前为 7 项且含该卡片）。App 端到端未单独重跑（只有 companion 资产
   变化；随包资产已在 APK 内验证逐字节一致并经 payload 路径加载）。上一版
   v4.1.0（14,456,469 B、sha256 `b21f0fa9…`、code 40100）在 v4.0.1 之上
   加入 O1 传统/自适应模块模式、`O1LkmValidator` 自定义 `.ko` 与
   companion v4；v4.0.1（14,444,181 B、sha256 `fc129599…`、code 40001）
   首次内置仅 status 的 companion；v4.0.0.0（14,341,716 B、sha256
   `0068c417…`、code 40000）为打包/身份发布（载荷与 v3.3.7.4 逐字节相同，
   新增图标与液氧配色，成功率优化冻结）。更早的 v3.3.7.4 / v3.3.7.3 已从
   `release/` 撤下、仅在 git tag 中保留，不要重新传成 Latest。O1 行为：默认
   传统模式与 v4.0.1 相同（影子模式配 tiann，rootd 仍是回退）；自适应/自定义
   `.ko` 尚无 O1 真机运行；companion 的 check-Eros 结果只是 `yingtian` 单机
   测量。历史预发布 `v3.3.5-o1-test` 保持原样：它只带旧版 O1 `selinux_state`
   常量，在 OS4.0.5.0 / 4.0.6.0 上会失败。不要发布 `4.2.0-o1-test` 验证构建。
4. versionCode：测试版 18 / 26（已合并的 shadow 暂存版为 27）、已撤下的
   v3.3.7.2 为 31、v3.3.7.3 为 32、已撤下的 v3.3.7.4 为 33，均低于
   v4.0.0.0 的 40000 与 v4.0.1 的 40001，不能直接 `adb install -r` 覆盖
   升级；当前正式版 v4.2.0 为 40200（上一版 v4.1.2 为 40102、v4.1.1 为
   40101），验证用 `4.2.0-o1-test`（code 40201）可升级安装，但回到正式版前
   需先卸载。它由 `VERIFY_BETA=1` 构建、未发布。
5. 许可证：本项目 MIT；内置 LKM/管理器为 GPL-3.0（`NOTICE.md` 已列上游源码
   链接）；影子表 shim 与 status companion 为原创 GPL-2.0；Shizuku 库
   Apache-2.0。不要删除这些声明。
6. 仅供自有设备的安全研究；仓库已通过 `scripts/verify.sh` 的脱敏检查。
