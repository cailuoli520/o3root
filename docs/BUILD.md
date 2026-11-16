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
# build/o3p.bin      94,112 B (payload)
# build/libo3p.so    2,132,836 B (payload + four LKMs, blob v2 trailer)
```

`build-payload.sh` only needs `NDK_CC`. The four KernelSU-family LKMs are in
`payload/lkm/` (tiann 375,328 B, KernelSU-Next 473,552 B, SukiSU-Ultra 569,752 B,
SukiSU-Nova 619,984 B); the default output matches the reference build in
`release/o3root2-v4.0.0.0.apk` (`libo3p.so` 2,132,836 B, `sha256 9f174f12…`)
and `o3p.bin` 94,112 B (`sha256 fb296b0c…`), byte-identical to v3.3.7.4
(v4.0.0.0 is a packaging/identity release). The v3.3.7.4 payload added the
**reclaim v2** stage — a multi-round reclaim engine (`O3P_ROUNDS`,
`O3P_ROUNDMS`, `O3P_CHURN_ROUND`), a pipe engine for whole-8-KiB page coverage
(`O3P_RECLAIM=1`, `O3P_PIPES`) that is selected automatically after
`BAD_OFFSET_REPAIR`, and the `SAFE_ABORT` zombie-hold contract — on top of the
v3.3.7.3 four-fork container and the v3.3.7.2 O1 shadow-shim loader
(`O3P_O1_SHADOW`, deferred `sys_enter` registration). v4.0.0.0 ships this
payload unchanged and freezes the success-rate optimisation at this
configuration (`docs/research/SUCCESS-RATE.md`). The previous v3.3.7.3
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

v3.1/v3.1.1 only add Java sources (`CustomKo`, `KoResult`, `KoChoice`,
`KoReadTask`, `KoApplyTask`, `ClickPickKo`, `LongClearKo`) plus
`ko_validate()`/`O3P_CUSTOM_KO` in the payload; the two build commands above
are unchanged. v3.2 adds `BuildInfo` (version + console switch) and
`ClickCopyLog`, and makes the LogBox selectable/copyable. The test variant is
built with `BETA=1` plus `BETA_VERSION`/`BETA_CODE` (defaults
`3.2.1-console`/18; the verify-only variant is `4.0.0.0-o1-test`/40001), generating
`build/gen/BuildInfo.java` and `build/AndroidManifest.xml` with a hidden
`ConsoleActivity`; the stable build compiles the tracked `BuildInfo.java`
(`CONSOLE=false`, `O1_SHADOW=true`, `4.0.0.0`) and excludes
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
tested only (issue #2, `jinghu`); see `docs/TESTING_O1.md`. The stable version
is 4.0.0.0
(versionCode 40000); the test variant is
`BETA=1 BETA_VERSION=4.0.0.0-o1-test BETA_CODE=40001 bash app/build.sh`
(versionName `4.0.0.0-o1-test`, versionCode 40001, hidden console).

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
`assets/ksu-manager.apk` and, by default, `assets/o3ksu_shadow.ko`), packs the
payload as `lib/arm64-v8a/libo3p.so`, zipaligns and signs.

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
   Shizuku permission when asked.
4. Press **Continue to UID 0** and wait. A successful run logs
   `★ UIDNOW uid=0`, `KSU_INSMOD_OUT:[rc=0]`, `★ KSU_MODULE LIVE`,
   then opens the KernelSU manager. On the two analysed O1 kernels v4.0.0.0
   keeps the v3.3.7.2 shadow mode (payload byte-identical to v3.3.7.4) and
   logs `KSU_TP_NOP n=1 off=0x…`,
   `O3SHADOW_PREP got=6`, `O3SHADOW_SYM got=5`, `O3SHADOW_LOAD rc=0` before
   the manager opens and SELinux ends Enforcing. If you see
   `O3SHADOW_ROLLBACK`, KernelSU was unloaded again and the run falls back to
   the rootd-only O1 path: `SELWRITE target=0x…959629` (current OTA) or
   `0x…958629` (legacy), `ENFORCE:[0]`, `★ UIDNOW uid=0`, the `@o3p_rootd`
   lines and `FULLROOT armed=1` — see `docs/TESTING_O1.md`. Two reclaim-stage
   outcomes are documented, not failures (introduced in v3.3.7.4, unchanged in
   v4.0.0.0): `SAFE_ABORT reason=…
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
| `SAFE_ABORT reason=… zombie=1 reboot_required=1` | v3.3.7.4 `SAFE_ABORT` contract (unchanged in v4.0.0.0): the payload holds a zombie instead of reaping a task whose timer tree references an unowned page. Reboot, then retry — the app blocks runs (`重启设备后重试`) until `boot_id` changes; one abnormal reboot may appear while rebooting (expected) |
| `BAD_OFFSET_REPAIR … -> pipe coverage` | the forged node landed outside the skb window; the attempt switched to the pipe engine automatically — recovery, not a failure |
| `O3SHADOW_ROLLBACK` | O1 shadow shim failed to load; KernelSU was unloaded and the run continued on the rootd-only path — check the `O3SHADOW_*` line above, reboot before retrying |
| Network dead after loading KernelSU | only with legacy `O3P_SELDIRTY=1`: `policycap` polluted + Enforcing — `su -c setenforce 0` or reboot (v3 default keeps `policycap` clean) |
| Shizuku `root mode` instead of shell | start Shizuku in adb/wireless-debug mode on a device without `su`; root mode is rejected by the chain |
| `INSTALL_FAILED_USER_RESTRICTED` | allow install-via-USB, or root `pm install` |
| `KSU_CODEPATCH … -2` | the `setenforce` relocation was not found (unique-scan fallback failed) — check the LKM/build |

## Reproducibility

Reference build (v4.0.0.0, `release/o3root2-v4.0.0.0.apk`):

- APK `14358100` bytes
- `sha256 b48fe2e465e930b45a2f778ca7f28004cc01644894034b6df7c283bdc7b4ce1f`
- versionCode 40000 / versionName `4.0.0.0`; the payload and shim below are
  byte-identical to v3.3.7.4 — v4.0.0.0 only re-packages the APK (new launcher
  icon, major version identity) and freezes the success-rate optimisation
- payload `libo3p.so` `2,132,836` bytes (with the stock LKMs),
  `sha256 9f174f122d474bd133665805681dea451f6aaaacc45045d0aa1555e49d8364fd`;
  `o3p.bin` `94,112` bytes, `sha256
  fb296b0c16b7b5b5305d501183a05dc6aafbac296600adb0f2897642ce799ed1`.
- shadow shim `assets/o3ksu_shadow.ko` (also `payload/shadow/o3ksu_shadow.ko`)
  `19,288` bytes,
  `sha256 1acab5279d6649a3401189d54b9e3687c5b0b27cda17eacaad02c1f4cd125b50`.
The v3.3.7.4 payload change is reclaim v2 (multi-round engine, pipe coverage,
`SAFE_ABORT` zombie hold); the app is renamed **Oxygen Root** and adds the
device header lines, the display-only LogBox filter and the log share sheet.
v4.0.0.0 ships that payload byte-identically and only re-packages the APK
(new launcher icon, versionCode 40000). Previous stable v3.3.7.4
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
OS4.0.6.0. No v4.0.0.0 test APK is published; `VERIFY_BETA=1` builds the next
test variant (`4.0.0.0-o1-test`, versionCode 40001) without publishing it. The
earlier O1 test build (`v3.3.4-o1-test`, `sha256 1a298929…`) stays as history.

The APK hash above pins the committed artifact. `app/build.sh` re-zips with
fresh entry timestamps and re-signs, so a rebuild from identical sources
yields a different APK hash even though the dex, resources and `libo3p.so`
are unchanged; compare those instead when checking a rebuild.
