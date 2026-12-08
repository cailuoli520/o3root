# docs/history — 历史归档与早期记录（只读）

本目录保存按性质分类的历史研究、里程碑与流水账文档。所有文件均为**冻结档案（不再同步更新）**，仅供参考与审计追溯。
现行主线（v4.4.0）请从以下文档开始：

- 项目总览与导航：[`README.md`](../../README.md)
- 现行系统架构：[`docs/tech/ARCHITECTURE.md`](../tech/ARCHITECTURE.md)
- 版本演变记录：[`CHANGELOG.md`](../../CHANGELOG.md)
- 维护者与 Agent 交接：[`docs/ops/AGENT_HANDOFF.md`](../ops/AGENT_HANDOFF.md)

## 1. 早期探索与证伪（`exploration/`）

| 文件 | 日期 | 分类说明 |
|---|---|---|
| [`exploration/ALTERNATIVE_ROOT_DIRECTIONS.md`](exploration/ALTERNATIVE_ROOT_DIRECTIONS.md) | 2026-10-23 | 发现 CVE-2026-98260 前的替代路线评估（当时误以为只能解锁 + Magisk） |
| [`exploration/CVE-2026-98260_FEASIBILITY.md`](exploration/CVE-2026-98260_FEASIBILITY.md) | 2026-10-23 | CVE-2026-98260 初版可行性报告（仅零写原语时点，后续已被指针写与完整利用链取代） |
| [`exploration/OTA_4.0.16_KERNEL_REPORT.md`](exploration/OTA_4.0.16_KERNEL_REPORT.md) | 2026-10-23 | `yingtian` OS4.0.16.0 OTA 提取与 EnneaO3V2 核验（内核常量仍可参考；EnneaO3V2 审计已过时） |

## 2. 已被取代的阶段方案（`milestones/`）

| 文件 | 日期 | 分类说明 |
|---|---|---|
| [`milestones/ROOT_ACHIEVED_OS4.0.16.md`](milestones/ROOT_ACHIEVED_OS4.0.16.md) | 2026-10-24 | 初代 shell 域 `t32` 载荷完整 root 达成实证（早于 App 集成与 KernelSU 加载） |
| [`milestones/V3_SINGLE_REAP_DESIGN.md`](milestones/V3_SINGLE_REAP_DESIGN.md) | 2026-10-25 | `exp/v3-tracepoint` 分支的 single-reap 方案设计（三次 panic 后已废弃；v3.0 改用 two-reap，保留英文原稿） |

## 3. 原始开发与交接流水账（`logs/`）

| 文件 | 范围 | 分类说明 |
|---|---|---|
| [`logs/DEVLOG_v1.5_to_v4.1.md`](logs/DEVLOG_v1.5_to_v4.1.md) | v1.5 – v4.1.0 | 早期一体化 APK 原始开发日记（原 `docs/APP_O3_ROOT.md`，保留早期 `work/`/`app5/` 目录称呼） |
| [`logs/HANDOFF_ARCHIVE_v2_to_v4.2.md`](logs/HANDOFF_ARCHIVE_v2_to_v4.2.md) | v2.0 – v4.2.0 | 从原 `AGENT_HANDOFF` 剥离的逐版交接与实测流水账归档 |

## 4. 其它仓库位置的历史或实证文件

- **不可变实机证据**：[`docs/evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md)（2026-11-15 社区首次 O1 影子模式成功截图与日志转录，属原始实证，非过时文档）。
- **合并前原型代码与说明**：[`experiments/README.md`](../../experiments/README.md)（`exp/v3-tracepoint` 分支原型代码随源码同目录保留，已冻结）。
- **先驱研究与致谢**：[`docs/tech/PRIOR_ART.md`](../tech/PRIOR_ART.md)。
