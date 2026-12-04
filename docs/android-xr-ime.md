# Android XR / AURA system IME alpha

Scope: XREAL AURA with Compute Puck running Android XR. This is the existing
Android InputMethodService, not an immersive app or a raw Puck touchpad reader.
The Android XR compositor must allow the third-party IME and deliver ordinary
View MotionEvents to its window. Neither has been verified on AURA yet.

## Input

- Settings > Android/IME > Android XR / AURA input: Auto / On / Off.
  Auto uses the XR software feature flags. On is a manual override for devices
  without those flags or for emulator tests; Off restores ordinary touch.
- Runtime Korean/English Dingul for ordinary editors by default; independent
  XR Korean/English QWERTY options allow full layouts without changing mobile
  preferences. ASCII-preferred editors still force English QWERTY. QWERTY
  tracks each pointer ID independently, commits on the corresponding release
  or direction crossing, and keeps other fingers active. Overlapping taps
  commit in release order; directions commit in crossing order. Dingul
  remains single-pinch and cancels on extra pointers. Actual simultaneous
  hand delivery depends on Android XR. Numeric/PIN/phone and Remote policies
  remain supported. Overlay and watch presentation are inactive in XR.
- Pinch at a visible key. A mapped cardinal direction commits immediately on
  reaching the threshold, without waiting for release. The first valid crossing
  wins; further movement and release are consumed without duplicate output.
  Batched MotionEvent history is processed in order. If no valid crossing or
  significant invalid excursion occurred, release commits the center mapping.
  Before the crossing, preview begins at 36% of the commit distance and the
  direction may be corrected. Diagonal/unmapped threshold crossings do not
  silently become a center tap; they can recover to a valid cardinal direction.
  Invalid coordinates and pre-commit cancellation abort the gesture; extra
  pointers abort only the single-pinch Dingul path.
  An already-committed character is not rolled back by a later cancel.
  Center release is the default even after a hold. Optional existing mapped
  long-press commands (650ms, stationary release) can be enabled in settings.
- The XR base direction distance is independently adjustable from 60–180%
  (default 100%). Alpha.7 increases the key-size factor from 24% to 32%,
  default bounds from 12–28dp to 16–36dp, and floor to 12dp.
  Existing percentage preferences are retained. Center dead-zone is enlarged
  to 30% of effective distance; no acceleration heuristic or time gate is
  introduced for directional commit. Subthreshold release remains a center tap.
- Four XR-only stability options are independently enabled by default and can
  be disabled in Android/IME settings:
  - Adaptive threshold: bounded to 88–120% of the configured base. Clear
    straight movement lowers distance; excess path length (backtracking and
    lateral wandering) raises it. It is normalized by base distance, not
    sample count or movement speed. No cross-session learning, text collection,
    extra timers, or temporal smoothing is used.
  - Magnetic focus: direct visual hits always win. Only gaps inside the IME
    viewport can snap to eligible text/vowel keys. Radius defaults to 14dp,
    adjustable 6–32dp, capped per key to 25% of its short side. A previous
    hover within the radius may win by at most 2dp. Delete, enter and other
    command keys require direct hits. Hover and initial pinch use the same
    resolver; the chosen key and raw gesture origin remain fixed until commit.
  - Dead-zone smoothing: a spatial smoothstep ramp between 30% and 52% of
    effective distance reduces small foreground-key motion. Center/preview
    hysteresis does not filter or delay the actual commit coordinates.
  - Sticky direction: retain a mapped cardinal preview through mild diagonal
    ambiguity below threshold, but switch for a clear new direction. The
    strict 1.18 axis-dominance rule still decides immediate commit. A diagonal
    or unmapped crossing cannot commit via a stale preview.
  These defaults are provisional until AURA testing; disabling all four
  restores fixed-distance/direct-hit behavior using the new base distance.
- While pressed, the entire rear keyboard recedes to 96% scale, 50% opacity
  and 47% RGB brightness; the original selected key is omitted. A single
  opaque enlarged key (122%, bounded to the IME viewport) follows the
  classified axis continuously, including moves within the same direction.
  The orthogonal component is suppressed; center and unresolved ambiguous
  selection return to the origin (sticky preview may retain its axis below
  threshold). The foreground shows the currently selected mapping,
  directional hints and a subtle threshold progress rail. Ambiguous/unmapped
  directions show a cancel mark. Optional Hide Rear skips drawing the entire
  keyboard canvas during a pinch (the floating panel grip is a separate view).
  On commit the normal keyboard returns immediately; an opaque confirmation
  cap displays the selected mapping and direction arrow for up to 240ms,
  without delaying the next pinch or dispatch. QWERTY uses local key feedback
  rather than dimming the keyboard, so simultaneous targets remain visible.
  Optional directional system click sound is off by default. Context-dependent
  vowel commands display their key legend rather than a predicted composed syllable. This is simulated depth inside the existing IME canvas,
  not an independent spatial panel. Neither hit testing nor gesture thresholds
  use the animated geometry.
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
- XR-only hold repeat (default ON): short press/release of dedicated delete
  or space commits once; stationary hold starts at 420ms, then repeats at
  100ms for delete or 140ms for space. Moving outside the center hold slop,
  pointer loss, cancellation, input/view finish, or layout change stops it;
  release after repeat does not emit an extra tap. Repeat spaces bypass
  English double-space punctuation. The Dingul dot/vowel/Enter combined key
  is excluded to preserve its mappings. Cursor drag repeat is deferred.
  Other XR input remains separate from mobile touch learning and continuous
  one-finger input.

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
all four directions. Hold the pinch after crossing: the character must appear
before release, exactly once; further movement/release must not emit another
character. Verify direction correction below threshold, ambiguous/unmapped
crossing, invalid coordinates, lost tracking, multi-hand interference,
optional long press, Korean composition, English, language toggle,
delete/space/enter, focus changes and secure/password fields.
Try pointer/pinch with both hands independently. During a press verify the rear
keyboard is dimmed or hidden (setting), the selected origin has no duplicate,
the foreground key tracks only its preview axis, and progress is visible.
Check confirmation restores the base keyboard without blocking a new pinch,
including if the previous gesture was cancelled after commit. Test 60/100/150%
distance. Compare all four stability toggles independently: deliberate fast
straight flicks, back-and-forth jitter, repeated identical samples, center
dead-zone, diagonal preview versus strict commit, near-gap hover/pinch,
direct hit precedence, and command-key near misses. Verify no extra commit
on release after an assisted crossing and no effect in mobile Off mode.
Enable floating panel and test moving,
resizing, persistence, rotation, outside-panel application touch, and no editor
resize; verify the grip does not emit a character. Confirm docked/mobile Off behavior.

If the IME is listed/selected but never shown, record Android XR build,
input-method state and window/display policy (no personal input contents).
If it is visible but pinch delivers only clicks, this alpha cannot deliver
directional gestures; do not classify it as a success. A separate click-only
direction chooser would be the next fallback, not a raw touchpad reader.

Restore previous IME: adb -s SERIAL shell ime set ORIGINAL_COMPONENT.
No system security policy changes, root, or global overlays are required.
