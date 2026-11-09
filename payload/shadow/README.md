# o3ksu_shadow (staging)

Companion LKM for running the stock KernelSU LKM on XRING O1 devices where
the real `sys_call_table` page cannot be written by KSU's fixmap text-poke.
See `docs/O1_KERNELSU_SHADOW.md` for the design and integration plan.

Status: **staging (cfg v2), integrated in the payload loader
(`O3P_O1_SHADOW=1`), not yet verified on O1 hardware.** Do not ship in a
stable release until T0–T4 on `work/o1_issue2/shadow_build/` pass.

Verified build: 18,248 bytes, sha256
`366d8592c0a78b587b1df206e1f850e04a7225b3a156f592a8a60bf6f62467c4`
(2026-11-08, Debian clang 19 against the DDK `android17-6.18` tree).

## Build

```bash
# with the DDK android17-6.18 kernel build tree (see o3root docs):
make -C /opt/ddk/kdir/android17-6.18 M="$PWD" \
     ARCH=arm64 CROSS_COMPILE=aarch64-linux-gnu- \
     LLVM=1 LLVM_IAS=1 CC=clang modules
llvm-strip --strip-debug o3ksu_shadow.ko
```

Produces `o3ksu_shadow.ko` (relocatable, GPL-2.0, vermagic
`6.18.32-… SMP preempt mod_unload modversions aarch64`). The o3root payload
relinker converts all undefined symbols to absolute addresses before
`finit_module`, so the 6.18.32 vermagic + `__versions` CRCs do not matter
on the 6.18.21 device (same `same_magic()` rule as the KSU LKM).

## Loader-patched config (`o3_cfg`), cfg version 2

The `.ko` contains the global `o3_cfg` in `.data`; the loader locates it via
the ELF symtab and writes these fields before `finit_module` (little endian):

| offset | field | value |
|---|---|---|
| 0x00 | magic | `0x4f335348` ("O3SH") — required |
| 0x04 | version | `2` |
| 0x08 | target_uid | manager app uid; task_work triggers on its `setresuid` |
| 0x0c | dispatcher_slot | unused; slot is read from `dispatcher_nr` |
| 0x10 | flags | reserved (hide layer TBD) |
| 0x14 | reserved | 0 |
| 0x18 | sys_call_table | kernel `sys_call_table` VA |
| 0x20 | dispatcher | KSU `ksu_syscall_dispatcher` VA |
| 0x28 | dispatcher_nr | address of KSU's u32 `ksu_dispatcher_nr` |
| 0x30 | install_fd | KSU `ksu_install_fd` VA (magic checked at `-4`) |
| 0x38 | ksu_patch_text | KSU `ksu_patch_text` VA (shadow redirection) |
| 0x40 | invoke_syscall | kernel `invoke_syscall` VA |
| 0x48 | setresuid | `__arm64_sys_setresuid` VA |
| 0x50 | setprocattr | `selinux_setprocattr` VA (hide layer, unused now) |
| 0x58 | tracepoint_sys_enter | `&__tracepoint_sys_enter` VA |

Total size 0x60. Addresses come from `/proc/kallsyms` after lifting
`kptr_restrict` the same way the payload does for the KSU relink; the loader
runs one combined scan (8 names) right after the KSU LKM is live.

## Runtime sequence (cfg v2)

1. module init validates cfg magic/version and reads the real dispatcher slot
   from `*dispatcher_nr`;
2. saves and clears `__tracepoint_sys_enter.funcs` (defuse: no -ENOSYS window
   while the shadow is built);
3. copies `sys_call_table[0..468]` (469 × 8 = 3752 bytes) into the module
   `.bss`, then overwrites the copied dispatcher slot with `dispatcher`;
4. registers a kprobe on `invoke_syscall`; the pre-handler replaces the table
   argument with the shadow table when it equals the real one (x2 argument);
5. registers a kprobe on `ksu_patch_text`: future KSU `len==8` writes to the
   real table are redirected to the same index of the shadow table and the
   real page is never touched;
6. restores the tracepoint funcs;
7. queues a task_work on manager `setresuid` that calls KSU
   `ksu_install_fd()` (`install_fd`, magic `0x6fbb3035` at `-4`).

Module exit unregisters the probes and restores the saved tracepoint funcs.

## Payload integration (done)

`payload/o3p.c` gained `O3P_O1_SHADOW` support:

- `O3P_O1_SHADOW=1` — after a successful `ksu_load()` run
  `o3_shadow_install()`;
- `O3P_SHADOW_KO=path` — shim module (default
  `/data/local/tmp/o3ksu_shadow.ko`);
- `O3P_O1_SHADOW_UID=uid` — manager uid override; when unset the loader stats
  the known manager dirs (`me.weishu.kernelsu`, `com.sukisu.ultra`,
  `com.rifsxd.ksunext`);
- the built-in KernelSU fork must be the tiann v3.3.1 LKM
  (`O3P_KSU_FORK=tiann`) because the symbol/dispatcher/install_fd ABI is
  version-specific; `O3P_NO_KSU`/`O3P_NOKSU` remain supported fallbacks.

v2 is two-phase: `o3_shadow_prepare()` (before KSU load) reads/relinks the shim
and resolves the kernel symbols; `o3_shadow_install()` (after `KSU_MODULE LIVE`)
does one kallsyms scan for the KSU symbols, patches `o3_cfg` and
`finit_module()`s it. On failure `o3_ksu_rollback()` deletes the `kernelsu`
module so its tracepoint cannot cause an `-ENOSYS` storm, and
`/data/local/tmp/o3shadow_report.txt` captures modules/enforce/uptime.

Loader markers: `O3SHADOW_PREP`, `O3SHADOW_BEGIN`, `O3SHADOW_SYM got=…`,
`O3SHADOW_LOAD rc=…`, `O3SHADOW_ROLLBACK`; failures: `O3SHADOW_KO_MISSING`,
`O3SHADOW_RELINK_FAIL`, `O3SHADOW_PREP_FAIL`, `O3SHADOW_SYM_MISSING`,
`O3SHADOW_CFG_FAIL`.

## Open items / TODO

- [x] `ksu_patch_text` redirection: write len==8 table patches into the shadow
      entry and fake success for KSU, keeping the real page untouched.
- [x] loader integration in `payload/o3p.c` (`O3P_O1_SHADOW=1`).
- [ ] verify `o3_cfg` patch path and `finit_module` on O1 (T2 in the design
      doc); the loader currently passes 6 of 8 symbols as required, allowing
      `setresuid`/`tracepoint` to be optional.
- [ ] SELinux hide layer (intercept app-uid `selinux_setprocattr` writes of
      `ksu:` so `getenforce` stays Enforcing); cfg `flags` bit 0.
- [ ] reachability of the module's own text for kprobes; verify on O1.
- [ ] unload/reload and `KSU_REBOOT_REQUIRED` fallback policy in the payload.
- [ ] re-derive the `ksu_install_fd` offset/magic for any KSU build other than
      tiann v3.3.1; loader-side magic check + graceful fallback to
      `O3P_NOKSU=1`.
