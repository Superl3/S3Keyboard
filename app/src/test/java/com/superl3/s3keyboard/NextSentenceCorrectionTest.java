package com.superl3.s3keyboard;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class NextSentenceCorrectionTest {
    private static KoreanCorrectionContract.Request sentence(NextEditorSession session, String text) {
        return NextCorrectionEditor.sentence(session.snapshot(text, 0, text.length(), text.length()));
    }

    @Test public void englishWordUsesCandidatePreviewAndRejectsIdentifiers() {
        NextEditorSession session = NextEditorSessionTest.normal();
        KoreanCorrectionContract.Request word = NextCorrectionEditor.word(session.snapshot("teh", 0, 3, 3));
        assertNotNull(word);
        KoreanCorrectionContract.Result result = NextSentenceCorrection.word(
                KoreanCorrectionContract.NONE, word, NextLearningContract.Snapshot.EMPTY);
        assertTrue(result.candidates.stream().anyMatch(c -> c.replacement.equals("the")));
        assertNull(NextCorrectionEditor.word(session.snapshot("teh123", 0, 3, 3)));
        assertNull(NextCorrectionEditor.word(session.snapshot("teh_test", 0, 3, 3)));
        session.invalidate();
        assertTrue(NextSentenceCorrection.word(KoreanCorrectionContract.NONE, word,
                NextLearningContract.Snapshot.EMPTY).candidates.isEmpty());
    }

    @Test public void sentenceKeepsPunctuationWhitespaceAndIdentifiers() {
        NextEditorSession session = NextEditorSessionTest.normal();
        String text = "teh  adn! https://teh.example teh42";
        KoreanCorrectionContract.Request selected = NextCorrectionEditor.sentence(
                session.snapshot(text, 0, 0, text.length()));
        assertNotNull(selected);
        KoreanCorrectionContract.Result result = NextSentenceCorrection.suggest(
                KoreanCorrectionContract.NONE, selected, NextLearningContract.Snapshot.EMPTY);
        assertEquals(1, result.candidates.size());
        assertEquals("the  and! https://teh.example teh42", result.candidates.get(0).replacement);
        assertEquals(text, selected.original());
    }

    @Test public void koreanRuleAndAmbiguousWordsAreSeparated() {
        NextEditorSession session = NextEditorSessionTest.normal();
        String text = "\ub410\ub2e4 \uace0\uc5d0\ub098";
        KoreanCorrectionContract.Request request = sentence(session, text);
        assertNotNull(request);
        KoreanCorrectionContract.Engine engine = (word, learning) -> {
            if (word.original().equals("\ub410\ub2e4"))
                return new KoreanCorrectionContract.Result(word, Collections.singletonList(
                        new KoreanCorrectionContract.Candidate("\ub410\uc5b4", .97, KoreanCorrectionContract.Source.SPELLING)));
            return new KoreanCorrectionContract.Result(word, Arrays.asList(
                    new KoreanCorrectionContract.Candidate("\uace0\ub098", .96, KoreanCorrectionContract.Source.SPELLING),
                    new KoreanCorrectionContract.Candidate("\uac00\ub098", .94, KoreanCorrectionContract.Source.SPELLING)));
        };
        assertEquals("\ub410\uc5b4 \uace0\uc5d0\ub098", NextSentenceCorrection.suggest(
                engine, request, NextLearningContract.Snapshot.EMPTY).candidates.get(0).replacement);
    }

    @Test public void sentenceBoundsAndLiveSelectionBeforeMutation() {
        NextEditorSession session = NextEditorSessionTest.normal();
        String text = "First. teh adn!";
        KoreanCorrectionContract.Request request = sentence(session, text);
        assertEquals("teh adn!", request.original());
        assertFalse(NextCorrectionEditor.selectedRangeMatches(request,
                session.snapshot(text, 0, request.start, request.start)));
        assertTrue(NextCorrectionEditor.selectedRangeMatches(request,
                session.snapshot(text, 0, request.start, request.end)));
        assertFalse(NextCorrectionEditor.selectedRangeMatches(request,
                session.snapshot("Other. teh adn!", 0, request.start, request.end)));
        assertNull(NextCorrectionEditor.sentence(session.snapshot("teh adn", 20, 27, 27)));
        assertNull(NextCorrectionEditor.sentence(session.snapshot("teh adn", 0, 1, 7)));
        assertEquals("teh.example", sentence(session, "teh.example").original());
        assertTrue(NextSentenceCorrection.suggest(KoreanCorrectionContract.NONE,
                sentence(session, "teh.example"), NextLearningContract.Snapshot.EMPTY).candidates.isEmpty());
    }
}
