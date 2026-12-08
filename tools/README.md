# tools

> English version: [`README.en.md`](README.en.md). 若中英文存在差异，以中文主版为准。

用于从 OTA 中提取内核、恢复符号、校验载荷常量的辅助脚本。它们都是普通 Python 3
脚本；输入从环境变量或 argv 读取（最初是针对某一份 OTA 写的，默认值体现了这点）。

| 脚本 | 用途 |
|---|---|
| `probe_payload.py <ota.zip>` | 读取 A/B OTA 的 `payload.bin` 头和 protobuf manifest，打印分区/操作结构（运行后会在当前工作目录生成已 gitignore 的 `ota_extract_manifest.bin` 缓存文件） |
| `extract_payload.py` | 从 OTA 提取 `boot`、`init_boot`、`vendor_boot`、`dtbo`、`vbmeta*`；逐分区校验 SHA-256 并写 `extract_summary.json`。环境/参数：`OTA_ZIP`、`OUTDIR`（`<ota.zip> [outdir]`） |
| `unpack_boot.py <boot.img>` | 解析 Android boot 镜像（v0–v4），打印头，写出 `kernel`、`ramdisk`、`second`、`dtb` |
| `check_hash.py <ota.zip>` | 研究用：确认 operation 的 `data_sha256` 覆盖的是存储（压缩后）块还是解压后数据 |
| `hash_payload.py <ota.zip> [expected_b64]` | 用 `payload_properties.txt` 的 `FILE_HASH` 校验 `payload.bin` 的 SHA-256 |
| `neighbor_lookup.py <symbol> [--delta N] [--require NAME] [--strict]` | 打印 vmlinux ELF 中 `symbol+N` 附近的符号并说明证据等级：符号有 `st_size` 时做真正的区间包含校验（`st_value <= target < st_value+size`），无 `st_size` 时退化为最近符号并警告（`--strict` 拒绝该回退）。`--require` 校验预期属主；`name source` 行说明名字来自 `.symtab` 原样（非 BTF 合成）。用于 `selinux_state - 7` 写的移植核对。需要 `pyelftools`（设 `PYELFTOOLS`） |
| `check_lkm_updates.py` | 用 SHA-256 比较 `payload/lkm/*.ko` 与各项目最新 GitHub release 的 `android17-6.18` aarch64 资产（含 v3.3.7.3 新增的 SukiSU-Nova；旧 SukiSU-Ultra 有意冻结、不检查更新）；加 `--fail-on-update` 时发现更新返回非 0 |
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
- **v4.4.0 状态**：`tools/` 下的离线分析脚本自 v4.0 起未改动；v4.4.0 发布 APK 与资产参考哈希见 [`../README.md`](../README.md)、[`../docs/guides/BUILD.md`](../docs/guides/BUILD.md) 与 [`../release/SHA256SUMS.txt`](../release/SHA256SUMS.txt)（历史上 v4.1.0 增加 O1 模块模式与 companion v4、v4.1.1 补 `access seqno`、v4.2.0 新增可选 Wacom 链资产、v4.3.2 增加 `enable_lsp` 门控与单 bit `execmem` 修复、v4.4.0 重构 App 状态与重构双栏布局，均未改动 `tools/`）。
