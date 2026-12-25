# 发布与运维手册（Codeberg / GitLab）

> 本手册面向维护者（单语中文）。镜像背景与离线包说明见 [`docs/guides/MIRRORS.md`](../guides/MIRRORS.md)。
> 原 GitHub 仓库已停用（suspended），所有旧 GitHub 链接仅作历史存档，勿作为发布目标。

## 1. 当前发布态（2026-12-25）

- **当前最新版本**：**v4.4.4**，从 `main` 打 tag `v4.4.4` 发布到 **Codeberg**（`https://codeberg.org/zsw125/1/releases/tag/v4.4.4`）。
- **核心产物**：
  - `release/o3root2-v4.4.4.apk`（14,702,472 B，sha256 `c99d215a64fd0c4ee344192b9e8758204b7c214f248c0a8eb8091a4c46ada58b`，versionCode `40404` / `4.4.4`，官方证书 `CN=Ennea O3V2 Patched` / `454260ca…09953`）
  - `release/SHA256SUMS.txt`
  - `release/RELEASE_NOTES_v4.4.4.md`
  - `release/SHORT_CHANGELOG_v4.4.4.md`
- **镜像同步边界**：v4.3.2–v4.4.4 均以 Codeberg 为公开主发布源（网盘同步 05 更新包与 04 源码包）；**GitLab 私有镜像**（`https://gitlab.com/125-group1/o3rrrr`）在这些版本未自动推送，需另行授权后再推。
- **Codeberg 可见性注意**：API 若显示仓库为 private，公开访问策略需由仓库所有者显式决定，勿擅自修改权限设置。

## 2. 仓库初始化与远端配置

新建空远端仓库（勿勾选初始化 README / LICENSE / .gitignore）后推送 `main` 与历史 tag：

```bash
git remote add codeberg ssh://git@codeberg.org/zsw125/1.git
git push codeberg main --tags

# 如获得授权同步私有主镜像 GitLab：
git remote add origin https://gitlab.com/125-group1/o3rrrr.git
git push -u origin main --tags
```

若使用 HTTPS + PAT 推送，需具备仓库写权限（GitLab `write_repository` / Codeberg repository write），切勿把带 token 的 URL 写入任何文件或日志。

## 3. 发版标准流程

1. **构建与静态自检**：
   - 使用官方发布证书（`CN=Ennea O3V2 Patched`）执行 `app/build.sh`（勿用测试版或本地调试证书覆盖 `release/`）；
   - 将产物拷贝为 `release/o3root2-vX.Y.Z.apk`（不再保留中间 RC 副本入库）；
   - 更新 `release/SHA256SUMS.txt`、新增 `release/RELEASE_NOTES_vX.Y.Z.md` 与 `release/SHORT_CHANGELOG_vX.Y.Z.md`，同步更新 [`CHANGELOG.md`](../../CHANGELOG.md)（及其 `.en.md`）、[`README.md`](../../README.md)（及其 `.en.md`）、[`AGENTS.md`](../../AGENTS.md)、[`docs/ops/AGENT_HANDOFF.md`](AGENT_HANDOFF.md) 及其余带当前版本基线的双语活跃文档（`SECURITY(.en).md`、`NOTICE(.en).md`、`docs/guides/{BUILD,SECURITY,TESTING_O1,MIRRORS}(.en).md`、`docs/tech/{ARCHITECTURE,COMPANION,PROFILES,O1_KERNELSU_SHADOW}(.en).md`、`payload/README(.en).md`、`payload/shadow/README(.en).md`）；
   - 运行 `bash scripts/verify.sh`（Windows Git Bash 下用 `PY=python`）确认全项通过且无敏感串/断链。
2. **打标签与推送**（确认工作树干净后执行）：

   ```bash
   git tag -a v4.4.4 -m "release: v4.4.4"
   git push codeberg main v4.4.4
   ```

3. **创建 Release 并回读校验**：
   - 上传 `release/o3root2-vX.Y.Z.apk`、`release/SHA256SUMS.txt` 与 `release/RELEASE_NOTES_vX.Y.Z.md`；
   - **不要**上传 `VERIFY_BETA=1` 生成的内部测试包（如 `4.4.4-o1-test`），也不要把历史测试版 `v3.3.5-o1-test` 重新设为 Latest；
   - 发布后从网页下载 APK 重新计算 SHA-256，确认与 `release/SHA256SUMS.txt` 逐字节一致。

### 3.1 发布后短日志（每次正式发布必做）

每次正式发布完成后，**必须**对比上一个正式发布 tag（不是 RC/内部版）并写一条短日志：

- 文件：`release/SHORT_CHANGELOG_vX.Y.Z.md`
- 长度：3–6 条用户可见变化，按“界面 / 状态 / 日志 / 兼容性”归类；不写内部重构、文档搬迁、测试细节，也不复制 `RELEASE_NOTES` 全文。
- 结尾必须写升级与边界：同包名/签名、能否覆盖安装、payload/companion/o3w 是否变化、已知失败路径或未验证机型。
- 在 `CHANGELOG.md` 与 `CHANGELOG.en.md` 本版段顶部加一行链接；给用户的发布回复里附同一短日志。
- 示例：`release/SHORT_CHANGELOG_v4.4.4.md`（v4.4.3 → v4.4.4，修复 Wacom AVF `policycap` 与 `yingtian` beta Wacom 转正）。

## 4. versionCode 与覆盖安装规则

- v4.0.0.0 起 `versionCode` 跃升至 `40000+`（v4.3.2=`40302`、v4.3.3=`40303`、v4.4.0=`40400`、v4.4.1=`40401`、v4.4.2=`40402`、v4.4.3=`40403`、v4.4.4=`40404`），且延续同一正式签名与包名 `o3.st.root1`，可原地 `adb install --no-incremental -r` 覆盖升级（保留 `firstInstallTime` 与 Wacom/KO 偏好）。
- 本地 `VERIFY_BETA=1` 验证包（如 `4.4.4-o1-test / 40405`）`versionCode` 高于同代正式版，恢复正式版前必须先卸载测试包，否则系统报 `INSTALL_FAILED_VERSION_DOWNGRADE`。
- 历史上已从 `release/` 撤回的旧包（如 `v3.3.7.2`、`v3.3.7.3`、`v3.3.7.4`）仅保留在 git tag 历史中，不重新放回 `release/`。

## 5. 仓库设置与合规检查

- **Description 建议**：`Shizuku-driven CVE-2026-98260 root + KernelSU loader for Xiaomi yingtian / lhasa (kernel 6.18.21); optional experimental Wacom HID UAF chain on yingtian`
- **Topics**：`android`, `security-research`, `kernel`, `kernelsu`, `shizuku`, `cve-2026-98260`, `cve-2026-99491`, `xiaomi`
- **CI**：建议启用并执行 `scripts/verify.sh`。
- **许可证核对**：自研源码 MIT（[`LICENSE`](../../LICENSE)）；[`payload/lkm/`](../../payload/lkm/) 与 `app/assets/ksu-manager.apk` 为 GPL-3.0（上游源码见 [`NOTICE.md`](../../NOTICE.md) / [`third_party/NOTICE.md`](../../third_party/NOTICE.md)）；`o3ksu_shadow.c` 与 `o3selhide.c` 为原创 GPL-2.0；Shizuku 客户端库为 Apache-2.0。
- **安全声明**：勿删除 [`SECURITY.md`](../../SECURITY.md) 与 [`docs/guides/SECURITY.md`](../guides/SECURITY.md) 中的风险与免责声明。
