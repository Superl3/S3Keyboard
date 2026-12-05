# D — FINAL handoff

Status: D implementation ready for M review; runtime integration and physical device validation pending.

- Base: `18b8d9815953e87292c3eeec2da8f83a607403fe` (N0 frozen tag).
- Implementation: `48ec5a09f5cade4288e453dad1df2ac05a2ac640`.
- Branch: `feature/ns-d-text-tools` (explicit user assignment supersedes N0 branch spelling); target `integration/newswipe-next`; PR https://github.com/Superl3/S3Keyboard/pull/4.
- Version 40 / 0.2.40.

## Changes

New production files: NextEditCommandExecutor, NextEditPanelController, NextEmojiCatalog, NextEmojiHistory, NextEmojiPanelController, NextClipboardPanelController, NextPanelSearchInput, NextPanelUi. Dedicated Korean-default strings in values/newswipe_edit_strings.xml. Emoji assets under assets/newswipe-emoji (catalog, generator, source hashes, Unicode license, asset attributes). Only shared change is the assigned two version defaults in app/build.gradle. No changes to frozen contracts, Service, dispatcher, existing stores, Manifest, geometry or themes.

## Evidence

Committed implementation check.ps1 PASS: 840 tests, 0 failures, 0 errors (20 new tests across NextEditCommandExecutorTest, NextEmojiCatalogTest, NextClipboardPanelControllerTest and NextPanelSearchInputTest), lintDebug and assembleDebug PASS. Node syntax check and staged/unstaged git diff --check PASS. Log D:\S3Keyboard-D-committed-check.log. Debug APK 20,444,097 bytes, SHA256 7fb001a5efbe0587ce4aeb6981355c4d93b5dbed36d0e0f55892c4bde71c971d; BuildConfig commit 48ec5a0, version 40. Tests exercise production executor using proxy InputConnection and pure boundary/catalog/search code; not a real editor or device proof. Physical device, rotation, visual QA, actual composition and app transition integration NOT RUN (M gate).

Initial full check found direct key/menu dispatcher architecture violation; fixed by existing dispatcher and authority bridge, without weakening tests. Lint found API24 String.codePoints and global missing translations after adding locale resources; fixed API23 loop and Korean default strings, not suppressions. Initial staged diff found one missing Korean annotation trailing tab; regenerated with official English fallback. Final checks on implementation commit green.

## Data provenance

Unicode Emoji 16.0, CLDR release-46, 3781 sequences, 1,346,543 bytes, SHA256 34ed53687adb1bed5423240fd394b8944a7dba84ebc0f09e1c54ca74bf78b56d. Unicode-3.0 notice and exact source hashes bundled. NewSwipe pinned 0ce7030ea4baa639dc837f86e16611e10838bf43 reviewed for editor/emoji/clipboard patterns; no upstream code or layout copied. M consolidates THIRD_PARTY_NOTICES.

## M integration requests

- Mount temporary panels in existing keyboard bounds; no forced toolbar; restore previous geometry, mode and theme on dismiss. Wire host callbacks to the single current NextEditorSession and NextPanelSession ticket. Close on input/connection replacement, mode/policy loss, rotation, competing panel, finish input/back. Stop repeat and discard view instances on dismissal.
- Implement Authority.prepare with existing composition reconciliation, current connection identity and transaction invalidation. Authority.contextMenu must use a shared allowlisted ImeConnectionDispatcher helper (copy/cut/paste/selectAll/redo); do not bypass central authority. Wire document start/end and vertical selection Extra actions through M-owned routing. For editor key events, acceptance does not prove movement; verify actual selection on device. Unsupported editor returns false rather than guessing.
- Load catalog off main thread and only publish to current ticket; handle load failure. Context keywords only on explicit request, bounded, policy-checked, no persistence. History is opt-in and gated by learning policy; connect clearRecent/clearAll to global opt-out/reset and backup policy. Existing clipboard listeners/stores and reserved phrases remain authoritative; ensure only explicit live stored-text selection can call insertion. Refresh extension panel when existing listener updates history. Do not expose images: optional image commit deliberately deferred until MIME support, grants/revocation and expiry verified; no image storage or URI handling introduced.
- Real editor matrix: empty, selection, multiline, grapheme and actual composition, password/URL/raw/Remote, rotation/app switch/connection replacement, unsupported editor, theme and geometry restoration. All are integration/physical gates, not claimed PASS here. CI pending at time of report.

## Follow-up: D panel Android QA (2026-12-06 KST)

Status: D-owned implementation, responsive panel remediation, local regression and isolated Android view QA completed. M service integration and physical-device gates remain open. This section supersedes the earlier visual-QA NOT RUN statement.

- Responsive implementation/evidence commit: `8686e1d5204f24170a0f3b3c4b35c1bbb2d2c141`. Same assigned version 40 / 0.2.40.
- Dedicated emulator-5596, API 35, 1080 x 2340, density 2.75; landscape 2340 x 1080. Reproducible fixture and evidence: [D-qa/README.md](D-qa/README.md). Fixture sources remain documentation-only and were copied into an isolated detached QA checkout, never production sources.
- Found real 150dp emoji viewport defect: header, search, categories and footer exhausted vertical space. Fixed compact controls, combined paging/category navigation, expanded-query dedicated viewport with three letter rows and fixed controls, scrollable number row, and localized query keyboard initialization. Editing commands now fill available space without clipping; compact clipboard chrome preserves content area.
- Verified on Android: 150dp light emoji list, Korean query composition and search results, pizza insertion into actual EditText; 150dp dark edit command layout, 260dp light edit layout, 260dp dark clipboard list and saved-phrase insertion/close; 150dp dark landscape emoji row and all categories. Captures and UI XML use synthetic data.
- Final isolated fixture probe: 13/13 PASS (grapheme movement/selection, copy/cut/paste, word/line movement, empty editor, clipboard insertion, closed ticket, password and remote denial). Actual Android EditText/InputConnection, not the production IME service. See [final-probe.log](D-qa/final-probe.log).
- Final committed production check.ps1 PASS: 840 tests, zero failures/errors/skips; lintDebug, assembleDebug PASS; git diff --check PASS. Log: D:\S3Keyboard-D-QA-committed-check.log. Production APK 21,033,563 bytes, SHA256 `cbfc77f9c7b47dcf976cbf306187f1e6db459622b758cafa5fa7de7aeb1f78c3`. Initial rerun failed because the inherited Windows PATH was misinterpreted by Gradle test workers (ClassNotFoundException involving Files/Sunshine); sanitized process-local PATH and reran successfully. No repository test or shared environment changes.
- M still owns actual IME dispatch, editor/app/connection switch and composing lifecycle, service-level rotation, all-mode privacy, physical-device/theme/accessibility matrix, and integration CI. Earlier PR CI SDK setup failed to find package 'tools' (run 47535884552); shared CI configuration is not modified here. Optional image clipboard remains intentionally deferred.
