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

## 当前发布态与实机验证矩阵（v4.4.2）

| 维度 | 状态与实测边界 |
|---|---|
| **当前正式版** | **v4.4.2**（2026-12-12，`release/o3root2-v4.4.2.apk`，15,955,848 B，sha256 `64d22ff9d63850ffbb7cecd71d68467f888c6c92d5db2f7b1bfbd3bc18713fd0`，versionCode `40402`，官方证书 `454260ca…09953`）。升级内置 KernelSU 至 `v3.3.2`（`32767`）并统一双链 UI 文案与右上角角标；`libo3p.so` 随新 LKM 与 265 符号表重编为 `2,200,868 B` / `515159c8…`（`o3p.c` 提权逻辑、companion、shadow、o3w 未改）。Codeberg `main` + tag `v4.4.2` 为主发布源（GitLab/GitHub 未推）。 |
| **`yingtian`（Pad 9 Pro Max）** | **官方覆盖升级（v4.4.1 → v4.4.2）**：`versionCode 40402`，`firstInstallTime` 与 Wacom 开关偏好保留，`base.apk` 与 release 逐字节一致，冷启（boot `1916600c…`）显示 `v4.4.2 · 98260 默认` / `Oxygen Root v4.4.2`，浅/深色、横竖屏与弹窗通过。<br>**默认链（KSU v3.3.2）**：clean boot（`f8657ab9…`）通过，`KSU_BLOB v2 tag=1 len=437176`、`KALLSYMS_PATCH found=242 missing=0`、`KSU_INSMOD_OUT:[rc=0]`、`KSU_MODULE LIVE`、`COMPANION load rc=0 param=min_uid=10000 enable_lsp=1`、最终 `Enforcing`、网络正常，管理器 `v3.3.2 (32767-7)` 工作模式；reclaim v2 历史冷启动成功率 **8/10**（已冻结，见 `docs/research/SUCCESS_RATE.md`），失败需重启重试。<br>**Wacom 链（可选，默认关；KSU v3.3.2）**：boot `a230ecd6…` 通过，`FS_RESTORE OK`、`RELINK found=242 missing=0`、`FINIT rc=0`、`WACOM_CHAIN rc=0`、`WACOM_KSU_LIVE=1`、`COMPANION_MODULE_LIVE=1`（`enable_lsp=1`），管理器 `v3.3.2 (32767-7)` 工作模式。检测器沿用 v4.3.2 同二进制 companion 实测证据（Duck Build 1159 SELinux/LSPosed CLEAR、`execmem`/`apk_data execute` DENIED/DENIED、DirtySepolicy=OK；春秋仅剩 USB 调试；Maple 335/335）。 |
| **`lhasa`（18 Fold）** | 内核镜像与 `yingtian` 逐字节一致（`cde87cd7…`），默认链与 companion 门禁通过（`enable_lsp=1`）；**无独立实机运行证据**；Wacom 链未适配。 |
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
