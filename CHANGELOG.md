# 更新日志（Changelog）

> English version: [`CHANGELOG.en.md`](CHANGELOG.en.md). 若中英文存在差异，以中文主版为准。
> 本文件是**全版本演变与发布校验指纹的唯一记录处**，按版本号严格倒序排列。技术细节与设计分析见 [`docs/tech/`](docs/tech/ARCHITECTURE.md) 与 [`docs/research/`](docs/research/README.md)。

## v4.4.4 — 2026-12-25（公开发布）

> 简短对比（v4.4.3 → v4.4.4）：[`release/SHORT_CHANGELOG_v4.4.4.md`](release/SHORT_CHANGELOG_v4.4.4.md)

- **修复 Wacom 链下 AVF Linux 终端 `vsock` 创建失败（`-13 Permission denied`）（`a8c5bcb`）**：定位 `payload/o3w/o3w.c` 临时清零 `selinux_state.enforcing` 时附带清零相邻的 `selinux_state.policycap[0..4]` 缓存字节（含 `extended_socket_class`、`open_perms`、`network_peer_controls`），而 KernelSU 仅恢复 `enforcing=1` 导致新建 `AF_VSOCK` 回退成通用 `socket` 类。现由 `o3w`（`36,792 B` / `a0cc2e94…`）读取 14 项 `/sys/fs/selinux/policy_capabilities/*` 并经模块参数 `sel_addr`/`polcap_mask`/`polcap_valid` 传给升级后的 `fsfix.ko`（`192,024 B` / `008d958a…`），同步写回 `selinux_state.policycap[0..13]` 并输出 `POLCAP_RESTORE` 日志（UI 日志白名单同步放行 `POLCAP_RESTORE` 与 `FS_RESTORE`）。
- **`yingtian` Beta（`OS4.0.100.1` / `gc3cd730ba182`）Wacom 链转正为主链、`lhasa` Beta 隔离为未验证候选（`d08ece0`、`a8c5bcb`）**：`o3w` 新增 `ro.product.device` 机型门控，Beta 内核下仅 `yingtian` 自动晋升为 `O3-beta-gc3cd730ba182-yingtian-wacom`（`verified=1`，无需 `O3W_ALLOW_UNVERIFIED=1`），`lhasa` 及其他机型保持 `verified=0`；App 前端（`KernelPolicy` / `DeviceNames` / `WacomWarning` / `PayloadRunner` / `Main`）同步将 `yingtian` beta 设为默认启用主链（角标 `v4.4.4 · 99491 主链`），`lhasa` beta 保留独立偏好键与未验证确认弹窗；`m3sh` 调用改用 `log_file=0` 避免截断 `o3w.log`。
- **产物**：`release/o3root2-v4.4.4.apk` `14,702,472 B`，sha256 `c99d215a64fd0c4ee344192b9e8758204b7c214f248c0a8eb8091a4c46ada58b`，versionCode `40404` / versionName `4.4.4`，官方证书 `454260ca…09953`；`libo3p.so`（`f164cca6…`）、`ksu-manager.apk`（`b4a059ac…`）、`o3selhide.ko`（`7a98a707…`）、`ksu_relink`（`5e1dffc0…`）与 `o3ksu_shadow.ko`（`1acab527…`）均与 `v4.4.3` 逐字节一致。`KernelPolicyTest` 29/29、`PayloadRunnerGateTest`、`WacomPromotionPolicyTest` 15/15 与 `VERIFY_BETA=1`（`4.4.4-o1-test / 40405`）全项通过。
- **真机验证（2026-12-25，`yingtian` beta，`OS4.0.100.1` / `gc3cd730ba182`）**：同签名原位覆盖升级通过（`firstInstallTime` 与 `enable_lsp=1` 保留，设备 `base.apk` 回读哈希一致）；冷重启 `371efe01-…` 实测 `O3W_PROFILE name=O3-beta-gc3cd730ba182-yingtian-wacom device=yingtian is_o1=0 verified=1`、`POLCAP_RESTORE valid=0x3fff mask=0x3a27`、`FS_RESTORE OK`、`COMPANION_MODULE_LIVE=1`、`kernelsu` 在线、`SukiSU Nova` 工作中、全程 `Enforcing`、`boot_id` 未变；AVF Linux 终端（`com.android.virtualization.terminal`）在 `Enforcing` 下第 1 次启动 → `force-stop`（2 秒退出）→ 第 2 次启动均拉起 `crosvm_debian` 并进入 `droid@debian: ~`（`errors_13=0`）。
- **边界**：因 `adb shell` 未获 `su` 授权，`dmesg` 权限受限，未直接捕获内核 `o3fsfix:` 原文；`lhasa` beta 仍为 `verified=0` 静态候选；旧 O3（`g805aa6adea19`）、`enable_lsp=0` 完整流程与 O1 未在本版另行复测。

## v4.4.3 — 2026-12-18（公开发布）

> 简短对比（v4.4.2 → v4.4.3）：[`release/SHORT_CHANGELOG_v4.4.3.md`](release/SHORT_CHANGELOG_v4.4.3.md)

- **HyperOS Beta 内核（`gc3cd730ba182`）Wacom-only 支持（`ebdedb6`、`09d1510`、`b18deed`、`c50a57c`）**：新增 `KernelPolicy` 联合门禁与 `o3w` 的 `O3B_PROFILE`（`verified=0`，`o3w` 更新为 `34,720 B` / `12066516…`），对 `OS4.0.100.1` Beta 内核禁用已修复的 `CVE-2026-98260` 默认链（绝不静默回退），仅允许经 `CVE-2026-99491` Wacom 实验链启动；UI 角标（`v4.4.3 · 仅 99491 链` / `v4.4.3 · 99491 实验`）、门禁提示与适配详情弹窗区分 `yingtian` beta（已本地实测、实验候选）与 `lhasa` beta（静态候选，未真机验证）。
- **伴生隐藏升级与前端开关（`81ecc1c`、`08f2834`）**：`payload/companion/o3selhide.ko` 升级至 `262,304 B`（sha256 `7a98a70737ee7270ab9dd39d65e3e26964e7f1b0e6a4850706c99f3fa1a0a543`），新增 `selinux_inode_setxattr` kretprobe 规范化实时策略探测（`ksu`/`ksu_file` 始终处理，`enable_lsp=1` 同时处理 `lsposed_file` 与 selinuxfs 探针），`yingtian` beta 实测消除 Duck Build 1200 与 Maple 的 SELinux / LSPosed 告警（第三方 Zygisk/HMA/无障碍/ADB 不在范围）；选项卡新增用户可见「伴生 LSPosed / SELinux 隐藏」开关（`CompanionPolicy` / `CompanionWarning`），按内核代际独立保存偏好（旧 O3 默认开可手动关、Beta 默认安全关由用户自选、O1 固定关）。
- **内置 `tiann/KernelSU` 回退至官方 `v3.3.1（32680）`（`0ee9e73`）**：因上游 `tiann/KernelSU#4093`（`v3.3.2` `selinux_hide` 在玄戒平台引发 O1 Panic 与 18 Fold 软重启循环），将随包 `tiann` LKM（`375,328 B` / `d848bcbe…`）、管理器 APK（`13,637,206 B` / `b4a059ac…` / `32680`）与 `ksu_symtab.h`（248 项）回退至稳定版 `v3.3.1`；`libo3p.so` 经 NDK r28c API 28 重编逐字节回归 `v4.4.1`（`2,137,860 B` / `f164cca6…`）。
- **产物**：`release/o3root2-v4.4.3.apk` `14,698,376 B`，sha256 `603fbf683029048e4d2fca0870bb82fe06e0f2f6d4ac2093fc32cd762177b2b2`，versionCode `40403` / versionName `4.4.3`，官方证书 `454260ca…09953`；`VERIFY_BETA=1`（`4.4.3-o1-test / 40404`）全项 `scripts/verify.sh` 与 `KernelPolicyTest` 29/29 通过。
- **真机验证（2026-12-18，`yingtian` beta，`OS4.0.100.1` / `gc3cd730ba182`）**：官方 `v4.4.2 → v4.4.3` 覆盖安装通过（`firstInstallTime` 与 Wacom 偏好保留，设备 `base.apk` sha256 与发布 APK 一致），新 UI/门禁核对通过；clean boot `89e4a4bf…` 跑通 Wacom + `enable_lsp=1`（约 55s，`KSU_BLOB v2 tag=1 len=375328`、`FS_RESTORE OK`、`RELINK found=225 missing=0`、`COMPANION_MODULE_LIVE=1`、`WACOM_CHAIN rc=0`、`WACOM_KSU_LIVE=1`、最终 `Enforcing`）。**混配实测**：保留 `v3.3.2（32767）` 管理器混配 `v3.3.1` LKM 时，管理器首页可见「工作中 [越狱模式] / 32680-5」但顶部显示红条「需要更新内核」且无标签页；卸载后经 Oxygen Root 安装内置 `v3.3.1（32680）` 管理器后全部标签页恢复正常。
- **边界**：该次开机 `tainted = 0x1080`（OOT_MODULE + DIE，`boot_id` 未变、无 panic），因早期 `dmesg` 被 `tp_marker` 日志冲出（保留窗口 146–558 s 内无 Oops/panic/WARNING/avc denied），未捕获早期 Oops 原始栈；`lhasa` beta、旧 O3 内核（`g805aa6adea19`）、`enable_lsp=0` 完整流程与 O1 未在本版另行真机复测。

## v4.4.2 — 2026-12-12（公开发布）

> 简短对比（v4.4.1 → v4.4.2）：[`release/SHORT_CHANGELOG_v4.4.2.md`](release/SHORT_CHANGELOG_v4.4.2.md)

- **双链 UI 文案与右上角角标统一（`2f3cdb7`）**：右上角版本角标对称改为 `v4.4.2 · 98260 默认`（蓝底）与 `v4.4.2 · 99491 实验`（琥珀高亮），O1 自适应影子表同切琥珀高亮；状态卡「内核链」行统一为 `CVE-2026-98260 · 默认链` / `CVE-2026-99491 · Wacom 实验链`；选项开关、O3/O1 Wacom 确认弹窗与 `DeviceNames.supportedDetail()` 补全 `CVE-2026-99491`；启动首行日志精简为 `Oxygen Root v4.4.2`。
- **内置 KernelSU 升级至官方 v3.3.2（`c41ac67`、`451a2cc`）**：`payload/lkm/lkm-aarch64-android17-6.18_kernelsu.ko` 更新为官方 `v3.3.2`（`437,176 B`，sha256 `0da628fe6f8b240bf2c17421d7d1af24293e9220497bc485baf2126f5f755d12`，242 UNDEF 在目标 O3/O1 `vmlinux` 全命中）；`app/assets/ksu-manager.apk` 更新为官方 `v3.3.2 / 32767`（`14,877,611 B`，sha256 `6ec8cf9be90b88328e9298702b43be42c1d12f8843c34dddf8de6bee38115790`）；`payload/ksu/ksu_symtab.h` 静态回退并集扩展为 **265 项**（旧 248 项地址零漂移）；`KernelSU-Next v3.4.2`、`SukiSU-Nova v3.0.0` 与冻结的 `SukiSU-Ultra v4.2.1-r2` 保持不变。
- **产物**：`release/o3root2-v4.4.2.apk` `15,955,848 B`，sha256 `64d22ff9d63850ffbb7cecd71d68467f888c6c92d5db2f7b1bfbd3bc18713fd0`，versionCode `40402` / versionName `4.4.2`，官方证书 `454260ca…09953`；`libo3p.so` 随新 LKM 与 265 项符号表重编为 `2,200,868 B` / sha256 `515159c8053517f49ef0a4948f56ea020153a13761ab9d43ffadfd4b1d368a97`（`o3p.c` 提权逻辑未改）；`o3selhide.ko`（`256,344 B` / `a3989ffc…ff40`）、`o3ksu_shadow.ko` 与 `o3w` 均未改；`VERIFY_BETA=1` 全项 `scripts/verify.sh` 通过。
- **真机验证（2026-12-12，`yingtian`）**：官方 `v4.4.1 → v4.4.2` 覆盖安装通过（`firstInstallTime` 与 Wacom 开关偏好保留，设备 `base.apk` 与发布 APK 逐字节一致），冷启（boot `1916600c…`）显示 `v4.4.2 · 98260 默认` / `Oxygen Root v4.4.2`，浅/深色、横竖屏及弹窗核对通过；同载荷下完成 `v3.3.2` 默认链（clean boot `f8657ab9…`：`KALLSYMS_PATCH found=242 missing=0`、`KSU_INSMOD_OUT:[rc=0]`、`KSU_MODULE LIVE`、`COMPANION load rc=0 param=min_uid=10000 enable_lsp=1`、`Enforcing`、网络正常）与 Wacom 链（boot `a230ecd6…`：`FS_RESTORE OK`、`RELINK found=242 missing=0`、`FINIT rc=0`、`COMPANION_MODULE_LIVE=1`、`WACOM_CHAIN rc=0`、`WACOM_KSU_LIVE=1`）双链回归，内置管理器均显示 `v3.3.2 (32767-7)`「工作中 [越狱模式] / LKM」。
- **边界**：单台 `yingtian` 覆盖升级与默认/Wacom 各一次冷启回归；未重跑 Duck / Maple / 春秋（沿用同二进制 `o3selhide.ko` 证据）；默认链既有 `8/10` 回收边界与 `lhasa` / O1 边界不变。

## v4.4.1 — 2026-12-09（公开发布）

> 简短对比（v4.4.0 → v4.4.1）：[`release/SHORT_CHANGELOG_v4.4.1.md`](release/SHORT_CHANGELOG_v4.4.1.md)

- **App UI 层级重排**：横屏宽屏改为 42/58 双栏（左侧状态/操作/配置，右侧全高日志），设备标题恢复全宽；平板竖屏改为 `640dp` 居中单列；状态行增加分隔线，选项区独立 `Card`；日志字号提升到 `10.5sp`，操作改为 Pill 芯片。
- **状态与日志收口**：`RunStatus` 全量同步，`StateProbe` 回 UI 线程刷新；Shizuku 未安装/未运行/已授权/非 shell 模式细分；主按钮随状态切换；Wacom 改用 `Switch` 并保留确认弹窗；O1 跳过 KSU 的终态文案明确；`binder`/`probe`/`manager` 重复日志去重，导出仍保持完整。
- **对话框与 Console**：统一 `dialog` 主题；测试版 `Console` 配色与 `Insets` 对齐。
- **产物**：`release/o3root2-v4.4.1.apk` 14,690,184 B，sha256 `6afd4069930edfbf3253cd5b49a2451e8a435aeb56a9ae710068988d93a9acda`，versionCode `40401` / versionName `4.4.1`，官方证书 `454260ca…09953`；`scripts/verify.sh` stable + beta 通过。`companion`/`o3w`/`payload` 未改，`companion` 仍为 256,344 B / `a3989ffc…ff40`。
- **真机验证（2026-12-09，`yingtian`）**：官方 RC 覆盖安装后设备内 `base.apk` hash 与发布文件一致；clean boot（boot `9789ddb6…`）→ Shizuku shell → Wacom 链约 50s 通过，日志含 `WACOM_CHAIN rc=0`、`WACOM_KSU_LIVE=1`、`COMPANION_PARAM=min_uid=10000 enable_lsp=1`、`COMPANION_MODULE_LIVE=1`、`payload exit=0`，最终 `Enforcing`、管理器打开；深色/浅色、横屏双栏、竖屏单列截图通过，方向/主题切换后状态保持。
- **边界**：首次 clean boot 默认链触发 `VERDICT NO_RECLAIM` / `SAFE_ABORT zombie=1 reboot_required=1`，属既有 payload 回收失败路径（4.4.1 未改 payload），发布说明保留默认链 `8/10` 与失败后重启重试的边界；本版单台 `yingtian`、单次 Wacom E2E，`lhasa`/O1 边界不变。

## v4.4.0 — 2026-12-08（公开发布）

- **App 结构整理**：抽出 `CustomKoStore`、`LogStore`、`AssetStore` 与 `PayloadCoordinator`；payload 资产只在后台线程按需读取，`Main` 不再常驻多个 `byte[]`；`LogWriter` 改为入队唤醒、批量写盘，`run.log` 上限 2 MiB。
- **运行与重绑**：`PayloadCoordinator` 进程级持有 `RunStatus`/`LogStore`/`LogWriter`/运行标志；Activity 退出或重建只解绑/重绑 UI，不取消正在跑的 payload；重开时回放状态与日志。按 4.3.3 的结论，不引入 ForegroundService。
- **重绑复核**：修复用户审计的 5 点（headless `SAFE_ABORT` 的 boot_id/终态、`onCreate` 幂等、`bindAndSnapshot` 原子重绑、已加载 KSU 的阶段行、运行态按钮），提交 `81189ed`。真机在 Wacom payload 运行中用 `wm density 420` 强制 Activity 重建：重绑后仍显示“载荷运行中”、按钮“运行中…”，payload 继续跑完；恢复 density 后 Activity 再次重建。两次重建后启动版本头、资产行、固件门禁行和 `payload exit=0` 在 UI dump 中均只有 1 份；最终 KSU 加载、Enforcing、伴生参数正确。
- **资产/状态细化**：按复核意见，`AssetStore` 改为对 6 个固定资产逐个 `open()`/`close()` 探测，不再依赖 `AssetManager.list("")`；普通 `adb install -r` 增量安装后三类资产仍显示就绪（首次启动可能受 IncrementalFS 影响较慢）。`PayloadCoordinator` 同时识别 Wacom 的 `selinux enforce=0`；`Main.onLine()` 只追加日志并投递 `RefreshTask`，删除重复的 `StatusTask`/`statusNow`/`cacheCompanion`；移除 `RunStatus.Snapshot/restore`，`checkFirmware()` 在 `coordinator.hasRunState()` 时跳过 gate/warning/phase/KSU 写入，避免重建回滚运行状态。提交 `463f76b`。
- **宽屏 UI 与安全区**：横屏且 `screenWidthDp >= 720` 时左侧约 40% 放标题/状态/主按钮/配置，右侧 60% 放全高日志；窄屏回退单列。root 改用 `WindowInsets`（system bars + cutout），日志操作与 KO/Wacom 次级操作提升到 48dp 触控高度；状态卡标签与长参数值分开占位，避免窄栏换行挤压。
- **验证**：`scripts/verify.sh` stable + beta 通过（4.4.0 / 40400；4.4.0-o1-test / 40401）。冷启动后跑通 Wacom 链：KSU 加载、`uid=0`、`COMPANION_PARAM=min_uid=10000 enable_lsp=1`、`COMPANION_MODULE_LIVE=1`、`payload exit=0`；日志与完成态正确。运行中 `selinux enforce=0` 现能在状态卡显示为 `Permissive`，density 重建后仍保持“载荷运行中”，完成后恢复 `Enforcing`；启动行均只有 1 份（维护者离线测试记录，未入库）。
- **产物**：正式 APK `release/o3root2-v4.4.0.apk` 14,686,088 B，sha256 `F582317A4302FBD023988110DA6B53025EBBAF795177BC969D72F69E37782A9A`，versionCode 40400 / versionName 4.4.0，官方证书 `454260ca…09953`（与 v4.3.3 相同，可直接覆盖升级）。
- **官方 RC 与端到端验证**：同代码与同官方证书 RC 包（14,686,088 B，sha256 `F582317A4302FBD023988110DA6B53025EBBAF795177BC969D72F69E37782A9A`）在设备内验证 hash 一致；横屏双栏、竖屏单列、安全区截图通过。冷启动 boot `3ed72bed…` 上默认链完整跑通：`UID 0`、`KSU_MODULE LIVE`、`payload exit=0`、最终 Enforcing、管理器正常打开。
- **覆盖安装**：v4.3.3→4.4.0 RC 已验证（卸载测试态 → 安装官方 v4.3.3 → 开启 Wacom → `adb install --no-incremental -r` 升级 4.4.0），versionCode 40400、`firstInstallTime` 保留、Wacom 开关继承；直接降级到 v4.3.3 被系统 `INSTALL_FAILED_VERSION_DOWNGRADE` 拒绝，属预期版本约束。
- **发布状态**：v4.4.0 已进入正式发布流程；`release/SHA256SUMS.txt`、release notes 和网盘 05/04 以此文件为准。companion/o3w/payload 未改；GitLab/GitHub 不推送。

## v4.3.3 — 2026-12-07（公开发布）

- **状态卡统一为 5 行**：Shizuku、内核链、SELinux/伴生、KernelSU、阶段/门禁；新增单一 `RunStatus` 模型，载荷、探测、生命周期回调不再各自改 TextView，迟到的 probe 不会覆盖固件门禁或 UID 0 结果。
- **状态语义修正**：Shizuku 未运行/未安装分开；O1 影子模式显示“影子表已加载/未加载”，不再被 probe 写成“O1 不加载”；SELinux Enforcing 为正常色、Permissive 为告警色；warning 按 owner/priority 合并。
- **配置摘要与伴生状态**：阶段行第二行显示链、自定义 KO、管理器 fork、伴生 gate；解析载荷实际回显的 `COMPANION_PARAM=`、`COMPANION_MODULE_LIVE=`、`COMPANION load rc=`，并按 boot_id 缓存实际参数。
- **观察能力**：StateProbe 的 rootd 探针改为查 `/proc/net/unix` 的 `@o3p_rootd`；诊断包里的 ROOTD 启动/响应来自此前一次默认链运行；本次 wacom 运行未拉起 rootd，UI 显示 `rootd=0` 符合实际。rootd 探针已改查 `@o3p_rootd`，wacom 链的 rootd 生命周期仍待载荷迭代。新增“诊断包”按钮，后台合并内存日志、完整 `run.log`、`/data/local/tmp/o3w/o3w.log` 与 `o3shadow_report.txt` 后分享；`run.log` 改由 LogWriter 批量写盘并限制 2 MiB。
- **复核整改**：修复 5 个实机 Bug（成功退出后补 `probeState`、伴生加载/参数拆分、模式/自定义 KO 切换刷新并禁用 Wacom 下选择、rootd 探针改查 `@o3p_rootd`、O1 影子 KSU 状态）和 3 处遗漏（动态副标题/volatile、LogWriter flush/诊断包分节、Shizuku 入口与 Permissive 告警色）；连接 Shizuku 后隐藏过期的启动提示。提交 `ace3c38`、`eba4a90`、`34fcbe5`。
- **交互收口**：自定义 `.ko` 增加显式“清除”入口；Wacom 模式保留已选 `.ko` 文件但提示“不参与本次”；O1 影子模式的 Wacom 设置明确显示“忽略”；“导出缓存”文案和文件头说明 200000 字符上限，不再冒充完整日志。
- **产物**：正式包 `release/o3root2-v4.3.3.apk` 14,681,992 B，sha256 `67f10aa8f11955a900d6f06006d377f9e63bf629615c2f186705c9f5869ff8ce`，versionCode 40303 / versionName 4.3.3，签名证书与 v4.3.2 相同；`scripts/verify.sh` 稳定版 + beta 版均通过。companion/o3w/payload 未改；`release/SHA256SUMS.txt` 与 `release/RELEASE_NOTES_v4.3.3.md` 已同步。
- **真机验证（2026-12-07，yingtian）**：官方 v4.3.2→RC 覆盖安装成功（`firstInstallTime` 保留）；冷启动 boot `a9813081-a771-4fff-b488-3854cb11f679` 后，Shizuku shell → wacom 链 → KSU 加载，最终 SELinux `Enforcing`，伴生显示“已加载 · 实际参数 `min_uid=10000 enable_lsp=1`”，`COMPANION_PARAM` 与 `COMPANION_MODULE_LIVE` 都保留；Wacom 开关、五段状态和诊断包冒烟通过。
- **边界**：本版只做 App 状态/日志/诊断层；未改动 companion、o3w 或提权链。没有新的 Duck/Maple/春秋数据；rootd 在载荷退出后不可达，UI 仍显示 `rootd=0`。已推送 Codeberg `main` + tag `v4.3.3`，并创建 release（id 14308862，3 个资产；APK 回读 hash 一致）；GitLab/GitHub 未推送。

## v4.3.2 — 2026-12-04（公开发布）

- **system_server/self 单 bit 修正**：v4.3.1 在 `u:r:system_server:s0 -> u:r:system_server:s0` class 2 查询中把 target 换成 `u:r:untrusted_app:s0`，把 self 的 fork/getsched/setsched/getcap/setcap/getattr/setrlimit 等合法位一并清零，春秋因此报 `dsp_bypass system_server/self scrubbed verdict`。v4.3.2 不再换 target，只在返回的 allowed 掩码里清 `PROCESS__EXECMEM`（0x02000000），其余 self 位保留。
- **同宽十六进制回写**：清高位后若数值变短，用前导零补回原宽度，保持六字段响应长度与后续字段位置不变；主机单测覆盖只清 execmem、8 位掩码、未置位不变、apk_data execute 路径不回归。
- **产物**：`payload/companion/o3selhide.ko` 256,344 B，sha256 `a3989ffcc8b11cca60c6c26d066bef59d0189f8448d5f47b63df49532b43ff40`；公开 APK `release/o3root2-v4.3.2.apk` 14,673,800 B，sha256 `ec852e3872e6c995f1b161e1c04e0d13888d3f1e00f4fde2285afa56f3066538`，versionCode 40302，包名 `o3.st.root1`；APK `assets/o3selhide.ko` 与 KO 同 hash；`o3w`/`ksu_relink` 未变。
- **签名**：正式包使用项目既有发布证书（CN=Ennea O3V2 Patched，证书 SHA-256 `454260ca9c4d6b5b5b457acff29344c29f4ca559c594860347e861c6f1c09953`），与 v4.2.1 同签名，可直接覆盖安装；不要用内部测试证书包覆盖正式版。
- **真机验证（2026-12-04，yingtian）**：冷启动 → 手动 Shizuku → wacom → LSPosed 软重启后，`o3w.log` 出现 `COMPANION_PARAM=min_uid=10000 enable_lsp=1` 与 `COMPANION_MODULE_LIVE=1`，设备 KO 为 `a3989ffc…`。春秋 Native check-Eros 4.6.4 的唯一异常变为“USB 调试已开启”，原 `dsp_bypass system_server/self scrubbed verdict` 未再出现；Duck Build 1159 为 2 DANGER（Dangerous Apps、TEE）/ 2 WARNING / 20 READY，SELinux 与 LSPosed CLEAR，`system_server/self execmem` 与 `apk_data execute` 均为 DENIED/DENIED，DirtySepolicy compatibility=OK、Invalid=0；用户现场观察 Maple 仍为 335/335 完美。
- **边界**：单台 yingtian、单次冷启动 + 软重启；春秋只剩 USB 调试 warning，不能宣称春秋整体 CLEAR；Duck 的 Dangerous Apps 本次回到 DANGER、TEE 仍 DANGER，均归因第三方环境/设备，不是 companion 修改。Maple 无文本导出。`release/o3root2-v4.3.2.apk` 与 `release/SHA256SUMS.txt` 已归档；本轮作为正式版发布，Codeberg `main` + tag `v4.3.2` 为发布源；GitLab 未推送、GitHub 仍 suspended。
- **覆盖安装验证**：官方 v4.2.1 → v4.3.2 在 `yingtian` 上 `adb install -r` 返回 `Success`，同签名（安装签名哈希 `7afc2e04`）、versionCode 40302、`firstInstallTime` 保持 2026-12-04 19:01:38、`lastUpdateTime` 19:01:43；启动 `.Main` 正常并显示 v4.3.2（测试机原为测试签名包，验证前已先卸载；正常官方 v4.2.1 用户直接覆盖升级，无需卸载）。

## v4.3.1 — 2026-12-04（内部版，未公开发布）

- **修复 wacom 链的 companion 参数丢失**：`payload/o3w/o3w.c` 调 `ksu_relink` 加载 `companion_re.ko` 时，第三个 module-args 参数原来为空，导致 companion 以默认 `enable_lsp=0` 启动、LSPosed/`apk_data` 改写全部跳过，Duck 表现等同 v9。现在把 `O3P_COMPANION_PARAM`（默认 `min_uid=10000`）作为第三个参数传入，并写入 `COMPANION_PARAM=` 日志。
- **产物**：`payload/o3w/prebuilt/o3w` 34,056 B，sha256 `feca62b745524d00a7b6161c5e4303e23a6680355862325cf3062b0cdcf806a2`；companion 不变 255,816 B / `ea0e2aa8…`；内部 APK 14,669,702 B，sha256 `72e72e624a3214367e3cfd891106d65f224ac785974f63cbb1b0dda3afae2028`，versionCode 40301，包名 `o3.st.root1`。
- **真机验证（2026-12-04，yingtian）**：冷启动 + wacom + LSPosed 后，`o3w.log` 出现 `COMPANION_PARAM=min_uid=10000 enable_lsp=1` 和 `COMPANION_MODULE_LIVE=1`；Duck Build 1159 为 1 DANGER（仅 TEE）/ 2 WARNING / 20 READY，SELinux 与 LSPosed 均 CLEAR，`system_server -> apk_data_file:file execute` 为 DENIED/DENIED，DirtySepolicy compatibility=OK、original checks=no dirty sepolicy found；Maple v3.2.0 为 335/335 完美、0 危险、0 可疑（维护者离线测试记录，未入库）。
- **边界**：本次是单台 yingtian、单次冷启动 + 软重启结果；TEE 仍是 Duck 唯一 DANGER，lhasa 仍无独立真机证据；公开 v4.2.1 基线、`release/`、tag 与公开 SHA256SUMS 均未变化。

## v4.3.0 — 2026-12-04（内部版，未公开发布）

- **companion 合入主线**：把 v31 审计候选的精确 token 解析、LSPosed 入口改写、`apk_data` execute 位清零合入 `payload/companion/o3selhide.c`，不再只存在于 `work/` 测试源码。
- **加载期门控**：新增 `enable_lsp`，默认 **0**；App 只在 `yingtian`/`lhasa` 且内核精确匹配 `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` 时传 1。`lhasa` 只有同内核静态证据、没有独立真机验证；O1 和未知内核一律 OFF。
- **失败回退**：tx filter 不可用、access/context kprobe 任一注册失败时，模块回滚已注册探针并保留 v9 的 status 页、access seqno 与 KSU 过滤；不会保留半套 LSPosed 改写。
- **产物**：`payload/companion/o3selhide.ko` 255,816 B，sha256 `ea0e2aa8f3d5027cf2f1e0ff5818d83771e39f95dd8cde431c2663a9d51926a4`；内部 APK 14,669,702 B，sha256 `791db2ec8eed443dfc15e8ded4120640de621125c270e7daaba14882d13c6dce`，versionCode 40300，包名 `o3.st.root1`。
- **边界**：v4.3.0 尚未做冷启动/wacom/LSPosed 真机复测；LSPosed、KernelSU、Magica 侧信道仍在；不更新 `release/`、不推送、不打 tag。真机复测发现 wacom 链漏传 companion 参数，Duck 等同 v9；由 v4.3.1 修复。

## v4.2.1 — 2026-11-30

- **companion LKM（v9）**：在 `security_setprocattr` 处把 app 进程写入的 KSU SELinux 类型（`u:r:ksu:s0` / `u:object_r:ksu_file:s0`）归一化为无效类型。检测器不再把 KSU 识别为“已知 SELinux 上下文”：`attr/current` 返回 EINVAL，`DirtySepolicy` 回到 OK。
- **已知限制**：KSU selinuxfs 查询的 timing 侧信道仍在（Duck 仍报 `KSU context timing anomaly`）；不伪造 LSPosed/HMA 等第三方痕迹。
- **其余与 v4.2.0 相同**：默认 CVE-2026-98260 链、wacom 链、O1 逻辑与 UI 均未改；payload `libo3p.so` 未变（2,137,860 B，sha256 `f164cca6d2cffd5cae961318042c6f4c292fee15f7a29178997a7c5cca45ec15`），companion 237,752 B sha256 `d6ea2d7202cbc2e3d6c45e3cbab4c97c388158f0d2f68b022bd05832ac8f923b`。
- **APK**：`o3root2-v4.2.1.apk`，14,665,608 B，sha256 `3ddfe6e10778d0b3f4637f5c9df37b0d7605bc8c5d64aeb3c8c5a6eca150b4fa`；versionCode 40210；包名 `o3.st.root1` 不变，可直接覆盖安装。

## v4.2.0 — 2026-11-25

- **新的可选自研内核链（wacom UAF，实验性）**：在原有 CVE-2026-98260 僵尸链之外，新增一条完全独立的提权路径——利用 HID wacom 驱动的 use-after-free（与 CVE-2026-99491 同类缺陷）拿到 8 字节内核写，再借 `/proc/filesystems` 实现内核任意读，最后把本进程的 `cred`/`real_cred` 指向 `init_cred` 取得 root；随后用 `ksu_relink`（kallsyms 重链接）加载内置 KernelSU LKM。全程不创建僵尸进程、不使用 POSIX timer，没有“僵尸被 init 收尸 → rb_next panic”的失效模式。
- **使用方式**：App 新增“实验性 Wacom 内核链”开关（默认关闭，开启前有警告确认）。开启后点“继续”走新链；默认链行为与 v4.1.2 完全一致，发布包同时包含两条链。
- **安全设计**：链内先把 `panic_on_oops=0`、SELinux 置 permissive；读原语临时改写的内核全局 `/proc/filesystems` 链表在提权后立刻由 `fsfix.ko` 还原，并用 `/proc/filesystems` 校验，失败不继续；重启即清空一切临时状态。
- **实测**：yingtian（OS4.0.21 / kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`）干净启动（Enforcing、无 KernelSU、无 Shizuku 自动启动）由 App 点一次“继续”跑通：KernelSU 加载、SukiSU Nova 管理器正常打开、SELinux 回到 Enforcing、设备未重启、`/proc/filesystems` 正常。已知限制：仅 yingtian 真机验证；O1 当前内核仅有静态标定 profile（从未在 O1 真机运行，App 会多弹一层警告），旧代 O1 与 lhasa 未适配新链的常量/符号；wacom 链为一次性 per-boot root，不持久化。
- **O1（`4.3.3` 起行为说明）**：O1 影子模式禁用实验性 Wacom 开关（忽略历史开关并提示原因）；v4.2.0 时的 O1 静标 profile 不再暴露给用户触发。
- **已知限制**：仅 `yingtian` 真机验证；`lhasa` 未适配；O1 已禁用。
- **随包组件**：payload `libo3p.so` 2,135,876 B sha256 `59b396a86f69058486d9b3b6ce4d77cf1e4f4adeabbfd4d8895fba7cffbac5cd`；o3w 34,416 B sha256 `5aeaa02b…`；fixcred.ko 192,960 B sha256 `f4f34e530975a94a440625107b555de014be7e324301d0b9a610f0b11799cfc9`；fsfix.ko 189,280 B；ksu_relink 11,768 B sha256 `5e1dffc0aa4e5f3c0241ae31f865cc05235a4af692cbd0bf70231661fd4fd0fe`；companion 不变 224,496 B sha256 `4c6eb682…`。
- **ADB Root（真机验证）**：使用 wacom 链提权后，SukiSU Nova 管理器的 ADB Root 开关可正常启用——adbd 以 root 重启，设备不挂死（`adb shell id` → `uid=0(root) ... context=u:r:ksu:s0`，Enforcing，`/proc/modules` 有 kernelsu，`/proc/filesystems` 正常）。默认僵尸链仍不可开启 ADB Root（late-load KSU 的 adbd execve 钩子会硬挂），文档已按此边界标注。
- **APK**：`o3root2-v4.2.0.apk`，14,661,512 B，sha256 `a7e9746acd94303e4c98bfa8d6e87630247f0140db8e0b2b66e0b0fa2d5e3f85`；versionCode 40200；包名 `o3.st.root1` 不变，可直接覆盖安装。
- 本版同时包含 v4.1.2 的 O1 自定义 `.ko` 选择修复（从 v4.1.1 或更早升级时生效）。

## v4.1.2 — 2026-11-21

- **O1 自定义 `.ko` 选择修复**：移除 v3.3.6 O1 影子 staging 遗留的 `pickKo()` 拦截（此前 O1 影子模式下点“选择 .ko”只会提示“不支持自定义内核模块”，与 v4.1.0 已加入的 `O1LkmValidator`/载荷通路矛盾）。现在 O1 影子模式可正常选择自定义 KernelSU 系 `.ko`，并走 v4.1.0 的校验/强制尝试/自动回退流程。
- **O1 管理器配对修正**：选择自定义 `.ko` 后，传统模式不再强制 tiann 管理器（可配已装的 Next / SukiSU Nova 等）；`o1ShadowUid` 改用实际管理器包名，不再固定 `me.weishu.kernelsu`。
- 载荷、companion、影子垫片与 4.1.1 相同；O1 自适应与自定义 `.ko` 仍属实验性，**未在 O1 真机验证**。
- **APK**：`o3root2-v4.1.2.apk`，14,456,469 B，sha256 `5b6db51f73cfcd49e8f943731c674e87a20dc4eb53bd43e936017706943a62b8`；versionCode 40102；包名 `o3.st.root1` 不变，可直接覆盖安装。

## v4.1.1 — 2026-11-18

- **SELinux 隐藏修复**：companion 将 `/sys/fs/selinux/access` 响应中的 `seqno`（KSU 注入规则后真实值 2）改写回干净启动值 1，配合伪状态页的上游 late-load 数值（sequence=4 / policyload=1 / enforcing=1），春秋 check-Eros 的“检测 SELinux Policy”卡片（`status.sequence/policyload、access seqno`）消失。
- **根因**：KernelSU 自带“隐藏 SELinux 修改”在玄戒内核上失效（`ksu_patch_text` 写 `.rodata` 被 EL2 静默丢弃）；旧 companion 只伪造 status 页，access 响应仍带注入后 seqno（2），与伪 status 的 policyload=1 不一致。上游用注入前 backup policy 计算 access（seqno=1）才自洽；我们拿不到 backup policy，改为直接改写响应字段。
- **验证（维护者 / yingtian / OS4.0.21）**：加载 KSU + 随包 companion 后 check-Eros 为 6 项，与未加载 KSU 的干净启动基线（6 项）一致；4.1.0 时为 7 项并带 SELinux 卡片。仅 companion 变更，payload/loader/UI 行为不变。
- **APK**：14,456,469 B sha256 `8abf0f26a02902a4d7ef5be4b6eccbb07680690d88f60db9c13aa440f92a465b`；内嵌 libo3p.so `4af538d9…`（与 4.1.0 相同）、o3selhide.ko `4c6eb682…`、o3ksu_shadow.ko `1acab527…`。
- **已知限制**：companion 仅对 app uid>=10000 生效，只处理 status / access / context 三个 selinuxfs 面；O1 适配与 4.1.0 相同。

## v4.1.0 — 2026-11-17

- **O1 传统 / 自适应模式**：精确内核影子模式新增“内核模块模式”选择——传统（默认，tiann + 影子表）/ 自适应（实验性，按已安装管理器自动选择 tiann / KernelSU-Next / SukiSU Ultra / SukiSU Nova，需警告 + 勾选确认，选择持久化）。
- **O1 自定义 LKM**：影子模式支持自定义 KernelSU `.ko`，App 内新增 `O1LkmValidator`（ELF64/AArch64/ET_REL、name=kernelsu、5 个必需符号、CALL26 可中和点、`ksu_install_fd` 魔数、vermagic 系列），分通过/警告/不通过并展示报告；O1 分支不再硬编码 tiann。
- **SELinux 隐藏 companion v4**：`hide_self` 从 `/proc/modules` 与 `/sys/module` 隐藏自身；`filter_ksu` 对 app uid>=10000 且写入内容含 `ksu` 的 `/sys/fs/selinux/context`、`access` 交易返回 `EINVAL`；在官方 KernelSU LKM 下同样生效（必须在 KSU 之前加载）。
- **实测（维护者 / yingtian / OS4.0.21）**：春秋 Native check-Eros 检测项 8 → 6，“设备取得ROOT权限/异常模块”和“检测 SELinux Policy 时发现可疑问题”消失；`o3selhide` 不再出现在 `/proc/modules` 与 `/sys/module`；剩余 6 项与本项目无关。
- **已知限制**：O1 自适应模式与 O1 自定义 ko 尚未经 O1 真机验证（默认仍是传统模式）；context/access 过滤仅针对含 `ksu` 的写入且仅 app uid>=10000；status 隐藏仍限 status 层面；`SAFE_ABORT` 仍非绝对安全（持有僵尸的载荷被强杀仍可能 panic）。
- **APK**：14,456,469 B sha256 `b21f0fa902190950fd2ce4a3d813833f71fe23678b75b786b03813c8f976f409`；内嵌 libo3p.so `4af538d9…`、o3selhide.ko `e0413879…`、o3ksu_shadow.ko `1acab527…`。

## v4.0.1 — 2026-11-17

- **首次内置 SELinux 状态隐藏伴生模块**：将 status-only companion `o3selhide.ko`（211,440 B，sha256 `3dcbe41b…`）打进 APK assets，载荷提权后、KernelSU 加载前经 `finit_module` 加载（参数 `min_uid=10000`），并加入 `--stat` 探针。
- **实测与其余改动**：`yingtian` / OS4.0.21 复测冷启动成功率仍为 **8/10**（载荷重构外层后 `libo3p.so` 2,134,284 B，`o3p.bin` 95,560 B）；仅伪造 status 页，检测项尚未下降。
- **APK**：`o3root2-v4.0.1.apk`，14,444,181 B，sha256 `fc1295996f0219096e90eadeb57f44d3bc81b4e3e4a1dca16e5e74d11244cc1e`，versionCode 40001。

## v4.0.0.0 — 2026-11-17（Oxygen Root 正式版）

- **更名**：O3 Root → **Oxygen Root**；`versionName 4.0.0.0` / `versionCode 40000`，包名仍为 `o3.st.root1`，可直接覆盖升级。
- **新图标**：近白霜色圆角底（`#FAFEFF`）+ 液氧渐变 O 环（`#CFEFFF → #7CC8F0`）+ 亮青蓝下标 2（`#2AA8E8`），含纯白单色层；修复了自适应背景层与预览不一致导致的“实机发灰”。
- **界面**：液氧配色（亮/暗双主题）；标题栏显示设备型号、适配范围与内核；LogBox 支持三档显示（全部 / 重要 / 关键）；日志可导出并直接调起系统分享；修复长日志偶发自动回顶。
- **载荷（与 v3.3.7.4 字节相同）**：多轮内存回收、整 8 KiB pipe 回收、`BAD_OFFSET_REPAIR` 自动切管道、`SAFE_ABORT` 安全中止（中止后 App 会要求重启并拦截重复运行）。
- **管理器**：新增 **SukiSU Nova** 识别（tag 4 LKM / `com.sukisu.nova` / UAPI 6）；继续支持 KernelSU、KernelSU-Next、旧 SukiSU Ultra。
- **实测**：yingtian / OS4.0.21，10 次冷启动 **8/10 成功**；O1 影子模式与 rootd 回退行为未变（社区各 1 次，维护者未复验）。
- **已知限制**：成功率冻结在 8/10（剩余失败来自分配器保留的页，不是喷洒能力）；`SAFE_ABORT` 非绝对安全，持有僵尸的载荷被强杀时仍可能 panic。

## v3.3.7.4 — 2026-11-16

- 回收阶段 v2：多轮 reclaim、pipe 全页覆盖、`BAD_OFFSET_REPAIR`、`SAFE_ABORT` 僵尸持有契约、trace probe 生命周期修复。
- 改名 Oxygen Root；设备信息行；LogBox 三档过滤与日志分享；自动滚动修复。

## v3.3.7.3 — 2026-11-16

- 新增 SukiSU Nova 管理器支持（tag 4 LKM，`com.sukisu.nova`，UAPI 6）；保留旧 Ultra 管理器的兼容路径。

## v3.3.7.2 — 2026-11-15

- O1 影子 syscall 表模式首次真机成功（jinghu / OS4.0.5.0，SELinux Enforcing）；修复 kCFI 类型不匹配。

## v3.3.7.1 / v3.3.7 — 2026-11

- O1 影子表加载方案：fork 隔离垫片、`O3SHADOW_CFG/FINIT/KLOG` 诊断；两代 O1 内核常量。

## v3.3.6 / v3.3.5 — 2026-11

- O1 当前内核代支持（双 `selinux_state` 常量）；O1 默认跳过 KernelSU，由 `@o3p_rootd` 提供 root。

## v3.3 及更早

- v3.0：两阶段写原语（仅清 enforcing + cred 替换）、KernelSU 无 init 补丁加载。
- v2.x：多 LKM 容器（KernelSU / Next / SukiSU）与按管理器自适应选择；自定义 `.ko`。
