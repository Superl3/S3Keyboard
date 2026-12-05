# N0 — Baseline (2026-12-05 KST)

## Pinned sources and worktree

- Repository: Superl3/S3Keyboard; observed remote main: `f08aea466c5c826e66481ab14d7a56e1731cfd15` (Add safe usage diagnostics and suppress IME chrome).
- Main app version: versionCode 3, versionName 0.1.1. compile/target SDK 35, min SDK 23, Java 17.
- Upstream: https://github.com/TechTree-Alt/NewSwipe/tree/0ce7030ea4baa639dc837f86e16611e10838bf43 ; pinned commit `0ce7030ea4baa639dc837f86e16611e10838bf43`, tree `b9d47dc6d28f8492c8be044703ea099f2f454056`.
- PR inventory: #1 Android XR: AURA pinch Dingul IME alpha, open, experiment/android-xr-pinch-ime -> main. Not incorporated.
- Dedicated checkout `D:\S3Keyboard-N0-20261205`, initially clean, based on the exact main commit. Historical checkout from handoff `C:\Users\bug95\Documents\Codex\2026-05-19\mimic-apk-ux` was absent; its possible private/uncommitted changes cannot be certified. No reset, stash, rebase, or writes to other checkouts. Reference clone `D:\NewSwipe-N0-reference-20261205`.
- Read AGENTS.md, docs/agent-workflow.md, docs/agent-handoff-current.md and production sources. Git-only; local JJ instructions file absent.

## Existing S3 input ownership (not a replacement architecture)

| Source | Actual responsibility and extension seam |
|---|---|
| HangulKeyboardView | onTouchEvent dispatches masked DOWN/POINTER_DOWN/MOVE/UP/POINTER_UP/CANCEL; per-pointer activeTouches, nextTouchSequence, PendingTouchOutput, one-finger pointer ownership. emitValue invokes listener before immediate-delete learning. B owns this hot path, not editor access. |
| S3KeyboardService.onKeyGesture | Obtains current InputConnection; invokes KeyboardCommandDispatcher.dispatch with commandDispatchTarget; clears transient target state in finally. onStartInput/onFinishInput reset and cancel state; onUpdateSelection separates self updates from external movement. M owns actual editor session and wiring. |
| KeyboardCommandDispatcher / KeyboardCommandRouter / S3KeyboardCommandTarget | Central routing of KeyboardCommands and text to inputText, delete, commitSpace, performEnter, etc. Unknown command tokens are no-ops; do not insert new command wire IDs as text. |
| HangulAutomata / HangulCommitOnlyEditor / InputConnectionTextOperator | Hangul composition and committed text edits. Keep one editor authority; do not independently mutate composition from a worker. |
| EnglishQwertyInputAssistant | refreshFromEditor, recordCommittedText, autoCorrect/current explicit correction; eligibility includes English QWERTY, no remote, no selection, field permissions. Preserve current English behavior; new Korean candidates are explicit picks only. |
| TextAction / TextActionRange / TextActionTransaction | Existing selection, range, editor transaction, explicit action and provider paths. TextToolsPolicy / Clipboard govern existing tools. D adds separate edit/emoji modules; M arbitrates panel/editor ownership. |
| EditorInputPolicy / InputSessionSettingsResolver | EditorInfo and app profile policy; password/number/raw/URL/email/web-edit restrictions. N0 intersects actual and effective policy. |
| TouchBiasStore / LearningEpoch / TypingEventJournal | Existing touch adaptation, S3TouchLearning async journal/next-key work and synchronous bias. Existing INPUT_LEARNING_EPOCH and reset paths; F keeps language store separate. No raw input logs. |
| KeyboardLayoutFactory / KeyboardLayoutCalculator | Factory rows from mode, surface, layout/profile, remote, handedness; calculator produces slots, hit areas, origins and assist rail. View builds KeySlot resolved visual/hit rectangles. Legacy debugId is label/tap, not durable identity. E owns factory/calculator, B consumes the result. |
| KeyboardLayoutProfiles / LayoutGeometrySnapshot | Per-language Dingul/QWERTY; current snapshot copies RectF but consumer can mutate the copy. N0 immutable primitive geometry is a layout-stage contract. |
| KeyboardSettings / KeyboardPreferences / KeyboardThemeJson | Immutable settings, preferences schema, theme JSON; theme-contract.mjs and generated web theme index. Theme is presentation, not semantic key identity. No new reserved bar, no accessibility backdrop sampling, no theme redesign. |

## NewSwipe source review at pinned SHA

Source paths below are relative to app/src/main/java/com/alternative_studios/newswipe/.

| Upstream file | Reviewed behavior and use decision |
|---|---|
| suggest/WordSuggester.java | setKeyRows (row/offset/aspirate/iotized), dictionary readiness, suggestIfLoaded, predictIfLoaded, autoCorrect, notePick/forgetPick/pickCounts; user/usage memory and worker initialization. A should separate immutable request from UI; F provides optional snapshots. Do not port automatic replacement. |
| suggest/KoreanSuggest.java | correct/correctBroken, suggest/suggestPlain/suggestBroken, grammar/morph/context ranking and particle handling. Candidate-only A scope. |
| suggest/KoreanCorrect.java | correct rejects known/implausible words, particleFix/search/spellFix/spellEdits; selective error correction, not unconditional replacement. |
| suggest/TypoModel.java | setRows, proximity weighted table, aspirate/iotized and distance/alignment; geometry-sensitive ranking; build snapshots off hot path. |
| suggest/WordDictionary.java | NSD1/NSD2 packed dictionary, char offsets/byte scores, lookup/prefixRange, lazy chosung indexes. A must measure cold/warm load and license data separately. |
| keyboard/KeyboardView.java | setLayout, onTouchEvent pointer handling/deferred second pointer, visualState-based invalidate; repeat/swipe handling. B should adapt evidence and ordering, not replace S3 layout or event rules. |
| keyboard/FunctionSwipes.java | slotOf, defaults/from/load/action; scoped overrides for function keys. C uses stable S3 IDs. |
| keyboard/SwipeCustom.java | defaultFor/get, absent override vs explicit disable, language-dependent default. C retains S3 defaults. |
| KeyEditPanel.java | Existing keyChar/action/label preference editing. Reference interaction architecture only; independent S3 editor and schema. |

Tests inspected include KoreanSuggestTest (moved final, attached final lookup, chosung, proximity), KeyProximityTest (diagonal neighbors, layout, aspirates), WordDictionaryTest (round-trip, vowel/initial/final matching), CorrectionMemoryTest (repeated picks, snapshot round-trip, correction-only count), FunctionSwipesTest (five slots/default/override/unknown fallback), SwipeCustomTest (English/punctuation and vowel defaults). Also inventory: KoreanContextTest, KoreanLearnTest, BrokenJamoTest, GrammarFormsTest, TypoSuggestTest, UserDictionaryTest, UsageHistoryTest, WordBoundaryTest, PackedAssetsTest, LegacySwipeSettingsTest, KeyboardSwipesTest, FinalSwipesTest, OneHandPrefsTest, ProfileSidesMigrationTest. Upstream tests inspected, not executed as S3 tests.

License: LICENSE is Apache-2.0, NOTICE copyright 2026 Alternative. LICENSE-LAYOUT.md separately reserves CC BY-NC 4.0 layout design (arrangement and swipe rules); do not copy it. THIRD_PARTY_NOTICES.md covers Leipzig CC BY 4.0, NSMC CC0, English SymSpell MIT and Google Ngrams CC BY 3.0, SCOWL, open-korean-text/Kiwi resources, Unicode/CLDR and fonts. Check each exact asset/license and modification notices before reuse; A/D/F must inventory provenance and M consolidate THIRD_PARTY_NOTICES. N0 copies no upstream code, layout or asset.

## Baseline verification

Initial main checkout failed generated theme freshness because Windows autocrlf changed LF into CRLF. Both regenerated JS files matched original bytes after normalizing line endings. Initial Gradle JVM worker launch also failed on the inherited PATH (ClassNotFoundException on path fragment). Process-local PATH correction fixed worker launch. The full main test then ran 803 tests with five source-text assertion failures caused by CRLF in ProductionReadinessConfigTest. Verified 489 tracked LF files against index before normalizing isolated checkout; no staged content difference. Main rerun: 803 tests, 0 failures, 0 errors; check.ps1, lintDebug, assembleDebug PASS. N0 adds .gitattributes to prevent the line-ending issue. No assertion weakened or removed.

Baseline APK SHA256: `78a80d1f61362d5784eccdf099fd01dbfd18ae16382f124c7eb93b4fdf824178` (20,210,496 bytes). Local original APK: D:\S3Keyboard-N0-original-main-debug.apk. Logs: D:\S3Keyboard-N0-baseline-final.log.

Dedicated API35 Pixel 5 AVD emulator-5584, 1080x2340, 2 GiB, software GPU. No physical-device ADB. Dingul smoke: 16/16 expected actions PASS, exit 0, D:\S3Keyboard-N0-baseline-dingul.log, captures/dingul-typing-20261205-232907. IME apps smoke: exit 0, 43 cases total; eight local practice/password/number/URL/email/web-edit/search/multiline cases installed, selected and visible. Chrome and Google Messages installed/selected but not visible: NOT PASS, focus/onboarding/manual verification outstanding. 33 packages missing: SKIP, not PASS. Harness exit 0 does not prove every case or remote delivery. Local evidence: D:\S3Keyboard-N0-baseline-ime\smoke-ime-apps-report.json and screenshots/dumps. No raw evidence pushed.

Post-smoke mixed-transition measurement (NOT controlled typing or physical-device performance):
- PSS 77,527 KiB; RSS 174,688 KiB; swap PSS 365 KiB.
- gfxinfo 43 frames, 22 janky (51.16%); p50 32ms, p90 300ms, p95 500ms, p99 1050ms. Includes launch/transitions and software rendering; not a keyboard latency budget or proof of regression.
- Local files D:\S3Keyboard-N0-baseline-meminfo.txt and D:\S3Keyboard-N0-baseline-framestats.txt.
- Controlled input baseline protocol in 03-TEST-MATRIX.md; physical-device latency and multi-pointer/one-finger evidence remain B/M gates.

## Common baseline status

N0 is an opt-in integration contract and test foundation. No change to existing typing, composing, bars, rendering, remote/watch, app profiles or themes; runtime wiring belongs to M, B owns view hot path. No claim that NewSwipe user features are delivered.
