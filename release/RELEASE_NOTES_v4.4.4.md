# Oxygen Root v4.4.4

**发布日期：** 2026-12-25  
**包名：** `o3.st.root1`  
**版本：** 4.4.4 / versionCode 40404

## 本版重点

- **修复 Wacom 链下 AVF Linux 终端 `vsock` 创建失败（`-13 Permission denied`）**：
  - 根因定位：`payload/o3w/o3w.c` 临时清零 `selinux_state.enforcing`（`+0x0`）时，8 字节写入附带清零相邻缓存字段 `selinux_state.policycap[0..4]`（`+0x2..+0x6`，包含 `network_peer_controls`、`open_perms` 与负责把 `AF_VSOCK` 映射到 `vsock_socket` 类的 `extended_socket_class`）；而 KernelSU 仅恢复 `enforcing=1`，导致新创建的 `AF_VSOCK` 回退成通用 `socket` 类，已运行的虚拟机不受影响，但停止后无法再次启动（`virtualizationservice` 与 `virtmgr` 均报 `-13 Permission denied`）。
  - 根治方案：`o3w`（`36,792 B`，sha256 `a0cc2e94aeaa3818e98b65ddb1bd150a644f225b09d8eee172af2061ecc9a952`）在调用 `fsfix.ko` 前直接读取 14 项 `/sys/fs/selinux/policy_capabilities/*`（内核读取未受影响的 `policydb.policycaps` 位图），生成 `polcap_valid`/`polcap_mask` 位掩码连同 `sel_addr` 传给升级后的 `fsfix.ko`（`192,024 B`，sha256 `008d958a4b9409e5452fed8ee295f354e7c75133e33465558e0cf95d68c6b177`），以零 kCFI 风险、不硬编码的方式把 `selinux_state.policycap[0..13]` 完整同步写回，并输出 `POLCAP_RESTORE` 日志。
  - `Main.java` 日志白名单同步放行 `POLCAP_RESTORE` 与 `FS_RESTORE`，便于在应用内直接核验恢复状态。
- **`yingtian` Beta（`OS4.0.100.1` / `gc3cd730ba182`）Wacom 链转正为主链，`lhasa` Beta 隔离为未验证候选**：
  - `payload/o3w/o3w.c` 新增 `ro.product.device` 机型门控：在 Beta 内核下仅 `yingtian` 自动晋升为 `O3-beta-gc3cd730ba182-yingtian-wacom`（`verified=1`，无需导出 `O3W_ALLOW_UNVERIFIED=1`），`lhasa` 及其他机型保持 `O3-beta-gc3cd730ba182-wacom-static`（`verified=0`，仍须显式 opt-in）；`m3sh` 调用改用 `log_file=0`，避免截断已有 `o3w.log`。
  - App 前端（`KernelPolicy`、`DeviceNames`、`WacomWarning`、`PayloadRunner`、`Main`）同步将 `yingtian` beta 转正为默认启用的 Wacom 主链（右上角角标显示 `v4.4.4 · 99491 主链`，禁止关闭或回退已修复的 `CVE-2026-98260` 默认链），`lhasa` beta 保持独立偏好键与未验证候选确认弹窗。
- **沿用组件与兼容说明**：
  - 内置 `tiann/KernelSU` 仍为稳定的 `v3.3.1（32680）`；`libo3p.so`、`ksu-manager.apk`、`o3selhide.ko`、`ksu_relink` 与 `o3ksu_shadow.ko` 均与 `v4.4.3` 逐字节一致。

## 从 v4.4.3 覆盖升级说明

- `v4.4.4` 延续相同包名（`o3.st.root1`）与官方证书（`CN=Ennea O3V2 Patched`），可直接原地覆盖升级 `v4.4.3`（及 `v4.3.2`–`v4.4.2`），保留 `firstInstallTime` 与既有开关偏好（如 `enable_lsp=1`）。
- 若设备此前仍停留于 `v4.4.2` 附带的 `KernelSU v3.3.2（32767）` 管理器，仍需先卸载旧管理器再通过本应用安装内置 `v3.3.1（32680）` 管理器（避免红条「需要更新内核」与无标签页）。

## 产物

- `release/o3root2-v4.4.4.apk` — `14,702,472 B`  
  sha256 `c99d215a64fd0c4ee344192b9e8758204b7c214f248c0a8eb8091a4c46ada58b`
- `release/SHA256SUMS.txt` 已收录该 APK；简短更新日志见 `release/SHORT_CHANGELOG_v4.4.4.md`
- 发布证书：`CN=Ennea O3V2 Patched`  
  证书 SHA-256 `454260ca9c4d6b5b5b457acff29344c29f4ca559c594860347e861c6f1c09953`
- 包内核心原生与模块资产：
  - `lib/arm64-v8a/libo3p.so`：`2,137,860 B`，sha256 `f164cca6d2cffd5cae961318042c6f4c292fee15f7a29178997a7c5cca45ec15`（同 `v4.4.3`）
  - `assets/ksu-manager.apk`：`13,637,206 B`，sha256 `b4a059ace71de2fa65cc7f12b1c58d55fc23ab25e057ee4230ce779742abe450`（KernelSU `v3.3.1 / 32680`，同 `v4.4.3`）
  - `assets/o3selhide.ko`：`262,304 B`，sha256 `7a98a70737ee7270ab9dd39d65e3e26964e7f1b0e6a4850706c99f3fa1a0a543`（同 `v4.4.3`）
  - `assets/o3w`：`36,792 B`，sha256 `a0cc2e94aeaa3818e98b65ddb1bd150a644f225b09d8eee172af2061ecc9a952`（**本版更新**）
  - `assets/fsfix.ko`：`192,024 B`，sha256 `008d958a4b9409e5452fed8ee295f354e7c75133e33465558e0cf95d68c6b177`（**本版更新**）
  - `assets/ksu_relink`：`11,768 B`，sha256 `5e1dffc0aa4e5f3c0241ae31f865cc05235a4af692cbd0bf70231661fd4fd0fe`（同 `v4.4.3`）
  - `assets/o3ksu_shadow.ko`：`19,288 B`，sha256 `1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50`（同 `v4.4.3`）

## 真机验证（单台 `yingtian` beta，OS4.0.100.1 / `gc3cd730ba182`）

- **主机测试与构建校验**：`KernelPolicyTest` 29/29 PASS、`PayloadRunnerGateTest` PASS、`WacomPromotionPolicyTest` 15/15 PASS；`VERIFY_BETA=1` + 官方签名 + NDK r28c API 28 全项 `scripts/verify.sh` 校验通过（stable `4.4.4 / 40404` 无 `ConsoleActivity`，beta `4.4.4-o1-test / 40405` 含 `ConsoleActivity`；`o3w` 经 NDK r28c API 35 重编，`fsfix.ko` 经 DDK `android17-6.18` 重编且 5 项参数完整）。
- **官方原位覆盖升级**：同签名覆盖安装成功，`firstInstallTime=2026-12-18 23:00:56` 与 `enable_lsp=1` 偏好保留，最终 `v4.4.4` APK（`40404`）设备内 `base.apk` 回读哈希与 `release/o3root2-v4.4.4.apk` 逐字节一致（`c99d215a…da58b`）。
- **冷重启 Wacom 主链端到端验证（boot `371efe01-…`，无 `O3W_ALLOW_UNVERIFIED`）**：
  - UI 显示 `v4.4.4` 同源候选文案（`99491 主链`、`CVE-2026-99491 · Wacom 主链`、`伴生隐藏开（手动）`）；
  - `o3w.log` 记录 `O3W_PROFILE name=O3-beta-gc3cd730ba182-yingtian-wacom device=yingtian is_o1=0 verified=1`、`POLCAP_RESTORE valid=0x3fff mask=0x3a27 sel=0xffffffd300369630`、`fsfix child status=256`、`FS_RESTORE OK`、`COMPANION_PARAM=min_uid=10000 enable_lsp=1`、`COMPANION_MODULE_LIVE=1`；
  - `/proc/modules` 含 `kernelsu`，`SukiSU Nova` 显示「工作中 / 强制执行」，`getenforce=Enforcing`，`boot_id` 未变。
- **AVF Linux 终端回归（全程 `Enforcing`）**：
  - **第 1 次启动**：`virtmgr_zation.terminal`、`virtualizationservice`、`crosvm_debian`（约 1.43 GB RSS）正常拉起，进入 `droid@debian: ~`，`logcat` 中 `-13 (Permission denied)` / `vsock` / `tombstone` 错误均为 **0**；
  - **强制停止 + 第 2 次启动**：`am force-stop com.android.virtualization.terminal` 后 2 秒相关进程退出；重新启动后新进程再次拉起 `crosvm_debian`（约 1.40 GB RSS）并进入 `droid@debian: ~`，`-13` 错误仍为 **0**。
- **观察边界如实记录**：本次测试中 `adb shell`（`uid=2000`）未在 `SukiSU Nova` 中授 `su`，`dmesg` 返回 `klogctl: Permission denied`，因此未直接捕获内核态 `o3fsfix: policycap restored count=14 ...` 行文本。

## 已知边界

- 本版真机回归仅覆盖单台 `yingtian` beta（`OS4.0.100.1` / `gc3cd730ba182`）；**`lhasa` beta** 仍保持 `verified=0` 静态候选（尚未由维护者独立真机验证）。
- **旧 O3 内核（`g805aa6adea19`）**、**`enable_lsp=0` 完整流程** 与 **O1** 未在 `v4.4.4` 上另行真机复测（`o3w` 与 `fsfix.ko` 的 `policycap` 恢复对旧 O3 同样适用）。
- 默认链既有 `NO_RECLAIM` / `SAFE_ABORT` 失败路径与 Shizuku 手动启动/解锁要求不变。

## 安全说明

本项目是面向自有设备的本地提权研究工具。仅在您拥有或获授权测试的设备上使用。默认链与 Wacom 链均为一次性 per-boot root，不写分区；重启即清除临时内核状态。请阅读 `docs/guides/SECURITY.md` 与 `README.md` 中的限制。
