package com.superl3.s3keyboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Explicit preview only: preserve separators, ambiguous words, identifiers and mixed-script tokens. */
final class NextSentenceCorrection {
    static final int MAX_SENTENCE = 160;
    private static final int MAX_WORDS = 16;
    private static final Pattern ENGLISH = Pattern.compile("[A-Za-z]+(?:'[A-Za-z]+)?");
    private static final Pattern CHUNK = Pattern.compile("\\S+");
    private static final String LEADING = "([{\"\u201c\u2018";
    private static final String TRAILING = ")]}\".,!?;:\u201d\u2019\u3002\uff01\uff1f";
    private NextSentenceCorrection() {}

    static boolean englishWord(String word) {
        return word != null && word.length() <= 32 && ENGLISH.matcher(word).matches();
    }

    static KoreanCorrectionContract.Result word(KoreanCorrectionContract.Engine korean,
            KoreanCorrectionContract.Request request, NextLearningContract.Snapshot learning) {
        if (!request.input.token.isCurrent() || Thread.currentThread().isInterrupted()) return empty(request);
        String original = request.original();
        if (!englishWord(original)) return korean.suggest(request, learning);
        if (learning != null && (learning.scores.containsKey(original) || learning.blocked.contains(original)))
            return empty(request);
        List<KoreanCorrectionContract.Candidate> out = new ArrayList<>();
        for (EnglishQwertyCorrectionEngine.Candidate candidate :
                EnglishQwertyCorrectionEngine.DEFAULT.suggest(original, 3)) {
            if (candidate.text.equals(original) || (learning != null && learning.blocked.contains(candidate.text)))
                continue;
            out.add(new KoreanCorrectionContract.Candidate(candidate.text, candidate.score,
                    candidate.exactCorrection ? KoreanCorrectionContract.Source.SPELLING
                            : KoreanCorrectionContract.Source.TYPO));
        }
        return new KoreanCorrectionContract.Result(request, out);
    }

    static KoreanCorrectionContract.Result suggest(KoreanCorrectionContract.Engine korean,
            KoreanCorrectionContract.Request request, NextLearningContract.Snapshot learning) {
        String source = request.original();
        if (source.length() > MAX_SENTENCE) return empty(request);
        Matcher matcher = CHUNK.matcher(source);
        StringBuilder out = new StringBuilder();
        int previous = 0, words = 0, changed = 0;
        double minimum = 1;
        while (matcher.find()) {
            if (++words > MAX_WORDS || !request.input.token.isCurrent()
                    || Thread.currentThread().isInterrupted()) return empty(request);
            int start = matcher.start(), end = matcher.end();
            while (start < end && LEADING.indexOf(source.charAt(start)) >= 0) start++;
            while (end > start && TRAILING.indexOf(source.charAt(end - 1)) >= 0) end--;
            if (start == end) continue;
            String token = source.substring(start, end);
            // Do not reinterpret URLs, filenames, numbers or a mixed-script chunk.
            if (!KoreanTypoModel.korean(token) && !englishWord(token)) continue;
            KoreanCorrectionContract.Request part = new KoreanCorrectionContract.Request(request.input,
                    request.start + start, request.start + end);
            KoreanCorrectionContract.Result result = word(korean, part, learning);
            if (result.candidates.isEmpty()) continue;
            KoreanCorrectionContract.Candidate best = result.candidates.get(0);
            double runnerUp = result.candidates.size() > 1 ? result.candidates.get(1).confidence : 0;
            // Only rule-backed spelling, or unambiguous broken Korean jamo repair, in bulk mode.
            boolean rule = best.source == KoreanCorrectionContract.Source.SPELLING && best.confidence >= .9;
            boolean broken = KoreanTypoModel.broken(token)
                    && best.source == KoreanCorrectionContract.Source.TYPO && best.confidence >= .80;
            // A single exact rule may outrank a merely adjacent-key alternative. Competing
            // rule-backed spellings still require a margin; heuristic repairs always do.
            if (rule) {
                double otherRule = 0;
                for (int i = 1; i < result.candidates.size(); i++) {
                    KoreanCorrectionContract.Candidate alternative = result.candidates.get(i);
                    if (alternative.source == KoreanCorrectionContract.Source.SPELLING)
                        otherRule = Math.max(otherRule, alternative.confidence);
                }
                if (best.confidence - otherRule < .08) continue;
            } else if (!broken || best.confidence - runnerUp < .08) continue;
            if (++changed > 8) return empty(request);
            out.append(source, previous, start).append(best.replacement);
            previous = end;
            minimum = Math.min(minimum, best.confidence);
        }
        if (changed == 0 || !request.input.token.isCurrent()) return empty(request);
        out.append(source, previous, source.length());
        if (out.length() > NextEditorSession.MAX_CONTEXT_UTF16) return empty(request);
        return new KoreanCorrectionContract.Result(request, Collections.singletonList(
                new KoreanCorrectionContract.Candidate(out.toString(), minimum,
                        KoreanCorrectionContract.Source.SPELLING)));
    }

    private static KoreanCorrectionContract.Result empty(KoreanCorrectionContract.Request request) {
        return new KoreanCorrectionContract.Result(request, Collections.emptyList());
    }
}
