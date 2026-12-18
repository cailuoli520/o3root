# v4.4.2 → v4.4.3 简短更新日志

**日期：** 2026-12-18  
**类型：** 新增 HyperOS Beta 内核 Wacom-only 候选支持、伴生隐藏升级与前端开关、内置 KernelSU 回退至稳定版 v3.3.1  
**对比基线：** `v4.4.2` 正式版（tag）→ `v4.4.3`

## 用户可见变化

- **兼容性（Beta 内核 Wacom-only 支持）**：新增对 HyperOS `OS4.0.100.1` Beta 内核（`6.18.21-android17-5-gc3cd730ba182-abogki587179908-4k`）的 Wacom 链支持；因该内核已修复默认 `CVE-2026-98260` 漏洞，应用自动禁用默认链且绝不静默回退，仅在开启「Wacom 实验链（`CVE-2026-99491`）」后运行（`yingtian` beta 已完成本地实测，`lhasa` beta 仍为未真机验证的静态候选）。
- **界面与开关（伴生隐藏用户可见控制）**：选项卡新增「伴生 LSPosed / SELinux 隐藏」开关与诚实说明弹窗，按内核代际独立保存偏好——旧 O3 内核（`g805aa6adea19`）默认开启并支持手动关闭，Beta 内核（`gc3cd730ba182`）默认安全关闭由用户自选，O1 与未知机型保持关闭；右上角角标在 Beta 未开 Wacom 时显示 `v4.4.3 · 仅 99491 链`，状态卡伴生标签统一为「伴生隐藏开/关（默认 / 手动 / 受限）」。
- **伴生隐藏能力升级**：`o3selhide.ko` 升级至 `262,304 B`（`7a98a707…`），新增 `selinux_inode_setxattr` 实时标签规范化（`ksu`/`ksu_file` 始终处理，开启开关后同时处理 `lsposed_file` 与 selinuxfs 探针），在 `yingtian` beta 实测可消除 Duck Build 1200 与 Maple 中的 SELinux / LSPosed 告警（第三方 Zygisk、HMA、无障碍或 ADB 项不在本模块处理范围）。
- **稳定性（内置 KernelSU 回退至 v3.3.1）**：因上游 `tiann/KernelSU#4093`（`v3.3.2` `selinux_hide` 在玄戒平台引发 O1 Panic 与 18 Fold 软重启循环），本版将内置 `tiann/KernelSU` LKM 与管理器 APK 回退至官方 `v3.3.1（32680）`；`KernelSU-Next`、`SukiSU-Nova` 与旧 `SukiSU-Ultra` 保持不变。

## 兼容与边界

- **覆盖安装与管理器降级提醒**：同包名（`o3.st.root1`）、同官方签名（`CN=Ennea O3V2 Patched`），可直接覆盖 `v4.4.2` 并保留偏好；APK `14,698,376 B`，sha256 `603fbf683029048e4d2fca0870bb82fe06e0f2f6d4ac2093fc32cd762177b2b2`。**重要**：若设备此前已安装 `v4.4.2` 附带的 `KernelSU v3.3.2（32767）` 管理器，系统不会自动降级管理器，混配 `v3.3.1` LKM 时虽可提权成功，但管理器顶部会显示红色「需要更新内核」且**无标签页**（无法进入超级用户/模块/设置）；需先卸载 `v3.3.2` 管理器，再通过 Oxygen Root 主按钮安装内置 `v3.3.1（32680）` 管理器即可恢复全部标签页（卸载管理器会清除其本地配置）。
- **核心组件变动**：`libo3p.so` 回归 `v4.4.1` 逐字节基线（`2,137,860 B` / `f164cca6…`，248 项符号表）；`o3selhide.ko` 更新为 `262,304 B`（`7a98a707…`）；`o3w` 更新为 `34,720 B`（`12066516…`，新增 `O3B_PROFILE`）；`o3ksu_shadow.ko`（`19,288 B`）不变。
- **实测与未覆盖边界**：本版在单台 `yingtian` beta（`OS4.0.100.1` / `gc3cd730ba182`）完成 `v4.4.2 → v4.4.3` 覆盖升级、新 UI 与 Wacom + `enable_lsp=1` 提权回归（混配态与纯 `v3.3.1` 管理器均实测，最终 `Enforcing`、boot 未变；`tainted=0x1080` 表明本次开机出现过非致命内核 Oops，但 `dmesg` 早期行已被 `tp_marker` 日志冲出未能捕获原始栈）。`lhasa` beta、旧 O3 内核（`g805aa6adea19`）、`enable_lsp=0` 完整流程与 O1 未在本版另行真机复测。
