# O3 Root — 一体化 APK 开发日志（v1.5 – v4.1.0，历史归档）

一句话：装一个 APK，点一次按钮，在**没有电脑、没有 root** 的机器上完成
提权 → SELinux 关闭 → 加载 KernelSU LKM → 自动打开 KernelSU 管理器。

> **历史冻结归档（只读，v1.5 – v4.1.0）**：本文件保留开发过程的原始流水账与早期目录名（`work/`、`app5/`、`ota_extract/` 等），**不再同步更新**。
> 当前版本状态、架构与交接请看 [`README.md`](../../../README.md)、[`CHANGELOG.md`](../../../CHANGELOG.md)、[`docs/tech/ARCHITECTURE.md`](../../tech/ARCHITECTURE.md) 与 [`docs/ops/AGENT_HANDOFF.md`](../../ops/AGENT_HANDOFF.md)。

## 产物（v1.8，历史）

> **注意**：下段“当前发布件是 v3.3.7.3”等表述属于 2026-11-16 当时的开发日志原文，现行发布请以 `README.md` 与 `CHANGELOG.md` 为准。
>
> 当时发布件为 **v3.3.7.3**（2026-11-16）：`release/o3root2-v3.3.7.3.apk`
> （14,407,252 B，sha256
> `069c6d9ff95122fc2202c7983c0bc2950156aa672912d744fa2430fa14e19a51`，
> versionCode 32）；它把内置 LKM 从三种扩到四种（新增 SukiSU-Nova v3.0.0，
> tag 4），O1 影子模式与利用链未变。**2026-11-15 社区在 `jinghu` /
> OS4.0.5.0 上影子模式实测一次成功**（SELinux 最终 Enforcing、KernelSU 管理器
> 显示 LKM 工作中；维护者未独立复验，证据见
> `evidence/o1-shadow-success-2026-11-15/`）。上一稳定版
> **v3.3.7.2**（14,255,700 B，sha256
> `4ec1564431832e0e866e1b2a6a1bd4a64a03027e8624ad3289752612581912a5`，
> versionCode 31）已被取代，APK 已从 `release/` 移除；再上一版
> **v3.3.6**：`release/o3root2-v3.3.6.apk`
> （14,243,344 B，sha256
> `c53bc16bf52f874aa5392463d91c7a263dc25884141dc85bdc1fc53ca550bf1d`，
> versionCode 28）；更早的 v3.3.5：`release/o3root2-v3.3.5.apk`
> （14,243,344 B，sha256
> `28dd6652d23511953d983f607b7691871aa568378026e745e8feabe055096e56`，
> versionCode 25）；v3.3：`release/o3root2-v3.3.apk`（14,243,344 B，
> sha256 `c98a9ced675abd5086da3c0bd05ff8fd836ae948e3bcaf1895a73414ad3bd21e`，
> tag `v3.3`）。O1 测试构建 `release/test/o3root2-v3.3.5-o1-test.apk`
> （14,247,440 B，sha256
> `405158cc9fbbd140da1ef38a83d8590e47a09b5480265554c54c3fa18a5ee6a8`，
> versionCode 26）是**历史构建**：它只带旧代 O1 常量、没有影子模式，在新 OTA
>（OS4.0.5.0 / OS4.0.6.0）上会失败，O1 请改用 v3.3.7.3。上一 O1 测试
> `release/test/o3root2-v3.3.4-o1-test.apk`（14,247,440 B，sha256 `1a298929…`）与
> 上一测试构建 `release/beta/o3root2-v3.2.1-console.apk`（14,243,344 B，sha256
> `9cba365a…`）也保留作历史。v3.3.7.3、v3.3.7.2 与 v3.3.6 的开发记录见文末。下表的
> 13,973,008 B/`0d7c5ea8…` 仅指 v1.8 的 APK，保留作历史记录。

| 文件 | 大小 | sha256 |
|---|---|---|
| `app/build/o3root2.apk`（v1.8） | 13,973,008 B | `0d7c5ea8b1a4d4c35d0c7c444d0c022b36ed5af9b28f7d2f9c7b31e04afff05e` |

包名 `o3.st.root1`，versionName `1.8`（versionCode 9），minSdk 31 / targetSdk 34，
自签（keystore 自建，见 `docs/BUILD.md`）。**release 构建：`android:debuggable` 已移除。**

## 前提（设备侧一次性设置）

1. 安装 **Shizuku**（本机为 ShizukuX 13.7.0.k2014），并让它以 **shell 模式**
   （设置里的「通过无线调试启动」，无需电脑）运行。判断方法：
   `ps -A -o UID,LABEL,ARGS | grep shizuku_plus_server` 应显示 `2000  u:r:shell:s0`。
2. 首次点按钮时 Shizuku 会弹授权框，选「始终允许」。

## v1.8 新增（Enforcing 回弹守护 + 一键恢复）

- 状态探测增加判定：`kernelsu 已加载 && getenforce == Enforcing` ⇒ 认定 policycap 污染即将生效。
- UI：SELinux 行显示 `Enforcing ⚠`（琥珀），红色提示「SELinux 已回到 Enforcing：网络可能中断，
  点按钮恢复 Permissive」，按钮变为「恢复 SELINUX 宽容模式」。
- 一键恢复：优先 `timeout 12 su -c 'setenforce 0' 2>&1; getenforce`（走 KSU su，实测有效）；
  输出含 `Permissive` 则恢复成功并重新探测；否则回退为「重跑载荷」（用 stage0 写回 0）。
- 实测（2026-10-25 05:14，boot `c83360b8`）：`setenforce 1` → 网络断（ping 超时、`nc443=1`）
  → App 显示警告与恢复按钮 → 点击 → 日志 `recover: Permissive`、`✔ 已恢复 SELinux 宽容模式`
  → 网络立刻恢复（ping 2.96 ms、`nc443=0`），按钮回到「打开 KERNELSU」。
- 注意：KSU 授权 shell 后 ShizukuX 会以 **root 模式**重启 server（`uid=0 u:r:ksu:s0`）；
  此时若回退到「重跑载荷」，ksu 域的 bounded transition 会拒绝 exec
  `/data/local/tmp/o3p.bin`（需重启到 Shizuku shell 模式后再跑）。

## v1.7 新增（修复：加载 KernelSU 后断网）

**根因**：KernelSU LKM 的 init 会强制把 SELinux 拉回 Enforcing——
`.init.text` 里先 `getenforce`，若为 0 则 `_printk` 提示，然后
`.init.text+0x144` 的 `mov w0, #1` 配合 `.init.text+0x148` 的 `bl setenforce`
调用模块自带的 `setenforce(1)`（直接写 `selinux_state.enforcing`）。
而我们的 stage0 用 8 字节写把 `selinux_state` 前 8 字节写成
`enforcing=0 / initialized=1 / policycap[0..5]=地址垃圾`；一旦回到 Enforcing，
这些被污染的 policycap 会让 socket 层检查整体失效 → Wi-Fi TX 冻结、断网
（ping 100% 丢包、`wlan0 TX` 不再增长，但 RX 正常）。

**修复**：载荷在 `ksu_patch()` 里随符号重链接一起给 ko 打一个 4 字节代码补丁：
把 `.init.text+0x144` 的 `mov w0, #1`（`52 80 00 20`）改成
`mov w0, #0`（`52 80 00 00`），于是 KSU init 调用的是 `setenforce(0)`（无副作用），
SELinux 保持 Permissive，网络不受影响。日志会打印
`KSU_CODEPATCH mov_w0_zero=1`。

**踩坑记录**：不能把 `.init.text+0x148` 的 `bl setenforce` 直接改成 NOP——
该指令有 `R_AARCH64_CALL26` 重定位，模块加载器会重新写入并触发 BRK，
表现为 `kernelsu_init+0x144` 的 Undefined instruction oops、模块卡在
`/proc/modules` 的 `Loading`（`initstate=coming`），insmod 进程 SIGSEGV。
所以只改 `mov` 的立即数、保留 `bl` 让重定位正常解析。

**实测（冷启，2026-10-25 04:56–04:58，boot_id `c83360b8-191f-4480-8a28-6929ccfeee98`）**：

```
KSU_BLOB len=375328 slide=0x2905c00000
KSU_CODEPATCH mov_w0_zero=1
KSU_PATCH symtabs=1 found=225 missing=0
KSU_EXEC done=1 status=0x0
KSU_INSMOD_OUT:[rc=0]
KSU_MODULE LIVE
ROOTD_OUT: uid=0(root) ... context=u:r:shell:s0 / Permissive
```

内核侧核对：`/proc/modules` = `kernelsu 192512 1 - Live`；
`getenforce` = **Permissive**；`/sys/module/kernelsu/initstate` 无（已 live）；
`ping <gateway>` 3.0 ms、`nc 223.5.5.5:443` rc=0；boot_id 未变。
管理器自动打开，显示「工作中 [越狱模式] 32680-5 / LKM / 宽容模式」。

### 影响与残留风险（v1.7 补丁）

补丁只改了 `kernelsu_init` 里 `setenforce()` 的入参（`mov w0,#1` → `#0`），
其余（hook、feature、模块初始化路径）不变。已验证**不受影响**：

- KSU 本体：`kernelsu ... - Live`、管理器「工作中 [越狱模式]」、超级用户/模块列表、`ksud debug info`；
- 网络/DNS/稳定性：ping、`nc 223.5.5.5:443`、DNS、uptime 512 s+、dmesg oops 计数 0；
- 提权结果：uid 0 + full caps + rootd（`@o3p_rootd`，peercred 放行 0/2000）；
- **adb shell 直接 root**：KSU 加载并授权 shell 后，`adb shell` 变为
  `uid=0(root) ... context=u:r:ksu:s0`，且 `/system/bin/su` 会被 KSU 装上
  （本次实测 05:04 出现，4,990,848 B、`root:root 755`）。

需要知道的残留影响：

1. **Enforcing 回弹 = 断网（已实测，且可即时恢复）**：`selinux_state.policycap[6]`
   仍是垃圾字节（8 字节写原语的固有限制），只有 Enforcing 下才会被解释。
   实测（2026-10-25 05:0x，KSU 已加载）：`setenforce 1` → ping 100% 丢包、
   `nc 223.5.5.5:443` rc=1、wlan0 TX 冻结 1,570,176；`setenforce 0` → **立即恢复**
   （ping 3.1 ms、nc 443 rc=0、DNS 34 ms），不必重启。因此：任何把 enforcing 置 1
   的动作（手动 setenforce、别的 root 工具、KSU 升级后换回未打补丁的 ko）都会让断网复发。
2. **SELinux 全局 Permissive**：安全姿态与早期流程一致（本就是提权的前提），
   但意味着系统不做 SELinux 检查；个别 MIUI 组件在 Permissive 下会有
   `selinux_android_setcontext` 失败导致的崩溃（历史观测到 `com.miui.powerkeeper`
   的 zygote FatalError，早于 KSU 加载）；`getenforce` / 管理器会显示「宽容模式」。
3. **补丁与 LKM 版本强绑定**：4 字节锚在官方 `lkm-aarch64-android17-6.18` 的
   `.init.text+0x144`。换 LKM 版本/换机型内核时必须重新定位；载荷有字节校验，
   不匹配时打印 `KSU_CODEPATCH ... -2` 并继续加载——此时 KSU 会自己把 enforcing
   置 1，断网会复现。
4. **语义变化**：KSU 不再“加载后恢复 Enforcing”（这是官方行为）。若某次 stage0
   失败（enforcing 仍为 1）却仍加载 KSU，补丁会把 SELinux 置 0（关掉）。
5. 这是**修改过的第三方模块**（4 字节 + 静态重链接），未触发签名校验
   （`CONFIG_MODULE_SIG_FORCE` 未设）；KSU 只校验管理器 APK 的 sha256（通过）。

建议：不要手动 `setenforce 1`；若网络突然断了，先 `setenforce 0` 即刻恢复，
再排查是谁把 enforcing 置回去了。要同时拿到「Enforcing + 网络」，需要
**不污染 policycap 的写原语**（1 字节写，或能写任意 8 字节且不需要指针有效性的构造），
这是后续研究方向。

## v1.6 新增（固件门禁 / 内置管理器 / 高亮日志）

### 固件门禁
启动即比对 `Build.FINGERPRINT` 与 `System.getProperty("os.version")`：

- 期望指纹：`Xiaomi/yingtian/yingtian:17/CP2A.260605.016/OS4.0.16.0.XBMCNXM:user/release-keys`
- 期望内核：`6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`

不匹配时：日志红字「✘ 固件门禁未通过」，按钮禁用，不会再执行载荷。
匹配时：日志绿字「✔ 固件门禁通过（yingtian / OS4.0.16.0.XBMCNXM）」。

### 内置 KernelSU 管理器
`assets/ksu-manager.apk`（KernelSU 管理器 v3.3.1 / versionCode 32680，13,637,206 B）。
App 通过 `pm path me.weishu.kernelsu` 探测；缺失时按钮变为「安装 KERNELSU 管理器」，
点击后用 `PackageInstaller` 会话把内置 APK 写给系统安装器（无需 root）。系统会依次弹：
「是否允许 O3 Root 安装应用」→（MIUI）「网络异常…继续安装」→「风险提示…继续」。全部点允许/继续即可。
装完回 App，日志出现 `✔ installer status=0 … pkg=me.weishu.kernelsu`，按钮恢复「Continue to UID 0 / 打开 KernelSU」。

### 高亮日志（给人看的重点）
LogBox 现在按语义上色加符号，普通流水行保持灰蓝：

| 记号 | 含义 | 例子 |
|---|---|---|
| ✔ 绿粗 | 关键成功 | `✔ 固件门禁通过`、`✔ 全部完成，正在打开 KernelSU…`、`✔ installer status=0` |
| ★ 绿粗 | 提权/内核层里程碑 | `★ UIDNOW uid=0 euid=0 gid=0`、`★ KSU_MODULE LIVE` |
| ▶ 青粗 | 阶段开始 | `▶ === running payload as Shizuku shell ===` |
| ● 青 | 连接/能力 | `● binder uid=2000 ctx=u:r:shell:s0` |
| ⚠ 琥珀 | 需要注意的失败/风险 | `⚠ 未获得 UID 0'、`⚠ 诊断: …`、`⚠ KSU_MODULE ABSENT` |
| ✘ 红粗 | 硬失败 | `✘ 固件门禁未通过`、`✘ 未获得 UID 0` |
| · 灰 | 细节流水 | `· installer: session … wrote … bytes`、`probe -> …`、`top -> …` |

导出的日志文件（`/sdcard/Android/data/o3.st.root1/files/o3root-log-*.log`）保持纯文本无符号。

### 兼容原版 Shizuku（以及 ShizukuX 等分支）
本 App 只用官方 API：`Shizuku.pingBinder / checkSelfPermission / requestPermission /
addBinderReceivedListenerSticky / addBinderDeadListener / addRequestPermissionResultListener / newProcess`，
并使用官方 `ShizukuProvider` + `moe.shizuku.manager.permission.API_V23` 声明（manifest 已含）。
因此 **原版 Shizuku 与 ShizukuX 均可**：

- server 在 **adb / 无线调试模式**：`uid 2000 / u:r:shell:s0`（本机实测路径）；
- server 在 **root 模式**：`uid 0`（原版 Shizuku 支持 su 启动），载荷 socket 的 `SO_PEERCRED`
  白名单已同时允许 `0` 与 `2000`，两种 server 都能驱动本 App。
- 若用原版 Shizuku 且无 root，仍需先用无线调试启动（Android 11+ 可在设备上完成）。

尚未在本机做「替换为原版 Shizuku」的实测（卸载 ShizukuX 会丢失当前 shell server），
属代码级兼容性结论；如需要可以再安排一次冷启 + 替换验证。

## 多设备支持（yingtian ✅ / lhasa ✅）

结论：Xiaomi 18 Fold（`lhasa`，`OS4.0.26.0.XPNCNXM`）的 OTA 里，**内核镜像与 yingtian `OS4.0.16.0.XBMCNXM` 的完全一致**：

```
$ sha256sum ota_lhasa/kernel ota_extract/kernel
cde87cd70206f21db4359aa1148f5f68e693ffefb11108dffde99c07c8c5ad88  ota_lhasa/kernel
cde87cd70206f21db4359aa1148f5f68e693ffefb11108dffde99c07c8c5ad88  ota_extract/kernel
$ cmp ota_lhasa/kernel ota_extract/kernel && echo identical      # identical
Linux version 6.18.21-android17-5-g805aa6adea19-abogki565292102-4k   （两边同一字符串，42,940,928 B）
```

（`boot.img` 整体 sha256 不同：`c8b09a86…` vs `1e3a1111…`，差异只在 header/ramdisk/cmdline；kernel 段逐字节相同。）

对比脚本产物：`work/lhasa_kernel_check.txt`；解包目录：`ota_lhasa/`（boot/init_boot/vendor_boot/dtbo/vbmeta，各分区 hash 均与 OTA manifest 一致）、`ota_lhasa_sel/`（system/vendor，用于策略核对）。

因此 **不需要第二套 profile**：`task_struct`/`cred`/`k_itimer` 偏移、`selinux_state`/`init_user_ns` 静态地址、页表常量、225 个 KSU 符号全部通用，同一份载荷（`libo3p.so`）可直接在 lhasa 上跑。

### 门禁规则（v1.6）
1. **内核字符串**必须等于 `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` —— 这是唯一硬条件，不符直接禁用（红字说明当前内核）。
2. 设备族必须是 `yingtian` 或 `lhasa`（按 `Build.FINGERPRINT` 里的 `/<device>/` 判断），其它设备一律拒绝。
3. build 串与已验证值不同时（例如 lhasa 的小版本、yingtian 的安全补丁版），只要内核一致就放行，并在日志里追加一行提示，便于事后核对。

lhasa OTA 元数据（`META-INF/com/android/metadata`）：`pre-device=lhasa`、`post-build=Xiaomi/lhasa/lhasa:17/CP2A.260605.016/17OS4.0.261012.100316399.XRPECN.S:user/release-keys`、SDK 37、安全补丁 2026-09-01、显示版本 `OS4.0.26.0.XPNCNXM`。

### lhasa 上仍需实测确认的差异（内核以外）
- **SELinux 策略**：已尝试从 lhasa OTA 静态核对，但要注意层次：OTA zip 里是 `payload.bin`（update_engine 格式，不是文件系统镜像）；用 `tools/extract_payload.py` 解出的才是原始分区镜像 `system.img`/`vendor.img`（**EROFS**，magic `e2e1f5e0`，system 943 MB / vendor 795 MB）。策略文件（`*/etc/selinux/*.cil`）在镜像内为压缩存放，主机没有 erofs 解包工具，**静态结论拿不到**；对**已解出的 `.img`** 可用 `erofs-utils` 的 `fsck.erofs --extract` / `dump.erofs`，或在支持 erofs 的 Linux 内核上 loop 挂载后直接读——这些工具不能直接作用于 `payload.bin`。
`fsck.erofs --extract` / `dump.erofs`，或在支持 erofs 的 Linux 内核上 loop
挂载后直接读）。因此：首次在 lhasa 上跑时若 shell 域写 tracefs/`kprobe_events` 被拒，载荷会在 probe 阶段报错（日志里能看到 `kprobe_events` / `KPROBE` 字样的失败），届时导出日志即可定位。
- **Shizuku 可用性**：lhasa 上能否同样用「无线调试 + 配对」冷启 shell 模式 server。
- **安装限制**：MIUI 的 `INSTALL_FAILED_USER_RESTRICTED` 行为、内置管理器安装时的三个系统弹窗。
- 这些都不影响门禁判断，但首次在 lhasa 上跑时建议把「导出日志」保存，便于按日志定位。

### 新增设备画像的流水线（若以后出现不同内核的机型）
1. `tools/extract_lhasa.py` 解 `payload.bin` → `boot.img`（校验 `new_partition_info.hash`）；
2. `tools/unpack_boot.py` 拆 header → `kernel`；先比 sha256，**相同则直接复用现有 profile**；
3. 不同时：`vmlinux-to-elf` → `vmlinux.elf`；BTF 取偏移；反汇编定位 `selinux_state`/`init_user_ns`/timer 符号；
4. `work/ksu/mksymtab.py` 生成该 vmlinux 的 225 项 KSU 符号表；
5. 载荷把编译期常量改为按 profileId 选表；APK 每套画像增加约 0.4–1 MB。

## 工作方式

1. App 通过 Shizuku 的 `newProcess` 在 **shell 域（uid 2000, u:r:shell:s0）** 起一个子进程；
2. 子进程执行 APK 内置载荷（`lib/arm64-v8a/libo3p.so`，安装后落在 nativeLibraryDir；
   运行时先 `cp` 到 `/data/local/tmp/o3p.bin` 再执行）：
   - `t34` 链：POSIX timer UAF → 释放的 order-1 slab 页被 AIO ring 页回收 → fake RB tree 删除
     → 写 `selinux_state` 首 8 字节（`enforcing=0`、`initialized` 保留；`policycap[6]`
     会被写成地址高位字节，属该写原语的固有限制）→ SELinux Permissive；
   - 同一原语再写 `task->cred` 指向受控页里的 fake cred（uid/gid=0、caps 全开；
     `cred->security` 沿用原 cred 的 SELinux blob，即仍为 shell 域）→ uid 0 + 全能力；
   - **不要**尝试伪造 `cred_security_struct` 的 `sid=1`（kernel 域）：实测会触发内核 panic；
   - 起 rootd（v1.5：**抽象 Unix socket `@o3p_rootd`**，`SO_PEERCRED` 只放行 uid 0 / 2000；
     无任何命令通道文件，客户端用 `o3p.bin --shell "cmd"` 连接）；
3. KSU：载荷读自身尾部 24 B trailer（`O3KSKO01` + off/len）取出内置的官方
   `lkm-aarch64-android17-6.18_kernelsu.ko`（375,328 B），按**运行时** slide 把 225 个
   UNDEF 符号改写成 `SHN_ABS + 符号地址`（`ksu_symtab.h` 内嵌符号表），写
   `/data/local/tmp/o3p_ksu.ko`，然后 **fork + exec `insmod`**（关键：exec 会重建
   cred，避免 `commit_creds()` 因 `task->cred != task->real_cred` 触发 BUG）；
4. **状态探测（v1.2）**：App 启动/回前台时通过 Shizuku 跑
   `grep -c kernelsu /proc/modules; getenforce`，若 KSU 已在 Live 则按钮变为
   「打开 KernelSU」、点击直接开管理器（不再误显示「重试」）；
5. **打开管理器（v1.2）**：主路径用 Shizuku 执行
   `am start -W -n me.weishu.kernelsu/.ui.MainActivity`，读其输出判断
   `Status: ok`，再 `dumpsys activity activities | grep -m1 topResumedActivity` 自检；
   intent 只在 am 失败时作后备（Android 11+ 包可见性会让 `getLaunchIntentForPackage`
   返回 null，且后台 `startActivity` 会被静默拦截且不抛异常）。

## 安全加固（v1.5）

1. **rootd 命令通道重做**：旧版用 `/data/local/tmp/o3p_rootd.{cmd,seq,done,out}` 文件
   （0666），设备上任意 App 都能写命令拿到 root。v1.5 改为**抽象命名空间 Unix socket**
   `@o3p_rootd`（`sun_path[0]=0`，不落文件系统、不需目录写权限），服务端用
   `getsockopt(SO_PEERCRED)` 取对端 uid，**只接受 uid 0 或 2000**，其余直接
   `ERR denied uid=…`；执行结果连同 `__EXIT=<code>` 一起回传。客户端：
   `./o3p.bin --shell "id -u; getenforce"`。
2. **去 debuggable**：release 构建，`run-as` 不再可用（体积不变，攻击面更小）。
3. **日志导出**：LogBox 右侧「导出日志」按钮把完整日志写到
   `/sdcard/Android/data/o3.st.root1/files/o3root-log-<毫秒时间戳>.log`，
   `adb pull` 或文件管理器即可取出（替代原来的 `run-as … cat files/run.log`）。
4. 服务端自身日志 `o3p_rootd.log` 改为 `0600`（旧版 0666）。

## 失败诊断（v1.5）

载荷结束时 App 会对**本次运行的最后一段日志**做判定并打印 `诊断: …`：

| 触发条件 | 提示 |
|---|---|
| `boot_id` 与运行时不同 | 运行期间设备重启过——请重新运行 |
| 最后一个 `VERDICT NO_RECLAIM` / `PAGERECLAIM_MISS` | 页回收失败——清理后台应用再重试，连续失败建议重启 |
| 最后一个 `VERDICT NO_UAF_TRIGGER` | 竞态未命中——再点一次通常就能中 |
| 最后一个 `VERDICT NO_STALE_LINK` | 内核对象状态异常——重试 |
| `BAD_OFFSET` | 偏移不匹配——固件/内核可能不受支持 |
| `KSU_SKIP no_slide` / `KSU_BLOB MISSING` | 未取到 slide 或模块数据缺失——重试 |
| `KSU_PATCH … missing≠0` | KSU 符号缺失——内核与内置模块版本不匹配 |
| `KSU_INSMOD_OUT` 非 `rc=0` | KSU 模块加载失败——检查内核版本或已有 root 方案 |

成功路径（`rootOk && ksuOk`）不打印诊断行。

## 实测证据（2026-10-25，冷启、无 root）

设备：Xiaomi Pad 9 Pro Max（yingtian / M367FC），HyperOS 4.0.16.0.XBMCNXM，
内核 6.18.21-android17-5-g805aa6adea19-abogki565292102-4k。

**v1.2 冷启复测（boot_id `89eb3d74-fa09-443a-9108-980fb2968cea`）**：冷启后
`uid=2000(shell)`、`u:r:shell:s0`、`getenforce`=Enforcing、无 su、无 kernelsu；
Shizuku 自动以 shell 模式运行（`shizuku_plus_server` pid 8622，uid 2000）。
启动 App → 点 `CONTINUE TO UID 0` 一次：

```
UIDNOW uid=0 euid=0 gid=0
FULLROOT armed=1 fakekva=0xffffff8306927000
== cleanup
done
payload exit=0
全部完成，正在打开 KernelSU…
am start -> Starting: Intent { cmp=me.weishu.kernelsu/.ui.MainActivity } Status: ok LaunchState: COLD …
top -> topResumedActivity=ActivityRecord{… u0 me.weishu.kernelsu/.ui.MainActivity}
```

复测前后 `boot_id` 未变、`/proc/modules` = `kernelsu 192512 1 - Live`、
界面显示「工作中 [越狱模式] 版本 32680-5、管理器 v3.3.1 (32680-5)、SELinux 强制执行、
模块 3、超级用户 13」（截图 `work/n6.png`）。

**v1.5 冷启（boot_id `e5a9bcfe-6f1c-458c-84c6-12cdeb3e0a44`）**：socket 版 rootd 首次上机即通：

```
KSU_BLOB len=375328 slide=0x1543000000
KSU_PATCH symtabs=1 found=225 missing=0
KSU_EXEC done=1 status=0x0
KSU_INSMOD_OUT:[rc=0]
KSU_MODULE LIVE
ROOTD fork=13197 self=/data/local/tmp/o3p.bin
ROOTD sock ready
ROOTD_OUT:[uid=0(root) gid=0(root) … context=u:r:shell:s0
---
Enforcing

__EXIT=0]
payload exit=0
全部完成，正在打开 KernelSU…
am start -> … Status: ok LaunchState: COLD
top -> … me.weishu.kernelsu/.ui.MainActivity
```

同 boot 第二次冷启（boot_id `71bb6899-a965-46e7-b64e-b459383c5e75`）再点一次也成功
（`ROOTD sock ready`、`KSU_MODULE LIVE`、`payload exit=0`），说明 socket 通道稳定。
另一次同 boot 运行 6 次 attempt 全部 `NO_RECLAIM` 失败，App 正确给出
`未获得 UID 0，可再试一次`（该次为 exploit 竞态失败，非通道问题）。

**v1.1 冷启（boot_id `ac4c5ae-b17e-48de-883b-1790db7d59d9`）** 同样一次点按成功：
`KSU_BLOB len=375328 slide=0x2b96400000`、`KSU_PATCH found=225 missing=0`、
`KSU_INSMOD_OUT rc=0`、`KSU_MODULE LIVE`、`ROOTD fork=13490`、`payload exit=0`。

（KSU 加载后会把 SELinux 拉回 Enforcing，这是 KSU 的正常行为。）

## 主题（跟随系统深色模式）

界面是程序化绘制的，没有用 XML 布局；两套调色板由 `Main.applyPalette()` 从
`Configuration.uiMode & UI_MODE_NIGHT_MASK` 选择：

| | 深色 | 浅色 |
|---|---|---|
| 背景 | `#0B0E13` | `#F5F7FA` |
| 卡片 | `#151A22` / 边 `#232B36` | `#FFFFFF` / 边 `#DCE3EC` |
| 主文字 | `#E8EEF6` | `#11161D` |
| 次文字 | `#8894A3` | `#5B6675` |
| 强调色 | `#34D399` | `#0E9F6E` |
| 日志区 | `#10151C` / 字 `#B9C6D4` | `#F1F4F9` / 字 `#2A3440` |
| 按钮文字 | `#07130E`（深色字） | `#FFFFFF` |

- 状态栏/导航栏颜色同步背景色，浅色模式用 `LIGHT_STATUS_BAR | LIGHT_NAVIGATION_BAR` 让图标变深。
- `AndroidManifest.xml` 的 `configChanges` 里声明了 `uiMode`，所以**系统切换深浅色时不会重建
  Activity**——正在跑的载荷线程不受影响，`onConfigurationChanged()` 里只做 `applyPalette() + restyle()`
  并往日志追加一行 `theme -> dark/light (system uiMode)`。
- 想手工验证：`adb shell cmd uimode night yes` / `no`。

## 图标

自绘的深色 squircle + 翠绿渐变「O3」单字标，同时提供：
`mipmap-*/ic_launcher.png`（传统图标，48–192 px）、`mipmap-anydpi-v26/ic_launcher.xml`
（自适应图标：`drawable/ic_bg.xml` 深色渐变背景 + `ic_fg.png` 前景 + Android 13 单色层 `ic_mono.png`）。

生成脚本 `app5/mk_icon.py`（Pillow，4× 超采样）：

```bash
python3 mk_icon.py
```

`build.sh` 里用 `aapt2 compile --dir res -o build/res.zip` 编资源，并在
`aapt2 link` 时把 `build/res.zip` 一起链接。

## 构建（可复现）

```bash
cd app && bash build.sh
```

内部步骤：`javac --release 17 -classpath "build/cp/*"`（android.jar + Shizuku
api/provider/aidl/shared）→ `d8 --release --min-api 31` → `aapt2 link` →
python zipfile 加 `classes.dex` 与 `lib/arm64-v8a/libo3p.so` → `zipalign -f -p 4` →
`apksigner sign`（keystore `<your-keystore>.p12`，alias `<your-alias>`，
密码 `<keystore-password>`）。

载荷单独构建：`work/o3p.c` 由 `work/mk_o3p.py` 从 `work/t34.c` 生成（内嵌
`work/ksu/ksu_symtab.h`），用 NDK r28c 编译后由 `work/mk_payload.py` 拼上 ko + trailer。

## 安全姿态与 Seccomp 现状（2026-10-25 实测）

### SELinux 处于 Permissive 的后果

1. **MAC 失效**：`avc: denied` 只记录不拦截，域隔离（App ↔ system ↔ 其它 App）不再成立，
   只剩 DAC（uid/gid）与 capability 约束。
2. **本地 App 攻击面显著扩大**：`/sys/kernel/tracing/kprobe_events` 为 0777；
   Enforcing 下 App 域被拒（实测 EACCES），Permissive 下放行。但 App 仍受 seccomp
   过滤（实测 `io_uring_setup` 直接 SIGSYS），本链目前依赖 shell 域能力；
   App 域能否独立复现未验证 —— 应表述为「本地 App 可利用面扩大」，而非「必然可提权」。
3. **稳定性**：个别组件依赖 `selinux_android_setcontext` 的返回；Permissive 下观测到
   `com.miui.powerkeeper` 的 zygote FatalError（早于 KSU 加载）。
4. **可检测**：`getenforce`、KSU 管理器显示「宽容模式」；银行/风控/反作弊类应用可能拒绝运行。
5. **与 policycap 污染耦合**：Permissive 掩盖污染；任何 `setenforce 1` 都会让网络失效
   （v1.8 已加守护 + 一键恢复）。

### Seccomp 现状（`/proc/<pid>/status` 复测，2026-10-25 05:47 冷启 + 跑完 v1.8 后）

| 进程 | Seccomp | filters |
|---|---|---|
| init (1) | 0 | 0 |
| system_server (2361) | 2 | 1 |
| adbd (7675) | 0 | 0 |
| zygote64 (1681) | 0 | 0 |
| systemui (3214；重启后 14212) | 2 | 1 |
| shizuku_plus_server (13284，shell 模式) | 0 | 0 |
| adb shell 自身 | 0 | 0 |
| o3p.bin --rootd (12243，uid 0) | 0 | 0 |
| com.miui.home（普通 App） | 2 | 1 |
| o3.st.root1（本 App） | 2 | 1 |

即：**init / adbd / zygote64 / adb shell / Shizuku 子进程 / rootd 没有 seccomp 过滤；
system_server、systemui 与普通 App 一样是 2/1**。本 boot 复核：systemui 被
`kill -9` 后由 zygote 重生（pid 14212），新进程仍是 2/1 ⇒ 重启不会丢过滤。
注：更早一次观测（boot `c83360b8`，当时 system_server pid 30438 已是重启实例）曾读到
system_server/systemui 0/0，该结果在干净冷启上不可复现，按上表为准。

`/proc/sys/kernel/seccomp/actions_avail` = `kill_process kill_thread trap errno user_notif trace log allow`；
`/proc/sys/kernel/io_uring_disabled` = 0。shell 域实测 `io_uring_setup(1)` → `fd=3 sq=1 cq=2
features=0x3ffff`（成功）；App 域历史实测 `io_uring_setup` 被 seccomp 直接 SIGSYS 杀进程（probe2）。

影响：

1. **攻击面（限定后）**：真正没有 seccomp 的是 init/adbd/zygote 与 shell 域进程，
   不是 system_server/systemui；系统主进程的 syscall 白名单仍在，前一轮“系统进程无
   seccomp”的说法已按复测修正。
2. **对提权链**：本链从 shell/root 域运行，没有 seccomp 拦截（perf、kprobe、AIO 都可用）；
   App 域则被 syscall 白名单挡住（`io_uring_setup` 直接 SIGSYS）。若未来需要更稳的页回收源，
   可在 shell 域改用 io_uring ring 页（GFP_KERNEL、unmovable、可 mmap），
   绕开 AIO 的 `aio-max-nr`（≈510 个 8KB ring）限制。
3. **检测面**：安全/风控应用可读 `Seccomp` 字段；本流程不改任何进程的 seccomp
   （冷启与跑完后的数值一致）。
4. 结论：**SELinux Permissive + shell 域无 seccomp + 已加载 root/KSU** 时，设备安全边界
   只剩 DAC，且 shell 域内可用的内核原语最多；用完重启即可恢复（重启后 SELinux 回
   Enforcing、policycap 干净、网络正常，root/KSU 消失）。

## P0 改进试验（2026-10-25，io_uring / AF_PACKET / kernel SID）

目的：验证「用 io_uring ring 页替代页回收源」与「伪造 kernel SID 换取干净 Permissive」两项改进设想。

### io_uring（结论：不可用）

- 测试环境：boot `56fd7ab1`、Permissive、KSU Live、uid0（rootd）执行。
- `t43c`（nr=128 单 context）：`io_uring_setup` 成功（fd=28006、sq=128、cq=256、array=4160、cqes=64），但对 `io_allocate_scq_urings`、`__alloc_pages_noprof`、`__alloc_frozen_pages_noprof`、`__vmalloc_node_range_noprof`、`vm_area_alloc_pages` 的探针在 SETUP 阶段全部 0 命中。
- `t43d`（100×nr=128）：`kmem:mm_page_alloc` 过滤 `order >= 1`，ALLOC 阶段 0 事件。
- `t44`（4000 timer 泄漏 + 1500×nr=64 ring + MAGIC 填充）：`params sq=64 cq=128 array=2112 cqes=64`、`sq_sz=2368`、`cq_sz=2112`，`VERDICT URING_RECLAIM_MISS hits=0 checked=4000 reused_kernel=0`。
- 结论：多页 io_uring ring 走 order-0 / vmalloc，无法回收 order-1 的 `posix_timers_cache` slab。现有载荷用 7872 字节 skb（7872+320≈8192 → kmalloc-8k，order-1）本来就是正确的 order。

### AF_PACKET TX ring 8KB（结论：回收能力最强，但需 CAP_NET_RAW）

- `t45`（4000 timer 泄漏 + 600 个 `PACKET_TX_RING`、`tp_block_size=8192`、mmap 写 MAGIC）：600 个 socket 全部创建、mmap、可写（`wr_fail=0`）；`kmem:mm_page_alloc` 过滤 order>=1 在 spray 阶段 645 次；`VERDICT PKT_RECLAIM_HIT hits=3738 checked=4000`（命中率 93.5%）。
- `t46`（shell uid2000）：`CapEff: 0000000000000000`，`socket(AF_PACKET)` → EPERM ⇒ shell/App 域没有 CAP_NET_RAW。
- 结论：AF_PACKET 8KB ring 是已验证的最强 order-1 可写页回收原语，但只能从 root 阶段使用；对「pre-root 阶段的页回收」无收益。

### kernel SID 路线（结论：与 KSU hook 冲突，不可行）

- 在 root 下先置 `panic_on_oops=0`、`panic_on_warn=0`，再运行 v20（`O3P_NOSEL=1 O3P_SIDFORGE=1`，伪造 `cred_security_struct{osid=1,sid=1}`）。
- 捕获到 oops（系统未重启，boot_id 未变）：
  `Internal error: Oops: 0000000096000005 [#1] SMP`
  `CPU: 0 UID: 0 PID: 10694 Comm: yt2-parent`
  `pc : hook_file_open.cold+0x4/0x1b0 (P)`
  `security_file_open → vfs_open → path_openat → do_filp_open → do_sys_openat2 → __arm64_sys_openat`
- 同时 avc 显示该进程 `scontext=u:object_r:unlabeled:s0` ⇒ `sid=1` 在本策略里映射为 unlabeled，并非 kernel 域。
- 结论：伪造 cred blob 既拿不到 kernel SID，又会让 KernelSU 的 `hook_file_open` 读崩；此路线在 KSU 已加载时不成立。

### 结论

- P0 两项均未带来可落地的改进；主链保持 v1.8 现状。
- 保留价值：`t45` 的 AF_PACKET 回收原语可归档，供未来「root 后第二次内核写入」类需求复用。

## 已知限制 / 观测

- **仅当前 boot 有效**：重启即失效，需重新点一次（App 可重复使用）。
- 需要 Shizuku 已以 shell 模式运行；纯 adb 模式或未安装 Shizuku 时按钮会提示。
- 依赖精确固件（OS4.0.16 内核布局）；不同内核需重算偏移与符号表。
- 竞态有失败概率（实测多数首次成功，偶尔需点第二次；App 自带 6 次 attempt）。
- MIUI 对 ADB 安装有限制；如 `adb install` 报 `INSTALL_FAILED_USER_RESTRICTED`，
  可在文件管理器里手动安装，或用 root 通道 `pm install -r -d`。
- rootd 已无文件通道；如需给 root 服务加更多能力，扩展 socket 协议即可（注意保持 peercred 校验）。
- `/system/bin/su` 的出现时机：KSU 加载后、首次有 root 请求（例如 `adb shell` 被 KSU
  授权为 `u:r:ksu:s0`）时才由 KSU 装上；本次实测 05:04 出现（4,990,848 B、`root:root 755`），
  同时 `adb shell` 变为 `uid=0 … context=u:r:ksu:s0`。
- **重启/panic 观测**：02:27–02:28 曾出现过一次「连跳两次开机」（dropbox 里
  `SYSTEM_BOOT` 02:27:05 与 02:28:17），但 `/sys/fs/pstore` 为空、无
  `SYSTEM_LAST_KMSG`、`ro.boot.bootreason`=AP_S_COLDBOOT，未取到 panic 证据；
  02:36 的冷启全链路复测正常（boot_id 未变，payload `== cleanup / done`）。
  若后续再遇重启，可用 rootd（uid0，Permissive 时）读 `/sys/fs/pstore/*`
  或给载荷加 pstore 导出阶段来抓 trace。

## 2026-10-25 晚：运行时加载器（v26，dev）

- 载荷不再依赖内嵌 vmlinux 符号表：默认经 `/proc/kallsyms` 解析 LKM 的未定义
  符号（临时把 `kptr_restrict` 写 0，加载前恢复原值）；`O3P_RELINK_ONLY=1` 时
  回退到 248 符号并集 + KASLR slide。
- `setenforce` 补丁改为动态定位：解析 `.rela.init.text` 中 `setenforce` 的重
  定位，改 `r_offset-4`（tiann/Next `0x144`、SukiSU `0x178`）；解析失败回退
  唯一扫描。
- 三种 LKM 冷启验证：tiann v3.3.1（found=225）、KernelSU-Next v3.4.2（227）、
  SukiSU v4.2.1-r2（245）；均 `insmod` rc=0、`Live`、Permissive、Wi‑Fi 正常。
  relink 回退用 tiann 复验。
- 参考值：payload 67,496 B；配官方 LKM 的 `libo3p.so` 442,848 B，
  sha256 `372518ec…98bb`。

## v1.9（2026-10-25 17:24）：运行时加载器 + 三 fork LKM 支持

- APK：`release/o3root2-v1.9.apk`，13,977,104 B，
  sha256 `99c89628567c04dd59c04a57261cad93be809acaa1914befa61c0d4d9fad885e`
  （versionCode 10 / versionName 1.9；内置 payload `libo3p.so` 442,848 B，
  sha256 `372518ec…98bb`）。
- 载荷默认运行时经 `/proc/kallsyms` 解析 KernelSU 符号（临时 `kptr_restrict=0`，
  加载前恢复）；`O3P_RELINK_ONLY=1` 回退 248 符号并集 + slide；`setenforce`
  补丁点由 `.rela.init.text` 动态定位。
- 冷启动实测（boot `a8a188b1-9c68-4932-afab-d8f19ee483e6`，release APK）：
  `★ UIDNOW uid=0`、`KSU_CODEPATCH mov_w0_zero=1`、`KSU_PATCH found=225
  missing=0`、`KSU_INSMOD_OUT:[rc=0]`、`★ KSU_MODULE LIVE`、管理器前台
  「工作中 [越狱模式]」；boot_id 未变、Permissive、ping 4.6 ms、nc443=0。
- 三 fork LKM 冷启验证：tiann v3.3.1（found=225，offset 0x144）、KernelSU-Next
  v3.4.2（227，0x144）、SukiSU v4.2.1-r2（245，0x178）；relink 回退用 tiann 复验。

## v3.0 (dev log, 2026-10-25): multi-LKM blob + adaptive manager selection + two-reap payload

- Artifacts: payload `payload/o3p.c` 56,631 B -> `build/o3p.bin` 73,768 B;
  `build/libo3p.so` 1,492,484 B
  (`sha256 e64217c8fac2950763869881efdd15ff9fb76f1423a3388185bca7e72499aac3`);
  APK `app/o3root2.apk` 14,218,768 B
  (`sha256 c80f499a6b06ddf92241aa8cb0aa8874767eccdd960e631b28dcff98e7c141dd`).
- Blob v2 layout: payload + KernelSU v3.3.1 (375,328) + KernelSU-Next v3.4.2
  (473,552) + SukiSU v4.2.1-r2 (569,752) + 24-byte tag table + `O3KSKM02`/count;
  `--legacy` keeps the single-LKM `O3KSKO01` layout readable.
- Device evidence (all cold boots, SELinux ended Permissive and Wi-Fi healthy):
  - SukiSU manager only: `KSU_FORK chosen=sukisu tag=3 src=env`,
    `KSU_BLOB v2 tag=3 len=569752 matched=1`, `KALLSYMS_PATCH found=245`,
    `KSU_CODEPATCH mov_w0_zero=1 off=0x3e178`, `KSU_MODULE LIVE`,
    `/data/local/tmp/o3p_ksu.ko` 569,752 B, foreground
    `com.sukisu.ultra/.ui.clqyrckkrmoActivity`.
  - tiann manager only: `chosen=tiann tag=1 src=scan`, len 375,328,
    `found=225`, patch `0x22144`, `LIVE`, foreground
    `me.weishu.kernelsu/.ui.MainActivity`.
  - KernelSU-Next manager only: `chosen=next tag=2 src=env`, len 473,552,
    `found=227`, patch `0x37144`, `LIVE`, foreground
    `com.rifsxd.ksunext/.ui.MainActivity`.
- The app probes the manager in `StateProbe` and passes `O3P_KSU_FORK`; it opens
  the manager via `cmd package resolve-activity --brief` followed by
  `am start -W -n`, which works for all three manager packages.


## v2.1 — 权限感知探测（2026-10-25）

lhasa（Xiaomi 18 Fold）反馈：全新设备装完内置管理器后按钮仍停在「安装 KERNELSU 管理器」，
日志反复 `probe -> ERR java.lang.reflect.InvocationTargetException`。

根因：新设备未授予 Shizuku 权限时 `StateProbe` 的 `newProcess` 抛异常；`probeApply`
把 `ERR ...` 当正常输出解析（`mgrOk=false`），`installResult` 成功后又立即探测一次，
失败的探测把 `mgrOk` 清回 false，形成「装完还让装」的死锁。

v2.1 修复：`StateProbe` 先 `Shizuku.checkSelfPermission()`（未授权 → `probeNoPerm`）；
管理器识别改本地 `PackageManager`；授权后由 `PermProbe` 只探测一次，KSU 已加载则只更新按钮、
未加载才自动跑载荷；载荷复制到唯一文件名 `/data/local/tmp/o3p_<millis>.bin`（避免旧 rootd
导致的 `cp: Text file busy`）。versionCode 12 / versionName 2.1。

真机（yingtian，冷启动 boot 8d747c66）：撤销授权 → 首启只显示「需要授权」+ Continue；
点按授权后自动跑载荷：`KSU_CODEPATCH mov_w0_zero=1 off=0x22144`、`rc=0`、`KSU_MODULE LIVE`、
`ROOTD self=…/o3p_1792926817016.bin`、`UIDNOW uid=0`、Permissive、管理器前台、ping 6.7 ms。
历史发布件 `release/o3root2-v2.1.apk`（14,218,768 B，sha256 `85c3516b…`；v3.0 起由 `release/o3root2-v3.0.apk` 取代）。

## v3 (2026-10-25 22:34, branch exp/v3-tracepoint → main)

Two-reap v3: stage 0 is an unaligned 8-byte zero at `selinux_state-7` (clears
`enforcing`, keeps `initialized`/`policycap`), stage 1 is the `task_cred`
swap. KernelSU loads through the runtime kallsyms loader with **no init
patch**; its own `setenforce(1)` now leaves the network healthy.

Cold boot (yingtian, boot `42860b0e-b370-4594-b14d-da2d521fa62b`, no KSU):

```
KSU_FORK chosen=tiann tag=1 src=env
KSU_BLOB v2 tag=1 len=375328 count=3 matched=1
KALLSYMS_PATCH found=225 missing=0
KSU_CODEPATCH skip
KSU_WROTE /data/local/tmp/o3p_ksu.ko 375328
KSU_EXEC done=1 status=0x0
KSU_INSMOD_OUT:[rc=0]
KSU_MODULE LIVE
ROOTD sock ready
UIDNOW uid=0
payload exit=0
am start -> me.weishu.kernelsu/.ui.MainActivity Status: ok
top -> me.weishu.kernelsu/.ui.MainActivity
```

Final state: Enforcing, `kernelsu` Live, `ping 10.30.0.1` 22 ms,
`nc 223.5.5.5:443` rc=0, manager shows `工作中 [越狱模式]`.

Single-reap, three-write attempt (v3a/v3b/v3c) panicked three times right
after the first `D3ADDR`; it stays behind `O3P_D3V3` for analysis only.


## v3.1 — 自定义 .ko + 内置 LKM 更新检查（2026-11-01）

- 需求：App 内自选 `.ko`，做基础兼容性验证；不通过时提示并可选择退回自适应；
  同时检查内置 LKM 是否有更新。
- App（versionCode 14 / versionName 3.1）：主按钮下新增“选择 .ko”行 + 状态行。
  `ACTION_OPEN_DOCUMENT` 任意 MIME；`CustomKo`（纯 Java，可桌面单测）解析 ELF64
  小端 AArch64 `ET_REL`、`.modinfo` 的 `name=`/`vermagic=`；name 必须是
  `kernelsu`；内核系列必须与 `os.version` 同为 6.18。系列不同 → 弹窗“退回自适应
  / 仍然尝试 / 取消”；同系列不同构建 → 警告（内置 LKM 正是 6.18.32 构建、跑在
  6.18.21）。选中后写应用外部目录，由 `PayloadRunner` 推到
  `/data/local/tmp/o3p_custom_<millis>.ko`（外部副本不可读时 stdin 回退），以
  `O3P_CUSTOM_KO` 导出。
- 载荷：`ko_read_file`/`ko_validate`（C 侧同规则）；`ksu_try_load` 抽出原有
  patch+insmod 流程供自定义/内置复用；`ksu_load` 先试自定义，失败（不可读/拒绝/
  `insmod` 后 `/proc/modules` 无 kernelsu）自动打印 `CUSTOM_KO fallback` 并改用
  内置自适应 LKM。新增日志 `CUSTOM_KO ok|reject`、`CUSTOM_KO fallback`。
- 内置 LKM 检查（`tools/check_lkm_updates.py`）：tiann v3.3.1（sha `d848bcbe…`）、
  KernelSU-Next v3.4.2（`71931508…`）都是上游最新；SukiSU 内置 v4.2.1-r2
  （`0faa3268…`），上游已有 v4.3.0（`df3b52b2…`，612,448 B）。未替换：无真机
  验证，保留已验证状态；用户可用新功能自选 4.3.0 试。
- 构建：payload 77,328 B；libo3p.so 1,496,044 B sha256 `e479e539…`；APK
  14,239,248 B sha256 `a013cbff…`；`bash scripts/verify.sh` 全绿。
- 桌面单测：三个内置 LKM → WARN；把 vermagic 改成 6.18.21 的副本 → OK；错架构/
  错类型/截断/非 ELF → FAIL；缺 vermagic → WARN；`name=Kernelsu` → FAIL。

## v3.1.1（2026-11-01）—— 持久化自定义 .ko + 真机验证

- 缺陷：v3.1 的自定义 .ko 只存在内存里，进程死亡或重启后丢失。v3.1.1 在
  `Main.onCreate` 增加 `restoreCustomKo()`，选择时 `persistKo()` 写
  `<files>/custom-ko.ko` 与 `<files>/custom-ko.meta`（首行 forced 0/1，次行显示名）；
  失效且未强制的文件自动删除。长按模块行（`LongClearKo`）清除并删文件。
  versionCode 15 / versionName 3.1.1；载荷未变。
- 真机（yingtian，2026-11-01）：v3.1 基线自适应成功（SukiSU v4.2.1-r2，越狱模式
  工作中）；v3.1.1 安装后自动清掉 v3.1 遗留的 badseries 文件；选 o3-good.ko
  （tiann v3.3.1，vermagic 6.18.32 vs 设备 6.18.21）→ WARN 接受，重启/force-stop
  后恢复；选改过 vermagic 的 o3-badseries.ko（6.6.000）→ 弹窗，点“仍然尝试”→
  状态“⚠ 未通过验证”，重启后仍保留 forced 位；长按清除成功。
- 强制路径实测：冷启动后点 CONTINUE，日志
  `· CUSTOM_KO force reason=kernel_series_mismatch name=kernelsu` →
  `CUSTOM_KO ok ... vermagic=6.6.000-...` → `KSU_BLOB ... origin=custom` →
  relink 后 `KSU_INSMOD_OUT:[rc=0]`、`★ KSU_MODULE LIVE`（载荷会重写 vermagic，
  所以 6.6 系列模块在 6.18.21 上仍能 insmod）。随后 SukiSU 管理器显示“未安装/
  点击安装”（因为加载的是 tiann 模块，管理器不认），说明自定义模块确实生效。
- 自动回退（custom 失败 → 内置）仍未在真机触发：强制模块总能加载成功。该分支只有
  桌面/代码测试。清除自定义模块后重新冷启动，自适应内置 SukiSU 路径复测通过
  （`KSU_BLOB v2 tag=3 matched=1`、`KSU_MODULE LIVE`、管理器打开、Enforcing）。
- 设备侧坑：重启后 ShizukuX 的 server 没起来，自带 starter 报
  `UnsatisfiedLinkError ... librish.so not found`（从 `base.apk!/lib/arm64-v8a`）；
  手动以 `CLASSPATH=<apk>/lib/arm64:<apk>` + `LD_LIBRARY_PATH=<apk>/lib/arm64`
  启动 `app_process ... ShizukuService` 后恢复，adb 显示 `已连接 uid=2000 u:r:shell:s0`。


## v3.2（2026-11-01）—— LogBox 可选中/复制 + 测试版隐藏 root 控制台

- 正式版（versionCode 17 / versionName 3.2）：日志框 `setTextIsSelectable(true)`，
  头部新增“复制”链接（`ClickCopyLog`；剪贴板不可用时提示手动拖选复制并给出原因）；
  `scrollBottomNow()` 改为仅在距底部约一屏内自动滚动，用户往上翻时不再被拽回底部。
- 测试版（`BETA=1`，versionCode 18 / versionName 3.2.1-console，发布为
  `release/beta/o3root2-v3.2.1-console.apk`）：入口藏在版本行长按
  （`ConsoleEntry` → 反射 `ConsoleGate.start`，正式版不链接该类）。三道不可跳过
  确认：不可取消的风险对话框、“我已知悉”复选框、只有输入 `I ACCEPT ROOT RISK`
  才启用按钮；最后传入一次性 token，`ConsoleActivity` 无 token 直接结束。
- 控制台命令经 `ConsoleTask` → `PayloadRunner.newProcess`（Shizuku shell，uid 2000）
  执行 `o3p --shell <cmd>`，由本次 boot 已运行的 rootd（`@o3p_rootd`，接受
  uid 0/2000）返回输出与 `__EXIT=n`，界面显示 `[exit n]`。没有新提权路径，只是
  rootd 的瘦客户端；因此必须在本次 boot 先成功跑过一次载荷。
- 控制台 UI 沿用日志风格：可选中输出、输入框、执行/复制全部/清空，关闭按钮 +
  BACK 退出。
- 真机（yingtian，2026-11-01）：正式版长按版本行无任何入口；beta 长按后连续通过
  三道确认，控制台执行 `id` → `uid=0(root) ... context=u:r:shell:s0` + `[exit 0]`；
  “复制全部”后用系统粘贴把输出贴回输入框，验证剪贴板内容正确。
- 坑：默认讯飞拼音 IME 会吞 `adb shell input text` 注入的字母，测试前需
  `ime set com.dsharnessmobile.shell/.AdbKeyboardService`，测完恢复
  `ime set com.iflytek.inputmethod.miui/.FlyIME`；键盘弹出时确认框会上移，坐标需
  重新 dump。
- 构建/校验：`scripts/verify.sh` 新增 `VERIFY_BETA=1`（构建并检查两个变体）；
  正式版构建排除 `ConsoleActivity.java`/`ConsoleGate.java` 并编译跟踪的
  `BuildInfo.java`（`CONSOLE=false`），beta 生成 `build/gen/BuildInfo.java`
  （`CONSOLE=true`）与 `build/AndroidManifest.xml`（versionCode 18 + 控制台
  activity）。APK 重建哈希不可复现（重新打包时间戳 + 重签），发布件哈希是产物指纹。

## v3.3（2026-11-03）—— 实验性 O1（XRING）内核 profile + 测试构建

- 背景：用户提供三台 O1 SoC 机型（dijun / jinghu / violin）的 OS4 OTA，要求评估
  兼容性并做特殊测试版。三份 boot 提取出的内核**逐位相同**：42,936,832 B，
  `sha256 0d9917ca00657798e258889e258931b8b1fb0b2bbb8c0ad90e8c89ce517da0ac`，
  `Linux version 6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`
  （2026-07-28，clang 22.0.1）。对照 yingtian：42,940,928 B、`cde87cd7…`、
  `…g805aa6adea19-abogki565292102-4k`（2026-09-23）。
- 静态对比（vmlinux-to-elf 145,721 符号 vs 145,897）：`init_user_ns` 相同
  （0xffffffc0826d10d8）；`selinux_state` 为 0xffffffc082958630（差 -0x1000）；
  `selinux_state-7` 仍覆盖 `avc_latest_notif_update.notif_lock`（neighbor_lookup
  PASS）；BTF（task_struct/cred/k_itimer/selinux_state）全部一致；config 只差
  `CONFIG_DPM_WATCHDOG`；`begin_new_exec` 128 个调用顺序一致（POSIX timer 清理仍
  在 `exec_task_namespaces` 之后 → 6.18.54+ 的修复 acb03d388181 不存在，漏洞路径
  成立）；`timerqueue_del`/`rb_erase`/`posix_cpu_timers_exit`/`exit_itimers`
  等一致；`do_timer_create+0x68` 落在同一条 `cbz`。差异：`posix_cpu_timer_del`
  O1 为旧实现（`__rcu_read_lock`+`pid_task`+`__lock_task_sighand`），yingtian 为
  `timer_lock_sighand` 版——这是最需要在真机验证的时序风险。
- 载荷改动：`payload/o3p.c:313-330` 增加 `SELINUX_STATE_O1_STATIC` 与
  `selinux_state_static()`（优先读 `O3P_SELINUX_PROFILE`，否则读
  `uname().release`，含 `g1d099fcb35e0` 或 `abogki538445360` 用 O1 基址），
  两处 `g_sel` 改用它，启动时打印
  `SELINUX_PROFILE kernel=… base=0x… src=env|uname`。`INIT_USER_NS_STATIC` 不变。
- App 改动：`Main.checkFirmware()` 对三代号接受已分析 O1 内核（实验路径）或
  OS4.0.0.x 的任意 `6.18.21-android17…-4k` 内核（宽松路径），分别打印
  `固件门禁通过（O1 实验性/宽松模式：…）`；系列外内核仍失败。识别为 O1 时
  `PayloadRunner` 导出 `O3P_SELINUX_PROFILE=o1`。versionCode 20 / versionName
  3.3；测试构建用 `BETA_VERSION=3.3.4-o1-test BETA_CODE=24`。
- 产物：payload 77,952 B；`libo3p.so` 1,496,668 B sha256
  `fef5e065…`；正式版 3.3 APK 14,243,344 B sha256 `0153846d…`（未发布）；
  测试 APK `release/test/o3root2-v3.3.4-o1-test.apk` 14,247,440 B sha256
  `1a298929…`（versionCode 24，含控制台）。
- v3.3.3 修复门禁回归：已验证 yingtian/lhasa 内核也满足 O1 的 6.18.21-android17
  系列，原先会进入 O1 分支并报“O1 内核但设备代号未知”；现在 O1 分支要求设备
  代号属于 dijun/jinghu/violin，O3 设备恢复走原门禁。用户截图（v3.3.2）报障，
  修复版未能在本机重测（无设备连接）。
- 未真机验证：构建时无 O1 设备（设备当时不在 adb 上），也没有
  在 O3 机器上回归 3.3（设备断连）。测试指南：
  `docs/TESTING_O1.md` / `docs/TESTING_O1.zh-CN.md`。

## v3.3.4 —— LogBox 滚动修复 + 现代自定义 LKM 加载（2026-11-05）

- 设备机主报告两个问题：LogBox 自动滚动跳到顶部；自选 SukiSU 4.3.0 LKM 时
  `insmod` 报 `No such file or directory` 并回退到内置模块。
- 滚动：`appendNow()` 原来在 `setText` 后调用 `fullScroll(FOCUS_DOWN)`；可选中
  TextView 在部分 ROM 上会把这一调用落到焦点视图顶部。改为先记录
  `nearBottom()`，仅在跟随底部时用 `scrollTo` 显式滚到
  `logView.getBottom() - logScroll.getHeight()`，并连发两次，避开首次布局尚未完成。
- LKM：SukiSU 4.3.0 的模块有 65 个节，`kallsyms_patch()`/`ksu_patch()` 的 64 节
  上限让 kallsyms 路径返回 `r=-2`；更关键的是 relink 回退在未设 `O3P_CODEPATCH` 时
  被 `KSU_CODEPATCH skip` 提前返回，等于没有重写任何 UNDEF 符号，模块写出后内核
  报 `-ENOENT`。现在两处上限为 512，`ksu_patch()` 增加 `relink` 参数：仅补丁调用
  才受 codepatch 守卫影响，relink 模式独立重写符号，日志输出
  `KSU_PATCH … relink=%d`。
- 产物：payload 77,952 B；`libo3p.so` 1,496,668 B sha256 `fef5e065…`；正式版 3.3
  APK 14,243,344 B sha256 `0153846d…`（未发布）；测试 APK
  `release/test/o3root2-v3.3.4-o1-test.apk` 14,247,440 B sha256 `1a298929…`
  （versionCode 24，含控制台）。
- 真机复验（yingtian，2026-11-05，冷启动后 adb shell 直跑载荷 + `O3P_CUSTOM_KO`）：
  SukiSU 4.3.0 模块（614,424 B，65 节）走 kallsyms 路径
  （`KSU_LOADER kallsyms found=251 missing=0`），`insmod` rc=0、`KSU_MODULE LIVE`，
  `/proc/modules` 中 `kernelsu 503808 … Live`、Enforcing；第 9 次尝试拿到 UID 0。
  LogBox：连续追加 50 行始终停在底部；手动上滚后再追加不会被拉回。

## v3.3.5（2026-11-08）—— O1 社区实测反馈 + 默认跳过内置 KernelSU LKM

- 反馈来源：GitHub issue #2，@Silas-02 于 2026-11-07 评论，小米 Pad 7 Ultra
  `jinghu`，HyperOS `OS4.0.0.16.XOXCNXM`，Android 17 / API 37，内核
  `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`，bootloader 锁定 /
  vbmeta green。两次干净启动都在 10 s 内取得 `uid=0` + `@o3p_rootd`
  （attempts 1–2）。这是**唯一**的 O1 结果：维护者没有独立复现，`dijun` /
  `violin` 与宽松 OS4.0.0.x 门禁均未测试，措辞统一为“社区实测（issue #2，仅
  jinghu）/ 维护者未独立复验”。
- 报告中的两条“缺陷”声明经源码核对不成立：①所谓缺少的属性检测函数并不存在
  于本代码库的该路径；②rootd 的 fd 重定向其实已经实现。二者都不作为事实重复，
  也不据此改代码。
- 根因：v3.3.4-o1-test 在 O1 上首次真实运行即暴露问题——第二次运行起 pid 1、
  zygote 与 uid 2000 的 `execve`/`newfstatat` 等系统调用返回 `-ENOSYS`，直到
  重启。O1 的 `sys_call_table` VA → PA（例如 `…ffee40d60d60` → `0x01560d60`）
  落在 `Kernel code` 物理区间 `00200000-023bffff`，被 EL2 XHEE hypervisor
  （`kmod_protect`）强制只读；KernelSU LKM 的 `stop_machine` 文本补丁无法落地，
  但 `sys_enter` tracepoint hook 仍把 `pt_regs->syscallno` 改写到
  `ksu_dispatcher_nr` 槽，而该槽保持 `__arm64_sys_ni_syscall`。
- 改动（只有 App 侧 Java，payload 二进制未变）：`PayloadRunner` 在 SELinux
  profile 为 `o1` 时导出 `O3P_NOKSU=1`；`o3p.c` 看到该变量就不加载 KernelSU
  LKM，root 仅由 `@o3p_rootd` 提供。App 在 O1 上跳过管理器安装提示，成功判定
  改为 UID 0 + rootd；自定义 `.ko` 被拒绝
  （`O1 模式不支持自定义内核模块`），模块行显示
  `内核模块: O1 模式不加载 LKM（@o3p_rootd 提供 root）`，按钮为 `再次运行`。
- 日志：启动
  `O1 模式：跳过内置 KernelSU LKM（sys_call_table 受 EL2 保护），root 由 @o3p_rootd 提供`；
  成功 `✔ 已获得 UID 0（O1 模式：@o3p_rootd 常驻；KernelSU 未加载）`；
  警告 `⚠ O1 支持为社区实测（jinghu / OS4.0.0.16）反馈可用，维护者未独立复验；
  O1 模式不加载 KernelSU，root 由 @o3p_rootd 提供`。
- 产物：正式版 `release/o3root2-v3.3.5.apk` 14,243,344 B，sha256
  `28dd6652d23511953d983f607b7691871aa568378026e745e8feabe055096e56`，
  versionCode 25 / versionName 3.3.5，tag `v3.3.5`，GitHub release **Latest**；
  O1 测试 `release/test/o3root2-v3.3.5-o1-test.apk` 14,247,440 B，sha256
  `405158cc9fbbd140da1ef38a83d8590e47a09b5480265554c54c3fa18a5ee6a8`，
  versionCode 26 / versionName 3.3.5-o1-test，tag `v3.3.5-o1-test`，pre-release。
  两个目录的 `SHA256SUMS` 已同步更新。载荷未变：`o3p.bin` 77,952 B；
  `libo3p.so` 1,496,668 B，sha256
  `fef5e065fb20e07b39ab4246eb1ef0d8e637f0a9cc77465c395e2432d9ebadeb`。
- O1 上的预期与终态：能看到 `固件门禁通过（O1 实验性：…）`、
  `SELINUX_PROFILE kernel=… base=0x… src=env`、`SLIDE_CALC …`、`SELWRITE …
  SEL_OK` + `ENFORCE:[0]`、`CREDPTR … PTR_OK`、`UIDNOW uid=0`、
  `ROOTD fork` / `ROOTD sock ready` / `FULLROOT armed`、`CLIENT …` / `SHELL …`；
  **不会**出现 `KSU_MODULE LIVE`，也没有 KernelSU 管理器或 `/system/bin/su`——
  这是设计行为，不是缺陷。SELinux 终态为 Permissive（stage 0 清 `enforcing`，
  `policycap` 完好），root 在重启后消失。
- 上游备注：Shizuku 13.5.4 在 Android 17 上崩溃
  （`java.lang.AbstractMethodError: IProcessObserver.onProcessStarted(int,int,int,String,String)`），
  O1 测试者需要打过补丁的 Shizuku server；本项目不发布、也不修 Shizuku。
- 待办：维护者独立复验 O1（目前仅一条 jinghu 社区报告）；`dijun` / `violin`；
  宽松门禁；O1 上第二次运行与长时稳定性测试。

## v3.3.6（2026-11-14）—— O1 双代内核常量 + 发布

- 新 OTA 的内核变化：2026-11-14 拿到 OS4.0.5.0 / OS4.0.6.0 的 O1（`dijun` /
  `jinghu` / `violin`）内核——
  `6.18.21-android17-5-g284297031c53-abogki553682993-4k`，42,940,928 B，sha256
  `1a971c836ff10b7f237adb01e2a0e30bfe72e43fb4fe7f460e7a9ad8067c267d`。与旧代
  （OS4.0.0.x，`6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`，
  42,936,832 B，sha256
  `0d9917ca00657798e258889e258931b8b1fb0b2bbb8c0ad90e8c89ce517da0ac`）静态比对：
  `init_user_ns` 仍为 `0xffffffc0826d10d8`，BTF / 结构偏移与调用顺序一致，只有
  `selinux_state` 从 `0xffffffc082958630` 移到 `0xffffffc082959630`。
- 失败根因（测试者反馈）：v3.3.5 在新 OTA 上失败。v3.3.5 的 O1 profile 只编译了
  旧代常量 `0xffffffc082958630`（且 profile 为 `o1` 时直接使用它），该地址在新
  内核上落在 `selinux_avc` 内部而不是 `selinux_state`，stage 0 没有清掉
  `enforcing`，后续 cred swap 也随之失败。
- 修复（payload）：`o3p.c` 同时编译
  `SELINUX_STATE_O1_LEGACY_STATIC`（`0xffffffc082958630`，OS4.0.0.x）与
  `SELINUX_STATE_O1_CURRENT_STATIC`（`0xffffffc082959630`，OS4.0.5.0 /
  OS4.0.6.0），按 `uname().release` 选择：包含 `g284297031c53` /
  `abogki553682993` 时用新代常量，包含 `g1d099fcb35e0` / `abogki538445360` 时用
  旧代常量，其余用 yingtian 常量。`O3P_SELINUX_PROFILE=o1` 不再强制旧常量，只
  标记“这是 O1”；release 无法识别时按新代处理（`env-default-current` /
  `uname-fail-current`）。日志形如
  `SELINUX_PROFILE kernel=… base=0x… src=env|default|env-default-current|uname-fail-current`。
- 修复（App）：`Main.checkFirmware()` 的 O1 已分析字符串从一条变成两条，两代都
  显示为“已分析构建”（`固件门禁通过（O1 实验性：…）`）；其它
  `6.18.21-android17…-4k` 构建仍走宽松路径
  （`固件门禁通过（O1 宽松模式：…）`）。O1 警告框补充说明新 OTA 已静态比对、
  维护者尚未复验。除版本号与上述改动外，利用链、yingtian/lhasa 路径、O1 跳过
  KernelSU（`O3P_NOKSU=1` + `@o3p_rootd`）均未变。
- 预期日志（新 OTA）：`SELINUX_PROFILE … base=0xffffffc082959630`、
  `SELWRITE target=0xffffffc082959629`、`ENFORCE:[0]`、
  `UIDNOW uid=0 euid=0 gid=0`、`ROOTD … socket ready`、`FULLROOT armed=1`，随后
  载荷自动执行 `ROOTD_OUT:[uid=0(root) …` 与 `Permissive`；旧 OTA 的 `SELWRITE`
  目标是 `0xffffffc082958629`。预期干净启动 2 次 attempt 内成功、耗时 <10 s，
  这些在 v3.3.6 发布时是**预期**；新代直到 v3.3.7.2 的首次真机影子运行才被带上
  设备（2026-11-15，见后文）。
- 产物：正式版 `release/o3root2-v3.3.6.apk` 14,243,344 B，sha256
  `c53bc16bf52f874aa5392463d91c7a263dc25884141dc85bdc1fc53ca550bf1d`，
  versionCode 28 / versionName 3.3.6。载荷本次有变化：`libo3p.so` 1,496,860 B，
  sha256 `36a56153a9e201e2a5d9a40856d705497e1d2ef86c8e47235ff19b3fa03b5e3f`；
  `o3p.bin` 78,144 B，sha256
  `1dd1163e7619c2168e6cb582b26002e9fba673cd8634f50161df949f9a0b3207`
  （v3.3.5 为 1,496,668 B / 77,952 B，历史值）。上一正式版 v3.3.5 保留；
  `v3.3.5-o1-test` 保留为历史测试构建。v3.3.6 的 tag / GitHub Latest 状态以实际
  发布流程为准，本次更新不宣称已打 tag 或已是 Latest。
- 实验支线：同一天还有独立的 O1 shadow staging 包
  `3.3.6-o1-shadow-test`（versionCode 27，分支 `o1-ksu-shadow`，tag
  `o1-shadow-table-test2`）。它验证的是独立的 “shadow syscall-table shim
  loader” 实验（staging），与 v3.3.6 的“双常量”修复无关，**不是正式发布**，
  也不在 `release/` 目录。
- 未验证 / 待办（当时的记录）：新代 O1 只有静态分析（无真机）；v3.3.6 的双常量
  选择逻辑尚未在真机跑过（后来由 v3.3.7.2 的 2026-11-15 首次真机影子运行实际
  执行）；旧代仍是社区一条报告（`jinghu` / OS4.0.0.16），维护者未独立复验；
  `dijun` / `violin` 未测；宽松门禁未复核。最优先事项：在 OS4.0.5.0 / 4.0.6.0
  O1 上实测 v3.3.6，记录 `SELINUX_PROFILE` 的 base/src、`SELWRITE` 目标、
  `UIDNOW`、rootd 与 `getenforce` 终态。

## v3.3.7.2（2026-11-14）—— O1 影子 syscall 表并入正式版

- 背景：v3.3.6 修好了 O1 双代 `selinux_state` 常量，但 O1 上 KernelSU 仍只能
  跳过（v3.3.5 起 `O3P_NOKSU=1`，root 仅来自 `@o3p_rootd`）。原因：O1 的
  `sys_call_table` 被 EL2 hypervisor 强制只读，LKM 的 `stop_machine` 页补丁写不
  进去；而 LKM 的 `sys_enter` tracepoint 仍会把分发改写到尚未安装 dispatcher 的
  `ksu_dispatcher_nr` 槽（`__arm64_sys_ni_syscall`），造成持续 `-ENOSYS`。
  v3.3.7.2 把 `o1-ksu-shadow` 分支试验的 shadow syscall-table 方案并入正式版：
  KernelSU LKM 可以加载，但真实 `sys_call_table` 页仍不被写。
- 原理：
  1. App 仅在两代已分析 O1 内核串上自动启用影子模式
     （`o1ShadowActive = 内置垫片资产 && 精确内核`）；要求 tiann KernelSU
     管理器（缺失时用内置管理器 APK 代装；其它 fork 会被拒绝），自定义 `.ko`
     被禁用；把 `assets/o3ksu_shadow.ko` 推到
     `/data/local/tmp/o3ksu_shadow.ko`。
  2. 载荷 `o3_shadow_prepare()` 解析 6 个符号（`sys_call_table`、
     `invoke_syscall`、`__arm64_sys_setresuid`、`__tracepoint_sys_enter`、
     `tracepoint_probe_register_prio`、`tracepoint_probe_unregister`），打印
     `O3SHADOW_PREP got=6`。
  3. `ksu_load()` 在私有内存副本里把 tiann v3.3.1 LKM 的 `sys_enter` 注册调用
     （`.init.text+0x420` 的 `CALL26`，指向 `tracepoint_probe_register_prio`）
     改写成 `mov w0,#0` 并清除 `CALL26` 重定位（日志 `KSU_TP_NOP n=1 off=0x…`），再按 kallsyms/relink 流程
     `insmod`（`KSU_MODULE LIVE`）。仓库里的 LKM 文件不变，补丁只作用于运行时
     副本。
  4. `o3_shadow_install()` 解析 5 个 KSU 符号（`ksu_syscall_dispatcher`、
     `ksu_dispatcher_nr`、`ksu_install_fd`、`ksu_patch_text`、
     `ksu_sys_enter_handler`，`O3SHADOW_SYM got=5`），回填垫片 ELF 配置
     （magic `0x4f335348` "O3SH"，version 3），`finit_module` 加载垫片
     （`O3SHADOW_LOAD rc=0`）。
  5. 垫片：把 469 项 `sys_call_table` 复制进模块内存；把 KSU dispatcher 写进
     `ksu_dispatcher_nr` 槽；在 `invoke_syscall` 上挂 kprobe，把分发用的真实表
     指针改指向影子表；用 kprobe 镜像 `ksu_patch_text` 的写入；通过 setresuid
     kprobe / task_work 路径安装管理器 fd；最后以 `INT_MIN` 优先级调用
     `tracepoint_probe_register_prio` 注册 KSU 的 `sys_enter` handler。此后
     syscall 分发经影子表，真实表页保持原样。
  6. 失败处理：垫片加载或上报失败 → `delete_module("kernelsu")`
     （`O3SHADOW_ROLLBACK`），App 回退 rootd 路径，不留下半加载状态或
     `-ENOSYS` 窗口；垫片同时写 `/data/local/tmp/o3shadow_report.txt` 供诊断。
- App 流程：成功时自动打开 KernelSU 管理器，并提示若仍显示旧状态就强停管理器
  再重开；模块行/按钮/提示文案切到影子模式（代码里仍残留 “staging 测试构建”
  字样与 `O3SHADOW_PREP got=4` / `O3SHADOW_SYM got=4` 旧计数，属滞后文案，实际
  以 got=6 / got=5 为准）。宽松内核、垫片缺失、非 tiann 管理器或垫片失败时，
  App 记录回退并走 v3.3.5 的 skip-KSU `@o3p_rootd` 路径。
- 预期标记：`KSU_TP_NOP n=1 off=0x…` → `KSU_SE_NOP n=1 off=0x…` →
  `KSU_MODULE LIVE` → `O3SHADOW_PREP got=6` → `O3SHADOW_SYM got=5` →
  `O3SHADOW_CFG rc=0` → `O3SHADOW_FINIT done=1 status=0x0 rc=0 shim=1` →
  `O3SHADOW_LOAD rc=0` → `SELINUX_RESTORE rc=0 enforce=1`；管理器显示 LKM
  工作中，SELinux 最终 **Enforcing**（由载荷写回 `/sys/fs/selinux/enforce`，
  不是 LKM late-load 的 `setenforce(true)`——该调用被 `KSU_SE_NOP` 中和）。
  回退路径仍打印 `SELWRITE target=0x…959629`（旧代 `…958629`）、
  `ENFORCE:[0]`、`UIDNOW`、rootd 行，终态 Permissive。
- 产物：正式版 `release/o3root2-v3.3.7.2.apk` 14,255,700 B，sha256
  `4ec1564431832e0e866e1b2a6a1bd4a64a03027e8624ad3289752612581912a5`，
  versionCode 31 / versionName 3.3.7.2；载荷 `libo3p.so` 1,508,628 B sha256
  `7dbef710a7e1d1d52874c07a4b1e348c00d9b8b4de22942b0d7108262a8fc16e`，容器内
  `o3p.bin` 89,912 B sha256
  `c6a9ff18e1c000fa6c9096bff8bfb6b9b562f7a5d5d0cad04881ccd522593966`；APK 资产
  `assets/o3ksu_shadow.ko` 19,288 B sha256
  `1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50`。
  v3.3.6 的 1,496,860 B / 78,144 B 作为历史值。
- 历史/实验件：`v3.3.5-o1-test` 仅旧代、无影子；未发布的
  `3.3.6-o1-shadow-test`（versionCode 27，tag `o1-shadow-table-test2`）是这条
  实验的 staging 包，实现已并入 v3.3.7.2，包本身不是发布件。
- 首次真机验证（社区，2026-11-15）：`jinghu`（小米 Pad 7 Ultra，HyperOS
  `OS4.0.5.0.XOXCNXM`，内核 `6.18.21-android17-5-g284297031c53-abogki553682993-4k`）
  上影子模式**实测一次成功**：SELinux 最终 Enforcing、KernelSU 管理器 v3.3.1
  显示“工作中 [越狱模式] / LKM”、rootd 返回 `uid=0`；完整日志序列与截图见
  `evidence/o1-shadow-success-2026-11-15/`。**维护者未独立复验**。
- 验证缺口（更新）：只有上述一次社区运行；重启后复测、第二次冷启动、管理器
  授权/`su`/模块安装、旧代 OS4.0.0.x 影子模式、`dijun`/`violin` 均未验证；
  旧代社区报告（`jinghu`，issue #2）只覆盖 skip-KSU rootd 路径，维护者未独立
  复验；宽松门禁未复核。后续优先记录 `SELINUX_PROFILE` / `KSU_TP_NOP` /
  `KSU_SE_NOP` / `O3SHADOW_*` / `SELINUX_RESTORE` / 管理器状态 / `getenforce`，
  以及回退时的 `SELWRITE`/`UIDNOW`/rootd 日志。

## v3.3.7.3（2026-11-16）—— 内置 LKM 扩为四种：SukiSU Nova

背景：SukiSU 上游已更名为 **SukiSU-Nova / SukiSU-Nova**，v3.0.0（2026-11-15）
发布后管理器包名从 `com.sukisu.ultra` 改为 `com.sukisu.nova`（管理器 versionCode
30000），内核 UAPI 升到版本 6（`KERNEL_SU_UAPI_VERSION = 6`）。Nova 管理器只有在
`kernelUAPIVersion == managerUAPIVersion` 时才开放完整功能与模块安装，因此旧
Ultra LKM（UAPI 5）与新 Nova 管理器互不兼容，反之亦然。为了两边都可用，APK 把
内置 LKM 从三种扩到四种，而不是替换旧 Ultra。

容器与选择（`payload/mk_payload.py` 的 `LKM_SET` + `payload/o3p.c`）：
- tag 1 tiann KernelSU v3.3.1，375,328 B；tag 2 KernelSU-Next v3.4.2，473,552 B；
  tag 3 旧 SukiSU-Ultra v4.2.1-r2，569,752 B（旧管理器专用、冻结保留）；
  tag 4 **SukiSU-Nova v3.0.0**，619,984 B，sha256
  `823a82a7a40c46ef3ff19fa3ec58356af794a149399cece09c93ab0ae97d48a2`
  （文件 `payload/lkm/sukisu-nova-aarch64-android17-6.18.ko`）。
- 载荷扫描 `/data/app` 的顺序改为 tiann → KernelSU-Next → `com.sukisu.nova` →
  `com.sukisu.ultra`（两个 SukiSU 管理器同时安装时优先 Nova）；`O3P_KSU_FORK`
  新增 `sukisu-nova` / `nova` 取值，`sukisu` 仍指旧 Ultra LKM；App 的
  `detectManager()` / `StateProbe` / 管理器安装流程也识别 `com.sukisu.nova`。
- Nova LKM 的验证只有**静态兼容性检查**：259 个未定义符号在三个 6.18.21 内核
  符号表中全部存在（`missing=0`），vermagic flags 与 6.18.32 一致；**没有在
  真机上加载过**。`tools/check_lkm_updates.py` 改为跟踪 SukiSU-Nova 上游，旧
  Ultra LKM 有意冻结、不再检查更新。

产物与发布：
- `release/o3root2-v3.3.7.3.apk`：14,407,252 B，sha256
  `069c6d9ff95122fc2202c7983c0bc2950156aa672912d744fa2430fa14e19a51`，
  versionCode 32 / versionName `3.3.7.3`（2026-11-16）。
- payload `libo3p.so` 2,128,828 B，sha256
  `ef58160220b194c49c2edaa858fb4a3d6b213d1a7bfb8fb8ae0a57d4663c3944`；
  容器内 `o3p.bin` 90,104 B，sha256
  `7cd3bb5cf9b1ce83ee53eee925197866270a166c15c42e22b1507ec42d993a0b`；
  影子垫片 `assets/o3ksu_shadow.ko` 不变（19,288 B，sha256
  `1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50`）。
- 发布状态：v3.3.7.2 的 APK 已从 `release/` 移除，仅保留历史记录；v3.3.6 /
  v3.3.5 / v3.3 继续作为历史版本。网盘更新包
  `05-v3.3.7.3-更新包.zip` 13,859,559 B，sha256 `d35aeff5…`。
- O1 行为未变：影子模式仍只在两代精确内核上启用、只支持 tiann LKM，回退路径
  仍是 `O3P_NOKSU=1` + `@o3p_rootd`；v3.3.7.2 的 2026-11-15 影子成功记录不变。

验证缺口：SukiSU-Nova LKM 未真机加载；v3.3.7.3 没有新的 O1 真机验证（O1 代码
未改）；管理器授权、`su`、模块安装与重启后复测仍未覆盖。

## v3.3.7.4（2026-11-16）—— Oxygen Root 显示名 + 载荷 reclaim v2

> 注：本文档开头的“当前发布件”说明停留在 v3.3.7.3，本节补记其后发布的 v3.3.7.4。

背景：v3.3.7.3 把内置 LKM 扩到四种后，这一版把重点放回成功率与使用体验：App 把
显示名改成 **Oxygen Root**（包名仍是 `o3.st.root1`，可直接覆盖升级），载荷把页
回收重做成多轮 reclaim v2，并在无法安全确认页归属时改为 `SAFE_ABORT` 而不是直接
释放任务。O1 影子模式、两代 `selinux_state` 常量、LKM 四种容器均未改。

App / UI：
- 显示名 / 启动器 label 改为 **Oxygen Root**（窗口标题、日志头、剪贴板 label、
  `AndroidManifest.xml` 的 `android:label`）；包名不变。
- 设备信息行改为“友好机型名 · 代号 · Android 版本”（如
  `Xiaomi Pad 9 Pro Max · yingtian · Android 17`），下面增加适配范围行
  `适配：O3：Pad 9 Pro Max（yingtian）/18 Fold（lhasa） · O1：Pad 7 Ultra（jinghu）/15S Pro（dijun）/Pad 7S Pro（violin）` 与内核行。
- LogBox 增加多档过滤：`日志: 全部 / 重要 / 关键`（点按循环）。过滤只影响显示，
  复制 / 导出仍是完整日志；`导出日志` 改为拉起系统分享面板（通过只读
  ContentProvider 分享日志文件）。
- LogBox 自动滚动回顶的问题已修复（commit 43e26dc，已包含在此版本）。
- **SAFE_ABORT UX**：载荷因未验证的内核页安全中止时，按钮变成“重启设备后重试”；
  在设备重启前禁止再次运行（用 `boot_id` 判断），并提示重启期间可能出现一次系统
  异常重启（保护机制的预期表现）。

载荷 reclaim v2（`payload/o3p.c`）：
- 多轮 reclaim：`O3P_ROUNDS`（默认 32）、`O3P_ROUNDMS`（默认 80）、每轮 churn
  `O3P_CHURN_ROUND`（默认 1500）；默认引擎仍是 socketpair skb spray。
- 新增 pipe 引擎以覆盖整 8 KiB 页：`O3P_RECLAIM=1`、`O3P_PIPES=1024`（每轮每
  pipe 2 页）。伪造节点落在 skb 窗口之外时，载荷打印
  `BAD_OFFSET_REPAIR ... -> pipe coverage` 并自动切到 pipe 引擎，而不是直接 abort。
- **SAFE_ABORT 语义**：绝不 `release_task()` 一个其 timer 树引用未拥有页面的任务；
  打印 `SAFE_ABORT reason=... zombie=1 reboot_required=1`、写
  `/data/local/tmp/o3p_safe_abort`、抱着僵尸直到重启。`O3P_LEGACY_REAP=1` 仅用于
  调试、恢复旧的（不安全）行为；`QUEUE_EMPTY` 变体走安全重试（benign reap）。
- 修复 trace probe 生命周期，`free_slab` 统计不再失真；环境开关新增
  `O3P_RECLAIM`、`O3P_ROUNDS`、`O3P_PIPES`、`O3P_ROUNDMS`、
  `O3P_LEGACY_REAP`、`O3P_TRACE_RECLAIM`、`O3P_NO_ROTATE`、`O3P_CHURN_ROUND`。

实测（维护者在 `yingtian` / OS4.0.21 /
`6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` 上执行）：
- v2 载荷 10 次冷启动：**8/10 成功**，2 次 `SAFE_ABORT`（均为 `NO_RECLAIM`），
  未见 panic；attempts 平均 1.9（成功轮 2.12），最慢整轮 81 s（含固定 55 s 启动
  等待）。完整数据见 `docs/research/SUCCESS-RATE.md`。
- App 端到端：第 1 次冷启动 `SAFE_ABORT`（App 正确提示重启），第 2 次冷启动
  6 秒内 KernelSU 加载、SELinux Enforcing、SukiSU Nova 管理器显示
  `LKM / 自定义 / 越狱模式`、钩子 `Tracepoint Syscall Redirect`。

产物与发布：
- `release/o3root2-v3.3.7.4.apk`：14,415,444 B，sha256
  `6d36561d3c271838315a4019d7feaf6cb2383791215327a4331c40b0b68e31d0`，
  versionCode 33 / versionName `3.3.7.4`（2026-11-16）。
- payload `libo3p.so` 2,132,836 B，sha256
  `9f174f122d474bd133665805681dea451f6aaaacc45045d0aa1555e49d8364fd`；
  容器内 `o3p.bin` 94,112 B，sha256
  `fb296b0c16b7b5b5305d501183a05dc6aafbac296600adb0f2897642ce799ed1`；
  影子垫片 `assets/o3ksu_shadow.ko` 不变（19,288 B，sha256
  `1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50`）。
- 发布状态：v3.3.7.3 的 APK 已从 `release/` 移除，仅保留历史记录；v3.3.7.2 /
  v3.3.6 / v3.3.5 / v3.3 继续作为历史版本。
- O1 行为未变：影子模式仍只在两代精确内核上启用、只支持 tiann LKM，回退路径
  仍是 `O3P_NOKSU=1` + `@o3p_rootd`；本次没有新的 O1 真机验证。

未达标缺口与已知边界：
- 冷启动成功率 80%（8/10）仍低于 ≥90% 的目标；失败主因是“受害页从未归还
  buddy”，不是 spray 容量不足。变体对比测试仍在跑，若调整默认值只需再扫一遍数字。
- `SAFE_ABORT` **不等于**“失败永远安全”：若持有僵尸的载荷被杀（手动重启 / OOM），
  init 的 `wait4` 仍可能命中损坏的 timer 树而 panic。App 的“重启设备后重试”
  只是缓解，不能宣称失败无风险。

## v4.0.0.0（2026-11-17）—— 液氧配色新图标与 UI + 主版本号（身份/打包版本）

> 注：本文档开头的“当前发布件”说明可能仍停留在更早版本；本节记录最新发布件
> v4.0.0.0。

背景：v3.3.7.4 之后累计的行为面已达发布级——Oxygen Root 改名 / 设备行 / LogBox
三档过滤 / 日志分享 / 滚动修复、载荷 reclaim v2（多轮 reclaim、pipe 8 KiB 引擎、
`BAD_OFFSET_REPAIR`、`SAFE_ABORT` 僵尸契约、probe 生命周期修复）、SukiSU Nova
识别（tag 4 LKM、`com.sukisu.nova`、UAPI 6）与 10 次冷启动 8/10 实测。因此把版本
从 `3.3.7.4` / versionCode 33 跳到 `4.0.0.0` / versionCode 40000。这是**身份/
打包版本**：App 门禁与载荷字节和 v3.3.7.4 完全相同，没有新的利用链或内核改动。

App / UI：
- 新图标：液氧配色——近白霜色圆角底（`#FAFEFF`）+ 液氧渐变 O 环
  （`#CFEFFF → #7CC8F0`）+ 亮青蓝下标 2（`#2AA8E8`，单色层纯白）；各密度 mipmap（含圆形/单色
  图标）同步更新。
- 深色 UI：背景 `#060B12`、卡片 `#0C1620` / 边框 `#1C3040`、正文 `#E8F6FF`、次要
  `#8FB0C4`、设备行 `#6E93A8`、强调/按钮 `#3DB8FF`、成功 `#7BE0FF`、警告 `#FFC857`、
  错误 `#FF7A8E`、日志文字 `#C2E2F2` / 背景 `#08121B`。
- 浅色 UI：背景 `#F2FAFF`、卡片白 / 边框 `#D3E7F4`、正文 `#0A1B26`、强调 `#0B7FC4`、
  成功 `#0C86A8`、警告 `#B45309`、错误 `#C0392B`。
- 版本号：versionName `3.3.7.4` → `4.0.0.0`，versionCode 33 → 40000；App 显示名
  仍是 **Oxygen Root**，包名仍 `o3.st.root1`，可直接覆盖升级（数据保留）。
- 其余 App 行为（设备信息行、LogBox 三档过滤、导出日志分享面板、滚动修复、
  SAFE_ABORT 后“重启设备后重试”）与 v3.3.7.4 相同。

成功率冻结（SLUB 分析结论）：
- `docs/research/SUCCESS-RATE.md` 的 SLUB 分析显示 `posix_timers_cache` 为 order-1
  slab（384 B 对象、21 对象/2 页）；默认 `cpu_partial=52` / `min_partial=5` 下分配器
  会保留约 20% 空 victim slab 页，且这是吸收态（等 1–3 s 也不释放），与 2/10
  `SAFE_ABORT` 的比例吻合。
- 更长等待、更多轮数、多 CPU churn 与 churn 重构（`O3P_CHURN_ALLCPU`）均实测在
  噪声内或更差（配对 A/B：old 4/6 含 2 次 `SAFE_ABORT` vs churn 6/6，n=12 Fisher
  p≈0.46，不显著），因此**未采用任何代码改动**，成功率优化冻结在 v3.3.7.4 配置；
  churn 重构只留在研究笔记。v3.3.7.4 段里“变体对比测试仍在跑”的说法由此冻结。

静态兼容性结论：
- v4.0.0.0 的 App 门禁与 v3.3.7.4 完全一致、载荷字节相同 → 支持矩阵与风险面
  不变，v4 是“身份/打包”版本。
- `yingtian`（Xiaomi Pad 9 Pro Max，O3）：门禁要求内核精确
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`；OS4.0.16 / 4.0.19 /
  4.0.21 都是同一内核 blob（`sha256 cde87cd7…`），三者都支持，维护者在 4.0.21
  实测。
- `lhasa`（Xiaomi 18 Fold，OS4.0.26.0）：同一内核 blob（`cde87cd7…`）且版本串
  相同 → 门禁通过、静态偏移全部适用；未真机验证（口径不变）。
- O1（`dijun` / `jinghu` / `violin`）：只有两个已分析内核（legacy
  `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` 与 current
  `6.18.21-android17-5-g284297031c53-abogki553682993-4k`）启用影子模式，需要
  tiann 管理器，行为与 v3.3.7.3 / v3.3.7.4 相同；`jinghu` / OS4.0.5.0 有 1 次社区
  实测（2026-11-15），维护者未独立复验；其他 `6.18.21-android17…-4k` 在 O1 代号上
  进入 rootd-only“宽松”档（无 KernelSU、SELinux 可能仍 Permissive、偏移
  best-effort）——这是既有风险，不是 v4 回归。
- 其他设备（如 OS3 / 6.6 内核）被固件门禁拒绝。

产物与发布：
- `release/o3root2-v4.0.0.0.apk`：14,341,716 B，sha256
  `0068c417d69ca3cd752f1619b6ef185844501c00a28065bf782cc62d3a2bc939`，
  versionCode 40000 / versionName `4.0.0.0`（2026-11-17）。
- payload 与 v3.3.7.4 **逐字节相同**：`libo3p.so` 2,132,836 B，sha256
  `9f174f122d474bd133665805681dea451f6aaaacc45045d0aa1555e49d8364fd`；
  容器内 `o3p.bin` 94,112 B，sha256
  `fb296b0c16b7b5b5305d501183a05dc6aafbac296600adb0f2897642ce799ed1`；
  影子垫片 `assets/o3ksu_shadow.ko` 不变（19,288 B，sha256
  `1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50`）。
- 发布状态：v3.3.7.4 APK 已从 `release/` 移除，仅保留历史数据与 git tag；
  v3.3.7.3 及更早已移除。`release/` 现留 v4.0.0.0、v3.3.6、v3.3.5 与 v3.3。
- O1 行为未变（载荷与 v3.3.7.4 相同）：影子模式仍只在两代精确内核上启用、
  只支持 tiann LKM，回退路径仍是 `O3P_NOKSU=1` + `@o3p_rootd`；v4.0.0.0 没有新的
  O1 真机验证。

验证缺口与已知边界：
- v4.0.0.0 没有新的真机验证，沿用 v3.3.7.4 的 10 次冷启动 8/10 与 App 端到端
  记录（维护者在 `yingtian` / OS4.0.21 上执行）；载荷相同，因此这些记录仍适用。
- 冷启动成功率 80%（8/10）未达 ≥90% 目标；根因是受害页从未归还 buddy（分配器
  保留约 20% 空 victim slab 页），已按 SLUB 分析冻结，不再通过调参追逐。
- `SAFE_ABORT` **不等于**“失败永远安全”：若持有僵尸的载荷被杀（手动重启 / OOM /
  force-stop），僵尸被 reparent 给 init，init 的 `wait4` 仍可能命中损坏的 timer 树
  而 panic（2026-11-16 22:22 的 `PID 1 Comm: init`、`rb_next` panic 即此类）。App
  的“重启设备后重试”只是缓解，**不得宣称中止无风险**。
- O1 证据口径不变：`jinghu` / OS4.0.5.0 社区实测一次（2026-11-15），维护者未独立
  复验；`lhasa` 未真机验证。不要把它们描述成维护者验证或广泛验证。

## v4.1.0（2026-11-17）—— O1 内核模块模式 + 自定义 .ko + status companion v4

> 注：本文档开头的“当前发布件”说明可能仍停留在更早版本；本节记录最新发布件
> v4.1.0。

背景：v4.0.1（2026-11-17，`release/o3root2-v4.0.1.apk`，14,444,181 B，sha256
`fc1295996f0219096e90eadeb57f44d3bc81b4e3e4a1dca16e5e74d11244cc1e`，
versionCode 40001 / `4.0.1`）先把 status-only companion（`assets/o3selhide.ko`
211,440 B，sha256 `3dcbe41b…`）装进 APK：App 暂存到
`/data/local/tmp/o3selhide.ko`，载荷在取得 root 后、KernelSU 之前
`finit_module`（默认 `min_uid=10000`）。v4.1.0 在此基础上把 O1 影子模式扩展出
**内核模块模式**与**自定义 `.ko`**，并把 companion 升级到 v4。

App / UI：
- O1 影子模式新增“O1 内核模块模式”行：**传统**（默认，tiann LKM + 影子表，即
  v3.3.7.2 设计）与**自适应**（实验性：载荷按已装管理器自动选 tiann /
  KernelSU-Next / SukiSU Ultra / SukiSU Nova）。切换到自适应需先看警告对话框并
  勾选确认；选择持久化在 SharedPreferences `o3root` 的 `o1_adaptive`，重启后保留。
- O1 自定义 `.ko`：影子模式下选择 `.ko` 后先跑新增的 `O1LkmValidator`（ELF64 /
  AArch64 `ET_REL`、`.modinfo name=kernelsu`、五个必需定义符号
  `ksu_syscall_dispatcher` / `ksu_dispatcher_nr` / `ksu_install_fd` /
  `ksu_sys_enter_handler` / `ksu_patch_text`、到 `setenforce` 与
  `tracepoint_probe_register_prio` 的 `R_AARCH64_CALL26`、`ksu_install_fd` 魔数
  `0x6fbb3035`、同系列 vermagic），结果分**通过 / 警告 / 不通过**；不通过时仍可
  “仍然尝试”（运行时失败会卸载 LKM 并回退）。`PayloadRunner` 不再把 fork 硬编码
  成 `tiann`。
- 版本号：versionName `4.0.1` → `4.1.0`，versionCode 40001 → 40100；App 显示名
  仍是 **Oxygen Root**，包名仍 `o3.st.root1`，可直接覆盖升级（数据保留）。

内核 / 载荷：
- status companion v4（`payload/companion/o3selhide.c`，`assets/o3selhide.ko`
  222,256 B，sha256 `e0413879dc4b8e385cb35f9cc691fbd3ee22bf8ab997336fca1de197e38c8561`）：
  在 v4.0.1 的 `sel_open_handle_status` kretprobe 伪造 status 页之外，新增
  `hide_self`（用 `kobject_del` + `list_del_init` 把自身从 `/proc/modules` 与
  `/sys/module` 隐藏）与 `filter_ksu`（kprobe 重定向
  `selinux_transaction_write` 的 write-op 调用；对 App uid ≥ 10000 且 buffer 含
  `"ksu"` 的 `context` / `access` 写入返回 `EINVAL`）。必须在 KernelSU **之前**
  加载；在官方 KernelSU LKM 下同样生效。
- 载荷重新构建但利用链不变：`libo3p.so` 2,134,284 B，sha256
  `4af538d92e4b986ee44819e3dc3a9c78951d388693db0b7a77b226425a1f6a08`；容器内
  `o3p.bin` 95,560 B，sha256
  `d565ac118d9cd7094acb35dd1e6eb7deda3114e78cda191b726314922b5fe328`。reclaim
  v2 与 `SAFE_ABORT` 配置保持冻结；影子垫片 `assets/o3ksu_shadow.ko` 不变
  （19,288 B，sha256 `1acab527…`）。

实测（维护者 yingtian / OS4.0.21）：
- 春秋 Native check-Eros 检测项 **8 → 6**：“设备取得ROOT权限/异常模块”与
  “检测 SELinux Policy 时发现可疑问题”两项消失，`o3selhide` 不出现在
  `/proc/modules` 与 `/sys/module`。
- 剩余 6 项与本项目无关：USB 调试、`mount_path` 掩码、Download/advanced、MT2、
  风险应用、`Found property=persist.logd.size` 非空（用户手动在开发者选项开启）。
- 冷启动口径不变：v4.0.1 在 yingtian / OS4.0.21 重复 10 次冷启动仍为 **8/10**
  （维护者实测）；v4.1.0 只改 companion 暂存与 fork 选择，reclaim 未动，该数据
  继续沿用。

产物与发布：
- `release/o3root2-v4.1.0.apk`：14,456,469 B，sha256
  `b21f0fa902190950fd2ce4a3d813833f71fe23678b75b786b03813c8f976f409`，
  versionCode 40100 / versionName `4.1.0`（2026-11-17）。
- `release/` 现留 v4.1.0、v4.0.1、v4.0.0.0、v3.3.6、v3.3.5 与 v3.3；v3.3.7.4 /
  v3.3.7.3 已移除，仅保留历史记录与 git tag。

静态兼容性结论：
- v4.1.0 的 App 门禁与 v4.0.1 / v4.0.0.0 / v3.3.7.4 相同；`yingtian` 三个 OS 版本
  （4.0.16 / 4.0.19 / 4.0.21）仍是同一内核 blob（`cde87cd7…`），`lhasa` 同一 blob
  但未真机验证；其他设备仍被门禁拒绝。
- O1：只有两个已分析内核启用影子模式，默认仍是传统（tiann）模式；自适应与自定义
  `.ko` 未在 O1 真机上验证；`jinghu` / OS4.0.5.0 只有 1 次社区实测（2026-11-15），
  维护者未独立复验。

已知限制：
- O1 自适应模式与 O1 自定义 `.ko` 尚未经 O1 真机验证（默认仍传统）。
- `context` / `access` 过滤只针对含 `"ksu"` 的写入且仅 App uid ≥ 10000。
- status 隐藏仍限 status 层面（`hide_self` 只是让模块从内核模块列表消失，不做更
  深的反检测）。
- `SAFE_ABORT` 仍非绝对安全。
- O1 行为与 v4.0.1 相同（tiann 方案保留）。
