package com.deskpod.core.files;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * A small NBD (Network Block Device) server for one connection. QEMU connects to it as if it
 * were a normal disk, and every read and write goes through EncryptedDisk. Implements the
 * "newstyle" handshake (NBD_OPT_GO / INFO / EXPORT_NAME) and the read, write, flush and
 * disconnect commands.
 */
public class NbdSession {

    private static final long NBDMAGIC = 0x4e42444d41474943L;
    private static final long IHAVEOPT = 0x49484156454f5054L;
    private static final long REPLY_MAGIC = 0x3e889045565a9L;
    private static final int REQUEST_MAGIC = 0x25609513;
    private static final int SIMPLE_REPLY_MAGIC = 0x67446698;

    private static final int OPT_EXPORT_NAME = 1;
    private static final int OPT_ABORT = 2;
    private static final int OPT_INFO = 6;
    private static final int OPT_GO = 7;

    private static final int REP_ACK = 1;
    private static final int REP_INFO = 3;
    private static final int REP_ERR_UNSUP = 0x80000001;

    private static final int CMD_READ = 0;
    private static final int CMD_WRITE = 1;
    private static final int CMD_DISC = 2;
    private static final int CMD_FLUSH = 3;

    private static final int FLAG_FUA = 1;
    // HAS_FLAGS | SEND_FLUSH | SEND_FUA
    private static final int TRANSMISSION_FLAGS = 1 | 4 | 8;
    private static final int MAX_REQUEST = 32 * 1024 * 1024;

    private static final int EIO = 5;
    private static final int EINVAL = 22;

    public static void serve(InputStream rawIn, OutputStream rawOut, EncryptedDisk disk) throws IOException {
        DataInputStream in = new DataInputStream(new BufferedInputStream(rawIn, 1 << 16));
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(rawOut, 1 << 16));

        out.writeLong(NBDMAGIC);
        out.writeLong(IHAVEOPT);
        out.writeShort(3); // FIXED_NEWSTYLE | NO_ZEROES
        out.flush();
        int clientFlags = in.readInt();
        boolean noZeroes = (clientFlags & 2) != 0;

        // option negotiation
        while (true) {
            if (in.readLong() != IHAVEOPT) {
                throw new IOException("Bad option magic");
            }
            int option = in.readInt();
            int length = in.readInt();
            if (length < 0 || length > (1 << 20)) {
                throw new IOException("Bad option length");
            }
            byte[] data = new byte[length];
            in.readFully(data);

            if (option == OPT_EXPORT_NAME) {
                out.writeLong(disk.size());
                out.writeShort(TRANSMISSION_FLAGS);
                if (!noZeroes) {
                    out.write(new byte[124]);
                }
                out.flush();
                break;
            } else if (option == OPT_GO || option == OPT_INFO) {
                optionReply(out, option, REP_INFO, 12);
                out.writeShort(0); // NBD_INFO_EXPORT
                out.writeLong(disk.size());
                out.writeShort(TRANSMISSION_FLAGS);
                optionReply(out, option, REP_ACK, 0);
                out.flush();
                if (option == OPT_GO) {
                    break;
                }
            } else if (option == OPT_ABORT) {
                optionReply(out, option, REP_ACK, 0);
                out.flush();
                return;
            } else {
                optionReply(out, option, REP_ERR_UNSUP, 0);
                out.flush();
            }
        }

        // transmission phase
        try {
            while (true) {
                int magic = in.readInt();
                if (magic != REQUEST_MAGIC) {
                    throw new IOException("Bad request magic");
                }
                int cmdFlags = in.readUnsignedShort();
                int type = in.readUnsignedShort();
                long handle = in.readLong();
                long offset = in.readLong();
                int length = in.readInt();
                if (length < 0 || length > MAX_REQUEST) {
                    throw new IOException("Request too large");
                }

                if (type == CMD_READ) {
                    byte[] data = null;
                    int error = 0;
                    try {
                        data = disk.read(offset, length);
                    } catch (Exception e) {
                        error = EINVAL;
                    }
                    reply(out, error, handle);
                    if (error == 0) {
                        out.write(data);
                    }
                    out.flush();
                } else if (type == CMD_WRITE) {
                    byte[] data = new byte[length];
                    in.readFully(data);
                    int error = 0;
                    try {
                        disk.write(offset, data, 0, length);
                        if ((cmdFlags & FLAG_FUA) != 0) {
                            disk.flush();
                        }
                    } catch (Exception e) {
                        error = EIO;
                    }
                    reply(out, error, handle);
                    out.flush();
                } else if (type == CMD_FLUSH) {
                    int error = 0;
                    try {
                        disk.flush();
                    } catch (Exception e) {
                        error = EIO;
                    }
                    reply(out, error, handle);
                    out.flush();
                } else if (type == CMD_DISC) {
                    disk.flush();
                    return;
                } else {
                    reply(out, EINVAL, handle);
                    out.flush();
                }
            }
        } catch (EOFException e) {
            // the client closed the connection
            try {
                disk.flush();
            } catch (IOException ignored) {
            }
        }
    }

    private static void optionReply(DataOutputStream out, int option, int type, int length) throws IOException {
        out.writeLong(REPLY_MAGIC);
        out.writeInt(option);
        out.writeInt(type);
        out.writeInt(length);
    }

    private static void reply(DataOutputStream out, int error, long handle) throws IOException {
        out.writeInt(SIMPLE_REPLY_MAGIC);
        out.writeInt(error);
        out.writeLong(handle);
    }
}
