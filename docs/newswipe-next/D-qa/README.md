# D panel Android QA

This is a disposable Activity fixture for D-owned panels, not an IME integration or production debug feature. It uses the production controllers and a real Android EditText/InputConnection. The fixture authority invokes the editor's context menu directly for isolation; M must still provide the production dispatcher and service lifecycle. Never install the fixture on a user device.

## Reproduction

1. Create an isolated detached worktree at the D implementation revision. Copy DPanelQaActivity.java.fixture to app/src/debug/java/com/superl3/s3keyboard/DPanelQaActivity.java and AndroidManifest.xml.fixture to app/src/debug/AndroidManifest.xml. Do not add these files to production sources.
2. Build with gradlew.bat --no-daemon assembleDebug. Use a dedicated disposable Android 35 emulator; install only the fixture APK on that emulator.
3. Launch com.superl3.s3keyboard/.DPanelQaActivity with intent extras: panel = edit, emoji, clipboard or probe; height = 150 or 260 (integer dp); dark = true/false (boolean). Use panel=probe to run editor checks; filter logcat by DPanelQA and the activity process PID.
4. Capture the screen and UI hierarchy. For landscape, rotate the dedicated emulator, reopen the fixture and restore portrait after capture.

## Observed results

Device: dedicated emulator-5596, API 35, 1080 x 2340 pixels (portrait), density 2.75; landscape 2340 x 1080. All editor/clipboard contents are synthetic.

- Before: emoji-150-before.png shows fixed chrome consuming the 150dp panel; no usable emoji row.
- After: emoji-150-after.png and emoji-150.xml show a complete first row of seven emoji and partial second row; list remains scrollable. Header and navigation now use compact controls; page/category share one row. Horizontal category scrolling remains available.
- emoji-150-search.png and emoji-150-search.xml show all three Korean letter rows and fixed language/shift/space/delete/done controls. The number row is available by scrolling; the letter keys are compact. Real taps composed the Korean word for pizza, and emoji-150-pizza.png / .xml show matching results. The editor remained unchanged while querying. emoji-150-insert.xml proves an accepted pizza emoji appended to the editor.
- edit-150-dark.png shows all three editing command rows without clipping; edit-260-light.png is the original reference and edit-260-light-after.png is the final fixture. Larger command rows use available height.
- clipboard-260-dark.png / clipboard-260.xml show saved phrases, reserved phrases, and controls; clipboard-insert.xml proves the selected synthetic saved phrase was inserted and the panel closed.
- emoji-150-landscape-dark.png shows the first complete emoji row and all categories at landscape width, 150dp height.
- final-probe.log records 13/13 real EditText/InputConnection probes passing after the responsive changes. No production IME was activated; actual app switching, composing integration, hardware keyboard/remote/watch, physical-device and service-level policy/rotation remain M integration gates.

This is targeted coverage, not exhaustive theme, accessibility, font scaling, language, or device certification. No shared service/manifest/contracts or production debug activity changes are included.
