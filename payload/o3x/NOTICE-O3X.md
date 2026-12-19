# O3X CVE-2026-143204 C-port provenance (experimental)

- Source reference: `ChaYeWuu/XRING-CVE-2026-143204`, commit `da5b123b8c1db76ffd40aa1efedaa3ea47c87a12`, file `native/p2_ksu5.c`.
- Upstream license: Apache License 2.0 (see `LICENSE-APACHE-2.0` in this directory). Modified source retains the license; this is a separate experimental payload unit, not part of v4.4.3 release assets or the default O3 chain.
- Target adaptation only: gc3cd730ba182 beta yingtian (`6.18.21-android17-5-gc3cd730ba182-abogki587179908-4k`). Link-time constants were changed to the target ELF values; timing defaults were changed to leak 20 us / exploit 20 us.
- `O3X_NO_EXTERNAL_LOADER` excludes the XRING-specific `/data/local/tmp/ksu_loader.exe` and `ksu_patched.ko` path. The experimental unit does **not** yet reuse O3's `o3p.c` LKM/companion handoff and does **not** yet provide a third `O3P_ROOT_CHAIN` entry or App gating.

## Validation status

- Builds with the repository NDK r28c aarch64-linux-android35 clang as a static ELF.
- First device run before probes: exited before any hazard (`CREDPTR 0`).
- Second device run with XRING Apache `p2_trace.sh` probes: reached reproducibility gate `root=1`, obtained a 2 MiB-aligned candidate slide from pipe recovery, read a cred pointer and pcoff, then failed with `SRF node=0` and entered quarantine with hazardous descriptors retained. This is a partial trigger/leak observation, **not** a successful write or root.
- Root cause to address in the next iteration: XRING's older C harness expects an external trace setup and reads the last trace fields without filtering its own process; `sbr` was observed with `node=0`, and pcoff must come from a getuid issued on the chosen CPU by this process. Replace with self-contained probe registration, own-task filtering, trace reset/quiesce and separate enforce then cap phases, as in the target-matched reference design. Retry only after a clean reboot.
- Not yet verified: `__sock_wfree` enforcing write, `sock_rfree` per-CPU cap_effective write, persistence after reboot, LKM handoff. Do not enable this as an App option or publish it.
