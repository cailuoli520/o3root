# O1（XRING）测试指引 —— 正式版 v3.3.6

> 英文原版：[`TESTING_O1.md`](TESTING_O1.md)

本文指导在小米 **O1（XRING）SoC** 设备（`dijun` / `jinghu` / `violin`）上测试
**正式版 v3.3.6**。v3.3.6 的 O1 profile 已内置在正式版 APK 中，不再需要单独的
测试构建；正式版**没有**隐藏 root 控制台，root 请通过日志里的 `ROOTD_OUT` 或
`adb` 验证。

O1 现有**两代内核**，v3.3.6 都支持：

- **旧代 OS4.0.0.x**：已由社区实测一次（`jinghu` / OS4.0.0.16），维护者未独立复验；
  `dijun` / `violin` 未测试。
- **新代 OS4.0.5.0 / 4.0.6.0**：2026-11-14 只做了静态分析，**没有任何真机验证**；
  v3.3.6 的双常量选择逻辑本身也尚未在真机上执行过。

每次测试都可能弄坏启动，只测试你拥有且能自行恢复的设备。

## 验证状态

| 项目 | 状态 |
|---|---|
| 旧代 O1 端到端 root | **社区实测一次**：GitHub issue #2，@Silas-02 于 2026-11-07 在 Xiaomi Pad 7 Ultra `jinghu` 上报告 —— HyperOS `OS4.0.0.16.XOXCNXM`，Android 17 / API 37，内核 `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`，**bootloader 锁定 / vbmeta green**。两次干净启动均在 10 s 内取得 `uid=0` 且 `@o3p_rootd` 常驻（尝试 1–2 次）。当时用的是 v3.3.5 时代构建；v3.3.6 在旧代内核上的行为按其说明应与 v3.3.5 一致，但 v3.3.6 本身未在旧代上复测。 |
| 新代 O1（OS4.0.5.0 / 4.0.6.0） | **仅静态分析**（2026-11-14）。内核 `6.18.21-android17-5-g284297031c53-abogki553682993-4k` 与旧代逐项比对后只有 `selinux_state` 地址不同，但**无真机验证**。 |
| v3.3.6 双常量修复 | **未在真机上执行过**：payload 的两代常量选择逻辑和 App 的新门禁都只经过源码/静态检查。 |
| 维护者复现 | **未做** —— 维护者没有独立复现任何 O1 结果。 |
| `dijun` / `violin` | **未测试**。 |
| 宽松门禁构建 | 未测试。门禁也接受 `6.18.21-android17…-4k` 系列中其他 OS4.0.x 构建；这些构建沿用 O1 `selinux_state` 地址且未逐构建比对，属于已知风险。 |

**v3.3.5 及更早版本（包括 `v3.3.5-o1-test`）在新代 OS4.0.5.0 / 4.0.6.0 上会失败**，
原因是它们只带旧 `selinux_state` 常量；新 OTA 必须使用 v3.3.6。

不要把这理解为对所有 O1 设备的支持。一台 `jinghu` 的报告只能说明旧代整条链在该机
可用；不同机型、OEM 构建或更新的 OTA 可能采用不同的内核布局。

## 两代 O1 内核

| | 旧代 OS4.0.0.x | 新代 OS4.0.5.0 / 4.0.6.0 |
|---|---|---|
| 内核 release | `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` | `6.18.21-android17-5-g284297031c53-abogki553682993-4k` |
| 内核大小 | 42,936,832 B | 42,940,928 B |
| 内核 sha256 | `0d9917ca00657798e258889e258931b8b1fb0b2bbb8c0ad90e8c89ce517da0ac` | `1a971c836ff10b7f237adb01e2a0e30bfe72e43fb4fe7f460e7a9ad8067c267d` |
| `selinux_state` 链接地址 | `0xffffffc082958630` | `0xffffffc082959630` |
| 设备/OTA | `dijun`（如 OS4.0.0.19）、`jinghu`（OS4.0.0.16）、`violin`（OS4.0.0.14） | 同三代号的新 OTA（OS4.0.5.0 / OS4.0.6.0） |
| 验证状态 | 旧代三份 OTA 内核逐位相同；`jinghu` 社区实测一次，维护者未复验 | 仅静态分析；仅 `selinux_state` 地址与旧代不同（`init_user_ns` 相同），无真机验证 |

门禁只接受上述**两个内核串**（打印
`固件门禁通过（O1 实验性：<codename> / <kernel>）`），以及同系列
`6.18.21-android17…-4k` 的其他构建（打印
`固件门禁通过（O1 宽松模式：<codename> / <kernel>）`，沿用 O1 地址并警告该构建
未做静态分析）。系列之外的内核仍会被拒绝。

## v3.3.5 在新 OTA 上为什么会失败

v3.3.5 的 payload 只编译进旧代的 `selinux_state` 常量
（`0xffffffc082958630`），而 App 导出的 `O3P_SELINUX_PROFILE=o1` 会强制使用它。
在新代内核上这个旧地址落在 `selinux_avc` 内部，而不是 `enforcing` 字节；因此
stage 0 的 8 字节零写清不掉 enforcing，后续凭据替换也无法生效。测试者在
OS4.0.5.0 / 4.0.6.0 上反馈的失败即由此而来。

v3.3.6 让 payload 同时携带两代常量，按内核 release 字符串选择：
含 `g284297031c53` / `abogki553682993` → `0xffffffc082959630`（新代）；
含 `g1d099fcb35e0` / `abogki538445360` → `0xffffffc082958630`（旧代）。
`O3P_SELINUX_PROFILE=o1` 现在只表示“这是 O1”，不再强制旧常量。App 门禁也同时
接受两个内核串，两代都显示为“已分析构建”。

## 这个版本在 O1 上改了什么

- payload 双常量 + 按 release 字符串选择（见上）；利用链、yingtian/lhasa、
  O1 跳过 KernelSU 的策略都没有变。
- App 同时接受两代 O1 内核串；两代都走“实验性”门禁路径，其他
  `6.18.21-android17…-4k` 构建走宽松模式。
- 其余与 v3.3.5 相同：App 在导出 `O3P_SELINUX_PROFILE=o1` 的同时导出
  `O3P_NOKSU=1`，载荷因此**跳过内置 KernelSU LKM**，root 由载荷自带的
  `@o3p_rootd` 守护进程提供。这是刻意设计，不是回退（见下文“为什么跳过 LKM”）。
- UI：模块行显示 `内核模块: O1 模式不加载 LKM（@o3p_rootd 提供 root）`，
  **选择 .ko** 变为 **O1 不支持**；选择自定义 `.ko` 会被拒绝并提示
  `O1 模式不支持自定义内核模块`。KernelSU 管理器安装提示被跳过；即使没有
  KernelSU，成功也按 `uid=0` + `@o3p_rootd` 判定，所以按钮变成 **再次运行** 而不是
  **打开 KernelSU**。
- 运行日志新增两行 O1 专属信息：
  - 启动：`O1 模式：跳过内置 KernelSU LKM（sys_call_table 受 EL2 保护），root 由 @o3p_rootd 提供`
  - 成功：`✔ 已获得 UID 0（O1 模式：@o3p_rootd 常驻；KernelSU 未加载）`
- **正式版没有隐藏 root 控制台**：v3.3.6 是稳定构建，root 请通过日志里的
  `ROOTD_OUT` 行（载荷会自动经 `@o3p_rootd` 执行 `id; echo ---; getenforce`）或
  `adb` 验证。历史测试构建 `v3.3.5-o1-test`（含控制台）只适用旧代，且在新代
  OTA 上会失败。
- **载荷二进制有变化**：v3.3.6 的 `libo3p.so` 1,496,860 B，sha256
  `36a56153a9e201e2a5d9a40856d705497e1d2ef86c8e47235ff19b3fa03b5e3f`；
  `o3p.bin` 78,144 B。v3.3.5 的 1,496,668 B / `fef5e065…` 是历史值。

## 为什么跳过 LKM

XRING O1 上内核的 `sys_call_table` 位于 `Kernel code` 物理区间
`00200000-023bffff`（已分析构建映射在 PA `0x01560d60`），EL2 XHEE hypervisor
（`kmod_protect`）将其强制只读。因此 KernelSU LKM 的 `stop_machine` 页补丁无法
落地。但它的 `sys_enter` tracepoint hook 仍会把 `pt_regs->syscallno` 改写到
`ksu_dispatcher_nr` 槽，而该槽仍是 `__arm64_sys_ni_syscall` —— 于是 pid1 /
zygote / uid2000 的 `execve`、`newfstatat` 等从第二次运行起开始返回 `-ENOSYS`，
直到重启。首次 `v3.3.4-o1-test` 运行正好命中此问题。v3.3.5 起 O1 上跳过 LKM，
改用不需要写 `sys_call_table` 的 `@o3p_rootd`；v3.3.6 保持该策略。

## 要求

1. 设备已允许 ADB，且 **Shizuku**（或 ShizukuX）以 **shell 模式**运行：
   `shizuku_plus_server` 必须是 `uid=2000`、`u:r:shell:s0`。root 模式的 Shizuku
   （`u:r:ksu:s0`）无法 exec 载荷。
2. USB 调试或可用的 `adb`；一台可用于重装/救砖的电脑。
3. 对你在意的一切做完整备份。整条链**不写分区**且仅当前 boot 有效，但利用会触碰
   内核内存；仍可能 panic 或 boot loop，需要恢复手段。
4. **Android 17 / Shizuku 13.5.4 已知问题**：Shizuku 13.5.4 在该系统上会以
   `java.lang.AbstractMethodError: IProcessObserver.onProcessStarted(int,int,int,String,String)`
   崩溃。测试者需要打补丁的 Shizuku server；本项目不发布也不修复 Shizuku。

## 安装与运行

```bash
adb install -r release/o3root2-v3.3.6.apk
# 如果 MIUI 拒绝：先在开发者选项里允许“USB 安装”
```

先核对产物：14,243,344 B，sha256
`c53bc16bf52f874aa5392463d91c7a263dc25884141dc85bdc1fc53ca550bf1d`
（versionCode 28 / versionName `3.3.6`）。注意 versionCode 28 高于历史测试构建
（26），从测试构建换回正式版可直接覆盖安装；反过来需要先卸载或用
`adb install -r -d`。

1. 打开 **O3 Root**。版本行必须显示 `v3.3.6`；模块行必须显示
   `内核模块: O1 模式不加载 LKM（@o3p_rootd 提供 root）`，**选择 .ko** 必须显示
   **O1 不支持**。不应出现 KernelSU 管理器提示。
2. 点 **Continue to UID 0**。任何操作开始前会先弹两步警告：风险对话框，然后是
   启用 **开始提权** 的勾选框。两者都接受才会开始；取消不会触碰设备。
3. 检查日志。两个已分析内核会打印
   `固件门禁通过（O1 实验性：<codename> / <kernel>）`（旧代
   `…-g1d099fcb35e0-…`，新代 `…-g284297031c53-…`）；其他 `6.18.21-android17…-4k`
   构建会打印 `固件门禁通过（O1 宽松模式：<codename> / <kernel>）`。
   若显示 `固件门禁未通过`，停止并反馈日志——不要盲目重试。
4. 按提示授予 Shizuku 权限；载荷会在上述确认后启动。等待 20–120 s。
5. 成功标记（精确的预期顺序见下一节）：`★ UIDNOW uid=0`、
   `ROOTD … sock ready`、`FULLROOT armed=1`，以及成功行
   `✔ 已获得 UID 0（O1 模式：@o3p_rootd 常驻；KernelSU 未加载）`。
   **O1 上没有 `★ KSU_MODULE LIVE`、也没有 KernelSU 管理器，这是预期行为**
   —— 该模式下没有 KernelSU 可加载。
6. 验证 root：正式版没有控制台，直接看日志里的 `ROOTD_OUT:[uid=0(root) …` 与
   `---` 之后的 `getenforce` 输出；或经 `adb`/Shizuku shell 用 `@o3p_rootd`
   执行命令。O1 上 `getenforce` 终态为 **Permissive** 属设计行为：stage 0
   清掉 `enforcing`，`policycap` 保持不变，且没有 KernelSU 去重新开启 Enforcing。
   O1 不提供 `su`（未加载 KernelSU）。
7. 点 **导出日志**（或 **复制**）并保留原始日志文件。

## 预期日志（两代）

按顺序应看到：

| 步骤 | 旧代 OS4.0.0.x | 新代 OS4.0.5.0 / 4.0.6.0 |
|---|---|---|
| 门禁 | `固件门禁通过（O1 实验性：<codename> / 6.18.21-…-g1d099fcb35e0-…）` | `固件门禁通过（O1 实验性：<codename> / 6.18.21-…-g284297031c53-…）` |
| profile | `SELINUX_PROFILE kernel=… base=0xffffffc082958630 src=env` | `SELINUX_PROFILE kernel=… base=0xffffffc082959630 src=env` |
| 写入 | `SELWRITE target=0xffffffc082958629 …` | `SELWRITE target=0xffffffc082959629 …` |
| 强制位 | `ENFORCE:[0]` | `ENFORCE:[0]` |
| 凭据 | `CREDPTR … PTR_OK` → `★ UIDNOW uid=0 euid=0 gid=0` | 同左 |
| rootd | `ROOTD … fork` / `ROOTD sock ready` / `ROOTD_OUT:[uid=0(root) …` / `FULLROOT armed=1` | 同左 |

关于 `src`：经 App 启动时会导出 `O3P_SELINUX_PROFILE=o1`，所以通常是
`src=env`；手动裸跑且未导出该变量时为 `src=default`；`uname` 失败时另打印
`uname-fail-current`。base 由内核 release 字符串选择——如果新代设备上看到
`base=0xffffffc082958630`，说明选择逻辑没有按预期工作，请把完整日志反馈上来。

预期**不会出现**：`KSU_MODULE LIVE`、`KSU_INSMOD_OUT`、前台出现 KernelSU
管理器、以及任何 `su`。SELinux 终态为 Permissive（见上）。

**新代尚未真机验证**：上述新代标记是 2026-11-14 静态分析得出的预期，不是实测
结果。干净启动期望 2 次 attempt 内、10 s 内成功；实际表现以测试者日志为准。

## 需要反馈什么

开 GitHub issue（或在 release 下评论），附上：

- **APK 文件名及其 sha256**（`o3root2-v3.3.6.apk` 对应 `c53bc16b…`）—— 用于锁定
  确切产物；
- 设备代号、完整 `Build.FINGERPRINT`、`uname -r` / 内核行，以及 OS4 构建号
  （`OS4.0.0.x` 还是 `OS4.0.5.0` / `4.0.6.0`）；
- App 版本（`v3.3.6`）、Shizuku 版本与模式（`shell` 还是 root），以及是否出现
  上述 Shizuku 13.5.4 Android 17 崩溃；
- **导出的原始日志文件**（直接附上——摘要不够），包含
  `固件门禁` / `SELINUX_PROFILE` / `SELWRITE` / `UIDNOW` / `ROOTD` 行；
- 结果：成功、反复 `VERDICT NO_RECLAIM`、panic/重启，或预期序列中缺少某一步；
  尝试次数与取得 root 的耗时；
- **同一 boot 内第二次运行**是否仍正常（没有失效的 `execve`/`newfstatat`），以及
  `getenforce` 是否以 Permissive 结束且网络可用。

请不要把 O1 上缺少 KernelSU 或其管理器当作缺陷上报：那正是 O1 模式的预期行为。
只有 O1 启动/成功行缺失、`SELINUX_PROFILE` 选错常量、或未取得 root 时才需要报告。

## 回滚

重启。整条链仅当前 boot 有效；不写任何分区，重启也会恢复 SELinux Enforcing。
如果设备 boot loop，使用你惯用的 fastboot/EDL 恢复流程。

## 已知风险（运行前必读）

- **新代 O1 从未在真机上验证**：`selinux_state` 地址来自静态比对，双常量选择逻辑
  也从未执行过。若新 OTA 上还有其他偏移变化，可能 panic 或 boot loop。
- **旧代只有一份社区报告**（`jinghu`，issue #2）且发生在 v3.3.5 时代；维护者未
  独立复验，`dijun` / `violin` 从未运行整条链，v3.3.6 在旧代上也未复测。
- O1 内核的 `posix_cpu_timer_del` 比 yingtian 旧；UAF 时序可能不同，可能需要更多
  重试，也可能失败。
- 在宽松（未验证）的 OS4.0.x 内核上，O1 `selinux_state` 地址是猜的：其他静态
  地址可能已移动，地址错了可能让设备 panic。能用已分析构建时优先用。
- O1 终态为 **Permissive** SELinux（没有 KernelSU 重新开启 Enforcing）：重启前
  MAC 全系统关闭。这不是日常使用的姿态；用完后重启。
- O1 上没有 KernelSU 就意味着没有管理器、没有 `su`、没有 KSU allow-list。root 仅
  来自 `@o3p_rootd`，重启即消失。
