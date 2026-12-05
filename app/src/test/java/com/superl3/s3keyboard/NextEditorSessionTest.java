package com.superl3.s3keyboard;

import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import org.junit.Test;
import static org.junit.Assert.*;

public final class NextEditorSessionTest {
    static NextEditorSession session(int type, int options, boolean remote, boolean learn) {
        return new NextEditorSession(NextEditorSession.Policy.from(
                EditorInputPolicy.fromEditorInfo(type, options), type, options, remote, learn));
    }

    static NextEditorSession normal() { return session(InputType.TYPE_CLASS_TEXT, 0, false, true); }

    @Test public void restrictedFieldsCannotCaptureEvenWithPermissiveProfile() {
        int[] fields = { InputType.TYPE_NULL, InputType.TYPE_CLASS_NUMBER,
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT };
        for (int type : fields) {
            NextEditorSession s = new NextEditorSession(NextEditorSession.Policy.from(
                    EditorInputPolicy.DEFAULT, type, 0, false, true));
            assertFalse("type=" + type, s.policy.correction);
            assertFalse(s.policy.learning);
            assertFalse(s.policy.panels);
            assertFalse(s.policy.customKeys);
            assertNull(s.snapshot("secret", 0, 6, 6));
            assertNull(NextLearningContract.Permit.issue(s, 1));
        }
        assertFalse(session(InputType.TYPE_CLASS_TEXT, 0, true, true).policy.correction);
        assertFalse(NextEditorSession.Policy.from(EditorInputPolicy.DEFAULT, null, false, true).learning);
    }

    @Test public void optInAndIncognitoAreIndependentOfExplicitCorrection() {
        assertTrue(normal().policy.learning);
        assertFalse(session(InputType.TYPE_CLASS_TEXT, 0, false, false).policy.learning);
        NextEditorSession s = session(InputType.TYPE_CLASS_TEXT,
                EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING, false, true);
        assertTrue(s.policy.correction);
        assertFalse(s.policy.learning);
        NextEditorSession noSuggestions = session(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
                0, false, true);
        assertFalse(noSuggestions.policy.correction);
        assertFalse(noSuggestions.policy.learning);
    }

    @Test public void snapshotRequiresExactLiveEditorRevisionTextAndSelection() {
        NextEditorSession s = normal();
        NextEditorSession.Snapshot snapshot = s.snapshot("abc", 10, 13, 13);
        assertEquals("bc", snapshot.range(11, 13));
        assertTrue(s.accepts(snapshot, "abc", 10, 13, 13));
        assertFalse(normal().accepts(snapshot, "abc", 10, 13, 13));
        assertFalse(s.accepts(snapshot, "abd", 10, 13, 13));
        assertFalse(s.accepts(snapshot, "abc", 10, 12, 12));
        assertFalse(s.accepts(snapshot, "abc", 9, 13, 13));
        s.invalidate();
        assertFalse(s.accepts(snapshot, "abc", 10, 13, 13));
        NextEditorSession.Snapshot fresh = s.snapshot("abc", 10, 13, 13);
        s.close();
        assertFalse(s.accepts(fresh, "abc", 10, 13, 13));
        assertNull(s.snapshot("abc", 0, 3, 3));
    }

    @Test public void rangeRejectsSplitSurrogateOverflowAndOversize() {
        NextEditorSession s = normal();
        String emoji = "a\uD83D\uDE00b";
        assertNull(s.snapshot(emoji, 0, 2, 2));
        assertNull(s.snapshot(emoji, -1, 0, 0));
        assertNull(s.snapshot(emoji, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE));
        assertNull(s.snapshot(new String(new char[513]), 0, 0, 0));
        NextEditorSession.Snapshot snap = s.snapshot(emoji, 5, 9, 9);
        assertFalse(snap.contains(6, 7));
        assertEquals("\uD83D\uDE00", snap.range(6, 8));
    }
}
