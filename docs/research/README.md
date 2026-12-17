# 技术研究与实验分析索引

> English version: [`README.en.md`](README.en.md). 若中英文存在差异，以中文主版为准。

本目录存放支撑项目路线演进、备选提权方案、页回收稳定性与隐藏兼容性的专项研究文档（与实时工程契约分开；架构与配置档规格见 [`../tech/ARCHITECTURE.md`](../tech/ARCHITECTURE.md) 与 [`../tech/PROFILES.md`](../tech/PROFILES.md)）。

## 研究主题

| 文档 | 主题 | 当前定位（`v4.4.0` 基线） |
|---|---|---|
| [`CVE-2026-99491.md`](CVE-2026-99491.md)（[`en`](CVE-2026-99491.en.md)） | Wacom HID UAF 备选链可行性、panic 模型对比与 M5/M5b 集成 | 已在 v4.2.0 集成至可选实验性 `o3w` 链（仅 O3 `yingtian`，默认关闭，支持经校验的自定义 `.ko`（失败自动回退内置）；O1 影子模式自 v4.3.3 起显式禁用）；含 `o3w` 链下 ADB Root 验证说明 |
| [`SELINUX_HIDE.md`](SELINUX_HIDE.md)（[`en`](SELINUX_HIDE.en.md)） | XRING EL2 只读保护下 `selinux_hide` 失效根因与 companion 演进（v4.1.1 seqno 改写） | 记录上游 `selinux_hide` 失效分析与 v4.1.1 companion 解决路线；现行 v4.3.2 `enable_lsp` 门控与 v4.4.0 App 策略见 [`../tech/COMPANION.md`](../tech/COMPANION.md) |
| [`SUCCESS_RATE.md`](SUCCESS_RATE.md)（[`en`](SUCCESS_RATE.en.md)） | 页回收确定性、reclaim v2 演进与 10 次冷启动实测 | reclaim v2 已在 v3.3.7.4 合入（`8/10` 成功、`2` 次 `SAFE_ABORT`、`0` panic），后续成功率优化已按 SLUB 结论冻结 |

## 相关归档

- 早期探索路线、CVE-2026-98260 可行性底稿及 OTA 内核分析已归档至 [`../history/README.md`](../history/README.md)。
- 内核级实验 PoC 说明（已冻结参考，非主线发布部分）见 [`../../experiments/README.md`](../../experiments/README.md)。
