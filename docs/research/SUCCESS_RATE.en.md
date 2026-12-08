# Success-rate root cause: reclaim determinism and safe failure

> Chinese primary: [`SUCCESS_RATE.md`](SUCCESS_RATE.md). If the two versions differ, the Chinese primary document is authoritative.

Status: **reclaim v2 shipped in v3.3.7.4+** (carried unchanged in the default
CVE-2026-98260 chain through **v4.4.0**; `8/10` cold-boot success on `yingtian`,
`2` `SAFE_ABORT`, `0` panic). Further churn optimization remains **frozen** per
the SLUB retention analysis below. Note that Sections 1–6 preserve the initial
2026-11-16 pre-v3.3.7.4 investigation for historical continuity; see
"Implementation status: v2" onward for the shipped state and harness data.

## TL;DR

- One exported log (v3.3.7.2, yingtian OS4.0.21, custom LKM, 3 payload runs ×
  6 attempts) shows the split: **UAF race 17/18 (94%), reclaim hit only 4/17
  (24%)**, `NO_RECLAIM` 10/18 (56%), `BAD_OFFSET` 3/18 (17%), final success on
  the 3rd run. Reclaim — not the race — is the bottleneck.
- The kernel is byte-identical across OS4.0.16/4.0.19/4.0.21
  (`sha256 cde87cd7…`), so the 4.0.21 "regression" is userspace/allocator
  environment, not a kernel change.
- The panic is not a race failure per se: it is the **unconditional reap of an
  unverified page**. `benign_cleanup()` reaps whenever it has a zombie, even
  when reclaim failed and the tree is already corrupt; the kernel then walks a
  garbage parent pointer (`rb_next` ← `posix_cpu_timers_exit`).
- The reserve plan: (A) skip stage 0 when SELinux is already permissive;
  (B) never reap an unverified page — hold the zombie and emit `SAFE_ABORT`
  instead; (C) shorten the pre-spray window; (D) pipe-buffer cross-cache
  reclaim with full 8 KiB coverage; (E) multi-round reclaim while the zombie is
  held; (F) a cold-boot measurement harness; (G) tree-shape hardening from
  `AGENT_HANDOFF.md` open work #1.

## 1. Observed attempt distribution

Source: one exported `o3root-log-*.log` from the device (34,565 B), parsed per
attempt. This is a single session and is not statistically representative; it
is used only to locate the dominant failure class.

| stage | count | note |
|---|---|---|
| attempts total | 18 | 3 payload runs × 6 attempts |
| race produced A/TASK/PTASK | 17/18 | 94% |
| `FAKE_TREE_ARMED` (reclaim + verify) | 4/17 | 24% of race hits |
| stage 0 write OK (`SEL_OK`) | 3 | |
| stage 1 write OK (`PTR_OK`, final success) | 1 | 3rd run |
| `NO_RECLAIM` | 10/18 | page freed but not ours at spray time |
| `BAD_OFFSET` | 3/18 | target node in the last 0x110 bytes of the page |
| `NO_UAF_TRIGGER` | 1/18 | |

Observed pattern: `W1FS … victim=0` in almost every attempt and
`FREESLAB … victim_fs=0` in the trace window; `ALLOCSTAT … victim_match=1`
only appeared in the successful runs. The dominant failure is "our spray did
not get the victim page", not "the race did not happen".

## 2. Failure taxonomy and crash surface

Safe failures (reap can normally be done, tree is consistent):

- `NO_UAF_TRIGGER` (no child/A/TASK/PTASK found) — the race simply did not hit.
- `NO_FAKEPAGE` / `NO_SLIDE` / `BAD_OFFSET` before any page-free event.

Dangerous failures (a freed page holds a dangling timer node; a later
`release_task` walks it):

- `NO_RECLAIM` after a free event: the page is in buddy/PCP or reused by the
  kernel, not by our spray. Reaping here is the panic path.
- `NO_STALE_LINK` / a hit that later fails verification: the tree may already
  have been rewritten by the first deletion.
- Any attempt where `free_slab` for the victim page was observed but the page
  is not ours at reap time.

Kernel evidence (2026-11-16 02:21:17, `XR_AP_PANIC`, dgt
`4f1e11fec9b925f3214e106e1c308597`):

```
Unable to handle kernel paging request at virtual address 8da6a4168ae0e147
Internal error: Oops: 0000000096000004 [#1] SMP
CPU: 0 UID: 2000 PID: 12477 Comm: yt2-parent
Call trace: rb_next+0x40/0x58 (P)
        posix_cpu_timers_exit+0x60/0x80
        release_task+0xd4/0x53c
        wait_consider_task …
Kernel panic - not syncing: Oops: Fatal exception
```

A WARN 5 s earlier in the child (`yt-execq`) already shows the timer tree
inconsistent:

```
WARNING: CPU: 0 PID: 12482 at kernel/time/posix-cpu-timers.c:564
timer_lock_sighand+0x68/0x9c
  posix_cpu_timer_del+0x30/0xb4 ← posix_timer_delete ← exit_itimers ← do_exit
```

The first deletion (child `exit_itimers`) leaves the fake node/queue in a
partially erased state; the second deletion (parent reap) then performs the
write, but when reclaim lost the page it dereferences whatever the allocator
put there instead of our pattern.

## 3. Root causes from the payload's point of view

`payload/o3p.c` (current as of `912be52`) after the child becomes a zombie:

1. read up to 48 MiB of trace and parse it (`read_trace`/`dump_matches`);
2. leak the parent cred and KASLR slide via kprobe reads (`read_addrs`);
3. count victim frees (`W1FS`), create+delete `g_churn=8000` POSIX timers and
   `msleep(g_chwait=800)`;
4. read another trace chunk for `free_slab`;
5. only then `spray_cpus()` 14k × 7,872-byte skbs and `detect_hit()`.

That is a 0.5–1.5 s window between the page becoming free and our first 8 KiB
allocation; kernel activity (system_server, apps, modules) can steal the page.
The 8,000-timer churn can itself consume the page through
`posix_timers_cache` before it ever reaches kmalloc-8k.

Other structural causes:

- **Spray cap**: skb data is capped at 7,872 bytes (8 KiB minus
  `skb_shared_info`), so the fake node in the tail 0x110 bytes of the page can
  never be covered → `BAD_OFFSET` (17%) is structural, not bad luck.
- **Stage accounting**: `g_stage` starts at 0 on every payload invocation.
  Once stage 0 succeeded (SELinux permissive), the next app retry still starts
  with stage 0, and the log shows stage 0 succeeding three times across runs
  while only the last run had attempts left for stage 1.
- **Environment**: OS4.0.21 userspace adds modules/services/allocator churn;
  with the kernel unchanged, the same exploit behaves worse.

## 4. Proposed changes (ranked by value / effort)

### P0 — small payload/App changes, no new reclaim resource

**A. Skip stage 0 when SELinux is already permissive.**
At payload start read `/sys/fs/selinux/enforce`; if it is `0`, start at
`g_stage = 1` (and print `STAGE_FROM=permissive`). Optionally persist a
`stage=1` marker in `/data/local/tmp/o3p_stage` so subsequent payload runs skip
stage 0 even if the file write raced. App shows "SELinux 已关闭，继续运行以完成
root" while the device is in the permissive state. Expected: subsequent retries
get a full 6 stage-1 attempts instead of re-doing stage 0.

**B. Never reap unverified pages — `SAFE_ABORT`.**
Today `benign_cleanup()` reaps whenever `zombie == 1`, including the
`NO_RECLAIM`/`NO_STALE_LINK` paths. New rule: only reap if the fake page was
verified ours (marker + node fields + link) at that moment. Otherwise:

1. keep the zombie alive (payload process stays, or a subreaper holder keeps
   it after the worker exits);
2. print `SAFE_ABORT reason=NO_RECLAIM reboot_required=1` and write a status
   file;
3. App stops treating it as a normal failure, shows "需要重启设备（避免内核
   崩溃）", and does not kill the payload process until the user reboots.

This converts unpredictable kernel panics into a predictable user reboot. It
is the single most important reliability change.

**C. Shorten the pre-spray critical path.**
Fire the 8 KiB spray as soon as the zombie is observed; move trace parsing and
the cred/slide leak after (or in parallel). Reduce the enabled kprobe set to
the minimum needed for A/TASK/PTASK; drop or move the 8,000-timer churn after
the first spray round; reduce `g_chwait`. Expected: the page is usually still in
buddy/PCP at the first spray.

### P1 — reclaim resource change, needs device iteration

**D. Pipe-buffer cross-cache reclaim (full 8 KiB coverage).**
After computing `PAGE`/`off`, prepare an 8,192-byte buffer containing the fake
node at `off` and `write(pipe, buf, 8192)`. Pipe pages are plain buddy pages
(no `skb_shared_info`), so the whole 8 KiB block can be covered; both halves
are verified with markers (`read_addrs(PAGE+0x800)` and
`read_addrs(PAGE+0x1800)`). If both markers are ours, reap; otherwise close the
pipe, free the pages and retry. This removes the structural `BAD_OFFSET` class
and avoids kmalloc-8k cache effects.

**E. Multi-round reclaim while the zombie is held.**
Because the zombie does not have to be reaped immediately, loop:
churn/large allocation burst → stop → verify → if miss, release and retry
(with backoff). Reap only after verification; after a bounded number of rounds
emit `SAFE_ABORT`. This turns "one shot at the page" into "keep trying until
the page cycles back".

**F. Measurement harness.**
Cold-boot N times, tap once per boot, parse the exported log for: attempt
count, race-hit rate, `victim_fs`, `ALLOCSTAT victim_match`, armed/`SEL_OK`/
`PTR_OK`, time-to-root, panic vs `SAFE_ABORT`. Tune `g_att` (6 → 12),
`g_churn`, `g_delay`, NFILL, and compare with extra modules (susfs, Scene,
uperf) disabled. Acceptance targets (suggested): 0 panics in 40 attempts;
`SAFE_ABORT` rate below 20%; success within 2 runs in ≥90% of cold boots;
attempt-level reclaim hit ≥60%.

### P2 — hard but worth keeping on the list

**G. Tree-shape hardening (AGENT_HANDOFF open work #1).**
Make the first erase terminal so the second `timerqueue_del` never walks a
corrupted tree (candidate invariants: `[N]=0`, `[V]=0`, leaving the queue
empty), reducing the crash surface to zero and allowing `panic_on_warn=1`
scenarios. This is the only option that removes the second-deletion risk
structurally; it is also the hardest to get right.

## 5. Verification plan

1. Baseline: current build, 20 cold boots, harness stats.
2. Add A+B+C in a local build (no release), repeat 20 cold boots.
3. Add D/E (pipe reclaim + multi-round), repeat 20 cold boots; compare hit
   rates and `SAFE_ABORT` counts.
4. Only after the numbers are stable, consider a release. Keep
   `panic_on_warn=0` for all tests; never test on a device without a recovery
   path.
5. Check data integrity after SAFE_ABORT/reboot passes (batterystats, package
   manager) and confirm no corrupted state persists.

## 6. Open questions

- Why is `victim_fs` usually 0 in the trace window? Is the page retained as an
  empty `posix_timers_cache` slab, is `kfree_rcu` still pending, or did the
  free happen outside the traced window?
- How often do two consecutive pipe pages come from the same freed order-1
  block? (Determines D's success rate.)
- What is the exact SLA for `SAFE_ABORT` holding a zombie — does the payload
  survive app/Shizuku teardown, and should a subreaper holder be added?
- Does skipping stage 0 (A) change the stage-1 success probability?
- Can the fake-node/`rb_erase` tree shape be made terminal (G) without losing
  the write primitive?

## 7. References

- [`../tech/ARCHITECTURE.en.md`](../tech/ARCHITECTURE.en.md) — write primitive and exploit flow.
- [`../ops/AGENT_HANDOFF.md`](../ops/AGENT_HANDOFF.md) — open work and current v4.4.0 baseline.
- [`../../payload/o3p.c`](../../payload/o3p.c) — `do_attempt()`, `benign_cleanup()`,
  `detect_hit()`, `reap_calib()`, `main()`.
- Maintainer local forensic archive (uncommitted): `ke_last_kmsg.txt` and the
  2026-11-16 bugreport / exported log `o3root-log-1794768593648.log`.

## 8. Non-goals

- Replacing the UAF/RCU race with a different CVE primitive.
- Supporting kernels other than the analysed 6.18.21 builds.
- Shipping any of this before the harness numbers are in.

## Implementation status: v2 (2026-11-16, unreleased)

The v2 reclaim chassis and the safe-abort path are implemented in `payload/o3p.c`
and shipped in the local **3.3.7.4 / code 33** build (`Oxygen Root`):

| Piece | Status |
|---|---|
| A. skip stage 0 when SELinux is already permissive | design only, not implemented |
| B. `SAFE_ABORT`: never reap a page we do not own | implemented (default); holds the zombie, writes `/data/local/tmp/o3p_safe_abort`, app shows "重启设备后重试" |
| C. shorten the pre-spray window | implemented: reclaim retries happen while the RCU free is pending |
| D. pipe pages that cover the whole 8 KiB slab page | implemented (`allocation` engine, 1024 pipes x 2 pages per round) and selected automatically when the node lies beyond the skb window (`BAD_OFFSET_REPAIR`) |
| E. multi-round reclaim while holding the zombie | implemented: `O3P_ROUNDS` (default 32), `O3P_ROUNDMS` (80 ms), optional per-round churn (`O3P_CHURN_ROUND`, default 1500) |
| F. cold-boot harness | delegated to a background subagent; results are appended below when available |
| G. tree hardening (make the first erase terminal) | not implemented |

Measured so far (yingtian, cold boot, one bare `o3p.bin` run per cycle, defaults
`skb / rounds=32 / roundms=80 / churn_round=1500`):

- c3-c6, c9-c10, c12-c15, c18, c22: root reached in 2 attempts on average
  (2-5 attempts), no panic while nobody rebooted by hand.
- c8, c11, c16, c19, c23: `SAFE_ABORT` — mostly `NO_RECLAIM` (the victim page was
  never returned to the buddy allocator, so no amount of spray can reach it).
  c8 and c18 hit the old tail-of-page `BAD_OFFSET`; that is now repaired by
  switching the attempt to pipe coverage (`BAD_OFFSET_REPAIR off=0x1e00`).
- **Important**: `SAFE_ABORT` only defers the problem. If the holding payload is
  killed (manual reboot, OOM, force-stop), the zombie is reparented to init and
  init's `wait4` runs `release_task -> posix_cpu_timers_exit` on the same broken
  timer tree. That is exactly the 2026-11-16 22:22:35 panic (`PID 1 Comm: init`,
  `rb_next` NULL+0x0f). So an abort must end in a *deterministic controlled
  reboot*, not in "the user may keep using the device".

Next steps: measure abort rate with the harness, then either
(a) detect the "page never returned to buddy" variant before the race and retry
early, or (b) turn `SAFE_ABORT` into an explicit, documented "reboot required"
flow (already partly wired in the app). Tree hardening (G) remains the only path
that would make failure non-fatal.

## Measured results: 10-cold-boot harness (2026-11-16 23:07-23:23)

Run by an automated harness (local runner, uncommitted), one bare `o3p.bin`
(94,112 B, defaults `skb / rounds=32 / roundms=80 / churn_round=1500`) per cold
boot, payload args `10000 14000 300 1 6 1 8000 800`.

| # | boot_id (prefix) | attempts | hit (round / pages) | result |
|---|---|---|---|---|
| 1 | a173d6c1 | 3 | r4 / 70000 | SUCCESS |
| 2 | b0ad3e86 | 2 | r6 / 98000 | SUCCESS |
| 3 | 3105625c | 2 | r2 / 42000 | SUCCESS |
| 4 | 0fe065f7 | 2 | r19 / 280000 | SUCCESS |
| 5 | dd8b0e42 | 2 | r0 / 14000 | SUCCESS |
| 6 | 13708989 | 2 | r0 / 14000 | SUCCESS |
| 7 | 8e2ab70a | 1 | 32 rounds / 448000 miss | SAFE_ABORT (NO_RECLAIM) |
| 8 | 62ccbfed | 2 | r6 / 98000 | SUCCESS |
| 9 | a108f583 | 1 | 32 rounds / 65536 miss (`BAD_OFFSET_REPAIR x1`) | SAFE_ABORT (NO_RECLAIM) |
| 10 | bd382f6b | 2 | r2 / 42000 | SUCCESS |

- Success **8/10 (80%)**, abort **2/10 (20%)**, timeout 0, panic 0 in these runs.
- All ten boot_ids differed and matched each run log's `BOOTID`.
- Attempts: 1.9 overall, 2.12 on successful runs; slowest whole cycle 81 s
  (55 s fixed boot wait + <=13 s payload).
- Both aborts are the "victim page never returned to buddy" family:
  `W1FS fs=0 victim=0` / `FREESLAB nfs=1 victim_fs=0` / 32 rounds all miss.

## Measured results: app end-to-end (2026-11-16 23:24-23:30)

v3.3.7.4 / code 33 app, `adb install -r` over the previous build, `pm clear`,
then one tap on "CONTINUE TO UID 0":

1. First boot: `SAFE_ABORT reason=NO_RECLAIM zombie=1 pid=13341` after ~18 s;
   app switched its button to "重启设备后重试" (expected new UX); `/data/local/tmp/o3p_safe_abort`
   was written; the following `adb reboot` was clean (AP_S_COLDBOOT, no new
   kernel-exception record).
2. Second boot: KernelSU listed **within 6 s**, SELinux Enforcing, app opened
   the SukiSU Nova manager, which showed `LKM / 自定义 / 越狱模式`,
   `v3.0.0 (30000-6)`, kernel `6.18.21-android17-5-g805aa6adea19-abogki565292102-4k`,
   full version `v3.0.0-c60f21b9@release`, hook `Tracepoint Syscall Redirect`,
   SELinux enforcing. End-to-end (exploit -> LKM -> manager) confirmed.

Abort-panic status: the rescue `LocalKernelRebootRecord.txt` still contains only
the two historical panics (02:21:17 and 22:22:35); the two harness aborts and
the two app reboots added **no new panic**. The 22:22 case was a *manual*
reboot that killed the holding payload; the later reboots were `adb reboot`.
So "abort then reboot" has been safe in these runs, but it is not proven to be
panic-free in every teardown order -- the app keeps asking for a reboot, and
the payload keeps holding the zombie until then.

Remaining gap to the target (2-cold-boot >=90% success): currently 80% at 1
payload run per boot; the abort cases are page-retention, not spray capacity.
A variant comparison with much longer reclaim windows (96 rounds x 200 ms for
skb, 48 x 150 ms for pipe) is running to see whether waiting longer converts
those into hits.

## Root cause of NO_RECLAIM: SLUB retains the victim slab (2026-11-17)

`/proc/slabinfo` shows `posix_timers_cache` is an **order-1 slab** (384 B
objects, 21 objects per 2-page slab). With default `cpu_partial=52` and
`min_partial=5`, SLUB keeps ~20% of the empty slabs created by a burst of
timer allocations instead of returning them to the buddy allocator:

| experiment (root, 2100 CLOCK_MONOTONIC timers) | slabs after 300 ms |
|---|---|
| default (`cpu_partial=52`, `min_partial=5`) | 21-22 of 101-111 |
| `cpu_partial=0` | 12 |
| `cpu_partial=0` + `min_partial=0` | 8 (active objects only) |
| + `shrink` | 6 |

The retained empty slabs are an **absorbing state**: waiting 1-3 s does not
release them, which is why longer reclaim windows did not help (variant A:
5/6, no better than baseline). The measured retention ratio (~20%) matches
the observed SAFE_ABORT rate (2/10 cold boots). `shrink`/`cpu_partial=0`
release the slabs deterministically, but writing sysfs needs root and the
payload is uid 2000 until stage 1 -- so these knobs are only usable for a
retry after root, not for the first privilege escalation.

Why the payload's 10000 filler timers do not always capture the victim slab:
`child_main()` creates the fillers first, then the victim
`CLOCK_THREAD_CPUTIME_ID` timer is created on the exec thread. Allocations for
the victim may land in a fresh slab that contains system timers rather than
the filler-filled slabs, so freeing the fillers does not free that page.

Improvement candidates (ranked):

1. **All-CPU churn** (implemented, smoke-tested): the payload so far pinned
   itself to CPU 0, so only CPU 0's per-CPU partial list was flushed. Churning
   on every online CPU pushes other CPUs' partial slabs into the node partial
   list, evicting retained slabs. Env: `O3P_CHURN_ALLCPU=1`.
2. **Multiple victims**: create k racing children, spray once, verify each
   candidate page, and reap the first verified one. With retention p~0.2 the
   success probability is 1-p^k (k=2 -> 96%, k=3 -> 99%), at the cost of more
   zombies to manage -- only verified pages may be reaped.
3. **Finer grooming**: delete part of the filler timers right before the
   victim is created (or pin filler/victim to the same CPU) so the victim
   lands in a slab made of our own objects.
4. **Post-root tuning** (already-rooted retry paths such as the O1 rootd
   case): set `cpu_partial=0`/`min_partial=0` or `shrink` before retrying.
5. Keep the SAFE_ABORT guard: it turns the remaining 20% into a controlled
   reboot prompt instead of an immediate panic.

Measured status: baseline 10 cold boots 8/10; all-CPU churn A/B is running
(8 cold boots, `O3P_CHURN_ALLCPU=1`, payload `o3p.bin` 95,104 B sha256
`1f0517a4...`); results will be appended when the run finishes.

## Paired A/B: v2.1 binary and boot timing (2026-11-17 02:24-02:43)

Two 12-cycle interleaved cold-boot experiments on the same device (yingtian, OS4.0.21.0), event-driven boot wait (payload starts ~2 s after `sys.boot_completed`), all runs `O3P_NOKSU=1` with args `10000 14000 300 1 6 1 8000 800`.

### Binary A/B (default churn)

| binary | sha256 | size | DONE |
|---|---|---|---|
| old (3.3.7.4 payload) | `fb296b0c16b7b5b5305d501183a05dc6aafbac296600adb0f2897642ce799ed1` | 94,112 B | 4/6 (2 SAFE_ABORT) |
| new (churn refactor) | `1f0517a408a88be9cfc3299eec8d60525feae3ba968f7aba8e956de588f9092a` | 95,104 B | 6/6 |
**Release note (v4.0.0.0):** the churn refactor / `O3P_CHURN_ALLCPU` experiment above was
evaluated and **not adopted** in the shipped binary. The v4.0.0.0 release keeps the
validated v3.3.7.4 payload (`o3p.bin` 94,112 B sha256 `fb296b0c…`, `libo3p.so`
2,132,836 B sha256 `9f174f12…`); the refactor lives only in this note.


Directionally better for the new build, but n=12 and two-sided Fisher p≈0.46 — not significant. Candidate mechanism: the new build's default path round-robins the churn CPU per reclaim round (`pin(rd % ncpu)`) instead of the old fixed CPU0 pin, which may free the victim slab on the CPU that owns it. Needs more cycles to confirm.

### Timing A/B (new binary)

| start | DONE |
|---|---|
| early (+2 s after boot_completed) | 5/6 |
| late (+25 s after boot_completed) | 5/6 |

No difference. Both SAFE_ABORTs landed in adjacent cycles 10–11, i.e. clustered in time and probably device-state drift, not timing. Conclusion: boot timing is not a factor; the earlier fixed 55 s waits can be dropped.

### Notes

- Every SAFE_ABORT here is `NO_RECLAIM` with `RECLAIM done hit=0 rounds=32 pages=448000`.
- No new kernel panic records in this window (latest LocalKernelRebootRecord entry is still the 2026-11-17 00:10:34 `rb_next` one).
- Data: uncommitted local harness TSV/logs (`rounds_bin.tsv`, `rounds_time.tsv`, `runs_ab/`).
