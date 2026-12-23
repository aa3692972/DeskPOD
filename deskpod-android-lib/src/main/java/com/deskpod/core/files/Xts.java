package com.deskpod.core.files;

import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-XTS (IEEE 1619), the standard disk-encryption mode. A key of 32 bytes gives AES-128-XTS,
 * a key of 64 bytes gives AES-256-XTS. Each 512-byte sector is encrypted on its own, using the
 * sector number as the tweak, so any sector can be read or written independently.
 */
public class Xts {
    public static final int SECTOR = 512;

    private final Cipher enc;
    private final Cipher dec;
    private final Cipher tweak;

    public Xts(byte[] key) throws Exception {
        if (key.length != 32 && key.length != 64) {
            throw new IllegalArgumentException("XTS key must be 32 or 64 bytes");
        }
        int half = key.length / 2;
        byte[] k1 = Arrays.copyOfRange(key, 0, half);
        byte[] k2 = Arrays.copyOfRange(key, half, key.length);
        enc = Cipher.getInstance("AES/ECB/NoPadding");
        enc.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(k1, "AES"));
        dec = Cipher.getInstance("AES/ECB/NoPadding");
        dec.init(Cipher.DECRYPT_MODE, new SecretKeySpec(k1, "AES"));
        tweak = Cipher.getInstance("AES/ECB/NoPadding");
        tweak.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(k2, "AES"));
        Arrays.fill(k1, (byte) 0);
        Arrays.fill(k2, (byte) 0);
    }

    /** data.length must be a multiple of 512. firstSector is the number of the first sector. */
    public synchronized byte[] encrypt(byte[] data, long firstSector) throws Exception {
        return crypt(enc, data, firstSector, SECTOR);
    }

    public synchronized byte[] decrypt(byte[] data, long firstSector) throws Exception {
        return crypt(dec, data, firstSector, SECTOR);
    }

    /** Same as above with a custom data-unit size (a multiple of 16); used for the standard test vectors. */
    synchronized byte[] cryptUnit(boolean encrypt, byte[] data, long firstUnit, int unit) throws Exception {
        return crypt(encrypt ? enc : dec, data, firstUnit, unit);
    }

    private byte[] crypt(Cipher c, byte[] data, long first, int unit) throws Exception {
        if (unit % 16 != 0 || data.length % unit != 0) {
            throw new IllegalArgumentException("data must be a whole number of sectors");
        }
        int units = data.length / unit;
        byte[] seeds = new byte[units * 16];
        for (int s = 0; s < units; s++) {
            long n = first + s;
            for (int i = 0; i < 8; i++) {
                seeds[s * 16 + i] = (byte) (n >>> (8 * i));
            }
        }
        byte[] t0 = tweak.doFinal(seeds);
        byte[] tw = new byte[data.length];
        int blocks = unit / 16;
        for (int s = 0; s < units; s++) {
            int base = s * unit;
            System.arraycopy(t0, s * 16, tw, base, 16);
            for (int j = 1; j < blocks; j++) {
                System.arraycopy(tw, base + (j - 1) * 16, tw, base + j * 16, 16);
                mulAlpha(tw, base + j * 16);
            }
        }
        byte[] x = new byte[data.length];
        for (int i = 0; i < x.length; i++) {
            x[i] = (byte) (data[i] ^ tw[i]);
        }
        byte[] y = c.doFinal(x);
        for (int i = 0; i < y.length; i++) {
            y[i] ^= tw[i];
        }
        return y;
    }

    /** Multiply the 128-bit little-endian tweak by x in GF(2^128). */
    private static void mulAlpha(byte[] t, int o) {
        int carry = 0;
        for (int i = 0; i < 16; i++) {
            int b = t[o + i] & 0xff;
            int next = (b >> 7) & 1;
            t[o + i] = (byte) ((b << 1) | carry);
            carry = next;
        }
        if (carry != 0) {
            t[o] ^= (byte) 0x87;
        }
    }
}
