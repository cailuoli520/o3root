# 安全说明与威胁模型（中文版）

> 英文原版：[`SECURITY.md`](SECURITY.md)。若两者不一致，以英文版为准并同步本文件。

**适用范围：** v4.3.2（2026-12-04；v4.3 companion 线首个公开发布）与 v4.2.1（2026-11-30；companion v9，之前的公开基线）、v4.2.0（2026-11-25；可选、实验性的 wacom UAF 链）、v4.1.2（2026-11-21；O1 自定义 `.ko` 选择守卫与管理器配对修复）；v4.1.1（2026-11-18；status companion 的 access seqno 修复）、v4.1.0（2026-11-17；O1 内核模块模式、O1 自定义 `.ko`、status companion v4）与更早版本的其余行为继续适用；旧 v1.7–v2.1 行为会单独标注。

v4.1.0 在 v4.0.1（首次把 status companion 打包进 APK）之上增加两项 O1 侧能力：
O1 影子模式可选**传统**（默认，tiann + 影子表）或**自适应**（实验性，按已装管理器
选 tiann / KernelSU-Next / SukiSU-Ultra / SukiSU-Nova），以及 O1 影子模式可经
`O1LkmValidator` 采用自定义 `.ko`。status companion v4 增加 `hide_self` 与
`filter_ksu`（见“status companion 的隐藏与过滤”）。这些改动**不新增本地提权面**：
payload 的 UAF、写原语、reclaim 与 `SAFE_ABORT` 和 v4.0.1 相同，App 侧只是多了
选择与校验；但内核里多了一个会自隐藏的模块，且自适应模式与自定义 `.ko` 尚未经
O1 真机验证，必须按实验性能力对待。**v4.1.1 只更新 status companion**（对 app uid
改写 `/sys/fs/selinux/access` 响应里的 `seqno`），不改变提权面、策略本身或其它
副作用口径。**v4.1.2 只修 O1 自定义 `.ko` 的选择守卫与管理器配对**（见
`docs/ARCHITECTURE.zh-CN.md`），不改变提权面。

**v4.2.0 新增一条默认关闭、可选的 wacom UAF 提权链**（见“可选的 wacom 链：攻击面
与恢复边界”）。只有 App 开关打开时才启用；未开启时默认链、提权面与副作用口径与
v4.1.2 完全一致。开启后设备会短暂处于内核被临时改写的状态（`panic_on_oops`、
SELinux permissive、`file_systems` 全局），链自己负责还原并校验，但失败时可能需
重启。该链仍属实验性，只在一个 `yingtian` 真机上做过一次 App E2E 验证。

v4.3.2 是 v4.3 companion 线首个**公开发布**（2026-12-04）：`enable_lsp` 门控后的
LSPosed / `apk_data` 改写只在 `yingtian`/`lhasa` 精确内核上生效，wacom 链把
`O3P_COMPANION_PARAM` 传给 companion，`system_server/self` 只清
`PROCESS__EXECMEM` 单 bit；默认链、载荷 loader、设备门禁与 O1 路径不变。公开包
`release/o3root2-v4.3.2.apk` 14,673,800 B，sha256
`ec852e3872e6c995f1b161e1c04e0d13888d3f1e00f4fde2285afa56f3066538`，
versionCode 40302，使用与 v4.2.1 相同的正式签名证书（CN=Ennea O3V2 Patched，
证书 SHA-256 `454260ca9c4d6b5b5b457acff29344c29f4ca559c594860347e861c6f1c09953`），
可直接覆盖安装；companion 256,344 B / `a3989ffc…`，`o3w` 34,056 B /
`feca62b7…`。真机证据与边界见“status companion 的隐藏与过滤”一节：单台
`yingtian`、单次冷启动 + 软重启，Duck 的 Dangerous Apps/TEE 属第三方/设备判定，
不能宣称检测器整体 CLEAN。

## 先读这一节

本仓库包含一个**可用的本地提权 exploit**，针对一台在发布时已完全打补丁的特定
Android 设备与固件。发布目的是研究、教育，以及帮助受影响的设备机主理解/修复
自己的设备。

- 只在**你自己拥有**、且愿意清空/重置的设备上运行。
- 不要用于共享、公司或第三方的设备。
- 该 exploit **不持久**：重启会清除它做过的一切。
- 这里不写分区、不改 `vbmeta`、不解锁 bootloader。设备的 verified boot 状态
  不变。

## 自定义 KernelSU 模块（v3.1）

v3.1 允许操作者加载自选 `.ko`。这个文件会**在内核里执行**，因此要把它当代码而不是数据：

- 应用在运行前做基础兼容性检查（64 位 AArch64 `ET_REL`、存在 `.modinfo`、
  `name=kernelsu`、同一 6.18 内核系列），载荷在 `insmod` 前再校验一次。通过检查只代表
  “看起来像本内核的模块”，**不**代表“模块安全/无害”。
- 只加载来源可信的模块（你自己构建的，或 KernelSU / KernelSU-Next / SukiSU 官方资产）。
  恶意模块能做 root 能做的一切，有 bug 的模块可能让设备 panic。
- 自定义模块被拒绝、不可读或加载失败时，载荷会自动退回自适应内置 LKM；应用在运行前
  也会提供“退回自适应”的选项。
- O1 影子模式（v3.3.7.2 起；v4.1.0 起允许**经校验**的自定义 `.ko`，默认仍用内置
  tiann v3.3.1）的自定义模块由 `O1LkmValidator` 先做兼容性检查：ELF64/AArch64
  `ET_REL`、`.modinfo` 中 `name=kernelsu`、五个必需**定义**符号
  （`ksu_syscall_dispatcher` / `ksu_dispatcher_nr` / `ksu_install_fd` /
  `ksu_sys_enter_handler` / `ksu_patch_text`）、到 `setenforce` 与
  `tracepoint_probe_register_prio` 的 `R_AARCH64_CALL26` 调用点、
  `ksu_install_fd` 魔数 `0x6fbb3035`、同系列 vermagic；结果分 **通过 / 警告 /
  不通过**，**不通过仍允许“仍然尝试”强制加载**。这不是安全边界：通过校验只说明
  模块符合影子表契约，它在内核里执行时仍能做 root 能做的一切。O1 上该路径尚未经
  真机验证。
- 识别到 O1 机型时，App 会在启动载荷前要求两步风险确认；这只是防止误触的
  提醒，不是安全保证。
- v3.1.1 起选中的模块会持久化在应用专用 files 目录（外部存储 `Android/data/o3.st.root1/files`，`custom-ko.ko` +
  `custom-ko.meta`），下次启动恢复，因此试过不可信模块后应长按模块行清除。
- 测试版（历史：v3.2.1-console / v3.3.5-o1-test）还带一个隐藏的 root 控制台
  （长按版本行）：通过三道不可跳过的
  确认后可经 rootd socket 执行任意命令。它不新增权限（正式版本来也能启动载荷），
  但把 root 命令执行缩短到一次手势；隐藏入口不是安全边界，正式版（含 v3.3.6–v4.2.0）则完全不含控制台代码。
- v3.3 增加实验性 O1（XRING）内核 profile，适用 `dijun` / `jinghu` /
  `violin`；v3.3.6 起支持 O1 的**两代内核**：旧代 OS4.0.0.x
  （`6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`，
  `selinux_state 0xffffffc082958630`）与新代 OS4.0.5.0 / 4.0.6.0
  （`6.18.21-android17-5-g284297031c53-abogki553682993-4k`，
  `selinux_state 0xffffffc082959630`）。两代都与 yingtian 内核做过对比
  （同为 6.18.21 系列、BTF/config 一致、`begin_new_exec` 清理顺序相同）；新代与
  旧代之间只观察到 `selinux_state` 地址不同。验证状态是分代的：
  旧代**社区实测一次**（GitHub issue #2，`jinghu` / OS4.0.0.16，两次干净启动取得
  `uid=0` + `@o3p_rootd`，只覆盖 skip-KSU rootd 路径），维护者**未**独立复现，
  `dijun`/`violin` 未测试；新代 2026-11-14 做静态分析后，于 2026-11-15 由社区在
  `jinghu` / OS4.0.5.0 上**影子模式实测一次成功**（SELinux 最终 Enforcing、
  管理器显示 LKM 工作中；维护者未独立复验），v3.3.6 的双常量选择随这次运行首次
  在真机上执行。O1 的 `posix_cpu_timer_del` 是旧
  实现，可能影响 UAF 时序。v3.3.7.2 起（v4.1.0 起保持默认）增加**影子 syscall 表模式**：只在上述两个精确
  内核构建上启用，载荷先 NOP 内置 tiann v3.3.1 LKM 的 `sys_enter` 注册调用
  （`CALL26`），加载 LKM 后加载 `o3ksu_shadow.ko`，由垫片把 `sys_call_table`
  复制进模块内存、以 kprobe 把 `invoke_syscall` 分发重定向到影子表，最后才让垫片
  注册 KSU 的 handler。**真实 `sys_call_table` 从不被写入**；垫片失败时载荷
  `delete_module("kernelsu")` 回滚，不留 `-ENOSYS` 窗口，App 回退到 rootd 路径。
  影子模式**只有这一次社区实测成功**，维护者未独立复验，重启后复测与旧代影子模式
  均未验证。宽松内核、垫片资产缺失、
  传统模式下非 tiann 管理器或垫片失败时回退到 `O3P_NOKSU=1` + `@o3p_rootd`：不加载 LKM，
  无管理器 / `/system/bin/su`，SELinux 终态 Permissive；影子模式成功时 SELinux 由
  载荷自己写回 `/sys/fs/selinux/enforce`（`SELINUX_RESTORE rc=0 enforce=1`）回到
  **Enforcing**（LKM late-load 的 `setenforce(true)` 已被 `KSU_SE_NOP` 中和）。
  O1 上自定义 `.ko` 在 v4.1.0 起可经
  `O1LkmValidator` 采用（尚未真机验证）；宽松模式仍不加载 LKM、也不接受自定义模块。宽松门禁还接受 OS4.0.x 中
  `6.18.21-android17…-4k` 系列的其他构建而不逐构建比对，沿用 O1 的
  `selinux_state` 地址；静态地址若移动，可能把内核写落到错误页。**v3.3.5 及更早
  版本在新代 OTA 上会失败**（旧 `selinux_state` 地址落在 `selinux_avc` 内部而不是
  清 enforcing），新代必须用 v3.3.6+；v3.3.6 没有影子模式，要 KernelSU 需
  v3.3.7.2 起（当前 v4.2.0；传统模式行为与 v4.0.1 相同，载荷在 v4.0.1 起含
  companion 暂存）。v4.1.0 的**自适应模式**只是改变影子模式下按已装管理器选择
  的 fork（启用前有警告弹窗 + 勾选确认，选择持久化在 `o1_adaptive`）；v4.1.1 未改
  O1 路径，v4.1.2 只修自定义 `.ko` 的选择守卫与管理器配对，v4.2.0 的 wacom 链
  不适用于 O1（开关隐藏）。所选 fork
  若不满足影子表的 5 个符号 / 可中和的 `CALL26` 契约，载荷会卸载 LKM 并回退
  rootd 路径。该模式与自定义 `.ko` 均未在 O1 真机上验证。每次运行都可能 panic/启动循环，只在自己拥有且能恢复的设备上测试；见
  `docs/TESTING_O1.zh-CN.md`。

## 威胁模型

| 攻击者起点 | 能力 |
|---|---|
| 任意已安装 App | 不能直接跑这条链（App 域受 seccomp 过滤、没有 `CAP_NET_RAW`；tracefs 被拒） |
| Shizuku **shell** server（`uid=2000`，`u:r:shell:s0`） | 能端到端跑通（本仓库的 APK 就是这么做的） |
| ADB shell（USB 调试） | 同上 |
| 已有 root | 完全的内核/用户态控制；不需要本仓库 |

干净设备上的预期流程：安装 Shizuku，以 shell 模式启动（无线调试 / ADB），安装
本 App，点 Continue。App 在 Shizuku 拉起的 shell 进程里运行载荷，该进程变成
root 并加载 KernelSU。

## 运行时改了什么

载荷只修改内核内存：

1. `selinux_state`（stage 0）：在 `selinux_state-7` 做 8 字节非对齐零写，清
   `enforcing`（同时清相邻 `notif_lock` 的 pending/tail 字节）；`initialized` 与
   `policycap[]` 原样保留（只有旧路径
   `O3P_SELDIRTY=1` 仍写旧的脏值、会污染 `policycap[]`）。
2. 载荷进程的 `task_struct.cred`（stage 1）→ 一个伪造 cred 页：uid 0、
   full capabilities，SELinux blob 沿用原来的（仍是 shell 域）。
3. 加载一个 KernelSU LKM（运行时按当前 KASLR slide 重链接），**默认不打 init
   补丁**；`policycap` 干净，所以 KSU 自己 `setenforce(1)` 不影响网络。
   `O3P_CODEPATCH=1` 才会回退旧补丁（那时才需要下面的旧脏写注意事项）。O1 上有
   两条路径：v3.3.7.2 影子模式（仅两代精确内核）会在 `insmod` 前把私有内存副本里
   tiann LKM 的 `sys_enter` 注册调用改写成 `mov w0,#0` 并清除该 `CALL26` 重定位（`R_AARCH64_NONE`），加载 LKM 与 `o3ksu_shadow.ko`
   垫片、影子表接管分发后才允许注册 handler（真实 `sys_call_table` 不写，失败
   自动 `delete_module("kernelsu")`）；回退路径（宽松内核 / 垫片缺失或失败 /
   非 tiann 管理器）则完全跳过 LKM（`O3P_NOKSU=1`），root 只经 rootd 提供。
   v3.3.5 / v3.3.6 没有影子模式，在 O1 上始终跳过 LKM。
4. 加载一个小型 GPL-2.0 **status companion** 模块（`o3selhide.ko`，v4.3.2 公开
   发布包为 256,344 B / `a3989ffc…`；此前公开基线 v4.2.1 为 v9 237,752 B）：App 先把它从 APK `assets` 经 stdin 推到
   `/data/local/tmp/o3selhide.ko`，载荷在取得 root 之后、加载 KernelSU **之前**
   用 `finit_module` 加载（参数默认 `hide_self=1 filter_ksu=1 min_uid=10000 enable_lsp=0`）。
   它不参与提权，只做 status 层隐藏、SELinux 写入过滤与 `access` 响应 `seqno`
   改写（见下文）。
5. **只在打开 wacom 链开关时**：wacom 链会临时改写内核全局状态——第 1 次 UAF
   写 `panic_on_oops=0`，随后写 `selinux_state+1` 置 permissive，再把全局
   `file_systems` 头指向链内的伪造结构（用于 `/proc/filesystems` 任意读）；
   然后写当前进程的 `cred`（`real_cred` 高 2 字节同时被覆盖）并加载
   `fixcred.ko` 修复，再加载 `fsfix.ko` 还原 `file_systems` 并校验，最后加载
   companion 与 KernelSU LKM。默认链的写操作（本节第 1–2 条）不参与。

除了以下文件，不写磁盘：

- `/data/local/tmp/o3p_<millis>.bin`（App 复制的载荷，模式 0755）与
  `/data/local/tmp/o3p_ksu.ko`（运行时重定基后的 LKM，模式 0644；内置 LKM 本身
  未改，v3 既不补 `.init.text` 也不改字节，只按当前 slide 重写 UNDEF 符号地址），
- `/data/local/tmp/o3p_rootd.log`（模式 0600）与 proof 文件
  `/data/local/tmp/o3p_proof.txt`（经 `sh` 重定向写入，模式 0666 再受 umask），
  以及 `/data/local/tmp/o3p_stage.txt`（模式 0644），
- 中止标记 `/data/local/tmp/o3p_safe_abort`（`SAFE_ABORT` 时写入，重启后仍在，
  可手动删除），
- 按需诊断文件：`/data/local/tmp/o3p_insmod.out`、`/data/local/tmp/canary_t34`
  （模式 0666，stage-0 探针），可选的 `o3p_sd.log`、`o3p_post.sh` /
  `o3p_post.out`，
- status companion：`/data/local/tmp/o3selhide.ko`（v4.3.2 公开发布包 256,344 B；App 从
  APK `assets` 推出，模式 0644，随后由 payload 在 KSU 之前 `finit_module` 加载），
- wacom 链（仅在开关打开时）：`/data/local/tmp/o3w/o3w`（0755）、`fixcred.ko`、
  `fsfix.ko`、`ksu_relink`（App 从 APK `assets` 推出）、`ksu.ko`（从载荷内置
  blob 切出的 KernelSU LKM，0755）、`o3w.log`（链日志）、`o3w_proof.txt`、
  `o3w_child.txt`、`o3w_exec.txt`、`fsfix_re.ko`、`companion_re.ko`、`ksu_re.ko`
  （`ksu_relink` 重链接后的副本）；该目录不随默认链创建，重启后可手动删除，
- O1 影子模式专用：`/data/local/tmp/o3ksu_shadow.ko`（垫片，19,288 B）与
  `/data/local/tmp/o3shadow_report.txt`（LOAD 后写的诊断报告，含 `/proc/modules`
  与 enforce/uptime 摘要），
- App 外部文件目录下的可选日志。

## 已知副作用

### status companion 的隐藏与过滤（v4.0.1 起；v4.1.0 扩展；v4.1.1 补齐 access seqno；v4.3.0 起增加门控、v4.3.2 公开发布；v4.3.2 修正 self execmem）

v4.0.1 首次把 `o3selhide.ko`（GPL-2.0，随 APK assets 分发）打包进发布 APK；v4.1.0
的 v4 版本增加两个能力：

- **`hide_self`**：模块 init 后把自己从 `/proc/modules` 与 `/sys/module` 的链表中
  摘除（`kobject_del` + `list_del_init`），摘除后 printk。隐藏是**单向的**：摘除
  之后不能安全 `rmmod`，只能重启清除。
- **`filter_ksu`**：kprobe `selinux_transaction_write`，把内部写 `context` /
  `access` 的 write-op 调用重定向到自己的分发器；对 **App uid ≥ 10000** 且写入
  buffer 前三个字段含 `"ksu"`（3 字节，大小写不敏感）的 `context`/`access` 写入
  原地改写成等长 `"zzz"`，其余转发给原函数（v29 起不再返回 `EINVAL`）。
- 保留 v4.0.1 的 status 页伪造：kretprobe `sel_open_handle_status` 按
  `fake_all` / `min_uid` 给指定 uid 返回伪造的 status 内容。
- **`access` 响应 seqno 改写（v4.1.1）**：`access` 的 write handler 返回后，对
  App uid ≥ 10000 把 av_decision ASCII 响应的 `seqno` 字段改写为干净启动值 1
  （KernelSU 注入规则后真实值为 2）。只改这一个 token，不改变策略判定结果、
  `allowed` / `auditallow` / `auditdeny` / `flags` 字段与响应长度。
- **`enable_lsp` 加载期门控（v4.3.0 起；v4.3.2 公开发布）**：默认 0；只有 App 在 fingerprint
  含 `/yingtian/` 或 `/lhasa/` 且内核精确等于
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` 时传 1。门控打开后
  才增加 LSPosed 入口改写、apk_data `FILE__EXECUTE`（0x4000）清零，以及
  `system_server/self` process 的 `PROCESS__EXECMEM`（0x02000000）单 bit 清零
  （保留 fork/getsched 等 self 位）；两个入口 kprobe 整体注册，任一失败或 tx filter
  不可用都会回滚到 v9 行为（`lsp_state=-1`），不留半套改写。lhasa 只有同内核静态
  证据、无独立真机运行。详见 `docs/COMPANION-COMPATIBILITY.md`。

v4.3.2 的真机回归（2026-12-04，单台 `yingtian`：冷启动 → 手动 Shizuku → wacom →
LSPosed 软重启）：`o3w.log` 出现 `COMPANION_PARAM=min_uid=10000 enable_lsp=1` 与
`COMPANION_MODULE_LIVE=1`，设备上的 companion KO 为 `a3989ffc…`；Duck Build 1159 为
**2 DANGER（Dangerous Apps、TEE）/ 2 WARNING / 20 READY**，SELinux 与 LSPosed
CLEAR，`system_server/self execmem` 与 `apk_data execute` 均 DENIED/DENIED，
DirtySepolicy `compatibility=OK` / `Invalid=0`；春秋 Native check-Eros 4.6.4
只剩“USB 调试已开启”warning，原 `dsp_bypass system_server/self scrubbed
verdict` 未再出现；Maple 现场观察 335/335。TEE 与 Dangerous Apps 属第三方/设备
判定，**不能宣称检测器整体 CLEAN**；以上是单机单次冷启动 + 软重启证据，不是
成功率或独立复现。

**边界（不要夸大）：**

- 只覆盖 status 层与含 `"ksu"` 的 SELinux `context` / `access` 写入；不隐藏
  `/data/adb`、`/proc/modules` 里的 KernelSU 自己、其它内核符号或 kallsyms。
- `filter_ksu` 只对 App uid ≥ 10000 生效；shell / root 域不受影响。
- 必须在 **KernelSU 之前**加载；在官方 KernelSU LKM 下同样生效，顺序反过来就无效。
- 它是一个额外的内核模块（taint 同样计入）；`hide_self` 之后用户态无法确认或卸载它。
- 维护者在 `yingtian` / OS4.0.21 上实测（春秋 Native check-Eros；v4.1.0 为 8 → 6，
  v4.1.1 为修复前 7 → 6 = 干净启动基线），属于单设备单检测器测量，不是通用反检测
  保证；O1 上尚未测试。

### 可选的 wacom 链：攻击面与恢复边界（v4.2.0，实验性）

只有在 App 里打开“实验性 Wacom 内核链”开关（默认关闭，开启前有警告确认）时，
载荷才会在默认链之前转入这条链；O1 profile 下 App 隐藏该开关。它与默认链
**互斥**：不会同时执行两条提权路径。

链内对内核的临时改写（全部是 per-boot 内存状态）：

- `panic_on_oops = 0`：cred 替换瞬间的 `real_cred` 短暂无效，置 0 可避免直接
  重启设备；
- `selinux_state.enforcing = 0`（permissive）：避免 cred 过渡态触发 SELinux hook；
- 全局 `file_systems` 链表头：临时指向链内伪造的 `file_system_type`，用于
  `/proc/filesystems` 任意读；
- 当前进程的 `cred`（同时覆盖 `real_cred` 高 2 字节）：由 `fixcred.ko` 在内核
  上下文修复；随后 `fsfix.ko` 还原 `file_systems` 并读 `/proc/filesystems` 校验
  （`FS_RESTORE OK`）。

恢复边界：

- `file_systems` **一定**在加载 companion / KernelSU 之前还原并校验；`FS_RESTORE
  FAIL` 时链停止后续加载（不会在一个被改写的内核状态上继续加载模块）。
- SELinux 是否回到 Enforcing 取决于后续 KernelSU LKM 的加载：成功时 KSU 会把
  SELinux 恢复为 Enforcing（`yingtian` 实测终态 Enforcing）；失败时可能停在
  Permissive，重启恢复。
- `panic_on_oops`、`selinux_state`、`file_systems` 与 cred 都是内存状态，**重启
  即清空**；链不写分区、不改 `vbmeta`。
- 失败代价通常是“需要重启一次”，而不是持久损坏；但实验性链仍有 panic 风险，
  只在能接受重启的设备上启用。
- 该链不创建僵尸进程、不使用 POSIX timer，因此没有默认链“僵尸被 init 收尸 →
  `rb_next` panic”的失效模式；但链内仍有 UAF 触发，失败仍可能 panic。

攻击面：这条链不新增持久化面，也不新开 App 可达的内核入口；它只是把默认链
已经拥有的“内核任意写”能力换了一条触发路径。开关本身是 App 里的用户选择，
不是安全边界。实现与移植记录见 `docs/research/CVE-2026-99491.zh-CN.md`。

### 旧 policycap 污染（仅 `O3P_SELDIRTY=1`）→ 开启 enforcing 时断网

v3 默认不碰 `policycap[]`。只有旧的脏写（`O3P_SELDIRTY=1`）无法保留它，此时重新
开启 SELinux 强制模式（任何 `setenforce 1`）会让 Wi-Fi 发送路径卡死：`wlan0` TX
冻结、RX 继续、所有流量失效。恢复：

- `setenforce 0`（需要有 `CAP_MAC_ADMIN` 的上下文，例如 KernelSU 的 `su`），或
- 重启（清除污染；root/KSU 丢失）。

v1.8–v2.1 会探测并告警、提供一键 `su -c setenforce 0`；v3.0 已移除，因为默认
路径不再污染 `policycap`。

### 全局 Permissive SELinux（旧路径，以及 O1 回退路径）

v3 默认终态是 Enforcing、MAC 开启。有三种情况会让设备停在 Permissive：旧
`O3P_SELDIRTY=1` 路径（或手动 `setenforce 0`）下的 yingtian/lhasa；O1 的
**rootd 回退路径**（stage 0 清掉 enforcing，且没有加载 LKM 去恢复它）；以及 O1
影子模式失败回退后的同一次运行。v3.3.7.2 起（v4.1.0–v4.2.0 保持）影子模式**成功**时，由载荷在垫片生效后
自己写回 `/sys/fs/selinux/enforce`（`SELINUX_RESTORE rc=0 enforce=1`），把 SELinux
拉回 **Enforcing**（与 v3.3.6 及更早的 O1 行为不同；该能力已有 2026-11-15
`jinghu` / OS4.0.5.0 一次社区实测，维护者未独立复验）。MAC 关闭期间：

- SELinux 域隔离消失；本地 App 被攻破后更容易变成 root（tracefs/kprobe 接口是
  0777，只靠 SELinux 拦着）。
- 某些系统组件行为会变（例如日志里观察到 zygote/`powerkeeper` 的
  `selinux_android_setcontext` 失败）。
- 可检测：`getenforce`（回退路径上 O1 没有 KernelSU 管理器，`getenforce` 打印
  `Permissive`，重启前没有东西会恢复 Enforcing；影子成功后为 `Enforcing` 且
  KernelSU 管理器显示工作）、KernelSU 管理器的“宽容模式”标记。

这不是日常主力机该有的姿态。用完请重启。

### 内核 taint / ABI 错配

KernelSU LKM 是上游为 `android17-6.18`
（`6.18.32-4k-g47cc22554442-dirty`）构建的，却加载在 `6.18.21-…` 上。运行时
重链接绕过了符号/CRC 命名空间检查；模块处于 tainted 状态（`/proc/modules` 里的
`(O)`）。请把它当研究环境，而不是生产级 root。O1 的 rootd 回退路径不加载 LKM，
因此该 taint 不适用；但 **O1 影子模式（v3.3.7.2 起）会加载同一个重链接的 tiann LKM**
并加装 `o3ksu_shadow.ko` 垫片（kprobe + 复制的 syscall 表），该 taint 与 ABI
风险在影子路径上同样存在；影子模式只被社区在 `jinghu` / OS4.0.5.0 上实测过一次
（维护者未独立复验），长期稳定性未知。v3.3.7.3 起普通路径另外内置 SukiSU-Nova LKM（tag 4，619,984 B；v4.1.0 仍保持），它同样经运行时重链接加载、只有静态符号检查
（259 个未定义符号 `missing=0`），**没有在真机上加载过**；其 ABI/taint 风险与
tiann/Next/Ultra 相同。v4.0.1 起还会加载 companion 模块（GPL-2.0、源码在仓库），
它是本仓库自有代码而非内核自带模块，taint 标志同样计入。

### reclaim v2 的失败安全边界（v3.3.7.4 起；默认链在 v4.0.1–v4.2.0 沿用）

v3.3.7.4 把页回收改成多轮 reclaim（默认 socketpair skb spray，新增 pipe 引擎），
并把“确认不了受害页归属”的结局从直接 `release_task()` 改为 **`SAFE_ABORT`**。
v4.0.0.0 的载荷与 v3.3.7.4 逐字节相同，v4.0.1–v4.1.2 只为 companion 暂存与
O1 fork 选择改了载荷外层（`libo3p.so` 2,134,284 B sha256 `4af538d9…`），v4.2.0
再加可选 `wacom_chain()`（`libo3p.so` 2,135,876 B sha256 `59b396a8…`，默认链
不经过该函数），reclaim 与 `SAFE_ABORT` 的实现和默认值从未改变，因此下面这些安全
边界的口径完全不变：

- 载荷打印 `SAFE_ABORT reason=… zombie=1 reboot_required=1`、写
  `/data/local/tmp/o3p_safe_abort`，并**抱着僵尸进程直到设备重启**。App 随即把
  按钮改成“重启设备后重试”，并用 `boot_id` 判断：设备重启前禁止再次运行；同时
  提示重启期间可能出现一次系统异常重启（保护机制的预期表现）。
- 这**不是**“失败永远安全”。若持有僵尸的载荷被杀（手动重启、OOM、force-stop），
  僵尸被 reparent 给 init，init 的 `wait4` 仍可能命中损坏的 timer 树而 panic
  （2026-11-16 22:22 的 `PID 1 Comm: init`、`rb_next` panic 即此类）。中止后请按
  App 提示重启，不要连续重跑。
- `O3P_LEGACY_REAP=1` 仅用于调试、恢复旧的（不安全）直接释放行为，**不要**在
  生产路径使用；`QUEUE_EMPTY` 变体改为 benign 重试。
- 实测（维护者在 `yingtian` / OS4.0.21）：10 次冷启动 8/10 成功、2 次
  `SAFE_ABORT`（均 `NO_RECLAIM`）、未见 panic；冷启动 80% 未达 ≥90% 目标，失败
  主因是受害页从未归还 buddy，完整数据见 `docs/research/SUCCESS-RATE.md`。

### 残留文件与标签

正常运行时，`/data/local/tmp` 里创建的文件会得到
`u:object_r:shell_data_file:s0`，没有问题。被废弃的“零写”实验
（`initialized=0`）期间创建的文件会停留在 `u:object_r:unlabeled:s0`，在
enforcing 下 shell 无法读取/删除。在非 enforcing 且拿到 root 的 boot 里可以批量
修复：

```sh
chcon -R u:object_r:shell_data_file:s0 /data/local/tmp
```

或者删掉重建；标签是持久化的 `security.selinux` xattr。

### Seccomp 观测

在目标机上实测（干净冷启动）：`init`、`adbd`、`zygote64`、Shizuku server 与
rootd **没有 seccomp 过滤**；`system_server`、`systemui` 与普通 App 是 2/1。
本仓库不改变任何进程的 seccomp 状态 —— 这是 Android 侧的设计属性，这里记录
只是因为它影响可利用性。

## 恢复 / 清理清单

1. 如果网络坏了，先 `setenforce 0`（或重启）。
2. 删除测试产物：`rm -f /data/local/tmp/o3p* /data/local/tmp/o3selhide.ko
   /data/local/tmp/o3ksu_shadow.ko /data/local/tmp/o3shadow_report.txt`（需 root），
   跑过 wacom 链的话再 `rm -rf /data/local/tmp/o3w`；卸载 APK；若 App 装过
   KernelSU 管理器，也一并卸载。
3. 重启：SELinux 回到 Enforcing、`selinux_state` 完好、没有 root。若上次跑过
   wacom 链，重启同时清空它临时改写的内核状态（`panic_on_oops`、permissive、
   `file_systems`、cred），重启后 `getenforce` 应为 Enforcing、
   `head -1 /proc/filesystems` 应正常（`nodev` + `sysfs`）。
   若上次以 `SAFE_ABORT` 结束：必须先重启（App 会在重启前禁止重跑），重启后
   确认 `getenforce` 与网络正常，再 `rm -f /data/local/tmp/o3p_safe_abort`。
   `o3selhide` 已 `hide_self`，不能依赖 `rmmod` 或 `/proc/modules` 判断；重启
   即清除（残留的 `/data/local/tmp/o3selhide.ko` 文件可手动删除）。
4. 如果你给某些 App 授予过 KSU 超级用户，`ksud`/管理器允许列表在 `/data/adb`
   下且能跨重启保留 —— 用管理器移除，或在你安装过的情况下执行
   `rm -rf /data/adb/ksu /data/adb/modules`。

## 报告

在未读 `docs/history/CVE-2026-98260_FEASIBILITY.md` 之前，请不要把本工作当作漏洞提交给
小米的赏金计划；底层漏洞（`CVE-2026-98260`，以及更早的
`CVE-2026-64560`/`CVE-2026-49881`）都在该文件里记录了上游修复引用。

v4.2.0 的可选 wacom 链基于公开的 HID wacom UAF 家族（CVE-2026-99491 同域问题），
是针对本设备内核的**独立实现**，不是上游 PoC 的复现或移植；自研记录、与公开
PoC 的对比及移植日志见 `docs/research/CVE-2026-99491.zh-CN.md`。向厂商报告时
请区分“上游 CVE”与“本项目自研利用链”。
