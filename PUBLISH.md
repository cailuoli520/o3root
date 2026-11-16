# Publishing the repository (GitLab / Codeberg; GitHub suspended)

This tree is publish-ready: `main` branch, MIT license, third-party notices,
`scripts/verify.sh`, and no secrets or device identifiers — the script scans
both text and binaries. The earlier GitHub host is suspended: treat old GitHub
URLs, releases and issue numbers as historical and publish to the current
mirrors — **GitLab private primary** (`https://gitlab.com/125-group1/o3rrrr`)
and **Codeberg public second mirror** (`https://codeberg.org/zsw125/1`). See
`docs/MIRRORS.md` for the mirror map and the offline bundle.

## Current publication state (2026-11-17)

- `main` head: the v4.0.0.0 release commit (`git log -1`); tag `v4.0.0.0` → that
  commit. Tags `v3.3.7.4` (previous stable; its APK was withdrawn from the tree),
  `v3.3.7.3` (withdrawn earlier), `v3.3.7.2` (withdrawn earlier), `v3.3.6`,
  `v3.3.5`, `v3.3`, `v3.2`,
  `v3.2.1-console`, `v3.3.5-o1-test` and
  `v3.3.4-o1-test` (experimental O1) point at their own commits; earlier tags
  `v3.1.1` (`93618ac`) and `v3.1` (`db24088`) stay where they are.
- Releases: **v4.0.0.0** (**Oxygen Root**) is marked **Latest** with
  `o3root2-v4.0.0.0.apk` (14,341,716 B, sha256 `0068c417…2bc939`) and
  `SHA256SUMS.txt`. It is a **packaging/identity release**: the payload is
  **byte-identical** to v3.3.7.4 (`libo3p.so` 2,132,836 B sha256 `9f174f12…`,
  `o3p.bin` 94,112 B sha256 `fb296b0c…`, shadow shim 19,288 B sha256
  `1acab527…`) and the app-side device gates are identical, so the
  supported-device matrix and the risk profile do not change. New: a launcher
  icon (frosted near-white rounded tile (`#FAFEFF`), icy
  white-blue "O" ring `#CFEFFF → #7CC8F0`, bright azure subscript "2" (`#2AA8E8`), white
  monochrome layer) and the liquid-oxygen in-app palette, and the major
  version jump to 4.0.0.0 / versionCode 40000 because the accumulated
  behavioural surface is release-sized: the Oxygen Root rebrand + device
  header / LogBox verbosity filter / log sharing / auto-scroll fix (introduced
  in v3.3.7.4), reclaim v2: a multi-round
  reclaim engine (defaults 32 rounds × 80 ms, churn 1500) keeps the socket-pair
  skb spray as the default engine and adds a whole-8-KiB pipe engine
  (`O3P_RECLAIM=1`, `O3P_PIPES=1024`) used by `BAD_OFFSET_REPAIR`; the new
  `SAFE_ABORT` contract holds the zombie until reboot instead of reaping a task
  whose timer tree references a page the payload does not own (and writes
  `/data/local/tmp/o3p_safe_abort`; `O3P_LEGACY_REAP=1` is the unsafe debug
  escape hatch). The app is renamed to **Oxygen Root** and gained the device
  header lines, the display-only LogBox verbosity filter
  (`日志: 全部 / 重要 / 关键`), the `导出日志` share sheet through a read-only
  provider, and the SAFE_ABORT reboot-required UX. Measured by the maintainer
  on `yingtian` / OS4.0.21 (2026-11-16): 10 cold boots, **8/10 root**, 2
  `SAFE_ABORT` (both `NO_RECLAIM`), 0 panic observed, 1.9 attempts on average
  (2.12 on success), slowest cycle 81 s; the app end-to-end run hit a
  first-boot `SAFE_ABORT`, required a reboot, and the second boot loaded
  KernelSU within ~6 s (Enforcing, SukiSU Nova manager
  `LKM / 自定义 / 越狱模式`). The ≥ 90 % target is **not** met (80 % per cold
  boot; page retention is the root cause) and the optimisation is now
  **frozen** at this configuration: SLUB analysis showed the remaining
  `NO_RECLAIM` aborts come from the allocator retaining ~20 % of the victim
  slab pages (`cpu_partial`/`min_partial` defaults), and longer waits, more
  rounds, multi-CPU churn and a churn refactor were all measured within noise
  or worse, so no code change was adopted (the churn-refactor experiment is
  research-note-only; see `docs/research/SUCCESS-RATE.md`). `SAFE_ABORT`
  failure is **not** panic-free if the holding payload is killed — the
  reboot-required UX is the mitigation. **v3.3.7.4** (14,415,444 B, sha256
  `6d36561d…`) was the previous stable: its APK was withdrawn from `release/`
  and `SHA256SUMS.txt` when v4.0.0.0 shipped — it stays in git history at tag
  `v3.3.7.4`, do not re-upload it as Latest. **v3.3.7.3** (14,407,252 B,
  sha256 `069c6d9f…`) was the stable before that: it expanded the bundled
  KernelSU LKM
  set to four forks (adding SukiSU-Nova v3.0.0, tag 4) and selects the LKM by
  installed manager package; its APK was withdrawn from `release/` and
  `SHA256SUMS.txt` when v3.3.7.4 shipped — it stays in git history at tag
  `v3.3.7.3`, do not re-upload it as Latest. **v3.3.6** (14,243,344 B,
  sha256 `c53bc16b…`) is the previous stable release still shipped (O1 dual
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
  O1 testers should run the **v4.0.0.0 stable APK** (byte-identical payload to
  v3.3.7.4), which carries both O1 constants and the shadow mode for the two
  analysed kernels; the shadow flow and the O1 rootd fallback are behaviourally
  unchanged from v3.3.7.3/v3.3.7.4 (only the reclaim stage and the app UI
  moved, and v4.0.0.0 re-packages without changing them). The shadow staging build
  `3.3.6-o1-shadow-test` (versionCode 27) existed only on the unreleased
  `o1-ksu-shadow` branch; its work was merged into v3.3.7.2, so it is not a
  separate publication.
- The v3.1.1 APK moved out of the tree (it stays in git history at tag
  `v3.1.1`); v3.0 and v2.1 keep their APKs attached to their releases.
- `scripts/verify.sh` covers the v4.0.0.0 tree (release APK sha256 against
  `SHA256SUMS.txt`, versionName `4.0.0.0`, versionCode 40000, no console
  activity, unchanged payload/shim hashes); with `VERIFY_BETA=1` it also
  builds and checks a test variant (`4.0.0.0-o1-test`, versionCode 40001, not
  published).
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
  flow, not for O1; v4.0.0.0 adds no O1 code or payload change, so this status
  is unchanged. The other O1 hardware evidence is the legacy rootd-only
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

The built APKs are committed at `release/o3root2-v4.0.0.0.apk`,
`release/o3root2-v3.3.6.apk`, `release/o3root2-v3.3.5.apk`,
`release/o3root2-v3.3.apk`, `release/beta/o3root2-v3.2.1-console.apk` and
`release/test/o3root2-v3.3.5-o1-test.apk` (the previous
`release/test/o3root2-v3.3.4-o1-test.apk` stays as history, and v3.3.7.4 /
v3.3.7.3 stay in git history at tags `v3.3.7.4` / `v3.3.7.3`), each next to its
own `SHA256SUMS.txt`. Tag and push first:

```bash
git tag -a v4.0.0.0 -m "v4.0.0.0: Oxygen Root identity release, new icon, frozen success rate"
git push origin main v4.0.0.0
```

Earlier tags (`v3.3.7.4`, `v3.3.7.3`, `v3.3.6`, `v3.3.5`, `v3.3`, `v3.2.1-console`,
`v3.3.5-o1-test`, `v3.3.4-o1-test`) were pushed with their own releases and
stay where they are. Create the new release in the web UI, or with `glab`
(GitLab) / `gh` (a GitHub mirror, if one ever returns) — files are positional,
and the channel flag marks it Latest/pre-release:

```bash
glab release create v4.0.0.0 --name "Oxygen Root v4.0.0.0" --notes-file notes.md \
  release/o3root2-v4.0.0.0.apk release/SHA256SUMS.txt
# GitHub equivalent: gh release create v4.0.0.0 --title "Oxygen Root v4.0.0.0" \
#   --notes-file notes.md --verify-tag --latest \
#   release/o3root2-v4.0.0.0.apk release/SHA256SUMS.txt
```

The historical `v3.3.5-o1-test` pre-release and its files under `release/test/`
stay as they are; do not re-upload it as Latest, and do not publish the
verify-only `4.0.0.0-o1-test` test build.

The test APKs have versionCode 18 (console) and 26 (O1 test), the merged
shadow staging build had 27, the withdrawn v3.3.7.2 was 31, v3.3.7.3 was 32 and
the withdrawn v3.3.7.4 was 33 — all are **below** the published stable v4.0.0.0
(40000), so they do not install over a v4.0.0.0 install as a normal upgrade
(`adb install -r` fails with `INSTALL_FAILED_VERSION_DOWNGRADE`). The
verify-only `4.0.0.0-o1-test` variant (code 40001) does install over v4.0.0.0,
but uninstall it before returning to the release build. Uninstall the stable
build first for the older variants, or wait for the next test variant built by
`VERIFY_BETA=1` (not published). Keeping the committed copies makes
`scripts/verify.sh` reproducible; if you prefer Releases-only, delete the
`release/**/*.apk` files from git and relax that check first. Older releases:
`v3.1.1`, `v3.0` and `v2.1` have their APKs attached; `v3.1` has notes only.

## 3. Repository settings

- Description: `Shizuku-driven CVE-2026-98260 root + KernelSU loader for Xiaomi
  yingtian / lhasa (kernel 6.18.21)`
- Topics: `android`, `security-research`, `kernel`, `kernelsu`, `shizuku`,
  `cve-2026-98260`, `xiaomi`
- Enable Issues; keep CI on (GitLab CI / Forgejo Actions should run
  `scripts/verify.sh` like the old workflow did).
- Don't mark it as a template repository unless you want forks to carry history.

## 4. Licensing

- Our code: MIT (`LICENSE`).
- `payload/lkm/*.ko` and `app/assets/ksu-manager.apk` are unmodified upstream
  KernelSU-family builds (GPL-3.0); `NOTICE.md` and `third_party/NOTICE.md`
  link the corresponding sources. Keep these files accurate. The O1 shadow shim
  (`payload/shadow/o3ksu_shadow.c`) is original GPL-2.0 code with no
  third-party binary content.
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
3. `git tag v4.0.0.0 && git push origin v4.0.0.0`；在 Releases 上传
   `release/o3root2-v4.0.0.0.apk` + `release/SHA256SUMS.txt`（勾选 Latest）。
   v4.0.0.0（**Oxygen Root**）是**打包/身份发布**：载荷与 v3.3.7.4 逐字节相同
   （`libo3p.so` 2,132,836 B、`o3p.bin` 94,112 B，哈希不变），应用侧设备门禁
   不变，因此支持设备矩阵与风险面不变。新增默认启动图标（近白霜色圆角底、
   `#FAFEFF` 渐变、液氧渐变 “O” 圆环 `#CFEFFF → #7CC8F0`、亮青蓝下标 “2”
   `#2AA8E8`、单色图层），应用内配色同步改为液态氧（liquid-oxygen）方案
   （深色界面背景 `#060B12`、浅色 `#F2FAFF`），
   并把版本跳到 4.0.0.0 / versionCode 40000：v3.3.7.x 累积的行为面已达到
   正式版规模（Oxygen Root 改名 + 设备头部 / 日志过滤器 / 日志分享 / 滚动
   修复；reclaim v2；SukiSU-Nova 检测；实测 10 次冷启动 8/10）。成功率优化
   冻结在 v3.3.7.4 配置（SLUB 分析显示剩余 `NO_RECLAIM` 来自分配器保留约
   20% 的 victim slab 页；更长等待、更多轮次、多 CPU churn 与 churn 重构均
   在噪声内或更差，未采纳代码改动，churn 重构仅为研究记录），且挂起的载荷被
   杀死时 `SAFE_ABORT` 并非绝对安全。上一稳定版 v3.3.7.4（reclaim v2 +
   Oxygen Root UI）已从 `release/` 撤下并保留在 tag `v3.3.7.4`；更早的
   v3.3.7.3 同样在 tag `v3.3.7.3`；不要把它们重新传成 Latest。O1 行为不变
   （影子模式仍只配 tiann，rootd 仍是回退），影子模式社区实测一次（`jinghu` /
   OS4.0.5.0，2026-11-15：SELinux Enforcing、管理器显示 LKM 工作；维护者未
   复验）。历史预发布 `v3.3.5-o1-test` 保持原样：它只带旧版 O1
   `selinux_state` 常量，在 OS4.0.5.0 / 4.0.6.0 上会失败。不要发布
   `4.0.0.0-o1-test` 验证构建。
4. versionCode：测试版 18 / 26（已合并的 shadow 暂存版为 27）、已撤下的
   v3.3.7.2 为 31、v3.3.7.3 为 32、已撤下的 v3.3.7.4 为 33，均低于正式版
   40000，不能直接 `adb install -r` 覆盖升级；验证用 `4.0.0.0-o1-test`
   （code 40001）可升级安装，但回到正式版前需先卸载。它由 `VERIFY_BETA=1`
   构建、未发布。
5. 许可证：本项目 MIT；内置 LKM/管理器为 GPL-3.0（`NOTICE.md` 已列上游源码
   链接）；影子表 shim 为原创 GPL-2.0；Shizuku 库 Apache-2.0。
   不要删除这些声明。
6. 仅供自有设备的安全研究；仓库已通过 `scripts/verify.sh` 的脱敏检查。
