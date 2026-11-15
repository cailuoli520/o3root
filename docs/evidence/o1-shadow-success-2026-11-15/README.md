# O1 shadow-mode success — jinghu, 2026-11-15

First successful hardware run of the v3.3.7.2 **O1 shadow syscall-table** mode.
Reported by a community tester (two screenshots, no raw log file); the maintainer
has **not** independently repeated the run.

## Evidence

| file | sha256 | what it shows |
|---|---|---|
| `01-app-log.jpg` | `f7735008c777185a02f27daca0360bc93dfa114bceacc4116c20df4895187d4c` | O3 Root v3.3.7.2 LogBox: full payload sequence from `KALLSYMS_PATCH` to `payload exit=0`, with `O3SHADOW_LOAD rc=0` and `SELINUX_RESTORE rc=0 enforce=1`; SELinux row = Enforcing, KernelSU row = 已加载 |
| `02-ksu-manager.jpg` | `cd6ad340873959f6b2227d1b56f97bac8b9c9752b811d4a22354943752d0cda3` | KernelSU manager v3.3.1 (32680-5): **工作中 [越狱模式] / LKM**, kernel `6.18.21-android17-5-g284297031c53-abogki553682993-4k`, SELinux 强制执行 |

## Device / build

- Xiaomi Pad 7 Ultra (`jinghu`, model 25032RP42C), HyperOS `OS4.0.5.0.XOXCNXM`, Android 17
- fingerprint `Xiaomi/jinghu/jinghu:17/CP2A.260605.016/OS4.0.5.0.XOXCNXM:user/release-keys`
- kernel `6.18.21-android17-5-g284297031c53-abogki553682993-4k` (current O1 generation)
- app `v3.3.7.2` / versionCode 31, APK `sha256 4ec15644…641172`
- shim `o3ksu_shadow.ko` 19,288 B `sha256 1acab527…5b50`; payload `libo3p.so` 1,508,628 B `sha256 7dbef710…c16e`

## Log sequence (transcribed from 01-app-log.jpg)

```
KALLSYMS_PATCH found=4 missing=0
O3SHADOW_PREP got=6 uid=10265 table=0xfffffd4f36d60 inv=0xfffffd4fc15dfec suid=0xfffffd4fc05f0c4 tp=0xfffffd4fe866c38 treg=0xfffffd4fc61d838 tunreg=0xfffffd4fc61d98c
KSU_FORK chosen=tiann tag=1 src=env
KSU_BLOB v2 tag=1 len=375328 count=3 matched=1
KSU_BLOB len=375328 slide=0x14c000000 origin=builtin
KSU_TP_NOP_RELOC off=0x420 sym=1349 type=283 -> mov w0,#0 + R_AARCH64_NONE
KSU_TP_NOP n=1 off=0x22420
KSU_SE_NOP_RELOC off=0x148 sym=1232 type=283 -> mov w0,#0 + R_AARCH64_NONE
KSU_SE_NOP n=1 off=0x22148
KALLSYMS_PATCH found=225 missing=0
KSU_LOADER kallsyms found=225 missing=0
KSU_CODEPATCH skip
KSU_WROTE /data/local/tmp/o3p_ksu.ko 375328
KSU_EXEC done=1 status=0x0
KSU_INSMOD_OUT:[rc=0
]
★ KSU_MODULE LIVE
O3SHADOW_SYM got=5 disp=0xfffffd4f5bd20 nr=0xfffffd4f5d590a0 fd=0xfffffd4f5cc500 patch=0xfffffd4f5bd57c handler=0xfffffd4f5bc6c
O3SHADOW_CFG begin len=19288
O3SHADOW_CFG rc=0
O3SHADOW_FINIT done=1 status=0x0 rc=0 shim=1
O3SHADOW_LOAD rc=0 target_uid=10265 shim=1
SELINUX_RESTORE rc=0 enforce=1
ROOTD fork=11809 self=/data/local/tmp/o3p_17947...bin
ROOTD start pid=11809 uid=0 euid=0 sock=@o3p_rootd
ROOTD listening
ROOTD: accept fd=1
ROOTD: execute: id
ROOTD_OUT:[uid=0(root) gid=0(root) groups=0(root),1004(input),... context=u:r:shell:s0
]
Enforcing
--EXIT=0
★ UIDNOW uid=0 euid=0 gid=0
FULLROOT armed=1 fakekva=0xfffffd82fc96f000
== cleanup
done
payload exit=0
✔ O1 影子模式成功：KernelSU LKM 工作中，@o3p_rootd 常驻；正在打开 KernelSU 管理器（若仍显示旧状态，请强停管理器后重开）；请回传日志与 /data/local/tmp/o3shadow_report.txt
```

Manager screenshot: KernelSU v3.3.1 (32680-5), “工作中 [越狱模式]”, LKM, SELinux 强制执行.

## Scope / limits

Verified: the shadow flow works end-to-end once on the current O1 generation
(jinghu / OS4.0.5.0), KSU LKM loads behind the shim, the manager reports LKM
working, SELinux ends Enforcing, `@o3p_rootd` serves uid=0.

Not verified: reboot/re-run, manager `su`/authorization, module install (Zygisk/
LSPosed), legacy OS4.0.0.x generation, `dijun` / `violin`, second cold boot,
long-session stability. Tester is not technical enough to provide a raw log file
or more tests.

## Additional verbal reports (not evidence)

2026-11-15: after the pre-fix `v3.3.7` log in the same tester thread, a community
tester relayed "test passed" for v3.3.7.2. No screenshot, raw log or manager
screenshot was provided, and the device/build was not restated (the pre-fix log
in that thread came from `violin` / OS4.0.6.0). This is recorded as an
**unverified verbal report** only: it does not upgrade the evidence status, does
not count as a second hardware run, and the maintainer has still not reproduced
any O1 shadow run.
