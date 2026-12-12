# 安全策略

> English version: [`SECURITY.en.md`](SECURITY.en.md). 若中英文存在差异，以中文主版为准。

## 适用范围

本项目**按设计包含针对特定固件家族的本地提权研究工具**，“工具能取得本地 root”本身属于预期行为而非安全漏洞。我们关注的安全问题包括：

- **非预期的持久性**：重启后仍残留 root、KernelSU 或 SELinux 宽容态（按设计，重启应清除全部临时内核态）；
- **预期外的数据损坏**：文档所述内核内存写入范围之外的文件系统或数据破坏；
- **`@o3p_rootd` 暴露**：抽象 socket 必须仅监听 `@o3p_rootd` 并通过 `SO_PEERCRED` 严格限制为 uid `0` / `2000`；
- **信息泄漏**：仓库文件或默认输出中意外包含密钥、设备序列号、Wi-Fi 凭据或维护者本机路径。

## 漏洞与问题报告

原 GitHub 仓库目前处于停用（suspended）状态，**请勿再使用 GitHub Security tab**，也**不要**在公开 Issue 中直接披露未脱敏日志或未修复的安全漏洞细节。请通过以下方式联系：

1. 在公开镜像仓库（Codeberg：<https://codeberg.org/zsw125/1>）或维护者私密沟通渠道请求私密报告通道（公开留言仅简要请求私信方式，勿附技术细节与敏感信息）；
2. 提供 App 版本、设备代号、系统版本号（`Build.FINGERPRINT`）、内核版本（`uname -r`）与最小复现步骤，并务必移除序列号、SSID/BSSID 及个人凭据。

## 支持版本与风险说明

仅支持当前最新正式版本（v4.4.2）。完整的威胁模型、运行时修改清单与重启恢复步骤见 [`docs/guides/SECURITY.md`](docs/guides/SECURITY.md)。
