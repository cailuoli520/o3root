# Agent 交接历史归档（v2.0 – v4.2.0）

> **历史冻结归档（只读）**：本文件从原 `docs/AGENT_HANDOFF.zh-CN.md` 剥离保留了 v2.0 至 v4.2.0 的逐版开发与验证记录。
> 当前最新状态与交接请看 [`docs/ops/AGENT_HANDOFF.md`](../../ops/AGENT_HANDOFF.md) 与 [`CHANGELOG.md`](../../../CHANGELOG.md)。

## v2.0 — 自适应 LKM（2026-10-25）

- blob 改为 v2 容器：内置三个 LKM（KernelSU v3.3.1 375,328 B、KernelSU-Next v3.4.2
  473,552 B、SukiSU v4.2.1-r2 569,752 B），每项 24 字节 tag 表 +
  `O3KSKM02`/count trailer；旧的 `O3KSKO01` 仍可读。
- 载荷识别已装管理器（`me.weishu.kernelsu` → tag 1、`com.rifsxd.ksunext` → 2、
  `com.sukisu.ultra` → 3；`O3P_KSU_FORK` 可覆盖），切出对应 LKM 再加载；应用
  做同样探测、把 fork 传给载荷，并用解析出的 activity 打开对应管理器。
- 已在三种镜像上冷启动验证（仅 KernelSU / 仅 KernelSU-Next / 仅 SukiSU）：
  `/data/local/tmp/o3p_ksu.ko` 大小与前台管理器每次都与选择一致；SELinux 保持
  Permissive（v2.x 时代）、Wi-Fi 正常。

## v2.1 —— 权限感知探测（2026-10-25）

- 只有 Shizuku 已授权（`checkSelfPermission`）后才跑 probe；在 Shizuku 里用
  `pm path` 探测三种管理器包；`PackageInstaller` 安装成功后再探测；载荷
  文件名用唯一的 `o3p_<millis>.bin` 避免 `ETXTBSY`。
- 修掉 18 Fold 死锁：`ERR java.lang.reflect.InvocationTargetException` 曾被当作
  正常 probe 输出，导致“安装管理器”循环。

## v3.0 —— 两段式、不打 KernelSU init 补丁（2026-10-25）

- stage0 改为只清一个字节：在 `selinux_state-7` 做 8 字节非对齐零写（清
  `enforcing`，保留 `initialized`/`policycap`）；旧的脏写只在
  `O3P_SELDIRTY=1` 时保留。
- stage1 仍是 `task_cred` 换指针；两段使用两次独立 reap（一次 reap 三写连续
  三次 panic，仅保留在 `O3P_D3V3` 后）。
- KernelSU 用运行时 kallsyms 加载器、**不打 init 补丁**（`KSU_CODEPATCH
  skip`）；`policycap` 干净，所以 KSU 的 `setenforce(1)` 不影响 Wi‑Fi。App 因此
  移除 v1.8 的守护/一键恢复 UI。
- yingtian 冷启验证：`KALLSYMS_PATCH found=225`、`KSU_INSMOD_OUT:[rc=0]`、
  `KSU_MODULE LIVE`、Enforcing、`ping` 22 ms、`nc 443` rc=0、管理器自动打开、
  `boot_id` 未变。

## v3.1 —— 自定义 LKM 与内置 LKM 检查（2026-11-01）

- 应用：主按钮下方新增“选择 .ko”。选择器 → `CustomKo.validate()`（64 位
  AArch64 `ET_REL`、`.modinfo` 有 `name=kernelsu`、内核系列对比 `os.version`）；
  不通过时弹窗：退回自适应（推荐）/ 仍然尝试 / 取消，警告则记日志后接受。选中的
  模块先复制到应用外部目录，由 Shizuku shell 推到
  `/data/local/tmp/o3p_custom_<millis>.ko`（失败时走 stdin 管道），再以
  `O3P_CUSTOM_KO` 传给载荷。
- 载荷：`ko_validate()` 重复同一套校验；`ksu_load()` 先试自定义模块，文件不可读、
  被拒绝或加载失败时自动退回内置自适应 blob（`CUSTOM_KO fallback`）。relink /
  `insmod` 路径共用，因此自定义模块同样享受运行时 kallsyms 解析。
- 内置 LKM 检查（`python3 tools/check_lkm_updates.py`，2026-10-29）：tiann
  v3.3.1 与 KernelSU-Next v3.4.2 没有更新；SukiSU-Ultra v4.3.0 比内置的
  v4.2.1-r2 新。**没有**替换内置文件：没有真机验证的话 SukiSU 路径会失去已验证
  状态。想试 v4.3.0 可以用新的自定义 .ko 通道（与内置同属
  `android17-6.18` 构建，vermagic 相同）。
- 发布件：`release/o3root2-v3.1.apk`（14,235,152 B，sha256 `6d9041a9…`，同日被
  v3.1.1 取代）；载荷 `libo3p.so` 1,496,044 B，sha256 `e479e539…`；versionCode 14 /
  versionName 3.1。
- 已真机验证（2026-11-01，yingtian）：自适应冷启动加载内置 SukiSU blob
  （`KSU_BLOB v2 tag=3 matched=1`、`KSU_MODULE LIVE`）并打开管理器；自选 tiann
  v3.3.1 `.ko`（同 6.18 系列、不同构建）给出警告、持久化且 force-stop 后仍恢复；
  把 vermagic 改成 6.6.000 的副本触发校验弹窗，点“仍然尝试”后日志出现
  `CUSTOM_KO force reason=kernel_series_mismatch`，relink 后仍到
  `KSU_MODULE LIVE`。自动回退分支因强制模块仍能加载而未在真机触发，仍只做过桌面
  测试（`CustomKo` 对三个内置 LKM、6.18.21 vermagic 副本、错架构/类型/截断/非 ELF）。

## v3.1.1 —— 持久化自定义 .ko 选择（2026-11-01）

- `Main` 把选中的模块存为 `<files>/custom-ko.ko`，另存 `<files>/custom-ko.meta`
  （`forced` 标志 + 显示名），`onCreate` 时恢复；若文件已不再通过校验且未强制，
  则删除并写日志；强制选择按强制状态恢复。
- 长按模块行（`LongClearKo`，因 `d8` 不支持匿名/内部类而为顶层类）清除选择并删除
  两个文件。
- versionCode 15 / versionName 3.1.1；载荷未变（`libo3p.so` sha256 `e479e539…`）。
  APK `release/o3root2-v3.1.1.apk`，14,239,248 B，sha256 `a013cbff…`。内置 LKM
  决策不变（SukiSU v4.3.0 未替换）。
- 真机验证：首次启动清理失效文件、警告选择 force-stop 后恢复、长按清除、强制选择
  重启后仍保留、干净重启后的自适应运行（`KSU_BLOB v2 tag=3 matched=1`、
  `KSU_MODULE LIVE`、管理器打开、Enforcing）。
- 设备侧备注：该次重启后 Shizuku server 需要手动启动（自带 starter 报
  `librish.so` 不在 `base.apk!/lib/arm64-v8a`）；可用命令是在 `app_process ...
  rikka.shizuku.server.ShizukuService` 前设置 `CLASSPATH=<apk>/lib/arm64:<apk>`
  与 `LD_LIBRARY_PATH=<apk>/lib/arm64`。这是设备侧 workaround，与应用无关。


## v3.2 —— 可选中/可复制日志框与测试版 root 控制台（2026-11-01）

- 正式版（versionCode 17 / versionName 3.2）：`Main` 调用
  `logView.setTextIsSelectable(true)`，日志头新增 复制 链接（`ClickCopyLog`），
  复制全部日志；剪贴板不可用时提示用户手动拖选复制。`scrollBottomNow()` 只在
  接近底部时自动滚动。
- 测试版 `BETA=1`（versionCode 18 / versionName 3.2.1-console，
  `release/beta/o3root2-v3.2.1-console.apk`）：root 控制台入口藏在版本行长按
  （`ConsoleEntry` 反射调用 `ConsoleGate.start`；正式版排除
  `ConsoleGate`/`ConsoleActivity`，只链接 `ConsoleEntry`）。三道不可跳过确认
  （不可取消的风险框、复选框、输入恰好 `I ACCEPT ROOT RISK`）后传一次性 token；
  `ConsoleActivity` 无 token 直接结束。`ConsoleTask` 经
  `PayloadRunner.newProcess`（uid 2000）执行 `o3p --shell <cmd>`，
  `@o3p_rootd` 返回输出加 `__EXIT=n`，界面显示 `[exit n]`；需要同一 boot 内已
  跑过载荷，不新增提权路径。
- 真机（yingtian，2026-11-01）：正式版长按无控制台；beta 连过三道确认，经 rootd
  执行 `id` 得 uid 0（`[exit 0]`）；控制台输出复制/粘贴验证通过；正式版
  LogBox 选择、复制与条件自动滚动也验证过。
- 构建：`build.sh` 增加 `BETA` 开关（见 `docs/BUILD.md`）；`scripts/verify.sh`
  增加 `VERIFY_BETA=1`。发布物：正式版 14,239,248 B sha256 `64bbc654…`；beta
  14,243,344 B sha256 `9cba365a…`。APK 重建非逐位可复现（zip 时间戳 + 重签），
  应比较 dex/资源/`libo3p.so`。
- 测试环境备注：默认讯飞输入法会吞 `adb shell input text` 的字母，先
  `ime set com.dsharnessmobile.shell/.AdbKeyboardService`，测完恢复
  `com.iflytek.inputmethod.miui/.FlyIME`；键盘弹出时对话框上移，需重新 dump 坐标。

## v3.3 —— 实验性 O1（XRING）profile 与测试构建（2026-11-03）

- 调研：`dijun`、`jinghu`、`violin` 三份 OTA 共用一个内核（42,936,832 B，
  `sha256 0d9917ca…`，2026-07-28 构建，
  `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`）。与 yingtian
  （`cde87cd7…`）对比：BTF 布局一致；config 只差 `CONFIG_DPM_WATCHDOG`；
  `begin_new_exec` 的 128 个调用顺序相同（两边都没有 6.18.54+ 的
  `acb03d388181` POSIX timer 清理修复，漏洞路径存在）；`selinux_state - 7`
  仍落在 `avc_latest_notif_update.notif_lock`；`do_timer_create+0x68` 落在同一条
  `cbz`；三个 LKM 需要的 KernelSU UNDEF 符号在 O1 镜像中全部存在
  （`__versions` 为空、`MODULE_SIG_FORCE` 未设置）。只有 `selinux_state` 不同
  （`0xffffffc082958630` vs `…959630`），`init_user_ns` 相同。
- 载荷：新增 `SELINUX_STATE_O1_STATIC` 与 `selinux_state_static()`，运行时优先按
  `O3P_SELINUX_PROFILE`（App 提示）、否则按 `uname().release` 选基址并打印
  `SELINUX_PROFILE kernel=… base=0x… src=env|uname`。载荷 77,952 B；`libo3p.so`
  1,496,668 B sha256 `fef5e065…`。
- App：`Main.checkFirmware()` 对三个代号接受已分析 O1 内核（实验路径）或
  OS4.0.0.x 的任意 `6.18.21-android17…-4k` 内核（宽松路径），分别打印
  `固件门禁通过（O1 实验性/宽松模式：…）`；系列外内核仍被拒绝。识别为 O1 时
  `PayloadRunner` 导出 `O3P_SELINUX_PROFILE=o1`。正式版 3.3 的 APK：14,243,344 B
  sha256 `0153846d…`（未发布）。
- 测试构建：`BETA=1 BETA_VERSION=3.3.4-o1-test BETA_CODE=24` →
  `release/test/o3root2-v3.3.4-o1-test.apk`，14,247,440 B，sha256 `1a298929…`，
  versionCode 24，含隐藏控制台。
- App（v3.3.3）：识别到 O1 机型时，启动载荷前会先弹出两步警告确认（风险
  说明，然后勾选后启用“开始提权”）；取消不会改动设备。实现在 `Main` +
  `O1Warning.java`（顶层监听器）。
- v3.3.3 修复宽松系列匹配带来的门禁回归：已验证的 yingtian/lhasa 内核本身也是
  `6.18.21-android17…-4k`，导致没有 O1 代号时也进入 O1 分支，在已验证的 O3
  设备上误报 `固件门禁未通过：O1 内核但设备代号未知`。现在分支条件是
  `o1Gate = o1Dev != null && (o1Kernel || o1Series)`，yingtian/lhasa 先走原路径；
  已知 O1 内核但代号未知仍失败（并多打印一行说明）。由用户截图（v3.3.2）报障；
  本次无 O3 设备连接，未能重新实测。
- 取代 v3.3.1（相同的宽松门禁，另加两步 O1 确认）和 v3.3-o1-test（只接受
  精确 O1 内核）；旧 tag / GitHub release 均已删除。
- **未做真机验证**：没有 O1 设备；主要风险是 O1 的旧实现
  `posix_cpu_timer_del`（`__rcu_read_lock` + `pid_task` +
  `__lock_task_sighand`，而非 `timer_lock_sighand`），可能影响 UAF 时序。测试
  指南见 `docs/TESTING_O1.md`。（后已被 v3.3.4 与 v3.3.5 小节取代。）

## v3.3.4 —— LogBox 滚动方向 + 现代自定义 LKM（2026-11-05）

- LogBox：`appendNow()` 每行都调用 `fullScroll(FOCUS_DOWN)`。在可选中
  `TextView` 上，某些 ROM 会把该调用变成“滚到焦点视图的顶部”，所以看起来向上跳。
  现在在改文本前记录 `nearBottom()`，改完用
  `scrollTo(0, logView.getBottom() - logScroll.getHeight())` 显式滚到底（连发两次，
  确保首次布局完成），不再使用 `fullScroll`。
- 自定义 LKM 加载器的两个独立缺陷：
  1. `kallsyms_patch()` 与 `ksu_patch()` 都拒绝超过 64 个节，SukiSU 4.3.0 的
     LKM（65 节）因此掉进 relink 路径（`KSU_LOADER relink (kallsyms r=-2 …)`）。
     两处上限现改为 512。
  2. 未设 `O3P_CODEPATCH` 时 relink 路径是静默空操作：`ksu_patch()` 在
     `KSU_CODEPATCH skip` 处提前返回，一个 UNDEF 符号都没重写，模块带着未解析符号
     写出，`insmod` 报 `No such file or directory`（内核 `-ENOENT`）。
     现在 `ksu_patch()` 显式接收 `relink` 参数：该守卫只用于“仅补丁”调用，符号重写
     只在 relink 模式执行，返回值为 `relink ? (found>0?0:-6) : 0`。kallsyms 成功的
     调用传 0，回退传 1；日志新增 `KSU_PATCH … relink=%d`。
- 载荷 77,952 B；`libo3p.so` 1,496,668 B sha256 `fef5e065…`。正式版 3.3 APK
  14,243,344 B sha256 `0153846d…`（未发布）。测试构建
  `BETA=1 BETA_VERSION=3.3.4-o1-test BETA_CODE=24` →
  `release/test/o3root2-v3.3.4-o1-test.apk`，14,247,440 B，sha256 `1a298929…`。
  （上一 O1 测试构建；已被 `v3.3.5-o1-test` 取代。）
- 由设备机主报告：(a) 自动滚动跳到顶部；(b) 自选 SukiSU 4.3.0 LKM 在
  `insmod … No such file or directory` 后记录 `CUSTOM_KO fallback reason=load_failed`。
- 已回 yingtian 真机复验（2026-11-05，冷启动，直接由 adb shell 跑载荷并设
  `O3P_CUSTOM_KO=/data/local/tmp/ksu430.ko`）：
  `KSU_LOADER kallsyms found=251 missing=0`、`KSU_CODEPATCH skip`、
  `KSU_WROTE /data/local/tmp/o3p_ksu.ko 614424`、`KSU_INSMOD_OUT:[rc=0`、
  `KSU_MODULE LIVE`，`/proc/modules` 显示 `kernelsu 503808 … Live`，Enforcing。
  该次共 9 次尝试成功（`VERDICT NO_RECLAIM` 属正常、可重试）。
  LogBox：连续 50 次追加都保持在最新行；手动滚到上方后再追加不会被拉回底部。

## v3.3.5 —— O1 跳过 KernelSU LKM + O1 社区实测（2026-11-08）

- 起因：第一次 O1 真机运行（v3.3.4-o1-test，`jinghu`）在第二次运行后出现
  pid 1、zygote 与 uid 2000 的 `execve`/`newfstatat` 返回 `-ENOSYS`。O1 的
  `sys_call_table` VA → PA（例如 `…ffee40d60d60` → `0x01560d60`）落在
  `Kernel code` 物理区间 `00200000-023bffff`，被 EL2 XHEE hypervisor
  （`kmod_protect`）强制只读，LKM 的 `stop_machine` 文本补丁无法落地；而
  `sys_enter` tracepoint hook 仍把 `pt_regs->syscallno` 改写到 dispatcher 槽，
  该槽保持 `__arm64_sys_ni_syscall`，于是直到重启前都是 `-ENOSYS`。
- App（`PayloadRunner`）：SELinux profile 为 `o1` 时导出 `O3P_NOKSU=1`；
  跳过管理器安装提示，成功判定改为 `uid=0` + rootd。O1 上的 UI：自定义 `.ko`
  被拒绝（`O1 模式不支持自定义内核模块`），模块行
  `内核模块: O1 模式不加载 LKM（@o3p_rootd 提供 root）`，KSU 状态
  `O1 不加载` / `O1 模式`，按钮 `再次运行`。
- 日志：启动
  `O1 模式：跳过内置 KernelSU LKM（sys_call_table 受 EL2 保护），root 由 @o3p_rootd 提供`；
  成功 `✔ 已获得 UID 0（O1 模式：@o3p_rootd 常驻；KernelSU 未加载）`；
  警告 `⚠ O1 支持为社区实测（jinghu / OS4.0.0.16）反馈可用，维护者未独立复验；…`。
- 载荷二进制未变：`libo3p.so` 1,496,668 B sha256 `fef5e065…`；`o3p.bin`
  77,952 B。只有 App 侧 Java 改动。
- 发布：正式版 v3.3.5 `release/o3root2-v3.3.5.apk` 14,243,344 B
  sha256 `28dd6652…`，versionCode 25，tag `v3.3.5`，GitHub **Latest**；O1 测试
  `release/test/o3root2-v3.3.5-o1-test.apk` 14,247,440 B sha256 `405158cc…`，
  versionCode 26，tag `v3.3.5-o1-test`，pre-release。对应目录的 `SHA256SUMS`
  同步更新。
- 社区报告：GitHub issue #2 由 @Silas-02（2026-11-07）提交，小米 Pad 7 Ultra
  `jinghu`，HyperOS `OS4.0.0.16.XOXCNXM`，Android 17 / API 37，内核
  `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`，bootloader 锁定 /
  vbmeta green：两次干净启动都在 10 s 内取得 `uid=0` + `@o3p_rootd`
  （attempts 1–2）。维护者**没有**独立复现；`dijun`/`violin` 与宽松
  OS4.0.0.x 门禁均未测试。报告里的两条“缺陷”声明经源码核对不成立：
  不存在的属性检测函数、rootd fd 重定向其实已存在——不要把这两条当事实重复。
- O1 终态：没有 KernelSU 管理器或 `/system/bin/su`，自定义 `.ko` 被拒，
  SELinux Permissive（stage 0 清 `enforcing`；`policycap` 完好），root 只经
  `@o3p_rootd`。预期标记见 `docs/TESTING_O1.md`。
- 上游备注：Shizuku 13.5.4 在 Android 17 上崩溃
  （`AbstractMethodError: IProcessObserver.onProcessStarted`），O1 测试者需要
  打过补丁的 Shizuku server；本项目不发布也不修 Shizuku。
- 待办：维护者独立复验 O1；`dijun`/`violin`；宽松门禁；O1 上第二次运行与
  长时稳定性。

## v3.3.6 —— O1 双代内核常量 + 发布（2026-11-14）

- **新代 O1 内核**：OS4.0.5.0 / OS4.0.6.0 的
  `6.18.21-android17-5-g284297031c53-abogki553682993-4k`，42,940,928 B，
  sha256 `1a971c836ff10b7f237adb01e2a0e30bfe72e43fb4fe7f460e7a9ad8067c267d`，
  `selinux_state` 链接地址 `0xffffffc082959630`。与旧代
  `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`（42,936,832 B，sha256
  `0d9917ca…`，`selinux_state 0xffffffc082958630`）逐项静态比对后，只有
  `selinux_state` 地址不同；`init_user_ns` 仍为 `0xffffffc0826d10d8`。2026-11-14
  的状态是**仅静态分析、无真机验证**。
- **失败根因**：测试者反馈 v3.3.5 在新 OTA 上失败。v3.3.5 的 payload 只编译进旧
  常量，且 App 导出 `O3P_SELINUX_PROFILE=o1` 时会强制旧值；旧地址在新内核上落在
  `selinux_avc` 内部而不是 `enforcing` 字节，stage 0 因此无法清掉 enforcing。
- **修复（payload）**：`o3p.c` 同时定义
  `SELINUX_STATE_O1_LEGACY_STATIC 0xffffffc082958630` 与
  `SELINUX_STATE_O1_CURRENT_STATIC 0xffffffc082959630`；
  `selinux_state_static()` 按 `uname` release 选择：含 `g284297031c53` 或
  `abogki553682993` → 当前代，含 `g1d099fcb35e0` 或 `abogki538445360` → 旧代。
  `O3P_SELINUX_PROFILE=o1` 现在只标记“这是 O1”，不再强制旧常量；两代都不命中时
  默认当前代并记 `src=env-default-current`；`uname` 失败时记
  `uname-fail-current`。日志仍为 `SELINUX_PROFILE kernel=… base=0x… src=…`。
- **修复（App）**：`Main.O1_KERNELS` 同时接受两个已分析内核串，两代都按实验路径
  打印 `固件门禁通过（O1 实验性：<代号> / <kv>）`；其他
  `6.18.21-android17…-4k` 构建仍走宽松模式。O1 警告文案更新为：旧代已在
  Xiaomi Pad 7 Ultra（`jinghu` / OS4.0.0.16）完成社区测试；新代内核已静态比对
  （仅 `selinux_state` 偏移变化）；维护者尚未独立复验。除此之外 v3.3.5 的行为
  全部保留：O1 跳过 KernelSU LKM（`O3P_NOKSU=1`）、两步确认、无控制台、内置
  LKM 未变。
- **预期标记**（新代；旧代把地址换成 `…958` 系列）：
  `SELINUX_PROFILE kernel=6.18.21-android17-5-g284297031c53-… base=0xffffffc082959630`
  （经 App 启动时通常 `src=env`）→ `SELWRITE target=0xffffffc082959629` →
  `ENFORCE:[0]` → `★ UIDNOW uid=0 euid=0 gid=0` → `ROOTD`/`ROOTD sock ready` →
  `FULLROOT armed=1`。期望干净启动 2 次 attempt 内、10 s 内完成；新代**尚未**
  真机验证，这是预期而不是结果。
- **载荷二进制**：`libo3p.so` 1,496,860 B sha256
  `36a56153a9e201e2a5d9a40856d705497e1d2ef86c8e47235ff19b3fa03b5e3f`；
  `o3p.bin` 78,144 B sha256
  `1dd1163e7619c2168e6cb582b26002e9fba673cd8634f50161df949f9a0b3207`。
  v3.3.5 的 77,952 B / `libo3p.so` 1,496,668 B / sha256 `fef5e065…` 作为历史保留。
- **发布**：正式版 v3.3.6，`release/o3root2-v3.3.6.apk`，14,243,344 B，sha256
  `c53bc16bf52f874aa5392463d91c7a263dc25884141dc85bdc1fc53ca550bf1d`，
  versionCode 28 / `3.3.6`，日期 2026-11-14。上一正式版 v3.3.5 继续可用；
  `v3.3.5-o1-test` 仅作为历史保留（只适用旧代）。截至本次文档更新，仓库里还没有
  v3.3.6 的 git tag / GitHub release 记录——不要写成“已有 tag”或“GitHub Latest”。
- **另一条实验线**：未发布的 O1 影子系统调用表 staging 包
  `3.3.6-o1-shadow-test`（versionCode 27，`o1-ksu-shadow` 分支，tag
  `o1-shadow-table-test2`）实现的是 shadow syscall-table shim loader，与本次
  “两代常量”修复无关，也不是发布件；不要混入发布说明。
- **验证缺口**：新代 O1 无真机验证（v3.3.6 发布时）；旧代只有一次社区报告（`jinghu`，issue #2）；
  v3.3.6 的双常量选择逻辑本身也尚未在任何真机上执行过——该逻辑后来由 v3.3.7.2 的
  首次真机影子运行在设备上实际执行（见下节）。`dijun`/`violin`、
  `lhasa`、宽松门禁仍未测试。

## v3.3.7.2 —— O1 影子 syscall 表并入正式版（2026-11-14）

- **背景**：v3.3.6 解决了 O1 双代 `selinux_state` 常量，但 O1 的 KernelSU 一直
  只能跳过（v3.3.5 起 `O3P_NOKSU=1`，root 仅来自 `@o3p_rootd`）。v3.3.7.2 把此前
  在 `o1-ksu-shadow` 分支试验的 shadow syscall-table 方案并入正式版，让两代已
  分析内核上的 KernelSU 管理器真正可用。
- **机制（载荷 + 垫片）**：两代已分析内核（旧代
  `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`，新代
  `6.18.21-android17-5-g284297031c53-abogki553682993-4k`）上 App 自动启用影子
  模式：要求 tiann KernelSU 管理器（缺失时用内置 APK 代装），并把
  `o3ksu_shadow.ko`（19,288 B，sha256 `1acab527…`）推到
  `/data/local/tmp`。载荷在 `insmod` 前把内置 tiann v3.3.1 LKM 的 `sys_enter`
  tracepoint 注册调用（`.init.text+0x420` 的 `CALL26`）改写成 `mov w0,#0` 并清除该 `CALL26` 重定位（`R_AARCH64_NONE`），加载 LKM 后
  加载垫片：垫片把 469 项 `sys_call_table` 复制进模块 `.bss`、把 KSU dispatcher
  写进 `ksu_dispatcher_nr` 槽、在 `invoke_syscall` 上挂 kprobe 把分发重定向到
  影子表，最后以 `INT_MIN` 优先级调用 `tracepoint_probe_register_prio` 注册
  KSU 的 `sys_enter` handler。真实 `sys_call_table` 从不被写入；管理器 fd 走
  KSU 原生 `ksu_handle_setresuid` → `ksu_install_fd`（垫片里另有 setresuid
  kprobe/task_work 兼容路径）。
- **回退与安全**：垫片加载/上报失败时载荷 `delete_module("kernelsu")`
  （`O3SHADOW_ROLLBACK`），不会把设备留在 `-ENOSYS` 状态；宽松内核、垫片资产
  缺失、非 tiann 管理器也回退到 v3.3.5 的 skip-KSU `@o3p_rootd` 路径。影子模式
  只在两代精确内核串上启用，App 对宽松内核打印
  `固件门禁通过（O1 宽松模式：…）` 并禁用自定义 `.ko`。
- **预期标记**：`KSU_TP_NOP n=1 off=0x…` → `KSU_SE_NOP n=1 off=0x…` →
  `KSU_MODULE LIVE` → `O3SHADOW_PREP got=6` → `O3SHADOW_SYM got=5` →
  `O3SHADOW_CFG rc=0` → `O3SHADOW_FINIT done=1 status=0x0 rc=0 shim=1` →
  `O3SHADOW_LOAD rc=0` → `SELINUX_RESTORE rc=0 enforce=1`；成功后管理器显示
  LKM 工作中，SELinux 最终为 **Enforcing**（由载荷的 `SELINUX_RESTORE` 写回
  `/sys/fs/selinux/enforce`，不是 LKM late-load 的 `setenforce(true)`——该调用
  同样被 `KSU_SE_NOP` 中和了）。回退路径仍打印 `SELWRITE target=0x…959629`（旧代
  `…958629`）、`ENFORCE:[0]`、`UIDNOW`、rootd 行，SELinux Permissive。
- **载荷/资产**：`libo3p.so` 1,508,628 B sha256
  `7dbef710a7e1d1d52874c07a4b1e348c00d9b8b4de22942b0d7108262a8fc16e`；
  `o3p.bin` 89,912 B sha256
  `c6a9ff18e1c000fa6c9096bff8bfb6b9b562f7a5d5d0cad04881ccd522593966`；
  APK 内 `assets/o3ksu_shadow.ko` 19,288 B sha256 `1acab527…`。v3.3.6 的
  `libo3p.so` 1,496,860 B / `o3p.bin` 78,144 B 作为历史保留。
- **发布**：正式版 v3.3.7.2，`release/o3root2-v3.3.7.2.apk`，14,255,700 B，sha256
  `4ec1564431832e0e866e1b2a6a1bd4a64a03027e8624ad3289752612581912a5`，
  versionCode 31 / `3.3.7.2`，日期 2026-11-14。上一正式版 v3.3.6 继续可用；
  `v3.3.5-o1-test` 与未发布的 `3.3.6-o1-shadow-test`（versionCode 27）均为
  历史。
- **首次真机验证（社区）**：2026-11-15，`jinghu`（小米 Pad 7 Ultra，HyperOS
  `OS4.0.5.0.XOXCNXM`，内核 `6.18.21-android17-5-g284297031c53-abogki553682993-4k`）
  上影子模式**实测一次成功**：SELinux 最终 Enforcing、KernelSU 管理器 v3.3.1
  显示“工作中 [越狱模式] / LKM”、rootd 返回 `uid=0`。证据
  `evidence/o1-shadow-success-2026-11-15/`（应用日志截图 + 管理器截图 + 实测日志
  序列）。**维护者未独立复验**。
- **验证缺口**：只有上述一次社区运行——重启后复测、第二次冷启动、管理器
  授权/`su`/模块安装（Zygisk/LSPosed）、旧代 OS4.0.0.x 的影子模式、
  `dijun`/`violin` 设备均未测试；旧代社区报告只覆盖 skip-KSU rootd 路径；
  测试者无法提供更多原始日志。不要把这版 O1 KernelSU 描述为“维护者已验证”。
- **已知代码文案滞后**：`Main.showO1ShadowWarning()` 与影子门禁日志仍把影子
  模式称作“staging 测试构建（不是正式版）”，对话框里的预期计数仍是
  `O3SHADOW_PREP got=4` / `O3SHADOW_SYM got=4`（实际载荷打印 got=6 / got=5）；
  文档以实际代码为准。

## v3.3.7.3 —— 内置 LKM 扩为四种：SukiSU Nova（2026-11-16）

- **背景**：SukiSU 上游在 v3.0.0（2026-11-15）更名为 **SukiSU-Nova**（仓库
  `SukiSU-Nova/SukiSU-Nova`），管理器包名从 `com.sukisu.ultra` 改为
  `com.sukisu.nova`，内核 UAPI 升到 `KERNEL_SU_UAPI_VERSION = 6`。Nova 管理器
  要求 `kernelUAPIVersion == managerUAPIVersion` 才启用完整功能/安装模块，因此
  旧 Ultra LKM 与新管理器、新 Nova LKM 与旧管理器都**互不兼容**。v3.3.7.3 的
  改动只是补齐这套管理器矩阵：利用链、O1 影子模式与两代 `selinux_state`
  常量都不变。
- **LKM 容器（v2，4 个 tag）**：`payload/mk_payload.py` 的 `LKM_SET` 现有四项：
  tag 1 tiann KernelSU v3.3.1（375,328 B）；tag 2 KernelSU-Next v3.4.2
  （473,552 B）；tag 3 SukiSU-Ultra v4.2.1-r2（569,752 B，旧管理器，冻结）；
  tag 4 SukiSU-Nova v3.0.0（619,984 B，sha256 `823a82a7…`，文件
  `payload/lkm/sukisu-nova-aarch64-android17-6.18.ko`）。载荷仍从
  `/proc/self/exe` 读 tag 表，切出对应 LKM 再加载。
- **识别/选择**：扫描顺序 tiann → next → `com.sukisu.nova` →
  `com.sukisu.ultra`（两个 SukiSU 管理器同时安装时优先 Nova）；
  `O3P_KSU_FORK` 支持 `tiann` / `next` / `sukisu`（强制旧 Ultra LKM）/
  `sukisu-nova` 或 `nova`（强制 Nova LKM）。App 的管理器识别与状态探测
  （`StateProbe`）也加入 `com.sukisu.nova`；spoofed/随机包名管理器无法自动
  识别，需环境变量覆盖。
- **静态验证（仅静态）**：Nova LKM 有 259 个未定义符号，在三个 6.18.21 内核
  符号表中全部存在（`missing=0`），vermagic flags 与 6.18.32 一致；
  **未做真机验证**。`tools/check_lkm_updates.py` 改为检查 SukiSU-Nova 上游，
  旧 Ultra LKM 有意冻结、不再检查。
- **产物**：正式版 `release/o3root2-v3.3.7.3.apk`，14,407,252 B，sha256
  `069c6d9ff95122fc2202c7983c0bc2950156aa672912d744fa2430fa14e19a51`，
  versionCode 32 / versionName `3.3.7.3`，日期 2026-11-16。载荷 `libo3p.so`
  2,128,828 B sha256
  `ef58160220b194c49c2edaa858fb4a3d6b213d1a7bfb8fb8ae0a57d4663c3944`；
  容器内 `o3p.bin` 90,104 B sha256
  `7cd3bb5cf9b1ce83ee53eee925197866270a166c15c42e22b1507ec42d993a0b`；
  影子垫片 `payload/shadow/o3ksu_shadow.ko` 不变（19,288 B sha256
  `1acab527…`）。网盘更新包 `05-v3.3.7.3-更新包.zip` 13,859,559 B sha256
  `d35aeff5997f78cbe42abc8b9dc3aa2e4f4a7ba708714d1c49e8afda6fe26bba`。
- **发布状态**：v3.3.7.2 APK 已从 `release/` 移除（`SHA256SUMS.txt` 现只列
  v3.3.7.3、v3.3.6、v3.3.5、v3.3）；v3.3.7.2 的 O1 社区实测记录仍是历史事实，
  不要删除。
- **验证缺口**：Nova LKM 未真机验证；O1 影子模式在 v3.3.7.3 上没有新的真机
  运行（沿用 v3.3.7.2 的一次社区成功）；Nova 管理器授权/`su`/模块安装、重启
  后复测均未测试。

## v3.3.7.4 —— reclaim v2 与 Oxygen Root 安全中止 UI（2026-11-16）

- **背景**：v3.3.7.3 已把内置 LKM 补齐为四种；v3.3.7.4 不再动 LKM 容器、O1 影子
  模式与两代 `selinux_state` 常量，只改两处：载荷的页回收（reclaim v2）与 App 的
  显示/日志/失败 UX。
- **App/UI**：
  - 显示名与启动器 label、App 标题、日志头、剪贴板 label、`AndroidManifest` label
    都改为 **Oxygen Root**；包名仍 `o3.st.root1`，覆盖安装保留数据。
  - 设备信息行改为“友好机型名 · 代号 · Android 版本”（如
    `Xiaomi Pad 9 Pro Max · yingtian · Android 17`），下面加适配范围行
    （`适配：O3：Pad 9 Pro Max（yingtian）/18 Fold（lhasa） · O1：Pad 7 Ultra（jinghu）/15S Pro（dijun）/Pad 7S Pro（violin）`）与内核行。
  - LogBox 增加 `日志: 全部 / 重要 / 关键` 多档过滤（点按循环）；只影响显示，
    复制/导出仍是完整日志。`导出日志` 改为经只读 ContentProvider 拉起系统分享
    面板。LogBox 自动滚动回顶的问题已修复（commit 43e26dc，包含在此版本）。
  - **SAFE_ABORT UX**：载荷因未验证的内核页安全中止时，按钮变为“重启设备后重试”，
    重启前禁止再次运行（用 `/proc/sys/kernel/random/boot_id` 判断）；并提示重启
    期间可能出现一次系统异常重启（保护机制的预期表现）。
- **reclaim v2**：
  - 多轮 reclaim：`O3P_ROUNDS`（默认 32 轮）、`O3P_ROUNDMS`（默认 80 ms）、每轮
    churn `O3P_CHURN_ROUND`（默认 1500）；默认引擎仍是 socketpair skb spray。
  - pipe 引擎：`O3P_RECLAIM=1`、`O3P_PIPES=1024`（每轮每 pipe 2 页，覆盖整 8 KiB
    页）；伪造节点落在 skb 窗口之外时打印 `BAD_OFFSET_REPAIR … -> pipe coverage`
    并自动切到 pipe 引擎，而不是直接 abort。
  - `SAFE_ABORT` 语义：绝不 `release_task()` 一个其 timer 树引用未拥有页面的任务；
    打印 `SAFE_ABORT reason=… zombie=1 reboot_required=1`、写
    `/data/local/tmp/o3p_safe_abort`、抱着僵尸直到重启。`O3P_LEGACY_REAP=1` 仅用于
    调试、恢复旧的（不安全）行为；`QUEUE_EMPTY` 变体改为安全重试（benign reap）。
  - 修复 trace probe 生命周期，`free_slab` 统计不再失真。
  - 新增环境开关：`O3P_RECLAIM`、`O3P_ROUNDS`、`O3P_PIPES`、`O3P_ROUNDMS`、
    `O3P_LEGACY_REAP`、`O3P_TRACE_RECLAIM`、`O3P_NO_ROTATE`、`O3P_CHURN_ROUND`。
- **实测（维护者在 `yingtian`）**：OS4.0.21 / 内核
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`，v2 载荷 10 次冷启动
  **8/10 成功**、2 次 `SAFE_ABORT`（均 `NO_RECLAIM`）、未见 panic；attempts 平均
  1.9（成功轮 2.12），最慢整轮 81 s（含固定 55 s 启动等待）。App 端到端：第 1 次
  冷启动 SAFE_ABORT（App 正确提示重启），第 2 次冷启动 6 s 内 KernelSU 加载、
  SELinux Enforcing、SukiSU Nova 管理器显示 `LKM / 自定义 / 越狱模式`、钩子
  `Tracepoint Syscall Redirect`。完整数据见 `docs/research/SUCCESS-RATE.md`。
- **产物**：`release/o3root2-v3.3.7.4.apk`，14,415,444 B，sha256
  `6d36561d3c271838315a4019d7feaf6cb2383791215327a4331c40b0b68e31d0`，
  versionCode 33 / versionName `3.3.7.4`。载荷 `libo3p.so` 2,132,836 B sha256
  `9f174f122d474bd133665805681dea451f6aaaacc45045d0aa1555e49d8364fd`；容器内
  `o3p.bin` 94,112 B sha256
  `fb296b0c16b7b5b5305d501183a05dc6aafbac296600adb0f2897642ce799ed1`；影子垫片
  `payload/shadow/o3ksu_shadow.ko` 不变（19,288 B sha256 `1acab527…`）。
- **发布状态**：v3.3.7.3 APK 已从 `release/` 移除（`SHA256SUMS.txt` 现列
  v3.3.7.4、v3.3.6、v3.3.5、v3.3）；v3.3.7.2 / v3.3.7.3 的 O1 社区实测记录仍是
  历史事实，不要删除。
- **验证缺口**：冷启动 80% 未达 ≥90% 目标；失败主因是“受害页从未归还 buddy”，
  不是 spray 容量不足；变体参数对比测试仍在跑，调整默认值后需重扫数字。
  `SAFE_ABORT` 只把风险延后、**不等于“失败永远安全”**——若持有僵尸的载荷被杀
  （手动重启 / OOM / force-stop），僵尸 reparent 给 init，init 的 `wait4` 仍可能
  命中损坏的 timer 树而 panic（2026-11-16 22:22 的 `PID 1 Comm: init`、`rb_next`
  panic 即此类）。O1 影子模式在 v3.3.7.4 上没有新的真机验证。

## v4.0.0.0 —— 身份/打包版本：液氧配色新图标 + 主版本号（2026-11-17）

- **背景**：v3.3.7.4 之后累计的行为面（Oxygen Root 改名/设备行/LogBox 三档过滤/日志
  分享/滚动修复、reclaim v2 的多轮 reclaim + pipe 8 KiB 引擎 + `BAD_OFFSET_REPAIR` +
  SAFE_ABORT 僵尸契约 + probe 生命周期修复、SukiSU Nova 识别、10 次冷启动 8/10 实测）
  已达一次发布级边界，因此把版本从 `3.3.7.4` / versionCode 33 直接跳到 `4.0.0.0` /
  versionCode 40000。这是**身份/打包版本**：App 门禁与载荷字节和 v3.3.7.4 完全相同，
  没有新的利用链或内核改动。
- **新图标 / UI**：液氧配色——图标为近白霜色圆角底（`#FAFEFF`）+
  液氧渐变 O 环（`#CFEFFF`→`#7CC8F0`）+ 亮青蓝下标 2（`#2AA8E8`，含纯白单色层）；App 深色/浅色
  主题整套同步换色（深色背景 `#060B12`、卡片 `#0C1620` / 边 `#1C3040`、强调/按钮
  `#3DB8FF`、成功 `#7BE0FF`、警告 `#FFC857`、错误 `#FF7A8E`；浅色背景 `#F2FAFF`、
  强调 `#0B7FC4`）。App 显示名/启动器 label 仍是 **Oxygen Root**，包名仍
  `o3.st.root1`，可直接覆盖升级（数据保留）。
- **成功率冻结**：按 `docs/research/SUCCESS-RATE.md` 的 SLUB 分析，把成功率优化冻结在
  v3.3.7.4 配置，**未采用任何代码改动**。根因是 `posix_timers_cache` 为 order-1 slab
  （384 B 对象、21 对象/2 页），默认 `cpu_partial=52` / `min_partial=5` 下分配器会保留
  约 20% 空 victim slab 页，且这是吸收态（等 1–3 s 不释放）；实测保留比例 ~20% 与
  2/10 SAFE_ABORT 吻合。更长等待、更多轮数、多 CPU churn 与 churn 重构（`O3P_CHURN_ALLCPU`）
  均实测在噪声内或更差（配对 A/B：old 4/6 含 2 次 SAFE_ABORT vs churn 6/6，n=12
  Fisher p≈0.46，不显著）；churn 重构只留在研究笔记，不进发布载荷。
- **静态兼容性结论**：v4 App 门禁与 v3.3.7.4 完全一致、载荷字节相同 → 支持矩阵与风险面
  不变。`yingtian` 在 OS4.0.16 / 4.0.19 / 4.0.21 上同一内核 blob（sha256 `cde87cd7…`），
  三者都支持，维护者在 4.0.21 实测；`lhasa`（OS4.0.26.0）同一内核 blob 且版本串相同 →
  门禁通过、静态偏移全部适用，未真机验证（口径不变）；O1 只有两代已分析内核启用影子
  模式（行为与 v3.3.7.3 / v3.3.7.4 相同，`jinghu` / OS4.0.5.0 仅一次社区实测、维护者未
  独立复验），其他 `6.18.21-android17…-4k` 在 O1 代号上进入 rootd-only“宽松”档属既有
  风险、不是 v4 回归；其他设备（OS3 / 6.6 内核）被固件门禁拒绝。
- **产物**：`release/o3root2-v4.0.0.0.apk`，14,341,716 B，sha256
  `0068c417d69ca3cd752f1619b6ef185844501c00a28065bf782cc62d3a2bc939`，versionCode
  40000 / versionName `4.0.0.0`。载荷与 v3.3.7.4 逐字节相同：`libo3p.so` 2,132,836 B
  sha256 `9f174f122d474bd133665805681dea451f6aaaacc45045d0aa1555e49d8364fd`；
  `o3p.bin` 94,112 B sha256
  `fb296b0c16b7b5b5305d501183a05dc6aafbac296600adb0f2897642ce799ed1`；影子垫片
  `assets/o3ksu_shadow.ko` 19,288 B sha256 `1acab527…`。
- **发布状态**：v3.3.7.4 APK 已从 `release/` 移除，但 git tag `v3.3.7.4` 与历史
  hash 保留；`release/` 现保留 v4.0.0.0、v3.3.6、v3.3.5 与 v3.3 的 APK。
- **验证缺口**：v4.0.0.0 没有新的真机验证（载荷与门禁与 v3.3.7.4 相同，沿用其 10 次
  冷启动 / App 端到端记录）；O1 影子模式与 `lhasa` 的口径不变。`SAFE_ABORT` 仍只把
  风险延后、**不等于“失败永远安全”**——若持有僵尸的载荷被杀（手动重启 / OOM /
  force-stop），僵尸 reparent 给 init，init 的 `wait4` 仍可能命中损坏的 timer 树而
  panic（2026-11-16 22:22 的 `PID 1 Comm: init`、`rb_next` panic 即此类）。重启提示
  只是缓解，不得宣称中止无风险。

## v4.0.1 —— status companion 进入发布 APK（2026-11-17）

- **背景**：v4.0.0.0 之后的第一项行为改动：把 status-only SELinux hide companion
  打进 APK，在载荷提权后、加载 KernelSU 之前 `finit_module`，先验证“status 页伪造”
  在真机上的效果。利用链、门禁、内核 profile 不变；载荷只新增 companion 加载与
  status 探针（`o3p.c` +30 行）。
- **App/载荷**：`Main` 读取 `assets/o3selhide.ko`，两条路径（O1 与普通）都
  `setCompanion(...)`；`PayloadRunner` 经 stdin 把 ko 推到
  `/data/local/tmp/o3selhide.ko`（`chmod 644`）并导出 `O3P_COMPANION_KO` /
  `O3P_COMPANION_PARAM`（默认 `min_uid=10000`）。`armed_tail()` 在 `ROOT_OK` 后、
  KSU 之前 `finit_module`，日志 `COMPANION load rc=0 errno=0 param=min_uid=10000`；
  新增 `ksym_print()` 与 `--stat` 用户态探针。companion 源码
  `payload/companion/o3selhide.c`（GPL-2.0），原理与真机记录见
  `docs/research/SELINUX-HIDE.md`（status 页伪造用 kretprobe
  `sel_open_handle_status`，参数 `min_uid` 门控 + `fake_all` 测试开关）。
- **产物**：`release/o3root2-v4.0.1.apk`，14,444,181 B，sha256
  `fc1295996f0219096e90eadeb57f44d3bc81b4e3e4a1dca16e5e74d11244cc1e`，versionCode
  40001 / versionName `4.0.1`。`libo3p.so` 2,134,284 B sha256
  `4af538d92e4b986ee44819e3dc3a9c78951d388693db0b7a77b226425a1f6a08`；`o3p.bin`
  95,560 B sha256
  `d565ac118d9cd7094acb35dd1e6eb7deda3114e78cda191b726314922b5fe328`；
  `assets/o3selhide.ko` 211,440 B（status-only 版）；`assets/o3ksu_shadow.ko`
  19,288 B。
- **验证状态**：维护者实测 10 次冷启动 8/10（v3.3.7.4 起沿用，历史数据不变）。
  status 页伪造与 uid 门控在真机上验证过（探针真实值 `1/4/1/1` → 伪造值
  `1/24095/1/48879`）；`/proc/modules` / `/sys/module` 的模块自曝未隐藏，
  context/access 写路径未处理。
- **验证缺口**：companion 只在 status 层面；O1 未用 companion 复测；安全边界见
  `docs/SECURITY.zh-CN.md`。

## v4.1.0 —— O1 内核模块模式 + 自定义 .ko + status companion v4（2026-11-17）

- **发布**：`release/o3root2-v4.1.0.apk`，14,456,469 B，sha256
  `b21f0fa902190950fd2ce4a3d813833f71fe23678b75b786b03813c8f976f409`，versionCode
  40100 / versionName `4.1.0`。显示名仍是 **Oxygen Root**，包名仍 `o3.st.root1`，
  可覆盖升级。产物：`libo3p.so` 2,134,284 B sha256
  `4af538d92e4b986ee44819e3dc3a9c78951d388693db0b7a77b226425a1f6a08`（与
  v4.0.1 相同）；`o3p.bin` 95,560 B sha256 `d565ac11…`；`o3ksu_shadow.ko`
  19,288 B sha256 `1acab527…`（未变）；`o3selhide.ko` 222,256 B sha256
  `e0413879dc4b8e385cb35f9cc691fbd3ee22bf8ab997336fca1de197e38c8561`。
- **新功能一：O1 内核模块模式**。App 新增“传统 / 自适应”两档：
  传统（默认）沿用 tiann 管理器 + 影子表，行为与 v4.0.1 相同；自适应（实验性）
  按已安装管理器自动选 tiann / KernelSU-Next / SukiSU Ultra / SukiSU Nova。首次
  切换需看警告弹窗并勾选确认（实验性、按已装管理器选 fork、非 tiann 尚未 O1 真机
  验证、失败自动卸载 LKM/不写分区/重启恢复），选择持久化在 SharedPreferences
  `o3root` / `o1_adaptive`。`PayloadRunner` 不再硬编码 tiann：`O3P_KSU_FORK=` 传
  实际 fork，载荷日志 `KSU_FORK chosen=… src=env`。传统模式遇到非 tiann 管理器会
  提示装内置管理器或切自适应。
- **新功能二：O1 自定义 `.ko`**。影子模式可选自定义 KernelSU LKM，App 用
  `O1LkmValidator` 静态校验：ELF64/AArch64/`ET_REL`、`.modinfo` `name=kernelsu`、
  5 个必需定义符号（`ksu_syscall_dispatcher` / `ksu_dispatcher_nr` /
  `ksu_install_fd` / `ksu_sys_enter_handler` / `ksu_patch_text`）、到 `setenforce`
  与 `tracepoint_probe_register_prio` 的 `R_AARCH64_CALL26`、`ksu_install_fd`
  前 4 字节魔数 `0x6fbb3035`、vermagic 同系列（6.18）。分“通过 / 警告 / 不通过”：
  同系列不同构建或缺 vermagic 为警告；缺少符号/调用点或不同内核系列为不通过，
  但仍可“仍然尝试”强制加载（运行时失败会卸载 LKM、不写分区、重启恢复）。
- **新功能三：status companion v4**。`o3selhide.ko` 新增 `hide_self`（从
  `/proc/modules` 与 `/sys/module` 隐藏自身）与 `filter_ksu`（kprobe 重定向
  `selinux_transaction_write` 的 write_op 调用；对 app uid≥10000 且 buffer 含
  `"ksu"` 的 `context`/`access` 写入返回 `EINVAL`）。在官方 KernelSU LKM 下同样
  生效，**必须在 KSU 之前加载**（companion 先 `finit_module`，再加载 KSU）。
- **实测（维护者 `yingtian` / OS4.0.21 实测）**：春秋 Native check-Eros 检测项
  **8 → 6**；“设备取得ROOT权限/异常模块”与“检测 SELinux Policy 时发现可疑问题”
  两项消失；`o3selhide` 不出现在 `/proc/modules` 与 `/sys/module`。剩余 6 项与本
  项目无关（USB 调试、`mount_mask`、Download/advanced、MT2、风险应用、Found
  property=`persist.logd.size` 非空，用户手动在开发者选项开启）。
- **静态兼容性结论**：App 门禁、利用链、内核 profile、内置 LKM 集合不变 → 支持
  矩阵与 v4.0.1 相同；新增行为只影响 O1 影子模式与 companion 加载路径。`lhasa`
  未实机测试（口径不变）；O1 的自适应模式与自定义 `.ko` 尚未经真机验证。
- **已知限制**：O1 自适应模式与自定义 `.ko` 尚未经 O1 真机验证（默认仍传统；
  O1 行为与 v4.0.1 相同，tiann 方案保留）；`filter_ksu` 只针对含 `"ksu"` 的写入
  且仅 app uid≥10000；status 隐藏仍限 status 层面（context/access 之外的策略转换
  未做）；`SAFE_ABORT` 仍非绝对安全（见上）。
- **发布状态**：`release/` 现保留 v4.1.0、v4.0.1、v4.0.0.0、v3.3.6、v3.3.5 与
  v3.3 的 APK；v3.3.7.4 / v3.3.7.3 仍只在 git tag/历史数据中。
  `release/SHA256SUMS.txt` 首行为 v4.1.0。

## v4.1.1 —— companion access seqno 修复（2026-11-18）

- **发布**：`release/o3root2-v4.1.1.apk`，14,456,469 B，sha256
  `8abf0f26a02902a4d7ef5be4b6eccbb07680690d88f60db9c13aa440f92a465b`，versionCode
  40101 / versionName `4.1.1`。显示名仍是 **Oxygen Root**，包名仍 `o3.st.root1`，
  可覆盖升级。**只改 companion**：`o3selhide.ko` 224,496 B sha256
  `4c6eb682ca93efa851c7555b5066cb446b97c3fdb3d525e0709ec1fe7b0be213`（以
  `assets/o3selhide.ko` 打进 APK，源码 `payload/companion/o3selhide.c`）；App
  UI/行为、payload loader 与 `libo3p.so` / `o3p.bin` / `o3ksu_shadow.ko` 均未改。
- **根因**：KernelSU 自带的“隐藏 SELinux 修改”在玄戒内核上无效（`ksu_patch_text`
  写 `.rodata` 被 EL2 stage-2 保护静默丢弃，见 `docs/research/SELINUX-HIDE.zh-CN.md`
  与 `docs/research/SELINUX-HIDE.md`）；旧 companion（v4.0.1 / v4.1.0）只伪造了
  `/sys/fs/selinux/status` 页，所以春秋 check-Eros 仍报告
  `status.sequence/policyload` 与 `access seqno`。`access` 返回的 av_decision 携带
  注入后策略的 seqno（**2**），而伪状态页是 KernelSU late-load 数值
  （sequence=4、policyload=1），两者不一致；上游 KernelSU 用注入前的 backup policy
  计算 `access`（seqno=1），所以自洽。我们拿不到 backup policy（RANDSTRUCT/符号
  导出限制，见研究笔记 §10.6），只能在响应里改写该字段。
- **改动**（`payload/companion/o3selhide.c`）：
  1. `kretprobe` / `write_op` 重定向与 uid 门控（≥10000，测试可 `fake_all=1`）不变；
     `filter_ksu`（app uid 写 `context`/`access` 且 buffer 含 “ksu” 返回 `EINVAL`）
     与 `hide_self` 保留。
  2. 新增对 `/sys/fs/selinux/access` 返回值的处理：调用原 write handler 后，若成功
     且 uid 命中门控，把 av_decision ASCII 响应（`"%x %x %x %x %u %x"` =
     allowed, 0xffffffff, auditallow, auditdeny, **seqno**, flags）的第 5 个字段
     改写为 `FAKE_ACCESS_SEQ` = **1**（干净启动值）。只改 token，响应长度不变。
  3. 伪状态页字段继续用上游 late-load 数值：version=1、sequence=4、enforcing=1、
     policyload=1、deny_unknown=1。
- **真机验证**（维护者，`yingtian` / Xiaomi Pad 9 Pro Max / OS4.0.21.0.XBMCNXM /
  内核 `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`）：加载 KSU + 随包
  companion 后，春秋 Native check-Eros **4.6.3** 显示 **6** 个异常项，与未加载
  KernelSU 的干净启动基线（**6** 项）一致；「检测 SELinux Policy」卡片
  （`status.sequence/policyload`、`access seqno`）消失（修复前为 **7** 项并带该
  卡片）。证据截图：`work/selhide_companion_seqno/det_baseline.png`（干净启动 6
  项）、`work/selhide_companion_seqno/det_apk2.png`（KSU + 随包 companion，6 项）、
  `work/selhide_companion_seqno/det_v9.png`（修复前 7 项含 SELinux 卡片）。
- **验证边界**：4.1.1 的 App 全流程 E2E **未另行重跑**（只换了 companion 资源）；
  已校验 APK 内 `assets/o3selhide.ko` 与构建产物逐字节一致，并用 payload 路径
  加载验证。其余未验证项与 v4.1.0 相同（O1 自适应模式/自定义 `.ko`、`lhasa`、
  companion 在 status/access 之外的层面等）；这是单设备、单检测器结果，不是通用
  反检测保证。
- **发布状态**（截至 v4.1.1）：`release/` 当时保留 v4.1.1、v4.1.0、v4.0.1、v4.0.0.0、v3.3.6、
  v3.3.5 与 v3.3 的 APK；v3.3.7.4 / v3.3.7.3 仍只在 git tag/历史数据中。
  `release/SHA256SUMS.txt` 首行为 v4.1.1。

## v4.1.2 — O1 自定义 `.ko` 选择修复 + 管理器配对（2026-11-21）

> 版本：v4.1.2（versionCode 40102），`release/o3root2-v4.1.2.apk`，14,456,469 B，
> sha256 `5b6db51f73cfcd49e8f943731c674e87a20dc4eb53bd43e936017706943a62b8`；
> 显示名 **Oxygen Root**、包名 `o3.st.root1` 不变，可直接覆盖升级。

- **问题**：O1 分析内核影子模式下选择自定义 `.ko` 时，`pickKo()` 里还留着 v3.3.6
  O1 影子暂存试验遗留的守卫，对 KernelSU 系 `.ko` 直接拒绝，流程根本到不了
  `O1LkmValidator`；因此即使模块本身兼容也无法进入“通过/警告/不通过”判定。
  另：传统模式选了自定义 `.ko` 后仍被强制配对 tiann 管理器，`o1ShadowUid` 也固定用
  tiann 的包名。
- **修复**：去掉该遗留守卫；选择后统一走 `O1LkmValidator` 的 通过/警告/不通过 +
  “仍然尝试”（forced-try）+ 失败回退内置 blob；传统模式所选自定义 `.ko` 不再强制
  tiann 管理器，`o1ShadowUid` 改用实际已装管理器包名。App 其它 UI/行为、payload
  loader、companion 与载荷都没改（载荷仍为 `libo3p.so` 2,134,284 B / `4af538d9…`，
  `o3p.bin` 95,560 B / `d565ac11…`；companion 224,496 B / `4c6eb682…`）。
- **验证边界**：未做新的 O1 真机验证；O1 自适应模式与自定义 `.ko` **仍未 O1 真机
  验证**。构建变量 `BETA_VERSION=4.1.2-o1-test` / `BETA_CODE=40103` 只是本地测试变体，
  没有公开测试构建。
- **发布状态**：`release/` 保留 v4.1.2（上一正式版）、v4.1.1、v4.1.0、v4.0.1、
  v4.0.0.0、v3.3.6、v3.3.5 与 v3.3 的 APK；`release/SHA256SUMS.txt` 在 v4.2.0 发布后
  首行随之为 v4.2.0。

## v4.2.0 — 可选 wacom UAF 链（2026-11-25）

> 版本：v4.2.0（versionCode 40200），`release/o3root2-v4.2.0.apk`，14,661,512 B，
> sha256 `a7e9746acd94303e4c98bfa8d6e87630247f0140db8e0b2b66e0b0fa2d5e3f85`；
> 显示名 **Oxygen Root**、包名 `o3.st.root1` 不变，可直接覆盖升级。

### 做了什么

新增**可选、实验性**的第二条提权链——wacom UAF 链。自研实现，基于公开的 HID wacom
use-after-free 家族（CVE-2026-99491 同域问题），**不是上游 `exp.c` 的移植**；不创建僵尸
进程、不用 POSIX timer，因此没有默认链“僵尸被 init 收尸 → `rb_next` panic”的失效模式。
默认链（CVE-2026-98260）完全不变；未开启开关时行为与 v4.1.2 一致。

链路：wacom HID UAF → 8 字节内核写（ToolSerialNumber OOB read 泄漏 uhid anchor）→ 借
`/proc/filesystems` 实现内核任意读 → 当前进程 `cred`/`real_cred` 指向 `init_cred` →
root daemon → `ksu_relink` 对内置 KernelSU LKM 做 kallsyms 重链接后 `finit_module`。
配套资产：`o3w`（链本体，`payload/o3w/o3w.c`，GPL-2.0）、`fixcred.ko`（内核上下文修复
`cred`/`real_cred`，含 `real_cred+6..7` 的 2 字节记录前缀覆盖）、`fsfix.ko`（还原被临时
改写的 `file_systems` 全局）、`ksu_relink`（ELF 重链 + `finit_module`）。

### 集成形态

- `payload/o3p.c`：新增 `wacom_chain()`，只在 `O3P_ROOT_CHAIN=wacom` 时从 main 进入
  （在打印 boot_id 之前），默认目录 `O3P_WACOM_DIR=/data/local/tmp/o3w`；从内置 blob 切出
  KSU LKM 写 `o3w/ksu.ko`（`WACOM staging … tag=… len=…`），fork/exec `o3w root` 并传
  `O3W_FIXCRED` / `O3W_FSFIX` / `O3W_RELINK` / `O3W_KSU` / `O3W_LOG` / `O3W_COMPANION` /
  `O3W_ROOTD`；waitpid 后打印 `WACOM_CHAIN rc=…` 与 `WACOM_KSU_LIVE=…`，仅 rc==0 且
  kernelsu live 才返回 0。
- `payload/o3w/o3w.c` + `payload/o3w/prebuilt/` 四资产（全部 git 跟踪；`build/` 忽略）。
  预编译文件由维护者持有源码，`o3w.c` 源码在仓库。
- App：`Main` 新增“实验性 Wacom 内核链”开关（默认关闭，开启前警告确认；O1 profile 下隐藏），
  资产经 stdin 推到 `/data/local/tmp/o3w/`，`PayloadRunner.setWacom()` 追加
  `export O3P_ROOT_CHAIN='wacom'; export O3P_WACOM_DIR='/data/local/tmp/o3w';`；成功判定识别
  `WACOM_CHAIN rc=0`（root）与 `WACOM_KSU_LIVE=1`（KernelSU）。新增 `WacomWarning.java`。
- `app/build.sh`：`WACOM_PRE`（默认 `payload/o3w/prebuilt`）存在时把四资产复制进
  `build/assets/`，打印 `wacom chain assets: …`；资产缺失时 App 显示“资产缺失，不可用”。

### 安全设计

- 链内先写 `panic_on_oops=0`、SELinux 置 permissive，降低 Oops 致死风险；
- 用 `/proc/filesystems` 做任意读时临时改写内核 `file_systems` 全局，**继续前一定用
  `fsfix.ko` 还原并校验**（`FS_RESTORE OK`、首行 `nodev sysfs`、`fsvar after restore`），
  失败则中止后续 companion/KSU 加载；
- `fixcred.ko` 在内核上下文修 `cred`/`real_cred`，避免进程内 `commit_creds` 的
  `task->cred != task->real_cred` BUG；
- 重启清空一切临时状态（panic_on_oops、SELinux permissive、`file_systems` 均不落盘）；
- 默认链的僵尸契约、`SAFE_ABORT` 与 reclaim v2 完全不受影响；wacom 链与默认链互斥，
  不参与默认链的失败回退。

### 真机证据（PASS）

- M4 standalone 干净启动（无 payload/rootd，Enforcing，`panic_on_oops=1`）：4 次 UAF 写入
  （panic_on_oops=0 / permissive / hijack file_systems / `task->cred=init_cred`）→
  fixcred 修 `real_cred` → `cred==real_cred==init_cred uid=0` → fsfix 还原 → Nova LKM 经
  `ksu_relink` 加载（`RELINK found=225 missing=0`、`KSU_MODULE_LIVE=1`）；boot id 未变、
  Enforcing。证据 `M4_STANDALONE_OK.log`（chain build 100,720 B sha256
  `618c2f9413d0de37c4e41883632a5d5891ea2c4cf77bbb9263e3b5a36aa2e9be`）。
- M5 payload 集成：`libo3p-wacom.so` 2,136,060 B（sha256 `dcf9f0a4…`）干净启动验证
  `WACOM_CHAIN rc=0` / `WACOM_KSU_LIVE=1`。
- **最终 App E2E**（2026-11-25，干净启动 boot `bf093b15…`，Enforcing、no kernelsu、
  未自动起 Shizuku；用户手动解锁并启动 Shizuku）：App 开关开启、点一次“继续”→
  kernelsu live、Enforcing、boot id 不变、`/proc/filesystems` 正常、
  `COMPANION_MODULE_LIVE=1`、App 显示 KernelSU 已加载 / 打开 KERNELSU、SukiSU Nova
  管理器显示“工作中 / LKM / 越狱模式”。证据 `M5_APP_E2E.log` 与 `app_e2e_final.png`
  （维护者工作树 `work/cve99491_self/`，未入库）。
- companion 假阴性已修：`o3selhide` 的 `hide_self` 会把自己从 `/proc/modules` 摘掉，
  最初 `COMPANION_MODULE_LIVE` 恒为 0；现改为 `finit_module` 成功即算 live、扫描作
  fallback（`M5_COMPANION_OK.log`，`RELINK found=18 FINIT rc=0`）。
- **M5b：wacom 链下 ADB Root 正常**（2026-11-25，`adb shell id` = uid 0、
  `u:r:ksu:s0`、Enforcing、`kernelsu` 在 `/proc/modules`、`/proc/filesystems` 正常）；
  默认僵尸链下开启 ADB Root 曾硬挂内核（2026-11-18 调查），默认链重新验证前**只在
  wacom 链下使用 ADB Root**。

### 产物 / 参考哈希

| 文件 | 大小 | sha256 |
|---|---|---|
| `release/o3root2-v4.2.0.apk` | 14,661,512 B | `a7e9746acd94303e4c98bfa8d6e87630247f0140db8e0b2b66e0b0fa2d5e3f85` |
| `payload/build/libo3p.so` | 2,135,876 B | `59b396a86f69058486d9b3b6ce4d77cf1e4f4adeabbfd4d8895fba7cffbac5cd` |
| `payload/build/o3p.bin` | 97,152 B | `00cea326195635c3b7fc304134e9b4e7c80ce2da95b5123c7f4cc0a70ca02e05` |
| `o3w` | 34,416 B | `5aeaa02b379c013c0a27de10bdc8a9916c593af79a4161250e3df4aeeb720b42` |
| `fixcred.ko` | 192,960 B | `f4f34e530975a94a440625107b555de014be7e324301d0b9a610f0b11799cfc9` |
| `fsfix.ko` | 189,280 B | `d4f618a1fec0a575e6768bbe57a3e54efcd88adb1ddffc7474c2f77ede25e6a8` |
| `ksu_relink` | 11,768 B | `5e1dffc0aa4e5f3c0241ae31f865cc05235a4af692cbd0bf70231661fd4fd0fe` |
| `assets/o3selhide.ko`（不变） | 224,496 B | `4c6eb682ca93efa851c7555b5066cb446b97c3fdb3d525e0709ec1fe7b0be213` |

**注意**：`scripts/verify.sh` 里 payload 重建 hash 的比对值仍是 v4.1.1/v4.1.2 的
`4af538d9…`（v4.2.0 应为 `59b396a8…`），且不检查 wacom 资产 hash，需维护者同步；
本文件不改脚本。

### 限制 / 未验证

- 仅 `yingtian`（`6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`）适配并真机验证；
  O1（`dijun`/`jinghu`/`violin`）与 `lhasa` 未适配（需逐内核常量/符号）。
- 仅当前 boot；链内临时状态靠重启清空；失败可能需重启。
- 实验性、默认关闭；只有一次干净启动 App E2E，**没有成功率统计**。
- 默认链下 ADB Root 的挂起问题未在 v4.2.0 重新验证；不要默认链下开 ADB Root。
- 相关文档：`docs/research/CVE-2026-99491.zh-CN.md`（研究笔记 + M5 记录）、
  `payload/README.zh-CN.md`（`O3P_ROOT_CHAIN` 与 o3w 说明）、
  `docs/ARCHITECTURE.zh-CN.md`（wacom 链架构）、`docs/BUILD.zh-CN.md`（3.7 资产构建）、
  `docs/SECURITY.zh-CN.md`（临时状态与恢复边界）、`docs/TESTING_O1.zh-CN.md`（O1 不适用）。
