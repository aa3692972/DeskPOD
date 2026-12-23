package com.deskpod.core.main;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * DeskPod corner touchpad: a small pad with Left / Right click buttons that floats in the
 * bottom-right corner. Dragging on the pad moves the pointer, tapping the pad clicks.
 */
public class CornerTouchPad extends LinearLayout {

    public interface Listener {
        void onPadTouch(MotionEvent event);

        void onButton(boolean right, boolean down);
    }

    private static final int ACCENT = Color.parseColor("#1D4ED8");
    private static final int PANEL = Color.parseColor("#B313203F");

    public CornerTouchPad(Context context, final Listener listener) {
        super(context);
        final float d = context.getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);

        FrameLayout pad = new FrameLayout(context);
        pad.setBackground(box(d, PANEL));
        TextView hint = new TextView(context);
        hint.setText("touchpad");
        hint.setTextColor(Color.parseColor("#99FFFFFF"));
        hint.setTextSize(13);
        pad.addView(hint, new FrameLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        pad.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                listener.onPadTouch(event);
                return true;
            }
        });
        addView(pad, new LayoutParams(LayoutParams.MATCH_PARENT, (int) (110 * d)));

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        row.addView(button(context, d, "Left", false, listener), rowParams(d, true));
        row.addView(button(context, d, "Right", true, listener), rowParams(d, false));
        LayoutParams rowLp = new LayoutParams(LayoutParams.MATCH_PARENT, (int) (42 * d));
        rowLp.topMargin = (int) (6 * d);
        addView(row, rowLp);
    }

    private static GradientDrawable box(float d, int fill) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(12 * d);
        g.setStroke((int) (2 * d), ACCENT);
        return g;
    }

    private static LayoutParams rowParams(float d, boolean first) {
        LayoutParams lp = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
        if (first) lp.rightMargin = (int) (3 * d);
        else lp.leftMargin = (int) (3 * d);
        return lp;
    }

    private static TextView button(Context context, float d, String label, final boolean right,
                                   final Listener listener) {
        TextView b = new TextView(context);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(14);
        b.setGravity(Gravity.CENTER);
        b.setBackground(box(d, PANEL));
        b.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                int a = event.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    listener.onButton(right, true);
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    listener.onButton(right, false);
                }
                return true;
            }
        });
        return b;
    }
}
