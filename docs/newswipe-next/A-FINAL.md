# A — Korean language and correction engine FINAL

## Delivery
- Repository: Superl3/S3Keyboard; owner A only.
- Frozen N0 base: 18b8d9815953e87292c3eeec2da8f83a607403fe.
- Implementation commit: df343bb4a1034f3a60dbf0e5c6c9721b4e7e81a1.
- Branch: feature/ns-a-language (explicit user instruction takes precedence over N0's default A branch spelling).
- Target: integration/newswipe-next; PR https://github.com/Superl3/S3Keyboard/pull/7.
- Version: 0.2.10 / 10, N0 allocation. No main merge or device access.
- Upstream reference: TechTree-Alt/NewSwipe at 0ce7030ea4baa639dc837f86e16611e10838bf43.

## Implementation and ownership
Seven A-only Java classes: KoreanCorrectionEngine, KoreanDictionary, KoreanTypoModel, KoreanSpellRules, KoreanCandidateRanker, KoreanContextModel, KoreanKnownWords.
Weighted jamo edit distance supports substitution, omission, duplication, transposition, actual layout-based adjacency and Dingul same-key direction costs. Broken compound vowels/finals and separated jamo are recovered through candidate search. Conservative spelling, particle, stem/ending and context rules preserve known and plausible colloquial forms. Confidence is relative, not a calibrated probability; Candidate.source identifies reason. Original remains in Request; no auto-application.
The base dictionary has 50,000 words, 30,000 context pairs and a known-word protection filter. Optional ZIP contains 80,000 words and 60,000 context pairs. The bundled data total is 909,112 bytes; optional ZIP 1,209,195 bytes. No runtime network dependency.
Worker queue is bounded/latest-only; cancellation, revision/generation and load failure are handled without modifying the editor. Separate loading lock avoids blocking submissions during initialization. Optional learning is supplied by the existing N0 interface; no dependency on F implementation.

Changed paths: app/src/main/java (seven classes above), app/src/test/java (KoreanCorrectionEngineTest, KoreanCorrectionBenchmarkTest, KoreanGeneratedTypoTest), app/src/test/resources/newswipe-ko/evaluation.tsv, app/src/main/assets/newswipe-ko (dictionary/context/known filter and three notices), tools/newswipe-ko (build_dictionary.py, package_optional.py, packs/ko-standard-s3k.zip), docs/newswipe-next/A-LICENSES.md, app/build.gradle (two allocated version defaults only). This final report is a separate documentation commit. No existing IME Service, automata, touch path, settings UI, or N0 contracts modified.

## Upstream and licensing
Reviewed TypoModel, KoreanCorrect, KoreanSuggest, KoreanMorph, KoreanForms, BrokenJamo, WordDictionary, WordSuggester, NextWords, KnownWords, dict/eval and generation scripts. KnownWords was adapted with package/class change and allocation bound; other engine code independently authored. No upstream layout or font copied. Data transformed from the pinned available 50k base and standard pack, not assumed 70k described by a different BUILDING.md revision. CC BY attribution and Apache notices accompany both distributions. Detailed provenance, transformations and limitations: A-LICENSES.md. M should expose attribution in the consolidated license screen.

## Verification
Local canonical scripts/check.ps1 PASS (D:\S3Keyboard-A-check2.log, BUILD SUCCESSFUL in 1m 3s): 830 tests / 113 suites, 0 failures, 0 errors, 0 skipped; includes 820 baseline and 10 new tests; lintDebug, assembleDebug, theme audit zero warnings, 70 settings fields / zero unused. Node syntax check and git diff --check / staged diff check PASS.
Debug APK from the canonical pre-commit check: app/build/outputs/apk/debug/app-debug.apk, 21,182,701 bytes, SHA256 ce7464cd2486dcdeb069cbb98c80135b134ea0fd1bee42385ebbfe0a5926a32a. This is pre-commit evidence, not a claim of exact final commit metadata. A subsequent notice-only refresh was included in the implementation commit.

All five mandatory cases top1 PASS on both layouts:
- 고ㅔㄴ찮아요 -> 괜찮아요
- 안너ㅜㅇ하세요 -> 안녕하세요
- 엊ㅅ이 -> 없이
- 됬다 -> 됐다
- 재밋네요 -> 재밌네요

Fixed fixture top1/top8 21/22 each layout; preservation offers 0/19 each. Remaining fixed miss 안녕하세여 is ambiguous colloquial spelling, intentionally retained.
Generated trials use actual S3 factory rows and existing automata, seed 20261205, 40 words per mutation category:
| Layout/category | Top1 | Top8 |
|---|---:|---:|
| Dingul direction | 29/40 | 29/40 |
| Dingul omission | 29/40 | 31/40 |
| Dingul duplicate | 34/40 | 34/40 |
| Dingul transpose | 31/40 | 31/40 |
| Dingul total | 123/160 | 125/160 |
| QWERTY adjacent | 25/40 | 27/40 |
| QWERTY omission | 30/40 | 31/40 |
| QWERTY duplicate | 34/40 | 34/40 |
| QWERTY transpose | 31/40 | 31/40 |
| QWERTY total | 120/160 | 123/160 |

Additional preservation: 0/60 offers on each layout; combined 0/79 fixture observations per layout (not necessarily unique words or independent population samples). No claim of production-wide accuracy.
Desktop JVM full-check benchmark:
| Layout | Cold ms | Warm p50 ms | p95 ms | p99 ms | Heap delta bytes |
|---|---:|---:|---:|---:|---:|
| Dingul | 252.549 | 0.182 | 4.395 | 5.209 | 6839616 |
| QWERTY | 103.367 | 0.165 | 4.031 | 5.840 | 6822688 |
Cold values are first load/lookup in the same JVM with different initialization/JIT conditions, not a controlled layout comparison. Heap is JVM estimate, not Android PSS. Android device performance and integration NOT RUN (M-owned).

During development, a loader/submission monitor deadlock was diagnosed with thread dump of the A test worker and fixed; a regression test covers cancellation and stale revision. A Dingul false offer for 연구했어요 was fixed through productive noun+하다 morphology. First check environment failed due to PowerShell PATH; process-local PATH fixed, canonical rerun PASS. apply_patch batch wrapper rejected arguments; scoped UTF-8 file writes were used instead. No permanent environment changes or other worktrees touched.

## M handoff
Use KoreanCorrectionEngine.bundled(AssetManager,KoreanTypoModel), or optionalPack(File,KoreanTypoModel) with immutable app-private validated ZIP. fromRows(List<KeyboardRow>) constructs the actual layout snapshot. Optional pack manifest SHA values are provenance, not runtime signature validation; loader checks dimensions/fingerprint and fails closed. M owns optional-pack import and selection UI.
Submit request + optional learning snapshot + completion via submit; completion runs on worker with generation and Result. On main thread revalidate engine.isCurrent(g,result) and result.canApplyExplicitPick against current live session, text, offset and selection before presenting/applying an explicit pick. cancel/close on session or layout changes; do not use suggest synchronously on input hot path. No forced suggestion bar, geometry change, or automatic replacement. Do not invoke in password/raw/Remote restricted fields; M owns eligibility at service boundary.
The immutable N0 contract requires no changes. F may provide learned scores; engine runs without F. The morphology is intentionally lightweight, not a full morphological analyzer; known-word protection trades recall for preservation and may suppress ambiguous real typos. The layout model uses actual mapping, not empirical per-user touch distributions. Physical verification, final integration, consolidated notices, and remote CI status remain M/release gates. No claim of completed runtime activation or physical testing.
