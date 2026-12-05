package com.superl3.s3keyboard;

import android.content.Context;
import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * F provider. Only the worker accesses persistence and mutable State. The input thread
 * sees one volatile immutable publication and submits bounded tasks.
 */
final class NextLearnedScoreProvider implements NextLearningContract.Provider, AutoCloseable {
    interface Clock { long now(); }
    private interface Change { boolean apply(NextLanguageLearningStore.State next, long now); }
    // A provider may be closed/reopened inside one Android process. No old permit
    // may become valid merely because its epoch was not persisted on opt-out.
    private static final AtomicLong LAST_EPOCH = new AtomicLong();

    private static long reserveEpoch(long floor) {
        while (true) {
            long previous = LAST_EPOCH.get();
            long maximum = Math.max(previous, floor);
            if (maximum >= Long.MAX_VALUE - 1) throw new IllegalStateException("Language epoch exhausted");
            if (LAST_EPOCH.compareAndSet(previous, maximum + 1)) return maximum + 1;
        }
    }

    private static final class Cache {
        final NextLearningContract.Snapshot[] snapshots =
                new NextLearningContract.Snapshot[NextLanguageLearningStore.CONTEXTS];
        final NextLearningContract.Snapshot manual;
        final NextUserDictionary.View dictionary, manualDictionary;
        final long expiresAt, madeAt;
        final boolean recoveryConsentRequired;

        Cache(NextLanguageLearningStore.State state, long now) {
            for (int i = 0; i < snapshots.length; i++) snapshots[i] = state.snapshot(i, false);
            manual = state.snapshot(0, true);
            dictionary = state.dictionary(false);
            manualDictionary = state.dictionary(true);
            expiresAt = state.expiresAt();
            madeAt = now;
            recoveryConsentRequired = state.recoveryConsentRequired;
        }

        boolean expired(long now) { return now < madeAt || now >= expiresAt; }
    }

    private static final class Publication {
        final long epoch;
        final boolean enabled;
        final Cache cache;
        Publication(long epoch, boolean enabled, Cache cache) {
            this.epoch = epoch; this.enabled = enabled; this.cache = cache;
        }
    }

    private final Object gate = new Object();
    private final NextLanguageLearningStore.Persistence disk;
    private final Clock clock;
    private final NextLearningQueue queue = new NextLearningQueue();
    private final AtomicBoolean maintenanceQueued = new AtomicBoolean();
    private volatile Publication publication;
    private volatile boolean closed;
    // Worker only. Never publish a mutable State.
    private NextLanguageLearningStore.State state;

    static NextLearnedScoreProvider open(Context context) {
        Context application = Objects.requireNonNull(context.getApplicationContext());
        // Resolve the directory lazily on the worker, not on the input thread.
        return new NextLearnedScoreProvider(new NextLanguageLearningStore.Persistence() {
            private NextLanguageLearningStore.Persistence delegate;
            private NextLanguageLearningStore.Persistence disk() {
                if (delegate == null) delegate = NextLanguageLearningStore.privateStorage(application);
                return delegate;
            }
            @Override public byte[] read() throws IOException { return disk().read(); }
            @Override public void write(byte[] bytes) throws IOException { disk().write(bytes); }
        }, System::currentTimeMillis);
    }

    NextLearnedScoreProvider(NextLanguageLearningStore.Persistence disk, Clock clock) {
        this.disk = Objects.requireNonNull(disk);
        this.clock = Objects.requireNonNull(clock);
        queue.offer(this::load);
    }

    private long now() {
        // Store only five-minute resolution for aggregate last-use time.
        long quantum = NextLanguageLearningStore.OBSERVATION_MS;
        return Math.max(1L, clock.now() / quantum * quantum);
    }

    private void load() {
        try {
            long time = now();
            NextLanguageLearningStore.State loaded;
            boolean write = false;
            try {
                byte[] bytes = disk.read();
                if (bytes == null) {
                    loaded = new NextLanguageLearningStore.State(time);
                    write = true;
                } else loaded = NextLanguageLearningStore.decode(bytes);
            } catch (NextLanguageLearningStore.CorruptData e) {
                // Never resurrect a previous or partially decoded dictionary.
                loaded = new NextLanguageLearningStore.State(time);
                // Tombstones may have been lost. Require a new explicit decision
                // before resuming learning, even if an old preference was enabled.
                loaded.recoveryConsentRequired = true;
                write = true;
            }
            write |= loaded.prune(time);
            if (write) disk.write(NextLanguageLearningStore.encode(loaded));
            Cache cache = new Cache(loaded, time);
            synchronized (gate) {
                if (closed) return;
                state = loaded;
                // Opt-in is never restored from the word file.
                publication = new Publication(reserveEpoch(loaded.epoch), false, cache);
            }
        } catch (IOException | RuntimeException e) {
            failClosed();
        }
    }

    boolean ready() { return publication != null && !closed; }

    boolean requiresRecoveryConsent() {
        Publication p = publication;
        return p != null && p.cache.recoveryConsentRequired;
    }

    long epoch() {
        Publication p = publication;
        return p == null || closed ? 0 : p.epoch;
    }

    /** M supplies current explicit opt-in; each transition revokes all old permits. */
    boolean setLearningEnabled(boolean enabled) {
        synchronized (gate) {
            Publication p = publication;
            if (closed || p == null) return false;
            if (enabled && p.cache.recoveryConsentRequired) return false;
            if (p.enabled == enabled) return true;
            try {
                publication = new Publication(reserveEpoch(p.epoch), enabled, p.cache);
                return true;
            } catch (IllegalStateException e) {
                publication = null;
                return false;
            }
        }
    }

    private boolean allows(Publication p, NextLearningContract.Permit permit) {
        return !closed && p != null && p.enabled && permit != null && permit.allows(p.epoch);
    }

    @Override public NextLearningContract.Snapshot snapshot(NextLearningContract.Permit permit) {
        return snapshotForContext(permit, null);
    }

    /** Optional F extension; N0 provider still supplies the context-neutral snapshot. */
    NextLearningContract.Snapshot snapshotForContext(NextLearningContract.Permit permit, String previousWord) {
        Publication p = publication;
        if (!allows(p, permit)) return NextLearningContract.Snapshot.EMPTY;
        if (p.cache.expired(now())) {
            maintenance();
            return p.cache.manual;
        }
        return p.cache.snapshots[NextLanguageLearningStore.contextBucket(previousWord)];
    }

    NextUserDictionary.View dictionary() {
        Publication p = publication;
        if (closed || p == null) return NextUserDictionary.View.EMPTY;
        if (p.cache.expired(now())) {
            maintenance();
            return p.cache.manualDictionary;
        }
        return p.cache.dictionary;
    }

    @Override public boolean enqueue(NextLearningContract.Event event) {
        if (event == null || !allows(publication, event.permit)) return false;
        return queue.offer(() -> learn(event.permit, (next, time) -> {
            switch (event.kind) {
                case COMMITTED: return next.commit(event.word, event.previousWord, time);
                case EXPLICIT_PICK: return next.pick(event.word, event.previousWord, time);
                case REJECTED: return next.reject(event.word, event.previousWord, time);
                default: return false;
            }
        }));
    }

    /**
     * M may call only after observing an actual committed word replaced in the exact
     * same range, with a verified immediate retype (not backspace alone).
     * The replacement is not learned from this signal.
     */
    boolean enqueueReplacement(NextLearningContract.Permit permit, String original, String replacement,
                               long elapsedMs, boolean exactRangeVerified) {
        if (!exactRangeVerified || elapsedMs <= 0 || elapsedMs > 2000
                || !allows(publication, permit) || !NextUserDictionary.validWord(original)
                || !NextUserDictionary.validWord(replacement) || original.equals(replacement))
            return false;
        return queue.offer(() -> learn(permit, (next, time) -> next.replacement(original, replacement, time)));
    }

    private void learn(NextLearningContract.Permit permit, Change change) {
        Publication p = publication;
        if (!allows(p, permit)) return;
        try {
            long time = now();
            NextLanguageLearningStore.State next = state.copy();
            boolean changed = next.prune(time);
            changed |= change.apply(next, time);
            if (!changed) return;
            next.epoch = p.epoch;
            // Last check immediately before starting durable I/O. No I/O under gate.
            if (!allows(publication, permit)) return;
            save(next, time, false);
        } catch (IOException | RuntimeException e) {
            failClosed();
        }
    }

    private void maintenance() {
        if (closed || !maintenanceQueued.compareAndSet(false, true)) return;
        if (!queue.offer(() -> {
            try {
                Publication p = publication;
                if (closed || p == null) return;
                long time = now();
                NextLanguageLearningStore.State next = state.copy();
                if (next.prune(time)) {
                    next.epoch = p.epoch;
                    save(next, time, false);
                } else publish(next, time, false);
            } catch (IOException | RuntimeException e) {
                failClosed();
            } finally {
                maintenanceQueued.set(false);
            }
        })) maintenanceQueued.set(false);
    }

    void register(String word, long expectedEpoch, NextLearningContract.Completion completion) {
        if (!NextUserDictionary.validWord(word)) {
            complete(completion, NextLearningContract.Mutation.FAILED); return;
        }
        admin(expectedEpoch, (next, time) -> next.register(word, time), completion);
    }

    void rename(String oldWord, String newWord, long expectedEpoch, NextLearningContract.Completion completion) {
        if (!NextUserDictionary.validWord(oldWord) || !NextUserDictionary.validWord(newWord)) {
            complete(completion, NextLearningContract.Mutation.FAILED); return;
        }
        admin(expectedEpoch, (next, time) -> next.rename(oldWord, newWord, time), completion);
    }

    /** Delete includes a durable tombstone. Same policy as an explicit learning block. */
    @Override public void delete(String word, long expectedEpoch, NextLearningContract.Completion completion) {
        if (!NextUserDictionary.validWord(word)) {
            complete(completion, NextLearningContract.Mutation.FAILED); return;
        }
        admin(expectedEpoch, (next, time) -> next.block(word), completion);
    }

    void unblock(String word, long expectedEpoch, NextLearningContract.Completion completion) {
        if (!NextUserDictionary.validWord(word)) {
            complete(completion, NextLearningContract.Mutation.FAILED); return;
        }
        admin(expectedEpoch, (next, time) -> { next.blocked.remove(word); return true; }, completion);
    }

    @Override public void clear(long expectedEpoch, NextLearningContract.Completion completion) {
        admin(expectedEpoch, (next, time) -> {
            next.entries.clear(); next.blocked.clear();
            next.recoveryConsentRequired = false;
            return true;
        }, completion);
    }

    /** Call only after the user explicitly acknowledges the loss of recovered data. */
    void acknowledgeRecovery(long expectedEpoch, NextLearningContract.Completion completion) {
        admin(expectedEpoch, (next, time) -> { next.recoveryConsentRequired = false; return true; }, completion);
    }

    interface EncryptedExport { void complete(byte[] encrypted); }

    /** Explicit backup only. Raw state never leaves the single-writer worker. */
    void exportEncrypted(char[] password, long expected, EncryptedExport completion) {
        if (!NextEncryptedDictionaryBackup.validPassword(password) || completion == null) {
            if (completion != null) completion.complete(null);
            return;
        }
        char[] secret = password.clone();
        if (!queue.offer(() -> {
            byte[] result = null, plain = null;
            try {
                Publication current = publication;
                if (!closed && current != null && current.epoch == expected && state != null
                        && !state.recoveryConsentRequired) {
                    NextLanguageLearningStore.State snapshot = state.copy();
                    snapshot.prune(now());
                    plain = NextLanguageLearningStore.encode(snapshot);
                    byte[] encrypted = NextEncryptedDictionaryBackup.encrypt(plain, secret);
                    Publication live = publication;
                    if (!closed && live != null && live.epoch == expected) result = encrypted;
                }
            } catch (IOException | java.security.GeneralSecurityException | RuntimeException unavailable) {
                // Export failure must not disable a valid local dictionary.
            } finally {
                java.util.Arrays.fill(secret, '\0');
                if (plain != null) java.util.Arrays.fill(plain, (byte)0);
            }
            completion.complete(result);
        })) {
            java.util.Arrays.fill(secret, '\0');
            completion.complete(null);
        }
    }

    void restoreBackup(NextLanguageLearningStore.State backup, long expected,
                       NextLearningContract.Completion completion) {
        if (backup == null || backup.recoveryConsentRequired) {
            complete(completion, NextLearningContract.Mutation.FAILED);
            return;
        }
        NextLanguageLearningStore.State copy = backup.copy();
        admin(expected, (next, time) -> {
            next.entries.clear(); next.entries.putAll(copy.entries);
            next.blocked.clear(); next.blocked.addAll(copy.blocked);
            next.recoveryConsentRequired = false;
            next.prune(time);
            return true;
        }, completion);
    }

    /** Management is available while learning is opted out so users can always delete. */
    private void admin(long expected, Change change, NextLearningContract.Completion completion) {
        Objects.requireNonNull(completion);
        Publication p = publication;
        if (closed || p == null) {
            complete(completion, closed ? NextLearningContract.Mutation.DISABLED : NextLearningContract.Mutation.FAILED);
            return;
        }
        if (expected <= 0 || p.epoch != expected) {
            complete(completion, NextLearningContract.Mutation.STALE_EPOCH);
            return;
        }
        if (!queue.offer(() -> {
            Publication current = publication;
            if (closed || current == null) {
                complete(completion, closed ? NextLearningContract.Mutation.DISABLED : NextLearningContract.Mutation.FAILED);
                return;
            }
            if (current.epoch != expected || expected >= Long.MAX_VALUE - 1) {
                complete(completion, NextLearningContract.Mutation.STALE_EPOCH);
                return;
            }
            try {
                long time = now();
                NextLanguageLearningStore.State next = state.copy();
                next.prune(time);
                if (!change.apply(next, time)) {
                    complete(completion, NextLearningContract.Mutation.FAILED);
                    return;
                }
                Publication before = publication;
                if (closed || before == null || before.epoch != expected) {
                    complete(completion, NextLearningContract.Mutation.STALE_EPOCH);
                    return;
                }
                next.epoch = reserveEpoch(expected);
                save(next, time, true);
                complete(completion, NextLearningContract.Mutation.APPLIED);
            } catch (IOException | RuntimeException e) {
                failClosed();
                complete(completion, NextLearningContract.Mutation.FAILED);
            }
        })) complete(completion, NextLearningContract.Mutation.FAILED);
    }

    private void save(NextLanguageLearningStore.State next, long time, boolean revoke) throws IOException {
        disk.write(NextLanguageLearningStore.encode(next));
        publish(next, time, revoke);
    }

    private void publish(NextLanguageLearningStore.State next, long time, boolean revoke) {
        Cache cache = new Cache(next, time);
        synchronized (gate) {
            Publication p = publication;
            if (closed || p == null) return;
            state = next;
            // Advance the latest live epoch even if opt-in changed during the write.
            long epoch = revoke ? (next.epoch > p.epoch ? next.epoch : reserveEpoch(p.epoch)) : p.epoch;
            publication = new Publication(epoch, p.enabled, cache);
        }
    }

    private void failClosed() {
        synchronized (gate) { publication = null; }
        state = null;
    }

    private static void complete(NextLearningContract.Completion completion, NextLearningContract.Mutation result) {
        Objects.requireNonNull(completion);
        // Completion may be on worker or caller on immediate failure. M marshals to UI.
        try { completion.complete(result); } catch (RuntimeException ignored) { /* no sensitive logging */ }
    }

    boolean awaitIdle(long timeoutMs) throws InterruptedException { return queue.awaitIdle(timeoutMs); }

    @Override public void close() {
        synchronized (gate) {
            closed = true;
            publication = null;
        }
        queue.close();
    }
}
