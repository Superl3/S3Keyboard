# N0-FINAL — common integration handoff

Status: **READY FOR A-F PARALLEL DEVELOPMENT**, not an integrated feature release. Core baseline automated gates and local practice-field smoke are green. Installed real-app smoke visibility gaps and controlled physical-device evidence remain explicitly unverified M/B gates.

## Source and freeze

- Original main: f08aea466c5c826e66481ab14d7a56e1731cfd15.
- NewSwipe reference: 0ce7030ea4baa639dc837f86e16611e10838bf43.
- Implementation commit: dfe5dd08504db632183aac65f7dfb7583c480574 (actual code, tests, baseline and contract docs).
- Frozen final handoff base: tag **newswipe-next-n0-base**, on integration/newswipe-next. The reporting commit cannot embed its own Git object ID without changing that ID. Resolve the exact full SHA via git rev-parse refs/tags/newswipe-next-n0-base^{commit}; verify remote branch/tag equality at publication. After integration begins, the tag rather than moving branch HEAD remains the common base. Never move this tag.
- Version defaults: 4 / 0.2.0. Parallel branch/version assignments and complete file boundaries: 02-OWNERSHIP.md.

## Implemented changes

Seven compiled Java contracts: NextEditorSession, KoreanCorrectionContract, NextInputTrace, NextKeyMapping, NextPanelSession, NextViewport, NextLearningContract. Seven focused new test classes and one additional existing dispatcher test. Existing runtime remains unchanged: no keyboard geometry reshaping, suggestion bar, automatic replacement, dictionary import, new personal-data storage, or Service/Manifest changes. M owns final wiring, A-F own implementations. A runs with EMPTY learning snapshot; F uses independent provider/permit/epoch interfaces. Actual S3 editor policy, factory/calculator and dispatcher used by tests.

Added .gitattributes for reproducible LF checks, narrowly unignored docs/newswipe-next/, bumped checked-in app version, updated rolling agent handoff. No copied NewSwipe code/data/layout. Read source and notices, pin upstream; future reuse requires individual provenance and licensing.

## Verified results

| Check | Result |
|---|---|
| Original main check.ps1 | PASS after LF and process-local PATH normalization; 803 tests, 0 failures/errors |
| N0 check.ps1 | PASS, 820 tests, 0 failures/errors, lintDebug, assembleDebug, theme checks |
| node --check web-theme-builder/app.js | PASS |
| git diff --check and staged diff --check | PASS |
| Baseline and N0 Dingul runtime | PASS, 16/16 each |
| Baseline and N0 IME app smoke | exit 0 each; 8/8 local synthetic/practice fields selected+visible, 2 installed apps NOT verified, 33 missing SKIP |
| Controlled physical latency and remote delivery | NOT RUN; B/M gates |

Baseline Chrome screenshot shows startup splash/loading, Google Messages screenshot shows account/sign-in onboarding, neither actually reached a focused editor. On final N0 rerun both remained IME selected but not visible. This is not evidence of a typing failure or success; no claim of application compatibility for those cases.

Debug APK tested: app/build/outputs/apk/debug/app-debug.apk, 20,223,165 bytes, SHA256 c83e32c45b6c368396eb8c3113e40be6e090795729d66b446beb5f33b983323a. Installed only on dedicated disposable API35 AVD emulator-5584, not physical phone. Local evidence paths:
- D:\S3Keyboard-N0-baseline-final.log, D:\S3Keyboard-N0-final-check.log
- captures/dingul-typing-20261205-232907 (main), captures/dingul-typing-20261205-233826 (N0)
- D:\S3Keyboard-N0-baseline-ime\smoke-ime-apps-report.json, D:\S3Keyboard-N0-final-ime\smoke-ime-apps-report.json
- D:\S3Keyboard-N0-baseline-meminfo.txt, D:\S3Keyboard-N0-baseline-framestats.txt

The mixed smoke PSS/jank measurements in 00-BASELINE.md are actual observations but not controlled input performance. 03-TEST-MATRIX.md defines proposed comparable performance budgets and evidence requirements; none is declared measured PASS. Real multitouch, one-finger sustained input, watch/remote and end-to-end new feature paths require B/M verification. Upstream tests were inspected, not executed. Historical local checkout was absent; isolated exact remote clone used without touching other work. Full GitHub Actions CI not yet observed at reporting commit.

## Start A-F

Fetch origin and the freeze tag, verify base, then create ONLY the assigned branch from the tag commit. Do not rebase on latest main. Read the four common docs and existing agent instructions. Return PR to integration/newswipe-next with worker FINAL, evidence and exact SHA. Do not merge main. M must complete actual runtime wiring and validation before any release claim.

This report freezes N0 scope only; future feature implementation, device validation and integration are not hidden behind fake provider tests.
