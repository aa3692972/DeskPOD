package com.deskpod.core.main;

import android.app.Activity;
import android.app.Dialog;
import android.view.*;
import android.widget.*;
import com.deskpod.emu.lib.R;

/** Small building blocks for the settings screens. */
class DpUi {
    /** Returns an empty card column; reuses the old one so the scroll position stays. */
    static LinearLayout page(Activity a, String title, LinearLayout old) {
        LinearLayout box = old;
        if (box == null) {
            box = new LinearLayout(a);
            box.setOrientation(LinearLayout.VERTICAL);
            int pad = a.getResources().getDimensionPixelSize(R.dimen.dp_screen);
            box.setPadding(pad, pad, pad, pad);
            ScrollView scroll = new ScrollView(a);
            scroll.addView(box);
            a.setContentView(scroll);
        }
        box.removeAllViews();
        text(box, title, R.style.Text_DeskPod_Title);
        return box;
    }

    static TextView text(LinearLayout box, String s, int style) {
        TextView t = new TextView(box.getContext());
        t.setTextAppearance(box.getContext(), style);
        t.setText(s);
        box.addView(t);
        return t;
    }

    static void heading(LinearLayout box, String s) {
        text(box, s, R.style.Text_DeskPod_Caption).setPadding(0, 32, 0, 8);
    }

    static TextView row(LinearLayout box, String s, View.OnClickListener click) {
        TextView t = text(box, s, R.style.Text_DeskPod_Card);
        t.setBackgroundResource(R.drawable.dp_card);
        t.setPadding(40, 40, 40, 40);
        ((LinearLayout.LayoutParams) t.getLayoutParams()).bottomMargin = 16;
        t.setOnClickListener(click);
        return t;
    }
}
