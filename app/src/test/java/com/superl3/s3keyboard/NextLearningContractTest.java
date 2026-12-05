package com.superl3.s3keyboard;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public final class NextLearningContractTest {
    @Test public void staleEpochAndClosedSessionRejectNewEvents() {
        NextEditorSession session = NextEditorSessionTest.normal();
        NextLearningContract.Permit permit = NextLearningContract.Permit.issue(session, 17);
        assertNotNull(permit);
        assertNotNull(NextLearningContract.Event.create(permit, 17, NextLearningContract.Kind.COMMITTED, "word", "prior"));
        assertNull(NextLearningContract.Event.create(permit, 18, NextLearningContract.Kind.COMMITTED, "word", "prior"));
        assertNull(NextLearningContract.Event.create(permit, 17, NextLearningContract.Kind.COMMITTED, "with space", ""));
        assertNull(NextLearningContract.Event.create(permit, 17, NextLearningContract.Kind.COMMITTED, "12345", ""));
        assertNull(NextLearningContract.Event.create(permit, 17, NextLearningContract.Kind.COMMITTED, "a@example.com", ""));
        session.close();
        assertFalse(permit.allows(17));
        assertNull(NextLearningContract.Event.create(permit, 17, NextLearningContract.Kind.EXPLICIT_PICK, "word", ""));
    }

    @Test public void snapshotIsImmutableAndBlockedWordsNeverScore() {
        Map<String, Double> scores = new HashMap<>();
        Set<String> blocked = new HashSet<>();
        scores.put("word", 2.0);
        scores.put("blocked", 100.0);
        blocked.add("blocked");
        NextLearningContract.Snapshot snap = new NextLearningContract.Snapshot(scores, blocked);
        scores.clear(); blocked.clear();
        assertEquals(1, snap.scores.size());
        assertTrue(snap.blocked.contains("blocked"));
        assertThrows(UnsupportedOperationException.class, () -> snap.scores.put("x", 1.0));
        assertThrows(UnsupportedOperationException.class, () -> snap.blocked.add("x"));
        NextLearningContract.NONE.clear(17, result -> assertEquals(NextLearningContract.Mutation.DISABLED, result));
        NextLearningContract.NONE.delete("word", 17, result -> assertEquals(NextLearningContract.Mutation.DISABLED, result));
    }
}
