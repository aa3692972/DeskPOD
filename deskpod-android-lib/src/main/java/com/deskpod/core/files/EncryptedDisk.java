package com.deskpod.core.files;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.security.SecureRandom;
import java.util.Arrays;

/**
 * A virtual hard disk that is always encrypted on storage (AES-256-XTS).
 *
 * File layout: a 4 KiB header (magic, disk size, and the disk key wrapped by a KeyWrapper),
 * then the encrypted sectors. The disk key is random and is only ever stored wrapped. With the
 * Android Keystore wrapper the wrapping key never leaves the phone's secure hardware, so the
 * file cannot be read outside DeskPod on this phone.
 *
 * Sectors that were never written are stored as zeros (the file is sparse). A stored sector of
 * all zero bytes is read back as zeros without decrypting.
 */
public class EncryptedDisk implements Closeable {

    public interface KeyWrapper {
        byte[] wrap(byte[] key) throws Exception;

        byte[] unwrap(byte[] blob) throws Exception;
    }

    static final int HEADER = 4096;
    private static final byte[] MAGIC = {'D', 'P', 'E', '1'};

    private final RandomAccessFile raf;
    private final Xts xts;
    private final long size;

    private EncryptedDisk(RandomAccessFile raf, Xts xts, long size) {
        this.raf = raf;
        this.xts = xts;
        this.size = size;
    }

    public static void create(File file, long sizeBytes, KeyWrapper wrapper) throws Exception {
        if (sizeBytes <= 0 || sizeBytes % Xts.SECTOR != 0) {
            throw new IllegalArgumentException("size must be a positive multiple of 512");
        }
        if (file.exists()) {
            throw new IOException("File already exists");
        }
        byte[] key = new byte[64];
        new SecureRandom().nextBytes(key);
        byte[] wrapped = wrapper.wrap(key);
        Arrays.fill(key, (byte) 0);
        if (wrapped.length > HEADER - 32) {
            throw new IOException("Wrapped key too large");
        }
        RandomAccessFile raf = new RandomAccessFile(file, "rw");
        try {
            raf.setLength(HEADER + sizeBytes); // sparse: takes almost no space until written
            raf.seek(0);
            raf.write(MAGIC);
            raf.writeLong(sizeBytes);
            raf.writeShort(wrapped.length);
            raf.write(wrapped);
            raf.getFD().sync();
        } catch (Exception e) {
            raf.close();
            file.delete();
            throw e;
        }
        raf.close();
    }

    public static EncryptedDisk open(File file, KeyWrapper wrapper) throws Exception {
        RandomAccessFile raf = new RandomAccessFile(file, "rw");
        try {
            byte[] magic = new byte[4];
            raf.readFully(magic);
            if (!Arrays.equals(magic, MAGIC)) {
                throw new IOException("Not a DeskPod encrypted disk");
            }
            long size = raf.readLong();
            int wlen = raf.readUnsignedShort();
            if (size <= 0 || size % Xts.SECTOR != 0 || wlen <= 0 || wlen > HEADER - 32) {
                throw new IOException("Damaged disk header");
            }
            byte[] wrapped = new byte[wlen];
            raf.readFully(wrapped);
            byte[] key = wrapper.unwrap(wrapped);
            Xts xts = new Xts(key);
            Arrays.fill(key, (byte) 0);
            return new EncryptedDisk(raf, xts, size);
        } catch (Exception e) {
            raf.close();
            throw e;
        }
    }

    public long size() {
        return size;
    }

    public synchronized byte[] read(long off, int len) throws Exception {
        checkRange(off, len);
        if (len == 0) {
            return new byte[0];
        }
        long first = off / Xts.SECTOR;
        long end = (off + len + Xts.SECTOR - 1) / Xts.SECTOR;
        byte[] plain = readSectors(first, (int) (end - first));
        int start = (int) (off - first * Xts.SECTOR);
        return Arrays.copyOfRange(plain, start, start + len);
    }

    public synchronized void write(long off, byte[] data, int dataOff, int len) throws Exception {
        checkRange(off, len);
        if (len == 0) {
            return;
        }
        long first = off / Xts.SECTOR;
        long end = (off + len + Xts.SECTOR - 1) / Xts.SECTOR;
        int count = (int) (end - first);
        byte[] plain;
        if (off % Xts.SECTOR == 0 && (off + len) % Xts.SECTOR == 0) {
            plain = Arrays.copyOfRange(data, dataOff, dataOff + len);
        } else {
            plain = readSectors(first, count); // partial sectors: keep the bytes around the edit
            System.arraycopy(data, dataOff, plain, (int) (off - first * Xts.SECTOR), len);
        }
        byte[] cipher = xts.encrypt(plain, first);
        raf.seek(HEADER + first * Xts.SECTOR);
        raf.write(cipher);
    }

    public synchronized void flush() throws IOException {
        raf.getFD().sync();
    }

    @Override
    public synchronized void close() throws IOException {
        try {
            raf.getFD().sync();
        } finally {
            raf.close();
        }
    }

    private void checkRange(long off, int len) throws IOException {
        if (off < 0 || len < 0 || off + len > size) {
            throw new IOException("Request outside the disk");
        }
    }

    private byte[] readSectors(long first, int count) throws Exception {
        byte[] cipher = new byte[count * Xts.SECTOR];
        raf.seek(HEADER + first * Xts.SECTOR);
        int total = 0;
        while (total < cipher.length) {
            int n = raf.read(cipher, total, cipher.length - total);
            if (n < 0) {
                break; // past the end of the file: stays zero
            }
            total += n;
        }
        boolean[] blank = new boolean[count];
        for (int s = 0; s < count; s++) {
            boolean allZero = true;
            for (int i = s * Xts.SECTOR; i < (s + 1) * Xts.SECTOR; i++) {
                if (cipher[i] != 0) {
                    allZero = false;
                    break;
                }
            }
            blank[s] = allZero;
        }
        byte[] plain = xts.decrypt(cipher, first);
        for (int s = 0; s < count; s++) {
            if (blank[s]) {
                Arrays.fill(plain, s * Xts.SECTOR, (s + 1) * Xts.SECTOR, (byte) 0);
            }
        }
        return plain;
    }
}
