# Build

> Chinese primary: [`BUILD.md`](BUILD.md). If the two versions differ, the Chinese primary document is authoritative.

The project does **not** use Gradle. Everything is plain `javac` + Android SDK
build tools + NDK, driven by shell scripts so the output is easy to inspect and
modify.

> **Automated contributors:** read [`AGENTS.md`](../../AGENTS.md) for invariants and
> build traps, and run `bash scripts/verify.sh` before committing. When the
> environment below is set, verify also rebuilds the payload and the APK and
> compares their hashes/version. Release history lives in [`CHANGELOG.en.md`](../../CHANGELOG.en.md).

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
# payload/build/o3p.bin      native payload ELF
# payload/build/libo3p.so    2,137,860 B (payload + four LKMs, blob v2 trailer; sha256 f164cca6…)
#                            (companion and Wacom assets are packaged separately, see §3.6 / §3.7)
```

`build-payload.sh` only needs `NDK_CC`. The four KernelSU-family LKMs live in `payload/lkm/` (tiann v3.3.1 375,328 B, KernelSU-Next 473,552 B, legacy SukiSU-Ultra 569,752 B, SukiSU-Nova 619,984 B); default `libo3p.so` matches the reference hash in `scripts/verify.sh` (`f164cca6d2cffd5cae961318042c6f4c292fee15f7a29178997a7c5cca45ec15`, reverted to KernelSU v3.3.1 and the 248-symbol table to avoid upstream `tiann/KernelSU#4093`; exploit logic unchanged). Reclaim v2 stays frozen at 8/10 (`../research/SUCCESS_RATE.en.md`).

## 3.5 O1 shadow shim (`o3ksu_shadow.ko`)

The O1 shadow mode needs a kernel-module shim (`payload/shadow/o3ksu_shadow.ko`, 19,288 B, sha256 `1acab527…`), which can be rebuilt with the DDK `android17-6.18` kernel tree:

```bash
make -C /path/to/ddk/kdir/android17-6.18 M="$PWD/payload/shadow" \
     ARCH=arm64 CROSS_COMPILE=aarch64-linux-gnu- LLVM=1 LLVM_IAS=1 CC=clang modules
llvm-strip --strip-debug payload/shadow/o3ksu_shadow.ko
```

`app/build.sh` copies it to `build/assets/o3ksu_shadow.ko` unless `SHADOW=0` (`SHADOW_KO=…` overrides). Design details: [`../tech/O1_KERNELSU_SHADOW.en.md`](../tech/O1_KERNELSU_SHADOW.en.md) and [`../../payload/shadow/README.en.md`](../../payload/shadow/README.en.md).

## 3.6 Status companion (`o3selhide.ko`)

`payload/companion/o3selhide.ko` (262,304 B, sha256 `7a98a70737ee7270ab9dd39d65e3e26964e7f1b0e6a4850706c99f3fa1a0a543`, updated in v4.4.3; v4.3.2–v4.4.2 was 256,344 B, `a3989ffc…`) provides status faking, `hide_self`, `filter_ksu`, `access` seqno rewrite, `selinux_inode_setxattr` label normalization, and user-toggleable `enable_lsp` handling (see [`../tech/COMPANION.en.md`](../tech/COMPANION.en.md)):

```bash
make -C payload/companion KDIR=/path/to/ddk/kdir/android17-6.18 \
     ARCH=arm64 LLVM=1 LLVM_IAS=1 CC=clang
```

`app/build.sh` stages it as `assets/o3selhide.ko` (`COMPANION_KO=…` overrides).

## 3.7 Optional Wacom chain assets

`payload/o3w/prebuilt/` commits four prebuilt assets copied into `build/assets/` by `app/build.sh` (`WACOM_PRE=…` overrides): `o3w` (36,792 B, sha256 `a0cc2e94…`, built from `payload/o3w/o3w.c` with `O3B_PROFILE` for HyperOS Beta `gc3cd730ba182`, `verified=0`), `fixcred.ko` (192,960 B, `f4f34e53…`), `fsfix.ko` (192,024 B, `008d958a…`), and `ksu_relink` (11,768 B, `5e1dffc0…`). See [`../tech/ARCHITECTURE.en.md`](../tech/ARCHITECTURE.en.md) and [`../research/CVE-2026-99491.en.md`](../research/CVE-2026-99491.en.md) for porting and build notes.

Direct on-device payload execution (root/shell):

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
2. Install the APK (prefer `adb install --no-incremental -r app/o3root2.apk` during testing). MIUI sometimes refuses with `INSTALL_FAILED_USER_RESTRICTED`: enable "Install via USB" in Developer options, or use `pm install -r -d /data/local/tmp/o3root2.apk` on a rooted device.
3. Open **Oxygen Root**. The UI renders the 5-row status card and firmware gate; tapping the button to grant Shizuku permission refreshes state only — **tap the button again** to launch the payload.
4. Press **Continue to UID 0** and wait (20–120 s typical).
   - **Default chain (legacy O3 `g805aa6adea19` on `yingtian` / `lhasa`)**: logs `★ UIDNOW uid=0`, `COMPANION load rc=0`, `KSU_INSMOD_OUT:[rc=0]`, `★ KSU_MODULE LIVE`, then opens the manager with SELinux `Enforcing`. Reclaim v2 may log `BAD_OFFSET_REPAIR … -> pipe coverage` or `SAFE_ABORT … reboot_required=1` (reboot required before retry). Automatically disabled with no silent fallback on HyperOS Beta kernel `gc3cd730ba182`.
   - **Optional Wacom chain (default OFF on legacy O3; sole feasible path on Beta kernel `gc3cd730ba182`)**: runs `o3w`, disables custom `.ko` selection, and logs `FS_RESTORE OK`, `COMPANION_MODULE_LIVE=1`, `WACOM_CHAIN rc=0`, and `WACOM_KSU_LIVE=1` (locally hardware-tested on `yingtian` legacy and `yingtian` beta; `lhasa` beta stays static-only). The Options card also exposes a user-visible companion hiding switch (default ON on legacy O3, default OFF on Beta, locked OFF on O1).
   - **O1 profile (`dijun` / `jinghu` / `violin`)**: analysed kernels run shadow mode (**Wacom is disabled on O1 shadow mode since v4.3.3**); loose kernels or `O3SHADOW_ROLLBACK` fall back to `@o3p_rootd` (Permissive, no manager). See [`TESTING_O1.en.md`](TESTING_O1.en.md).
5. If the built-in KernelSU manager is missing, the button becomes
   **Install KernelSU manager** and installs the bundled `v3.3.1 (32680)` APK (you must accept
   the system installer prompts). If upgrading from v4.4.2 with KernelSU `v3.3.2 (32767)` manager already installed, uninstall `v3.3.2` manually first and then install the bundled `v3.3.1` manager (the mixed `3.3.2` manager + `3.3.1` LKM state shows a red banner with no navigation tabs).

## Verifying

```sh
adb shell 'grep kernelsu /proc/modules; getenforce; id'
# kernelsu 192512 1 - Live 0x0000000000000000 (O)
# Enforcing                 (v3; legacy O3P_SELDIRTY=1 ends Permissive)
# uid=0(root) ... context=u:r:ksu:s0   (only if KSU granted shell root)
```

The app's LogBox shows every payload stage; its `日志` filter (`全部` / `重要` /
`关键`) only changes what is displayed — **复制** and **导出日志** (200,000-char cap) write
`Android/data/o3.st.root1/files/o3root-log-*.log` through the read-only `o3.st.root1.logs` ContentProvider, while **诊断包** bundles in-memory logs, full `run.log`, `o3w.log`, and `o3shadow_report.txt` into a single shareable file.

## Troubleshooting

| symptom | fix |
|---|---|
| `固件门禁未通过` | kernel/fingerprint mismatch — see [`../tech/ARCHITECTURE.en.md`](../tech/ARCHITECTURE.en.md) (kernel profile) |
| `VERDICT NO_RECLAIM` repeatedly | race is probabilistic; press Continue again (or reboot), usually succeeds in 1–6 attempts |
| `SAFE_ABORT reason=… zombie=1 reboot_required=1` | v3.3.7.4 `SAFE_ABORT` contract (unchanged through v4.1.1/v4.1.2, default chain in v4.2.0): the payload holds a zombie instead of reaping a task whose timer tree references an unowned page. Reboot, then retry — the app blocks runs (`重启设备后重试`) until `boot_id` changes; one abnormal reboot may appear while rebooting (expected) |
| `BAD_OFFSET_REPAIR … -> pipe coverage` | the forged node landed outside the skb window; the attempt switched to the pipe engine automatically — recovery, not a failure |
| `O3SHADOW_ROLLBACK` | O1 shadow shim failed to load; KernelSU was unloaded and the run continued on the rootd-only path — check the `O3SHADOW_*` line above, reboot before retrying |
| Network dead after loading KernelSU | only with legacy `O3P_SELDIRTY=1`: `policycap` polluted + Enforcing — `su -c setenforce 0` or reboot (v3 default keeps `policycap` clean) |
| Shizuku `root mode` instead of shell | start Shizuku in adb/wireless-debug mode on a device without `su`; root mode is rejected by the chain |
| `INSTALL_FAILED_USER_RESTRICTED` | allow install-via-USB, or root `pm install` |
| `KSU_CODEPATCH … -2` | the `setenforce` relocation was not found (unique-scan fallback failed) — check the LKM/build |

## Reproducibility & beta variants

Current reference release (**v4.4.4**, [`release/o3root2-v4.4.4.apk`](../../release/o3root2-v4.4.4.apk)):

- APK `14,702,472` bytes, sha256 `c99d215a64fd0c4ee344192b9e8758204b7c214f248c0a8eb8091a4c46ada58b`, versionCode `40404` / versionName `4.4.4`, official signer `CN=Ennea O3V2 Patched` (`454260ca9c4d6b5b5b457acff29344c29f4ca559c594860347e861c6f1c09953`).
- Payload & native assets: `libo3p.so` (`2,137,860 B`, `f164cca6…`, reverted to KernelSU v3.3.1 in v4.4.3, bit-identical to v4.4.1 with NDK r28c API 28); updated in v4.4.3: `assets/o3selhide.ko` (`262,304 B`, `7a98a707…`), `assets/o3w` (`36,792 B`, `a0cc2e94…`), `assets/ksu-manager.apk` (`13,637,206 B`, `b4a059ac…`, v3.3.1 / `32680`); unchanged: `assets/o3ksu_shadow.ko` (`19,288 B`, `1acab527…`), `fixcred.ko` (`192,960 B`), `fsfix.ko` (`192,024 B`), `ksu_relink` (`11,768 B`). Older release hashes live in [`../../CHANGELOG.en.md`](../../CHANGELOG.en.md) and [`../../release/SHA256SUMS.txt`](../../release/SHA256SUMS.txt).
- Local test variant (with hidden root console, not published):
  `BETA=1 BETA_VERSION=4.4.4-o1-test BETA_CODE=40405 bash app/build.sh`
  Check both stable and beta builds via `VERIFY_BETA=1 bash scripts/verify.sh`.
- Because `app/build.sh` re-zips with fresh timestamps and re-signs, compare `classes*.dex`, `lib/arm64-v8a/libo3p.so`, and `assets/` hashes rather than the outer APK hash when verifying a rebuild.
