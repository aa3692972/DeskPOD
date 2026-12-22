package com.deskpod.core.main;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * DeskPod start-up screen, like the logo screen of a real PC: black screen, a colourful banner
 * with the name and a turning dotted ring. It sits on top of the virtual PC display for about
 * 3 seconds while the virtual machine boots behind it, then fades out. Tap to skip it.
 */
public class DeskPodSplash {

    private static final int DURATION_MS = 3200;

    public static void show(final Activity activity) {
        try {
            final float d = activity.getResources().getDisplayMetrics().density;

            final LinearLayout root = new LinearLayout(activity);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setGravity(Gravity.CENTER);
            root.setBackgroundColor(Color.BLACK);
            root.setClickable(true); // blocks touches from reaching the VM while it is showing

            // Like the logo screen of a real PC: one colourful banner with the name, and a ring below it.
            TextView banner = new TextView(activity);
            android.graphics.drawable.GradientDrawable art = new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                    new int[]{0xFF1D4ED8, 0xFF7C3AED, 0xFFE11D74, 0xFFF59E0B});
            banner.setBackgroundDrawable(art);
            banner.setText("DeskPod\u2122");
            banner.setTextColor(Color.WHITE);
            banner.setTextSize(40);
            banner.setTypeface(Typeface.DEFAULT_BOLD);
            banner.setGravity(Gravity.CENTER);
            banner.setLayoutParams(new LinearLayout.LayoutParams((int) (300 * d), (int) (116 * d)));
            root.addView(banner);

            DpSpinnerView spinner = new DpSpinnerView(activity);
            LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams((int) (32 * d), (int) (32 * d));
            spLp.topMargin = (int) (56 * d);
            spinner.setLayoutParams(spLp);
            root.addView(spinner);

            activity.addContentView(root, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            final boolean[] finished = new boolean[]{false};
            final ValueAnimator timer = ValueAnimator.ofInt(0, 100);
            timer.setDuration(DURATION_MS);
            timer.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    if ((Integer) a.getAnimatedValue() >= 100) {
                        fadeOut(root, finished);
                    }
                }
            });
            timer.start();

            root.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    timer.cancel();
                    fadeOut(root, finished);
                }
            });
        } catch (Exception e) {
            // The splash is decoration only. If it fails, the VM still starts normally.
        }
    }

    private static void fadeOut(final View root, final boolean[] finished) {
        if (finished[0]) return;
        finished[0] = true;
        root.animate().alpha(0f).setDuration(400).withEndAction(new Runnable() {
            @Override
            public void run() {
                try {
                    ViewGroup parent = (ViewGroup) root.getParent();
                    if (parent != null) parent.removeView(root);
                } catch (Exception e) {
                    // ignore
                }
            }
        }).start();
    }
}
