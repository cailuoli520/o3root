#!/usr/bin/env bash
# O3 Root repository self-check.
#
# Static checks (always): shell/Python syntax, required files, KernelSU symbol
# table count, release APK checksum, tracked secrets, and a scan of every file
# (including binaries) for device identifiers / host paths / credentials.
#
# Optional builds (only when their environment is configured):
#   NDK_CC=...                                  rebuild payload, compare sha256
#   ANDROID_JAR/BUILD_TOOLS/SHIZUKU_JARS/...    rebuild APK, check version
#   VERIFY_BETA=1                               also build the test variant and
#                                               check version 4.4.4-o1-test
set -uo pipefail
cd "$(dirname "$0")/.." || exit 1

PY=${PY:-python3}
if ! command -v "$PY" >/dev/null 2>&1; then
  echo "FAIL: python interpreter '$PY' not found (set PY=python or PY=python3)" >&2
  exit 1
fi

fail=0
ok()   { printf '  ok    %s\n' "$*"; }
bad()  { printf '  FAIL  %s\n' "$*"; fail=1; }
note() { printf '  --    %s\n' "$*"; }

echo "== syntax"
while IFS= read -r f; do
  if bash -n "$f" 2>/dev/null; then ok "bash $f"; else bad "bash $f"; fi
done < <(find app payload scripts -name '*.sh' -type f 2>/dev/null | sort)

while IFS= read -r f; do
  if "$PY" -c 'import ast,sys; ast.parse(open(sys.argv[1], encoding="utf-8").read())' "$f" 2>/dev/null; then
    ok "py   $f"
  else
    bad "py   $f"
  fi
done < <(find app payload scripts tools -name '*.py' -type f -not -path '*/build/*' 2>/dev/null | sort)

echo "== required files"
for f in \
  AGENTS.md README.md README.en.md CHANGELOG.md CHANGELOG.en.md \
  SECURITY.md SECURITY.en.md LICENSE NOTICE.md NOTICE.en.md \
  third_party/NOTICE.md third_party/NOTICE.en.md \
  app/AndroidManifest.xml app/build.sh app/src/o3/st/root1/Main.java \
  app/src/o3/st/root1/LongClearKo.java app/src/o3/st/root1/O1Warning.java \
  app/src/o3/st/root1/BuildInfo.java \
  app/src/o3/st/root1/KernelPolicy.java \
  app/src/o3/st/root1/CompanionPolicy.java \
  app/src/o3/st/root1/CompanionWarning.java \
  app/src/o3/st/root1/ClickCopyLog.java app/src/o3/st/root1/ConsoleEntry.java \
  app/src/o3/st/root1/ConsoleGate.java app/src/o3/st/root1/ConsoleActivity.java \
  payload/o3p.c payload/mk_payload.py payload/build-payload.sh \
  payload/ksu/ksu_symtab.h payload/ksu/mksymtab.py payload/ksu/relink_ksu.py \
  payload/lkm/lkm-aarch64-android17-6.18_kernelsu.ko \
  payload/lkm/aarch64-next-android17-6.18_kernelsu.ko \
  payload/lkm/sukisu-aarch64-android17-6.18.ko \
  payload/lkm/sukisu-nova-aarch64-android17-6.18.ko \
  docs/guides/BUILD.md docs/guides/BUILD.en.md \
  docs/guides/SECURITY.md docs/guides/SECURITY.en.md \
  docs/guides/TESTING_O1.md docs/guides/TESTING_O1.en.md \
  docs/guides/MIRRORS.md docs/guides/MIRRORS.en.md \
  docs/tech/ARCHITECTURE.md docs/tech/ARCHITECTURE.en.md \
  docs/tech/PROFILES.md docs/tech/PROFILES.en.md \
  docs/tech/O1_KERNELSU_SHADOW.md docs/tech/O1_KERNELSU_SHADOW.en.md \
  docs/tech/COMPANION.md docs/tech/COMPANION.en.md \
  docs/tech/PRIOR_ART.md docs/tech/PRIOR_ART.en.md \
  docs/research/README.md docs/research/README.en.md \
  docs/research/CVE-2026-99491.md docs/research/CVE-2026-99491.en.md \
  docs/research/SELINUX_HIDE.md docs/research/SELINUX_HIDE.en.md \
  docs/research/SUCCESS_RATE.md docs/research/SUCCESS_RATE.en.md \
  docs/ops/AGENT_HANDOFF.md docs/ops/PUBLISH.md \
  docs/history/README.md \
  docs/history/exploration/ALTERNATIVE_ROOT_DIRECTIONS.md \
  docs/history/exploration/CVE-2026-98260_FEASIBILITY.md \
  docs/history/exploration/OTA_4.0.16_KERNEL_REPORT.md \
  docs/history/milestones/ROOT_ACHIEVED_OS4.0.16.md \
  docs/history/milestones/V3_SINGLE_REAP_DESIGN.md \
  docs/history/logs/DEVLOG_v1.5_to_v4.1.md \
  docs/history/logs/HANDOFF_ARCHIVE_v2_to_v4.2.md \
  payload/README.md payload/README.en.md \
  payload/shadow/README.md payload/shadow/README.en.md \
  tools/README.md tools/README.en.md \
  experiments/README.md
do
  if [ -f "$f" ]; then ok "$f"; else bad "missing $f"; fi
done

echo "== doc links and hygiene"
"$PY" - <<'PY'
import os, re, sys
from pathlib import Path

root = Path('.').resolve()
bad = 0

zh_files = []
for dirpath, dirnames, filenames in os.walk(root):
    dirnames[:] = [d for d in dirnames if d not in ('.git', 'build')]
    for fn in filenames:
        if fn.endswith('.zh-CN.md'):
            zh_files.append(Path(dirpath, fn).relative_to(root).as_posix())
if zh_files:
    print('  FAIL  legacy .zh-CN.md files remain:', zh_files)
    bad = 1
else:
    print('  ok    no *.zh-CN.md files')

bilingual_bases = [
    'README', 'CHANGELOG', 'SECURITY', 'NOTICE',
    'third_party/NOTICE',
    'payload/README', 'payload/shadow/README', 'tools/README',
    'docs/guides/BUILD', 'docs/guides/SECURITY', 'docs/guides/TESTING_O1', 'docs/guides/MIRRORS',
    'docs/tech/ARCHITECTURE', 'docs/tech/PROFILES', 'docs/tech/O1_KERNELSU_SHADOW',
    'docs/tech/COMPANION', 'docs/tech/PRIOR_ART',
    'docs/research/README', 'docs/research/CVE-2026-99491',
    'docs/research/SELINUX_HIDE', 'docs/research/SUCCESS_RATE',
]
missing_pairs = [b for b in bilingual_bases if not (root / f'{b}.md').is_file() or not (root / f'{b}.en.md').is_file()]
if missing_pairs:
    print('  FAIL  incomplete bilingual pairs:', missing_pairs)
    bad = 1
else:
    print('  ok    all %d bilingual doc pairs present' % len(bilingual_bases))

leak_re = re.compile(r'work/(?:ktool|selhide|cve99491|yingtian_verify|sukisu_nova|selinux_hide|o1_vmlinux)|[A-Za-z0-9_-]+\.zh-CN\.md')
link_re = re.compile(r'\[[^\]]*\]\(([^)]+)\)')

broken = []
leaks = []
for dirpath, dirnames, filenames in os.walk(root):
    dirnames[:] = [d for d in dirnames if d not in ('.git', 'build')]
    for fn in filenames:
        if not fn.endswith('.md'):
            continue
        p = Path(dirpath, fn)
        rel = p.relative_to(root).as_posix()
        if rel.startswith('docs/history/') or rel.startswith('docs/evidence/') or rel.startswith('release/RELEASE_NOTES_'):
            continue
        in_fence = False
        for lineno, line in enumerate(p.read_text(encoding='utf-8').splitlines(), 1):
            stripped = line.lstrip()
            if stripped.startswith('```'):
                in_fence = not in_fence
                continue
            if leak_re.search(line):
                leaks.append(f'{rel}:{lineno}: {line.strip()}')
            if in_fence:
                continue
            # Strip inline code spans before checking markdown links.
            clean_line = re.sub(r'`[^`]*`', '', line)
            for m in link_re.finditer(clean_line):
                target = m.group(1).strip()
                if not target or target.startswith(('#', 'http://', 'https://', 'mailto:')):
                    continue
                target_path = target.split('#', 1)[0]
                if not target_path:
                    continue
                resolved = (p.parent / target_path).resolve()
                if not resolved.exists():
                    broken.append(f'{rel}:{lineno}: {target}')

if leaks:
    print('  FAIL  stale .zh-CN.md / local work/ paths in active docs:')
    for item in leaks[:20]:
        print('       ', item)
    bad = 1
else:
    print('  ok    no stale .zh-CN.md / local work/ leaks in active docs')

if broken:
    print('  FAIL  broken relative links in active docs:')
    for item in broken[:20]:
        print('       ', item)
    bad = 1
else:
    print('  ok    no broken relative links in active docs')

sys.exit(1 if bad else 0)
PY
[ $? -eq 0 ] || fail=1

echo "== KernelSU symbol table"
cnt=$("$PY" - <<'PY' 2>/dev/null
import re
s = open('payload/ksu/ksu_symtab.h', encoding='utf-8').read()
print(len(re.findall(r'\{"[^"]+",\s*0x[0-9a-fA-F]+ULL\}', s)))
PY
)
if [ "$cnt" = "248" ]; then ok "ksu_symtab.h has 248 entries"; else bad "ksu_symtab.h entries: ${cnt:-?} (expected 248)"; fi

echo "== release checksums"
"$PY" - <<'PY'
import glob, hashlib, os, sys
bad = 0
for d in ('release', 'release/beta', 'release/test'):
    sums_path = os.path.join(d, 'SHA256SUMS.txt')
    if not os.path.exists(sums_path):
        continue
    entries = []
    for line in open(sums_path, encoding='utf-8'):
        line = line.strip()
        if not line:
            continue
        want, name = line.split()
        entries.append((want, name.lstrip('*')))
    apks = sorted(os.path.basename(p) for p in glob.glob(os.path.join(d, '*.apk')))
    names = sorted(n for _, n in entries)
    if apks != names:
        print('  FAIL  %s: apk files %s do not match SHA256SUMS %s' % (d, apks, names))
        bad = 1
        continue
    for want, name in entries:
        path = os.path.join(d, name)
        got = hashlib.sha256(open(path, 'rb').read()).hexdigest()
        if got == want:
            print('  ok    %s sha256 matches SHA256SUMS' % path)
        else:
            print('  FAIL  %s sha256 %s != %s' % (path, got, want))
            bad = 1
print('  ok    release checksums' if not bad else '  FAIL  release checksums')
sys.exit(1 if bad else 0)
PY
[ $? -eq 0 ] || fail=1

echo "== tracked secrets"
if git rev-parse --git-dir >/dev/null 2>&1; then
  secrets=$(git ls-files 2>/dev/null | grep -Ei '(^|/)(env\.sh|[^/]*\.(p12|jks|keystore))$' || true)
  if [ -z "$secrets" ]; then ok "no keystore/env files tracked"; else bad "tracked secrets: $secrets"; fi
else
  note "not a git checkout; skipping tracked-file check"
fi

echo "== sensitive strings (text)"
PAT='AI-workspace|C:/Users/13778|08831C2049983540|ennea-patched-2026|NWPU-WLAN|Xiaomi_C336|192\.168\.31\.[0-9]|10\.30\.186\.|patched-key\.p12'
hits=$(grep -rInE --exclude-dir=.git --exclude-dir=build --exclude=verify.sh "$PAT" . 2>/dev/null || true)
if [ -z "$hits" ]; then ok "no host paths / serials / ssids / keystore names"; else bad "sensitive text:"; printf '%s\n' "$hits" | sed 's/^/        /'; fi

hits=$(grep -rInE --exclude-dir=.git --exclude-dir=build --exclude=verify.sh '([0-9a-fA-F]{2}:){5}[0-9a-fA-F]{2}' . 2>/dev/null || true)
if [ -z "$hits" ]; then ok "no MAC/BSSID strings"; else bad "MAC/BSSID-like strings:"; printf '%s\n' "$hits" | sed 's/^/        /'; fi

echo "== sensitive strings (binary)"
BINPAT='08831C2049983540|ennea-patched-2026|AI-workspace|C:/Users/13778'
bhits=$(grep -arlE --exclude-dir=.git --exclude=verify.sh "$BINPAT" . 2>/dev/null || true)
if [ -z "$bhits" ]; then ok "no tokens in binaries"; else bad "tokens in binaries:"; printf '%s\n' "$bhits" | sed 's/^/        /'; fi

echo "== optional: payload rebuild"
if [ -n "${NDK_CC:-}" ]; then
  log=$(mktemp)
  if bash payload/build-payload.sh >"$log" 2>&1; then
    got=$("$PY" -c "import hashlib;print(hashlib.sha256(open('payload/build/libo3p.so','rb').read()).hexdigest())")
    want=f164cca6d2cffd5cae961318042c6f4c292fee15f7a29178997a7c5cca45ec15
    if [ "$got" = "$want" ]; then ok "libo3p.so sha256 matches reference"; else bad "libo3p.so sha256 $got != $want"; fi
  else
    bad "payload build failed"; tail -20 "$log" | sed 's/^/        /'
  fi
  rm -f "$log"
else
  note "NDK_CC not set; skipping payload build"
fi

echo "== wacom chain assets"
for spec in \
  "payload/o3w/prebuilt/o3w:a0cc2e94aeaa3818e98b65ddb1bd150a644f225b09d8eee172af2061ecc9a952" \
  "payload/o3w/prebuilt/fsfix.ko:008d958a4b9409e5452fed8ee295f354e7c75133e33465558e0cf95d68c6b177" \
  "payload/o3w/prebuilt/ksu_relink:5e1dffc0aa4e5f3c0241ae31f865cc05235a4af692cbd0bf70231661fd4fd0fe" \
  "payload/companion/o3selhide.ko:7a98a70737ee7270ab9dd39d65e3e26964e7f1b0e6a4850706c99f3fa1a0a543"; do
  f=${spec%%:*}; want=${spec##*:}
  if [ -f "$f" ]; then
    got=$("$PY" -c "import hashlib;print(hashlib.sha256(open('$f','rb').read()).hexdigest())")
    if [ "$got" = "$want" ]; then ok "$f sha256 matches reference"; else bad "$f sha256 $got != $want"; fi
  else
    bad "$f missing"
  fi
done
echo "== optional: app rebuild"
if [ -n "${ANDROID_JAR:-}" ] && [ -n "${BUILD_TOOLS:-}" ] && [ -n "${SHIZUKU_JARS:-}" ] && [ -n "${KEYSTORE:-}" ] && [ -n "${KS_PASS:-}" ]; then
  log=$(mktemp)
  if bash app/build.sh >"$log" 2>&1; then
    if [ -x "$BUILD_TOOLS/aapt2" ] || [ -x "$BUILD_TOOLS/aapt2.exe" ]; then
      AAPT2="$BUILD_TOOLS/aapt2"; [ -x "$AAPT2" ] || AAPT2="$BUILD_TOOLS/aapt2.exe"
      v=$("$AAPT2" dump badging app/o3root2.apk 2>/dev/null | grep -o "versionName='[^']*'" | head -1)
      case "$v" in *"'4.4.4'"*) ok "APK rebuilt ($v)";; *) bad "APK version $v (expected 4.4.4)";; esac
      c=$("$AAPT2" dump xmltree app/o3root2.apk --file AndroidManifest.xml 2>/dev/null | grep -c ConsoleActivity || true)
      if [ "${c:-0}" = "0" ]; then ok "stable APK has no console activity"; else bad "stable APK contains ConsoleActivity"; fi
    else
      note "APK rebuilt (aapt2 not found to verify version)"
    fi
  else
    bad "app build failed"; tail -20 "$log" | sed 's/^/        /'
  fi
  rm -f "$log"
  if [ "${VERIFY_BETA:-0}" = "1" ]; then
    log=$(mktemp)
    if BETA=1 BETA_VERSION=4.4.4-o1-test BETA_CODE=40405 bash app/build.sh >"$log" 2>&1; then
      if [ -x "$BUILD_TOOLS/aapt2" ] || [ -x "$BUILD_TOOLS/aapt2.exe" ]; then
        v=$("$AAPT2" dump badging app/o3root2.apk 2>/dev/null | grep -o "versionName='[^']*'" | head -1)
        case "$v" in *"'4.4.4-o1-test'"*) ok "beta APK rebuilt ($v)";; *) bad "beta APK version $v (expected 4.4.4-o1-test)";; esac
        c=$("$AAPT2" dump xmltree app/o3root2.apk --file AndroidManifest.xml 2>/dev/null | grep -c ConsoleActivity || true)
        if [ "${c:-0}" -ge 1 ]; then ok "test APK contains the console activity"; else bad "test APK is missing ConsoleActivity"; fi
      else
        note "beta APK rebuilt (aapt2 not found to verify version)"
      fi
      # Leave the stable APK in app/, not the beta one.
      bash app/build.sh >/dev/null 2>&1 || bad "stable rebuild after beta failed"
    else
      bad "beta app build failed"; tail -20 "$log" | sed 's/^/        /'
    fi
    rm -f "$log"
  fi
else
  note "app build env incomplete; skipping app rebuild"
fi

echo "== git state"
if git rev-parse --git-dir >/dev/null 2>&1; then
  if [ -z "$(git status --porcelain)" ]; then ok "working tree clean"; else note "working tree has uncommitted changes"; fi
fi

if [ "$fail" -ne 0 ]; then
  echo
  echo "verify: FAILED"
  exit 1
fi
echo
echo "verify: OK"
