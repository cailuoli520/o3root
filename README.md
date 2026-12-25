# Oxygen Root

> English version: [`README.en.md`](README.en.md). 若中英文存在差异，以中文主版为准。
>
> 自 v3.3.7.4 起应用与发布名称统一为 **Oxygen Root**，当前版本 **v4.4.4**（2026-12-25），Android 包名保持 `o3.st.root1`。
>
> 私有主镜像：<https://gitlab.com/125-group1/o3rrrr>；公开镜像：<https://codeberg.org/zsw125/1>。原 GitHub 页面已停用（suspended），历史链接仅供存档。镜像说明见 [`docs/guides/MIRRORS.md`](docs/guides/MIRRORS.md)。

[![license](https://img.shields.io/badge/license-MIT-3DA639)](LICENSE)
[![platform](https://img.shields.io/badge/Android%2017-kernel%206.18.21-3DDC84)](docs/tech/ARCHITECTURE.md)
[![devices](https://img.shields.io/badge/devices-yingtian%20%7C%20lhasa-3DDC84)](docs/tech/ARCHITECTURE.md)

面向小米 **yingtian**（Pad 9 Pro Max）与 **lhasa**（小米 18 Fold）HyperOS 4（Android 17，内核 `6.18.21`）的单次启动临时提权与 KernelSU 加载工具。应用以普通 Android APK 形态运行，通过 [Shizuku](https://github.com/RikkaApps/Shizuku)（shell 模式）执行本机提权载荷，并按已安装的管理器加载匹配的 KernelSU 系 LKM——**无需电脑、无需解锁 Bootloader、不修改系统分区**。

> **安全研究 / 教育 / 自有设备维护用途**：仅对当前这次开机（boot）生效，重启即清除所有临时内核状态。请只在你本人拥有的设备上使用，使用前必读 [`docs/guides/SECURITY.md`](docs/guides/SECURITY.md)。
>
> **Agent / 自动化贡献者**：先读 [`AGENTS.md`](AGENTS.md)（架构边界、构建命令、红线）与 [`docs/ops/AGENT_HANDOFF.md`](docs/ops/AGENT_HANDOFF.md)（实测状态与待办），提交前必跑 `bash scripts/verify.sh`。

## 当前状态（v4.4.4）

| 项目 | 说明 |
|---|---|
| **最新发布** | **v4.4.4**（[`release/o3root2-v4.4.4.apk`](release/o3root2-v4.4.4.apk)，14,702,472 B，sha256 `c99d215a64fd0c4ee344192b9e8758204b7c214f248c0a8eb8091a4c46ada58b`，versionCode `40404`，官方证书 `CN=Ennea O3V2 Patched`）。修复 Wacom 链下 AVF Linux 终端 `vsock` 创建失败（`fsfix.ko` 同步恢复 `selinux_state.policycap[]`），并将 `yingtian` beta Wacom 链转正为主链（`o3w` 按 `ro.product.device` 置 `verified=1`，`lhasa` beta 保持候选隔离）；可直接覆盖 `v4.4.3`（若设备已装 `v3.3.2` 管理器需先卸载再装内置 `v3.3.1` 管理器，否则管理器无标签页）。 |
| **默认提权链** | Shizuku shell → CVE-2026-98260 → `o3selhide` companion → KernelSU LKM（tiann v3.3.1 / Next / Ultra / Nova）→ `@o3p_rootd`。仅适用于旧 O3 内核（`g805aa6adea19`；Beta `gc3cd730ba182` 已修复该洞并自动禁用）。冷启动历史测量成功率 **8/10**（已冻结，触发 `SAFE_ABORT` 时需重启后重试）；详细演变见 [`CHANGELOG.md`](CHANGELOG.md)。 |
| **可选 Wacom 链** | 默认**关闭**的实验性第二路径（`CVE-2026-99491` 家族自研，无僵尸进程/无 POSIX timer）。支持旧 O3 内核与 Beta `gc3cd730ba182` 内核（Beta 内核唯一允许路径）；开启后强制使用内置自适应 LKM（不加载自定义 `.ko`）；**O1 影子模式下禁用该开关**。 |
| **伴生隐藏模块** | `assets/o3selhide.ko`（v4.4.3 起沿用至 v4.4.4，262,304 B，`7a98a707…`）在 KernelSU 之前加载，提供 SELinux status 伪造、`access` seqno 改写、自隐藏、`selinux_inode_setxattr` 标签规范化及可选的 LSPosed / `execmem` / `apk_data` 处理；通过选项卡开关按内核代际独立控制（旧 O3 默认开可手动关、Beta 默认安全关由用户自选、O1 固定关）。 |
| **目标与实测范围** | • **yingtian**（Pad 9 Pro Max）：旧内核（`OS4.0.16`–`OS4.0.21`）默认链与 Wacom 链均已实测；Beta 内核（`OS4.0.100.1` / `gc3cd730ba182`）已完成 `v4.4.4` Wacom 主链（`verified=1`）覆盖升级、冷重启提权与 `Enforcing` 下 AVF Linux 终端启动/强停/再启动实测（Duck / Maple 沿用同二进制 `o3selhide.ko` 证据）。<br>• **lhasa**（18 Fold，`OS4.0.26.0` / `OS4.0.100.1`）：与 yingtian 同内核镜像，门禁放行，**未独立真机验证**。<br>• **O1**（`dijun` / `jinghu` / `violin`）：实验性。两代已分析内核支持影子系统调用表加载 tiann v3.3.1 LKM（`jinghu` OS4.0.5.0 有社区一次成功记录，维护者未复验）；其余同系列内核回退 `@o3p_rootd`（Permissive、无 KSU）。 |
| **持久性** | **无**（不写分区、`vbmeta` 与 Verified Boot 状态不变；重启恢复原状）。 |

## 快速开始

1. **准备 Shizuku**：安装 Shizuku 并通过「无线调试」以 **shell 模式**启动（验证 `shizuku_plus_server` 为 `uid=2000 u:r:shell:s0`，不可用 root 模式）。
2. **安装本应用与管理器**：安装 [`release/o3root2-v4.4.4.apk`](release/o3root2-v4.4.4.apk)（推荐同时安装 KernelSU v3.3.1 / KernelSU-Next / SukiSU-Nova；缺失时 App 可引导安装内置 `v3.3.1` 管理器。**若从 `v4.4.2` 升级且已装 `v3.3.2` 管理器，请先卸载 `v3.3.2` 管理器再通过本应用安装内置 `v3.3.1`**）。
3. **授权并执行**：打开 **Oxygen Root**，首次点击按钮授予 Shizuku 权限后界面会刷新状态，**再次点击按钮**开始运行（默认等待约 20–120 秒）。
4. **查看结果与恢复**：成功后界面显示 5 行状态汇总与 **打开 KernelSU**；在设备端 `getenforce` 应为 `Enforcing`、`/proc/modules` 含 `kernelsu`、`o3selhide` 不可见。**退出提权状态只需重启设备。**

## 限制与安全边界

- **非 100% 成功率与 `SAFE_ABORT`**：默认链在 `yingtian` 冷启动实测约 80%（8/10）；若内核页未归还分配器，载荷会安全中止并显示「重启设备后重试」，在 `boot_id` 变化前禁止重跑（强制杀掉持有进程仍有触发重启/panic 的风险）。
- **默认链禁止开启 ADB Root**：默认僵尸链环境下在管理器开启 ADB Root 会导致 XRING 内核挂死；仅 Wacom 链下实测正常。
- **ABI 与验证边界**：内置 LKM 基于 `android17-6.18.32` 重链接运行于 `6.18.21`，属于研究态；O1 自适应模式、O1 自定义 `.ko` 与 `lhasa` 均缺乏独立真机验证，只可在可随时线刷/重置的自有测试设备上运行。
- **不提供担保**：本仓库自有源码采用 [MIT 协议](LICENSE) 发布；内置上游 KernelSU LKM/管理器 APK 为 GPL-3.0，影子垫片、伴生模块与 `o3w` 为 GPL-2.0（详见 [`NOTICE.md`](NOTICE.md) 与 [`third_party/NOTICE.md`](third_party/NOTICE.md)）。软件按“现状”提供，作者不对任何设备故障或数据损失承担责任。

## 文档导航

| 分类 | 文档 | 说明 |
|---|---|---|
| **总览与变更** | [`CHANGELOG.md`](CHANGELOG.md)（[EN](CHANGELOG.en.md)）<br>[`SECURITY.md`](SECURITY.md)（[EN](SECURITY.en.md)）<br>[`NOTICE.md`](NOTICE.md)（[EN](NOTICE.en.md)） | 全版本变更与 hash 归档、安全漏洞报告渠道、第三方开源许可声明 |
| **用户与构建指南** | [`docs/guides/BUILD.md`](docs/guides/BUILD.md)（[EN](docs/guides/BUILD.en.md)）<br>[`docs/guides/SECURITY.md`](docs/guides/SECURITY.md)（[EN](docs/guides/SECURITY.en.md)）<br>[`docs/guides/TESTING_O1.md`](docs/guides/TESTING_O1.md)（[EN](docs/guides/TESTING_O1.en.md)）<br>[`docs/guides/MIRRORS.md`](docs/guides/MIRRORS.md)（[EN](docs/guides/MIRRORS.en.md)） | 无 Gradle 完整构建与校验、完整威胁模型与清理清单、O1 测试指引、镜像与离线仓库包 |
| **技术架构与专题** | [`docs/tech/ARCHITECTURE.md`](docs/tech/ARCHITECTURE.md)（[EN](docs/tech/ARCHITECTURE.en.md)）<br>[`docs/tech/PROFILES.md`](docs/tech/PROFILES.md)（[EN](docs/tech/PROFILES.en.md)）<br>[`docs/tech/O1_KERNELSU_SHADOW.md`](docs/tech/O1_KERNELSU_SHADOW.md)（[EN](docs/tech/O1_KERNELSU_SHADOW.en.md)）<br>[`docs/tech/COMPANION.md`](docs/tech/COMPANION.md)（[EN](docs/tech/COMPANION.en.md)）<br>[`docs/tech/PRIOR_ART.md`](docs/tech/PRIOR_ART.md)（[EN](docs/tech/PRIOR_ART.en.md)） | 利用链与 v4.4.4 App 架构、O3/O1 配置策略、O1 影子表原理、伴生模块兼容性、先驱研究致谢 |
| **专题研究** | [`docs/research/README.md`](docs/research/README.md)（[EN](docs/research/README.en.md)） | CVE-2026-99491（Wacom）、KernelSU `selinux_hide` 失效分析、成功率与回收机理研究 |
| **子模块说明** | [`payload/README.md`](payload/README.md)（[EN](payload/README.en.md)）<br>[`payload/shadow/README.md`](payload/shadow/README.md)（[EN](payload/shadow/README.en.md)）<br>[`tools/README.md`](tools/README.md)（[EN](tools/README.en.md)）<br>[`third_party/NOTICE.md`](third_party/NOTICE.md)（[EN](third_party/NOTICE.en.md)） | C 载荷参数与状态、O1 影子垫片模块、OTA/BTF 分析脚本、第三方组件细目 |
| **Agent 与运维** | [`AGENTS.md`](AGENTS.md) · [`docs/ops/AGENT_HANDOFF.md`](docs/ops/AGENT_HANDOFF.md) · [`docs/ops/PUBLISH.md`](docs/ops/PUBLISH.md) | 贡献者不变量、当前实测与待办交接、Codeberg/GitLab 发版手册（单语中文） |
| **历史与实证** | [`docs/history/README.md`](docs/history/README.md) · [`docs/evidence/o1-shadow-success-2026-11-15/README.md`](docs/evidence/o1-shadow-success-2026-11-15/README.md) · [`experiments/README.md`](experiments/README.md) | 分类冻结的历史研发报告、社区 O1 影子模式实证截图、v3 原型说明 |
