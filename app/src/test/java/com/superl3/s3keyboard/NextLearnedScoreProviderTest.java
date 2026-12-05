package com.superl3.s3keyboard;

import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public final class NextLearnedScoreProviderTest {
    private static final long DAY = NextLanguageLearningStore.DAY_MS;
    private static final long STEP = NextLanguageLearningStore.OBSERVATION_MS;
    private static final long WAIT = 5000;
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    static final class Clock implements NextLearnedScoreProvider.Clock {
        volatile long time = 100 * DAY;
        @Override public long now() { return time; }
    }

    static class MemoryDisk implements NextLanguageLearningStore.Persistence {
        volatile byte[] bytes;
        volatile boolean failWrites;
        volatile Thread ioThread;
        @Override public byte[] read() {
            ioThread = Thread.currentThread();
            return bytes == null ? null : bytes.clone();
        }
        @Override public void write(byte[] value) throws IOException {
            ioThread = Thread.currentThread();
            if (failWrites) throw new IOException("fixture failure");
            bytes = value.clone();
        }
    }

    private static final class BlockingDisk extends MemoryDisk {
        final CountDownLatch started = new CountDownLatch(1), release = new CountDownLatch(1);
        volatile boolean hold;
        @Override public void write(byte[] value) throws IOException {
            if (hold) {
                hold = false;
                started.countDown();
                try {
                    if (!release.await(WAIT, TimeUnit.MILLISECONDS)) throw new IOException("fixture timeout");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("fixture interrupted");
                }
            }
            super.write(value);
        }
    }

    private static final class FileDisk implements NextLanguageLearningStore.Persistence {
        private final Path path;
        FileDisk(Path path) { this.path = path; }
        @Override public byte[] read() throws IOException {
            return Files.exists(path) ? Files.readAllBytes(path) : null;
        }
        @Override public void write(byte[] bytes) throws IOException {
            Path temp = path.resolveSibling(path.getFileName() + ".new");
            Files.write(temp, bytes);
            Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static NextEditorSession session(int type, int flags, boolean remote, boolean optIn) {
        return new NextEditorSession(NextEditorSession.Policy.from(EditorInputPolicy.DEFAULT, type, flags, remote, optIn));
    }

    static NextEditorSession normal() { return session(InputType.TYPE_CLASS_TEXT, 0, false, true); }

    static NextLearningContract.Permit permit(NextLearnedScoreProvider p, NextEditorSession s) {
        NextLearningContract.Permit permit = NextLearningContract.Permit.issue(s, p.epoch());
        assertNotNull(permit);
        return permit;
    }

    static void idle(NextLearnedScoreProvider p) throws Exception { assertTrue(p.awaitIdle(WAIT)); }

    static void enable(NextLearnedScoreProvider p) throws Exception {
        idle(p);
        assertTrue(p.ready());
        assertTrue(p.setLearningEnabled(true));
    }

    static boolean enqueue(NextLearnedScoreProvider p, NextLearningContract.Permit permit,
                           NextLearningContract.Kind kind, String word, String previous) {
        return p.enqueue(NextLearningContract.Event.create(permit, permit.epoch, kind, word, previous));
    }

    static void record(NextLearnedScoreProvider p, NextLearningContract.Permit permit,
                       NextLearningContract.Kind kind, String word, String previous) throws Exception {
        assertTrue(enqueue(p, permit, kind, word, previous));
        idle(p);
        assertTrue(p.ready());
    }

    interface MutationRequest { void request(NextLearningContract.Completion callback); }

    static NextLearningContract.Mutation mutate(MutationRequest action) throws Exception {
        AtomicReference<NextLearningContract.Mutation> result = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        action.request(outcome -> { result.set(outcome); done.countDown(); });
        assertTrue(done.await(WAIT, TimeUnit.MILLISECONDS));
        return result.get();
    }

    @Test public void optInAndActualPolicyRejectSensitiveEditors() throws Exception {
        MemoryDisk disk = new MemoryDisk();
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(disk, new Clock())) {
            idle(p);
            NextEditorSession normal = normal();
            NextLearningContract.Permit old = permit(p, normal);
            assertFalse(enqueue(p, old, NextLearningContract.Kind.COMMITTED, "secret", ""));
            assertSame(NextLearningContract.Snapshot.EMPTY, p.snapshot(old));
            assertTrue(p.setLearningEnabled(true));
            assertFalse(enqueue(p, old, NextLearningContract.Kind.COMMITTED, "secret", ""));
            int[] restricted = {
                    InputType.TYPE_NULL, InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE,
                    InputType.TYPE_CLASS_DATETIME, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD,
                    InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                    InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                    InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI,
                    InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                    InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
                    InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT,
                    InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            };
            for (int type : restricted) {
                assertNull(NextLearningContract.Permit.issue(session(type, 0, false, true), p.epoch()));
            }
            assertNull(NextLearningContract.Permit.issue(session(InputType.TYPE_CLASS_TEXT,
                    EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING, false, true), p.epoch()));
            assertNull(NextLearningContract.Permit.issue(session(InputType.TYPE_CLASS_TEXT, 0, true, true), p.epoch()));
            assertNull(NextLearningContract.Permit.issue(session(InputType.TYPE_CLASS_TEXT, 0, false, false), p.epoch()));
            NextLearningContract.Permit fresh = permit(p, normal);
            assertFalse(enqueue(p, fresh, NextLearningContract.Kind.COMMITTED, "name@example.com", ""));
            assertFalse(enqueue(p, fresh, NextLearningContract.Kind.COMMITTED, "private text", ""));
            assertFalse(enqueue(p, fresh, NextLearningContract.Kind.COMMITTED, "1234", ""));
            assertTrue(p.setLearningEnabled(false));
            assertFalse(enqueue(p, fresh, NextLearningContract.Kind.COMMITTED, "secret", ""));
            assertTrue(p.setLearningEnabled(true));
            assertFalse(enqueue(p, fresh, NextLearningContract.Kind.COMMITTED, "secret", ""));
            idle(p);
            assertTrue(p.dictionary().learned.isEmpty());
            assertNotSame(Thread.currentThread(), disk.ioThread);
        }
    }

    @Test public void manualRegistrationRenameDeletionAndUnblockHaveDurableCallbacks() throws Exception {
        MemoryDisk disk = new MemoryDisk();
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(disk, new Clock())) {
            idle(p); // Local settings management works while automatic learning is off.
            assertEquals(NextLearningContract.Mutation.APPLIED, mutate(c -> p.register("OpenXR", p.epoch(), c)));
            assertTrue(NextLanguageLearningStore.decode(disk.bytes).entries.get("OpenXR").manual);
            long stale = p.epoch();
            assertEquals(NextLearningContract.Mutation.APPLIED, mutate(c -> p.rename("OpenXR", "NewSwipe", stale, c)));
            assertEquals(NextLearningContract.Mutation.STALE_EPOCH, mutate(c -> p.delete("NewSwipe", stale, c)));
            assertEquals(NextLearningContract.Mutation.FAILED, mutate(c -> p.register("bad word", p.epoch(), c)));
            assertTrue(p.dictionary().blocked.contains("OpenXR"));
            assertTrue(p.dictionary().manual.contains("NewSwipe"));
            assertTrue(p.setLearningEnabled(true));
            NextEditorSession s = normal();
            NextLearningContract.Permit old = permit(p, s);
            assertEquals(0.5, p.snapshot(old).scores.get("NewSwipe"), 0);
            assertEquals(NextLearningContract.Mutation.APPLIED, mutate(c -> p.delete("NewSwipe", p.epoch(), c)));
            assertSame(NextLearningContract.Snapshot.EMPTY, p.snapshot(old));
            assertFalse(enqueue(p, old, NextLearningContract.Kind.COMMITTED, "NewSwipe", ""));
            NextLearningContract.Permit current = permit(p, s);
            record(p, current, NextLearningContract.Kind.COMMITTED, "NewSwipe", "");
            assertTrue(p.snapshot(current).blocked.contains("NewSwipe"));
            assertFalse(p.dictionary().learned.contains("NewSwipe"));
            assertEquals(NextLearningContract.Mutation.APPLIED, mutate(c -> p.unblock("NewSwipe", p.epoch(), c)));
            assertFalse(enqueue(p, current, NextLearningContract.Kind.COMMITTED, "NewSwipe", ""));
            assertFalse(p.dictionary().blocked.contains("NewSwipe"));
        }
    }

    @Test public void providerReopenReadsActualFileAndDoesNotRestoreOptIn() throws Exception {
        FileDisk disk = new FileDisk(folder.getRoot().toPath().resolve("language.bin"));
        Clock clock = new Clock();
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(disk, clock)) {
            enable(p);
            assertEquals(NextLearningContract.Mutation.APPLIED, mutate(c -> p.register("OpenXR", p.epoch(), c)));
            NextLearningContract.Permit permit = permit(p, normal());
            for (int i = 0; i < 4; i++) {
                clock.time += DAY;
                record(p, permit, NextLearningContract.Kind.COMMITTED, "Neologism", "before");
            }
            assertTrue(p.snapshot(permit).scores.containsKey("Neologism"));
            assertEquals(NextLearningContract.Mutation.APPLIED, mutate(c -> p.delete("Forgotten", p.epoch(), c)));
        }
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(disk, clock)) {
            idle(p);
            assertTrue(p.ready());
            assertSame(NextLearningContract.Snapshot.EMPTY, p.snapshot(permit(p, normal())));
            enable(p);
            NextLearningContract.Permit permit = permit(p, normal());
            assertEquals(0.5, p.snapshot(permit).scores.get("OpenXR"), 0);
            assertTrue(p.snapshot(permit).scores.containsKey("Neologism"));
            assertTrue(p.snapshot(permit).blocked.contains("Forgotten"));
            assertEquals(NextLearningContract.Mutation.APPLIED, mutate(c -> p.clear(p.epoch(), c)));
        }
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(disk, clock)) {
            enable(p);
            assertTrue(p.dictionary().manual.isEmpty());
            assertTrue(p.dictionary().learned.isEmpty());
            assertTrue(p.dictionary().blocked.isEmpty());
        }
    }

    @Test public void queuedClearInvalidatesEarlierPermitsAndNoQueuedWordResurrects() throws Exception {
        BlockingDisk disk = new BlockingDisk();
        Clock clock = new Clock();
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(disk, clock)) {
            enable(p);
            NextLearningContract.Permit old = permit(p, normal());
            disk.hold = true;
            assertTrue(enqueue(p, old, NextLearningContract.Kind.COMMITTED, "Before", ""));
            try {
                assertTrue(disk.started.await(WAIT, TimeUnit.MILLISECONDS));
                AtomicReference<NextLearningContract.Mutation> result = new AtomicReference<>();
                p.clear(p.epoch(), result::set);
                assertNull(result.get()); // no callback before durability
                assertTrue(enqueue(p, old, NextLearningContract.Kind.COMMITTED, "After", ""));
                disk.release.countDown();
                idle(p);
                assertEquals(NextLearningContract.Mutation.APPLIED, result.get());
                assertNotEquals(old.epoch, p.epoch());
                assertSame(NextLearningContract.Snapshot.EMPTY, p.snapshot(old));
                assertTrue(p.dictionary().learned.isEmpty());
                assertTrue(NextLanguageLearningStore.decode(disk.bytes).entries.isEmpty());
            } finally { disk.release.countDown(); }
        }
    }

    @Test public void queuedDeleteTombstonePreventsResurrectionAndSurvivesRestart() throws Exception {
        BlockingDisk disk = new BlockingDisk();
        Clock clock = new Clock();
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(disk, clock)) {
            enable(p);
            NextLearningContract.Permit old = permit(p, normal());
            disk.hold = true;
            assertTrue(enqueue(p, old, NextLearningContract.Kind.COMMITTED, "Forgetme", ""));
            try {
                assertTrue(disk.started.await(WAIT, TimeUnit.MILLISECONDS));
                AtomicReference<NextLearningContract.Mutation> result = new AtomicReference<>();
                p.delete("Forgetme", p.epoch(), result::set);
                assertTrue(enqueue(p, old, NextLearningContract.Kind.COMMITTED, "Forgetme", ""));
                disk.release.countDown();
                idle(p);
                assertEquals(NextLearningContract.Mutation.APPLIED, result.get());
                assertFalse(p.dictionary().learned.contains("Forgetme"));
                assertTrue(p.dictionary().blocked.contains("Forgetme"));
            } finally { disk.release.countDown(); }
        }
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(disk, clock)) {
            enable(p);
            NextLearningContract.Permit permit = permit(p, normal());
            for (int i = 0; i < 5; i++) {
                clock.time += DAY;
                record(p, permit, NextLearningContract.Kind.COMMITTED, "Forgetme", "");
            }
            assertTrue(p.snapshot(permit).blocked.contains("Forgetme"));
            assertFalse(p.dictionary().learned.contains("Forgetme"));
        }
    }

    @Test public void sessionCloseAndOptOutRejectQueuedEventsAtWriteBoundary() throws Exception {
        BlockingDisk disk = new BlockingDisk();
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(disk, new Clock())) {
            enable(p);
            NextEditorSession s = normal();
            NextLearningContract.Permit old = permit(p, s);
            disk.hold = true;
            assertTrue(enqueue(p, old, NextLearningContract.Kind.COMMITTED, "AlreadyWriting", ""));
            try {
                assertTrue(disk.started.await(WAIT, TimeUnit.MILLISECONDS));
                NextEditorSession other = normal();
                NextLearningContract.Permit otherPermit = permit(p, other);
                assertTrue(enqueue(p, otherPermit, NextLearningContract.Kind.COMMITTED, "ClosedSession", ""));
                other.close();
                assertTrue(enqueue(p, old, NextLearningContract.Kind.COMMITTED, "OptedOut", ""));
                assertTrue(p.setLearningEnabled(false));
                assertTrue(p.setLearningEnabled(true));
                assertFalse(enqueue(p, old, NextLearningContract.Kind.COMMITTED, "OldPermit", ""));
                disk.release.countDown();
                idle(p);
                assertTrue(p.dictionary().learned.contains("AlreadyWriting"));
                assertFalse(p.dictionary().learned.contains("ClosedSession"));
                assertFalse(p.dictionary().learned.contains("OptedOut"));
            } finally { disk.release.countDown(); }
        }
    }

    @Test public void failedSaveIsNotAppliedAndInvalidatesPublication() throws Exception {
        MemoryDisk disk = new MemoryDisk();
        Clock clock = new Clock();
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(disk, clock)) {
            enable(p);
            assertEquals(NextLearningContract.Mutation.APPLIED, mutate(c -> p.register("Manual", p.epoch(), c)));
            NextLearningContract.Permit permit = permit(p, normal());
            disk.failWrites = true;
            assertEquals(NextLearningContract.Mutation.FAILED, mutate(c -> p.delete("Manual", p.epoch(), c)));
            assertFalse(p.ready());
            assertEquals(0, p.epoch());
            assertSame(NextLearningContract.Snapshot.EMPTY, p.snapshot(permit));
            assertTrue(NextLanguageLearningStore.decode(disk.bytes).entries.containsKey("Manual"));
        }
        disk.failWrites = false;
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(disk, clock)) {
            idle(p);
            assertTrue(p.dictionary().manual.contains("Manual"));
        }
    }

    @Test public void corruptFileRecoveryAndExpiryKeepOnlyValidCurrentData() throws Exception {
        MemoryDisk disk = new MemoryDisk();
        disk.bytes = new byte[] {1, 2, 3};
        Clock clock = new Clock();
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(disk, clock)) {
            idle(p);
            assertTrue(p.ready());
            assertTrue(p.requiresRecoveryConsent());
            assertFalse(p.setLearningEnabled(true));
            assertTrue(NextLanguageLearningStore.decode(disk.bytes).entries.isEmpty());
        }
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(disk, clock)) {
            idle(p);
            assertTrue(p.requiresRecoveryConsent()); // persisted, not a transient UI flag
            assertFalse(p.setLearningEnabled(true));
            assertEquals(NextLearningContract.Mutation.APPLIED, mutate(c -> p.acknowledgeRecovery(p.epoch(), c)));
            assertFalse(p.requiresRecoveryConsent());
            enable(p);
            assertEquals(NextLearningContract.Mutation.APPLIED, mutate(c -> p.register("Manual", p.epoch(), c)));
            assertEquals(NextLearningContract.Mutation.APPLIED, mutate(c -> p.delete("Blocked", p.epoch(), c)));
            NextLearningContract.Permit permit = permit(p, normal());
            for (int i = 0; i < 4; i++) {
                clock.time += DAY;
                record(p, permit, NextLearningContract.Kind.COMMITTED, "Learned", "");
            }
            assertTrue(p.snapshot(permit).scores.containsKey("Learned"));
            clock.time += NextLanguageLearningStore.RETENTION_MS;
            assertFalse(p.snapshot(permit).scores.containsKey("Learned"));
            assertTrue(p.snapshot(permit).scores.containsKey("Manual"));
            idle(p);
            assertFalse(NextLanguageLearningStore.decode(disk.bytes).entries.containsKey("Learned"));
            assertTrue(p.snapshot(permit).blocked.contains("Blocked"));
        }
    }

    @Test public void reopeningProviderWithinSameProcessNeverReusesPermitEpoch() throws Exception {
        MemoryDisk disk = new MemoryDisk();
        Clock clock = new Clock();
        NextEditorSession session = normal();
        NextLearningContract.Permit old;
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(disk, clock)) {
            enable(p);
            old = permit(p, session);
        }
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(disk, clock)) {
            enable(p);
            assertNotEquals(old.epoch, p.epoch());
            assertSame(NextLearningContract.Snapshot.EMPTY, p.snapshot(old));
            assertFalse(enqueue(p, old, NextLearningContract.Kind.COMMITTED, "OldPermit", ""));
        }
    }

    @Test public void sessionCloseAloneRejectsQueuedEventsWithoutOptOut() throws Exception {
        BlockingDisk disk = new BlockingDisk();
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(disk, new Clock())) {
            enable(p);
            NextLearningContract.Permit first = permit(p, normal());
            disk.hold = true;
            assertTrue(enqueue(p, first, NextLearningContract.Kind.COMMITTED, "AlreadyWriting", ""));
            try {
                assertTrue(disk.started.await(WAIT, TimeUnit.MILLISECONDS));
                NextEditorSession closing = normal();
                NextLearningContract.Permit stale = permit(p, closing);
                assertTrue(enqueue(p, stale, NextLearningContract.Kind.COMMITTED, "ClosedSession", ""));
                closing.close();
                disk.release.countDown();
                idle(p);
                assertTrue(p.dictionary().learned.contains("AlreadyWriting"));
                assertFalse(p.dictionary().learned.contains("ClosedSession"));
                assertFalse(enqueue(p, stale, NextLearningContract.Kind.COMMITTED, "ClosedSession", ""));
            } finally { disk.release.countDown(); }
        }
    }

    @Test public void replacementRequiresVerifiedRetypeAndNeverPromotesNewWordAlone() throws Exception {
        Clock clock = new Clock();
        try (NextLearnedScoreProvider p = new NextLearnedScoreProvider(new MemoryDisk(), clock)) {
            enable(p);
            NextLearningContract.Permit permit = permit(p, normal());
            assertFalse(p.enqueueReplacement(permit, "teh", "the", 100, false));
            assertFalse(p.enqueueReplacement(permit, "teh", "", 100, true));
            assertFalse(p.enqueueReplacement(permit, "teh", "the", 3000, true));
            assertTrue(p.enqueueReplacement(permit, "teh", "the", 100, true));
            idle(p);
            clock.time += STEP;
            assertTrue(p.enqueueReplacement(permit, "teh", "the", 100, true));
            idle(p);
            assertFalse(p.snapshot(permit).scores.containsKey("teh"));
            assertFalse(p.dictionary().learned.contains("the"));
        }
    }
}
