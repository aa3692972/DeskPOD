package com.deskpod.core.files;

import android.content.Context;
import android.net.LocalServerSocket;
import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Serves encrypted disks (.dpe) to QEMU. For each disk it opens a private Unix socket inside the
 * app's own folder and answers QEMU's NBD requests through EncryptedDisk. QEMU is then pointed at
 * "nbd:unix:<socket>", so QEMU only ever sees normal disk data while the stored file stays
 * encrypted. The socket sits in the app's private folder, so other apps cannot connect to it.
 */
public class EncryptedDiskManager {

    private static final String TAG = "EncryptedDisk";
    private static final Map<String, String> SOCKETS = new HashMap<String, String>();
    private static final List<Object> KEEP_ALIVE = new ArrayList<Object>();

    /** Returns the socket path for this disk (starting the server if needed), or null on failure. */
    public static synchronized String serve(Context context, File diskFile) {
        String path = diskFile.getAbsolutePath();
        String existing = SOCKETS.get(path);
        if (existing != null) {
            return existing;
        }
        try {
            final EncryptedDisk disk = EncryptedDisk.open(diskFile, new KeystoreKeyWrapper());
            File dir = new File(context.getFilesDir(), "nbd");
            dir.mkdirs();
            String sock = new File(dir, "d" + Integer.toHexString(path.hashCode()) + ".sock").getAbsolutePath();
            new File(sock).delete();

            LocalSocket bound = new LocalSocket();
            bound.bind(new LocalSocketAddress(sock, LocalSocketAddress.Namespace.FILESYSTEM));
            final LocalServerSocket server = new LocalServerSocket(bound.getFileDescriptor());
            KEEP_ALIVE.add(bound);
            KEEP_ALIVE.add(disk);

            Thread acceptor = new Thread(new Runnable() {
                @Override
                public void run() {
                    while (true) {
                        final LocalSocket client;
                        try {
                            client = server.accept();
                        } catch (IOException e) {
                            Log.w(TAG, "accept stopped: " + e);
                            return;
                        }
                        Thread t = new Thread(new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    NbdSession.serve(client.getInputStream(), client.getOutputStream(), disk);
                                } catch (Exception e) {
                                    Log.w(TAG, "disk session ended: " + e);
                                } finally {
                                    try {
                                        client.close();
                                    } catch (IOException ignored) {
                                    }
                                }
                            }
                        }, "deskpod-disk-session");
                        t.setDaemon(true);
                        t.start();
                    }
                }
            }, "deskpod-disk-accept");
            acceptor.setDaemon(true);
            acceptor.start();

            SOCKETS.put(path, sock);
            return sock;
        } catch (Exception e) {
            Log.e(TAG, "Cannot open encrypted disk " + path + ": " + e);
            return null;
        }
    }
}
