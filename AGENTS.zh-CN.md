# AGENTS.zh-CN.md — 自动化贡献者入口（中文版）

> 英文原版：[`AGENTS.md`](AGENTS.md)。若两者不一致，以英文版为准，并同步本文件。
> 交接细节（已验证状态、失败实验、待办、复现流程）见
> [`docs/AGENT_HANDOFF.zh-CN.md`](docs/AGENT_HANDOFF.zh-CN.md)。

本仓库交付 **Oxygen Root**（App 显示名 / 启动器 label 自 v3.3.7.4 起，v4.0.0.0 起配新图标；v4.1.0 起 O1 影子模式有传统 / 自适应两种内核模块模式；v4.1.1 只更新 status companion（`access` 响应 seqno 改写）；v4.1.2 只修 O1 自定义 `.ko` 选择守卫与管理器配对；v4.2.0 新增默认关闭的实验性 wacom UAF 链（`payload/o3w/`，仅 `yingtian` 真机验证）；包名仍 `o3.st.root1`，项目/仓库名仍是 O3 Root）：一个由 Shizuku 驱动的 Android 应用，在小米 `yingtian`
（Pad 9 Pro Max）/ `lhasa`（Xiaomi 18 Fold，HyperOS 4.0.26）、内核 `6.18.21`
上利用 `CVE-2026-98260`，加载 KernelSU LKM，并在当前 boot 内保留一个 root
守护进程。请先读本文件，再读 `README.md`、`docs/AGENT_HANDOFF.md`、
`docs/ARCHITECTURE.md`。

## 状态

- 发布 **v4.2.0**（最新稳定版，2026-11-25）：`release/o3root2-v4.2.0.apk`
  （`14,661,512 B`，`sha256 a7e9746acd94303e4c98bfa8d6e87630247f0140db8e0b2b66e0b0fa2d5e3f85`，
  versionCode 40200 / `4.2.0`；显示名 **Oxygen Root**，包名 `o3.st.root1` 不变、可覆盖升级）。
  **默认 CVE-2026-98260 链与全部既有行为不变**；新增**可选、实验性**的第二条提权链 **wacom UAF 链**
  （App 内“实验性 Wacom 内核链”开关，默认关闭，开启前有警告确认）：自研实现，基于公开的 HID wacom
  use-after-free 家族（CVE-2026-99491 同域问题），不是上游 exploit 的移植；不创建僵尸进程、不用 POSIX
  timer，因此没有默认链“僵尸被 init 收尸 → `rb_next` panic”的失效模式。链路：wacom HID UAF → 8 字节内核写 →
  借 `/proc/filesystems` 内核任意读 → 当前进程 `cred`/`real_cred` 指向 `init_cred` → root daemon →
  kallsyms 重链接加载内置 KernelSU LKM（`fixcred.ko` 修 `real_cred`、`fsfix.ko` 还原 `file_systems` 全局）。
  随包资产：`o3w` 34,056 B、`fixcred.ko` 192,960 B、`fsfix.ko` 189,280 B、`ksu_relink` 11,768 B
  （`payload/o3w/prebuilt/`，由 `app/build.sh` 的 `WACOM_PRE` 复制进 assets）；载荷 `libo3p.so` 2,135,876 B
  （sha256 `59b396a8…`）、`o3p.bin` 97,152 B（sha256 `00cea326…`）；companion `o3selhide.ko` 不变
  （224,496 B / `4c6eb682…`）。**验证范围**：wacom 链只在 `yingtian`（OS4.0.21 / 内核
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`）真机验证——干净启动（Enforcing、无 KSU、
  未自动起 Shizuku）由 App 点一次“继续”跑通：KSU 已加载、SukiSU Nova 管理器正常、SELinux 回到
  Enforcing、设备未重启、`/proc/filesystems` 正常、`COMPANION_MODULE_LIVE=1`；另确认 wacom 链下启用
  ADB Root 正常。O1 仅在当前内核（`g284297031c53`）提供**静态标定** profile（符号取自 O1 内核、结构偏移经 O3 BTF/反汇编交叉核对），App 会显示该开关但多弹一层 O1 风险确认，**从未在 O1 真机运行**；旧代 OS4.0.0.x 仍隐藏/不支持。`lhasa` 尚未适配（需其内核常量/符号）。
  **已知限制**：wacom 链仅在 yingtian 真机验证；O1 当前内核为静态标定 profile（从未在 O1 真机运行，多一层警告）；旧代 O1 与 lhasa 未适配；仅当前 boot、实验性、失败可能需重启；默认链不受影响。
- 上一正式版 **v4.1.2**（历史，2026-11-21）：`release/o3root2-v4.1.2.apk`
  （`14,456,469 B`，`sha256 5b6db51f73cfcd49e8f943731c674e87a20dc4eb53bd43e936017706943a62b8`，
  versionCode 40102 / `4.1.2`）：**只修 O1 分析内核影子模式的自定义 `.ko` 选择**——去掉 v3.3.6 遗留的
  “O1 影子暂存”守卫（它会在选择 KernelSU 系 `.ko` 时直接拒绝，根本到不了 `O1LkmValidator`），选择后按
  通过/警告/不通过 + 强制尝试 + 内置 blob 回退；传统模式所选自定义 `.ko` 不再强制配对 tiann 管理器，
  `o1ShadowUid` 改用实际管理器包名。App 其它行为、payload loader、companion 与载荷均与 v4.1.1 相同
  （`libo3p.so` 2,134,284 B / `4af538d9…`、`o3selhide.ko` 224,496 B / `4c6eb682…`）。**未做新的 O1
  真机验证**，自适应/自定义 `.ko` 仍未 O1 真机验证。
- 更早正式版 **v4.1.1**（历史，2026-11-18）：`release/o3root2-v4.1.1.apk`
  （`14,456,469 B`，`sha256 8abf0f26a02902a4d7ef5be4b6eccbb07680690d88f60db9c13aa440f92a465b`，
  versionCode 40101 / `4.1.1`；显示名 **Oxygen Root**，包名 `o3.st.root1` 不变、可覆盖升级）。
  **只更新 status companion**（`o3selhide.ko` 224,496 B，sha256
  `4c6eb682ca93efa851c7555b5066cb446b97c3fdb3d525e0709ec1fe7b0be213`，以 `assets/o3selhide.ko`
  打进 APK；源码 `payload/companion/o3selhide.c`）：App UI/行为、payload loader 与提权链不变。对
  app uid（≥10000）读 `/sys/fs/selinux/access` 时，把 av_decision 的 `seqno` 从真实策略值（KSU
  注入规则后为 2）改写回干净启动值 1；status 页继续用上游 late-load 数值（version=1、sequence=4、
  enforcing=1、policyload=1、deny_unknown=1）；`filter_ksu` 与 `hide_self` 保留。**维护者实测**
  （`yingtian` / Xiaomi Pad 9 Pro Max / OS4.0.21.0.XBMCNXM）：加载 KSU + 随包 companion 后春秋
  Native check-Eros 4.6.3 为 **6** 个异常项，与未加载 KernelSU 的干净启动基线（6 项）一致；
  「检测 SELinux Policy」卡片（`status.sequence/policyload`、`access seqno`）消失（修复前 7 项并
  带该卡片）。4.1.1 未另行重跑 App 全流程 E2E（只换 companion 资源；已校验 APK 内 asset 与构建
  产物逐字节一致，并用 payload 路径加载验证）。**已知限制**：companion 仍只覆盖 status/access
  两条路径，不是通用 SELinux 隐藏；`SAFE_ABORT` 仍非绝对安全。
- 历史发布 **v4.1.0**（2026-11-17）：`release/o3root2-v4.1.0.apk`
  （`14,456,469 B`，`sha256 b21f0fa902190950fd2ce4a3d813833f71fe23678b75b786b03813c8f976f409`，
  versionCode 40100 / `4.1.0`；显示名 **Oxygen Root**，包名 `o3.st.root1` 不变、可覆盖升级）。
  新功能：① **O1 精确内核影子模式新增“内核模块模式”**——传统（默认，tiann + 影子表，行为与
  v4.0.1 相同）/ 自适应（实验性，按已安装管理器自动选 tiann / KernelSU-Next / SukiSU Ultra /
  SukiSU Nova；切换需警告 + 勾选确认，选择持久化到 SharedPreferences `o3root` / `o1_adaptive`）；
  ② **O1 影子模式支持自定义 `.ko`**——新增 `O1LkmValidator`（ELF64/AArch64/`ET_REL`、
  `.modinfo name=kernelsu`、5 个必需符号 `ksu_syscall_dispatcher` / `ksu_dispatcher_nr` /
  `ksu_install_fd` / `ksu_sys_enter_handler` / `ksu_patch_text`、到 `setenforce` 与
  `tracepoint_probe_register_prio` 的 `R_AARCH64_CALL26`、`ksu_install_fd` 魔数 `0x6fbb3035`、
  vermagic 同系列，判定 通过/警告/不通过，不通过仍可“仍然尝试”），`PayloadRunner` 不再硬编码 tiann；
  ③ **status companion v4**——`hide_self`（从 `/proc/modules` 与 `/sys/module` 隐藏自身）+
  `filter_ksu`（kprobe 重定向 `selinux_transaction_write` 的 `write_op` 调用，对 app uid≥10000 且
  buffer 含 `ksu` 的 context/access 写入返回 `EINVAL`），在官方 KernelSU LKM 下也生效（必须在
  KSU 之前加载）。产物：`libo3p.so` 2,134,284 B（sha256 `4af538d9…`）、`o3p.bin` 95,560 B
  （sha256 `d565ac11…`）、`o3selhide.ko` 222,256 B（sha256 `e0413879dc4b8e385cb35f9cc691fbd3ee22bf8ab997336fca1de197e38c8561`）、
  `o3ksu_shadow.ko` 19,288 B（sha256 `1acab527…`）。实测（**维护者 `yingtian` / OS4.0.21 实测**）：
  春秋 Native check-Eros 检测项 **8 → 6**，“设备取得ROOT权限/异常模块”与“检测 SELinux Policy 时发现可疑问题”
  两项消失，`o3selhide` 不出现在 `/proc/modules` 与 `/sys/module`，剩余 6 项与本项目无关。
  **已知限制**：自适应模式与 O1 自定义 `.ko` 尚未经 O1 真机验证（默认仍传统，O1 行为与 v4.0.1 相同）；
  `filter_ksu` 只针对含 `ksu` 的写入且仅 app uid≥10000；status 隐藏仍限 status 层面；`SAFE_ABORT` 仍非绝对安全。
- 历史发布 **v4.0.1**（2026-11-17）：`release/o3root2-v4.0.1.apk`（`14,444,181 B`，
  `sha256 fc1295996f0219096e90eadeb57f44d3bc81b4e3e4a1dca16e5e74d11244cc1e`，versionCode 40001 / `4.0.1`）：
  把 status-only companion `o3selhide.ko`（211,440 B）打进 APK assets，载荷在提权后、KSU 之前
  `finit_module` 加载（参数 `min_uid=10000`），并新增 companion 加载与 `--stat` 探针；其余与 v4.0.0.0 相同。
  维护者实测 10 次冷启动 **8/10**（历史数据，保持不变）。
- 历史发布 **v4.0.0.0**（2026-11-17）：`release/o3root2-v4.0.0.0.apk`
  （`14,341,716 B`，`sha256 0068c417d69ca3cd752f1619b6ef185844501c00a28065bf782cc62d3a2bc939`，
  versionCode 40000 / `4.0.0.0`；**身份/打包版本**：新图标与 UI 为液氧配色：近白霜色圆角底（`#FAFEFF`）+ 液氧渐变色
  O 环（`#CFEFFF → #7CC8F0`）+ 亮青蓝下标 2（`#2AA8E8`，含纯白单色层），App 门禁与载荷和
  v3.3.7.4 完全相同）。版本号从 3.3.7.4 / code 33 跳到 4.0.0.0 / code 40000，因为
  累计行为面已达发布级：Oxygen Root 改名/设备行/LogBox 三档过滤/日志分享/滚动修复、
  reclaim v2（多轮 reclaim、pipe 8 KiB 引擎、`BAD_OFFSET_REPAIR`、SAFE_ABORT 僵尸契约、
  probe 生命周期修复）、SukiSU Nova 识别（tag 4 LKM、`com.sukisu.nova`、UAPI 6）、
  10 次冷启动 8/10 实测。成功率优化按 SLUB 分析冻结在 v3.3.7.4 配置：剩余
  `NO_RECLAIM` 来自分配器保留约 20% victim slab 页（`cpu_partial` / `min_partial`
  默认值），更长等待、更多轮数、多 CPU churn、churn 重构均实测在噪声内或更差，**未
  采用任何代码改动**，churn 重构只留在研究笔记。产物与 v3.3.7.4 相同：`libo3p.so`
  2,132,836 B（sha256 `9f174f12…`）、`o3p.bin` 94,112 B（sha256 `fb296b0c…`）；APK 内
  `assets/o3ksu_shadow.ko` 仍为 19,288 B（sha256 `1acab527…`，未变）。**O1 影子模式、
  两代 `selinux_state` 常量与四种内置 LKM（含 SukiSU-Nova tag 4）都不变**。实测沿用
  v3.3.7.4 记录（**维护者在 `yingtian` 实测**，2026-11-16）：OS4.0.21 / 内核
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`，v2 载荷 10 次冷启动
  **8/10 成功**、2 次 `SAFE_ABORT`（均 `NO_RECLAIM`）、无 panic、attempts 平均 1.9
  （成功轮 2.12）、最慢整轮 81 s（含固定 55 s 启动等待）；App 端到端第 1 次冷启动
  SAFE_ABORT（App 正确提示重启），第 2 次冷启动 6 s 内 KernelSU 加载、SELinux
  Enforcing、SukiSU Nova 管理器显示 `LKM / 自定义 / 越狱模式`、钩子
  `Tracepoint Syscall Redirect`。冷启动 80% **未达 ≥90% 目标**，失败主因是“受害页
  从未归还 buddy”而非 spray 容量不足；该配置已冻结（完整数据见
  `docs/research/SUCCESS-RATE.md`）。上一正式版 v3.3.7.4
  （`release/o3root2-v3.3.7.4.apk`，`14,415,444 B`，sha256 `6d36561d…`，versionCode 33）
  已从 `release/` 移除，仅保留历史数据与 git tag；其改动为显示名改 **Oxygen Root**
  （包名仍 `o3.st.root1`、可覆盖升级）、App/UI 与 reclaim v2（详见
  `docs/APP_O3_ROOT.md` 末尾 v3.3.7.4 段）。再上一版 v3.3.7.3（`14,407,252 B`，sha256
  `069c6d9f…`，versionCode 32；把内置 LKM 容器扩到四种并新增 SukiSU-Nova）同样已从
  `release/` 移除，仅保留历史数据；v3.3.6（`release/o3root2-v3.3.6.apk`，`14,243,344 B`，
  sha256 `c53bc16b…`，versionCode 28）继续可用；v3.3.5（`release/o3root2-v3.3.5.apk`，
  `14,243,344 B`，sha256 `28dd6652…`，versionCode 25）与更早的 v3.3（sha256
  `c98a9ced…`）、v3.2（`14,239,248 B`，sha256 `64bbc654…`）保留在 git 历史 tag。
- **v4.2.0 兼容性结论**：默认 CVE-2026-98260 链、App 门禁、O1 路径、companion 与内置 LKM 集合都与
  v4.1.2 相同（`libo3p.so` 2,135,876 B / `59b396a8…` 只是多了默认不启用的 `wacom_chain()` 分支）；
  新增的 wacom 链当前只在 `yingtian`（OS4.0.21 / 内核 `…805aa6adea19…`）真机验证；O1 当前内核（`g284297031c53`）会显示该开关并多一层警告（profile 仅静态标定、从未在 O1 真机运行），旧代 O1（`dijun`/`jinghu`/`violin`）隐藏该开关；`lhasa` 未适配。默认链支持矩阵与风险面不变：`yingtian` 沿用 companion 实测 + 一次 wacom App E2E；
  `lhasa` 仍未实机；O1 结论见下。
- **v4.1.2 兼容性结论**：只修 O1 分析内核影子模式的自定义 `.ko` 选择（去掉 v3.3.6 遗留守卫，选择后走
  通过/警告/不通过 + 强制尝试 + 内置 blob 回退；传统模式所选 `.ko` 不再强制 tiann，`o1ShadowUid` 用实际
  管理器包名）；载荷、companion、内置 LKM 与 App 其它行为都与 v4.1.1 相同 → 默认链支持矩阵与风险面不变；
  O1 自适应/自定义 `.ko` 仍未 O1 真机验证。
- **v4.1.1 兼容性结论（历史）**：companion-only 修复版本，只改 `o3selhide.ko`（把 app uid 的 `access`
  响应 `seqno` 改写回干净启动值 1）；App 门禁、利用链、内核 profile、内置 LKM 集合与载荷提权路径
  都与 v4.1.0 相同 → 支持矩阵与风险面不变，companion 仍必须在 KSU 之前加载。逐设备结论沿用
  v4.1.0（下条）。
- **v4.1.0 兼容性结论**：App 门禁、内核 profile 与载荷提权路径都与 v4.0.1 相同（载荷只在提权后
  追加 companion 加载与 `--stat` 探针）→ 支持矩阵与风险面不变，新增面集中在 O1 影子模式的模块选择与
  status companion v4。`yingtian`（Pad 9 Pro Max，O3）门禁与静态偏移同 v4.0.0.0：OS4.0.16 / 4.0.19 /
  4.0.21 同一内核 blob（`sha256 cde87cd7…`），维护者在 4.0.21 实测 companion v4；`lhasa`
  （OS4.0.26.0）同一内核 blob 且版本串相同 → 门禁通过、静态偏移全部适用，未真机验证（口径不变）。
  O1（`dijun` / `jinghu` / `violin`）两个已分析内核默认仍走**传统模式**（tiann + 影子表，行为与
  v4.0.1 相同）；自适应模式与自定义 `.ko` 是新增实验面，**尚未经 O1 真机验证**——`jinghu` /
  OS4.0.5.0 的 2026-11-15 一次社区实测仍是 v3.3.7.2 传统模式，维护者未独立复验；其他
  `6.18.21-android17…-4k` 在 O1 代号上进入 rootd-only“宽松”档（无 KernelSU、SELinux 可能仍
  Permissive、偏移 best-effort）——既有风险，不是 v4.1.0 回归。其他设备（如 OS3 / 6.6 内核）被固件门禁拒绝。
- **v4.0.0.0 静态兼容性结论（历史）**：App 门禁与 v3.3.7.4 完全一致、载荷字节相同 → 支持
  矩阵与风险面不变，v4 是“身份/打包”版本。`yingtian`（Pad 9 Pro Max，O3）门禁要求
  内核精确 `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`，OS4.0.16 / 4.0.19 /
  4.0.21 都是同一内核 blob（`sha256 cde87cd7…`），三者都支持；维护者在 4.0.21 实测。
  `lhasa`（Xiaomi 18 Fold，OS4.0.26.0）同一内核 blob 且版本串相同 → 门禁通过、静态
  偏移全部适用，未真机验证（口径不变）。O1（`dijun` / `jinghu` / `violin`）只有两个
  已分析内核（legacy `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` 与
  current `6.18.21-android17-5-g284297031c53-abogki553682993-4k`）启用影子模式，需要
  tiann 管理器，行为与 v3.3.7.3 / v3.3.7.4 相同；`jinghu` / OS4.0.5.0 有 1 次社区实测
  （2026-11-15），维护者未独立复验；其他 `6.18.21-android17…-4k` 在 O1 代号上进入
  rootd-only“宽松”档（无 KernelSU、SELinux 可能仍 Permissive、偏移 best-effort）——
  既有风险，不是 v4 回归。其他设备（如 OS3 / 6.6 内核）被固件门禁拒绝。
- **O1 测试构建 v3.3.5-o1-test（历史）**：`release/test/o3root2-v3.3.5-o1-test.apk`
  （`14,247,440 B`，`sha256 405158cc9fbbd140da1ef38a83d8590e47a09b5480265554c54c3fa18a5ee6a8`，
  versionCode 26 / `3.3.5-o1-test`）：v3.3.5 + 隐藏 root 控制台（O1 profile 与两步确认
  也已在正式版中）。它只适用于旧代 O1 内核（OS4.0.0.x）：在新代
  OS4.0.5.0 / 4.0.6.0 上会失败（强制旧 `selinux_state` 常量），新 OTA 请用正式版 v4.2.0。
  O1 旧代链路**社区实测一次**（GitHub issue #2：`jinghu` / OS4.0.0.16，
  两次干净启动均在 10 s 内取得 `uid=0` + `@o3p_rootd`）；维护者**未**独立复验，
  `dijun` / `violin` 仍未测试。该构建与 v3.3.5 / v3.3.6 的 O1 profile 都跳过
  KernelSU LKM（其 `sys_call_table` 补丁在 EL2 hypervisor 下无法落地）—— 因此
  不应期待 `KSU_MODULE LIVE`、管理器，终态为 Permissive。v3.3.7.2 起（v3.3.7.4 保持，v4.1.0 默认传统模式
  不变）两代**已分析**内核改走影子模式（LKM 经影子表工作，见上），skip-KSU 只作为宽松内核/垫片失败
  时的回退。上一 O1 测试构建 `release/test/o3root2-v3.3.4-o1-test.apk`
  （`14,247,440 B`，sha256 `1a298929…`，versionCode 24）留在树里作为历史。
  上一测试构建 `release/beta/o3root2-v3.2.1-console.apk`（`14,243,344 B`，
  `sha256 9cba365a…`）留在树里作为历史。
  另有一个独立的 O1“影子系统调用表”staging 包 `v3.3.6-o1-shadow-test`
  （versionCode 27，git tag `o1-shadow-table-test2`），**未正式发布**，其功能已
  并入 v3.3.7.2（v4.1.0 仍保持）；不要把它当成正式版或本文件所述的测试构建。
  载荷内置 tiann / KernelSU-Next / SukiSU Ultra / SukiSU Nova 四种 LKM，按已安装的管理器自动选择（`O3P_KSU_FORK` 可覆盖；Nova 与旧 Ultra 互不兼容，必须配对），
并默认运行时解析符号（kallsyms）；v2.1 让探测先检查 Shizuku 授权、用本地包管理器识别管理器、
授权后先探测再决定是否跑载荷，并使用唯一载荷文件名；v3.0 改为两段式（`selinux_state-7` 只清
enforcing + cred 写入），并默认不打 KernelSU init 补丁（`policycap` 干净，KSU 自己的
`setenforce(1)` 无害）；v3.1 增加自定义 .ko：应用先做 ELF/.modinfo 基础校验（AArch64 ET_REL、name=kernelsu、同一 6.18 系列），未通过时提示并可退回自适应内置模块；载荷会再次校验，文件不可读或加载失败时自动回退。v3.1.1 把选择持久化到应用 files 目录
（`custom-ko.ko` + `custom-ko.meta`），启动时恢复，失效文件自动丢弃，长按模块行清除。v3.2 让 LogBox 可选中、可复制（LogBox 头部“复制”链接复制全部日志；输出区可选中，只有读到底部附近才自动滚动）。测试构建（v3.2.1-console / v3.3.5-o1-test）额外把 root 控制台藏在长按版本行之后：三道不可跳过的确认（风险对话框、复选框、输入 `I ACCEPT ROOT RISK`）加一次性 token 才能进入；命令在载荷启动后经 rootd socket 执行（接受 uid 0/2000）。正式版不编译控制台类。v3.3 增加第二个内核 profile（初代 O1）：载荷根据 App 导出的 `O3P_SELINUX_PROFILE`
或按 `uname().release` 选择 `selinux_state` 链接地址（日志
`SELINUX_PROFILE kernel=… base=… src=…`）。初代 O1 只有一颗已分析内核
`6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`（42,936,832 B，sha256
`0d9917ca…`，`selinux_state 0xffffffc082958630`；三份 OS4.0.0.x OTA 的该内核
逐位相同）；相对 yingtian 只有 `selinux_state` 不同，`init_user_ns` 相同。
`Main.checkFirmware()` 接受 `dijun` / `jinghu` / `violin` 配这颗内核；对同属
OS4.0.x、`6.18.21-android17…-4k` 系列的其他内核走“宽松模式”（沿用 O1 地址并给出
更强警告），系列外仍然拦截。识别到 O1 机型时，App 会在启动载荷前弹出两步警告确认
（风险说明 + 勾选后才能点“开始提权”），确认后才会开始流程。该 profile 起初只做过
静态分析；首次 O1 运行（`v3.3.4-o1-test`）随后表明 KernelSU LKM 在 O1 上无法工作，
因此 v3.3.5 让 O1 profile 跳过它（`O3P_NOKSU=1`）并改由 `@o3p_rootd` 提供 root ——
没有管理器、没有自定义 `.ko`、终态 Permissive（见 `docs/TESTING_O1.md`）；v3.3.7.2
起两代已分析内核例外，见下。
2026-11-14 确认 O1 出现第二代内核（OS4.0.5.0 / OS4.0.6.0）：
`6.18.21-android17-5-g284297031c53-abogki553682993-4k`（42,940,928 B，sha256
`1a971c83…`，`selinux_state 0xffffffc082959630`）。v3.3.5 在新 OTA 上会失败：
它强制使用旧常量，该地址落在 `selinux_avc` 内部而不是清 enforcing。v3.3.6 改为
payload 同时携带两代 O1 常量、按内核 release 字符串选择（`O3P_SELINUX_PROFILE=o1`
不再强制旧常量），App 门禁同时接受两代内核串、两代都显示为“已分析构建”。v3.3.7.2
在两代**已分析**内核上启用 O1 影子模式：载荷先把 tiann LKM 的 `sys_enter`
tracepoint 注册调用改写成 `mov w0,#0` 并清除该 `CALL26` 重定位（`R_AARCH64_NONE`） 再 `insmod`，然后加载 `o3ksu_shadow.ko` 垫片——垫片
把 469 项 syscall 表复制进模块内存、把 KSU dispatcher 写进 `ksu_dispatcher_nr`
槽、用 `invoke_syscall` kprobe 把分发重定向到影子表，最后才以 `INT_MIN` 优先级注册
KSU 的 sys_enter handler；真实 `sys_call_table` 不被写。垫片失败则
`delete_module("kernelsu")` 并回退 skip-KSU（`O3P_NOKSU=1` + `@o3p_rootd`），
不会有 `-ENOSYS` 窗口。宽松内核、垫片资产缺失或非 tiann 管理器也走回退。O1 旧代
链路**社区实测一次**（`jinghu`，issue #2，但只验证了 skip-KSU rootd 路径）；
新代 2026-11-15 在 `jinghu` / OS4.0.5.0 上影子模式**社区实测一次成功**（维护者未
独立复验；旧代影子模式与 `dijun`/`violin` 仍未测试，证据见
`docs/evidence/o1-shadow-success-2026-11-15/`）。v3.3.7.3 把内置 LKM 扩为四种：SukiSU 在 v3.0.0（2026-11-15）更名为 **SukiSU-Nova**（管理器包名 `com.sukisu.nova`、UAPI 6），新增 Nova LKM（tag 4，619,984 B，sha256 `823a82a7…`），旧 SukiSU-Ultra v4.2.1-r2 LKM（tag 3）冻结保留给旧管理器；两者 UAPI 不同、必须与对应管理器配对。`tools/check_lkm_updates.py` 改为跟踪 SukiSU-Nova 上游，旧 Ultra 有意不再检查。Nova LKM 只做过静态兼容性检查（259 个未定义符号在三个 6.18.21 内核符号表中 `missing=0`；vermagic flags 与 6.18.32 一致），**未做真机验证**。v3.3.7.4 只改载荷 reclaim 与 App UI，LKM 集合与 O1 路径不变；v4.0.0.0 是身份/打包版本（液氧配色新图标与 UI + 主版本号），载荷与门禁与 v3.3.7.4 相同，LKM 集合与 O1 路径仍不变；v4.0.1 把 status-only companion `o3selhide.ko`（211,440 B）打进 APK assets
（载荷提权后、KSU 之前 `finit_module` 加载，参数 `min_uid=10000`），载荷新增 companion 加载与 `--stat` 探针；
v4.1.0 在 O1 影子模式新增内核模块模式（传统/自适应）与自定义 `.ko` 校验（`O1LkmValidator`），
`PayloadRunner` 不再硬编码 tiann，并把 companion 升到 v4（`hide_self` + `filter_ksu`，`o3selhide.ko` 222,256 B）。
v1.8/v1.9 保留在 git 历史里。
- 已在 `yingtian` / `OS4.0.16.0.XBMCNXM` 实机验证（冷启动、端到端）。v3.1/v3.1.1
  于 2026-11-01 复验：自适应冷启动（`KSU_BLOB v2 tag=3 matched=1`）、自选 tiann
  v3.3.1 `.ko`（警告接受、force-stop 后仍恢复）、强制 6.6.000 模块
  （`CUSTOM_KO force` → relink → `KSU_MODULE LIVE`）、长按清除。自动回退分支因强制
  模块仍能加载而未在真机触发，仍只做过桌面测试。
- v3.2 / v3.2.1-console 于 2026-11-01 实机验证：正式版显示可选中 LogBox 与“复制”操作，长按版本行无控制台入口；测试版通过三道确认、用一次性 token 打开控制台，并经 rootd 以 uid=0 执行 `id`（`[exit 0]`）；把控制台输出复制到剪贴板后再粘贴回来验证通过。
- v3.3 的 O1 profile 与 yingtian 内核做过符号/BTF/config/指令级对比（见
  `docs/AGENT_HANDOFF.md`）；旧代 O1 现在**社区实测一次**，而非维护者验证：issue #2
  报告 `jinghu`（OS4.0.0.16）两次干净启动取得 `uid=0` + `@o3p_rootd`。首次 O1
  运行（`v3.3.4-o1-test`）表明 KernelSU LKM 无法在 O1 的 EL2 hypervisor 下落地，
  所以 `v3.3.5-o1-test` 起在 O1 上设置 `O3P_NOKSU=1`，只经 `@o3p_rootd` 提供 root
  （无管理器、无自定义 `.ko`、终态 Permissive）。v3.3.6 加入新代 O1 内核
  （`g284297031c53`，`sha256 1a971c83…`，`selinux_state 0xffffffc082959630`）：
  2026-11-14 与旧代做过静态比对（仅 `selinux_state` 偏移不同），因此 payload 与
  门禁都知道它；v3.3.6 的双常量选择逻辑也随 v3.3.7.2 的首次真机影子运行在设备上
  执行过。v3.3.7.2 的影子模式已有**一次社区实测成功**（2026-11-15，`jinghu` /
  OS4.0.5.0，SELinux Enforcing、管理器显示 LKM 工作中；见
  `docs/evidence/o1-shadow-success-2026-11-15/`），但维护者未独立复验，旧代影子
  模式、`dijun`/`violin`、重启后复测均未验证。
- v3.3.7.4 的 reclaim v2 由**维护者在 `yingtian` 实测**（2026-11-16，OS4.0.21 / 内核
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`）：v2 载荷 10 次冷启动 8/10
  成功、2 次 `SAFE_ABORT`（均 `NO_RECLAIM`）、无 panic、attempts 平均 1.9（成功轮
  2.12）、最慢整轮 81 s（含固定 55 s 启动等待）；App 端到端第 1 次冷启动 SAFE_ABORT
  （App 正确提示重启、重启前禁止重跑），第 2 次冷启动 6 s 内 KernelSU 加载、SELinux
  Enforcing、SukiSU Nova 管理器显示 `LKM / 自定义 / 越狱模式`。冷启动 80% 未达
   ≥90% 目标，失败主因是受害页从未归还 buddy。该配置已按 SLUB 分析冻结（剩余
  `NO_RECLAIM` 来自分配器保留约 20% victim slab 页；更长等待/更多轮数/多 CPU
  churn/churn 重构均实测在噪声内或更差，未采用任何代码改动，见
  `docs/research/SUCCESS-RATE.md`）；v4.0.1–v4.2.0 的载荷沿用 reclaim v2 路径与同一数据集
（v4.0.1 维护者实测 10 次 8/10 保持不变）。
- `lhasa` / `OS4.0.26.0.XPNCNXM` 携带**逐位相同的内核**
  （`sha256 cde87cd7…`），门禁通过、静态偏移全部适用；未实机测试（口径不变）。
- 仅当前 boot 有效：重启后 root 与 KernelSU 消失（旧 `O3P_SELDIRTY=1` 路径下的 Permissive 也一并消失；v3 默认终态是 Enforcing）。

## 快速命令

```bash
bash scripts/verify.sh            # 静态检查 + 可选构建（提交前运行）
bash scripts/fetch-toolchain.sh   # android.jar、build-tools r34、Shizuku jars、pyelftools

# payload（需要 NDK clang）
NDK_CC=/path/to/ndk/.../aarch64-linux-android35-clang bash payload/build-payload.sh
# 参考结果（v4.2.0）：payload（o3p.bin）97,152 B，sha256 00cea326…；含四种 LKM 的
# libo3p.so 2,135,876 B，sha256 59b396a8…（v4.1.1/v4.1.2 为 2,134,284 B / 4af538d9…、
# o3p.bin 95,560 B / d565ac11…）；companion 单独构建：payload/companion/o3selhide.ko
# 224,496 B，sha256 4c6eb682…（v4.1.1 起；4.1.0 为 222,256 B / e0413879…；v4.1.2/v4.2.0 未改；
# 不进 libo3p.so，打包进 APK assets）。v4.2.0 另有可选 wacom 链资产：
# payload/o3w/prebuilt/{o3w 34,056 B、fixcred.ko 192,960 B、fsfix.ko 189,280 B、
# ksu_relink 11,768 B}，app/build.sh 经 WACOM_PRE 复制进 assets。

# app（需要 SDK + Shizuku jars + 你自己的 keystore；见 docs/BUILD.md）
# SHADOW 默认 1：把 payload/shadow/o3ksu_shadow.ko 打进 APK assets（19,288 B），
# 并令 BuildInfo.O1_SHADOW=true；SHADOW=0 关闭（同时失去 O1 影子模式）。
# App 构建固定要求 payload/companion/o3selhide.ko 并复制为 build/assets/o3selhide.ko
# （COMPANION_KO=… 可覆盖）；companion 由载荷在 KSU 之前 finit_module 加载。
ANDROID_JAR=... BUILD_TOOLS=... SHIZUKU_JARS=... \
KEYSTORE=... KS_PASS=... KEY_ALIAS=... KEY_PASS=... bash app/build.sh

# 测试版构建（隐藏 root 控制台；版本/versionCode 可用环境变量覆盖）
# 示例版本号可自定义；v4.1.2 / v4.2.0 没有公开发布的测试构建（v4.1.1 / v4.1.0 / v4.0.1 /
# v4.0.0.0 / v3.3.7.4 也没有），最后一个公开控制台版是
# 历史里的 release/test/o3root2-v3.3.5-o1-test.apk（versionCode 26）。
# scripts/verify.sh 用下面的示例版本号（4.2.0-o1-test / 40201）做可选构建检查。
ANDROID_JAR=... BUILD_TOOLS=... SHIZUKU_JARS=... \
KEYSTORE=... KS_PASS=... KEY_ALIAS=... KEY_PASS=... \
PAYLOAD=... BETA=1 BETA_VERSION=4.2.0-o1-test BETA_CODE=40201 bash app/build.sh
```

## 目录地图

| 路径 | 内容 |
|---|---|
| `payload/o3p.c` | 利用载荷（C）：UAF 触发、页回收、RB 写原语、两阶段、KASLR slide、KernelSU 重链接/kallsyms 加载（默认不打补丁，旧 `O3P_CODEPATCH=1` 才有补丁）、O1 影子模式 loader（`O3P_O1_SHADOW`：改写成 `mov w0,#0` 并清除重定位（`R_AARCH64_NONE`） LKM 的 tracepoint 注册、下发垫片、失败回滚）、rootd |
| `payload/ksu/` | `ksu_symtab.h`（上游各 fork 的 248 个 KernelSU 符号并集，供 relink 回退）、`mksymtab.py`（重新生成单 LKM 表）、`relink_ksu.py`（离线重链接参考实现） |
| `payload/shadow/` | `o3ksu_shadow.c`（O1 影子 syscall 表垫片：469 项表复制、dispatcher 槽、`invoke_syscall` kprobe、影子表就绪后注册 KSU handler）、`Makefile`、`o3ksu_shadow.ko`（GPL-2.0，19,288 B，打进 APK assets）、`README.md`（cfg v3 契约与构建） |
| `payload/companion/` | status companion LKM（v4.0.1 引入、v4.1.0 升到 v4、v4.1.1 增加 `access` 响应 seqno 改写；v4.1.2/v4.2.0 未改）：`o3selhide.c`（status 页伪造 + `hide_self` + `filter_ksu` + `access` seqno 改写）、`Makefile`、`o3selhide.ko`（GPL-2.0，224,496 B，打进 APK assets，由 App 推送到 `/data/local/tmp` 后 `finit_module`，必须在 KSU 之前） |
| `payload/o3w/` | v4.2.0 可选 wacom 链（实验性）：`o3w.c`（自研 wacom HID UAF → cred 提权 → `ksu_relink` 加载 KernelSU；GPL-2.0）、`prebuilt/{o3w, fixcred.ko, fsfix.ko, ksu_relink}`（由 `app/build.sh` 的 `WACOM_PRE` 复制进 APK assets）；`build/` 为本地构建产物（git 忽略） |
| `payload/lkm/` | 官方 `android17-6.18` LKM（GPL-3.0，未修改）：KernelSU v3.3.1、KernelSU-Next v3.4.2、SukiSU-Ultra v4.2.1-r2（旧管理器，冻结）、SukiSU-Nova v3.0.0（新管理器，v3.3.7.3 起；v4.1.0 仍保持） |
| `app/src/o3/st/root1/` | Java：`Main`（UI/状态机、O1 影子模式门禁与确认、wacom 链开关与成功判定）、`PayloadRunner`（把自定义 .ko / O1 影子 .ko / wacom 四资产推到设备并导出对应 env）、`CustomKo`+`KoResult`（ELF/.modinfo 校验）、`O1LkmValidator`（O1 影子模式自定义 .ko 校验）、`O1Warning`（O1 模式/自适应确认 UI）、`WacomWarning`（wacom 链警告确认弹窗）、`LongClearKo`（长按清除）、`StateProbe`、`RecoverRunner`（旧守护，v3 已停用）、`ManagerInstaller`、各监听器；`BuildInfo`（版本 + 控制台开关 + `O1_SHADOW` 资产开关）、`ClickCopyLog`；仅测试版的 `ConsoleEntry`（反射入口）、`ConsoleGate`（三道确认）、`ConsoleActivity`+`ConsoleTask`（终端） |
| `app/build.sh`、`payload/build-payload.sh`、`scripts/*` | 构建入口 |
| `docs/` | ARCHITECTURE（设计+移植）、SECURITY（风险/清理）、BUILD、TESTING_O1（O1 测试指引）、O1_KERNELSU_SHADOW（影子模式设计，英文）、APP_O3_ROOT（开发日志）、MIRRORS、OTA/内核报告、CVE 可行性、证据截图 |
| `tools/` | OTA 提取 / boot 镜像解包 / BTF+反汇编检查 |
| `release/` | 预编译 APK + SHA256SUMS |

## 不变量 —— 不要“整理/清理”

1. **内核 profile 常量是承重结构。** `INIT_USER_NS_STATIC`、
   `SELINUX_STATE_STATIC`、探针偏移、BTF 偏移与 `ksu_symtab.h` 都绑定这个
   确切的内核构建。不要重排或“简化”它们；在没有对应镜像的情况下改动 =
   内核 oops。
2. **v3 默认不给 KernelSU 打 init 补丁 —— 保持这个默认。**
   断网根因已消除：stage0 在 `selinux_state-7` 做 8 字节非对齐零写清掉 `enforcing`
   （同时清掉相邻锁的 pending/tail 字节，`initialized`/`policycap` 原样保留），
   所以 KSU 重新拉回
   Enforcing 后 Wi-Fi 仍正常；日志里 `KSU_CODEPATCH skip` 即正确路径。
   仅用于对比时可用 `O3P_CODEPATCH=1` 回退旧补丁（`.rela.init.text` 动态定位，
   tiann/Next `0x144`、SukiSU `0x178`；文件偏移 `0x22144`/`0x37144`/`0x3e178`）。
   **不要把 `+0x148` 的 `bl setenforce` 直接改成字面 NOP**：该槽位带 `CALL26`
   重定位，加载器会把它重写成 `0xD4000000`-class BRK，结果是
   `Undefined instruction`、模块卡在 `coming`（见 `docs/APP_O3_ROOT.md`）。
   O1 影子流程会用安全写法（`mov w0,#0` + 清 `CALL26` 重定位为
   `R_AARCH64_NONE`）改 tiann LKM **内存副本**的两处调用：
   `tracepoint_probe_register_prio`（`.init.text+0x420`），让垫片最后注册
   KSU `sys_enter` handler；以及 KSU late-load 自己的 `setenforce(true)`
   （`.init.text+0x148`）——否则 KSU 会先恢复 Enforcing，payload 之后再也
   读不到 /proc/kallsyms 里的模块符号。垫片就绪后 payload 自己写
   `/sys/fs/selinux/enforce` 恢复 Enforcing（日志 `SELINUX_RESTORE`）。仓库内
   LKM 文件保持不变，且只在 `O3P_O1_SHADOW=1` 时发生。
3. **写原语只能写 `0` 或“受控页指针”。** 它写入 `[forged_node]` 并解引用
   `parent = value & ~3`，所以 `0x100` 会被当作地址解引用。不要“干脆写
   0x0100”。
4. **`real_cred` 不会被替换。** 绝不要进程内调用 `finit_module` —— 必须
   新起一次 exec（`fork` + `sh -c insmod`）。进程内加载会在 `commit_creds`
   触发 BUG（`task->cred != task->real_cred`）。
5. **v3 的 stage0 不再污染 `policycap`。** 在 `selinux_state-7` 做 8 字节非对齐零写
   清掉 `enforcing`（相邻锁的 pending/tail 字节也一并清零），所以 Enforcing 是安全终态、App 不再带恢复守护。只有旧路径
   `O3P_SELDIRTY=1` 会污染 `policycap[]`；用它时任何 `setenforce 1` 都会让 Wi-Fi TX
   冻结，直到 `setenforce 0` 或重启。
6. **rootd 协议**：抽象 socket `@o3p_rootd`，`SO_PEERCRED` 只接受 uid 0/2000，
   每连接一条命令，以 `__EXIT=<n>` 结束。不要把全局可写命令文件重新引入
   `/data/local/tmp`。
7. **Shizuku 必须是 shell 模式**（`uid=2000`，`u:r:shell:s0`）。root 模式的
   Shizuku 运行在 `u:r:ksu:s0`，KSU 的 bounded domain 会拒绝 exec 载荷。
8. **发布卫生**：`android:debuggable` 保持关闭；`Main.checkFirmware()` 里的
   固件门禁必须与载荷所针对的内核/分支一致（`yingtian`/`lhasa`）。
9. **自定义 `.ko` 是不可信输入。** `CustomKo.java`（App）与 `ko_validate()`
   （载荷）是普通路径仅有的门禁；O1 影子模式另加 `O1LkmValidator`（符号/重定位/魔数/vermagic）
   与影子垫片的 `ksu_patch_text` 约定。保持这些检查同步；当自定义文件不可读、被拒或加载失败时，
   绝不能删掉自动回退到内置 blob 的行为。这些是兼容性检查，不是安全边界 ——
   通过检查的模块仍会在内核中运行。
10. **KernelSU 默认运行时解析。** `kallsyms_patch()` 收集模块的 UNDEF 符号，
    临时向 `/proc/sys/kernel/kptr_restrict` 写 `0`，经 `/proc/kallsyms` 解析地址，
    并在 `insmod` 前始终恢复旧值。`O3P_RELINK_ONLY=1` 强制使用内置 248 符号表 +
    slide 路径（kallsyms 不再暴露地址时的离线回退）。上游 LKM（tiann、
    KernelSU-Next、SukiSU Ultra、SukiSU Nova）都能加载；它们的管理器包与 ksud 不同，换 fork 也要换
    管理器 APK/ksud。影子垫片默认搭 tiann v3.3.1 LKM（`O3P_KSU_FORK=tiann`）；v4.1.0 的自适应模式会按已装管理器
    选 KernelSU-Next / SukiSU Ultra / SukiSU Nova（实验性、未真机验证），自定义 `.ko` 则先过
    `O1LkmValidator`。影子逻辑依赖 `ksu_syscall_dispatcher` / `ksu_dispatcher_nr` /
    `ksu_install_fd` / `ksu_sys_enter_handler` 符号与 `ksu_patch_text` 表写行为；
    符号缺失时载荷卸载 LKM（`O3SHADOW_ROLLBACK`），不会留下坏状态。
11. **O1 只有影子模式可以加载 KernelSU LKM —— 不要用“普通 LKM 加载”替代它。**
    O1 的 `sys_call_table` 位于 EL2 hypervisor 保护的 `Kernel code` 物理区间
    （只读），KSU 的 `stop_machine` 文本补丁无法落地；若直接加载 LKM 并让它注册
    `sys_enter` tracepoint，syscallno 会被改到 `ksu_dispatcher_nr`，导致
    pid1/zygote/uid2000 的 `execve`/`newfstatat` 返回 `-ENOSYS` 直到重启。
    v3.3.7.2 的合法路径只有：先把 LKM 的 tracepoint 注册调用 改写成 `mov w0,#0` 并清除重定位（`R_AARCH64_NONE`）、加载 LKM、
    再加载 `o3ksu_shadow.ko`，让影子表接管分发并最后注册 KSU handler；真实
    `sys_call_table` 从不被写。宽松内核 / 垫片资产缺失 / 垫片安装失败时保持
    v3.3.5 的 skip-KSU 行为（`O3P_NOKSU=1` + `@o3p_rootd`）。不要用普通加载替换
    影子模式，也不要移除先中和 CALL26 再 insmod 的顺序。影子模式已有一次社区实测
    （2026-11-15，`jinghu` / OS4.0.5.0，SELinux 最终 Enforcing），但维护者未独立复验，
    不要把它写成“维护者已验证”，也不要据此声称旧代、`dijun`/`violin` 或重启后的
    影子模式可用。v4.1.0 的自适应模式与自定义 `.ko` 只是换 LKM 来源、仍走同一条影子路径，
    **同样未经 O1 真机验证**；默认保持传统 tiann。
12. **O1 两个 `selinux_state` 常量都承重，按内核 release 字符串选择 —— 不要
    退化成单一常量。** v3.3.6 起 payload 同时携带旧代
    `0xffffffc082958630`（`g1d099fcb35e0` / OS4.0.0.x）和新代
    `0xffffffc082959630`（`g284297031c53` / OS4.0.5.0、4.0.6.0），`uname`
    release 命中新构建时用新常量、命中旧构建时用旧常量，两者都不命中时保持
    “当前代”默认值并告警；`O3P_SELINUX_PROFILE=o1` 不再强制旧常量。v3.3.5 在
    新 OTA 上失败正是因为旧地址落在 `selinux_avc` 内部。除非重新做静态分析并更新
    两代常量与 App 门禁的内核串，否则不要把这段选择逻辑“简化”成写死一个地址。
    影子模式**只在两代已分析内核**上启用；新一代需要同时加入 `O1Profile.KERNELS[]`、
    载荷的 release 字符串识别，并做自己的静态验证后才能开影子模式。
13. **status companion 必须在 KernelSU 之前加载。** App 在启动载荷时把
    `assets/o3selhide.ko` 推到 `/data/local/tmp/o3selhide.ko` 并导出 `O3P_COMPANION_KO` /
    `O3P_COMPANION_PARAM`；载荷在 `ROOT_OK` 后、加载 KSU LKM 之前 `finit_module`。
    `hide_self` 改写模块链表与 kobject，**不要指望它可安全卸载**（随重启恢复）；
    `filter_ksu` 只对 app uid≥10000 且 buffer 含 `ksu` 的 context/access 写入返回 `EINVAL`，
    不是通用 SELinux 隐藏。不要改成先加载 KSU，也不要把 companion 塞进 libo3p.so。
14. **可选 wacom 链与默认链隔离，默认行为不变。** `payload/o3p.c` 只在环境变量
    `O3P_ROOT_CHAIN=wacom`（App 开关写入）时才走 `wacom_chain()`，否则完全执行原默认链；
    `O3P_WACOM_DIR` 默认 `/data/local/tmp/o3w`。O1 profile 下 App 隐藏该开关，不要给 O1 设备
    手动导出 `O3P_ROOT_CHAIN`。wacom 链内的 `file_systems` 改写**必须在继续前用 `fsfix.ko`
    还原并校验**（`FS_RESTORE OK`），`panic_on_oops`/SELinux permissive 与 `/proc/filesystems`
    劫持都只应存在于链内短暂窗口；除 `yingtian`（`6.18.21-android17-5-g805aa6adea19-…`）外的
    内核没有适配常量/符号，不要声称支持。**默认链的僵尸契约、`SAFE_ABORT` 与 reclaim v2
    都不因 wacom 链改变。** 默认链下开启 ADB Root 曾挂起（2026-11-18 调查），默认链重新验证前
    只在 wacom 链下使用 ADB Root。

## 已验证 / 未验证

实机已验证（v3.0）：完整冷启动链（`uid=0` + full caps）、KernelSU `Live` 且
**未打 init 补丁**、管理器自动打开、Enforcing 终态下网络正常（`ping`/`nc`）、
`boot_id` 未变。v1.8–v2.1 另外验证过旧的守护/一键恢复与 Permissive 期间网络正常
（这两项在 v3.0 已移除）。v2.1 发布 APK（权限感知探测：先查授权、本地识别管理器、授权后先探测再跑载荷）
已在三种管理器镜像上冷启动验证（仅 tiann / 仅 KernelSU-Next / 仅 SukiSU；v4.1.0 自适应模式沿用同一管理器识别逻辑，但未在 O1 真机验证）：
应用识别管理器、载荷从内置 LKM 中选对应版本、对应管理器被拉到前台。
v3.3.4 于 2026-11-05 在 yingtian 复验：65 节的 SukiSU 4.3.0 LKM 经 kallsyms
路径加载成功（`KSU_LOADER kallsyms found=251 missing=0`、`KSU_INSMOD_OUT:[rc=0`、
`KSU_MODULE LIVE`）；LogBox 连续追加 50 行保持底部，手动上滚后追加不再被拉回。
- v4.1.0 的 status companion v4 由**维护者在 `yingtian` / OS4.0.21 实测**：春秋 Native check-Eros
  检测项 8 → 6，“设备取得ROOT权限/异常模块”与“检测 SELinux Policy 时发现可疑问题”两项消失，
  `o3selhide` 不在 `/proc/modules` 与 `/sys/module`；剩余 6 项与本项目无关。该数据只覆盖
  companion 的 status 隐藏/过滤，不是 O1 模式的真机验证。
- v4.1.1 的 companion 修复由**维护者在同一设备（`yingtian` / OS4.0.21.0.XBMCNXM）复测**：加载
  KSU + 随包 companion 后春秋 Native check-Eros 4.6.3 为 **6** 项，与未加载 KernelSU 的干净启动
  基线（6 项）一致，「检测 SELinux Policy」卡片（`status.sequence/policyload`、`access seqno`）
  消失（修复前 7 项并带该卡片）。4.1.1 只换 companion 资源，App 全流程 E2E 未另行重跑。
- v4.2.0 的 wacom 链由**维护者在 `yingtian` / OS4.0.21 实测**（2026-11-25）：干净启动
  （Enforcing、无 KSU、未自动起 Shizuku）下由 App 点一次“继续”跑通——KSU 已加载、SukiSU Nova
  管理器正常、SELinux 回到 Enforcing、设备未重启、`/proc/filesystems` 正常、
  `COMPANION_MODULE_LIVE=1`；另确认 wacom 链下启用 ADB Root 正常（`adb shell id` = uid 0、
  Enforcing、`kernelsu` 在 `/proc/modules`、`/proc/filesystems` 正常）。这只是 App 端到端的一次
  干净启动 PASS，不是成功率统计。
- `scripts/verify.sh` 检查 v4.2.0 打包：APK sha256 `a7e9746a…528b38`、versionName
  `4.2.0`、versionCode 40200、companion hash 仍为 `4c6eb682…`。**注意**：脚本内 payload
  重建 hash 比对目前仍是 v4.1.1/v4.1.2 的旧值 `4af538d9…`，v4.2.0 参考值为 `59b396a8…`，
  需要维护者同步（本中文文档不改脚本）。

未独立验证：**O1 实机**——旧代（OS4.0.0.x）除单个 `jinghu` 社区报告（只覆盖
skip-KSU rootd 路径）外，`dijun`/`violin` 未测试，维护者未复现 issue #2；新代
（OS4.0.5.0 / 4.0.6.0）的 v3.3.7.2 影子模式有 2026-11-15 一次社区实测成功
（`jinghu`，Enforcing、管理器显示 LKM 工作中），但维护者未独立复验，旧代影子模式、
重启后复测、管理器授权/`su`/模块安装测试均未做（见
`docs/TESTING_O1.zh-CN.md` 与 `docs/evidence/o1-shadow-success-2026-11-15/`）；
v4.1.0 的自适应内核模块模式与 O1 自定义 `.ko` 也未真机验证（默认传统模式不变，v4.1.2 只修选择守卫）；v4.2.0 的 wacom 链只在 `yingtian` 验证，O1 与 `lhasa` 未适配、也未做成功率统计；默认链下 ADB Root 的挂起问题未在 v4.2.0 重新验证；
**SukiSU Nova LKM**（v3.3.7.3 新增，tag 4；v4.1.0 仍保持）只做过静态兼容性检查（259 个未定义符号
`missing=0`），未做真机验证；旧 SukiSU-Ultra LKM 仍只与旧 `com.sukisu.ultra` 管理器
配对；`lhasa` **未实机测试**；**原版 Shizuku**（我们用的是官方
`dev.rikka.shizuku` API，但只实测过 ShizukuX 13.7）也未实机验证；
`/system/bin/su` 只在 KernelSU 首次收到 root 请求后才出现。

负面结果 —— 没有新思路不要重复（细节见 `docs/AGENT_HANDOFF.md`）：

- io_uring ring 页**不能**回收已释放的 order-1 `posix_timers` slab
  （setup 走 order-0/vmalloc；实测 0 命中）。
- `AF_PACKET` `PACKET_TX_RING`（8 KB block）**可以**回收 order-1 页，命中率
  93.5% —— 但需要 `CAP_NET_RAW`，pre-root 的 shell/App 域没有。
- 伪造 `cred_security_struct.sid = 1` 得到的是 `unlabeled`，且 KernelSU 的
  `hook_file_open` 会解引用假 blob → oops（KSU 加载时该 SID 路线不可用）。

## 构建陷阱

- `d8` 遇到**匿名/内部类**会内部 NPE，也不接受目录输入；保持顶层类，并把
  `build/classes/**/*.class` 传给 d8。
- Git Bash + `javac`：classpath 用通配 `build/cp/*`；`;` 分隔符无效。
- Windows：给 `java`/`aapt2`/`zipalign` 传 `E:/` 正斜杠路径（`/e/...` 只在
  bash 里有效）。脚本会自动补 `.exe`。
- Python 生成 C/Java 源码：heredoc 会把 `\n` 变成真实换行 —— 这类字符串用
  `chr(92)+'n'` 拼，或改用编辑器工具写文件。
- `aapt2 link` 之前必须先 `aapt2 compile --dir res`；`-A assets` 用来打进
  内置的 KernelSU 管理器和 O1 影子垫片（`assets/o3ksu_shadow.ko`）。
- 不要给 `payload/*.c` 提交 CRLF 变更噪音；索引统一为 LF。
- `BETA=1` 会写 `build/gen/BuildInfo.java`（`CONSOLE=true`、`O1_SHADOW=$SHADOWBOOL`、`VERSION=$BETA_VERSION`，默认 `3.2.1-console`）并生成 `build/AndroidManifest.xml`（versionCode `$BETA_CODE`，默认 18，加入 `ConsoleActivity`）。正式版编译跟踪的 `BuildInfo.java`（`CONSOLE=false`、`O1_SHADOW=true`、`4.1.1`）并排除 `ConsoleActivity.java`/`ConsoleGate.java`；`Main` 只经 `ConsoleEntry` 反射到达门禁，正式版代码不得直接链接 `ConsoleGate`。
- `SHADOW=1` 是两种变体的默认值：`app/build.sh` 要求 `payload/shadow/o3ksu_shadow.ko`（或 `SHADOW_KO=…`）存在，并把它复制到 `build/assets/o3ksu_shadow.ko`。`SHADOW=0` 生成不带资产的 App，此时 O1 影子路径会打印“资产缺失”并回退 rootd；不要在没有 `SHADOW=0` 预案的情况下从仓库删除垫片。
- 保持 LogBox 可选中、可复制：不要删 `setTextIsSelectable(true)`；自动滚动必须只在接近底部时触发。v3.3.7.4 起（v4.0.1–v4.2.0 沿用）的三档过滤（`日志: 全部 / 重要 / 关键`）只影响显示——复制/导出必须始终是完整日志；`导出日志` 经只读 ContentProvider 分享，不要改成直接写外部路径。

## 设备测试检查表

1. 确认 Shizuku 以 shell 模式运行：
   `ps -A -o UID,LABEL,ARGS | grep shizuku_plus_server` → `2000 u:r:shell:s0`。
2. 安装：`adb install -r release/o3root2-v4.2.0.apk`；MIUI 若报
   `INSTALL_FAILED_USER_RESTRICTED`，允许“USB 安装”或用 root 执行
   `pm install -r -d`。正式版 versionCode 40200，可原地覆盖 v4.1.2（40102）、v4.1.1（40101）、
   v4.1.0（40100）、v4.0.1（40001）、v4.0.0.0（40000）、v3.3.7.4（33）及更旧版本；回到更旧版本
   没有原地降级路径，旧版 `release/o3root2-v3.3.6.apk`（28）仍在树里备用。本地测试变体
   `4.2.0-o1-test`（code 40201）与正式版不同 code，切换前先卸载。

3. 打开 App，授予 Shizuku 权限，点 Continue；等待 20–120 秒。
4. 成功标记：`★ UIDNOW uid=0`、`COMPANION load rc=0 errno=0 param=min_uid=10000`（v4.0.1 起，
   在 KSU 加载之前；companion v4 的 `hide_self`/`filter_ksu` 结果另见 `dmesg` 的 `o3selhide` printk）、
   `KSU_INSMOD_OUT:[rc=0]`、
   `★ KSU_MODULE LIVE`、管理器在前台（`am start` 日志 + `top ->`）。
   非成功结果也可能出现：`BAD_OFFSET_REPAIR … -> pipe coverage`（载荷自动切 pipe
   引擎继续尝试）与 `SAFE_ABORT reason=… zombie=1 reboot_required=1`（本次必须重启
   设备后再试；App 会把按钮改成“重启设备后重试”，重启前禁止再次运行）。
   O1 上分两种路径：影子模式依次出现 `O3SHADOW_PREP got=6` →
   `KSU_TP_NOP n=1 off=0x…` → `KSU_SE_NOP n=1 off=0x…` → `KSU_MODULE LIVE` →
   `O3SHADOW_SYM got=5` → `O3SHADOW_CFG rc=0` → `O3SHADOW_FINIT done=1 …` →
   `O3SHADOW_LOAD rc=0` → `SELINUX_RESTORE rc=0 enforce=1`，随后管理器打开、
   SELinux 回到 Enforcing（2026-11-15 `jinghu` / OS4.0.5.0 实测日志即此形态；见
   `docs/evidence/o1-shadow-success-2026-11-15/`）；若出现
   `O3SHADOW_ROLLBACK`，KernelSU 已被卸载，成功改看 rootd 行（`★ UIDNOW uid=0`
   + `ROOTD`/`@o3p_rootd`，见 `docs/TESTING_O1.md`）。
   若开启了实验性 wacom 链（仅 O3 的 `yingtian`），成功判定标记是 `WACOM_CHAIN rc=0` 与
   `WACOM_KSU_LIVE=1`（另见 `FS_RESTORE OK`、`COMPANION_MODULE_LIVE=1`、
   `ROOT ACHIEVED via cred overwrite`），并要求 `/proc/filesystems` 已还原；不要套用默认链的
   `UIDNOW` / `KSU_INSMOD_OUT` 序列。wacom 链下若出现 `FS_RESTORE FAIL` 或 `/proc/filesystems`
   异常，立即重启设备并导出日志，不要继续重跑。
5. 健康检查：`getenforce` = Enforcing（v3；旧的脏写路径会停在 Permissive）、`ping <gateway>`、
   `nc 223.5.5.5 443`、`cat /proc/sys/kernel/random/boot_id` 未变。
5.5 若本轮失败需重跑：先确认 `shizuku_plus_server` 仍是 `2000 u:r:shell:s0`。
   KSU 授权后 ShizukuX 可能以 root 模式（`u:r:ksu:s0`）重启，该域是 bounded
   transition，会拒绝 exec 载荷 —— 需重启 Shizuku server（或重启设备）回到
   shell 模式后再点 Continue。
6. 回滚：重启；可选
   `rm -f /data/local/tmp/o3p* /data/local/tmp/o3ksu_shadow.ko /data/local/tmp/o3selhide.ko /data/local/tmp/o3shadow_report.txt; rm -rf /data/local/tmp/o3w`
   并卸载 App。
7. 测试版控制台（仅测试构建）：安装测试 APK（最后公开发布的是历史里的
   `release/test/o3root2-v3.3.5-o1-test.apk`，versionCode 26，**低于**正式版 40000，
   覆盖安装需先卸载或 `adb install -r -d`；旧 `release/beta/o3root2-v3.2.1-console.apk`
   为 versionCode 18，同样需 `adb install -r -d`）；先跑一次载荷让 rootd 在跑，
   长按版本行并通过三道确认；`id` 必须显示 `uid=0`。正式版做同样的长按必须没有
   控制台入口。
8. O1（`dijun` / `jinghu` / `violin`）：按 `docs/TESTING_O1.zh-CN.md` 操作。
   两代已分析内核是旧代 OS4.0.0.x 的
   `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` 和新代 OS4.0.5.0 /
   4.0.6.0 的 `6.18.21-android17-5-g284297031c53-abogki553682993-4k`。在这两代上
   App 启用**影子模式**并打印 `固件门禁通过（O1 影子模式：<代号> / <kv>）`，要求
   tiann KernelSU 管理器（缺失时 App 用内置 APK 代装）。v4.1.0 起影子模式可选自定义 `.ko`（经
   `O1LkmValidator` 校验，未真机验证），也可切“自适应”按已装管理器选 fork；O1 宽松模式仍不加载 LKM。
   其他 `6.18.21-android17…-4k` 构建打印
   `固件门禁通过（O1 宽松模式：<代号> / <kv>）`，不能走影子模式（该构建未做静态
   分析）。预期日志：旧代 `SELINUX_PROFILE kernel=… base=0xffffffc082958630`，
   新代 `base=0xffffffc082959630`（App 启动时通常 `src=env`；裸跑未导出
   `O3P_SELINUX_PROFILE` 时为 `src=default`；`uname` 失败时为
   `uname-fail-current`），随后是上面的影子标记，最后 SELinux 为 Enforcing。
   回退（宽松内核 / 垫片资产缺失 / `O3SHADOW_ROLLBACK`）继续走 skip-KSU：
   `SELWRITE target=0x…959629`（旧代 `0x…958629`）、`ENFORCE:[0]`、
   `★ UIDNOW uid=0 euid=0 gid=0`、`ROOTD`/`@o3p_rootd`、`FULLROOT armed=1`，
   SELinux Permissive，没有管理器、没有 `/system/bin/su`；即使失败也要导出日志。
   v3.3.5 及更早（含 `v3.3.5-o1-test`）只带旧常量，在 OS4.0.5.0 / 4.0.6.0 上
   **会失败**；v3.3.6 修了常量但没有影子模式 —— 影子路径必须用 v3.3.7.2+（当前 v4.2.0）。旧代
   影子模式未测试（旧代只有 rootd 路径的一份社区报告：`jinghu`，issue #2）；
   新代影子模式
   2026-11-15 有**一次社区实测成功**（`jinghu` / OS4.0.5.0，SELinux Enforcing、
   管理器显示 LKM 工作中；维护者未独立复验，没有重启/授权/模块安装/第二次冷启动
   测试）—— 绝不能声称维护者验证过。

| 症状 | 含义 / 处理 |
|---|---|
| 反复 `VERDICT NO_RECLAIM` | 竞态是概率性的；重试（通常 1–6 次），卡住就重启 |
| `固件门禁未通过` | 内核/指纹不匹配 —— 需要新的 profile |
| 新 OTA 上失败 / 写到了旧地址 | v3.3.5 及更早只有旧 `selinux_state` 常量，在 OS4.0.5.0 / 4.0.6.0 上会失败 —— 换 v4.2.0；确认日志里 base 为 `0xffffffc082959630`、`SELWRITE target=0x…959629` |
| `O3SHADOW_ROLLBACK` | 垫片加载/上报失败，KernelSU 已被卸载；这是预期回退，改看前面的 `O3SHADOW_*` 行与 rootd 是否成功 |
| 开启 wacom 链后仍打印默认链日志 | 开关未生效或载荷未收到 `O3P_ROOT_CHAIN=wacom` —— 确认 App 开关已开且日志有 `WACOM staging`；O1 profile 下开关隐藏属预期 |
| `FS_RESTORE FAIL` / `/proc/filesystems` 异常 | 立即重启设备（会清掉临时改写），不要继续跑载荷，导出日志反馈 |
| KernelSU 加载后断网 | 仅旧路径 `O3P_SELDIRTY=1`：policycap 被污染 + Enforcing → `setenforce 0` 或重启 |
| `KSU_CODEPATCH … -2` | 没找到 `setenforce` 重定位（唯一扫描也失败）—— 核对 LKM |
| 管理器打不开 | 检查 App 安装路径/包名，以及 KSU 管理器包是否存在 |

## 提交前卫生检查

```bash
bash scripts/verify.sh
```

它会检查：shell/Python 语法、必需文件、`ksu_symtab.h` 条目数、release APK
校验和、被跟踪的密钥文件，并扫描**每个文件（含二进制）**里的设备序列号、
主机路径、keystore 名/口令、抓包特征（MAC/BSSID/SSID/IP）。若失败，请修掉
命中项 —— 不要削弱检查。

规则：绝不提交 `tools/`（SDK/NDK/Shizuku jars）、`app/build`、
`payload/build`、`*.p12/*.jks`、`env.sh`、OTA zip、`.img`，或真实设备标识。
第三方许可证（`NOTICE.md`、`third_party/NOTICE.md`）必须保持准确 ——
KernelSU（LKM + 管理器 APK）是 GPL-3.0。

## 从哪里开始

- **移植到别的内核/设备**：`docs/ARCHITECTURE.md` → “Porting”；然后重新生成
  `payload/ksu/ksu_symtab.h`、更新常量、重新定位 KSU 补丁偏移（仅当保留旧 `O3P_CODEPATCH=1` 路径时）、更新 App
  门禁与影子模式 opt-in，并做冷启动测试。
- **App/UI/功能**：`app/src/o3/st/root1/*.java`；用 `app/build.sh` 构建；
  保持类集合里没有匿名内部类。
- **载荷行为**：`payload/o3p.c`；用 `payload/build-payload.sh` 重建，并把
  `libo3p.so` 的 sha 与参考值对比。
- **O1 影子垫片**：`payload/shadow/o3ksu_shadow.c` + `payload/o3p.c` 的
  `o3_shadow_*()`；用 `payload/shadow/Makefile` 构建；设计/cfg 契约见
  `docs/O1_KERNELSU_SHADOW.md`。
- **wacom 链（v4.2.0，可选）**：`payload/o3w/o3w.c` + `payload/o3w/prebuilt/` 四资产；
  改常量/符号或换内核时按 `docs/ARCHITECTURE.zh-CN.md` 的移植章节重做 profile 与
  `ksu_relink` 校验；**默认链不要动**，O1 `jinghu` 等只在分析范围内支持。
- **开放想法 / 实验历史**：`docs/AGENT_HANDOFF.md`（中文版
  `docs/AGENT_HANDOFF.zh-CN.md`）。

### v3（当前）

v3 保留两段式利用，但两次写都改了：stage0 是清 `enforcing` 的零写
（在 `selinux_state-7` 做 8 字节非对齐写，同时清掉相邻锁的 pending/tail 字节），
stage1 仍是 `task_cred` 换指针。之后用运行时
kallsyms 加载器装 KSU，**不打 init 补丁**；KSU 自己的 `setenforce(1)` 无害（policycap
干净），所以设备停在 Enforcing 且 Wi-Fi 正常。曾尝试“一次 reap 三次写”，连续 panic，
现仅保留在 `O3P_D3V3` 后供分析。yingtian 冷启已验证（`KSU_CODEPATCH skip`、
`KALLSYMS_PATCH found=225`、`KSU_MODULE LIVE`、Enforcing、`ping`/`nc` 正常、管理器已打开）。
在 O1 上，v3.3.5+ 原本只有 rootd-only profile（`O3P_NOKSU=1`），因为 KernelSU
LKM 在 EL2 hypervisor 下无法补 `sys_call_table`；v3.3.6 加入新代 O1 内核与双
`selinux_state` 常量；v3.3.7.2 增加影子 syscall 表模式——在两代已分析内核上经
`o3ksu_shadow.ko` 让 tiann LKM 工作，并保留 rootd-only 路径作为回退。v3.3.7.3
只扩内置 LKM 集合（新增 SukiSU Nova tag 4，旧 Ultra 冻结保留），O1 与影子逻辑
不变。v3.3.7.4 只改载荷 reclaim v2（多轮 + pipe 引擎 + SAFE_ABORT 抱僵尸到重启）与 App UI（Oxygen Root 显示名、设备信息/适配行、日志过滤/分享、SAFE_ABORT 重启提示），O1 与影子逻辑不变；v4.0.0.0 是身份/打包版本（液氧配色新图标与 UI + 主版本号 40000），载荷与门禁与 v3.3.7.4 完全相同，O1、影子逻辑与成功率配置都不变。v4.0.1 把 status-only companion 打进 APK assets（载荷提权后、
KSU 之前加载，`min_uid=10000`）；v4.1.0 在 O1 影子模式新增传统/自适应内核模块模式与自定义 `.ko`
（`O1LkmValidator`），`PayloadRunner` 不再硬编码 tiann，并把 companion 升到 v4（`hide_self` +
`filter_ksu`）；O1 默认行为仍与传统 tiann 方案相同，自适应模式与自定义 `.ko` 未经 O1 真机验证。
v4.1.1 只更新 companion（对 app uid 的 `/sys/fs/selinux/access` 响应把 `seqno` 改写回干净启动值
1），App UI/行为、载荷与 O1 路径不变。v4.1.2 只修 O1 自定义 `.ko` 选择守卫与管理器配对；v4.2.0
新增默认关闭的 wacom UAF 链（仅 `yingtian`，O1 下开关隐藏、默认链与 O1 路径不变）。见
`docs/TESTING_O1.md` 与 `docs/O1_KERNELSU_SHADOW.md`。
