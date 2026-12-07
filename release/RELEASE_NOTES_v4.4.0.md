# Oxygen Root v4.4.0

**发布日期：** 2026-12-08  
**包名：** `o3.st.root1`  
**版本：** 4.4.0 / versionCode 40400

## 本版重点

- **进程级运行状态**：新增 `PayloadCoordinator`，由进程持有 `RunStatus`、日志、写盘线程和运行标志。Activity 退出或重建只解绑/重绑 UI，不取消正在跑的 payload；重开 App 会回放状态与日志。
- **资产与日志整理**：新增 `AssetStore`，6 个固定资产逐个 `open()` 探测，不再依赖 `AssetManager.list("")`；新增 `LogStore`/`LogWriter`，日志批量写盘、2 MiB 上限；新增 `CustomKoStore`，自定义 `.ko` 的持久化独立出来。
- **状态模型收口**：`RunStatus` 统一 5 行状态卡与 warning owner/priority；`COMPANION_PARAM`/`COMPANION_MODULE_LIVE` 和 Wacom 的 `selinux enforce=0` 能在运行中正确显示；`SAFE_ABORT`、已加载 KSU、O1 影子表等终态处理补全。
- **横屏双栏与安全区**：横屏且 `screenWidthDp >= 720` 时左侧约 40% 放标题/状态/按钮/配置，右侧 60% 放全高日志；平板竖屏保持单列。root 使用 `WindowInsets`（system bars + cutout），日志与配置次级操作 48dp 触控高度。
- **诊断与支持**：单文件诊断包合并内存日志、完整 `run.log`、`o3w.log` 与 `o3shadow_report.txt`；导出缓存明确标注上限；“打开 Shizuku”入口和连接后提示收口。

## 产物

- `release/o3root2-v4.4.0.apk` — 14,686,088 B  
  sha256 `F582317A4302FBD023988110DA6B53025EBBAF795177BC969D72F69E37782A9A`
- `release/SHA256SUMS.txt` 已收录该 APK
- 发布证书：CN=Ennea O3V2 Patched  
  证书 SHA-256 `454260ca9c4d6b5b5b457acff29344c29f4ca559c594860347e861c6f1c09953`（与 v4.3.2/v4.3.3 相同）
- 本版未改 `assets/o3selhide.ko`、`assets/o3w`、`lib/arm64-v8a/libo3p.so` 与 payload；companion 仍为 256,344 B / `a3989ffc…ff40`。

## 官方 RC 真机验证（单台 yingtian）

- 冷启动 boot `3ed72bed-747a-40d5-aaa8-2e0d63452cf8`，KSU=0、Enforcing；RC 默认链跑通：`UID 0`、`COMPANION load rc=0 errno=0 param=min_uid=10000 enable_lsp=1`、`KSU_MODULE LIVE`、`payload exit=0`，最终 `Enforcing`，管理器正常打开。
- 官方 RC 已安装，设备内 `base.apk` hash 与发布文件一致；横屏双栏、竖屏单列和安全区截图通过。
- v4.3.3 → 4.4.0 覆盖安装验证：安装官方 v4.3.3、开启 Wacom、再 `adb install --no-incremental -r` 4.4.0 RC；`versionCode=40400`、`firstInstallTime` 保留、Wacom 开关继承成功。直接降级到 v4.3.3 会被系统 `INSTALL_FAILED_VERSION_DOWNGRADE` 拒绝，属预期版本约束。

## 已知边界

- 本版只改 App 运行/状态/日志/UI 层；companion、o3w、payload 未改，因此没有新的 Duck/Maple/春秋数据，检测器结论继续沿用同一 companion 的 v4.3.2/v4.3.3 证据。
- 单台 `yingtian`、单次官方 RC 冷启动 E2E；`lhasa` 仍只有同内核静态证据，O1 与未知内核保持关闭。
- Shizuku shell 服务、设备解锁仍由用户手动完成；本版不引入 ForegroundService，进程被系统杀死后运行状态会丢失。
- `rootd` 在 Wacom 链不常驻；诊断包中的 ROOTD 记录来自默认链运行。

## 安全说明

本项目是面向自有设备的本地提权研究工具。仅在您拥有或获授权测试的设备上使用。Wacom 链为一次性 per-boot root，不持久化；重启会清除临时内核状态。请阅读 `docs/SECURITY.md` 与 `README.md` 中的限制。