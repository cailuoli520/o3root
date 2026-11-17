# KernelSU「隐藏 SELinux 修改」失效分析（`selinux_hide`）

状态：静态分析（2026-11-17），**未修改代码、未重启设备**。
现象来源：用户反馈 + 实机复现（SukiSU Nova 设置里开关为 ON，检测工具仍报「检测 SELinux Policy 时发现可疑问题」）。

## 1. 功能本来该做什么

KernelSU 的 `selinux_hide` 特性（`kernel/feature/selinux_hide.c`，tiann 3.3.1 与 SukiSU Nova 3.0.0 同源）让 **uid >= 10000 的应用**
看到「没有被动过」的 SELinux 视图。它需要同时完成五件事：

| # | 动作 | 实现 | 失败时 |
|---|------|------|--------|
| 1 | 伪造 `status` 页 | 复制 `selinux_state.status_page` 到 `fake_status`，late-load 下强制 `sequence=4 / policyload=1 / enforcing=1` | 只打印 `initialize_fake_status: ...`，可稍后重试 |
| 2 | 替换 `sel_handle_status_ops.open` | `ksu_patch_text(&ops->open, my_sel_open_handle_status)` | **只打印错误，enable 继续** |
| 3 | 替换 `write_op[SEL_CONTEXT]` | `ksu_patch_text(context_write, my_write_context)` | `goto unhook`，返回 **-ENOSYS** |
| 4 | 替换 `write_op[SEL_ACCESS]` | `ksu_patch_text(access_write, my_write_access)` | 同上 |
| 5 | LSM hook | `ksu_lsm_hook(selinux_setprocattr)`、`ksu_lsm_hook(selinux_inode_setxattr)` | 同上 |

其中 #3/#4 的目标是 `security/selinux/selinuxfs.c` 的
`static ssize_t (*const write_op[])(...)`（`const` → `.rodata`），#2 的目标是
`static const struct file_operations sel_handle_status_ops`（同样 `.rodata`）。
即：**这个功能依赖对只读内核数据的运行时代码/指针改写**。

## 2. 两个真实的实现缺陷（与本机平台无关）

### 2.1 开关「假 ON」

`selinux_hide_feature_set()`（`selinux_hide.c:628`）：

```c
ksu_selinux_hide_enabled = enable;      // 先置位
if (enable) {
    ret = ksu_selinux_hide_enable();    // 再尝试安装 hook
    if (!ret) ksu_selinux_hide_running = true;
}
return ret;                             // 失败时不回滚 enabled
```

而 `selinux_hide_feature_get()` 直接返回 `ksu_selinux_hide_enabled`。
所以**任何一步安装失败，内核仍向管理器汇报「已启用」**；管理器
`SettingsViewModel.setSelinuxHideEnabled` 也无视返回状态把 UI 置为 ON 并
`execKsudFeatureSave()` 持久化。用户看到开关 ON、实际一个 hook 都没装上。

### 2.2 第 2 步失败被吞掉

`hook_selinux_status_open()`（`selinux_hide.c:678`）在
`ksu_patch_text` 失败时只打印 `selinux_hide: init: patch_text sel_open_handle_status err: %d`
并清空 slot，**不返回错误** → `enable()` 继续往下走并最终返回 0。
结果是「status 页 hook 没装上，但功能报告成功」。

## 3. 平台相关失败点：玄戒（XRING）的 EL2 写保护

`ksu_patch_text` 的 arm64 实现在 `kernel/hook/arm64/patch_memory.c`：
取目标物理地址 → `set_fixmap_offset(FIX_TEXT_POKE0, phy)` → `copy_to_kernel_nofault()` → `clear_fixmap()`，
在 `stop_machine` 中执行。源码注释明确写：
「不能直接改 PTE，否则会触发 MTK MKP（更高 EL）的保护；内核的 `aarch64_insn_write` 靠 fixmap 改内存，
让 hypervisor 认为是正常内核行为。」

这与我们在 O1（XRING）上观察到的 `sys_call_table` 写失败同源：**XRING 的 EL2/XHEE 会把这类
对受保护内核页的写入挡掉**。@ayyya 在酷安（小米 15S Pro / 6.6.118）的帖子也明确写：
「由于玄戒保护问题，隐藏 seLinux 直接修改是会失败的，所以沿用了大佬的四条备用挂钩，已经可成功隐藏」。

### 我们自己的 O1 影子上还有一层叠加问题

O1 影子模式加载的是 tiann KernelSU LKM + `payload/shadow/o3ksu_shadow.c` 垫片。
垫片的 `o3_patch_pre` 只镜像 **`sys_call_table` 区间内**的 8 字节写入，然后 `return 0`
让原 `ksu_patch_text` 继续执行。`write_op[]` / `sel_handle_status_ops.open` / LSM hook 槽
都不在 `sys_call_table` 区间内 → 全部原样落到 `ksu_patch_text`，在 O1 上大概率失败；
而失败又被 2.1/2.2 吞掉 → **开关 ON、实际无效**。

## 4. 版本差异

| 版本 | 目标数 | 备注 |
|------|--------|------|
| tiann 3.3.1（tag 1） | setprocattr + context_write + access_write + status.open | 无 inode_setxattr hook |
| SukiSU Nova 3.0.0（tag 4） | 上述 + inode_setxattr | 多一个 setxattr 兜底，同样依赖 `backup_sepolicy` |

两者都需要 `backup_sepolicy`（`apply_kernelsu_rules()` 在 late-load init 时用
`ksu_dup_sepolicy(old_pol)` 创建），否则返回 `-EAGAIN` → 管理器提示“重启生效”。
我们内置的两个 `.ko` 字符串都确认包含 `feature/selinux_hide.c` 与这些错误日志。

## 5. 结论（按可能性排序）

1. **开关假 ON 是确定的**（两份源码均如此），所以“看不到效果”和“UI 显示已开启”可以同时成立。
2. **O1 影子模式必然失效**：垫片不接管这些写点，XRING EL2 会拒掉 `.rodata` 写入；
   且失败被吞掉，最终只留下一个 ON 的开关。
3. **O3（正常 KSU）也可能部分失效**：`hook_selinux_status_open` 失败不致命；
   若 `status_page` 尚未建立（`initialize_fake_status: status_page not exist`），
   fake status 永远不会被服务，app 读到的仍是真实 status。
4. 玄戒参考方案「四条备用挂钩」= 在直接写失败时改用 **hook 四条入口**（status.open / setprocattr /
   inode_setxattr / context+access 写路径）而不是改写 `.rodata`；对 O1 影子模式来说，
   这与我们已有的 kprobe 垫片是同一思路，可扩展。

## 6. 改进思路（待实现）

### P0 修复“假 ON”（低风险、可先做）

改自编译 LKM（Nova 3.0.0 源码在 `work/sukisu_nova/src`，tag 1 用 tiann 源码）：

- `selinux_hide_feature_set()`：enable 失败时回滚 `ksu_selinux_hide_enabled = false`，返回真实错误；
- `hook_selinux_status_open()` 失败改为返回错误（让 `enable()` 失败）；
- 在每次 `ksu_patch_text` 后 **readback 校验**（`*slot == my_fn`），不匹配即打印具体地址并回滚；
- 好处：即使平台不支持，管理器也会报错（虽然 UI 仍可能置 ON，但内核日志与 `Error: %d` 可诊断，
  且下次开关关闭能正确清状态）。

### P1 O1/O3 备用挂钩（需要新 LKM 或扩展垫片）

两条可选路线：

**A. 扩展 O1 垫片（改动小）**：在 `o3_shadow` 里增加
- kprobe `sel_open` 相关调用点/hook 槽，把 fake status 的返回注入；
- 对 `write_op` 的两条写路径，用“调用点 kprobe + 改寄存器”方式重定向到我们自己的 handler
  （类似 `o3_invoke_pre` 改 `invoke_syscall` 的参数）。

**B. 单独编译一版带备用挂钩的 KernelSU LKM**（改动大但通用）：
- 在 `selinux_hide.c` 里遇到 `ksu_patch_text` 失败时，退回注册 kprobe/kretprobe：
  `sel_write_context`、`sel_write_access`、`sel_open_handle_status`、`selinux_setprocattr`、`selinux_inode_setxattr`；
- fake status 用 kprobe 的 pre_handler 直接改 `filp->private_data`；
- 需要验证 kCFI 类型、stop_machine 之外 kprobe 的稳定性，以及 O1 影子的 sys_call_table 镜像不冲突。

### P2 观测与验收

- 内核日志：当前 shell 读不到 `dmesg`/`/proc/kallsyms`、无 su；需要管理器「内核日志导出」或
  我们在自编 LKM 里把 `selinux_hide` 各步结果写到 `/data/local/tmp/selinux_hide_report.txt`。
- 验收探针：一个 uid>=10000 的测试 APK 读取 `/sys/fs/selinux/status`（mmap）、`/sys/fs/selinux/context`
  写读、`/proc/self/attr/current`，对比开关前后；同时读 `/proc/self/attr/exec` 看 setxattr 路径。
- 平台差异矩阵：yingtian（O3）与 jinghu（O1）分别跑一遍，确认失败点落在 #2/#3/#4/#5 哪一步。

## 7. 参考

- 酷安 @婉曦（小米 15S Pro / 6.6.118）：“由于玄戒保护问题，隐藏 seLinux 直接修改是会失败的，
  所以沿用了大佬的四条备用挂钩，已经可成功隐藏。”
- GhostLock APK：临时 root 工具（CVE-2026-43499），内置官方 KernelSU 32680 管理器，不含自定义 LKM；
  四挂钩实现仍在其 fork 的 LKM 中，待取源码。
- 上游：tiann/KernelSU PR #3457（selinux_hide）、#3495（hide status）。

## 8. 实测（yingtian / O3 / OS4.0.21，2026-11-17）

用 SukiSU Nova 3.0.0 源码自编译诊断 LKM（加 readback 校验、失败回滚、`/proc` 诊断与启动自测矩阵；见 `work/selinux_hide/patched/ksu-selhide-test.ko`，
sha256 `acb7b5e1…`），以 custom `.ko` 经 payload 加载（KALLSYMS 260/260、insmod rc=0、KSU live）。

**模块 init 阶段**：

- fake status 成功（`seq=4 pol=1 enf=1`）；
- `sel_handle_status_ops.open` 的 `ksu_patch_text` 返回 **0**，但 readback 仍是原值（`now=...f37344` ≠ `want=...afff24`）→ **静默不落地**；
- `hook_selinux_status_open()` 以 `-EIO` 失败，但上游 `ksu_selinux_hide_init()` 忽略该返回值。

**自测矩阵**（在 insmod 进程上下文、`apply_kernelsu_rules()` 之后执行）：

| 场景 | 行为 | 结果 |
|------|------|------|
| s0 正常 enable | status open patch | ret=0 但 readback 不变 → -EIO，enable 返回 -ENOSYS |
| s1 跳过 status | `context_write` patch | ret=0 但 readback 不变 → 失败 |
| s2 再跳过 context | `access_write` patch | ret=0 但 readback 不变 → 失败 |
| s3 再跳过 access | `ksu_lsm_hook(setprocattr)` | 返回 **-14 (EFAULT)**（patch 槽 readback 不匹配） |
| s4 全跳过 | 仅走完流程 | enable 成功（对照） |

**结论**：在 yingtian（O3 / XRING）上，`selinux_hide` 的四个 `.rodata`/LSM 改写点**全部静默失败**——
`ksu_patch_text` 的 fixmap 写入返回成功，但 EL2/XHEE 把写入丢弃（readback 校验才能发现）。
这与酷安帖“玄戒保护导致隐藏 SELinux 直接修改失败”一致；上游代码吞掉错误 + `feature_set` 不回滚，
最终表现为“开关 ON、实际无效”。这也解释了为什么检测工具仍能看出 SELinux 被修改。

## 9. 下一步

1. **fallback 挂钩（P1）**：用 kprobe 替代 `.rodata` 直接改写（O1 影子已验证 kprobe 在该平台可用）：
   - `sel_open_handle_status`：kretprobe 后把 `filp->private_data` 换成 fake status；
   - `sel_write_context`/`sel_write_access`：在 `sel_write` 内间接调用点做 kprobe，改寄存器重定向到自定义 handler；
   - `selinux_setprocattr`/`selinux_inode_setxattr`：kprobe/kretprobe 包装（需要按 backup policy 计算或直接拒绝）。
2. **先在 yingtian 验证 kprobe 可行性**：自编译 LKM 注册 kprobe 到 `sel_open_handle_status`，读取
   `/sys/fs/selinux/status` 触发并记录命中；若 kprobe 也被 EL2 拒绝，则改走“VFS 层 kprobe 过滤 selinuxfs 读写”的方案。
3. 完成 fallback 后做 app uid>=10000 的验收探针（读 status / 写 context / attr/current），并与检测工具对比。
4. 最后再决定是否把修补后的 LKM 内置进发布包（当前用户要求：仅以 custom `.ko` 测试，不内置）。

### 9.1 备用挂钩验证（2026-11-17 夜，yingtian / O3）

在诊断 LKM 上验证了两条不依赖 `.rodata` 写的 fallback 原语，均成功：

1. **status 页：kretprobe 替换 `filp->private_data`**
   - `register_kretprobe("sel_open_handle_status")` → `rc=0`；
   - 内核态 `filp_open("/sys/fs/selinux/status")` 触发：`KRP hits=1`，返回后 `filp->private_data`
     由原 status 页替换为 `fake_status`（`after == fake != last_private`）。
2. **context/access 写：`selinux_transaction_write` 间接调用点 kprobe 重定向**
   - 运行时扫描 `selinux_transaction_write` 指令，找到 `blr x8`（`addr=...+0x7c, rn=8`），
     `register_kprobe` → `rc=0`（说明 kprobe 的 text patch 在 O3 上可用，与 `.rodata` 被拒形成对比）；
   - 在 pre-handler 中按 `file_inode(file)->i_ino`（`SEL_CONTEXT=5` / `SEL_ACCESS=6`）把 `blr` 目标寄存器
     改成自定义 handler；直接走 `f_op->write` 的验证调用返回 `TW call ret=49 hits=1 called=1 data=SELH_FB_OK`
     —— 重定向生效，且响应可通过 transaction read 读回。

结论：**“四条备用挂钩”路线在 O3 可行**。kprobe 的 text patch 能落地（而 `ksu_patch_text` 对 `.rodata`
的 fixmap 写被 EL2 丢弃），因此可以完全绕开 `ksu_patch_text`，用 kprobe/kretprobe 实现
status、context、access 三个隐藏点；`selinux_setprocattr` / `selinux_inode_setxattr` 两个 LSM 点需要
另外用调用点 kprobe 或 kretprobe 包装（静态调用点定位与 CFI 需进一步验证），可作为第二阶段。

## 10. Companion LKM PoC：不写 .rodata 的 status 隐藏（2026-11-17 夜）

第 8 节的失败矩阵表明：在 XRING 设备上，`ksu_patch_text` 对 `.rodata`（`write_op[]`、`sel_handle_status_ops.open`、LSM hook 槽）的写入会静默不落地。第 9.1 节已验证 kprobe/kretprobe 的 text patch 能正常工作。据此做了一版 **status-only companion LKM** 的原型，目标是在使用**官方 KernelSU LKM** 时也能真正隐藏 SELinux 修改（不要求重新编译 KernelSU）。

### 10.1 设计

- 模块形态：独立 `.ko`（`o3selhide`），由 payload 在官方 KernelSU LKM 加载前/后以 `finit_module` 加载；不修改、不依赖 KernelSU 内部实现。
- 机制：`register_kretprobe("sel_open_handle_status")`，在返回时把 `filp->private_data`（真实 `selinux_state.status_page`）替换成 fake 页。fake 页在 init 时 `alloc_page(GFP_KERNEL|__GFP_ZERO)`，首次命中时从真实页 `memcpy` 整页再改字段：
  `version=1`、`sequence=0x5e1f`、`enforcing=1`、`policyload=0xbeef`（0x5e1f/0xbeef 是测试标记，真实值应对齐官方 selinux_hide 的 late-load 补偿：sequence=4、policyload=1）。
- uid 门控：模块参数 `min_uid`（默认 10000，对齐上游只隐藏 app uid）+ `fake_all=1` 测试开关。
- 报告只用 `printk`（可通过 dmesg 读取），不写文件——这是第一版失败后的修正。

### 10.2 第一版为什么加载失败（重要坑）

第一版 companion 用 `filp_open`/`kernel_write` 写报告文件，`finit_module` 返回 `EACCES(13)`。抓 dmesg 得到：

```
o3selhide: no extended symbol version for module_layout      # 仅 warning
o3selhide: Unresolved symbol filp_open (err -2)              # GKI 6.18 不再导出 filp_open
o3selhide: Cannot use protected symbol kernel_write          # kernel_write 被 MODULE_SIG_PROTECT 标记
o3selhide: Unresolved symbol kernel_write (err -13)
```

`CONFIG_MODULE_SIG_PROTECT=y`：未签名模块若引用“受保护导出符号”（`kernel_write` 在内）会直接被 `-EACCES` 拒绝。第一版还带文件 IO 的 selftest，所以整模块加载失败。改用 printk + 把测试放到 payload 的用户态后，模块（210,624 B，sha256 `4a3451e207906400216d4873f550e25095243d6ff0f7e1265e1481e4e67c3589`）正常加载。

### 10.3 实测（yingtian / O3 / OS4.0.21，官方 KernelSU LKM）

测试 payload 在 `armed_tail()` 里先加载 companion，再加载官方 `kernelsu.ko`；payload 内新增 mmap 探针读 `/sys/fs/selinux/status`（`COMPANION_STAT version/seq/enf/pol/deny`）。

- `fake_all=1`（boot `ea5bc34c…`）：companion `finit rc=0`，dmesg `o3selhide: init ret=0 fake_all=1`、`o3selhide: status swapped uid=0 swaps=1 fake_all=1`；探针 `stock` 为真实 `1/4/1/1`，`after` 变成标记值 `1/24095/1/48879`。**status 页替换成功**。
- `min_uid=2000`（boot `1b09044b…`）：payload 内探针以 uid 0 读取 → 真实值 `1/4/1/1`；随后 `adb shell`（uid 2000）执行同一探针 `--stat` → 标记值 `1/24095/1/48879`。**uid 门控生效**。
- 两次 run 中官方 KernelSU LKM 均照常加载（`KSU_MODULE LIVE`、`kernelsu 192512`、Enforcing）。

### 10.4 尚未完成

1. **app uid（>=10000）端到端**：需要一个小探针 APK（uid 10xxx）读 status 验证；也可以临时把 `min_uid` 设为 2000 做等价验证（已完成）。
2. **context/access 写路径**：`/sys/fs/selinux/context`、`access` 的写 handler 是 `write_op[]` 表项，需要改成对 `sel_write` 内 `blr` 调用点的 kprobe 重定向（第 9.1 节验证过该手法），且 handler 要用 KernelSU 的 `backup_sepolicy` 做策略转换（可从官方 `.ko` 的符号/段偏移取得，或等 companion 自带一份初始策略副本）。
3. **两个 LSM 点**：`selinux_setprocattr`/`selinux_inode_setxattr`，做法同理（kretprobe 包装）。
4. **与官方开关联动**：读取官方 LKM 的 `ksu_selinux_hide_enabled` 变量（需要模块 base + 符号偏移）来跟随管理器“隐藏 SELinux 修改”开关；或者由 App 侧在开关变化时通知 companion。
5. **打包**：companion 需嵌入 payload 容器或 APK assets，再由 payload 加载（用户此前要求：验证完成前不要内置发布包）。

### 10.5 app uid 直读的额外限制（重要）

为了做 app uid 端到端验证，临时构建了一个 `o3.probe`（uid `10387`）读 `/sys/fs/selinux/status`。结果：

```
uid=10387 err=java.io.FileNotFoundException: /sys/fs/selinux/status: open failed: EACCES (Permission denied)
```

即 **untrusted_app 读 selinuxfs status 本身就被 SELinux 策略拒绝**（与 companion 无关；启用了 fake 页也一样打不开）。因此：

- 上游 `selinux_hide` 的 uid>=10000 门控适用于“能打开 selinuxfs 的 app 域”（例如系统/特权应用，或带 Shizuku/root 的检测器）；对普通 untrusted_app 来说这一路本来就读不到。
- 我们的 companion 验证改用 uid 门控等价方式：`min_uid=2000` 时 uid 0 读真实、uid 2000 读 fake；`min_uid=10000` 时 uid 0 / uid 2000 均读真实（本轮 boot `5107de5a…`、`c9d6064f…` 等日志可复现）。
- 若要让“普通 app 也能读到 fake status”，需要额外伪造 selinuxfs 的读取路径（VFS/LSM 层），不在本 PoC 范围。

### 10.6 context/access 的进一步结论（2026-11-17 深夜）

尝试把 context/access 也用“调用点 kprobe 重定向”复刻，遇到两个硬约束：

1. **RANDSTRUCT**：`struct selinux_state` 标注了 `__randomize_layout`，`policy` 指针的偏移在编译期随机化（依赖构建 seed）。要按“临时把 `selinux_state.policy` 切到官方 KernelSU 的 `backup_sepolicy`、调用后再切回”的思路实现，必须取得本机 vmlinux 的 BTF/DWARF 偏移；`/sys/kernel/btf/vmlinux` 对 shell 域是 EACCES（只能在提权后的 Permissive 窗口内由 payload 复制，且本机没有 DWARF 版本的 vmlinux 可直接解析）。DDK 的 6.18.32 vmlinux 与设备 6.18.21 的 RANDSTRUCT seed 不保证一致。
2. **符号导出面**：设备 DDK 的 `Module.symvers`（18,414 项）里 `kallsyms_*` 与 `security_context_to_sid*` 系列均不可见，无法从 companion 直接调用策略转换 API；`kallsyms_on_each_match_symbol` 是否可导入需单独用最小模块实测。

因此 status-only companion 是当前可交付的稳健部分；context/access 与两个 LSM 点需要额外一步：**在 Permissive 窗口内让 payload 复制 `/sys/kernel/btf/vmlinux` 并解析出本机 `selinux_state` 布局与 `backup_sepolicy` 的模块符号地址**，再把这些偏移作为模块参数传给 companion。该项工作量明显大于 status 部分，建议作为下一阶段（单独分支/单独版本）。

### 10.7 现阶段可集成的形态（建议）

1. **opt-in**：App 侧新增“隐藏 SELinux 修改（实验）”开关（默认关）；开启时 `PayloadRunner` 导出 `O3P_SELHIDE=1`，payload 在加载官方 KernelSU LKM 成功后，从 APK asset 释放 `o3selhide.ko` 并 finit（参数 `min_uid=10000`，O1 影子模式可设 `min_uid=2000`）。
2. 不改官方 KernelSU LKM、不写 `.rodata`，失败时只打印日志、不影响提权流程。
3. 已知边界：只对“能打开 selinuxfs status 的进程”生效（untrusted_app 本身被 SELinux 拒绝，见 10.5）；context/access/LSM 三点在下一阶段补齐。

## 11. Resolution (v4.1.1) — access-seqno rewrite instead of policy translation

Sections 8–10 established the platform facts behind the failure: on XRING
(`yingtian` / O3 and the O1 shadow path) every `ksu_patch_text` write to
`.rodata` reports success but is silently dropped by EL2/XHEE, while kprobe
text patches do land. v4.0.1/v4.1.0 therefore shipped a status-only companion
that replaces `filp->private_data` with a fake page via
`register_kretprobe("sel_open_handle_status")`; section 10.6 deferred
context/access because a real policy translation needs KernelSU's
`backup_sepolicy`.

**What check-Eros still saw.** With the pre-v4.1.1 companion loaded,
`/sys/fs/selinux/status` reported the upstream late-load values
(version=1, sequence=4, enforcing=1, policyload=1, deny_unknown=1), but
`/sys/fs/selinux/access` responses still came from the live policy modified by
`apply_kernelsu_rules()`: `check-Eros 4.6.3` cross-checks the
`status.sequence/policyload` pair against the `seqno` field of the
`av_decision` line and flagged `status.sequence/policyload、access seqno` as the
"检测 SELinux Policy" card (7 anomaly items in total, one more than a clean
boot).

**Why translating through the backup policy is not possible for us.** Upstream
KernelSU computes `av_decision` against KernelSU's own pre-injection policy
copy (`ksu_dup_sepolicy(old_pol)` → `backup_sepolicy`, seqno=1), so its access
responses agree with the late-load status values by construction. Our external
companion cannot reproduce that: (a) `struct selinux_state` is
`__randomize_layout` (RANDSTRUCT), so the `policy` pointer offset is fixed per
build seed and cannot be computed from the DDK vmlinux; (b) `backup_sepolicy`
is a KernelSU-internal symbol, not exported to an independent module; (c) the
device DDK `Module.symvers` does not expose the `security_context_to_sid*` /
`kallsyms_*` conversion surface needed to rebuild a policy view. Lifting that
would require the payload to copy `/sys/kernel/btf/vmlinux` inside the
Permissive window and resolve the `selinux_state` layout plus the module symbol
address — the multi-stage work noted in 10.6, not a companion-only change.

**The v4.1.1 fix: rewrite the response token.** Because the detector reads the
seqno field rather than the full policy verdict, the companion keeps the
kprobe/call-site redirection already validated in 9.1: a kprobe on the
`blr x8` call site inside `selinux_transaction_write` dispatches
`SEL_CONTEXT` (5) / `SEL_ACCESS` (6) writes to the companion; for
`SEL_ACCESS` the `av_decision` line (`"%x %x %x %x %u %x"`: allowed,
`0xffffffff`, auditallow, auditdeny, seqno, flags) has its seqno token
rewritten from the live policy value **2** (after KernelSU rule injection) to
the clean-boot value **1** for app uids (≥ 10000). The fake status page, the
app-uid `context`/`access` "ksu" filter and module self-hiding are unchanged;
`assets/o3selhide.ko` is now 224,496 B, sha256
`4c6eb682ca93efa851c7555b5066cb446b97c3fdb3d525e0709ec1fe7b0be213` (APK
`release/o3root2-v4.1.1.apk` 14,456,469 B, sha256
`8abf0f26a02902a4d7ef5be4b6eccbb07680690d88f60db9c13aa440f92a465b`,
versionCode 40101). It changes the status/seqno view only — the av_decision
content itself is still computed against the injected policy, and privileges
and behaviour are untouched.

**Measured before/after** (maintainer, `yingtian`, Xiaomi Pad 9 Pro Max,
`OS4.0.21.0.XBMCNXM`, kernel
`6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`; 春秋 Native
check-Eros 4.6.3):

| state | anomaly items | "检测 SELinux Policy" card |
|---|---|---|
| clean boot, no KernelSU (baseline) | 6 | absent |
| KernelSU + pre-v4.1.1 companion | 7 | present (`status.sequence/policyload、access seqno`) |
| KernelSU + v4.1.1 companion | 6 | absent |

Evidence screenshots: `work/selhide_companion_seqno/det_baseline.png` (clean
boot, 6 items), `det_apk2.png` (KernelSU + shipped v4.1.1 companion, 6 items),
and the earlier failing run `det_v9.png` (7 items, with the SELinux card). The
app end-to-end flow was not re-run for v4.1.1 because only the companion asset
changed; the shipped `assets/o3selhide.ko` was verified byte-identical inside
the APK and loaded through the payload path. Known limits: only the seqno
token is rewritten, only for app uids ≥ 10000, and only where the detector
reads the status/access surface — this is not general anti-detection, and the
ordinary `untrusted_app` domain still cannot open selinuxfs at all (10.5).
