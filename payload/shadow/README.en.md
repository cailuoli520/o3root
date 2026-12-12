# o3ksu_shadow (v3.3.7.2+, carried through v4.4.2)

> Chinese primary: [`README.md`](README.md). If the two versions differ, the Chinese primary document is authoritative.

GPL-2.0 shim that makes the tiann KernelSU LKM usable on O1 (XRING), where the
real `sys_call_table` page cannot be patched. The shim keeps a private
469-entry syscall table in module memory, redirects `invoke_syscall` lookups to
it with a kprobe, and registers KSU's static `sys_enter` handler **last** — so
the real table is never written and a failure never opens the `-ENOSYS` window
(the LKM is unloaded again instead).

Shipped since **v3.3.7.2** and carried unchanged through **v4.4.2**. Enabled
automatically only on the two analysed O1 kernels (O1 shadow mode also explicitly
disables the experimental Wacom chain since v4.3.3). The shadow path has been
**community-tested once** (`jinghu` / OS4.0.5.0, 2026-11-15: SELinux Enforcing,
KernelSU manager shows the LKM working — see
[`../../docs/evidence/o1-shadow-success-2026-11-15/README.md`](../../docs/evidence/o1-shadow-success-2026-11-15/README.md)); the maintainer
has **not** independently verified it, and the legacy generation,
`dijun`/`violin`, reboot-retest and manager `su`/module operations remain
untested. Full design: [`../../docs/tech/O1_KERNELSU_SHADOW.en.md`](../../docs/tech/O1_KERNELSU_SHADOW.en.md).

## Build

Needs the DDK `android17-6.18` kdir (a normal app build does not — the built
`.ko` is committed):

```bash
make -C /path/to/ddk/kdir/android17-6.18 M="$PWD/payload/shadow" \
     ARCH=arm64 CROSS_COMPILE=aarch64-linux-gnu- LLVM=1 LLVM_IAS=1 CC=clang modules
llvm-strip --strip-debug payload/shadow/o3ksu_shadow.ko
# -> o3ksu_shadow.ko 19,288 B
#    sha256 1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50
```

`app/build.sh` copies the shim to `build/assets/o3ksu_shadow.ko` by default
(`SHADOW=1`; `SHADOW=0` builds an app without it, which then takes the rootd
fallback; `SHADOW_KO=...` overrides the source path).

## cfg v3

The payload passes `struct o3_shadow_cfg` as the module parameter via
`finit_module`. `aligned(8)`, 17 fields, **0x78 bytes**:

| offset | field | type | meaning |
|---|---|---|---|
| 0x00 | `magic` | u32 | `0x4f335348` (`"O3SH"`) |
| 0x04 | `version` | u32 | `3` |
| 0x08 | `target_uid` | u32 | manager uid |
| 0x0c | `dispatcher_slot` | u32 | unused (slot comes from `dispatcher_nr`) |
| 0x10 | `flags` | u32 | bit 0 = `O3_FLAG_INSTALL_FD` |
| 0x14 | `reserved` | u32 | 0 |
| 0x18 | `sys_call_table` | u64 | real table base |
| 0x20 | `dispatcher` | u64 | KSU `ksu_syscall_dispatcher` |
| 0x28 | `dispatcher_nr` | u64 | address of KSU `ksu_dispatcher_nr` (u32) |
| 0x30 | `install_fd` | u64 | KSU `ksu_install_fd` |
| 0x38 | `ksu_patch_text` | u64 | KSU table-write function (mirror) |
| 0x40 | `invoke_syscall` | u64 | redirect kprobe target |
| 0x48 | `setresuid` | u64 | `__arm64_sys_setresuid` |
| 0x50 | `setprocattr` | u64 | `__arm64_sys_setprocattr` |
| 0x58 | `tracepoint_sys_enter` | u64 | `__tracepoint_sys_enter` |
| 0x60 | `tp_register` | u64 | `tracepoint_probe_register_prio` |
| 0x68 | `tp_unregister` | u64 | `tracepoint_probe_unregister` |
| 0x70 | `ksu_sys_enter_handler` | u64 | KSU static handler |

Required: `sys_call_table`, `dispatcher`, `dispatcher_nr`, `invoke_syscall`,
`ksu_sys_enter_handler`, `tp_register`, `tracepoint_sys_enter`. The cfg magic
and version reject stale staging shims; `MODULE_VERSION` is `0.3.0`.

## Runtime sequence

Init (`o3_shadow_init`):

1. validate cfg magic/version and required pointers;
2. read the slot from `*dispatcher_nr`; reject 0 or `>= 469`;
3. copy all 469 real `sys_call_table` entries into `.bss`
   (`static unsigned long o3_shadow[469] __aligned(64)`);
4. write `dispatcher` into `o3_shadow[slot]`;
5. register the `invoke_syscall` kprobe (its pre-handler rewrites
   `regs->regs[2]` from the real table to the shadow copy);
6. optional: register a `ksu_patch_text` kprobe that mirrors KSU's 8-byte table
   writes into the shadow copy (the real page stays untouched);
7. optional (`O3_FLAG_INSTALL_FD`): register a `__arm64_sys_setresuid` kprobe
   that schedules a `task_work` to call `install_fd` after the native handler,
   checked against magic `0x6fbb3035`;
8. **last:** `tp_register(tracepoint_sys_enter, ksu_sys_enter_handler, NULL,
   INT_MIN)` — KSU's host handler goes live only after dispatch is redirected.

On any error the init unregisters what it registered and fails the load; the
payload then unloads the LKM (`O3SHADOW_ROLLBACK`). Exit unregisters the
`sys_enter` handler (`tp_unregister`) then the kprobes.

## Payload integration

The payload (`payload/o3p.c`) runs it only with `O3P_O1_SHADOW=1`:

- `o3_shadow_prepare()` — before the LKM load; resolves 6 symbols and stages
  the shim from `O3P_SHADOW_KO` (default `/data/local/tmp/o3ksu_shadow.ko`);
  marker `O3SHADOW_PREP got=6`;
- `ksu_try_load()` — neutralises the stock tiann v3.3.1 LKM's `CALL26` at
  `.init.text+0x420` in the in-memory copy (`KSU_TP_NOP`), then insmods;
- `o3_shadow_install()` — resolves 5 KSU symbols (`O3SHADOW_SYM got=5`),
  writes the cfg, `finit_module`s the shim (`O3SHADOW_LOAD rc=0`) and writes
  `/data/local/tmp/o3shadow_report.txt`;
- on failure: `o3_ksu_rollback()` → `delete_module("kernelsu")` →
  `O3SHADOW_ROLLBACK delete_module rc=... errno=...` → rootd fallback.

Env switches: `O3P_SELINUX_PROFILE=o1`, `O3P_KSU_FORK=tiann`,
`O3P_O1_SHADOW=1`, `O3P_O1_SHADOW_UID=<uid>`, `O3P_SHADOW_KO=<path>`.

## Compatibility

- **Kernels (exact match):** legacy
  `6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k` and current
  `6.18.21-android17-5-g284297031c53-abogki553682993-4k` (OS4.0.5.0 /
  4.0.6.0). Other O1 builds take the relaxed gate + rootd fallback.
- **KernelSU:** tiann v3.3.1 only — the shim needs that LKM's exported symbols,
  its `.init.text` `CALL26` site and its `ksu_patch_text` table-write behaviour.
- **Table:** 469 entries; slot read at load time.
- **Real `sys_call_table`:** never written (only the module's own `.bss` and
  hook registrations).

## Failure / rollback markers

`O3SHADOW_PREP_FAIL`, `O3SHADOW_SYM_MISSING`, `KSU_TP_NOP pattern_not_found`,
`O3SHADOW_LOAD rc!=0` (check `dmesg`), `O3SHADOW_ROLLBACK`. All of them end on
the rootd-only path — there is no `-ENOSYS` window by construction.

## Open items

1. Hardware validation on O1 (T1/T2 in [`../../docs/tech/O1_KERNELSU_SHADOW.en.md`](../../docs/tech/O1_KERNELSU_SHADOW.en.md)).
2. Re-derive the `CALL26` site / KSU slot / table size for any new kernel image.
3. Only tiann v3.3.1 is supported; other forks need a new cfg symbol set.
4. Long-session and unload/reload stability untested.
5. No concealment: both modules are visible in `/proc/modules`.
