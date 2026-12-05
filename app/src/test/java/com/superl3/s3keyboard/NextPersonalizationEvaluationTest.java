package com.superl3.s3keyboard;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

/** Synthetic ranking fixture, intentionally independent of A and its dictionary. */
public final class NextPersonalizationEvaluationTest {
    private static final long DAY = NextLanguageLearningStore.DAY_MS;
    private static final long STEP = NextLanguageLearningStore.OBSERVATION_MS;

    private static final class Case {
        final String original, expected, first, second;
        final boolean knownOriginal;
        final double firstBase, secondBase;

        Case(String original, String expected, boolean knownOriginal,
             String first, double firstBase, String second, double secondBase) {
            this.original = original; this.expected = expected; this.knownOriginal = knownOriginal;
            this.first = first; this.firstBase = firstBase; this.second = second; this.secondBase = secondBase;
        }
    }

    private static final class Metrics {
        int correct, total, unchangedExpected, falseCorrections;
    }

    // Explicitly fake candidate-only ranker. Known originals and manually protected
    // originals never get replaced. The real A engine must independently enforce this.
    private static String rank(Case c, NextLearningContract.Snapshot snapshot) {
        Double original = snapshot.scores.get(c.original);
        if (c.knownOriginal || (original != null && original >= 0.5)) return c.original;
        return score(c.first, c.firstBase, snapshot) >= score(c.second, c.secondBase, snapshot)
                ? c.first : c.second;
    }

    private static double score(String word, double base, NextLearningContract.Snapshot snapshot) {
        Double learned = snapshot.scores.get(word);
        return base + (learned == null ? 0 : Math.min(0.5, learned));
    }

    private static Metrics evaluate(Case[] fixtures, NextLearningContract.Snapshot snapshot) {
        Metrics result = new Metrics();
        for (Case c : fixtures) {
            String chosen = rank(c, snapshot);
            result.total++;
            if (chosen.equals(c.expected)) result.correct++;
            if (c.original.equals(c.expected)) {
                result.unchangedExpected++;
                if (!c.original.equals(chosen)) result.falseCorrections++;
            }
        }
        return result;
    }

    @Test public void syntheticComparisonUsesProviderAndEmptyProviderWithoutA() throws Exception {
        NextLearnedScoreProviderTest.Clock clock = new NextLearnedScoreProviderTest.Clock();
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(
                new NextLearnedScoreProviderTest.MemoryDisk(), clock)) {
            NextLearnedScoreProviderTest.enable(p);
            assertEquals(NextLearningContract.Mutation.APPLIED, NextLearnedScoreProviderTest.mutate(
                    c -> p.register("OpenXR", p.epoch(), c)));
            String proper = "\uBBFC\uC900";
            assertEquals(NextLearningContract.Mutation.APPLIED, NextLearnedScoreProviderTest.mutate(
                    c -> p.register(proper, p.epoch(), c)));
            NextLearningContract.Permit permit = NextLearnedScoreProviderTest.permit(
                    p, NextLearnedScoreProviderTest.normal());
            String colloquial = "\uADF8\uB7AC\uC2B4";
            for (int i = 0; i < 4; i++) {
                clock.time += DAY;
                for (String word : Arrays.asList(colloquial, "teh")) {
                    NextLearnedScoreProviderTest.record(p, permit, NextLearningContract.Kind.COMMITTED, word, "");
                }
            }
            for (int i = 0; i < 3; i++) {
                clock.time += STEP;
                NextLearnedScoreProviderTest.record(p, permit, NextLearningContract.Kind.EXPLICIT_PICK, "the", "teh");
                NextLearnedScoreProviderTest.record(p, permit, NextLearningContract.Kind.EXPLICIT_PICK, "ward", "word");
                NextLearnedScoreProviderTest.record(p, permit, NextLearningContract.Kind.REJECTED, "ward", "word");
            }
            Case[] cases = {
                    new Case("OpenXR", "OpenXR", false, "OpenXr", .8, "OpenXR", .4),
                    new Case(proper, proper, false, "\uBBFC\uC815", .7, proper, .4),
                    new Case("\uADF8\uB7AC\uC2B5", colloquial, false, "\uADF8\uB7AC\uC74C", .6, colloquial, .55),
                    new Case("teh", "the", false, "the", .65, "teh", .6),
                    new Case("word", "word", true, "ward", .9, "word", .8),
                    new Case("OpenXr", "OpenXr", true, "OpenXR", .9, "OpenXr", .8),
                    new Case("wrod", "word", false, "word", .7, "ward", .65),
                    new Case("hello", "hello", true, "hell", .9, "hello", .8)
            };
            Metrics baseline = evaluate(cases, NextLearningContract.NONE.snapshot(permit));
            Metrics learned = evaluate(cases, p.snapshot(permit));
            System.out.println("F synthetic ranking: baseline " + baseline.correct + "/" + baseline.total
                    + ", personalized " + learned.correct + "/" + learned.total
                    + "; false corrections on unchanged-expected cases "
                    + baseline.falseCorrections + "/" + baseline.unchangedExpected + " -> "
                    + learned.falseCorrections + "/" + learned.unchangedExpected);
            assertEquals(5, baseline.correct);
            assertEquals(8, learned.correct);
            assertEquals(2, baseline.falseCorrections);
            assertEquals(0, learned.falseCorrections);
            assertFalse(p.snapshot(permit).scores.containsKey("teh"));
            assertFalse(p.snapshot(permit).scores.containsKey("ward"));
        }
    }
}
