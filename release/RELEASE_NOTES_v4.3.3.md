# Oxygen Root v4.3.3

**发布日期：** 2026-12-07  
**包名：** `o3.st.root1`  
**版本：** 4.3.3 / versionCode 40303

## 本版重点

- **状态卡统一为 5 行**：Shizuku、内核链、SELinux/伴生、KernelSU、阶段/门禁。新增单一 `RunStatus` 模型，载荷、探测与生命周期回调不再各自改 TextView；迟到的 probe 不会覆盖固件门禁、UID 0 结果或错误的警告原因。
- **状态语义修正**：Shizuku 未运行/未安装分开显示；O1 影子模式显示“影子表已加载/未加载/待加载”，不再被 probe 误写成“O1 不加载”；SELinux `Enforcing` 使用正常色，`Permissive` 改为黄色告警色；warning 按 owner/priority 合并，成功退出后重新探测，不再卡在 `Permissive`。
- **伴生状态与实际参数**：拆开 `companionLoad` 与 `companionParam`，按 `boot_id` 同时缓存；默认链解析 `COMPANION load rc=... param=...`，Wacom 链解析 `COMPANION_PARAM=` 与 `COMPANION_MODULE_LIVE=`，状态卡显示实际回显参数，而不是预测值。
- **配置联动**：Wacom/O1 模式、自定义 `.ko` 选择/清除后立即刷新状态卡与配置摘要；Wacom 模式下 `.ko` 选择器禁用并提示“Wacom 链不参与”，但保留用户已选文件。副标题随链切换（默认链显示 CVE-2026-98260，Wacom 显示实验链）。
- **观察与诊断**：rootd 探针改查 `/proc/net/unix` 的 `@o3p_rootd`；新增“诊断包”按钮，后台合并内存日志、完整 `run.log`、`/data/local/tmp/o3w/o3w.log` 与 `o3shadow_report.txt` 后分享；`run.log` 改由 `LogWriter` 批量写盘并限制 2 MiB；“导出缓存”明确标注 200000 字符上限。
- **交互与生命周期**：新增“打开 Shizuku”入口，连接后隐藏过期的启动提示；自定义 `.ko` 增加显式“清除”；安全中止/root/KSU 状态变量加 `volatile`；退出页面时注销 Shizuku listener，避免静态 Activity 长期持有。

## 产物

- `release/o3root2-v4.3.3.apk` — 14,681,992 B  
  sha256 `67f10aa8f11955a900d6f06006d377f9e63bf629615c2f186705c9f5869ff8ce`
- `release/SHA256SUMS.txt` 已收录该 APK
- 发布证书：CN=Ennea O3V2 Patched  
  证书 SHA-256 `454260ca9c4d6b5b5b457acff29344c29f4ca559c594860347e861c6f1c09953`（与 v4.3.2 相同）
- 本版**未改动** `assets/o3selhide.ko`、`assets/o3w`、payload 与 `release/` 中的旧版本；companion 仍为 256,344 B / `a3989ffc…ff40`。

## 覆盖安装验证

在 `yingtian`（Xiaomi Pad 9 Pro Max，Android 17）上验证：

1. 设备原装官方 v4.3.2（versionCode 40302，官方签名）。
2. `adb install -r release/o3root2-v4.3.3.apk` 覆盖安装成功。
3. 版本变为 40303 / 4.3.3，签名仍与 v4.3.2 相同；`firstInstallTime` 保持 2026-12-04 19:01:38，证明是原地升级。
4. 启动 `o3.st.root1/.Main` 正常，界面显示 v4.3.3。

## 真机验证（单台 yingtian）

- 冷启动 boot `a9813081-a771-4fff-b488-3854cb11f679`，KSU=0、SELinux Enforcing；用户手动启动 Shizuku shell server。
- 点击 `CONTINUE TO UID 0` 后走 Wacom 链，约 50 秒完成：KernelSU 已加载，最终 SELinux 仍为 `Enforcing`；状态卡显示“伴生 gate ON · 已加载 · 实际参数 `min_uid=10000 enable_lsp=1`”。
- `o3w.log` 同时出现 `COMPANION_PARAM=min_uid=10000 enable_lsp=1` 与 `COMPANION_MODULE_LIVE=1`；此前 `Permissive` 卡红未复现。
- Wacom 开关关闭/开启、五段状态刷新、KO 选择器禁用/恢复、诊断包生成与分享面板均冒烟通过。
- **本版只改 App 状态/日志/诊断层，未改动 companion、o3w 或提权链，因此没有新的 Duck/Maple/春秋数据。** v4.3.2 的检测器证据仍适用于同一 companion 载荷；不能把 v4.3.2 的 Duck/春秋结果表述为 v4.3.3 新跑。

## 已知边界

- 诊断包中的 `ROOTD` 启动/响应来自此前一次默认链运行；本次 Wacom 运行未拉起 `rootd`，UI 显示 `rootd=0` 符合实际。rootd 的进程组生命周期留待载荷迭代。
- `LogWriter.flush()` 在 `queue.poll()` 与 `writing=true` 之间有微秒级竞态；诊断包同时包含内存日志，当前无实际影响，计划在 4.4.0 修复。
- 单台 `yingtian`、单次冷启动 + Wacom；`lhasa` 只有同内核静态证据，O1 与未知内核保持关闭。

## 安全说明

本项目是面向自有设备的本地提权研究工具。仅在您拥有或获授权测试的设备上使用。Wacom 链为一次性 per-boot root，不持久化；重启会清除临时内核状态。请阅读 `docs/SECURITY.md` 与 `README.md` 中的限制。