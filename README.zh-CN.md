# Oxygen Root（原 O3 Root，中文版）

> 主镜像（私有）：<https://gitlab.com/125-group1/o3rrrr>
> 公开镜像：<https://codeberg.org/zsw125/1>
> （原 GitHub 页面暂时不可用，分发方式见 [`docs/MIRRORS.md`](docs/MIRRORS.md)）
[![license](https://img.shields.io/badge/license-MIT-blue)](LICENSE)
[![platform](https://img.shields.io/badge/Android%2017-kernel%206.18.21-3DDC84)](docs/ARCHITECTURE.zh-CN.md)
[![devices](https://img.shields.io/badge/devices-yingtian%20%7C%20lhasa%20%7C%20O1-3DDC84)](docs/ARCHITECTURE.zh-CN.md)

> 英文原版：[`README.md`](README.md)。若两者不一致，以英文版为准并同步本文件。
> v4.0.0.0 起图标与 UI 换成液氧配色：图标为近白霜色圆角底（`#FAFEFF`
> 渐变）+ 液氧渐变 O 环（`#CFEFFF`→`#7CC8F0`）+ 亮青蓝下标 2（`#2AA8E8`，含纯白单色层）；App 显示名 / 启动器 label 自 v3.3.7.4 起为 **Oxygen Root**；
> 包名仍为 `o3.st.root1`，可直接覆盖升级（数据保留）。本文件标题保留 “O3 Root” 仅指
> 项目/仓库名。
> v4.1.0（2026-11-17）起 O1 精确内核影子模式新增**内核模块模式**（传统 / 自适应）与**自定义 `.ko` 校验**，status companion 升到 **v4**（`hide_self` 自隐藏 + `filter_ksu` ksu 写入过滤）；产物、实测与限制见“状态”及 O1 章节。
> v4.1.1（2026-11-18）只更新 status companion：对 app uid（≥10000）把 `/sys/fs/selinux/access` 响应 av_decision 的 `seqno` 从真实策略值（KernelSU 注入规则后为 2）改写回干净启动值 1，修掉旧 companion 只伪造状态页时仍被春秋 check-Eros 报出的「检测 SELinux Policy」卡片；App UI/行为、payload loader 与提权链都不变，APK 为 `release/o3root2-v4.1.1.apk`（14,456,469 B，sha256 `8abf0f26a02902a4d7ef5be4b6eccbb07680690d88f60db9c13aa440f92a465b`，versionCode 40101）。
> v4.1.2（2026-11-21）只修 O1 分析内核影子模式的自定义 `.ko` 选择：去掉 v3.3.6 遗留的“O1 影子暂存”守卫（它会在选择 KernelSU 系 `.ko` 时直接拒绝，根本到不了 `O1LkmValidator`），选择后走 通过/警告/不通过 + 强制尝试 + 内置 blob 回退；传统模式所选自定义 `.ko` 不再强制配对 tiann 管理器，`o1ShadowUid` 改用实际管理器包名。App 其它行为、loader、companion 与载荷不变，APK 为 `release/o3root2-v4.1.2.apk`（14,456,469 B，sha256 `5b6db51f73cfcd49e8f943731c674e87a20dc4eb53bd43e936017706943a62b8`，versionCode 40102）；O1 自适应/自定义 `.ko` 仍未 O1 真机验证。
> v4.4.0（2026-12-08）为 App-only 运行/状态/UI 版本：进程级 PayloadCoordinator 在 Activity 销毁/重建时保留运行状态与日志；AssetStore 改为 6 个固定资产逐个探测；LogStore/LogWriter 限制 2 MiB 日志；CustomKoStore 独立持久化；修复重绑幂等、Permissive 显示、运行态按钮与 O1 终态。横屏且宽度 >=720dp 时使用 40/60 双栏，平板竖屏保持单列；root 使用 WindowInsets 安全区，日志/配置次级操作 48dp。companion/o3w/payload 未改，发布签名不变。官方 RC 冷启动默认链 E2E：UID 0、KSU_MODULE LIVE、payload exit=0、最终 Enforcing；v4.3.3→4.4.0 覆盖安装已验证（versionCode 40400、firstInstallTime 保留、Wacom 开关继承）。未新增 Duck/Maple/春秋数据。APK `release/o3root2-v4.4.0.apk` 14,686,088 B，sha256 `F582317A4302FBD023988110DA6B53025EBBAF795177BC969D72F69E37782A9A`，versionCode 40400。
> v4.3.3（2026-12-07）为 App-only 状态/诊断收口：状态卡统一为 5 行（Shizuku、内核链、SELinux/伴生、KernelSU、阶段/门禁），伴生加载态与实际参数按 boot_id 缓存，修正 Permissive/Enforcing 配色、Wacom/O1/自定义 KO 切换刷新、O1 影子 KSU 探测；新增诊断包、2 MiB LogWriter 与生命周期清理。companion、o3w、payload 与 v4.3.2 相同，发布签名不变。官方 v4.3.2→v4.3.3 覆盖安装已验证；未新增 Duck/Maple/春秋数据，检测器结论沿用同一 companion 的 v4.3.2 结果。APK `release/o3root2-v4.3.3.apk` 14,681,992 B，sha256 `67f10aa8f11955a900d6f06006d377f9e63bf629615c2f186705c9f5869ff8ce`，versionCode 40303。
> v4.3.2（2026-12-04）为 v4.3 companion 线首个公开发布：`enable_lsp` 只在已验证的 `yingtian`/`lhasa` 内核上开启；wacom 链通过 `O3P_COMPANION_PARAM` 传参；`system_server -> system_server:process` 只清 `PROCESS__EXECMEM`。正式包沿用 v4.2.1 发布证书。APK `release/o3root2-v4.3.2.apk` 14,673,800 B，sha256 `ec852e3872e6c995f1b161e1c04e0d13888d3f1e00f4fde2285afa56f3066538`，versionCode 40302。单台 yingtian 回归：Duck SELinux/LSPosed CLEAR，`execmem`/`apk_data execute` DENIED/DENIED，春秋 `dsp_bypass` 项消失；Duck 的 Dangerous Apps/TEE 仍为第三方/设备判定。
> v4.2.0（2026-11-25）新增**可选、实验性的第二条提权链——wacom UAF 链**（默认关闭）：自研实现，基于公开的 HID wacom use-after-free 家族（CVE-2026-99491 同域问题），不是上游 exploit 的移植；不创建僵尸进程、不用 POSIX timer，因此没有默认链“僵尸被 init 收尸 → `rb_next` panic”的失效模式。链路为 wacom HID UAF → 8 字节内核写 → 借 `/proc/filesystems` 内核任意读 → 当前进程 `cred`/`real_cred` 指向 `init_cred` → root daemon → kallsyms 重链接加载内置 KernelSU LKM；随包 `o3w` / `fixcred.ko` / `fsfix.ko` / `ksu_relink` 四个资产，默认链完全不变。只在 `yingtian` 真机验证（干净启动由 App 点一次“继续”跑通），O1 与 `lhasa` 尚未适配。APK 为 `release/o3root2-v4.2.0.apk`（14,661,512 B，sha256 `a7e9746acd94303e4c98bfa8d6e87630247f0140db8e0b2b66e0b0fa2d5e3f85`，versionCode 40200），详见下文“可选 wacom 链”。

针对 HyperOS 4（Android 17，内核 `6.18.21`）上的小米 **yingtian**（Pad 9 Pro
Max）与 **lhasa**（Xiaomi 18 Fold）系列，做本地提权 + KernelSU。整条链打包成一个
普通 Android 应用：它以 shell 模式驱动
[Shizuku](https://github.com/RikkaApps/Shizuku)，利用 **CVE-2026-98260**，
按已安装的管理器（KernelSU / KernelSU-Next / SukiSU Ultra / SukiSU Nova）加载对应 LKM —— 不需要电脑、
不需要解锁 bootloader、不改任何分区。

> 研究 / 教育 / 设备维修项目。仅当前 boot 有效（重启即失效）。只在自己拥有的
> 设备上运行。使用前请读 [`docs/SECURITY.md`](docs/SECURITY.md)（中文版
> [`docs/SECURITY.zh-CN.md`](docs/SECURITY.zh-CN.md)）。

**自动化贡献者 / Agent：** 先读 [`AGENTS.md`](AGENTS.md)（入口：不变量、
构建/测试配方、坑、卫生要求），再读
[`docs/AGENT_HANDOFF.md`](docs/AGENT_HANDOFF.md)（已验证状态、失败实验、待办）。
提交前运行 `bash scripts/verify.sh`；配置好工具链环境时它还会重建 payload/APK。

中文版： [`AGENTS.zh-CN.md`](AGENTS.zh-CN.md) /
[`docs/AGENT_HANDOFF.zh-CN.md`](docs/AGENT_HANDOFF.zh-CN.md)

## 状态

| | |
|---|---|
| 发布 | **v4.4.0**（`release/o3root2-v4.4.0.apk`，14,686,088 B，sha256 `F582317A4302FBD023988110DA6B53025EBBAF795177BC969D72F69E37782A9A`，versionCode 40400，versionName `4.4.0`，2026-12-08；包名 `o3.st.root1` 与 v4.3.3 发布签名不变，可直接覆盖升级）：App-only 运行/状态/UI 版本。进程级 PayloadCoordinator（重绑/回放）、AssetStore 固定资产直接探测、LogStore/LogWriter、CustomKoStore、RunStatus 修复、横屏双栏 + WindowInsets 安全区 + 48dp 操作高度、单文件诊断包。companion/o3w/payload 未改。官方 RC 冷启动默认链 E2E：UID 0、KSU_MODULE LIVE、payload exit=0、最终 Enforcing；v4.3.3→4.4.0 覆盖安装已验证（versionCode 40400、firstInstallTime 保留、Wacom 开关继承）。未新增 Duck/Maple/春秋数据，检测器结论沿用同一 companion 的 v4.3.2 结果。 |
| 上一正式版（v4.3.3） | **v4.3.3**（`release/o3root2-v4.3.3.apk`，14,681,992 B，sha256 `67f10aa8f11955a900d6f06006d377f9e63bf629615c2f186705c9f5869ff8ce`，versionCode 40303，versionName `4.3.3`，2026-12-07；包名 `o3.st.root1` 与 v4.3.2 发布签名不变，可直接覆盖升级）：App-only 状态/诊断版本。5 行状态卡与单一 RunStatus、伴生实际参数按 boot_id 缓存、Permissive/Enforcing 配色修正、Wacom/O1/自定义 KO 切换刷新、O1 影子 KSU 探测、诊断包、2 MiB LogWriter、生命周期清理；companion/o3w/payload 未改。官方 v4.3.2→v4.3.3 覆盖安装已验证；未新增 Duck/Maple/春秋数据，检测器结论沿用同一 companion 的 v4.3.2 结果。 |
| 上一正式版（v4.3.2） | **v4.3.2**（`release/o3root2-v4.3.2.apk`，14,673,800 B，sha256 `ec852e3872e6c995f1b161e1c04e0d13888d3f1e00f4fde2285afa56f3066538`，versionCode 40302，versionName `4.3.2`，2026-12-04；包名 `o3.st.root1` 与 v4.2.1 发布签名不变，可直接覆盖升级）：v4.3 companion 线首个公开发布；`enable_lsp` 门控、wacom 传参、`system_server/self` 单 bit execmem 修正。Duck 单台回归 SELinux/LSPosed CLEAR、关键边 DENIED/DENIED、DirtySepolicy compatibility=OK；春秋 `dsp_bypass` 消失，只剩 USB 调试 warning。TEE 与 Dangerous Apps 属第三方/设备判定。 |
| 上一正式版（v4.2.1） | **v4.2.1**（`release/o3root2-v4.2.1.apk`，14,665,608 B，sha256 `3ddfe6e10778d0b3f4637f5c9df37b0d7605bc8c5d64aeb3c8c5a6eca150b4fa`，versionCode 40210）：companion v9 补丁；v4.3.2 之前的公开基线。 |
| 上一正式版（历史） | **v4.1.2**（`release/o3root2-v4.1.2.apk`，14,456,469 B，sha256 `5b6db51f73cfcd49e8f943731c674e87a20dc4eb53bd43e936017706943a62b8`，versionCode 40102，versionName `4.1.2`，2026-11-21；显示名 **Oxygen Root**、包名 `o3.st.root1` 不变，可直接覆盖升级）：**只修 O1 分析内核影子模式的自定义 `.ko` 选择**——去掉 v3.3.6 遗留的“O1 影子暂存”守卫（它会在选择 KernelSU 系 `.ko` 时直接拒绝，根本到不了 `O1LkmValidator`），选择后按 通过/警告/不通过 + 强制尝试 + 内置 blob 回退；传统模式所选自定义 `.ko` 不再强制配对 tiann 管理器，`o1ShadowUid` 改用实际管理器包名。App 其它 UI/行为、payload loader、companion 与载荷均与 v4.1.1 相同（`libo3p.so` 2,134,284 B / `4af538d9…`、`o3selhide.ko` 224,496 B / `4c6eb682…`）。**未做新的 O1 真机验证**，自适应/自定义 `.ko` 仍未 O1 真机验证 |
| 更早正式版（历史） | **v4.1.1**（`release/o3root2-v4.1.1.apk`，14,456,469 B，sha256 `8abf0f26a02902a4d7ef5be4b6eccbb07680690d88f60db9c13aa440f92a465b`，versionCode 40101，versionName `4.1.1`，2026-11-18；显示名 **Oxygen Root**、包名 `o3.st.root1` 不变，可直接覆盖升级）：**只更新 status companion**（`o3selhide.ko`，224,496 B，sha256 `4c6eb682ca93efa851c7555b5066cb446b97c3fdb3d525e0709ec1fe7b0be213`，以 `assets/o3selhide.ko` 打进 APK；源码 `payload/companion/o3selhide.c`），App UI/行为、payload loader 与提权链均不变。修复 KernelSU 自带 SELinux 隐藏的遗漏：对 app uid（≥10000）读 `/sys/fs/selinux/access` 时，把 av_decision 的 `seqno` 从真实策略值（KSU 注入规则后为 **2**）改写回干净启动值 **1**，与继续沿用的上游 late-load 伪状态页数值（version=1、sequence=4、enforcing=1、policyload=1、deny_unknown=1）自洽；context/access 的 `ksu` 过滤与模块自隐藏仍保留。**维护者实测**（`yingtian` / Xiaomi Pad 9 Pro Max / OS4.0.21.0.XBMCNXM / 内核 `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`）：加载 KSU + 随包 companion 后，春秋 Native check-Eros **4.6.3** 显示 **6** 个异常项，与未加载 KernelSU 的干净启动基线（**6** 项）一致；「检测 SELinux Policy」卡片（`status.sequence/policyload`、`access seqno`）消失（修复前为 **7** 项并带该卡片）。4.1.1 未另行重跑 App 全流程 E2E（只换 companion 资源；已校验 APK 内 asset 与构建产物逐字节一致，并用 payload 路径加载验证） |
| 历史发布（v4.1.0） | **v4.1.0**（`release/o3root2-v4.1.0.apk`，14,456,469 B，sha256 `b21f0fa902190950fd2ce4a3d813833f71fe23678b75b786b03813c8f976f409`，versionCode 40100，versionName `4.1.0`，2026-11-17；显示名 **Oxygen Root**、包名 `o3.st.root1` 不变，可直接覆盖升级）：**O1 精确内核影子模式新增“内核模块模式”**——传统（默认，tiann + 影子表，行为与 v4.0.1 相同）/ 自适应（实验性，按已安装管理器自动选 tiann / KernelSU-Next / SukiSU Ultra / SukiSU Nova；需要警告 + 勾选确认，选择持久化到 SharedPreferences `o3root` / `o1_adaptive`）。**O1 影子模式支持自定义 `.ko`**：新增 `O1LkmValidator`（ELF64/AArch64/ET_REL、`.modinfo name=kernelsu`、5 个必需符号 `ksu_syscall_dispatcher` / `ksu_dispatcher_nr` / `ksu_install_fd` / `ksu_sys_enter_handler` / `ksu_patch_text`、到 `setenforce` 与 `tracepoint_probe_register_prio` 的 `R_AARCH64_CALL26`、`ksu_install_fd` 魔数 `0x6fbb3035`、vermagic 同系列），判定 **通过 / 警告 / 不通过**，不通过仍可“仍然尝试”；载荷不再硬编码 tiann。**status companion v4**：`hide_self`（从 `/proc/modules` 与 `/sys/module` 隐藏自身）+ `filter_ksu`（kprobe 重定向 `selinux_transaction_write` 的 `write_op` 调用；对 app uid≥10000 且 buffer 含 `ksu` 的 context/access 写入返回 `EINVAL`），在官方 KernelSU LKM 下同样生效（必须在 KSU 之前加载）。实测（**维护者 `yingtian` / OS4.0.21 实测**）：春秋 Native check-Eros 检测项 **8 → 6**，“设备取得ROOT权限/异常模块”与“检测 SELinux Policy 时发现可疑问题”两项消失，`o3selhide` 不出现在 `/proc/modules` 与 `/sys/module`；剩余 6 项与本项目无关。产物：`libo3p.so` 2,134,284 B（sha256 `4af538d9…`）、`o3selhide.ko` 222,256 B（sha256 `e0413879dc4b8e385cb35f9cc691fbd3ee22bf8ab997336fca1de197e38c8561`）、`o3ksu_shadow.ko` 19,288 B（sha256 `1acab527…`）。**已知限制**：自适应模式与 O1 自定义 `.ko` 尚未经 O1 真机验证（默认仍传统）；`filter_ksu` 只针对含 `ksu` 的写入且仅 app uid≥10000；status 隐藏仍限 status 层面；`SAFE_ABORT` 仍非绝对安全 |
| 历史发布（v4.0.1） | **v4.0.1**（`release/o3root2-v4.0.1.apk`，14,444,181 B，sha256 `fc1295996f0219096e90eadeb57f44d3bc81b4e3e4a1dca16e5e74d11244cc1e`，versionCode 40001，versionName `4.0.1`，2026-11-17）：在 v4.0.0.0 基础上把 **status-only companion** `o3selhide.ko`（211,440 B）打进 APK assets，载荷在提权后、KSU 之前 `finit_module` 加载（参数 `min_uid=10000`）；载荷因此新增 companion 加载与 `--stat` 探针，其余与 v4.0.0.0 相同。维护者实测 10 次冷启动 **8/10**（历史数据，保持不变） |
| 历史发布（v4.0.0.0 及更早） | **v4.0.0.0**（`release/o3root2-v4.0.0.0.apk`，14,341,716 B，sha256 `0068c417…2bc939`，versionCode 40000，versionName `4.0.0.0`，2026-11-17）：**身份/打包版本，App 门禁与载荷和 v3.3.7.4 完全相同**。新图标与 UI 换成液氧配色：图标为近白霜色圆角底（`#FAFEFF`）+ 液氧渐变 O 环（`#CFEFFF`→`#7CC8F0`）+ 亮青蓝下标 2（`#2AA8E8`，含纯白单色层）；App 深色/浅色主题同步换色（深色背景 `#060B12`、强调/按钮 `#3DB8FF`、成功 `#7BE0FF`、警告 `#FFC857`、错误 `#FF7A8E`；浅色背景 `#F2FAFF`、强调 `#0B7FC4`）。版本号从 3.3.7.4 / code 33 跳到 4.0.0.0 / code 40000，因为累计行为面已达发布级：Oxygen Root 改名/设备行/LogBox 三档过滤/日志分享/滚动修复、reclaim v2（多轮 reclaim、pipe 8 KiB 引擎、`BAD_OFFSET_REPAIR`、SAFE_ABORT 僵尸契约、probe 生命周期修复）、SukiSU Nova 识别（tag 4 LKM、`com.sukisu.nova`、UAPI 6）、10 次冷启动 8/10 实测。成功率优化按 SLUB 分析冻结在 v3.3.7.4 配置：剩余 `NO_RECLAIM` 来自分配器保留约 20% victim slab 页（`cpu_partial` / `min_partial` 默认值），更长等待、更多轮数、多 CPU churn、churn 重构均实测在噪声内或更差，**未采用任何代码改动**，churn 重构只留在研究笔记。产物与 v3.3.7.4 相同：`libo3p.so` 2,132,836 B（sha256 `9f174f12…`），`o3p.bin` 94,112 B（sha256 `fb296b0c…`），O1 垫片 `assets/o3ksu_shadow.ko` 19,288 B（sha256 `1acab527…`）。**O1 影子模式、两代 `selinux_state` 常量与四种内置 LKM（含 SukiSU-Nova tag 4）都不变**。实测沿用 v3.3.7.4 记录（**维护者在 `yingtian` / OS4.0.21 实测**，2026-11-16）：v2 载荷 10 次冷启动 **8/10 成功**、2 次 `SAFE_ABORT`（均 `NO_RECLAIM`）、未见 panic、attempts 平均 1.9（成功轮 2.12）、最慢整轮 81 s（含固定 55 s 启动等待）；App 端到端第 1 次冷启动 SAFE_ABORT（App 正确提示重启），第 2 次冷启动 6 s 内 KernelSU 加载、SELinux Enforcing、SukiSU Nova 管理器显示 `LKM / 自定义 / 越狱模式`、钩子 `Tracepoint Syscall Redirect`。冷启动 80% **未达 ≥90% 目标**，失败主因是“受害页从未归还 buddy”而非 spray 容量不足；该配置已冻结（完整数据见 `docs/research/SUCCESS-RATE.md`）。上一正式版 v3.3.7.4（`release/o3root2-v3.3.7.4.apk`，14,415,444 B，sha256 `6d36561d…`，versionCode 33，versionName `3.3.7.4`，2026-11-16）已从 `release/` 移除，仅保留历史数据与 git tag；其改动为显示名改 **Oxygen Root**（包名仍 `o3.st.root1`，可覆盖升级）、App/UI（设备信息行、适配范围行、LogBox 三档过滤、导出日志分享、滚动修复、SAFE_ABORT 重启提示）与 reclaim v2（详见 `docs/APP_O3_ROOT.md` 末尾 v3.3.7.4 段）。再上一版 v3.3.7.3（14,407,252 B，sha256 `069c6d9f…`，versionCode 32；内置 LKM 扩为四种、新增 SukiSU-Nova）同样已从 `release/` 移除，仅保留历史数据；v3.3.6（`release/o3root2-v3.3.6.apk`，14,243,344 B，sha256 `c53bc16b…`，versionCode 28）继续可用；v3.3.5（14,243,344 B，sha256 `28dd6652…`，versionCode 25）与 v3.3（sha256 `c98a9ced…`）保留在历史 tag |
| O1 测试构建（历史） | **v3.3.5-o1-test**（`release/test/o3root2-v3.3.5-o1-test.apk`，14,247,440 B，sha256 `405158cc…`，versionCode 26，pre-release）：v3.3.5 + 隐藏 root 控制台；仅在**旧代** O1 内核（OS4.0.0.x）上社区实测成功（issue #2，`jinghu` / OS4.0.0.16；维护者未独立复验）。它在载荷里强制使用旧 `selinux_state` 常量，**在新 OTA（OS4.0.5.0 / 4.0.6.0）上会失败**，也不含影子表；测新代内核或验证 v3.3.7.x 影子模式请用正式版 v4.2.0 |
| 上一 O1 测试构建（历史） | **v3.3.4-o1-test**（`release/test/o3root2-v3.3.4-o1-test.apk`，14,247,440 B，sha256 `1a298929…`，versionCode 24）：首个 O1 实机运行构建；它暴露了 EL2 `sys_call_table` 问题，v3.3.5 已修复，保留作历史 |
| 影子表 staging 构建（未发布） | **v3.3.6-o1-shadow-test**（versionCode 27，tag `o1-shadow-table-test2`）：v3.3.6 上的 O1 影子表试验构建，**从未作为正式版发布**；相关功能已并入 v3.3.7.2（v4.1.0 仍保持），tag 仅作历史追溯 |
| 旧测试构建 | **v3.2.1-console**（`release/beta/o3root2-v3.2.1-console.apk`，14,243,344 B，sha256 `9cba365a…`）：正式版 + 隐藏 root 控制台（长按版本行，三道确认） |
| O1 设备（旧代） | 小米 O1 SoC 的 `dijun` / `jinghu` / `violin`（OS4.0.0.x）：三台内置**同一颗** 6.18.21 内核（42,936,832 B，`sha256 0d9917ca…`，`6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`，`selinux_state 0xffffffc082958630`）；`jinghu` 社区实测一次（issue #2，2026-11-07，v3.3.5 时代），`dijun`/`violin` 未测试，维护者未独立复验 |
| O1 设备（新代） | 同三代号的 **OS4.0.5.0 / 4.0.6.0** OTA：内核 `6.18.21-android17-5-g284297031c53-abogki553682993-4k`（42,940,928 B，`sha256 1a971c83…`，`selinux_state 0xffffffc082959630`）；2026-11-14 静态分析，2026-11-15 在 `jinghu` / OS4.0.5.0 上 v3.3.7.2 影子模式**社区实测一次成功**（SELinux Enforcing、KernelSU 管理器 LKM 工作中；维护者未独立复验；v4.1.0 的 O1 默认传统模式行为未变、未再次真机验证，v4.1.0 新增的自适应模式与自定义 `.ko` 也未在 O1 真机验证（v4.1.1 / v4.1.2 / v4.2.0 均未改 O1 路径）；旧代影子模式与 `dijun` / `violin` 未测试）。v3.3.5 在这代 OTA 上会失败（强制旧 `selinux_state` 常量），v3.3.6 已改为按内核 release 选择两代常量 |
| 自定义 LKM | 可选：任意 KernelSU 系列 .ko（基础兼容性检查；未通过可退回自适应内置模块；选择会保存并在下次启动恢复，长按该行可清除）。v4.1.0 起 O1 精确内核影子模式也支持自定义 `.ko`：经 `O1LkmValidator` 校验（ELF64/AArch64/ET_REL、`.modinfo name=kernelsu`、5 个必需符号、必需 `CALL26` 调用点、`ksu_install_fd` 魔数、vermagic 同系列），结果分为通过/警告/不通过，不通过仍可强制尝试；O1 宽松模式（无影子表）仍不加载 LKM。该路径尚未经 O1 真机验证（v4.1.2 只修选择守卫与管理器配对，仍未 O1 真机验证） |
| 实验性 wacom 链（v4.2.0，可选） | 默认关闭；App 内开关“实验性 Wacom 内核链”（开启前警告确认，O1 profile 下隐藏）。开启后点“继续”走 wacom UAF 链而不是默认链：不创建僵尸、不用 POSIX timer，因此没有默认链的僵尸收尸 `rb_next` panic 模式；链内临时置 `panic_on_oops=0` 与 SELinux permissive，并临时改写内核 `file_systems` 全局实现任意读，**继续前一定还原并校验**（`FS_RESTORE OK`、`/proc/filesystems` 首行回到 `nodev sysfs`），重启清空一切临时状态。仅 `yingtian` 已真机验证；O1/lhasa 未适配。默认链不受影响 |
| 链路 | Shizuku shell → CVE-2026-98260 → `uid=0` + full caps → 对应 KernelSU LKM（KernelSU / KernelSU-Next / SukiSU Ultra / SukiSU Nova）→ rootd；O1 已分析内核上改为加载 KernelSU 系列 LKM（v4.1.0 默认仍 tiann，可选自适应 fork 或自定义 `.ko`）+ `o3ksu_shadow` 影子 syscall 表（v3.3.7.2 起，v4.1.0 默认传统模式仍保持，实验性）；v4.0.1 起提权后、KSU 之前还会加载 status companion（`o3selhide.ko`；v4.1.0 起含 `hide_self` + `filter_ksu`）；失败或无垫片资产时回退 skip-KSU，root 仅由 `@o3p_rootd` 提供。v4.2.0 另提供**默认关闭**的实验性 wacom UAF 链（App 开关 → 载荷 `O3P_ROOT_CHAIN=wacom`），与默认链互斥、不参与其失败回退；成功标记 `WACOM_CHAIN rc=0` / `WACOM_KSU_LIVE=1` |
| 持久化 | 无（仅当前 boot） |
| 已验证设备 | 小米 Pad 9 Pro Max `yingtian`：HyperOS `OS4.0.16.0.XBMCNXM`（v3.0–v3.3.7.3 端到端验证）；`OS4.0.21`（内核 `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`）上**维护者在 2026-11-16 实测** v3.3.7.4 reclaim v2 载荷：10 次冷启动 8/10 成功、2 次 `SAFE_ABORT`（均 `NO_RECLAIM`）、未见 panic；App 端到端第 1 次冷启动 SAFE_ABORT、第 2 次冷启动 6 s 内 KernelSU 加载且 SELinux Enforcing；v4.0.0.0 未做新的真机验证（载荷与 v3.3.7.4 相同）。**v4.1.0 维护者实测**（OS4.0.21）：春秋 Native check-Eros 检测项 8 → 6，“设备取得ROOT权限/异常模块”与“检测 SELinux Policy 时发现可疑问题”两项消失，`o3selhide` 不出现在 `/proc/modules` 与 `/sys/module`，剩余 6 项与本项目无关；未做新的 payload 冷启动测试，成功率沿用历史数据。**v4.1.1 维护者复测**（OS4.0.21.0.XBMCNXM）：加载 KSU + 随包 companion 后 check-Eros 4.6.3 为 6 项，与干净启动基线 6 项一致，「检测 SELinux Policy」卡片消失（修复前 7 项）。**v4.2.0 wacom 链维护者实测**（同一设备 / OS4.0.21，2026-11-25）：干净启动（Enforcing、无 KSU、未自动起 Shizuku）下由 App 点一次“继续”跑通——KSU 已加载、SukiSU Nova 管理器正常、SELinux 回到 Enforcing、设备未重启、`/proc/filesystems` 正常、`COMPANION_MODULE_LIVE=1`（见 `docs/research/CVE-2026-99491.zh-CN.md`） |
| 第二设备 | `lhasa`（Xiaomi 18 Fold，`OS4.0.26.0.XPNCNXM`）：其 boot 内核与 yingtian **逐位相同**（`sha256 cde87cd7…`），因此门禁通过、静态偏移全部适用；未实机测试（口径不变）；wacom 链未适配（需逐内核常量/符号） |

### v4.2.0 / v4.1.2 / v4.1.1 兼容性结论

v4.1.1 只更新 status companion（对 app uid 把 `/sys/fs/selinux/access` 响应的 `seqno` 改写回干净启动值 1）；v4.1.2 只修 O1 自定义 `.ko` 选择守卫与管理器配对；v4.2.0 的默认 CVE-2026-98260 链与 O1 路径**完全未改**，只新增默认关闭的 wacom 链（当前仅 `yingtian` 适配/验证，O1 与 `lhasa` 不可用）。因此**默认链的支持矩阵与风险面不变**；以下逐设备结论沿用 v4.1.0，并补充各版本的验证范围：

- **yingtian**（Xiaomi Pad 9 Pro Max，O3）：门禁要求内核精确 `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`；
  OS4.0.16 / 4.0.19 / 4.0.21 都是同一内核 blob（`sha256 cde87cd7…`），三者都支持；维护者在 4.0.21 实测
  （companion v4 的检测数据见上表“已验证设备”）；v4.2.0 的 wacom 链也在该设备 / OS4.0.21 上由 App 端到端真机验证通过（干净启动一次成功，见下文“可选 wacom 链”）。
- **lhasa**（Xiaomi 18 Fold，OS4.0.26.0）：同一内核 blob（`sha256 cde87cd7…`）且版本串相同 → 门禁通过、静态偏移全部适用；
  **未真机验证**（口径不变）；wacom 链未适配（需逐内核常量/符号）。
- **O1**（`dijun` / `jinghu` / `violin`）：两个已分析内核启用影子模式（legacy `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`
  与 current `6.18.21-android17-5-g284297031c53-abogki553682993-4k`）。v4.1.0 默认仍走**传统**模式（tiann LKM + 影子表），
  行为与 v4.0.1 相同；自适应模式与自定义 `.ko` 是新增实验面，**尚未经 O1 真机验证**——`jinghu` / OS4.0.5.0 的 1 次社区实测
  （2026-11-15）仍是 v3.3.7.2 传统模式，维护者未独立复验；v4.1.1 / v4.1.2 / v4.2.0 均未改 O1 路径，v4.2.0 的 wacom 链也不适用于 O1（O1 profile 下 App 隐藏该开关）。其他 `6.18.21-android17…-4k` 内核在 O1 代号上进入 rootd-only
  “宽松”档（无 KernelSU、SELinux 可能仍 Permissive、偏移 best-effort）——这是**既有风险，不是 v4.1.0 回归**。
- 其他设备（如 OS3 / 6.6 内核）被固件门禁拒绝。

## 工作原理（简版）

1. App 通过 Shizuku 的 `newProcess` 拉起 `/system/bin/sh -c …`，因此载荷运行在
   `u:r:shell:s0`（`uid=2000`）。
2. 载荷触发 `CLOCK_THREAD_CPUTIME_ID` + `execve`/`de_thread` 竞态
   （CVE-2026-98260），用一个包含伪造 RB 树节点的 `kmalloc-8k` 喷页缓冲回收已
   释放的 `posix_timers_cache` order-1 slab 页，并借第二次
   `timerqueue_del → rb_erase` 向任意内核地址写入一个 8 字节值。
3. stage 0 在 `selinux_state-7` 做 8 字节非对齐写清掉 `enforcing`（同时清掉
   相邻 `notif_lock` 的 pending/tail 字节；`initialized`/`policycap` 保留）；
   stage 1 把 `task_struct.cred` 指向伪造的
   cred 页（uid 0、full caps）。
4. 载荷加载内置 KernelSU LKM：未定义符号默认运行时经 `/proc/kallsyms` 解析
   （回退：248 符号并集重链接 + 当前 KASLR slide），**默认不打 init 补丁**——
   `policycap` 干净，所以 KSU 自己的 `setenforce(1)` 无害、设备停在 Enforcing。
   然后 `insmod` 并留下一个 `rootd` 守护进程（抽象 socket `@o3p_rootd`，
   peer-uid 0/2000）。上游 KernelSU、KernelSU-Next、SukiSU Ultra、SukiSU Nova
   四种 LKM 都可加载（v3.3.7.3 起同时内置 Nova 与旧 Ultra；v4.1.0 保持四种，按管理器自动选择；O1 影子模式下 v4.1.0 起还可选自适应 fork 或自定义 `.ko`）。
   旧行为：`O3P_CODEPATCH=1` 才会去改 `setenforce` 立即数。v3.1 起也可以在 App
   里自选 `.ko`（基础 ELF/.modinfo 兼容性检查；被拒绝或加载失败时自动退回内置 LKM）。v3.1.1 起选择会持久化到
   `files/custom-ko.ko` + `custom-ko.meta`，启动时恢复；失效文件会被丢弃，长按
   模块行可清除。v3.2 起 LogBox 可选中，并有 **复制** 链接复制全部日志；只有
   已在底部附近时才自动滚动。识别到 O1 机型时，测试版会在启动载荷前弹出两步
   风险确认（风险说明 + 勾选），确认后才开始提权。测试构建额外把 root
   控制台藏在长按版本行之后：
   三道不可跳过的确认，之后命令经 `rootd` socket 以 root 执行（需本次 boot 内
   先跑过一次载荷）。正式版不包含控制台类。

   v3.3.7.4 起 App 显示名/启动器 label 为 **Oxygen Root**（包名仍是
   `o3.st.root1`；v4.0.0.0 起图标与 UI 为液氧配色：近白霜色底 + 液氧渐变 O 环 + 亮青蓝下标 2），
   设备信息行改为“友好机型名 · 代号 · Android 版本”，并附适配
   范围与内核行；LogBox 可切换 `日志: 全部 / 重要 / 关键`（只影响显示，复制/导出
   仍是完整日志），`导出日志` 经只读 ContentProvider 拉起系统分享面板。
   页回收也重做为 **reclaim v2**：默认仍是 socketpair skb spray，但改为多轮
   reclaim（`O3P_ROUNDS` 默认 32 轮、`O3P_ROUNDMS` 默认 80 ms、可选
   `O3P_CHURN_ROUND` 默认 1500）；伪造节点落在 skb 窗口之外时打印
   `BAD_OFFSET_REPAIR … -> pipe coverage` 并自动切到 **pipe 引擎**
   （`O3P_RECLAIM=1`、`O3P_PIPES=1024`，每轮每 pipe 覆盖 2 页、整 8 KiB 可写），
   而不是直接 abort。最终仍未验证到自己拥有的页时，载荷打印
   `SAFE_ABORT reason=… zombie=1 reboot_required=1`、写
   `/data/local/tmp/o3p_safe_abort`，并**抱着僵尸直到重启**，绝不
   `release_task()` 一个 timer 树可能引用未拥有页面的任务；App 随即将按钮改为
   “重启设备后重试”，重启前禁止再次运行（用 `boot_id` 判断）。

   v3.3.7.2 起，两代已分析 O1 内核上改为**影子模式**：载荷在 `insmod` 前把内置
   tiann LKM 的 `sys_enter` tracepoint 注册调用改写成 `mov w0,#0` 并清除该 `CALL26` 重定位（`R_AARCH64_NONE`），垫片把 `invoke_syscall`
   重定向到模块内的影子 syscall 表，再以相同的 `INT_MIN` 优先级注册 KSU
   handler；真实 `sys_call_table` 不被写入。垫片失败时载荷卸载该 LKM 并回退
   skip-KSU，不会把设备留在 `-ENOSYS` 状态。

   v4.1.0 起，O1 影子模式分为两种**内核模块模式**：**传统**（默认，固定用 tiann KernelSU LKM + 影子表，行为与
   v4.0.1 相同）与**自适应**（实验性，按已安装的管理器自动选择 tiann / KernelSU-Next / SukiSU Ultra / SukiSU Nova 的
   LKM；切换前弹出警告并勾选确认，选择持久化）。O1 影子模式也接受用户自选的 `.ko`：`O1LkmValidator` 按 ELF 头
   （ELF64/AArch64/`ET_REL`）、`.modinfo name=kernelsu`、5 个必需符号、到 `setenforce` /
   `tracepoint_probe_register_prio` 的 `CALL26`、`ksu_install_fd` 魔数 `0x6fbb3035` 与 vermagic 系列给出
   **通过 / 警告 / 不通过**，不通过时仍可“仍然尝试”（运行时失败会回滚）。另自 v4.0.1 起，载荷在提权后、KSU 之前把
   APK assets 里的 status companion（`o3selhide.ko`）经 stdin 推到 `/data/local/tmp` 并 `finit_module` 加载；
   v4.1.0 的 companion v4 会从 `/proc/modules` 与 `/sys/module` 隐藏自身（`hide_self`），并 kprobe 重定向
   SELinux `context` / `access` 写入，对 app uid≥10000 且 buffer 含 `ksu` 的写入返回 `EINVAL`（`filter_ksu`）。
   它必须在 KernelSU 之前加载，在官方 KernelSU LKM 下也生效。

   v4.2.0 起另有一条**默认关闭**的实验性链路：App 开关“实验性 Wacom 内核链”（O1 profile 下隐藏，开启前警告确认）→
   载荷收到 `O3P_ROOT_CHAIN=wacom` 后不再走上面的 CVE-2026-98260 链，而是执行随包资产 `o3w`：用 wacom HID 的
   use-after-free（CVE-2026-99491 同域问题）做 8 字节内核写，再借临时改写的 `/proc/filesystems` 把该写原语升级成内核
   任意读，把当前进程的 `cred`/`real_cred` 指向 `init_cred` 取得 root，最后用 `ksu_relink` 对内置 KernelSU LKM 做
   kallsyms 重链接并 `finit_module`（`fixcred.ko` 修 `real_cred`、`fsfix.ko` 还原 `file_systems` 全局）。这条链不创建
   僵尸、不用 POSIX timer；链内先置 `panic_on_oops=0` 与 SELinux permissive，还原 `/proc/filesystems` 并校验成功后才继续，
   重启清空一切临时状态。默认链不受影响，未开启开关时行为与 v4.1.2 一致。

偏移、写原语、KernelSU 补丁与移植指南见
[`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)（中文版
[`docs/ARCHITECTURE.zh-CN.md`](docs/ARCHITECTURE.zh-CN.md)）。

## 快速开始

1. 设备上：开启开发者选项 → 无线调试（或 ADB）。安装 **Shizuku** / ShizukuX，
   并以 **shell 模式** 启动：`shizuku_plus_server` 必须是 `uid=2000`、
   `u:r:shell:s0`。
2. 安装 `release/o3root2-v4.2.0.apk`（主机型；MIUI 可能需要允许“USB 安装”）。
3. 打开 **Oxygen Root**，授予 Shizuku 权限，点 **Continue to UID 0**。日志会显示
   `★ UIDNOW uid=0`、`★ KSU_MODULE LIVE`，随后 KernelSU 管理器自动打开
   （O1 已分析内核上还会出现 `KSU_TP_NOP`、`O3SHADOW_PREP`、`O3SHADOW_SYM`、
   `O3SHADOW_LOAD rc=0`，见下文；回退路径不加载 KernelSU）。

O1 设备（`dijun` / `jinghu` / `violin`）测试：直接用正式版
[`release/o3root2-v4.2.0.apk`](release/o3root2-v4.2.0.apk)，并按
[docs/TESTING_O1.zh-CN.md](docs/TESTING_O1.zh-CN.md) 操作。O1 有两代内核，
v4.2.0 都支持（O1 默认路径与 v3.3.7.2 / v4.0.1 相同；v4.1.0–v4.2.0 的内核模块模式、自定义 `.ko` 与 wacom 链都不改变 O1 默认路径，其中自适应与自定义 `.ko` 未在 O1 真机验证，wacom 链仅面向 O3）：

- **旧代 OS4.0.0.x**（`6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`，
  `sha256 0d9917ca…`，`selinux_state 0xffffffc082958630`）：`jinghu` / OS4.0.0.16
  已由社区实测一次（issue #2，v3.3.5 时代，两次干净启动均在 10 s 内取得
  `uid=0` + `@o3p_rootd`）；维护者**未**独立复验，`dijun` / `violin` 未测试。
- **新代 OS4.0.5.0 / OS4.0.6.0**（`6.18.21-android17-5-g284297031c53-abogki553682993-4k`，
  `sha256 1a971c83…`，`selinux_state 0xffffffc082959630`）：2026-11-14 做了静态
  分析（与旧代相比仅 `selinux_state` 地址变化）。2026-11-15 在 `jinghu` /
  OS4.0.5.0 上 v3.3.7.2 影子模式**社区实测一次成功**（SELinux Enforcing、
  KernelSU 管理器显示 LKM 工作中；维护者未独立复验，证据见
  [`docs/evidence/o1-shadow-success-2026-11-15/`](docs/evidence/o1-shadow-success-2026-11-15/README.md)）。v3.3.5 在这代
  OTA 上会失败：它强制使用旧 `selinux_state` 常量，那个地址落在
  `selinux_avc` 内部而不是清 enforcing；v3.3.6 起按内核 release 字符串选择常量。

在两代**已分析**内核上，v3.3.7.2 起 App 会自动启用 **O1 影子模式**（v3.3.7.4 保持，v4.0.0.0 不变）：需要先安装
tiann KernelSU 管理器（缺失时用内置 APK 代装），随后加载内置 tiann LKM 与
`o3ksu_shadow` 垫片。载荷在 `insmod` 前把该 LKM 的 `sys_enter` tracepoint 注册
调用改写成 `mov w0,#0` 并清除该 `CALL26` 重定位（`R_AARCH64_NONE`）；垫片把 `invoke_syscall` 重定向到模块内的影子 syscall 表，再以
同样的 `INT_MIN` 优先级注册 KSU handler。真实 `sys_call_table` 从不被写入。
成功后载荷自己把 `/sys/fs/selinux/enforce` 写回 1（`SELINUX_RESTORE rc=0 enforce=1`），
SELinux 回到 **Enforcing**，KernelSU 管理器自动打开。成功标记（以下为 2026-11-15
`jinghu` / OS4.0.5.0 实测日志的骨架，完整证据见
[`docs/evidence/o1-shadow-success-2026-11-15/`](docs/evidence/o1-shadow-success-2026-11-15/README.md)）：

```text
KALLSYMS_PATCH found=4 missing=0
O3SHADOW_PREP got=6
KSU_TP_NOP n=1 off=0x22420
KSU_SE_NOP n=1 off=0x22148
KSU_MODULE LIVE
O3SHADOW_SYM got=5
O3SHADOW_CFG rc=0
O3SHADOW_FINIT done=1 status=0x0 rc=0 shim=1
O3SHADOW_LOAD rc=0 shim=1
SELINUX_RESTORE rc=0 enforce=1
```

可能的非成功结果（v3.3.7.4 起，v4.1.0–v4.2.0 相同）：

```text
BAD_OFFSET_REPAIR off=0x7f2ba9c00000 k=0 -> pipe coverage
SAFE_ABORT reason=NO_RECLAIM zombie=1 reboot_required=1
```

`BAD_OFFSET_REPAIR` 表示载荷自动切到 pipe 引擎继续尝试；`SAFE_ABORT` 表示本次
运行必须重启设备后再试（App 会把按钮改为“重启设备后重试”）。正常路径的标记与
v3.3.7.3 一致。

影子模式只在**精确匹配**的两代内核上启用；其他 `6.18.21-android17…-4k` O1
构建会打印 `固件门禁通过（O1 宽松模式：…）`，并回退旧的 skip-KSU 路径；垫片
资产缺失或安装失败也会回退（失败时载荷会 `delete_module("kernelsu")`，不会把
设备留在 `-ENOSYS` 状态）。回退路径不加载 KernelSU，root 由 `@o3p_rootd`
提供，终态 SELinux **Permissive**，用日志里的 `ROOTD_OUT` 或 `adb` 验证。

**影子模式已有一次社区实测成功**：2026-11-15，`jinghu` / OS4.0.5.0，App
v3.3.7.2（v3.3.7.4 与 v4.1.0 的传统模式 O1 代码未变，未再次真机验证），SELinux 终态 Enforcing，KernelSU 管理器显示 LKM 工作中（证据见
[`docs/evidence/o1-shadow-success-2026-11-15/`](docs/evidence/o1-shadow-success-2026-11-15/README.md)）。
但这只是**一次**报告、维护者**未独立复验**：没有重启后复测、没有管理器授权 /
`su` / 模块安装测试、也没有第二次冷启动；旧代 OS4.0.0.x 的影子模式和
`dijun` / `violin` 仍未测试。旧代社区另一次实测只覆盖 skip-KSU
rootd 路径。O1 测试版 v3.3.5-o1-test（含隐藏控制台，versionCode 26）与 staging
构建 v3.3.6-o1-shadow-test（versionCode 27，未发布）都只是历史。

v4.1.0 的 status companion v4 另由**维护者在 `yingtian` / OS4.0.21 实测**：春秋 Native check-Eros 检测项
**8 → 6**，“设备取得ROOT权限/异常模块”与“检测 SELinux Policy 时发现可疑问题”两项消失，`o3selhide` 不出现在
`/proc/modules` 与 `/sys/module`；剩余 6 项（USB 调试、mount_mask、Download/advanced、MT2、风险应用、
`Found property=persist.logd.size 非空`）与本项目无关，最后一项是用户手动在开发者选项开启的属性。该结果只覆盖
companion 的 status 隐藏/过滤效果，不是 O1 模式的真机验证。

v4.1.1（2026-11-18）继续补 companion：KernelSU 自带的“隐藏 SELinux 修改”在玄戒内核上无效
（`ksu_patch_text` 写 `.rodata` 被 EL2 stage-2 保护静默丢弃），旧 companion 只伪造了状态页，所以 check-Eros 仍会报
`status.sequence/policyload` 与 `access seqno`——`access` 响应携带注入后策略的 seqno（2），而伪状态页是 late-load
数值（sequence=4、policyload=1）；上游 KernelSU 用注入前的 backup policy 计算 `access`（seqno=1）所以自洽，我们拿不到
backup policy，只能在响应里改写该字段。**维护者实测**（`yingtian` / OS4.0.21.0.XBMCNXM）：加载 KSU + 随包 companion 后
春秋 Native check-Eros **4.6.3** 为 **6** 项，与未加载 KernelSU 的干净启动基线（**6** 项）一致；「检测 SELinux Policy」
卡片消失（修复前为 **7** 项并带该卡片）。

没装管理器？按钮会变成 **安装 KernelSU 管理器**，点击后安装内置 APK（按系统
提示确认即可）。只有 O1 影子模式需要它；skip-KSU 回退路径不加载 KernelSU，
因此既没有管理器可装，也没有 `su`。

## 可选 wacom 链（v4.2.0，实验性）

默认不启用，只在 **yingtian**（Pad 9 Pro Max，OS4.0.21，内核
`6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`）上验证过；O1
（`dijun` / `jinghu` / `violin`）与 `lhasa` 尚未适配，O1 profile 下 App 会隐藏该开关。

1. 干净启动设备（SELinux Enforcing、未加载 KernelSU、未自动启动 Shizuku），按上面的步骤
   连好 Shizuku。
2. 打开 **Oxygen Root**，点“实验性 Wacom 内核链”行，阅读警告后点 **启用**；再点
   **Continue to UID 0**。载荷会收到 `O3P_ROOT_CHAIN=wacom`，走 wacom UAF 链而不是默认的
   CVE-2026-98260 链。
3. 成功时日志大致包含（顺序可能略有差异）：

```text
WACOM staging /data/local/tmp/o3w/ksu.ko tag=… len=…
pre panic_on_oops=…
pre selinux enforce=…
file_systems=… fs@…
init_task=… first node=… self pid=…
task=… pid=… comm=…
fixcred finit=0 errno=…
verify cred=… real=… want=… uid=0 euid=0
fs after fsfix first=nodev	sysfs
FS_RESTORE OK
COMPANION_MODULE_LIVE=1
KSU_MODULE_LIVE=1
ROOT ACHIEVED via cred overwrite
WACOM_CHAIN rc=0
WACOM_KSU_LIVE=1
```

App 只在同时看到 `WACOM_CHAIN rc=0` 与 `WACOM_KSU_LIVE=1` 时才判定“KernelSU 已加载”并打开
管理器。成功后 SELinux 回到 **Enforcing**、`/proc/filesystems` 首行恢复为 `nodev sysfs`，
设备不会因此重启；失败时按 App 提示重启后再试（重启会清掉全部临时状态）。

**安全设计**：链内先置 `panic_on_oops=0`、SELinux permissive 以降低 Oops 致死风险；用
`/proc/filesystems` 做任意读时会临时改写内核 `file_systems` 全局，**继续之前一定用
`fsfix.ko` 还原并校验**（`FS_RESTORE OK`）；`fixcred.ko` 在内核上下文补齐 `cred` /
`real_cred`；`ksu_relink` 只对随包的 KernelSU LKM 做 ELF 重链接后 `finit_module`。这条链
不创建僵尸进程、不使用 POSIX timer，所以没有默认链“僵尸被 init 收尸 → `rb_next` panic”
的失效模式；但它仍是实验性代码，只在当前 boot 有效。

**ADB Root**：在 wacom 链下从 SukiSU Nova 管理器启用 ADB Root 正常（adbd 以 root 重启、
设备不挂）；默认僵尸链下该操作曾导致内核挂起（2026-11-18 调查），默认链重新验证前请只在
wacom 链下使用。

资产与实现细节见 [`payload/README.zh-CN.md`](payload/README.zh-CN.md)、
[`docs/research/CVE-2026-99491.zh-CN.md`](docs/research/CVE-2026-99491.zh-CN.md)。

## 仓库结构

```
AGENTS.md   自动化贡献者入口（不变量、陷阱、检查）
app/        Android App 源码（Java）、manifest、res、build.sh
payload/    o3p.c（利用载荷 + 运行时 KernelSU 加载器）、248 符号回退表 /
            重链接器、mk_payload.py、build-payload.sh、legacy/（早期版本）
tools/      OTA/内核提取 + 校验脚本
docs/       架构、安全、构建、OTA 分析、可行性报告、证据截图
scripts/    工具链下载、环境模板、一键构建
release/    预编译 APK + 校验和
third_party/ 内置第三方组件的许可说明
```

## 构建

```bash
bash scripts/fetch-toolchain.sh
cp scripts/env.example.sh env.sh && . ./env.sh   # 修改路径
bash payload/build-payload.sh                    # -> payload/build/libo3p.so
bash app/build.sh                                # -> app/build/o3root2.apk
```

完整前提与排错见 [`docs/BUILD.md`](docs/BUILD.md)（中文版
[`docs/BUILD.zh-CN.md`](docs/BUILD.zh-CN.md)）。

## 限制

- **仅当前 boot**：重启会移除 root 与 KernelSU。持久化需要改
  `boot`/`init_boot`（被锁定的 bootloader 挡住），不在范围内。
- **概率性 / 成功率**：UAF 竞态需要 1–6 次尝试（偶尔更多），App 会自动重试；
  重启通常有帮助。v4.1.0–v4.1.2 的载荷与 v4.0.1 相同（提权路径与 v3.3.7.4 相同）；v4.2.0 的默认链载荷行为也不变（新增的 `wacom_chain()` 只在开关开启时生效），成功率数据沿用历史版本：reclaim v2
  在 `yingtian` / OS4.0.21 上 10 次冷启动 **8/10 成功**（维护者实测；attempts 平均
  1.9、成功轮 2.12、最慢整轮 81 s 含 55 s 启动等待），**未达 ≥90% 目标**；2 次失败
  均为 `SAFE_ABORT reason=NO_RECLAIM`。该配置已按 SLUB 分析冻结：剩余 `NO_RECLAIM`
  来自分配器保留约 20% victim slab 页（`cpu_partial` / `min_partial` 默认值），更长
  等待、更多轮数、多 CPU churn、churn 重构均实测在噪声内或更差，**未采用任何代码
  改动**，churn 重构只留在研究笔记；完整数据见 `docs/research/SUCCESS-RATE.md`。
- **`SAFE_ABORT` 不等于“失败永远安全”**：它把“未知页 → 直接释放”改成“抱僵尸到
  重启”，只是延后风险。若持有僵尸的载荷被杀（手动重启、OOM、force-stop），僵尸
  被 reparent 给 init，init 的 `wait4` 仍可能命中损坏的 timer 树而 panic
  （2026-11-16 22:22 的 `PID 1 Comm: init`、`rb_next` panic 即此类）。中止后请
  按 App 提示重启；`O3P_LEGACY_REAP=1` 只为调试，**不要**在生产路径使用。
- **wacom 链（v4.2.0，可选）的边界**：只在 `yingtian`（OS4.0.21 / 内核
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`）适配并真机验证；O1（`dijun` / `jinghu` / `violin`）
  与 `lhasa` 未适配，换内核需按 profile 重新适配常量/符号。链内会临时改写内核 `file_systems` 全局以实现任意读，
  **继续前一定用 `fsfix.ko` 还原并校验**（`FS_RESTORE OK`，`/proc/filesystems` 首行回到 `nodev sysfs`）；若进程
  在还原前死亡可能需重启恢复。它还会临时把 `panic_on_oops` 置 0、SELinux 置 permissive，成功后 SELinux 由
  管理器路径回到 Enforcing，重启清空一切临时状态；同样只有当前 boot 有效。该链不创建僵尸、不用 POSIX timer，
  但仍是实验性代码，失败可能需重启。**在 wacom 链下开启 ADB Root 正常；默认僵尸链下开启 ADB Root 曾导致内核
  挂起（2026-11-18 调查），在默认链重新验证前建议只在 wacom 链下使用 ADB Root。**默认链不受影响。
- **status companion 的边界**：v4.1.0 起的 `o3selhide.ko`（v4.1.1 补齐 `access` 响应的 `seqno` 改写；v4.1.2 / v4.2.0 未改）只是 **status/access 响应层面**的隐藏与写入过滤，不是通用 SELinux 隐藏：v4.1.1 仅把 `access` 响应的 `seqno` 换回干净启动值 1，不改变真实策略；
  `filter_ksu` 只拦截 buffer 含 `ksu`（大小写不敏感）的 `context` / `access` 写入，且只对 app uid≥10000 生效；
  `hide_self` 只把自身从 `/proc/modules` 与 `/sys/module` 摘掉（链表 / kobject 已被改写），**不要依赖它可安全卸载**，
  随重启恢复。它在官方 KernelSU LKM 下也生效的前提是**在 KSU 之前加载**；companion 不改变终态 SELinux（仍由载荷恢复 Enforcing）。
- **SELinux 姿态**：v3 终态是 **Enforcing**，`selinux_state` 干净（`policycap`
  不变），MAC 保持开启。只有旧路径 `O3P_SELDIRTY=1` 会停在 Permissive（全系统
  MAC 关闭）；见安全说明。O1 **影子模式**下 SELinux 也回到 Enforcing（由载荷在
  垫片就绪后显式恢复，`SELINUX_RESTORE rc=0 enforce=1`）；skip-KSU 回退路径则按设计停
  **Permissive**：stage 0 清掉 `enforcing`，没有 KernelSU 去重新开启，
  `policycap` 不变，重启可干净恢复 Enforcing。
- **O1 与 KernelSU**：v3.3.7.2 起（v4.1.0 默认传统模式仍保持）在两代已分析 O1 内核上通过**影子 syscall 表**加载
  内置 tiann KernelSU LKM（实验性；2026-11-15 在 `jinghu` / OS4.0.5.0 上**社区
  实测一次成功**，维护者未独立复验）；其他 O1
  构建、垫片资产缺失或安装失败时会回退旧的 skip-KSU 路径——该路径不加载 LKM
  （`sys_call_table` 受 EL2 只读保护），root 仅由 `@o3p_rootd` 提供，没有
  KernelSU 管理器、没有 `su`、没有 KSU allow-list，重启即失去 root。O1 硬件
  证据：旧代只有一份社区报告（`jinghu` / OS4.0.0.16，issue #2；维护者未独立
  复验，且只验证了 skip-KSU rootd 路径），新代（4.0.5.0 / 4.0.6.0）影子模式
  2026-11-15 有一次社区实测成功（维护者未独立复验；无重启后复测、无管理器
  授权/`su`/模块安装测试、无第二次冷启动）。v3.3.5 及更早版本在新代 OTA 上会因旧
  `selinux_state` 常量而失败，请用 v4.2.0（O1 路径自 v4.1.0 起未变）。v4.1.0 新增的自适应模式与自定义 `.ko`
  尚未经 O1 真机验证，默认仍为传统模式（行为与 v4.0.1 相同）。
- **旧 policycap 副作用**：仅 `O3P_SELDIRTY=1` 时存在。该路径仍写旧的脏值，任何
  `setenforce 1` 都会让 Wi-Fi TX 卡住，直到 `setenforce 0` 或重启；v3 默认不碰
  `policycap`、也不再带恢复 UI（v1.8–v2.1 有守护与一键恢复）。
- **KernelSU LKM ABI**：上游模块是为 `6.18.32-4k` 构建的；这里为 `6.18.21`
  内核重链接，因此会污染内核（taint）。不要把它当生产级 root 方案。
- **SukiSU 管理器与 LKM 的 UAPI 兼容**：SukiSU 在 v3.0.0 更名为 SukiSU-Nova，
  管理器包名从 `com.sukisu.ultra` 改为 `com.sukisu.nova`，内核 UAPI 升到 6；
  因此**新 Nova 管理器与旧 Ultra LKM 互不兼容**（反之亦然），必须配对使用。
  v4.1.0 起（v4.2.0 同）仍同时内置 Nova LKM（tag 4）与旧 Ultra LKM（tag 3，冻结保留），按已装
  管理器自动选择，两者同时安装时优先 Nova（可用 `O3P_KSU_FORK=sukisu` 强制旧
  Ultra、`sukisu-nova` / `nova` 强制 Nova）。Nova LKM 只做了静态兼容性检查
  （259 个未定义符号在三个 6.18.21 内核符号表中均存在、`missing=0`；vermagic
  flags 与 6.18.32 一致），**未做真机验证**；spoofed / 随机包名管理器无法自动
  识别，需环境变量覆盖。
- **绑定 profile**：偏移/地址是按这个确切内核编译的。换内核构建需要新的
  profile（见 `docs/ARCHITECTURE.md` 的移植章节）。wacom 链的 profile（`adapt_out_o3b`，6.18.21 yingtian）
  与其内核常量/符号绑定更紧，换内核必须重新适配。O1 profile 是唯一受控例外：
  载荷同时携带两代 O1 的 `selinux_state` 常量，按内核 release 字符串选择
  （`g1d099fcb35e0` → `0xffffffc082958630`，`g284297031c53` → `0xffffffc082959630`），
  接受 OS4.0.x 中 `6.18.21-android17…-4k` 系列的任意构建并沿用 O1 地址；其他
  静态地址未做比对、会带警告，且影子模式只在两代**精确**内核构建上启用（宽松
  构建回退 skip-KSU）。旧代影子模式未测试（仅 `jinghu` 的 rootd 路径社区实测），
  新代影子模式 2026-11-15 有社区实测一次（维护者未独立复验，见
  `docs/evidence/o1-shadow-success-2026-11-15/`）。

## 证据

`docs/evidence/` 里有设备截图：v3 App 成功日志（`v3_app_log.png`）、Enforcing
下的 KernelSU 管理器（`v3_ksu.png`）；O1 影子模式首次成功证据在
[`docs/evidence/o1-shadow-success-2026-11-15/`](docs/evidence/o1-shadow-success-2026-11-15/README.md)
（App LogBox + KernelSU 管理器截图，`jinghu` / OS4.0.5.0，2026-11-15）。v4.1.0 的 companion v4 由
**维护者在 `yingtian` / OS4.0.21 实测**（春秋 Native check-Eros 8 → 6，`o3selhide` 不在 `/proc/modules` 与
`/sys/module`，剩余 6 项与本项目无关）；该结果只覆盖 companion 的 status 隐藏/过滤。v4.1.1 的 companion 修复由维护者在同一设备复测：春秋 Native check-Eros 4.6.3 为 **6** 项，与干净启动基线（6 项）一致，「检测 SELinux Policy」卡片消失（修复前 7 项）。v4.2.0 的 wacom 链由维护者在 `yingtian` / OS4.0.21 实测
（2026-11-25）：干净启动（Enforcing、无 KSU、未自动起 Shizuku）下由 App 点一次“继续”跑通——KSU 已加载、
SukiSU Nova 管理器正常、SELinux 回到 Enforcing、设备未重启、`/proc/filesystems` 正常、`COMPANION_MODULE_LIVE=1`；
记录见 [`docs/research/CVE-2026-99491.zh-CN.md`](docs/research/CVE-2026-99491.zh-CN.md)。旧的
v1.8 守护/恢复截图（`v18risk.png`、
`v18rec.png`）保留作为历史。详细日志与完整记录在
[`docs/APP_O3_ROOT.md`](docs/APP_O3_ROOT.md)。

v3.3.7.4 的 reclaim v2 冷启动统计（10 次）与 App 端到端记录由维护者在 `yingtian` /
OS4.0.21 上实测；v4.0.1 / v4.1.0 的载荷沿用 reclaim v2 路径与同一数据集（v4.0.1 维护者实测 10 次 8/10）。完整数据见
[`docs/research/SUCCESS-RATE.md`](docs/research/SUCCESS-RATE.md)（研究数据，已按 SLUB
分析冻结）；设备侧记录见 [`docs/APP_O3_ROOT.md`](docs/APP_O3_ROOT.md) 末尾 v3.3.7.4 段
与 v4.0.0.0 / v4.0.1 / v4.1.0 段。

## 文档

| 文件 | 内容 |
|---|---|
| `docs/AGENT_HANDOFF.md` | 自动化贡献者交接：已验证状态、失败实验、待办、复现流程 |
| `docs/AGENT_HANDOFF.zh-CN.md` | 交接说明（中文版） |
| `docs/ARCHITECTURE.md` | 利用链、写原语、KernelSU 加载（运行时 kallsyms，默认不打补丁）、常量、移植 |
| `docs/ARCHITECTURE.zh-CN.md` | 架构说明（中文版，含 O1 影子 syscall 表设计） |
| `docs/O1_KERNELSU_SHADOW.md` | O1 影子 syscall 表 + KernelSU LKM 二进制度补丁的设计与集成说明（英文） |
| `docs/SECURITY.md` | 威胁模型、副作用、恢复/清理 |
| `docs/SECURITY.zh-CN.md` | 安全说明（中文版） |
| `docs/BUILD.md` | 构建 + 安装 + 验证 |
| `docs/BUILD.zh-CN.md` | 构建说明（中文版） |
| `docs/TESTING_O1.zh-CN.md` | O1 测试指引（中文，含内核模块模式与自定义 `.ko`） |
| `docs/APP_O3_ROOT.md` | 完整开发日志 / 验证报告（中文） |
| `docs/research/SUCCESS-RATE.md` | reclaim v2 冷启动成功率数据集与测试记录（英文，随测试更新） |
| `docs/research/SELINUX-HIDE.zh-CN.md` | KernelSU「隐藏 SELinux 修改」在玄戒内核失效的分析与 companion 解决路径（中文研究笔记，含 v4.1.1 `access` seqno 修复） |
| `docs/research/CVE-2026-99491.zh-CN.md` | wacom HID UAF（CVE-2026-99491 同域）研究笔记与 v4.2.0 可选 wacom 链集成记录（中文） |
| `docs/V3-DESIGN.md` | v3 设计分析；单次回收方案为何被放弃 |
| `docs/PRIOR-ART.md` | 先前工作、致谢与采用矩阵（来源 + 提交） |
| `docs/PRIOR-ART.zh-CN.md` | 先前工作与致谢（中文版） |
| `docs/history/README.md` | 历史报告索引（日期与过时原因） |
| `docs/history/OTA_4.0.16_kernel_report.md` | OTA 提取、内核分析、KASLR 常量（中文） |
| `docs/history/CVE-2026-98260_FEASIBILITY.md` | 漏洞分析与上游修复引用 |
| `docs/history/CVE-2026-98260_FEASIBILITY.zh-CN.md` | 可行性报告（中文版） |
| `docs/history/ROOT_ACHIEVED_OS4.0.16.md` | 首次端到端运行记录（中文） |
| `docs/history/ALTERNATIVE_ROOT_DIRECTIONS.md` | 本方案之前考虑过的方向（中文） |
| `AGENTS.zh-CN.md` | 自动化贡献者入口（中文版） |
| `README.zh-CN.md` | 本 README 的中文版 |
| `payload/README.md` / `payload/README.zh-CN.md` | 载荷说明（英文 / 中文） |
| `tools/README.md` / `tools/README.zh-CN.md` | 工具脚本说明（英文 / 中文） |
| `NOTICE.zh-CN.md` | 第三方组件说明（中文版） |
| `third_party/NOTICE.zh-CN.md` | 第三方组件明细（中文版） |

## 免责声明

本项目仅用于**安全研究与教育**目的发布。

- **只可用于你本人拥有**、且可以承受丢失或重置的设备；不要在共享、公司或第三方设备上使用。
- 运行本工具可能导致设备**崩溃、重启或软砖**，造成**数据丢失**，并使**保修失效**。它会修改内核内存并加载未签名内核模块；在下一次重启前，设备处于非标准、已污染状态。
- 在你所在司法辖区或设备/运营商条款下，使用本工具可能**违法或违约**；合规责任由使用者自行承担。
- 本软件按**“现状”提供，不附带任何明示或默示担保**，包括但不限于适销性、特定用途适用性与不侵权担保。作者与贡献者**不对**因使用本软件产生的任何索赔、损害或其它责任负责。
- 本项目与小米、KernelSU、Shizuku、Google 无隶属、背书或支持关系；相关商标归其各自所有者。
- 若不接受上述条款，请勿使用本软件。

## 许可证

MIT —— 见 [`LICENSE`](LICENSE)。内置第三方组件保留各自许可证；见
[`NOTICE.md`](NOTICE.md) 与 [`third_party/NOTICE.md`](third_party/NOTICE.md)
（中文说明见 [`NOTICE.zh-CN.md`](NOTICE.zh-CN.md)）。

---

[![](https://img.shields.io/badge/powered_by-dsh-4D6BFE?style=flat-square&logo=deepseek&logoColor=white)](https://github.com/deepseek-ai/deepseek-harness)
