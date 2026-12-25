# v4.4.3 → v4.4.4 简短更新日志

**日期：** 2026-12-25  
**类型：** 修复 Wacom 链下 AVF Linux 终端 `vsock` 失败；`yingtian` beta Wacom 链转正为主链  
**对比基线：** `v4.4.3` 正式版（tag）→ `v4.4.4`

## 用户可见变化

- **兼容性（修复 AVF Linux 终端无法重开）**：修复 Wacom 链临时切宽容时误清零 `selinux_state.policycap[]` 缓存位（含 `extended_socket_class`）导致 `Enforcing` 下新建 `AF_VSOCK` 报 `-13 (Permission denied)` 的问题；现由 `fsfix.ko` 在恢复 `file_systems` 时按 `/sys/fs/selinux/policy_capabilities/*` 真实位图同步写回全部 14 项缓存位，并输出 `POLCAP_RESTORE` 日志。
- **兼容性与界面（`yingtian` beta Wacom 转正）**：`yingtian` beta（`OS4.0.100.1` / `gc3cd730ba182`）的 Wacom 链（`CVE-2026-99491`）晋升为默认启用的主链（右上角角标显示 `v4.4.4 · 99491 主链`，取消无意义的关闭开关，仍禁止回退默认链）；`o3w` 内置 `ro.product.device` 机型门控，仅 `yingtian` 置 `verified=1`。
- **安全性与边界隔离（`lhasa` beta 保持候选）**：同内核 `lhasa` beta 仍隔离为 `verified=0` 静态候选，保留独立开关与显式确认提示，需用户手动开启。
- **日志可见性**：应用内日志白名单同步放行 `POLCAP_RESTORE` 与 `FS_RESTORE` 关键行，方便直接核验恢复结果。

## 兼容与边界

- **覆盖安装**：同包名（`o3.st.root1`）、同官方签名（`CN=Ennea O3V2 Patched`），可直接覆盖 `v4.4.3` 并保留既有偏好（APK `14,702,472 B`，sha256 `c99d215a64fd0c4ee344192b9e8758204b7c214f248c0a8eb8091a4c46ada58b`）；若仍保留 `v4.4.2` 的 `KernelSU v3.3.2` 管理器，仍需先卸载再装内置 `v3.3.1`。
- **核心组件变动**：仅更新 `o3w`（`36,792 B` / `a0cc2e94…`）与 `fsfix.ko`（`192,024 B` / `008d958a…`）；`libo3p.so`（`f164cca6…`）、`o3selhide.ko`（`7a98a707…`）、`ksu-manager.apk`（`b4a059ac…`）、`ksu_relink`（`5e1dffc0…`）与 `o3ksu_shadow.ko`（`1acab527…`）均与 `v4.4.3` 逐字节一致。
- **实测与未覆盖边界**：单台 `yingtian` beta（`OS4.0.100.1` / `gc3cd730ba182`）已完成覆盖升级、冷重启主链提权与 `Enforcing` 下 AVF Linux 终端启动 → 强停 → 再启动回归（均进入 `droid@debian: ~`、`errors_13=0`；因 `adb shell` 未授 `su`，`dmesg` 中 `o3fsfix:` 行未直接捕获）。`lhasa` beta、旧 O3 内核（`g805aa6adea19`）、`enable_lsp=0` 完整流程与 O1 未在本版另行复测。
