# N0 / A-F / M verification matrix

## Executed N0 gates

| Gate | Original pinned main | N0 common implementation |
|---|---|---|
| Unit tests | 803/803 PASS after isolated LF and PATH normalization | 820/820 PASS (17 additional) |
| Theme checks | PASS, zero warnings | PASS |
| lintDebug | PASS | PASS |
| assembleDebug | PASS | PASS |
| check.ps1 | PASS | PASS |
| Dingul 16-action smoke | 16/16 PASS | 16/16 PASS; captures/dingul-typing-20261205-233826 |
| IME apps smoke | 8 visible, 2 installed not visible, 33 missing; script exit 0 | Same outcome on version 4; M must verify actual focus/delivery |
| Real device / end-to-end remote | NOT RUN | M gate |
| Controlled typing latency / memory | NOT RUN; mixed smoke sample only | B/M gate |

N0 tests: NextEditorSessionTest (field policy, immutable capture, stale snapshot, UTF-16); KoreanCorrectionContractTest (bounded candidates, explicit pick, no-learning engine); NextLearningContractTest (permit, epoch, restricted word, snapshots, disabled provider); NextInputTraceTest (trace bounds, stale/pointer/cancel, disabled path); NextKeyMappingTest (actual factory IDs, mapping/remote/schema); NextPanelSessionTest (exclusive and stale tickets, commands, emoji/policy); NextViewportTest (actual calculator slots, immutable bounds, orientation/profile); KeyboardCommandDispatcherTest exercises real routing with optional trace adapter. Existing tests unchanged except added assertion case.

## Controlled performance and event protocol (B + M)

Use the same physical device, Android version, refresh rate, keyboard layout/theme/height, host editor, app profile, display/density, power and thermal conditions, APK build type, and trace toggle for pinned main vs candidate. Record device/OS/build SHA and test fixture version. Compare instrumented like-for-like paths; warm up 60 seconds, three repeated runs of at least 500 fixed synthetic non-sensitive actions each. Cold dictionary process first launch and warm loaded model measured separately. Run with instrumentation off as overhead control. Do not derive hardware target from emulator mixed smoke.

- Input: per pointer/sequence, monotonic event/dispatch/resolution/actual editor acceptance and correlated redraw/draw. Report count, missing events, duplicates, rejected/cancelled, p50/p95/p99 of touch-to-resolve, resolve-to-dispatch, dispatch-to-editor acceptance, editor acceptance-to-correlated draw. A return from dispatcher or invalidate is NOT editor acceptance or presentation. Use actual accepted InputConnection result and FrameMetrics/Perfetto for frame presentation, note unavailable samples; capture frame budget at device refresh rate (16.7ms at 60Hz, 8.3ms at 120Hz).
- Multi-touch: 100 repeated sequences with two pointers, DOWN/POINTER_DOWN/alternating release, overlap, cancellation and pointer-ID reuse; compare expected text/actions and ordering, no duplicated commits or stale target. One-finger: 100 consecutive sequences across Dingul and QWERTY, repeat, swipe, boundary change, cancel, orientation/viewport transition; preserve semantics. Capture acceptance evidence, not just visual feedback.
- Memory: dumpsys meminfo PSS/RSS/Java/native at idle, cold load, warm idle, after 500 actions, after 10 minutes; record GC and peak delta. Collect controlled gfxinfo/reset framestats in same scripted run; report jank fraction and frame percentiles. Keep no real user text or sensitive-field traces. Ring eviction not input loss; use batch drain and count.
- Proposed initial comparison gates (N0 decision; not measured results): zero wrong/missing/duplicate actions; no editor policy breach; warm p95 dispatch-to-accepted regression <= max(2 ms, 10% baseline), jank <= baseline +2 percentage points, warm PSS growth <=20 MiB excluding separately justified optional dictionary budget. Report p99 and cold cost, investigate outliers; if baseline unavailable, gate NOT RUN, not PASS. M may adjust only with documented comparable evidence.

## Functional gates by owner

| Owner | Required evidence |
|---|---|
| A | Korean correction fixture: dictionary/typo/grammar/known words, ambiguous candidate ordering, EMPTY F, bounded input/candidates, stale/selection/UTF-16 cases; explicit acceptance only, no English regression. Source/data licensing and memory/time. |
| B | Existing gesture tests plus fixed multi-pointer, one-finger, cancellation/repeat, pointer order and exact accepted sequence; disabled trace and bounded evidence; controlled latency protocol. |
| C | Existing factory mappings untouched at empty schema, stable IDs through orientation/theme/handedness/optional rows, duplicate keys/migration, per-gesture inherit/disable/custom; unknown schema preserved; restricted/remote bypass. |
| D | Editor commands actual selected ranges/composition, undo/redo, clipboard and emoji grapheme, ticket lifecycle and back/dismiss, no stale editor command, no forced bar; restricted policy. |
| E | Geometry/hit/visual invariant matrix portrait/landscape, density, host viewport/split, compact/medium/expanded, profile persistence, left assist/remote/watch, unchanged IDs, cancel active pointers on incompatible generation. |
| F | Opt-in, no personalized learning, restricted and remote, bounded words/scores; persistence restart, queued epoch/reset/delete/tombstone races, no resurrection, durable callback and no synchronous disk I/O. Fake provider/EMPTY independent of A. |
| M | Actual service wiring end-to-end; A-F composition, all existing test suites, real app/physical IME focus and remote delivery, Dingul/QWERTY/one-finger/Remote/Watch/Radial, password/raw/no-learning isolation, no forced bars or geometry changes, all theme/profile combinations, controlled performance. APK installation with exact SHA/version, CI and PR review. |

## Reproduction

From isolated worktree, Java 17 and SDK35. Use rtk and project scripts:
```powershell
rtk powershell -ExecutionPolicy Bypass -File .\scripts\check.ps1
rtk node --check web-theme-builder/app.js
rtk git diff --check
```
If inherited Windows PATH causes Gradle worker JVM error, scope a minimal PATH to the build process; do not modify user environment globally. .gitattributes guarantees Java and generated theme JS LF. Emulator harnesses use exact serial, not default device:
```powershell
rtk powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\smoke-dingul-typing.ps1 -Serial emulator-5584 -SkipBuild -SkipEmulatorLaunch -ResetAppData
rtk powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\smoke-ime-apps.ps1 -Serial emulator-5584 -SkipBuild -SkipEmulatorLaunch -OutDir D:\S3Keyboard-N0-baseline-ime
```
Only reset dedicated disposable AVD. Physical devices reserved for M; queue by serial and release. Inspect JSON rather than interpreting exit 0 as every app success. No account sign-in, external messages or remote shortcuts without explicit test authorization.
