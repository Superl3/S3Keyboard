package com.superl3.s3keyboard;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** Explicit password-protected portable dictionary. Fixed v1 KDF parameters, authenticated header. */
final class NextEncryptedDictionaryBackup {
    private static final byte[] MAGIC = {'S','3','D','I','C','T',1,0};
    private static final int SALT = 16, NONCE = 12, TAG = 16;
    private static final int HEADER = MAGIC.length + SALT + NONCE;
    private static final int ITERATIONS = 600_000;
    static final int MAX_FILE = HEADER + NextLanguageLearningStore.MAX_BYTES + TAG;
    private NextEncryptedDictionaryBackup() {}

    static boolean validPassword(char[] password) {
        return password != null && password.length >= 10 && password.length <= 128;
    }

    static byte[] encrypt(byte[] plain, char[] password) throws GeneralSecurityException, IOException {
        if (plain == null || plain.length < 32 || plain.length > NextLanguageLearningStore.MAX_BYTES || !validPassword(password))
            throw new IOException("Invalid backup input");
        byte[] header = new byte[HEADER];
        new SecureRandom().nextBytes(header);
        System.arraycopy(MAGIC,0,header,0,MAGIC.length);
        Cipher cipher = cipher(Cipher.ENCRYPT_MODE, password, header);
        byte[] encrypted = cipher.doFinal(plain);
        byte[] file = Arrays.copyOf(header, HEADER + encrypted.length);
        System.arraycopy(encrypted,0,file,HEADER,encrypted.length);
        return file;
    }

    static byte[] decrypt(byte[] file, char[] password) throws GeneralSecurityException, IOException {
        if (file == null || file.length < HEADER + TAG + 32 || file.length > MAX_FILE || !validPassword(password))
            throw new IOException("Invalid encrypted backup");
        for (int i = 0; i < MAGIC.length; i++) if (file[i] != MAGIC[i]) throw new IOException("Unsupported backup");
        byte[] header = Arrays.copyOf(file,HEADER);
        Cipher cipher = cipher(Cipher.DECRYPT_MODE, password, header);
        return cipher.doFinal(file,HEADER,file.length-HEADER);
    }

    private static Cipher cipher(int mode, char[] password, byte[] header) throws GeneralSecurityException {
        byte[] salt = Arrays.copyOfRange(header,MAGIC.length,MAGIC.length+SALT);
        byte[] nonce = Arrays.copyOfRange(header,MAGIC.length+SALT,HEADER);
        PBEKeySpec spec = new PBEKeySpec(password,salt,ITERATIONS,256);
        byte[] key = null;
        try {
            key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode,new SecretKeySpec(key,"AES"),new GCMParameterSpec(TAG*8,nonce));
            cipher.updateAAD(header);
            return cipher;
        } finally {
            spec.clearPassword();
            if (key != null) Arrays.fill(key,(byte)0);
        }
    }
}
