# 配置档：O3 稳定版 vs O1 测试版

> English: [`PROFILES.md`](PROFILES.md).

Oxygen Root（v3.3.7.4 起的 App 显示名 / 启动器 label，v4.0.0.0 起配液氧配色新图标与 UI；v4.0.1 起把 status companion 打包进 APK；v4.1.0 起 O1 影子模式支持传统/自适应两种内核模块模式与经校验的自定义 `.ko`；v4.1.1 只更新 status companion（`/sys/fs/selinux/access` 响应 `seqno` 改写）；v4.1.2 修复 O1 自定义 `.ko` 的选择守卫与管理器配对；v4.2.0 新增可选、默认关闭的 wacom UAF 链（仅 O3 profile）；项目名仍是 O3 Root；包名仍 `o3.st.root1`，可覆盖升级）用一个 APK 同时覆盖两条差异很大的流程。这份文档记录它们在哪里分叉、
哪条已经真机验证、以及什么时候**不要**急着拆成独立 flavor 或独立分支。

## 两条配置档

| | O3（`yingtian` / `lhasa`） | O1（`dijun` / `jinghu` / `violin`） |
|---|---|---|
| 门禁 | 精确机型指纹 **且** 精确内核 `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` | O1 代号 + 两代已分析内核之一；同一系列的其他构建走宽松模式 |
| 内核常量 | 单一 `selinux_state` | 双常量，按 `uname().release` 选择（旧 OS4.0.0.x / 新 OS4.0.5.0–4.0.6.0） |
| KernelSU | 内置四种 LKM（KernelSU / KernelSU-Next / 旧 SukiSU-Ultra / SukiSU-Nova），按已装管理器自动选择并加载，管理器自动打开；Nova 只有静态验证 | 影子 syscall 表：改写成 `mov w0,#0` 并清除重定位（`R_AARCH64_NONE`） LKM 的 `sys_enter` 注册，加载 shim，最后注册 handler；失败自动卸载 LKM。v4.1.0 的模块模式：**传统**（默认，tiann + 影子表）/ **自适应**（实验性，按已装管理器选四种 fork 之一） |
| 自定义 `.ko` | 支持（`CustomKo` 校验） | v4.1.0 起支持：影子模式下经 `O1LkmValidator` 校验（pass/warn/fail，fail 可强制尝试），默认仍用内置 tiann；自适应/自定义路径未真机验证 |
| 可选 wacom 链 | v4.2.0 起实验性开关，默认关闭；开启后走 wacom UAF → cred 替换 → `ksu_relink` 加载内置 LKM，与默认 CVE-2026-98260 链互斥；仅 `yingtian` 已真机验证，`lhasa` 未适配 | 不支持：O1 profile 下 App 隐藏该开关 |
| 预期终态 | `uid=0`、`KSU_MODULE LIVE`、Enforcing、网络正常 | 影子：`O3SHADOW_LOAD rc=0` + Enforcing；回退：仅 rootd、Permissive |
| 硬件状态 | `yingtian` 已真机验证（v3.0–v3.2.1，v3.3.4 复验；v3.3.7.4 由维护者在 `OS4.0.21` 上实测 reclaim v2 —— 10 次冷启动 8/10、2 次 `SAFE_ABORT`、无 panic；v4.0.1 复测同为 8/10；v4.1.0 维护者实测 companion 使春秋 check-Eros 8 → 6，单设备结果） | 旧代 rootd：社区实测一次（issue #2）；影子模式：2026-11-15 社区实测一次成功（维护者未复验）；v4.1.0 的自适应模式与自定义 `.ko` 未在 O1 真机验证 |
| 代码 | v3.3 之后基本未动；v3.3.7.4 改 App UI 与 reclaim v2（`payload/o3p.c` 的页回收 / `SAFE_ABORT`）；v4.0.0.0 只改图标/UI 主题与版本号；v4.0.1 新增 companion 暂存与 `finit_module` 加载；v4.1.0 新增 `O1LkmValidator`、`O1Warning`、模块模式 UI 与 companion v4；v4.1.1 只改 companion；v4.1.2 修 `pickKo()` 守卫与管理器配对；v4.2.0 新增 `WacomWarning`、`PayloadRunner.setWacom()` 与 `payload/o3w/` | payload `o3_shadow_*()`、`payload/shadow/`、`payload/companion/`、App 的 O1 门禁与影子 UI（`Main` 的 `updateO1ModeView()` / `onO1ModeClicked()`） |

## 四条路径与标记

1. **O3 稳定路径**：门禁通过 → 正常 payload → `KSU_MODULE LIVE` → 管理器。v3.3.7.4
   起中途可能出现 `BAD_OFFSET_REPAIR … -> pipe coverage`（自动切 pipe 引擎继续）或
   `SAFE_ABORT reason=… zombie=1 reboot_required=1`（安全中止，须重启设备后再试）。
2. **O1 影子路径**：已分析内核：`KSU_TP_NOP n=1` → `KSU_MODULE LIVE` →
   `O3SHADOW_PREP got=6` → `O3SHADOW_SYM got=5` → `O3SHADOW_LOAD rc=0` → 管理器。
   v4.0.1 起加载 KernelSU 之前多一行 companion（v4.1.1 起为 224,496 B，v4.1.2/v4.2.0 不变；`COMPANION load
   rc=0 errno=0 param=min_uid=10000`），并使用 `O1 内核模块模式: 传统…` / `自适应…` 行；自定义
   `.ko` 时另有 `O1 自定义模块验证: 通过/警告/不通过`。
3. **O1 回退（rootd）**：宽松系列、垫片资产缺失或 `O3SHADOW_ROLLBACK`：stage 0/1
   仍执行，`@o3p_rootd` 提供 root，无管理器，终态 Permissive。
4. **拒绝**：其余机型/内核，固件门禁直接拦下。

## 版本与发布策略

- **只发一个稳定 APK**（当前 `v4.2.0`，versionCode 40200；上一版 `v4.1.2` 为 versionCode 40102），四条路径自动判定，用户不需要选。
- O1 的状态按路径分别写在 `README.md`、`docs/TESTING_O1.md` 和发布帖的支持表里；
  O1 影子模式目前只有一次社区实测（2026-11-15，`jinghu` / OS4.0.5.0，维护者未复验），
  不要把它描述成维护者验证或广泛验证。v4.1.0 的 O1 改动（传统/自适应模块模式、经
  `O1LkmValidator` 的自定义 `.ko`）尚未经 O1 真机验证，默认仍是自 v3.3.7.2 起未变的
  传统模式（v4.1.1 未改 O1 路径；v4.1.2 只修自定义 `.ko` 选择守卫与管理器配对，仍未 O1 真机验证）；O1 上不出现 v4.2.0 的 wacom 开关（该链仅 O3），默认链行为不变；支持矩阵与风险面不变（O1 影子模式与两代常量逻辑未改，仍只有 `jinghu`
  一次社区实测，维护者未独立复验）。companion 的 8 → 6（v4.1.0）与修复前 7 → 6（v4.1.1，
  与干净启动基线一致）都只是维护者单设备实测，不是通用反检测保证。
- 功能分支（`o1-ksu-shadow`、`o1-shadow-integration`）合入 `main` 并打 tag 后删除；
  只保留 tag。
- 只有测试者需要额外日志/隐藏控制台时才做 O1 专用测试包：`BETA=1 BETA_VERSION=…-o1-test
  BETA_CODE=…`，它永远不是稳定产物。

## 什么时候拆

- **现在不拆**：漏洞链、cred 替换、rootd、管理器安装、文档都是共享的；影子路径还没
  真机验证，拆开只会把“未验证”复制成两份维护成本。
- **O1 影子真机通过后**：同一 commit 出两个 flavor（`FLAVOR=o3` / `FLAVOR=o1`），
  O3 包不再携带影子代码与垫片资产；同签名、不同 versionCode。
- **只有 O1 用户量真正起来后**：再考虑独立产品/仓库，共享 exploit core；在那之前不要
  分叉仓库。

## 相关文件

- App 策略：`app/src/o3/st/root1/O1Profile.java`（代号、已分析内核、系列规则）+
  `Main.java` 状态机 + `O1LkmValidator.java`（O1 自定义 `.ko` 校验）+ `O1Warning.java`。
- payload 策略：`payload/o3p.c` 的 `selinux_state_static()`、`o3_shadow_*()`。
- 垫片：`payload/shadow/o3ksu_shadow.c`、`docs/O1_KERNELSU_SHADOW.md`。
- companion：`payload/companion/o3selhide.c`（`hide_self` / `filter_ksu`），随 APK
  `assets` 分发，载荷在 KSU 之前加载。
- wacom 链（v4.2.0 可选，仅 O3）：`payload/o3w/o3w.c` + 预编译
  `payload/o3w/prebuilt/`（o3w / fixcred.ko / fsfix.ko / ksu_relink）；
  `payload/o3p.c` 的 `wacom_chain()`；App 侧 `WacomWarning.java` 与 `Main.java` 的
  wacom 开关。
- 测试者指南：`docs/TESTING_O1.md`。
