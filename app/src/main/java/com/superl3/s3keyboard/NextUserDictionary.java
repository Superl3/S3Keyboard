package com.superl3.s3keyboard;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** Local dictionary management. No editor or external storage access. */
final class NextUserDictionary {
    static final int LIMIT = NextLearningContract.MAX_WORDS;

    static boolean validWord(String word) {
        if (word == null || word.isEmpty() || word.length() > NextLearningContract.MAX_WORD_UTF16
                || !Character.isLetter(word.codePointAt(0))) return false;
        for (int i = 0; i < word.length();) {
            int cp = word.codePointAt(i);
            int type = Character.getType(cp);
            if (!Character.isLetter(cp) && type != Character.NON_SPACING_MARK
                    && type != Character.COMBINING_SPACING_MARK) return false;
            i += Character.charCount(cp);
        }
        return true;
    }

    /** Local settings UI only. Not a backup payload or a diagnostic representation. */
    static final class View {
        static final View EMPTY = new View(Collections.emptySet(), Collections.emptySet(), Collections.emptySet());
        final Set<String> manual, learned, blocked;

        View(Set<String> manual, Set<String> learned, Set<String> blocked) {
            this.manual = immutable(manual);
            this.learned = immutable(learned);
            this.blocked = immutable(blocked);
        }

        private static Set<String> immutable(Set<String> words) {
            return Collections.unmodifiableSet(new LinkedHashSet<>(words));
        }
    }

    private NextUserDictionary() {}
}
