package com.superl3.s3keyboard;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.CRC32;
import org.junit.Test;
import static org.junit.Assert.*;

public final class NextLanguageLearningStoreTest {
    private static final long DAY = NextLanguageLearningStore.DAY_MS;
    private static final long STEP = NextLanguageLearningStore.OBSERVATION_MS;
    private static final long START = 100 * DAY;

    @Test public void repeatedBurstIsNotEvidenceAndPersistentTyposAreSuppressedAfterVerifiedRetypes() {
        NextLanguageLearningStore.State state = new NextLanguageLearningStore.State(1);
        for (int i = 0; i < 100; i++) state.commit("teh", "", START);
        assertFalse(state.snapshot(0, false).scores.containsKey("teh"));
        assertEquals(1, state.entries.get("teh").commits);
        for (int i = 1; i <= 3; i++) state.commit("teh", "", START + i * DAY);
        assertTrue(state.snapshot(0, false).scores.containsKey("teh"));
        assertTrue(state.replacement("teh", "the", START + 4 * DAY));
        assertFalse(state.replacement("teh", "the", START + 4 * DAY));
        assertTrue(state.replacement("teh", "the", START + 4 * DAY + STEP));
        assertFalse(state.snapshot(0, false).scores.containsKey("teh"));
        assertFalse(state.entries.containsKey("the"));
        assertTrue(state.register("teh", START + 4 * DAY + STEP));
        assertEquals(0.5, state.snapshot(0, false).scores.get("teh"), 0);
    }

    @Test public void acceptedPicksRequireRepeatedEvidenceAndUndoDoesNotPenalizeRestoredWord() {
        NextLanguageLearningStore.State state = new NextLanguageLearningStore.State(1);
        for (int i = 0; i < 4; i++) state.commit("teh", "", START + i * DAY);
        long t = START + 4 * DAY;
        state.pick("the", "teh", t);
        state.pick("the", "teh", t + STEP);
        state.pick("the", "teh", t + 2 * STEP);
        assertTrue(state.snapshot(0, false).scores.containsKey("the"));
        assertFalse(state.snapshot(0, false).scores.containsKey("teh"));
        assertTrue(state.reject("the", "teh", t + 2 * STEP));
        assertFalse(state.snapshot(0, false).scores.containsKey("the"));
        assertFalse(state.reject("the", "teh", t + 2 * STEP));
        // Separate restored word: two immediately cancelled selections never count against it.
        NextLanguageLearningStore.State cancelled = new NextLanguageLearningStore.State(1);
        for (int i = 0; i < 4; i++) cancelled.commit("word", "", START + i * DAY);
        for (int i = 0; i < 2; i++) {
            assertTrue(cancelled.pick("ward", "word", t + i * STEP));
            assertTrue(cancelled.reject("ward", "word", t + i * STEP));
        }
        assertTrue(cancelled.snapshot(0, false).scores.containsKey("word"));
        assertFalse(cancelled.snapshot(0, false).scores.containsKey("ward"));
    }

    @Test public void contextIsCoarseAndFullWordFormsArePreserved() throws Exception {
        NextLanguageLearningStore.State state = new NextLanguageLearningStore.State(42);
        String word = "\uADF8\uB7AC\uC2B4"; // colloquial form, not normalized into a different word
        String prior = "privatemarker";
        for (int i = 0; i < 4; i++) state.commit(word, prior, START + i * DAY);
        state.register("OpenXR", START + 3 * DAY);
        state.block("blocked");
        double generic = state.snapshot(0, false).scores.get(word);
        assertTrue(generic > 0);
        assertEquals(generic + 0.03, state.snapshot(3, false).scores.get(word), 1e-9);
        assertEquals(generic, state.snapshot(1, false).scores.get(word), 1e-9);
        byte[] bytes = NextLanguageLearningStore.encode(state);
        assertFalse(new String(bytes, StandardCharsets.ISO_8859_1).contains(prior));
        NextLanguageLearningStore.State restored = NextLanguageLearningStore.decode(bytes);
        assertEquals(state.snapshot(3, false).scores, restored.snapshot(3, false).scores);
        assertEquals(state.blocked, restored.blocked);
        assertTrue(restored.dictionary(false).manual.contains("OpenXR"));
        assertTrue(restored.dictionary(false).learned.contains(word));
    }

    @Test public void boundsProtectManualWordsAndTombstonesAndCodecFitsWorstCase() throws Exception {
        NextLanguageLearningStore.State state = new NextLanguageLearningStore.State(1);
        for (int i = 0; i < 128; i++) {
            assertTrue(state.register(longWord(i, 'M'), START));
            assertTrue(state.block(longWord(i, 'B')));
        }
        assertFalse(state.register("Overflow", START));
        assertFalse(state.commit("NeverEvictManual", "", START));
        assertFalse(state.block("NeverEvictTombstone"));
        assertEquals(128, state.entries.size());
        assertEquals(128, state.blocked.size());
        byte[] bytes = NextLanguageLearningStore.encode(state);
        assertTrue(bytes.length <= NextLanguageLearningStore.MAX_BYTES);
        assertEquals(128, NextLanguageLearningStore.decode(bytes).entries.size());
        assertEquals(128, NextLanguageLearningStore.decode(bytes).blocked.size());
    }

    private static String longWord(int n, char prefix) {
        char[] chars = new char[64];
        Arrays.fill(chars, '\uAC00');
        chars[0] = (char) ('\uAC00' + prefix);
        chars[1] = (char) ('\uAC00' + n);
        return new String(chars);
    }

    @Test public void expiresLearnedButNotManualOrBlockedAndEvictsLowConfidenceFirst() {
        NextLanguageLearningStore.State state = new NextLanguageLearningStore.State(1);
        assertTrue(state.register("manual", START));
        assertTrue(state.block("block"));
        for (int i = 0; i < 200; i++) state.commit("word" + (char) (0xAC00 + i), "", START + i * STEP);
        assertEquals(128, state.entries.size());
        assertTrue(state.entries.containsKey("manual"));
        assertTrue(state.prune(START + 200 * STEP + NextLanguageLearningStore.RETENTION_MS));
        assertEquals(1, state.entries.size());
        assertTrue(state.blocked.contains("block"));
    }

    @Test public void corruptionAndUnsupportedSchemaFailWithoutPartialDecode() throws Exception {
        NextLanguageLearningStore.State state = new NextLanguageLearningStore.State(3);
        state.register("manual", START);
        byte[] bytes = NextLanguageLearningStore.encode(state);
        byte[] corrupt = bytes.clone();
        corrupt[20] ^= 1;
        assertThrows(NextLanguageLearningStore.CorruptData.class, () -> NextLanguageLearningStore.decode(corrupt));
        assertThrows(NextLanguageLearningStore.CorruptData.class,
                () -> NextLanguageLearningStore.decode(Arrays.copyOf(bytes, 10)));
        byte[] future = bytes.clone();
        ByteBuffer.wrap(future).putInt(4, 99);
        CRC32 crc = new CRC32();
        crc.update(future, 0, future.length - 8);
        ByteBuffer.wrap(future).putLong(future.length - 8, crc.getValue());
        assertThrows(NextLanguageLearningStore.UnsupportedSchema.class, () -> NextLanguageLearningStore.decode(future));
    }

    @Test public void validatesUnicodeAndConservativeReplacementDistance() {
        assertTrue(NextUserDictionary.validWord("OpenXR"));
        assertTrue(NextUserDictionary.validWord("\uD801\uDC00a"));
        assertFalse(NextUserDictionary.validWord("\uD800a"));
        assertFalse(NextUserDictionary.validWord("a@example.com"));
        assertFalse(NextUserDictionary.validWord("two words"));
        assertFalse(NextUserDictionary.validWord("abc123"));
        assertTrue(NextLanguageLearningStore.near("teh", "the"));
        assertTrue(NextLanguageLearningStore.near("word", "words"));
        assertTrue(NextLanguageLearningStore.near("word", "ward"));
        assertFalse(NextLanguageLearningStore.near("word", "another"));
        assertFalse(NextLanguageLearningStore.near("word", "word"));
        assertFalse(NextLanguageLearningStore.near("a", "b"));
    }
}
