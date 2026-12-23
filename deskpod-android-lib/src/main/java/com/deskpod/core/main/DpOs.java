package com.deskpod.core.main;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.widget.TextView;

/** Icon for a computer's system: os_<key> drawable if present, else a letter tile. */
public class DpOs {
    // key, letter, colour, words looked for in the name or ISO filename
    private static final String[][] LIST = {
        {"winxp", "XP", "#2F7D4F", "xp"}, {"win11", "11", "#1668C7", "11"},
        {"win10", "10", "#1877C9", "win10", "windows10", "windows 10", "win_10"},
        {"win7", "7", "#2563A8", "win7", "windows7", "windows 7", "win_7"},
        {"lubuntu", "L", "#1F5FA8", "lubuntu"}, {"ubuntu", "U", "#B3461F", "ubuntu"},
        {"mint", "M", "#3F7F3A", "mint"}, {"debian", "D", "#A61E4D", "debian"},
        {"fedora", "F", "#294172", "fedora"}, {"arch", "A", "#1579A8", "archlinux", "arch linux", "arch-"},
        {"alpine", "Al", "#0D597F", "alpine"}, {"antix", "aX", "#4A5568", "antix"},
        {"puppy", "P", "#7A5230", "puppy"}, {"tinycore", "TC", "#4B5563", "tinycore", "tiny core", "tiny-core"},
        // other Windows versions share the nearest logo; plain "windows" comes last
        {"win7", "V", "#2563A8", "vista"},
        {"win10", "8", "#1877C9", "win8", "windows8", "windows 8", "win_8", "win81", "windows 8.1"},
        {"winxp", "2k", "#2F7D4F", "win2000", "windows 2000", "win2k", "win98", "windows 98", "win95", "windows 95",
            "winme", "windows me", "winnt", "windows nt", "server 2003", "server2003"},
        {"win10", "W", "#1877C9", "windows"},
    };

    public static void apply(TextView tile, String name, String iso) {
        Context c = tile.getContext();
        String text = (name + " " + (iso == null ? "" : iso.substring(iso.lastIndexOf('/') + 1))).toLowerCase(java.util.Locale.US);
        String[] os = {"other", name.length() > 0 ? name.substring(0, 1).toUpperCase() : "?", "#54607A"};
        search:
        for (String[] row : LIST) {
            for (int i = 3; i < row.length; i++) {
                // bare numbers and "xp" only count next to "win"
                if (text.contains(row[i]) && (row[i].length() > 2 || text.contains("win"))) {
                    os = row;
                    break search;
                }
            }
        }
        int icon = c.getResources().getIdentifier("os_" + os[0], "drawable", c.getPackageName());
        if (icon != 0) {
            tile.setText("");
            tile.setBackgroundResource(icon);
            return;
        }
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(android.graphics.Color.parseColor(os[2]));
        bg.setCornerRadius(16 * c.getResources().getDisplayMetrics().density);
        tile.setBackground(bg);
        tile.setText(os[1]);
    }
}
