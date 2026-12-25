# NOTICE — 第三方组件声明

> English version: [`NOTICE.en.md`](NOTICE.en.md). 若中英文存在差异，以中文主版为准。

本仓库是安全研究工具。请只在你本人拥有的硬件上运行。仓库内置或构建时依赖的若干
组件属于第三方软件，各有自己的许可证与再分发条件。

> **状态基线（v4.4.4，2026-12-25）**：v4.4.3 新增 HyperOS `OS4.0.100.1` Beta 内核 Wacom-only 候选支持（`o3w` `36,792 B`，`a0cc2e94…`）、升级 companion（`o3selhide.ko` `262,304 B`，`7a98a707…`，新增 `selinux_inode_setxattr` 实时标签规范化与前端可见开关），并因上游 `tiann/KernelSU#4093` 将随包 `tiann/KernelSU` LKM（`375,328 B`）与管理器 APK（`v3.3.1` / `32680`，`13,637,206 B`）回退至稳定版 `v3.3.1`；其余第三方 LKM、O1 垫片与许可证范围均无变化。
> v4.2.0（2026-11-25）新增可选、实验性的 wacom UAF 提权链：随 APK assets 多分发
> `o3w`（本仓库 GPL-2.0 源码构建，源码 `payload/o3w/o3w.c`）、`fixcred.ko` / `fsfix.ko`
> （本仓库自有 GPL-2.0 内核模块）与 `ksu_relink`（本仓库自有重链接工具）；后三者的源码由
> 维护者持有、不在仓库内（非第三方代码）。开关默认关闭（O1 影子模式禁用该开关）；未开启时默认 CVE-2026-98260 链的
> 提权路径、内置第三方组件清单与许可证范围均无变化。
> v4.1.2（2026-11-21）修复 O1 分析内核影子模式下自定义 `.ko` 的选择守卫，并放宽自定义 `.ko`
> 与已装管理器的配对；载荷、companion 与垫片产物同 v4.1.1，不改第三方组件清单与许可证范围。
> v4.1.1（2026-11-18）只更新 status companion（`o3selhide.ko` 224,496 B，对 App uid 的
> `/sys/fs/selinux/access` 响应 `seqno` 改写），不改提权路径、内置第三方组件清单与许可证范围。
> v4.1.0（2026-11-17）起 O1 精确内核影子模式新增传统 / 自适应内核模块模式与自定义 `.ko` 校验
> （`O1LkmValidator`），并在 v4.0.1 引入的 status companion 上升级到 v4（`o3selhide.ko`，
> GPL-2.0，随 APK assets 分发；源码在 `payload/companion/`）。v4.0.0.0 起换液氧配色的新图标与 UI（App 显示名 / 启动器 label 自
> v3.3.7.4 起为 **Oxygen Root**；包名仍 `o3.st.root1`）。

## 研究先例致谢（仅思想借鉴，未内置其代码）

- **V4bel / InfinityCore** —— CVE-2026-98260 研究与公开的 Ubuntu PoC。本项目的
  利用链是针对 6.18.21 的独立重实现，未复制其源码。
- **EAEdward/xiaomi9pmroot**（MIT）—— tracepoint 测 slide、PFN 校验回收、三树一次
  三写实验、`selinux_state-7` 非对齐零写等思路来自该项目；本仓库为重新实现，
  逐项对照与快照日期见 [`docs/tech/PRIOR_ART.md`](docs/tech/PRIOR_ART.md)。
- **CVE-2026-99491（wacom HID UAF 家族）** —— 公开的 wacom use-after-free 研究与
  PoC 项目（`woshigenm/CVE-2026-99491-FANXIAOCHAO`，GPL-2.0-only）。本项目的可选
  wacom 链（v4.2.0，`payload/o3w/`）是针对 `yingtian` 内核的独立实现，未复制其代码；
  对比、移植日志与自研链设计见 [`docs/research/CVE-2026-99491.md`](docs/research/CVE-2026-99491.md)。
- KernelSU / KernelSU-Next / SukiSU-Ultra / SukiSU-Nova —— 见下方各 GPL-3.0 段落。

## KernelSU（GPL-3.0）

- 项目：KernelSU — https://github.com/tiann/KernelSU
- 使用版本：v3.3.1（内核 API 32680）
- 本仓库中源自 KernelSU 发布产物的文件：
  - `payload/lkm/lkm-aarch64-android17-6.18_kernelsu.ko` —— GKI
    `android17-6.18` 的官方预编译 LKM（release 资产，aarch64）。
  - `app/assets/ksu-manager.apk` —— 同一 release 的 KernelSU 管理器 APK。
  - 发布 APK（`release/o3root2-v4.2.0.apk`；历史版本 `release/o3root2-v4.1.2.apk`、
    `release/o3root2-v4.1.1.apk`、`release/o3root2-v4.1.0.apk`、
    `release/o3root2-v4.0.1.apk`、
    `release/o3root2-v4.0.0.0.apk`、`release/o3root2-v3.3.7.4.apk` 与 `release/o3root2-v3.3.7.3.apk`
    （后两者已从 `release/` 移除）、`release/o3root2-v3.3.6.apk`、`release/o3root2-v3.3.5.apk` 与测试构建
    `release/test/o3root2-v3.3.5-o1-test.apk`）
    同时内置管理器 APK 与未修改的官方 LKM；载荷在
    加载时生成*运行时副本*（经 `/proc/kallsyms` 重定位符号）再加载；v3 默认不改 init
    立即数（`O3P_CODEPATCH=1` 可回退旧补丁）。**唯一例外**是 v3.3.7.2 起的 O1
    影子模式（v3.3.7.4 保持，v4.1.0 默认传统模式沿用）：为阻止 LKM 在影子表就绪前注册 `sys_enter`
    tracepoint、并让载荷之后仍能读 `/proc/kallsyms`，载荷会在运行时副本里改写
    两处 `CALL26` 调用——tracepoint 注册调用（`.init.text+0x420`）与 late-load
    `setenforce`（`.init.text+0x148`）——都改成 `mov w0,#0` 并清除该 `CALL26`
    重定位（`R_AARCH64_NONE`）；真实 `sys_call_table` 与仓库内 LKM 文件均不改。v4.1.0 的自适应
    模式可加载 KernelSU-Next / SukiSU Ultra / SukiSU Nova 的 LKM，但同一影子改写要求该 LKM 满足
    `O1LkmValidator` 的符号 / `CALL26` 重定位约定（默认仍用 tiann）。
- 运行时/离线重定位只改写 ELF 符号值（以及 `.init.text` 的一处 `mov` 立即
  数），不修改 KernelSU 源码。KernelSU 本身并未 vendored 到本仓库 —— 如需源码请从上游获取；按
  GPL-3.0 要求，再分发二进制时应一并满足源码提供义务。

## KernelSU-Next（GPL-3.0）

- 项目：KernelSU-Next —— https://github.com/KernelSU-Next/KernelSU-Next
- 使用版本：v3.4.2
- 仓库中来自 KernelSU-Next 发布产物的文件：
  - `payload/lkm/aarch64-next-android17-6.18_kernelsu.ko` —— GKI
    `android17-6.18` 官方预编译 LKM（aarch64，473,552 B）。
- 与上文相同，运行时重定位（仅旧 `O3P_CODEPATCH=1` 路径才加一条 init 立即数
  补丁）只作用于生成的副本；仓库内文件保持未修改。

## SukiSU-Ultra（GPL-3.0）

- 项目：SukiSU-Ultra —— https://github.com/SukiSU-Ultra/SukiSU-Ultra
- 使用版本：v4.2.1-r2（管理器 41068；旧管理器，LKM 已冻结保留）
- 仓库中来自 SukiSU-Ultra 发布产物的文件：
  - `payload/lkm/sukisu-aarch64-android17-6.18.ko` —— GKI `android17-6.18`
    官方预编译 LKM（aarch64，569,752 B）。
- 生成的副本同样做运行时重定位（旧 `O3P_CODEPATCH=1`：init 立即数补丁）。
  SukiSU 在 v3.0.0 更名为 SukiSU-Nova，管理器包名与内核 UAPI 都变了，因此
  **旧 Ultra LKM 只与 `com.sukisu.ultra` 旧管理器配对**；新管理器请用 Nova LKM。

## SukiSU-Nova（GPL-3.0）

- 项目：SukiSU-Nova —— https://github.com/SukiSU-Nova/SukiSU-Nova（由
  SukiSU-Ultra 更名而来）
- 使用版本：v3.0.0（2026-11-15 发布；管理器包名 `com.sukisu.nova`，内核 UAPI 6）
- 仓库中来自 SukiSU-Nova 发布产物的文件：
  - `payload/lkm/sukisu-nova-aarch64-android17-6.18.ko` —— GKI `android17-6.18`
    官方预编译 LKM（aarch64，619,984 B，sha256 `823a82a7…`），v3.3.7.3 起内置，v4.1.0 仍保持。
- 生成的副本同样做运行时重定位（默认不打 init 补丁；旧 `O3P_CODEPATCH=1` 路径
  会对 SukiSU 系 LKM 的 init 立即数打补丁）。Nova LKM 与旧 Ultra LKM 的 UAPI
  版本不同（Nova 为 6），**两者互不兼容，必须与对应管理器配对**；`tools/check_lkm_updates.py`
  只跟踪 SukiSU-Nova 上游，旧 Ultra 有意冻结。

## 本仓库自有的 GPL 内核模块（随 APK assets 分发）

- `payload/shadow/o3ksu_shadow.ko`（GPL-2.0，19,288 B，`payload/shadow/` 源码构建）——
  O1 影子 syscall 表垫片；v3.3.7.2 起随 APK assets 分发。
- `payload/companion/o3selhide.ko`（GPL-2.0，v4.4.3：262,304 B，`7a98a707…`；v4.3.2–v4.4.2 为 256,344 B，`a3989ffc…`；v4.1.1–v4.2.0 为 224,496 B，
  `payload/companion/` 源码构建）—— status companion（status 页伪造 + `hide_self` +
  `filter_ksu` + `access` 响应 `seqno` 改写 + `selinux_inode_setxattr` 标签规范化 + 受门控/可切换 `enable_lsp` 入口处理）；v4.0.1 起随 APK assets 分发（v4.0.1 为
  status-only 版 211,440 B，v4.1.0 为 222,256 B）。
- `payload/o3w/prebuilt/`（v4.2.0 可选 wacom 链，均为本仓库自有、GPL-2.0）：
  - `o3w`（v4.4.4：36,792 B，sha256 `a0cc2e94…`，含 `yingtian` beta `verified=1` 门控与 `policycap` 读取；v4.3.1–v4.4.2 为 34,056 B，`feca62b7…`）—— 链实现，由 `payload/o3w/o3w.c` 构建；
  - `fixcred.ko`（192,960 B，sha256 `f4f34e53…`）—— 在内核上下文把当前进程的
    `cred` / `real_cred` 修到一致；
  - `fsfix.ko`（v4.4.4：192,024 B，sha256 `008d958a…`）—— 还原被临时改写的 `file_systems` 全局与 `selinux_state.policycap[]` 缓存位；
  - `ksu_relink`（11,768 B，sha256 `5e1dffc0…`）—— ELF 重链接 + `finit_module` 工具。
  以上四个资产随 APK assets 分发（`o3w.c` 源码在本仓库内；其余源码由维护者持有）。
  再分发这些二进制时请按 GPL-2.0 满足对应的源码提供义务。
- 上述模块均为本仓库自有代码（`o3w.c` / `o3selhide.c` / `o3ksu_shadow.c` 的源码在仓库内；
  `fixcred` / `fsfix` / `ksu_relink` 的源码由维护者持有、不在仓库内），不包含第三方代码；
  再分发这些二进制时请按 GPL-2.0 满足相应的源码提供义务。

## Shizuku 客户端库（Apache-2.0）

- 项目：Shizuku — https://github.com/RikkaApps/Shizuku-API
- 制品：`dev.rikka.shizuku:api`、`:provider`、`:aidl`、`:shared`（13.1.5），由
  `scripts/fetch-toolchain.sh` 从 Maven Central 拉取。
- 不提交到本仓库；发布 APK（`release/o3root2-v4.2.0.apk`；历史版本
  `release/o3root2-v4.1.2.apk`、`release/o3root2-v4.1.1.apk`、`release/o3root2-v4.1.0.apk`、
  `release/o3root2-v4.0.1.apk`、
  `release/o3root2-v4.0.0.0.apk`、`release/o3root2-v3.3.7.4.apk` 与 `release/o3root2-v3.3.7.3.apk`
  （后两者已从 `release/` 移除）、`release/o3root2-v3.3.6.apk`、`release/o3root2-v3.3.5.apk` 与测试构建
  `release/test/o3root2-v3.3.5-o1-test.apk`）中内嵌了由这些 jar 编译出的类。

## Android SDK（Android SDK License）

- `android.jar`（platform 34）与 build-tools（`aapt2`、`d8`、`zipalign`、
  `apksigner`）由 `scripts/fetch-toolchain.sh` 拉取，不提交到本仓库。

## Python 依赖

- `pyelftools`（public domain / Unlicense）为 `payload/ksu/mksymtab.py` 与
  `payload/ksu/relink_ksu.py` 所需。

## 许可证范围（MIT）

`LICENSE` 只保留标准 MIT 全文，因此许可证扫描器会把它识别为 MIT。
原先附在 LICENSE 末尾的说明移到本节：

- MIT 覆盖本仓库自有代码；内置或构建时拉取的第三方组件各有自己的许可证（见上）。
- 本项目是面向自有设备的安全研究工具；使用它可能因所在司法辖区而违反保修、
  服务条款或当地法律。不提供任何形式的担保。

---

## 免责声明

本仓库仅用于安全研究与教育目的，且只可用于你本人拥有的硬件。本仓库自有代码为
MIT（见 [`LICENSE`](LICENSE)）；软件按“现状”提供，不附带任何明示或默示担保。
作者与贡献者不对设备损坏、数据丢失、保修失效或法律后果承担任何责任；请自行确认
你所在司法辖区与设备/运营商条款下的合规性。完整免责声明见
[`README.md`](README.md#限制与安全边界)。
