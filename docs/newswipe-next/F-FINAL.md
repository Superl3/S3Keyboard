# F-FINAL — Local Personalization & User Dictionary

Status: **F implementation and local verification complete; remote CI blocked by shared SDK setup. Ready for M integration review, not a release or end-to-end IME PASS.**

## Source, ownership and version

- Repository: Superl3/S3Keyboard.
- N0 frozen BASE_SHA: `18b8d9815953e87292c3eeec2da8f83a607403fe` (peeled `newswipe-next-n0-base`; checked against the remote integration branch at F start).
- Implementation commit: `4d7d2ad19118eced2aa3fd13cb37bd73eab6ec47`.
- Branch: `feature/ns-f-personalization` (explicit F assignment takes precedence over older N0 branch spelling).
- PR: [#3](https://github.com/Superl3/S3Keyboard/pull/3), target `integration/newswipe-next`. No merge to main or another worker's branch.
- Version: 60 / 0.2.60, within F's N0 allocation. The report-only commit is part of the same work unit, not a new APK version. The exact implementation SHA is above.
- Isolated checkout: `D:\S3Keyboard-F-20261205`. Used Git/rtk and apply_patch. The local report was created and staged, but writing the Git commit object returned Permission denied, then the desktop connection became intermittent. The report is finalized through GitHub's contents API on the existing F branch only; local staged work is preserved. No reset, force-push, changes to other checkouts, or changes to shared contracts, runtime, prefs, manifest, CI or backup files.

## Reference investigation and provenance

Directly inspected NewSwipe at pinned N0 commit `0ce7030ea4baa639dc837f86e16611e10838bf43` in `D:\NewSwipe-N0-reference-20261205`: UserDictionary (bounded frequency, forget/block/unblock and clear), UsageHistory (word, pair and ending/context counts), WordSuggester.learnInto/pickCounts/notePick/forgetPick (bounded correction evidence, lexical checks, explicit selection), CorrectionMemory (two repeated choices, automatic correction and removal), and the offline English privacy guide. F does not port NewSwipe's two-choice automatic replacement, raw two-word associations, exact ending histories, or file formats. No source, dictionary, font, asset or CC BY-NC 4.0 layout material copied; no new third-party dependency or attribution-bearing reuse. The Apache 2.0/NOTICE and separate upstream asset/layout licensing constraints recorded by N0 remain applicable to other workers' reuse.

Reviewed S3Keyboard TouchBiasStore, TypingEventJournal, LearningEpoch, EditorInputPolicy, app-profile restrictions and frozen NextEditorSession/NextLearningContract. Touch learning and diagnostic redaction remain unchanged. F has an independent language epoch and never interprets a touch correction/delete sample as proof of a word error.

## Changed files

Under `app/src/main/java/com/superl3/s3keyboard/`:

| File | Actual implementation |
|---|---|
| NextUserDictionary.java | Unicode bounded word validation; immutable manual/learned/blocked settings views. |
| NextLanguageLearningStore.java | Worker-owned aggregate state, bounded entries, correction counters, expiry, tombstones, versioned binary codec with CRC32, app-private no-backup AtomicFile and committed-byte verification. |
| NextLearningQueue.java | Single FIFO worker, bounded queue, explicit rejection when full, no caller-runs fallback. |
| NextLearnedScoreProvider.java | Frozen Provider implementation, async initialization/writes, immutable publication, opt-in and epoch checks, manual management, recovery consent, context snapshot and verified retype ingress. |

Under `app/src/test/java/com/superl3/s3keyboard/`: NextLanguageLearningStoreTest, NextLearnedScoreProviderTest, NextLearningQueueTest, NextPersonalizationEvaluationTest. Only other implementation change is the two allocated version defaults in app/build.gradle. This report is the sole F-owned documentation addition.

## Policy decisions and storage limits

- Default OFF every provider initialization. M supplies explicit saved opt-in, never infer consent from a word file. N0 Permit requires an eligible live editor and positive matching epoch. Enqueue and pre-write checks reject closed, stale and restricted sessions; opt-in transitions and successful administrative mutations revoke earlier permits. Process-local epoch allocation prevents reusing old permits on provider reopen.
- Manual words and automatic entries are distinguished. Manual score 0.5; ordinary learned scores require at least four spaced commits over at least 24 hours (0.08 to 0.15) or three net explicit correction picks (up to 0.16). Context boost up to 0.03, total auto score <=0.19. Counts saturate at 32; timestamps use five-minute buckets; repeated observations within a bucket do not accumulate ordinary positive evidence. Scores are ranking hints, not probabilities, and never authorize replacing text.
- Context stores only one of five broad classes (none, Hangul without/with final consonant, Latin, other). Exact previous word, sentence, sequence and raw word pair are not retained in the file. Whole-word inflected and colloquial forms are preserved verbatim; no separate morphological-ending model. A may use those words as candidates, not infer grammar from F.
- Explicit picks use a conservative one-code-point edit/transposition gate; rejected picks reduce net score and can reverse recent original-word suppression. A/M must label actual correction selection/cancellation, not ordinary completion or browsing. Two independent corrected-away/retype observations suppress the automatic score of the original. No negative engine scores; manual entries remain protected. Unobserved recurring typos cannot always be distinguished from genuine words without A's lexical evidence; no claim of universal typo detection.
- Verified immediate retype ingress is optional: same committed range, different valid words, <=2 seconds, conservative edit-distance gate in worker. A backspace alone never counts, and the replacement is not promoted solely from this signal.
- Maximum 64 UTF-16 units per word, letters/marks only with a leading letter, no whitespace, numeric payload, email or URL. Exact spelling/case retained. Manual+automatic entries <=128, blocked <=128, serialized file <=64 KiB, queue <=128 waiting tasks plus one active. Eviction prefers untrusted auto entries and never removes manual entries or silently evicts tombstones. If an administrative operation exceeds capacity it reports FAILED.
- Automatic entries expire after 30 days from last observation; pruning on load/worker activity and snapshot-triggered maintenance, not a scheduled timer. Expired cache fails conservative (manual-only) until maintenance completes. Manual words and tombstones persist until explicit edit/clear. A clock rollback discards future-dated auto records. File stays in `Context.getNoBackupFilesDir()/next-language-v1.bin`, excluded from system backup. No network, telemetry, raw diagnostic text or external LLM. It is app-private plaintext binary, NOT application-level encrypted storage or secure physical erasure.
- Delete removes applicable entry and records durable tombstone; rename blocks old spelling and registers new; explicit registration may remove the block; unblock/clear are explicit user actions. Completion APPLIED only after committed-byte verification. Failure disables publication; never claim unsuccessful deletion succeeded. Old queued events cannot restore deleted data following a successful mutation. Unknown schema is preserved/fails closed. Corrupt record is replaced by empty data and persisted recovery-consent flag; enabling requires explicit acknowledgment or confirmed clear. Android AtomicFile platform recovery itself requires device validation.

## M/A integration contract and requests

No frozen contract changes requested. All shared wiring stays M-owned:

1. Use one application-owned provider per process, initialized with `NextLearnedScoreProvider.open(context)`. Do not create one per editor or open concurrent writers. Initialization is asynchronous; `ready()`, `epoch()` (0 when unavailable) and `requiresRecoveryConsent()` are nonblocking. Until ready use EMPTY/NONE. Never wait for `awaitIdle()` on UI/input thread. Close when owning process/service lifecycle ends; avoid reopening a writer while an old writer is still draining. Already-started durable I/O may finish after opt-out/close; queued work is revalidated. No synchronous disk I/O under the input lock.
2. M owns real EditorInfo/effective profile/secret-mode/Remote/raw policy. Use `setLearningEnabled(savedExplicitOptIn)` when ready, check its return; close NextEditorSession on policy, mode, editor or opt-in transitions. Use the F provider's current epoch to issue a new Permit, not the independent TouchBiasStore LearningEpoch. Never read text in restricted fields for F. Use EMPTY on any unavailable/forbidden/stale state. Cached snapshots already handed to a consumer cannot be retracted: discard them and outstanding correction requests on session/policy/epoch change; verify current editor before any explicit pick. Opt-out does not erase existing words; provide clear/delete controls even while learning is off.
3. `COMMITTED(word, previousWord)` only after actual editor acceptance of a bounded complete word (not every syllable, key, composition or whole sentence). `EXPLICIT_PICK(word=chosen, previousWord=original)` only after verified actual correction transaction. `REJECTED(word=rejectedCandidate, previousWord=restoredOriginal)` only on verified cancellation of that correction. Do not feed suggestion display, an arbitrary delete, clipboard data, programmatically inserted text, or sensitive contexts. If provenance is missing, omit the event. Optional `enqueueReplacement(permit, original, replacement, elapsedMs, exactRangeVerified)` only after M verifies the same committed range and immediate retype. Do not independently read an InputConnection from F.
4. A consumes `snapshot(permit)` (context neutral) through frozen Provider; optional `snapshotForContext(permit, boundedPreviousWord)` if M supplies it safely. Score=0.5 indicates explicit registration; <=0.19 is weak automatic evidence. Preserve known valid original words and do not confuse a high user score with an instruction to auto-correct; blocked means no personalized score/relearning, not global dictionary censorship. Apply only explicitly selected candidates. Real A accuracy/calibration and context ranking need integrated evaluation.
5. Settings operations: `dictionary()` returns immutable manual/learned/blocked views for local settings only. `register(word, epoch, callback)`, `rename(old,new,epoch,callback)`, `delete(word,epoch,callback)`, `unblock(word,epoch,callback)`, `clear(epoch,callback)`, `acknowledgeRecovery(epoch,callback)`. Serialize admin operations and get fresh epoch after each APPLIED. Callback can run on worker or caller on immediate rejection; marshal to main for UI. APPLIED/STALE_EPOCH/DISABLED/FAILED must be surfaced honestly. If unavailable after write failure, disclose possible old durable record and require retry/reopen, not a successful delete notice. M owns settings UI and reset wiring including separate touch-learning reset. Clear invalidates snapshots and revokes queued work; do not allow backup restore to silently reintroduce deleted words.
6. Backup boundary: there is deliberately no callable export/import or external transfer path in F. Only a separately selected explicit manual-dictionary export should be eligible initially, using a reviewed authenticated encryption and password/KDF/key-management contract with explicit consent; no automatic inclusion in ordinary preferences/theme backup, system backup, usage stats, context or logs. M must gate data access/export and confirm restore semantics, maintain tombstones and prevent stale backup resurrection, and test consent and encryption before enabling any such option. No unencrypted fallback. Local dictionary view is not an export authorization. M may extend the contract after review; do not claim encrypted backup is implemented.
7. M owns actual device end-to-end tests, secret/no-learning mode wiring, physical latency, process death/Android AtomicFile failures, and CI workflow. No ADB used by F. No forced bar, geometry or dispatch changes.

## Executed verification

| Gate | Result |
|---|---|
| First focused Gradle tests | PASS (18 tests before added recovery and reopen cases) |
| Final full testDebugUnitTest | PASS: 840 tests, 0 failures, 0 errors (N0 820 + F 20) |
| F store suite | PASS 7/7: repeat/retype, picks/undo, context/no previous word, capacity, expiry, codec integrity, Unicode |
| F provider suite | PASS 11/11: policy/opt-in, administration, actual temporary-file reopen, clear/delete races, session close, save failure, corruption/consent/expiry, epoch reopen, verified retype |
| F queue suite | PASS 1/1: saturation, ordering, caller isolation |
| F synthetic ranking harness | PASS 1/1: NONE vs real F provider, no A dependency |
| scripts/check.ps1 | PASS, 1m10s Gradle build, exit 0 |
| lintDebug | PASS, 0 errors, 27 warnings, none attributed to F source names |
| assembleDebug | PASS, APK exists |
| node --check web-theme-builder/app.js | PASS |
| git diff --check and staged diff --check | PASS |
| Physical-device/real IME/Android AtomicFile fault injection | NOT RUN; M gate |
| Actual A Korean engine accuracy/false corrections | NOT RUN; A/M gate |
| Remote CI for implementation | FAIL during SDK setup before F compilation, see below |

Synthetic ranking harness: 5/8 -> 8/8 correct candidates (62.5% -> 100%); unintended changes of expected-unchanged originals 2/5 -> 0/5. Deliberately constructed fixtures and fake candidate scorer/known-word protection, not representative corpus or actual engine accuracy. Real provider state and NONE are exercised, while the JVM file fixture uses NIO atomic replacement, not Android AtomicFile. Test names, results and log paths are reproducible from the implementation SHA.

Local evidence: `D:\S3Keyboard-F-focused.log`, `D:\S3Keyboard-F-full-check.log`, checkout `app/build/test-results/testDebugUnitTest/TEST-*.xml`, `app/build/reports/lint-results-debug.html`. APK `app/build/outputs/apk/debug/app-debug.apk` from implementation commit, 20,238,353 bytes, SHA256 `ccf922dedee4d1b09d0333c6e6b846888a020982ac4ab46db62ee1bb0adc6a53`. Local only, not installed and not presented as a GitHub CI artifact. No sensitive evidence files committed.

## Shared CI blocker — M action required

[Android CI run 47535767533](https://github.com/Superl3/S3Keyboard/actions/runs/47535767533), [job 145722688612](https://github.com/Superl3/S3Keyboard/actions/runs/47535767533/job/145722688612) for implementation SHA completed FAILURE. Checkout and JDK17 setup passed. The unchanged baseline workflow `.github/workflows/android-ci.yml` uses `android-actions/setup-android@v3` without explicit package input. Its command-line tools 16.0 invoked `sdkmanager tools`, which returned "Warning: Failed to find package 'tools'" and exit 1. Unit checks, APK build and upload were all SKIPPED. This is a confirmed setup failure, not evidence that remote code tests passed or failed.

M owns CI and scripts. Repair the obsolete package invocation in shared workflow (review current action version and explicitly select supported SDK packages, or use the runner's installed SDK with verified platform 35/build tools; inspect release-apk.yml for same issue). Validate on integration and rerun all required gates including lint. Do not alter CI from F or bypass a failing check. A blind retry of the same obsolete package configuration is not a fix. Reporting commit may trigger a new PR run; observe that run separately. PR remains open for M review and must not merge to main.

**F handoff:** implementation, local automated verification, versioned APK, final report, remote commits and integration-target PR complete. CI infrastructure remediation and actual feature wiring remain explicit M gates. This is not a claim that the full project or the release is complete.
