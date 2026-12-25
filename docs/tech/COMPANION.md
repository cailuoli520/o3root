# Companion 兼容性与回退（`v4.4.4` 基线 / companion `262,304 B`）

> English version: [`COMPANION.en.md`](COMPANION.en.md). 若中英文存在差异，以中文主版为准。
>
> 本文描述 [`payload/companion/o3selhide.c`](../../payload/companion/o3selhide.c) 主线 status companion 与 App 策略控制（[`CompanionPolicy.java`](../../app/src/o3/st/root1/CompanionPolicy.java)、[`CompanionWarning.java`](../../app/src/o3/st/root1/CompanionWarning.java)）。
>
> **状态**：当前 **v4.4.4**（`release/o3root2-v4.4.4.apk`，14,702,472 B，sha256 `c99d215a64fd0c4ee344192b9e8758204b7c214f248c0a8eb8091a4c46ada58b`，versionCode `40404`）升级内置 status companion 至 **`262,304 B`**（sha256 `7a98a70737ee7270ab9dd39d65e3e26964e7f1b0e6a4850706c99f3fa1a0a543`），新增 `selinux_inode_setxattr` 标签规范化 kretprobe 并将 `enable_lsp` 开放为用户可见开关（按内核代际独立保存偏好）；相关归档见 [`../../release/RELEASE_NOTES_v4.3.2.md`](../../release/RELEASE_NOTES_v4.3.2.md) 与 [`../../release/RELEASE_NOTES_v4.4.3.md`](../../release/RELEASE_NOTES_v4.4.3.md)。使用项目官方签名证书（`CN=Ennea O3V2 Patched`，证书 SHA-256 `454260ca9c4d6b5b5b457acff29344c29f4ca559c594860347e861c6f1c09953`），可直接覆盖升级。

## 1. 设计边界

v4.3.1 把 v31 审计候选合入主线，同时把“LSPosed / apk_data execute”这一组改写放到加载期 `enable_lsp` 门控后面；v4.3.2 将 `system_server/self` 的 target 替换改为单 bit `execmem` 清零；**v4.4.3** 在此基础上新增 `selinux_inode_setxattr` kretprobe 规范化标签探测，并把 `enable_lsp` 从隐式门控升级为按内核代际分默认值的**用户可见开关**：

- 默认内核模块参数 `enable_lsp=0`：保留 v9 的 SELinux status 页伪造、access seqno 回写、KSU context 过滤、模块自隐藏以及 v4.4.3 新增的 `ksu`/`ksu_file` 标签规范化；不注册 LSPosed/access 两个入口 kprobe，不解析 apk_data 查询，也不处理 `lsposed_file`。
- App 侧策略（`CompanionPolicy` + `CompanionWarning`）：旧 O3 内核（`g805aa6adea19`）默认 `enable_lsp=1` 且允许用户手动关闭；HyperOS Beta 内核（`gc3cd730ba182`）默认安全 `enable_lsp=0`，用户开启开关并确认边界弹窗后传 `enable_lsp=1`；O1 与其他未知机型/内核固定 `enable_lsp=0`（不可开启）。
- 即使 App 传 1，模块仍要求 tx filter 可用、两个 kprobe 都注册成功；任何一步失败都整体回退到 v9 行为，不做半套改写。

## 2. 兼容性矩阵

| 设备 / 内核 | App 策略与默认 | 依据与证据 |
|---|---|---|
| `yingtian`，旧 O3 内核 `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` | **默认 ON**（可手动切换 OFF） | 该内核上 v29/v30 与 v4.3.1–v4.4.2 均已完成 cold-boot/wacom/LSPosed 回归；v4.3.2 单 bit 修正后春秋只剩 USB 调试 warning，原 `dsp_bypass` 消失；详见第 5、7 节。 |
| `lhasa`，旧 O3 同一 kernel release | **默认 ON**（可手动切换 OFF） | 与 yingtian 同一内核 build（文档记录 sha256 相同），无独立 lhasa 真机运行；属“同内核静态匹配”。 |
| `yingtian`，Beta 内核 `6.18.21-android17-5-gc3cd730ba182-abogki587179908-4k` | **默认 OFF**（用户可手动开启 ON） | v4.4.3 已在 `yingtian` beta（`OS4.0.100.1`，Wacom + `enable_lsp=1`）完成本地实测：`o3selhide.ko`（`262,304 B / 7a98a707…`）生效，Duck Build 1200 与 Maple 中的 SELinux / LSPosed 告警消除（第三方 Zygisk/HMA/无障碍/ADB 项不在处理范围）；详见第 8 节。 |
| `lhasa`，Beta 同一 kernel release | **默认 OFF**（用户可手动开启 ON） | 与 `yingtian` beta 同内核静态匹配，无独立 `lhasa` beta 真机验证。 |
| 其他 O3 内核 / 未知 fingerprint | **固定 OFF**，`enable_lsp=0` | 只保留基础行为；避免在未标定的 selinuxfs 响应格式上改写。 |
| O1（`dijun`/`jinghu`/`violin`） | **固定 OFF**，`enable_lsp=0` | O1 的 selinuxfs/策略路径与 O3 不同；开关在 O1 侧锁定关闭（受限）。 |
| 用户手动关闭开关或手动传 `enable_lsp=0` | **OFF**，`enable_lsp=0` | 显式回退路径；用于排障或最小改写模式。 |

匹配是**精确字符串**：内核 release 多一个后缀、不同 OEM build、或 fingerprint 不含 `/yingtian/` / `/lhasa/`，都会落到 OFF。

## 3. 运行期回退

模块 init 的顺序与状态：

1. 注册 status kretprobe；失败则模块加载失败（不隐藏、不改写），载荷继续运行（root 不依赖 companion）。
2. `filter_ksu=1` 时建立 tx filter；`tx_ret` 记录结果。
3. `enable_lsp=0`：`lsp_state=0`（disabled），不注册 LSPosed 入口探针。
4. `enable_lsp=1` 但 tx filter 不可用：`lsp_state=-1`（unavailable），不注册探针，保留 v9 路径。
5. `enable_lsp=1` 且 tx filter 可用：先注册 access kprobe；成功后再注册 context kprobe。第二个失败会 `unregister_kprobe` 第一个、`lsp_state=-1`、返回错误；模块整体仍加载成功。
6. 只有 `lsp_state=1` 时，sp_pre 的 LSPosed 分支、`ctxlsp_pre/acc_pre`、`o3_wr_dispatch` 的 apk_data execute 清位与 `system_server/self` process execmem 清位才会执行。

## 4. 响应格式与安全回退

- 所有改写都先校验字段数、长度和字段内容；不满足就原样返回，不猜测、不补齐。
- apk_data 只在“第一字段精确等于 `u:r:system_server:s0`、第二字段为 apk_data、class 为 file、allowed 首字段含 `0x4000`”时清 execute 位。
- `system_server/self` process 只在第一、第二字段都精确等于 `u:r:system_server:s0` 且 class 为 process 时，清 `PROCESS__EXECMEM`（0x02000000）；不换 target，fork/getsched/setsched/getcap/setcap/getattr/setrlimit 等 self 位保留。
- apk_data 清位后若首位十六进制 token 变短（例如只剩 0），保留原始响应，避免把六字段响应写坏。
- `system_server/self` 用同宽回写（`%0*lx`，允许前导零），确保六字段响应长度和后续字段位置不变；主机单测覆盖 8 位掩码与未置位不变。
- 不改变 read/getattr/open 等非目标位；v30 主机单测覆盖“只清 0x4000 / 不写前导零 / 掩码不变保留”，v4.3.2 新增 `v432_unit_test.c` 覆盖 execmem 单 bit 与同宽回写。
- `enable_lsp` 是加载期只读参数（`0444`）；不会在运行时被 App 改写。

## 5. 验证与剩余风险

已验证（截至 v4.3.2 公开发布）：

- `scripts/verify.sh` 的 companion sha256、APK 版本与 assets 检查已通过。
- 主机单测（未入库的本地测试套件 `v30_unit_test.c` / `v31_field_test.c` / `v432_unit_test.c`）：覆盖只清 `0x4000` execute、无前导零、掩码不变保留、字段边界/NUL、execmem 单 bit、同宽回写与 apk_data 不回归。
- 预主线 v29/v30 在 yingtian 真机：Duck SELinux CLEAR、apk_data execute DENIED/DENIED、Maple 未再出现 SELinux 策略兼容异常。
- v4.3.0 真机复测暴露了 wacom 链的参数漏洞：`o3w` 调 `ksu_relink` 时未传第三个 module-args 参数，companion 以默认 `enable_lsp=0` 启动，Duck 表现等同 v9。v4.3.1 已修复（见第 6 节）。
- v4.3.1 真机回归（2026-12-04，yingtian）：冷启动 + wacom + LSPosed 后，`o3w.log` 出现 `COMPANION_PARAM=min_uid=10000 enable_lsp=1` 和 `COMPANION_MODULE_LIVE=1`；Duck Build 1159 为 1 DANGER（仅 TEE）/ 2 WARNING / 20 READY，SELinux 与 LSPosed CLEAR，`apk_data execute` 为 DENIED/DENIED，DirtySepolicy compatibility=OK、Invalid=0、original checks=no dirty sepolicy found；Maple v3.2.0 为 335/335 完美、0 危险、0 可疑。
- 未单独构造 `read/getattr/open` 的“允许”正对照；只由主机单测覆盖“只清 0x4000、保留其余 allowed 位”，设备侧由 Duck 的 execute 边 DENIED 间接确认。
- v4.3.2 真机回归（2026-12-04，yingtian）：冷启动 → 手动 Shizuku → wacom → LSPosed 软重启后，`o3w.log` 出现 `COMPANION_PARAM=min_uid=10000 enable_lsp=1` 与 `COMPANION_MODULE_LIVE=1`；设备 KO 256,344 B / `a3989ffc…`。春秋 Native check-Eros 4.6.4 的异常项只剩“USB 调试已开启”，原 `dsp_bypass system_server/self scrubbed verdict` 未再出现；Duck Build 1159 为 2 DANGER（Dangerous Apps、TEE）/ 2 WARNING / 20 READY，SELinux 与 LSPosed CLEAR，`system_server/self execmem` 与 `apk_data execute` 均 DENIED/DENIED，DirtySepolicy compatibility=OK、Invalid=0；用户观察 Maple 仍为 335/335 完美。
- `enable_lsp=0` 路径的加载检查仍未单独执行；本次只验证了 `enable_lsp=1` 的 wacom 路径。

已知限制：

- LSPosed/KernelSU/Magica 的侧信道不能保证永久消失；v4.3.1/v4.3.2 的 Maple 全 CLEAR、Duck 的 SELinux/LSPosed CLEAR，但 v4.3.2 Duck 仍整体 DANGER（Dangerous Apps、TEE），不能宣称检测器全 CLEAN；这两项属第三方/设备判定，不是 companion 修改。
- 模块自隐藏后不能用 `rmmod` 正常卸载；要清除必须重启。
- `enable_lsp=1` 的 lhasa 仍缺独立真机证据；发布前若要支持 lhasa，应补一台实机或继续保持 OFF。
- v4.3.2 已按公开发布口径归档：APK、companion 与 `release/SHA256SUMS.txt` 均已更新，签名与 v4.2.1 相同；已推送 Codeberg `main` + tag `v4.3.2`，并完成官方 v4.2.1→v4.3.2 覆盖安装验证。

## 6. v4.3.1 wacom 参数修复

v4.3.0 的 wacom 链在 `payload/o3w/o3w.c:1312-1320` 调 `ksu_relink` 时只传了输入 KO 和输出路径；`ksu_relink.c:116` 的 `par=argv[3]` 为空，`finit_module` 用空 module args 加载 companion，`enable_lsp` 落回默认 0。App 计算的 `enable_lsp=1` 只被默认链 `o3p.c` 的 `companion_load()` 读取，wacom 路径绕过了它。

v4.3.1 的 `o3w` 从 `O3P_COMPANION_PARAM`（默认 `min_uid=10000`）读取参数，作为 `ksu_relink` 的第三个参数传入，并写 `COMPANION_PARAM=` 日志。重建后的 `o3w` 为 34,056 B，sha256 `feca62b745524d00a7b6161c5e4303e23a6680355862325cf3062b0cdcf806a2`；v4.3.1 companion 为 255,816 B / `ea0e2aa8…`，v4.3.2 为 256,344 B / `a3989ffc…`。该修复已在 2026-12-04 的 yingtian 真机回归中确认：`o3w.log` 出现 `COMPANION_PARAM=min_uid=10000 enable_lsp=1` 和 `COMPANION_MODULE_LIVE=1`。

## 7. v4.3.2 system_server/self 单 bit 修正

v4.3.1 的 `maybe_rewrite_access()` 在 `u:r:system_server:s0 -> u:r:system_server:s0`、class 2 的查询里把 target 换成 `u:r:untrusted_app:s0`。内核按跨进程重新计算 allowed，导致 self 的 fork/getsched/setsched/getcap/setcap/getattr/setrlimit 等合法位一起被清零；春秋 Native check-Eros 因此报 `检测到可疑 SELinux 上下文/规则关键词：dsp_bypass system_server/self scrubbed verdict`。

v4.3.2 保留原 target，在 `o3_wr_dispatch()` 的返回路径识别 `request_is_ss_self_process()`，只清 `PROCESS__EXECMEM`（DDK `security/selinux/av_permissions.h:43`，`0x02000000U`）。`clear_first_hex_bit_keep_width()` 用 `%0*lx` 补回原宽度，避免响应长度变化。该改动不改变 apk_data 的 `FILE__EXECUTE`（0x4000）路径，也不改变 `enable_lsp=0` 的 v9 回退路径。

产物：KO 256,344 B，sha256 `a3989ffcc8b11cca60c6c26d066bef59d0189f8448d5f47b63df49532b43ff40`；公开发布 APK `release/o3root2-v4.3.2.apk` 14,673,800 B，sha256 `ec852e3872e6c995f1b161e1c04e0d13888d3f1e00f4fde2285afa56f3066538`，versionCode 40302，与 v4.2.1 同签名，可直接覆盖安装。此前的内部测试包为 14,669,702 B / `40f5dad06cb8be840aeb86344aa5bde84170b7f7688b36985c8e2614ce9a9626`，versionCode 同为 40302 但签名不同，不能覆盖正式版。wacom 链的 `o3w` 仍为 34,056 B / `feca62b7…`。

证据边界：维护者本地主机单测（`v432_unit_test.c`）与 `scripts/verify.sh` 通过；2026-12-04 在 yingtian 完成冷启动/wacom/LSPosed 真机回归，且已在 `v4.4.0` 上确认运行中 Activity 重建与终态保持 `COMPANION_PARAM=min_uid=10000 enable_lsp=1` 与 `COMPANION_MODULE_LIVE=1`。春秋只剩 USB 调试 warning，原 `dsp_bypass` 告警未再出现，Duck 的 execmem 与 apk_data execute 均为 DENIED/DENIED。本次实测基于单机观测，未逐项验证 fork/getsched 等 self 位的运行时正对照，不能扩大为所有机型/所有检测器 CLEAR。相关底稿参见 [`../research/SELINUX_HIDE.md`](../research/SELINUX_HIDE.md)。

## 8. v4.4.3 `selinux_inode_setxattr` 规范化与用户可见开关

v4.4.3 将 `payload/companion/o3selhide.ko` 升级至 **`262,304 B`**（sha256 `7a98a70737ee7270ab9dd39d65e3e26964e7f1b0e6a4850706c99f3fa1a0a543`），并同步调整 App 侧控制交互：

- **`selinux_inode_setxattr` kretprobe**：拦截来自 App 域的实时标签探测，将 `ksu` / `ksu_file` 规范化（始终生效），在 `enable_lsp=1` 时同时覆盖 `lsposed_file`，补齐仅拦截 `selinux_transaction_write` 时的探测盲区。
- **用户可见开关与分代际持久化**：App 选项卡新增「伴生 LSPosed / SELinux 隐藏」开关（[`CompanionPolicy.java`](../../app/src/o3/st/root1/CompanionPolicy.java) 与 [`CompanionWarning.java`](../../app/src/o3/st/root1/CompanionWarning.java)），独立保存旧 O3（默认开，可手动关）与 Beta O3（默认关，确认边界弹窗后开启）两档偏好；O1 与未知机型/内核固定关闭；状态卡伴生标签统一显示「伴生隐藏开/关（默认 / 手动 / 受限）」。
- **v4.4.3 `yingtian` beta 实测（2026-12-18）**：在 `OS4.0.100.1`（`gc3cd730ba182`）上使用官方 `v4.4.3` APK（Wacom + `enable_lsp=1` + 回退后的 `v3.3.1` LKM）实测通过（`COMPANION_MODULE_LIVE=1`，`Enforcing`），可消除 Duck Build 1200 与 Maple 中的 SELinux / LSPosed 告警（Maple 339 项检测中 `KernelSU 内核与 SELinux 标记` 通过，剩余无障碍/HMA/ADB 项属第三方或用户配置，不在伴生模块处理范围）。`v4.4.3` 尚未单独在旧 O3、`lhasa` 或 `enable_lsp=0` 路径执行完整端到端回归。
