# Parallel ownership and version allocation

## Branch rules

Base: integration/newswipe-next at the immutable N0 freeze tag `newswipe-next-n0-base` (resolve exact commit; do not use moving HEAD after M starts). Fetch the tag/branch and verify equality to the N0 handoff SHA. Each branch starts from that exact SHA, targets integration/newswipe-next via PR, never main. No rebasing onto main or another worker's branch. N0 contract classes and their tests are frozen; request contract changes in the worker FINAL document for M. Existing work outside this clone is not touched.

All Java paths below are relative to app/src/main/java/com/superl3/s3keyboard/; test counterparts under app/src/test/java/com/superl3/s3keyboard/. New files listed are reserved names; keep additional private helpers in the same owner-specific naming family, not shared files. Each worker owns its dedicated resources/assets and docs/newswipe-next/<ID>-FINAL.md. Shared resources/Manifest/CI/scripts require M.

| Worker | Branch | versionCode range | Initial versionName |
|---|---|---:|---|
| N0 | integration/newswipe-next | 4 | 0.2.0 |
| A | feature/newswipe-next-a-korean | 10-19 | 0.2.10 |
| B | feature/newswipe-next-b-input | 20-29 | 0.2.20 |
| C | feature/newswipe-next-c-mapping | 30-39 | 0.2.30 |
| D | feature/newswipe-next-d-edit-emoji | 40-49 | 0.2.40 |
| E | feature/newswipe-next-e-layout | 50-59 | 0.2.50 |
| F | feature/newswipe-next-f-learning | 60-69 | 0.2.60 |
| M | integration/newswipe-next | 70+ | 0.3.0 |

Each handoff changes both default version fields in app/build.gradle; increment within assigned band (versionName follows patch code). Do not exceed range without M. Only these two lines may overlap. M resolves version conflict once, taking at least 70 and greater than all integrated artifacts, then increments on later work. Do not install independent lower versions over unrelated user APKs.

## Exclusive file allocations

A — new KoreanCorrectionEngine.java, KoreanDictionary.java, KoreanTypoModel.java, KoreanSpellRules.java, KoreanCandidateRanker.java and matching focused tests; app/src/main/assets/newswipe-ko/; docs/newswipe-next/A-LICENSES.md. KoreanCorrectionContract.java frozen. No EnglishQwertyInputAssistant or Service changes.

B — HangulKeyboardView.java, TouchResolver.java, DingulSlideIntentResolver.java, GestureState.java, GestureThresholdPolicy.java, OneFingerInputSession.java, OneFingerPointerOwnership.java, OneFingerSelectionGeometry.java, RepeatController.java, DingulInputDiagnostics.java, KeyboardDebugOverlayRenderer.java, KeyboardEdgeGestureGuard.java, KeyboardFeedback.java, PreviewBubbleAnimation.java, SingleTapCommitModePolicy.java; new NextGestureEvidence.java and matching focused tests. Do not edit factory, calculator, semantic mapping or persistence. NextInputTrace.java frozen. No independent dispatcher.

C — GestureKey.java, GestureAction.java (backward-compatible semantics only), new NextCustomKeyStore.java, NextCustomKeyEditorActivity.java, NextCustomKeyMappingResolver.java, matching tests; dedicated res/layout/newswipe_key_*.xml and res/values/newswipe_key_strings.xml. No shared strings, Manifest, Factory/Calculator or view touch code. NextKeyMapping.java frozen.

D — new NextEditCommandExecutor.java, NextEditPanelController.java, NextEmojiPanelController.java, NextEmojiCatalog.java, matching tests; assets/newswipe-emoji/, dedicated res/layout/newswipe_edit_*.xml, newswipe_emoji_*.xml and res/values/newswipe_edit_strings.xml. NextPanelSession.java frozen. Existing TextAction, clipboard and editor transaction code shared with M; do not edit.

E — KeyboardLayoutCalculator.java, KeyboardLayoutFactory.java, KeyboardLayoutProfile.java, KeyboardLayoutProfiles.java, KeyboardRow.java, KeyboardRowMetrics.java, LayoutGeometrySnapshot.java, KeyboardErgonomicsOptions.java, LayoutEditorActivity.java, LayoutEditorState.java, LayoutEditorHandleView.java, LayoutEditorOverlay.java, new NextScreenLayoutProfiles.java, NextViewportResolver.java, matching tests and res/values/newswipe_layout_strings.xml. NextViewport.java frozen. No HangulKeyboardView or shared settings/prefs edits. Coordinate identity-affecting factory changes with C/M via request.

F — new NextUserDictionary.java, NextLanguageLearningStore.java, NextLearnedScoreProvider.java, NextLearningQueue.java and matching tests. Dedicated app-private language store; no edits to TouchBiasStore, TypingEventJournal, LearningEpoch, shared backup/reset or KeyboardPreferences. NextLearningContract.java frozen. No A engine dependency.

M — S3KeyboardService.java, S3KeyboardCommandTarget.java, KeyboardCommandRouter.java, KeyboardCommandDispatcher.java, KeyboardCommandRoute.java, KeyboardCommands.java, InputConnectionTextOperator.java, EditorInputPolicy.java, InputSessionSettingsResolver.java, KeyboardSettings.java, KeyboardPreferences.java, shared schema/backup/reset, AppInputProfileResolver.java, existing TextAction/EnglishQwertyInputAssistant/clipboard/Remote/Watch wiring, AndroidManifest.xml, shared resources, CI, scripts, themes and contract files if approved. M owns shared integration tests including KeyboardCommandDispatcherTest, ProductionReadinessConfigTest and the N0 contract tests. No A-F edits outside ownership unless M coordinates. M owns physical device ADB tests and per-device queue.

## PR and handoff

Before work read AGENTS.md, docs/agent-workflow.md, docs/agent-handoff-current.md, 00-BASELINE.md and 01-CONTRACT.md. Verify base SHA and clean/safe worktree. Each FINAL: exact base and implementation commit(s), changed files, tests and outcomes with logs, limitations, licensing, version, dependency requests, PR link. Run existing unit tests, lint, debug assemble, scripts/check.ps1, git diff --check and relevant node checks. Do not call unexecuted test PASS. No force push or main merge. M reviews ownership diff, resolves shared wiring and validates real integration.
