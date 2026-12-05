package com.superl3.s3keyboard;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class NextDictionaryBackupActivity extends Activity {
    private static final int EXPORT = 541, IMPORT = 542;
    private NextLearnedScoreProvider provider;
    private boolean busy;
    private volatile boolean destroyed;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        provider = NextPersonalizationRuntime.provider(this);
        setTitle(R.string.next_backup_dictionary_title);
        render();
    }

    private void render() {
        LinearLayout root = SettingsRowBuilder.vertical(this);
        root.setPadding(24,24,24,24);
        root.setBackgroundColor(SettingsUiPalette.from(this).background);
        SettingsRowBuilder.labelRow(this,root,R.string.next_backup_dictionary_detail,0);
        SettingsRowBuilder.buttonRow(this,root,R.string.next_backup_dictionary_export,8,v -> pick(true))
                .setEnabled(!busy && android.os.Build.VERSION.SDK_INT >= 26);
        SettingsRowBuilder.buttonRow(this,root,R.string.next_backup_dictionary_import,8,v -> pick(false))
                .setEnabled(!busy && android.os.Build.VERSION.SDK_INT >= 26);
        if (busy) SettingsRowBuilder.labelRow(this,root,R.string.next_backup_busy,8);
        setContentView(root);
    }

    private void pick(boolean export) {
        if (busy || !provider.ready() || provider.requiresRecoveryConsent()) {
            finishOperation(false); return;
        }
        Intent intent = new Intent(export ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/octet-stream");
        if (export) intent.putExtra(Intent.EXTRA_TITLE,"s3keyboard-dictionary.s3dict");
        try { startActivityForResult(intent, export ? EXPORT : IMPORT); }
        catch (RuntimeException unavailable) { finishOperation(false); }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request,result,data);
        if ((request == EXPORT || request == IMPORT) && result == RESULT_OK && data != null
                && data.getData() != null && "content".equals(data.getData().getScheme())) {
            prompt(data.getData(), request == EXPORT);
        }
    }

    private EditText password(int hint) {
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        field.setSaveEnabled(false);
        field.setHint(hint);
        return field;
    }

    private char[] take(EditText field) {
        Editable text = field.getText();
        char[] value = new char[text.length()];
        text.getChars(0,text.length(),value,0);
        return value;
    }

    private void prompt(Uri uri, boolean export) {
        LinearLayout fields = SettingsRowBuilder.vertical(this);
        fields.setPadding(24,0,24,0);
        EditText pass = password(R.string.next_backup_password);
        EditText confirm = export ? password(R.string.next_backup_password_repeat) : null;
        fields.addView(pass,SettingsRowBuilder.matchWrap());
        if (confirm != null) fields.addView(confirm,SettingsRowBuilder.matchWrap());
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.next_backup_dictionary_title)
                .setMessage(export ? R.string.next_backup_export_confirm : R.string.next_backup_replace_confirm)
                .setView(fields).setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton(android.R.string.ok,null).create();
        dialog.setOnDismissListener(d -> {pass.getText().clear(); if(confirm!=null)confirm.getText().clear();});
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            char[] secret = take(pass);
            char[] again = confirm == null ? null : take(confirm);
            boolean valid = NextEncryptedDictionaryBackup.validPassword(secret)
                    && (again == null || Arrays.equals(secret,again));
            if (again != null) Arrays.fill(again,'\0');
            if (!valid) {
                Arrays.fill(secret,'\0'); pass.setError(getString(R.string.next_backup_password_invalid)); return;
            }
            long epoch = provider.epoch();
            dialog.dismiss();
            busy = true; render();
            if (export) {
                try {
                    provider.exportEncrypted(secret,epoch,encrypted -> {
                        if (encrypted == null || destroyed) { finishOperation(false); return; }
                        try { worker.execute(() -> write(uri,encrypted)); }
                        catch (RuntimeException rejected) { finishOperation(false); }
                    });
                } finally { Arrays.fill(secret,'\0'); }
            } else {
                try { worker.execute(() -> read(uri,secret,epoch)); }
                catch (RuntimeException rejected) { Arrays.fill(secret,'\0'); finishOperation(false); }
            }
        }));
        dialog.show();
    }

    private void write(Uri uri, byte[] encrypted) {
        boolean success = false;
        try (OutputStream out = getContentResolver().openOutputStream(uri,"wt")) {
            if (out == null) throw new java.io.IOException("No output");
            out.write(encrypted); out.flush();
            success = true;
        } catch (Exception unavailable) { success = false; }
        finally { Arrays.fill(encrypted,(byte)0); finishOperation(success); }
    }

    private void read(Uri uri, char[] secret, long epoch) {
        byte[] plain = null;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new java.io.IOException("No input");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int n;
            while ((n=in.read(chunk)) != -1) {
                if (n == 0 || bytes.size()+n > NextEncryptedDictionaryBackup.MAX_FILE)
                    throw new java.io.IOException("Backup size");
                bytes.write(chunk,0,n);
            }
            plain = NextEncryptedDictionaryBackup.decrypt(bytes.toByteArray(),secret);
            NextLanguageLearningStore.State state = NextLanguageLearningStore.decode(plain);
            if (destroyed) return;
            provider.restoreBackup(state,epoch,
                    result -> finishOperation(result == NextLearningContract.Mutation.APPLIED));
        } catch (Exception unavailable) { finishOperation(false); }
        finally { Arrays.fill(secret,'\0'); if (plain != null) Arrays.fill(plain,(byte)0); }
    }

    private void finishOperation(boolean success) {
        runOnUiThread(() -> {
            if (destroyed || isFinishing()) return;
            busy = false;
            Toast.makeText(this,success ? R.string.next_backup_done : R.string.next_backup_failed,
                    Toast.LENGTH_LONG).show();
            render();
        });
    }

    @Override protected void onDestroy() {
        destroyed = true; worker.shutdown();
        super.onDestroy();
    }
}
