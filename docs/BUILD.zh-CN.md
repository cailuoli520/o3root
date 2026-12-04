# 构建（中文版）

> 英文原版：[`BUILD.md`](BUILD.md)。若两者不一致，以英文版为准并同步本文件。

本项目**不用** Gradle。全部是 `javac` + Android SDK build-tools + NDK，用 shell
脚本驱动，便于检查与修改产物。

> **自动化贡献者：** 先读 [`AGENTS.md`](../AGENTS.md)（不变量与构建陷阱），提交
> 前运行 `bash scripts/verify.sh`。配置好下面的环境后，verify 还会重建 payload 与
> APK，并比对 hash/版本。

## 前提

| 组件 | 已验证 | 备注 |
|---|---|---|
| JDK | 17 / 21 / 27 | `javac`、`keytool`；App 目标为 Java 17 |
| Python | 3.10+ | 仅 `relink_ksu.py` / `mksymtab.py` 需要 `pyelftools` |
| Android SDK build-tools | r34 | `aapt2`、`d8`、`zipalign`、`apksigner` |
| `android.jar` | platform 34（ext12） | App 的编译 SDK |
| Android NDK | r26+（r28c 已验证） | 仅用于构建 native payload |
| Shizuku jars | 13.1.5 | `dev.rikka.shizuku:{api,provider,aidl,shared}` |
| 操作系统 | Linux / macOS / Windows | Windows 用 Git Bash；脚本自动选 `.exe` |

## 1. 工具链

```bash
bash scripts/fetch-toolchain.sh          # 下载到 .toolchain/
```

它会拉取：

- `android.jar`（来自 Google 的 `platform-34-ext12_r01.zip`）
- 当前系统对应的 `build-tools_r34`
- Maven Central 上的 Shizuku 13.1.5 `api`、`provider`、`aidl`、`shared` AAR
- `pyelftools` 到 `.toolchain/pylib`

离线时，把同样的文件手动放进 `.toolchain/` 即可 —— 具体命名见
`scripts/fetch-toolchain.sh`。

## 2. 环境

```bash
cp scripts/env.example.sh env.sh
$EDITOR env.sh
. ./env.sh
```

示例文件对每个变量都有说明。关键项：

```sh
ANDROID_JAR=.../android.jar
BUILD_TOOLS=.../build-tools/34.0.0
SHIZUKU_JARS=.../shizuku          # 含四个 *-classes.jar 的目录
NDK_CC=.../aarch64-linux-android35-clang      # Windows 下或带 .cmd
KEYSTORE=.../release.p12
KS_PASS=...
KEY_ALIAS=...
KEY_PASS=...
PAYLOAD=.../payload/build/libo3p.so           # 默认即此
```

## 3. Payload

```bash
bash payload/build-payload.sh
# build/o3p.bin      97,152 B（载荷；sha256 00cea326…）
# build/libo3p.so    载荷 + 四个 LKM（blob v2 trailer，2,135,876 B）
#                    （companion 与 wacom 链资产不在此容器内，见 §3.6 / §3.7）
```

`build-payload.sh` 只需要 `NDK_CC`。KernelSU LKM 位于
`payload/lkm/lkm-aarch64-android17-6.18_kernelsu.ko`；默认输出与
`release/o3root2-v4.2.0.apk` 里的参考构建一致（`libo3p.so` 2,135,876 B，
`sha256 59b396a8…`；`o3p.bin` 97,152 B，`sha256 00cea326…`）；v4.1.1 / v4.1.2
的参考构建是 2,134,284 B / `4af538d9…` 与 95,560 B / `d565ac11…`。自 v4.0.1 起
载荷外层增加 companion 暂存（`O3P_COMPANION_KO` / `O3P_COMPANION_PARAM`）与 O1
fork 选择（不再硬编码 tiann），但**不包含** companion 模块本身——`o3selhide.ko`
作为 APK 资产单独打包（见 §3.6）。v4.2.0 的载荷再增加可选 `wacom_chain()`
（`O3P_ROOT_CHAIN=wacom`；未开启时默认链逻辑与 v4.1.2 完全相同），wacom 的
`o3w` / `fixcred.ko` / `fsfix.ko` / `ksu_relink` 同样不进容器，由 APK 资产单独
打包（见 §3.7）。v4.0.0.0 与 v3.3.7.4 的载荷逐字节相同
（2,132,836 B / 94,112 B，属历史值）。v3.3.7.4 的 payload 变化是普通路径的
reclaim v2（多轮回收 + pipe 引擎 + `SAFE_ABORT`）；
v3.3.7.3 的 `libo3p.so` 2,128,828 B / `sha256 ef581602…`、`o3p.bin` 90,104 B，
v3.3.7.2 的 `libo3p.so` 1,508,628 B / `sha256 7dbef710…`、`o3p.bin` 89,912 B，
v3.3.6 的 1,496,860 B / `sha256 36a56153…` / 78,144 B，以及 v3.3.5 的 1,496,668 B /
`sha256 fef5e065…` 都仅作为历史参考。v3.3（`sha256 c98a9ced…`）与 v3.2（旧载荷
`e479e539…`）保留在 git 历史 tag `v3.3` / `v3.2`。

内置 LKM 集合（`payload/mk_payload.py` 的 `LKM_SET`）现有四种：tag 1 tiann
KernelSU v3.3.1（375,328 B）、tag 2 KernelSU-Next v3.4.2（473,552 B）、tag 3
旧 SukiSU-Ultra v4.2.1-r2（569,752 B，旧管理器专用、冻结）、tag 4
**SukiSU-Nova v3.0.0**（619,984 B，`sha256 823a82a7…`，文件
`payload/lkm/sukisu-nova-aarch64-android17-6.18.ko`）。Nova 管理器包名
`com.sukisu.nova`、内核 UAPI 6，与旧 Ultra LKM（UAPI 5）互不兼容；
`tools/check_lkm_updates.py` 已改为跟踪 SukiSU-Nova 上游，旧 Ultra 有意冻结。
Nova LKM 只有静态兼容性检查，**未真机验证**。

## 3.5 O1 影子垫片（`o3ksu_shadow.ko`）

O1 影子模式需要内核模块垫片。仓库提交了参考产物
`payload/shadow/o3ksu_shadow.ko`（19,288 B，`sha256 1acab527…`），可以用 DDK 的
`android17-6.18` 内核树重建：

```bash
make -C /path/to/ddk/kdir/android17-6.18 M="$PWD/payload/shadow" \\
     ARCH=arm64 LLVM=1 LLVM_IAS=1 CC=clang modules
# -> payload/shadow/o3ksu_shadow.ko（19,288 B，sha256 1acab527…）
```

`app/build.sh` 默认 `SHADOW=1`，会要求该文件存在并复制到
`build/assets/o3ksu_shadow.ko`；也可用 `SHADOW_KO=...` 指定别的垫片。`SHADOW=0`
构建不带该资产的 App：两代已分析 O1 内核上会记录垫片资产缺失并回退到
skip-KSU rootd 路径。垫片是 GPL-2.0 原创代码，配置结构 magic `0x4f335348`
（"O3SH"，version 3，469 项 `sys_call_table`），由载荷在运行时回填符号地址。

## 3.6 status companion（`o3selhide.ko`）

v4.0.1 起发布 APK 还带一个 GPL-2.0 的 status companion；v4.1.0 的 v4 版本增加
`hide_self` 与 `filter_ksu`，v4.1.1 再增加对 `/sys/fs/selinux/access` 响应中
`seqno` 的改写（app uid ≥ 10000 时改回干净启动值 1）。v4.3.2 公开发布包的参考产物是
`payload/companion/o3selhide.ko`（256,344 B，`sha256 a3989ffc…`），带 `enable_lsp`
加载期门控（默认 0）与 system_server/self 单 bit execmem 修正；wacom 链的 `o3w`
保持 34,056 B / `feca62b7…`，并从 v4.3.1 起把 `O3P_COMPANION_PARAM` 传给
`ksu_relink`。上一公开版 v4.2.1 仍带 v9（237,752 B / `d6ea2d72…`），v4.1.1 为
224,496 B / `4c6eb682…`；v4.3.0 / v4.3.1 是历史内部构建，未进 `release/`。可以用同一个 DDK 内核树重建：

```bash
make -C payload/companion KDIR=/path/to/ddk/kdir/android17-6.18 \
     ARCH=arm64 LLVM=1 LLVM_IAS=1 CC=clang
# -> payload/companion/o3selhide.ko（v4.3.2 公开发布 256,344 B，sha256 a3989ffc…）
# 注意：直接在本目录跑 make 即可；本 Makefile 只有 all 目标，显式 `make modules` 会报无规则。
```

`app/build.sh` 默认要求该文件存在（也可用 `COMPANION_KO=...` 指定），并把它复制到
`build/assets/o3selhide.ko`；App 运行时读出该资产、经 stdin 推到设备
`/data/local/tmp/o3selhide.ko`（chmod 644），载荷在取得 root 后、加载 KernelSU
**之前**用 `finit_module` 加载（默认参数 `hide_self=1 filter_ksu=1
min_uid=10000 enable_lsp=0`）。它**不在** `libo3p.so` 容器里，也不参与提权；改动其源码后必须
重新提交 `.ko`，否则 APK 资产与 `payload/companion/` 会不一致。v4.0.1 的
status-only 版是 211,440 B（历史值）。

你也可以直接在设备上（root/shell）运行载荷：

```sh
adb push build/libo3p.so /data/local/tmp/o3p.bin
adb shell 'chmod 755 /data/local/tmp/o3p.bin && /data/local/tmp/o3p.bin 10000 14000 300 1 6 1 8000 800'
```

参数：`NFILL g_pairs g_delay g_mode g_att g_reps g_churn g_chwait`（上面的默认值
即已验证配置；`g_att` 是 UAF 尝试次数）。

v3.3.7.4 起（v4.1.0 沿用）页回收默认按多轮执行：`O3P_ROUNDS`（默认 32 轮）、`O3P_ROUNDMS`
（默认 80 ms 轮间等待）、`O3P_CHURN_ROUND`（默认 1500 次 churn/轮）；pipe 引擎
用 `O3P_RECLAIM=1` 与 `O3P_PIPES=1024`（每 pipe 每轮 2 页）启用，伪造节点落在
skb 窗口外时打印 `BAD_OFFSET_REPAIR … -> pipe coverage` 并自动切换。仍无法确认
受害页归属时载荷打印 `SAFE_ABORT reason=… zombie=1 reboot_required=1`、写
`/data/local/tmp/o3p_safe_abort`、抱僵尸直到重启；`O3P_LEGACY_REAP=1` 仅调试用。

## 3.7 可选 wacom 链资产（v4.2.0，实验性）

v4.2.0 起发布 APK 还带一条默认关闭的 wacom UAF 链所需资产。`app/build.sh` 在
`payload/o3w/prebuilt/` 存在时把它们复制进 `build/assets/` 并打印
`wacom chain assets: <dir>`（可用 `WACOM_PRE=...` 指向别的目录）：

| 资产 | 大小 | sha256 | 来源 |
|---|---|---|---|
| `o3w` | 34,056 B | `feca62b7…` | `payload/o3w/o3w.c`（GPL-2.0），用 payload 的 NDK 交叉编译器构建 |
| `fixcred.ko` | 192,960 B | `f4f34e530975a94a440625107b555de014be7e324301d0b9a610f0b11799cfc9` | 自研内核模块：在内核上下文把当前进程的 `cred` / `real_cred` 修到一致 |
| `fsfix.ko` | 189,280 B | `d4f618a1fec0a575e6768bbe57a3e54efcd88adb1ddffc7474c2f77ede25e6a8` | 自研内核模块：还原本链临时改写的 `file_systems` 全局 |
| `ksu_relink` | 11,768 B | `5e1dffc0aa4e5f3c0241ae31f865cc05235a4af692cbd0bf70231661fd4fd0fe` | 自研 ELF 重链接 + `finit_module` 工具 |

构建与更新时：

- `o3w.c` 的符号与偏移是按 `yingtian` 的
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k` 写死的（符号表、
  UHID `input_buf` / `waitq` 偏移、`task_struct` 字段偏移等）；换内核必须重新
  推导，步骤见 `docs/ARCHITECTURE.zh-CN.md` 的“移植到其它内核”。
- `fixcred.ko` / `fsfix.ko` 是内核模块，必须用与目标内核一致的 DDK/clang 与
  vermagic 构建；`ksu_relink` 的调用形式是
  `ksu_relink <ko-in> <ko-out> [module-args...]`，在设备上按运行时 kallsyms 重链接
  后再 `finit_module`（`fsfix.ko` 需要 `fs_addr=… sysfs_addr=…` 参数）。
- 四个资产必须与 APK `assets/` 内文件逐字节一致；`payload/o3w/prebuilt/` 随仓库
  提交，`payload/o3w/build/` 是本地构建目录（已 `.gitignore`）。参考 APK 内四个
  资产的哈希见“可复现性”。
- 删除 `payload/o3w/prebuilt/` 可以构建不带 wacom 资产的 APK（App 会显示
  “资产缺失，不可用”并禁用开关）；发布 APK 应带齐全四个资产。
- 该链仍属实验特性：只在 `yingtian` 上做过一次 App E2E 验证；`lhasa`/O1 未适配。

## 4. App

```bash
bash app/build.sh
# build/o3root2.apk
```

它会编译 Java 源码、dex、链接资源（含 `assets/ksu-manager.apk`、
`assets/o3ksu_shadow.ko` 与 `assets/o3selhide.ko`；v4.2.0 起若
`payload/o3w/prebuilt/` 存在，还包括 wacom 链的 `assets/o3w`、`fixcred.ko`、
`fsfix.ko`、`ksu_relink`）、把 payload 打成
`lib/arm64-v8a/libo3p.so`，再做 zipalign 与签名。`SHADOW=1`（默认）要求影子垫片
存在并打进 APK；`app/build.sh` 默认还要求 companion `o3selhide.ko` 存在并打进
`assets/`（`COMPANION_KO=...` 可覆盖）。`SHADOW=0` 用于构建不带垫片、只能走 O1
rootd 回退的变体（见 §3.5）；companion 资产没有关闭开关。wacom 资产由
`WACOM_PRE` 目录是否存在决定（缺省 `payload/o3w/prebuilt/`），缺失时 App 的
“实验性 Wacom 内核链”开关显示不可用。

还没有 keystore 时：

```bash
keytool -genkeypair -keystore release.p12 -storetype PKCS12 \
  -alias o3root -keyalg RSA -keysize 4096 -validity 3650 \
  -storepass 'change-me' -keypass 'change-me' -dname 'CN=O3 Root'
```

## 5. 安装与运行

1. 设备：开启开发者选项 → USB 调试；安装 **Shizuku**（或 ShizukuX），并以
   **shell 模式**启动（无线调试或 ADB）。验证 server：
   `ps -A -o UID,LABEL,ARGS | grep shizuku_plus_server` → `2000 u:r:shell:s0`。
2. 安装 APK。MIUI 有时会拒绝：`INSTALL_FAILED_USER_RESTRICTED`。要么在开发者
   选项里允许“USB 安装”，要么在已 root 的设备上
   `pm install -r -d /data/local/tmp/o3root2.apk`。
3. 打开 App。它会显示 Shizuku / SELinux / KernelSU 状态，并做固件门禁（内核
   release 字符串 + `yingtian`/`lhasa` fingerprint）。按提示授予 Shizuku 权限。
4. 点 **Continue to UID 0** 等待。成功会打印 `★ UIDNOW uid=0`、
   `KSU_INSMOD_OUT:[rc=0]`、`★ KSU_MODULE LIVE`，然后打开 KernelSU 管理器。
   O1 上视路径而定：两代已分析内核走 **影子模式**，打印
   `KSU_TP_NOP n=1 off=0x…` → `KSU_MODULE LIVE` → `O3SHADOW_PREP got=6` →
   `O3SHADOW_SYM got=5` → `O3SHADOW_LOAD rc=0`，随后自动打开管理器，SELinux
   **Enforcing**；加载 KernelSU 之前还有 companion 行
   `COMPANION load rc=0 errno=0 param=min_uid=10000`。宽松内核 / 垫片失败 /
   传统模式下非 tiann 管理器则回退到 skip-KSU 路径，
   成功标志是 `★ UIDNOW uid=0` 加上 `@o3p_rootd` 行，SELinux **Permissive**、
   无管理器。v4.0.1–v4.2.0 的 O1 流程相同（默认传统模式），继续沿用 v3.3.6 的
   两代 `selinux_state` 常量选择（旧代 OS4.0.0.x 与新代 OS4.0.5.0 / 4.0.6.0，
   按内核 release 字符串选择），并在 v4.1.0 新增 O1 内核模块模式（传统/自适应）与
   经 `O1LkmValidator` 的自定义 `.ko`。**新代 OTA 上 v3.3.5 及更早版本会失败**，
   v3.3.6 修好常量但没有影子模式——要在 O1 上用 KernelSU 请用 v3.3.7.2 起
   （当前 v4.2.0）。v4.0.1–v4.2.0 的 O1 流程相同（默认传统模式；v4.1.2 只修
   自定义 `.ko` 选择守卫与管理器配对，v4.2.0 的 wacom 链不适用于 O1）。详见
   `docs/TESTING_O1.zh-CN.md`。

   v4.2.0 起（仅 O3 profile）App 多一个**实验性 Wacom 内核链**开关，默认关闭；
   开启前会弹警告确认框，开启后点 Continue 走 wacom 链。成功时日志应出现
   `WACOM staging … tag=…`、`pre panic_on_oops=0`、`verify cred=… uid=0`、
   `FS_RESTORE OK`、`COMPANION_MODULE_LIVE=1`、`KSU_MODULE_LIVE=1`、
   `WACOM_CHAIN rc=0` 与 `WACOM_KSU_LIVE=1`（App 用后两行判定 root/管理器）；
   终态与默认链相同（KSU 已加载、SELinux 回到 Enforcing、设备未重启）。O1
   profile 下该开关隐藏。
5. 如果没装内置 KernelSU 管理器，按钮会变成 **安装 KernelSU 管理器**，点击安装
   内置 APK（需要确认系统安装器提示）。O1 影子模式在 v4.1.0–v4.2.0 默认走**传统**模式：
   只支持 tiann 分支管理器，检测到 KernelSU-Next 或 SukiSU（Ultra / Nova）时会
   提示并阻止影子模式；切到**自适应**（实验性，需警告 + 勾选确认）后按已装管理器
   选择 tiann / KernelSU-Next / SukiSU-Ultra / SukiSU-Nova。自定义 `.ko` 在影子
   模式下需先通过 `O1LkmValidator`（通过 / 警告 / 不通过，不通过可“仍然尝试”）。
   v4.1.0–v4.2.0 的普通（非 O1）路径仍把内置 LKM 集合保持为四种（与 v3.3.7.4 相同）：KernelSU /
   KernelSU-Next / 旧 SukiSU Ultra / 新 SukiSU Nova，按已装管理器选择——
   两个 SukiSU 管理器同时安装时优先 Nova，旧 Ultra LKM 与新 Nova 管理器
   互不兼容，必须配对。

## 验证

```sh
adb shell 'grep kernelsu /proc/modules; getenforce; id'
# kernelsu 192512 1 - Live 0x0000000000000000 (O)
# Enforcing                 （v3；旧路径 O3P_SELDIRTY=1 会停在 Permissive）
# uid=0(root) ... context=u:r:ksu:s0   （仅当 KSU 授权 shell root 后）
adb shell 'grep o3selhide /proc/modules || echo absent'
# absent                    （v4.1.0 起 companion 的 hide_self；/sys/module/o3selhide 也不应出现）
```

用 v4.2.0 的可选 wacom 链时，还要确认全局 `file_systems` 已还原：
`adb shell 'head -1 /proc/filesystems'` 应以 `nodev` 开头、后面是 `sysfs`，
日志里应有 `FS_RESTORE OK`；异常时保留 `/data/local/tmp/o3w/o3w.log` 并重启设备。
wacom 链成功后 `/data/local/tmp/o3w/` 会留下 `o3w.log`、`o3w_proof.txt`、
`ksu.ko`、`*_re.ko` 等文件，清理方式见 `docs/SECURITY.zh-CN.md`。

App 的 LogBox 会显示载荷每个阶段；用 **导出日志**（v3.3.7.4 起拉起系统分享
面板，v4.1.0–v4.2.0 沿用；经只读 ContentProvider 分享文件）保存日志，文件仍在
`Android/data/o3.st.root1/files/o3root-log-*.log`。

## 排错

| 现象 | 处理 |
|---|---|
| `固件门禁未通过` | 内核/fingerprint 不匹配 —— 见 `docs/ARCHITECTURE.md` 的 kernel profile |
| 新代 O1（OS4.0.5.0 / 4.0.6.0）上失败 | v3.3.5 及更早只带旧 `selinux_state` 常量，旧地址落在 `selinux_avc` 内 —— 换用 v4.2.0（或 v4.1.2 / v4.1.1 / v4.1.0 / v4.0.1 / v3.3.7.4；仅修常量用 v3.3.6），并确认日志里 `base=0xffffffc082959630`、`SELWRITE target=0x…959629` |
| `O3SHADOW_ROLLBACK` | 垫片加载/上报失败，KernelSU 已被自动卸载；本次按 rootd 回退判定，看前面的 `O3SHADOW_PREP/SYM/LOAD` 与 `/data/local/tmp/o3shadow_report.txt` |
| O1 两代精确内核上未启用影子模式 | 检查 APK 是否带 `assets/o3ksu_shadow.ko`（`SHADOW=0` 构建不带）；确认是 tiann 管理器、日志有 `固件门禁通过（O1 影子模式：…）` |
| `KSU_TP_NOP … pattern_not_found` | 内置 tiann LKM 与预期构建不一致，影子模式不可用，会回退；核对 LKM/APK 产物 |
| `SAFE_ABORT … reboot_required=1` | v3.3.7.4 起（v4.1.0–v4.2.0 沿用）的保护行为：载荷安全中止并抱着僵尸等重启：按 App 提示重启设备后再试，重启前禁止重跑；重启期间可能有一次异常重启，属保护机制的预期表现 |
| 反复 `VERDICT NO_RECLAIM` | 竞态是概率性的；再点 Continue（或重启），通常 1–6 次内成功 |
| 加载 KernelSU 后断网 | SELinux 被切回 Enforcing 且 `policycap` 被污染 —— 点恢复按钮（`su -c setenforce 0`）或重启 |
| Shizuku 变成 root 模式而非 shell | 在没有 `su` 的设备上以 adb/无线调试模式启动 Shizuku；root 模式会被链路拒绝 |
| `INSTALL_FAILED_USER_RESTRICTED` | 允许 USB 安装，或用 root `pm install` |
| `KSU_CODEPATCH … -2` | 没找到 `setenforce` 重定位（唯一扫描也失败）—— 核对 LKM/构建 |
| `O1 自定义模块验证: 不通过` | `O1LkmValidator` 拒绝该 `.ko`（ELF/modinfo/符号/`CALL26`/魔数/vermagic 之一不满足）；换模块，或仅在你明确知道风险时点“仍然尝试” |
| `COMPANION load rc≠0` | companion 未加载成功（资产缺失/资产与 `payload/companion` 不一致/加载顺序在 KSU 之后）；重装 APK 或确认 `assets/o3selhide.ko` 存在 |
| `WACOM_CHAIN rc≠0` / 日志没有 `WACOM_KSU_LIVE=1` | wacom 链失败：看 `/data/local/tmp/o3w/o3w.log`（`KASLR slide leak failed` / `task not found` / `FS_RESTORE FAIL`）；确认四个资产与 APK 内一致、内核是 `yingtian` 6.18.21；重启后再试 |
| `WACOM bin missing` / `WACOM ksu write err=` | wacom 资产未推到 `/data/local/tmp/o3w/`（空间/权限）或 APK 缺资产；重装带完整资产的 APK |
| `FS_RESTORE FAIL` | `fsfix.ko` 未能还原 `file_systems`；链会停止后续加载。保留 `o3w.log`、重启设备，并把日志反馈给维护者 |
| O1 自适应模式下管理器/模块不匹配 | 自适应只是按已装管理器选 fork，所选 fork 未必满足影子表契约，日志会走 `O3SHADOW_ROLLBACK` 回退；切回传统模式或改用配对的管理器 |

## 可复现性

参考构建（v4.3.2 公开发布，`release/o3root2-v4.3.2.apk`）：

- APK `14,673,800` 字节
- `sha256 ec852e3872e6c995f1b161e1c04e0d13888d3f1e00f4fde2285afa56f3066538`
- versionCode 40302 / versionName `4.3.2`，包名 `o3.st.root1`；使用与 v4.2.1 相同的
  官方签名证书（CN=Ennea O3V2 Patched，证书 SHA-256
  `454260ca9c4d6b5b5b457acff29344c29f4ca559c594860347e861c6f1c09953`），可直接
  覆盖安装；`release/SHA256SUMS.txt` 已收录。
- companion `assets/o3selhide.ko`（也即 `payload/companion/o3selhide.ko`）
  `256,344` 字节，`sha256
  a3989ffcc8b11cca60c6c26d066bef59d0189f8448d5f47b63df49532b43ff40`；wacom 链的
  `assets/o3w` 为 `34,056` 字节，`sha256
  feca62b745524d00a7b6161c5e4303e23a6680355862325cf3062b0cdcf806a2`。APK 内的
  载荷、影子垫片与四种 LKM 容器与 v4.2.1 逐字节相同。
- 验证边界：单台 `yingtian`、单次冷启动 + wacom + LSPosed 软重启；Duck Build 1159
  为 2 DANGER（Dangerous Apps、TEE）/ 2 WARNING / 20 READY，SELinux 与 LSPosed
  CLEAR，`system_server/self execmem` 与 `apk_data execute` 均 DENIED/DENIED，
  DirtySepolicy compatibility=OK、Invalid=0；春秋 Native check-Eros 4.6.4 只剩
  USB 调试 warning，原 `dsp_bypass system_server/self scrubbed verdict` 未再出现；
  Maple 现场观察 335/335。TEE 与 Dangerous Apps 属第三方/设备判定，不能宣称检测器
  整体 CLEAN。

上一公开版 v4.2.1（`release/o3root2-v4.2.1.apk`，`14,665,608` 字节，`sha256
3ddfe6e10778d0b3f4637f5c9df37b0d7605bc8c5d64aeb3c8c5a6eca150b4fa`，versionCode
40210）是 companion-only 的 v9 修补（companion `237,752` 字节 /
`d6ea2d72…`），载荷、影子垫片与 wacom 资产与 v4.2.0 相同。

上一参考构建（v4.2.0，`release/o3root2-v4.2.0.apk`）：

- APK `14,661,512` 字节
- `sha256 a7e9746acd94303e4c98bfa8d6e87630247f0140db8e0b2b66e0b0fa2d5e3f85`
- versionCode 40200 / versionName `4.2.0`（2026-11-25；显示名 **Oxygen Root**，
  包名仍 `o3.st.root1`，可覆盖升级；图标与 UI 与 v4.0.0.0 相同）
- payload：`libo3p.so` `2,135,876` 字节（四种 LKM + O1 影子表加载器 + reclaim v2 +
  companion 暂存 / fork 选择 + 可选 `wacom_chain()`），
  `sha256 59b396a86f69058486d9b3b6ce4d77cf1e4f4adeabbfd4d8895fba7cffbac5cd`；
  容器内 `o3p.bin` 97,152 字节，`sha256
  00cea326195635c3b7fc304134e9b4e7c80ce2da95b5123c7f4cc0a70ca02e05`
- APK 资产 `assets/o3ksu_shadow.ko` `19,288` 字节，
  `sha256 1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50`
  （未变）
- APK 资产 `assets/o3selhide.ko`（companion，v4.1.1 起）`224,496` 字节，
  `sha256 4c6eb682ca93efa851c7555b5066cb446b97c3fdb3d525e0709ec1fe7b0be213`
  （未变）
- APK 资产 wacom 链（v4.2.0 新增）：
  `assets/o3w` `34,416` 字节 /
  `sha256 5aeaa02b379c013c0a27de10bdc8a9916c593af79a4161250e3df4aeeb720b42`；
  `assets/fixcred.ko` `192,960` 字节 /
  `sha256 f4f34e530975a94a440625107b555de014be7e324301d0b9a610f0b11799cfc9`；
  `assets/fsfix.ko` `189,280` 字节 /
  `sha256 d4f618a1fec0a575e6768bbe57a3e54efcd88adb1ddffc7474c2f77ede25e6a8`；
  `assets/ksu_relink` `11,768` 字节 /
  `sha256 5e1dffc0aa4e5f3c0241ae31f865cc05235a4af692cbd0bf70231661fd4fd0fe`

上一版 v4.1.2（`release/o3root2-v4.1.2.apk`，`14,456,469` B，`sha256
5b6db51f73cfcd49e8f943731c674e87a20dc4eb53bd43e936017706943a62b8`，versionCode
40102；O1 自定义 `.ko` 选择守卫与管理器配对修复）：载荷、companion 与垫片与
v4.1.1 相同（`libo3p.so` 2,134,284 B / `4af538d9…`、`o3p.bin` 95,560 B /
`d565ac11…`、companion 224,496 B / `4c6eb682…`），没有 wacom 资产。

上上版 v4.1.1（`release/o3root2-v4.1.1.apk`，`14,456,469` B，`sha256
8abf0f26a02902a4d7ef5be4b6eccbb07680690d88f60db9c13aa440f92a465b`，versionCode
40101；companion access seqno 修复）：载荷与 v4.1.0 相同（2,134,284 B /
`4af538d9…`、95,560 B / `d565ac11…`），companion 224,496 B / `4c6eb682…`。

更早的正式版 v4.1.0（`release/o3root2-v4.1.0.apk`，`14,456,469` B，`sha256
b21f0fa902190950fd2ce4a3d813833f71fe23678b75b786b03813c8f976f409`，versionCode
40100；O1 内核模块模式 + 自定义 `.ko` + companion v4）：载荷与 v4.1.1 相同
（2,134,284 B / `4af538d9…`、95,560 B / `d565ac11…`），companion 是 v4
（`222,256` B / `sha256 e0413879…`）。

更早的正式版 v4.0.1（`release/o3root2-v4.0.1.apk`，`14,444,181` B，`sha256
fc1295996f0219096e90eadeb57f44d3bc81b4e3e4a1dca16e5e74d11244cc1e`，versionCode
40001；首次把 status-only companion 打包进 APK）已被 v4.1.0 / v4.1.1 取代；其
payload 与 v4.1.0 / v4.1.1 相同（2,134,284 B / `4af538d9…`、95,560 B / `d565ac11…`），
companion 是 status-only 版 `211,440` B（`sha256 3dcbe41b…`）。

更早的正式版 v4.0.0.0（`release/o3root2-v4.0.0.0.apk`，`14,341,716` B，`sha256
0068c417…`，versionCode 40000；图标/UI 与身份版本发布）的载荷与 v3.3.7.4 逐字节
相同（`libo3p.so` 2,132,836 B / `sha256 9f174f12…`、`o3p.bin` 94,112 B /
`sha256 fb296b0c…`）。

更早的正式版 v3.3.7.4（`release/o3root2-v3.3.7.4.apk`，`14,415,444` B，`sha256
6d36561d3c271838315a4019d7feaf6cb2383791215327a4331c40b0b68e31d0`，versionCode 33；
显示名改为 **Oxygen Root**、载荷 reclaim v2 + O1 双常量 + 四种 LKM）已从
`release/` 移除，仅作为历史数据与 git tag 保留；v4.0.0.0 的载荷与它逐字节相同。

更早的正式版 v3.3.7.3（`14,407,252` B，`sha256
069c6d9ff95122fc2202c7983c0bc2950156aa672912d744fa2430fa14e19a51`，versionCode
32；内置 LKM 扩为四种）已从 `release/` 移除，仅作为历史数据保留；它的 payload 是
`libo3p.so` 2,128,828 B / `sha256 ef581602…`、`o3p.bin` 90,104 B /
`sha256 7cd3bb5c…`。再上一版 v3.3.7.2（`14,255,700` B，`sha256
4ec1564431832e0e866e1b2a6a1bd4a64a03027e8624ad3289752612581912a5`，versionCode
31；O1 影子模式并入正式版）同样已从 `release/` 移除；它的 payload 是
`libo3p.so` 1,508,628 B / `sha256 7dbef710…`、`o3p.bin` 89,912 B /
`sha256 c6a9ff18…`。再上一版 v3.3.6（`release/o3root2-v3.3.6.apk`，`14,243,344` B，`sha256
c53bc16bf52f874aa5392463d91c7a263dc25884141dc85bdc1fc53ca550bf1d`，
versionCode 28；O1 双常量、无影子模式）继续保留在树里；它的 payload 是
`libo3p.so` 1,496,860 B / `sha256 36a56153…`、`o3p.bin` 78,144 B。更早的
v3.3.5（`release/o3root2-v3.3.5.apk`，`14,243,344` B，`sha256 28dd6652…`，
versionCode 25）payload 为 `libo3p.so` 1,496,668 B / `sha256 fef5e065…`，
**不适用新代 O1**。v3.3（14,243,344 B，`sha256 c98a9ced…`）保留在 tag `v3.3`。

测试构建（历史）：v3.3.5-o1-test，`release/test/o3root2-v3.3.5-o1-test.apk` 为
`14,247,440` B /
`sha256 405158cc9fbbd140da1ef38a83d8590e47a09b5480265554c54c3fa18a5ee6a8`，
只多出控制台类与 manifest 条目；它只带旧代 O1 常量、且没有影子模式，**在新代
OTA 上会失败**。上一 O1 测试构建（`v3.3.4-o1-test`，`sha256 1a298929…`）留在
历史里。未发布的 O1 影子表 staging 包 `3.3.6-o1-shadow-test`（versionCode 27，
tag `o1-shadow-table-test2`）的实现已并入 v3.3.7.2（v3.3.7.4 保持），但该包本身不是发布件。
v3.3.6、v3.3.7.2、v3.3.7.3、v3.3.7.4、v4.0.0.0、v4.0.1、v4.1.0 与 v4.1.1 都没有公开发布的控制台测试构建。

上面的 APK 哈希是提交进仓库产物的指纹。`app/build.sh` 每次会重新打包（新时间戳）
并重新签名，所以用相同源码重建会得到不同的 APK 哈希，但 dex、资源与 `libo3p.so`
不变；核对重建时应比较这些内容。

v3.1/v3.1.1 只新增 Java 源文件（`CustomKo`、`KoResult`、`KoChoice`、`KoReadTask`、
`KoApplyTask`、`ClickPickKo`、`LongClearKo`）与载荷里的
`ko_validate()`/`O3P_CUSTOM_KO`；上面两条构建命令不变。v3.2 新增 `BuildInfo`
（版本 + 控制台开关）与 `ClickCopyLog`，并让 LogBox 可选中/复制。测试变体用
`BETA=1` 构建（默认 versionName `4.3.2-o1-test`、versionCode 40303；生成的
manifest 在两者未设置时回退到 `3.2.1-console`/18；最后一个公开的
控制台测试构建是历史里的 `3.3.5-o1-test` / versionCode 26，v3.3.6、v3.3.7.2、v3.3.7.3、
v3.3.7.4、v4.0.0.0、v4.0.1、v4.1.0 与 v4.1.1 都没有公开发布的测试构建；生成 `build/gen/BuildInfo.java` 与带隐藏
`ConsoleActivity` 的 `build/AndroidManifest.xml`）；正式版编译跟踪的
`BuildInfo.java`（`CONSOLE=false`、`O1_SHADOW=true`、`4.3.2`）并排除
`ConsoleActivity.java`/`ConsoleGate.java`。构建本地测试变体的示例（不是公开发布，
versionCode 可自行调整）：
`BETA=1 BETA_VERSION=4.3.2-o1-test BETA_CODE=40303 bash app/build.sh`。
`SHADOW=1`（默认）仍会把影子垫片打进变体；`SHADOW=0` 可构建不带垫片、在 O1 上
只能走 rootd 回退的变体。`VERIFY_BETA=1 bash scripts/verify.sh` 会同时构建并
检查两个变体（v4.3.2 的 verify 期望 stable `4.3.2`/40302 与 beta
`4.3.2-o1-test`/40303）。

v3.3 增加实验性 O1（XRING）内核 profile：载荷运行时根据 `uname().release`
选择 `selinux_state` 链接地址（日志 `SELINUX_PROFILE kernel=… base=… src=…`），
`Main.checkFirmware()` 接受 `dijun` / `jinghu` / `violin` 与 O1 内核串。
v3.3.5 让该 profile 设置 `O3P_NOKSU=1`：KernelSU LKM 的 `sys_call_table` 页补丁
在 O1 EL2 hypervisor 下无法落地（该页只读），因此不加载 LKM，O1 上既没有
`KSU_MODULE LIVE` 也没有管理器；root 只由 `@o3p_rootd` 提供。v3.3.6 支持两代 O1
内核：旧代 OS4.0.0.x（`g1d099fcb35e0`，`selinux_state 0xffffffc082958630`）与新代
OS4.0.5.0 / 4.0.6.0（`g284297031c53`，`selinux_state 0xffffffc082959630`）；
payload 同时携带两个常量并按 release 字符串选择，App 门禁同时接受两个内核串。
v3.3.5 在新代 OTA 上会因旧常量失败。

v3.3.7.2 把 O1 影子 syscall 表并入正式版：两代精确内核上，载荷先把内置 tiann
v3.3.1 LKM 的 `sys_enter` 注册调用（`.init.text+0x420` 的 `CALL26`）改写成 `mov w0,#0` 并清除该 `CALL26` 重定位（`R_AARCH64_NONE`），
加载 LKM 后再加载 `o3ksu_shadow.ko`。垫片把 469 项 `sys_call_table` 复制进模块
内存、把 KSU dispatcher 写进 `ksu_dispatcher_nr` 槽、在 `invoke_syscall` 上挂
kprobe 把分发重定向到影子表，最后以 `INT_MIN` 优先级注册 KSU 的 `sys_enter`
handler；**真实 `sys_call_table` 从不被写入**。垫片失败时载荷
`delete_module("kernelsu")`（`O3SHADOW_ROLLBACK`）并回退到 rootd 路径；宽松内核、
垫片资产缺失、非 tiann 管理器也回退。影子模式已在 2026-11-15 由社区在
`jinghu` / OS4.0.5.0 上**实测一次成功**（SELinux 最终 Enforcing、管理器显示
LKM 工作中；维护者未独立复验，证据见 `evidence/o1-shadow-success-2026-11-15/`）；
旧代仅社区实测（issue #2，`jinghu`，且只覆盖 rootd 路径），旧代影子模式、重启后
复测与 `dijun`/`violin` 仍未验证；见 `docs/TESTING_O1.zh-CN.md`。

v3.3.7.3 只扩内置 LKM 集合：容器从三种扩到四种（新增 SukiSU-Nova v3.0.0 tag 4
619,984 B，旧 SukiSU-Ultra tag 3 冻结保留），App/载荷按管理器选择、Nova 优先；
O1 影子模式、两代 `selinux_state` 常量与利用链不变。Nova 只有静态兼容性检查，
未真机验证。

v3.3.7.4 不改 LKM 容器与 O1 路径，只改两处：**App/UI**（显示名/启动器 label 改为
**Oxygen Root**，包名不变；设备信息行改为“友好机型名 · 代号 · Android 版本”并加
适配范围行与内核行；LogBox 三档过滤 `日志: 全部 / 重要 / 关键` 只影响显示；
`导出日志` 经只读 ContentProvider 拉起系统分享面板；SAFE_ABORT 后按钮变“重启设备
后重试”）与**载荷 reclaim v2**（多轮回收默认 32 轮 / 80 ms / churn 1500，pipe 引擎
`O3P_RECLAIM=1` + `O3P_PIPES=1024`，`BAD_OFFSET_REPAIR … -> pipe coverage` 自动
切换，`SAFE_ABORT` 抱僵尸到重启，新增 8 个 `O3P_*` 开关）。实测（维护者在
`yingtian` / OS4.0.21）：10 次冷启动 8/10、2 次 `SAFE_ABORT`、无 panic，完整数据见
`docs/research/SUCCESS-RATE.md`。正式版为 3.3.7.4（versionCode 33），上一正式版
v3.3.7.3（versionCode 32；APK 已从 `release/` 移除）与更早的 v3.3.7.2（versionCode
31）、v3.3.6（versionCode 28）、v3.3.5（versionCode 25）作为历史保留；最后一个
公开的控制台测试构建是历史里的
`BETA=1 BETA_VERSION=3.3.5-o1-test BETA_CODE=26 bash app/build.sh`
（versionName `3.3.5-o1-test`，versionCode 26，含隐藏控制台，只适用旧代，且在
新代 OTA 上会失败）。

## v4.0.0.0 —— 身份/打包版本（2026-11-17）

- 只改外观与版本号：版本号（`versionName 4.0.0.0` / `versionCode 40000`）、新图标与
  UI 主题（液氧配色：近白霜色圆角底 `#FAFEFF` 纯色 + 液氧渐变 O 环
  `#CFEFFF → #7CC8F0` + 亮青蓝下标 2 `#2AA8E8`，含纯白单色层）与打包产物名
  （`release/o3root2-v4.0.0.0.apk`）。
- App 门禁、载荷字节、LKM 容器、O1 双常量与四种 LKM 全部不变；`libo3p.so`
  2,132,836 B / `o3p.bin` 94,112 B 与 v3.3.7.4 逐字节相同，所以重建产物应比对
  这些内容与版本字段，而不是 APK 整包哈希（每次重签都会变）。
- 成功率优化按 SLUB 分析冻结在 v3.3.7.4 配置，**未采用任何代码改动**；churn
  重构（`O3P_CHURN_ALLCPU`）只留在研究笔记，不进发布载荷。
- 构建命令不变：`bash payload/build-payload.sh`、`bash app/build.sh`；
  `bash scripts/verify.sh` 现在期望 `versionName=4.0.0.0`，beta 变体为
  `4.0.0.0-o1-test` / versionCode 40001。参考产物见上面的“可复现性”。

## v4.0.1 —— status companion 进入发布 APK（2026-11-17）

- 版本：`versionName 4.0.1` / `versionCode 40001`，产物
  `release/o3root2-v4.0.1.apk`（14,444,181 B，`sha256 fc129599…`）。
- 首次把 status companion 打包进发布 APK：`assets/o3selhide.ko` 211,440 B
  （status-only），App 经 `setStagedCompanion()` 推出，载荷在 root 证明之后、
  KernelSU 之前 `finit_module`（`O3P_COMPANION_KO` / `O3P_COMPANION_PARAM`，
  默认 `min_uid=10000`）。
- 载荷重建为 `libo3p.so` 2,134,284 B / `sha256 4af538d9…`、`o3p.bin` 95,560 B /
  `sha256 d565ac11…`；四种 LKM 容器、影子垫片与 reclaim v2 配置不变。
- 验证：维护者在 `yingtian` / OS4.0.21 复测冷启动 8/10（与 v3.3.7.4 相同）。

## v4.1.0 —— O1 内核模块模式 + 自定义 .ko + companion v4（2026-11-17）

- 版本：`versionName 4.1.0` / `versionCode 40100`，产物
  `release/o3root2-v4.1.0.apk`（14,456,469 B，`sha256 b21f0fa9…`），包名仍
  `o3.st.root1`。
- 新增：O1 影子模式的内核模块模式（传统默认 / 自适应实验性，选择持久化在
  `o3root` / `o1_adaptive`）；O1 自定义 `.ko` 经 `O1LkmValidator`（ELF/modinfo/
  五符号/`CALL26`/魔数 `0x6fbb3035`/vermagic → 通过/警告/不通过，不通过可强制
  尝试），`PayloadRunner` 不再硬编码 tiann；companion v4 增加 `hide_self` 与
  `filter_ksu`（222,256 B，`sha256 e0413879…`）。
- 构建命令不变（payload / shim / companion / app 四条）；`bash scripts/verify.sh`
  现在期望 `versionName=4.1.0`、versionCode 40100，beta 变体为
  `4.1.0-o1-test` / 40101，并检查 APK sha256 `b21f0fa9…`、`libo3p.so`/`o3p.bin`、
  垫片与 companion 的 sha256。
- 限制：自适应模式与 O1 自定义 `.ko` 未在 O1 真机上验证；`filter_ksu` 只覆盖
  App uid ≥ 10000 且含 `"ksu"` 的 `context`/`access` 写入；`hide_self` 只是
  status/module 列表层面；reclaim / `SAFE_ABORT` 与 v4.0.1 相同。

## v4.1.1 —— companion access seqno 修复（2026-11-18）

- 版本：`versionName 4.1.1` / `versionCode 40101`，产物
  `release/o3root2-v4.1.1.apk`（14,456,469 B，
  `sha256 8abf0f26a02902a4d7ef5be4b6eccbb07680690d88f60db9c13aa440f92a465b`），
  包名仍 `o3.st.root1`。
- 唯一改动：companion `o3selhide.ko`（224,496 B，
  `sha256 4c6eb682ca93efa851c7555b5066cb446b97c3fdb3d525e0709ec1fe7b0be213`）。
  对 app uid（≥10000）读 `/sys/fs/selinux/access` 时，把 av_decision 的 `seqno`
  从真实策略值（KSU 注入规则后为 2）改写回干净启动值 1；status 页仍用上游
  late-load 数值（version=1、sequence=4、enforcing=1、policyload=1、
  deny_unknown=1）；`hide_self` / `filter_ksu` 保留。App UI/行为、payload loader、
  `libo3p.so` / `o3p.bin` / `o3ksu_shadow.ko` 均不变。
- 构建命令不变（payload / shim / companion / app 四条）；companion 重建后的
  224,496 B 与 `4c6eb682…` 必须与 APK 内 `assets/o3selhide.ko` 逐字节一致。
  `bash scripts/verify.sh` 现在期望 `versionName=4.1.1`、versionCode 40101，
  beta 变体仍为 `4.1.0-o1-test` / 40101，并检查 APK sha256 `8abf0f26…`、
  payload 与垫片哈希以及 companion 的 `4c6eb682…`。
- 验证：维护者 `yingtian` / OS4.0.21.0.XBMCNXM 实测，加载 KSU + 随包 companion
  后春秋 Native check-Eros 4.6.3 为 6 项，与未加载 KernelSU 的干净启动基线（6 项）
  一致，「检测 SELinux Policy」卡片（`status.sequence/policyload`、`access seqno`）
  消失（修复前 7 项并带该卡片）。未另行重跑 App 全流程 E2E（只换 companion 资源；
  已校验 APK 内 asset 与构建产物逐字节一致，并用 payload 路径加载验证）。

## v4.1.2 —— O1 自定义 `.ko` 选择修复 + 管理器配对（2026-11-21）

- 版本：`versionName 4.1.2` / `versionCode 40102`，产物
  `release/o3root2-v4.1.2.apk`（14,456,469 B，
  `sha256 5b6db51f73cfcd49e8f943731c674e87a20dc4eb53bd43e936017706943a62b8`），
  包名仍 `o3.st.root1`。
- 修复：`Main.pickKo()` 去掉 v3.3.6 O1 影子暂存阶段遗留的守卫——分析内核影子
  模式下选中的 KernelSU 系 `.ko` 现在会真正进入 `O1LkmValidator`（五个影子符号 /
  `CALL26` / `ksu_install_fd` 魔数 / 同系列 vermagic → 通过/警告/不通过 + 强制
  尝试 + 退回内置 blob）；传统模式下所选自定义 `.ko` 不再强制 tiann 管理器，
  `o1ShadowUid` 使用实际管理器包名。
- 载荷、loader、companion 与影子垫片与 v4.1.1 相同：`libo3p.so` 2,134,284 B /
  `4af538d9…`、`o3p.bin` 95,560 B / `d565ac11…`、`o3selhide.ko` 224,496 B /
  `4c6eb682…`、`o3ksu_shadow.ko` 19,288 B / `1acab527…`。
- 构建命令不变；`bash scripts/verify.sh` 期望 `versionName=4.1.2`、versionCode
  40102，beta 变体为 `4.1.2-o1-test` / 40103（`VERIFY_BETA=1` 时）。
- 限制：O1 自适应/自定义 `.ko` 仍未在 O1 真机验证（本次没有 O1 硬件测试）。

## v4.2.0 —— 可选 wacom UAF 链（2026-11-25）

- 版本：`versionName 4.2.0` / `versionCode 40200`，产物
  `release/o3root2-v4.2.0.apk`（14,661,512 B，
  `sha256 a7e9746acd94303e4c98bfa8d6e87630247f0140db8e0b2b66e0b0fa2d5e3f85`），
  包名仍 `o3.st.root1`，可直接覆盖安装 v4.1.x。
- 新增：可选、实验性的**第二条提权链**（wacom HID UAF，自研；不是上游 exp.c 的
  移植）。App 增加“实验性 Wacom 内核链”开关（默认关闭 + 警告确认弹窗，O1 profile
  下隐藏）；开启后 `PayloadRunner.setWacom()` 把 `o3w`、`fixcred.ko`、
  `fsfix.ko`、`ksu_relink` 推到 `/data/local/tmp/o3w/`，载荷导出
  `O3P_ROOT_CHAIN=wacom` 并转入 `wacom_chain()`；App 用 `WACOM_CHAIN rc=0` 与
  `WACOM_KSU_LIVE=1` 判定成功。链内先 `panic_on_oops=0`、SELinux 置 permissive，
  借 `/proc/filesystems` 做内核任意读，把当前进程 `cred`/`real_cred` 指向
  `init_cred`，再由 `fixcred.ko` 修复、`fsfix.ko` 还原 `file_systems` 并校验、
  `ksu_relink` 加载 companion 与内置 KernelSU LKM。不创建僵尸、不用 POSIX timer，
  因此没有默认链“僵尸被 init 收尸 → `rb_next` panic”的失效模式。
- 默认链完全不变：未开开关时不设置 `O3P_ROOT_CHAIN`，行为与 v4.1.2 一致；
  默认链的适用面、成功率与 `SAFE_ABORT` 语义不变。
- 验证：`yingtian`（小米平板 9 Pro Max，OS4.0.21，kernel
  `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`）干净启动 App E2E 一次
  PASS：点一次“继续”后 KSU 已加载、SukiSU Nova 管理器正常、SELinux 回到
  Enforcing、设备未重启、`/proc/filesystems` 正常、`COMPANION_MODULE_LIVE=1`。
  O1（dijun/jinghu/violin）与 `lhasa` 尚未适配 wacom 链；仍是 per-boot root。
- 构建：payload / shim / companion / app 四条命令不变；`app/build.sh` 新增
  `WACOM_PRE`（默认 `payload/o3w/prebuilt`）资产拷贝，见 §3.7；`bash
  scripts/verify.sh` 期望 `versionName=4.2.0`、versionCode 40200，beta 变体为
  `4.2.0-o1-test` / 40201。
- 注意：`scripts/verify.sh` 里的 payload 重建比对仍指向 v4.1.1/v4.1.2 的
  `libo3p.so` 参考哈希（`4af538d9…`）；v4.2.0 的参考值是 `59b396a8…`，主代理
  需要同步该脚本（本次文档任务不改脚本）。
