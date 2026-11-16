# 安全说明与威胁模型（中文版）

> 英文原版：[`SECURITY.md`](SECURITY.md)。若两者不一致，以英文版为准并同步本文件。

**适用范围：** v4.0.0.0（2026-11-17；载荷与 v3.3.7.4 逐字节相同）；旧 v1.7–v2.1 行为会单独标注。

v4.0.0.0 是“身份/打包”版本（液氧配色新图标与 UI + 主版本号），App 门禁与载荷字节同
v3.3.7.4，支持矩阵与威胁面不变；本文件的威胁模型、副作用与恢复清单对
v4.0.0.0 全部适用，没有新增攻击面。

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
- O1 影子模式（v3.3.7.2 起，v4.0.0.0 保持）下自定义 `.ko` 被禁用：影子垫片依赖内置 tiann v3.3.1 LKM
  的符号与行为，换模块会让影子表契约失效，因此 App 直接拒绝并提示
  `O1 影子模式不支持自定义内核模块`。
- 识别到 O1 机型时，App 会在启动载荷前要求两步风险确认；这只是防止误触的
  提醒，不是安全保证。
- v3.1.1 起选中的模块会持久化在应用专用 files 目录（外部存储 `Android/data/o3.st.root1/files`，`custom-ko.ko` +
  `custom-ko.meta`），下次启动恢复，因此试过不可信模块后应长按模块行清除。
- 测试版（历史：v3.2.1-console / v3.3.5-o1-test）还带一个隐藏的 root 控制台
  （长按版本行）：通过三道不可跳过的
  确认后可经 rootd socket 执行任意命令。它不新增权限（正式版本来也能启动载荷），
  但把 root 命令执行缩短到一次手势；隐藏入口不是安全边界，正式版（含 v3.3.6 /
  v3.3.7.2 / v3.3.7.3 / v3.3.7.4 / v4.0.0.0）则完全不含控制台代码。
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
  实现，可能影响 UAF 时序。v3.3.7.2 起（v4.0.0.0 保持）增加**影子 syscall 表模式**：只在上述两个精确
  内核构建上启用，载荷先 NOP 内置 tiann v3.3.1 LKM 的 `sys_enter` 注册调用
  （`CALL26`），加载 LKM 后加载 `o3ksu_shadow.ko`，由垫片把 `sys_call_table`
  复制进模块内存、以 kprobe 把 `invoke_syscall` 分发重定向到影子表，最后才让垫片
  注册 KSU 的 handler。**真实 `sys_call_table` 从不被写入**；垫片失败时载荷
  `delete_module("kernelsu")` 回滚，不留 `-ENOSYS` 窗口，App 回退到 rootd 路径。
  影子模式**只有这一次社区实测成功**，维护者未独立复验，重启后复测与旧代影子模式
  均未验证。宽松内核、垫片资产缺失、
  非 tiann 管理器或垫片失败时回退到 `O3P_NOKSU=1` + `@o3p_rootd`：不加载 LKM，
  无管理器 / `/system/bin/su`，SELinux 终态 Permissive；影子模式成功时 SELinux 由
  载荷自己写回 `/sys/fs/selinux/enforce`（`SELINUX_RESTORE rc=0 enforce=1`）回到
  **Enforcing**（LKM late-load 的 `setenforce(true)` 已被 `KSU_SE_NOP` 中和）。
  O1 上自定义 `.ko` 会被
  拒绝（影子模式尤其明确禁用）。宽松门禁还接受 OS4.0.x 中
  `6.18.21-android17…-4k` 系列的其他构建而不逐构建比对，沿用 O1 的
  `selinux_state` 地址；静态地址若移动，可能把内核写落到错误页。**v3.3.5 及更早
  版本在新代 OTA 上会失败**（旧 `selinux_state` 地址落在 `selinux_avc` 内部而不是
  清 enforcing），新代必须用 v3.3.6+；v3.3.6 没有影子模式，要 KernelSU 需
  v3.3.7.2 起（当前 v4.0.0.0，载荷与 v3.3.7.4 逐字节相同）。每次运行都可能 panic/启动循环，只在自己拥有且能恢复的设备上测试；见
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
- O1 影子模式专用：`/data/local/tmp/o3ksu_shadow.ko`（垫片，19,288 B）与
  `/data/local/tmp/o3shadow_report.txt`（LOAD 后写的诊断报告，含 `/proc/modules`
  与 enforce/uptime 摘要），
- App 外部文件目录下的可选日志。

## 已知副作用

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
影子模式失败回退后的同一次运行。v3.3.7.2 起（v4.0.0.0 保持）影子模式**成功**时，由载荷在垫片生效后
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
（维护者未独立复验），长期稳定性未知。v3.3.7.3 起普通路径另外内置 SukiSU-Nova LKM（tag 4，619,984 B；v4.0.0.0 仍保持），它同样经运行时重链接加载、只有静态符号检查
（259 个未定义符号 `missing=0`），**没有在真机上加载过**；其 ABI/taint 风险与
tiann/Next/Ultra 相同。

### reclaim v2 的失败安全边界（v3.3.7.4 起，v4.0.0.0 沿用）

v3.3.7.4 把页回收改成多轮 reclaim（默认 socketpair skb spray，新增 pipe 引擎），
并把“确认不了受害页归属”的结局从直接 `release_task()` 改为 **`SAFE_ABORT`**。
v4.0.0.0 的载荷与 v3.3.7.4 逐字节相同，因此下面这些安全边界的口径完全不变：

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
2. 删除测试产物：`rm -f /data/local/tmp/o3p* /data/local/tmp/o3ksu_shadow.ko
   /data/local/tmp/o3shadow_report.txt`（需 root），卸载 APK；若 App 装过
   KernelSU 管理器，也一并卸载。
3. 重启：SELinux 回到 Enforcing、`selinux_state` 完好、没有 root。
   若上次以 `SAFE_ABORT` 结束：必须先重启（App 会在重启前禁止重跑），重启后
   确认 `getenforce` 与网络正常，再 `rm -f /data/local/tmp/o3p_safe_abort`。
4. 如果你给某些 App 授予过 KSU 超级用户，`ksud`/管理器允许列表在 `/data/adb`
   下且能跨重启保留 —— 用管理器移除，或在你安装过的情况下执行
   `rm -rf /data/adb/ksu /data/adb/modules`。

## 报告

在未读 `docs/history/CVE-2026-98260_FEASIBILITY.md` 之前，请不要把本工作当作漏洞提交给
小米的赏金计划；底层漏洞（`CVE-2026-98260`，以及更早的
`CVE-2026-64560`/`CVE-2026-49881`）都在该文件里记录了上游修复引用。
