package com.superl3.s3keyboard;
import org.junit.Test;
import java.io.IOException;
import java.security.GeneralSecurityException;
import static org.junit.Assert.*;
public final class NextEncryptedDictionaryBackupTest {
    @Test public void roundTripAndRejectAuthenticationFailure() throws Exception {
        NextLanguageLearningStore.State state = new NextLanguageLearningStore.State(1);
        assertTrue(state.register("hello",1000));
        assertTrue(state.block("blocked"));
        byte[] plain=NextLanguageLearningStore.encode(state);
        char[] password="test-password-123".toCharArray();
        byte[] encrypted=NextEncryptedDictionaryBackup.encrypt(plain,password);
        assertArrayEquals(plain,NextEncryptedDictionaryBackup.decrypt(encrypted,password));
        assertTrue(NextLanguageLearningStore.decode(NextEncryptedDictionaryBackup.decrypt(encrypted,password)).blocked.contains("blocked"));
        assertFalse(java.util.Arrays.equals(encrypted,NextEncryptedDictionaryBackup.encrypt(plain,password)));
        try { NextEncryptedDictionaryBackup.decrypt(encrypted,"wrong-password-123".toCharArray()); fail(); }
        catch (GeneralSecurityException expected) {}
        encrypted[encrypted.length-1]^=1;
        try { NextEncryptedDictionaryBackup.decrypt(encrypted,password); fail(); }
        catch (GeneralSecurityException expected) {}
    }
    @Test public void rejectsInvalidInputs() throws Exception {
        try { NextEncryptedDictionaryBackup.encrypt(new byte[31],"test-password-123".toCharArray()); fail(); }
        catch (IOException expected) {}
        try { NextEncryptedDictionaryBackup.decrypt(new byte[NextEncryptedDictionaryBackup.MAX_FILE+1],"test-password-123".toCharArray()); fail(); }
        catch (IOException expected) {}
        assertFalse(NextEncryptedDictionaryBackup.validPassword("short".toCharArray()));
    }
}
