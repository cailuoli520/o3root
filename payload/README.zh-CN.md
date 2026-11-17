# payload（中文版）

> 英文原版：[`README.md`](README.md)。若两者不一致，以英文版为准并同步本文件。

原生 aarch64 利用载荷（C，NDK），以 `lib/arm64-v8a/libo3p.so` 的形式打进 APK ——
一个伪装成共享库的可执行 ELF。App 会把它复制到 `/data/local/tmp`，并在
Shizuku 拉起的 shell 域进程里运行。

## 构建

```bash
export NDK_CC=/path/to/ndk/toolchains/llvm/prebuilt/<host>/bin/aarch64-linux-android35-clang
bash build-payload.sh
# -> build/o3p.bin      （载荷可执行文件；95,560 B，sha256 d565ac11…）
# -> build/libo3p.so    （载荷 + 四种 KernelSU 系 LKM + 条目表/trailer；2,134,284 B）
#                       （status companion o3selhide.ko 不在容器内，见下文）
```

`mk_payload.py` 现在写 v2 容器：载荷 + 四种 LKM（KernelSU v3.3.1、
KernelSU-Next v3.4.2、旧 SukiSU-Ultra v4.2.1-r2、SukiSU-Nova v3.0.0）+ 每项
24 字节的 tag 表 + `O3KSKM02`/count trailer。载荷从 `/proc/self/exe` 读
trailer，识别已装管理器（或 `O3P_KSU_FORK` 覆盖），切出对应 LKM 再加载；
同一个文件仍可直接执行（`./libo3p.so`）。旧的单 LKM `O3KSKO01` 布局仍可读；
v3.3.7.2 及更早的容器只有三种 LKM，v3.3.7.3 起新增 Nova（tag 4）；v3.3.7.4 与 v4.0.0.0 容器不变；v4.0.1 起载荷外层增加 companion 暂存、v4.1.0 起增加 O1 fork 选择（v4.1.1 载荷不变，只换 companion 资源），容器仍为四种 LKM（companion 不进容器，见下）。

## 载荷做什么

1. **trace 准备**：在 `do_timer_create`、`__set_task_comm`、
   `posix_timer_unhash_and_free`、`exit_itimers`、`release_task`、
   `timerqueue_del`、`posix_cpu_timers_exit` 上挂 kprobe/ftrace
   （tracefs 为 0777；shell 域允许写）。
2. **KASLR slide**：通过 kprobe（`__arm64_sys_getpid`）读父进程的 `cred`，泄漏
   `init_user_ns`，然后 `slide = leaked - INIT_USER_NS_STATIC`。
3. **CVE-2026-98260**：在非 leader 线程里武装一个 `CLOCK_THREAD_CPUTIME_ID`
   POSIX timer，让 `execve` 经 `de_thread`/`exit_itimers` 竞态，保留僵尸
   （waitid WNOWAIT），再用带伪造 `k_itimer` RB 节点的 kmalloc-8k
   （`send(...,7872)`）喷页回收已释放的 order-1 `posix_timers_cache` slab 页。
   v3.3.7.4 起回收改为多轮 **reclaim v2**：默认 32 轮（`O3P_ROUNDS`）、轮间
   80 ms（`O3P_ROUNDMS`）、每轮 churn 1500 次（`O3P_CHURN_ROUND`），默认引擎
   仍是 socketpair skb spray；pipe 引擎由 `O3P_RECLAIM=1` 启用
   （`O3P_PIPES=1024`，每 pipe 每轮 2 页），伪造节点落在 skb 窗口外时打印
   `BAD_OFFSET_REPAIR … -> pipe coverage` 并自动切换。
4. **写原语**：回收（`release_task` → `posix_cpu_timers_exit` →
   `cleanup_timerqueue` → `timerqueue_del` → `rb_erase`）会把伪造节点的
   `__rb_parent_color` 写进任意目标地址。载荷用它清
   `selinux_state.enforcing`（stage 0：在 `selinux_state-7` 做非对齐零写）并把
   `task_struct.cred` 换成伪造页（stage 1）。
5. **伪造 cred**（`stage 1`）：一个 perf ring 页（内核 VA 经 kretprobe 泄漏）里放
   伪造的 `struct cred`，uid/euid/fsuid=0、full caps、`security` 沿用原来的
   SELinux blob 指针。
6. **KernelSU LKM（自适应）**：加载前扫描 `/data/app` 识别已装管理器——
   `me.weishu.kernelsu`（KernelSU，tag 1）、`com.rifsxd.ksunext`（KernelSU-Next，tag 2）、
   `com.sukisu.nova`（SukiSU-Nova，tag 4）、`com.sukisu.ultra`（旧 SukiSU-Ultra，tag 3）——
   从内置 blob 里切出对应 LKM（`O3P_KSU_FORK` 可覆盖）。v4.1.0 起 O1 影子模式的
   内核模块分**传统**（默认，tiann）与**自适应**（实验性，按已装管理器选 fork），
   `PayloadRunner` 不再硬编码 tiann；O1 自定义 `.ko` 需先经 `O1LkmValidator` 校验（v4.1.1 未改 O1 路径）。两个 SukiSU 管理器同时
   安装时优先 Nova；SukiSU-Nova 管理器（UAPI 6）只与 Nova LKM 配对，旧 Ultra
   LKM（UAPI 5）只与旧管理器配对，两者互不兼容。随后经 `/proc/kallsyms` 解析该 LKM 的未定义符号
   （临时降低 `kptr_restrict`，结束前恢复）；`O3P_RELINK_ONLY=1` 时回退到
   248 符号并集 + address+slide。v3 默认加载**未修改**的模块（不打 init 补丁）：`policycap` 干净，KernelSU
   自己的 `setenforce(1)` 无害（`O3P_CODEPATCH=1` 可回退旧补丁）。随后写
   `/data/local/tmp/o3p_ksu.ko`，从 fork 出的 `/system/bin/sh` 执行 `insmod`。
   v3.3.5 起 O1 profile 曾导出 `O3P_NOKSU=1`；v3.3.7.2 起在已分析的 O1 内核上
   默认走影子表模式（`O3P_O1_SHADOW=1`）：载荷先把内置 LKM 的 sys_enter
   tracepoint 注册调用改写成 `mov w0,#0` 并清除该 `CALL26` 重定位（`R_AARCH64_NONE`），加载 LKM 后再加载 `o3ksu_shadow.ko`，由垫片
   在影子表就绪后注册 KernelSU handler，因此不需要写只读的 `sys_call_table`；
   宽松内核或垫片资产缺失时回退为不加载 LKM，root 由 `@o3p_rootd` 提供。
   v3.3.6 起
   O1 有两代内核：载荷同时携带旧代
   `SELINUX_STATE_O1_LEGACY_STATIC 0xffffffc082958630`（OS4.0.0.x，
   `g1d099fcb35e0`）与新代 `SELINUX_STATE_O1_CURRENT_STATIC
   0xffffffc082959630`（OS4.0.5.0 / 4.0.6.0，`g284297031c53`），由 `uname`
   release 字符串选择；`O3P_SELINUX_PROFILE=o1` 只标记 O1、不再强制旧常量。
7. **status companion（v4.0.1 起；v4.1.0 扩展；v4.1.1 补 access seqno）**：App 把 APK `assets` 里的
   `o3selhide.ko` 经 stdin 推到 `/data/local/tmp/o3selhide.ko` 并导出
   `O3P_COMPANION_KO` / `O3P_COMPANION_PARAM`；载荷在取得 root 之后、加载
   KernelSU **之前** `finit_module`（默认参数 `min_uid=10000`，日志
   `COMPANION load rc=0 errno=0 param=min_uid=10000`）。它不在 `libo3p.so`
   容器内，也不参与提权：v4.0.1 只伪造 SELinux status 页，v4.1.0 的 v4 版本增加
   `hide_self`（从 `/proc/modules` 与 `/sys/module` 隐藏自身）与 `filter_ksu`
   （对 App uid ≥ 10000 且含 `"ksu"` 的 `context` / `access` 写入返回 `EINVAL`），
   v4.1.1 再对 App uid ≥ 10000 把 `access` 响应 av_decision 的 `seqno` 从注入后
   真实值 2 改写回干净启动值 1。
   必须在 KernelSU 之前加载，顺序反了无效。
8. **rootd**：fork 一个脱离的 root 守护进程；父进程以 `--rootd` exec 载荷，后者
   监听抽象 unix socket `@o3p_rootd`，只接受 uid 0 或 2000 的对端
   （SO_PEERCRED）。客户端：`--shell "<cmd>"`。

v3.3.7.4 的安全中止：仍无法确认受害页归属时，载荷**绝不** `release_task()` 一个其
timer 树引用未拥有页面的任务，而是打印
`SAFE_ABORT reason=… zombie=1 reboot_required=1`、写
`/data/local/tmp/o3p_safe_abort` 并抱着僵尸直到设备重启。`O3P_LEGACY_REAP=1`
仅用于调试、恢复旧的（不安全）行为。App 侧会因此禁止重启前重跑。

## 环境开关

全部可选；生产使用（APK 或 `--shell`）应保持不设置。

| 变量 | 值 | 作用 |
|---|---|---|
| `O3P_SELDIRTY` | `1` | 旧 stage-0 写：在 `selinux_state` 写 8 字节（污染 `policycap[]`、终态 Permissive，Enforcing 回来会断网）。v3 默认是 `selinux_state-7` 的干净非对齐零写。 |
| `O3P_CODEPATCH` | `1` | 旧 KernelSU init 补丁（`mov w0,#1`→`#0`）；v3 默认加载未修改模块。 |
| `O3P_NOSEL` | `1` | 跳过 stage 0（SELinux）——仅调试。 |
| `O3P_SELINUX_PROFILE` | `o1` | 选择 O1（XRING）内核 profile；App 对识别到的 O1 机型会自动导出。v3.3.6 起它只标记“这是 O1”，`selinux_state` 地址仍由 `uname` release 字符串在两代常量之间选择（新代 `…959630` / 旧代 `…958630`），不再强制旧常量。 |
| `O3P_O1_SHADOW` | `1` | O1 影子模式（App 在两代已分析的 O1 内核上自动启用）：`insmod` 前把内置 tiann LKM 的 `sys_enter` tracepoint 注册调用改写成 `mov w0,#0` 并清除该 `CALL26` 重定位（`R_AARCH64_NONE`），加载 LKM 后再加载影子垫片；垫片在影子表就绪后才注册 KernelSU 的 handler。真实 `sys_call_table` 从不写入。 |
| `O3P_SHADOW_KO` | 路径 | 影子表模块路径（默认 `/data/local/tmp/o3ksu_shadow.ko`；App 会从 assets 暂存）。 |
| `O3P_O1_SHADOW_UID` | uid | KernelSU 管理器 uid（按已知管理器目录自动探测；App 也会传入）。 |
| `O3P_NOKSU` | `1` | 跳过 KernelSU blob 加载。旧 O1 回退路径会在宽松内核或影子垫片资产缺失时设置它；该模式下 root 只由 `@o3p_rootd` 提供。 |
| `O3P_RELINK_ONLY` | `1` | 绕过 `/proc/kallsyms`，用内置 248 符号表 + slide 重链接。 |
| `O3P_KSU_FORK` | `tiann`/`next`/`sukisu`/`sukisu-nova`（或 `nova`） | 强制使用某个内置 LKM，而非按管理器选择。`sukisu` 指旧 Ultra LKM，`sukisu-nova` / `nova` 指新 Nova LKM。O1 自适应模式与自定义 `.ko` 也经它/环境传递 fork 选择。 |
| `O3P_COMPANION_KO` | 路径 | status companion 模块路径（v4.0.1 起；App 从 APK assets 暂存到 `/data/local/tmp/o3selhide.ko` 后设置）。 |
| `O3P_COMPANION_PARAM` | 字符串 | companion 的 `finit_module` 参数，默认 `min_uid=10000`。 |
| `O3P_CUSTOM_KO` | 路径 | 加载用户自选的 `.ko`（v3.1），替代内置 blob。载荷先做基础校验（ELF64 AArch64 `ET_REL`、`.modinfo` 的 `name=kernelsu`、同一内核系列）；文件不可读、被拒绝或 `insmod` 失败时自动退回内置自适应 LKM。 |
| `O3P_D3` | `1` | 三 timerqueue 单次回收实验（D）；不加载 KernelSU，仅 shell 域。 |
| `O3P_D3V3` | `1` | **危险**：单次回收 cred+enforcing+空写实验（v3a–v3c），本内核会 panic。 |
| `O3P_RECLAIM` | `1` | v3.3.7.4 起启用 pipe 引擎覆盖整 8 KiB 页（配合 `O3P_PIPES`）；默认仍走 socketpair skb spray。 |
| `O3P_PIPES` | 数量 | pipe 引擎的 pipe 数，默认 `1024`（每 pipe 每轮 2 页）。 |
| `O3P_ROUNDS` | 轮数 | reclaim 轮数，默认 `32`。 |
| `O3P_ROUNDMS` | 毫秒 | 轮间等待，默认 `80`。 |
| `O3P_CHURN_ROUND` | 次数 | 每轮 churn 次数，默认 `1500`。 |
| `O3P_LEGACY_REAP` | `1` | **危险/仅调试**：恢复旧的直接 `release_task()` 行为，禁用 `SAFE_ABORT` 保护。 |
| `O3P_TRACE_RECLAIM` | `1` | 打印 reclaim 追踪（trace probe 生命周期已修复，`free_slab` 统计不再失真）。 |
| `O3P_NO_ROTATE` | `1` | 关闭 reclaim 轮转（诊断用）。 |

| `O3P_SDLOG` | `1` | 进度镜像到 `/sdcard/o3p_sd.log`（调试；panic 时 FUSE 写可能丢）。 |
| `O3P_SIDFORGE` | `1` | **已废弃**：伪造 `cred_security_struct.sid=1`；得到 `unlabeled` 且 KernelSU `hook_file_open` oops。 |

## 文件

| 文件 | 作用 |
|---|---|
| `o3p.c` | 完整载荷（约 55 KB C；由 t32/t34 血统生成） |
| `ksu/ksu_symtab.h` | 上游各 fork 的 248 个 KernelSU 符号并集 → vmlinux 地址（供 relink 回退） |
| `ksu/mksymtab.py` | 从 `vmlinux.elf` 重新生成 `ksu_symtab.h`（env `VMLINUX`） |
| `ksu/relink_ksu.py` | 离线重链接器，运行时 `ksu_patch` 的参考实现 |
| `mk_payload.py` | 打包载荷 + 四种 LKM + tag 表/trailer → `libo3p.so` |
| `shadow/o3ksu_shadow.c` | O1 影子 syscall 表垫片（GPL-2.0）：把 469 项 `sys_call_table` 复制进模块内存，kprobe `invoke_syscall` 换表，影子表就绪后再注册 KernelSU 的 `sys_enter` handler。 |
| `shadow/o3ksu_shadow.ko` | `android17-6.18` 预编译垫片（19,288 B），影子模式下由载荷加载。 |
| `shadow/Makefile`、`shadow/README.md` | 垫片构建方法与集成说明。 |
| `companion/o3selhide.c` | status companion（GPL-2.0）：SELinux status 页伪造、`hide_self`、`filter_ksu`；不在 `libo3p.so` 容器内。 |
| `companion/o3selhide.ko` | `android17-6.18` 预编译 companion（v4.1.1：224,496 B，`sha256 4c6eb682…`；v4.1.0 为 222,256 B），随 APK `assets` 分发，载荷在 KSU 之前加载。 |
| `companion/Makefile` | companion 构建方法（`make -C payload/companion`，与 shadow 用同一个 DDK 树）。 |
| `lkm/lkm-aarch64-…kernelsu.ko` | `android17-6.18` 的官方 KernelSU v3.3.1 LKM（GPL-3.0） |
| `lkm/aarch64-next-…kernelsu.ko` | `android17-6.18` 的官方 KernelSU-Next v3.4.2 LKM（GPL-3.0） |
| `lkm/sukisu-aarch64-…ko` | `android17-6.18` 的官方 SukiSU-Ultra v4.2.1-r2 LKM（GPL-3.0，旧管理器专用、已冻结） |
| `lkm/sukisu-nova-aarch64-android17-6.18.ko` | `android17-6.18` 的官方 SukiSU-Nova v3.0.0 LKM（GPL-3.0，619,984 B，sha256 `823a82a7…`，新管理器专用；v3.3.7.3 起内置、v4.1.0 仍保持，仅静态验证） |
| `legacy/t32.c`、`legacy/t34.c`、`legacy/mk_o3p.py` | 早期利用版本；`mk_o3p.py` 展示 `o3p.c` 如何从 `t34.c` 派生 |

## 注意

- 载荷是**设备/profile 特定**的：偏移与静态地址都是按
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`（yingtian/lhasa）编译
  的。常量与换内核时如何重新推导，见 `docs/ARCHITECTURE.md`。
- v3 默认是在 `selinux_state-7` 做非对齐零写：清 `enforcing`（同时清相邻锁的
  pending/tail 字节），`initialized`/`policycap[]` 原样保留，所以重新开启 Enforcing 是安全的，App
  不再带恢复守护。只有旧 `O3P_SELDIRTY=1` 路径会破坏 `policycap[]`（第 2..7
  字节），并在 Enforcing 回来时可能弄坏网络；见 `docs/SECURITY.md`。
- 二进制为 v4.1.0 / v4.1.1 参考构建（载荷不变）：`libo3p.so` 2,134,284 B，sha256
   `4af538d92e4b986ee44819e3dc3a9c78951d388693db0b7a77b226425a1f6a08`；
   `o3p.bin` 95,560 B，sha256
   `d565ac118d9cd7094acb35dd1e6eb7deda3114e78cda191b726314922b5fe328` —— 包含
   普通路径的 reclaim v2（多轮回收 + pipe 引擎 + `SAFE_ABORT`）、O1 双代
   `selinux_state` 常量、四种 LKM、companion 暂存与 O1 fork 选择/模块模式。
   v4.0.0.0 的载荷与 v3.3.7.4 **逐字节相同**（2,132,836 B / `9f174f12…`、
   94,112 B / `fb296b0c…`）；v3.3.7.3 的 2,128,828 B / `ef581602…`
   （`o3p.bin` 90,104 B）与 v3.3.7.2 的 1,508,628 B / `7dbef710…`
   （`o3p.bin` 89,912 B）仅作历史参考。SukiSU-Nova LKM 只有静态兼容性检查
   （259 个未定义符号 `missing=0`），未在真机上加载过，旧 Ultra LKM 留在容器里
   供旧管理器使用。`o3selhide.ko` 不在 `libo3p.so` 容器内（由 APK `assets`
   单独打包），改它不会改变 `libo3p.so` 的 sha256，但会改变 APK 的资产与整包
   sha256。
  影子模式下载荷先把内置 tiann v3.3.1 LKM 的 `tracepoint_probe_register_prio`
  调用改写成 `mov w0,#0` 并清除该 `CALL26` 重定位（`R_AARCH64_NONE`）（日志 `KSU_TP_NOP n=1`），加载 LKM 后再加载垫片：垫片把 469
  项表复制进模块内存、把 dispatcher 槽指向 KernelSU 的 dispatcher、kprobe
  `invoke_syscall` 换表，最后才用
  `tracepoint_probe_register_prio(..., INT_MIN)` 注册 KernelSU 的 `sys_enter`
  handler。真实 `sys_call_table` 从不写入，因此不受 EL2 stage-2 只读页影响。
  垫片安装失败时载荷会再次卸载 LKM（`delete_module("kernelsu")`），设备不会停在
  `-ENOSYS` 状态；宽松内核或垫片资产缺失时仍走旧的 skip-KSU 回退，由
  `@o3p_rootd` 提供 uid 0。影子模式成功时由载荷在垫片生效后自己写回
  `/sys/fs/selinux/enforce`（`SELINUX_RESTORE rc=0 enforce=1`）把 SELinux 拉回
  Enforcing——LKM late-load 的 `setenforce(true)` 已被 `KSU_SE_NOP` 中和，好让
  载荷还能读 `/proc/kallsyms`；管理器 fd 走 KernelSU 原生 `ksu_install_fd` 路径。见
  `docs/TESTING_O1.zh-CN.md` 与 `docs/O1_KERNELSU_SHADOW.md`。
