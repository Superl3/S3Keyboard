# M pre-device acceptance checkpoint - v0.3.3 (2026-12-06 KST)

Status: pre-device implementation and local gates PASS; integrated runtime acceptance and release HOLD. No ADB, emulator or physical-device session was used for this checkpoint.

## Provenance and automatic evidence

- Frozen N0: 18b8d9815953e87292c3eeec2da8f83a607403fe. A-F pinned heads unchanged from M-FINAL; B/C FINAL reports still absent, not worker sign-offs.
- Runtime commit: f89c517f42dec7a9bf15371d2077a5aab147f88e, pushed to integration/newswipe-next; draft PR #8. Version 0.3.3 / 73. Main untouched.
- Exact committed code: scripts/check.ps1 PASS (33 s Gradle, process exit 0), 134 XML suites / 924 tests / 0 failures / 0 errors; lintDebug and assembleDebug PASS. Node builder syntax and git diff checks PASS. Local log: D:/S3Keyboard-M-033-committed-check.log.
- Debug APK: app/build/outputs/apk/debug/app-debug.apk, 22114524 bytes, SHA256 d3dc07cc244776ac6191a4a79cf4549393736c96178e193b04e47255a9a47084. BuildConfig GIT_COMMIT f89c517. Not installed or published. Release signing/upgrade NOT RUN.
- Code push CI: https://github.com/Superl3/S3Keyboard/actions/runs/47549893979 (in progress at this checkpoint; see run for conclusion).

## Implemented

- C/E: NextRuntimeKeys applies bottom reorder/hide before layout and retains stable original identities; scoped explicit C order precedes E profile bottom order. Resolved actions/legends and accessibility use the effective key while theme identity remains original. One-finger preview/selection paths share resolution. Custom editor draft preview matches resolved row order; default and restricted sessions fall back to factory keys. Window metrics / system bar and cutout insets are preferred when plausible; configuration fallback remains for IME-sized or unavailable metrics.
- B: record accepted/rejected results of observed composing/commit calls and aggregate per gesture. Debug opt-in only, bounded trace, p50/p95/p99 nearest-rank for touch/resolved/dispatch to observed editor return, redraw requested to onDraw; include incomplete, cancelled, rejected, evicted and dropped-draw counts. These are measured API returns, not actual delivery/presentation. No inferred success for unsupported routes. Some non-primary commands and commit-only/remote paths lack outcome coverage; real latency/frame/memory A/B remains NOT RUN.
- F: explicit opt-in word provenance tracks a bounded new word from verified editor context, accepted typing, verified completion and separator, then records learning. Excludes existing words, restricted sessions, commit-only/remote, mixed/identifier/partial words, stale selections and rejected inputs. No raw text logs. Settings backup includes C/E configuration, validates both and rolls back on failed writes; older backups without section preserve it. Learning/consent excluded from ordinary backup. Separate explicit SAF encrypted dictionary backup (API 26+, PBKDF2-HMAC-SHA256 600000 iterations, AES-256-GCM with random salt/nonce and authenticated header), bounded import, authenticated restore, epoch validation and atomic dictionary store replacement. Plain word-list import and optional immediate retype ingress are not added.
- D: searchable Text Tools retained; single current image can be inserted only by user tapping the button in a live supported editor (API 25+, matching concrete image MIME, content URI, non-sensitive clip, one item, commitContent grant flag). No image history, persistence, background sampling, manual permission bypass or fallback. Provider/receiver rejection is handled; actual provider grant compatibility NOT RUN.
- A: bundled word and sentence engines, explicit correction and guarded restore from 0.3.2 retained. Optional larger ZIP and loader remain available in source; separate user-facing pack management/import is not added. No auto replacement or forced suggestion bar.
- Attribution: Korean data and source provenance in A-LICENSES.md and packaged newswipe-ko NOTICE / upstream license / Apache license. Emoji data provenance and Unicode license in packaged newswipe-emoji and D-FINAL.md. Preserve all notices; no CC BY-NC layout copied. No new independent legal review or license-screen validation claimed.

## Automatic regression coverage

Added NextRuntimeKeysTest, NextTypedWordTrackerTest, NextTraceStatsTest, NextPortableConfigTest, NextEncryptedDictionaryBackupTest and NextImageClipboardTest. The two legacy source-string assertions were updated to the effective path and supported with behavioral tests. The first source assertion check failed; later full checks passed. Crypto tests cover round trip, wrong password, tampering and bounds; image test covers MIME acceptance, not Android URI grant. No actual UI, editor, signing or device acceptance is inferred from JVM tests.

## Next gate (do not release until passed)

Integrated runtime testing against N0 and the original matrix: Korean/English typing, multi-touch/one-finger ordering, candidate and sentence restore, protected editor policies, correction stale-result discard, C preview/geometry/accessibility, D search/edit/emoji/image grant and rejection, E measured portrait/landscape/foldable split and inset profiles, F opt-in/out/learning/backup and wrong-password rejection, legacy themes/Remote/Watch/Radial, controlled latency/redraw/frame/memory/APK size evidence. Test actual editor state, not probe emissions alone. Verify release signing/version upgrade separately. Missing B/C reports remain a provenance limitation. Do not merge main or publish prerelease yet.
