package com.superl3.s3keyboard;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Explicit local consent and durable dictionary administration. */
public final class NextPersonalizationActivity extends Activity {
    private NextLearnedScoreProvider provider;
    private LinearLayout root;
    private EditText word;
    private boolean busy;
    private int initialChecks;
    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
        provider = NextPersonalizationRuntime.provider(this);
        render();
        waitForLoad();
    }

    @Override protected void onResume() {
        super.onResume();
        if (provider != null && !busy) render();
    }

    private void waitForLoad() {
        if (provider.ready() || initialChecks++ >= 10 || isFinishing()) return;
        handler.postDelayed(() -> {
            if (isFinishing() || isDestroyed()) return;
            if (provider.ready()) render(); else waitForLoad();
        }, 200);
    }

    private void render() {
        String draft = word == null ? "" : word.getText().toString();
        ScrollView scroll = new ScrollView(this);
        root = SettingsRowBuilder.vertical(this);
        root.setPadding(16, 16, 16, 16);
        root.setBackgroundColor(SettingsUiPalette.from(this).background);
        scroll.addView(root);
        setContentView(scroll);
        setTitle(R.string.next_runtime_personalization);
        SettingsRowBuilder.labelRow(this, root, R.string.next_runtime_personalization, 0);
        SettingsRowBuilder.labelRow(this, root, R.string.next_runtime_personalization_detail, 4);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            SettingsRowBuilder.buttonRow(this, root, R.string.next_backup_dictionary_title, 6, v ->
                    startActivity(new android.content.Intent(this, NextDictionaryBackupActivity.class))).setEnabled(!busy);
        }
        boolean enabled = NextPersonalizationRuntime.optedIn(this);
        SettingsRowBuilder.buttonRow(this, root, enabled ? R.string.next_runtime_learning_off : R.string.next_runtime_learning_on,
                6, v -> {
                    NextPersonalizationRuntime.setOptedIn(this, !NextPersonalizationRuntime.optedIn(this));
                    render();
                }).setEnabled(!busy);
        if (!provider.ready()) {
            SettingsRowBuilder.labelRow(this, root, R.string.next_runtime_store_unavailable, 8);
            SettingsRowBuilder.buttonRow(this, root, R.string.next_runtime_refresh, 4, v -> render());
            return;
        }
        if (provider.requiresRecoveryConsent()) {
            SettingsRowBuilder.labelRow(this, root, R.string.next_runtime_recovery, 4);
            SettingsRowBuilder.buttonRow(this, root, R.string.next_runtime_acknowledge, 4, v -> {
                busy = true;
                provider.acknowledgeRecovery(provider.epoch(), completion());
                render();
            }).setEnabled(!busy);
        }
        word = new EditText(this);
        word.setSingleLine(true);
        word.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        word.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING | EditorInfo.IME_ACTION_DONE);
        word.setHint(R.string.next_runtime_word_hint);
        word.setText(draft);
        root.addView(word, SettingsRowBuilder.matchWrap());
        SettingsRowBuilder.buttonRow(this, root, R.string.next_runtime_register, 4, v -> {
            String value = word.getText().toString().trim();
            if (!NextUserDictionary.validWord(value)) {
                word.setError(getString(R.string.next_runtime_invalid_word)); return;
            }
            busy = true;
            provider.register(value, provider.epoch(), completion());
            word.setText("");
            render();
        }).setEnabled(!busy);
        NextUserDictionary.View dictionary = provider.dictionary();
        addWords(R.string.next_runtime_manual, dictionary.manual, true, false);
        addWords(R.string.next_runtime_learned, dictionary.learned, false, false);
        addWords(R.string.next_runtime_blocked, dictionary.blocked, false, true);
        SettingsRowBuilder.buttonRow(this, root, R.string.next_runtime_clear, 12, v ->
                new AlertDialog.Builder(this).setMessage(R.string.next_runtime_clear_confirm)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                            busy = true;
                            provider.clear(provider.epoch(), result -> {
                                if (result == NextLearningContract.Mutation.APPLIED)
                                    NextEmojiHistory.clearAll(getApplicationContext());
                                completion().complete(result);
                            });
                            render();
                        }).show()).setEnabled(!busy);
    }

    private void addWords(int title, java.util.Set<String> words, boolean manual, boolean blocked) {
        SettingsRowBuilder.labelRow(this, root, title, 8);
        for (String value : words) {
            LinearLayout row = SettingsRowBuilder.horizontal(this);
            TextView label = new TextView(this);
            label.setTextColor(SettingsUiPalette.from(this).textPrimary);
            label.setText(value);
            row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
            if (manual) {
                SettingsRowBuilder.weightedButton(this, row, R.string.next_runtime_rename, 2, 2, v -> {
                    String replacement = word.getText().toString().trim();
                    if (!NextUserDictionary.validWord(replacement)) {
                        word.setError(getString(R.string.next_runtime_invalid_word)); return;
                    }
                    busy = true;
                    provider.rename(value, replacement, provider.epoch(), completion());
                    render();
                }).setEnabled(!busy);
            }
            SettingsRowBuilder.weightedButton(this, row, blocked ? R.string.next_runtime_unblock
                    : R.string.next_runtime_block, 2, 0, v -> {
                busy = true;
                if (blocked) provider.unblock(value, provider.epoch(), completion());
                else provider.delete(value, provider.epoch(), completion());
                render();
            }).setEnabled(!busy);
            root.addView(row, SettingsRowBuilder.matchWrap());
        }
    }

    private NextLearningContract.Completion completion() {
        return result -> handler.post(() -> {
            if (isFinishing() || isDestroyed()) return;
            busy = false;
            if (result != NextLearningContract.Mutation.APPLIED) {
                android.widget.Toast.makeText(this, R.string.next_runtime_mutation_failed,
                        android.widget.Toast.LENGTH_LONG).show();
            }
            render();
        });
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
