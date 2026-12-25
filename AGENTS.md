# AGENTS.md — 自动化贡献者入口

> 本文件为 Agent 与贡献者的精简权威入口（单语中文，≤ 220 行）。
> 运行状态、失败实验与待办见 [`docs/ops/AGENT_HANDOFF.md`](docs/ops/AGENT_HANDOFF.md)；版本历史只写 [`CHANGELOG.md`](CHANGELOG.md)。

## 当前状态（v4.4.4）

- **最新公开发布**：**v4.4.4**（2026-12-25，`release/o3root2-v4.4.4.apk`，14,702,472 B，sha256 `c99d215a64fd0c4ee344192b9e8758204b7c214f248c0a8eb8091a4c46ada58b`，versionCode `40404`，官方证书 `CN=Ennea O3V2 Patched` / `454260ca…09953`）。
- **定位**：Android App 驱动 [Shizuku](https://github.com/RikkaApps/Shizuku)（**shell 模式** `uid=2000`），针对小米 `yingtian` / `lhasa`（HyperOS 4 / Android 17 / 内核 `6.18.21`）执行 `CVE-2026-98260` 提权（旧 O3 内核）或可选 Wacom HID UAF 链（旧 O3 与 Beta `gc3cd730ba182` 内核），加载 KernelSU 系 LKM 并提供 `@o3p_rootd`；实验性支持 O1（`dijun` / `jinghu` / `violin`）影子表与 skip-KSU 模式。**仅当前 boot 生效，重启即清除。**
- **二进制基线**：`libo3p.so`（随内置 tiann KSU 回退至 v3.3.1 与 248 符号表，NDK r28c API 28 重编为 `2,137,860 B`，`f164cca6d2cffd5cae961318042c6f4c292fee15f7a29178997a7c5cca45ec15`，与 v4.4.1 逐字节一致）；`payload/companion/o3selhide.ko`（v4.4.3，262,304 B，`7a98a70737ee7270ab9dd39d65e3e26964e7f1b0e6a4850706c99f3fa1a0a543`）、`payload/o3w/prebuilt/o3w`（36,792 B，`a0cc2e94…`）、`fsfix.ko`（192,024 B，`008d958a…`）、`ksu_relink`（11,768 B，`5e1dffc0…`）、`payload/shadow/o3ksu_shadow.ko`（19,288 B，`1acab527…`）。

## 目录地图

| 路径 | 内容 |
|---|---|
| `payload/o3p.c` | C 提权载荷：CVE-2026-98260 UAF、reclaim v2（skb + pipe）、`SAFE_ABORT` 僵尸保持、RB 写原语、KASLR slide、KSU kallsyms/relink 加载器、O1 影子加载、`o3selhide` 加载、`O3P_ROOT_CHAIN=wacom` 分支、`@o3p_rootd` |
| `payload/o3w/` | 可选 Wacom 链：`o3w.c` 与提交的 `prebuilt/{o3w,fixcred.ko,fsfix.ko,ksu_relink}` |
| `payload/ksu/` | `ksu_symtab.h`（248 符号并集）、`mksymtab.py`、`relink_ksu.py` |
| `payload/lkm/` | 四个未修改上游 LKM（GPL-3.0）：tiann v3.3.1、KernelSU-Next v3.4.2、legacy SukiSU-Ultra v4.2.1-r2、SukiSU-Nova v3.0.0（tag 4） |
| `payload/shadow/` | O1 影子系统调用表垫片 `o3ksu_shadow.c`（GPL-2.0）与 `o3ksu_shadow.ko` |
| `payload/companion/` | SELinux 伴生隐藏模块 `o3selhide.c`（GPL-2.0）与 `o3selhide.ko`（v4.4.3 起沿用至 v4.4.4，262,304 B，`7a98a707…`） |
| `app/src/o3/st/root1/` | Java App（无 Gradle）：`Main`、`RunStatus`（5 行状态模型）、`PayloadCoordinator`（进程级运行态/无头 `SAFE_ABORT`/重绑回放）、`PayloadRunner`、`AssetStore`（6 资产直接 `open()` 探测）、`LogStore`、`LogWriter`、`CustomKoStore`、`KernelPolicy`、`CompanionPolicy`、`CompanionWarning`、`CustomKo`、`O1LkmValidator`、`O1Profile`、`StateProbe`、`ManagerInstaller`、`LogShareProvider`、`RootInsetsListener`、`RefreshTask`、`DiagnosticsTask`、`DeviceNames`、`WacomWarning`、`O1Warning`、`BuildInfo`、测试版 `Console*` |
| `docs/guides/` | 用户/测试构建指南（双语）：`BUILD`、`SECURITY`、`TESTING_O1`、`MIRRORS` |
| `docs/tech/` | 现行架构与专题（双语）：`ARCHITECTURE`、`PROFILES`、`O1_KERNELSU_SHADOW`、`COMPANION`、`PRIOR_ART` |
| `docs/research/` | 技术研究（双语）：`README`、`CVE-2026-99491`、`SELINUX_HIDE`、`SUCCESS_RATE` |
| `docs/ops/` | 维护者/Agent 内部文档（单语）：`AGENT_HANDOFF.md`、`PUBLISH.md` |
| `docs/history/`、`docs/evidence/` | 冻结历史档案（`exploration/`、`milestones/`、`logs/`）与 O1 实机证据 |
| `tools/`、`release/`、`scripts/` | OTA/内核工具、已发布 APK + `SHA256SUMS.txt`、`verify.sh` / 构建脚本 |

## 常用构建与验证命令

```bash
bash scripts/verify.sh            # 提交前必跑（Windows Git Bash 用 PY=python）
bash scripts/fetch-toolchain.sh   # 拉取 android.jar、build-tools r34、Shizuku jars、pyelftools

# 载荷（需 NDK clang）
NDK_CC=/path/to/ndk/.../aarch64-linux-android35-clang bash payload/build-payload.sh

# O1 影子垫片 & status companion（需 DDK android17-6.18 kdir）
make -C /path/to/ddk/kdir/android17-6.18 M="$PWD/payload/shadow" ARCH=arm64 LLVM=1 LLVM_IAS=1 CC=clang modules
make -C /path/to/ddk/kdir/android17-6.18 M="$PWD/payload/companion" ARCH=arm64 LLVM=1 LLVM_IAS=1 CC=clang modules

# App 正式版 & 测试版（传给 java/aapt2/zipalign 的 Windows 路径需用盘符正斜杠 <drive>:/...）
ANDROID_JAR=... BUILD_TOOLS=... SHIZUKU_JARS=... KEYSTORE=... KS_PASS=... KEY_ALIAS=... KEY_PASS=... bash app/build.sh
BETA=1 BETA_VERSION=4.4.4-o1-test BETA_CODE=40405 bash app/build.sh
```

## 核心不变量（不要“清理”或弱化）

1. **内核 profile 常量不可随意改动**：`INIT_USER_NS_STATIC`、`SELINUX_STATE_STATIC`、probe/BTF 偏移、`ksu_symtab.h` 绑定具体镜像；O1 双常量（`0xffffffc082958630` / `0xffffffc082959630`）必须按版本串区分，绝不合并。
2. **v3 默认不对 KernelSU init 打补丁**：stage 0 在 `selinux_state-7` 非对齐清 8 字节（仅清 `enforcing` 与相邻 `notif_lock` 未用字节），保住 `initialized`/`policycap`，Enforcing 下网络正常；仅 O1 影子模式在内存副本中和 `tracepoint_probe_register_prio` 与 `setenforce(true)` 两个 `CALL26` 点（`mov w0,#0` + `R_AARCH64_NONE`）。
3. **写原语只能写 `0` 或受控页指针**：`timerqueue_del` 解引用 `parent = value & ~3`，不可改成写 `0x100`。
4. **不可进程内 `finit_module`**：`real_cred` 未替换，加载 LKM 必须走 `fork` + `sh -c insmod`，否则 `commit_creds` 触发 BUG。
5. **`v3` 不清坏 `policycap`**：只有调试开关 `O3P_SELDIRTY=1` 会污染 `policycap[]`；不要恢复旧 Enforcing 守护按钮。
6. **`@o3p_rootd` 协议固定**：抽象 socket `@o3p_rootd`，`SO_PEERCRED` 仅放行 uid `0/2000`，以 `__EXIT=<n>` 结束；不恢复全局可写命令文件。
7. **Shizuku 必须运行在 shell 模式**（`uid=2000 u:r:shell:s0`）：root 模式的 `u:r:ksu:s0` 域会拒绝 exec 载荷。
8. **发布卫生与门禁**：release 包禁止 `android:debuggable`；`Main.checkFirmware()` 须与载荷目标内核严格匹配。
9. **自定义 `.ko` 视为不可信输入**：保留 `CustomKo` / `O1LkmValidator` / `ko_validate()` 校验与自动回退内置模块，Wacom 链禁用自定义 `.ko` 选择（保留原选择文件但明确不参与）。
10. **KSU 运行时解析与 companion 顺序**：默认走 `kallsyms_patch()`（临时 `kptr_restrict=0` 并必定恢复）；`o3selhide.ko` **必须**在 KSU 之前 `finit_module` 且保持独立于 KSU fork；`enable_lsp=1` 仅对精确 `yingtian`/`lhasa` 内核开启。
11. **`SAFE_ABORT` 语义不可破坏**：无法确认页归属时必须持有僵尸进程并写 `/data/local/tmp/o3p_safe_abort`，禁止默认 `release_task()`；App 端 `boot_id` 门禁不可放宽；LogBox 过滤仅限展示，复制/导出/诊断包保持完整。
12. **Wacom 链为独立可选分支**：仅 `O3P_ROOT_CHAIN=wacom` 进入 `wacom_chain()`；默认 OFF、需警告确认；**O1 影子模式禁用 Wacom 并保留配置说明原因**；必须由 `fsfix.ko` 还原 `file_systems` 与 `selinux_state.policycap[]`（经 `o3w` 读取 `/sys/fs/selinux/policy_capabilities/*` 传参，输出 `POLCAP_RESTORE`）并校验 `FS_RESTORE OK` 后才可继续。

## 构建、运行时与文档红线

- **D8 兼容性**：打包的 `d8`（8.2.2-dev）遇到当前 JDK 产物里的匿名类、内部类、enum、lambda 易崩溃或出异常，Java 代码保持顶层命名类与 `int` 常量（如 `RootInsetsListener`、`RunStatus`）。
- **App 构建细节**：`javac` 类路径通配用 `build/cp/*`；`aapt2 link` 前须 `compile --dir res`；`BETA=1` 时稳定版不链接 `ConsoleGate`/`ConsoleActivity`；测试设备若曾普通增量安装导致 `AssetManager.list("")` 异常（`AssetStore` 已改直接 `open()` 探测），仍推荐用 `adb install --no-incremental -r`。
- **行尾与打包**：`payload/*.c` 保持 LF；`SHADOW=1`、`COMPANION_KO`、`WACOM_PRE` 产物必须与源码同步。
- **文档单一真相源（SSOT）**：
  - 面向人的文档采用 `*.md`（中文主版）+ `*.en.md`（英文译文），**禁止新建 `*.zh-CN.md`**。
  - `README.md` 只写当前版本概览与导航；版本历史只追加到 `CHANGELOG.md`（及 `.en.md`）与 `release/RELEASE_NOTES_*.md`；日常交接与待办只更新 `docs/ops/AGENT_HANDOFF.md`；**禁止在 `AGENTS.md` 或 `README.md` 堆砌历史版本流水账**。
  - **禁止把维护者本地绝对路径或 `work/...` 仓外相对路径写入入库文档。**
  - **每次正式发布后必须写 `release/SHORT_CHANGELOG_v<version>.md`**：对比上一个正式 tag，3–6 条用户可见变化 + 升级/边界，并在 `CHANGELOG.md`（及 `CHANGELOG.en.md`）本版段加链接。
  - 提交前必跑 `bash scripts/verify.sh`（覆盖语法、必选文件、checksum、敏感串、相对链接与双语一致性）。
