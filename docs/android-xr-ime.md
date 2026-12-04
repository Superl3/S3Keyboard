# Android XR / AURA system IME alpha

Scope: XREAL AURA with Compute Puck running Android XR. This is the existing
Android InputMethodService, not an immersive app or a raw Puck touchpad reader.
The Android XR compositor must allow the third-party IME and deliver ordinary
View MotionEvents to its window. Neither has been verified on AURA yet.

## Input

- Settings > Android/IME > Android XR / AURA input: Auto / On / Off.
  Auto uses the XR software feature flags. On is a manual override for devices
  without those flags or for emulator tests; Off restores ordinary touch.
- Runtime Korean/English Dingul for ordinary editors; full English QWERTY for
  ASCII-preferred editors; numeric/PIN/phone surfaces and explicit Remote mode
  remain supported by their existing policy. Stored phone layout preferences
  are not overwritten. Overlay and watch presentation are inactive in XR.
- Pinch at a visible key, move while holding, release to commit once; tap with
  little movement uses the center mapping. Directions can be corrected before
  release. Diagonal, unmapped, cancelled, or multi-pointer gestures do not commit.
  Stationary holds >=650ms use existing mapped long press, if present.
- While pressed, the entire rear keyboard recedes to 96% scale, 50% opacity
  and 47% RGB brightness; the original selected key is omitted. A single
  opaque enlarged key (122%, bounded to the IME viewport) follows the
  classified axis continuously, including moves within the same direction.
  The orthogonal component is suppressed; center and ambiguous selection
  return to the origin. Raw gesture classification is unchanged.
  The foreground shows the currently selected mapping and directional hints;
  ambiguous or unmapped directions show a cancel mark. Release or cancel
  restores the normal keyboard immediately. This is simulated depth inside
  the existing IME canvas, not an independent spatial panel. Neither hit
  testing nor gesture thresholds use the animated geometry.
- Hover highlighting is best effort; the input path never requires hover.
- Optional XR floating panel (default OFF): in Android/IME settings enable
  XR floating keyboard. A compact bottom grip moves the entire keyboard;
  the bottom-right resize handle adjusts width and height. Width (25–100%,
  minimum 220dp when space permits), height (180–430dp), and position persist
  independently of mobile layout. Sliders and reset are available in settings.
  The panel remains within the IME window and uses a touchable-region inset;
  XR may restrict the window bounds or event delivery. Docked is the fallback.
  Remote mode and mobile Off keep the original presentation. Window blur is
  disabled while floating to avoid blurring the full transparent window.
  Hand/eye tracking APIs, absolute touchpad positions, accessibility services,
  global input interception and new permissions are deliberately absent.
- XR pointer events are separate from mobile touch learning, immediate/dwell
  commit, repeat and slide resolver. Delete is single press; repeat and cursor
  drag repetition are deferred until device testing.

## Puck verification (not performed)

Install the Android CI debug APK via adb with an explicit device serial.
Record the original default IME before changing it.

```sh
adb devices -l
adb -s SERIAL shell pm list features
adb -s SERIAL shell settings get secure default_input_method
adb -s SERIAL install -r app-debug.apk
adb -s SERIAL shell ime list -a -s
adb -s SERIAL shell ime enable com.superl3.s3keyboard/.S3KeyboardService
adb -s SERIAL shell ime set com.superl3.s3keyboard/.S3KeyboardService
adb -s SERIAL shell dumpsys input_method
```

If Auto is not active, select On in the app's Android/IME settings, then close
and reopen the keyboard. Use the app practice field, then another app (Chrome).
Check that the system actually displays the third-party IME. Test center and
all four directions, corrective movement, diagonal cancel, lost tracking,
multi-hand interference, long press, Korean composition, English, language
toggle, delete/space/enter, focus changes and secure/password fields.
Try pointer/pinch with both hands independently. During a press verify the rear
keyboard is dimmed, the selected origin has no duplicate, the foreground key
tracks movement on one axis only even within one direction, remains fully visible at each edge,
and release/cancel restores the keyboard. Enable floating panel and test moving,
resizing, persistence, rotation, outside-panel application touch, and no editor
resize; verify the grip does not emit a character. Confirm docked/mobile Off behavior.

If the IME is listed/selected but never shown, record Android XR build,
input-method state and window/display policy (no personal input contents).
If it is visible but pinch delivers only clicks, this alpha cannot deliver
directional gestures; do not classify it as a success. A separate click-only
direction chooser would be the next fallback, not a raw touchpad reader.

Restore previous IME: adb -s SERIAL shell ime set ORIGINAL_COMPONENT.
No system security policy changes, root, or global overlays are required.
