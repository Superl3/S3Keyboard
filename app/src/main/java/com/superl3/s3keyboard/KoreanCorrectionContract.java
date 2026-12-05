package com.superl3.s3keyboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** A computes candidates off the IME thread; only M may apply an explicit pick. */
final class KoreanCorrectionContract {
    static final int MAX_CANDIDATES = 8;
    enum Source { DICTIONARY, SPELLING, TYPO, LEARNED }

    static final class Request {
        final NextEditorSession.Snapshot input;
        final int start, end;

        Request(NextEditorSession.Snapshot input, int start, int end) {
            this.input = Objects.requireNonNull(input);
            if (!input.token.isCurrent() || start == end || !input.contains(start, end))
                throw new IllegalArgumentException("Invalid correction request");
            this.start = start;
            this.end = end;
        }
        String original() { return input.range(start, end); }
    }

    static final class Candidate {
        final String replacement;
        final double confidence;
        final Source source;

        Candidate(String replacement, double confidence, Source source) {
            if (replacement == null || replacement.isEmpty()
                    || replacement.length() > NextEditorSession.MAX_CONTEXT_UTF16
                    || Double.isNaN(confidence) || Double.isInfinite(confidence)
                    || confidence < 0 || confidence > 1)
                throw new IllegalArgumentException("Invalid candidate");
            this.replacement = replacement;
            this.confidence = confidence;
            this.source = Objects.requireNonNull(source);
        }
    }

    static final class Result {
        final Request request;
        final List<Candidate> candidates;

        Result(Request request, List<Candidate> candidates) {
            this.request = Objects.requireNonNull(request);
            if (candidates == null || candidates.size() > MAX_CANDIDATES)
                throw new IllegalArgumentException("Too many candidates");
            List<Candidate> copy = new ArrayList<>();
            for (Candidate candidate : candidates) {
                Objects.requireNonNull(candidate);
                if (candidate.replacement.equals(request.original())) continue;
                for (Candidate prior : copy) {
                    if (prior.replacement.equals(candidate.replacement))
                        throw new IllegalArgumentException("Duplicate candidate");
                }
                copy.add(candidate);
            }
            this.candidates = Collections.unmodifiableList(copy);
        }

        boolean canApplyExplicitPick(NextEditorSession session, Candidate pick, String liveText,
                                     int offset, int start, int end) {
            return session != null && candidates.contains(pick)
                    && session.accepts(request.input, liveText, offset, start, end);
        }
    }

    interface Engine {
        /** Called on a worker. An unavailable dictionary yields an empty result; no side effects. */
        Result suggest(Request request, NextLearningContract.Snapshot learning);
    }

    static final Engine NONE = (request, learning) -> new Result(request, Collections.emptyList());
}
