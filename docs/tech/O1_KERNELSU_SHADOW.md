# O1 KernelSU 影子系统调用表（v3.3.7.2+）

> English version: [`O1_KERNELSU_SHADOW.en.md`](O1_KERNELSU_SHADOW.en.md). 若中英文存在差异，以中文主版为准。

**状态**：v3.3.7.2 引入，沿用至当前 **v4.4.4**（垫片 `o3ksu_shadow.ko` 大小 `19,288 B`，sha256 `1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50`；内置 `tiann` LKM 已在 v4.4.3 回退至 `v3.3.1` 恢复与 v4.4.1 一致的 O1 基线；O1 传统/自适应/自定义 `.ko` 选项见 [`PROFILES.md`](PROFILES.md)，v4.3.3 起 O1 影子模式显式禁用 Wacom）。仅在两代精确分析过的 O1 内核上自动启用；v3.3.5 的纯 rootd 路径（`O3P_NOKSU=1`、`@o3p_rootd`）保留作回退。该路径目前仅在 `jinghu` / OS4.0.5.0 上有**一次社区实测成功**（2026-11-15，v3.3.7.2：SELinux Enforcing、KernelSU 管理器显示 LKM 工作中，证据见 [`../evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md)）；**维护者未独立复验**，`dijun` / `violin`、旧代内核、重启复测以及管理器 `su` / 模块安装仍未验证，请勿将其表述为“已全面验证”。

## 首次真机实测（2026-11-15）

影子路径的首次真机运行记录来自 `jinghu`（小米平板 7 Ultra，型号 `25032RP42C`）、HyperOS `OS4.0.5.0.XOXCNXM`（Android 17）、内核 `6.18.21-android17-5-g284297031c53-abogki553682993-4k`（新代）、App v3.3.7.2 / versionCode 31。观测到的日志标记：`O3SHADOW_PREP got=6`、`KSU_TP_NOP n=1 off=0x22420`、`KSU_SE_NOP n=1 off=0x22148`、`KSU_MODULE LIVE`、`O3SHADOW_SYM got=5`、`O3SHADOW_CFG rc=0`、`O3SHADOW_FINIT done=1 status=0x0 rc=0 shim=1`、`O3SHADOW_LOAD rc=0 shim=1`、`SELINUX_RESTORE rc=0 enforce=1`、`ROOTD start … uid=0 euid=0 sock=@o3p_rootd`、`FULLROOT armed=1`，随后输出 `✔ O1 影子模式成功：KernelSU LKM 工作中，@o3p_rootd 常驻…`。终态为 SELinux Enforcing；管理器 v3.3.1 (32680-5) 显示“工作中 [越狱模式] / LKM”。该记录仅为单点数据，未测重启复验、管理器 `su` 授权/模块安装及第二次冷启动。截图与转录日志见 [`../evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md)。

## 问题背景

在 O1（XRING）平台，KernelSU LKM 对 `sys_call_table` 的页补丁无法落地：EL2 hypervisor 将该页映射为只读。LKM 虽可加载，但真实表中的 dispatcher 槽位仍停留在 `__arm64_sys_ni_syscall`，因此 KSU 通过其 host handler 路由的首个系统调用会返回 `-ENOSYS`，导致设备基本不可用直至重启。v3.3.5 因此在 O1 上完全跳过 LKM。

修复方案必须同时满足两条约束：

1. 绝对不能写入真实 `sys_call_table` 所在内核页；
2. 在可用的分发表生效前，绝不能注册 KSU 的 `sys_enter` host handler（否则任何失败都会打开 `-ENOSYS` 窗口）。

## 实现方式：私有影子表，最后注册 handler

v3.3.7.2 在轻量 GPL-2.0 垫片模块内构建私有 **影子 `sys_call_table`** 并重定向分发，最后再注册 KSU 的 handler：

1. **准备阶段（LKM 加载前）**：`o3_shadow_prepare()` 通过 kallsyms 解析 `sys_call_table`、`invoke_syscall`、`__arm64_sys_setresuid`、`__tracepoint_sys_enter`、`tracepoint_probe_register_prio` 与 `tracepoint_probe_unregister`，填充配置块（`struct o3_shadow_cfg` v3），并从 `O3P_SHADOW_KO`（默认 `/data/local/tmp/o3ksu_shadow.ko`）暂存垫片。
2. **改写内存中的 LKM 副本**：`insmod` 前，载荷将 tiann v3.3.1 LKM 内存副本中的两处 `CALL26`——延迟注册调用（`.init.text+0x420` 处的 `tracepoint_probe_register_prio`）与延迟 `setenforce(true)`（`+0x148`）——改写为 `mov w0, #0`（`0x52800000`），并把对应重定位项清成 `R_AARCH64_NONE`。两步缺一不可：直接填 `NOP`（`0xd503201f`）会被 `apply_relocate_add()` 重定位成 `0xd4000000` 段 `BRK`/异常指令；而不清 `w0`（残留 `__tracepoint_sys_enter` 低 32 位）会让随后的 `cbnz w0` 走入错误分支导致 `insmod` 失败。仓库内 `payload/lkm/` 文件保持逐字节不变。屏蔽 `setenforce(true)` 是为了防止在步骤 3 通过 `/proc/kallsyms` 读取模块符号前就恢复 Enforcing；垫片就绪后载荷会写 `1` 到 `/sys/fs/selinux/enforce`（`SELINUX_RESTORE`）确保终态仍为 Enforcing。
3. **安装垫片**：`o3_shadow_install()` 解析 5 个 KSU 符号（`ksu_syscall_dispatcher`、`ksu_dispatcher_nr`、`ksu_install_fd`、`ksu_patch_text`、`ksu_sys_enter_handler`），回填 cfg 并 `finit_module` 加载垫片。垫片 init 顺序执行：
   - 校验 cfg magic（`0x4f335348`）与版本 `3` 及必需指针；
   - 从 `*ksu_dispatcher_nr` 读取槽位号（拒绝 `0` 或 `>= 469`）；
   - 将真实 `sys_call_table` 的全部 469 项复制到模块 `.bss` 中的 `o3_shadow[469]`；
   - 把 KSU dispatcher 写入影子表对应槽位；
   - 在 `invoke_syscall` 上安装 kprobe，将系统调用表指针从真实表重定向到影子表；
   - 用 kprobe 镜像转发 KSU `ksu_patch_text` 的 8 字节写表操作到影子表（真实页绝不被写入）；
   - 若开启 `O3_FLAG_INSTALL_FD`（native magic `0x6fbb3035`），通过 `__arm64_sys_setresuid` kprobe 投递管理器 fd；
   - **最后**再调用 `tp_register(tracepoint_sys_enter, ksu_sys_enter_handler, NULL, INT_MIN)` 注册 KSU 的静态 `sys_enter` handler。
4. **失败安全回滚**：任一步骤失败，载荷立即执行 `syscall(SYS_delete_module, "kernelsu", O_NONBLOCK)` 并回退至 v3.3.5 纯 rootd 路径。由于 handler 最后注册且卸载时最先移除，不会出现 `-ENOSYS` 窗口。

成功且垫片生效后，载荷向 `/sys/fs/selinux/enforce` 写 `1`（`SELINUX_RESTORE rc=0 enforce=1`）；KernelSU 管理器正常工作，同时 `@o3p_rootd` 仍作为第二路径保留。

## 载荷加载顺序与标记

App 在已分析内核上导出 `O3P_SELINUX_PROFILE=o1`、`O3P_KSU_FORK=tiann`、`O3P_O1_SHADOW=1`、`O3P_O1_SHADOW_UID=<manager uid>`、`O3P_SHADOW_KO=<staged path>`：

```text
if (O3P_O1_SHADOW) o3_shadow_prepare();     # 6 个符号；O3SHADOW_PREP got=6
ksu_try_load();                              # 将 CALL26 改为 mov w0,#0 并清重定位；KSU_TP_NOP
if (shadow && ksu load failed) -> O3SHADOW_KSU_LOAD_FAIL
else if (o3_shadow_install() != 0) -> o3_ksu_rollback()   # O3SHADOW_ROLLBACK
```

| 阶段 | 日志标记 |
|---|---|
| NOP 改写完成 | `KSU_TP_NOP n=1 off=0x...` |
| LKM 加载 | `KSU_MODULE LIVE` |
| cfg 准备完成 | `O3SHADOW_PREP got=6 uid=... table=... inv=... suid=... tp=... treg=... tunreg=...` |
| 垫片符号解析 | `O3SHADOW_SYM got=5 disp=... nr=... fd=... patch=... handler=...` |
| 垫片加载完成 | `O3SHADOW_LOAD rc=0 target_uid=...` |
| 回滚 | `O3SHADOW_ROLLBACK delete_module rc=... errno=...` |
| 诊断报告 | `/data/local/tmp/o3shadow_report.txt`（modules / enforce / uptime） |

## `cfg v3` 契约

`struct o3_shadow_cfg` 位于垫片 `.data` 段，8 字节对齐，共 17 个字段、总计 **0x78 字节**：

| 偏移 | 字段 | 含义 |
|---|---|---|
| `0x00` | `u32 magic` | `0x4f335348`（`"O3SH"`） |
| `0x04` | `u32 version` | `3` |
| `0x08` | `u32 target_uid` | 管理器 uid（`O3P_O1_SHADOW_UID`） |
| `0x0c` | `u32 dispatcher_slot` | 未使用；实际槽位号从 `dispatcher_nr` 读取 |
| `0x10` | `u32 flags` | bit 0 = `O3_FLAG_INSTALL_FD` |
| `0x14` | `u32 reserved` | `0` |
| `0x18` | `u64 sys_call_table` | 真实 `sys_call_table` |
| `0x20` | `u64 dispatcher` | KSU `ksu_syscall_dispatcher` |
| `0x28` | `u64 dispatcher_nr` | KSU `ksu_dispatcher_nr` 地址（u32 槽位号） |
| `0x30` | `u64 install_fd` | KSU `ksu_install_fd` |
| `0x38` | `u64 ksu_patch_text` | KSU 写表镜像目标 |
| `0x40` | `u64 invoke_syscall` | 重定向 kprobe 目标 |
| `0x48` | `u64 setresuid` | `__arm64_sys_setresuid`（fd 投递） |
| `0x50` | `u64 setprocattr` | `__arm64_sys_setprocattr`（预留同路径） |
| `0x58` | `u64 tracepoint_sys_enter` | `__tracepoint_sys_enter` |
| `0x60` | `u64 tp_register` | 内核 `tracepoint_probe_register_prio` |
| `0x68` | `u64 tp_unregister` | 内核 `tracepoint_probe_unregister` |
| `0x70` | `u64 ksu_sys_enter_handler` | KSU 静态 `sys_enter` 回调 |

必需指针（缺一则 init 拒绝加载）：`sys_call_table`、`dispatcher`、`dispatcher_nr`、`invoke_syscall`、`ksu_sys_enter_handler`、`tp_register`、`tracepoint_sys_enter`。其余指针按功能可选，但正常流程的 `O3SHADOW_SYM` 需要 `ksu_install_fd` 与 `ksu_sys_enter_handler`。

## 兼容性约束

- **仅限两代精确内核**：旧代 `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`（`sha256 0d9917ca…`，`selinux_state 0xffffffc082958630`，42,936,832 B）与新代 `6.18.21-android17-5-g284297031c53-abogki553682993-4k`（`sha256 1a971c83…`，`selinux_state 0xffffffc082959630`，42,940,928 B）。其他 O1 构建均走宽松门禁并回退 rootd，不进入影子模式。
- **默认限定 tiann KernelSU v3.3.1**：垫片依赖该 LKM 的符号集、`.init.text+0x420` 处 `CALL26` 位置以及 `ksu_patch_text` 写表行为；传统模式下由载荷请求 `O3P_KSU_FORK=tiann`，实验性自适应模式与自定义 `.ko` 需通过 `O1LkmValidator` 校验（尚未经 O1 真机验证）。
- **469 项影子表**：`o3_shadow[469]`；槽位号 `<= 0` 或 `>= 469` 直接拒绝。
- **版本锁与零页写**：`MODULE_VERSION "0.3.0"`，cfg magic/version 防止旧垫片混用；真实表页永不写入。

## 失败模式与回滚

| 失败情况 | 表现行为 |
|---|---|
| 垫片资产缺失 / `SHADOW=0` 构建 | 不进入影子模式，直接走 rootd 路径 |
| cfg 符号解析缺失 | `O3SHADOW_PREP_FAIL`，走 rootd 路径 |
| KSU LKM 加载失败 | `O3SHADOW_KSU_LOAD_FAIL`，走 rootd 路径 |
| KSU 符号缺失（`O3SHADOW_SYM_MISSING`） | 调用 `o3_ksu_rollback()`（`O3SHADOW_ROLLBACK`），回退 rootd |
| `finit_module` 拒绝垫片 | 同上回滚；检查 `dmesg` |
| 垫片加载后后续步骤失败 | 垫片 init 自行摘除 probe；`O3SHADOW_ROLLBACK` 卸载 LKM |
| 半加载导致 `-ENOSYS` | 非预期情况（handler 最后注册、最先卸载）；若遇到请重启并反馈 |

`delete_module("kernelsu")` 能够成功是因为该 LKM 由载荷加载且尚未被引用；`/data/local/tmp/o3shadow_report.txt` 会在回滚前记录当前状态。

## 测试计划（仅限自有硬件）

- **T0** 干净启动基线：`getenforce` = Enforcing，`/proc/modules` 无 `kernelsu`，记录 `uname -r`。
- **T1** **新代**内核影子加载：期望 `KSU_TP_NOP n=1 off=0x420` → `KSU_MODULE LIVE` → `O3SHADOW_PREP got=6` → `O3SHADOW_SYM got=5` → `O3SHADOW_LOAD rc=0`，管理器自动打开，`getenforce` = Enforcing，无 `-ENOSYS`。**2026-11-15 社区实测通过一次**，仍需更多样本复核。
- **T2** **旧代**内核影子加载：同上标记，`base=0xffffffc082958630` / `SELWRITE target=0x…958629`。
- **T3** 强制失败回退：移除垫片或 `SHADOW=0`，确认 `O3SHADOW_ROLLBACK` → rootd 回退、无 `-ENOSYS`、可干净重启。
- **T4** 重启恢复：T1/T2 之后重启确认无残留 root、`kernelsu` 与临时文件。

完整日志收集与反馈清单见 [`../guides/TESTING_O1.md`](../guides/TESTING_O1.md)。

## 产物、构建与许可说明

- **随包垫片资产**：`assets/o3ksu_shadow.ko` `19,288 B`，sha256 `1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50`（自 v3.3.7.2 至 v4.4.0 未变；v3.3.7.2 实测留证见 [`../evidence/o1-shadow-success-2026-11-15/README.md`](../evidence/o1-shadow-success-2026-11-15/README.md)）。
- **构建命令**（需 DDK `android17-6.18` kdir）：

  ```bash
  make -C /path/to/ddk/kdir/android17-6.18 M="$PWD/payload/shadow" \
       ARCH=arm64 CROSS_COMPILE=aarch64-linux-gnu- LLVM=1 LLVM_IAS=1 CC=clang modules
  llvm-strip --strip-debug payload/shadow/o3ksu_shadow.ko
  ```

  App 默认开启 `SHADOW=1` 自动打入垫片（可通过 `SHADOW_KO=…` 覆盖）。
- **洁净室与许可说明**：[`payload/shadow/o3ksu_shadow.c`](../../payload/shadow/o3ksu_shadow.c) 为本项目原创 **GPL-2.0** 代码，不含第三方二进制或源码片段；仅在运行期通过 kallsyms 链接内核与 KernelSU 符号。随包内嵌的 LKM 与管理器 APK 仍为未修改的上游 GPL-3.0 产物（见 [`../../NOTICE.md`](../../NOTICE.md)）。

## 已修复问题与未决事项

### v3.3.7.2 已修复：kCFI 类型哈希不匹配

首个 v3.3.7.x 硬件测试包曾用 `void *` 声明 `tracepoint_probe_register_prio` 与 `tracepoint_probe_unregister`，因与内核 `struct tracepoint *` 原型 kCFI 类型 ID 不一致导致 `CFI failure at init_module`（`expected type: 0x5a76993b`）。必须保持精确原型（对应 `call-site id` `0x687e7b47`），切勿简化为 `void *`：

```c
struct tracepoint;
typedef int (*o3_tp_reg_fn)(struct tracepoint *tp, void *probe, void *data, int prio);
typedef int (*o3_tp_unreg_fn)(struct tracepoint *tp, void *probe, void *data);
```

### 仍待解决事项

1. **硬件复测（T1–T4）**：T1 仅有 2026-11-15 单次社区成功记录；T2（旧代）、T3（强制回滚）、T4（重启恢复）、`dijun`/`violin` 以及管理器 `su`/模块操作均未验证。
2. **新 O1 内核再校验**：若出现第三代 O1 内核，必须重查 tiann LKM 的 `CALL26` 偏移、`ksu_dispatcher_nr` 槽位及表长。
3. **KernelSU 分支锁定**：传统模式绑定 tiann v3.3.1；其余 LKM 需匹配相同符号集与 `CALL26` 约束。
4. **长稳与重复回滚**：尚未测试高负载下 kprobe/影子表长时间稳定性与 `O3SHADOW_ROLLBACK` 后重试。
5. **无隐藏层**：`kernelsu` 与 `o3ksu_shadow` 会出现在 `/proc/modules` 中；状态隐藏由独立 companion 负责（但不消除全部模块侧信道）。
6. **`ksu_patch_text` 行为变化**：若未来 KernelSU 改动写表方式，镜像 kprobe 需同步复核。
