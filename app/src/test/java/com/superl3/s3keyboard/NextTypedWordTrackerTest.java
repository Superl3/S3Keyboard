package com.superl3.s3keyboard;

import android.text.InputType;
import org.junit.Test;
import static org.junit.Assert.*;

public class NextTypedWordTrackerTest {
    @Test public void learnsOnlyFreshTypedWordAndVerifiedSpace() {
        NextEditorSession session = NextEditorSessionTest.normal();
        NextTypedWordTracker tracker = new NextTypedWordTracker();
        assertTrue(tracker.begin(session, session.snapshot("prefix  suffix", 0, 7, 7)));
        tracker.append("h", true);
        tracker.append("i", true);
        session.invalidate();
        assertEquals("hi", tracker.verifiedWord(session, session.snapshot("prefix hi suffix",0,9,9),false));
        assertEquals("hi", tracker.verifiedWord(session, session.snapshot("prefix hi  suffix",0,10,10),true));
        assertNull(tracker.verifiedWord(session, session.snapshot("prefix hi changed",0,9,9),false));
        assertNull(tracker.verifiedWord(session, session.snapshot("prefix hi suffix",0,8,8),false));
    }

    @Test public void composingFragmentsProduceOnlyCompletedKoreanWord() {
        NextEditorSession session = NextEditorSessionTest.normal();
        NextTypedWordTracker tracker = new NextTypedWordTracker();
        assertTrue(tracker.begin(session, session.snapshot("",0,0,0)));
        tracker.composing("\u3131",true);
        tracker.composing("\uac00",true);
        tracker.append("\uac00",true);
        tracker.composing("\ub098",true);
        assertEquals("\uac00\ub098", tracker.verifiedWord(session,session.snapshot("\uac00\ub098 ",0,3,3),true));
        tracker.composing("\u3134",true);
        assertNull(tracker.verifiedWord(session,session.snapshot("\uac00\u3134 ",0,3,3),true));
    }

    @Test public void blockedProvenanceNeverLearnsExistingOrRejectedText() {
        NextEditorSession session = NextEditorSessionTest.normal();
        NextTypedWordTracker tracker = new NextTypedWordTracker();
        assertFalse(tracker.begin(session,session.snapshot("word",0,4,4)));
        assertFalse(tracker.begin(session,session.snapshot("",25,25,25)));
        assertFalse(tracker.begin(session,session.snapshot("word",0,0,4)));
        assertTrue(tracker.begin(session,session.snapshot("",0,0,0)));
        tracker.append("h",true);
        tracker.append("i",false);
        assertNull(tracker.verifiedWord(session,session.snapshot("hi ",0,3,3),true));
        NextEditorSession denied = NextEditorSessionTest.session(InputType.TYPE_CLASS_TEXT,0,false,false);
        assertFalse(tracker.begin(denied,denied.snapshot("",0,0,0)));
        assertTrue(tracker.begin(session,session.snapshot("",0,0,0)));
        tracker.append("hi",true);
        session.close();
        assertFalse(tracker.active(session));
    }
}
