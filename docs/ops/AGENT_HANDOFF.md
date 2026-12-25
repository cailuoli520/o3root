# Agent 交接 —— 当前状态、失败实验与待办

> 入口文档：[`AGENTS.md`](../../AGENTS.md)；历史版本流水账（v2.0 – v4.2.0）已归档至 [`docs/history/logs/HANDOFF_ARCHIVE_v2_to_v4.2.md`](../history/logs/HANDOFF_ARCHIVE_v2_to_v4.2.md)。
> 本文件只维护**当前活状态、已证伪实验、环境坑点、安全红线与待办**（单语中文）。

## 本次文档重构交接说明（2026-12-08）

已完成文档体系重构，面向后续接手 Agent 同步以下约定：

1. **命名规范反转并统一**：全库无后缀 `*.md` 为**中文权威主版**，面向人的双语文档配套 `*.en.md` 英文译文；已彻底取消 `*.zh-CN.md`。
2. **新目录职责**：
   - `docs/guides/`：`BUILD`、`SECURITY`、`TESTING_O1`、`MIRRORS`（均含 `.md` / `.en.md`）
   - `docs/tech/`：`ARCHITECTURE`、`PROFILES`、`O1_KERNELSU_SHADOW`、`COMPANION`、`PRIOR_ART`（均含 `.md` / `.en.md`）
   - `docs/research/`：`README`、`CVE-2026-99491`、`SELINUX_HIDE`、`SUCCESS_RATE`（均含 `.md` / `.en.md`）
   - `docs/ops/`：`AGENT_HANDOFF.md`、`PUBLISH.md`（单语中文维护文档）
   - `docs/history/{exploration,milestones,logs}/`：冻结历史归档，**不要追更**
3. **清理与校验加固**：已清理根目录由 `tools/probe_payload.py` 留下的未跟踪文件 `ota_extract_manifest.bin`；`scripts/verify.sh` 已同步新路径并新增文档断链/残留 `.zh-CN.md`/本地路径泄漏检查。
4. **边界**：重构仅调整文档、`.github/ISSUE_TEMPLATE/` 与 `scripts/verify.sh`，未改动任何 `app/`、`payload/`、`release/` 代码或二进制产物。

## 当前发布态与实机验证矩阵（v4.4.4）

| 维度 | 状态与实测边界 |
|---|---|
| **当前正式版** | **v4.4.4**（2026-12-25，`release/o3root2-v4.4.4.apk`，14,702,472 B，sha256 `c99d215a64fd0c4ee344192b9e8758204b7c214f248c0a8eb8091a4c46ada58b`，versionCode `40404`，官方证书 `454260ca…09953`）。修复 Wacom 链误清零 `selinux_state.policycap[]` 导致的 AVF Linux 终端 `vsock` `-13` 故障（`o3w` `36,792 B` / `a0cc2e94…` + `fsfix.ko` `192,024 B` / `008d958a…`），并将 `yingtian` beta Wacom 链转正为主链（`ro.product.device` 门控 `verified=1`，`lhasa` beta 保持 `verified=0` 候选）。`libo3p.so`（`f164cca6…`）、`o3selhide.ko`（`7a98a707…`）、`tiann v3.3.1` 管理器与 LKM 均沿用 `v4.4.3`。Codeberg `main` + tag `v4.4.4` 为主发布源（GitLab/GitHub 未推）。 |
| **`yingtian`（Pad 9 Pro Max）** | **v4.4.4 Beta 主链与 AVF 实测（2026-12-25，`OS4.0.100.1` / `gc3cd730ba182`）**：同签名原位覆盖升级通过（`firstInstallTime` 与 `enable_lsp=1` 保留，设备 `base.apk` 回读哈希一致）；clean boot `371efe01-…` 无 `O3W_ALLOW_UNVERIFIED` 跑通 `O3W_PROFILE name=O3-beta-gc3cd730ba182-yingtian-wacom device=yingtian is_o1=0 verified=1`、`POLCAP_RESTORE valid=0x3fff mask=0x3a27`、`FS_RESTORE OK`、`COMPANION_MODULE_LIVE=1`、`kernelsu` 在线、`SukiSU Nova` 工作中、`Enforcing`、`boot_id` 未变；AVF Linux 终端在 `Enforcing` 下第 1 次启动 → `force-stop`（2 s 退出）→ 第 2 次启动均进入 `droid@debian: ~`（`crosvm_debian` 存活、`errors_13=0`；因 `adb shell` 未授 `su`，`dmesg` 中 `o3fsfix:` 行未直接捕获）。<br>**v4.4.3 Beta 真机回归（2026-12-18，`OS4.0.100.1` / `gc3cd730ba182`）**：官方 `v4.4.2 → v4.4.3` 覆盖升级通过（`versionCode 40404`，`firstInstallTime` 与 Wacom 偏好保留，`base.apk` sha256 一致）；新 UI/门禁核对通过；clean boot `89e4a4bf…` 跑通 Wacom + `enable_lsp=1` + `v3.3.1` LKM（`KSU_BLOB v2 tag=1 len=375328`、`FS_RESTORE OK`、`RELINK found=225 missing=0`、`COMPANION_MODULE_LIVE=1`、`WACOM_CHAIN rc=0`、`WACOM_KSU_LIVE=1`、最终 `Enforcing`、`boot_id` 不变）。实测 `v3.3.2` 管理器混配 `v3.3.1` LKM 时首页报红条「需要更新内核」且无标签页；卸载后由 Oxygen Root 装入内置 `v3.3.1 (32680)` 管理器后全部标签页正常。本次开机 `tainted=0x1080`（OOT_MODULE + DIE），早期 `dmesg` 行被 `tp_marker` 冲出未能捕获 Oops 栈（保留窗口 146–558 s 无 Oops/panic/WARNING/avc denied）。同二进制 `o3selhide.ko`（`7a98a707…`）在 `yingtian` beta 预发检测中消除 Duck Build 1200 与 Maple 的 SELinux 告警（第三方 Zygisk/HMA/无障碍/ADB 不在范围）。<br>**旧 O3 内核（`OS4.0.16`–`OS4.0.21` / `g805aa6adea19`）**：v4.4.3 未另行复测；`libo3p.so` 与 v4.4.1 逐字节一致（历史冷启动 8/10），companion 已更新为 `262,304 B`。 |
| **`lhasa`（18 Fold）** | 旧 O3（`OS4.0.26.0`）与 Beta（`OS4.0.100.1`）内核镜像均与 `yingtian` 逐字节一致，门禁放行（Beta 仅允许 Wacom，默认 `enable_lsp=0`）；**两代内核均无维护者独立真机运行证据**（此前收到社区反馈 18 Fold 在 v4.4.2 `v3.3.2` LKM 下反复软重启、退回 `v3.3.1` LKM 稳定，正是本次回退动因）。 |
| **O1（`dijun`/`jinghu`/`violin`）** | 仅 `jinghu` 有两条社区报告（OS4.0.5.0 影子模式 1 次、OS4.0.0.16 skip-KSU rootd 1 次），**维护者未独立复验**；`dijun`/`violin`、重启复测、管理器授权/`su`/模块、自适应模式与自定义 `.ko` 均未在 O1 实测。**v4.3.3 起 O1 影子模式明确禁用 Wacom 开关（忽略历史开关并弹窗解释原因）。** |
| **SukiSU Nova / 原版 Shizuku** | Nova LKM（tag 4）仅静态符号校验通过（259 UNDEF 均匹配，未实机加载）；Shizuku 仅测过 ShizukuX 13.7，原版 Shizuku 流程未实测。 |

**各路径成功日志标记（速查）**：
- 默认链：`★ UIDNOW uid=0` → `COMPANION load rc=0 …` → `KSU_INSMOD_OUT:[rc=0]` → `★ KSU_MODULE LIVE` → 打开管理器（Enforcing）；异常可能见 `BAD_OFFSET_REPAIR … -> pipe coverage` 或 `SAFE_ABORT reason=… zombie=1 reboot_required=1`。
- Wacom 链：`wacom chain: 本次使用实验性 wacom 路径` → `o3w.log`（`fixcred finit=0`、`FS_RESTORE OK`、`COMPANION_MODULE_LIVE=1`、`KSU_MODULE_LIVE=1`）→ `WACOM_CHAIN rc=0` → `WACOM_KSU_LIVE=1`。
- O1 影子：`SELINUX_PROFILE …` → `KSU_TP_NOP` → `KSU_MODULE LIVE` → `O3SHADOW_PREP got=6` → `O3SHADOW_SYM got=5` → `O3SHADOW_LOAD rc=0` → `SELINUX_RESTORE enforce=1`；失败回滚见 `O3SHADOW_ROLLBACK` 并走 rootd（`SELWRITE` → `UIDNOW` → `FULLROOT armed=1`，Permissive）。

## 已做实验 —— 不要重复

1. **`io_uring` ring 页作 order-1 回收源（负面）**：4000 个泄漏 timer + 1500 个 ring 命中 0/4000；`kprobe`/`mm_page_alloc` 确认 ring 页为 order-0/vmalloc。现有 `send(..., 7872)` kmalloc-8k 路径 order 正确。
2. **`AF_PACKET` TX ring（正面但 pre-root 不可用）**：`tp_block_size=8192` 回收命中 **93.5%**（3738/4000），但 shell 域无 `CAP_NET_RAW`，`socket(AF_PACKET)` 返回 `EPERM`。
3. **伪造 `cred_security_struct.sid=1`（负面）**：策略中 SID 1 映射为 `unlabeled`，KernelSU `hook_file_open` 解引用假 blob 直接 oops（`pc: hook_file_open.cold+0x4`），KSU 加载后不可用。
4. **对 `selinux_state` 写 8 字节 0（负面）**：虽保网络与 KSU，但 `initialized=0` 破坏 `zygote` 的 `selinux_android_setcontext`，导致系统服务与管理器崩溃至重启。
5. **旧 `policycap` 污染（历史，`O3P_SELDIRTY=1`）**：在 `selinux_state` 写 8 字节 0 以外的指针会污染 `policycap[]`，切回 Enforcing 即冻结 `wlan0` TX。v3 默认已规避。
6. **`/data/local/tmp` 标签修复（操作说明）**：早期误写试验导致 `u:object_r:unlabeled:s0` 时，在 root + 非 enforcing 下用 `chcon -R u:object_r:shell_data_file:s0 /data/local/tmp` 可修复；正常 v1.7+ 路径已自动带正确标签。

## 设备环境笔记

- **adb / MSYS2**：Windows Git Bash 传远程路径需设 `export MSYS2_ARG_CONV_EXCL='*'`。
- **Shizuku 模式切换陷阱**：KSU 授权后 ShizukuX 可能重启进 root 模式（`u:r:ksu:s0`），其 bounded 域无法 exec 载荷；重试前须检查 `ps -A -o UID,LABEL,ARGS | grep shizuku` 确认回到 `2000 u:r:shell:s0`。另 Shizuku 13.5.4 在 Android 17 会 `AbstractMethodError` 崩溃。
- **其他环境事实**：`/system/bin/su` 在 KSU 首次授权 root 后才出现；MIUI `INSTALL_FAILED_USER_RESTRICTED` 需开启 USB 安装或 root 下 `pm install -r -d`；`events/*/enable` 仅 root 可写；clean boot 下 seccomp（init/shizuku/rootd 为 0/0，普通 App 为 2/1）；内核开 `CONFIG_MODULES=y`、`MODVERSIONS`、`CFI`、`TRIM_UNUSED_KSYMS`、`DEBUG_INFO_BTF`、`kptr_restrict=2`、`panic_on_oops=0`。

## 禁止（Do-Not 红线）

- **禁止提交**工具链、`app/build`、`payload/build`、keystore、`env.sh`、OTA/img、真实序列号/IP/SSID/MAC 或仓外本机路径。
- **禁止**把 `bl setenforce` 改为裸 NOP（会 `Undefined instruction`）；**禁止**把 write 原语改成 `0x100`。
- **禁止**将 `O3P_SELDIRTY=1` 或 `O3P_LEGACY_REAP=1` 设为默认；**禁止**软化 `SAFE_ABORT` 僵尸保持与 `boot_id` 重启门禁。
- **禁止**在 O1 上绕过影子模式直接加载 KSU LKM（EL2 只读导致 `-ENOSYS`）；**禁止**对 O1 启用或开放 Wacom 链。
- **禁止**把 `o3selhide.ko` 移到 KSU 之后加载或塞进 `libo3p.so`。
- **禁止**跳过 Wacom 链的 `fsfix.ko` / `FS_RESTORE OK` 校验，也**禁止**把 Wacom 设为默认链。
- **禁止**在默认僵尸链下开启 ADB Root（2026-11-18 实测挂死 XRING 内核；仅 Wacom 链验证正常）。

## 待办 / 后续候选

1. **Wacom 链 `@o3p_rootd` 生命周期补齐**：目前 Wacom 链加载完 KSU 后未拉起 `@o3p_rootd`（探针报告 `rootd=0`）。
2. **O1 硬件独立复验**：收集 O1 影子模式冷启/重启/`su`/模块操作、自适应模式、自定义 `.ko` 及 `dijun`/`violin` 实测日志；核对 `o3selhide` 在 `enable_lsp=0` 路径的加载检查。
3. **`lhasa` 与 Wacom 扩展**：取得 `lhasa` 实机验证与 `lhasa` Wacom 偏移/符号适配；排查默认僵尸链下 ADB Root 挂起根因。
4. **长期工程与研究项**：原版 Shizuku 端到端实测；消除第二次 `timerqueue_del` `WARN`；`rootd` 随机后缀 + token 加固；Kernel profile JSON 化生成头文件；pstore 读取通道（当前受阻）；源码重编匹配 GKI 的 KernelSU LKM（消除 ABI 错配）。

## 开发与复现速查

```bash
# 载荷 & App 构建设好 env 后：
NDK_CC=... bash payload/build-payload.sh
ANDROID_JAR=... BUILD_TOOLS=... SHIZUKU_JARS=... KEYSTORE=... KS_PASS=... KEY_ALIAS=... KEY_PASS=... bash app/build.sh
adb install --no-incremental -r app/o3root2.apk
adb shell 'am start -n o3.st.root1/.Main'
# 载荷独立运行（root/shell）：push libo3p.so -> /data/local/tmp/o3p.bin 后加参数 10000 14000 300 1 6 1 8000 800
```
