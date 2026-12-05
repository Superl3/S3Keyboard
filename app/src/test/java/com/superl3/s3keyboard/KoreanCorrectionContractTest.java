package com.superl3.s3keyboard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.*;

public final class KoreanCorrectionContractTest {
    @Test public void explicitPickMustBelongToResultAndMatchLiveSnapshot() {
        NextEditorSession session = NextEditorSessionTest.normal();
        KoreanCorrectionContract.Request request = new KoreanCorrectionContract.Request(
                session.snapshot("\uD55C\uAD6D", 20, 22, 22), 20, 22);
        KoreanCorrectionContract.Candidate candidate = new KoreanCorrectionContract.Candidate(
                "\uD55C\uAE00", .8, KoreanCorrectionContract.Source.TYPO);
        ArrayList<KoreanCorrectionContract.Candidate> list = new ArrayList<>(Collections.singletonList(candidate));
        KoreanCorrectionContract.Result result = new KoreanCorrectionContract.Result(request, list);
        list.clear();
        assertEquals(1, result.candidates.size());
        assertTrue(result.canApplyExplicitPick(session, candidate, request.original(), 20, 22, 22));
        assertFalse(result.canApplyExplicitPick(session, new KoreanCorrectionContract.Candidate(
                candidate.replacement, .8, candidate.source), request.original(), 20, 22, 22));
        session.invalidate();
        assertFalse(result.canApplyExplicitPick(session, candidate, request.original(), 20, 22, 22));
    }

    @Test public void engineWithoutLearningIsIndependentlyUsable() {
        NextEditorSession session = NextEditorSessionTest.normal();
        KoreanCorrectionContract.Request req = new KoreanCorrectionContract.Request(session.snapshot("abc", 0, 3, 3), 0, 3);
        assertTrue(KoreanCorrectionContract.NONE.suggest(req, NextLearningContract.Snapshot.EMPTY).candidates.isEmpty());
        assertTrue(NextLearningContract.NONE.snapshot(null).scores.isEmpty());
        KoreanCorrectionContract.Candidate same = new KoreanCorrectionContract.Candidate("abc", 1,
                KoreanCorrectionContract.Source.DICTIONARY);
        assertTrue(new KoreanCorrectionContract.Result(req, Collections.singletonList(same)).candidates.isEmpty());
        KoreanCorrectionContract.Candidate replacement = new KoreanCorrectionContract.Candidate("abd", .8,
                KoreanCorrectionContract.Source.DICTIONARY);
        assertThrows(IllegalArgumentException.class,
                () -> new KoreanCorrectionContract.Result(req, Arrays.asList(replacement, replacement)));
        assertThrows(IllegalArgumentException.class,
                () -> new KoreanCorrectionContract.Candidate("x", Double.NaN, KoreanCorrectionContract.Source.TYPO));
    }
}
