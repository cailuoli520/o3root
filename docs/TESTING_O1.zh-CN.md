# O1（XRING）测试指引 —— 正式版 v4.2.0

> 英文原版：[`TESTING_O1.md`](TESTING_O1.md)

本文指导在小米 **O1（XRING）SoC** 设备（`dijun` / `jinghu` / `violin`）上测试
**正式版 v4.2.0**。v3.3.7.2 起的 O1 支持已内置在正式版 APK 中，不再需要单独的
测试构建；正式版**没有**隐藏 root 控制台，root 请通过日志、KernelSU 管理器或
`adb` 验证。v4.1.0 是**功能版本**：O1 精确内核影子模式新增**内核模块模式**
（传统/自适应）与**自定义 `.ko` 校验**，status companion 升到 **v4**
（`hide_self` + `filter_ksu`）；利用链、App 门禁、内核 profile 与内置 LKM 集合
都不变，载荷与 v4.0.1 相同。默认仍是**传统模式**（tiann + 影子表），行为与
v4.0.1 相同；自适应模式与自定义 `.ko` **均尚未经 O1 真机验证**。v4.1.1 只更新
status companion（`access` 响应 `seqno` 改写）；v4.1.2 只修自定义 `.ko` 选择
守卫与管理器配对；v4.2.0 新增的可选 wacom 链只在 `yingtian` 真机验证；O1 当前内核（`g284297031c53`）
会显示该开关并多一层 O1 警告（profile 仅静态标定、从未在 O1 真机运行），
旧代 O1 仍隐藏；O1 路径与门禁其余不变。因此本指引对
v4.1.0–v4.2.0 同样适用。

### v4.2.0 / v4.1.2 兼容性结论

v4.1.2 与 v4.2.0 都没有改 O1 路径、门禁或影子逻辑：

- **v4.1.2** 只修 O1 分析内核影子模式下“选择自定义 `.ko`”被旧守卫拦下的问题，
  并让所选自定义 `.ko` 可以配对其它已装管理器（不再强制 tiann）；传统模式默认
  行为、影子表契约与风险面不变。自适应/自定义 `.ko` 仍未 O1 真机验证。
- **v4.2.0** 新增的可选 wacom UAF 链只在 `yingtian` 真机验证；O1 当前内核
  （`g284297031c53`）会显示该开关并多一层 O1 警告（仅静态标定，无 O1 真机
  运行），旧代 O1 隐藏该开关；默认 CVE-2026-98260 链与影子表路径不变。

因此 O1 的支持矩阵、验证状态与风险面继续沿用下面的 v4.1.0 / v4.1.1 结论，
**没有新增 O1 真机验证**。

### v4.1.1 兼容性结论

v4.1.1 是 companion-only 修复版本：App 门禁、O1 影子路径、载荷提权逻辑都与
v4.1.0 相同，只有 `o3selhide.ko` 变化（对 app uid 把 `/sys/fs/selinux/access`
响应中的 `seqno` 改写回干净启动值 1）。因此 O1 的支持矩阵与风险面不变，逐项
结论沿用 v4.1.0（下节）。

### v4.1.0 兼容性结论（历史）

v4.1.0 的 App 门禁与 v4.0.1 相同、载荷除 companion 外不变，因此 O1 的支持矩阵
与风险面不变；新增行为只影响 O1 影子模式与 companion 加载路径。O1 仍只有两个
已分析内核启用影子模式（legacy
`6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` 与 current
`6.18.21-android17-5-g284297031c53-abogki553682993-4k`），默认是**传统模式**
（tiann 管理器 + 影子表），行为与 v3.3.7.3 / v3.3.7.4 / v4.0.0.0 / v4.0.1 相同；
`jinghu` / OS4.0.5.0 仍是 1 次社区实测（2026-11-15）、维护者未独立复验；其他
`6.18.21-android17…-4k` 在 O1 代号上进入 rootd-only“宽松”档（无 KernelSU、
SELinux 可能仍 Permissive、偏移 best-effort）——这是既有风险，不是 v4.1.0 回归。

v4.1.0 新增两项 O1 能力，均**未在 O1 真机验证**：

- **内核模块模式**：传统（默认）/ 自适应（实验性）。自适应按已装管理器自动选
  tiann / KernelSU-Next / SukiSU Ultra / SukiSU Nova；首次切换需在警告弹窗勾选
  确认（实验性、按已装管理器选 fork、非 tiann 尚未 O1 真机验证、失败自动卸载
  LKM/不写分区/重启恢复），选择持久化（SharedPreferences `o3root` /
  `o1_adaptive`）。载荷不再硬编码 tiann（`O3P_KSU_FORK=` 传实际 fork）。
- **自定义 `.ko`**：影子模式下可选自定义 KernelSU LKM，App 用 `O1LkmValidator`
  静态校验（ELF64/AArch64/ET_REL、`name=kernelsu`、5 个必需符号、到 `setenforce`
  与 `tracepoint_probe_register_prio` 的 `R_AARCH64_CALL26`、`ksu_install_fd` 魔数
  `0x6fbb3035`、同系列 vermagic），分通过/警告/不通过；不通过仍可“仍然尝试”
  （运行时失败会卸载 LKM、不写分区、重启恢复）。

status companion v4 的 `hide_self` / `filter_ksu` 在官方 KernelSU LKM 下同样生效，
但**必须在 KSU 之前加载**；其效果（春秋 8 → 6）是维护者在 `yingtian` /
OS4.0.21 上实测的，**不是 O1 结果**。

### v4.0.0.0 静态兼容性结论（历史）

v4.0.0.0 的 App 门禁与 v3.3.7.4 完全一致、载荷字节相同，因此 O1 的支持矩阵与
风险面不变。O1 仍只有两个已分析内核启用影子模式（legacy
`6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` 与 current
`6.18.21-android17-5-g284297031c53-abogki553682993-4k`），需要 tiann 管理器，
行为与 v3.3.7.3 / v3.3.7.4 相同；`jinghu` / OS4.0.5.0 仍是 1 次社区实测
（2026-11-15）、维护者未独立复验；其他 `6.18.21-android17…-4k` 在 O1 代号上
进入 rootd-only“宽松”档（无 KernelSU、SELinux 可能仍 Permissive、偏移
best-effort）——这是既有风险，不是 v4 回归。

O1 现有**两代内核**，v4.1.0 都支持：

- **旧代 OS4.0.0.x**：`jinghu` / OS4.0.0.16 有过一次社区实测，但当时跑的是
  v3.3.5 时代的 **skip-KSU rootd** 路径，不是影子模式；维护者未独立复验；
  `dijun` / `violin` 未测试。
- **新代 OS4.0.5.0 / 4.0.6.0**：2026-11-14 做过静态分析；2026-11-15 由社区在
  `jinghu` / `OS4.0.5.0` 上**实测影子模式一次成功**（SELinux 最终 Enforcing、
  KernelSU 管理器显示 LKM 工作中；维护者未独立复验，见文末证据链接）。
- **v3.3.7.2 起的影子模式（v3.3.7.4 / v4.0.0.0 / v4.0.1 保持；v4.1.0–v4.2.0 默认传统模式仍走它）**：已有上述一次社区实测成功；
  **维护者未独立复验**，旧代影子模式、重启后复测、`dijun`/`violin` 仍是未验证项；
  v4.0.0.0 / v4.0.1 的 O1 代码未变，也没有新的真机验证；v4.1.0 默认传统模式的
  O1 行为与之相同（新增的自适应模式与自定义 `.ko` 未真机验证）；v4.1.1 / v4.1.2
  / v4.2.0 的默认模式也未改 O1 路径（v4.2.0 的 wacom 链在 O1 当前内核仅为静态标定（无真机运行），旧代 O1 隐藏），同样没有
  新的 O1 真机验证。

每次测试都可能弄坏启动，只测试你拥有且能自行恢复的设备。

## 验证状态

| 项目 | 状态 |
|---|---|
| 旧代 O1 端到端 root | **社区实测一次**：GitHub issue #2，@Silas-02 于 2026-11-07 在 Xiaomi Pad 7 Ultra `jinghu` 上报告 —— HyperOS `OS4.0.0.16.XOXCNXM`，Android 17 / API 37，内核 `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`，**bootloader 锁定 / vbmeta green**。两次干净启动均在 10 s 内取得 `uid=0` 且 `@o3p_rootd` 常驻（尝试 1–2 次）。当时用的是 v3.3.5 时代构建，只覆盖 skip-KSU rootd 路径。 |
| 新代 O1（OS4.0.5.0 / 4.0.6.0） | **2026-11-14 静态分析；2026-11-15 影子模式社区实测一次成功**（`jinghu` / `OS4.0.5.0.XOXCNXM`：SELinux 最终 Enforcing、KernelSU 管理器 v3.3.1 显示 LKM 工作中、rootd 返回 `uid=0`）。维护者未独立复验；重启后复测、管理器授权/`su`/模块安装仍未测。 |
| v3.3.6 双常量修复 | 该逻辑随 v3.3.7.2 的首次真机影子运行在设备上实际执行（2026-11-15，`jinghu` / OS4.0.5.0）；没有单独用 v3.3.6 APK 在真机上跑过。 |
| **v3.3.7.2 起的 O1 影子模式** | **社区实测一次成功**（2026-11-15，`jinghu` / `OS4.0.5.0`，见 `evidence/o1-shadow-success-2026-11-15/`）；维护者未独立复验，旧代影子模式、`dijun`/`violin`、重启后复测与模块安装未验证。v3.3.7.4 只改载荷 reclaim 与 App UI，O1 路径未改、未再次真机验证；v4.0.0.0 / v4.0.1 / v4.1.0（默认传统模式）的载荷与 O1 路径未再变；v4.1.1 / v4.1.2 / v4.2.0 的默认模式同样如此（v4.2.0 的 wacom 链在 O1 当前内核仅为静态标定（无真机运行），旧代 O1 隐藏），未新增 O1 真机验证。 |
| **v4.1.0 O1 新功能** | **未在 O1 真机验证**：内核模块模式（传统/自适应）与自定义 `.ko` 校验是 v4.1.0 新增；默认仍是传统模式（行为与 v4.0.1 相同）。自适应模式需警告弹窗勾选确认，选择持久化；自定义 `.ko` 经 `O1LkmValidator` 静态校验，通过/警告/不通过（不通过仍可强制尝试）。 |
| status companion v4 | **维护者实测（`yingtian` / OS4.0.21，非 O1）**：春秋 Native check-Eros 检测项 8 → 6，`o3selhide` 不出现在 `/proc/modules` 与 `/sys/module`；`hide_self` 与 `filter_ksu` 在 O1 上未实测。 |
| 维护者复现 | **未做** —— 维护者没有独立复现任何 O1 结果（两次社区报告/运行除外；v4.1.0 的 companion 实测在 `yingtian` 上，不是 O1）。 |
| `dijun` / `violin` | **未测试**。 |
| 宽松门禁构建 | 未测试。门禁也接受 `6.18.21-android17…-4k` 系列中其他 OS4.0.x 构建；这些构建无法使用影子模式，只能走 rootd 回退，且沿用的 O1 `selinux_state` 地址未逐构建比对，属于已知风险。 |

**v3.3.5 及更早版本（包括 `v3.3.5-o1-test`）在新代 OS4.0.5.0 / 4.0.6.0 上会失败**，
原因是它们只带旧 `selinux_state` 常量。**v3.3.6** 修好了两代常量，但**没有影子
模式**（O1 上仍跳过 KernelSU LKM）。要在 O1 上体验 KernelSU 影子表，必须用
**v3.3.7.2 起**（当前正式版 v4.2.0，默认传统模式，行为与 v3.3.7.4 / v4.0.1 相同）。

不要把这理解为对所有 O1 设备的支持。一台 `jinghu` 的报告只能说明旧代 skip-KSU
整条链在该机可用；不同机型、OEM 构建或更新的 OTA 可能采用不同的内核布局。

## 两代 O1 内核

| | 旧代 OS4.0.0.x | 新代 OS4.0.5.0 / 4.0.6.0 |
|---|---|---|
| 内核 release | `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` | `6.18.21-android17-5-g284297031c53-abogki553682993-4k` |
| 内核大小 | 42,936,832 B | 42,940,928 B |
| 内核 sha256 | `0d9917ca00657798e258889e258931b8b1fb0b2bbb8c0ad90e8c89ce517da0ac` | `1a971c836ff10b7f237adb01e2a0e30bfe72e43fb4fe7f460e7a9ad8067c267d` |
| `selinux_state` 链接地址 | `0xffffffc082958630` | `0xffffffc082959630` |
| 设备/OTA | `dijun`（如 OS4.0.0.19）、`jinghu`（OS4.0.0.16）、`violin`（OS4.0.0.14） | 同代的新 OTA（OS4.0.5.0 / 4.0.6.0） |
| v4.1.0–v4.2.0 路径 | 精确串 → **影子模式**（默认传统模式；自适应可选但未真机验证）；社区实测只覆盖 rootd 回退 | 精确串 → **影子模式**（默认传统模式；2026-11-15 社区实测一次成功，维护者未独立复验） |
| 验证状态 | 旧代三份 OTA 内核逐位相同；`jinghu` 社区实测一次（rootd 路径），维护者未复验 | 2026-11-14 静态分析（仅 `selinux_state` 地址与旧代不同、`init_user_ns` 相同）+ 2026-11-15 影子模式社区实测一次；维护者未复验 |

门禁对上述**两个精确内核串**打印
`固件门禁通过（O1 影子模式：<codename> / <kernel>）`，并自动启用影子模式。
其他同系列 `6.18.21-android17…-4k` 构建打印
`固件门禁通过（O1 宽松模式：<codename> / <kernel>）`，并记录
`O1 影子模式仅支持已分析的精确内核构建；当前为未分析构建，已回退到 skip-KSU 实验模式`。
系列之外的内核仍会被拒绝。

## v3.3.5 在新 OTA 上为什么会失败

v3.3.5 的 payload 只编译进旧代的 `selinux_state` 常量
（`0xffffffc082958630`），而 App 导出的 `O3P_SELINUX_PROFILE=o1` 会强制使用它。
在新代内核上这个旧地址落在 `selinux_avc` 内部，而不是 `enforcing` 字节；因此
stage 0 的 8 字节零写清不掉 enforcing，后续凭据替换也无法生效。测试者在
OS4.0.5.0 / 4.0.6.0 上反馈的失败即由此而来。

v3.3.6 让 payload 同时携带两代常量，按内核 release 字符串选择：
含 `g284297031c53` / `abogki553682993` → `0xffffffc082959630`（新代）；
含 `g1d099fcb35e0` / `abogki538445360` → `0xffffffc082958630`（旧代）。
`O3P_SELINUX_PROFILE=o1` 现在只表示“这是 O1”，不再强制旧常量。v3.3.7.2 起沿用该
双常量逻辑。

## v3.3.7.2 起（v3.3.7.4 / v4.0.0.0 / v4.0.1 保持）在 O1 上做了什么

- **影子模式自动启用**：仅在两代精确内核串上生效，不需要额外开关。载荷在
  `insmod` 前把内置 tiann v3.3.1 KernelSU LKM 的 `sys_enter` tracepoint 注册
  调用（`.init.text+0x420` 的 `CALL26`）改写成 `mov w0,#0` 并清除该 `CALL26` 重定位（`R_AARCH64_NONE`）；加载 LKM 后再加载
  `o3ksu_shadow.ko`。垫片把 469 项 `sys_call_table` 复制进模块内存、把 KSU
  dispatcher 写进 `ksu_dispatcher_nr` 槽、在 `invoke_syscall` 上挂 kprobe 把
  分发重定向到影子表，最后以 `INT_MIN` 优先级注册 KSU 的 `sys_enter` handler。
  **真实 `sys_call_table` 从不被写入**。
- **需要 tiann KernelSU 管理器**：App 检测 `me.weishu.kernelsu`；缺失时出现
  **安装 KernelSU 管理器** 按钮，用内置管理器 APK 代装。只支持 tiann 分支；
  检测到 KernelSU-Next / SukiSU 时会提示
  `O1 影子模式 仅支持 tiann KernelSU 管理器（当前检测到 <fork>）；请安装内置管理器后再试`。
  v4.1.0 起这一限制只属于**传统模式**：自适应模式可按已装管理器选其它 fork
  （实验性，未在 O1 真机验证）；传统模式检测到非 tiann 管理器时会提示装内置
  管理器或切到自适应。
- **失败自动回退**：垫片加载或上报失败时载荷 `delete_module("kernelsu")`
  （`O3SHADOW_ROLLBACK`），不会把设备留在 `-ENOSYS` 状态；App 随后按 rootd-only
  结果判定。宽松内核、垫片资产缺失、非 tiann 管理器也回退到 v3.3.5 的 skip-KSU
  `@o3p_rootd` 路径（uid 0、无 KernelSU）。
- **自定义 `.ko`（v4.1.0 起可用，但未真机验证）**：影子模式下可选择自定义
  KernelSU LKM，App 先用 `O1LkmValidator` 做静态校验，模块行显示
  `O1 自定义模块验证: 通过` / `警告` / `不通过`；选择“通过/警告”的模块会被采用，
  “不通过”仍可点“仍然尝试”强制使用（运行时失败会卸载 LKM、不写分区、重启
  恢复）。校验项与判定见上文兼容性结论。v3.3.7.2–v4.0.1 曾完全禁用该功能
  （提示 `O1 影子模式不支持自定义内核模块`），v4.1.0 放开为“先校验再采用”。
- **UI 变化**：模块行显示影子 syscall 表 + 内置 tiann KernelSU 的说明（代码文案
  里仍带 “staging” 字样，属滞后措辞，v3.3.7.2 已是正式版）；成功后按钮为
  **打开 KernelSU** 并自动拉起管理器，而不是 **再次运行**。影子模式成功时终端
  SELinux 回到 **Enforcing**；回退路径仍以 Permissive 结束。
- **载荷/垫片/companion**：`libo3p.so` 2,134,284 B，sha256
  `4af538d92e4b986ee44819e3dc3a9c78951d388693db0b7a77b226425a1f6a08`；
  `o3p.bin` 95,560 B（sha256 `d565ac11…`）。APK 内 `assets/o3ksu_shadow.ko` 仍为
  19,288 B，sha256
  `1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50`（未变）；
  `assets/o3selhide.ko` 为 companion（v4.0.1 引入、v4.1.0 升到 v4、v4.1.1 增加
  `access` 响应 seqno 改写），224,496 B，sha256
  `4c6eb682ca93efa851c7555b5066cb446b97c3fdb3d525e0709ec1fe7b0be213`。载荷与
  v4.0.1 相同（v4.0.1 起 payload 新增 companion 加载与 `--stat` 探针；v4.1.0 /
  v4.1.1 / v4.1.2 未再改 `o3p.c`；v4.2.0 的改动只是可选 `wacom_chain()`，O1 当前内核为静态标定（无真机运行），
  旧代 O1 不会启用）；O1 影子模式默认仍是 tiann，影子表逻辑未变。冷启动时若
  出现 `BAD_OFFSET_REPAIR … -> pipe coverage` 或
  `SAFE_ABORT reason=… zombie=1 reboot_required=1`，属 reclaim v2 的预期输出：
  前者会自动切 pipe 引擎继续；后者必须重启设备后再试（App 会提示）。
- **正式版没有隐藏 root 控制台**：root 请通过日志里的 `ROOTD_OUT` 行、KernelSU
  管理器或 `adb` 验证。历史测试构建 `v3.3.5-o1-test`（含控制台）只适用旧代，且在
  新代 OTA 上会失败。

## v4.1.0 在 O1 上新增了什么

以下三项都是 v4.1.0 的 App/载荷改动，**O1 上均未真机验证**；默认路径仍是传统
模式，所以只按传统模式测试时行为与 v4.0.1 相同。

- **内核模块模式（传统 / 自适应）**：模块行显示
  `O1 内核模块模式: 传统（tiann + 影子表；点按切换）` 或
  `O1 内核模块模式: 自适应（实验性；按已装管理器选择 fork；点按切换）`。
  点按切换；首次切到自适应会弹警告（实验性、按已装管理器选 fork、非 tiann
  尚未 O1 真机验证、失败自动卸载 LKM/不写分区/重启恢复），勾选确认后生效，
  选择持久化在 SharedPreferences `o3root` / `o1_adaptive`，重启后保留。载荷
  日志会带 `O3P_KSU_FORK=<fork>`，并在选择处打印 `KSU_FORK chosen=… src=…`。
  传统模式检测到非 tiann 管理器时会提示装内置管理器或切自适应。
- **自定义 `.ko`（`O1LkmValidator`）**：影子模式下模块行可“选择 .ko”。App 读入
  文件后校验：ELF64 小端 / AArch64 / `ET_REL`；`.modinfo` 里 `name=kernelsu`；
  `.symtab` 里 5 个必需 **定义** 符号（`ksu_syscall_dispatcher` /
  `ksu_dispatcher_nr` / `ksu_install_fd` / `ksu_sys_enter_handler` /
  `ksu_patch_text`）；到 `setenforce` 与 `tracepoint_probe_register_prio` 的
  `R_AARCH64_CALL26` 重定位；`ksu_install_fd` 函数体开头的魔数 `0x6fbb3035`；
  vermagic 同 6.18 系列。判定为 **通过 / 警告 / 不通过**：缺符号、缺调用点或
  内核系列不同为不通过；同系列不同构建或缺 vermagic 为警告。不通过仍可
  “仍然尝试”（失败自动卸载 LKM）。校验只是兼容性检查，不是安全边界。
- **status companion v4**：`o3selhide.ko` 新增 `hide_self`（从 `/proc/modules`
  与 `/sys/module` 隐藏自身）与 `filter_ksu`（kprobe 重定向
  `selinux_transaction_write` 的 write_op 调用；对 app uid≥10000 且 buffer 含
  `"ksu"` 的 `context`/`access` 写入返回 `EINVAL`）。在官方 KernelSU LKM 下
  同样生效，但**必须在 KSU 之前加载**（载荷日志
  `COMPANION load rc=0 errno=0 param=min_uid=10000` 出现在 `KSU_INSMOD_OUT`
  之前）。加载失败只打印 rc/errno，不影响提权与 KSU。

实测记录：维护者在 `yingtian` / OS4.0.21 上用春秋 Native check-Eros 验证
companion v4，检测项 **8 → 6**，“设备取得ROOT权限/异常模块”与“检测 SELinux
Policy 时发现可疑问题”两项消失，`o3selhide` 不出现在 `/proc/modules` 与
`/sys/module`；剩余 6 项与本项目无关。该结果**不属于 O1**。

### 管理器矩阵（v4.1.0）

v4.1.0 内置四种 LKM 不变；普通路径按已装管理器选择。O1 影子模式分传统/自适应
两种模式，与它们的关系如下：

| 已装管理器（包名） | 内置 LKM（容器 tag） | O1 影子模式 | O1 回退路径 |
|---|---|---|---|
| tiann KernelSU（`me.weishu.kernelsu`） | tag 1，375,328 B | **支持**（传统模式默认；自适应也可选） | — |
| KernelSU-Next（`com.rifsxd.ksunext`） | tag 2，473,552 B | 传统模式不支持（提示装内置管理器或切自适应）；自适应可选（未真机验证） | 可用 |
| 旧 SukiSU-Ultra（`com.sukisu.ultra`，UAPI 5） | tag 3，569,752 B（冻结） | 传统模式不支持（提示切自适应）；自适应可选（未真机验证） | 可用 |
| SukiSU-Nova（`com.sukisu.nova`，UAPI 6，管理器 versionCode 30000） | tag 4，619,984 B（v3.3.7.3 新增，仅静态验证；v4.1.0 仍保持） | 传统模式不支持（提示切自适应）；自适应可选（未真机验证） | 可用 |

两个 SukiSU 管理器同时安装时优先 Nova；`O3P_KSU_FORK` 可覆盖选择
（`sukisu` → 旧 Ultra LKM，`sukisu-nova` / `nova` → Nova）。Nova 管理器只与
UAPI 6 的 Nova LKM 配对，旧 Ultra LKM 与 Nova 管理器互不兼容；SukiSU-Nova LKM
**没有在真机上加载过**，只有静态兼容性检查（259 个未定义符号在三个 6.18.21
内核符号表中全部命中、`missing=0`）。无论装哪种管理器，O1 **传统模式**都只接受
tiann（非 tiann 会提示装内置管理器或切自适应）；**自适应模式**可按已装管理器
选 tiann / KernelSU-Next / SukiSU Ultra / SukiSU Nova，但尚未经 O1 真机验证，
失败会自动回退到 rootd 路径。

## 为什么 O1 不能普通加载 LKM

XRING O1 上内核的 `sys_call_table` 位于 `Kernel code` 物理区间
`00200000-023bffff`（已分析构建映射在 PA `0x01560d60`），EL2 XHEE hypervisor
（`kmod_protect`）将其强制只读，因此 KernelSU LKM 的 `stop_machine` 页补丁无法
落地。但它的 `sys_enter` tracepoint hook 仍会把 `pt_regs->syscallno` 改写到
`ksu_dispatcher_nr` 槽，而该槽仍是 `__arm64_sys_ni_syscall` —— 于是 pid1 /
zygote / uid2000 的 `execve`、`newfstatat` 等从第二次运行起开始返回 `-ENOSYS`，
直到重启。首次 `v3.3.4-o1-test` 运行正好命中此问题。

v3.3.5 起改为跳过 LKM、只用 `@o3p_rootd`。v3.3.7.2 起的影子模式是**唯一合法的
O1 LKM 加载路径**：先 改写成 `mov w0,#0` 并清除重定位（`R_AARCH64_NONE`）那次注册调用，等影子表接管分发后才让垫片注册 KSU
的 handler，从而避免 `-ENOSYS` 窗口；失败则自动卸载 LKM 并回退。

## 要求

1. 设备已允许 ADB，且 **Shizuku**（或 ShizukuX）以 **shell 模式**运行：
   `shizuku_plus_server` 必须是 `uid=2000`、`u:r:shell:s0`。root 模式的 Shizuku
   （`u:r:ksu:s0`）无法 exec 载荷。
2. 允许 App 安装未知来源应用（影子模式缺失管理器时要用内置 tiann KernelSU
   管理器 APK 代装），或提前自行安装 tiann KernelSU 管理器。
3. 一台可用于重装/救砖的电脑和完整备份。整条链**不写分区**且仅当前 boot 有效，
   但利用会触碰内核内存；仍可能 panic 或 boot loop，需要恢复手段。
4. **Android 17 / Shizuku 13.5.4 已知问题**：Shizuku 13.5.4 在该系统上会以
   `java.lang.AbstractMethodError: IProcessObserver.onProcessStarted(int,int,int,String,String)`
   崩溃。测试者需要打补丁的 Shizuku server；本项目不发布也不修复 Shizuku。

## 安装与运行

```bash
adb install -r release/o3root2-v4.2.0.apk
# 如果 MIUI 拒绝：先在开发者选项里允许“USB 安装”
```

先核对产物：14,661,512 B，sha256
`a7e9746acd94303e4c98bfa8d6e87630247f0140db8e0b2b66e0b0fa2d5e3f85`
（versionCode 40200 / versionName `4.2.0`）。versionCode 40200 高于历史测试
构建（26）与 v4.1.2（40102）、v4.1.1（40101）、v4.1.0（40100）、v4.0.1（40001）、v4.0.0.0（40000）、
v3.3.7.4（33）、v3.3.6（28）；从 `v3.3.5-o1-test` 换回正式版可直接覆盖安装，
反过来需要先卸载或用 `adb install -r -d`。v3.3.7.4 与 v3.3.7.3 的 APK 已从
`release/` 移除，需要旧版请用 `release/o3root2-v3.3.6.apk`（versionCode 28）降级
或使用本地构建的测试变体。

1. 打开 **Oxygen Root**。版本行必须显示 `v4.2.0`；模块行应体现影子模式 + 内置
   tiann KernelSU（代码文案可能仍写 “staging”，忽略该措辞）。模块行还会显示
   `O1 内核模块模式: 传统（tiann + 影子表；点按切换）`（默认）；点按可切到
   自适应（实验性，需勾选警告确认）。若要用自定义 `.ko`，在影子模式下点
   **选择 .ko**，等 `O1 自定义模块验证:` 行给出 通过/警告/不通过 再继续。
2. 点 **Continue to UID 0**。任何操作开始前会先弹两步警告：风险对话框，然后是
   启用 **开始提权** 的勾选框。两者都接受才会开始；取消不会触碰设备。O1 上还会
   出现影子模式风险说明（需管理器、失败自动卸载 LKM、重启可恢复）。
3. 检查门禁日志：两代精确内核打印
   `固件门禁通过（O1 影子模式：<codename> / <kernel>）`；其他
   `6.18.21-android17…-4k` 构建打印 `固件门禁通过（O1 宽松模式：<codename> / <kernel>）`
   并自动回退。若显示 `固件门禁未通过`，停止并反馈日志——不要盲目重试。
4. 按提示授予 Shizuku 权限；若缺少 tiann KernelSU 管理器，按提示用它内置的
   管理器 APK 安装（或自行安装 tiann 分支）。载荷会在确认后启动，等待 20–120 s。
5. 影子模式成功标记（顺序见下一节）：`COMPANION load rc=0 errno=0 param=min_uid=10000`
   → `KSU_TP_NOP n=1 off=0x…` →
   `KSU_SE_NOP n=1 off=0x…` → `KSU_MODULE LIVE` → `O3SHADOW_PREP got=6` →
   `O3SHADOW_SYM got=5` → `O3SHADOW_CFG rc=0` →
   `O3SHADOW_FINIT done=1 status=0x0 rc=0 shim=1` → `O3SHADOW_LOAD rc=0` →
   `SELINUX_RESTORE rc=0 enforce=1`；随后 App 自动打开 KernelSU 管理器，管理器显示
   **LKM 工作中 / 已授权**，SELinux 最终为 **Enforcing**（2026-11-15 `jinghu` /
   OS4.0.5.0 社区实测一次即为此形态）。
   若出现 `SAFE_ABORT reason=… zombie=1 reboot_required=1`：载荷已安全中止并
   抱着僵尸等重启，这是保护行为，不是普通失败——按 App 提示重启设备后再试，
   不要连续重跑（重启期间可能出现一次系统异常重启，属预期）。
6. 若出现 `O3SHADOW_ROLLBACK` 或 `O3SHADOW_LOAD rc≠0`：垫片安装失败，KernelSU
   已被自动卸载，本次按 **rootd 回退**成功标准判定（见下），并务必把日志和
   `/data/local/tmp/o3shadow_report.txt` 一起反馈。
7. 回退路径成功标记：`SELWRITE target=0xffffffc082959629`（旧代
   `0xffffffc082958629`）、`ENFORCE:[0]`、`★ UIDNOW uid=0 euid=0 gid=0`、
   `ROOTD … sock ready`、`ROOTD_OUT:[uid=0(root) …`、`FULLROOT armed=1`，
   SELinux 终态 **Permissive**，无 KernelSU 管理器、无 `su`。这时按钮是
   **再次运行**。
8. 验证 root：影子模式看管理器与日志；回退模式看 `ROOTD_OUT` 的 `id` 输出
   （载荷会自动经 `@o3p_rootd` 执行 `id; echo ---; getenforce`）或 `adb`。正式版
   没有控制台。
9. 点 **导出日志**（v3.3.7.4 起拉起系统分享面板，v4.1.0–v4.2.0 沿用；或 **复制**）并保留
   原始日志文件；影子路径另外 pull `/data/local/tmp/o3shadow_report.txt`。

## 预期日志（两代，影子模式）

按顺序应看到：

| 步骤 | 旧代 OS4.0.0.x | 新代 OS4.0.5.0 / 4.0.6.0 |
|---|---|---|
| 门禁 | `固件门禁通过（O1 影子模式：<codename> / 6.18.21-…-g1d099fcb35e0-…）` | `固件门禁通过（O1 影子模式：<codename> / 6.18.21-…-g284297031c53-…）` |
| profile | `SELINUX_PROFILE kernel=… base=0xffffffc082958630 src=env` | `SELINUX_PROFILE kernel=… base=0xffffffc082959630 src=env` |
| 写入 | `SELWRITE target=0xffffffc082958629 …` | `SELWRITE target=0xffffffc082959629 …` |
| 强制位 | `ENFORCE:[0]`（stage 0 中间状态） | 同左 |
| LKM 补丁 | `KSU_TP_NOP n=1 off=0x…` → `KSU_SE_NOP n=1 off=0x…` | 同左（若 `pattern_not_found` 则影子模式不可用，会回退） |
| companion | `COMPANION load rc=0 errno=0 param=min_uid=10000`（在 `KSU_INSMOD_OUT` 之前；加载失败只打印 rc/errno，不影响提权） | 同左 |
| LKM 加载 | `KSU_INSMOD_OUT:[rc=0]` → `KSU_MODULE LIVE` | 同左 |
| 垫片准备 | `O3SHADOW_PREP got=6 uid=… table=… inv=… suid=… tp=… treg=… tunreg=…` | 同左 |
| 垫片符号 | `O3SHADOW_SYM got=5 disp=… nr=… fd=… patch=… handler=…` | 同左 |
| 垫片配置 | `O3SHADOW_CFG begin len=19288` → `O3SHADOW_CFG rc=0` | 同左 |
| 垫片安装 | `O3SHADOW_FINIT done=1 status=0x0 rc=0 shim=1` → `O3SHADOW_LOAD rc=0 target_uid=…` | 同左 |
| SELinux 恢复 | `SELINUX_RESTORE rc=0 enforce=1`（载荷写回，非 LKM `setenforce`） | 同左 |
| 凭据 | `CREDPTR … PTR_OK` → `★ UIDNOW uid=0 euid=0 gid=0` | 同左 |
| 终态 | 管理器显示 LKM 工作中，SELinux **Enforcing**；无 `-ENOSYS` 现象 | 同左 |

v4.1.0 起 App 还会在模块行显示内核模块模式（传统/自适应）；选自定义 `.ko` 时
先显示 `O1 自定义模块验证: 通过` / `警告` / `不通过`，载荷侧对应
`O3P_KSU_FORK=<fork>` 与 `KSU_FORK chosen=… src=…`。这些是 v4.1.0 新增行为，
**O1 上未真机验证**。

上表的新代形态已在 2026-11-15 由 `jinghu` / `OS4.0.5.0` 的一次社区实测验证
（维护者未独立复验；证据见 `evidence/o1-shadow-success-2026-11-15/`）；旧代仍是
按同一设计推导的预期，旧代影子模式尚未在设备上运行过。

关于 `src`：经 App 启动时会导出 `O3P_SELINUX_PROFILE=o1`，所以通常是
`src=env`；手动裸跑且未导出该变量、但 `uname` 命中已分析 O1 内核时为
`src=default`；`uname` 失败时为 `uname-fail-current`。base 由内核 release 字符串
选择——如果新代设备上看到 `base=0xffffffc082958630`，说明选择逻辑没有按预期
工作，请把完整日志反馈上来。

影子成功的判据是 `O3SHADOW_LOAD rc=0` + 管理器显示 LKM 工作中；终端 `getenforce`
应为 Enforcing——由载荷在垫片生效后自己写回 `/sys/fs/selinux/enforce`
（`SELINUX_RESTORE rc=0 enforce=1`），而不是靠 LKM late-load 的
`setenforce(true)`（该调用被 `KSU_SE_NOP` 中和，好让载荷还能读
`/proc/kallsyms`）。**若只看到 rootd 标记而没有 `O3SHADOW_LOAD rc=0`，说明走了
回退路径**，此时终态是 Permissive、没有 KernelSU——按回退标准记录，并反馈失败
原因。

## 回退路径的预期日志

宽松内核、垫片资产缺失、非 tiann 管理器或垫片失败时会走 v3.3.5 的 skip-KSU
路径：

| 步骤 | 旧代 | 新代 |
|---|---|---|
| 门禁 | `固件门禁通过（O1 宽松模式：…）` + 回退提示 | 同左 |
| profile | `SELINUX_PROFILE … base=0xffffffc082958630 src=env` | `… base=0xffffffc082959630 src=env` |
| 写入/强制位 | `SELWRITE target=0xffffffc082958629 …` → `ENFORCE:[0]` | `SELWRITE target=0xffffffc082959629 …` → `ENFORCE:[0]` |
| 凭据 | `★ UIDNOW uid=0 euid=0 gid=0` | 同左 |
| rootd | `ROOTD …` / `ROOTD sock ready` / `ROOTD_OUT:[uid=0(root) …` / `FULLROOT armed=1` | 同左 |
| 终态 | SELinux **Permissive**，无 KernelSU 管理器、无 `su` | 同左 |

普通与回退路径都会在 `ROOT_OK` 之后加载 companion（日志
`COMPANION load rc=0 errno=0 param=min_uid=10000`）；回退路径没有 KSU，
companion 只提供 status 隐藏，加载失败不影响 rootd。

**新代已有一次实测**：上述新代标记的形态来自 2026-11-15 `jinghu` /
`OS4.0.5.0` 的一次社区运行（维护者未独立复验，证据见
`evidence/o1-shadow-success-2026-11-15/`）；旧代标记仍是静态推导的预期，旧代影子
模式尚未在设备上运行过。干净启动期望 2 次 attempt 内、10 s 内成功；第二次冷启动、
重启后复测与更多设备仍以测试者日志为准。

## 常见失败与处理

| 现象 | 含义 / 处理 |
|---|---|
| dmesg `CFI failure at init_module` / `Oops - CFI` | 装的是旧垫片（19,256 B）；请用 v3.3.7.2 起（当前 v4.2.0；垫片 19,288 B，type id `0x687e7b47`），原型必须是 `struct tracepoint *` |
| `O3SHADOW_ROLLBACK` | 垫片加载或上报失败，KernelSU 已被自动卸载。看前面的 `O3SHADOW_PREP/SYM/LOAD` 行和 `/data/local/tmp/o3shadow_report.txt`，反馈日志。 |
| `O3SHADOW_PREP got<6` / `O3SHADOW_SYM got<5` | kallsyms 里缺少影子模式所需符号，影子表不会接管；会回退。反馈日志与内核版本。 |
| `O3SHADOW_CFG_FAIL rc=…` | 垫片 ELF 配置回填失败（垫片与载荷版本不匹配？）。反馈 APK sha 与日志。 |
| `KSU_TP_NOP n=0 pattern_not_found` | 内置 LKM 里找不到待 NOP 的 `CALL26`；影子模式不可用，会回退。反馈日志。 |
| `固件门禁通过（O1 宽松模式：…）` | 该内核不是两代已分析构建，影子模式被禁用，回退 rootd 属预期；如希望支持请反馈内核信息。 |
| `固件门禁未通过` | 内核/指纹不匹配——不要重试，反馈日志。 |
| 管理器已打开但仍显示未工作 | 先强停管理器再重开；若仍异常，附日志与 `o3shadow_report.txt` 反馈。 |
| 反复 `VERDICT NO_RECLAIM` | 竞争是概率性的；重试（常见 1–6 次），卡住则重启。 |
| `SAFE_ABORT … reboot_required=1` | v3.3.7.4 起（v4.0.0.0–v4.2.0 沿用）的保护行为：载荷已安全中止并抱着僵尸等重启。按 App 提示重启设备后再试，重启前禁止重跑；重启期间可能有一次系统异常重启，属预期。不要用 `O3P_LEGACY_REAP=1` 绕过。 |
| `O1 自定义模块验证: 不通过` | 自定义 `.ko` 缺少必需符号/`CALL26` 调用点，或 vermagic 不是 6.18 系列。可点“仍然尝试”强制加载，但运行时失败会自动卸载 LKM；默认退回内置 tiann 模块更稳。该项 O1 未真机验证。 |
| `COMPANION load rc≠0 errno=…` | status companion 加载失败（多为 vermagic/符号或加载顺序问题）。不影响提权与 KernelSU，但 `hide_self`/`filter_ksu` 不生效；请附 dmesg 与日志反馈。 |
| 选了自适应模式但 fork 与已装管理器不符 | 自适应按已装管理器包名自动选 fork；已装管理器被改名/魔改时用 `O3P_KSU_FORK` 覆盖或切回传统模式。自适应模式 O1 未真机验证。 |
| 网络失效 / 内核 panic | 若用了影子模式，等待自动回退或重启；重启后恢复。仍失败则反馈。 |
| 第二次运行出现 `execve` / `newfstatat` 返回 `-ENOSYS` | 说明 LKM 的 tracepoint 注册没被正确推迟——这是严重缺陷，立即重启并反馈完整日志（不要继续重试）。 |

## 需要反馈什么

开 issue（GitLab 主仓库；历史 GitHub issue #2 / #3 仅作记录），附上：

- **APK 文件名及其 sha256**（`o3root2-v4.2.0.apk` 对应 `a7e9746acd94303e4c98bfa8d6e87630247f0140db8e0b2b66e0b0fa2d5e3f85`）—— 用于锁定
  确切产物；
- 设备代号、完整 `Build.FINGERPRINT`、`uname -r` / 内核行，以及 OS4 构建号
  （`OS4.0.0.x` 还是 `OS4.0.5.0` / `4.0.6.0`）；
- App 版本（`v4.2.0`）、Shizuku 版本与模式（`shell` 还是 root）、KernelSU
  管理器分支与版本（tiann / KernelSU-Next / 旧 SukiSU-Ultra / SukiSU-Nova）以及
  是预装还是 App 代装；O1 传统模式只支持 tiann，自适应模式可加载其它 fork，
  请注明用的模式与 `KSU_FORK chosen=` 行；
- **导出的原始日志文件**（直接附上——摘要不够），包含
  `固件门禁` / `SELINUX_PROFILE` / `COMPANION load` / `KSU_TP_NOP` / `KSU_MODULE LIVE` /
  `O3SHADOW_PREP` / `O3SHADOW_SYM` / `O3SHADOW_LOAD` / `SELWRITE` / `UIDNOW` /
  `O1 内核模块模式` / `O1 自定义模块验证` /
  `ROOTD` 行，以及（如出现）`BAD_OFFSET_REPAIR` / `SAFE_ABORT` 行；
- **`/data/local/tmp/o3shadow_report.txt`**（`adb pull` 取得）与最终
  `getenforce`；
- 结果：走的是影子模式还是回退、尝试次数、取得 root 的耗时、管理器是否自动
  打开并显示工作；
- **同一 boot 内第二次运行**是否仍正常（没有失效的 `execve` / `newfstatat`），
  以及终态 SELinux 与网络是否可用。

请不要把回退路径上缺少 KernelSU 或其管理器当作缺陷上报：宽松内核 / 垫片失败时
回退是设计行为。需要报告的是：门禁选错路径、影子模式本应启用却没启用、
`O3SHADOW_ROLLBACK`、`SELINUX_PROFILE` 选错常量、或未取得 root。

## 回滚

重启。整条链仅当前 boot 有效；不写任何分区，重启也会恢复 SELinux Enforcing、
卸载 KernelSU 与影子表。可选手动清理：

```bash
adb shell 'rm -f /data/local/tmp/o3p* /data/local/tmp/o3ksu_shadow.ko /data/local/tmp/o3selhide.ko /data/local/tmp/o3shadow_report.txt'
```

如果设备 boot loop，使用你惯用的 fastboot / EDL 恢复流程。影子模式会加载
KernelSU LKM 与 kprobe，仍请在可恢复设备上测试。

## 已知风险（运行前必读）

- **影子模式只有一次社区实测**：它改变内核 syscall 分发行为（kprobe 重定向 +
  延后注册 tracepoint）。2026-11-15 在 `jinghu` / `OS4.0.5.0` 上成功跑通一次
  （SELinux 最终 Enforcing、管理器显示 LKM 工作中），但**维护者未独立复验**，
  也没有重启后复测、管理器授权/`su`/模块安装或长时间稳定性数据；仍可能 panic、
  boot loop 或出现 `-ENOSYS` 类异常。必须反馈日志。
- **v4.1.0–v4.2.0 没有新的 O1 真机验证**：v4.1.0 是功能版本（O1 内核模块模式 +
  自定义 `.ko` + companion v4），默认传统模式的 O1 行为与 v4.0.1 相同；新增的
  自适应模式与自定义 `.ko` **均未在 O1 真机验证**；v4.1.1 只改 companion；
  v4.1.2 只修自定义 `.ko` 选择守卫与管理器配对；v4.2.0 的 wacom 链在 O1 当前内核仅为静态标定（无真机运行），旧代 O1 隐藏。
  O1 路径与默认链均未动。载荷仍含 reclaim v2，O1 路径同样会走多轮/pipe 引擎与
  `SAFE_ABORT`。影子模式唯一一次真机成功仍是 v3.3.7.2 时期（2026-11-15）的记录。
- **`SAFE_ABORT` 不等于“失败永远安全”**：v3.3.7.4 起（v4.0.0.0–v4.2.0 沿用）的 reclaim v2 在中止时会抱住
  僵尸直到重启（写 `/data/local/tmp/o3p_safe_abort`），这只是延后风险；若僵尸
  持有进程被杀（手动重启 / OOM / force-stop），init 的 `wait4` 仍可能命中损坏的
  timer 树而 panic。看到 `SAFE_ABORT reason=… reboot_required=1` 后按 App 提示
  重启，不要连续重跑；`O3P_LEGACY_REAP=1` 只能用于调试。
- **新代 O1 只有这一次社区实测**：`selinux_state` 地址来自静态比对，双常量选择
  逻辑也只在这次运行中执行过；第二次冷启动、更多 OTA 版本仍可能暴露其他偏移变化，
  可能 panic 或 boot loop。
- **旧代只有一份社区报告**（`jinghu`，issue #2），且发生在 v3.3.5 时代、只覆盖
  rootd 路径；维护者未独立复验，`dijun` / `violin` 从未运行，v3.3.7.2 起（含
  v3.3.7.4 / v4.0.0.0 / v4.0.1 / v4.1.0 / v4.1.1 / v4.1.2 / v4.2.0）在旧代上也未复测。
- 内置 tiann LKM 是针对 `6.18.32-4k` 构建后重链接到 `6.18.21` 的，ABI 错配风险
  仍在；能加载不代表长期稳定，反馈问题时请注明此点。
- O1 内核的 `posix_cpu_timer_del` 比 yingtian 旧；UAF 时序可能不同，可能需要更多
  重试，也可能失败。
- 在宽松（未验证）的 OS4.0.x 内核上，O1 `selinux_state` 地址是猜的：其他静态
  地址可能已移动，地址错了可能让设备 panic。能用已分析构建时优先用。
- 影子模式加载 KernelSU 后终端是 **Enforcing**，但内核里存在带 root 权限的
  LKM + kprobe；回退模式则终端 **Permissive**（无 KernelSU 重新开启 Enforcing）。
  两种姿态都不适合日常使用，测试完请重启。回退模式下重启前 MAC 全系统关闭。
- **影子模式默认（传统模式）依赖 tiann 分支的 KernelSU 管理器；KernelSU-Next /
  SukiSU（Ultra / Nova）在传统模式下会回退。v4.1.0 的自适应模式可按已装管理器
  选这些 fork，但尚未经 O1 真机验证。SukiSU-Nova 管理器（`com.sukisu.nova`，
  UAPI 6）只与 Nova LKM 配对，且该 LKM 在 v4.1.0 仍未真机验证——O1 上不要用它
  配合影子模式。
- **status companion v4 的边界**：`hide_self` 从 `/proc/modules` 与
  `/sys/module` 隐藏自身，但隐藏仍限 status 层面；`filter_ksu` 只对 app
  uid≥10000 且 buffer 含 `"ksu"` 的 `context`/`access` 写入返回 `EINVAL`，
  其它策略/写路径不覆盖。必须在 KernelSU 之前加载；`hide_self` 卸载不保证
  干净。效果（春秋 8 → 6）是维护者在 `yingtian` / OS4.0.21 上的实测，不是 O1
  结果。
- O1 上没有 KernelSU（回退模式）就意味着没有管理器、没有 `su`、没有 KSU
  allow-list。root 仅来自 `@o3p_rootd`，重启即消失。
