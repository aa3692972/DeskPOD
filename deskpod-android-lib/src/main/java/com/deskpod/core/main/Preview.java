package com.deskpod.core.main;

import android.content.Context;
import android.graphics.Bitmap;

import com.deskpod.core.qmp.QmpClient;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;

/** The last picture of each computer's screen, shown on its Home card. */
class Preview {
    static File file(Context c, String name) {
        return new File(c.getFilesDir(), "preview_" + name.hashCode() + ".ppm");
    }

    static void capture(Context c, final String name) {
        final String path = file(c, name).getAbsolutePath();
        new Thread(new Runnable() {
            @Override
            public void run() {
                QmpClient.sendCommand("{\"execute\":\"screendump\",\"arguments\":{\"filename\":\""
                        + path + "\"}}");
            }
        }).start();
    }

    /** Reads QEMU's binary PPM, scaled down. Returns null when there is no usable picture. */
    static Bitmap load(Context c, String name) {
        try (DataInputStream in = new DataInputStream(
                new java.io.BufferedInputStream(new FileInputStream(file(c, name))))) {
            if (!"P6".equals(token(in))) return null;
            int w = Integer.parseInt(token(in)), h = Integer.parseInt(token(in));
            token(in); // maximum value
            if (w <= 0 || h <= 0 || w > 4096 || h > 4096) return null;
            int step = Math.max(1, w / 400);
            Bitmap out = Bitmap.createBitmap(w / step, h / step, Bitmap.Config.RGB_565);
            byte[] row = new byte[w * 3];
            for (int y = 0; y < h; y++) {
                in.readFully(row);
                if (y % step != 0 || y / step >= out.getHeight()) continue;
                for (int x = 0; x < out.getWidth(); x++) {
                    int i = x * step * 3;
                    out.setPixel(x, y / step, 0xFF000000 | (row[i] & 255) << 16
                            | (row[i + 1] & 255) << 8 | (row[i + 2] & 255));
                }
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    private static String token(DataInputStream in) throws java.io.IOException {
        StringBuilder s = new StringBuilder();
        for (int b = in.readUnsignedByte(); ; b = in.readUnsignedByte()) {
            if (!Character.isWhitespace(b)) s.append((char) b);
            else if (s.length() > 0) return s.toString();
        }
    }
}
