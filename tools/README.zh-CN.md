# tools（中文版）

> 英文原版：[`README.md`](README.md)。若两者不一致，以英文版为准并同步本文件。

用于从 OTA 中提取内核、恢复符号、校验载荷常量的辅助脚本。它们都是普通 Python 3
脚本；输入从环境变量或 argv 读取（最初是针对某一份 OTA 写的，默认值体现了这点）。

| 脚本 | 用途 |
|---|---|
| `probe_payload.py <ota.zip>` | 读取 A/B OTA 的 `payload.bin` 头和 protobuf manifest，打印分区/操作结构 |
| `extract_payload.py` | 从 OTA 提取 `boot`、`init_boot`、`vendor_boot`、`dtbo`、`vbmeta*`；逐分区校验 SHA-256 并写 `extract_summary.json`。环境/参数：`OTA_ZIP`、`OUTDIR`（`<ota.zip> [outdir]`） |
| `unpack_boot.py <boot.img>` | 解析 Android boot 镜像（v0–v4），打印头，写出 `kernel`、`ramdisk`、`second`、`dtb` |
| `check_hash.py <ota.zip>` | 研究用：确认 operation 的 `data_sha256` 覆盖的是存储（压缩后）块还是解压后数据 |
| `hash_payload.py <ota.zip> [expected_b64]` | 用 `payload_properties.txt` 的 `FILE_HASH` 校验 `payload.bin` 的 SHA-256 |
| `neighbor_lookup.py <symbol> [--delta N] [--require NAME] [--strict]` | 打印 vmlinux ELF 中 `symbol+N` 附近的符号并说明证据等级：符号有 `st_size` 时做真正的区间包含校验（`st_value <= target < st_value+size`），无 `st_size` 时退化为最近符号并警告（`--strict` 拒绝该回退）。`--require` 校验预期属主；`name source` 行说明名字来自 `.symtab` 原样（非 BTF 合成）。用于 `selinux_state - 7` 写的移植核对。需要 `pyelftools`（设 `PYELFTOOLS`） |
| `check_lkm_updates.py` | 用 SHA-256 比较 `payload/lkm/*.ko` 与各项目最新 GitHub release 的 `android17-6.18` aarch64 资产（含 v3.3.7.3 新增、v4.2.0 仍保持的 SukiSU-Nova；旧 SukiSU-Ultra 有意冻结、不检查更新）；加 `--fail-on-update` 时发现更新返回非 0 |
| `kernel_cfg_btf.py <kernel>` | 打印内嵌内核配置（`IKCONFIG`）、BTF 布局（`task_struct`、`cred`、`k_itimer`、`selinux_state` 等），并反汇编探针点（`begin_new_exec`、`timerqueue_del`、`rb_erase`、`selinux_inode_permission`）。需要 `pyelftools` + `capstone`（设 `PYELFTOOLS`） |

## 获取内核

```bash
python3 tools/probe_payload.py device-ota.zip
OTA_ZIP=device-ota.zip OUTDIR=out python3 tools/extract_payload.py
python3 tools/unpack_boot.py out/boot.img          # -> out/kernel
```

`out/kernel` 是原始 arm64 `Image`。要得到带符号的 ELF，用外部工具
[vmlinux-to-elf](https://github.com/clabreti/vmlinux-to-elf)
（`vmlinux-to-elf out/kernel out/vmlinux.elf`）；结构布局也可以在与该构建匹配的
环境里用 `pahole` / `bpftool btf dump` 得到。

## 注意

- `kernel_cfg_btf.py` 里内置了本内核的静态基址（`0xffffffc080000000`）与探针点
  偏移；换内核时需要调整。
- OTA 本体（小米专有）**不**包含在本仓库中；仓库只包含 `docs/` 里的哈希与派生
  分析。
- v4.2.0（2026-11-25）新增可选、实验性的 wacom UAF 提权链：随包多出 `o3w`、
  `fixcred.ko`、`fsfix.ko`、`ksu_relink` 四个资产（`payload/o3w/o3w.c` 源码 +
  `payload/o3w/prebuilt/` 预编译），默认关闭，开启后载荷以 `O3P_ROOT_CHAIN=wacom`
  走第二条链。`tools/` 下的脚本本次仍未改动；发布 APK 与参考哈希见
  `README.zh-CN.md`、`docs/BUILD.zh-CN.md` 与 `release/SHA256SUMS.txt`。
- v4.1.2（2026-11-21）修复 O1 分析内核影子模式下自定义 `.ko` 选择被旧守卫拦下的
  问题，并放宽自定义 `.ko` 与已装管理器的配对；载荷、companion 与垫片与 v4.1.1
  相同（`libo3p.so` `4af538d9…`）。O1 自适应/自定义 `.ko` 仍未 O1 真机验证。
- v4.1.1（2026-11-18）是 companion-only 补丁（`/sys/fs/selinux/access` 响应
  `seqno` 改写），不改 `tools/` 脚本、载荷或其它发布产物。
- v4.1.0 在 v4.0.1 的发布线上增加 O1 内核模块模式（传统/自适应）、O1 自定义
  `.ko` 校验与 status companion v4；`tools/` 下的脚本当时亦未改动。
- v4.0.0.0 是历史身份/打包版本（液氧配色新图标与 UI + 主版本号），未改动
  `tools/` 下的脚本与载荷容器布局；其载荷与 v3.3.7.4 逐字节相同。
