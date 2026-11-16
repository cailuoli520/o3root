# 更新日志（简明版）

> 完整技术细节见 `docs/AGENT_HANDOFF.md` 与 `docs/research/`；这里只列用户可见的变化。

## 从 v3.3.7.2 升级到 4.0.0.0（累计变更）

- 管理：新增 SukiSU Nova 支持（com.sukisu.nova，UAPI 6，tag 4 LKM）；保留 KernelSU / KernelSU-Next / 旧 SukiSU Ultra。
- 内核链：回收阶段 v2（多轮回收 + 8 KiB pipe + BAD_OFFSET_REPAIR + SAFE_ABORT 安全中止）；trace probe 修复。
- 界面与品牌：Oxygen Root 改名、液氧配色与新图标、设备/适配/内核信息行、日志三档过滤、日志导出分享、自动滚动修复。
- 实测：yingtian / OS4.0.21 10 次冷启动 8 次成功、0 次 panic；成功率冻结在 8/10。
- 适配：yingtian / lhasa（未真机）；O1：jinghu / dijun / violin（影子模式仅两代已分析内核）。

## v4.0.0.0 — 2026-11-17（Oxygen Root 正式版）

- **更名**：O3 Root → **Oxygen Root**；`versionName 4.0.0.0` / `versionCode 40000`，包名仍为 `o3.st.root1`，可直接覆盖升级。
- **新图标**：近白霜色圆角底（`#FAFEFF`）+ 液氧渐变 O 环（`#CFEFFF → #7CC8F0`）+ 亮青蓝下标 2（`#2AA8E8`），含纯白单色层；修复了自适应背景层与预览不一致导致的“实机发灰”。
- **界面**：液氧配色（亮/暗双主题）；标题栏显示设备型号、适配范围与内核；LogBox 支持三档显示（全部 / 重要 / 关键）；日志可导出并直接调起系统分享；修复长日志偶发自动回顶。
- **载荷（与 v3.3.7.4 字节相同）**：多轮内存回收、整 8 KiB pipe 回收、`BAD_OFFSET_REPAIR` 自动切管道、`SAFE_ABORT` 安全中止（中止后 App 会要求重启并拦截重复运行）。
- **管理器**：新增 **SukiSU Nova** 识别（tag 4 LKM / `com.sukisu.nova` / UAPI 6）；继续支持 KernelSU、KernelSU-Next、旧 SukiSU Ultra。
- **实测**：yingtian / OS4.0.21，10 次冷启动 **8/10 成功**；O1 影子模式与 rootd 回退行为未变（社区各 1 次，维护者未复验）。
- **已知限制**：成功率冻结在 8/10（剩余失败来自分配器保留的页，不是喷洒能力）；`SAFE_ABORT` 非绝对安全，持有僵尸的载荷被强杀时仍可能 panic。

## v3.3.7.4 — 2026-11-16

- 回收阶段 v2：多轮 reclaim、pipe 全页覆盖、`BAD_OFFSET_REPAIR`、`SAFE_ABORT` 僵尸持有契约、trace probe 生命周期修复。
- 改名 Oxygen Root；设备信息行；LogBox 三档过滤与日志分享；自动滚动修复。

## v3.3.7.3 — 2026-11-16

- 新增 SukiSU Nova 管理器支持（tag 4 LKM，`com.sukisu.nova`，UAPI 6）；保留旧 Ultra 管理器的兼容路径。

## v3.3.7.2 — 2026-11-15

- O1 影子 syscall 表模式首次真机成功（jinghu / OS4.0.5.0，SELinux Enforcing）；修复 kCFI 类型不匹配。

## v3.3.7.1 / v3.3.7 — 2026-11

- O1 影子表加载方案：fork 隔离垫片、`O3SHADOW_CFG/FINIT/KLOG` 诊断；两代 O1 内核常量。

## v3.3.6 / v3.3.5 — 2026-11

- O1 当前内核代支持（双 `selinux_state` 常量）；O1 默认跳过 KernelSU，由 `@o3p_rootd` 提供 root。

## v3.3 及更早

- v3.0：两阶段写原语（仅清 enforcing + cred 替换）、KernelSU 无 init 补丁加载。
- v2.x：多 LKM 容器（KernelSU / Next / SukiSU）与按管理器自适应选择；自定义 `.ko`。
