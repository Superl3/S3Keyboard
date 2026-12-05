package com.superl3.s3keyboard;

import android.content.Context;
import android.util.AtomicFile;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.CRC32;

/** Worker-owned, bounded aggregate word statistics. No sentence or word-pair history. */
final class NextLanguageLearningStore {
    static final long DAY_MS = 86_400_000L;
    static final long RETENTION_MS = 30 * DAY_MS;
    static final long OBSERVATION_MS = 300_000L;
    static final int MAX_BYTES = 64 * 1024;
    static final int CONTEXTS = 5;
    private static final int MAX_COUNT = 32;
    private static final int MAGIC = 0x53334631;
    private static final int SCHEMA = 1;

    interface Persistence {
        byte[] read() throws IOException;
        void write(byte[] bytes) throws IOException;
    }

    /** noBackupFilesDir excludes Android backup and device transfer. One provider per process. */
    static Persistence privateStorage(Context context) {
        final File path = new File(context.getNoBackupFilesDir(), "next-language-v1.bin");
        final AtomicFile file = new AtomicFile(path);
        return new Persistence() {
            @Override public byte[] read() throws IOException {
                try (FileInputStream input = file.openRead()) {
                    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                    byte[] buffer = new byte[4096];
                    for (int n; (n = input.read(buffer)) != -1;) {
                        if (bytes.size() + n > MAX_BYTES) throw new CorruptData();
                        bytes.write(buffer, 0, n);
                    }
                    return bytes.toByteArray();
                } catch (FileNotFoundException e) {
                    // A .new without any committed base is an interrupted first write.
                    // Never read it as a committed record; startWrite will replace it.
                    if (path.exists() || new File(path.getPath() + ".bak").exists()) throw e;
                    return null;
                }
            }

            @Override public void write(byte[] bytes) throws IOException {
                FileOutputStream output = file.startWrite();
                try {
                    output.write(bytes);
                    output.getFD().sync();
                } catch (IOException | RuntimeException e) {
                    file.failWrite(output);
                    throw e;
                }
                file.finishWrite(output);
                // AtomicFile.finishWrite has no success return. Verify committed bytes.
                if (!Arrays.equals(bytes, read())) throw new IOException("Language store commit failed");
            }
        };
    }

    static final class CorruptData extends IOException {
        CorruptData() { super("Invalid language store"); }
    }

    static final class UnsupportedSchema extends IOException {
        UnsupportedSchema() { super("Unsupported language store schema"); }
    }

    static final class Entry {
        boolean manual;
        int commits, picks, rejects, replacements, correctedAway;
        long firstCommit, lastCommit, lastPick, lastReject, lastReplacement, lastCorrectedAway, lastSeen;
        final int[] context = new int[CONTEXTS];

        Entry copy() {
            Entry e = new Entry();
            e.manual = manual; e.commits = commits; e.picks = picks;
            e.rejects = rejects; e.replacements = replacements; e.correctedAway = correctedAway;
            e.firstCommit = firstCommit; e.lastCommit = lastCommit; e.lastPick = lastPick;
            e.lastReject = lastReject; e.lastReplacement = lastReplacement;
            e.lastCorrectedAway = lastCorrectedAway; e.lastSeen = lastSeen;
            System.arraycopy(context, 0, e.context, 0, CONTEXTS);
            return e;
        }

        double score(int bucket) {
            if (manual) return 0.5;
            // Repetition alone has a deliberately small ceiling. Negative evidence never
            // becomes a negative engine score or overrides the base dictionary.
            if (replacements + correctedAway >= 2) return 0;
            double score = commits >= 4 && lastCommit - firstCommit >= DAY_MS
                    ? Math.min(0.15, 0.08 + 0.01 * (commits - 4)) : 0;
            int net = picks - rejects;
            if (net >= 3) score = Math.max(score, Math.min(0.16, 0.10 + 0.01 * (net - 3)));
            if (score > 0 && bucket > 0 && context[bucket] >= 3) score += 0.03;
            return Math.min(0.19, score);
        }
    }

    static final class State {
        long epoch;
        boolean recoveryConsentRequired;
        final Map<String, Entry> entries = new LinkedHashMap<>();
        final Set<String> blocked = new LinkedHashSet<>();

        State(long epoch) { this.epoch = epoch; }

        State copy() {
            State next = new State(epoch);
            next.recoveryConsentRequired = recoveryConsentRequired;
            for (Map.Entry<String, Entry> e : entries.entrySet()) next.entries.put(e.getKey(), e.getValue().copy());
            next.blocked.addAll(blocked);
            return next;
        }

        boolean prune(long now) {
            boolean changed = false;
            Iterator<Entry> it = entries.values().iterator();
            while (it.hasNext()) {
                Entry e = it.next();
                if (!e.manual && (e.lastSeen > now || now - e.lastSeen >= RETENTION_MS)) {
                    it.remove();
                    changed = true;
                }
            }
            return changed;
        }

        long expiresAt() {
            long expiry = Long.MAX_VALUE;
            for (Entry e : entries.values()) if (!e.manual) {
                long end = e.lastSeen > Long.MAX_VALUE - RETENTION_MS
                        ? Long.MAX_VALUE : e.lastSeen + RETENTION_MS;
                expiry = Math.min(expiry, end);
            }
            return expiry;
        }

        private Entry entry(String word, long now) {
            return entry(word, now, null);
        }

        private Entry entry(String word, long now, String protectedWord) {
            Entry existing = entries.get(word);
            if (existing != null) return existing;
            if (entries.size() == NextUserDictionary.LIMIT) {
                String victim = null;
                Entry oldest = null;
                for (Map.Entry<String, Entry> item : entries.entrySet()) {
                    Entry e = item.getValue();
                    if (e.manual || item.getKey().equals(protectedWord)) continue;
                    if (oldest == null || (e.score(0) == 0 && oldest.score(0) > 0)
                            || ((e.score(0) == 0) == (oldest.score(0) == 0)
                            && e.lastSeen < oldest.lastSeen)) {
                        victim = item.getKey(); oldest = e;
                    }
                }
                if (victim == null) return null;
                entries.remove(victim);
            }
            Entry created = new Entry();
            created.lastSeen = now;
            entries.put(word, created);
            return created;
        }

        boolean register(String word, long now) {
            Entry e = entry(word, now);
            if (e == null) return false;
            Entry manual = new Entry();
            manual.manual = true;
            manual.lastSeen = now;
            entries.put(word, manual);
            blocked.remove(word); // Explicit registration may undo a block.
            return true;
        }

        boolean block(String word) {
            // Never silently evict a tombstone: that would permit resurrection.
            if (!blocked.contains(word) && blocked.size() == NextUserDictionary.LIMIT) return false;
            entries.remove(word);
            blocked.add(word);
            return true;
        }

        boolean rename(String oldWord, String newWord, long now) {
            Entry e = entries.get(oldWord);
            if (e == null || !e.manual) return false;
            if (oldWord.equals(newWord)) return true;
            if (!block(oldWord)) return false;
            return register(newWord, now);
        }

        private static boolean spaced(long previous, long now) {
            return previous == 0 || (now >= previous && now - previous >= OBSERVATION_MS);
        }

        boolean commit(String word, String previous, long now) {
            if (blocked.contains(word)) return false;
            Entry e = entry(word, now);
            if (e == null || e.manual || !spaced(e.lastCommit, now)) return false;
            if (e.commits == 0) e.firstCommit = now;
            e.commits = Math.min(MAX_COUNT, e.commits + 1);
            e.lastCommit = now;
            e.lastSeen = now;
            int bucket = blocked.contains(previous) ? 0 : contextBucket(previous);
            if (bucket > 0) e.context[bucket] = Math.min(MAX_COUNT, e.context[bucket] + 1);
            return true;
        }

        boolean pick(String chosen, String original, long now) {
            if (blocked.contains(chosen) || blocked.contains(original) || !near(chosen, original)) return false;
            Entry e = entry(chosen, now);
            if (e == null || e.manual || !spaced(e.lastPick, now)) return false;
            e.picks = Math.min(MAX_COUNT, e.picks + 1);
            e.lastPick = now;
            e.lastSeen = now;
            Entry old = entry(original, now, chosen);
            if (old != null && !old.manual && spaced(old.lastCorrectedAway, now)) {
                old.correctedAway = Math.min(MAX_COUNT, old.correctedAway + 1);
                old.lastCorrectedAway = now;
                old.lastSeen = now;
            }
            return true;
        }

        boolean reject(String rejected, String restored, long now) {
            if (blocked.contains(rejected) || blocked.contains(restored) || !near(rejected, restored)) return false;
            Entry e = entries.get(rejected);
            // An unobserved candidate should not cause a new raw-word record.
            if (e == null || e.manual || e.picks <= e.rejects
                    || (e.lastReject != 0 && e.lastReject == now)) return false;
            e.rejects = Math.min(MAX_COUNT, e.rejects + 1);
            e.lastReject = now;
            e.lastSeen = now;
            // Undo a recent explicit pick's suppression, not independent retype evidence.
            Entry old = entries.get(restored);
            if (old != null && !old.manual && old.correctedAway > 0
                    && old.lastCorrectedAway == e.lastPick && now >= e.lastPick
                    && now - e.lastPick <= OBSERVATION_MS) {
                old.correctedAway--;
                old.lastCorrectedAway = 0;
                old.lastSeen = now;
            }
            return true;
        }

        boolean replacement(String original, String replacement, long now) {
            return !blocked.contains(replacement) && near(original, replacement)
                    && negativeReplacement(original, now);
        }

        private boolean negativeReplacement(String original, long now) {
            if (blocked.contains(original)) return false;
            Entry e = entry(original, now);
            if (e == null || e.manual || !spaced(e.lastReplacement, now)) return false;
            e.replacements = Math.min(MAX_COUNT, e.replacements + 1);
            e.lastReplacement = now;
            e.lastSeen = now;
            return true;
        }

        NextLearningContract.Snapshot snapshot(int bucket, boolean manualOnly) {
            Map<String, Double> scores = new LinkedHashMap<>();
            for (Map.Entry<String, Entry> item : entries.entrySet()) {
                Entry e = item.getValue();
                if (manualOnly && !e.manual) continue;
                double score = e.score(bucket);
                if (score > 0) scores.put(item.getKey(), score);
            }
            return new NextLearningContract.Snapshot(scores, blocked);
        }

        NextUserDictionary.View dictionary(boolean manualOnly) {
            Set<String> manual = new LinkedHashSet<>();
            Set<String> learned = new LinkedHashSet<>();
            for (Map.Entry<String, Entry> item : entries.entrySet()) {
                if (item.getValue().manual) manual.add(item.getKey());
                else if (!manualOnly) learned.add(item.getKey());
            }
            return new NextUserDictionary.View(manual, learned, blocked);
        }
    }

    /** Very coarse context, deliberately not a retained previous word or reconstructable pair. */
    static int contextBucket(String previous) {
        if (!NextUserDictionary.validWord(previous)) return 0;
        int cp = previous.codePointBefore(previous.length());
        if (cp >= 0xAC00 && cp <= 0xD7A3) return (cp - 0xAC00) % 28 == 0 ? 1 : 2;
        if ((cp >= 'A' && cp <= 'Z') || (cp >= 'a' && cp <= 'z')) return 3;
        return 4;
    }

    /** Conservative one-code-point edit or adjacent transposition; not a language model. */
    static boolean near(String a, String b) {
        if (!NextUserDictionary.validWord(a) || !NextUserDictionary.validWord(b) || a.equals(b)) return false;
        int[] x = codePoints(a), y = codePoints(b);
        if (Math.min(x.length, y.length) < 2 || Math.abs(x.length - y.length) > 1) return false;
        if (x.length == y.length) {
            int first = -1, second = -1;
            for (int i = 0; i < x.length; i++) if (x[i] != y[i]) {
                if (first < 0) first = i;
                else if (second < 0) second = i;
                else return false;
            }
            return second < 0 || (second == first + 1 && x[first] == y[second] && x[second] == y[first]);
        }
        if (x.length > y.length) { int[] temp = x; x = y; y = temp; }
        int i = 0;
        while (i < x.length && x[i] == y[i]) i++;
        for (; i < x.length; i++) if (x[i] != y[i + 1]) return false;
        return true;
    }

    private static int[] codePoints(String s) {
        int[] out = new int[s.codePointCount(0, s.length())];
        for (int i = 0, j = 0; i < s.length(); j++) {
            int cp = s.codePointAt(i);
            out[j] = cp;
            i += Character.charCount(cp);
        }
        return out;
    }

    static byte[] encode(State state) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(MAGIC); out.writeInt(SCHEMA); out.writeLong(state.epoch);
        out.writeBoolean(state.recoveryConsentRequired);
        out.writeInt(state.entries.size());
        for (Map.Entry<String, Entry> item : state.entries.entrySet()) {
            Entry e = item.getValue();
            out.writeUTF(item.getKey()); out.writeBoolean(e.manual);
            out.writeInt(e.commits); out.writeInt(e.picks); out.writeInt(e.rejects); out.writeInt(e.replacements);
            out.writeInt(e.correctedAway);
            out.writeLong(e.firstCommit); out.writeLong(e.lastCommit); out.writeLong(e.lastPick);
            out.writeLong(e.lastReject); out.writeLong(e.lastReplacement);
            out.writeLong(e.lastCorrectedAway); out.writeLong(e.lastSeen);
            for (int n : e.context) out.writeInt(n);
        }
        out.writeInt(state.blocked.size());
        for (String word : state.blocked) out.writeUTF(word);
        out.flush();
        CRC32 crc = new CRC32();
        crc.update(bytes.toByteArray());
        out.writeLong(crc.getValue());
        out.flush();
        if (bytes.size() > MAX_BYTES) throw new IOException("Language store limit");
        return bytes.toByteArray();
    }

    static State decode(byte[] bytes) throws IOException {
        if (bytes == null || bytes.length < 32 || bytes.length > MAX_BYTES) throw new CorruptData();
        try {
            CRC32 crc = new CRC32();
            crc.update(bytes, 0, bytes.length - 8);
            DataInputStream trailer = new DataInputStream(new ByteArrayInputStream(bytes, bytes.length - 8, 8));
            if (trailer.readLong() != crc.getValue()) throw new CorruptData();
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes, 0, bytes.length - 8));
            if (in.readInt() != MAGIC) throw new CorruptData();
            if (in.readInt() != SCHEMA) throw new UnsupportedSchema();
            long epoch = in.readLong();
            if (epoch <= 0 || epoch == Long.MAX_VALUE) throw new CorruptData();
            State state = new State(epoch);
            state.recoveryConsentRequired = in.readBoolean();
            int count = boundedSize(in.readInt());
            for (int i = 0; i < count; i++) {
                String word = in.readUTF();
                if (!NextUserDictionary.validWord(word) || state.entries.containsKey(word)) throw new CorruptData();
                Entry e = new Entry();
                e.manual = in.readBoolean();
                e.commits = boundedCount(in.readInt()); e.picks = boundedCount(in.readInt());
                e.rejects = boundedCount(in.readInt()); e.replacements = boundedCount(in.readInt());
                e.correctedAway = boundedCount(in.readInt());
                e.firstCommit = positiveOrZero(in.readLong()); e.lastCommit = positiveOrZero(in.readLong());
                e.lastPick = positiveOrZero(in.readLong()); e.lastReject = positiveOrZero(in.readLong());
                e.lastReplacement = positiveOrZero(in.readLong());
                e.lastCorrectedAway = positiveOrZero(in.readLong()); e.lastSeen = positiveOrZero(in.readLong());
                if (e.lastSeen == 0 || e.firstCommit > e.lastCommit || e.lastCommit > e.lastSeen
                        || e.lastPick > e.lastSeen || e.lastReject > e.lastSeen || e.lastReplacement > e.lastSeen
                        || e.lastCorrectedAway > e.lastSeen || e.rejects > e.picks
                        || (e.commits > 0 && e.firstCommit == 0)) throw new CorruptData();
                for (int j = 0; j < CONTEXTS; j++) e.context[j] = boundedCount(in.readInt());
                state.entries.put(word, e);
            }
            count = boundedSize(in.readInt());
            for (int i = 0; i < count; i++) {
                String word = in.readUTF();
                if (!NextUserDictionary.validWord(word) || state.entries.containsKey(word)
                        || !state.blocked.add(word)) throw new CorruptData();
            }
            if (in.available() != 0) throw new CorruptData();
            return state;
        } catch (UnsupportedSchema | CorruptData e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new CorruptData();
        }
    }

    private static int boundedSize(int n) throws CorruptData {
        if (n < 0 || n > NextUserDictionary.LIMIT) throw new CorruptData();
        return n;
    }

    private static int boundedCount(int n) throws CorruptData {
        if (n < 0 || n > MAX_COUNT) throw new CorruptData();
        return n;
    }

    private static long positiveOrZero(long n) throws CorruptData {
        if (n < 0) throw new CorruptData();
        return n;
    }

    private NextLanguageLearningStore() {}
}
