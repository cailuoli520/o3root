# 成功率根因分析：页回收确定性与安全中止

> English version: [`SUCCESS_RATE.en.md`](SUCCESS_RATE.en.md). 若中英文存在差异，以中文主版为准。

状态：**reclaim v2 已于 v3.3.7.4 合入默认 CVE-2026-98260 链**，并原样沿用至当前 **v4.4.0**（`yingtian` 冷启动实测 **8/10** 成功、`2/10` `SAFE_ABORT`、`0` panic）。根据下文 SLUB 滞留分析，进一步的 churn 优化已**冻结**，仅保留技术储备记录。§1–§6 保留 2026-11-16 调研原文，后半部分记录 v3.3.7.4 落地状态与 10 次冷启动实测数据。

## 摘要

- 对 `OS4.0.21` 一次导出日志（3 轮 × 6 次尝试，共 18 次）的拆解显示：**UAF 竞态命中 17/18 (94%)，但页回收仅命中 4/17 (24%)**，`NO_RECLAIM` 占 10/18 (56%)、`BAD_OFFSET` 占 3/18 (17%)。**瓶颈在页回收而非竞态本身。**
- `OS4.0.16` / `OS4.0.19` / `OS4.0.21` 的内核镜像逐字节相同（`sha256 cde87cd7…`），所谓 4.0.21 “退化”来自用户态服务/分配器环境噪音增加，而非内核改动。
- panic 根因不是竞态失败，而是**对未确认归属的页执行无条件收尸（reap）**：当 reclaim 失败而定时器树已损坏时，`benign_cleanup()` 仍 `waitpid` 触发 `release_task → posix_cpu_timers_exit → rb_next` 解引用垃圾指针。
- 因此引入 **reclaim v2**（B/C/D/E）：永不收尸未验证页面（改以 `SAFE_ABORT` 抱住僵尸并提示重启）、缩短喷页前关键路径、增加全 8 KiB 覆盖的 pipe 跨缓存回收以及多轮回收尝试。

## 1–3. 初始失败分布、panic 面与关键路径问题

| 阶段 / 类别 | 次数（共 18 次） | 说明 |
|---|---|---|
| UAF 竞态产生 A/TASK/PTASK | 17/18 (94%) | 竞态几乎必中 |
| `FAKE_TREE_ARMED` | 4/17 (24%) | 验证页确属己方；最终第 3 轮取得 stage 1 |
| `NO_RECLAIM` | 10/18 (56%) | 页释放后未落入我方喷射 |
| `BAD_OFFSET` | 3/18 (17%) | 目标节点位于页尾 `0x110` 字节内（超出 7,872 B skb 上限） |
| `NO_UAF_TRIGGER` | 1/18 | 竞态未触发 |

崩溃取证（2026-11-16 02:21:17，`XR_AP_PANIC`）：子进程 `exit_itimers()` 首次删除已破坏红黑树；若在未确认页面归属的情况下由父进程或 `init` 执行第二次 `release_task → posix_cpu_timers_exit`，`rb_next` 会踩中无效地址触发 kernel panic。

旧版在僵尸形成与 `spray_cpus()` 之间需串行读 48 MiB trace、kprobe 泄漏、8,000 次 timer churn 及 800 ms 等待，留出 0.5–1.5 s 窗口让系统服务抢走刚释放的 order-1 slab 页。

## 4–6. reclaim v2 设计方案与现状（v3.3.7.4 合入，沿用至 v4.4.0）

| 组件 | 方案内容 | 在 v3.3.7.4–v4.4.0 中的实现状态 |
|---|---|---|
| A. Permissive 下跳过 stage 0 | 仅设计，若已 Permissive 直接从 stage 1 开始 | 未实现 |
| B. **`SAFE_ABORT`**（核心护栏） | 仅当伪造页标记与节点字段校验通过才收尸；否则抱住僵尸、输出 `SAFE_ABORT reason=…` 并写 `/data/local/tmp/o3p_safe_abort`，App 提示“重启设备后重试” | **已实现并作为默认逻辑** |
| C. 缩短喷页前路径 | 缩短释放等待并在 RCU 释放窗口内循环尝试 | **已实现** |
| D. **Pipe 全 8 KiB 跨缓存回收** | 利用无 `skb_shared_info` 尾开销的 pipe 页覆盖完整 8 KiB，消除结构性 `BAD_OFFSET`（出现 `BAD_OFFSET_REPAIR` 自动切换） | **已实现**（每轮 1024 pipes × 2 页） |
| E. 多轮回收循环 | 持住僵尸下按 `O3P_ROUNDS=32` / `O3P_ROUNDMS=80ms` / `O3P_CHURN_ROUND=1500` 反复分配校准并校验 | **已实现** |
| F. 冷启动压测套件 | 每次冷启动单次运行自动统计命中率 | **已执行 10 次冷启动验证** |
| G. 红黑树形态加固 | 使首次擦除即终止第二次遍历（`AGENT_HANDOFF` 遗留研究项） | 未实现 |

> [!WARNING]
> **`SAFE_ABORT` 只是延后风险**：若在触发 `SAFE_ABORT` 后强杀载荷进程、触发 OOM 或硬强制重启，僵尸进程会托管给 PID 1 (`init`)，`init` 的 `wait4` 仍可能触发 `rb_next` panic。因此 App 会在界面锁定并引导受控重启。

## 实测数据：10 次冷启动（`yingtian` / OS4.0.21，2026-11-16）

裸 `o3p.bin`（默认 `skb` + pipe 兜底、`rounds=32`、`roundms=80`、`churn_round=1500`）单次运行结果：

- **成功率**：**8/10 (80%)** 成功、**2/10 (20%)** `SAFE_ABORT`（均为 `NO_RECLAIM`）、0 超时、0 panic；
- **平均尝试次数**：整体 `1.9` 次，成功路径 `2.12` 次；
- **端到端验证**：v3.3.7.4 App 在首次冷启动命中 `SAFE_ABORT` 提示重启、干净重启后第二次冷启动 6 秒内加载 KernelSU 与管理器并保持 SELinux Enforcing，无新 panic 记录。

## `NO_RECLAIM` 根因：SLUB 滞留空 slab（2026-11-17）

`/proc/slabinfo` 显示 `posix_timers_cache` 为 **order-1 slab**（每页块 21 个 384 B 对象）。在默认 `cpu_partial=52`、`min_partial=5` 下，SLUB 会留存约 **20%** 的空 slab 而不退还给伙伴系统（`alloc` 101–111 个 slab 后仍滞留 21–22 个）。这 **~20% 滞留率恰好吻合 2/10 冷启动 `SAFE_ABORT` 比例**，且属于吸收态，延长回收窗口（例如 `96×200ms` 的 variant A，仅 5/6）无法改善；写入 sysfs `cpu_partial=0` / `shrink` 虽可强制释放但需要 root 权限，无法用于首次提权。

### 成对 A/B 实验与冻结决策

针对全 CPU churn（`O3P_CHURN_ALLCPU`）的成对冷启动对比（各 12 次）：
- 默认 churn 重构版 `6/6` vs 原版 v3.3.7.4 `4/6`（Fisher 双侧 `p ≈ 0.46`，统计学不显著）；
- 启动时机（boot 后 +2s vs +25s）均为 `5/6`，无差异。

因此自 v4.0.0.0 起至当前 **v4.4.0**，默认链载荷**保持冻结 v3.3.7.4 的已验证 reclaim v2 配置，不再合入额外的实验性 churn 改动**。相关文档与源码见 [`../tech/ARCHITECTURE.md`](../tech/ARCHITECTURE.md)、[`../ops/AGENT_HANDOFF.md`](../ops/AGENT_HANDOFF.md) 与 [`../../payload/o3p.c`](../../payload/o3p.c)。
