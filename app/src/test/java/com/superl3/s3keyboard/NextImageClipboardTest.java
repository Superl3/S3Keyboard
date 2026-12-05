package com.superl3.s3keyboard;
import org.junit.Test;
import static org.junit.Assert.*;
public final class NextImageClipboardTest {
    @Test public void requiresActualImageMimeAndEditorSupport() {
        assertTrue(NextImageClipboard.accepts("image/png",new String[]{"image/*"}));
        assertTrue(NextImageClipboard.accepts("image/jpeg",new String[]{"IMAGE/JPEG"}));
        assertTrue(NextImageClipboard.accepts("image/webp",new String[]{"*/*"}));
        assertFalse(NextImageClipboard.accepts("image/png",new String[]{"text/plain"}));
        assertFalse(NextImageClipboard.accepts("image/png",new String[]{"image/jpeg"}));
        assertFalse(NextImageClipboard.accepts("text/plain",new String[]{"*/*"}));
        assertFalse(NextImageClipboard.accepts("image/*",new String[]{"*/*"}));
        assertFalse(NextImageClipboard.accepts("image/png; param=1",new String[]{"*/*"}));
        assertFalse(NextImageClipboard.accepts(null,new String[]{"*/*"}));
    }
}
