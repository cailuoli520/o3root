# o3ksu_shadow (skeleton)

Companion LKM for running the stock KernelSU LKM on XRING O1 devices where
the real `sys_call_table` page cannot be written by KSU's fixmap text-poke.
See `docs/O1_KERNELSU_SHADOW.md` for the design and integration plan.

Status: **skeleton, not integrated, not tested on hardware.** Do not ship.

## Build

```bash
# with the DDK android17-6.18 kernel build tree (see o3root docs):
make -C /opt/ddk/kdir/android17-6.18 M="$PWD" \
     ARCH=arm64 CROSS_COMPILE=aarch64-linux-gnu- \
     LLVM=1 LLVM_IAS=1 CC=clang modules
```

Produces `o3ksu_shadow.ko` (~10–15 KB, relocatable, GPL-2.0, vermagic
`6.18.32-… SMP preempt mod_unload modversions aarch64`). The o3root payload
relinker converts all undefined symbols to absolute addresses before
`finit_module`, so the 6.18.32 vermagic + `__versions` CRCs do not matter
on the 6.18.21 device (same `same_magic()` rule as the KSU LKM).

## Loader-patched config (`o3_cfg`)

The `.ko` contains the global `o3_cfg` in `.data`; the loader locates it via
the ELF symtab and writes these fields before `finit_module` (little endian):

| offset | field | value |
|---|---|---|
| 0x00 | magic | `0x4f335348` ("O3SH") — required |
| 0x04 | version | `1` |
| 0x08 | target_uid | manager app uid |
| 0x0c | dispatcher_slot | KSU free slot number |
| 0x10 | flags | reserved (hide layer TBD) |
| 0x18 | sys_call_table | runtime VA |
| 0x20 | dispatcher | KSU `ksu_syscall_dispatcher` VA |
| 0x28 | ksu_base | KernelSU module memory base (`.text` base) |
| 0x30 | ksu_patch_text | KSU `ksu_patch_text` VA (optional) |
| 0x38 | invoke_syscall | kernel `invoke_syscall` VA (optional; falls back to symbol) |
| 0x40 | setresuid | `__arm64_sys_setresuid` VA |
| 0x48 | setprocattr | `selinux_setprocattr` VA (hide layer, unused now) |
| 0x50 | tracepoint_sys_enter | `&__tracepoint_sys_enter` VA |

Addresses come from `/proc/kallsyms` after lifting `kptr_restrict` the same
way the payload does for the KSU relink. `ksu_base` is the module image base
(`/proc/modules` address minus section offset, or resolved symbol minus its
offset in the same LKM file).

## Runtime sequence

1. module init validates cfg magic/version;
2. saves and clears `__tracepoint_sys_enter.funcs` (defuse: no -ENOSYS window
   while the shadow is built);
3. copies `sys_call_table[0..468]` into the module `.bss`, then overwrites the
   dispatcher slot with `ksu_dispatcher`;
4. registers kprobe on `invoke_syscall`; the pre-handler replaces the table
   argument with the shadow table when it equals the real one;
5. restores the tracepoint funcs;
6. logs `ksu_patch_text` calls (redirection TODO);
7. queues a task_work on manager `setresuid` that calls KSU
   `ksu_install_fd()` (`ksu_base+0x11500`, magic at `+0x114FC`).

Module exit unregisters the probes and restores the saved tracepoint funcs.

## Open items / TODO

- [ ] `ksu_patch_text` redirection: write len==8 table patches into the shadow
      entry and fake success for KSU, keeping the real page untouched.
- [ ] SELinux hide layer (intercept app-uid `selinux_setprocattr` writes of
      `ksu:` so `getenforce` stays Enforcing).
- [ ] reachability of the module's own text for kprobes: the module must be
      loaded in a memory range that kprobe can patch; verify on O1.
- [ ] unload/reload and `KSU_REBOOT_REQUIRED` fallback policy in the payload.
- [ ] loader: extend `payload/o3p.c` `ksu_try_load()` to (a) insmod the KSU
      LKM, (b) patch cfg + `finit_module` this module in the same process to
      minimize the defuse window; add `O3P_O1_SHADOW=1` and keep
      `O3P_NOKSU=1` as fallback.
- [ ] verify `ksu_install_fd` offset/magic only for KSU v3.3.1 LKM; add a
      loader-side magic check and graceful fallback for other builds.

## Licensing

Original GPL-2.0 code. The design was derived from public KernelSU source and
from black-box behavioural analysis of a community launcher; no third-party
code or binary is included.
