# O1 / XRING KernelSU "shadow syscall table" design note

Status: **design + skeleton, not yet integrated**. Branch `o1-ksu-shadow`.
This document is public-safe: it contains no third-party binaries and no code copied
from the community launcher discussed in issue #2.

## 1. Problem

On XRING O1 (jinghu / dijun / violin, HyperOS OS4, kernel 6.18.21-android17-5),
`sys_call_table` lives in `.rodata` and is not writable through the mechanism the
KernelSU LKM uses on other devices: `ksu_patch_text()` builds a fixmap alias and
`copy_to_kernel_nofault()`s the new handler into the table page. On O1 that write
does not land (observed by testers as `-ENOSYS` for sySCalls from pid1/zygote/uid2000
once the LKM is loaded), and the LKM keeps its `sys_enter` tracepoint registered, so
the kernel is effectively bricked until reboot.

Additionally the O1 kernel only exposes `KALLSYMS_ALL=y` (no `kallsyms_lookup_name`),
but the o3root payload can relink an LKM so every undefined symbol becomes an
absolute address; that is how the stock LKM is loaded today.

## 2. Mechanism

Instead of patching the real `sys_call_table`, a small companion module keeps a
**shadow copy** of it and swaps the table pointer at dispatch time:

1. loader resolves, from the already-loaded KernelSU module and `/proc/kallsyms`:
   - `sys_call_table`, the real table;
   - KSU `ksu_syscall_dispatcher` and the free slot number it chose;
   - `ksu_patch_text`, `ksu_install_fd` (inside the KSU module image);
   - `invoke_syscall`, `__arm64_sys_setresuid`, `selinux_setprocattr`;
   - `&__tracepoint_sys_enter` and the `funcs` field offset;
   - target manager uid.
2. loader patches the `.data` configuration slots of `o3ksu_shadow.ko` (memfd +
   `finit_module`), then loads it.
3. module init:
   - *defuse*: save `__tracepoint_sys_enter.funcs`, write NULL (KSU's sys_enter
     hook stops rewriting syscall numbers) — this avoids the `-ENOSYS` window while
     the shadow table is being built;
   - copy `sys_call_table[0..468]` into the module's shadow array;
   - `shadow[dispatcher_slot] = ksu_dispatcher`; set `ready = 1`;
   - register a kprobe on `invoke_syscall`; when the table argument equals the real
     table, replace it with the shadow table;
   - register a kprobe on `__arm64_sys_setresuid`; when the manager app (target uid)
     calls `setresuid`, queue a `task_work` that runs in that task's context and
     calls KSU's `ksu_install_fd()`, so the manager gets its kernel fd;
   - restore `__tracepoint_sys_enter.funcs` (KSU's sys_enter hook is now needed so
     that hooked processes get their syscall number rewritten to `dispatcher_slot`).
4. Result: KSU dispatcher is reached through the shadow table; the real table page
   is never written, so O1's protection does not matter.

The optional `hide` layer (SELinux `setprocattr` interception) is described in
section 6 and is not needed for a first functional build.

## 3. Loader integration (payload side)

`payload/o3p.c` already has an ELF relinker (`ksu_patch`/`ksu_try_load`) used for the
KernelSU LKM. The shadow module reuses it:

1. `ksu_try_load()` loads the stock KSU LKM (relinked, vermagic flags match).
2. Immediately after `insmod`, load the shadow module: read `payload/shadow/o3ksu_shadow.ko`
   bytes, patch `o3_shadow_cfg` fields using the ELF symbol table, write a memfd,
   `finit_module`. The module's init defuses the tracepoint first, so the
   unstoppable window is limited to the time between the two `finit_module` calls.
3. New payload env switch `O3P_O1_SHADOW=1` (default in the O1 profile) enables the
   sequence; `O3P_NOKSU=1` remains the fallback.

Open item: the defuse write from the *module* happens after the module is loaded;
the gap between KSU insmod and shadow insmod should be minimized. If the gap proves
to be unstable, the payload can perform the defuse itself before loading the KSU LKM
is not possible (funcs is NULL then) — alternative: load both modules in one
`insmod` chain and accept a sub-100 ms window, or add a payload-side kernel write
primitive later.

## 4. Compatibility

The companion module is tied to the KernelSU LKM build it runs with:

- current target: official KernelSU **v3.3.1** LKM (375,328 B,
  `d848bcbeb3f4daffeea4b2ad2d70aac8f79211ce9f15f200dd87c7b8d68ebe30`), already embedded
  in `payload/build/libo3p.so` (v3.3.5);
- `ksu_install_fd` offset inside the module image (`+0x11500`) and its preceding
  magic (`0x6fbb3035`) are verified against that exact LKM; the loader should read
  the magic and fall back to `O3P_NOKSU` when it does not match;
- any KernelSU fork/version change requires re-deriving the offsets (see
  `payload/shadow/README.md`).

Device kernel compatibility: the module is built against the DDK `android17-6.18`
tree. Its vermagic is `6.18.32-4k-…` but, as on the KSU LKM, `same_magic()` only
compares the flags tail for modules with `__versions`, so it loads on 6.18.21.
The payload relinker converts all undefined symbols to absolute addresses, which
bypasses symbol CRC checks; the module therefore may use any kernel symbol exported
or not.

## 5. Verification plan (jinghu, needs tester)

1. **T0** baseline: app in stock mode, confirm current O1 skip-KSU behaviour still
   works.
2. **T1** kprobe sanity: as root, `echo 'p:o1t invoke_syscall' > kprobe_events`
   and check it fires; confirms `.text` patching is available (already strongly
   implied by the community result).
3. **T2** load stock KSU + shadow module: `KSU_DEFUSE`/`O3_SHADOW` markers in dmesg,
   `dmesg | grep -E 'KSUFD|O3SHADOW'`; then check `su -c id`, manager shows
   `LKM / Working`, SELinux still Enforcing.
4. **T3** stress: reboot loops, zygote restarts, `getenforce`; confirm no `-ENOSYS`
   burst and no `KSU_REBOOT_REQUIRED`.
5. **T4** module unload/reload: `rmmod o3ksu_shadow` restores the real table pointer
   (invoke_syscall kprobe removed) and the tracepoint funcs.

## 6. Optional SELinux hide layer

The real path used by the community launcher also hides KSU's `selinux_setprocattr`
activity from app-uid callers, which is why `getenforce` can stay Enforcing. Our
skeleton leaves this as TODO:

- kprobe on `selinux_setprocattr`; when `current_uid() >= 10000` and the written
  buffer contains `ksu:` / `ksu_`, replace the probed function with an `-EINVAL`
  stub (or set the syscall return value) and skip the real call;
- keep a list of KSU's internal SELinux hook function pointers (passed by the
  loader) and wrap them the same way;
- optional; enable via `O3_SHADOW_F_HIDE`.

Not implementing the hide layer means KSU may still work but `getenforce` could
change to Permissive / SELinux logs may show `ksu:` setprocattr attempts. This is
acceptable for a staging build.

## 7. Files

- `payload/shadow/o3ksu_shadow.c` — module skeleton (builds against DDK kdir);
- `payload/shadow/Makefile` — kbuild stub;
- `payload/shadow/README.md` — build, config-slot offsets, open items;
- loader/payload integration is TODO (see section 3).

## 8. Licensing

The module is an original clean-room implementation (GPL-2.0). The design was
derived from public KernelSU source and from black-box analysis of a community
launcher's *behaviour* (issue #2 attachments); no third-party code is copied and
no third-party binaries are redistributed.
