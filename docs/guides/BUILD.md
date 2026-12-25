# 构建指南

> English version: [`BUILD.en.md`](BUILD.en.md). 若中英文存在差异，以中文主版为准。

本项目**不用** Gradle。全部使用 `javac` + Android SDK build-tools + NDK 与 shell 脚本构建，便于检查与复核每个产物。

> **自动化贡献者**：先读 [`AGENTS.md`](../../AGENTS.md)（不变量与构建陷阱），提交前运行 `bash scripts/verify.sh`（配置好环境变量后，verify 也会重建 payload 与 APK 并校验版本与哈希）。版本演变见 [`CHANGELOG.md`](../../CHANGELOG.md)。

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
# payload/build/o3p.bin      载荷裸 ELF
# payload/build/libo3p.so    载荷 + 四个 LKM（blob v2 trailer，2,137,860 B，sha256 f164cca6…）
#                            （companion 与 wacom 链资产不在此容器内，见 §3.6 / §3.7）
```

`build-payload.sh` 仅依赖 `NDK_CC`。默认构建出的 `libo3p.so` 应与 `scripts/verify.sh` 参考值一致（`2,137,860 B`，sha256 `f164cca6d2cffd5cae961318042c6f4c292fee15f7a29178997a7c5cca45ec15`；v4.4.3 随 KernelSU v3.3.1 LKM 与 248 项符号表回退，NDK r28c API 28 与 v4.4.1 逐字节一致，`o3p.c` 提权逻辑未改）。载荷在运行时暂存 companion（`O3P_COMPANION_KO` / `O3P_COMPANION_PARAM`），支持 O1 影子模式（`O3P_O1_SHADOW`）与可选 Wacom 链（`O3P_ROOT_CHAIN=wacom`），但**不包含** companion 或 Wacom 辅助模块（见 §3.6 / §3.7）。成功率配置冻结在 reclaim v2（见 [`../research/SUCCESS_RATE.md`](../research/SUCCESS_RATE.md)）。

内置 LKM 集合（`payload/mk_payload.py` 的 `LKM_SET`）包含四种：tag 1 tiann KernelSU v3.3.1（375,328 B）、tag 2 KernelSU-Next v3.4.2（473,552 B）、tag 3 旧 SukiSU-Ultra v4.2.1-r2（569,752 B，冻结）、tag 4 **SukiSU-Nova v3.0.0**（619,984 B，sha256 `823a82a7…`，`payload/lkm/sukisu-nova-aarch64-android17-6.18.ko`）。Nova 管理器（`com.sukisu.nova`）使用内核 UAPI 6，与旧 Ultra LKM（UAPI 5）互不兼容；Nova LKM 当前仅静态符号校验通过，**未真机加载验证**。

## 3.5 O1 影子垫片（`o3ksu_shadow.ko`）

O1 影子模式需要内核模块垫片。仓库提交了参考产物
`payload/shadow/o3ksu_shadow.ko`（19,288 B，`sha256 1acab527…`），可以用 DDK 的
`android17-6.18` 内核树重建：

```bash
make -C /path/to/ddk/kdir/android17-6.18 M="$PWD/payload/shadow" \\
     ARCH=arm64 LLVM=1 LLVM_IAS=1 CC=clang modules
# -> payload/shadow/o3ksu_shadow.ko（19,288 B，sha256 1acab527…）
```

`app/build.sh` 默认 `SHADOW=1`，会复制并校验该文件到 `build/assets/o3ksu_shadow.ko`（`SHADOW_KO=...` 可覆盖）。`SHADOW=0` 构建不带垫片的变体（O1 回退 skip-KSU）。设计细节见 [`../tech/O1_KERNELSU_SHADOW.md`](../tech/O1_KERNELSU_SHADOW.md) 与 [`../../payload/shadow/README.md`](../../payload/shadow/README.md)。

## 3.6 status companion（`o3selhide.ko`）

`payload/companion/o3selhide.ko`（v4.4.3 升级为 **262,304 B**，sha256 `7a98a70737ee7270ab9dd39d65e3e26964e7f1b0e6a4850706c99f3fa1a0a543`；v4.3.2–v4.4.2 为 256,344 B，`a3989ffc…`）负责 SELinux status 伪造、`hide_self`、`filter_ksu`、`access` seqno 改写、`selinux_inode_setxattr` 标签规范化与受门控/可切换的 `enable_lsp`（详见 [`../tech/COMPANION.md`](../tech/COMPANION.md)）。可以用同一个 DDK 内核树重建：

```bash
make -C payload/companion KDIR=/path/to/ddk/kdir/android17-6.18 \
     ARCH=arm64 LLVM=1 LLVM_IAS=1 CC=clang
# -> payload/companion/o3selhide.ko（v4.4.3 公开发布 262,304 B，sha256 7a98a707…）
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
| `o3w` | 36,792 B | `a0cc2e94…` | `payload/o3w/o3w.c`（GPL-2.0），含 `O3B_PROFILE`（`verified=0`），用 payload 的 NDK 交叉编译器构建 |
| `fixcred.ko` | 192,960 B | `f4f34e530975a94a440625107b555de014be7e324301d0b9a610f0b11799cfc9` | 自研内核模块：在内核上下文把当前进程的 `cred` / `real_cred` 修到一致 |
| `fsfix.ko` | 192,024 B | `008d958a4b9409e5452fed8ee295f354e7c75133e33465558e0cf95d68c6b177` | 自研内核模块（v4.4.4 更新）：还原本链临时改写的 `file_systems` 全局与 `selinux_state.policycap[]` 缓存位 |
| `ksu_relink` | 11,768 B | `5e1dffc0aa4e5f3c0241ae31f865cc05235a4af692cbd0bf70231661fd4fd0fe` | 自研 ELF 重链接 + `finit_module` 工具 |

构建与更新时：

- `o3w.c` 已内置两条 O3 `6.18.21` 配置档：旧 O3 内核 `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`（`verified=1`）与 HyperOS `OS4.0.100.1` Beta 内核 `6.18.21-android17-5-gc3cd730ba182-abogki587179908-4k`（`O3B_PROFILE`，`verified=0`，由 App 显式传入 `O3W_ALLOW_UNVERIFIED=1`）；换其他内核必须重新推导，步骤见 [`../tech/ARCHITECTURE.md`](../tech/ARCHITECTURE.md) 与 [`../research/CVE-2026-99491.md`](../research/CVE-2026-99491.md)。
- `fixcred.ko` / `fsfix.ko` 是内核模块，必须用与目标内核一致的 DDK/clang 与
  vermagic 构建；`ksu_relink` 的调用形式是
  `ksu_relink <ko-in> <ko-out> [module-args...]`，在设备上按运行时 kallsyms 重链接
  后再 `finit_module`（`fsfix.ko` 需要 `fs_addr=… sysfs_addr=…` 参数，v4.4.4 起另支持 `sel_addr=… polcap_mask=… polcap_valid=…`）。
- 四个资产必须与 APK `assets/` 内文件逐字节一致；`payload/o3w/prebuilt/` 随仓库
  提交，`payload/o3w/build/` 是本地构建目录（已 `.gitignore`）。参考 APK 内四个
  资产的哈希见“可复现性”。
- 删除 `payload/o3w/prebuilt/` 可以构建不带 wacom 资产的 APK（App 会显示
  “资产缺失，不可用”并禁用开关）；发布 APK 应带齐全四个资产。
- 该链仍属实验特性：已在 `yingtian` 旧 O3 与 `yingtian` beta（`OS4.0.100.1`）完成本地实测（后者仍按实验候选定位并注明已知非致命 cred 窗口 Oops）；`lhasa` beta 仅为静态候选，O1 未适配。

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
2. 安装 APK 推荐命令（避免增量安装引发资产探测慢）：
   `adb install --no-incremental -r app/o3root2.apk`
   若 MIUI 返回 `INSTALL_FAILED_USER_RESTRICTED`，请在开发者选项允许“USB 安装”，或在已 root 设备执行 `pm install -r -d /data/local/tmp/o3root2.apk`。
3. 打开 **Oxygen Root**：主界面展示 5 行状态卡（Shizuku、内核链、SELinux/伴生、KernelSU、阶段/门禁）并自动运行固件门禁。首次点击按钮授予 Shizuku 权限后仅刷新状态，**需再次点击按钮**才会启动载荷。
4. 运行与分支行为：
   - **默认链（旧 O3 `g805aa6adea19` 的 `yingtian` / `lhasa`）**：打印 `★ UIDNOW uid=0`、`COMPANION load rc=0`、`KSU_INSMOD_OUT:[rc=0]`、`★ KSU_MODULE LIVE`，打开管理器且 SELinux 回到 `Enforcing`。可能遇到 `BAD_OFFSET_REPAIR … -> pipe coverage` 或 `SAFE_ABORT … reboot_required=1`（见下节排错）。在 HyperOS Beta 内核（`gc3cd730ba182`）上默认链自动禁用且不会静默回退。
   - **可选 Wacom 链（旧 O3 默认关闭；Beta 内核 `gc3cd730ba182` 为唯一可行链路）**：打开「Wacom 实验链（`CVE-2026-99491`）」开关后走 Wacom 路径，使用内置自适应 LKM（不加载自定义 `.ko`）；成功标记 `FS_RESTORE OK`、`COMPANION_MODULE_LIVE=1`、`WACOM_CHAIN rc=0`、`WACOM_KSU_LIVE=1`。选项卡亦提供用户可见的「伴生 LSPosed / SELinux 隐藏」开关（旧 O3 默认开、Beta 默认关、O1 固定关）。
   - **O1 实验模式（`dijun` / `jinghu` / `violin`）**：两代已分析内核自动启用影子模式（**v4.3.3 起在 O1 影子模式明确禁用 Wacom 开关**），支持传统（默认 tiann v3.3.1）/ 自适应模块模式及 `O1LkmValidator` 自定义 `.ko`；宽松内核或垫片失败（`O3SHADOW_ROLLBACK`）自动回退到 skip-KSU `@o3p_rootd`（Permissive，无管理器）。详见 [`TESTING_O1.md`](TESTING_O1.md)。
5. 如果未安装 KernelSU 管理器，主按钮会显示 **安装 KernelSU 管理器**，点击后安装内置管理器 APK（`v3.3.1 / 32680`）；若设备保留了 v4.4.2 的 `v3.3.2（32767）` 管理器，需先手动卸载再装内置 `v3.3.1` 管理器，否则混配态管理器顶部会出现红色「需要更新内核」且无标签页。同时安装 SukiSU-Nova 与旧 Ultra 时优先选择 Nova，确保管理器与 LKM UAPI 版本配对。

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
`ksu.ko`、`*_re.ko` 等文件，清理方式见 [`SECURITY.md`](SECURITY.md)。

App 的运行日志区支持三档展示过滤（全部 / 重要 / 关键）；**导出日志**导出内存日志（最多 200,000 字符）到 `Android/data/o3.st.root1/files/` 并经只读 `ContentProvider` 分享，**诊断包**会后台合并内存日志、完整 `run.log`、`o3w.log` 与 `o3shadow_report.txt` 后单文件分享。

## 排错

| 现象 | 处理 |
|---|---|
| `固件门禁未通过` | 内核/fingerprint 不匹配 —— 见 [`../tech/ARCHITECTURE.md`](../tech/ARCHITECTURE.md) 的 kernel profile |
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

## 可复现性与测试变体

当前参考发布（**v4.4.4**，[`release/o3root2-v4.4.4.apk`](../../release/o3root2-v4.4.4.apk)）：

- APK：`14,702,472` 字节，sha256 `c99d215a64fd0c4ee344192b9e8758204b7c214f248c0a8eb8091a4c46ada58b`，versionCode `40404` / versionName `4.4.4`，官方发布证书 `CN=Ennea O3V2 Patched`（SHA-256 `454260ca9c4d6b5b5b457acff29344c29f4ca559c594860347e861c6f1c09953`）。
- 载荷与原生资产：`libo3p.so`（`2,137,860 B`，`f164cca6…`，v4.4.3 回退 KSU v3.3.1，NDK r28c API 28 重建与 v4.4.1 逐字节一致）；v4.4.3 更新资产：`assets/o3selhide.ko`（`262,304 B`，`7a98a707…`）、`assets/o3w`（`36,792 B`，`a0cc2e94…`）、`assets/ksu-manager.apk`（`13,637,206 B`，`b4a059ac…`，v3.3.1 / `32680`）；沿用资产：`assets/o3ksu_shadow.ko`（`19,288 B`，`1acab527…`）、`fixcred.ko`（`192,960 B`）、`fsfix.ko`（`192,024 B`）、`ksu_relink`（`11,768 B`）。历史各版本指纹见 [`../../CHANGELOG.md`](../../CHANGELOG.md) 与 [`../../release/SHA256SUMS.txt`](../../release/SHA256SUMS.txt)。
- 测试变体构建（带隐藏控制台，不对外发布）：
  `BETA=1 BETA_VERSION=4.4.4-o1-test BETA_CODE=40405 bash app/build.sh`
  同时校验正式版与测试版：`VERIFY_BETA=1 bash scripts/verify.sh`（Windows Git Bash 下加 `PY=python`）。
- `app/build.sh` 每次重打包并签名会产生不同的整包 APK 哈希；离线复现请直接比对包内 `classes*.dex`、`lib/arm64-v8a/libo3p.so` 与 `assets/` 字节哈希。
