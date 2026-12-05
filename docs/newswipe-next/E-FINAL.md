# E — Adaptive Layout & Ergonomics handoff

## Identity
- Base: 18b8d9815953e87292c3eeec2da8f83a607403fe (N0 freeze tag newswipe-next-n0-base).
- Implementation: 3f86260812340adef283a3ed9906275045250fb9.
- Branch: feature/ns-e-layout (explicit user assignment overrides the longer branch spelling in N0 ownership).
- Target: integration/newswipe-next; PR https://github.com/Superl3/S3Keyboard/pull/5.
- Version: 50 / 0.2.50. Independent checkout D:\S3Keyboard-E-20261205.

## Implemented
- NextScreenLayoutProfiles.java: immutable screen/language/layout-specific overrides, bounded versioned storage, explicit legacy snapshot, missing profile inherits legacy settings. Unknown/corrupt schema rejected without overwriting; dedicated private preferences next_screen_layout / next_screen_layout_profiles_v1.
- NextViewportResolver.java: measured host viewport classification, full/left/right/centered/split modes, safe inset handling, bottom alignment, independent row spacing and margins, QWERTY split with separate cursor pad, stable catalog IDs, half-open hit ownership and visual keycap bounds. No system gesture exclusions. Dingul split deliberately falls back to full width. Split below 520dp usable width also falls back. 24dp keyboard-specific hit floor with undersized warning, not a general 48dp accessibility certification.
- NextScreenLayoutEditor.java and LayoutEditorActivity.java: dedicated profile dialog, representative viewport picker, all profile sliders, numeric row, cursor pad, bottom command reorder and same-plan geometry preview. Explicit save/reset separate from existing legacy settings. Diagnostic preview is not the theme renderer.
- res/values/newswipe_layout_strings.xml: Korean UI consistent with existing default resources.
- NextScreenLayoutProfilesTest.java and NextViewportResolverTest.java: serialization, invalid schema, legacy inheritance, independent languages, stable IDs, reorder, geometry revision, 3,600 window/density/layout/mode/number row/spacing combinations, hit/visual overlap, clipping, origin, split pad isolation, typography preference and remote/restricted surface fallback.
- app/build.gradle: only the two allocated version values.

## Verification
- Local scripts/check.ps1 exit 0 (D:\S3Keyboard-E-final-check.log): 830 tests, 0 failed, 0 errors, 0 skipped; lintDebug 0 errors / 27 warnings; assembleDebug success.
- node --check web-theme-builder/app.js exit 0; git diff --check and staged diff check pass.
- APK: app/build/outputs/apk/debug/app-debug.apk, 20,832,808 bytes, SHA256 5d094ceca2ac949e332e4dcb1b3015a7c76427171137a84df8fc16375636397d. Built from implementation worktree before commit; embedded build commit metadata may reflect base.
- Physical ADB not used per ownership. Actual device rendering, font-scale UI readability, navigation gesture behavior and IME integration NOT RUN. Geometry density and keyboard typography preference covered in JVM tests, not Android font-scale instrumentation.
- NewSwipe pinned reference inspected; independent implementation, no upstream code, asset or CC BY-NC layout copied.
- Windows apply_patch wrapper rejected multiline arguments; guarded exact-match UTF-8 replacements were used instead. Initial focused command wrapper treated compiler stderr as terminating; XML showed five passing tests and later full checks exited zero.

## M/B integration requirements
1. M loads NextScreenLayoutProfiles outside touch hot path; unknown schema fail closed to legacy without replacing stored bytes. Include dedicated preferences in shared reset/backup policy as appropriate. Respect per-app settings, restriction policy and watch/radial bypass.
2. Provide measured usable host window bounds and actual keyboard viewport, with only unconsumed insets. Apply effectiveSettings before measuring keyboard height. Resolve Plan once per compatible geometry generation, not per touch. Do not change legacy overlay default or IME insets.
3. B/M consume plan.slots, plan.catalog, plan.keycaps and plan.geometry.layoutHitBounds for the adaptive path; existing KeySlot hit expansion must not widen these authoritative rectangles across the split pad or neighbors. The preview uses the same plan and is not evidence of actual runtime parity until wiring is verified. Preserve legacy path when adaptive=false.
4. Cursor pad is separate from the key catalog: B/M must intercept cursorPadContains before ordinary keys, implement explicit cursor movement/selection via the existing editor authority, no synthetic key duplication, no key fallback from the pad. No gesture dispatch implemented here.
5. On incompatible plan (including revision/dimensions/geometry change), B/M cancel or keep pinned the active gesture and coordinate Hangul composition with the existing editor session contract. Do not retarget in flight. Confirm actual navigation gestures and one-finger input on device.
6. Custom bottom key order is resolved against original factory catalog before placement; C mappings must use that catalog rather than reconstruct IDs from display order. No default factory order changed.
7. M resolves allocated app version conflicts and validates integration CI and real-device tests. No main merge performed by E.

Status: E owner implementation and local gates complete; integration/runtime gates and remote CI are not asserted PASS by E.
