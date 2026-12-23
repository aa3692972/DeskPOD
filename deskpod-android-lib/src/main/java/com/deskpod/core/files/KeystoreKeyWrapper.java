package com.deskpod.core.files;

import android.annotation.TargetApi;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Wraps disk keys with a key that lives in the Android Keystore. That key is created inside the
 * phone's secure storage, is never exported, and only works for this app on this phone.
 * Uninstalling DeskPod or resetting the phone destroys it, and with it every encrypted disk.
 */
@TargetApi(Build.VERSION_CODES.M)
public class KeystoreKeyWrapper implements EncryptedDisk.KeyWrapper {

    private static final String ALIAS = "deskpod_disk_master";
    private static final int IV_BYTES = 12;

    private static SecretKey masterKey() throws Exception {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            throw new UnsupportedOperationException("Encrypted disks need Android 6.0 or newer");
        }
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (!ks.containsAlias(ALIAS)) {
            KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            kg.init(new KeyGenParameterSpec.Builder(ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build());
            kg.generateKey();
        }
        return (SecretKey) ks.getKey(ALIAS, null);
    }

    @Override
    public byte[] wrap(byte[] key) throws Exception {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, masterKey());
        byte[] iv = c.getIV();
        byte[] ct = c.doFinal(key);
        byte[] out = new byte[iv.length + ct.length];
        System.arraycopy(iv, 0, out, 0, iv.length);
        System.arraycopy(ct, 0, out, iv.length, ct.length);
        return out;
    }

    @Override
    public byte[] unwrap(byte[] blob) throws Exception {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, masterKey(),
                new GCMParameterSpec(128, Arrays.copyOfRange(blob, 0, IV_BYTES)));
        return c.doFinal(blob, IV_BYTES, blob.length - IV_BYTES);
    }
}
