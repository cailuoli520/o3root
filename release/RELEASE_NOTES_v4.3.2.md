# Oxygen Root v4.3.2

**发布日期：** 2026-12-04  
**包名：** `o3.st.root1`  
**版本：** 4.3.2 / versionCode 40302

## 本版重点

- **修正 `system_server/self` 的 execmem 隐藏范围**：v4.3.1 在 `u:r:system_server:s0 -> u:r:system_server:s0` 的 process 查询里替换 target，连带清掉了 `fork`、`getsched`、`setsched`、`getcap`、`setcap`、`getattr`、`setrlimit` 等合法 self 权限。v4.3.2 不再替换 target，只在返回的 allowed 掩码里清 `PROCESS__EXECMEM`（`0x02000000`），其余位保留。
- **同宽十六进制回写**：清零后若数值位数变短，按原宽度补前导零，保持 selinuxfs 六字段响应长度和后续字段位置不变。
- **保留 v4.3.1 的 wacom 参数修复**：wacom 链通过 `O3P_COMPANION_PARAM` 把 `min_uid=10000 enable_lsp=1` 传给 `ksu_relink`，不再让 companion 以默认 `enable_lsp=0` 启动。
- **官方签名不变**：与 v4.2.1 使用同一发布证书，包名不变，可直接覆盖安装。

## 产物

- `release/o3root2-v4.3.2.apk` — 14,673,800 B  
  sha256 `ec852e3872e6c995f1b161e1c04e0d13888d3f1e00f4fde2285afa56f3066538`
- `release/SHA256SUMS.txt` 已收录该 APK
- 发布证书：CN=Ennea O3V2 Patched  
  证书 SHA-256 `454260ca9c4d6b5b5b457acff29344c29f4ca559c594860347e861c6f1c09953`
- APK 内 companion：`assets/o3selhide.ko` 256,344 B  
  sha256 `a3989ffcc8b11cca60c6c26d066bef59d0189f8448d5f47b63df49532b43ff40`

## 覆盖安装验证

在 `yingtian`（Xiaomi Pad 9 Pro Max，Android 17）上验证了正式版升级路径：

1. 安装官方签名的 `release/o3root2-v4.2.1.apk`（versionCode 40210）。
2. 执行 `adb install -r release/o3root2-v4.3.2.apk`，结果为 `Success`。
3. 升级后仍为同一签名（安装签名哈希 `7afc2e04`），`versionCode` 变为 40302，`versionName` 变为 4.3.2。
4. `firstInstallTime` 保持为 2026-12-04 19:01:38，`lastUpdateTime` 变为 19:01:43，证明是原地覆盖升级而不是卸载重装。
5. 启动 `o3.st.root1/.Main` 成功，界面显示 v4.3.2。

说明：这台测试机在验证前安装的是测试签名 v4.3.2，必须先卸载才能装官方 v4.2.1，因此旧应用数据被清空；这是测试签名切换造成的，不是正式版升级路径丢数据。正常用户从官方 v4.2.1 升级不需要卸载。

## 真机回归（单台 yingtian）

- Duck Detector Build 1159：**2 DANGER / 2 WARNING / 20 READY**。DANGER 为 Dangerous Apps（第三方隐藏行为）与 TEE（小米工厂 attestation 判定）；SELinux 与 LSPosed 均为 **CLEAR**，Danger signals=0，Dirty policy hits=0。
- DirtySepolicy raw：Transactions=72，distinct queries=43，six-field responses=29，Invalid=0，Unavailable=0，Controls=passed/stable=true，compatibility=OK，original checks=no dirty sepolicy found。
- 关键边：`system_server -> system_server:process execmem` 与 `system_server -> apk_data_file:file execute` 均为 **DENIED/DENIED**。
- 春秋 Native check-Eros 4.6.4：`dsp_bypass system_server/self scrubbed verdict` 不再出现；唯一异常是环境性的“USB 调试已开启”，不能据此宣称春秋整体 CLEAR。
- Maple v3.2.0：现场观察 335/335 完美，无文本导出，不能作为可复算证据。
- 边界：以上为单台 yingtian、单次冷启动 + wacom + LSPosed 软重启；lhasa 只有同内核静态证据，没有独立真机验证；O1 与未知内核保持关闭。

## 安全说明

本项目是面向自有设备的本地提权研究工具。仅在您拥有或获授权测试的设备上使用。wacom 链为一次性 per-boot root，不持久化；重启会清除临时内核状态。请阅读 `docs/SECURITY.md` 与 `README.md` 中的限制。
