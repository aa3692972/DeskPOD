package com.deskpod.core.machine;

import android.app.ActivityManager;
import android.content.Context;

import com.deskpod.core.main.DeskPodApplication;

/** Sensible defaults based on the phone: half of its RAM goes to the virtual PC. */
public class DeskPodDefaults {

    public static int defaultRamMb() {
        try {
            Context c = DeskPodApplication.getInstance();
            if (c != null) {
                ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                long ram = (mi.totalMem / (1024L * 1024L)) / 2;
                ram -= ram % 8; // the RAM list moves in steps of 8 MB
                if (ram < 1024) ram = 1024;
                if (ram > 16376) ram = 16376;
                return (int) ram;
            }
        } catch (Exception ignored) {
        }
        return 1024;
    }
}
