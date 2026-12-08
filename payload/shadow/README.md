# o3ksu_shadow（v3.3.7.2+，沿用至 v4.4.1）

> English version: [`README.en.md`](README.en.md). 若中英文存在差异，以中文主版为准。

GPL-2.0 垫片内核模块，用于在 O1（XRING）平台解决真实 `sys_call_table` 只读导致 KernelSU LKM 无法直接落地的难题。垫片在模块内存中维护私有 469 项系统调用表副本，通过 kprobe 重定向 `invoke_syscall` 查表，并**最后**注册 KSU 的静态 `sys_enter` handler——真实表页永不被写入，任一步骤失败均直接卸载 LKM 而不会打开 `-ENOSYS` 窗口。

自 **v3.3.7.2** 随包集成并原样沿用至当前 **v4.4.1**（自 v4.3.3 起 O1 影子模式同时显式禁用实验性 Wacom 链）。目前仅在两代精确分析的 O1 内核上自动启用；`jinghu` / OS4.0.5.0 上已有**一次社区实测成功**（2026-11-15：SELinux Enforcing，KernelSU 管理器显示 LKM 工作中，证据见 [`../../docs/evidence/o1-shadow-success-2026-11-15/README.md`](../../docs/evidence/o1-shadow-success-2026-11-15/README.md)），但**维护者未独立复验**，旧代、`dijun`/`violin`、重启复测及管理器 `su`/模块操作均未验证。完整设计文档见 [`../../docs/tech/O1_KERNELSU_SHADOW.md`](../../docs/tech/O1_KERNELSU_SHADOW.md)。

## 构建

需要 DDK `android17-6.18` 内核树（常规 App 构建无需重编，仓库已提交预编译 `.ko`）：

```bash
make -C /path/to/ddk/kdir/android17-6.18 M="$PWD/payload/shadow" \
     ARCH=arm64 CROSS_COMPILE=aarch64-linux-gnu- LLVM=1 LLVM_IAS=1 CC=clang modules
llvm-strip --strip-debug payload/shadow/o3ksu_shadow.ko
# -> o3ksu_shadow.ko 19,288 B
#    sha256 1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50
```

`app/build.sh` 默认将垫片打包为 `build/assets/o3ksu_shadow.ko`（`SHADOW=1`；`SHADOW=0` 则不带垫片并走 rootd 回退；`SHADOW_KO=…` 可覆盖路径）。

## `cfg v3` 结构

载荷通过 `finit_module` 参数传入 `struct o3_shadow_cfg`（8 字节对齐，17 个字段，共 **0x78 字节**）：

| 偏移 | 字段 | 类型 | 含义 |
|---|---|---|---|
| `0x00` | `magic` | u32 | `0x4f335348`（`"O3SH"`） |
| `0x04` | `version` | u32 | `3` |
| `0x08` | `target_uid` | u32 | 管理器 uid |
| `0x0c` | `dispatcher_slot` | u32 | 未使用（槽位号从 `dispatcher_nr` 读取） |
| `0x10` | `flags` | u32 | bit 0 = `O3_FLAG_INSTALL_FD` |
| `0x14` | `reserved` | u32 | `0` |
| `0x18` | `sys_call_table` | u64 | 真实表基址 |
| `0x20` | `dispatcher` | u64 | KSU `ksu_syscall_dispatcher` |
| `0x28` | `dispatcher_nr` | u64 | KSU `ksu_dispatcher_nr` 地址（u32） |
| `0x30` | `install_fd` | u64 | KSU `ksu_install_fd` |
| `0x38` | `ksu_patch_text` | u64 | KSU 写表镜像目标 |
| `0x40` | `invoke_syscall` | u64 | 重定向 kprobe 目标 |
| `0x48` | `setresuid` | u64 | `__arm64_sys_setresuid` |
| `0x50` | `setprocattr` | u64 | `__arm64_sys_setprocattr` |
| `0x58` | `tracepoint_sys_enter` | u64 | `__tracepoint_sys_enter` |
| `0x60` | `tp_register` | u64 | `tracepoint_probe_register_prio` |
| `0x68` | `tp_unregister` | u64 | `tracepoint_probe_unregister` |
| `0x70` | `ksu_sys_enter_handler` | u64 | KSU 静态 handler |

必需字段：`sys_call_table`、`dispatcher`、`dispatcher_nr`、`invoke_syscall`、`ksu_sys_enter_handler`、`tp_register`、`tracepoint_sys_enter`；`MODULE_VERSION` 为 `0.3.0`。

## 运行时顺序与载荷集成

1. 垫片 `o3_shadow_init` 校验 cfg magic/version 与必需指针，读取 `*dispatcher_nr` 槽位（拒绝 `0` 或 `>= 469`），拷贝 469 项表至 `.bss`（`o3_shadow[469]`）并填入 dispatcher。
2. 依次安装 `invoke_syscall` 重定向 kprobe、可选的 `ksu_patch_text` 镜像 kprobe 与可选的 `__arm64_sys_setresuid` fd 投递 kprobe（校验 `0x6fbb3035`），最后以 `INT_MIN` 注册 KSU 静态 `sys_enter` handler。
3. [`../o3p.c`](../o3p.c) 仅在 `O3P_O1_SHADOW=1` 下调用 `o3_shadow_prepare()` → `ksu_try_load()`（内存改写 `.init.text+0x420` 处 `CALL26` 为 `mov w0,#0` 并清重定位，`KSU_TP_NOP`）→ `o3_shadow_install()`；失败则 `o3_ksu_rollback()` 卸载 KSU 并退回 rootd（常见回退标记：`O3SHADOW_PREP_FAIL`、`O3SHADOW_SYM_MISSING`、`KSU_TP_NOP pattern_not_found`、`O3SHADOW_LOAD rc!=0`、`O3SHADOW_ROLLBACK`）。

环境变量：`O3P_SELINUX_PROFILE=o1`、`O3P_KSU_FORK=tiann`、`O3P_O1_SHADOW=1`、`O3P_O1_SHADOW_UID=<uid>`、`O3P_SHADOW_KO=<path>`。

## 兼容性与未决事项

- **精确内核匹配**：旧代 `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` 与新代 `6.18.21-android17-5-g284297031c53-abogki553682993-4k`；默认传统模式仅限 tiann v3.3.1。
- **待办**：O1 真机复测（见 [`../../docs/tech/O1_KERNELSU_SHADOW.md`](../../docs/tech/O1_KERNELSU_SHADOW.md) T1/T2）、新内核重查 `CALL26`/槽位/表长、非 tiann fork 适配、长稳与重复回滚压测，以及模块可见性（两个模块均出现在 `/proc/modules`）。
