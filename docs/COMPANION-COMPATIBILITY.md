# Companion 兼容性与回退（v4.3.1 内部版）

> 本文只描述 `payload/companion/o3selhide.c` 的主线 companion 与 App 门控。
>
> **状态：v4.3.1 内部构建，未公开发布、未打 tag、未更新 `release/SHA256SUMS.txt`。**
> 公开发布基线仍是 v4.2.1（companion v9）。

## 1. 设计边界

v4.3.1 把 v31 审计候选合入主线，同时把“LSPosed / apk_data execute”这一组**只在已验证内核上生效**的改写放到加载期门控后面：

- 默认 `enable_lsp=0`：保留 v9 的 SELinux status 页伪造、access seqno 回写、KSU context 过滤与模块自隐藏；不注册 LSPosed/access 两个入口 kprobe，不解析 apk_data 查询。
- App 只在“设备代号 + 精确内核 release”同时匹配时传 `enable_lsp=1`。
- 即使 App 传 1，模块仍要求 tx filter 可用、两个 kprobe 都注册成功；任何一步失败都整体回退到 v9 行为，不做半套改写。

## 2. 兼容性矩阵

| 设备 / 内核 | App 门控 | 依据与证据 |
|---|---|---|
| `yingtian`，kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` | **ON**，`enable_lsp=1` | 该内核上 v29/v30 已用同一套 LSPosed/execute 逻辑做过真机 Duck/Maple 回归；v4.3.1 修复 wacom 参数后仍需按第 5 节复测确认。 |
| `lhasa`，同一 kernel release | **ON**，`enable_lsp=1` | 与 yingtian 同一内核 build（文档记录 sha256 相同），但没有独立的 lhasa 真机运行；属于“同内核静态匹配”，不是“lhasa 已验证”。App 日志会显示“同内核；未单独真机验证”。 |
| 其他 O3 内核 / 未知 fingerprint | **OFF**，`enable_lsp=0` | 只保留 v9 行为；避免在未标定的 selinuxfs 响应格式上改写。 |
| O1（`dijun`/`jinghu`/`violin`） | **OFF** | O1 的 selinuxfs/策略路径与 O3 不同；companion 只保留 v9 状态页逻辑，不启用 LSPosed/execute 改写。 |
| 关闭 App 门控或手动设置 `enable_lsp=0` | **OFF** | 显式回退路径；用于旧内核或排障。 |

匹配是**精确字符串**：内核 release 多一个后缀、不同 OEM build、或 fingerprint 不含 `/yingtian/` / `/lhasa/`，都会落到 OFF。

## 3. 运行期回退

模块 init 的顺序与状态：

1. 注册 status kretprobe；失败则模块加载失败（不隐藏、不改写），载荷继续运行（root 不依赖 companion）。
2. `filter_ksu=1` 时建立 tx filter；`tx_ret` 记录结果。
3. `enable_lsp=0`：`lsp_state=0`（disabled），不注册 LSPosed 入口探针。
4. `enable_lsp=1` 但 tx filter 不可用：`lsp_state=-1`（unavailable），不注册探针，保留 v9 路径。
5. `enable_lsp=1` 且 tx filter 可用：先注册 access kprobe；成功后再注册 context kprobe。第二个失败会 `unregister_kprobe` 第一个、`lsp_state=-1`、返回错误；模块整体仍加载成功。
6. 只有 `lsp_state=1` 时，sp_pre 的 LSPosed 分支、`ctxlsp_pre/acc_pre` 与 `o3_wr_dispatch` 的 apk_data execute 清位才会执行。

## 4. 响应格式与安全回退

- 所有改写都先校验字段数、长度和字段内容；不满足就原样返回，不猜测、不补齐。
- apk_data 只在“第一字段精确等于 `u:r:system_server:s0`、第二字段为 apk_data、class 为 file、allowed 首字段含 `0x4000`”时清 execute 位。
- 清位后若首位十六进制 token 变短（例如只剩 0），保留原始响应，避免把六字段响应写坏。
- 不改变 read/getattr/open 等非 execute 位；v30 主机单测覆盖“只清 0x4000 / 不写前导零 / 掩码不变保留”。
- `enable_lsp` 是加载期只读参数（`0444`）；不会在运行时被 App 改写。

## 5. 验证与剩余风险

已验证（截至内部版构建）：

- `scripts/verify.sh` 的 companion sha256、APK 版本与 assets 检查应通过。
- 主机单测：`work/ktool/v30_unit_test.c`（只清 execute、无前导零、掩码不变）与 `v31_field_test.c`（字段边界/NUL）通过。
- 预主线 v29/v30 在 yingtian 真机：Duck SELinux CLEAR、apk_data execute DENIED/DENIED、Maple 未再出现 SELinux 策略兼容异常。
- v4.3.0 真机复测暴露了 wacom 链的参数漏洞：`o3w` 调 `ksu_relink` 时未传第三个 module-args 参数，companion 以默认 `enable_lsp=0` 启动，Duck 表现等同 v9。v4.3.1 已修复（见第 6 节），但修复后的真机回归尚未执行。

待做（v4.3.1 内部版）：

- 在 yingtian 冷启动 + 手动解锁 + Shizuku + wacom 链加载后，确认 `o3w.log` 出现 `COMPANION_PARAM=min_uid=10000 enable_lsp=1`（或 App 传入的等价参数），`COMPANION load rc=0 ... enable_lsp=1`，dmesg 出现 `o3selhide: lsp active`。
- LSPosed 软重启后跑 Duck/Maple，核对 SELinux CLEAR、apk_data execute DENIED、read/getattr/open 未被清零。
- 至少在 `enable_lsp=0` 路径做一次加载检查（可手动 `insmod ... enable_lsp=0`），确认 v9 状态页/seqno 仍工作且不注册 LSPosed 探针。

已知限制：

- LSPosed、KernelSU、Magica 的侧信道仍然存在；本 companion 只收敛 selinuxfs 暴露面，不宣称检测器全 CLEAN。
- 模块自隐藏后不能用 `rmmod` 正常卸载；要清除必须重启。
- `enable_lsp=1` 的 lhasa 仍缺独立真机证据；发布前若要支持 lhasa，应补一台实机或继续保持 OFF。
- 内部版未做公开发布校验；`release/`、tag、公开 SHA256SUMS 均未变化。

## 6. v4.3.1 wacom 参数修复

v4.3.0 的 wacom 链在 `payload/o3w/o3w.c:1312-1320` 调 `ksu_relink` 时只传了输入 KO 和输出路径；`ksu_relink.c:116` 的 `par=argv[3]` 为空，`finit_module` 用空 module args 加载 companion，`enable_lsp` 落回默认 0。App 计算的 `enable_lsp=1` 只被默认链 `o3p.c` 的 `companion_load()` 读取，wacom 路径绕过了它。

v4.3.1 的 `o3w` 从 `O3P_COMPANION_PARAM`（默认 `min_uid=10000`）读取参数，作为 `ksu_relink` 的第三个参数传入，并写 `COMPANION_PARAM=` 日志。重建后的 `o3w` 为 34,056 B，sha256 `feca62b745524d00a7b6161c5e4303e23a6680355862325cf3062b0cdcf806a2`；companion 与 v4.3.0 相同（255,816 B，`ea0e2aa8…`）。**该修复尚未在真机复测**；合入主线前必须确认 wacom 路径的 `COMPANION_PARAM` 与 `COMPANION load rc=0` 同时出现。
