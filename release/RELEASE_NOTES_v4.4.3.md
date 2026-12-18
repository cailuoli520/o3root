# Oxygen Root v4.4.3

**发布日期：** 2026-12-18  
**包名：** `o3.st.root1`  
**版本：** 4.4.3 / versionCode 40403

## 本版重点

- **HyperOS Beta 内核（`gc3cd730ba182`）Wacom-only 候选支持**：
  - 新增 `KernelPolicy` 联合内核/链路门禁，支持 HyperOS `OS4.0.100.1` Beta 内核（`6.18.21-android17-5-gc3cd730ba182-abogki587179908-4k`）；
  - 因该内核已合入上游 POSIX timer 修复（`acb03d388181`），默认 `CVE-2026-98260` 链自动禁用且阻止任何回退，仅在开启「Wacom 实验链（`CVE-2026-99491`）」后经新增的 `O3B_PROFILE`（`o3w` `34,720 B`，`verified=0`，由 App 显式传入 `O3W_ALLOW_UNVERIFIED=1`）执行；
  - 右上角角标、固件门禁提示、选项副标题与适配范围弹窗统一区分 `yingtian` beta（已本地实测、仍为实验候选且注明已知非致命 cred 窗口 Oops）与 `lhasa` beta（同内核静态候选，未真机验证）。
- **伴生隐藏模块升级 + 用户可见「伴生 LSPosed / SELinux 隐藏」开关**：
  - `payload/companion/o3selhide.ko` 升级至 `262,304 B`（sha256 `7a98a70737ee7270ab9dd39d65e3e26964e7f1b0e6a4850706c99f3fa1a0a543`），新增 `selinux_inode_setxattr` kretprobe 规范化 Netlink 实时策略标签探测：`ksu`/`ksu_file` 始终处理，开启 `enable_lsp=1` 时同时处理 `lsposed_file` 与 selinuxfs / LSPosed 探针；在 `yingtian` beta 实测可消除 Duck Build 1200 与 Maple 中的 SELinux / LSPosed 告警（第三方 Zygisk、HMA、无障碍或 ADB 项不在伴生模块处理范围）；
  - App 选项卡新增「伴生 LSPosed / SELinux 隐藏」开关与诚实边界确认弹窗（`CompanionPolicy` + `CompanionWarning`），按内核代际独立持久化偏好：旧 O3 内核（`g805aa6adea19`）保持默认开启并允许手动关闭，Beta 内核（`gc3cd730ba182`）默认安全关闭由用户手动决定，O1 与未知机型/内核固定 `enable_lsp=0`；状态卡伴生标签统一为「伴生隐藏开/关（默认 / 手动 / 受限）」。
- **内置 `tiann/KernelSU` 回退至官方 `v3.3.1（32680）`**：
  - 针对上游 `tiann/KernelSU#4093`（`v3.3.2` 的 `selinux_hide` 在玄戒 6.18.21 平台引发 O1 Panic 及 Xiaomi 18 Fold 软重启循环，截至发布日修复 PR `#4094` 尚未合入正式版），本版将内置 `tiann` LKM 与管理器 APK 精确回退至 `v3.3.1`：
    - `payload/lkm/lkm-aarch64-android17-6.18_kernelsu.ko`：`375,328 B`，sha256 `d848bcbeb3f4daffeea4b2ad2d70aac8f79211ce9f15f200dd87c7b8d68ebe30`（225 UNDEF，O1 `O1LkmValidator` 全项静态通过）；
    - `app/assets/ksu-manager.apk`：`13,637,206 B`，sha256 `b4a059ace71de2fa65cc7f12b1c58d55fc23ab25e057ee4230ce779742abe450`（`v3.3.1 / 32680`）；
    - `payload/ksu/ksu_symtab.h` 回归 **248 项**（`libo3p.so` 用 NDK r28c API 28 重编逐字节复现 `v4.4.1`）；`KernelSU-Next v3.4.2`、`SukiSU-Nova v3.0.0` 与旧 `SukiSU-Ultra v4.2.1-r2` 保持不变。

## 从 v4.4.2 覆盖升级的重要提示（KernelSU 管理器版本混配）

- `v4.4.3` 延续相同包名（`o3.st.root1`）与官方证书，可直接原地覆盖安装 `v4.4.2` 并保留 Wacom 等偏好。
- **管理器版本注意**：若您的设备此前安装了 `v4.4.2` 附带的 `KernelSU v3.3.2（32767）` 管理器，Android 不会在覆盖安装 Oxygen Root 时自动降级管理器。实测 `v3.3.2（32767）` 管理器与本版内置 `v3.3.1（32680）` LKM 混配时，虽可完成提权并在首页显示「工作中 [越狱模式] / 32680-5」，但顶部会出现红色 **`需要更新内核`** 提示且**没有标签页**（无法进入超级用户、模块或设置页）。
- **处理方式**：卸载设备上的 `v3.3.2` 管理器后，通过 Oxygen Root 主按钮安装内置 `v3.3.1（32680）` 管理器，全部标签页（主页 / 超级用户 / 模块 / 设置）即可恢复正常（注意：卸载管理器会清空其本地授权记录，请提前记下需要的配置；安装后若顶部提示有 `32767` 更新，在 `#4094` 正式修复发布前请勿升级）。

## 产物

- `release/o3root2-v4.4.3.apk` — `14,698,376 B`  
  sha256 `603fbf683029048e4d2fca0870bb82fe06e0f2f6d4ac2093fc32cd762177b2b2`
- `release/SHA256SUMS.txt` 已收录该 APK；简短更新日志见 `release/SHORT_CHANGELOG_v4.4.3.md`
- 发布证书：`CN=Ennea O3V2 Patched`  
  证书 SHA-256 `454260ca9c4d6b5b5b457acff29344c29f4ca559c594860347e861c6f1c09953`（与 v4.3.2–v4.4.2 相同，可直接覆盖升级）
- 包内核心原生与模块资产：
  - `lib/arm64-v8a/libo3p.so`：`2,137,860 B`，sha256 `f164cca6d2cffd5cae961318042c6f4c292fee15f7a29178997a7c5cca45ec15`（与 v4.4.1 逐字节一致）
  - `assets/ksu-manager.apk`：`13,637,206 B`，sha256 `b4a059ace71de2fa65cc7f12b1c58d55fc23ab25e057ee4230ce779742abe450`（KernelSU `v3.3.1 / 32680`）
  - `assets/o3selhide.ko`：`262,304 B`，sha256 `7a98a70737ee7270ab9dd39d65e3e26964e7f1b0e6a4850706c99f3fa1a0a543`
  - `assets/o3w`：`34,720 B`，sha256 `1206651648f8396924021d1862d58928138ead5c6175bdc0eb5eeb36a84da2d6`
  - `assets/o3ksu_shadow.ko`：`19,288 B`，sha256 `1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50`（未变）

## 真机验证（单台 `yingtian` beta，OS4.0.100.1 / `gc3cd730ba182`）

- **构建与静态校验**：`VERIFY_BETA=1` + 官方发布证书 + NDK r28c API 28 全项 `scripts/verify.sh` 返回 `verify: OK`（stable `4.4.3 / 40403` 无 `ConsoleActivity`，beta `4.4.3-o1-test / 40404` 通过）；主机 `KernelPolicyTest` 29/29 PASS、`PayloadRunnerGateTest` PASS。
- **官方覆盖升级（`v4.4.2 → v4.4.3`）**：先装官方 `v4.4.2`（在 beta 内核正确 fail-closed 拦截）并开启 Wacom，再 `adb install --no-incremental -r release/o3root2-v4.4.3.apk` 成功，`versionCode=40403`、`firstInstallTime` 与 Wacom 偏好保留，设备内 `base.apk` sha256 与 `release/o3root2-v4.4.3.apk` 逐字节一致。
- **新 UI 与门禁核对**：Wacom 关闭时角标为 `v4.4.3 · 仅 99491 链`、默认链禁用且主按钮禁用；开启 Wacom 后角标为 `v4.4.3 · 99491 实验`、`yingtian` beta 文案与适配范围弹窗准确区分已本地实测与 `lhasa` beta 未真机验证；伴生开关默认 OFF、确认弹窗与 ON 状态文案核对通过。
- **Wacom + `enable_lsp=1` 端到端与管理器对照（clean boot `89e4a4bf…`）**：
  - 提权约 55s 完成：`COMPANION_PARAM=min_uid=10000 enable_lsp=1`、`COMPANION_MODULE_LIVE=1`、`KSU_BLOB v2 tag=1 len=375328`、`FS_RESTORE OK`、`RELINK found=225 missing=0`、`FINIT rc=0`、`KSU_MODULE_LIVE=1`、`WACOM_CHAIN rc=0`、`WACOM_KSU_LIVE=1`、`payload exit=0`，最终 `Enforcing`、`boot_id` 未变；
  - 实测 **`v3.3.2 (32767-7)` 管理器 + `v3.3.1 (32680-5)` LKM 混配态**：确认顶部显示红条「需要更新内核」且无标签页（只读首页卡片）；
  - 卸载旧管理器并通过 Oxygen Root 内置安装器装入 **`v3.3.1 (32680)` 管理器** 后，主页 / 超级用户 / 模块 / 设置全部标签页恢复正常；
  - **`dmesg` 与 taint 如实记录**：该次开机 `/proc/sys/kernel/tainted = 4224 (0x1080 = OOT_MODULE + DIE)`，表明本次 boot 发生过一次非致命内核 Oops（无 panic、未重启、最终 Enforcing/KSU 正常）；因读取 `dmesg` 时早期内核日志已被 `KernelSU: tp_marker: unmark process` 冲出 ring buffer（保留窗口 146–558 s 内无 `Oops`/`panic`/`WARNING`/`avc: denied`），本次实跑未捕获早期 Oops 原始栈，推断与已知 Wacom cred 窗口 Oops 同源但不作超出日志证据的断言。
- **检测器依据**：同一 `o3selhide.ko`（`262,304 B` / `7a98a707…`）二进制在 `yingtian` beta 的预发实测中已消除 Duck Build 1200 的 SELinux Socket DANGER（SELinux / LSPosed CLEAR）与 Maple 中的 SELinux 告警（「KernelSU 内核与 SELinux 标记」通过）；春秋的 `Zygisk Detected` 与无障碍/HMA/ADB 项属第三方环境，不在伴生模块处理范围。

## 已知边界

- 本版真机回归仅覆盖单台 `yingtian` beta（`OS4.0.100.1` / `gc3cd730ba182`）的 Wacom + `enable_lsp=1` 路径；**`lhasa` beta** 仍为未真机验证的静态候选，**旧 O3 内核（`g805aa6adea19`）**、**`enable_lsp=0` 完整流程** 与 **O1** 未在 `v4.4.3` 上另行真机复测（`libo3p.so` 与已验证 `v4.4.1` 逐字节一致，但伴生模块已更新为 `262,304 B`）。
- 默认链既有 `NO_RECLAIM` / `SAFE_ABORT` 失败路径（历史成功率 8/10，失败后需按提示重启重试）与 Wacom 链 `O3B_PROFILE.verified=0` 已知非致命 cred 窗口 Oops 边界不变。
- Shizuku shell 服务与设备解锁仍需用户手动操作；本版不引入 ForegroundService。

## 安全说明

本项目是面向自有设备的本地提权研究工具。仅在您拥有或获授权测试的设备上使用。默认链与 Wacom 链均为一次性 per-boot root，不写分区；重启即清除临时内核状态。请阅读 `docs/guides/SECURITY.md` 与 `README.md` 中的限制。
