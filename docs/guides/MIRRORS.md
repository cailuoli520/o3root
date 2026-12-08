# 镜像与分发说明

> English version: [`MIRRORS.en.md`](MIRRORS.en.md). 若中英文存在差异，以中文主版为准。

原公开 GitHub 仓库（`zsw125/o3root`）目前处于停用状态，完整 Git 历史、分支与发布标签已保存在本地及以下镜像中。

## 代码镜像

| 位置 | 访问属性 | 说明 |
|---|---|---|
| `https://gitlab.com/125-group1/o3rrrr` | 私有 | 主镜像（注意：v4.3.2–v4.4.1 期间未自动推送） |
| `https://codeberg.org/zsw125/1` | 镜像源 | 当前公开版本（含 v4.3.2 / v4.3.3 / v4.4.0 / v4.4.1）主发布源 |
| 离线 bundle | 本地备份 | `o3root-all-*.bundle`（完整分支与历史 tag） |

从离线 bundle 恢复仓库并推向新远端：

```bash
git clone o3root-all-*.bundle o3root
cd o3root
git remote set-url origin <mirror-url>
git push --mirror origin
```

## 构建产物与安装包

正式发布 APK 提交在仓库 `release/` 目录，并附带 `release/SHA256SUMS.txt` 与 `release/RELEASE_NOTES_v*.md`；历史测试包保留在 `release/test/` 与 `release/beta/`。网盘分发包使用同一产物与独立校验清单。从源码构建和自检步骤见 [`BUILD.md`](BUILD.md)。

## 历史 Issue 归档

早期 GitHub Issue #2 / #3（含社区测试反馈与附件索引）保存在离线备份旁的 `ISSUE-HISTORY.md`；因包含第三方上传数据，不直接入库。
