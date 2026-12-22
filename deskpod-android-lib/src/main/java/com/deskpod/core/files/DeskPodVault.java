package com.deskpod.core.files;

import android.content.Context;

import java.io.File;

/**
 * DeskPod private vault: the default place for virtual disks. It lives in the app's private
 * internal storage, so other apps cannot read it and Android encrypts it with the phone's
 * screen lock on devices that use file-based encryption.
 */
public class DeskPodVault {

    public static File dir(Context context) {
        File d = new File(context.getFilesDir(), "vault");
        if (!d.exists()) {
            d.mkdirs();
        }
        return d;
    }
}
