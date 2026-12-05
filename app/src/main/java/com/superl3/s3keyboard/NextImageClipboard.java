package com.superl3.s3keyboard;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.PersistableBundle;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputContentInfo;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/** D/M: single, explicit current-image insertion. No stored URI, bytes or background clipboard access. */
final class NextImageClipboard {
    private NextImageClipboard() {}
    static boolean accepts(String mime, String[] supported) {
        if (mime == null || supported == null) return false;
        String normalized = mime.toLowerCase(Locale.ROOT);
        if (!normalized.matches("image/[a-z0-9][a-z0-9.+_-]{0,80}")) return false;
        for (String type : supported) if (type != null) {
            String value=type.toLowerCase(Locale.ROOT);
            if (value.equals(normalized) || value.equals("image/*") || value.equals("*/*")) return true;
        }
        return false;
    }
    static boolean available(EditorInfo info) {
        if (Build.VERSION.SDK_INT < 25 || info == null || info.contentMimeTypes == null) return false;
        for (String type : info.contentMimeTypes) if (type != null
                && (type.equalsIgnoreCase("*/*") || type.equalsIgnoreCase("image/*")
                || accepts(type, new String[]{type}))) return true;
        return false;
    }
    static boolean insert(Context context, EditorInfo info, InputConnection connection, BooleanSupplier current) {
        if (Build.VERSION.SDK_INT < 25 || !available(info) || connection == null || !current.getAsBoolean()) return false;
        try {
            ClipboardManager clipboard=(ClipboardManager)context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard == null) return false;
            ClipData data=clipboard.getPrimaryClip(); // user tapped Paste image
            if (data == null || data.getItemCount()!=1 || !current.getAsBoolean()) return false;
            ClipDescription description=data.getDescription();
            PersistableBundle extras=description.getExtras();
            if (extras!=null && extras.getBoolean("android.content.extra.IS_SENSITIVE",false)) return false;
            Uri uri=data.getItemAt(0).getUri();
            if (uri==null || !"content".equals(uri.getScheme())) return false;
            String mime=context.getContentResolver().getType(uri);
            if (!accepts(mime,info.contentMimeTypes) || !description.hasMimeType(mime) || !current.getAsBoolean()) return false;
            InputContentInfo content=new InputContentInfo(uri,new ClipDescription("",new String[]{mime}),null);
            return connection.commitContent(content,android.view.inputmethod.InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,null);
        } catch (RuntimeException rejected) { return false; }
    }
}
