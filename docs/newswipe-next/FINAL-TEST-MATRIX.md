# M verification matrix - 2026-12-06 KST

**Latest checkpoint:** [M-033-PRETEST.md](M-033-PRETEST.md) supersedes the historical implementation and automatic gate status below. v0.3.3 (73), 924/924 local tests, exact committed debug APK built. Integrated device acceptance remains NOT RUN.

Scope: M runtime implementation 358d894bb892770f0f81236fabc4d19205a4f174. Original main and N0 evidence remain in 03-TEST-MATRIX.md. This matrix is a partial checkpoint, not release acceptance.

| Gate | Original main | M integrated checkpoint |
|---|---|---|
| Unit tests | 803/803 | 908/908, 127 suites; 0 failures/errors |
| Theme contract | PASS | PASS, 0 warnings |
| lintDebug | PASS | PASS |
| assembleDebug | PASS | PASS |
| check.ps1 | PASS | PASS |
| node --check web-theme-builder/app.js | PASS | PASS |
| git diff --check | PASS | PASS |
| Dingul 16-action probe | 16/16 PASS | 16/16 PASS; dedicated emulator-5584 |
| APK byte size | 20,210,496 | 22,056,639 (committed source build; about +9.1%) |
| Real-device IME / actual remote delivery | NOT RUN | NOT RUN |
| Controlled latency / redraw / memory | NOT RUN | NOT RUN |
| Korean correction accuracy and false correction rate | No matched baseline | NOT RUN end-to-end; unit suites pass |
| New UI / panels / layout / learning acceptance | N/A | NOT RUN end-to-end |
| CI on integration | N/A | NOT VERIFIED at checkpoint |

## Evidence

- Exact implementation commit build: 358d894bb892770f0f81236fabc4d19205a4f174, BuildConfig GIT_COMMIT 358d894, version 0.3.0 / 70, Android debug signed. APK SHA256 65994ba419db6f00276a8987353cfa1b3d9212127f9a0f87972f955bb47365fb; 22,056,639 bytes. Canonical check rerun: D:/S3Keyboard-M-committed-check.log, BUILD SUCCESSFUL in 30s, XML 127 suites/908 tests/0 failures/0 errors. No release artifact uploaded.

- Local canonical gate log: D:/S3Keyboard-M-runtime-check2.log (BUILD SUCCESSFUL in 52s). A test run before the final fix found one C expectation mismatch for the new explicit word command; updated the expectation and added routing assertion, then reran the entire gate.
- APK tested before commit: SHA256 be8f0f1d4c6b449bf5cef7d4c31e784204a016336e01351076f69c9f268715e5. BuildConfig commit metadata differs from the subsequent source commit. Do not advertise this as an exact committed APK.
- Device: disposable N0 AVD emulator-5584, s3keyboard_n0_20261205. First update installation rejected due to different debug certificates. Removed only the test package on this AVD, then reinstalled and reset test app data; no physical device modified. On second attempt ADB briefly reported device not found, recovered, final script exit 0 and 16/16 key actions. Capture directory: D:/S3Keyboard-M-20261206/captures/dingul-typing-20261206-014000 (probe-emits.txt, probe-plan.txt, dingul-typing-final.png, input_method-ready.txt, input_method-final.txt). This is a key-action probe, not proof of every editor's received text.
- Existing main/N0 results: 8 local IME visible cases, 2 installed not visible, 33 missing. Do not infer app delivery from script exit.

## Required next acceptance

Use original 03-TEST-MATRIX.md for controlled comparison. Check all user-required regressions and new runtime features with actual editor snapshots and screenshots. Record per-case result and distinguish NOT RUN, BLOCKED, FAIL and PASS. Do not release a prerelease or merge main based on this checkpoint alone.
