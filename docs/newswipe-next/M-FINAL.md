# M integration checkpoint - 2026-12-06 KST

**Latest checkpoint:** [M-033-PRETEST.md](M-033-PRETEST.md) supersedes the historical implementation and automatic gate status below. v0.3.3 (73), 924/924 local tests, exact committed debug APK built. Integrated device acceptance remains NOT RUN.

Status: PARTIAL. Integrated source and local automatic gates PASS. Runtime acceptance, performance comparison, production readiness, and final release remain OPEN. This is not an acceptance or release sign-off.

## Provenance

- Branch: integration/newswipe-next; final PR target: main (draft until acceptance).
- Original main: f08aea466c5c826e66481ab14d7a56e1731cfd15.
- Frozen N0 base: 18b8d9815953e87292c3eeec2da8f83a607403fe.
- M runtime implementation commit: 358d894bb892770f0f81236fabc4d19205a4f174.
- Version: 0.3.0 / 70.
- Isolated worktree: D:/S3Keyboard-M-20261206.

| Worker | PR | Exact reviewed head | Report |
|---|---|---|---|
| A | #7 | b1ee6003278f68fbb31ffafa9d19a243e60f64ed | A-FINAL.md |
| B | #6 | bfc2f9d62c645e18fb14d20b51d5f7c4aa12d262 | B-FINAL missing at review |
| C | #2 | f940427a1a29a30b1abff3882229ce16e2774ab8 | C-FINAL missing at review |
| D | #4 | 4c8d2d527163b60b4dfad79b347e325b891f8bce | D-FINAL.md |
| E | #5 | 3e1db9009af3438cd8dd1a20ae2281264a75243d | E-FINAL.md |
| F | #3 | 0e6e0c851aef3c8e13b98d7fd8283d1ec05d68a5 | F-FINAL.md |

All six pinned heads have the frozen N0 base as ancestor. M merged these snapshots without rebasing main or changing the worker branches. Missing B/C completion reports are not treated as completed worker acceptance.

## Integrated runtime

- S3KeyboardService / NextCorrectionEditor: explicit Korean word candidate request, bounded asynchronous engine, exact live editor snapshot and epoch validation, explicit candidate apply and guarded restore. Existing English explicit correction and existing text action path remain separate. No automatic correction or forced suggestion strip.
- S3KeyboardService / NextPersonalizationRuntime / NextPersonalizationActivity: app-owned local provider, default-off explicit opt-in, manual dictionary management, verified selection/rejection learning. Restricted editor policy is checked at request/apply/learning boundaries. No general typing history is collected by this integration.
- HangulKeyboardView / NextCustomKeyMappingResolver / dispatcher and command targets: scoped key mapping runtime for standard resolved release, long press and selected accessibility paths; dedicated current-word command; mapping editor entry. Default maps remain unchanged.
- Ticketed text-edit and emoji panels wired into current editor connection and session lifecycle. Legacy Text Tools remain accessible.
- Saved opt-in viewport profiles drive measurement and layout; authoritative slots and split-gap horizontal cursor control; existing defaults and restricted-mode fallbacks preserved.
- Debug-only opt-in trace adapter records limited accepted/rejected editor results, not complete acceptance latency.
- CI: remove obsolete sdkmanager tools request; install explicit supported SDK packages, enable integration push CI, lint and theme checks. Release SDK setup also updated. No release tag created.

Changed runtime files are enumerated in git show --stat 358d894. See FINAL-TEST-MATRIX.md for verified gates and evidence.

## Remaining gates / known limitations

- B/C missing FINAL reports; review subsequent worker commits individually, not blanket merges.
- Actual editor accept/reject timing is incomplete (currently limited to English text and ordinary Space). Controlled p50/p95/p99, redraw and frame time, memory, thermal/refresh rate comparison against baseline and Korean/multitouch/one-finger tests remain open. Trace events are not equivalent to actual delivery.
- Verify actual Korean candidate preview/application/Undo, cancellation and stale-result behavior on Android, and explicit English and sentence/selection correction separately. New Korean whole-sentence correction and unified preview for existing English correction are not complete.
- C: bottom-row reorder/hide wiring and complete one-finger/custom mapping hint/accessibility parity are open.
- D: searchable enhanced clipboard not wired; image clipboard and end-to-end real editor panel lifecycle remain open.
- E: verify foldable/landscape/split geometry and nav insets on devices. Host height is currently estimated using configuration screenHeightDp, not measured from a distinct host viewport. Verify central pad, hit bounds, fallback, Remote/Watch/Radial compatibility.
- F: ordinary complete-word learning from verified typing provenance, optional dictionary import, unified backup/restore migration, encrypted backup and comprehensive privacy tests remain open. Personalization is opt-in and only explicit correction outcomes are learned.
- A/D assets and attribution files remain in repository; consolidated attribution/license review and presentation remain open.
- Release workflow still uses run-number versionCode override; fix and validate monotonic upgrade signing/versioning before tagging. Debug signatures differed from the baseline APK. No device upgrade claim.
- Full physical S25 Edge, real editor focus and delivery, remote Windows, all theme/profile combinations, and controlled acceptance are NOT RUN. Do not modify other device sessions. No main merge or prerelease until verified.

## Resume

Read N0 docs and agent workflow, then this report and FINAL-TEST-MATRIX.md. Continue from integration head, keep original N0 baseline fixed. Use same disposable AVD for controlled emulator smoke. Use per-device ADB queue, explicit serial and fresh observation. Do not interpret a build, script exit or synthetic trace as full real-device acceptance.
