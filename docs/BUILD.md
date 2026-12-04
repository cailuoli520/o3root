# Build

> Chinese translation: [`BUILD.zh-CN.md`](BUILD.zh-CN.md) — a translation of this file; if the two disagree, this English file is authoritative.

The project does **not** use Gradle. Everything is plain `javac` + Android SDK
build tools + NDK, driven by shell scripts so the output is easy to inspect and
modify.

> **Automated contributors:** read [`AGENTS.md`](../AGENTS.md) for invariants and
> build traps, and run `bash scripts/verify.sh` before committing. When the
> environment below is set, verify also rebuilds the payload and the APK and
> compares their hashes/version.

## Prerequisites

| component | tested | notes |
|---|---|---|
| JDK | 17 / 21 / 27 | `javac`, `keytool`; the app targets Java 17 |
| Python | 3.10+ | `pyelftools` needed only for `relink_ksu.py` / `mksymtab.py` |
| Android SDK build-tools | r34 | `aapt2`, `d8`, `zipalign`, `apksigner` |
| `android.jar` | platform 34 (ext12) | compile SDK for the app |
| Android NDK | r26+ (r28c tested) | only to build the native payload |
| Shizuku jars | 13.1.5 | `dev.rikka.shizuku:{api,provider,aidl,shared}` |
| OS | Linux / macOS / Windows | on Windows use Git Bash; scripts auto-pick `.exe` |

## 1. Toolchain

```bash
bash scripts/fetch-toolchain.sh          # downloads into .toolchain/
```

It fetches:

- `android.jar` from `platform-34-ext12_r01.zip` (Google)
- `build-tools_r34` for the current OS
- Shizuku 13.1.5 `api`, `provider`, `aidl`, `shared` AARs from Maven Central
- `pyelftools` into `.toolchain/pylib`

If you are offline, put the same files under `.toolchain/` manually — see
`scripts/fetch-toolchain.sh` for the expected names.

## 2. Environment

```bash
cp scripts/env.example.sh env.sh
$EDITOR env.sh
. ./env.sh
```

The example file documents every variable. The important ones:

```sh
ANDROID_JAR=.../android.jar
BUILD_TOOLS=.../build-tools/34.0.0
SHIZUKU_JARS=.../shizuku          # dir with the four *-classes.jar
NDK_CC=.../aarch64-linux-android35-clang      # or .cmd on Windows
KEYSTORE=.../release.p12
KS_PASS=...
KEY_ALIAS=...
KEY_PASS=...
PAYLOAD=.../payload/build/libo3p.so           # default is this
```

## 3. Payload

```bash
bash payload/build-payload.sh
# build/o3p.bin      97,152 B (payload)
# build/libo3p.so    2,135,876 B (payload + four LKMs, blob v2 trailer)
```

`build-payload.sh` only needs `NDK_CC`. The four KernelSU-family LKMs are in
`payload/lkm/` (tiann 375,328 B, KernelSU-Next 473,552 B, SukiSU-Ultra 569,752 B,
SukiSU-Nova 619,984 B); the default output matches the reference build in
`release/o3root2-v4.2.0.apk` (`libo3p.so` 2,135,876 B, `sha256 59b396a8…`)
and `o3p.bin` 97,152 B (`sha256 00cea326…`). v4.1.0 rebuilt the payload for the
status-companion staging (`O3P_COMPANION_KO`) and the O1 fork-selection
plumbing; v4.1.1 and v4.1.2 shipped that same payload (companion-only and
app-picker-only changes), and v4.2.0 rebuilds the same default-chain source
(no code change) and adds the optional `O3P_ROOT_CHAIN=wacom` branch; the
four-LKM container and the shadow shim are unchanged. The
reclaim **v2** stage is still the v3.3.7.4 one — a multi-round reclaim engine
(`O3P_ROUNDS`, `O3P_ROUNDMS`, `O3P_CHURN_ROUND`), a pipe engine for whole-8-KiB
page coverage (`O3P_RECLAIM=1`, `O3P_PIPES`) that is selected automatically
after `BAD_OFFSET_REPAIR`, and the `SAFE_ABORT` zombie-hold contract — on top of
the v3.3.7.3 four-fork container and the v3.3.7.2 O1 shadow-shim loader
(`O3P_O1_SHADOW`, deferred `sys_enter` registration). The success-rate
optimisation stays frozen at this configuration
(`docs/research/SUCCESS-RATE.md`); v4.0.1 shipped the same payload sizes for the
status-only companion. The previous v3.3.7.3
payload was `libo3p.so` 2,128,828 B (`sha256 ef581602…`) / `o3p.bin` 90,104 B
(`sha256 7cd3bb5c…`), v3.3.7.2 was `libo3p.so` 1,508,628 B
(`sha256 7dbef710…`) / `o3p.bin` 89,912 B, v3.3.6 was `1,496,860 B`
(`sha256 36a56153…`), the v3.3.5 payload `1,496,668 B` (`sha256 fef5e065…`);
v3.3 (`sha256 c98a9ced…`) and v3.2 (previous payload `e479e539…`) stay in git
history at tags `v3.3` / `v3.2`.

The O1 shadow shim is built separately (it is **not** part of `libo3p.so`):

```bash
make -C /path/to/ddk/kdir/android17-6.18 M="$PWD/payload/shadow" \
     ARCH=arm64 CROSS_COMPILE=aarch64-linux-gnu- LLVM=1 LLVM_IAS=1 CC=clang modules
llvm-strip --strip-debug payload/shadow/o3ksu_shadow.ko
# -> payload/shadow/o3ksu_shadow.ko  19,288 B, sha256 1acab527…
```

It needs the DDK `android17-6.18` kdir (the built `.ko` is committed, so a
normal app build does not need the DDK). `app/build.sh` copies the shim to
`build/assets/o3ksu_shadow.ko` unless `SHADOW=0` (default `SHADOW=1`; override
the source path with `SHADOW_KO=…`). An app built without the asset logs the
missing-shim fallback and uses the rootd-only path on O1. Design and cfg
contract: `docs/O1_KERNELSU_SHADOW.md` and `payload/shadow/README.md`.

The status companion is built the same way from `payload/companion/`
(`make KDIR=… ARCH=arm64 LLVM=1 LLVM_IAS=1 CC=clang` + `llvm-strip
--strip-debug`; the DDK tree rejects the `modules` target, so use the default
target). The public v4.3.2 release ships it at 256,344 B, sha256
`a3989ffcc8b11cca60c6c26d066bef59d0189f8448d5f47b63df49532b43ff40`, with the
compat gate described in `docs/COMPANION-COMPATIBILITY.md`. v4.3.2 ships the
compatibility gate and the system_server/self single-bit `PROCESS__EXECMEM`
clear (same-width hex); the wacom helper `o3w` is unchanged at 34,056 B /
`feca62b7…` and the wacom chain forwards `O3P_COMPANION_PARAM` to
`ksu_relink`. v4.3.0/v4.3.1 were internal builds and were never in
`release/`. The previous public release v4.2.1 shipped companion v9
(237,752 B, `d6ea2d72…`); v4.1.1 shipped 224,496 B (`4c6eb682…`) and v4.1.0
built 222,256 B (`e0413879…`).
`app/build.sh` always stages the committed `.ko` as `assets/o3selhide.ko`
(`COMPANION_KO=…` overrides the source; a missing file fails the build), and
the app passes it to the payload as `O3P_COMPANION_KO`; the payload loads it
with `finit_module` after the root proof and before KernelSU.

The optional wacom-chain assets are **committed prebuilts**, not built by the
payload script: `payload/o3w/prebuilt/` contains `o3w` (34,056 B, `sha256
feca62b7…`), `fixcred.ko` (192,960 B, `sha256 f4f34e53…`), `fsfix.ko`
(189,280 B, `sha256 d4f618a1…`) and `ksu_relink` (11,768 B, `sha256
5e1dffc0…`). Their source is `payload/o3w/o3w.c`; design, build history and
the M5 result are in `docs/research/CVE-2026-99491.md`. `app/build.sh` copies
them into `build/assets/` when `payload/o3w/prebuilt` exists (`WACOM_PRE=…`
overrides the source directory). The directory is optional for the build, but
if it is absent the App reports the wacom assets as missing and the toggle is
unavailable; keep the committed prebuilts in sync with the APK.

v3.1/v3.1.1 only add Java sources (`CustomKo`, `KoResult`, `KoChoice`,
`KoReadTask`, `KoApplyTask`, `ClickPickKo`, `LongClearKo`) plus
`ko_validate()`/`O3P_CUSTOM_KO` in the payload; the two build commands above
are unchanged. v3.2 adds `BuildInfo` (version + console switch) and
`ClickCopyLog`, and makes the LogBox selectable/copyable. The test variant is
built with `BETA=1` plus `BETA_VERSION`/`BETA_CODE` (defaults
`4.3.2-o1-test`/40303; the generated manifest falls back to
`3.2.1-console`/18 when they are unset), generating
`build/gen/BuildInfo.java` and `build/AndroidManifest.xml` with a hidden
`ConsoleActivity`; the stable build compiles the tracked `BuildInfo.java`
(`CONSOLE=false`, `O1_SHADOW=true`, `4.3.2`) and excludes
`ConsoleActivity.java`/`ConsoleGate.java`.
`VERIFY_BETA=1 bash scripts/verify.sh` builds and checks both variants.

v3.3 adds the experimental O1 (XRING) kernel profile: the payload picks the
`selinux_state` link address at runtime from `uname().release` or
`O3P_SELINUX_PROFILE` (`SELINUX_PROFILE kernel=… base=… src=env|uname`), and
`Main.checkFirmware()` accepts `dijun` / `jinghu` / `violin` with an analysed
O1 kernel string. v3.3.6 splits that profile into the two kernel generations:
legacy OS4.0.0.x
(`6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k`, `sha256 0d9917ca…`)
keeps `selinux_state 0xffffffc082958630`, while OS4.0.5.0 / OS4.0.6.0
(`6.18.21-android17-5-g284297031c53-abogki553682993-4k`, `sha256
1a971c83…`) uses `0xffffffc082959630`; the payload carries both constants and
selects one from the release string, and the gate accepts both. The current
generation was statically analysed on 2026-11-14; its shadow path has one
community run on 2026-11-15 (`jinghu` / OS4.0.5.0: SELinux Enforcing, manager
shows the LKM working), while the rootd path has not been run there. Testers
reported v3.3.5 failed on it because its payload only had the
legacy constant. v3.3.5 made the O1 profile set `O3P_NOKSU=1` because the
KernelSU LKM's `sys_call_table` page patch cannot land under the O1 EL2
hypervisor (the page is read-only); v3.3.7.2 adds the **shadow syscall-table**
path for the two analysed kernels instead: the payload neutralises two `CALL26`
sites in the in-memory LKM copy (its `sys_enter` registration and its own
late-load `setenforce(true)`; markers `KSU_TP_NOP` / `KSU_SE_NOP`), loads the
LKM, then `o3ksu_shadow.ko` redirects
`invoke_syscall` to a private table and only then registers KSU's handler
(markers `KSU_TP_NOP`, `O3SHADOW_PREP got=6`, `O3SHADOW_SYM got=5`,
`O3SHADOW_LOAD rc=0`; manager opens, SELinux Enforcing). If the shim is
missing or fails, the payload unloads KernelSU (`O3SHADOW_ROLLBACK`) and the
run continues on the rootd-only fallback from v3.3.5: root from `@o3p_rootd`,
no manager, SELinux Permissive. The shadow path is **community-tested once**
(`jinghu` / OS4.0.5.0, 2026-11-15: SELinux Enforcing, manager shows the LKM
working — `docs/evidence/o1-shadow-success-2026-11-15/`); the maintainer has not
repeated it, and the legacy generation, reboot-retest and manager
`su`/module operations remain untested. The legacy rootd path is community-
tested only (issue #2, `jinghu`); see `docs/TESTING_O1.md`. v4.1.0 adds the
**Traditional/Adaptive** module mode (Traditional = tiann default; Adaptive =
fork selected from the installed manager, experimental) and the O1 custom-`.ko`
path (`O1LkmValidator`, OK/WARN/FAIL), and stages the status companion before
KernelSU (`O3P_COMPANION_KO`); v4.1.2 fixes the app-side O1 custom-`.ko`
picker. v4.2.0 additionally stages the optional wacom assets and adds the
default-OFF "Experimental Wacom kernel chain" toggle (`yingtian` only; hidden
on O1). The current public release is 4.3.2 (versionCode 40302); the test
variant is `BETA=1 BETA_VERSION=4.3.2-o1-test BETA_CODE=40303 bash app/build.sh`
(versionName `4.3.2-o1-test`, versionCode 40303, hidden console).

You can run the payload directly on the device (root/shell):

```sh
adb push build/libo3p.so /data/local/tmp/o3p.bin
adb shell 'chmod 755 /data/local/tmp/o3p.bin && /data/local/tmp/o3p.bin 10000 14000 300 1 6 1 8000 800'
```

Arguments: `NFILL g_pairs g_delay g_mode g_att g_reps g_churn g_chwait`
(defaults above are the validated ones; `g_att` is the number of UAF attempts).

## 4. App

```bash
bash app/build.sh
# build/o3root2.apk
```

It compiles the Java sources, dexes them, links resources (including
`assets/ksu-manager.apk`, `assets/o3ksu_shadow.ko` and, since v4.1.0,
`assets/o3selhide.ko`), packs the payload as `lib/arm64-v8a/libo3p.so`,
zipaligns and signs.

If you have no keystore yet:

```bash
keytool -genkeypair -keystore release.p12 -storetype PKCS12 \
  -alias o3root -keyalg RSA -keysize 4096 -validity 3650 \
  -storepass 'change-me' -keypass 'change-me' -dname 'CN=O3 Root'
```

## 5. Install and run

1. Device: enable Developer options → USB debugging; install **Shizuku**
   (or ShizukuX) and start it in **shell mode** (Wireless debugging or ADB).
   Verify the server:
   `ps -A -o UID,LABEL,ARGS | grep shizuku_plus_server` → `2000 u:r:shell:s0`.
2. Install the APK. MIUI sometimes refuses: `INSTALL_FAILED_USER_RESTRICTED`.
   Either allow "Install via USB" in Developer options, or on a rooted device
   `pm install -r -d /data/local/tmp/o3root2.apk`.
3. Open the app. It shows Shizuku / SELinux / KernelSU state and performs a
   firmware gate (kernel release + `yingtian`/`lhasa` fingerprint). Grant the
   Shizuku permission when asked. The optional **Experimental Wacom kernel
   chain** toggle (v4.2.0, default off, `yingtian` only) switches Continue from
   the default chain to the experimental wacom chain.
4. Press **Continue to UID 0** and wait. A successful run logs
   `★ UIDNOW uid=0`, `KSU_INSMOD_OUT:[rc=0]`, `★ KSU_MODULE LIVE`,
   then opens the KernelSU manager. With the wacom toggle on, the shape is
   short: `WACOM_CHAIN rc=0` then `WACOM_KSU_LIVE=1`, KernelSU live, and
   `/proc/filesystems` must still start with `nodev sysfs`. On the two analysed
   O1 kernels v4.2.0 runs the shadow mode with the **Traditional** (default) or **Adaptive**
   module mode and loads the status companion first (`COMPANION load rc=0`,
   `o3selhide:` lines), then logs `KSU_TP_NOP n=1 off=0x…`,
   `O3SHADOW_PREP got=6`, `O3SHADOW_SYM got=5`, `O3SHADOW_LOAD rc=0` before
   the manager opens and SELinux ends Enforcing. If you see
   `O3SHADOW_ROLLBACK`, KernelSU was unloaded again and the run falls back to
   the rootd-only O1 path: `SELWRITE target=0x…959629` (current OTA) or
   `0x…958629` (legacy), `ENFORCE:[0]`, `★ UIDNOW uid=0`, the `@o3p_rootd`
   lines and `FULLROOT armed=1` — see `docs/TESTING_O1.md`. Two reclaim-stage
   outcomes are documented, not failures (introduced in v3.3.7.4, unchanged in
   v4.1.1/v4.1.2 and on the default chain in v4.2.0): `SAFE_ABORT reason=…
   zombie=1 reboot_required=1` (payload refused to reap an unowned timer tree;
   the app shows `重启设备后重试` and blocks runs until the reboot changes
   `boot_id`, and one abnormal reboot may appear while rebooting) and
   `BAD_OFFSET_REPAIR … -> pipe coverage` (the attempt switched to the pipe
   engine automatically).
5. If the built-in KernelSU manager is missing, the button becomes
   **Install KernelSU manager** and installs the bundled APK (you must accept
   the system installer prompts).

## Verifying

```sh
adb shell 'grep kernelsu /proc/modules; getenforce; id'
# kernelsu 192512 1 - Live 0x0000000000000000 (O)
# Enforcing                 (v3; legacy O3P_SELDIRTY=1 ends Permissive)
# uid=0(root) ... context=u:r:ksu:s0   (only if KSU granted shell root)
```

The app's LogBox shows every payload stage; its `日志` filter (全部 / 重要 /
关键) only changes what is displayed — 复制 and **Export log** always use the
complete log. **Export log** now writes
`Android/data/o3.st.root1/files/o3root-log-*.log` and opens the system share
sheet with that file through the read-only `o3.st.root1.logs` ContentProvider.

## Troubleshooting

| symptom | fix |
|---|---|
| `固件门禁未通过` | kernel/fingerprint mismatch — see `docs/ARCHITECTURE.md` (kernel profile) |
| `VERDICT NO_RECLAIM` repeatedly | race is probabilistic; press Continue again (or reboot), usually succeeds in 1–6 attempts |
| `SAFE_ABORT reason=… zombie=1 reboot_required=1` | v3.3.7.4 `SAFE_ABORT` contract (unchanged through v4.1.1/v4.1.2, default chain in v4.2.0): the payload holds a zombie instead of reaping a task whose timer tree references an unowned page. Reboot, then retry — the app blocks runs (`重启设备后重试`) until `boot_id` changes; one abnormal reboot may appear while rebooting (expected) |
| `BAD_OFFSET_REPAIR … -> pipe coverage` | the forged node landed outside the skb window; the attempt switched to the pipe engine automatically — recovery, not a failure |
| `O3SHADOW_ROLLBACK` | O1 shadow shim failed to load; KernelSU was unloaded and the run continued on the rootd-only path — check the `O3SHADOW_*` line above, reboot before retrying |
| Network dead after loading KernelSU | only with legacy `O3P_SELDIRTY=1`: `policycap` polluted + Enforcing — `su -c setenforce 0` or reboot (v3 default keeps `policycap` clean) |
| Shizuku `root mode` instead of shell | start Shizuku in adb/wireless-debug mode on a device without `su`; root mode is rejected by the chain |
| `INSTALL_FAILED_USER_RESTRICTED` | allow install-via-USB, or root `pm install` |
| `KSU_CODEPATCH … -2` | the `setenforce` relocation was not found (unique-scan fallback failed) — check the LKM/build |

## Reproducibility

Reference build (v4.3.2, `release/o3root2-v4.3.2.apk`):

- APK `14,673,800` bytes
- `sha256 ec852e3872e6c995f1b161e1c04e0d13888d3f1e00f4fde2285afa56f3066538`
- versionCode 40302 / versionName `4.3.2`; package `o3.st.root1`. It uses the
  same official signer as v4.2.1 (CN=Ennea O3V2 Patched, certificate SHA-256
  `454260ca9c4d6b5b5b457acff29344c29f4ca559c594860347e861c6f1c09953`), so it
  upgrades in place; `release/SHA256SUMS.txt` lists it.
- companion `assets/o3selhide.ko` (also
  `payload/companion/o3selhide.ko`) `256,344` bytes, `sha256
  a3989ffcc8b11cca60c6c26d066bef59d0189f8448d5f47b63df49532b43ff40`; the
  wacom helper `assets/o3w` is `34,056` bytes, `sha256
  feca62b745524d00a7b6161c5e4303e23a6680355862325cf3062b0cdcf806a2`. The
  embedded payload, shadow shim and four-LKM container are byte-identical to
  v4.2.1.
- Verified scope: one `yingtian` cold boot with the wacom chain and an LSPosed
  soft reboot; Duck Build 1159 reports SELinux and LSPosed CLEAR, with
  `system_server/self execmem` and `apk_data execute` DENIED/DENIED and
  DirtySepolicy compatibility=OK, Invalid=0; 春秋 Native check-Eros 4.6.4
  leaves only the USB-debugging warning (the former `dsp_bypass
  system_server/self scrubbed verdict` is gone); Maple was observed at
  335/335. Duck still reports 2 DANGER (Dangerous Apps, TEE) / 2 WARNING /
  20 READY — those are third-party/device verdicts, so the detector is not
  fully CLEAN.

v4.2.1 (`release/o3root2-v4.2.1.apk`, `14,665,608` bytes,
`sha256 3ddfe6e10778d0b3f4637f5c9df37b0d7605bc8c5d64aeb3c8c5a6eca150b4fa`,
versionCode 40210) was the previous public release: a companion-only v9 patch
(companion `237,752` bytes, `sha256 d6ea2d72…`) with the same payload, shadow
shim and wacom assets.

Previous reference build (v4.2.0, `release/o3root2-v4.2.0.apk`):

- APK `14,661,512` bytes
- `sha256 a7e9746acd94303e4c98bfa8d6e87630247f0140db8e0b2b66e0b0fa2d5e3f85`
- versionCode 40200 / versionName `4.2.0`; v4.2.0 adds the optional,
  default-OFF wacom chain (`payload/o3w/`, App toggle) as a second root path.
  The default chain is the same source as v4.1.2, rebuilt: the four-LKM
  container, shadow shim and companion are unchanged, and the reclaim /
  `SAFE_ABORT` configuration is frozen
- payload `libo3p.so` `2,135,876` bytes (with the stock LKMs),
  `sha256 59b396a86f69058486d9b3b6ce4d77cf1e4f4adeabbfd4d8895fba7cffbac5cd`;
  `o3p.bin` `97,152` bytes, `sha256
  00cea326195635c3b7fc304134e9b4e7c80ce2da95b5123c7f4cc0a70ca02e05`.
- shadow shim `assets/o3ksu_shadow.ko` (also `payload/shadow/o3ksu_shadow.ko`)
  `19,288` bytes,
  `sha256 1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50`.
- status companion `assets/o3selhide.ko` (also
  `payload/companion/o3selhide.ko`) `224,496` bytes,
  `sha256 4c6eb682ca93efa851c7555b5066cb446b97c3fdb3d525e0709ec1fe7b0be213`
  (unchanged from v4.1.1/v4.1.2).
- wacom-chain assets, staged as `assets/o3w`, `assets/fixcred.ko`,
  `assets/fsfix.ko` and `assets/ksu_relink`: `o3w` `34,416` bytes, `sha256
  5aeaa02b379c013c0a27de10bdc8a9916c593af79a4161250e3df4aeeb720b42`;
  `fixcred.ko` `192,960` bytes, `sha256
  f4f34e530975a94a440625107b555de014be7e324301d0b9a610f0b11799cfc9`;
  `fsfix.ko` `189,280` bytes, `sha256
  d4f618a1fec0a575e6768bbe57a3e54efcd88adb1ddffc7474c2f77ede25e6a8`;
  `ksu_relink` `11,768` bytes, `sha256
  5e1dffc0aa4e5f3c0241ae31f865cc05235a4af692cbd0bf70231661fd4fd0fe`.
Previous release v4.1.2 (`release/o3root2-v4.1.2.apk`, `14,456,469` bytes,
`sha256 5b6db51f73cfcd49e8f943731c674e87a20dc4eb53bd43e936017706943a62b8`,
versionCode 40102 / versionName `4.1.2`) is an app-only O1 custom-`.ko` picker
fix: same payload, four-LKM container, shadow shim and companion as v4.1.1.
The v4.0.1 build added the status-only companion (payload `libo3p.so`
2,134,284 B / `o3p.bin` 95,560 B — same hashes as v4.1.0/v4.1.1; companion 211,440 B,
`sha256 3dcbe41b…`). v4.0.0.0 (`release/o3root2-v4.0.0.0.apk`, 14,341,716 B,
`sha256 0068c417…`) was a packaging/identity release with a byte-identical
v3.3.7.4 payload (`libo3p.so` 2,132,836 B, `sha256 9f174f12…`; `o3p.bin`
94,112 B, `sha256 fb296b0c…`). Previous stable v3.3.7.4
  (`release/o3root2-v3.3.7.4.apk`, 14,415,444 B, `sha256 6d36561d…`, tag
  `v3.3.7.4`, withdrawn) embeds the same payload; v3.3.7.3
  (`release/o3root2-v3.3.7.3.apk`, 14,407,252 B,
  `sha256 069c6d9f…`, tag `v3.3.7.3`) embeds the older `2,128,828` B payload
  (`sha256 ef581602…`) and `90,104` B `o3p.bin` (`sha256 7cd3bb5c…`);
  v3.3.7.2 (`release/o3root2-v3.3.7.2.apk`, 14,255,700 B, `sha256 4ec15644…`)
  embeds the older `1,508,628` B payload (`sha256 7dbef710…`); v3.3.6
  (`release/o3root2-v3.3.6.apk`, 14,243,344 B, `sha256 c53bc16b…`) embeds the
  older `1,496,860` B payload (`sha256 36a56153…`); v3.3.5
  (`release/o3root2-v3.3.5.apk`, 14,243,344 B, `sha256 28dd6652…`) embeds
  `1,496,668` B (`sha256 fef5e065…`); v3.3 (`sha256 c98a9ced…`) stays in git
  history at tag `v3.3`.

The O1 test build (v3.3.5-o1-test, `release/test/o3root2-v3.3.5-o1-test.apk`)
is historical: `14,247,440` B /
`sha256 405158cc9fbbd140da1ef38a83d8590e47a09b5480265554c54c3fa18a5ee6a8`,
and its payload only carries the legacy O1 constant, so it fails on OS4.0.5.0 /
OS4.0.6.0. No v4.x test APK is published; `VERIFY_BETA=1` builds the next local-only
test variant (`4.2.0-o1-test`, versionCode 40201) without publishing it.
The earlier O1 test build (`v3.3.4-o1-test`, `sha256 1a298929…`) stays as history.

The APK hash above pins the committed artifact. `app/build.sh` re-zips with
fresh entry timestamps and re-signs, so a rebuild from identical sources
yields a different APK hash even though the dex, resources and `libo3p.so`
are unchanged; compare those instead when checking a rebuild.
