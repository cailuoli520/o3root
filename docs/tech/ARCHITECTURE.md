# 架构设计

> English version: [`ARCHITECTURE.en.md`](ARCHITECTURE.en.md). 若中英文存在差异，以中文主版为准。

本文描述利用链以及 Android / KernelSU 的封装方式，当前代码基线为 **v4.4.4**（versionCode `40404`）。这里的一切都针对下面的目标配置档；常量与移植方法见[内核 profile](#内核-profile)。

- **默认 CVE-2026-98260 链与页回收（reclaim v2）**：自 v3.3.7.4 起冻结，O1 影子模式与双常量门控逻辑沿用至今；在 HyperOS Beta 内核（`gc3cd730ba182`）上因上游已合入修复而自动禁用且不静默回退。
- **可选 Wacom HID UAF 链（v4.2.0 起；v4.4.3 扩展 Beta）**：支持旧 O3 `yingtian`（默认关闭）及 HyperOS `OS4.0.100.1` Beta 内核 `gc3cd730ba182`（唯一可行链路，通过 `o3w` `36,792 B` 的 `O3B_PROFILE` 与 `O3W_ALLOW_UNVERIFIED=1` 执行；`yingtian` beta 已本地实测，`lhasa` beta 仅静态候选）；启用后忽略自定义 `.ko`；v4.3.3 起在 O1 影子模式下显式强制禁用。
- **Status companion（`o3selhide.ko`）**：v4.4.3 升级至 `262,304 B / 7a98a707…`（新增 `selinux_inode_setxattr` 标签规范化 kretprobe，并在 v4.3.2 基础上保留 `enable_lsp` 入口与 `system_server/self` 单 bit `execmem` 清零）；App 侧开放用户可见开关与确认弹窗（`CompanionPolicy` + `CompanionWarning`），旧 O3 默认开、Beta 默认关、O1 固定关。
- **App 架构收口（v4.3.3–v4.4.4）**：`KernelPolicy` 联合内核/链路门禁、`RunStatus` 单一全量同步状态机、无前台服务的进程级单例 `PayloadCoordinator`、`AssetStore`、`LogStore` / `LogWriter`、`CustomKoStore`、`CompanionPolicy` / `CompanionWarning`、`DiagnosticsTask`、`ClickSupportedDevices` 适配详情弹窗、双链与 Beta 对称角标，以及平板横屏 42/58 双栏与 `WindowInsets` / 竖屏 `640dp` 居中适配；内置 `tiann/KernelSU` 回退至 `v3.3.1（32680）`；详见下方 [App 封装](#app-封装)。
- **早期公共版本注记**：v4.1.0–v4.4.2 历史细节见对应章节与 [`../../CHANGELOG.md`](../../CHANGELOG.md)，不再在文首堆叠跨版本说明。

## 目标 profile

| 项 | 值 |
|---|---|
| 设备 | 小米 `yingtian`（Pad 9 Pro Max，M367FC）；`lhasa`（Xiaomi 18 Fold）共享同一内核 |
| 固件 | 旧 O3：HyperOS `OS4.0.16.0`–`4.0.21.0.XBMCNXM`（yingtian）/ `OS4.0.26.0.XPNCNXM`（lhasa）；Beta：HyperOS `OS4.0.100.1`（Android 17） |
| 内核 | 旧 O3：`6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`；Beta：`6.18.21-android17-5-gc3cd730ba182-abogki587179908-4k`（arm64，4 KB 页） |
| bootloader | 锁定，verified boot green |
| 入口 | **shell 模式**的 Shizuku server（`uid=2000`，`u:r:shell:s0`），由 App 驱动 |
| 可选第二条链 | v4.2.0 起 wacom HID UAF（旧 O3 默认关闭；Beta 内核为唯一可行路径，`yingtian` beta 已本地实测，`lhasa` beta 仅静态候选） |

内核镜像的 sha256 为
`cde87cd70206f21db4359aa1148f5f68e693ffefb11108dffde99c07c8c5ad88`
（两个固件完全相同）。见 [`../history/exploration/OTA_4.0.16_KERNEL_REPORT.md`](../history/exploration/OTA_4.0.16_KERNEL_REPORT.md)。

## 漏洞：CVE-2026-98260

缺少上游修复 `acb03d388181`（“exec: Cleanup POSIX timers right after
de_thread()”）。在这个内核里，`begin_new_exec()` 中的 POSIX timer 清理仍然发生在
`exec_task_namespaces()` **之后**，而不是紧跟 `de_thread()` 之后。

触发过程：

1. 一个**非 leader** 线程 `B` 创建一个 `CLOCK_THREAD_CPUTIME_ID` 的 POSIX timer
   （`timer_create` + `timer_settime`）。
2. `B` 调用 `execve()`；`de_thread()` 交换 PID（`exchange_tids`）并释放旧
   leader，随后 timer 被 unhash，但它的 RB 节点仍挂在（此时已失效的）
   `timerqueue` 上。
3. exec 路径在 `exit_itimers()`/`posix_cpu_timers_exit()` 完成之前被打断，于是
   `k_itimer` 被释放（`kfree_rcu`），节点却还留着。
4. 父进程把 `B` 收成僵尸（`waitid(P_PID, ..., WEXITED|WNOWAIT)`），并用用户可控
   内容回收被释放的 order-1 slab 页。
5. 回收僵尸（`release_task` → `posix_cpu_timers_exit` →
   `cleanup_timerqueue` → `timerqueue_del` → `rb_erase`）时，对回收页里的节点
   执行第二次 `timerqueue_del`。

## 写原语

`rb_erase()` 的“有左子、无右子”分支：

```
ldr  x9, [x0]        ; pc = node->__rb_parent_color
ands x8, x9, #-4     ; parent = pc & ~3
str  x9, [x10]       ; *(node->rb_left) = pc        <-- 任意 8 字节写
...
ldr  x9, [x8, #0x10] ; 解引用 parent->rb_left
```

伪造节点给出：

- `[N]      = V`  （要写入的值）
- `[N+0x08] = 0`  （没有右子 → 走上面的分支）
- `[N+0x10] = S`  （目标地址）

约束：

- `parent = V & ~3` 会被解引用。要活着，`V` 必须是 `0`（parent 0 → 提前返回）
  或我们可控的可读地址（例如 perf 页的内核 VA）。因此这个原语只能安全地写
  **0** 或**指向受控页的指针** —— 不能写 `0x100` 这类任意常量。
- 第一次 erase 还会更新 `rb_next`/`head->rb_leftmost`；`[N+8] = 0` 与
  `[N+0x10] = S` 让第二次删除落在假节点上，只产生可容忍的 `WARN`（要求
  `panic_on_warn=0`）。

## 页回收（v3.3.7.4 起、v4.0.1–v4.2.0 沿用的 reclaim v2）

UAF 触发后需要把已释放的 `posix_timers_cache` order-1 slab 页重新拿回来。v3.3.7.4
把它重做成多轮 reclaim，并保留原有的 socketpair skb spray 作为默认引擎；
v4.0.0.0 的载荷与 v3.3.7.4 逐字节相同，v4.0.1–v4.2.0 只为 status companion（v4.1.2 是 O1 选择器修复，v4.2.0 只加重建后的默认链与可选 wacom 分支）
增加了暂存与 `finit_module` 调用（`libo3p.so` 2,134,284 B sha256 `4af538d9…`，
`o3p.bin` 95,560 B sha256 `d565ac11…`），reclaim 与 `SAFE_ABORT` 的实现和默认值
没有改动，因此下面的行为完全不变：

- 轮次与节奏：`O3P_ROUNDS`（默认 32 轮）、`O3P_ROUNDMS`（默认 80 ms，轮间等待）、
  每轮 churn 次数 `O3P_CHURN_ROUND`（默认 1500）。
- pipe 引擎：`O3P_RECLAIM=1` 启用、`O3P_PIPES=1024` 个 pipe，每个 pipe 每轮覆盖
  2 页（整 8 KiB 页可写）。当伪造节点落在 skb 窗口之外的已知偏移时，载荷打印
  `BAD_OFFSET_REPAIR off=0x… k=… -> pipe coverage` 并自动切到 pipe 覆盖继续，
  而不是直接 abort。
- **SAFE_ABORT**：仍无法确认受害页归属时**绝不** `release_task()` 一个其 timer 树
  引用未拥有页面的任务——打印 `SAFE_ABORT reason=… zombie=1 reboot_required=1`、
  写 `/data/local/tmp/o3p_safe_abort`，并抱着僵尸直到设备重启。
  `O3P_LEGACY_REAP=1` 仅用于调试、恢复旧的（不安全）释放行为；`QUEUE_EMPTY`
  变体改为 benign 重试。
- 诊断：`O3P_TRACE_RECLAIM`、`O3P_NO_ROTATE` 控制 trace 与轮转行为；trace probe
  生命周期已修复，`free_slab` 统计不再失真。
- 实测（维护者在 `yingtian` / OS4.0.21 上）：10 次冷启动 8/10 成功、2 次
  `SAFE_ABORT`（均 `NO_RECLAIM`）、未见 panic；完整数据见
  [`../research/SUCCESS_RATE.md`](../research/SUCCESS_RATE.md)。后续版本沿用该记录（reclaim 配置未变，未做新的成功率优化，已按 SLUB 分析冻结）。

`SAFE_ABORT` 只把风险延后：若持有僵尸的载荷被杀（手动重启 / OOM / force-stop），
僵尸被 reparent 给 init，init 的 `wait4` 仍可能命中损坏的 timer 树而 panic。

## 两个阶段

载荷每个阶段都完整重跑一遍 UAF/回收周期（`g_ntg = 2`）：

### stage 0 —— SELinux 状态

- v3 默认（两段式）：`S = SELINUX_STATE_STATIC + slide - 7`，值 `0` —— 8 字节
  非对齐零写，清 `enforcing`（同时清相邻 `notif_lock` 的 pending/tail 字节），
  `initialized`/`policycap[]` 原样保留（实测 `state=0x0100000101010100`）。
- 旧路径 `O3P_SELDIRTY=1` 仍用旧的脏写（`V = fakekva | 0x100`）：同样清
  `enforcing`，但 `policycap[]` 变成地址垃圾——permissive 下无害，一旦回到
  Enforcing 就破坏 socket 检查。

### stage 1 —— 凭据

- `S = task_struct.cred (PTASK + 0x908)`，`V = perf_page_va`
- perf 页里放一个伪造的 `struct cred`：uid/gid/euid/fsuid = 0、full caps
  （`0x1ffffffffff`）、`security` 指向进程原来的 SELinux blob（保持
  `u:r:shell:s0`）、合法的 `user_ns`、`group_info`、`ucounts`。
- 回收完成后，载荷修复该页（`repair_fake_cred`），进程变成 root + full caps。

`real_cred`（0x900）**不会**被替换。任何进程内 `commit_creds()` 都会 BUG
（`task->cred != task->real_cred`），所以模块由 **fork 出的 `sh`** 执行
`insmod` 来加载（新的 exec 会让 cred 一致），而不是进程内 `finit_module`。

## KASLR slide

在 `__arm64_sys_getpid` 上挂 kretprobe，读取父进程的 `task_struct.cred` 指针；
从 cred 读 `user_ns`，然后：

```
slide = leaked_user_ns - 0xffffffc0826d10d8   (INIT_USER_NS_STATIC)
```

slide 会用内核 VA 的对齐规则校验，并复用于所有静态地址，包括内置的 KernelSU
LKM。

## KernelSU 加载

1. 预编译 LKM 以 v2 容器追加在载荷之后（每项 24 字节条目表 + `O3KSKM02`/count
trailer；旧的单 LKM `O3KSKO01` trailer 仍可读）。v3.3.7.3 起容器有**四种**（v4.1.0–v4.2.0 不变）：
KernelSU v3.3.1（tag 1，375,328 B）、KernelSU-Next v3.4.2（tag 2，473,552 B）、
旧 SukiSU-Ultra v4.2.1-r2（tag 3，569,752 B，旧管理器专用、冻结）、
**SukiSU-Nova v3.0.0**（tag 4，619,984 B，sha256 `823a82a7…`，新管理器专用）。
加载前载荷扫描 `/data/app` 识别已装管理器，顺序为 `me.weishu.kernelsu` → 1、
`com.rifsxd.ksunext` → 2、`com.sukisu.nova` → 4、`com.sukisu.ultra` → 3（两个
SukiSU 管理器同时安装时优先 Nova；`O3P_KSU_FORK` 可覆盖：`tiann` / `next` /
`sukisu` / `sukisu-nova`（或 `nova`）），只切出对应 LKM；应用做同样探测并把 fork
传给载荷。注意 SukiSU 在 v3.0.0 更名 SukiSU-Nova 并把内核 UAPI 升到 6：Nova
管理器只与 UAPI 6 的 Nova LKM 配对，旧 Ultra LKM（UAPI 5）只与旧管理器配对，
两者互不兼容。
2. 主路径 —— **运行时 kallsyms 解析**：`kallsyms_patch()` 遍历 LKM 的
   `.symtab`，收集所有未定义符号名；保存并临时把 `/proc/sys/kernel/kptr_restrict`
   写成 `0`，经 `/proc/kallsyms` 解析每个名字，并把符号改写成 `SHN_ABS` +
   运行时地址；加载前必恢复原 `kptr_restrict`。这样就不再依赖构建期的
   `vmlinux.elf`；实测分别解析 225（tiann）、227（KernelSU-Next）、245
   （SukiSU）个未定义符号，全部命中、0 缺失。
3. 回退路径 —— **离线重链接表**：`O3P_RELINK_ONLY=1`（或 kallsyms 缺失）时，
   使用内置的 248 个 KernelSU 符号并集（来自上游各 fork），把每个未定义符号
   改写为 `vmlinux_addr + slide`。这同样绕过模块符号命名空间检查、
   `TRIM_UNUSED_KSYMS` 导出限制、受保护符号与 CRC。
4. 只有旧路径（`O3P_CODEPATCH=1`）才改这一条指令：解析 `.rela.init.text`，找符号为 `setenforce`
   的重定位，改写 `r_offset - 4` 的 4 字节（`mov w0,#1` → `mov w0,#0`；
   `.init.text` 段内偏移 tiann/KernelSU-Next `+0x144`、SukiSU `+0x178`；
   日志打印的是文件绝对偏移，这几次构建分别 0x22144 / 0x37144 / 0x3e178）。
   重定位无法解析时回退到唯一扫描。这样模块 init 期间**不会**调用
   `setenforce(1)`。（改 `bl setenforce` 调用点是不可行的：CALL26 重定位会
   在加载时重写这 4 字节，导致未定义指令 / 模块卡在 `coming`。）
5. 把 LKM（旧路径：已打补丁；v3：未修改）写到 `/data/local/tmp/o3p_ksu.ko`，然后
   `fork()` + `exec("/system/bin/sh","-c","insmod ...")`，等待并确认
   `/proc/modules` 里有 `kernelsu`。

已在 `6.18.21` 上按三种管理器镜像验证（分别只装 KernelSU v3.3.1 / 仅
KernelSU-Next v3.4.2 / 仅 SukiSU v4.2.1-r2）：每次冷启动应用都识别出管理器，
容器切出对应 LKM（写入 `/data/local/tmp/o3p_ksu.ko` 的大小分别为 375,328 /
473,552 / 569,752 B），模块 `Live`、SELinux 仍 Permissive（v2.x 时代）、Wi‑Fi
正常，且对应管理器被拉到前台。
v3.3.7.3 新增、v4.1.0–v4.2.0 仍保持的 SukiSU-Nova LKM（tag 4）**没有**加入上述实机验证：它只有静态
兼容性检查（259 个未定义符号在三个 6.18.21 内核符号表中全部存在、`missing=0`；
vermagic flags 与 6.18.32 一致），**未在真机上加载过**；旧 Ultra LKM 的镜像
验证也只覆盖旧 `com.sukisu.ultra` 管理器。

### v3 默认（两段式，无 init 补丁）

自 3.0 起，利用改为两次独立 reap（分别写 `selinux_state-7` 与 `task_cred`），
KernelSU 用运行时 kallsyms 加载器、**不打 init 补丁**。`policycap` 保持干净，
所以 KSU 自己的 `setenforce(1)` 无害：设备停在 Enforcing、Wi‑Fi 正常、管理器
正常打开。`KSU_CODEPATCH skip` 是预期日志行；`O3P_CODEPATCH=1` 可回退旧补丁。

### v3.1 —— 用户自选 LKM

应用可以加载操作者选择的 `.ko`，替代内置 blob：

1. `Main` 打开文档选择器（`ACTION_OPEN_DOCUMENT`，任意 MIME），最多读 8 MB，
   `CustomKo.validate()` 解析 ELF 头与 `.modinfo`：64 位小端 AArch64
   `ET_REL`、`name=kernelsu`、`vermagic` 的内核系列等于
   `System.getProperty("os.version")`（6.18）。系列不同是硬失败；同为 6.18
   但构建不同只是警告（内置 LKM 就是 6.18.32 构建、跑在 6.18.21 上）。
2. 验证失败时应用弹窗提供“退回自适应”（清空选择，推荐）、“仍然尝试”
   （强制使用，载荷仍会再校验）与“取消”；警告则写日志后接受。
3. `PayloadRunner` 把字节写到
   `/sdcard/Android/data/o3.st.root1/files/custom-ko.ko`，再由 Shizuku shell
   复制到 `/data/local/tmp/o3p_custom_<millis>.ko`（外部副本不可读时退回 stdin
   管道），然后为载荷设置 `O3P_CUSTOM_KO`。
4. `ksu_load()` 读取该文件、再次执行 `ko_validate()`；通过则走正常的
   relink/`insmod` 流程。文件不可读、被拒绝或模块没有出现在 `/proc/modules`
   时，打印 `CUSTOM_KO fallback` 并改为加载内置自适应 LKM。

v3.1.1 起选择会持久化：`Main` 把字节写到 `<files>/custom-ko.ko`，另写两行的
`<files>/custom-ko.meta`（强制标志 + 显示名），`onCreate` 时恢复；不再通过校验且
未强制的文件会被删除，长按模块行（`LongClearKo`）清除这两个文件。留在选择里的
`.ko` 下次运行仍会被执行。

模块名必须是 `kernelsu`（三个 fork 都用这个名字）。该检查只针对兼容性，不是
安全边界——见 [`../guides/SECURITY.md`](../guides/SECURITY.md)。

### v3.2 —— 日志框与测试版 root 控制台

`Main` 调用 `logView.setTextIsSelectable(true)`，并加了一个 复制 链接
（`ClickCopyLog`），把积累的日志整体复制到剪贴板；`scrollBottomNow()` 只在读者
距底部约一屏以内时自动滚动，因此不会打断阅读旧输出。

测试版（`BETA=1`）会编译一个终端界面，入口藏在版本行的长按里
（`ConsoleEntry` 经反射调用 `ConsoleGate.start`，正式版不会链接门禁类）。
`ConsoleGate` 依次弹出三个不可跳过的确认框——不可取消的风险框、复选框确认框、
以及只有输入恰好为 `I ACCEPT ROOT RISK` 才启用按钮的确认框——然后把一次性
token 放进 intent；`ConsoleActivity` 没有 token 会立刻结束。`ConsoleTask` 通过
`PayloadRunner.newProcess`（Shizuku shell，uid 2000）执行
`o3p --shell <cmd>`，它连到 `@o3p_rootd`（接受 uid 0/2000），返回 shell 输出加
`__EXIT=<n>`；Activity 去掉标记并显示 `[exit n]`。因此控制台依赖同一 boot 内
已经成功跑过载荷，本身不新开提权路径——只是 rootd 的瘦客户端。正式版不含控制台
类，manifest 里也没有 `ConsoleActivity`。

### v3.3–v4.0.0.0 —— O1（XRING）内核 profile

小米 O1 SoC 上的 `dijun`、`jinghu`、`violin` 目前有两代已分析内核：

- **旧代（OS4.0.0.x）**：三份 OTA 的该内核逐字节一致（42,936,832 B，
  `sha256 0d9917ca00657798e258889e258931b8b1fb0b2bbb8c0ad90e8c89ce517da0ac`），
  `Linux version 6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`
  （2026-07-28 构建），`selinux_state = 0xffffffc082958630`。
- **新代（OS4.0.5.0 / OS4.0.6.0）**：42,940,928 B，
  `sha256 1a971c836ff10b7f237adb01e2a0e30bfe72e43fb4fe7f460e7a9ad8067c267d`，
  `Linux version 6.18.21-android17-5-g284297031c53-abogki553682993-4k`，
  `selinux_state = 0xffffffc082959630`（2026-11-14 静态比对）。

与 v3.0–v3.2 使用的 yingtian 镜像对比：旧代 BTF 布局（`task_struct`、`cred`、
`k_itimer`、`selinux_state`）、config（只差 `CONFIG_DPM_WATCHDOG`）、
`begin_new_exec` 的 128 个调用顺序（POSIX timer 清理仍在
`exec_task_namespaces` 之后，说明 6.18.54+ 的修复 `acb03d388181` 不存在）完全
一致；`init_user_ns` 地址相同，只有 `selinux_state` 下移一页。新代静态比对显示
相对旧代只有 `selinux_state` 变化（落在 `0xffffffc082959630`，与 yingtian 常量
相同），`init_user_ns` 仍为 `0xffffffc0826d10d8`，因此 slide 公式与结构偏移继续
有效。

因此载荷运行时选基址：`selinux_state_static()` 先读 `O3P_SELINUX_PROFILE`
（App 对任何识别出的 O1 设备导出 `o1`；v3.3.6 起它只标记 O1，不再强制旧常量），
再按 `uname().release` 选代：包含 `g1d099fcb35e0` 或 `abogki538445360` 时用旧代
常量（`0xffffffc082958630`），包含 `g284297031c53` 或 `abogki553682993` 时用
新代常量（`0xffffffc082959630`），其余用 yingtian 常量；两个常量
（`SELINUX_STATE_O1_LEGACY_STATIC` / `SELINUX_STATE_O1_CURRENT_STATIC`）同时
编译进载荷。日志为 `SELINUX_PROFILE kernel=… base=0x… src=…`：`env` 表示 App
导出了 profile，`default` 表示未设环境变量但 release 命中 O1，
`env-default-current` / `uname-fail-current` 表示 release 未能识别、按新代常量
处理。slide 仍由 `init_user_ns` 推导，其他常量不变。`Main.checkFirmware()` 对三个
代号接受两代已分析 O1 内核（实验路径，两代都显示为“已分析构建”），也接受 O1 上
任意 `6.18.21-android17…-4k` 内核（宽松路径：沿用对应 O1 地址但未逐构建比对，
UI 给出更强警告）；系列外内核仍走原门禁。

验证状态：旧代已由社区在 Xiaomi Pad 7 Ultra（`jinghu` / OS4.0.0.16）实测成功
一次（v3.3.5 时代，2 次干净启动内拿到 `uid=0` + `@o3p_rootd`，<10 s；只覆盖
skip-KSU rootd 路径，维护者未独立复验，`dijun` / `violin` 未测）。新代在
2026-11-14 静态分析后，v3.3.7.2 的影子模式已由社区在 `jinghu` / OS4.0.5.0 上
**实测一次成功**（SELinux 最终 Enforcing、管理器显示 LKM 工作中；维护者未独立
复验，证据见 [`../evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md)）；v3.3.6 的双常量逻辑也随
这次首次真机运行执行。旧代影子模式、重启后复测、管理器授权/`su`/模块安装仍未
验证。v4.0.0.0 的载荷与 v3.3.7.4 逐字节相同，O1 路径未改，也没有新的真机
验证；`jinghu` / OS4.0.5.0 仍只有一次社区实测（2026-11-15，维护者未独立复验）。
测试者反馈 v3.3.5 在新代 OTA 上失败，原因是它只带旧常量
`0xffffffc082958630`，该地址在新内核上落在 `selinux_avc` 内部。主要风险：O1 的
`posix_cpu_timer_del` 是旧实现（`__rcu_read_lock` + `pid_task` +
`__lock_task_sighand`，yingtian 是新 `timer_lock_sighand` 版），可能影响 UAF
时序；以及 KernelSU LKM 的 `sys_call_table` 页补丁在 EL2 hypervisor 下无法落地
（该页只读）：O1 镜像具备 LKM 所需的全部 UNDEF 符号、`__versions` 为空且
`MODULE_SIG_FORCE` 未设置，但普通加载不可用，v3.3.5 / v3.3.6 因此完全跳过 LKM、
root 只由 `@o3p_rootd` 提供，v3.3.7.2 则改用下面的影子表。测试指南见 [`../guides/TESTING_O1.md`](../guides/TESTING_O1.md)。

### v3.3.7.2–v4.2.0 —— O1 影子 syscall 表（`o3ksu_shadow.ko`）

v3.3.5 / v3.3.6 在 O1 上完全跳过 KernelSU LKM：LKM 的 `stop_machine` 页补丁写不
进 EL2 保护的 `sys_call_table`，而它的 `sys_enter` tracepoint hook 却会把分发改
写到仍是 `__arm64_sys_ni_syscall` 的 `ksu_dispatcher_nr` 槽，造成持续 `-ENOSYS`。
v3.3.7.2 改用影子表，只有两代精确内核串会走这条路径：

1. App 仅在 `O1_KERNELS` 精确命中且 APK 内置垫片资产时启用影子模式
   （`o1ShadowActive`）；宽松内核、垫片资产缺失、非 tiann 管理器都回退 rootd。
2. 载荷 `o3_shadow_prepare()` 先解析 6 个符号（`sys_call_table`、
   `invoke_syscall`、`__arm64_sys_setresuid`、`__tracepoint_sys_enter`、
   `tracepoint_probe_register_prio`、`tracepoint_probe_unregister`），打印
   `O3SHADOW_PREP got=6`；随后 `ksu_load()` 在私有内存副本里把 tiann LKM 的
   `sys_enter` 注册调用（`.init.text+0x420` 的 `CALL26`）改写成 `mov w0,#0` 并清除该 `CALL26` 重定位（`R_AARCH64_NONE`）
   （`KSU_TP_NOP n=1`），`insmod` 后才允许注册。
3. `o3_shadow_install()` 解析 5 个 KSU 符号（`ksu_syscall_dispatcher`、
   `ksu_dispatcher_nr`、`ksu_install_fd`、`ksu_patch_text`、
   `ksu_sys_enter_handler`，打印 `O3SHADOW_SYM got=5`），把地址回填进垫片 ELF 的
   配置结构（magic `0x4f335348` "O3SH"，version 3），再 `finit_module` 加载垫片
   （`O3SHADOW_LOAD rc=0`）。
4. 垫片 init：校验配置 → 把 469 项 `sys_call_table` 复制进模块 `.bss` → 把 KSU
   dispatcher 写进 `ksu_dispatcher_nr` 槽 → 置 ready → 在 `invoke_syscall` 上挂
   kprobe，当分发用的表指针等于真实 `sys_call_table` 时改指向影子表 →（可选）
   用 kprobe 镜像 `ksu_patch_text` 对表的写入 →（可选）setresuid kprobe /
   task_work 路径安装 KSU fd → 最后以 `INT_MIN` 优先级调用
   `tracepoint_probe_register_prio(&__tracepoint_sys_enter,
   ksu_sys_enter_handler, NULL, INT_MIN)` 注册 KSU 的 handler。**真实
   `sys_call_table` 页从不被写入**。
5. 任一环节失败：载荷 `delete_module("kernelsu")`（`O3SHADOW_ROLLBACK`），App
   回退 rootd 路径，不会留下半加载状态或 `-ENOSYS` 窗口；垫片会写
   `/data/local/tmp/o3shadow_report.txt` 供诊断（含 `/proc/modules`、enforce 与
   uptime 摘要）。
6. 管理器 fd 走 KSU 原生 `ksu_handle_setresuid` → `ksu_install_fd`；该模式依赖
   tiann v3.3.1 LKM 的符号与 `ksu_patch_text` 行为，KernelSU-Next / SukiSU 回退。
   cfg 契约与实现见 `payload/o3p.c` 的 `o3_shadow_*()`、
   `payload/shadow/o3ksu_shadow.c` 与 [`O1_KERNELSU_SHADOW.md`](O1_KERNELSU_SHADOW.md)（早期 got=8 / staging 描述以代码与本文件为准）。
7. **验证状态**：影子模式已有 2026-11-15 `jinghu` / OS4.0.5.0 的一次社区实测成功
   （SELinux 最终 Enforcing、管理器显示 LKM 工作中，证据见
   [`../evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md)），但**维护者未独立复验**，旧代、
   `dijun`/`violin`、重启后复测与模块安装仍未验证；不要把它写成“维护者已验证”。
   v4.0.0.0 / v4.0.1 没有改动 O1 路径、影子逻辑未改，也没有新增真机验证；
   v4.1.0 默认传统模式保持该行为，新增的自适应模式与自定义 `.ko` 未真机验证；
   v4.1.1–v4.2.0 未改 O1 路径（v4.1.2 只修自定义 `.ko` 选择器）。

### v4.0.1–v4.4.4 —— status companion（`o3selhide.ko`）

v4.0.1 把 SELinux status companion 作为独立 LKM 放进 APK `assets/`，由 App 经
Shizuku shell 暂存，载荷在提权后、加载 KernelSU **之前** `finit_module`——顺序
是硬约束：`hide_self` 要从 `/proc/modules` 与 `/sys/module` 抹掉自身痕迹，而
`filter_ksu` 要在 KSU 的 `selinux_transaction_write` 路径生效前装好 kprobe。

1. App：`Main` 读 `assets/o3selhide.ko`，`PayloadRunner.setCompanion(bytes)`；
   经 stdin 把字节推到 `/data/local/tmp/o3selhide.ko`（`chmod 644`），导出
   `O3P_COMPANION_KO` 与 `O3P_COMPANION_PARAM`（默认 `min_uid=10000 enable_lsp=0`）。
2. 载荷：`armed_tail()` 在 `ROOT_OK` 后调 `companion_load()`，`finit_module`
   该文件，日志 `COMPANION load rc=0 errno=0 param=min_uid=10000 enable_lsp=…`；失败只打印
   rc/errno，不阻断提权与 KSU 加载。
3. companion（v4.1.0 为 v4 222,256 B；v4.1.1 公开版为 224,496 B / `4c6eb682…`；
   v4.2.1 公开基线为 v9 237,752 B；v4.3.2 公开发布包为 256,344 B / `a3989ffc…`）：`hide_self` 用
   `kobject_del(&THIS_MODULE->mkobj.kobj)` + `list_del_init(&THIS_MODULE->list)`
   让模块从 `/proc/modules` 与 `/sys/module` 消失（不可安全卸载，只能重启恢复）；
   `filter_ksu` 解析 `selinux_transaction_write` 与 `write_op[]` 表项
   （`sel_write_context` / `sel_write_access`），在前 64 条指令里找 `blr x8`
   调用点，kprobe pre-handler 把 `x8` 换成分发函数：连接进程 uid≥`min_uid` 且
   写入 buffer 前三个字段含 `"ksu"` 时原地替换为等长 `"zzz"`（v29 起不再返回
   `-EINVAL`），否则转原 handler；kretprobe
   `sel_open_handle_status`（v4.0.1 起）对 uid≥`min_uid` 的进程伪造
   `/sys/fs/selinux/status` 页（`fake_all` 可放开门槛）。v4.1.1 增加
   `access` 响应 `seqno` 改写：`sel_write_access` 返回后，对 app uid ≥ 10000 把
   av_decision ASCII 响应的第 5 个字段（`seqno`，KernelSU 注入规则后为 2）
   改写为干净启动值 1，其余字段与策略判定不动（上游用注入前 backup policy 计算
   `seqno=1`；我们拿不到 backup policy，只能在响应里改写）。
4. 边界：只在 status 页与这两条写路径层面隐藏；`filter_ksu` 只对前三个字段含 `"ksu"` 的
   写入且仅 app uid≥10000 生效；`hide_self` 若调用 `rmmod` 不可行，只能重启。
   原理与真机记录见 [`../research/SELINUX_HIDE.md`](../research/SELINUX_HIDE.md)（最终以 [`../../payload/companion/o3selhide.c`](../../payload/companion/o3selhide.c) 为准）。
5. v4.1.2 与 v4.2.0 未改 companion（仍为 224,496 B）；v4.2.1 公开基线为
   v9 237,752 B。v4.1.2 只修 O1 自定义 `.ko` 选择；v4.2.0 的可选 wacom 链成功后也加载同一个
   companion，但加载点在 wacom 链内部、`file_systems` 还原校验之后。v4.3.0 起
   （v4.3.2 公开发布）合入 v31 审计逻辑并增加 `enable_lsp` 门控：App 只在精确
   yingtian/lhasa 内核传 1，O1/未知内核保持 0；门控打开后才改写 LSPosed 入口、
   清 apk_data execute 位。v4.3.1 修复 wacom 链漏传 `O3P_COMPANION_PARAM`；
   v4.3.2 把 `system_server/self` 的 target 替换改为只清 `PROCESS__EXECMEM`
   单 bit（同宽十六进制回写），任一门控失败回退 v9 行为；v4.4.3 升级至 `262,304 B / 7a98a707…`，新增 `selinux_inode_setxattr` 标签规范化 kretprobe（`ksu`/`ksu_file` 始终生效，`enable_lsp=1` 时含 `lsposed_file`），并在 App 侧开放用户可见开关与确认弹窗（见
   [`COMPANION.md`](COMPANION.md)）。

### v4.1.0–v4.1.2 —— O1 内核模块模式与自定义 `.ko`

v4.1.0 在 App 侧把 O1 影子模式的“内核模块”来源做成两档，载荷侧不再写死 tiann
（v4.1.1–v4.2.0 未改 O1 路径，本节两档行为继续适用）：

- **传统模式（默认）**：tiann v3.3.1 LKM + `o3ksu_shadow.ko` 影子表，行为与
  v3.3.7.2–v4.0.1 相同；`O3P_KSU_FORK=tiann`。
- **自适应模式（实验性）**：App 按已装管理器探测 fork（tiann /
  KernelSU-Next / SukiSU Ultra / SukiSU Nova），把结果写进 `O3P_KSU_FORK`，
  载荷按同一容器 tag 切出对应 LKM 再走影子表流程；首次切换有勾选式警告，选择
  持久化（SharedPreferences `o3root` / `o1_adaptive`）。**未在 O1 真机验证**；
  影子表仍要求 LKM 具备 `ksu_syscall_dispatcher` / `ksu_dispatcher_nr` /
  `ksu_install_fd` / `ksu_sys_enter_handler` / `ksu_patch_text` 与可 NOP 的
  `CALL26` 注册点，缺失时载荷卸载 LKM 并回退 rootd。
- **自定义 `.ko`**：影子模式下可加载操作者选择的 KernelSU LKM。
  `O1LkmValidator`（`app/src/o3/st/root1/O1LkmValidator.java`）做静态校验：
  ELF64 小端 / AArch64 / `ET_REL`、`.modinfo` `name=kernelsu`、`.symtab` 里
  5 个**定义**符号（`ksu_syscall_dispatcher` / `ksu_dispatcher_nr` /
  `ksu_install_fd` / `ksu_sys_enter_handler` / `ksu_patch_text`）、到
  `setenforce` 与 `tracepoint_probe_register_prio` 的 `R_AARCH64_CALL26`、
  `ksu_install_fd` 函数开头魔数 `0x6fbb3035`、vermagic 同 6.18 系列。判定为
  通过 / 警告 / 不通过：缺符号、缺调用点或内核系列不同为不通过（仍可“仍然
  尝试”），同系列不同构建或缺 vermagic 为警告。校验只是兼容性门禁，不保证运行
  成功；失败时载荷自动卸载 LKM、不写分区、重启恢复。

v4.1.2 的修复：上面“自定义 `.ko`”能力在 v4.1.0 就已经有载荷与校验器支持，但
`Main.pickKo()` 里遗留了 v3.3.6 O1 影子暂存阶段的守卫，导致分析内核影子模式下
“选择 `.ko`”被直接拒绝、根本到不了 `O1LkmValidator`；传统模式还一直强制 tiann
管理器、`o1ShadowUid` 固定为 `me.weishu.kernelsu`。v4.1.2 去掉该守卫（选择后
正常走校验/强制尝试/退回内置 blob 流程），并让所选 `.ko` 可以配对其它已装管理器
（`o1ShadowUid` 用实际管理器包名）。载荷、loader、companion 与垫片未变，
**O1 自适应/自定义 `.ko` 仍未 O1 真机验证**。

## 可选第二条链：wacom HID UAF（v4.2.0，实验性）

v4.2.0 新增一条默认关闭、与默认链**互斥**的提权链：它不经过 CVE-2026-98260 的
POSIX timer / 僵尸回收路径，而是基于公开的 HID wacom use-after-free 家族
（CVE-2026-99491 同域问题）针对 `yingtian` 的 6.18.21 内核自研实现。触发方式：
App 的“实验性 Wacom 内核链”开关（默认关闭，开启前有警告确认）→
`PayloadRunner.setWacom()` 把 `o3w`、`fixcred.ko`、`fsfix.ko`、`ksu_relink`
暂存到 `/data/local/tmp/o3w/`，导出 `O3P_ROOT_CHAIN=wacom` 与
`O3P_WACOM_DIR`；`o3p.c` 在打印 boot_id 之前转入 `wacom_chain()`。

链路（`payload/o3w/o3w.c`，`o3w root` 默认 mode 7）：

| 阶段 | 机制 | 结果 / 关键日志 |
|---|---|---|
| 1 | 打开 UHID wacom pad/touch，借 `ToolSerialNumber` 越界读泄漏 anchor 地址 | `worker=… slide=…`，要求 slide 2 MB 对齐 |
| 2 | 第一次 UAF 写 | `panic_on_oops=0`（cred 过渡窗口不会直接重启设备） |
| 3 | 写入 `selinux_state + 1 = 1` | SELinux permissive（避免过渡态触发 SELinux hook） |
| 4 | 把全局 `file_systems` 链表头指向 anchor 内伪造的 `file_system_type` | 借 `/proc/filesystems` 实现内核任意读 |
| 5 | 从 `init_task` 的 tasks 链表找到当前 `task_struct` | 拿到 task 地址 |
| 6 | 第二次 UAF 写 `task->cred = init_cred`，随即在同一进程上下文经 memfd `finit_module` 加载 `fixcred.ko` | `fixcred.ko` 把 `cred` / `real_cred` 修到一致；`verify cred=… real=… uid=0` |
| 7 | 经 `ksu_relink` 加载 `fsfix.ko`，还原 `file_systems` 并读 `/proc/filesystems` 校验 | `FS_RESTORE OK`（失败则停止后续加载） |
| 8 | 经 `ksu_relink` 依次加载 status companion 与内置 KernelSU LKM | `COMPANION_MODULE_LIVE=1`、`KSU_MODULE_LIVE=1`，随后 `ROOT ACHIEVED via cred overwrite` |

载荷只看两个结论：`WACOM_CHAIN rc=…`（`o3w` 退出码）与 `WACOM_KSU_LIVE=…`
（`/proc/modules` 是否有 `kernelsu`）；两者都成功才认为 root 就绪。

设计上的关键点：

- **无僵尸、无 POSIX timer**：默认链的失效模式是“僵尸不能被 init 收尸，否则
  `rb_next` 解引用已释放页 panic”；wacom 链完全不创建僵尸，因此没有这个模式。
  它的关键不变量是 anchor / holder 在写完成前保持存活。
- **临时改动一定会被收回**：`panic_on_oops`、SELinux permissive 与
  `file_systems` 全局都是 per-boot 临时状态；`file_systems` 由 `fsfix.ko`
  **在加载 companion / KSU 之前**还原并校验（`FS_RESTORE OK`），失败就停在原地
  不继续加载。重启清空一切。
- **cred 修复在 UAF 窗口内完成**：写 `cred` 的同时会覆盖 `real_cred` 的高 2
  字节，所以 `fixcred.ko` 必须在同一进程上下文里紧接着加载修复；这也是先把
  `panic_on_oops=0`、SELinux 置 permissive 的原因。
- **与默认链隔离**：`wacom_chain()` 在默认链的 stage 之前分流；未设置
  `O3P_ROOT_CHAIN` 时不会执行任何 wacom 代码。v4.3.3 起 App 在 O1 影子模式下显式禁用 Wacom（`effectiveWacomChain = false`）并隐藏对应开关，启用 Wacom 时忽略自定义 `.ko`。

限制：目前支持旧 O3 `yingtian`（`g805aa6adea19`）与 HyperOS `OS4.0.100.1` Beta（`gc3cd730ba182`，`o3w` `36,792 B` 内置 `O3B_PROFILE`，`verified=0` 需 `O3W_ALLOW_UNVERIFIED=1`）；两者均已在 `yingtian` 本地完成端到端实测（Beta 仍保留实验候选定位并注明已知非致命 cred 窗口 Oops），`lhasa` beta 仅静态候选、O1 未适配（见 [`../guides/BUILD.md`](../guides/BUILD.md) 与 [`../research/CVE-2026-99491.md`](../research/CVE-2026-99491.md)）。仍是 per-boot root；失败通常需要一次重启。

## rootd

成功后载荷 fork 一个脱离的守护进程（`o3p --rootd`），并在本次 boot 的剩余时间里
保持存活：

- 抽象 unix socket `@o3p_rootd`；守护进程自己只写
  `/data/local/tmp/o3p_rootd.log`（模式 0600）
- `SO_PEERCRED` 检查：只允许 `uid 0` 或 `uid 2000` 连接
- 协议：每连接一条命令，用 `/system/bin/sh -c` 执行，stdout/stderr 合并回传，
  以 `__EXIT=<code>` 结束
- 客户端：`/data/local/tmp/o3p_<millis>.bin --shell "<command>"`

## App 封装

- **基础架构（`v4.4.4` / versionCode `40404`）**：App（`o3root2.apk`，包名 `o3.st.root1`，显示名 `Oxygen Root`）通过 `dev.rikka.shizuku:api/provider/aidl/shared` 与 Shizuku 通信。载荷以 `lib/arm64-v8a/libo3p.so`（可执行 ELF，`extractNativeLibs=true`）随包分发；v4.4.3 内置 `tiann/KernelSU` 回退至 `v3.3.1（32680）` 以规避上游 `#4093`。
- **进程级生命周期与状态机（v4.3.3–v4.4.4）**：
  - `KernelPolicy` 统一判定旧 O3（默认链 + 可选 Wacom）与 HyperOS Beta `gc3cd730ba182`（Wacom-only，禁用默认链并阻止回退）两种 O3 内核模式，驱动角标、门禁提示与 `O3W_ALLOW_UNVERIFIED=1` 传参。
  - `PayloadCoordinator` 作为进程级单例持有同步化的 `RunStatus`、`LogStore`、按需在 `gate.wait()` 上唤醒的 `LogWriter` 后台写入线程、日志去重状态、`logFilter` 持久化、资产校验状态及运行中标志（记录 `o1Profile`）。启动后即与当前 `Main` Activity 解耦，**Activity 重建或退出后台绝不取消已启动的载荷**，重绑时通过 `bindAndSnapshot()` 原子恢复终态/运行态并回放日志。
  - `AssetStore` 通过逐个 `open()` / `close()` 探测 6 个固定资产（不依赖增量安装下可能失效的 `AssetManager.list("")`），并由后台线程按需读取，避免 `Main` 常驻多个 `byte[]`。
  - `CustomKoStore` 统一管理自定义 `.ko` 与 sidecar 元数据的读取、校验、持久化与长按删除；启用 Wacom 链时默认忽略自定义 `.ko`。
  - `CompanionPolicy` + `CompanionWarning` 管理用户可见「伴生 LSPosed / SELinux 隐藏」开关与按内核代际持久化的 `enable_lsp` 策略：旧 O3 默认开（可手动关）、Beta 默认关（确认弹窗后可开启）、O1 与未知机型/内核固定 `enable_lsp=0`。
  - `DiagnosticsTask` 异步打包状态摘要与完整日志并经只读 `ContentProvider`（`o3.st.root1.logs`，`exported=false`）导出。
- **双栏布局与安全区（v4.4.0–v4.4.4）**：`screenWidthDp >= 720 && screenWidthDp > screenHeightDp`（横屏平板）启用设备标题全宽 + 左 42% 控制卡 / 右 58% 全高日志框的双栏布局；平板竖屏（`screenWidthDp >= 600`）居中限制最大内容宽度 `640dp`；根视图通过命名类 `RootInsetsListener` 监听系统栏与刘海 `WindowInsets`，宽度桶变化时自动 `recreate()`，`dialogBuilder()` 显式跟随系统深浅色切换弹窗主题。
- **状态探测与收尾**：常规状态探测由 `StateProbe` 执行并在无权限时经 `probeNoPerm()` 切回 UI 线程刷新（运行中同时识别 Wacom 的 `selinux enforce=0` 同步 `Permissive` 状态）；`SAFE_ABORT reason=…` 持久化锁定并比对 `boot_id`，要求重启后才重新放行。
- **固件门禁**：由 `KernelPolicy` 与 `O1Profile` 协同判定——旧 O3 内核 `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` 配 `/yingtian/` 或 `/lhasa/` 允许默认链与可选 Wacom；Beta 内核 `6.18.21-android17-5-gc3cd730ba182-abogki587179908-4k` 仅放行 Wacom 链；`/dijun/`、`/jinghu/`、`/violin/` 配两代已分析 O1 内核（`O1Profile.O1_KERNELS`）启用影子模式（传统默认 tiann v3.3.1 / 自适应实验模式 / 经 `O1LkmValidator` 校验的自定义 `.ko`，显式禁用 Wacom）；同系列其他 `6.18.21-android17…-4k` 构建走宽松模式并回退 skip-KSU rootd。旧代与新代 O1 影子证据参见 [`../evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md)。

## 内核 profile

### 常量（本内核）

| 符号 / 字段 | 值 |
|---|---|
| `init_user_ns` | `0xffffffc0826d10d8` |
| `selinux_state` | `0xffffffc082959630` |
| `begin_new_exec` | `0xffffffc0802cf910` |
| `posix_cpu_timers_exit` | `0xffffffc08014bfbc` |
| `exit_itimers` | `0xffffffc0802a603c` |
| `timerqueue_del` | `0xffffffc080149ec0` |
| `rb_erase` | `0xffffffc080149f34` |
| `task_struct.cred` | `0x908` |
| `task_struct.real_cred` | `0x900` |
| `task_struct.posix_cputimers` | `0x868` |
| `task_struct.signal` / `sighand` | `0x960` / `0x968` |
| `cred` size / uid / euid / fsuid | `0xb8` / `0x08` / `0x18` / `0x20` |
| `cred.cap_*` | `0x30`..`0x50` |
| `cred.security` / `user_ns` / `group_info` | `0x80` / `0x90` / `0xa0` |
| `cred_security_struct`（osid、sid、…） | `0x18`，sid 在 `+0x04` |
| `k_itimer` size / `it` / `elist` / `handling` | `0x180` / `0xe0` / `0x110` / `0x128` |
| `selinux_state`（enforcing、initialized、policycap、policy） | `0` / `1` / `2` / `0x40` |
| `selinux_state - 7` 的相邻对象 | `avc_latest_notif_update.notif_lock` 的字节 1..3（`0xffffffc082959629..962b`）加同一静态对象随后的 4 字节（`0x…962c..962f`）；本构建该锁为 0（未加锁）；换内核必须复核 |
| 页相关常量 | `PAGE_OFFSET=0xffffff8000000000`、`VMEMAP_BASE=0xfffffffec0000000`、`struct page=0x40` |

### O1 profile（v3.3 起；v3.3.6 起两代常量；v3.3.7.2 起影子模式，v4.1.0–v4.3.2 保持）

两代内核各有一个 `selinux_state` 常量；v3.3.6 的载荷同时编译
`SELINUX_STATE_O1_LEGACY_STATIC` 与 `SELINUX_STATE_O1_CURRENT_STATIC`，按
`uname().release` 选择（见上）。v3.3.7.2 的常量选择逻辑不变，只是在这两代精确
构建上额外启用影子模式（`O3P_O1_SHADOW=1`），宽松构建仍走 skip-KSU 回退。

| 项 | 旧代（OS4.0.0.x） | 新代（OS4.0.5.0 / OS4.0.6.0） |
|---|---|---|
| 内核 release | `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` | `6.18.21-android17-5-g284297031c53-abogki553682993-4k` |
| 镜像大小 | 42,936,832 B | 42,940,928 B |
| 镜像 sha256 | `0d9917ca00657798e258889e258931b8b1fb0b2bbb8c0ad90e8c89ce517da0ac` | `1a971c836ff10b7f237adb01e2a0e30bfe72e43fb4fe7f460e7a9ad8067c267d` |
| `selinux_state` | `0xffffffc082958630` | `0xffffffc082959630` |
| `selinux_state - 7` 的相邻对象 | 仍是 `avc_latest_notif_update.notif_lock`（已用 `neighbor_lookup.py` 验证） | 地址与 yingtian 常量相同，但尚未在真机复核相邻对象 |
| 验证状态 | 社区一次实测（`jinghu` / OS4.0.0.16，仅 rootd 路径），维护者未复验 | 2026-11-14 静态分析；2026-11-15 影子模式社区实测一次成功（`jinghu` / OS4.0.5.0），维护者未独立复验 |
| v3.3.7.2–v4.2.0 影子模式 | 设计可用（`o3ksu_shadow.ko`，默认传统模式用 tiann LKM），**未真机验证** | 设计可用，**社区实测一次成功**（2026-11-15，SELinux 最终 Enforcing；重启/模块安装未测）；v4.1.0 新增自适应/自定义 `.ko`，未真机验证；v4.1.1–v4.2.0 未改 O1 路径 |

`init_user_ns` 在两代中都相同（`0xffffffc0826d10d8`），所以 slide 公式与
`INIT_USER_NS_STATIC` 对两代都有效；载荷只替换 `selinux_state` 基址。所有结构
偏移一致，`do_timer_create+0x68` 探针落在同一条 `cbz` 指令上。`posix_cpu_timer_del`
的实现不同（见上）。新代 `selinux_state` 的值与 yingtian 常量相同
（`0xffffffc082959630`），但这是两个不同镜像——不要因为地址相同就跳过
`-7` 写偏移的相邻对象复核。v3.3.7.2 的影子模式只对这两代精确构建启用（v3.3.7.4 / v4.0.0.0 / v4.0.1
相同；v4.1.0 默认传统模式仍如此、v4.1.1–v4.2.0 未变，App 侧 `O1_KERNELS` 精确命中 + 内置垫片
资产）；支持新一代 O1 内核时，除了
`O1_KERNELS` / 载荷 release 串分支 / `selinux_state` 常量，还必须确认垫片所需
符号（`ksu_syscall_dispatcher`、`ksu_dispatcher_nr`、`ksu_install_fd`、
`ksu_patch_text`、`ksu_sys_enter_handler`）与 `CALL26` 注册点仍存在，并各自
验证后才能启用影子模式；v4.1.0 的自适应模式/自定义 `.ko`（v4.1.1–v4.2.0 未变）也以同样的符号与
`CALL26` 约定为门禁（`O1LkmValidator`），新增 fork 必须同时满足。

### 移植到其它内核

1. 从对应 OTA 取 boot 镜像并提取内核
   （`tools/extract_payload.py`、`tools/unpack_boot.py`）。
2. 用 `vmlinux-to-elf` 把原始 `Image` 转成 ELF 以恢复符号。
3. dump BTF（`tools/kernel_cfg_btf.py` 或 `bpftool btf dump`），确认上面的
   `task_struct`、`cred`、`k_itimer`、`selinux_state` 偏移。
4. 用 `mksymtab.py`（`VMLINUX=...`）为 relink 回退路径重新生成
   `payload/ksu/ksu_symtab.h`（默认的 kallsyms 路径不需要该表）。
5. 更新 `payload/o3p.c` 中的静态地址与常量
   （`INIT_USER_NS_STATIC`、`SELINUX_STATE_STATIC`、stage 0 的 `selinux_state - 7`
   写偏移、各探针偏移）。若目标是 O1（XRING）内核，还要同步对应的
   `SELINUX_STATE_O1_LEGACY_STATIC` 或 `SELINUX_STATE_O1_CURRENT_STATIC`
   （两个常量都保留，由 release 字符串选择）。若还要启用 v3.3.7.2 影子模式，必须
   先确认垫片所需的 KSU 符号与 `CALL26` 注册点在新 LKM 上仍存在（见上），否则
   保持 rootd 回退。v3 stage 0 从 `selinux_state - 7`
   起写 8 字节；换镜像前
   先 dump `selinux_state` 前 8 字节，确认被覆盖的对象（本机为
   `avc_latest_notif_update.notif_lock` 的字节 1..3 加同一静态对象随后的 4 字节）
   为 0/未加锁，并记入上面的常量表。还要确认对象的**身份**而不只是值：
   `PYELFTOOLS=... python3 tools/neighbor_lookup.py selinux_state --delta -7
   --elf vmlinux.elf --require avc_latest_notif_update.notif_lock`
   会打印相邻符号、各自范围与 `name source` 行（`.symtab` 原样，
   成员名不是 BTF 合成），最近符号不匹配时以非零退出。符号带 `st_size` 时，
   `--require` 用真正的区间包含校验 `st_value <= target < st_value+size`；
   `st_size` 为 0 时（本镜像的 `notif_lock` 即如此）退化为最近符号匹配并打印
   警告——加 `--strict` 可拒绝这种回退。只读到 0 不能证明身份——别的对象也可能
   为 0。若相邻对象或锁的大小/字段布局不同，应按新镜像重新推导写偏移，不要
   沿用 `-7`。
6. 只有旧 `O3P_CODEPATCH=1` 路径才打 KernelSU 指令补丁：位置由
   `.rela.init.text`（`setenforce` 重定位往前 4 字节）在运行时定位，不需要按
   构建写死常量；唯一扫描也找不到时会打印 `KSU_CODEPATCH … -2`。v3 默认完全
   跳过该补丁。
7. 更新固件门禁（`Main.checkFirmware`）并重编 APK —— v3.3 的 O1 profile 就是
   “新增第二个内核”的范例（运行时选基址 + 门禁分支），而不是替换 yingtian。
   v3.3.6 把它扩展成“同一 SoC 的两代内核”：两个 `selinux_state` 常量同时保留，
   由 release 字符串选择，不要把其中一个折叠或覆盖掉；门禁也要同时接受两代
   构建串。v3.3.7.2 起门禁还决定是否启用影子模式（精确内核 + APK 内置垫片），
   新增内核必须显式加入 `O1_KERNELS` 并逐项验证，否则只会走 rootd 回退。
   v4.1.0 起的自适应模式与自定义 `.ko`（v4.1.1–v4.2.0 未变）也要求目标 LKM 通过 `O1LkmValidator` 的
   5 个定义符号与两处 `CALL26` 检查；companion 还要目标内核导出
   `selinux_transaction_write` 等符号——不满足时只能保留传统模式/rootd 回退。

若要给 v4.2.0 的可选 wacom 链适配新内核，还要：从新内核取 UHID
`input_buf` 偏移与 `uhid_device->waitq` 偏移、6 个 link-time 符号
（`uhid_worker`、`input_event`、`input_inject_event`、`modprobe_path`、
`selinux_state`、`panic_on_oops`）以及 `init_task` / `init_cred` /
`sysfs_fs_type` / `file_systems` 地址、`task_struct` 的 tasks/pid/comm/cred/
real_cred 偏移；重编 `o3w`、`fixcred.ko`、`fsfix.ko` 后先在真机上跑 mode 8
（只测 `file_systems` 还原）与 mode 9（kptr 探测），通过后再跑完整 mode 7。
该链目前只在 yingtian 6.18.21 上适配过。

KASLR 本身不需要按设备适配：slide 是运行时推导的。
