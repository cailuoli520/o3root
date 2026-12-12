# Oxygen Root v4.4.2

**发布日期：** 2026-12-12  
**包名：** `o3.st.root1`  
**版本：** 4.4.2 / versionCode 40402

## 本版重点

- **双链 UI 文案与右上角指示器统一**：
  - 右上角版本角标对称改为 `v4.4.2 · 98260 默认`（蓝底）与 `v4.4.2 · 99491 实验`（琥珀高亮），O1 自适应影子表同切琥珀高亮；
  - 状态卡「内核链」行统一为 `CVE-2026-98260 · 默认链` / `CVE-2026-99491 · Wacom 实验链`；
  - 选项卡开关、O3/O1 Wacom 确认弹窗与机型适配范围详情同步补齐 `CVE-2026-99491`；启动首行日志精简为 `Oxygen Root v4.4.2`。
- **内置 KernelSU 升级至官方 v3.3.2（32767）**：
  - `payload/lkm/lkm-aarch64-android17-6.18_kernelsu.ko` 更新为官方 `v3.3.2`（`437,176 B`，sha256 `0da628fe6f8b240bf2c17421d7d1af24293e9220497bc485baf2126f5f755d12`），`app/assets/ksu-manager.apk` 更新为官方 `KernelSU_v3.3.2_32767-release.apk`（`14,877,611 B`，sha256 `6ec8cf9be90b88328e9298702b43be42c1d12f8843c34dddf8de6bee38115790`）；
  - 静态回退符号表 `payload/ksu/ksu_symtab.h` 随 4-LKM 并集扩展至 **265 项**（相对目标 O3/O1 `vmlinux` 均 0 缺失、旧 248 项地址零漂移）；
  - `KernelSU-Next v3.4.2`、`SukiSU-Nova v3.0.0` 与冻结的旧 `SukiSU-Ultra v4.2.1-r2` 保持不变。

## 产物

- `release/o3root2-v4.4.2.apk` — `15,955,848 B`  
  sha256 `64d22ff9d63850ffbb7cecd71d68467f888c6c92d5db2f7b1bfbd3bc18713fd0`
- `release/SHA256SUMS.txt` 已收录该 APK；简短更新日志见 `release/SHORT_CHANGELOG_v4.4.2.md`
- 发布证书：`CN=Ennea O3V2 Patched`  
  证书 SHA-256 `454260ca9c4d6b5b5b457acff29344c29f4ca559c594860347e861c6f1c09953`（与 v4.3.2–v4.4.1 相同，可直接覆盖升级）
- `lib/arm64-v8a/libo3p.so` 随新 LKM 与 265 项符号表重新打包：`2,200,868 B`，sha256 `515159c8053517f49ef0a4948f56ea020153a13761ab9d43ffadfd4b1d368a97`（`o3p.c` 提权逻辑未改）；`o3selhide.ko`（`256,344 B` / `a3989ffc…ff40`）、`o3ksu_shadow.ko`（`19,288 B`）与 `o3w` 资产均未改。

## 真机验证（单台 yingtian）

- **构建与静态校验**：`VERIFY_BETA=1` + 官方 keystore + `NDK_CC` 全项 `scripts/verify.sh` 返回 `verify: OK`（stable `4.4.2 / 40402` 无 `ConsoleActivity`，beta `4.4.2-o1-test / 40403` 通过）。
- **官方覆盖升级（`v4.4.1 → v4.4.2`）**：`adb install --no-incremental -r` 成功，`versionCode=40402`，`firstInstallTime` 与 Wacom 开关偏好保持，设备内 `base.apk` 与 `release/o3root2-v4.4.2.apk` 逐字节一致；冷启动（boot `1916600c…`）显示 `v4.4.2 · 98260 默认` / `Oxygen Root v4.4.2`，切换 Wacom 显示琥珀角标 `v4.4.2 · 99491 实验`；深/浅色、横屏双栏与竖屏单列无截断/重叠。
- **KernelSU v3.3.2 双链端到端回归（同一 `libo3p.so` 与 `v3.3.2` 资产）**：
  - **默认链**（clean boot `f8657ab9…`）：`KSU_BLOB v2 tag=1 len=437176`、`KALLSYMS_PATCH found=242 missing=0`、`KSU_INSMOD_OUT:[rc=0]`、`KSU_MODULE LIVE`、`COMPANION load rc=0 param=min_uid=10000 enable_lsp=1`、`payload exit=0`，最终 `Enforcing`、网络正常，内置管理器显示 `v3.3.2 (32767-7)`「工作中 [越狱模式] / LKM」；
  - **Wacom 链**（boot `a230ecd6…`）：`FS_RESTORE OK`、`RELINK found=242 missing=0`、`FINIT rc=0`、`COMPANION_MODULE_LIVE=1`（`enable_lsp=1`）、`WACOM_CHAIN rc=0`、`WACOM_KSU_LIVE=1`，管理器同样工作正常。

## 已知边界

- 单台 `yingtian` 覆盖升级与默认链/Wacom 各一次冷启动回归；本版未重跑 Duck / Maple / 春秋，检测器结论继续沿用 v4.3.2/v4.3.3 的同二进制 `o3selhide.ko` 证据。
- 默认链仍保留既有 `NO_RECLAIM` / `SAFE_ABORT` 失败路径（历史成功率 8/10，失败后需按提示重启重试）；`lhasa` 仍仅有同内核静态证据，O1 仅维护者未复验的社区证据。
- Shizuku shell 服务与设备解锁仍需用户手动操作；本版不引入 ForegroundService。

## 安全说明

本项目是面向自有设备的本地提权研究工具。仅在您拥有或获授权测试的设备上使用。默认链与 Wacom 链均为一次性 per-boot root，不写分区；重启即清除临时内核状态。请阅读 `docs/guides/SECURITY.md` 与 `README.md` 中的限制。
