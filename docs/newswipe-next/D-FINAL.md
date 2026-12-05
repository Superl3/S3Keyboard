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
