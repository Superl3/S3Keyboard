package com.superl3.s3keyboard;

import org.junit.Test;
import java.util.Collections;
import static org.junit.Assert.*;

public class NextCorrectionEditorTest {
    @Test public void completeWordAtCursorAndExplicitSelection() {
        NextEditorSession session = NextEditorSessionTest.normal();
        String text = "오늘 고ㅔㄴ찮아요";
        NextEditorSession.Snapshot atEnd = session.snapshot(text, 0, text.length(), text.length());
        KoreanCorrectionContract.Request word = NextCorrectionEditor.word(atEnd);
        assertNotNull(word);
        assertEquals("고ㅔㄴ찮아요", word.original());
        assertEquals(3, word.start);
        assertEquals(word.original(), NextCorrectionEditor.word(session.snapshot(text, 0, 3, text.length())).original());
        assertNull(NextCorrectionEditor.word(session.snapshot(text, 0, 4, text.length())));
        assertNull(NextCorrectionEditor.word(session.snapshot(text, 0, 0, text.length())));
    }

    @Test public void truncatedTokenAndStaleSnapshotRejected() {
        NextEditorSession session = NextEditorSessionTest.normal();
        assertNull(NextCorrectionEditor.word(session.snapshot("괜찮아요", 20, 24, 24)));
        NextEditorSession.Snapshot snapshot = session.snapshot("괜찮아요", 0, 4, 4);
        session.invalidate();
        assertNull(NextCorrectionEditor.word(snapshot));
        assertFalse(NextCorrectionEditor.sameWindow(snapshot, session.snapshot("괜찮아요", 0, 3, 3)));
    }

    @Test public void longContextDoesNotRejectCompleteFinalWord() {
        NextEditorSession session = NextEditorSessionTest.normal();
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 190; i++) text.append(' ');
        text.append("고ㅔㄴ찮아요");
        String value = text.toString();
        assertNotNull(NextCorrectionEditor.word(session.snapshot(value, 80, 80 + value.length(), 80 + value.length())));
    }

    @Test public void explicitPickRequiresExactLiveContextAndRevision() {
        NextEditorSession session = NextEditorSessionTest.normal();
        String source = "오늘 됬다";
        NextEditorSession.Snapshot captured = session.snapshot(source, 0, source.length(), source.length());
        KoreanCorrectionContract.Request request = NextCorrectionEditor.word(captured);
        assertNotNull(request);
        KoreanCorrectionContract.Candidate candidate = new KoreanCorrectionContract.Candidate(
                "됐다", .8, KoreanCorrectionContract.Source.SPELLING);
        KoreanCorrectionContract.Result result = new KoreanCorrectionContract.Result(request, Collections.singletonList(candidate));
        assertTrue(NextCorrectionEditor.canPick(session, result, candidate, captured));
        assertFalse(NextCorrectionEditor.canPick(session, result, candidate, session.snapshot("내일 됬다", 0, 5, 5)));
        assertTrue(NextCorrectionEditor.verifyReplacement(request, "됐다", session.snapshot("오늘 됐다", 0, 5, 5)));
        assertFalse(NextCorrectionEditor.verifyReplacement(request, "됐다", session.snapshot("내일 됐다", 0, 5, 5)));
        session.invalidate();
        assertFalse(NextCorrectionEditor.canPick(session, result, candidate, session.snapshot(source, 0, 5, 5)));
    }

    @Test public void panelOpenRoutesButOtherPayloadlessCommandsDoNot() {
        assertEquals(KeyboardCommandRoute.NEXT_PANEL,
                KeyboardCommandRouter.route(NextPanelSession.Command.OPEN_EDIT.wireId()));
        assertEquals(KeyboardCommandRoute.NEXT_PANEL,
                KeyboardCommandRouter.route(NextPanelSession.Command.OPEN_EMOJI.wireId()));
        assertEquals(KeyboardCommandRoute.NOOP,
                KeyboardCommandRouter.route(NextPanelSession.Command.INSERT_EMOJI.wireId()));
    }
}
