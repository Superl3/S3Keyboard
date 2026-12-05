package com.superl3.s3keyboard;

import android.content.Context;
import android.content.SharedPreferences;

/** A single app-process owner for F; never opens the language store for ordinary default-off typing. */
final class NextPersonalizationRuntime {
    private static final String PREFS = "newswipe_personalization";
    private static final String ENABLED = "explicit_opt_in";
    private static NextLearnedScoreProvider provider;
    private NextPersonalizationRuntime() {}

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean optedIn(Context context) {
        try { return prefs(context).getBoolean(ENABLED, false); }
        catch (ClassCastException invalid) { return false; }
    }

    static synchronized NextLearnedScoreProvider provider(Context context) {
        if (provider == null) provider = NextLearnedScoreProvider.open(context.getApplicationContext());
        return provider;
    }

    static synchronized void setOptedIn(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(ENABLED, enabled).apply();
        if (enabled) provider(context).setLearningEnabled(true);
        else {
            if (provider != null) provider.setLearningEnabled(false);
            NextEmojiHistory.clearRecent(context);
        }
    }

    static Evidence evidence(Context context, NextEditorSession session) {
        if (session == null || !session.isOpen() || !session.policy.learning || !optedIn(context))
            return Evidence.EMPTY;
        NextLearnedScoreProvider p = provider(context);
        if (!p.ready() || !p.setLearningEnabled(true)) return Evidence.EMPTY;
        long epoch = p.epoch();
        NextLearningContract.Permit permit = NextLearningContract.Permit.issue(session, epoch);
        return permit == null ? Evidence.EMPTY : new Evidence(p, permit, p.snapshot(permit));
    }

    static final class Evidence {
        static final Evidence EMPTY = new Evidence(null, null, NextLearningContract.Snapshot.EMPTY);
        private final NextLearnedScoreProvider provider;
        private final NextLearningContract.Permit permit;
        final NextLearningContract.Snapshot snapshot;
        private Evidence(NextLearnedScoreProvider provider, NextLearningContract.Permit permit,
                         NextLearningContract.Snapshot snapshot) {
            this.provider = provider;
            this.permit = permit;
            this.snapshot = snapshot;
        }
        boolean permitted() { return permit != null; }

        boolean isCurrent(Context context, NextEditorSession session) {
            return session != null && session.isOpen() && (permit == null
                    || (session.policy.learning && optedIn(context) && permit.allows(provider.epoch())));
        }
        void record(Context context, NextEditorSession session, NextLearningContract.Kind kind,
                    String word, String original) {
            if (permit == null || !isCurrent(context, session)) return;
            NextLearningContract.Event event = NextLearningContract.Event.create(
                    permit, provider.epoch(), kind, word, original);
            if (event != null) provider.enqueue(event);
        }
    }
}
