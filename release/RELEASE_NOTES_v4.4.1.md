# Oxygen Root v4.4.1

**发布日期：** 2026-12-09  
**包名：** `o3.st.root1`  
**版本：** 4.4.1 / versionCode 40401

## 本版重点

- **界面层级重排**：横屏宽屏改为 42/58 双栏（左侧状态、操作、配置；右侧全高日志），设备标题回到全宽；平板竖屏使用 640dp 居中单列；状态行增加分隔线，选项区改为独立 Card。
- **交互与文案统一**：主按钮随 Shizuku/运行/完成态切换；Wacom 开关使用 `Switch` 并保留确认弹窗；统一“提权/载荷/伴生”等术语；O1 跳过 KSU 时的终态文案更明确。
- **对话框与 Console**：统一 dialog 主题；测试版 Console 配色与 Insets 对齐。
- **日志可读性**：日志提升到 10.5sp，操作改为 Pill 芯片；对 `binder`、`probe`、`manager` 的重复行做去重，同时保留完整导出。
- **状态可靠性**：`RunStatus` 全量同步，`StateProbe` 回 UI 线程刷新；Shizuku 未安装/未运行/已授权/非 shell 模式细分显示；重绑后日志过滤条件保持。

## 产物

- `release/o3root2-v4.4.1.apk` — 14,690,184 B  
  sha256 `6afd4069930edfbf3253cd5b49a2451e8a435aeb56a9ae710068988d93a9acda`
- `release/SHA256SUMS.txt` 已收录该 APK
- 发布证书：CN=Ennea O3V2 Patched  
  证书 SHA-256 `454260ca9c4d6b5b5b457acff29344c29f4ca559c594860347e861c6f1c09953`（与 v4.3.2/v4.3.3/v4.4.0 相同，可直接覆盖升级）
- 本版未改 `assets/o3selhide.ko`、`assets/o3w`、`lib/arm64-v8a/libo3p.so` 与 payload；companion 仍为 256,344 B / `a3989ffc…ff40`。

## 真机验证（单台 yingtian）

- 官方 RC 覆盖安装后 `versionCode=40401`，设备内 `base.apk` hash 与发布文件一致。
- **Wacom 链**：clean boot（boot `9789ddb6…`）→ Shizuku shell → Wacom 链；约 50s 后 KSU 加载、最终 Enforcing，日志含 `WACOM_CHAIN rc=0`、`WACOM_KSU_LIVE=1`、`COMPANION_PARAM=min_uid=10000 enable_lsp=1`、`COMPANION_MODULE_LIVE=1`、`payload exit=0`。
- **默认链**：首次 clean boot（boot `82792ce7…`）触发 `VERDICT NO_RECLAIM` / `SAFE_ABORT zombie=1 reboot_required=1`；这是既有 payload 回收失败路径，不是 4.4.1 App 回归。重启后 Wacom 链通过；默认链历史成功率仍按 8/10 记录，失败需重启重试。
- **UI**：深色/浅色、横屏双栏、竖屏单列均截图通过；方向/主题切换后 Wacom/KSU 状态保持。

## 已知边界

- 本版只改 App UI/状态/日志层；没有新的 Duck/Maple/春秋数据，检测器结论继续沿用 v4.3.2/v4.3.3 的 companion 证据。
- 单台 `yingtian`、单次 Wacom E2E；`lhasa` 仍只有同内核静态证据，O1 与未知内核保持关闭。
- 默认链不是 100% 成功；遇到 `SAFE_ABORT` 需按 UI 提示重启后重试。
- Shizuku shell 服务、设备解锁仍由用户手动完成；本版不引入 ForegroundService。

## 安全说明

本项目是面向自有设备的本地提权研究工具。仅在您拥有或获授权测试的设备上使用。Wacom 链为一次性 per-boot root，不持久化；重启会清除临时内核状态。请阅读 `docs/guides/SECURITY.md` 与 `README.md` 中的限制。
