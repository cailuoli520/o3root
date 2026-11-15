# O3 Root（中文版）

> 主镜像（私有）：<https://gitlab.com/125-group1/o3rrrr>
> 公开镜像：<https://codeberg.org/zsw125/1>
> （原 GitHub 页面暂时不可用，分发方式见 [`docs/MIRRORS.md`](docs/MIRRORS.md)）
[![license](https://img.shields.io/badge/license-MIT-blue)](LICENSE)
[![platform](https://img.shields.io/badge/Android%2017-kernel%206.18.21-3DDC84)](docs/ARCHITECTURE.zh-CN.md)
[![devices](https://img.shields.io/badge/devices-yingtian%20%7C%20lhasa%20%7C%20O1-3DDC84)](docs/ARCHITECTURE.zh-CN.md)

> 英文原版：[`README.md`](README.md)。若两者不一致，以英文版为准并同步本文件。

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
| 发布 | **v3.3.7.3**（`release/o3root2-v3.3.7.3.apk`，14,407,252 B，sha256 `069c6d9f…`，versionCode 32，versionName `3.3.7.3`，2026-11-16）：内置 LKM 容器从三种扩到**四种**——新增 **SukiSU Nova v3.0.0**（tag 4，619,984 B），与 KernelSU（tiann）、KernelSU-Next、旧 SukiSU Ultra（tag 3，保留给旧管理器）一起打包进 `libo3p.so`。App 与载荷按已装管理器自动识别与选择（扫描顺序 tiann → next → `com.sukisu.nova` → `com.sukisu.ultra`；同时安装 Nova 与 Ultra 时优先 Nova；`O3P_KSU_FORK` 可强制指定）。SukiSU 在 v3.0.0 更名为 SukiSU-Nova，管理器包名改为 `com.sukisu.nova`、内核 UAPI 升到 6，因此**新管理器与旧 Ultra LKM 互不兼容**，必须配对。O1 **影子 syscall 表**、两代 `selinux_state` 常量与利用逻辑**不变**（O1 影子模式仍只配合 tiann 管理器，其余 O1 回退 skip-KSU `@o3p_rootd`）。Nova LKM 只做了静态兼容性检查（259 个未定义符号在三个 6.18.21 内核符号表中均存在、`missing=0`；vermagic flags 与 6.18.32 一致），**未做真机验证**。上一正式版 v3.3.7.2（14,255,700 B，sha256 `4ec15644…`，versionCode 31；O1 影子模式并入正式版并有一次社区实测）已从 `release/` 移除，仅保留历史数据；v3.3.6（`release/o3root2-v3.3.6.apk`，14,243,344 B，sha256 `c53bc16b…`，versionCode 28）继续可用；v3.3.5（`release/o3root2-v3.3.5.apk`，14,243,344 B，sha256 `28dd6652…`，versionCode 25，tag `v3.3.5`）与 v3.3（`release/o3root2-v3.3.apk`，14,243,344 B，sha256 `c98a9ced…`，tag `v3.3`）保留 |
| O1 测试构建（历史） | **v3.3.5-o1-test**（`release/test/o3root2-v3.3.5-o1-test.apk`，14,247,440 B，sha256 `405158cc…`，versionCode 26，pre-release）：v3.3.5 + 隐藏 root 控制台；仅在**旧代** O1 内核（OS4.0.0.x）上社区实测成功（issue #2，`jinghu` / OS4.0.0.16；维护者未独立复验）。它在载荷里强制使用旧 `selinux_state` 常量，**在新 OTA（OS4.0.5.0 / 4.0.6.0）上会失败**，也不含影子表；测新代内核或验证 v3.3.7.x 影子模式请用正式版 v3.3.7.3 |
| 上一 O1 测试构建（历史） | **v3.3.4-o1-test**（`release/test/o3root2-v3.3.4-o1-test.apk`，14,247,440 B，sha256 `1a298929…`，versionCode 24）：首个 O1 实机运行构建；它暴露了 EL2 `sys_call_table` 问题，v3.3.5 已修复，保留作历史 |
| 影子表 staging 构建（未发布） | **v3.3.6-o1-shadow-test**（versionCode 27，tag `o1-shadow-table-test2`）：v3.3.6 上的 O1 影子表试验构建，**从未作为正式版发布**；相关功能已并入 v3.3.7.2（v3.3.7.3 保持），tag 仅作历史追溯 |
| 旧测试构建 | **v3.2.1-console**（`release/beta/o3root2-v3.2.1-console.apk`，14,243,344 B，sha256 `9cba365a…`）：正式版 + 隐藏 root 控制台（长按版本行，三道确认） |
| O1 设备（旧代） | 小米 O1 SoC 的 `dijun` / `jinghu` / `violin`（OS4.0.0.x）：三台内置**同一颗** 6.18.21 内核（42,936,832 B，`sha256 0d9917ca…`，`6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`，`selinux_state 0xffffffc082958630`）；`jinghu` 社区实测一次（issue #2，2026-11-07，v3.3.5 时代），`dijun`/`violin` 未测试，维护者未独立复验 |
| O1 设备（新代） | 同三代号的 **OS4.0.5.0 / 4.0.6.0** OTA：内核 `6.18.21-android17-5-g284297031c53-abogki553682993-4k`（42,940,928 B，`sha256 1a971c83…`，`selinux_state 0xffffffc082959630`）；2026-11-14 静态分析，2026-11-15 在 `jinghu` / OS4.0.5.0 上 v3.3.7.2 影子模式**社区实测一次成功**（SELinux Enforcing、KernelSU 管理器 LKM 工作中；维护者未独立复验；v3.3.7.3 的 O1 路径未变，未再次真机验证；旧代影子模式与 `dijun` / `violin` 未测试）。v3.3.5 在这代 OTA 上会失败（强制旧 `selinux_state` 常量），v3.3.6 已改为按内核 release 选择两代常量 |
| 自定义 LKM | 可选：任意 KernelSU 系列 .ko（基础兼容性检查；未通过可退回自适应内置模块；选择会保存并在下次启动恢复，长按该行可清除）。O1 上不可用：影子模式只加载内置 tiann LKM，skip-KSU 回退则完全不加载 LKM |
| 链路 | Shizuku shell → CVE-2026-98260 → `uid=0` + full caps → 对应 KernelSU LKM（KernelSU / KernelSU-Next / SukiSU Ultra / SukiSU Nova）→ rootd；O1 已分析内核上改为加载内置 tiann KernelSU LKM + `o3ksu_shadow` 影子 syscall 表（v3.3.7.2 起，v3.3.7.3 保持，实验性），失败或无垫片资产时回退 skip-KSU，root 仅由 `@o3p_rootd` 提供 |
| 持久化 | 无（仅当前 boot） |
| 已验证设备 | 小米 Pad 9 Pro Max `yingtian`，HyperOS `OS4.0.16.0.XBMCNXM` |
| 第二设备 | `lhasa`（Xiaomi 18 Fold，`OS4.0.26.0.XPNCNXM`）：其 boot 内核与 yingtian **逐位相同**（`sha256 cde87cd7…`），因此同一载荷适用；未实机测试 |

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
   四种 LKM 都可加载（v3.3.7.3 起同时内置 Nova 与旧 Ultra，按管理器自动选择）。
   旧行为：`O3P_CODEPATCH=1` 才会去改 `setenforce` 立即数。v3.1 起也可以在 App
   里自选 `.ko`（基础 ELF/.modinfo 兼容性检查；被拒绝或加载失败时自动退回内置 LKM）。v3.1.1 起选择会持久化到
   `files/custom-ko.ko` + `custom-ko.meta`，启动时恢复；失效文件会被丢弃，长按
   模块行可清除。v3.2 起 LogBox 可选中，并有 **复制** 链接复制全部日志；只有
   已在底部附近时才自动滚动。识别到 O1 机型时，测试版会在启动载荷前弹出两步
   风险确认（风险说明 + 勾选），确认后才开始提权。测试构建额外把 root
   控制台藏在长按版本行之后：
   三道不可跳过的确认，之后命令经 `rootd` socket 以 root 执行（需本次 boot 内
   先跑过一次载荷）。正式版不包含控制台类。

   v3.3.7.2 起，两代已分析 O1 内核上改为**影子模式**：载荷在 `insmod` 前把内置
   tiann LKM 的 `sys_enter` tracepoint 注册调用改写成 `mov w0,#0` 并清除该 `CALL26` 重定位（`R_AARCH64_NONE`），垫片把 `invoke_syscall`
   重定向到模块内的影子 syscall 表，再以相同的 `INT_MIN` 优先级注册 KSU
   handler；真实 `sys_call_table` 不被写入。垫片失败时载荷卸载该 LKM 并回退
   skip-KSU，不会把设备留在 `-ENOSYS` 状态。

偏移、写原语、KernelSU 补丁与移植指南见
[`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)（中文版
[`docs/ARCHITECTURE.zh-CN.md`](docs/ARCHITECTURE.zh-CN.md)）。

## 快速开始

1. 设备上：开启开发者选项 → 无线调试（或 ADB）。安装 **Shizuku** / ShizukuX，
   并以 **shell 模式** 启动：`shizuku_plus_server` 必须是 `uid=2000`、
   `u:r:shell:s0`。
2. 安装 `release/o3root2-v3.3.7.3.apk`（主机型；MIUI 可能需要允许“USB 安装”）。
3. 打开 **O3 Root**，授予 Shizuku 权限，点 **Continue to UID 0**。日志会显示
   `★ UIDNOW uid=0`、`★ KSU_MODULE LIVE`，随后 KernelSU 管理器自动打开
   （O1 已分析内核上还会出现 `KSU_TP_NOP`、`O3SHADOW_PREP`、`O3SHADOW_SYM`、
   `O3SHADOW_LOAD rc=0`，见下文；回退路径不加载 KernelSU）。

O1 设备（`dijun` / `jinghu` / `violin`）测试：直接用正式版
[`release/o3root2-v3.3.7.3.apk`](release/o3root2-v3.3.7.3.apk)，并按
[docs/TESTING_O1.zh-CN.md](docs/TESTING_O1.zh-CN.md) 操作。O1 有两代内核，
v3.3.7.3 都支持（O1 路径与 v3.3.7.2 相同）：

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

在两代**已分析**内核上，v3.3.7.2 起 App 会自动启用 **O1 影子模式**（v3.3.7.3
保持）：需要先安装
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

影子模式只在**精确匹配**的两代内核上启用；其他 `6.18.21-android17…-4k` O1
构建会打印 `固件门禁通过（O1 宽松模式：…）`，并回退旧的 skip-KSU 路径；垫片
资产缺失或安装失败也会回退（失败时载荷会 `delete_module("kernelsu")`，不会把
设备留在 `-ENOSYS` 状态）。回退路径不加载 KernelSU，root 由 `@o3p_rootd`
提供，终态 SELinux **Permissive**，用日志里的 `ROOTD_OUT` 或 `adb` 验证。

**影子模式已有一次社区实测成功**：2026-11-15，`jinghu` / OS4.0.5.0，App
v3.3.7.2（v3.3.7.3 的 O1 代码未变，未再次真机验证），SELinux 终态 Enforcing，KernelSU 管理器显示 LKM 工作中（证据见
[`docs/evidence/o1-shadow-success-2026-11-15/`](docs/evidence/o1-shadow-success-2026-11-15/README.md)）。
但这只是**一次**报告、维护者**未独立复验**：没有重启后复测、没有管理器授权 /
`su` / 模块安装测试、也没有第二次冷启动；旧代 OS4.0.0.x 的影子模式和
`dijun` / `violin` 仍未测试。旧代社区另一次实测只覆盖 skip-KSU
rootd 路径。O1 测试版 v3.3.5-o1-test（含隐藏控制台，versionCode 26）与 staging
构建 v3.3.6-o1-shadow-test（versionCode 27，未发布）都只是历史。

没装管理器？按钮会变成 **安装 KernelSU 管理器**，点击后安装内置 APK（按系统
提示确认即可）。只有 O1 影子模式需要它；skip-KSU 回退路径不加载 KernelSU，
因此既没有管理器可装，也没有 `su`。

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
- **概率性**：UAF 竞态需要 1–6 次尝试（偶尔更多）。App 会自动重试；重启通常
  有帮助。
- **SELinux 姿态**：v3 终态是 **Enforcing**，`selinux_state` 干净（`policycap`
  不变），MAC 保持开启。只有旧路径 `O3P_SELDIRTY=1` 会停在 Permissive（全系统
  MAC 关闭）；见安全说明。O1 **影子模式**下 SELinux 也回到 Enforcing（由载荷在
  垫片就绪后显式恢复，`SELINUX_RESTORE rc=0 enforce=1`）；skip-KSU 回退路径则按设计停
  **Permissive**：stage 0 清掉 `enforcing`，没有 KernelSU 去重新开启，
  `policycap` 不变，重启可干净恢复 Enforcing。
- **O1 与 KernelSU**：v3.3.7.2 起（v3.3.7.3 保持）在两代已分析 O1 内核上通过**影子 syscall 表**加载
  内置 tiann KernelSU LKM（实验性；2026-11-15 在 `jinghu` / OS4.0.5.0 上**社区
  实测一次成功**，维护者未独立复验）；其他 O1
  构建、垫片资产缺失或安装失败时会回退旧的 skip-KSU 路径——该路径不加载 LKM
  （`sys_call_table` 受 EL2 只读保护），root 仅由 `@o3p_rootd` 提供，没有
  KernelSU 管理器、没有 `su`、没有 KSU allow-list，重启即失去 root。O1 硬件
  证据：旧代只有一份社区报告（`jinghu` / OS4.0.0.16，issue #2；维护者未独立
  复验，且只验证了 skip-KSU rootd 路径），新代（4.0.5.0 / 4.0.6.0）影子模式
  2026-11-15 有一次社区实测成功（维护者未独立复验；无重启后复测、无管理器
  授权/`su`/模块安装测试、无第二次冷启动）。v3.3.5 及更早版本在新代 OTA 上会因旧
  `selinux_state` 常量而失败，请用 v3.3.7.3。
- **旧 policycap 副作用**：仅 `O3P_SELDIRTY=1` 时存在。该路径仍写旧的脏值，任何
  `setenforce 1` 都会让 Wi-Fi TX 卡住，直到 `setenforce 0` 或重启；v3 默认不碰
  `policycap`、也不再带恢复 UI（v1.8–v2.1 有守护与一键恢复）。
- **KernelSU LKM ABI**：上游模块是为 `6.18.32-4k` 构建的；这里为 `6.18.21`
  内核重链接，因此会污染内核（taint）。不要把它当生产级 root 方案。
- **SukiSU 管理器与 LKM 的 UAPI 兼容**：SukiSU 在 v3.0.0 更名为 SukiSU-Nova，
  管理器包名从 `com.sukisu.ultra` 改为 `com.sukisu.nova`，内核 UAPI 升到 6；
  因此**新 Nova 管理器与旧 Ultra LKM 互不兼容**（反之亦然），必须配对使用。
  v3.3.7.3 同时内置 Nova LKM（tag 4）与旧 Ultra LKM（tag 3，冻结保留），按已装
  管理器自动选择，两者同时安装时优先 Nova（可用 `O3P_KSU_FORK=sukisu` 强制旧
  Ultra、`sukisu-nova` / `nova` 强制 Nova）。Nova LKM 只做了静态兼容性检查
  （259 个未定义符号在三个 6.18.21 内核符号表中均存在、`missing=0`；vermagic
  flags 与 6.18.32 一致），**未做真机验证**；spoofed / 随机包名管理器无法自动
  识别，需环境变量覆盖。
- **绑定 profile**：偏移/地址是按这个确切内核编译的。换内核构建需要新的
  profile（见 `docs/ARCHITECTURE.md` 的移植章节）。O1 profile 是唯一受控例外：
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
（App LogBox + KernelSU 管理器截图，`jinghu` / OS4.0.5.0，2026-11-15）；旧的
v1.8 守护/恢复截图（`v18risk.png`、
`v18rec.png`）保留作为历史。详细日志与完整记录在
[`docs/APP_O3_ROOT.md`](docs/APP_O3_ROOT.md)。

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
| `docs/APP_O3_ROOT.md` | 完整开发日志 / 验证报告（中文） |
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
