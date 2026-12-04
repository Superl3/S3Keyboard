package com.superl3.s3keyboard;

import static com.superl3.s3keyboard.KeyboardColorMath.perceivedLuminance;
import static com.superl3.s3keyboard.KeyboardColorMath.withAlpha;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.LightingColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class HangulKeyboardView extends View
        implements KeyboardVirtualKeyAccessibilityProvider.Host,
                DingulSlideIntentResolver.Policy {
    private static final int TOOL_TYPE_PALM = 5;
    private static final long KEY_PRESS_ANIMATION_MS = 105;
    private static final long SLIDE_LOCK_ANIMATION_MS = 170;
    private static final int MAX_RELEASED_PREVIEW_BUBBLES = 2;
    private static final int ONE_FINGER_TARGET_SETTLE_SLOP_DP = 6;
    private static final int ONE_FINGER_MIN_SELECTION_RADIUS_DP = 20;
    private static final long ONE_FINGER_POST_SELECT_ARM_DELAY_MS = 110;
    private static final int PREVIEW_BUBBLE_MIN_WIDTH_DP = 50;
    private static final int PREVIEW_BUBBLE_MAX_WIDTH_DP = 92;
    private static final int PREVIEW_BUBBLE_HORIZONTAL_PADDING_DP = 34;
    private static final int PREVIEW_BUBBLE_HEIGHT_DP = 72;
    private static final int PREVIEW_BUBBLE_TOP_GAP_DP = 2;
    private static final long LONG_PRESS_PULSE_MS = 280;
    private static final long MODE_TRANSITION_MS = 190;
    private static final String TYPING_PROBE_TAG = "DingulTypingProbe";
    private static final String ONE_FINGER_PROBE_TAG = "OneFingerProbe";
    private static final float DINGUL_AXIS_DOMINANCE_RATIO = 1.15f;
    private static final GestureAction[] TYPING_PROBE_ACTIONS = {
            GestureAction.TAP,
            GestureAction.UP,
            GestureAction.DOWN,
            GestureAction.LEFT,
            GestureAction.RIGHT
    };
    private static final int MAX_RECENT_TEXT_TOUCH_SAMPLES = 8;
    private static final long DELETE_CORRECTION_WINDOW_MS = 6000L;
    private static final int OVERLAY_KEY_FACE_ALPHA = 196;
    private static final int OVERLAY_KEY_PRESSED_ALPHA = 224;
    private static final int OVERLAY_KEY_DEPTH_ALPHA = 168;
    private static final int OVERLAY_KEY_BORDER_ALPHA = 188;
    private static final float[] KEY_GRADIENT_STOPS_LINEAR = { 0f, 0.5f, 1f };
    private static final float[] KEY_GRADIENT_STOPS_TOP_GLOW = { 0f, 0.30f, 1f };
    private static final float[] KEY_GRADIENT_STOPS_BOTTOM_SHADE = { 0f, 0.62f, 1f };
    private static final float[] KEY_GRADIENT_STOPS_SOFT = { 0f, 0.42f, 1f };
    private static final float[] KEY_GRADIENT_STOPS_GLASS = { 0f, 0.16f, 0.54f, 1f };
    private static final int[] VIVID_SPACEBAR_DOT_COLORS = {
            0xFFEF476F, 0xFFFFD166, 0xFF06D6A0, 0xFF4CC9F0
    };

    private final List<KeySlot> keySlots = new ArrayList<>();
    private final Paint keyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint modifierIconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Map<String, Bitmap> imageGlyphCache = new HashMap<>();
    private final Map<Integer, PorterDuffColorFilter> imageGlyphColorFilterCache = new HashMap<>();
    private final Paint depthPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint overlayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint overlayTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF keySurfaceScratch = new RectF();
    private final RectF keyDepthScratch = new RectF();
    private final RectF extremeFloatingFaceScratch = new RectF();
    private final RectF keyEffectScratch = new RectF();
    private final RectF iconSurfaceScratch = new RectF();
    private final RectF iconGeometryScratch = new RectF();
    private final RectF iconSecondaryGeometryScratch = new RectF();
    private final RectF decorativeGeometryScratch = new RectF();
    private final RectF overlayItemScratch = new RectF();
    private final Path iconPathScratch = new Path();
    private final Rect textBoundsScratch = new Rect();
    private final Paint.FontMetrics fontMetricsScratch = new Paint.FontMetrics();
    private Typeface builtInGlyphTypeface;
    private Path hihihiPath;
    private final RectF oneFingerProgressScratch = new RectF();
    private final RectF animationDirtyScratch = new RectF();
    private final RectF touchDirtyScratch = new RectF();
    private final RectF moveDirtyScratch = new RectF();
    private final Rect drawClipScratch = new Rect();
    private LinearGradient panelGradientShader;
    private LinearGradient panelMetallicShader;
    private LinearGradient panelGlassShader;
    private Bitmap acrylicNoiseBitmap;
    private BitmapShader acrylicNoiseShader;
    private final KeyboardDebugOverlayRenderer debugOverlayRenderer = new KeyboardDebugOverlayRenderer();
    private final KeyboardIconRegistry iconRegistry;
    private final List<TouchState> activeTouches = new ArrayList<>();
    private final OneFingerPointerOwnership oneFingerPointerOwnership =
            new OneFingerPointerOwnership();
    private final List<PendingTouchOutput> pendingTouchOutputs = new ArrayList<>();
    private final List<TouchSample> recentTextTouchSamples = new ArrayList<>();
    private final List<PreviewBubbleAnimation> releasedPreviewBubbles = new ArrayList<>();
    private final List<PreviewOverlaySpec> previewOverlaySpecs = new ArrayList<>(4);
    private final List<PreviewOverlaySpec> previewOverlaySpecPool = new ArrayList<>(4);
    private final KeyboardVirtualKeyAccessibilityProvider accessibilityNodeProvider =
            new KeyboardVirtualKeyAccessibilityProvider(this, this);
    private final KeyboardFeedback feedback = new KeyboardFeedback(this);
    private final RepeatController repeatController = new RepeatController(this, this::emitValue);
    private final boolean previewOnly;
    private boolean previewPopupUpdateScheduled;
    private final Runnable previewPopupUpdateRunnable = () -> {
        previewPopupUpdateScheduled = false;
        updatePreviewPopup();
    };
    private boolean typingProbeLoggingEnabled;

    private KeyboardSettings settings = KeyboardSettings.defaults();
    private boolean transparentOverlayPresentation;
    private boolean systemBlurApplied;
    private TransparentOverlayStyle transparentOverlayStyle =
            TransparentOverlayStyle.TRANSLUCENT_KEYS;
    private KeyboardLayoutProfiles layoutProfiles = KeyboardLayoutProfiles.defaults();
    private KeyboardSurface keyboardSurface = KeyboardSurface.NORMAL;
    private List<KeyboardRow> rows = Collections.emptyList();
    private TouchBiasStore touchBiasStore;
    private TouchBiasStore.Bias touchBias = TouchBiasStore.Bias.none();
    private TouchBiasStore.DingulTouchProfile dingulTouchProfile = TouchBiasStore.DingulTouchProfile.empty();
    private TypingEventJournal.CorrectionStats typingCorrectionStats =
            TypingEventJournal.correctionStats("");
    private Consumer<String> listener;
    private Consumer<GestureKey> previewKeySelectionListener;
    private boolean englishShiftActive;
    private boolean englishCapsLocked;
    private int remotePendingMetaState;
    private int remoteLockedMetaState;
    private int previewPointerId = -1;
    private MotionEffectLevel motionEffectLevel = KeyboardPreferences.DEFAULT_MOTION_EFFECT_LEVEL;
    private long modeTransitionStartMs = -1;
    private boolean settingsInitialized;
    private boolean compactPreviewRendering;
    private boolean previewErgonomicsEnabled;
    private boolean xrInputEnabled;
    private KeySlot xrHoverKey;
    private final XrPointerSessions<XrPress> xrPresses = new XrPointerSessions<>();
    private boolean xrHoldRepeatEnabled;
    private Predicate<String> xrRepeatListener;
    private boolean xrHideRear;
    private boolean xrSoundEnabled;
    private boolean xrLongPressEnabled;
    private boolean xrAdaptiveThreshold;
    private boolean xrMagneticFocus;
    private boolean xrDeadZone;
    private boolean xrStickyDirection;
    private int xrMagneticRadiusDp = XrMagneticFocus.DEFAULT_RADIUS_DP;
    private int xrDistancePercent = XrPinchGesture.DEFAULT_DISTANCE_PERCENT;
    private static final long XR_CONFIRM_MS = 240L;
    private long xrConfirmUntil;
    private int xrConfirmIcon = KeyIcon.NONE;
    private String xrConfirmLabel;
    private GestureAction xrConfirmAction;
    private final Runnable xrConfirmClearRunnable = () -> {
        xrConfirmUntil = 0L;
        xrConfirmLabel = null;
        invalidate();
    };
    private final RectF xrConfirmBounds = new RectF();
    private final RectF xrFloatingBounds = new RectF();
    private final Paint xrPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint xrLegendPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint xrBackgroundLayerPaint = createXrBackgroundLayerPaint();

    private static Paint createXrBackgroundLayerPaint() {
        Paint paint = new Paint();
        paint.setAlpha(XrFloatingKeyGeometry.BACKGROUND_ALPHA);
        // Multiply RGB independently of alpha; transparent pixels remain transparent.
        paint.setColorFilter(new LightingColorFilter(0xff777777, 0));
        return paint;
    }
    private boolean showHangulConsonantSlideHints = true;
    private boolean showHangulVowelSlideHints = true;
    private boolean showSpacebarSlideHints = true;
    private Consumer<List<PreviewOverlaySpec>> previewOverlayListener;
    private long nextTouchSequence;
    private TouchSample lastTextTouchSample;
    private boolean differentiatedHapticEnabled = true;
    private boolean touchBiasAutoCorrectionEnabled = true;
    private boolean redactTypingEventText;
    private boolean palmRejectionEnabled;
    private boolean singleTapCommitModeEnabled;
    private int singleTapStartHoldMs = KeyboardPreferences.DEFAULT_SINGLE_TAP_START_HOLD_MS;
    private int singleTapCommitHoldMs = KeyboardPreferences.DEFAULT_SINGLE_TAP_COMMIT_HOLD_MS;
    private long previewGestureGeneration;
    private KeyboardErgonomicsOptions ergonomicsOptions = KeyboardErgonomicsOptions.DEFAULT;
    private boolean debugKeyBoundsOverlayEnabled;
    private boolean debugShowResolverScores;
    private DingulVowelGestureProfile dingulVowelGestureProfile = DingulVowelGestureProfile.DEFAULT;
    private int spacebarCursorDeadZoneDp = KeyboardPreferences.DEFAULT_SPACEBAR_CURSOR_DEAD_ZONE_DP;
    private float debugLastDownX = Float.NaN;
    private float debugLastDownY = Float.NaN;
    private float debugLastGestureOriginX = Float.NaN;
    private float debugLastGestureOriginY = Float.NaN;
    private String debugLastKeyId = "";
    private GestureAction debugLastAction = GestureAction.TAP;
    private String debugLastOneFingerState = OneFingerInputSession.State.IDLE.name();
    private String debugLastOneFingerTarget = "";
    private GestureCandidateScore debugLastCandidateScore = GestureCandidateScore.NONE;
    private int debugLastEdgeRailDirection;

    public HangulKeyboardView(Context context) {
        this(context, false);
    }

    HangulKeyboardView(Context context, boolean previewOnly) {
        super(context);
        this.previewOnly = previewOnly;
        setFocusable(true);
        setFocusableInTouchMode(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setContentDescription(context.getString(R.string.keyboard_view_description));
        iconRegistry = new KeyboardIconRegistry(context);
        if (previewOnly) {
            touchBiasStore = null;
            motionEffectLevel = MotionEffectLevel.OFF;
            feedback.setEnabled(false);
        } else {
            touchBiasStore = new TouchBiasStore(context);
            touchBias = touchBiasStore.load();
            dingulTouchProfile = touchBiasStore.loadDingulTouchProfile();
            typingCorrectionStats = touchBiasStore.loadTypingCorrectionStats();
            differentiatedHapticEnabled = KeyboardPreferences.loadDifferentiatedHapticEnabled(context);
            touchBiasAutoCorrectionEnabled = KeyboardPreferences.loadTouchBiasAutoCorrectionEnabled(context);
            palmRejectionEnabled = KeyboardPreferences.loadPalmRejectionEnabled(context);
            singleTapCommitModeEnabled = KeyboardPreferences.loadSingleTapCommitModeEnabled(context);
            singleTapStartHoldMs = KeyboardPreferences.loadSingleTapStartHoldMs(context);
            singleTapCommitHoldMs = KeyboardPreferences.loadSingleTapCommitHoldMs(context);
            debugKeyBoundsOverlayEnabled = KeyboardPreferences.loadDebugKeyBoundsOverlayEnabled(context);
            debugShowResolverScores = KeyboardPreferences.loadDebugShowResolverScores(context);
            dingulVowelGestureProfile = KeyboardPreferences.loadDingulVowelGestureProfile(context);
            spacebarCursorDeadZoneDp = KeyboardPreferences.loadSpacebarCursorDeadZoneDp(context);
        }
        initPaints();
        if (!previewOnly) {
            setSettings(KeyboardPreferences.load(context));
        }
    }

    public void setOnKeyGestureListener(Consumer<String> listener) {
        this.listener = listener;
    }

    void setOnXrRepeatListener(Predicate<String> listener) {
        xrRepeatListener = listener;
    }

    void setOnPreviewKeySelectionListener(Consumer<GestureKey> listener) {
        previewKeySelectionListener = listener;
    }

    void setOnPreviewOverlayListener(Consumer<List<PreviewOverlaySpec>> listener) {
        previewOverlayListener = listener;
    }

    void setXrInputEnabled(boolean enabled) {
        if (previewOnly || xrInputEnabled == enabled) return;
        clearTouchState();
        xrInputEnabled = enabled;
        if (settingsInitialized) setSettings(settings);
    }

    private boolean xrGestureActive() {
        return xrInputEnabled && !previewOnly && !settings.remoteModeEnabled;
    }

    void cancelActiveGestureSession() {
        if (xrInputEnabled || !activeTouches.isEmpty()) {
            clearTouchState();
        }
    }

    void setSettings(KeyboardSettings settings) {
        KeyboardSettings previousSettings = this.settings;
        boolean previousOneFingerModeEnabled = singleTapCommitModeEnabled;
        this.settings = RuntimeDefaults.keyboardSettings(settings);
        if (xrGestureActive()) {
            xrHideRear = KeyboardPreferences.loadXrHideRear(getContext());
            xrSoundEnabled = KeyboardPreferences.loadXrSoundEnabled(getContext());
            xrLongPressEnabled = KeyboardPreferences.loadXrLongPressEnabled(getContext());
            xrHoldRepeatEnabled = KeyboardPreferences.loadXrHoldRepeatEnabled(getContext());
            xrDistancePercent = KeyboardPreferences.loadXrDistancePercent(getContext());
            xrAdaptiveThreshold = KeyboardPreferences.loadXrAdaptiveThreshold(getContext());
            xrMagneticFocus = KeyboardPreferences.loadXrMagneticFocus(getContext());
            xrDeadZone = KeyboardPreferences.loadXrDeadZone(getContext());
            xrStickyDirection = KeyboardPreferences.loadXrStickyDirection(getContext());
            xrMagneticRadiusDp = KeyboardPreferences.loadXrMagneticRadiusDp(getContext());
        }
        clearRenderShaderCache();
        boolean rebuildRows = rows.isEmpty() || layoutModelChanged(previousSettings, this.settings);
        if (previewOnly) {
            motionEffectLevel = MotionEffectLevel.OFF;
            modeTransitionStartMs = -1;
            feedback.setEnabled(false);
            differentiatedHapticEnabled = false;
            touchBiasAutoCorrectionEnabled = false;
            palmRejectionEnabled = false;
            singleTapCommitModeEnabled = false;
            ergonomicsOptions = previewErgonomicsEnabled
                    ? KeyboardPreferences.loadErgonomicsOptions(getContext())
                    : KeyboardErgonomicsOptions.DEFAULT;
            debugKeyBoundsOverlayEnabled = false;
            debugShowResolverScores = false;
        } else {
            motionEffectLevel = KeyboardPreferences.loadMotionEffectLevel(getContext());
            maybeStartModeTransition(previousSettings, this.settings);
            feedback.setEnabled(this.settings.hapticFeedbackEnabled);
            feedback.reloadPreferences(getContext());
            differentiatedHapticEnabled =
                    KeyboardPreferences.loadDifferentiatedHapticEnabled(getContext());
            touchBiasAutoCorrectionEnabled =
                    KeyboardPreferences.loadTouchBiasAutoCorrectionEnabled(getContext());
            palmRejectionEnabled = KeyboardPreferences.loadPalmRejectionEnabled(getContext());
            singleTapCommitModeEnabled = !xrGestureActive()
                    && KeyboardPreferences.loadSingleTapCommitModeEnabled(getContext());
            singleTapStartHoldMs = KeyboardPreferences.loadSingleTapStartHoldMs(getContext());
            singleTapCommitHoldMs = KeyboardPreferences.loadSingleTapCommitHoldMs(getContext());
            if (xrGestureActive()) {
                motionEffectLevel = MotionEffectLevel.OFF;
                touchBiasAutoCorrectionEnabled = false;
                palmRejectionEnabled = false;
                differentiatedHapticEnabled = false;
            }
            if (previousOneFingerModeEnabled != singleTapCommitModeEnabled) {
                clearTouchState();
                rebuildRows = true;
            }
            ergonomicsOptions = KeyboardPreferences.loadErgonomicsOptions(getContext());
            debugKeyBoundsOverlayEnabled =
                    KeyboardPreferences.loadDebugKeyBoundsOverlayEnabled(getContext());
            debugShowResolverScores = KeyboardPreferences.loadDebugShowResolverScores(getContext());
            dingulVowelGestureProfile = KeyboardPreferences.loadDingulVowelGestureProfile(getContext());
            spacebarCursorDeadZoneDp = KeyboardPreferences.loadSpacebarCursorDeadZoneDp(getContext());
            showHangulConsonantSlideHints =
                    KeyboardPreferences.loadShowHangulConsonantSlideHints(getContext());
            showHangulVowelSlideHints =
                    KeyboardPreferences.loadShowHangulVowelSlideHints(getContext());
            showSpacebarSlideHints = KeyboardPreferences.loadShowSpacebarSlideHints(getContext());
            touchBiasStore.reloadFromPreferencesIfClean();
            touchBias = touchBiasStore.load();
            dingulTouchProfile = touchBiasStore.loadDingulTouchProfile();
            typingCorrectionStats = touchBiasStore.loadTypingCorrectionStats();
        }
        if (rebuildRows) {
            rebuildRowsForModelChange();
        }
        applyTypeface();
        if (getWidth() > 0 && getHeight() > 0) {
            layoutKeys(getWidth(), getHeight());
        }
        requestLayout();
        updatePreviewPopup();
        updateAccessibilitySummary();
        invalidate();
        settingsInitialized = true;
    }

    void setPreviewErgonomicsEnabled(boolean enabled) {
        if (!previewOnly || previewErgonomicsEnabled == enabled) {
            return;
        }
        previewErgonomicsEnabled = enabled;
        if (settingsInitialized) {
            setSettings(settings);
        }
    }

    void setTransparentOverlayPresentation(boolean enabled) {
        if (transparentOverlayPresentation == enabled) {
            return;
        }
        transparentOverlayPresentation = enabled;
        clearRenderShaderCache();
        invalidate();
    }

    void setSystemBlurApplied(boolean applied) {
        if (systemBlurApplied == applied) {
            return;
        }
        systemBlurApplied = applied;
        clearRenderShaderCache();
        invalidate();
    }

    void setTransparentOverlayStyle(TransparentOverlayStyle style) {
        TransparentOverlayStyle safeStyle = style == null
                ? TransparentOverlayStyle.TRANSLUCENT_KEYS
                : style;
        if (transparentOverlayStyle == safeStyle) {
            return;
        }
        transparentOverlayStyle = safeStyle;
        clearRenderShaderCache();
        hidePreviewPopup();
        invalidate();
    }

    private void rebuildRowsForModelChange() {
        if (!activeTouches.isEmpty()) {
            clearTouchState();
        }
        rows = KeyboardLayoutFactory.build(settings, keyboardSurface, effectiveLayoutProfiles());
    }

    private static boolean layoutModelChanged(KeyboardSettings previous, KeyboardSettings next) {
        if (previous == null || next == null) {
            return true;
        }
        return previous.keyboardMode != next.keyboardMode
                || previous.showNumberRow != next.showNumberRow
                || previous.remoteModeEnabled != next.remoteModeEnabled
                || previous.remoteKeyPreset != next.remoteKeyPreset
                || previous.handednessMode != next.handednessMode
                || previous.hangulSpecialColumnPercent != next.hangulSpecialColumnPercent
                || !safeEquals(previous.enterKeyLabel, next.enterKeyLabel);
    }

    private static boolean safeEquals(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (info == null) {
            return;
        }
        String summary = KeyboardAccessibilitySummary.describe(
                getContext(),
                settings,
                keyboardSurface,
                keySlots.size(),
                debugKeyBoundsOverlayEnabled);
        info.setClassName(HangulKeyboardView.class.getName());
        info.setContentDescription(summary);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            info.setStateDescription(summary);
        }
    }

    @Override
    public AccessibilityNodeProvider getAccessibilityNodeProvider() {
        return accessibilityNodeProvider;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    void setKeyboardSurface(KeyboardSurface surface) {
        KeyboardSurface safeSurface = RuntimeDefaults.keyboardSurface(surface);
        if (keyboardSurface == safeSurface) {
            return;
        }
        keyboardSurface = safeSurface;
        rebuildRowsForModelChange();
        if (getWidth() > 0 && getHeight() > 0) {
            layoutKeys(getWidth(), getHeight());
        }
        requestLayout();
        updatePreviewPopup();
        updateAccessibilitySummary();
        invalidate();
    }

    void setLayoutProfiles(KeyboardLayoutProfiles profiles) {
        KeyboardLayoutProfiles safeProfiles = RuntimeDefaults.keyboardLayoutProfiles(profiles);
        if (layoutProfiles.hangulLayout == safeProfiles.hangulLayout
                && layoutProfiles.englishLayout == safeProfiles.englishLayout
                && layoutProfiles.dingulDotEnterKeyEnabled == safeProfiles.dingulDotEnterKeyEnabled) {
            return;
        }
        layoutProfiles = safeProfiles;
        rebuildRowsForModelChange();
        if (getWidth() > 0 && getHeight() > 0) {
            layoutKeys(getWidth(), getHeight());
        }
        requestLayout();
        updatePreviewPopup();
        updateAccessibilitySummary();
        invalidate();
    }

    void setRedactTypingEventText(boolean redactTypingEventText) {
        this.redactTypingEventText = redactTypingEventText;
    }

    void setEnglishShiftState(boolean active, boolean locked) {
        englishShiftActive = active;
        englishCapsLocked = locked;
        invalidate();
    }

    void setRemoteMetaState(int pendingMetaState, int lockedMetaState) {
        remotePendingMetaState = pendingMetaState;
        remoteLockedMetaState = lockedMetaState;
        invalidate();
    }

    void setCompactPreviewRendering(boolean compactPreviewRendering) {
        this.compactPreviewRendering = compactPreviewRendering;
        if (getWidth() > 0 && getHeight() > 0) {
            layoutKeys(getWidth(), getHeight());
        }
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int desiredHeight = dp(measuredHeightDp());
        setMeasuredDimension(width, resolveSize(desiredHeight, heightMeasureSpec));
    }

    private int measuredHeightDp() {
        if (xrGestureActive()) {
            // Larger targets, but the XR compositor/IME window still owns the actual bounds.
            return Math.max(320, settings.measuredHeightDp());
        }
        if (!settings.remoteModeEnabled
                && (keyboardSurface == KeyboardSurface.NUMPAD
                || keyboardSurface == KeyboardSurface.PHONEPAD
                || keyboardSurface == KeyboardSurface.DATEPAD
                || keyboardSurface == KeyboardSurface.PINPAD)) {
            return settings.hangulKeyboardHeightDp;
        }
        return settings.measuredHeightDp();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        clearRenderShaderCache();
        layoutKeys(width, height);
        updateSystemGestureExclusion(width, height);
    }


    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(previewPopupUpdateRunnable);
        previewPopupUpdateScheduled = false;
        clearTouchState();
        repeatController.stop();
        feedback.cancelPending();
        if (touchBiasStore != null) {
            touchBiasStore.flushNow();
        }
        super.onDetachedFromWindow();
    }


    void beginInputSession() {
        lastTextTouchSample = null;
        recentTextTouchSamples.clear();
        if (touchBiasStore != null) {
            touchBiasStore.beginTypingJournalSession(System.currentTimeMillis());
        }
    }

    void flushLearningState() {
        if (touchBiasStore != null) {
            touchBiasStore.flushNow();
        }
    }

    void shutdownLearningState() {
        if (touchBiasStore != null) {
            touchBiasStore.shutdown();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        XrPress xrPress = xrPresses.first();
        if (xrGestureActive() && !xrMultiPointer() && xrPress != null) {
            // Only the rear keyboard is composited at half opacity and darkened.
            // The front key is drawn afterwards at full opacity. No window resizing.
            if (!xrHideRear) {
                int layer = canvas.saveLayer(0f, 0f, getWidth(), getHeight(), xrBackgroundLayerPaint);
                canvas.scale(XrFloatingKeyGeometry.BACKGROUND_SCALE,
                        XrFloatingKeyGeometry.BACKGROUND_SCALE,
                        getWidth() * 0.5f, getHeight() * 0.5f);
                drawKeyboardBase(canvas, xrPress.slot);
                canvas.restoreToCount(layer);
            }
            drawXrFloatingKey(canvas, xrPress);
            return;
        }
        drawKeyboardBase(canvas, null);
        drawOneFingerSelectionFeedback(canvas);
        drawModeTransition(canvas);
        drawDebugKeyBoundsOverlay(canvas);
        drawXrHoverFeedback(canvas);
        drawXrConfirmFeedback(canvas);
        if (xrGestureActive() && xrMultiPointer()) drawXrMultiPointerFeedback(canvas);
        scheduleNextAnimationFrameIfNeeded();
    }

    private void drawKeyboardBase(Canvas canvas, KeySlot omittedKey) {
        drawKeyboardPanel(canvas);
        canvas.getClipBounds(drawClipScratch);
        float cullPad = renderDp(Math.max(6, settings.keyDepthDp + 4));
        for (KeySlot keySlot : keySlots) {
            if (keySlot == omittedKey || !intersectsDrawClip(keySlot.visualBounds(), cullPad)) {
                continue;
            }
            drawKey(canvas, keySlot);
        }
    }

    private boolean intersectsDrawClip(RectF bounds, float pad) {
        return bounds.right + pad >= drawClipScratch.left
                && bounds.left - pad <= drawClipScratch.right
                && bounds.bottom + pad >= drawClipScratch.top
                && bounds.top - pad <= drawClipScratch.bottom;
    }

    private void drawKeyboardPanel(Canvas canvas) {
        // A transparent overlay normally omits the backplate so the host editor remains
        // visible. Glass is different: without its themed surface the effect is reduced to
        // translucent keycaps over arbitrary app content and the keyboard loses its visual
        // boundary. Keep the backplate for Glass while preserving the old transparent behavior
        // for the other overlay styles.
        if (transparentOverlayPresentation && !settings.visualEffects.usesGlassSurface()) {
            return;
        }
        keyPaint.setShader(null);
        if (settings.visualEffects.usesPanelGradient()) {
            if (panelGradientShader == null) {
                panelGradientShader = new LinearGradient(
                        0,
                        0,
                        0,
                        Math.max(1, getHeight()),
                        panelBackgroundColor(settings.visualEffects.panelGradientStartColor),
                        panelBackgroundColor(settings.visualEffects.panelGradientEndColor),
                        Shader.TileMode.CLAMP);
            }
            keyPaint.setShader(panelGradientShader);
        } else {
            keyPaint.setColor(panelBackgroundColor(settings.keyboardBackgroundColor));
        }
        keyPaint.setStyle(Paint.Style.FILL);
        canvas.drawRect(0, 0, getWidth(), getHeight(), keyPaint);
        keyPaint.setShader(null);
        if (settings.visualEffects.metallicEnabled && settings.visualEffects.metallicStrengthPercent > 0) {
            drawMetallicReflection(canvas);
        }
        if (settings.visualEffects.usesGlassSurface()) {
            drawGlassReflection(canvas);
        }
        keyPaint.setShader(null);
    }


    private int panelBackgroundColor(int color) {
        boolean blurEnabled = settings.visualEffects.usesPlatformBlur();
        if (!systemBlurApplied && !blurEnabled && !settings.visualEffects.usesGlassSurface()) {
            return color;
        }
        // The window is blurred by the system at runtime. Preview-only views cannot sample a
        // separate app window, but use the same translucent surface so the editor and web
        // previews preserve the intended glass treatment instead of reverting to an opaque slab.
        int alpha;
        if (settings.visualEffects.usesGlassSurface()) {
            // Glass is a color tint over a blurred/refracted source, not an opaque theme slab.
            // Keep the same tint while the accessibility source reconnects so the panel does
            // not abruptly jump between a glass surface and a foreground-colored slab.
            alpha = glassPanelTintAlpha();
        } else {
            alpha = systemBlurApplied ? 218 : 202;
        }
        return withAlpha(color, alpha);
    }

    private int glassPanelTintAlpha() {
        return GlassMaterialPolicy.panelTintAlpha(
                settings.visualEffects.glassTintAlphaPercent);
    }

    private void drawGlassReflection(Canvas canvas) {
        int highlightAlpha = Math.min(
                28,
                Math.round(settings.visualEffects.glassHighlightPercent * 0.85f));
        if (panelGlassShader == null) {
            panelGlassShader = new LinearGradient(
                    0,
                    0,
                    0,
                    Math.max(1, getHeight()),
                    new int[] {
                            withAlpha(0xFFFFFFFF, highlightAlpha),
                            withAlpha(0xFFFFFFFF, Math.max(0, highlightAlpha / 4)),
                            0x00000000,
                            0x00000000
                    },
                    new float[] { 0f, 0.12f, 0.52f, 1f },
                    Shader.TileMode.CLAMP);
        }
        keyPaint.setShader(panelGlassShader);
        canvas.drawRect(0, 0, getWidth(), getHeight(), keyPaint);
        keyPaint.setShader(null);

        int borderAlpha = GlassMaterialPolicy.panelBorderAlpha(
                settings.visualEffects.glassBorderAlphaPercent);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(Math.max(1f, renderDp(1)));
        borderPaint.setColor(withAlpha(settings.borderColor, borderAlpha));
        canvas.drawRect(
                renderDp(0.5f),
                renderDp(0.5f),
                getWidth() - renderDp(0.5f),
                getHeight() - renderDp(0.5f),
                borderPaint);
        borderPaint.setStyle(Paint.Style.FILL);
    }

    private void drawMetallicReflection(Canvas canvas) {
        int strength = settings.visualEffects.metallicStrengthPercent;
        int lightAlpha = Math.min(120, 18 + strength);
        int darkAlpha = Math.min(96, 10 + strength / 2);
        if (panelMetallicShader == null) {
            panelMetallicShader = new LinearGradient(
                    0,
                    0,
                    Math.max(1, getWidth()),
                    Math.max(1, getHeight()),
                    new int[] {
                            withAlpha(0xFFFFFFFF, lightAlpha),
                            withAlpha(0xFFFFFFFF, Math.max(8, lightAlpha / 3)),
                            withAlpha(0xFF000000, darkAlpha),
                            withAlpha(0xFFFFFFFF, Math.max(8, lightAlpha / 4))
                    },
                    new float[] { 0f, 0.28f, 0.62f, 1f },
                    Shader.TileMode.CLAMP);
        }
        keyPaint.setShader(panelMetallicShader);
        canvas.drawRect(0, 0, getWidth(), getHeight(), keyPaint);
        keyPaint.setShader(null);
    }

    private void maybeStartModeTransition(
            KeyboardSettings previous,
            KeyboardSettings next) {
        if (!settingsInitialized || next == null || !motionEffectsEnabled()) {
            return;
        }
        boolean modeChanged = previous.keyboardMode != next.keyboardMode;
        if (modeChanged) {
            modeTransitionStartMs = SystemClock.uptimeMillis();
        }
    }

    private void drawModeTransition(Canvas canvas) {
        if (modeTransitionStartMs < 0 || !motionEffectsEnabled()) {
            return;
        }
        float progress = clamp01(
                (SystemClock.uptimeMillis() - modeTransitionStartMs)
                        / (MODE_TRANSITION_MS * motionDurationScale()));
        if (progress >= 1f) {
            modeTransitionStartMs = -1;
            return;
        }
        float fade = 1f - smoothStep(progress);
        int washAlpha = Math.round(28f * fade * motionIntensityScale());
        overlayPaint.setStyle(Paint.Style.FILL);
        overlayPaint.setShader(null);
        overlayPaint.setColor(withAlpha(settings.accentColor, washAlpha));
        canvas.drawRect(0, 0, getWidth(), getHeight(), overlayPaint);

        float lineHeight = Math.max(renderDp(2), getHeight() * 0.008f);
        float sideInset = renderDp(12);
        float y = getHeight() - lineHeight - renderDp(3);
        int lineAlpha = Math.round(112f * fade * motionIntensityScale());
        overlayPaint.setColor(withAlpha(settings.accentColor, lineAlpha));
        canvas.drawRoundRect(
                sideInset,
                y,
                Math.max(sideInset, getWidth() - sideInset),
                y + lineHeight,
                lineHeight,
                lineHeight,
                overlayPaint);
    }

    private void drawOneFingerSelectionFeedback(Canvas canvas) {
        if (!singleTapCommitModeEnabled || activeTouches.isEmpty()) {
            return;
        }
        long nowMs = SystemClock.uptimeMillis();
        for (TouchState state : activeTouches) {
            OneFingerInputSession.PendingPhase phase = state.oneFinger.pendingPhase();
            KeySlot slot = phase == OneFingerInputSession.PendingPhase.TARGET_SELECTION
                    ? state.oneFinger.candidateSlot
                    : state.oneFinger.targetSlot;
            if (phase == OneFingerInputSession.PendingPhase.NONE || slot == null) {
                continue;
            }
            RectF bounds = slot.visualBounds();
            float shortestSide = Math.min(bounds.width(), bounds.height());
            float stroke = Math.max(renderDp(1), shortestSide * 0.035f);
            int color = KeyboardKeyVisualClassifier.textColorFor(settings, slot.key);
            boolean selectingTarget =
                    phase == OneFingerInputSession.PendingPhase.TARGET_SELECTION;
            RectF progressBounds;
            if (selectingTarget) {
                RectF touchBounds = slot.hitBounds();
                float minimumRadius = renderDp(ONE_FINGER_MIN_SELECTION_RADIUS_DP);
                float radiusX = OneFingerSelectionGeometry.radiusX(
                        touchBounds.width(),
                        minimumRadius,
                        false);
                float radiusY = OneFingerSelectionGeometry.radiusY(
                        touchBounds.height(),
                        minimumRadius,
                        false);
                progressBounds = oneFingerProgressScratch;
                progressBounds.set(
                        bounds.centerX() - radiusX,
                        bounds.centerY() - radiusY,
                        bounds.centerX() + radiusX,
                        bounds.centerY() + radiusY);
            } else {
                float radius = Math.min(
                        shortestSide * 0.38f,
                        Math.max(renderDp(8), shortestSide * 0.29f));
                progressBounds = oneFingerProgressScratch;
                progressBounds.set(
                        bounds.centerX() - radius,
                        bounds.centerY() - radius,
                        bounds.centerX() + radius,
                        bounds.centerY() + radius);
            }

            overlayPaint.setShader(null);
            overlayPaint.setStyle(Paint.Style.STROKE);
            overlayPaint.setStrokeCap(Paint.Cap.ROUND);
            overlayPaint.setStrokeWidth(stroke);
            overlayPaint.setColor(withAlpha(color,
                    selectingTarget ? 58 : 82));
            canvas.drawOval(progressBounds, overlayPaint);

            float progress = state.oneFinger.pendingProgress(nowMs);
            if (progress > 0f) {
                overlayPaint.setColor(withAlpha(color,
                        selectingTarget ? 172 : 224));
                canvas.drawArc(progressBounds, -90f, 360f * progress, false, overlayPaint);
            }
        }
        overlayPaint.setStrokeCap(Paint.Cap.BUTT);
        overlayPaint.setStyle(Paint.Style.FILL);
    }

    private void rememberDebugTouch(TouchState state, GestureAction action, KeySlot resolvedKeySlot) {
        if (!debugKeyBoundsOverlayEnabled || state == null) {
            return;
        }
        debugLastDownX = state.downX;
        debugLastDownY = state.downY;
        if (state.oneFinger.keySelected()) {
            debugLastGestureOriginX = state.oneFinger.downX;
            debugLastGestureOriginY = state.oneFinger.downY;
        } else if (!state.oneFinger.active()) {
            debugLastGestureOriginX = state.downX;
            debugLastGestureOriginY = state.downY;
        } else {
            debugLastGestureOriginX = Float.NaN;
            debugLastGestureOriginY = Float.NaN;
        }
        debugLastKeyId = resolvedKeySlot == null ? "" : resolvedKeySlot.debugId();
        debugLastAction = action == null ? GestureAction.TAP : action;
        debugLastOneFingerState = state.oneFinger.debugState();
        KeySlot oneFingerTarget = state.oneFinger.targetSlot != null
                ? state.oneFinger.targetSlot
                : state.oneFinger.candidateSlot;
        debugLastOneFingerTarget = oneFingerTarget == null ? "" : oneFingerTarget.debugId();
        debugLastEdgeRailDirection = resolvedKeySlot == null ? 0 : resolvedKeySlot.edgeRailDirection;
        debugLastCandidateScore = GestureCandidateScore.NONE;
    }

    private void rememberDebugCandidate(ResolvedTouchOutput output) {
        if (!debugKeyBoundsOverlayEnabled || output == null || output.shadowKeySlot == null) {
            debugLastCandidateScore = GestureCandidateScore.NONE;
            return;
        }
        debugLastCandidateScore = new GestureCandidateScore(
                output.shadowKeySlot.debugId(),
                output.shadowAction,
                output.shadowScore,
                output.shadowApplied);
    }

    private void drawDebugKeyBoundsOverlay(Canvas canvas) {
        if (!debugKeyBoundsOverlayEnabled) {
            return;
        }
        TouchState activeState = primaryTouch();
        String pendingOneFingerTimer = activeState == null
                ? "-"
                : activeState.oneFinger.debugPending(SystemClock.uptimeMillis());
        debugOverlayRenderer.draw(
                canvas,
                keySlots,
                settings,
                getResources().getDisplayMetrics().density,
                getResources().getDisplayMetrics().scaledDensity,
                renderScale(),
                debugLastDownX,
                debugLastDownY,
                debugLastGestureOriginX,
                debugLastGestureOriginY,
                debugLastKeyId,
                debugLastAction,
                debugShowResolverScores ? debugLastCandidateScore : GestureCandidateScore.NONE,
                debugLastEdgeRailDirection,
                debugLastOneFingerState,
                debugLastOneFingerTarget,
                pendingOneFingerTimer);
    }

    private void scheduleNextAnimationFrameIfNeeded() {
        boolean motionEnabled = motionEffectsEnabled();
        boolean pendingOneFingerFeedback = hasPendingOneFingerFeedback();
        if (!motionEnabled && !pendingOneFingerFeedback) {
            return;
        }
        boolean needsFrame = pendingOneFingerFeedback
                || (motionEnabled && (!activeTouches.isEmpty()
                || modeTransitionStartMs >= 0
                || !releasedPreviewBubbles.isEmpty()));
        if (!needsFrame) {
            return;
        }
        postAnimationInvalidation();
        if (motionEnabled) {
            updatePreviewPopup();
        }
    }

    private void postAnimationInvalidation() {
        if (modeTransitionStartMs >= 0 || debugKeyBoundsOverlayEnabled) {
            postInvalidateOnAnimation();
            return;
        }
        boolean hasDirtyBounds = false;
        animationDirtyScratch.setEmpty();
        for (TouchState state : activeTouches) {
            hasDirtyBounds = unionKeySlotBounds(animationDirtyScratch, state.keySlot, hasDirtyBounds);
            hasDirtyBounds = unionKeySlotBounds(
                    animationDirtyScratch,
                    state.oneFinger.targetSlot,
                    hasDirtyBounds);
            hasDirtyBounds = unionKeySlotBounds(
                    animationDirtyScratch,
                    state.oneFinger.candidateSlot,
                    hasDirtyBounds);
        }
        if (!hasDirtyBounds) {
            // Released previews live in a separate overlay. A tiny dirty region keeps their
            // animation clock moving without re-recording every keyboard key.
            postInvalidateOnAnimation(0, 0, 1, 1);
            return;
        }
        float pad = renderDp(Math.max(8, settings.keyDepthDp + 6));
        int left = Math.max(0, (int) Math.floor(animationDirtyScratch.left - pad));
        int top = Math.max(0, (int) Math.floor(animationDirtyScratch.top - pad));
        int right = Math.min(getWidth(), (int) Math.ceil(animationDirtyScratch.right + pad));
        int bottom = Math.min(getHeight(), (int) Math.ceil(animationDirtyScratch.bottom + pad));
        postInvalidateOnAnimation(left, top, Math.max(left + 1, right), Math.max(top + 1, bottom));
    }

    private boolean hasPendingOneFingerFeedback() {
        for (TouchState state : activeTouches) {
            if (state.oneFinger.hasPending()) {
                return true;
            }
        }
        return false;
    }

    @Override
    @SuppressLint("ClickableViewAccessibility")
    public boolean onTouchEvent(MotionEvent event) {
        if (xrGestureActive()) return handleXrTouch(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                return handlePointerDown(event, event.getActionIndex());
            case MotionEvent.ACTION_MOVE:
                return handleMove(event);
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                return handlePointerUp(event, event.getActionIndex());
            case MotionEvent.ACTION_CANCEL:
                clearTouchState();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    @Override
    public boolean onHoverEvent(MotionEvent event) {
        if (!xrGestureActive()) return super.onHoverEvent(event);
        if (event.getActionMasked() == MotionEvent.ACTION_HOVER_EXIT) {
            setXrHover(null);
        } else if (event.getActionMasked() == MotionEvent.ACTION_HOVER_ENTER
                || event.getActionMasked() == MotionEvent.ACTION_HOVER_MOVE) {
            // Hover is optional: some XR pointing sources expose only press/drag/release.
            if (xrPresses.isEmpty()) setXrHover(findXrVisualKey(event.getX(), event.getY()));
        }
        return super.onHoverEvent(event) || xrHoverKey != null;
    }

    private void setXrHover(KeySlot key) {
        if (xrHoverKey != key) {
            xrHoverKey = key;
            invalidate();
        }
    }

    private boolean xrMultiPointer() {
        return !activeLayoutIsDingul() && layoutProfiles.activeIsQwerty(settings.keyboardMode);
    }

    private final class XrPress {
        final int id;
        final KeySlot slot;
        final float x, y;
        final long downTime;
        final int mappedMask;
        final XrPinchGesture gesture;
        final boolean multi;
        GestureAction selection = GestureAction.TAP;
        float dragX, dragY;
        XrHoldRepeatPolicy hold;
        RepeatController repeater;

        XrPress(int id, KeySlot slot, float x, float y, long downTime, boolean multi) {
            this.id = id;
            this.slot = slot;
            this.x = x;
            this.y = y;
            this.downTime = downTime;
            this.multi = multi;
            RectF bounds = slot.visualBounds();
            mappedMask = xrMappedActions(slot.key);
            gesture = new XrPinchGesture(XrPinchGesture.thresholdPx(
                    Math.min(bounds.width(), bounds.height()), getDensity(), xrDistancePercent),
                    xrAdaptiveThreshold, xrDeadZone, xrStickyDirection);
        }

        void stopRepeat() {
            if (repeater != null) repeater.stop();
        }
    }

    private boolean handleXrTouch(MotionEvent event) {
        int index = event.getActionIndex();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                KeySlot target = findXrVisualKey(event.getX(index), event.getY(index));
                clearXrGesture();
                return beginXrPress(event, index, target);
            case MotionEvent.ACTION_POINTER_DOWN:
                if (!xrMultiPointer()) {
                    clearXrGesture(); // Dingul remains single-pinch.
                    return true;
                }
                beginXrPress(event, index, findXrVisualKey(event.getX(index), event.getY(index)));
                return true;
            case MotionEvent.ACTION_CANCEL:
                clearXrGesture();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (xrPresses.isEmpty()) return true;
                for (XrPress press : new ArrayList<>(xrPresses.values())) {
                    if (event.findPointerIndex(press.id) < 0) removeXrPress(press);
                }
                // Process batched samples in timestamp order, independently per pointer.
                for (int h = 0; h < event.getHistorySize(); h++) {
                    for (int i = 0; i < event.getPointerCount(); i++) {
                        XrPress press = xrPresses.get(event.getPointerId(i));
                        if (press != null) updateXrMove(press,
                                event.getHistoricalX(i, h), event.getHistoricalY(i, h));
                    }
                }
                for (int i = 0; i < event.getPointerCount(); i++) {
                    XrPress press = xrPresses.get(event.getPointerId(i));
                    if (press != null) updateXrMove(press, event.getX(i), event.getY(i));
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_UP:
                XrPress press = xrPresses.get(event.getPointerId(index));
                if (press != null) {
                    if (press.hold != null && press.hold.hasFired()) {
                        removeXrPress(press); // No extra character after a held repeat.
                    } else {
                        float dx = event.getX(index) - press.x;
                        float dy = event.getY(index) - press.y;
                        GestureAction action = press.gesture.release(dx, dy,
                                event.getEventTime() - press.downTime, xrLongPressEnabled, press.mappedMask);
                        if (action != null) commitXrAction(press, action, dx, dy);
                        else removeXrPress(press);
                    }
                }
                if (event.getActionMasked() == MotionEvent.ACTION_UP && !xrPresses.isEmpty()) {
                    xrPresses.clear(XrPress::stopRepeat);
                    invalidate();
                }
                return true;
            default:
                return true;
        }
    }

    private boolean beginXrPress(MotionEvent event, int index, KeySlot slot) {
        if (slot == null) return false;
        XrPress press = new XrPress(event.getPointerId(index), slot, event.getX(index),
                event.getY(index), event.getEventTime(), xrMultiPointer());
        if (!xrPresses.add(press.id, press, press.multi)) return false;
        xrHoverKey = null;
        if (xrHoldRepeatEnabled && xrRepeatListener != null) {
            String value = XrHoldRepeatPolicy.repeatValue(slot.key);
            if (value != null) {
                // Fixed center slop, not affected by the changing adaptive threshold.
                press.hold = new XrHoldRepeatPolicy(Math.max(dp(5), press.gesture.effectiveThreshold() * 0.30f));
                press.repeater = new RepeatController(this, v -> onXrRepeatTick(press, v));
                press.repeater.start(press.hold, value, XrHoldRepeatPolicy.START_MS,
                        XrHoldRepeatPolicy.intervalMs(value), false);
            }
        }
        invalidate();
        return true;
    }

    private void onXrRepeatTick(XrPress press, String value) {
        if (xrPresses.get(press.id) != press || press.hold == null || !press.hold.isArmed()
                || !xrGestureActive() || !isShown() || getWindowVisibility() != VISIBLE
                || xrRepeatListener == null) {
            removeXrPress(press);
            return;
        }
        if (!press.hold.tick() || !xrRepeatListener.test(value)) {
            removeXrPress(press);
            return;
        }
        if (xrPresses.get(press.id) == press) {
            press.selection = GestureAction.TAP;
            press.dragX = press.dragY = 0f;
            if (press.hold.count() == 1) feedback.tap();
            invalidate();
        }
    }

    private void removeXrPress(XrPress press) {
        if (xrPresses.get(press.id) == press) xrPresses.remove(press.id);
        press.stopRepeat();
        invalidate();
    }

    private int xrMappedActions(GestureKey key) {
        int mask = 0;
        for (GestureAction action : GestureAction.values()) {
            String value = key.mappedValueFor(action);
            if (value != null && !value.isEmpty() && !KeyboardCommands.CMD_NOOP.equals(value)) {
                mask |= XrPinchGesture.bit(action);
            }
        }
        return mask;
    }

    private void updateXrMove(XrPress press, float x, float y) {
        float dx = x - press.x;
        float dy = y - press.y;
        if (press.hold != null) {
            boolean armed = press.hold.observe(dx, dy);
            if (!armed) press.stopRepeat();
            if (press.hold.hasFired()) {
                if (!armed) removeXrPress(press);
                return;
            }
        }
        float oldProgress = press.gesture.progress();
        GestureAction commit = press.gesture.move(dx, dy, press.mappedMask);
        if (commit != null) {
            commitXrAction(press, commit, dx, dy);
            return;
        }
        GestureAction next = press.gesture.selection();
        float gain = press.gesture.visualGain();
        float displayDx = XrFloatingKeyGeometry.axisX(next, dx) * gain;
        float displayDy = XrFloatingKeyGeometry.axisY(next, dy) * gain;
        if (next != press.selection || displayDx != press.dragX || displayDy != press.dragY
                || oldProgress != press.gesture.progress()) {
            press.selection = next;
            press.dragX = displayDx;
            press.dragY = displayDy;
            invalidate();
        }
    }

    private void commitXrAction(XrPress press, GestureAction action, float dx, float dy) {
        if (xrPresses.get(press.id) != press) return;
        String value = press.slot.key.mappedValueFor(action);
        String label = xrLegendLabel(press.slot.key, value);
        int icon = KeyIcon.forCommand(value);
        removeXrPress(press); // Consume only this pointer before dispatch.
        if (value == null || value.isEmpty() || KeyboardCommands.CMD_NOOP.equals(value)
                || listener == null) return;
        boolean shown;
        if (press.multi) {
            xrConfirmBounds.set(press.slot.visualBounds());
            shown = !xrConfirmBounds.isEmpty();
        } else {
            shown = setXrFloatingBounds(press.slot.visualBounds(),
                    XrFloatingKeyGeometry.axisX(action, dx), XrFloatingKeyGeometry.axisY(action, dy),
                    xrConfirmBounds);
        }
        if (shown) {
            removeCallbacks(xrConfirmClearRunnable);
            xrConfirmAction = action;
            xrConfirmLabel = label;
            xrConfirmIcon = icon;
            xrConfirmUntil = SystemClock.uptimeMillis() + XR_CONFIRM_MS;
            postDelayed(xrConfirmClearRunnable, XR_CONFIRM_MS);
        }
        listener.accept(value);
        feedback.tap();
        if (action == GestureAction.TAP) performClick();
        else if (xrSoundEnabled) playSoundEffect(SoundEffectConstants.CLICK);
        invalidate();
    }

    private void drawXrConfirmFeedback(Canvas canvas) {
        if (!xrGestureActive() || xrConfirmUntil == 0L
                || SystemClock.uptimeMillis() >= xrConfirmUntil) return;
        RectF b = xrConfirmBounds;
        float side = Math.min(b.width(), b.height());
        float radius = Math.min(dp(12), side * 0.19f);
        xrPaint.setStyle(Paint.Style.FILL);
        xrPaint.setColor(0xff193d42);
        canvas.drawRoundRect(b, radius, radius, xrPaint);
        xrPaint.setStyle(Paint.Style.STROKE);
        xrPaint.setStrokeWidth(dp(2));
        xrPaint.setColor(0xffa1f2d9);
        canvas.drawRoundRect(b, radius, radius, xrPaint);
        float size = Math.min(dp(38), side * 0.48f);
        if (xrConfirmIcon != KeyIcon.NONE) {
            drawIconCentered(canvas, xrConfirmIcon, b.centerX(), b.centerY(), size, 0xfff4fbff);
        } else if (xrConfirmLabel != null) {
            drawXrText(canvas, xrConfirmLabel, b.centerX(), b.centerY(), size,
                    b.width() * 0.84f, 0xfff4fbff, true);
        }
        String cue = xrConfirmAction == GestureAction.UP ? "\u2191"
                : xrConfirmAction == GestureAction.DOWN ? "\u2193"
                : xrConfirmAction == GestureAction.LEFT ? "\u2190"
                : xrConfirmAction == GestureAction.RIGHT ? "\u2192" : "\u2713";
        drawXrText(canvas, cue, b.left + b.width() * 0.15f, b.top + b.height() * 0.15f,
                Math.min(dp(15), side * 0.18f), b.width() * 0.25f, 0xffa1f2d9, true);
    }

    private void drawXrMultiPointerFeedback(Canvas canvas) {
        // QWERTY keeps the full keyboard visible: each finger has local feedback.
        for (XrPress press : xrPresses.values()) {
            RectF b = press.slot.visualBounds();
            float side = Math.min(b.width(), b.height());
            float radius = Math.min(dp(8), side * 0.18f);
            boolean repeating = press.hold != null && press.hold.hasFired();
            int accent = repeating ? 0xffa1f2d9 : press.selection == null ? 0xffffbf79 : 0xff8edfff;
            xrPaint.setStyle(Paint.Style.FILL);
            xrPaint.setColor(0xff182b3b);
            canvas.drawRoundRect(b, radius, radius, xrPaint);
            xrPaint.setStyle(Paint.Style.STROKE);
            xrPaint.setStrokeWidth(dp(2));
            xrPaint.setColor(accent);
            canvas.drawRoundRect(b, radius, radius, xrPaint);
            if (press.selection != null) {
                String value = press.slot.key.mappedValueFor(press.selection);
                drawXrLegend(canvas, press.slot.key, value, b.centerX(), b.centerY(),
                        Math.min(dp(30), side * 0.48f), b.width() * 0.85f, accent, true);
            } else {
                drawXrText(canvas, "\u00d7", b.centerX(), b.centerY(),
                        Math.min(dp(26), side * 0.48f), b.width() * 0.8f, accent, true);
            }
        }
    }

    private void clearXrGesture() {
        boolean dirty = !xrPresses.isEmpty() || xrHoverKey != null || xrConfirmUntil != 0L;
        xrPresses.clear(XrPress::stopRepeat);
        removeCallbacks(xrConfirmClearRunnable);
        xrConfirmUntil = 0L;
        xrConfirmLabel = null;
        xrConfirmIcon = KeyIcon.NONE;
        xrConfirmAction = null;
        xrHoverKey = null;
        if (dirty) invalidate();
    }

    private void drawXrHoverFeedback(Canvas canvas) {
        if (!xrGestureActive() || xrHoverKey == null) return;
        RectF bounds = xrHoverKey.visualBounds();
        xrPaint.setStyle(Paint.Style.STROKE);
        xrPaint.setStrokeWidth(dp(4));
        xrPaint.setColor(0xff101820);
        canvas.drawRoundRect(bounds, dp(8), dp(8), xrPaint);
        xrPaint.setStrokeWidth(dp(2));
        xrPaint.setColor(0xffb6e8ff);
        canvas.drawRoundRect(bounds, dp(8), dp(8), xrPaint);
    }

    private boolean setXrFloatingBounds(RectF original, float dx, float dy, RectF bounds) {
        float density = getDensity();
        float width = XrFloatingKeyGeometry.size(original.width(), getWidth(), density, 148f);
        float height = XrFloatingKeyGeometry.size(original.height(), getHeight(), density, 112f);
        if (width <= 0f || height <= 0f) return false;
        float cx = XrFloatingKeyGeometry.center(original.centerX(), dx, width, getWidth(), density);
        float cy = XrFloatingKeyGeometry.center(original.centerY(), dy, height, getHeight(), density);
        bounds.set(cx - width * 0.5f, cy - height * 0.5f, cx + width * 0.5f, cy + height * 0.5f);
        return true;
    }

    private void drawXrFloatingKey(Canvas canvas, XrPress press) {
        KeySlot slot = press.slot;
        RectF bounds = xrFloatingBounds;
        if (!setXrFloatingBounds(slot.visualBounds(), press.dragX, press.dragY, bounds)) return;
        float cx = bounds.centerX(), cy = bounds.centerY();
        float width = bounds.width(), height = bounds.height();
        GestureKey key = slot.key;
        String value = press.selection == null ? null : key.mappedValueFor(press.selection);
        boolean valid = value != null && !value.isEmpty() && !KeyboardCommands.CMD_NOOP.equals(value);
        boolean repeating = press.hold != null && press.hold.hasFired();
        int accent = repeating ? 0xffa1f2d9 : valid ? 0xff8edfff : 0xffffbf79;
        float radius = Math.min(dp(12), Math.min(width, height) * 0.19f);

        // A solid, high-contrast cap in front of the receded keyboard. Simulated
        // depth only; the Android XR compositor still owns the actual 3D window.
        xrPaint.setStyle(Paint.Style.FILL);
        xrPaint.setColor(0x90101820);
        canvas.drawRoundRect(bounds.left, bounds.top + dp(3), bounds.right,
                bounds.bottom + dp(3), radius, radius, xrPaint);
        xrPaint.setColor(0xff182b3b);
        canvas.drawRoundRect(bounds, radius, radius, xrPaint);
        xrPaint.setStyle(Paint.Style.STROKE);
        xrPaint.setStrokeWidth(dp(2));
        xrPaint.setColor(accent);
        canvas.drawRoundRect(bounds, radius, radius, xrPaint);
        // Subtle progress rail inside the single lifted key, not a second panel.
        if (valid && XrPinchGesture.isDirectional(press.selection)) {
            float left = bounds.left + radius;
            float right = bounds.right - radius;
            float y = bounds.bottom - dp(3);
            xrPaint.setStrokeWidth(dp(2));
            xrPaint.setColor(0xff375268);
            canvas.drawLine(left, y, right, y, xrPaint);
            xrPaint.setColor(accent);
            canvas.drawLine(left, y, left + (right - left) * press.gesture.progress(), y, xrPaint);
        }

        float shortSide = Math.min(width, height);
        float hintSize = Math.min(dp(16), shortSide * 0.19f);
        drawXrFloatingLegend(canvas, key, press.selection, GestureAction.UP, cx, bounds.top + height * 0.16f, hintSize, accent);
        drawXrFloatingLegend(canvas, key, press.selection, GestureAction.DOWN, cx, bounds.bottom - height * 0.16f, hintSize, accent);
        drawXrFloatingLegend(canvas, key, press.selection, GestureAction.LEFT, bounds.left + width * 0.16f, cy, hintSize, accent);
        drawXrFloatingLegend(canvas, key, press.selection, GestureAction.RIGHT, bounds.right - width * 0.16f, cy, hintSize, accent);
        if (valid) {
            drawXrLegend(canvas, key, value, cx, cy,
                    Math.min(dp(34), shortSide * 0.40f), width * 0.52f, 0xfff4fbff, true);
        } else {
            drawXrText(canvas, "\u00d7", cx, cy, Math.min(dp(30), shortSide * 0.38f),
                    width * 0.52f, accent, true);
        }
    }

    private void drawXrFloatingLegend(Canvas canvas, GestureKey key, GestureAction selection, GestureAction direction,
            float x, float y, float size, int accent) {
        String value = key.mappedValueFor(direction);
        if (value == null || value.isEmpty() || KeyboardCommands.CMD_NOOP.equals(value)) return;
        boolean selected = direction == selection;
        if (selected) {
            xrPaint.setStyle(Paint.Style.FILL);
            xrPaint.setColor(0xff34556a);
            canvas.drawCircle(x, y, size * 0.85f, xrPaint);
        }
        drawXrLegend(canvas, key, value, x, y, size, size * 2f,
                selected ? accent : 0xffa6bccb, selected);
    }

    private void drawXrLegend(Canvas canvas, GestureKey key, String value, float x, float y,
            float size, float maxWidth, int color, boolean bold) {
        int icon = KeyIcon.forCommand(value);
        if (icon != KeyIcon.NONE) {
            drawIconCentered(canvas, icon, x, y, Math.min(size, maxWidth), color);
            return;
        }
        // Do not expose reserved phrase text or editor contents in the floating layer.
        String label = xrLegendLabel(key, value);
        if (label != null) drawXrText(canvas, label, x, y, size, maxWidth, color, bold);
    }

    private String xrLegendLabel(GestureKey key, String value) {
        if (value == null || value.isEmpty()) return null;
        if (isDingulVowelCommand(value)) return key.label;
        if (KeyboardCommands.CMD_DELETE_WORD.equals(value)) return getResources().getString(R.string.xr_delete_word);
        String label = KeyboardCommandLabels.labelFor(getContext(), value);
        if (label == null && KeyboardCommands.isCommand(value)) return key.label;
        if (englishShiftActive && settings.keyboardMode == KeyboardMode.ENGLISH && isSingleAsciiLetter(label)) {
            return label.toUpperCase(Locale.US);
        }
        return label;
    }

    private void drawXrText(Canvas canvas, String text, float x, float y, float size,
            float maxWidth, int color, boolean bold) {
        xrLegendPaint.setColor(color);
        xrLegendPaint.setTextAlign(Paint.Align.CENTER);
        xrLegendPaint.setTypeface(Typeface.DEFAULT);
        xrLegendPaint.setFakeBoldText(bold);
        xrLegendPaint.setTextSize(size);
        float measured = xrLegendPaint.measureText(text);
        if (measured > maxWidth && measured > 0f) {
            xrLegendPaint.setTextSize(size * maxWidth / measured);
        }
        canvas.drawText(text, x, y - textCenterOffset(xrLegendPaint), xrLegendPaint);
    }

    private boolean handlePointerDown(MotionEvent event, int pointerIndex) {
        int pointerId = event.getPointerId(pointerIndex);
        if (oneFingerPointerOwnership.suppressIfOwnedByOther(pointerId)) {
            return true;
        }
        if (isRejectedPalmTouch(event, pointerIndex)) {
            return true;
        }
        if (KeyboardEdgeGestureGuard.shouldIgnoreTouch(
                event.getX(pointerIndex),
                getWidth(),
                getResources().getDisplayMetrics().density)) {
            return false;
        }
        KeySlot keySlot = findKey(event.getX(pointerIndex), event.getY(pointerIndex));
        if (keySlot == null) {
            return false;
        }

        boolean startingNewGesture = activeTouches.isEmpty();
        removeTouchState(pointerId);
        if (startingNewGesture) {
            previewGestureGeneration++;
        }
        long nowMs = SystemClock.uptimeMillis();
        fadeReleasedPreviewBubblesNear(keySlot, nowMs);
        pruneReleasedPreviewBubbles(nowMs);
        GestureKey gestureKey = keySlot.key;
        int baseThresholdPx = baseGestureThresholdPx(gestureKey);
        int upThresholdPx = gestureThresholdPxFor(gestureKey, GestureAction.UP);
        int downThresholdPx = gestureThresholdPxFor(gestureKey, GestureAction.DOWN);
        int leftThresholdPx = gestureThresholdPxFor(gestureKey, GestureAction.LEFT);
        int rightThresholdPx = gestureThresholdPxFor(gestureKey, GestureAction.RIGHT);
        float axisDominanceRatio = axisDominanceRatioFor(gestureKey);
        TouchState state = new TouchState(
                pointerId,
                keySlot,
                event.getX(pointerIndex),
                event.getY(pointerIndex),
                nextTouchSequence++,
                previewGestureGeneration,
                nowMs,
                !keySlot.contains(event.getX(pointerIndex), event.getY(pointerIndex)),
                baseThresholdPx,
                upThresholdPx,
                downThresholdPx,
                leftThresholdPx,
                rightThresholdPx,
                axisDominanceRatio);
        rememberDebugTouch(state, GestureAction.TAP, keySlot);
        updatePreviewBubbleForTouch(state, false, nowMs);
        activeTouches.add(state);
        if (previewPointerId == -1) {
            previewPointerId = pointerId;
        }
        if (previewKeySelectionListener == null) {
            if (!beginOneFingerInitialSelection(state)) {
                int longPressDelay = longPressDelayFor(keySlot.key);
                scheduleLongPress(state, longPressDelay);
            }
        }
        updatePreviewPopup();
        invalidateTouchState(state);
        return true;
    }

    private boolean handleMove(MotionEvent event) {
        if (activeTouches.isEmpty()) {
            return oneFingerPointerOwnership.isDrainingSuppressedPointers();
        }

        boolean hasDirtyBounds = collectActiveTouchBounds(moveDirtyScratch);
        boolean handled = false;
        for (int i = 0; i < event.getPointerCount(); i++) {
            TouchState state = findTouchState(event.getPointerId(i));
            if (state != null) {
                updateTouchMove(state, event.getX(i), event.getY(i), event.getEventTime());
                handled = true;
            }
        }
        if (handled) {
            schedulePreviewPopupUpdate();
            hasDirtyBounds = collectActiveTouchBounds(moveDirtyScratch, hasDirtyBounds);
            invalidateTouchBounds(moveDirtyScratch, hasDirtyBounds);
        }
        return handled;
    }

    private void updateTouchMove(TouchState state, float x, float y, long eventTimeMs) {
        state.oneFinger.updatePointer(x, y);
        if (updateSingleInputContinuation(state, x, y)) {
            return;
        }
        boolean wasLocked = state.gestureState.isLocked();
        GestureAction action = state.gestureState.update(
                x - state.downX,
                y - state.downY,
                state.baseThresholdPx,
                state.upThresholdPx,
                state.downThresholdPx,
                state.leftThresholdPx,
                state.rightThresholdPx,
                state.axisDominanceRatio);
        if (state.gestureState.isLocked() && !wasLocked) {
            state.lockAnimationStartMs = SystemClock.uptimeMillis();
            cancelLongPressTimer(state);
            feedback.slideLock();
            String repeatValue = repeatableValue(state.keySlot.key.valueFor(action));
            if (previewKeySelectionListener == null
                    && repeatValue != null
                    && (isCursorMove(repeatValue) || isInputRepeatKey(state.keySlot.key))) {
                if (usesSingleInputHoldCommit(state.keySlot.key, repeatValue)) {
                    scheduleSingleInputHoldCommit(
                            state,
                            state.keySlot,
                            action,
                            repeatValue,
                            singleTapCommitHoldMs);
                } else {
                    repeatController.start(
                            state,
                            repeatValue,
                            settings.repeatStartDelayMs,
                            settings.repeatIntervalMs,
                            false);
                }
            }
        }
        state.activeAction = state.longPressTriggered ? GestureAction.LONG_PRESS : action;
        rememberDebugTouch(state, state.activeAction, state.keySlot);
    }

    private boolean handlePointerUp(MotionEvent event, int pointerIndex) {
        int pointerId = event.getPointerId(pointerIndex);
        if (oneFingerPointerOwnership.consumeSuppressedRelease(pointerId)) {
            return true;
        }
        TouchState state = findTouchState(pointerId);
        if (state == null) {
            return false;
        }

        cancelLongPressTimer(state);
        if (previewKeySelectionListener != null) {
            feedback.tap();
            performClick();
            previewKeySelectionListener.accept(state.keySlot.key);
            removeTouchState(state, true);
            return true;
        }
        if (handleOneFingerSelectedRelease(
                state,
                event.getX(pointerIndex),
                event.getY(pointerIndex))) {
            removeTouchState(state, true);
            flushPendingTouchOutputs();
            return true;
        }
        boolean repeatAlreadyFired = repeatController.hasFired(state);
        if (!state.longPressTriggered
                && !repeatAlreadyFired
                && !state.tapOutputAlreadyEmitted
                && !shouldSuppressOneFingerReleaseOutput(state)) {
            GestureAction action = state.gestureState.release(
                    event.getX(pointerIndex) - state.downX,
                    event.getY(pointerIndex) - state.downY,
                    state.baseThresholdPx,
                    state.upThresholdPx,
                    state.downThresholdPx,
                    state.leftThresholdPx,
                    state.rightThresholdPx,
                    state.axisDominanceRatio);
            ResolvedTouchOutput output = resolveReleaseOutput(
                    state,
                    event.getX(pointerIndex),
                    event.getY(pointerIndex),
                    action);
            state.activeAction = output.action;
            rememberDebugTouch(state, output.action, output.keySlot);
            rememberDebugCandidate(output);
            queueTouchOutput(
                    state,
                    output,
                    output.keySlot.key.valueFor(output.action),
                    event.getX(pointerIndex),
                    event.getY(pointerIndex));
            if (output.action == GestureAction.TAP) {
                feedbackForKey(output.keySlot.key, output.action);
                performClick();
            }
        }
        removeTouchState(state, true);
        flushPendingTouchOutputs();
        return true;
    }

    private boolean handleOneFingerSelectedRelease(TouchState state, float upX, float upY) {
        if (state == null
                || !singleTapCommitModeEnabled
                || !state.oneFinger.keySelected()
                || state.oneFinger.targetSlot == null) {
            return false;
        }
        KeySlot selected = state.oneFinger.targetSlot;
        SingleTapCommitModePolicy.SelectedRelease release =
                SingleTapCommitModePolicy.resolveSelectedRelease(
                        state.oneFinger.gestureState,
                        selected.key,
                        upX - state.oneFinger.downX,
                        upY - state.oneFinger.downY,
                        baseGestureThresholdPx(selected.key),
                        gestureThresholdPxFor(selected.key, GestureAction.UP),
                        gestureThresholdPxFor(selected.key, GestureAction.DOWN),
                        gestureThresholdPxFor(selected.key, GestureAction.LEFT),
                        gestureThresholdPxFor(selected.key, GestureAction.RIGHT),
                        axisDominanceRatioFor(selected.key));
        if (release.decision == SingleTapCommitModePolicy.SelectedMoveDecision.COMMIT) {
            feedback.slideLock();
            commitOneFingerSelection(
                    state,
                    selected,
                    release.action,
                    release.value,
                    false);
            return true;
        }
        if (release.decision == SingleTapCommitModePolicy.SelectedMoveDecision.CANCEL) {
            clearSingleInputContinuationTarget(state);
            rememberDebugTouch(state, release.action, selected);
            return true;
        }
        return state.oneFinger.hasCommitted || selected != state.keySlot;
    }

    private void scheduleLongPress(final TouchState state, int delayMs) {
        state.longPressRunnable = () -> {
            if (!activeTouches.contains(state) || state.gestureState.isLocked()) {
                return;
            }
            state.longPressTriggered = true;
            state.activeAction = GestureAction.LONG_PRESS;
            rememberDebugTouch(state, GestureAction.LONG_PRESS, state.keySlot);
            state.longPressAnimationStartMs = SystemClock.uptimeMillis();
            feedback.longPress();
            String repeatValue = longPressRepeatValue(state.keySlot.key);
            if (repeatValue != null) {
                repeatController.start(state, repeatValue, settings.repeatIntervalMs, settings.repeatIntervalMs, true);
            } else {
                emitValue(state.keySlot.key.valueFor(GestureAction.LONG_PRESS));
            }
            updatePreviewPopup();
            invalidateTouchState(state);
        };
        postDelayed(state.longPressRunnable, delayMs);
    }

    private boolean beginOneFingerInitialSelection(TouchState state) {
        if (state == null
                || oneFingerInitialHoldValue(state.keySlot) == null
                || !oneFingerPointerOwnership.tryAcquire(state.pointerId, activeTouches.size())) {
            return false;
        }
        state.oneFinger.selectKey(state.keySlot, state.downX, state.downY);
        state.activeAction = GestureAction.TAP;
        logOneFingerProbe("BEGIN", state.keySlot, null, state.downX, state.downY);
        scheduleSingleInputHoldCommit(
                state,
                state.keySlot,
                GestureAction.TAP,
                state.keySlot.key.valueFor(GestureAction.TAP),
                singleTapStartHoldMs);
        return true;
    }

    private void scheduleSingleInputHoldCommit(
            final TouchState state,
            final KeySlot keySlot,
            final GestureAction action,
            final String value,
            int delayMs) {
        cancelSingleInputHoldCommit(state);
        long pendingGeneration = state.oneFinger.beginPending(
                OneFingerInputSession.PendingPhase.ACTION_COMMIT,
                SystemClock.uptimeMillis(),
                delayMs);
        state.singleInputHoldCommitRunnable = () -> {
            if (!activeTouches.contains(state)
                    || state.oneFinger.holdCommitSlot != keySlot
                    || !state.oneFinger.isCurrentPending(
                            OneFingerInputSession.PendingPhase.ACTION_COMMIT,
                            pendingGeneration)) {
                return;
            }
            state.singleInputHoldCommitRunnable = null;
            commitOneFingerSelection(state, keySlot, action, value, true);
        };
        state.oneFinger.holdCommitSlot = keySlot;
        postDelayed(state.singleInputHoldCommitRunnable, delayMs);
    }

    private void commitOneFingerSelection(
            TouchState state,
            KeySlot keySlot,
            GestureAction action,
            String value,
            boolean haptic) {
        cancelSingleInputCandidateSelection(state);
        cancelSingleInputHoldCommit(state);
        state.tapOutputAlreadyEmitted = true;
        logOneFingerProbe(
                "COMMIT",
                keySlot,
                "action=" + action + " value=" + codePoints(value) + " haptic=" + haptic,
                state.oneFinger.currentX,
                state.oneFinger.currentY);
        state.oneFinger.markCommitted(keySlot, action);
        state.activeAction = action == null ? GestureAction.TAP : action;
        rememberDebugTouch(state, state.activeAction, keySlot);
        emitValue(value);
        if (!activeTouches.contains(state)) {
            return;
        }
        if (haptic) {
            feedback.longPress();
        }
        startOneFingerRepeatIfNeeded(state, keySlot, value);
        updatePreviewPopup();
        invalidateTouchState(state);
    }

    private boolean updateSingleInputContinuation(TouchState state, float x, float y) {
        if (!state.oneFinger.active() || !singleTapCommitModeEnabled) {
            return false;
        }
        if (state.oneFinger.keySelected()) {
            updateOneFingerSelectedKey(state, x, y);
        } else {
            updateOneFingerFreeRoam(state, x, y);
        }
        return true;
    }

    private void updateOneFingerSelectedKey(TouchState state, float x, float y) {
        KeySlot selected = state.oneFinger.targetSlot;
        if (selected == null) {
            state.oneFinger.enterFreeRoam();
            return;
        }
        if (!state.oneFinger.slideCommitReady(SystemClock.uptimeMillis())) {
            rememberDebugTouch(state, GestureAction.TAP, selected);
            return;
        }
        boolean wasLocked = state.oneFinger.gestureState.isLocked();
        GestureAction action = state.oneFinger.gestureState.update(
                x - state.oneFinger.downX,
                y - state.oneFinger.downY,
                baseGestureThresholdPx(selected.key),
                gestureThresholdPxFor(selected.key, GestureAction.UP),
                gestureThresholdPxFor(selected.key, GestureAction.DOWN),
                gestureThresholdPxFor(selected.key, GestureAction.LEFT),
                gestureThresholdPxFor(selected.key, GestureAction.RIGHT),
                axisDominanceRatioFor(selected.key));
        SingleTapCommitModePolicy.SelectedMoveDecision moveDecision =
                SingleTapCommitModePolicy.selectedMoveDecision(
                        state.oneFinger.gestureState.isLocked(),
                        selected.key,
                        action);
        if (moveDecision == SingleTapCommitModePolicy.SelectedMoveDecision.COMMIT) {
            String value = selected.key.mappedValueFor(action);
            if (!wasLocked) {
                feedback.slideLock();
            }
            repeatController.stop(state);
            state.oneFinger.markSlideLocked();
            commitOneFingerSelection(
                    state,
                    selected,
                    action,
                    value,
                    false);
            return;
        }
        if (moveDecision == SingleTapCommitModePolicy.SelectedMoveDecision.CANCEL) {
            clearSingleInputContinuationTarget(state);
            rememberDebugTouch(state, GestureAction.TAP, selected);
            return;
        }
        boolean tapHoldPaused = SingleTapCommitModePolicy.pausesTapHoldForMovement(
                x - state.oneFinger.downX,
                y - state.oneFinger.downY,
                baseGestureThresholdPx(selected.key),
                renderDp(ONE_FINGER_TARGET_SETTLE_SLOP_DP));
        if (tapHoldPaused) {
            cancelSingleInputHoldCommit(state);
        } else if (state.singleInputHoldCommitRunnable == null) {
            scheduleSingleInputHoldCommit(
                    state,
                    selected,
                    GestureAction.TAP,
                    selected.key.mappedValueFor(GestureAction.TAP),
                    singleTapStartHoldMs);
        }
        state.activeAction = action;
        rememberDebugTouch(state, action, selected);
    }

    private void updateOneFingerFreeRoam(TouchState state, float x, float y) {
        KeySlot lastCommitted = state.oneFinger.lastCommittedSlot;
        if (state.oneFinger.lastCommittedReentryBlocked()) {
            if (!state.oneFinger.hasMovedBeyondPostCommitAnchor(
                    x, y, renderDp(ONE_FINGER_TARGET_SETTLE_SLOP_DP))) {
                clearOneFingerCandidate(state);
                rememberDebugTouch(state, GestureAction.TAP, null);
                return;
            }
            state.oneFinger.allowLastCommittedReentry();
        }
        if (repeatController.isRepeating()
                && (lastCommitted == null
                || !isInsideOneFingerSelectionCircle(lastCommitted, x, y, true))) {
            repeatController.stop(state);
        }
        KeySlot hoveredCandidate = state.oneFinger.candidateSlot;
        if (hoveredCandidate != null
                && isSingleInputContinuationKey(hoveredCandidate)
                && !state.oneFinger.blocksCandidate(hoveredCandidate)
                && isInsideOneFingerSelectionCircle(hoveredCandidate, x, y, true)) {
            if (state.oneFinger.candidateDriftedBeyond(
                    x,
                    y,
                    renderDp(ONE_FINGER_TARGET_SETTLE_SLOP_DP))) {
                scheduleOneFingerCandidateSelection(state, hoveredCandidate);
            }
            rememberDebugTouch(state, GestureAction.TAP, hoveredCandidate);
            return;
        }
        KeySlot candidate = findKey(x, y);
        if (!isSingleInputContinuationKey(candidate)
                || !isInsideOneFingerSelectionCircle(candidate, x, y, false)
                || state.oneFinger.blocksCandidate(candidate)) {
            clearOneFingerCandidate(state);
            rememberDebugTouch(state, GestureAction.TAP, null);
            return;
        }
        if (state.oneFinger.candidateSlot != candidate) {
            beginOneFingerCandidateHover(state, candidate);
        }
        rememberDebugTouch(state, GestureAction.TAP, candidate);
    }

    private void beginOneFingerCandidateHover(TouchState state, KeySlot target) {
        clearOneFingerCandidate(state);
        logOneFingerProbe(
                "HOVER",
                target,
                null,
                state.oneFinger.currentX,
                state.oneFinger.currentY);
        state.oneFinger.hoverCandidate(target, state.oneFinger.currentX, state.oneFinger.currentY);
        state.activeAction = GestureAction.TAP;
        state.previewBubble = null;
        scheduleOneFingerCandidateSelection(state, target);
        updatePreviewPopup();
        invalidateTouchState(state);
    }

    private void scheduleOneFingerCandidateSelection(TouchState state, KeySlot keySlot) {
        cancelSingleInputCandidateSelection(state);
        long pendingGeneration = state.oneFinger.beginPending(
                OneFingerInputSession.PendingPhase.TARGET_SELECTION,
                SystemClock.uptimeMillis(),
                singleTapCommitHoldMs);
        state.singleInputCandidateSelectRunnable = () -> {
            if (!activeTouches.contains(state)
                    || state.oneFinger.candidateSlot != keySlot
                    || !state.oneFinger.isCurrentPending(
                            OneFingerInputSession.PendingPhase.TARGET_SELECTION,
                            pendingGeneration)
                    || !isInsideOneFingerSelectionCircle(
                            keySlot,
                            state.oneFinger.currentX,
                            state.oneFinger.currentY,
                            true)) {
                return;
            }
            state.singleInputCandidateSelectRunnable = null;
            logOneFingerProbe(
                    "SELECT",
                    keySlot,
                    null,
                    state.oneFinger.currentX,
                    state.oneFinger.currentY);
            if (usesDirectSameKeyTapAfterSlide(state, keySlot)) {
                feedback.tapClick();
                commitOneFingerSelection(
                        state,
                        keySlot,
                        GestureAction.TAP,
                        keySlot.key.mappedValueFor(GestureAction.TAP),
                        false);
                return;
            }
            state.oneFinger.selectHoveredCandidate(
                    keySlot,
                    SystemClock.uptimeMillis(),
                    ONE_FINGER_POST_SELECT_ARM_DELAY_MS);
            state.activeAction = GestureAction.TAP;
            rememberDebugTouch(state, GestureAction.TAP, keySlot);
            feedback.tapClick();
            scheduleSingleInputHoldCommit(
                    state,
                    keySlot,
                    GestureAction.TAP,
                    keySlot.key.valueFor(GestureAction.TAP),
                    singleTapStartHoldMs);
            updatePreviewPopup();
            invalidateTouchState(state);
        };
        postDelayed(state.singleInputCandidateSelectRunnable, singleTapCommitHoldMs);
    }

    private boolean usesDirectSameKeyTapAfterSlide(TouchState state, KeySlot keySlot) {
        return state != null
                && keySlot != null
                && state.oneFinger.lastCommittedSlot == keySlot
                && SingleTapCommitModePolicy.usesDirectSameKeyTapAfterSlide(
                        singleTapCommitModeEnabled,
                        settings.keyboardMode,
                        activeLayoutIsDingul(),
                        keySlot.key,
                        keySlot.dingulMainKey,
                        state.oneFinger.lastCommittedAction);
    }

    private void clearOneFingerCandidate(TouchState state) {
        cancelSingleInputCandidateSelection(state);
        state.oneFinger.clearCandidate();
    }

    private boolean isInsideOneFingerSelectionCircle(
            KeySlot keySlot,
            float x,
            float y,
            boolean retainingSelection) {
        if (keySlot == null) {
            return false;
        }
        RectF touchBounds = keySlot.hitBounds();
        return OneFingerSelectionGeometry.contains(
                keySlot.bounds.centerX(),
                keySlot.bounds.centerY(),
                touchBounds.width(),
                touchBounds.height(),
                renderDp(ONE_FINGER_MIN_SELECTION_RADIUS_DP),
                x,
                y,
                retainingSelection);
    }

    private boolean shouldSuppressOneFingerReleaseOutput(TouchState state) {
        if (state == null || !singleTapCommitModeEnabled || !state.oneFinger.active()) {
            return false;
        }
        return state.oneFinger.hasCommitted || state.oneFinger.targetSlot != state.keySlot;
    }

    private void clearSingleInputContinuationTarget(TouchState state) {
        cancelSingleInputHoldCommit(state);
        cancelSingleInputCandidateSelection(state);
        repeatController.stop(state);
        state.oneFinger.enterFreeRoam();
    }

    private void cancelSingleInputCandidateSelection(TouchState state) {
        if (state != null && state.singleInputCandidateSelectRunnable != null) {
            removeCallbacks(state.singleInputCandidateSelectRunnable);
            state.singleInputCandidateSelectRunnable = null;
        }
        if (state != null) {
            state.oneFinger.clearPending(OneFingerInputSession.PendingPhase.TARGET_SELECTION);
        }
    }

    private ResolvedTouchOutput resolveReleaseOutput(
            TouchState state,
            float upX,
            float upY,
            GestureAction fallbackAction) {
        if (fallbackAction != GestureAction.TAP) {
            return new ResolvedTouchOutput(
                    state.keySlot,
                    fallbackAction,
                    fallbackAction,
                    null,
                    null,
                    0f,
                    false);
        }
        DingulSlideIntentResolver.Result<KeySlot> result = DingulSlideIntentResolver.resolve(
                keySlots,
                state.keySlot,
                state.downX,
                state.downY,
                state.downX + dp(touchBias.xDp),
                state.downY + dp(settings.touchYOffsetDp) + dp(touchBias.yDp),
                upX,
                upY,
                dp(settings.hitSlopDp),
                this);
        if (result != null) {
            return new ResolvedTouchOutput(
                        result.target,
                        result.action,
                        fallbackAction,
                        result.target,
                        result.action,
                        result.score,
                        true);
        }
        DingulSlideIntentResolver.Result<KeySlot> shadow = DingulSlideIntentResolver.resolveShadow(
                keySlots,
                state.keySlot,
                state.downX,
                state.downY,
                state.downX + dp(touchBias.xDp),
                state.downY + dp(settings.touchYOffsetDp) + dp(touchBias.yDp),
                upX,
                upY,
                dp(settings.hitSlopDp),
                this);
        if (shadow != null && shouldApplyActiveSlideCorrection(state.keySlot, shadow)) {
            return new ResolvedTouchOutput(
                    shadow.target,
                    shadow.action,
                    fallbackAction,
                    shadow.target,
                    shadow.action,
                    shadow.score,
                    true);
        }
        return shadow == null
                ? new ResolvedTouchOutput(
                        state.keySlot,
                        fallbackAction,
                        fallbackAction,
                        null,
                        null,
                        0f,
                        false)
                : new ResolvedTouchOutput(
                        state.keySlot,
                        fallbackAction,
                        fallbackAction,
                        shadow.target,
                        shadow.action,
                        shadow.score,
                        false);
    }

    private boolean shouldApplyActiveSlideCorrection(
            KeySlot origin,
            DingulSlideIntentResolver.Result<KeySlot> shadow) {
        if (!touchBiasAutoCorrectionEnabled || redactTypingEventText
                || origin == null || shadow == null || shadow.target == null) {
            return false;
        }
        return currentTypingCorrectionStats().shouldApplyActiveSlide(
                codePoints(origin.key.label),
                codePoints(shadow.target.key.label),
                shadow.action,
                shadow.score,
                shadow.target == origin);
    }

    private void queueTouchOutput(
            TouchState state,
            ResolvedTouchOutput output,
            String value,
            float x,
            float y) {
        PendingTouchOutput pendingOutput = new PendingTouchOutput(
                state.sequence,
                output.keySlot,
                output.action,
                value,
                state.downX,
                state.downY,
                x,
                y,
                state.downTimeMs,
                output.fallbackAction,
                output.shadowKeySlot,
                output.shadowAction,
                output.shadowScore,
                output.shadowApplied);
        pendingTouchOutputs.add(pendingOutput);
        flushPendingTouchOutputs();
    }

    private void flushPendingTouchOutputs() {
        while (!pendingTouchOutputs.isEmpty()) {
            int nextIndex = nextPendingOutputIndex();
            PendingTouchOutput next = pendingTouchOutputs.get(nextIndex);
            long oldestActiveSequence = oldestActiveTouchSequence();
            if (oldestActiveSequence >= 0 && oldestActiveSequence < next.sequence) {
                return;
            }
            pendingTouchOutputs.remove(nextIndex);
            emitTouchOutput(next);
        }
    }

    private void emitTouchOutput(PendingTouchOutput output) {
        if (output == null) {
            return;
        }
        emitValue(output.value);
        logTypingProbeEmit(output);
        rememberTextTouch(output);
    }

    private int longPressDelayFor(GestureKey key) {
        if (oneFingerInitialHoldValue(key) != null) {
            return singleTapStartHoldMs;
        }
        if (isDeleteKey(key)) {
            return Math.max(120, Math.min(settings.repeatStartDelayMs, 170));
        }
        String repeatValue = longPressRepeatValue(key);
        if (usesSingleInputHoldCommit(key, repeatValue)) {
            return singleTapStartHoldMs;
        }
        return repeatValue == null
                ? ViewConfiguration.getLongPressTimeout()
                : settings.repeatStartDelayMs;
    }

    private boolean usesSingleInputHoldCommit(GestureKey key, String value) {
        return SingleTapCommitModePolicy.usesOneShotHoldCommit(
                singleTapCommitModeEnabled,
                settings.keyboardMode,
                activeLayoutIsDingul(),
                key,
                value);
    }

    private String oneFingerInitialHoldValue(KeySlot keySlot) {
        return keySlot == null ? null : oneFingerInitialHoldValue(keySlot.key, keySlot.dingulMainKey);
    }

    private String oneFingerInitialHoldValue(GestureKey key) {
        return oneFingerInitialHoldValue(key, false);
    }

    private String oneFingerInitialHoldValue(GestureKey key, boolean dingulMainKey) {
        if (!SingleTapCommitModePolicy.isInitialHoldKey(
                singleTapCommitModeEnabled,
                settings.keyboardMode,
                activeLayoutIsDingul(),
                key,
                dingulMainKey)) {
            return null;
        }
        return key.tap;
    }

    private boolean isSingleInputContinuationKey(KeySlot keySlot) {
        return SingleTapCommitModePolicy.isContinuationKey(
                singleTapCommitModeEnabled,
                settings.keyboardMode,
                activeLayoutIsDingul(),
                keySlot == null ? null : keySlot.key,
                keySlot != null && keySlot.dingulMainKey);
    }

    private void startOneFingerRepeatIfNeeded(TouchState state, KeySlot keySlot, String value) {
        if (state == null || keySlot == null) {
            return;
        }
        String repeatValue = repeatableValue(value);
        if (repeatValue == null) {
            return;
        }
        if (!KeyboardCommands.CMD_DELETE.equals(repeatValue)
                && !KeyboardCommands.CMD_SPACE.equals(repeatValue)) {
            return;
        }
        repeatController.start(
                state,
                repeatValue,
                settings.repeatStartDelayMs,
                settings.repeatIntervalMs,
                false);
    }

    private int nextPendingOutputIndex() {
        int nextIndex = 0;
        long nextSequence = pendingTouchOutputs.get(0).sequence;
        for (int i = 1; i < pendingTouchOutputs.size(); i++) {
            long sequence = pendingTouchOutputs.get(i).sequence;
            if (sequence < nextSequence) {
                nextSequence = sequence;
                nextIndex = i;
            }
        }
        return nextIndex;
    }

    private long oldestActiveTouchSequence() {
        long oldest = -1;
        for (TouchState state : activeTouches) {
            if (oldest < 0 || state.sequence < oldest) {
                oldest = state.sequence;
            }
        }
        return oldest;
    }

    private void emitValue(String value) {
        if (KeyboardCommands.CMD_NOOP.equals(value)) {
            return;
        }
        if (listener != null && value != null && !value.isEmpty()) {
            listener.accept(value);
            recordImmediateDeleteIfNeeded(value);
        }
    }

    private void feedbackForKey(GestureKey key, GestureAction action) {
        if (!differentiatedHapticEnabled) {
            feedback.tap();
            return;
        }
        String value = key.valueFor(action);
        if (KeyboardCommands.CMD_ENTER.equals(value)) {
            feedback.tapConfirm();
        } else if (KeyboardCommands.CMD_SHIFT_ONCE.equals(value)
                || KeyboardCommands.CMD_SHIFT_LOCK.equals(value)
                || KeyboardCommands.CMD_TOGGLE_LANGUAGE.equals(value)) {
            feedback.tapClick();
        } else if (KeyboardCommands.CMD_DELETE.equals(value)) {
            feedback.tapHeavy();
        } else {
            feedback.tap();
        }
    }

    KeyboardFeedback getFeedback() {
        return feedback;
    }

    private boolean adaptiveTouchLearningEnabled() {
        return touchBiasAutoCorrectionEnabled && settings.keyboardMode != KeyboardMode.ENGLISH;
    }

    private TypingEventJournal.CorrectionStats currentTypingCorrectionStats() {
        if (touchBiasStore != null) {
            typingCorrectionStats = touchBiasStore.loadTypingCorrectionStats();
        }
        return typingCorrectionStats;
    }

    private void rememberTextTouch(PendingTouchOutput output) {
        if (touchBiasStore == null) {
            return;
        }
        KeySlot keySlot = output == null ? null : output.keySlot;
        String value = output == null ? null : valueOrNull(output.value);
        if (keySlot == null || value == null) {
            return;
        }
        boolean textValue = !KeyboardCommands.isCommand(value);
        boolean dingulTypingKey = isDingulTypingKey(keySlot.key);
        boolean dingulCommandValue = isDingulVowelCommand(value);
        if (!textValue && !(dingulTypingKey && dingulCommandValue)) {
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        float offsetXDp = (output.x - keySlot.bounds.centerX()) / density;
        float offsetYDp = (output.y - keySlot.bounds.centerY()) / density;
        String keyCodePoints = dingulTypingKey ? codePoints(keySlot.key.label) : "";
        TouchSample sample = new TouchSample(
                value,
                keyCodePoints,
                offsetXDp,
                offsetYDp,
                output.action,
                System.currentTimeMillis());
        lastTextTouchSample = sample;
        rememberRecentTextTouchSample(sample);
        if (adaptiveTouchLearningEnabled()) {
            recordTypingJournalInput(output, keyCodePoints, value, density);
            if (textValue) {
                touchBias = touchBiasStore.recordTextInput(
                        redactTypingEventText ? "" : value,
                        output.action);
            }
            if (dingulTypingKey && !keyCodePoints.isEmpty()) {
                dingulTouchProfile = touchBiasStore.recordDingulTextInput(keyCodePoints, output.action);
            }
        }
    }

    private void recordTypingJournalInput(
            PendingTouchOutput output,
            String keyCodePoints,
            String value,
            float density) {
        if (output == null) {
            return;
        }
        String eventId = "t-" + System.currentTimeMillis() + "-" + output.sequence;
        String journalKeyCodePoints = redactTypingEventText ? "" : keyCodePoints;
        String journalValueCodePoints = redactTypingEventText ? "" : codePoints(value);
        String shadowKeyCodePoints = "";
        if (!redactTypingEventText && output.shadowKeySlot != null) {
            shadowKeyCodePoints = codePoints(output.shadowKeySlot.key.label);
        }
        touchBiasStore.recordTypingJournalInput(new TypingEventJournal.Input(
                eventId,
                System.currentTimeMillis(),
                settings.keyboardMode,
                journalKeyCodePoints,
                journalValueCodePoints,
                output.action,
                output.fallbackAction,
                output.downX / density,
                output.downY / density,
                output.x / density,
                output.y / density,
                Math.max(0L, SystemClock.uptimeMillis() - output.downTimeMs),
                Math.round(gestureThresholdPxFor(output.keySlot.key, output.action) / density),
                settings.hitSlopDp,
                settings.keyGapDp,
                settings.touchYOffsetDp,
                touchBias.xDp,
                touchBias.yDp,
                shadowKeyCodePoints,
                output.shadowAction,
                output.shadowScore,
                output.shadowApplied));
    }

    private void recordImmediateDeleteIfNeeded(String value) {
        if (touchBiasStore == null) {
            return;
        }
        if (!KeyboardCommands.CMD_DELETE.equals(value) || recentTextTouchSamples.isEmpty()) {
            if (!KeyboardCommands.isCommand(value)) {
                return;
            }
            if (!KeyboardCommands.CMD_DELETE.equals(value)) {
                lastTextTouchSample = null;
                recentTextTouchSamples.clear();
            } else if (adaptiveTouchLearningEnabled()) {
                touchBiasStore.recordTypingJournalDelete(System.currentTimeMillis());
            }
            return;
        }

        TouchSample deletedSample = popRecentTextTouchSample();
        lastTextTouchSample = recentTextTouchSamples.isEmpty()
                ? null
                : recentTextTouchSamples.get(recentTextTouchSamples.size() - 1);
        if (adaptiveTouchLearningEnabled()) {
            touchBiasStore.recordTypingJournalDelete(System.currentTimeMillis());
        }
        if (deletedSample != null && System.currentTimeMillis() - deletedSample.timeMs <= DELETE_CORRECTION_WINDOW_MS) {
            if (adaptiveTouchLearningEnabled()) {
                if (!KeyboardCommands.isCommand(deletedSample.value)) {
                    touchBias = touchBiasStore.recordImmediateDelete(
                            deletedSample.offsetXDp,
                            deletedSample.offsetYDp,
                            deletedSample.action,
                            redactTypingEventText ? "" : deletedSample.value);
                }
                if (!deletedSample.keyCodePoints.isEmpty()) {
                    dingulTouchProfile = touchBiasStore.recordDingulCorrection(
                            deletedSample.keyCodePoints,
                            deletedSample.action,
                            deletedSample.offsetXDp,
                            deletedSample.offsetYDp);
                }
            }
        }
    }

    private void rememberRecentTextTouchSample(TouchSample sample) {
        if (sample == null) {
            return;
        }
        recentTextTouchSamples.add(sample);
        while (recentTextTouchSamples.size() > MAX_RECENT_TEXT_TOUCH_SAMPLES) {
            recentTextTouchSamples.remove(0);
        }
    }

    private TouchSample popRecentTextTouchSample() {
        if (recentTextTouchSamples.isEmpty()) {
            return null;
        }
        return recentTextTouchSamples.remove(recentTextTouchSamples.size() - 1);
    }

    private String valueOrNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    private void clearTouchState() {
        clearXrGesture();
        boolean hasDirtyBounds = collectActiveTouchBounds(touchDirtyScratch);
        for (TouchState state : new ArrayList<>(activeTouches)) {
            cancelLongPressTimer(state);
            cancelSingleInputHoldCommit(state);
            cancelSingleInputCandidateSelection(state);
        }
        activeTouches.clear();
        oneFingerPointerOwnership.reset();
        pendingTouchOutputs.clear();
        recentTextTouchSamples.clear();
        lastTextTouchSample = null;
        releasedPreviewBubbles.clear();
        previewGestureGeneration++;
        previewPointerId = -1;
        repeatController.stop();
        hidePreviewPopup();
        invalidateTouchBounds(touchDirtyScratch, hasDirtyBounds);
    }

    private void removeTouchState(int pointerId) {
        TouchState state = findTouchState(pointerId);
        if (state != null) {
            removeTouchState(state, false);
        }
    }

    private void removeTouchState(TouchState state, boolean stopRepeat) {
        touchDirtyScratch.setEmpty();
        boolean hasDirtyBounds = unionTouchStateBounds(touchDirtyScratch, state, false);
        cancelLongPressTimer(state);
        cancelSingleInputHoldCommit(state);
        cancelSingleInputCandidateSelection(state);
        activeTouches.remove(state);
        oneFingerPointerOwnership.releaseOwner(state.pointerId);
        enqueuePreviewBubble(state);
        if (state.pointerId == previewPointerId) {
            previewPointerId = -1;
        }
        if (stopRepeat) {
            repeatController.stop(state);
        }
        updatePreviewPopup();
        invalidateTouchBounds(touchDirtyScratch, hasDirtyBounds);
    }

    private void invalidateTouchState(TouchState state) {
        touchDirtyScratch.setEmpty();
        boolean hasDirtyBounds = unionTouchStateBounds(touchDirtyScratch, state, false);
        invalidateTouchBounds(touchDirtyScratch, hasDirtyBounds);
    }

    private boolean collectActiveTouchBounds(RectF output) {
        output.setEmpty();
        return collectActiveTouchBounds(output, false);
    }

    private boolean collectActiveTouchBounds(RectF output, boolean hasDirtyBounds) {
        boolean result = hasDirtyBounds;
        for (TouchState state : activeTouches) {
            result = unionTouchStateBounds(output, state, result);
        }
        return result;
    }

    private boolean unionTouchStateBounds(RectF output, TouchState state, boolean hasDirtyBounds) {
        if (state == null) {
            return hasDirtyBounds;
        }
        boolean result = unionKeySlotBounds(output, state.keySlot, hasDirtyBounds);
        result = unionKeySlotBounds(output, state.oneFinger.targetSlot, result);
        return unionKeySlotBounds(output, state.oneFinger.candidateSlot, result);
    }

    private boolean unionKeySlotBounds(RectF output, KeySlot keySlot, boolean hasDirtyBounds) {
        if (keySlot == null) {
            return hasDirtyBounds;
        }
        if (!hasDirtyBounds) {
            output.set(keySlot.visualBounds());
            return true;
        }
        output.union(keySlot.visualBounds());
        return true;
    }

    private void invalidateTouchBounds(RectF bounds, boolean hasDirtyBounds) {
        if (!hasDirtyBounds) {
            return;
        }
        float pad = renderDp(Math.max(8, settings.keyDepthDp + 6));
        int left = Math.max(0, (int) Math.floor(bounds.left - pad));
        int top = Math.max(0, (int) Math.floor(bounds.top - pad));
        int right = Math.min(getWidth(), (int) Math.ceil(bounds.right + pad));
        int bottom = Math.min(getHeight(), (int) Math.ceil(bounds.bottom + pad));
        invalidate(left, top, Math.max(left + 1, right), Math.max(top + 1, bottom));
    }

    private TouchState findTouchState(int pointerId) {
        for (TouchState state : activeTouches) {
            if (state.pointerId == pointerId) {
                return state;
            }
        }
        return null;
    }

    private TouchState primaryTouch() {
        if (previewPointerId == -1) {
            return null;
        }
        return findTouchState(previewPointerId);
    }

    private boolean isActiveKey(KeySlot keySlot) {
        return touchForKeySlot(keySlot) != null;
    }

    private TouchState touchForKeySlot(KeySlot keySlot) {
        for (TouchState state : activeTouches) {
            if (state.oneFinger.active()) {
                if (state.oneFinger.keySelected() && state.oneFinger.targetSlot == keySlot) {
                    return state;
                }
                continue;
            }
            if (state.keySlot == keySlot) {
                return state;
            }
        }
        return null;
    }

    private void cancelLongPressTimer(TouchState state) {
        if (state != null && state.longPressRunnable != null) {
            removeCallbacks(state.longPressRunnable);
            state.longPressRunnable = null;
        }
    }

    private void cancelSingleInputHoldCommit(TouchState state) {
        if (state != null && state.singleInputHoldCommitRunnable != null) {
            removeCallbacks(state.singleInputHoldCommitRunnable);
            state.singleInputHoldCommitRunnable = null;
        }
        if (state != null) {
            state.oneFinger.holdCommitSlot = null;
            state.oneFinger.clearPending(OneFingerInputSession.PendingPhase.ACTION_COMMIT);
        }
    }

    private void initPaints() {
        keyPaint.setStyle(Paint.Style.FILL);

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(dp(1));

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(sp(17));
        textPaint.setFakeBoldText(false);

        hintPaint.setTextAlign(Paint.Align.CENTER);
        hintPaint.setTextSize(sp(10));

        iconPaint.setStrokeCap(Paint.Cap.ROUND);
        iconPaint.setStrokeJoin(Paint.Join.ROUND);

        depthPaint.setStyle(Paint.Style.FILL);

        overlayPaint.setStyle(Paint.Style.FILL);

        overlayTextPaint.setTextAlign(Paint.Align.CENTER);
        overlayTextPaint.setTextSize(sp(16));
        overlayTextPaint.setFakeBoldText(false);
        applyTypeface();
    }

    private void applyTypeface() {
        if (textPaint == null) {
            return;
        }
        Typeface primaryTypeface = KeyboardTypefaceCatalog.typefaceFor(
                getContext(),
                settings.fontFamily,
                settings.primaryTextBold,
                settings.primaryTextItalic);
        Typeface secondaryTypeface = KeyboardTypefaceCatalog.typefaceFor(
                getContext(),
                settings.fontFamily,
                settings.secondaryTextBold,
                settings.secondaryTextItalic);
        textPaint.setTypeface(primaryTypeface);
        hintPaint.setTypeface(secondaryTypeface);
        overlayTextPaint.setTypeface(primaryTypeface);
        textPaint.setFakeBoldText(settings.primaryTextBold);
        hintPaint.setFakeBoldText(true);
        overlayTextPaint.setFakeBoldText(settings.primaryTextBold);
        textPaint.setTextSkewX(settings.primaryTextItalic ? -0.22f : 0f);
        hintPaint.setTextSkewX(settings.secondaryTextItalic ? -0.22f : 0f);
        overlayTextPaint.setTextSkewX(settings.primaryTextItalic ? -0.22f : 0f);
    }

    private void layoutKeys(int width, int height) {
        if (width <= 1 || height <= 1) {
            return;
        }
        if (rows.isEmpty()) {
            rows = KeyboardLayoutFactory.build(settings, keyboardSurface, effectiveLayoutProfiles());
        }
        if (rows.isEmpty()) {
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        List<KeyboardLayoutCalculator.Slot> slots = KeyboardLayoutCalculator.layout(
                rows,
                settings,
                ergonomicsOptions,
                width,
                Math.max(1, height),
                density);
        if (slots.isEmpty()) {
            return;
        }
        accessibilityNodeProvider.resetVirtualFocus();
        clearXrGesture();
        keySlots.clear();
        for (KeyboardLayoutCalculator.Slot slot : slots) {
            keySlots.add(new KeySlot(
                    slot.key,
                    new RectF(slot.left, slot.top, slot.right, slot.bottom),
                    new RectF(slot.hitLeft, slot.hitTop, slot.hitRight, slot.hitBottom),
                    slot.gestureOriginX,
                    slot.gestureOriginY,
                    ergonomicsOptions.ergonomicHitboxEnabled,
                    slot.primaryBottomControl,
                    slot.compactSpecialColumn,
                    slot.edgeRailDirection,
                    KeyboardShapeMetrics.visualGapPx(
                            settings.keyGapDp,
                            slot.right - slot.left,
                            slot.bottom - slot.top),
                    slot.bottomSpaceDirection,
                    slot.dingulMainKey));
        }
        updateAccessibilitySummary();
        sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
        scheduleTypingProbePlanLog();
    }

    private void updateAccessibilitySummary() {
        setContentDescription(KeyboardAccessibilitySummary.describe(
                getContext(),
                settings,
                keyboardSurface,
                keySlots.size(),
                debugKeyBoundsOverlayEnabled));
    }

    @Override
    public List<KeySlot> accessibilityKeySlots() {
        return keySlots;
    }

    @Override
    public KeyboardSettings accessibilitySettings() {
        return settings;
    }

    @Override
    public KeyboardSurface accessibilityKeyboardSurface() {
        return keyboardSurface;
    }

    @Override
    public boolean accessibilityDebugKeyBoundsOverlayEnabled() {
        return debugKeyBoundsOverlayEnabled;
    }

    @Override
    public boolean performHostAccessibilityClick() {
        return performClick();
    }

    @Override
    public boolean performKeyAccessibilityClick(int virtualViewId, GestureKey key) {
        return performKeyAccessibilityClick(key);
    }

    @Override
    public boolean performKeyAccessibilityGesture(
            int virtualViewId,
            GestureKey key,
            GestureAction action) {
        if (key == null || action == null || action == GestureAction.TAP) {
            return false;
        }
        String value = key.mappedValueFor(action);
        if (value == null || value.isEmpty() || KeyboardCommands.CMD_NOOP.equals(value)) {
            return false;
        }
        if (action == GestureAction.LONG_PRESS) {
            feedback.longPress();
        } else {
            feedback.slideLock();
        }
        emitValue(value);
        return true;
    }

    private boolean performKeyAccessibilityClick(GestureKey key) {
        if (key == null) {
            return false;
        }
        String value = key.valueFor(GestureAction.TAP);
        if (value == null || value.isEmpty() || KeyboardCommands.CMD_NOOP.equals(value)) {
            return false;
        }
        feedbackForKey(key, GestureAction.TAP);
        emitValue(value);
        return true;
    }

    private void scheduleTypingProbePlanLog() {
        typingProbeLoggingEnabled = isDebuggableBuild()
                && Log.isLoggable(TYPING_PROBE_TAG, Log.DEBUG)
                && activeLayoutIsDingul();
        if (!typingProbeLoggingEnabled) {
            return;
        }
        post(this::logTypingProbePlan);
    }

    private void logTypingProbePlan() {
        if (!shouldLogTypingProbe() || keySlots.isEmpty()) {
            return;
        }
        int[] location = new int[2];
        getLocationOnScreen(location);
        int sequence = 0;
        for (KeySlot slot : keySlots) {
            if (!isTypingProbeKey(slot.key)) {
                continue;
            }
            for (GestureAction action : TYPING_PROBE_ACTIONS) {
                String value = slot.key.mappedValueFor(action);
                if (value == null || KeyboardCommands.CMD_NOOP.equals(value)) {
                    continue;
                }
                TypingProbeTouch touch = typingProbeTouch(slot, action);
                Log.i(TYPING_PROBE_TAG, String.format(
                        Locale.US,
                        "PLAN\tseq=%d\tkeyCp=%s\taction=%s\tvalueCp=%s\tdown=%d,%d\tup=%d,%d\trange=%d,%d,%d,%d",
                        sequence++,
                        codePoints(slot.key.label),
                        action.name(),
                        codePoints(value),
                        Math.round(location[0] + touch.downX),
                        Math.round(location[1] + touch.downY),
                        Math.round(location[0] + touch.upX),
                        Math.round(location[1] + touch.upY),
                        Math.round(location[0] + touch.range.left),
                        Math.round(location[1] + touch.range.top),
                        Math.round(location[0] + touch.range.right),
                        Math.round(location[1] + touch.range.bottom)));
            }
        }
    }

    private void logTypingProbeEmit(PendingTouchOutput output) {
        if (!shouldLogTypingProbe() || output == null || output.keySlot == null) {
            return;
        }
        int[] location = new int[2];
        getLocationOnScreen(location);
        Log.i(TYPING_PROBE_TAG, String.format(
                Locale.US,
                "EMIT\tkeyCp=%s\taction=%s\tvalueCp=%s\tup=%d,%d",
                codePoints(output.keySlot.key.label),
                output.action.name(),
                codePoints(output.value),
                Math.round(location[0] + output.x),
                Math.round(location[1] + output.y)));
    }

    private boolean shouldLogTypingProbe() {
        return typingProbeLoggingEnabled;
    }

    private void logOneFingerProbe(String eventName, KeySlot keySlot, String detail, float x, float y) {
        if (!isDebuggableBuild() || !Log.isLoggable(ONE_FINGER_PROBE_TAG, Log.DEBUG)) {
            return;
        }
        Log.i(ONE_FINGER_PROBE_TAG, String.format(
                Locale.US,
                "%s\tkeyCp=%s\t%s\tx=%.1f\ty=%.1f",
                eventName,
                keySlot == null ? "-" : codePoints(keySlot.key.label),
                detail == null ? "-" : detail,
                x,
                y));
    }

    private boolean isDebuggableBuild() {
        return getContext() != null
                && (getContext().getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
    }

    private boolean isTypingProbeKey(GestureKey key) {
        if (key == null) {
            return false;
        }
        String keyCodePoints = codePoints(key.label);
        return "3131".equals(keyCodePoints)
                || "3145".equals(keyCodePoints)
                || "3163+2E".equals(keyCodePoints)
                || "3161+3150".equals(keyCodePoints);
    }

    private TypingProbeTouch typingProbeTouch(KeySlot slot, GestureAction action) {
        RectF hitBounds = slot.hitBounds();
        float biasX = dp(touchBias.xDp);
        float biasY = dp(settings.touchYOffsetDp) + dp(touchBias.yDp);
        RectF rawRange = new RectF(
                hitBounds.left - biasX,
                hitBounds.top - biasY,
                hitBounds.right - biasX,
                hitBounds.bottom - biasY);
        float downX = rawRange.centerX();
        float downY = rawRange.centerY();
        float upX = downX;
        float upY = downY;
        if (action != GestureAction.TAP) {
            float distance = Math.max(dp(18), gestureThresholdPxFor(slot.key, action) * 1.35f);
            switch (action) {
                case UP:
                    upY -= distance;
                    break;
                case DOWN:
                    upY += distance;
                    break;
                case LEFT:
                    upX -= distance;
                    break;
                case RIGHT:
                    upX += distance;
                    break;
                default:
                    break;
            }
        }
        return new TypingProbeTouch(downX, downY, upX, upY, rawRange);
    }

    private String codePoints(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < value.length(); ) {
            int codePoint = value.codePointAt(i);
            if (builder.length() > 0) {
                builder.append('+');
            }
            builder.append(Integer.toHexString(codePoint).toUpperCase(Locale.US));
            i += Character.charCount(codePoint);
        }
        return builder.toString();
    }

    private void updateSystemGestureExclusion(int width, int height) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || width <= 0 || height <= 0) {
            return;
        }
        // Edge swipes belong to Android navigation. Keys still receive taps and gestures that
        // begin outside the system edge band, but the IME never opts out of Back navigation.
        setSystemGestureExclusionRects(Collections.emptyList());
    }

    private void clearRenderShaderCache() {
        panelGradientShader = null;
        panelMetallicShader = null;
        panelGlassShader = null;
        for (KeySlot slot : keySlots) {
            slot.idleFaceShader = null;
            slot.acrylicSurfaceShader = null;
        }
    }

    private void drawKey(Canvas canvas, KeySlot keySlot) {
        GestureKey key = keySlot.key;
        TouchState touchState = touchForKeySlot(keySlot);
        boolean active = touchState != null;
        float pressProgress = keyPressProgress(touchState);
        boolean shiftOnceActive = isShiftKey(key) && englishShiftActive && !englishCapsLocked;
        boolean shiftLockedActive = isShiftKey(key) && englishCapsLocked;
        boolean remoteModifierPending = isRemoteMetaPending(key);
        boolean remoteModifierLocked = isRemoteMetaLocked(key);
        boolean englishLetterKey = isEnglishLetterKey(key);
        RectF visualBounds = keySlot.visualBounds();
        boolean extremeFloating = usesExtremeFloatingOverlay();
        RectF faceBounds = extremeFloating
                ? extremeFloatingFaceBounds(keySlot, visualBounds, extremeFloatingFaceScratch)
                : visualBounds;
        RectF surfaceBounds = keySurfaceBounds(faceBounds, pressProgress, keySurfaceScratch);
        drawKeyDepth(canvas, keySlot, faceBounds, pressProgress);
        int faceColor = active || shiftOnceActive || remoteModifierPending
                ? settings.keyPressedColor
                : baseColorForKey(keySlot);
        drawKeyFace(canvas, keySlot, surfaceBounds, faceColor, pressProgress);
        drawBorderShape(canvas, surfaceBounds, key);
        drawHitSlopResolveCue(canvas, touchState, surfaceBounds);

        float centerX = surfaceBounds.centerX();
        int icon = iconFor(key);
        KeyDisplayOverride displayOverride = KeyDisplayOverrideResolver.resolve(settings, key);
        if (displayOverride != null) {
            drawDisplayOverride(canvas, displayOverride, key, surfaceBounds, englishLetterKey);
        } else if (icon == KeyIcon.NONE) {
            String label = displayLabelForKey(key);
            textPaint.setColor(KeyboardKeyVisualClassifier.textColorFor(settings, key));
            String paintLabel = textPresentation(label);
            boolean compactMainLabel = keySlot.compactSpecialColumn && !isFullSizeDingulSpecialLabel(key);
            textPaint.setTextSize(textSizeFor(paintLabel, surfaceBounds, compactMainLabel));
            float labelCenterY = englishLetterKey
                    ? englishMainLegendCenterY(surfaceBounds, key)
                    : surfaceBounds.centerY();
            float centerY = labelCenterY - textCenterOffset(textPaint);
            canvas.drawText(paintLabel, centerX, centerY, textPaint);
        } else {
            RectF iconBounds = iconSurfaceBoundsForKey(key, surfaceBounds);
            drawKeyIcon(canvas, key, icon, iconBounds, active);
        }
        if (remoteModifierPending && !remoteModifierLocked) {
            drawModifierStateIndicator(canvas, surfaceBounds, true);
        } else if (shiftLockedActive || remoteModifierLocked) {
            drawModifierStateIndicator(canvas, surfaceBounds, false);
        }

        if (shouldShowSlideHints()
                && !extremeFloating
                && (displayOverride == null || settings.remoteModeEnabled)
                && !drawsCustomModifierGlyph(key, icon)
                && shouldDrawSlideHintsForKey(key, icon)) {
            float hintTextSize = (englishLetterKey
                    ? renderSp(8.4f)
                    : (keySlot.compactSpecialColumn ? renderSp(7) : renderSp(8.5f))) * secondaryTextScale();
            float horizontalHintInset = keySlot.compactSpecialColumn
                    ? surfaceBounds.width() * 0.23f
                    : renderDp(19);
            boolean numberRowKey = isAdditionalNumberRowKey(key);
            float topHintInset = topHintInset(surfaceBounds, keySlot, englishLetterKey, numberRowKey);
            float bottomHintInset = bottomHintInset(surfaceBounds, englishLetterKey, numberRowKey);
            if (isSpaceKey(key)) {
                drawSpaceCursorHints(canvas, keySlot, key, surfaceBounds, hintTextSize);
            } else if (englishLetterKey) {
                drawEnglishSlideHints(canvas, keySlot, key, surfaceBounds, hintTextSize, bottomHintInset);
            } else {
                String topHint = settings.remoteModeEnabled && key.longPress != null
                        ? key.longPress
                        : key.upSlide;
                if (numberRowKey) {
                    drawNumberRowSlideHints(
                            canvas,
                            keySlot,
                            key,
                            surfaceBounds,
                            hintTextSize,
                            topHint,
                            bottomHintInset);
                    return;
                }
                drawHint(canvas, key, topHint, centerX, surfaceBounds.top + topHintInset,
                        hintTextSize, selectedHintScale(keySlot, GestureAction.UP));
                drawHint(canvas, key, key.downSlide, centerX, surfaceBounds.bottom - bottomHintInset,
                        hintTextSize, selectedHintScale(keySlot, GestureAction.DOWN));
                drawHint(canvas, key, key.leftSlide, surfaceBounds.left + horizontalHintInset,
                        surfaceBounds.centerY() - textCenterOffset(hintPaint),
                        hintTextSize, selectedHintScale(keySlot, GestureAction.LEFT));
                drawHint(canvas, key, key.rightSlide, surfaceBounds.right - horizontalHintInset,
                        surfaceBounds.centerY() - textCenterOffset(hintPaint),
                        hintTextSize, selectedHintScale(keySlot, GestureAction.RIGHT));
            }
        }
        drawLongPressPulse(canvas, touchState, surfaceBounds);
    }

    private void drawSpaceCursorHints(
            Canvas canvas,
            KeySlot keySlot,
            GestureKey key,
            RectF surfaceBounds,
            float hintTextSize) {
        float y = surfaceBounds.centerY();
        float inset = Math.min(renderDp(28), surfaceBounds.width() * 0.10f);
        if (settings.remoteModeEnabled) {
            drawHint(canvas, key, key.upSlide, surfaceBounds.centerX(),
                    surfaceBounds.top + topHintInset(surfaceBounds, null, false, false),
                    hintTextSize, selectedHintScale(keySlot, GestureAction.UP));
            drawHint(canvas, key, key.downSlide, surfaceBounds.centerX(),
                    surfaceBounds.bottom - bottomHintInset(surfaceBounds, false, false),
                    hintTextSize, selectedHintScale(keySlot, GestureAction.DOWN));
        }
        drawHint(canvas, key, key.leftSlide, surfaceBounds.left + inset, y,
                hintTextSize, selectedHintScale(keySlot, GestureAction.LEFT));
        drawHint(canvas, key, key.rightSlide, surfaceBounds.right - inset, y,
                hintTextSize, selectedHintScale(keySlot, GestureAction.RIGHT));
    }

    private float englishMainLegendCenterY(RectF surfaceBounds, GestureKey key) {
        float ratio = settings.remoteModeEnabled && KeyboardCommands.isRemoteCommand(key.upSlide)
                ? 0.34f
                : 0.36f;
        return surfaceBounds.top + surfaceBounds.height() * ratio;
    }

    private RectF iconSurfaceBoundsForKey(GestureKey key, RectF surfaceBounds) {
        if (!settings.remoteModeEnabled || !isSpaceKey(key)) {
            return surfaceBounds;
        }
        iconSurfaceScratch.set(surfaceBounds);
        iconSurfaceScratch.offset(0, -Math.min(renderDp(5), surfaceBounds.height() * 0.08f));
        return iconSurfaceScratch;
    }

    private void drawNumberRowSlideHints(
            Canvas canvas,
            KeySlot keySlot,
            GestureKey key,
            RectF surfaceBounds,
            float hintTextSize,
            String topHint,
            float bottomHintInset) {
        drawHint(canvas, key, topHint, surfaceBounds.centerX(), remoteTopHintY(surfaceBounds),
                hintTextSize, selectedHintScale(keySlot, GestureAction.UP));
        drawHint(canvas, key, key.downSlide, surfaceBounds.centerX(), surfaceBounds.bottom - bottomHintInset,
                hintTextSize, selectedHintScale(keySlot, GestureAction.DOWN));
        float y = surfaceBounds.bottom - bottomHintInset;
        drawHint(canvas, key, key.leftSlide, surfaceBounds.left + surfaceBounds.width() * 0.32f, y,
                hintTextSize, selectedHintScale(keySlot, GestureAction.LEFT));
        drawHint(canvas, key, key.rightSlide, surfaceBounds.right - surfaceBounds.width() * 0.32f, y,
                hintTextSize, selectedHintScale(keySlot, GestureAction.RIGHT));
    }

    private void drawDotLegend(Canvas canvas, GestureKey key, RectF surfaceBounds, boolean englishLetterKey) {
        textPaint.setColor(KeyboardKeyVisualClassifier.textColorFor(settings, key));
        if (isDingulPunctuationDotGlyph(key)) {
            drawTwoDotLegend(canvas, surfaceBounds, textPaint.getColor());
            return;
        }
        float radius = dotRadiusFor(surfaceBounds);
        canvas.drawCircle(surfaceBounds.centerX(), surfaceBounds.centerY(), radius, textPaint);
    }

    private boolean isDingulPunctuationDotGlyph(GestureKey key) {
        return activeHangulDingul()
                && key != null
                && (".".equals(key.label) || "/".equals(key.label)
                || ".".equals(key.tap) || "/".equals(key.tap));
    }

    private void drawTwoDotLegend(Canvas canvas, RectF bounds, int color) {
        textPaint.setColor(color);
        float radius = dotRadiusFor(bounds);
        float gap = DecorativeGlyphCatalog.twoDotCenterGap(radius, renderDp(5.4f));
        float cx = bounds.centerX();
        float cy = bounds.centerY();
        canvas.drawCircle(cx - gap / 2f, cy, radius, textPaint);
        canvas.drawCircle(cx + gap / 2f, cy, radius, textPaint);
    }

    private void drawDisplayOverride(
            Canvas canvas,
            KeyDisplayOverride override,
            GestureKey key,
            RectF surfaceBounds,
            boolean englishLetterKey) {
        if (override.isText()) {
            drawTextDisplayOverride(canvas, override, key, surfaceBounds);
            return;
        }
        if (ModifierIconCatalog.GLYPH_DOT.equals(override.value)) {
            drawDotLegend(canvas, key, surfaceBounds, englishLetterKey);
            return;
        }
        if (ModifierIconCatalog.GLYPH_ESC.equals(override.value)) {
            drawEscDisplayOverride(canvas, key, surfaceBounds);
            return;
        }
        int color = KeyboardKeyVisualClassifier.textColorFor(settings, key);
        if (drawBuiltInPointGlyph(canvas, override.value, surfaceBounds, color)) {
            return;
        }
        if (drawBuiltInKeyboardGlyph(canvas, override.value, surfaceBounds, color)) {
            return;
        }
        if (drawBuiltInGmkStyleGlyph(canvas, override.value, surfaceBounds, color)) {
            return;
        }
        if (drawBuiltInFontGlyph(canvas, override.value, surfaceBounds, color)) {
            return;
        }
        if (drawBuiltInImageMaskGlyph(canvas, override.value, surfaceBounds, color)) {
            return;
        }
        textPaint.setColor(KeyboardKeyVisualClassifier.textColorFor(settings, key));
        textPaint.setTextSize(textSizeFor(override.value, surfaceBounds, false));
        float centerY = surfaceBounds.centerY() - textCenterOffset(textPaint);
        canvas.drawText(override.value, surfaceBounds.centerX(), centerY, textPaint);
    }

    private boolean drawBuiltInPointGlyph(Canvas canvas, String glyphId, RectF bounds, int color) {
        if (!DecorativeGlyphCatalog.isBuiltInPointGlyph(glyphId)) {
            return false;
        }
        float radius = dotRadiusFor(bounds);
        float stroke = Math.max(renderDp(1.4f), dotsLineWeightFor(bounds) * 0.78f);
        float cx = bounds.centerX();
        float cy = bounds.centerY();
        modifierIconPaint.reset();
        modifierIconPaint.setAntiAlias(true);
        modifierIconPaint.setColor(color);
        modifierIconPaint.setStrokeWidth(stroke);
        modifierIconPaint.setStrokeCap(Paint.Cap.ROUND);
        modifierIconPaint.setStrokeJoin(Paint.Join.ROUND);
        modifierIconPaint.setStyle(Paint.Style.STROKE);
        if (DecorativeGlyphCatalog.GLYPH_RING.equals(glyphId)) {
            canvas.drawCircle(cx, cy, radius * 1.45f, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_DIAMOND.equals(glyphId)) {
            modifierIconPaint.setStyle(Paint.Style.FILL);
            Path path = resetIconPath();
            float size = radius * 2.45f;
            path.moveTo(cx, cy - size);
            path.lineTo(cx + size, cy);
            path.lineTo(cx, cy + size);
            path.lineTo(cx - size, cy);
            path.close();
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_SQUARE.equals(glyphId)) {
            modifierIconPaint.setStyle(Paint.Style.FILL);
            float size = radius * 2.15f;
            canvas.drawRoundRect(
                    cx - size,
                    cy - size,
                    cx + size,
                    cy + size,
                    radius * 0.42f,
                    radius * 0.42f,
                    modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_PLUS.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 2f, cy, cx + radius * 2f, cy);
            drawPointLine(canvas, cx, cy - radius * 2f, cx, cy + radius * 2f);
        } else if (DecorativeGlyphCatalog.GLYPH_CROSS.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 1.45f, cy - radius * 1.45f,
                    cx + radius * 1.45f, cy + radius * 1.45f);
            drawPointLine(canvas, cx + radius * 1.45f, cy - radius * 1.45f,
                    cx - radius * 1.45f, cy + radius * 1.45f);
        } else if (DecorativeGlyphCatalog.GLYPH_STAR.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 2.1f, cy, cx + radius * 2.1f, cy);
            drawPointLine(canvas, cx, cy - radius * 2.1f, cx, cy + radius * 2.1f);
            drawPointLine(canvas, cx - radius * 1.5f, cy - radius * 1.5f,
                    cx + radius * 1.5f, cy + radius * 1.5f);
            drawPointLine(canvas, cx + radius * 1.5f, cy - radius * 1.5f,
                    cx - radius * 1.5f, cy + radius * 1.5f);
        } else if (DecorativeGlyphCatalog.GLYPH_SPARK.equals(glyphId)) {
            drawPointLine(canvas, cx, cy - radius * 2.5f, cx, cy + radius * 2.5f);
            drawPointLine(canvas, cx - radius * 1.7f, cy, cx + radius * 1.7f, cy);
        } else if (DecorativeGlyphCatalog.GLYPH_CHEVRON_UP.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx - radius * 2.1f, cy + radius * 1.15f);
            path.lineTo(cx, cy - radius * 1.35f);
            path.lineTo(cx + radius * 2.1f, cy + radius * 1.15f);
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_CHEVRON_LEFT.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx + radius * 1.35f, cy - radius * 2.1f);
            path.lineTo(cx - radius * 1.15f, cy);
            path.lineTo(cx + radius * 1.35f, cy + radius * 2.1f);
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_CHEVRON_RIGHT.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx - radius * 1.35f, cy - radius * 2.1f);
            path.lineTo(cx + radius * 1.15f, cy);
            path.lineTo(cx - radius * 1.35f, cy + radius * 2.1f);
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_SLASH_DOT.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 1.8f, cy + radius * 1.8f,
                    cx + radius * 1.8f, cy - radius * 1.8f);
            modifierIconPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx + radius * 2.35f, cy + radius * 1.85f, radius * 0.72f, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_ORBIT.equals(glyphId)) {
            decorativeGeometryScratch.set(
                    cx - radius * 2.55f,
                    cy - radius * 1.35f,
                    cx + radius * 2.55f,
                    cy + radius * 1.35f);
            canvas.drawOval(decorativeGeometryScratch, modifierIconPaint);
            modifierIconPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx + radius * 1.65f, cy - radius * 0.75f, radius * 0.75f, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GEAR_DOT.equals(glyphId)) {
            canvas.drawCircle(cx, cy, radius * 1.35f, modifierIconPaint);
            drawPointLine(canvas, cx - radius * 2.3f, cy, cx - radius * 1.75f, cy);
            drawPointLine(canvas, cx + radius * 1.75f, cy, cx + radius * 2.3f, cy);
            drawPointLine(canvas, cx, cy - radius * 2.3f, cx, cy - radius * 1.75f);
            drawPointLine(canvas, cx, cy + radius * 1.75f, cx, cy + radius * 2.3f);
            modifierIconPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx, cy, radius * 0.55f, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_BOOKMARK_DOT.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx - radius * 1.65f, cy - radius * 2.2f);
            path.lineTo(cx + radius * 1.65f, cy - radius * 2.2f);
            path.lineTo(cx + radius * 1.65f, cy + radius * 2.15f);
            path.lineTo(cx, cy + radius * 1.25f);
            path.lineTo(cx - radius * 1.65f, cy + radius * 2.15f);
            path.close();
            canvas.drawPath(path, modifierIconPaint);
            modifierIconPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx, cy - radius * 0.3f, radius * 0.48f, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_SPACE_DOTS.equals(glyphId)) {
            drawMonochromeSpaceDots(canvas, bounds, color);
        } else if (DecorativeGlyphCatalog.GLYPH_TWO_DOTS.equals(glyphId)) {
            drawTwoDotLegend(canvas, bounds, color);
        } else if (DecorativeGlyphCatalog.GLYPH_GRID_4.equals(glyphId)) {
            modifierIconPaint.setStyle(Paint.Style.FILL);
            float gap = radius * 1.45f;
            float small = radius * 0.78f;
            canvas.drawCircle(cx - gap, cy - gap, small, modifierIconPaint);
            canvas.drawCircle(cx + gap, cy - gap, small, modifierIconPaint);
            canvas.drawCircle(cx - gap, cy + gap, small, modifierIconPaint);
            canvas.drawCircle(cx + gap, cy + gap, small, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_TERMINAL.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx - radius * 2.3f, cy - radius * 1.25f);
            path.lineTo(cx - radius * 0.65f, cy);
            path.lineTo(cx - radius * 2.3f, cy + radius * 1.25f);
            canvas.drawPath(path, modifierIconPaint);
            drawPointLine(canvas, cx - radius * 0.1f, cy + radius * 1.45f,
                    cx + radius * 2.2f, cy + radius * 1.45f);
        } else if (DecorativeGlyphCatalog.GLYPH_CURSOR.equals(glyphId)) {
            drawPointLine(canvas, cx, cy - radius * 2.35f, cx, cy + radius * 2.35f);
            modifierIconPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx + radius * 1.45f, cy + radius * 1.75f, radius * 0.58f, modifierIconPaint);
        }
        return true;
    }

    private void drawPointLine(Canvas canvas, float startX, float startY, float stopX, float stopY) {
        modifierIconPaint.setStyle(Paint.Style.STROKE);
        canvas.drawLine(startX, startY, stopX, stopY, modifierIconPaint);
    }

    private void drawMonochromeSpaceDots(Canvas canvas, RectF bounds, int color) {
        modifierIconPaint.setStyle(Paint.Style.FILL);
        modifierIconPaint.setColor(color);
        float radius = dotRadiusFor(bounds);
        float gap = DecorativeGlyphCatalog.spaceDotGap(radius, renderDp(3.2f));
        float totalWidth = radius * 8f + gap * 3f;
        float start = bounds.centerX() - totalWidth / 2f + radius;
        float cy = bounds.centerY();
        for (int i = 0; i < 4; i++) {
            canvas.drawCircle(start + i * (radius * 2f + gap), cy, radius, modifierIconPaint);
        }
    }

    private boolean drawBuiltInKeyboardGlyph(Canvas canvas, String glyphId, RectF bounds, int color) {
        if (!DecorativeGlyphCatalog.isBuiltInKeyboardGlyph(glyphId)) {
            return false;
        }
        float radius = dotRadiusFor(bounds);
        float stroke = Math.max(renderDp(1.45f), dotsLineWeightFor(bounds) * 0.72f);
        float cx = bounds.centerX();
        float cy = bounds.centerY();
        modifierIconPaint.reset();
        modifierIconPaint.setAntiAlias(true);
        modifierIconPaint.setColor(color);
        modifierIconPaint.setStrokeWidth(stroke);
        modifierIconPaint.setStrokeCap(Paint.Cap.ROUND);
        modifierIconPaint.setStrokeJoin(Paint.Join.ROUND);
        modifierIconPaint.setStyle(Paint.Style.STROKE);
        if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_RETURN.equals(glyphId)) {
            drawPointLine(canvas, cx + radius * 2.4f, cy - radius * 2.2f,
                    cx + radius * 2.4f, cy + radius * 0.7f);
            drawPointLine(canvas, cx + radius * 2.4f, cy + radius * 0.7f,
                    cx - radius * 1.8f, cy + radius * 0.7f);
            Path path = resetIconPath();
            path.moveTo(cx - radius * 1.8f, cy + radius * 0.7f);
            path.lineTo(cx - radius * 0.45f, cy - radius * 0.6f);
            path.moveTo(cx - radius * 1.8f, cy + radius * 0.7f);
            path.lineTo(cx - radius * 0.45f, cy + radius * 2.0f);
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_TAB.equals(glyphId)) {
            drawPointLine(canvas, cx + radius * 2.4f, cy - radius * 2.2f,
                    cx + radius * 2.4f, cy + radius * 2.2f);
            drawPointLine(canvas, cx - radius * 2.4f, cy, cx + radius * 1.3f, cy);
            drawPointLine(canvas, cx + radius * 1.3f, cy,
                    cx + radius * 0.15f, cy - radius * 1.15f);
            drawPointLine(canvas, cx + radius * 1.3f, cy,
                    cx + radius * 0.15f, cy + radius * 1.15f);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_CAPSLOCK.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx - radius * 2.2f, cy + radius * 0.25f);
            path.lineTo(cx, cy - radius * 2.0f);
            path.lineTo(cx + radius * 2.2f, cy + radius * 0.25f);
            canvas.drawPath(path, modifierIconPaint);
            drawPointLine(canvas, cx - radius * 2.4f, cy + radius * 2.0f,
                    cx + radius * 2.4f, cy + radius * 2.0f);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_COMMAND.equals(glyphId)) {
            drawCommandGlyph(canvas, cx, cy, radius);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_OPTION.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 2.6f, cy - radius * 1.65f,
                    cx - radius * 1.05f, cy - radius * 1.65f);
            drawPointLine(canvas, cx - radius * 0.95f, cy - radius * 1.65f,
                    cx + radius * 1.25f, cy + radius * 1.65f);
            drawPointLine(canvas, cx + radius * 1.25f, cy + radius * 1.65f,
                    cx + radius * 2.6f, cy + radius * 1.65f);
            drawPointLine(canvas, cx + radius * 0.9f, cy - radius * 1.65f,
                    cx + radius * 2.6f, cy - radius * 1.65f);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_CONTROL.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx - radius * 2.35f, cy + radius * 0.75f);
            path.lineTo(cx, cy - radius * 1.75f);
            path.lineTo(cx + radius * 2.35f, cy + radius * 0.75f);
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_HIDE.equals(glyphId)) {
            drawKeyboardFrame(canvas, bounds, radius, false);
            Path path = resetIconPath();
            path.moveTo(cx - radius * 1.4f, cy + radius * 2.55f);
            path.lineTo(cx, cy + radius * 3.65f);
            path.lineTo(cx + radius * 1.4f, cy + radius * 2.55f);
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_FULL.equals(glyphId)) {
            drawKeyboardFrame(canvas, bounds, radius, true);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_KEYS.equals(glyphId)) {
            drawKeyboardKeys(canvas, cx, cy, radius);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_LANGUAGE.equals(glyphId)) {
            canvas.drawCircle(cx, cy, radius * 2.6f, modifierIconPaint);
            drawPointLine(canvas, cx - radius * 2.6f, cy, cx + radius * 2.6f, cy);
            drawPointLine(canvas, cx, cy - radius * 2.6f, cx, cy + radius * 2.6f);
            decorativeGeometryScratch.set(
                    cx - radius * 1.25f,
                    cy - radius * 2.6f,
                    cx + radius * 1.25f,
                    cy + radius * 2.6f);
            canvas.drawOval(decorativeGeometryScratch, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_ARROW_UP.equals(glyphId)) {
            drawKeyboardArrow(canvas, cx, cy, radius, GestureAction.UP, false);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_ARROW_DOWN.equals(glyphId)) {
            drawKeyboardArrow(canvas, cx, cy, radius, GestureAction.DOWN, false);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_ARROW_LEFT.equals(glyphId)) {
            drawKeyboardArrow(canvas, cx, cy, radius, GestureAction.LEFT, false);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_ARROW_RIGHT.equals(glyphId)) {
            drawKeyboardArrow(canvas, cx, cy, radius, GestureAction.RIGHT, false);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_DOUBLE_LEFT.equals(glyphId)) {
            drawKeyboardArrow(canvas, cx - radius * 0.9f, cy, radius, GestureAction.LEFT, true);
            drawKeyboardArrow(canvas, cx + radius * 1.25f, cy, radius, GestureAction.LEFT, true);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_DOUBLE_RIGHT.equals(glyphId)) {
            drawKeyboardArrow(canvas, cx - radius * 1.25f, cy, radius, GestureAction.RIGHT, true);
            drawKeyboardArrow(canvas, cx + radius * 0.9f, cy, radius, GestureAction.RIGHT, true);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_BACKSPACE.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx - radius * 2.8f, cy);
            path.lineTo(cx - radius * 1.25f, cy - radius * 1.6f);
            path.lineTo(cx + radius * 2.45f, cy - radius * 1.6f);
            path.lineTo(cx + radius * 2.45f, cy + radius * 1.6f);
            path.lineTo(cx - radius * 1.25f, cy + radius * 1.6f);
            path.close();
            canvas.drawPath(path, modifierIconPaint);
            drawPointLine(canvas, cx - radius * 0.4f, cy - radius * 0.75f,
                    cx + radius * 0.95f, cy + radius * 0.75f);
            drawPointLine(canvas, cx + radius * 0.95f, cy - radius * 0.75f,
                    cx - radius * 0.4f, cy + radius * 0.75f);
        } else if (DecorativeGlyphCatalog.GLYPH_KEYBOARD_SPACE.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 3.1f, cy - radius * 0.8f,
                    cx - radius * 3.1f, cy + radius * 0.95f);
            drawPointLine(canvas, cx - radius * 3.1f, cy + radius * 0.95f,
                    cx + radius * 3.1f, cy + radius * 0.95f);
            drawPointLine(canvas, cx + radius * 3.1f, cy + radius * 0.95f,
                    cx + radius * 3.1f, cy - radius * 0.8f);
        }
        return true;
    }

    private void drawCommandGlyph(Canvas canvas, float cx, float cy, float radius) {
        float loop = radius * 1.35f;
        float offset = radius * 1.45f;
        canvas.drawRoundRect(cx - offset - loop, cy - offset - loop,
                cx - offset + loop, cy - offset + loop, loop, loop, modifierIconPaint);
        canvas.drawRoundRect(cx + offset - loop, cy - offset - loop,
                cx + offset + loop, cy - offset + loop, loop, loop, modifierIconPaint);
        canvas.drawRoundRect(cx - offset - loop, cy + offset - loop,
                cx - offset + loop, cy + offset + loop, loop, loop, modifierIconPaint);
        canvas.drawRoundRect(cx + offset - loop, cy + offset - loop,
                cx + offset + loop, cy + offset + loop, loop, loop, modifierIconPaint);
        drawPointLine(canvas, cx - offset, cy - offset, cx + offset, cy - offset);
        drawPointLine(canvas, cx - offset, cy + offset, cx + offset, cy + offset);
        drawPointLine(canvas, cx - offset, cy - offset, cx - offset, cy + offset);
        drawPointLine(canvas, cx + offset, cy - offset, cx + offset, cy + offset);
    }

    private void drawKeyboardFrame(Canvas canvas, RectF bounds, float radius, boolean includeKeys) {
        decorativeGeometryScratch.set(
                bounds.centerX() - radius * 4.4f,
                bounds.centerY() - radius * 2.75f,
                bounds.centerX() + radius * 4.4f,
                bounds.centerY() + radius * 2.35f);
        canvas.drawRoundRect(
                decorativeGeometryScratch,
                radius * 0.65f,
                radius * 0.65f,
                modifierIconPaint);
        if (includeKeys) {
            drawKeyboardKeys(canvas, bounds.centerX(), bounds.centerY() + radius * 0.1f, radius);
        }
    }

    private void drawKeyboardKeys(Canvas canvas, float cx, float cy, float radius) {
        modifierIconPaint.setStyle(Paint.Style.FILL);
        float d = Math.max(radius * 0.7f, renderDp(1.2f));
        for (int row = -1; row <= 1; row++) {
            int count = row == 1 ? 3 : 5;
            float start = cx - (count - 1) * radius * 1.05f;
            float y = cy + row * radius * 1.35f;
            for (int i = 0; i < count; i++) {
                canvas.drawCircle(start + i * radius * 2.1f, y, d, modifierIconPaint);
            }
        }
        modifierIconPaint.setStyle(Paint.Style.STROKE);
    }

    private void drawKeyboardArrow(
            Canvas canvas,
            float cx,
            float cy,
            float radius,
            GestureAction direction,
            boolean compact) {
        float span = compact ? radius * 1.65f : radius * 2.55f;
        Path path = resetIconPath();
        if (direction == GestureAction.LEFT) {
            path.moveTo(cx + span * 0.55f, cy - span);
            path.lineTo(cx - span * 0.55f, cy);
            path.lineTo(cx + span * 0.55f, cy + span);
        } else if (direction == GestureAction.RIGHT) {
            path.moveTo(cx - span * 0.55f, cy - span);
            path.lineTo(cx + span * 0.55f, cy);
            path.lineTo(cx - span * 0.55f, cy + span);
        } else if (direction == GestureAction.UP) {
            path.moveTo(cx - span, cy + span * 0.55f);
            path.lineTo(cx, cy - span * 0.55f);
            path.lineTo(cx + span, cy + span * 0.55f);
        } else if (direction == GestureAction.DOWN) {
            path.moveTo(cx - span, cy - span * 0.55f);
            path.lineTo(cx, cy + span * 0.55f);
            path.lineTo(cx + span, cy - span * 0.55f);
        }
        canvas.drawPath(path, modifierIconPaint);
    }

    private boolean drawBuiltInGmkStyleGlyph(Canvas canvas, String glyphId, RectF bounds, int color) {
        if (!DecorativeGlyphCatalog.isBuiltInGmkStyleGlyph(glyphId)) {
            return false;
        }
        float radius = dotRadiusFor(bounds);
        float stroke = Math.max(renderDp(1.35f), dotsLineWeightFor(bounds) * 0.68f);
        float cx = bounds.centerX();
        float cy = bounds.centerY();
        modifierIconPaint.reset();
        modifierIconPaint.setAntiAlias(true);
        modifierIconPaint.setColor(color);
        modifierIconPaint.setStrokeWidth(stroke);
        modifierIconPaint.setStrokeCap(Paint.Cap.ROUND);
        modifierIconPaint.setStrokeJoin(Paint.Join.ROUND);
        modifierIconPaint.setStyle(Paint.Style.STROKE);
        if (DecorativeGlyphCatalog.GLYPH_GMK_ACCENT_BAR.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 3.2f, cy, cx + radius * 3.2f, cy);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_ACCENT_CORNER.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx - radius * 2.4f, cy - radius * 1.65f);
            path.lineTo(cx + radius * 1.9f, cy - radius * 1.65f);
            path.lineTo(cx + radius * 1.9f, cy + radius * 2.2f);
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_ACCENT_STRIPE.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 2.8f, cy - radius * 1.3f,
                    cx + radius * 2.8f, cy - radius * 1.3f);
            drawPointLine(canvas, cx - radius * 2.8f, cy + radius * 1.3f,
                    cx + radius * 2.8f, cy + radius * 1.3f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_TRIPLE_DOT.equals(glyphId)) {
            modifierIconPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx - radius * 2.0f, cy, radius * 0.72f, modifierIconPaint);
            canvas.drawCircle(cx, cy, radius * 0.72f, modifierIconPaint);
            canvas.drawCircle(cx + radius * 2.0f, cy, radius * 0.72f, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_TWIN_TICKS.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 1.3f, cy - radius * 1.8f,
                    cx - radius * 2.2f, cy + radius * 1.8f);
            drawPointLine(canvas, cx + radius * 2.2f, cy - radius * 1.8f,
                    cx + radius * 1.3f, cy + radius * 1.8f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_SPACE_DASH.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 3.8f, cy + radius * 0.7f,
                    cx + radius * 3.8f, cy + radius * 0.7f);
            drawPointLine(canvas, cx - radius * 3.8f, cy - radius * 0.7f,
                    cx - radius * 2.6f, cy - radius * 0.7f);
            drawPointLine(canvas, cx + radius * 2.6f, cy - radius * 0.7f,
                    cx + radius * 3.8f, cy - radius * 0.7f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_MACRO_STACK.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 2.5f, cy - radius * 1.7f,
                    cx + radius * 2.5f, cy - radius * 1.7f);
            drawPointLine(canvas, cx - radius * 1.7f, cy,
                    cx + radius * 1.7f, cy);
            drawPointLine(canvas, cx - radius * 2.5f, cy + radius * 1.7f,
                    cx + radius * 2.5f, cy + radius * 1.7f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_MACRO_BRACKETS.equals(glyphId)) {
            drawBracketPair(canvas, cx, cy, radius);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_TARGET.equals(glyphId)) {
            canvas.drawCircle(cx, cy, radius * 2.25f, modifierIconPaint);
            canvas.drawCircle(cx, cy, radius * 0.9f, modifierIconPaint);
            drawPointLine(canvas, cx - radius * 3.0f, cy, cx - radius * 2.25f, cy);
            drawPointLine(canvas, cx + radius * 2.25f, cy, cx + radius * 3.0f, cy);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_PULSE.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx - radius * 3.2f, cy);
            path.lineTo(cx - radius * 1.6f, cy);
            path.lineTo(cx - radius * 0.8f, cy - radius * 1.7f);
            path.lineTo(cx + radius * 0.25f, cy + radius * 1.8f);
            path.lineTo(cx + radius * 1.1f, cy);
            path.lineTo(cx + radius * 3.2f, cy);
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_WAVE.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx - radius * 3.0f, cy + radius * 0.4f);
            path.cubicTo(cx - radius * 1.9f, cy - radius * 1.6f,
                    cx - radius * 0.9f, cy + radius * 2.0f,
                    cx, cy + radius * 0.2f);
            path.cubicTo(cx + radius * 0.9f, cy - radius * 1.6f,
                    cx + radius * 1.9f, cy + radius * 2.0f,
                    cx + radius * 3.0f, cy);
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_MOON.equals(glyphId)) {
            modifierIconPaint.setStyle(Paint.Style.FILL);
            Path path = resetIconPath();
            path.moveTo(cx + radius * 1.0f, cy - radius * 2.25f);
            path.cubicTo(cx - radius * 1.8f, cy - radius * 2.0f,
                    cx - radius * 2.9f, cy + radius * 0.8f,
                    cx - radius * 0.5f, cy + radius * 2.5f);
            path.cubicTo(cx + radius * 0.65f, cy + radius * 3.3f,
                    cx + radius * 2.1f, cy + radius * 2.45f,
                    cx + radius * 2.55f, cy + radius * 1.25f);
            path.cubicTo(cx + radius * 0.75f, cy + radius * 1.9f,
                    cx - radius * 0.35f, cy + radius * 0.55f,
                    cx, cy - radius * 0.65f);
            path.cubicTo(cx + radius * 0.25f, cy - radius * 1.55f,
                    cx + radius * 0.85f, cy - radius * 2.1f,
                    cx + radius * 1.0f, cy - radius * 2.25f);
            path.close();
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_SUN.equals(glyphId)) {
            canvas.drawCircle(cx, cy, radius * 1.3f, modifierIconPaint);
            for (int i = 0; i < 8; i++) {
                double angle = Math.PI * 2d * i / 8d;
                float inner = radius * 2.05f;
                float outer = radius * 3.0f;
                drawPointLine(canvas,
                        cx + (float) Math.cos(angle) * inner,
                        cy + (float) Math.sin(angle) * inner,
                        cx + (float) Math.cos(angle) * outer,
                        cy + (float) Math.sin(angle) * outer);
            }
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_LEAF.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx - radius * 1.9f, cy + radius * 1.8f);
            path.cubicTo(cx - radius * 1.7f, cy - radius * 1.8f,
                    cx + radius * 1.9f, cy - radius * 2.1f,
                    cx + radius * 2.1f, cy + radius * 1.4f);
            path.cubicTo(cx + radius * 0.2f, cy + radius * 2.0f,
                    cx - radius * 1.0f, cy + radius * 2.1f,
                    cx - radius * 1.9f, cy + radius * 1.8f);
            canvas.drawPath(path, modifierIconPaint);
            drawPointLine(canvas, cx - radius * 1.4f, cy + radius * 1.4f,
                    cx + radius * 1.2f, cy - radius * 1.1f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_FLOWER.equals(glyphId)) {
            modifierIconPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx, cy - radius * 1.45f, radius * 0.95f, modifierIconPaint);
            canvas.drawCircle(cx + radius * 1.35f, cy, radius * 0.95f, modifierIconPaint);
            canvas.drawCircle(cx, cy + radius * 1.45f, radius * 0.95f, modifierIconPaint);
            canvas.drawCircle(cx - radius * 1.35f, cy, radius * 0.95f, modifierIconPaint);
            canvas.drawCircle(cx, cy, radius * 0.55f, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_MOUNTAIN.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx - radius * 3.0f, cy + radius * 2.0f);
            path.lineTo(cx - radius * 0.8f, cy - radius * 1.6f);
            path.lineTo(cx + radius * 0.4f, cy + radius * 0.3f);
            path.lineTo(cx + radius * 1.3f, cy - radius * 0.9f);
            path.lineTo(cx + radius * 3.0f, cy + radius * 2.0f);
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_DROPLET.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx, cy - radius * 2.8f);
            path.cubicTo(cx + radius * 2.2f, cy - radius * 0.8f,
                    cx + radius * 2.0f, cy + radius * 2.2f,
                    cx, cy + radius * 2.4f);
            path.cubicTo(cx - radius * 2.0f, cy + radius * 2.2f,
                    cx - radius * 2.2f, cy - radius * 0.8f,
                    cx, cy - radius * 2.8f);
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_ORBIT_STAR.equals(glyphId)) {
            decorativeGeometryScratch.set(
                    cx - radius * 2.8f,
                    cy - radius * 1.3f,
                    cx + radius * 2.8f,
                    cy + radius * 1.3f);
            canvas.drawOval(decorativeGeometryScratch, modifierIconPaint);
            drawPointLine(canvas, cx + radius * 1.75f, cy - radius * 1.6f,
                    cx + radius * 1.75f, cy + radius * 1.6f);
            drawPointLine(canvas, cx + radius * 0.55f, cy,
                    cx + radius * 2.95f, cy);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_DIAMOND_CLUSTER.equals(glyphId)) {
            drawSmallDiamond(canvas, cx, cy - radius * 1.7f, radius * 0.85f);
            drawSmallDiamond(canvas, cx - radius * 1.55f, cy + radius * 0.9f, radius * 0.85f);
            drawSmallDiamond(canvas, cx + radius * 1.55f, cy + radius * 0.9f, radius * 0.85f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_PIXEL_STEPS.equals(glyphId)) {
            modifierIconPaint.setStyle(Paint.Style.FILL);
            float size = radius * 1.25f;
            for (int i = 0; i < 4; i++) {
                canvas.drawRect(
                        cx - radius * 2.4f + i * size,
                        cy + radius * 1.6f - i * size,
                        cx - radius * 2.4f + (i + 1) * size,
                        cy + radius * 1.6f - (i - 1) * size,
                        modifierIconPaint);
            }
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_CONSTELLATION.equals(glyphId)) {
            modifierIconPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx - radius * 2.1f, cy - radius * 1.0f, radius * 0.48f, modifierIconPaint);
            canvas.drawCircle(cx - radius * 0.35f, cy + radius * 0.15f, radius * 0.56f, modifierIconPaint);
            canvas.drawCircle(cx + radius * 1.7f, cy - radius * 1.35f, radius * 0.48f, modifierIconPaint);
            canvas.drawCircle(cx + radius * 2.2f, cy + radius * 1.45f, radius * 0.48f, modifierIconPaint);
            drawPointLine(canvas, cx - radius * 2.1f, cy - radius * 1.0f,
                    cx - radius * 0.35f, cy + radius * 0.15f);
            drawPointLine(canvas, cx - radius * 0.35f, cy + radius * 0.15f,
                    cx + radius * 1.7f, cy - radius * 1.35f);
            drawPointLine(canvas, cx + radius * 1.7f, cy - radius * 1.35f,
                    cx + radius * 2.2f, cy + radius * 1.45f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_PLANET_RING.equals(glyphId)) {
            canvas.drawCircle(cx, cy, radius * 1.55f, modifierIconPaint);
            decorativeGeometryScratch.set(
                    cx - radius * 3.0f,
                    cy - radius * 1.05f,
                    cx + radius * 3.0f,
                    cy + radius * 1.05f);
            canvas.drawOval(decorativeGeometryScratch, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_COMET_TAIL.equals(glyphId)) {
            modifierIconPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx + radius * 1.85f, cy - radius * 1.2f, radius * 0.85f, modifierIconPaint);
            drawPointLine(canvas, cx + radius * 0.8f, cy - radius * 0.45f,
                    cx - radius * 2.8f, cy + radius * 1.7f);
            drawPointLine(canvas, cx + radius * 0.55f, cy - radius * 1.25f,
                    cx - radius * 2.45f, cy - radius * 0.35f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_CRESCENT_STAR.equals(glyphId)) {
            drawBuiltInGmkStyleGlyph(canvas, DecorativeGlyphCatalog.GLYPH_GMK_MOON, bounds, color);
            modifierIconPaint.setColor(color);
            drawPointLine(canvas, cx + radius * 2.0f, cy - radius * 2.2f,
                    cx + radius * 2.0f, cy - radius * 0.8f);
            drawPointLine(canvas, cx + radius * 1.3f, cy - radius * 1.5f,
                    cx + radius * 2.7f, cy - radius * 1.5f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_SPARKLE_PAIR.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 1.5f, cy - radius * 2.2f,
                    cx - radius * 1.5f, cy - radius * 0.4f);
            drawPointLine(canvas, cx - radius * 2.4f, cy - radius * 1.3f,
                    cx - radius * 0.6f, cy - radius * 1.3f);
            drawPointLine(canvas, cx + radius * 1.55f, cy + radius * 0.15f,
                    cx + radius * 1.55f, cy + radius * 2.35f);
            drawPointLine(canvas, cx + radius * 0.45f, cy + radius * 1.25f,
                    cx + radius * 2.65f, cy + radius * 1.25f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_PLUS_CLUSTER.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 2.0f, cy - radius * 0.7f,
                    cx - radius * 0.6f, cy - radius * 0.7f);
            drawPointLine(canvas, cx - radius * 1.3f, cy - radius * 1.4f,
                    cx - radius * 1.3f, cy);
            drawPointLine(canvas, cx + radius * 0.7f, cy + radius * 1.0f,
                    cx + radius * 2.3f, cy + radius * 1.0f);
            drawPointLine(canvas, cx + radius * 1.5f, cy + radius * 0.2f,
                    cx + radius * 1.5f, cy + radius * 1.8f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_DOT_MATRIX.equals(glyphId)) {
            modifierIconPaint.setStyle(Paint.Style.FILL);
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 3; col++) {
                    canvas.drawCircle(cx + (col - 1) * radius * 1.45f,
                            cy + (row - 1) * radius * 1.45f,
                            radius * 0.42f,
                            modifierIconPaint);
                }
            }
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_CORNER_DOTS.equals(glyphId)) {
            modifierIconPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx - radius * 2.4f, cy - radius * 1.8f, radius * 0.55f, modifierIconPaint);
            canvas.drawCircle(cx - radius * 1.0f, cy - radius * 1.8f, radius * 0.55f, modifierIconPaint);
            canvas.drawCircle(cx - radius * 2.4f, cy - radius * 0.4f, radius * 0.55f, modifierIconPaint);
            canvas.drawCircle(cx + radius * 2.4f, cy + radius * 1.8f, radius * 0.55f, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_SIDE_STRIPES.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 2.9f, cy - radius * 2.0f,
                    cx - radius * 2.9f, cy + radius * 2.0f);
            drawPointLine(canvas, cx + radius * 2.9f, cy - radius * 2.0f,
                    cx + radius * 2.9f, cy + radius * 2.0f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_CENTER_CROSS.equals(glyphId)) {
            canvas.drawCircle(cx, cy, radius * 2.5f, modifierIconPaint);
            drawPointLine(canvas, cx - radius * 1.5f, cy, cx + radius * 1.5f, cy);
            drawPointLine(canvas, cx, cy - radius * 1.5f, cx, cy + radius * 1.5f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_ARCADE_DIAMOND.equals(glyphId)) {
            drawSmallDiamond(canvas, cx, cy, radius * 1.8f);
            drawPointLine(canvas, cx - radius * 2.6f, cy, cx - radius * 1.7f, cy);
            drawPointLine(canvas, cx + radius * 1.7f, cy, cx + radius * 2.6f, cy);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_ISO_ENTER_MARK.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx + radius * 2.0f, cy - radius * 2.1f);
            path.lineTo(cx + radius * 2.0f, cy + radius * 0.8f);
            path.lineTo(cx - radius * 2.0f, cy + radius * 0.8f);
            path.lineTo(cx - radius * 0.8f, cy - radius * 0.4f);
            path.moveTo(cx - radius * 2.0f, cy + radius * 0.8f);
            path.lineTo(cx - radius * 0.8f, cy + radius * 2.0f);
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_SPLIT_BAR.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 3.4f, cy + radius * 0.75f,
                    cx - radius * 0.45f, cy + radius * 0.75f);
            drawPointLine(canvas, cx + radius * 0.45f, cy + radius * 0.75f,
                    cx + radius * 3.4f, cy + radius * 0.75f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_LONG_BAR_TICKS.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 3.4f, cy, cx + radius * 3.4f, cy);
            drawPointLine(canvas, cx - radius * 1.7f, cy - radius * 0.9f,
                    cx - radius * 1.7f, cy + radius * 0.9f);
            drawPointLine(canvas, cx + radius * 1.7f, cy - radius * 0.9f,
                    cx + radius * 1.7f, cy + radius * 0.9f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_STEPPED_BAR.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 3.0f, cy + radius * 1.4f,
                    cx - radius * 0.8f, cy + radius * 1.4f);
            drawPointLine(canvas, cx - radius * 0.8f, cy + radius * 1.4f,
                    cx - radius * 0.8f, cy - radius * 0.2f);
            drawPointLine(canvas, cx - radius * 0.8f, cy - radius * 0.2f,
                    cx + radius * 2.7f, cy - radius * 0.2f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_RISING_BLOCKS.equals(glyphId)) {
            modifierIconPaint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 4; i++) {
                float h = radius * (0.9f + i * 0.55f);
                float x = cx - radius * 2.4f + i * radius * 1.5f;
                canvas.drawRect(x, cy + radius * 1.8f - h, x + radius * 0.8f,
                        cy + radius * 1.8f, modifierIconPaint);
            }
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_EQUALIZER.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 2.2f, cy + radius * 1.8f,
                    cx - radius * 2.2f, cy - radius * 0.8f);
            drawPointLine(canvas, cx, cy + radius * 1.8f,
                    cx, cy - radius * 1.8f);
            drawPointLine(canvas, cx + radius * 2.2f, cy + radius * 1.8f,
                    cx + radius * 2.2f, cy - radius * 0.2f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_WAVE_DOUBLE.equals(glyphId)) {
            drawBuiltInGmkStyleGlyph(canvas, DecorativeGlyphCatalog.GLYPH_GMK_WAVE, bounds, color);
            decorativeGeometryScratch.set(bounds);
            decorativeGeometryScratch.offset(0f, radius * 1.25f);
            drawBuiltInGmkStyleGlyph(
                    canvas,
                    DecorativeGlyphCatalog.GLYPH_GMK_WAVE,
                    decorativeGeometryScratch,
                    color);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_FLOWER_ALT.equals(glyphId)) {
            modifierIconPaint.setStyle(Paint.Style.STROKE);
            canvas.drawCircle(cx - radius * 1.0f, cy - radius * 0.8f, radius * 1.05f, modifierIconPaint);
            canvas.drawCircle(cx + radius * 1.0f, cy - radius * 0.8f, radius * 1.05f, modifierIconPaint);
            canvas.drawCircle(cx, cy + radius * 1.0f, radius * 1.05f, modifierIconPaint);
            modifierIconPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx, cy, radius * 0.55f, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_LEAF_PAIR.equals(glyphId)) {
            decorativeGeometryScratch.set(bounds);
            decorativeGeometryScratch.offset(-radius * 1.25f, 0f);
            drawBuiltInGmkStyleGlyph(
                    canvas,
                    DecorativeGlyphCatalog.GLYPH_GMK_LEAF,
                    decorativeGeometryScratch,
                    color);
            decorativeGeometryScratch.set(bounds);
            decorativeGeometryScratch.offset(radius * 1.25f, 0f);
            drawBuiltInGmkStyleGlyph(
                    canvas,
                    DecorativeGlyphCatalog.GLYPH_GMK_LEAF,
                    decorativeGeometryScratch,
                    color);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_SPROUT.equals(glyphId)) {
            drawPointLine(canvas, cx, cy + radius * 2.2f, cx, cy - radius * 0.7f);
            Path left = resetIconPath();
            left.moveTo(cx, cy - radius * 0.4f);
            left.cubicTo(cx - radius * 2.2f, cy - radius * 1.6f,
                    cx - radius * 2.4f, cy + radius * 0.6f,
                    cx, cy + radius * 0.25f);
            canvas.drawPath(left, modifierIconPaint);
            Path right = resetIconPath();
            right.moveTo(cx, cy - radius * 0.8f);
            right.cubicTo(cx + radius * 2.2f, cy - radius * 2.0f,
                    cx + radius * 2.4f, cy + radius * 0.2f,
                    cx, cy - radius * 0.05f);
            canvas.drawPath(right, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_PETALS.equals(glyphId)) {
            modifierIconPaint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 5; i++) {
                double angle = Math.PI * 2d * i / 5d - Math.PI / 2d;
                float petalX = cx + (float) Math.cos(angle) * radius * 1.35f;
                float petalY = cy + (float) Math.sin(angle) * radius * 1.35f;
                decorativeGeometryScratch.set(
                        petalX - radius * 0.65f,
                        petalY - radius * 1.0f,
                        petalX + radius * 0.65f,
                        petalY + radius * 1.0f);
                canvas.drawOval(decorativeGeometryScratch, modifierIconPaint);
            }
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_RAIN.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 1.7f, cy - radius * 1.9f,
                    cx - radius * 2.4f, cy - radius * 0.6f);
            drawPointLine(canvas, cx, cy - radius * 0.9f,
                    cx - radius * 0.7f, cy + radius * 0.4f);
            drawPointLine(canvas, cx + radius * 1.7f, cy + radius * 0.1f,
                    cx + radius * 1.0f, cy + radius * 1.4f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_SNOW.equals(glyphId)) {
            drawPointLine(canvas, cx - radius * 2.3f, cy, cx + radius * 2.3f, cy);
            drawPointLine(canvas, cx - radius * 1.15f, cy - radius * 2.0f,
                    cx + radius * 1.15f, cy + radius * 2.0f);
            drawPointLine(canvas, cx + radius * 1.15f, cy - radius * 2.0f,
                    cx - radius * 1.15f, cy + radius * 2.0f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_CLOUD.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx - radius * 2.7f, cy + radius * 1.0f);
            path.cubicTo(cx - radius * 2.7f, cy - radius * 0.2f,
                    cx - radius * 1.4f, cy - radius * 0.3f,
                    cx - radius * 1.1f, cy - radius * 0.8f);
            path.cubicTo(cx - radius * 0.6f, cy - radius * 2.0f,
                    cx + radius * 1.0f, cy - radius * 1.8f,
                    cx + radius * 1.2f, cy - radius * 0.6f);
            path.cubicTo(cx + radius * 2.8f, cy - radius * 0.8f,
                    cx + radius * 3.0f, cy + radius * 1.0f,
                    cx + radius * 1.6f, cy + radius * 1.0f);
            path.close();
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_FLAME.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx, cy - radius * 2.8f);
            path.cubicTo(cx + radius * 2.1f, cy - radius * 0.9f,
                    cx + radius * 1.8f, cy + radius * 2.4f,
                    cx, cy + radius * 2.5f);
            path.cubicTo(cx - radius * 1.7f, cy + radius * 1.9f,
                    cx - radius * 2.2f, cy - radius * 0.5f,
                    cx, cy - radius * 2.8f);
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_BOLT.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx + radius * 0.6f, cy - radius * 3.0f);
            path.lineTo(cx - radius * 1.4f, cy + radius * 0.4f);
            path.lineTo(cx + radius * 0.2f, cy + radius * 0.4f);
            path.lineTo(cx - radius * 0.6f, cy + radius * 3.0f);
            path.lineTo(cx + radius * 1.8f, cy - radius * 0.7f);
            path.lineTo(cx + radius * 0.3f, cy - radius * 0.7f);
            path.close();
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_CRYSTAL.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx, cy - radius * 2.7f);
            path.lineTo(cx + radius * 2.1f, cy - radius * 0.5f);
            path.lineTo(cx + radius * 1.2f, cy + radius * 2.5f);
            path.lineTo(cx - radius * 1.2f, cy + radius * 2.5f);
            path.lineTo(cx - radius * 2.1f, cy - radius * 0.5f);
            path.close();
            canvas.drawPath(path, modifierIconPaint);
            drawPointLine(canvas, cx, cy - radius * 2.7f, cx, cy + radius * 2.5f);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_COMPASS.equals(glyphId)) {
            canvas.drawCircle(cx, cy, radius * 2.6f, modifierIconPaint);
            Path path = resetIconPath();
            path.moveTo(cx, cy - radius * 2.0f);
            path.lineTo(cx + radius * 0.75f, cy + radius * 0.75f);
            path.lineTo(cx, cy + radius * 0.25f);
            path.lineTo(cx - radius * 0.75f, cy + radius * 0.75f);
            path.close();
            canvas.drawPath(path, modifierIconPaint);
        } else if (DecorativeGlyphCatalog.GLYPH_GMK_LAB_FLASK.equals(glyphId)) {
            Path path = resetIconPath();
            path.moveTo(cx - radius * 0.8f, cy - radius * 2.4f);
            path.lineTo(cx + radius * 0.8f, cy - radius * 2.4f);
            path.lineTo(cx + radius * 0.4f, cy - radius * 0.4f);
            path.lineTo(cx + radius * 2.0f, cy + radius * 2.3f);
            path.lineTo(cx - radius * 2.0f, cy + radius * 2.3f);
            path.lineTo(cx - radius * 0.4f, cy - radius * 0.4f);
            path.close();
            canvas.drawPath(path, modifierIconPaint);
        }
        return true;
    }

    private boolean drawBuiltInFontGlyph(Canvas canvas, String glyphId, RectF bounds, int color) {
        if (!DecorativeGlyphCatalog.isBuiltInFontGlyph(glyphId)) {
            return false;
        }
        String text = DecorativeGlyphCatalog.fontGlyphText(glyphId);
        if (text.isEmpty()) {
            return false;
        }
        modifierIconPaint.reset();
        modifierIconPaint.setAntiAlias(true);
        modifierIconPaint.setStyle(Paint.Style.FILL);
        modifierIconPaint.setTextAlign(Paint.Align.CENTER);
        modifierIconPaint.setColor(color);
        modifierIconPaint.setTypeface(builtInGlyphTypeface());
        modifierIconPaint.setFakeBoldText(true);
        float maxWidth = bounds.width() * 0.76f;
        float maxHeight = bounds.height() * 0.66f;
        float textSize = Math.min(maxHeight, bounds.height() * 0.72f);
        modifierIconPaint.setTextSize(textSize);
        textBoundsScratch.setEmpty();
        modifierIconPaint.getTextBounds(text, 0, text.length(), textBoundsScratch);
        if (textBoundsScratch.width() > 0 && textBoundsScratch.width() > maxWidth) {
            textSize *= maxWidth / textBoundsScratch.width();
            modifierIconPaint.setTextSize(textSize);
        }
        float centerY = bounds.centerY() - textCenterOffset(modifierIconPaint);
        canvas.drawText(text, bounds.centerX(), centerY, modifierIconPaint);
        return true;
    }

    private boolean drawBuiltInImageMaskGlyph(Canvas canvas, String glyphId, RectF bounds, int color) {
        if (!DecorativeGlyphCatalog.isBuiltInImageMaskGlyph(glyphId)) {
            return false;
        }
        Bitmap bitmap = imageGlyphBitmap(glyphId);
        if (bitmap == null) {
            return false;
        }
        float targetHeight = bounds.height() * 0.68f;
        float targetWidth = Math.min(bounds.width() * 0.72f,
                targetHeight * DecorativeGlyphCatalog.glyphAspectRatio(glyphId));
        decorativeGeometryScratch.set(
                bounds.centerX() - targetWidth / 2f,
                bounds.centerY() - targetHeight / 2f,
                bounds.centerX() + targetWidth / 2f,
                bounds.centerY() + targetHeight / 2f);
        modifierIconPaint.reset();
        modifierIconPaint.setAntiAlias(true);
        modifierIconPaint.setFilterBitmap(true);
        modifierIconPaint.setColorFilter(imageGlyphColorFilter(color));
        canvas.drawBitmap(bitmap, null, decorativeGeometryScratch, modifierIconPaint);
        modifierIconPaint.setColorFilter(null);
        return true;
    }

    private Typeface builtInGlyphTypeface() {
        if (builtInGlyphTypeface == null) {
            builtInGlyphTypeface = Typeface.create("sans-serif", Typeface.NORMAL);
        }
        return builtInGlyphTypeface;
    }

    private PorterDuffColorFilter imageGlyphColorFilter(int color) {
        PorterDuffColorFilter cached = imageGlyphColorFilterCache.get(color);
        if (cached != null) {
            return cached;
        }
        if (imageGlyphColorFilterCache.size() >= 32) {
            imageGlyphColorFilterCache.clear();
        }
        PorterDuffColorFilter created = new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN);
        imageGlyphColorFilterCache.put(color, created);
        return created;
    }

    private Bitmap imageGlyphBitmap(String glyphId) {
        Bitmap cached = imageGlyphCache.get(glyphId);
        if (cached != null) {
            return cached;
        }
        int resId = imageGlyphResourceId(glyphId);
        if (resId == 0) {
            return null;
        }
        Bitmap decoded = BitmapFactory.decodeResource(getResources(), resId);
        if (decoded != null) {
            imageGlyphCache.put(glyphId, decoded);
        }
        return decoded;
    }

    private int imageGlyphResourceId(String glyphId) {
        if (DecorativeGlyphCatalog.GLYPH_IMG_TALL_CAPSULE.equals(glyphId)) {
            return R.drawable.glyph_mask_img_tall_capsule;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_VERTICAL_RIBBON.equals(glyphId)) {
            return R.drawable.glyph_mask_img_vertical_ribbon;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_SPLIT_PILL.equals(glyphId)) {
            return R.drawable.glyph_mask_img_split_pill;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_KEYHOLE.equals(glyphId)) {
            return R.drawable.glyph_mask_img_keyhole;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_BADGE_CUT.equals(glyphId)) {
            return R.drawable.glyph_mask_img_badge_cut;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_SIDE_NOTCH.equals(glyphId)) {
            return R.drawable.glyph_mask_img_side_notch;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_STACKED_TILES.equals(glyphId)) {
            return R.drawable.glyph_mask_img_stacked_tiles;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_FOLDED_CORNER.equals(glyphId)) {
            return R.drawable.glyph_mask_img_folded_corner;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_FLAG_TAB.equals(glyphId)) {
            return R.drawable.glyph_mask_img_flag_tab;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_TALL_BRACKET.equals(glyphId)) {
            return R.drawable.glyph_mask_img_tall_bracket;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_HORIZON_BARS.equals(glyphId)) {
            return R.drawable.glyph_mask_img_horizon_bars;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_LADDER.equals(glyphId)) {
            return R.drawable.glyph_mask_img_ladder;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_DUAL_POSTS.equals(glyphId)) {
            return R.drawable.glyph_mask_img_dual_posts;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_PIN_DROP.equals(glyphId)) {
            return R.drawable.glyph_mask_img_pin_drop;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_TICKET.equals(glyphId)) {
            return R.drawable.glyph_mask_img_ticket;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_LEAF_SLAB.equals(glyphId)) {
            return R.drawable.glyph_mask_img_leaf_slab;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_BLOB_STAR.equals(glyphId)) {
            return R.drawable.glyph_mask_img_blob_star;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_ARC_GATE.equals(glyphId)) {
            return R.drawable.glyph_mask_img_arc_gate;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_CORNER_FRAME.equals(glyphId)) {
            return R.drawable.glyph_mask_img_corner_frame;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_CAPSULE_DOTS.equals(glyphId)) {
            return R.drawable.glyph_mask_img_capsule_dots;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_WAVE_TILE.equals(glyphId)) {
            return R.drawable.glyph_mask_img_wave_tile;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_DIAMOND_STACK.equals(glyphId)) {
            return R.drawable.glyph_mask_img_diamond_stack;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_TALL_ORBIT.equals(glyphId)) {
            return R.drawable.glyph_mask_img_tall_orbit;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_PUNCH_CARD.equals(glyphId)) {
            return R.drawable.glyph_mask_img_punch_card;
        }
        if (DecorativeGlyphCatalog.GLYPH_IMG_SOFT_CROSS.equals(glyphId)) {
            return R.drawable.glyph_mask_img_soft_cross;
        }
        return 0;
    }

    private Path resetIconPath() {
        iconPathScratch.reset();
        return iconPathScratch;
    }

    private void drawBracketPair(Canvas canvas, float cx, float cy, float radius) {
        Path left = resetIconPath();
        left.moveTo(cx - radius * 1.1f, cy - radius * 2.2f);
        left.lineTo(cx - radius * 2.5f, cy - radius * 2.2f);
        left.lineTo(cx - radius * 2.5f, cy + radius * 2.2f);
        left.lineTo(cx - radius * 1.1f, cy + radius * 2.2f);
        canvas.drawPath(left, modifierIconPaint);
        Path right = resetIconPath();
        right.moveTo(cx + radius * 1.1f, cy - radius * 2.2f);
        right.lineTo(cx + radius * 2.5f, cy - radius * 2.2f);
        right.lineTo(cx + radius * 2.5f, cy + radius * 2.2f);
        right.lineTo(cx + radius * 1.1f, cy + radius * 2.2f);
        canvas.drawPath(right, modifierIconPaint);
    }

    private void drawSmallDiamond(Canvas canvas, float cx, float cy, float size) {
        modifierIconPaint.setStyle(Paint.Style.FILL);
        Path path = resetIconPath();
        path.moveTo(cx, cy - size);
        path.lineTo(cx + size, cy);
        path.lineTo(cx, cy + size);
        path.lineTo(cx - size, cy);
        path.close();
        canvas.drawPath(path, modifierIconPaint);
        modifierIconPaint.setStyle(Paint.Style.STROKE);
    }

    private void drawEscDisplayOverride(Canvas canvas, GestureKey key, RectF surfaceBounds) {
        int color = KeyboardKeyVisualClassifier.textColorFor(settings, key);
        String packId = ModifierIconCatalog.effectivePackId(settings);
        if (ModifierIconCatalog.isDotsLinePack(packId)) {
            drawSingleModifierDot(canvas, surfaceBounds, color);
            return;
        }
        if (ModifierIconCatalog.isMetropolisPack(packId)) {
            drawMetropolisEscGlyph(canvas, surfaceBounds, color);
            return;
        }
        textPaint.setColor(color);
        textPaint.setTypeface(KeyboardTypefaceCatalog.typefaceFor(getContext(), settings.fontFamily, true, false));
        textPaint.setTextSize(textSizeFor("Esc", surfaceBounds, false) * 0.72f);
        canvas.drawText("Esc", surfaceBounds.centerX(), surfaceBounds.centerY() - textCenterOffset(textPaint), textPaint);
    }

    private void drawMetropolisEscGlyph(Canvas canvas, RectF bounds, int color) {
        modifierIconPaint.reset();
        modifierIconPaint.setAntiAlias(true);
        modifierIconPaint.setStyle(Paint.Style.STROKE);
        modifierIconPaint.setStrokeCap(Paint.Cap.ROUND);
        modifierIconPaint.setColor(color);
        modifierIconPaint.setStrokeWidth(Math.max(renderDp(1.6f), bounds.height() * 0.04f));
        float left = bounds.left + bounds.width() * 0.32f;
        float right = bounds.right - bounds.width() * 0.32f;
        float top = bounds.top + bounds.height() * 0.40f;
        float middle = bounds.centerY();
        float bottom = bounds.top + bounds.height() * 0.60f;
        canvas.drawLine(left, top, right, top, modifierIconPaint);
        canvas.drawLine(left, middle, right * 0.94f + left * 0.06f, middle, modifierIconPaint);
        canvas.drawLine(left, bottom, right, bottom, modifierIconPaint);
    }

    private void drawTextDisplayOverride(
            Canvas canvas,
            KeyDisplayOverride override,
            GestureKey key,
            RectF surfaceBounds) {
        int color = KeyboardKeyVisualClassifier.textColorFor(settings, key);
        if (KeyDisplayOverridePackCatalog.shouldRenderSimpleText(settings, override)) {
            if ("hihihi".equals(override.value)) {
                drawHihihiScriptGlyph(canvas, surfaceBounds, color);
                return;
            }
            modifierIconPaint.reset();
            modifierIconPaint.setAntiAlias(true);
            modifierIconPaint.setStyle(Paint.Style.FILL);
            modifierIconPaint.setTextAlign(Paint.Align.CENTER);
            modifierIconPaint.setColor(color);
            modifierIconPaint.setTypeface(KeyboardTypefaceCatalog.typefaceFor(
                    getContext(),
                    settings.fontFamily,
                    true,
                    false));
            modifierIconPaint.setTextSkewX(0f);
            modifierIconPaint.setFakeBoldText(true);
            float textSize = textSizeForPaint(
                    modifierIconPaint,
                    override.value,
                    surfaceBounds.width() * 0.72f,
                    surfaceBounds.height() * 0.42f,
                    renderSp(16));
            modifierIconPaint.setTextSize(textSize);
            float centerY = surfaceBounds.centerY() - textCenterOffset(modifierIconPaint);
            canvas.drawText(override.value, surfaceBounds.centerX(), centerY, modifierIconPaint);
            return;
        }
        textPaint.setColor(color);
        textPaint.setTextSize(textSizeFor(override.value, surfaceBounds, false));
        float centerY = surfaceBounds.centerY() - textCenterOffset(textPaint);
        canvas.drawText(override.value, surfaceBounds.centerX(), centerY, textPaint);
    }

    private void drawHihihiScriptGlyph(Canvas canvas, RectF bounds, int color) {
        modifierIconPaint.reset();
        modifierIconPaint.setAntiAlias(true);
        modifierIconPaint.setStyle(Paint.Style.STROKE);
        modifierIconPaint.setStrokeCap(Paint.Cap.ROUND);
        modifierIconPaint.setStrokeJoin(Paint.Join.ROUND);
        modifierIconPaint.setColor(color);
        modifierIconPaint.setStrokeWidth(Math.max(bounds.height() * 0.06f, renderDp(1.5f)));

        if (hihihiPath == null) {
            hihihiPath = DecorativeGlyphCatalog.createHihihiPath();
        }
        Path path = hihihiPath;

        canvas.save();
        float scale = Math.min(
                bounds.width() * DecorativeGlyphCatalog.HIHIHI_MAX_WIDTH_RATIO
                        / DecorativeGlyphCatalog.HIHIHI_VIEWBOX_WIDTH,
                bounds.height() * DecorativeGlyphCatalog.HIHIHI_MAX_HEIGHT_RATIO
                        / DecorativeGlyphCatalog.HIHIHI_VIEWBOX_HEIGHT);
        float left = bounds.centerX() - DecorativeGlyphCatalog.HIHIHI_VIEWBOX_WIDTH * scale / 2f;
        float top = bounds.centerY() - DecorativeGlyphCatalog.HIHIHI_VIEWBOX_HEIGHT * scale / 2f;
        canvas.translate(left, top);
        canvas.scale(scale, scale);
        canvas.drawPath(path, modifierIconPaint);
        canvas.restore();
    }

    private void drawEnglishSlideHints(
            Canvas canvas,
            KeySlot keySlot,
            GestureKey key,
            RectF surfaceBounds,
            float hintTextSize,
            float bottomHintInset) {
        float y = surfaceBounds.bottom - bottomHintInset;
        hintPaint.setTextSize(hintTextSize);
        String topValue = key.longPress != null
                ? key.longPress
                : (settings.remoteModeEnabled && KeyboardCommands.isRemoteCommand(key.upSlide) ? key.upSlide : null);
        if (topValue != null) {
            drawHint(canvas, key, topValue, surfaceBounds.centerX(),
                    remoteTopHintY(surfaceBounds), hintTextSize, selectedHintScale(keySlot, GestureAction.UP));
        }
        y = surfaceBounds.top + surfaceBounds.height() * 0.73f - textCenterOffset(hintPaint);
        boolean hasLeft = displayFor(key.leftSlide) != null;
        boolean hasRight = displayFor(key.rightSlide) != null;
        if (hasLeft && hasRight) {
            drawHint(canvas, key, key.leftSlide, surfaceBounds.left + surfaceBounds.width() * 0.32f, y,
                    hintTextSize, selectedHintScale(keySlot, GestureAction.LEFT));
            drawHint(canvas, key, key.rightSlide, surfaceBounds.right - surfaceBounds.width() * 0.32f, y,
                    hintTextSize, selectedHintScale(keySlot, GestureAction.RIGHT));
        } else if (hasLeft) {
            drawHint(canvas, key, key.leftSlide, surfaceBounds.left + surfaceBounds.width() * 0.32f, y,
                    hintTextSize, selectedHintScale(keySlot, GestureAction.LEFT));
        } else if (hasRight) {
            drawHint(canvas, key, key.rightSlide, surfaceBounds.right - surfaceBounds.width() * 0.32f, y,
                    hintTextSize, selectedHintScale(keySlot, GestureAction.RIGHT));
        }
        if (displayFor(key.downSlide) != null) {
            drawHint(canvas, key, key.downSlide, surfaceBounds.centerX(), y,
                    hintTextSize, selectedHintScale(keySlot, GestureAction.DOWN));
        }
    }

    private float remoteTopHintY(RectF surfaceBounds) {
        hintPaint.setTextSize(renderSp(8.4f) * secondaryTextScale());
        return surfaceBounds.top + surfaceBounds.height() * 0.22f - textCenterOffset(hintPaint);
    }

    private float topHintInset(
            RectF bounds,
            KeySlot keySlot,
            boolean englishLetterKey,
            boolean numberRowKey) {
        if (numberRowKey || englishLetterKey) {
            return Math.max(renderDp(6), bounds.height() * 0.12f);
        }
        return renderDp(11);
    }

    private float bottomHintInset(RectF bounds, boolean englishLetterKey, boolean numberRowKey) {
        if (numberRowKey || englishLetterKey) {
            return Math.max(renderDp(6), bounds.height() * 0.12f);
        }
        return renderDp(7);
    }

    private boolean isFullSizeDingulSpecialLabel(GestureKey key) {
        if (!activeHangulDingul() || key == null || key.label == null) {
            return false;
        }
        return "?".equals(key.label) || ".".equals(key.label) || "/".equals(key.label);
    }

    private float keyPressProgress(TouchState state) {
        if (state == null) {
            return 0f;
        }
        if (!motionEffectsEnabled()) {
            return 1f;
        }
        float duration = KEY_PRESS_ANIMATION_MS * motionDurationScale();
        return easeOut(clamp01((SystemClock.uptimeMillis() - state.downTimeMs) / duration));
    }

    private float selectedHintScale(KeySlot keySlot, GestureAction action) {
        TouchState state = touchForKeySlot(keySlot);
        if (state == null
                || !motionEffectsEnabled()
                || !gestureStateForKeySlot(state, keySlot).isLocked()
                || state.activeAction != action) {
            return 1f;
        }
        float pulse = 1f - clamp01(
                (SystemClock.uptimeMillis() - state.lockAnimationStartMs)
                        / (SLIDE_LOCK_ANIMATION_MS * motionDurationScale()));
        return 1.16f + 0.10f * pulse * motionIntensityScale();
    }

    private void drawHitSlopResolveCue(Canvas canvas, TouchState state, RectF bounds) {
        if (state == null || !state.hitSlopResolved || !motionEffectsEnabled()) {
            return;
        }
        float progress = 1f - clamp01(
                (SystemClock.uptimeMillis() - state.downTimeMs)
                        / (KEY_PRESS_ANIMATION_MS * 1.8f * motionDurationScale()));
        if (progress <= 0f) {
            return;
        }
        overlayPaint.setStyle(Paint.Style.STROKE);
        overlayPaint.setStrokeWidth(Math.max(renderDp(1), renderDp(settings.keyBorderWidthDp + 1)));
        overlayPaint.setColor(withAlpha(settings.accentColor, Math.round(80 * progress * motionIntensityScale())));
        keyEffectScratch.set(bounds);
        keyEffectScratch.inset(overlayPaint.getStrokeWidth(), overlayPaint.getStrokeWidth());
        drawKeyShape(canvas, keyEffectScratch, overlayPaint);
        overlayPaint.setStyle(Paint.Style.FILL);
    }

    private void drawLongPressPulse(Canvas canvas, TouchState state, RectF bounds) {
        if (state == null || state.longPressAnimationStartMs < 0 || !motionEffectsEnabled()) {
            return;
        }
        float progress = clamp01(
                (SystemClock.uptimeMillis() - state.longPressAnimationStartMs)
                        / (LONG_PRESS_PULSE_MS * motionDurationScale()));
        if (progress >= 1f) {
            return;
        }
        float alpha = (1f - progress) * 90f * motionIntensityScale();
        float inset = -renderDp(2) * (1f + progress);
        keyEffectScratch.set(bounds);
        keyEffectScratch.inset(inset, inset);
        overlayPaint.setStyle(Paint.Style.STROKE);
        overlayPaint.setStrokeWidth(Math.max(renderDp(1), renderDp(2) * (1f - progress * 0.45f)));
        overlayPaint.setColor(withAlpha(settings.accentColor, Math.round(alpha)));
        drawKeyShape(canvas, keyEffectScratch, overlayPaint);
        overlayPaint.setStyle(Paint.Style.FILL);
    }

    private void drawBorderShape(Canvas canvas, RectF bounds, GestureKey key) {
        float strokeWidth = renderDp(settings.keyBorderWidthDp);
        if (strokeWidth <= 0f) {
            return;
        }
        int borderAlpha = 255;
        if (settings.visualEffects.usesGlassSurface()) {
            borderAlpha = GlassMaterialPolicy.keyBorderAlpha(
                    settings.visualEffects.glassBorderAlphaPercent);
            strokeWidth = Math.min(strokeWidth, renderDp(0.75f));
        }
        if (transparentOverlayPresentation) {
            borderAlpha = Math.min(borderAlpha, OVERLAY_KEY_BORDER_ALPHA);
        }
        int borderColor = key == null
                ? settings.borderColor
                : KeyboardKeyVisualClassifier.outlineColorFor(settings, key);
        borderPaint.setColor(withAlpha(borderColor, borderAlpha));
        borderPaint.setStrokeWidth(strokeWidth);
        keyEffectScratch.set(bounds);
        float inset = strokeWidth / 2f;
        keyEffectScratch.inset(inset, inset);
        if (keyEffectScratch.width() <= 0f || keyEffectScratch.height() <= 0f) {
            return;
        }
        drawKeyShape(canvas, keyEffectScratch, borderPaint);
    }

    private RectF extremeFloatingFaceBounds(KeySlot keySlot, RectF bounds, RectF output) {
        float width = ExtremeFloatingKeycapGeometry.width(
                bounds.width(),
                renderDp(34),
                keySlot.compactSpecialColumn);
        float height = ExtremeFloatingKeycapGeometry.height(bounds.height(), renderDp(34));
        float halfWidth = width / 2f;
        float halfHeight = height / 2f;
        output.set(
                bounds.centerX() - halfWidth,
                bounds.centerY() - halfHeight,
                bounds.centerX() + halfWidth,
                bounds.centerY() + halfHeight);
        return output;
    }

    private boolean usesExtremeFloatingOverlay() {
        return transparentOverlayPresentation
                && transparentOverlayStyle == TransparentOverlayStyle.EXTREME_FLOATING;
    }

    private void drawKeyFace(
            Canvas canvas,
            KeySlot keySlot,
            RectF bounds,
            int faceColor,
            float pressProgress) {
        keyPaint.setStyle(Paint.Style.FILL);
        if (!shouldDrawKeyFaceGradient()) {
            keyPaint.setShader(null);
            keyPaint.setColor(faceColor);
            drawKeyShape(canvas, bounds, keyPaint);
            return;
        }
        LinearGradient shader;
        if (pressProgress <= 0f && keySlot.idleFaceShader != null) {
            shader = keySlot.idleFaceShader;
        } else {
            int[] colors = keyFaceGradientColors(faceColor, pressProgress);
            shader = new LinearGradient(
                    0,
                    bounds.top,
                    0,
                    bounds.bottom,
                    colors,
                    keyFaceGradientStops(),
                    Shader.TileMode.CLAMP);
            if (pressProgress <= 0f) {
                keySlot.idleFaceShader = shader;
            }
        }
        keyPaint.setShader(shader);
        // Gradient colors carry the surface alpha themselves. Reset Paint's alpha as well,
        // because the panel pass may have left a translucent theme color on this shared Paint.
        // Without this, every gradient keycap can be composited as a muted version of the theme.
        keyPaint.setColor(0xFFFFFFFF);
        drawKeyShape(canvas, bounds, keyPaint);
        keyPaint.setShader(null);
        if (isAcrylicMaterial()) {
            // Acrylic is a static polished plastic surface: a restrained sheen and tiny fixed
            // grain, with no backdrop sampling or accessibility capture.
            drawAcrylicKeySurfaceOverlay(canvas, keySlot, bounds);
        }
    }


    private void drawAcrylicKeySurfaceOverlay(Canvas canvas, KeySlot keySlot, RectF bounds) {
        if (keySlot.acrylicSurfaceShader == null) {
            keySlot.acrylicSurfaceShader = new LinearGradient(
                    0,
                    bounds.top,
                    0,
                    bounds.bottom,
                    new int[] {
                            withAlpha(0xFFFFFFFF, 9),
                            withAlpha(0xFFFFFFFF, 3),
                            0x00000000,
                            withAlpha(0xFF000000, 6)
                    },
                    new float[] { 0f, 0.12f, 0.58f, 1f },
                    Shader.TileMode.CLAMP);
        }
        keyPaint.setColor(0xFFFFFFFF);
        keyPaint.setShader(keySlot.acrylicSurfaceShader);
        drawKeyShape(canvas, bounds, keyPaint);
        keyPaint.setShader(null);

        ensureAcrylicNoiseShader();
        if (acrylicNoiseShader != null) {
            keyPaint.setColor(0xFFFFFFFF);
            keyPaint.setShader(acrylicNoiseShader);
            drawKeyShape(canvas, bounds, keyPaint);
            keyPaint.setShader(null);
        }
    }

    private void ensureAcrylicNoiseShader() {
        if (acrylicNoiseShader != null) {
            return;
        }
        int size = 24;
        int[] pixels = new int[size * size];
        int state = 0x6D2B79F5;
        for (int i = 0; i < pixels.length; i++) {
            state = state * 1664525 + 1013904223;
            int bucket = (state >>> 28) & 0x0F;
            if (bucket == 0) {
                pixels[i] = 0x04FFFFFF;
            } else if (bucket == 1) {
                pixels[i] = 0x03000000;
            }
        }
        acrylicNoiseBitmap = Bitmap.createBitmap(
                pixels,
                size,
                size,
                Bitmap.Config.ARGB_8888);
        acrylicNoiseShader = new BitmapShader(
                acrylicNoiseBitmap,
                Shader.TileMode.REPEAT,
                Shader.TileMode.REPEAT);
    }

    private boolean shouldDrawKeyFaceGradient() {
        return settings.visualEffects.usesKeyFaceGradient();
    }


    private boolean isFrostedMaterial() {
        return KeyboardVisualEffects.MATERIAL_FROSTED.equals(
                settings.visualEffects.materialStyle);
    }

    private boolean isAcrylicMaterial() {
        return KeyboardVisualEffects.MATERIAL_ACRYLIC.equals(
                settings.visualEffects.materialStyle);
    }

    private boolean isSoftKeycapMaterial() {
        return KeyboardVisualEffects.MATERIAL_SOFT_KEYCAP.equals(
                settings.visualEffects.materialStyle);
    }

    private int effectiveKeyDepthDp() {
        if (settings.keyDepthEnabled && settings.keyDepthDp > 0) {
            return settings.keyDepthDp;
        }
        return settings.visualEffects.requiresPedestal() ? 1 : 0;
    }

    private RectF keySurfaceBounds(RectF bounds, float pressProgress, RectF output) {
        int depthDp = effectiveKeyDepthDp();
        if (depthDp <= 0) {
            output.set(bounds);
            return output;
        }
        float pressOffset = Math.min(renderDp(depthDp) * 0.60f, bounds.height() * 0.06f)
                * pressProgress;
        output.set(bounds.left, bounds.top + pressOffset, bounds.right, bounds.bottom + pressOffset);
        return output;
    }

    private void drawKeyDepth(Canvas canvas, KeySlot keySlot, RectF bounds, float pressProgress) {
        int depthDp = effectiveKeyDepthDp();
        if (depthDp <= 0) {
            return;
        }
        float configuredDepth = renderDp(depthDp);
        float fullDepth = Math.min(configuredDepth, bounds.height() * 0.12f);
        float pressedDepth = Math.min(configuredDepth * 0.35f, bounds.height() * 0.035f);
        float depth = fullDepth + (pressedDepth - fullDepth) * pressProgress;
        if (depth <= 0f) {
            return;
        }
        keyDepthScratch.set(bounds.left, bounds.top + depth, bounds.right, bounds.bottom + depth);
        int color = depthColor(keySlot, pressProgress);
        depthPaint.setColor(transparentOverlayPresentation
                ? withAlpha(color, OVERLAY_KEY_DEPTH_ALPHA)
                : color);
        drawKeyShape(canvas, keyDepthScratch, depthPaint);
    }

    private int baseColorForKey(KeySlot keySlot) {
        return KeyboardKeyVisualClassifier.colorFor(settings, keySlot.key);
    }

    private int previewBubbleBackgroundFor(KeySlot keySlot) {
        int baseColor = baseColorForKey(keySlot);
        return perceivedLuminance(baseColor) > 150
                ? darkenColor(baseColor, 0.88f)
                : lightenColor(baseColor, 1.22f);
    }

    private int depthColor(KeySlot keySlot, float pressProgress) {
        if (settings.customDepthColorEnabled) {
            return shadeColor(settings.depthColor, 0.88f + (0.72f - 0.88f) * pressProgress);
        }
        int keyBackground = baseColorForKey(keySlot);
        return dimmedDepthColorForBackground(keyBackground, pressProgress);
    }

    private int dimmedDepthColorForBackground(int background, float pressProgress) {
        int luminance = perceivedLuminance(background);
        float amount = 0.16f + 0.08f * pressProgress;
        if (luminance < 42) {
            return blendColor(0xFFFFFFFF, background, 0.10f + 0.04f * pressProgress);
        }
        return blendColor(0xFF000000, background, amount);
    }

    private int[] keyFaceGradientColors(int background, float pressProgress) {
        float strength = settings.visualEffects.keyFaceGradientStrengthPercent / 100f;
        strength *= 1f - 0.35f * clamp01(pressProgress);
        int opaqueBackground = background | 0xFF000000;


        if (isFrostedMaterial()) {
            int alpha = frostedKeyTintAlpha(pressProgress);
            return new int[] {
                    withAlpha(blendColor(0xFFFFFFFF, opaqueBackground, 0.018f + 0.055f * strength), alpha),
                    withAlpha(opaqueBackground, alpha),
                    withAlpha(blendColor(0xFF000000, opaqueBackground, 0.012f + 0.035f * strength), alpha)
            };
        }

        int luminance = perceivedLuminance(background);
        float topAmount;
        float bottomAmount;
        if (isAcrylicMaterial()) {
            topAmount = 0.045f + 0.20f * strength;
            bottomAmount = 0.025f + 0.12f * strength;
        } else if (isSoftKeycapMaterial()) {
            // PBT/ABS-like keycaps need shape, not shine: keep the face almost flat and let the
            // optional physical depth carry most of the three-dimensional cue.
            topAmount = 0.020f + 0.11f * strength;
            bottomAmount = 0.018f + 0.08f * strength;
        } else {
            topAmount = (luminance < 42 ? 0.08f : 0.06f) + 0.24f * strength;
            bottomAmount = (luminance < 42 ? 0.04f : 0.05f) + 0.18f * strength;
        }
        return new int[] {
                blendColor(settings.visualEffects.keyFaceGradientStartColor, opaqueBackground, topAmount),
                opaqueBackground,
                blendColor(settings.visualEffects.keyFaceGradientEndColor, opaqueBackground, bottomAmount)
        };
    }

    private int frostedKeyTintAlpha(float pressProgress) {
        int base = 218 + Math.round(settings.visualEffects.glassTintAlphaPercent * 0.30f);
        return Math.min(248, base + Math.round(8f * clamp01(pressProgress)));
    }

    private float[] keyFaceGradientStops() {
        String curve = settings.visualEffects.keyFaceGradientCurve;
        if (KeyboardVisualEffects.KEY_FACE_GRADIENT_CURVE_LINEAR.equals(curve)) {
            return KEY_GRADIENT_STOPS_LINEAR;
        }
        if (KeyboardVisualEffects.KEY_FACE_GRADIENT_CURVE_TOP_GLOW.equals(curve)) {
            return KEY_GRADIENT_STOPS_TOP_GLOW;
        }
        if (KeyboardVisualEffects.KEY_FACE_GRADIENT_CURVE_BOTTOM_SHADE.equals(curve)) {
            return KEY_GRADIENT_STOPS_BOTTOM_SHADE;
        }
        if (KeyboardVisualEffects.KEY_FACE_GRADIENT_CURVE_GLASS.equals(curve)) {
            // Glass-highlight curves remain a source-free surface treatment.
            return KEY_GRADIENT_STOPS_SOFT;
        }
        return KEY_GRADIENT_STOPS_SOFT;
    }

    private int blendColor(int foreground, int background, float foregroundAmount) {
        float amount = clamp01(foregroundAmount);
        float inverse = 1f - amount;
        int a = Math.round(((foreground >>> 24) & 0xFF) * amount
                + ((background >>> 24) & 0xFF) * inverse);
        int r = Math.round(((foreground >> 16) & 0xFF) * amount
                + ((background >> 16) & 0xFF) * inverse);
        int g = Math.round(((foreground >> 8) & 0xFF) * amount
                + ((background >> 8) & 0xFF) * inverse);
        int b = Math.round((foreground & 0xFF) * amount
                + (background & 0xFF) * inverse);
        return (clampColor(a) << 24)
                | (clampColor(r) << 16)
                | (clampColor(g) << 8)
                | clampColor(b);
    }

    private int shadeColor(int color, float factor) {
        int a = color & 0xFF000000;
        int r = Math.round(((color >> 16) & 0xFF) * factor);
        int g = Math.round(((color >> 8) & 0xFF) * factor);
        int b = Math.round((color & 0xFF) * factor);
        return a | (clampColor(r) << 16) | (clampColor(g) << 8) | clampColor(b);
    }

    private boolean motionEffectsEnabled() {
        return motionEffectLevel != MotionEffectLevel.OFF;
    }

    private float motionIntensityScale() {
        return motionEffectLevel == MotionEffectLevel.NORMAL ? 1f : 0.58f;
    }

    private float motionDurationScale() {
        return motionEffectLevel == MotionEffectLevel.NORMAL ? 1f : 0.82f;
    }

    private float easeOut(float value) {
        float t = clamp01(value);
        return 1f - (1f - t) * (1f - t);
    }

    private float smoothStep(float value) {
        float t = clamp01(value);
        return t * t * (3f - 2f * t);
    }

    private float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private int lightenColor(int color, float factor) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        return 0xFF000000
                | (clampColor(Math.round(r + (255 - r) * (factor - 1f))) << 16)
                | (clampColor(Math.round(g + (255 - g) * (factor - 1f))) << 8)
                | clampColor(Math.round(b + (255 - b) * (factor - 1f)));
    }

    private int darkenColor(int color, float factor) {
        return shadeColor(color, factor);
    }

    private int clampColor(int value) {
        return Math.max(0, Math.min(255, value));
    }

    private float textSizeFor(String label, RectF bounds, boolean compactSpecialColumn) {
        float size;
        if (label.length() >= 5) {
            size = renderSp(8.5f);
        } else if (label.length() >= 3) {
            size = renderSp(compactSpecialColumn ? 8 : 10);
        } else {
            size = renderSp(compactSpecialColumn ? 12 : 17);
        }
        size *= primaryTextScale();

        float minSize = renderSp(7) * primaryTextScale();
        float maxWidth = bounds.width() * (compactSpecialColumn ? 0.60f : 0.78f);
        while (size > minSize) {
            textPaint.setTextSize(size);
            if (textPaint.measureText(label) <= maxWidth) {
                break;
            }
            size -= renderSp(1);
        }
        return Math.max(minSize, size);
    }

    private float overlayTextSizeFor(String label) {
        return (label.length() > 3 ? renderSp(10) : renderSp(16)) * primaryTextScale();
    }

    private float primaryTextScale() {
        return settings.primaryTextSizePercent / 100f;
    }

    private float secondaryTextScale() {
        return settings.secondaryTextSizePercent / 100f;
    }

    private void drawHint(Canvas canvas, GestureKey key, String value, float x, float y, float textSize) {
        drawHint(canvas, key, value, x, y, textSize, 1f);
    }

    private void drawHint(
            Canvas canvas,
            GestureKey key,
            String value,
            float x,
            float y,
            float textSize,
            float scale) {
        int icon = KeyIcon.forCommand(value);
        float effectiveScale = Math.max(0.75f, scale);
        if (icon != KeyIcon.NONE) {
            drawIconCentered(canvas, icon, x, y, hintIconSize() * effectiveScale, false);
            return;
        }

        String label = displayFor(value);
        if (label != null && label.length() <= 4) {
            hintPaint.setColor(scale > 1.02f
                    ? settings.accentColor
                    : KeyboardKeyVisualClassifier.hintColorFor(settings, key));
            hintPaint.setTextSize(textSize * effectiveScale);
            hintPaint.setFakeBoldText(true);
            canvas.drawText(textPresentation(label), x, y, hintPaint);
        }
    }

    private void schedulePreviewPopupUpdate() {
        if (previewPopupUpdateScheduled) {
            return;
        }
        previewPopupUpdateScheduled = true;
        postOnAnimation(previewPopupUpdateRunnable);
    }

    private void updatePreviewPopup() {
        updatePreviewBubbles();
    }

    private void updatePreviewBubbles() {
        if (!settings.showBeginnerTooltipPreview || usesExtremeFloatingOverlay()) {
            releasedPreviewBubbles.clear();
            hidePreviewPopup();
            return;
        }
        long nowMs = SystemClock.uptimeMillis();
        pruneReleasedPreviewBubbles(nowMs);
        previewOverlaySpecs.clear();
        int specIndex = 0;
        for (PreviewBubbleAnimation bubble : releasedPreviewBubbles) {
            PreviewOverlaySpec spec = previewBubbleSpec(
                    bubble,
                    nowMs,
                    pooledPreviewOverlaySpec(specIndex++));
            if (spec != null) {
                previewOverlaySpecs.add(spec);
            }
        }
        for (TouchState state : activeTouches) {
            PreviewBubbleAnimation bubble = previewBubbleForTouch(state, nowMs);
            if (bubble != null) {
                PreviewOverlaySpec spec = previewBubbleSpec(
                        bubble,
                        nowMs,
                        pooledPreviewOverlaySpec(specIndex++));
                if (spec != null) {
                    previewOverlaySpecs.add(spec);
                }
            }
        }
        if (previewOverlayListener == null) {
            return;
        }
        previewOverlayListener.accept(previewOverlaySpecs);
    }

    private PreviewOverlaySpec pooledPreviewOverlaySpec(int index) {
        while (previewOverlaySpecPool.size() <= index) {
            previewOverlaySpecPool.add(new PreviewOverlaySpec());
        }
        return previewOverlaySpecPool.get(index);
    }

    private PreviewOverlaySpec previewBubbleSpec(
            PreviewBubbleAnimation bubble,
            long nowMs,
            PreviewOverlaySpec output) {
        overlayTextPaint.setTextSize(overlayTextSizeFor(bubble.label));
        overlayTextPaint.setTypeface(KeyboardTypefaceCatalog.typefaceFor(
                getContext(),
                settings.fontFamily,
                settings.primaryTextBold,
                settings.primaryTextItalic));
        int popupWidth = PreviewBubbleLayout.widthPx(
                overlayTextPaint.measureText(bubble.label),
                renderDp(PREVIEW_BUBBLE_MIN_WIDTH_DP),
                renderDp(PREVIEW_BUBBLE_MAX_WIDTH_DP),
                renderDp(PREVIEW_BUBBLE_HORIZONTAL_PADDING_DP));
        int popupHeight = renderDp(PREVIEW_BUBBLE_HEIGHT_DP);
        boolean motionEnabled = motionEffectsEnabled();
        float durationScale = motionDurationScale();
        float previewScaleX = bubble.scaleX(nowMs, motionEnabled, durationScale);
        float previewScaleY = bubble.scaleY(nowMs, motionEnabled, durationScale);
        int x = PreviewBubbleLayout.xPx(bubble.anchorCenterX, popupWidth, getWidth(), renderDp(2));
        int y = PreviewBubbleLayout.yPx(
                bubble.anchorTop,
                popupHeight,
                renderDp(PREVIEW_BUBBLE_TOP_GAP_DP));
        float alpha = bubble.alpha(nowMs, motionEnabled, durationScale);
        if (alpha <= 0f) {
            return null;
        }
        return output.set(
                bubble.label,
                x,
                y,
                popupWidth,
                popupHeight,
                overlayTextSizeFor(bubble.label),
                bubble.textColor,
                bubble.backgroundColor,
                bubble.borderColor,
                bubble.borderWidthPx,
                previewBubbleCornerRadius(),
                false,
                alpha,
                previewScaleX,
                previewScaleY,
                bubble.textScale(nowMs, motionEnabled, durationScale),
                0f,
                0f);
    }

    private PreviewBubbleAnimation previewBubbleForTouch(TouchState state, long nowMs) {
        if (state == null) {
            return null;
        }
        updatePreviewBubbleForTouch(state, false, nowMs);
        return state.previewBubble;
    }

    private void updatePreviewBubbleForTouch(TouchState state, boolean released, long nowMs) {
        String value = previewValueForTouch(state);
        String label = displayFor(value);
        KeySlot bubbleSlot = effectivePreviewKeySlot(state);
        if (label == null) {
            state.previewBubble = null;
            return;
        }
        String presentation = textPresentation(label);
        if (state.previewBubble == null) {
            state.previewBubble = previewBubbleSnapshot(
                    state,
                    bubbleSlot,
                    state.downTimeMs,
                    presentation,
                    released);
        } else {
            state.previewBubble.update(
                    presentation,
                    KeyboardKeyVisualClassifier.textColorFor(settings, bubbleSlot.key),
                    previewBubbleBackgroundFor(bubbleSlot),
                    settings.borderColor,
                    renderDp(settings.keyBorderWidthDp),
                    nowMs,
                    released);
        }
        if (released) {
            state.previewBubble.markReleased(nowMs);
        }
    }

    private void enqueuePreviewBubble(TouchState state) {
        if (!motionEffectsEnabled()) {
            return;
        }
        if (state.previewGeneration != previewGestureGeneration) {
            return;
        }
        long nowMs = SystemClock.uptimeMillis();
        updatePreviewBubbleForTouch(state, true, nowMs);
        PreviewBubbleAnimation bubble = state.previewBubble;
        if (bubble == null) {
            return;
        }
        releasedPreviewBubbles.remove(bubble);
        releasedPreviewBubbles.add(bubble);
        trimReleasedPreviewBubbles();
    }

    private void pruneReleasedPreviewBubbles(long nowMs) {
        boolean motionEnabled = motionEffectsEnabled();
        float durationScale = motionDurationScale();
        for (int i = releasedPreviewBubbles.size() - 1; i >= 0; i--) {
            if (releasedPreviewBubbles.get(i).expired(
                    nowMs,
                    motionEnabled,
                    durationScale)) {
                releasedPreviewBubbles.remove(i);
            }
        }
        if (!releasedPreviewBubbles.isEmpty()) {
            trimReleasedPreviewBubbles();
        }
    }

    private void fadeReleasedPreviewBubblesNear(KeySlot keySlot, long nowMs) {
        RectF anchor = keySlot.visualBounds();
        int minimumThresholdPx = renderDp(42);
        for (PreviewBubbleAnimation bubble : releasedPreviewBubbles) {
            if (PreviewBubbleLayout.nearAnchor(
                    bubble.anchorCenterX,
                    bubble.anchorTop,
                    anchor.centerX(),
                    anchor.top,
                    anchor.width(),
                    anchor.height(),
                    minimumThresholdPx)) {
                bubble.markSuperseded(nowMs);
            }
        }
    }

    private void trimReleasedPreviewBubbles() {
        while (releasedPreviewBubbles.size() > MAX_RELEASED_PREVIEW_BUBBLES) {
            releasedPreviewBubbles.remove(0);
        }
    }

    private PreviewBubbleAnimation previewBubbleSnapshot(
            TouchState state,
            KeySlot keySlot,
            long startTimeMs,
            String label,
            boolean released) {
        KeySlot safeSlot = keySlot == null ? state.keySlot : keySlot;
        RectF anchor = safeSlot.visualBounds();
        return new PreviewBubbleAnimation(
                label,
                anchor.centerX(),
                anchor.top,
                KeyboardKeyVisualClassifier.textColorFor(settings, safeSlot.key),
                previewBubbleBackgroundFor(safeSlot),
                settings.borderColor,
                renderDp(settings.keyBorderWidthDp),
                startTimeMs,
                released);
    }

    private int previewBubbleCornerRadius() {
        return PreviewBubbleLayout.cornerRadiusPx(
                renderDp(settings.keyRoundnessDp),
                settings.visualEffects.angularPreviewBubble,
                renderDp(5),
                renderDp(16),
                renderDp(22));
    }

    private void hidePreviewPopup() {
        if (previewOverlayListener != null) {
            previewOverlayListener.accept(Collections.emptyList());
        }
    }

    private String previewValueForTouch(TouchState state) {
        if (state == null) {
            return null;
        }
        KeySlot keySlot = effectivePreviewKeySlot(state);
        if (state.activeAction == GestureAction.LONG_PRESS
                && keySlot != null
                && keySlot.key.longPress == null
                && repeatableValue(keySlot.key.tap) != null) {
            return keySlot.key.tap;
        }
        if (keySlot == null) {
            return null;
        }
        String value = state.oneFinger.active()
                ? keySlot.key.mappedValueFor(state.activeAction)
                : keySlot.key.valueFor(state.activeAction);
        return previewValueWithShift(value);
    }

    private KeySlot effectivePreviewKeySlot(TouchState state) {
        if (state != null && state.oneFinger.active()) {
            return state.oneFinger.keySelected() ? state.oneFinger.targetSlot : null;
        }
        return state == null ? null : state.keySlot;
    }

    private GestureState gestureStateForKeySlot(TouchState state, KeySlot keySlot) {
        if (state != null && state.oneFinger.targetSlot == keySlot) {
            return state.oneFinger.gestureState;
        }
        return state == null ? new GestureState() : state.gestureState;
    }

    private String previewValueWithShift(String value) {
        if (settings.keyboardMode == KeyboardMode.ENGLISH
                && englishShiftActive
                && isSingleAsciiLetter(value)) {
            return value.toUpperCase(Locale.US);
        }
        return value;
    }

    private void drawOverlayItem(
            Canvas canvas,
            String value,
            float centerX,
            float centerY,
            boolean selected,
            float width,
            float height) {
        String label = displayFor(value);
        if (label == null) {
            return;
        }

        overlayItemScratch.set(
                centerX - width / 2f,
                centerY - height / 2f,
                centerX + width / 2f,
                centerY + height / 2f);
        overlayPaint.setColor(selected ? settings.keyPressedColor : settings.keyIdleColor);
        canvas.drawRoundRect(overlayItemScratch, renderDp(6), renderDp(6), overlayPaint);
        drawBorderShape(canvas, overlayItemScratch, null);
        int icon = isReservedPhraseCommand(value) ? KeyIcon.NONE : KeyIcon.forCommand(value);
        if (icon == KeyIcon.NONE) {
            overlayTextPaint.setColor(settings.accentColor);
            String paintLabel = textPresentation(label);
            overlayTextPaint.setTextSize(overlayTextSizeFor(paintLabel));
            canvas.drawText(paintLabel, centerX, centerY - textCenterOffset(overlayTextPaint), overlayTextPaint);
        } else {
            drawIconCentered(
                    canvas,
                    icon,
                    overlayItemScratch.centerX(),
                    overlayItemScratch.centerY(),
                    overlayIconSize(),
                    selected);
        }
    }

    private int iconFor(GestureKey key) {
        if (isShiftKey(key) && englishCapsLocked) {
            return KeyIcon.CAPS_LOCK;
        }
        return key.icon;
    }

    private boolean isShiftKey(GestureKey key) {
        return KeyboardCommands.CMD_SHIFT_ONCE.equals(key.tap);
    }

    private boolean isSpaceKey(GestureKey key) {
        return key != null && KeyboardCommands.CMD_SPACE.equals(key.tap);
    }

    private boolean isRemoteMetaLocked(GestureKey key) {
        int meta = remoteMetaForKey(key);
        return meta != 0 && (remoteLockedMetaState & meta) == meta;
    }

    private boolean isRemoteMetaPending(GestureKey key) {
        int meta = remoteMetaForKey(key);
        return meta != 0 && (remotePendingMetaState & meta) == meta;
    }

    private int remoteMetaForKey(GestureKey key) {
        if (key == null) {
            return 0;
        }
        if (KeyboardCommands.CMD_REMOTE_CTRL_LATCH.equals(key.tap)) {
            return KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON;
        }
        if (KeyboardCommands.CMD_REMOTE_WIN_LATCH.equals(key.tap)) {
            return KeyEvent.META_META_ON | KeyEvent.META_META_LEFT_ON;
        }
        if (KeyboardCommands.CMD_REMOTE_ALT_LATCH.equals(key.tap)) {
            return KeyEvent.META_ALT_ON | KeyEvent.META_ALT_LEFT_ON;
        }
        return 0;
    }

    private String displayLabelForKey(GestureKey key) {
        if (englishShiftActive && isEnglishLetterKey(key)) {
            return key.label.toUpperCase(Locale.US);
        }
        return key.label;
    }

    private boolean isEnglishLetterKey(GestureKey key) {
        return key != null
                && isSingleAsciiLetter(key.label)
                && isSingleAsciiLetter(key.tap)
                && isSingleAsciiLetter(key.upSlide);
    }

    private boolean isAdditionalNumberRowKey(GestureKey key) {
        return key != null
                && key.tap != null
                && key.tap.length() == 1
                && key.tap.charAt(0) >= '0'
                && key.tap.charAt(0) <= '9';
    }

    private boolean isRejectedPalmTouch(MotionEvent event, int pointerIndex) {
        if (!palmRejectionEnabled || event == null || pointerIndex < 0 || pointerIndex >= event.getPointerCount()) {
            return false;
        }
        int toolType = event.getToolType(pointerIndex);
        if (toolType == TOOL_TYPE_PALM) {
            return true;
        }
        if (toolType != MotionEvent.TOOL_TYPE_FINGER && toolType != MotionEvent.TOOL_TYPE_UNKNOWN) {
            return false;
        }
        float touchMajor = event.getTouchMajor(pointerIndex);
        return touchMajor > Math.max(renderDp(42), getHeight() * 0.16f);
    }

    private boolean isSingleAsciiLetter(String value) {
        if (value == null || value.length() != 1) {
            return false;
        }
        char c = value.charAt(0);
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    }

    private void drawKeyIcon(Canvas canvas, GestureKey key, int icon, RectF bounds, boolean selected) {
        String packId = ModifierIconCatalog.effectivePackId(settings);
        if (ModifierIconCatalog.rendersCustomGlyphs(packId)
                && drawModifierPackIcon(canvas, key, icon, bounds, selected, packId)) {
            return;
        }
        float cy = bounds.centerY();
        if (icon == KeyIcon.SPACE) {
            cy += Math.min(renderDp(5), bounds.height() * 0.09f);
        }
        drawIconCentered(
                canvas,
                icon,
                bounds.centerX(),
                cy,
                keyIconSize(),
                ModifierIconCatalog.colorForEffectivePack(
                        settings,
                        KeyboardKeyVisualClassifier.iconColorFor(settings, key, selected)));
    }

    private boolean drawModifierPackIcon(
            Canvas canvas,
            GestureKey key,
            int icon,
            RectF bounds,
            boolean selected,
            String packId) {
        int color = KeyboardKeyVisualClassifier.iconColorFor(settings, key, selected);
        if (ModifierIconCatalog.isDotsLinePack(packId)) {
            drawDotsLineModifierIcon(canvas, icon, bounds, color);
            return true;
        }
        if (ModifierIconCatalog.isMetropolisPack(packId)) {
            drawMetropolisModifierIcon(canvas, icon, bounds, color);
            return true;
        }
        return false;
    }

    private void drawDotsLineModifierIcon(Canvas canvas, int icon, RectF bounds, int color) {
        if (icon == KeyIcon.SPACE) {
            drawVividSpacebarDots(canvas, bounds);
            return;
        }
        if (isSingleDotModifierIcon(icon)) {
            drawSingleModifierDot(canvas, bounds, color);
            return;
        }
        drawModifierLine(canvas, bounds, color, dotsLineSidePaddingRatio(icon));
    }

    private float dotsLineSidePaddingRatio(int icon) {
        if (icon == KeyIcon.BACKSPACE || icon == KeyIcon.SHIFT || icon == KeyIcon.CAPS_LOCK) {
            return 0.30f;
        }
        if (icon == KeyIcon.OPTIONS
                || icon == KeyIcon.SETTINGS
                || icon == KeyIcon.ENTER
                || icon == KeyIcon.DONE
                || icon == KeyIcon.NEXT) {
            return 0.39f;
        }
        return 0.34f;
    }

    private boolean isLineDotModifierIcon(int icon) {
        return icon == KeyIcon.BACKSPACE
                || icon == KeyIcon.ENTER
                || icon == KeyIcon.DONE
                || icon == KeyIcon.NEXT
                || icon == KeyIcon.SETTINGS
                || icon == KeyIcon.SHIFT
                || icon == KeyIcon.CAPS_LOCK;
    }

    private boolean isSingleDotModifierIcon(int icon) {
        return icon == KeyIcon.LANGUAGE
                || icon == KeyIcon.RESERVED;
    }

    private float dotRadiusFor(RectF bounds) {
        return DecorativeGlyphCatalog.dotRadiusForKeyHeight(bounds.height(), renderDp(2.1f));
    }

    private float dotsLineWeightFor(RectF bounds) {
        return DecorativeGlyphCatalog.lineWeightForDotRadius(dotRadiusFor(bounds));
    }

    private void drawDotRow(
            Canvas canvas,
            RectF bounds,
            int count,
            float radius,
            int color,
            float sidePaddingRatio) {
        iconPaint.setColor(color);
        iconPaint.setStyle(Paint.Style.FILL);
        float left = bounds.left + bounds.width() * sidePaddingRatio;
        float right = bounds.right - bounds.width() * sidePaddingRatio;
        if (count <= 1 || right <= left) {
            canvas.drawCircle(bounds.centerX(), bounds.centerY(), radius, iconPaint);
            return;
        }
        float step = (right - left) / (count - 1);
        for (int i = 0; i < count; i++) {
            canvas.drawCircle(left + step * i, bounds.centerY(), radius, iconPaint);
        }
    }

    private void drawModifierLine(Canvas canvas, RectF bounds, int color, float sidePaddingRatio) {
        iconPaint.setColor(color);
        iconPaint.setStyle(Paint.Style.STROKE);
        iconPaint.setStrokeCap(Paint.Cap.ROUND);
        iconPaint.setStrokeWidth(dotsLineWeightFor(bounds));
        float left = bounds.left + bounds.width() * sidePaddingRatio;
        float right = bounds.right - bounds.width() * sidePaddingRatio;
        canvas.drawLine(left, bounds.centerY(), right, bounds.centerY(), iconPaint);
    }

    private void drawSingleModifierDot(Canvas canvas, RectF bounds, int color) {
        iconPaint.setColor(color);
        iconPaint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(bounds.centerX(), bounds.centerY(), dotRadiusFor(bounds), iconPaint);
    }

    private void drawVividSpacebarDots(Canvas canvas, RectF bounds) {
        float radius = dotRadiusFor(bounds);
        float gap = DecorativeGlyphCatalog.spaceDotGap(radius, renderDp(3.2f));
        float totalWidth = radius * 2f * VIVID_SPACEBAR_DOT_COLORS.length
                + gap * (VIVID_SPACEBAR_DOT_COLORS.length - 1);
        float x = bounds.centerX() - totalWidth / 2f + radius;
        iconPaint.setStyle(Paint.Style.FILL);
        for (int color : VIVID_SPACEBAR_DOT_COLORS) {
            iconPaint.setColor(color);
            canvas.drawCircle(x, bounds.centerY(), radius, iconPaint);
            x += radius * 2f + gap;
        }
    }

    private void drawMetropolisModifierIcon(Canvas canvas, int icon, RectF bounds, int color) {
        float cy = bounds.centerY();
        if (icon == KeyIcon.SPACE) {
            cy += Math.min(renderDp(5), bounds.height() * 0.09f);
        }
        drawIconCentered(canvas, icon, bounds.centerX(), cy, keyIconSize(), color);
    }

    private void drawDottedLine(Canvas canvas, float left, float right, float cy, float radius, int color) {
        iconPaint.setStyle(Paint.Style.FILL);
        iconPaint.setColor(color);
        int count = Math.max(3, Math.round((right - left) / Math.max(renderDp(7), radius * 3.4f)));
        if (count == 1) {
            canvas.drawCircle((left + right) / 2f, cy, radius, iconPaint);
            return;
        }
        for (int i = 0; i < count; i++) {
            float t = count == 1 ? 0.5f : (float) i / (float) (count - 1);
            canvas.drawCircle(left + (right - left) * t, cy, radius, iconPaint);
        }
        iconPaint.setStyle(Paint.Style.STROKE);
    }

    private void drawMetropolisEndDots(Canvas canvas, float x, float y, int color) {
        iconPaint.setStyle(Paint.Style.FILL);
        iconPaint.setColor(color);
        float radius = renderDp(2.2f);
        canvas.drawCircle(x, y, radius, iconPaint);
        iconPaint.setStyle(Paint.Style.STROKE);
    }

    private float textSizeForPaint(Paint paint, String text, float maxWidth, float maxHeight, float startSize) {
        float minSize = renderSp(8);
        float size = startSize;
        while (size > minSize) {
            paint.setTextSize(size);
            paint.getFontMetrics(fontMetricsScratch);
            if (paint.measureText(text) <= maxWidth
                    && fontMetricsScratch.descent - fontMetricsScratch.ascent <= maxHeight) {
                return size;
            }
            size -= 1f;
        }
        return minSize;
    }

    private void drawModifierStateIndicator(Canvas canvas, RectF bounds, boolean pendingOnly) {
        float radius = Math.min(renderDp(5.2f), bounds.height() * 0.085f);
        float cx = (bounds.centerX() + bounds.right) / 2f;
        cx = Math.min(bounds.right - radius - renderDp(6), cx);
        float cy = bounds.centerY() - keyIconSize() * 1.08f - renderDp(1);
        cy = Math.max(bounds.top + radius + Math.min(renderDp(4), bounds.height() * 0.07f), cy);
        int color = KeyboardKeyVisualClassifier.shiftIndicatorColorFor(settings);
        iconPaint.setColor(color);
        if (pendingOnly) {
            iconPaint.setStyle(Paint.Style.STROKE);
            iconPaint.setStrokeWidth(Math.max(renderDp(1.4f), radius * 0.32f));
            canvas.drawCircle(cx, cy, radius, iconPaint);
            iconPaint.setStyle(Paint.Style.FILL);
            return;
        }
        iconPaint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(cx, cy, radius, iconPaint);
        iconPaint.setColor(KeyboardColorMath.contrastTextColor(color, 150));
        canvas.drawCircle(cx, cy, Math.max(1f, radius * 0.38f), iconPaint);
    }

    private void drawIconCentered(
            Canvas canvas,
            int icon,
            float cx,
            float cy,
            float size,
            boolean selected) {
        int iconColor = selected ? settings.accentColor : settings.secondaryColor;
        drawIconCentered(canvas, icon, cx, cy, size, iconColor);
    }

    private void drawIconCentered(
            Canvas canvas,
            int icon,
            float cx,
            float cy,
            float size,
            int iconColor) {
        float left = cx - size / 2f;
        float top = cy - size / 2f;
        float right = cx + size / 2f;
        float bottom = cy + size / 2f;

        iconGeometryScratch.set(left, top, right, bottom);
        if (iconRegistry.draw(canvas, icon, iconGeometryScratch, iconColor)) {
            return;
        }

        iconPaint.setColor(iconColor);
        iconPaint.setStrokeWidth(Math.max(renderDp(1.5f), size / 10f));
        iconPaint.setStyle(Paint.Style.STROKE);

        switch (icon) {
            case KeyIcon.OPTIONS:
                drawOptionsIcon(canvas, left, top, right, bottom);
                break;
            case KeyIcon.RESERVED:
                drawBookmarkIcon(canvas, left, top, right, bottom);
                break;
            case KeyIcon.SPACE:
                drawSpaceIcon(canvas, left, top, right, bottom);
                break;
            case KeyIcon.LANGUAGE:
                drawLanguageIcon(canvas, left, top, right, bottom);
                break;
            case KeyIcon.SEARCH:
                drawSearchIcon(canvas, left, top, right, bottom);
                break;
            case KeyIcon.DONE:
                drawDoneIcon(canvas, left, top, right, bottom);
                break;
            case KeyIcon.NEXT:
                drawNextIcon(canvas, left, top, right, bottom);
                break;
            case KeyIcon.SHIFT:
            case KeyIcon.CAPS_LOCK:
                drawShiftIcon(canvas, left, top, right, bottom, icon == KeyIcon.CAPS_LOCK);
                break;
            case KeyIcon.BACKSPACE:
                drawBackspaceIcon(canvas, left, top, right, bottom);
                break;
            case KeyIcon.HIDE:
                drawHideIcon(canvas, left, top, right, bottom);
                break;
            case KeyIcon.SETTINGS:
                drawSettingsIcon(canvas, left, top, right, bottom);
                break;
            case KeyIcon.MOVE_LEFT:
                drawArrowIcon(canvas, left, top, right, bottom, false);
                break;
            case KeyIcon.MOVE_RIGHT:
                drawArrowIcon(canvas, left, top, right, bottom, true);
                break;
            case KeyIcon.CLIPBOARD:
                drawClipboardIcon(canvas, left, top, right, bottom);
                break;
            case KeyIcon.MICROPHONE:
                drawMicrophoneIcon(canvas, left, top, right, bottom);
                break;
            case KeyIcon.UNDO:
                drawUndoIcon(canvas, left, top, right, bottom);
                break;
            case KeyIcon.TOOLS:
                drawToolsIcon(canvas, left, top, right, bottom);
                break;
            case KeyIcon.ENTER:
            default:
                drawEnterIcon(canvas, left, top, right, bottom);
                break;
        }
    }

    private void drawOptionsIcon(Canvas canvas, float left, float top, float right, float bottom) {
        float third = (bottom - top) / 3f;
        for (int i = 0; i < 3; i++) {
            float y = top + third * (i + 0.5f);
            canvas.drawLine(left, y, right, y, iconPaint);
        }
        canvas.drawCircle(left + (right - left) * 0.35f, top + third * 0.5f, renderDp(2.5f), iconPaint);
        canvas.drawCircle(left + (right - left) * 0.7f, top + third * 1.5f, renderDp(2.5f), iconPaint);
        canvas.drawCircle(left + (right - left) * 0.5f, top + third * 2.5f, renderDp(2.5f), iconPaint);
    }

    private void drawBookmarkIcon(Canvas canvas, float left, float top, float right, float bottom) {
        iconPathScratch.reset();
        iconPathScratch.moveTo(left + (right - left) * 0.25f, top);
        iconPathScratch.lineTo(right - (right - left) * 0.25f, top);
        iconPathScratch.lineTo(right - (right - left) * 0.25f, bottom);
        iconPathScratch.lineTo((left + right) / 2f, bottom - (bottom - top) * 0.22f);
        iconPathScratch.lineTo(left + (right - left) * 0.25f, bottom);
        iconPathScratch.close();
        canvas.drawPath(iconPathScratch, iconPaint);
    }

    private void drawClipboardIcon(Canvas canvas, float left, float top, float right, float bottom) {
        float width = right - left;
        float height = bottom - top;
        iconGeometryScratch.set(
                left + width * 0.22f,
                top + height * 0.22f,
                right - width * 0.18f,
                bottom - height * 0.10f);
        canvas.drawRoundRect(iconGeometryScratch, width * 0.08f, width * 0.08f, iconPaint);
        iconSecondaryGeometryScratch.set(
                left + width * 0.38f,
                top + height * 0.08f,
                right - width * 0.34f,
                top + height * 0.30f);
        canvas.drawRoundRect(iconSecondaryGeometryScratch, width * 0.06f, width * 0.06f, iconPaint);
        float lineLeft = iconGeometryScratch.left + width * 0.16f;
        float lineRight = iconGeometryScratch.right - width * 0.14f;
        canvas.drawLine(lineLeft, iconGeometryScratch.top + height * 0.32f, lineRight, iconGeometryScratch.top + height * 0.32f, iconPaint);
        canvas.drawLine(lineLeft, iconGeometryScratch.top + height * 0.52f, lineRight, iconGeometryScratch.top + height * 0.52f, iconPaint);
    }

    private void drawMicrophoneIcon(Canvas canvas, float left, float top, float right, float bottom) {
        float width = right - left;
        float height = bottom - top;
        iconGeometryScratch.set(
                left + width * 0.36f,
                top + height * 0.08f,
                right - width * 0.36f,
                top + height * 0.58f);
        canvas.drawRoundRect(iconGeometryScratch, width * 0.14f, width * 0.14f, iconPaint);
        iconPathScratch.reset();
        iconPathScratch.moveTo(left + width * 0.24f, top + height * 0.42f);
        iconPathScratch.cubicTo(
                left + width * 0.24f,
                top + height * 0.72f,
                right - width * 0.24f,
                top + height * 0.72f,
                right - width * 0.24f,
                top + height * 0.42f);
        canvas.drawPath(iconPathScratch, iconPaint);
        canvas.drawLine((left + right) / 2f, top + height * 0.72f, (left + right) / 2f, bottom - height * 0.12f, iconPaint);
        canvas.drawLine(left + width * 0.34f, bottom - height * 0.12f, right - width * 0.34f, bottom - height * 0.12f, iconPaint);
    }

    private void drawUndoIcon(Canvas canvas, float left, float top, float right, float bottom) {
        float width = right - left;
        float height = bottom - top;
        iconPathScratch.reset();
        iconPathScratch.moveTo(left + width * 0.34f, top + height * 0.25f);
        iconPathScratch.lineTo(left + width * 0.16f, top + height * 0.43f);
        iconPathScratch.lineTo(left + width * 0.34f, top + height * 0.61f);
        canvas.drawPath(iconPathScratch, iconPaint);
        iconGeometryScratch.set(
                left + width * 0.20f,
                top + height * 0.24f,
                right - width * 0.14f,
                bottom - height * 0.12f);
        canvas.drawArc(iconGeometryScratch, 205f, 245f, false, iconPaint);
    }

    private void drawToolsIcon(Canvas canvas, float left, float top, float right, float bottom) {
        float width = right - left;
        float height = bottom - top;
        canvas.drawCircle(left + width * 0.30f, top + height * 0.30f, width * 0.08f, iconPaint);
        canvas.drawCircle(right - width * 0.30f, top + height * 0.30f, width * 0.08f, iconPaint);
        canvas.drawCircle(left + width * 0.30f, bottom - height * 0.30f, width * 0.08f, iconPaint);
        canvas.drawCircle(right - width * 0.30f, bottom - height * 0.30f, width * 0.08f, iconPaint);
        canvas.drawLine(left + width * 0.30f, top + height * 0.30f, right - width * 0.30f, bottom - height * 0.30f, iconPaint);
        canvas.drawLine(right - width * 0.30f, top + height * 0.30f, left + width * 0.30f, bottom - height * 0.30f, iconPaint);
    }

    private void drawSpaceIcon(Canvas canvas, float left, float top, float right, float bottom) {
        float y = bottom - (bottom - top) * 0.25f;
        canvas.drawLine(left, y, right, y, iconPaint);
        canvas.drawLine(left, y, left, y - (bottom - top) * 0.25f, iconPaint);
        canvas.drawLine(right, y, right, y - (bottom - top) * 0.25f, iconPaint);
    }

    private void drawLanguageIcon(Canvas canvas, float left, float top, float right, float bottom) {
        iconGeometryScratch.set(left, top, right, bottom);
        canvas.drawOval(iconGeometryScratch, iconPaint);
        canvas.drawLine(left, (top + bottom) / 2f, right, (top + bottom) / 2f, iconPaint);
        iconGeometryScratch.set(
                left + (right - left) * 0.28f,
                top,
                right - (right - left) * 0.28f,
                bottom);
        canvas.drawOval(iconGeometryScratch, iconPaint);
    }

    private void drawEnterIcon(Canvas canvas, float left, float top, float right, float bottom) {
        float midY = (top + bottom) / 2f;
        canvas.drawLine(right, top, right, midY, iconPaint);
        canvas.drawLine(right, midY, left, midY, iconPaint);
        canvas.drawLine(left, midY, left + (right - left) * 0.25f, top + (bottom - top) * 0.32f, iconPaint);
        canvas.drawLine(left, midY, left + (right - left) * 0.25f, bottom - (bottom - top) * 0.32f, iconPaint);
    }

    private void drawSearchIcon(Canvas canvas, float left, float top, float right, float bottom) {
        float radius = (right - left) * 0.28f;
        float cx = left + (right - left) * 0.42f;
        float cy = top + (bottom - top) * 0.42f;
        canvas.drawCircle(cx, cy, radius, iconPaint);
        canvas.drawLine(cx + radius * 0.7f, cy + radius * 0.7f, right, bottom, iconPaint);
    }

    private void drawDoneIcon(Canvas canvas, float left, float top, float right, float bottom) {
        canvas.drawLine(left, (top + bottom) / 2f, left + (right - left) * 0.4f, bottom, iconPaint);
        canvas.drawLine(left + (right - left) * 0.4f, bottom, right, top, iconPaint);
    }

    private void drawNextIcon(Canvas canvas, float left, float top, float right, float bottom) {
        drawArrowIcon(canvas, left, top, right - (right - left) * 0.18f, bottom, true);
        canvas.drawLine(right, top, right, bottom, iconPaint);
    }

    private void drawShiftIcon(Canvas canvas, float left, float top, float right, float bottom, boolean locked) {
        iconPathScratch.reset();
        float midX = (left + right) / 2f;
        iconPathScratch.moveTo(midX, top);
        iconPathScratch.lineTo(right, top + (bottom - top) * 0.45f);
        iconPathScratch.lineTo(right - (right - left) * 0.28f, top + (bottom - top) * 0.45f);
        iconPathScratch.lineTo(right - (right - left) * 0.28f, bottom - (locked ? (bottom - top) * 0.2f : 0));
        iconPathScratch.lineTo(left + (right - left) * 0.28f, bottom - (locked ? (bottom - top) * 0.2f : 0));
        iconPathScratch.lineTo(left + (right - left) * 0.28f, top + (bottom - top) * 0.45f);
        iconPathScratch.lineTo(left, top + (bottom - top) * 0.45f);
        iconPathScratch.close();
        canvas.drawPath(iconPathScratch, iconPaint);
        if (locked) {
            canvas.drawLine(left + (right - left) * 0.22f, bottom, right - (right - left) * 0.22f, bottom, iconPaint);
        }
    }

    private void drawBackspaceIcon(Canvas canvas, float left, float top, float right, float bottom) {
        iconPathScratch.reset();
        iconPathScratch.moveTo(left + (right - left) * 0.28f, top);
        iconPathScratch.lineTo(right, top);
        iconPathScratch.lineTo(right, bottom);
        iconPathScratch.lineTo(left + (right - left) * 0.28f, bottom);
        iconPathScratch.lineTo(left, (top + bottom) / 2f);
        iconPathScratch.close();
        canvas.drawPath(iconPathScratch, iconPaint);
        canvas.drawLine(left + (right - left) * 0.45f, top + (bottom - top) * 0.35f,
                right - (right - left) * 0.18f, bottom - (bottom - top) * 0.35f, iconPaint);
        canvas.drawLine(right - (right - left) * 0.18f, top + (bottom - top) * 0.35f,
                left + (right - left) * 0.45f, bottom - (bottom - top) * 0.35f, iconPaint);
    }

    private void drawHideIcon(Canvas canvas, float left, float top, float right, float bottom) {
        iconGeometryScratch.set(left, top, right, top + (bottom - top) * 0.58f);
        canvas.drawRect(iconGeometryScratch, iconPaint);
        float cell = (right - left) / 4f;
        for (int i = 1; i < 4; i++) {
            canvas.drawLine(left + cell * i, iconGeometryScratch.top, left + cell * i, iconGeometryScratch.bottom, iconPaint);
        }
        canvas.drawLine((left + right) / 2f, iconGeometryScratch.bottom + (bottom - top) * 0.12f,
                (left + right) / 2f, bottom, iconPaint);
        canvas.drawLine((left + right) / 2f, bottom, left + (right - left) * 0.35f,
                bottom - (bottom - top) * 0.16f, iconPaint);
        canvas.drawLine((left + right) / 2f, bottom, right - (right - left) * 0.35f,
                bottom - (bottom - top) * 0.16f, iconPaint);
    }

    private void drawSettingsIcon(Canvas canvas, float left, float top, float right, float bottom) {
        float cx = (left + right) / 2f;
        float cy = (top + bottom) / 2f;
        float radius = (right - left) * 0.25f;
        canvas.drawCircle(cx, cy, radius, iconPaint);
        canvas.drawCircle(cx, cy, radius * 0.42f, iconPaint);
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2 * i / 8.0;
            float sx = cx + (float) Math.cos(angle) * radius;
            float sy = cy + (float) Math.sin(angle) * radius;
            float ex = cx + (float) Math.cos(angle) * radius * 1.35f;
            float ey = cy + (float) Math.sin(angle) * radius * 1.35f;
            canvas.drawLine(sx, sy, ex, ey, iconPaint);
        }
    }

    private void drawArrowIcon(Canvas canvas, float left, float top, float right, float bottom, boolean rightward) {
        float midY = (top + bottom) / 2f;
        float headX = rightward ? right : left;
        float tailX = rightward ? left : right;
        canvas.drawLine(tailX, midY, headX, midY, iconPaint);
        float dir = rightward ? -1f : 1f;
        canvas.drawLine(headX, midY, headX + dir * (right - left) * 0.28f, top, iconPaint);
        canvas.drawLine(headX, midY, headX + dir * (right - left) * 0.28f, bottom, iconPaint);
    }

    private void drawKeyShape(Canvas canvas, RectF bounds, Paint paint) {
        float radius = KeyboardShapeMetrics.cornerRadiusPx(
                settings.keyRoundnessDp,
                bounds.width(),
                bounds.height());
        if (paint.getStyle() == Paint.Style.STROKE) {
            radius = Math.max(0f, radius - paint.getStrokeWidth() / 2f);
        }
        if (radius <= 0f) {
            canvas.drawRect(bounds, paint);
        } else {
            canvas.drawRoundRect(bounds, radius, radius, paint);
        }
    }

    private KeySlot findKey(float x, float y) {
        boolean englishMode = settings.keyboardMode == KeyboardMode.ENGLISH;
        if (englishMode) {
            KeySlot directVisualHit = findDirectVisualKey(x, y);
            if (directVisualHit != null) {
                return directVisualHit;
            }
        }
        return TouchResolver.resolve(
                keySlots,
                x,
                y,
                dp(settings.hitSlopDp),
                dp(settings.touchYOffsetDp),
                englishMode ? 0f : dp(touchBias.xDp),
                englishMode ? 0f : dp(touchBias.yDp));
    }

    private KeySlot findXrVisualKey(float x, float y) {
        if (!Float.isFinite(x) || !Float.isFinite(y)
                || x < 0f || y < 0f || x >= getWidth() || y >= getHeight()) return null;
        KeySlot direct = findDirectVisualKey(x, y);
        if (direct != null || !xrMagneticFocus) return direct;
        float density = getResources().getDisplayMetrics().density;
        return XrMagneticFocus.resolveGap(keySlots, xrHoverKey, x, y,
                xrMagneticRadiusDp * density, 2f * density);
    }

    private KeySlot findDirectVisualKey(float x, float y) {
        KeySlot best = null;
        float bestDistance = Float.MAX_VALUE;
        for (KeySlot keySlot : keySlots) {
            if (!keySlot.visualContains(x, y)) {
                continue;
            }
            float distance = keySlot.distanceSquaredTo(x, y);
            if (distance < bestDistance) {
                best = keySlot;
                bestDistance = distance;
            }
        }
        return best;
    }

    private String longPressRepeatValue(GestureKey key) {
        if (key == null) {
            return null;
        }
        if (isDeleteKey(key)) {
            return KeyboardCommands.CMD_DELETE;
        }
        if (!isInputRepeatKey(key)) {
            return null;
        }
        String longPressValue = key.valueFor(GestureAction.LONG_PRESS);
        if (isRepeatableInputText(longPressValue)) {
            return longPressValue;
        }
        return repeatableValue(key.tap);
    }

    private String repeatableValue(String value) {
        if (KeyboardCommands.CMD_DELETE.equals(value)
                || KeyboardCommands.CMD_SPACE.equals(value)
                || KeyboardCommands.CMD_MOVE_LEFT.equals(value)
                || KeyboardCommands.CMD_MOVE_RIGHT.equals(value)
                || KeyboardCommands.CMD_DINGUL_CENTER_VOWEL.equals(value)
                || KeyboardCommands.CMD_DINGUL_WIDE_VOWEL.equals(value)) {
            return value;
        }
        if (isRepeatableInputText(value)) {
            return value;
        }
        return null;
    }

    private boolean isInputRepeatKey(GestureKey key) {
        return key != null
                && (isRepeatableInputText(key.tap)
                || KeyboardCommands.CMD_SPACE.equals(key.tap)
                || KeyboardCommands.CMD_DINGUL_CENTER_VOWEL.equals(key.tap)
                || KeyboardCommands.CMD_DINGUL_WIDE_VOWEL.equals(key.tap));
    }

    private boolean isRepeatableInputText(String value) {
        return value != null && !value.isEmpty() && !KeyboardCommands.isCommand(value);
    }

    private boolean isCursorMove(String value) {
        return KeyboardCommands.CMD_MOVE_LEFT.equals(value)
                || KeyboardCommands.CMD_MOVE_RIGHT.equals(value);
    }

    private boolean isDeleteKey(GestureKey key) {
        return key != null && KeyboardCommands.CMD_DELETE.equals(key.tap);
    }

    private boolean shouldShowSlideHints() {
        if (xrGestureActive()) return true;
        return settings.keyboardMode == KeyboardMode.ENGLISH
                ? settings.showEnglishSlideHints
                : settings.showHangulSlideHints;
    }

    private boolean drawsCustomModifierGlyph(GestureKey key, int icon) {
        if (key == null || icon == KeyIcon.NONE) {
            return false;
        }
        String pack = ModifierIconCatalog.effectivePackId(settings);
        return ModifierIconCatalog.rendersCustomGlyphs(pack);
    }

    private boolean shouldDrawSlideHintsForKey(GestureKey key, int icon) {
        if (key == null) {
            return false;
        }
        if (icon == KeyIcon.BACKSPACE || icon == KeyIcon.ENTER) {
            return false;
        }
        if (xrGestureActive()) return true;
        if (isSpaceKey(key)) {
            return showSpacebarSlideHints;
        }
        if (settings.keyboardMode == KeyboardMode.HANGUL) {
            boolean vowelKey = isHangulVowelHintKey(key);
            boolean consonantKey = isHangulConsonantHintKey(key);
            if (vowelKey && !showHangulVowelSlideHints) {
                return false;
            }
            if (consonantKey && !showHangulConsonantSlideHints) {
                return false;
            }
        }
        if (icon == KeyIcon.NONE) {
            return true;
        }
        return hasVisibleSlideHint(key.upSlide)
                || hasVisibleSlideHint(key.downSlide)
                || hasVisibleSlideHint(key.leftSlide)
                || hasVisibleSlideHint(key.rightSlide);
    }

    private boolean isHangulVowelHintKey(GestureKey key) {
        return key != null
                && (isDingulVowelCommand(key.tap)
                || isDingulVowelCommand(key.upSlide)
                || isDingulVowelCommand(key.downSlide)
                || isDingulVowelCommand(key.leftSlide)
                || isDingulVowelCommand(key.rightSlide)
                || hasHangulVowel(key.label)
                || hasHangulVowel(key.tap)
                || hasHangulVowel(key.upSlide)
                || hasHangulVowel(key.downSlide)
                || hasHangulVowel(key.leftSlide)
                || hasHangulVowel(key.rightSlide));
    }

    private boolean isHangulConsonantHintKey(GestureKey key) {
        return key != null
                && (hasHangulConsonant(key.label)
                || hasHangulConsonant(key.tap)
                || hasHangulConsonant(key.upSlide)
                || hasHangulConsonant(key.downSlide)
                || hasHangulConsonant(key.leftSlide)
                || hasHangulConsonant(key.rightSlide));
    }

    private boolean hasVisibleSlideHint(String value) {
        if (value == null || value.isEmpty() || KeyboardCommands.CMD_NOOP.equals(value)) {
            return false;
        }
        if (isReservedPhraseCommand(value)) {
            return false;
        }
        return displayFor(value) != null;
    }

    private String displayFor(String value) {
        if (isReservedPhraseCommand(value)) {
            String phrase = KeyboardPreferences.loadReservedPhraseForCommand(getContext(), value);
            return phrase == null || phrase.isEmpty() ? null : phrase;
        }
        return KeyboardCommandLabels.labelFor(getContext(), value);
    }

    private boolean isReservedPhraseCommand(String value) {
        return KeyboardCommands.CMD_RESERVED_PHRASES.equals(value)
                || KeyboardCommands.CMD_RESERVED_LEFT.equals(value)
                || KeyboardCommands.CMD_RESERVED_RIGHT.equals(value)
                || KeyboardCommands.CMD_RESERVED_UP.equals(value);
    }

    private boolean isDingulVowelCommand(String value) {
        return KeyboardCommands.CMD_DINGUL_CENTER_VOWEL.equals(value)
                || KeyboardCommands.CMD_DINGUL_WIDE_VOWEL.equals(value);
    }

    private boolean hasHangulConsonant(String value) {
        if (value == null) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (HangulAutomata.isInitialConsonant(ch) || HangulAutomata.canBeFinalConsonant(ch)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasHangulVowel(String value) {
        if (value == null) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            if (HangulAutomata.isVowel(value.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    private String textPresentation(String label) {
        return "♥".equals(label) ? "♥\uFE0E" : label;
    }

    private float textCenterOffset(Paint paint) {
        paint.getFontMetrics(fontMetricsScratch);
        return (fontMetricsScratch.ascent + fontMetricsScratch.descent) / 2f;
    }

    private float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private float getDensity() {
        return getResources().getDisplayMetrics().density;
    }

    private float sp(float value) {
        return value * getResources().getDisplayMetrics().scaledDensity;
    }

    private int renderDp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density * renderScale());
    }

    private float renderSp(float value) {
        return value * getResources().getDisplayMetrics().scaledDensity * renderScale();
    }

    private float renderScale() {
        return compactPreviewRendering ? 0.62f : 1f;
    }

    private float keyIconSize() {
        return KeyboardIconSizing.keyIconSizePx(getDensity()) * renderScale();
    }

    private float hintIconSize() {
        return KeyboardIconSizing.hintIconSizePx(getDensity()) * renderScale();
    }

    private float overlayIconSize() {
        return KeyboardIconSizing.overlayIconSizePx(getDensity()) * renderScale();
    }

    @Override
    public GestureAction actionFor(GestureKey key, float dx, float dy) {
        return new GestureState().release(
                dx,
                dy,
                baseGestureThresholdPx(key),
                gestureThresholdPxFor(key, GestureAction.UP),
                gestureThresholdPxFor(key, GestureAction.DOWN),
                gestureThresholdPxFor(key, GestureAction.LEFT),
                gestureThresholdPxFor(key, GestureAction.RIGHT),
                axisDominanceRatioFor(key));
    }

    @Override
    public float thresholdPx(GestureKey key, GestureAction action) {
        return gestureThresholdPxFor(key, action);
    }

    @Override
    public GestureAction shadowActionFor(GestureKey key, float dx, float dy) {
        int threshold = shadowGestureThresholdPxFor(key);
        return new GestureState().release(
                dx,
                dy,
                threshold,
                threshold,
                threshold,
                threshold,
                threshold,
                axisDominanceRatioFor(key));
    }

    @Override
    public float shadowThresholdPx(GestureKey key, GestureAction action) {
        return shadowGestureThresholdPxFor(key);
    }

    @Override
    public boolean hasOutput(GestureKey key, GestureAction action) {
        String value = key == null ? null : key.mappedValueFor(action);
        return value != null && !value.isEmpty() && !KeyboardCommands.CMD_NOOP.equals(value);
    }

    private int baseGestureThresholdPx(GestureKey key) {
        return dp(GestureThresholdPolicy.baseThresholdDp(settings, key, dingulVowelGestureProfile));
    }

    private int gestureThresholdPxFor(GestureKey key, GestureAction action) {
        TouchBiasStore.Bias effectiveBias = settings.keyboardMode == KeyboardMode.ENGLISH
                ? null
                : touchBias;
        int thresholdDp = GestureThresholdPolicy.thresholdDp(
                settings,
                effectiveBias,
                key,
                action,
                dingulVowelGestureProfile);
        if (isSpaceKey(key) && (action == GestureAction.LEFT || action == GestureAction.RIGHT)) {
            thresholdDp = Math.max(thresholdDp, spacebarCursorDeadZoneDp);
        }
        if (touchBiasAutoCorrectionEnabled && isDingulTypingKey(key)) {
            thresholdDp += dingulTouchProfile.penaltyDp(codePoints(key.label), action);
            if (!redactTypingEventText) {
                thresholdDp += currentTypingCorrectionStats()
                        .thresholdAdjustmentDp(codePoints(key.label), action);
            }
        }
        return dp(Math.max(8, thresholdDp));
    }

    private int shadowGestureThresholdPxFor(GestureKey key) {
        int baseDp = GestureThresholdPolicy.baseThresholdDp(settings, key, dingulVowelGestureProfile);
        return dp(Math.max(8, Math.round(baseDp * 0.72f)));
    }

    private float axisDominanceRatioFor(GestureKey key) {
        if (!isDingulTypingKey(key)) {
            return 0f;
        }
        if (GestureThresholdPolicy.isDingulVowelGestureKeyForProfile(key)) {
            return dingulVowelGestureProfile.axisDominanceRatio;
        }
        return DINGUL_AXIS_DOMINANCE_RATIO;
    }

    @Override
    public boolean isDingulTypingKey(GestureKey key) {
        if (!activeLayoutIsDingul() || key == null) {
            return false;
        }
        if (KeyboardCommands.isCommand(key.tap) && !isDingulVowelCommand(key.tap)) {
            return false;
        }
        if (settings.keyboardMode == KeyboardMode.ENGLISH) {
            return key.icon == KeyIcon.NONE && !KeyboardCommands.isCommand(key.tap);
        }
        return isHangulConsonantHintKey(key) || isHangulVowelHintKey(key);
    }

    private boolean activeLayoutIsDingul() {
        if (keyboardSurface == KeyboardSurface.NUMPAD
                || keyboardSurface == KeyboardSurface.PHONEPAD
                || keyboardSurface == KeyboardSurface.DATEPAD
                || keyboardSurface == KeyboardSurface.PINPAD) {
            return false;
        }
        if (settings.remoteModeEnabled) {
            return false;
        }
        return layoutProfiles.activeIsDingul(settings.keyboardMode);
    }

    private KeyboardLayoutProfiles effectiveLayoutProfiles() {
        KeyboardLayoutProfiles safeProfiles = RuntimeDefaults.keyboardLayoutProfiles(layoutProfiles);
        return safeProfiles.effectiveForOneFingerInput(singleTapCommitModeEnabled);
    }

    private boolean activeHangulDingul() {
        return settings.keyboardMode == KeyboardMode.HANGUL && activeLayoutIsDingul();
    }

    private static final class TouchState {
        final int pointerId;
        final KeySlot keySlot;
        final GestureState gestureState = new GestureState();
        final float downX;
        final float downY;
        final long sequence;
        final long previewGeneration;
        final long downTimeMs;
        final boolean hitSlopResolved;
        final int baseThresholdPx;
        final int upThresholdPx;
        final int downThresholdPx;
        final int leftThresholdPx;
        final int rightThresholdPx;
        final float axisDominanceRatio;
        final OneFingerInputSession<KeySlot> oneFinger = new OneFingerInputSession<>();
        GestureAction activeAction = GestureAction.TAP;
        boolean longPressTriggered;
        boolean tapOutputAlreadyEmitted;
        long lockAnimationStartMs = -1;
        long longPressAnimationStartMs = -1;
        Runnable longPressRunnable;
        Runnable singleInputHoldCommitRunnable;
        Runnable singleInputCandidateSelectRunnable;
        PreviewBubbleAnimation previewBubble;

        TouchState(
                int pointerId,
                KeySlot keySlot,
                float downX,
                float downY,
                long sequence,
                long previewGeneration,
                long downTimeMs,
                boolean hitSlopResolved,
                int baseThresholdPx,
                int upThresholdPx,
                int downThresholdPx,
                int leftThresholdPx,
                int rightThresholdPx,
                float axisDominanceRatio) {
            this.pointerId = pointerId;
            this.keySlot = keySlot;
            this.downX = downX;
            this.downY = downY;
            this.sequence = sequence;
            this.previewGeneration = previewGeneration;
            this.downTimeMs = downTimeMs;
            this.hitSlopResolved = hitSlopResolved;
            this.baseThresholdPx = baseThresholdPx;
            this.upThresholdPx = upThresholdPx;
            this.downThresholdPx = downThresholdPx;
            this.leftThresholdPx = leftThresholdPx;
            this.rightThresholdPx = rightThresholdPx;
            this.axisDominanceRatio = axisDominanceRatio;
        }
    }

    private static final class PendingTouchOutput {
        final long sequence;
        final KeySlot keySlot;
        final GestureAction action;
        final String value;
        final float downX;
        final float downY;
        final float x;
        final float y;
        final long downTimeMs;
        final GestureAction fallbackAction;
        final KeySlot shadowKeySlot;
        final GestureAction shadowAction;
        final float shadowScore;
        final boolean shadowApplied;

        PendingTouchOutput(
                long sequence,
                KeySlot keySlot,
                GestureAction action,
                String value,
                float downX,
                float downY,
                float x,
                float y,
                long downTimeMs,
                GestureAction fallbackAction,
                KeySlot shadowKeySlot,
                GestureAction shadowAction,
                float shadowScore,
                boolean shadowApplied) {
            this.sequence = sequence;
            this.keySlot = keySlot;
            this.action = action == null ? GestureAction.TAP : action;
            this.value = value;
            this.downX = downX;
            this.downY = downY;
            this.x = x;
            this.y = y;
            this.downTimeMs = Math.max(0L, downTimeMs);
            this.fallbackAction = fallbackAction == null ? GestureAction.TAP : fallbackAction;
            this.shadowKeySlot = shadowKeySlot;
            this.shadowAction = shadowAction;
            this.shadowScore = shadowScore;
            this.shadowApplied = shadowApplied;
        }
    }

    private static final class ResolvedTouchOutput {
        final KeySlot keySlot;
        final GestureAction action;
        final GestureAction fallbackAction;
        final KeySlot shadowKeySlot;
        final GestureAction shadowAction;
        final float shadowScore;
        final boolean shadowApplied;

        ResolvedTouchOutput(
                KeySlot keySlot,
                GestureAction action,
                GestureAction fallbackAction,
                KeySlot shadowKeySlot,
                GestureAction shadowAction,
                float shadowScore,
                boolean shadowApplied) {
            this.keySlot = keySlot;
            this.action = action == null ? GestureAction.TAP : action;
            this.fallbackAction = fallbackAction == null ? GestureAction.TAP : fallbackAction;
            this.shadowKeySlot = shadowKeySlot;
            this.shadowAction = shadowAction;
            this.shadowScore = shadowScore;
            this.shadowApplied = shadowApplied;
        }
    }

    private static final class TypingProbeTouch {
        final float downX;
        final float downY;
        final float upX;
        final float upY;
        final RectF range;

        TypingProbeTouch(float downX, float downY, float upX, float upY, RectF range) {
            this.downX = downX;
            this.downY = downY;
            this.upX = upX;
            this.upY = upY;
            this.range = range;
        }
    }

    static final class KeySlot implements TouchResolver.Target, DingulSlideIntentResolver.Target,
            XrMagneticFocus.Target {
        final GestureKey key;
        final RectF bounds;
        final RectF hitBounds;
        final float gestureOriginX;
        final float gestureOriginY;
        final boolean ergonomicHitboxPriority;
        final boolean primaryBottomControl;
        final boolean compactSpecialColumn;
        final int edgeRailDirection;
        final float visualGap;
        final int bottomSpaceDirection;
        final boolean dingulMainKey;
        private final RectF resolvedVisualBounds;
        private final RectF resolvedHitBounds;
        LinearGradient idleFaceShader;
        LinearGradient acrylicSurfaceShader;

        KeySlot(
                GestureKey key,
                RectF bounds,
                RectF hitBounds,
                float gestureOriginX,
                float gestureOriginY,
                boolean ergonomicHitboxPriority,
                boolean primaryBottomControl,
                boolean compactSpecialColumn,
                int edgeRailDirection,
                float visualGap,
                int bottomSpaceDirection,
                boolean dingulMainKey) {
            this.key = key;
            this.bounds = bounds;
            this.hitBounds = hitBounds == null ? new RectF(bounds) : hitBounds;
            this.gestureOriginX = gestureOriginX;
            this.gestureOriginY = gestureOriginY;
            this.ergonomicHitboxPriority = ergonomicHitboxPriority;
            this.primaryBottomControl = primaryBottomControl;
            this.compactSpecialColumn = compactSpecialColumn;
            this.edgeRailDirection = edgeRailDirection < 0 ? -1 : (edgeRailDirection > 0 ? 1 : 0);
            this.visualGap = Math.max(0f, visualGap);
            this.bottomSpaceDirection = bottomSpaceDirection;
            this.dingulMainKey = dingulMainKey;
            this.resolvedVisualBounds = calculateVisualBounds();
            this.resolvedHitBounds = calculateHitBounds();
        }

        @Override
        public GestureKey key() {
            return key;
        }

        RectF visualBounds() {
            return resolvedVisualBounds;
        }

        @Override public float focusLeft() { return resolvedVisualBounds.left; }
        @Override public float focusTop() { return resolvedVisualBounds.top; }
        @Override public float focusRight() { return resolvedVisualBounds.right; }
        @Override public float focusBottom() { return resolvedVisualBounds.bottom; }

        @Override public boolean focusEligible() {
            // Never snap a near miss to delete, enter, options, or other commands.
            // Dingul vowel commands are ordinary text keys, not system actions.
            String value = key == null ? null : key.tap;
            return value != null && !value.isEmpty() && (!KeyboardCommands.isCommand(value)
                    || KeyboardCommands.CMD_DINGUL_CENTER_VOWEL.equals(value)
                    || KeyboardCommands.CMD_DINGUL_WIDE_VOWEL.equals(value));
        }

        private RectF calculateVisualBounds() {
            float insetY = Math.min(visualGap / 2f, bounds.height() * 0.18f);
            float insetX = Math.min(visualGap, bounds.width() * 0.32f);
            float left = bounds.left;
            float right = bounds.right;
            if (bottomSpaceDirection < 0) {
                left += insetX;
            } else if (bottomSpaceDirection > 0) {
                right -= insetX;
            }
            return new RectF(
                    left,
                    bounds.top + insetY,
                    right,
                    bounds.bottom - insetY);
        }

        RectF hitBounds() {
            return resolvedHitBounds;
        }

        private RectF calculateHitBounds() {
            float insetX = Math.max(0f, visualGap / 2f);
            if (usesDirectionalRailSlop()) {
                return new RectF(
                        hitBounds.left - EdgeRailSlopPolicy.leftSlop(edgeRailDirection, insetX),
                        hitBounds.top,
                        hitBounds.right + EdgeRailSlopPolicy.rightSlop(edgeRailDirection, insetX),
                        hitBounds.bottom);
            }
            return new RectF(
                    hitBounds.left - insetX,
                    hitBounds.top,
                    hitBounds.right + insetX,
                    hitBounds.bottom);
        }

        String debugId() {
            if (key == null) {
                return "-";
            }
            if (key.label != null && !key.label.isEmpty()) {
                return key.label;
            }
            if (key.tap != null && !key.tap.isEmpty()) {
                return key.tap;
            }
            return "-";
        }

        @Override
        public boolean contains(float x, float y) {
            return hitBounds().contains(x, y);
        }

        @Override
        public boolean visualContains(float x, float y) {
            return visualBounds().contains(x, y);
        }

        @Override
        public boolean expandedContains(float x, float y, float slop) {
            RectF hitBounds = hitBounds();
            if (usesDirectionalRailSlop()) {
                return EdgeRailSlopPolicy.expandedContains(
                        hitBounds.left,
                        hitBounds.top,
                        hitBounds.right,
                        hitBounds.bottom,
                        x,
                        y,
                        slop,
                        edgeRailDirection);
            }
            return x >= hitBounds.left - slop
                    && x <= hitBounds.right + slop
                    && y >= hitBounds.top - slop
                    && y <= hitBounds.bottom + slop;
        }

        @Override
        public boolean coreContains(float x, float y, float inset) {
            float insetX = Math.min(Math.max(0f, inset), bounds.width() * 0.32f);
            float insetY = Math.min(Math.max(0f, inset), bounds.height() * 0.32f);
            return x >= bounds.left + insetX
                    && x <= bounds.right - insetX
                    && y >= bounds.top + insetY
                    && y <= bounds.bottom - insetY;
        }

        @Override
        public float distanceSquaredTo(float x, float y) {
            float nearestX = Math.max(bounds.left, Math.min(bounds.right, x));
            float nearestY = Math.max(bounds.top, Math.min(bounds.bottom, y));
            float dx = x - nearestX;
            float dy = y - nearestY;
            return dx * dx + dy * dy;
        }

        @Override
        public float width() {
            return bounds.width();
        }

        @Override
        public float height() {
            return bounds.height();
        }

        @Override
        public float centerX() {
            return gestureOriginX;
        }

        @Override
        public float centerY() {
            return gestureOriginY;
        }

        @Override
        public boolean isPrimaryBottomControl() {
            return primaryBottomControl;
        }

        @Override
        public int touchPriority() {
            if (primaryBottomControl) {
                return 40;
            }
            if (!ergonomicHitboxPriority) {
                return 0;
            }
            if (KeyboardCommands.CMD_DELETE.equals(key.tap)) {
                return 35;
            }
            return compactSpecialColumn ? 10 : 20;
        }

        private boolean usesDirectionalRailSlop() {
            return ergonomicHitboxPriority && compactSpecialColumn && edgeRailDirection != 0;
        }
    }

    private static final class TouchSample {
        final String value;
        final String keyCodePoints;
        final float offsetXDp;
        final float offsetYDp;
        final GestureAction action;
        final long timeMs;

        TouchSample(
                String value,
                String keyCodePoints,
                float offsetXDp,
                float offsetYDp,
                GestureAction action,
                long timeMs) {
            this.value = value == null ? "" : value;
            this.keyCodePoints = keyCodePoints == null ? "" : keyCodePoints;
            this.offsetXDp = offsetXDp;
            this.offsetYDp = offsetYDp;
            this.action = action == null ? GestureAction.TAP : action;
            this.timeMs = timeMs;
        }
    }
}
