package com.deskpod.core.files;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PushbackInputStream;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Password encryption for DeskPod disk backups (".dpv" files).
 *
 * Format: header (magic, salt, iterations, nonce prefix, original file name) followed by
 * 1 MiB chunks. Every chunk is sealed with AES-256-GCM, so a wrong password, a damaged file
 * or a cut-off file is detected. The key comes from the password with PBKDF2 (200,000 rounds).
 * The password is never stored anywhere: if it is lost, the file cannot be recovered.
 */
public class VaultCrypto {

    private static final byte[] MAGIC = {'D', 'P', 'V', '1'};
    private static final int CHUNK = 1 << 20;
    private static final int ITERATIONS = 200000;
    private static final int TAG_BYTES = 16;

    public static void encrypt(InputStream in, OutputStream out, char[] password, String originalName)
            throws Exception {
        SecureRandom random = new SecureRandom();
        byte[] salt = new byte[16];
        byte[] prefix = new byte[4];
        random.nextBytes(salt);
        random.nextBytes(prefix);
        byte[] nameBytes = safeName(originalName).getBytes("UTF-8");
        byte[] header = buildHeader(salt, ITERATIONS, prefix, nameBytes);
        SecretKeySpec key = deriveKey(password, salt, ITERATIONS);

        DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(out, 1 << 16));
        dos.write(header);
        PushbackInputStream pin = new PushbackInputStream(in, 1);
        byte[] buf = new byte[CHUNK];
        long index = 0;
        while (true) {
            int len = readFully(pin, buf);
            boolean last = true;
            if (len == CHUNK) {
                int next = pin.read();
                if (next != -1) {
                    pin.unread(next);
                    last = false;
                }
            }
            byte[] sealed = crypt(Cipher.ENCRYPT_MODE, key, header, prefix, index, last, buf, len);
            dos.writeInt(len);
            dos.writeByte(last ? 1 : 0);
            dos.write(sealed);
            index++;
            if (last) {
                break;
            }
        }
        dos.flush();
    }

    /**
     * Decrypts into a new file inside destDir and returns it. If anything fails (wrong
     * password, damaged file) the partly written file is deleted.
     */
    public static File decrypt(InputStream in, File destDir, char[] password) throws Exception {
        DataInputStream dis = new DataInputStream(new BufferedInputStream(in, 1 << 16));
        byte[] magic = new byte[4];
        dis.readFully(magic);
        if (!Arrays.equals(magic, MAGIC)) {
            throw new IOException("Not a DeskPod encrypted file");
        }
        byte[] salt = new byte[16];
        dis.readFully(salt);
        int iterations = dis.readInt();
        if (iterations < 10000 || iterations > 5000000) {
            throw new IOException("Damaged file");
        }
        byte[] prefix = new byte[4];
        dis.readFully(prefix);
        int nameLen = dis.readUnsignedShort();
        if (nameLen > 255) {
            throw new IOException("Damaged file");
        }
        byte[] nameBytes = new byte[nameLen];
        dis.readFully(nameBytes);
        byte[] header = buildHeader(salt, iterations, prefix, nameBytes);
        SecretKeySpec key = deriveKey(password, salt, iterations);

        File dest = uniqueFile(destDir, safeName(new String(nameBytes, "UTF-8")));
        boolean ok = false;
        FileOutputStream fos = new FileOutputStream(dest);
        try {
            long index = 0;
            while (true) {
                int len = dis.readInt();
                if (len < 0 || len > CHUNK) {
                    throw new IOException("Damaged file");
                }
                boolean last = dis.readUnsignedByte() == 1;
                byte[] sealed = new byte[len + TAG_BYTES];
                dis.readFully(sealed);
                byte[] plain = crypt(Cipher.DECRYPT_MODE, key, header, prefix, index, last, sealed, sealed.length);
                fos.write(plain);
                index++;
                if (last) {
                    break;
                }
            }
            ok = true;
        } finally {
            fos.close();
            if (!ok) {
                dest.delete();
            }
        }
        return dest;
    }

    private static byte[] crypt(int mode, SecretKeySpec key, byte[] header, byte[] prefix, long index,
                                boolean last, byte[] data, int len) throws Exception {
        byte[] nonce = new byte[12];
        System.arraycopy(prefix, 0, nonce, 0, 4);
        for (int i = 0; i < 8; i++) {
            nonce[4 + i] = (byte) (index >>> (56 - 8 * i));
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, new GCMParameterSpec(TAG_BYTES * 8, nonce));
        cipher.updateAAD(header);
        byte[] extra = new byte[9];
        for (int i = 0; i < 8; i++) {
            extra[i] = (byte) (index >>> (56 - 8 * i));
        }
        extra[8] = (byte) (last ? 1 : 0);
        cipher.updateAAD(extra);
        return cipher.doFinal(data, 0, len);
    }

    private static byte[] buildHeader(byte[] salt, int iterations, byte[] prefix, byte[] nameBytes)
            throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(bos);
        dos.write(MAGIC);
        dos.write(salt);
        dos.writeInt(iterations);
        dos.write(prefix);
        dos.writeShort(nameBytes.length);
        dos.write(nameBytes);
        dos.flush();
        return bos.toByteArray();
    }

    private static SecretKeySpec deriveKey(char[] password, byte[] salt, int iterations) throws Exception {
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, 256);
        try {
            return new SecretKeySpec(factory.generateSecret(spec).getEncoded(), "AES");
        } finally {
            spec.clearPassword();
        }
    }

    private static int readFully(InputStream in, byte[] buf) throws IOException {
        int total = 0;
        while (total < buf.length) {
            int n = in.read(buf, total, buf.length - total);
            if (n < 0) {
                break;
            }
            total += n;
        }
        return total;
    }

    static String safeName(String name) {
        String n = name == null ? "" : name.replaceAll("[^A-Za-z0-9._ -]", "_").trim();
        while (n.startsWith(".")) {
            n = n.substring(1);
        }
        if (n.length() > 100) {
            n = n.substring(n.length() - 100);
        }
        return n.isEmpty() ? "restored.qcow2" : n;
    }

    private static File uniqueFile(File dir, String name) {
        File f = new File(dir, name);
        if (!f.exists()) {
            return f;
        }
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        int i = 1;
        while (f.exists()) {
            f = new File(dir, base + "-" + i + ext);
            i++;
        }
        return f;
    }
}
