package com.deskpod.core.main;

import com.deskpod.core.files.FileUtils;

import java.io.DataInputStream;
import java.util.HashMap;
import java.util.Locale;

/** Guesses the system on an installer disc from its ISO 9660 volume label. */
class IsoInfo {
    private static final HashMap<String, String> CACHE = new HashMap<String, String>();

    /** Returns the system's name, or null when it cannot tell. */
    static String systemName(String path) {
        if (CACHE.containsKey(path)) return CACHE.get(path);
        String found = null;
        try (DataInputStream in = new DataInputStream(
                FileUtils.getStreamFromFilePath(FileUtils.decodeDocumentFilePath(path)))) {
            // primary volume descriptor at sector 16, label at byte 40
            byte[] head = new byte[32768 + 72];
            in.readFully(head);
            if ("CD001".equals(new String(head, 32769, 5, "US-ASCII"))) {
                String id = new String(head, 32808, 32, "US-ASCII").trim().toLowerCase(Locale.US);
                if (id.startsWith("ubuntu")) found = "Ubuntu";
                else if (id.startsWith("debian")) found = "Debian";
                else if (id.startsWith("alpine")) found = "Alpine Linux";
                // Windows 10 and 11 discs use the same kind of label
                else if (id.startsWith("cccoma") || id.startsWith("ccsa")) found = "Windows";
            }
        } catch (Exception e) {
            return null; // unreadable for now: try again next time
        }
        CACHE.put(path, found);
        return found;
    }
}
