package com.deskpod.core.main;

import android.widget.ScrollView;
import android.view.MotionEvent;
import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ImageView;
import android.graphics.PorterDuff;
import android.graphics.drawable.GradientDrawable;
import android.content.res.Configuration;

import com.deskpod.emu.lib.R;

/**
 * The floating toolbar of a running computer (from DeskPod_UI_mockup.html): keyboard, mouse mode,
 * pause, settings and power off. It fades to a faint hint after a few seconds so it does not
 * cover the screen of the virtual PC, and wakes up when it is touched.
 */
class DeskPodPill {

    static final int KEYBOARD = 0;
    static final int MOUSE = 1;
    static final int PAUSE = 2;
    static final int SETTINGS = 3;
    static final int POWER = 4;
    static final int CTRL_ALT_ESC = 5;
    static final int SNAPSHOT = 6;
    static final int RESTORE = 7;
    static final int ROTATE = 8;

    static void show(final DeskPodSDLActivity activity) {
        activity.hideToolbar();
        final float d = activity.getResources().getDisplayMetrics().density;
        final ImageView button = new ImageView(activity);
        button.setImageResource(R.drawable.icn_sliders);
        button.setColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN);
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding((int) (11 * d), (int) (11 * d), (int) (11 * d), (int) (11 * d));
        button.setBackgroundResource(R.drawable.dp_button);
        button.setContentDescription("Computer controls. Drag to move.");
        button.setAlpha(0.75f);
        final int size = (int) (48 * d);
        activity.addContentView(button, new FrameLayout.LayoutParams(size, size,
                Gravity.RIGHT | Gravity.CENTER_VERTICAL));
        hidden = false;
        dot = button;
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (hidden) {
                    setHidden(false);
                    return;
                }
                String running = com.deskpod.core.machine.MachineController.getInstance().getMachineName();
                if (running != null) Preview.capture(activity, running);
                panel(activity);
            }
        });
        button.setOnTouchListener(new View.OnTouchListener() {
            private float startX, startY, fromX, fromY;
            private boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    startX = e.getRawX();
                    startY = e.getRawY();
                    fromX = v.getTranslationX();
                    fromY = v.getTranslationY();
                    moved = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    float x = e.getRawX() - startX, y = e.getRawY() - startY;
                    moved |= Math.abs(x) + Math.abs(y) > 10 * d;
                    if (moved) {
                        View parent = (View) v.getParent();
                        v.setTranslationX(Math.max(-v.getLeft(), Math.min(parent.getWidth() - v.getRight(), fromX + x)));
                        v.setTranslationY(Math.max(-v.getTop(), Math.min(parent.getHeight() - v.getBottom(), fromY + y)));
                    }
                } else if (e.getAction() == MotionEvent.ACTION_UP && !moved) {
                    v.performClick();
                }
                return true;
            }
        });
    }

    private static boolean hidden;
    private static View dot;

    private static void setHidden(boolean hide) {
        hidden = hide;
        dot.setAlpha(hide ? 0.15f : 0.75f);
        dot.setScaleX(hide ? 0.5f : 1f);
        dot.setScaleY(hide ? 0.5f : 1f);
    }

    // Big buttons at the top of the panel (the things you reach for most).
    private static final String[] QUICK_LABELS = {"Keyboard", "Mouse", "Pause", "Shut down"};
    private static final int[] QUICK_IDS = {R.id.itemKeyboard, R.id.itemMouse, -1 - PAUSE, R.id.itemShutdown};
    private static final int[] QUICK_ICONS = {R.drawable.icn_keyboard, R.drawable.icn_mouse,
        R.drawable.icn_pause, R.drawable.icn_power};

    // The rest, in groups that open when tapped.
    private static final String[] GROUPS = {"Input", "Screen", "Computer", "Info"};
    private static final String[][] LABELS = {
        {"External mouse", "Center mouse", "Send text", "Ctrl+C", "Ctrl+Alt+Del", "Ctrl+Alt+Esc"},
        {"One to one", "Fit", "Stretch", "Zoom in", "Zoom out", "Rotate", "Refresh rate"},
        {"ISO", "Volume", "Key mapper", "Save state", "Snapshot", "Restore", "Reset", "Disconnect"},
        {"Monitor", "Log", "Help", "Hide button"},
    };
    // menu item id, or -1-action for the older toolbar actions, or 0 to hide the button
    private static final int[][] IDS = {
        {R.id.itemExternalMouse, R.id.itemCenterMouse, R.id.itemSendText, R.id.itemCtrlC,
            R.id.itemCtrlAltDel, -1 - CTRL_ALT_ESC},
        {R.id.itemOneToOne, R.id.itemFitToScreen, R.id.itemStretchToScreen, R.id.itemZoomIn,
            R.id.itemZoomOut, -1 - ROTATE, R.id.itemDisplay},
        {R.id.itemDrives, R.id.itemVolume, R.id.itemKeyboardMapper, R.id.itemSaveState, -1 - SNAPSHOT,
            -1 - RESTORE, R.id.itemReset, R.id.itemDisconnet},
        {R.id.itemMonitor, R.id.itemViewLog, R.id.itemHelp, 0},
    };
    // one icon per tile (no two tiles share one), same shape as LABELS
    private static final int[][] ICONS = {
        {R.drawable.icn_mouse_ext, R.drawable.icn_center, R.drawable.icn_chat, R.drawable.icn_copy,
            R.drawable.icn_keys, R.drawable.icn_keycap},
        {R.drawable.icn_onetoone, R.drawable.icn_fit, R.drawable.icn_stretch, R.drawable.icn_zoomin,
            R.drawable.icn_zoomout, R.drawable.icn_rotate, R.drawable.icn_sliders},
        {R.drawable.icn_disc, R.drawable.icn_volume, R.drawable.icn_gamepad, R.drawable.icn_save,
            R.drawable.icn_camera, R.drawable.icn_undo, R.drawable.icn_reset, R.drawable.icn_exit},
        {R.drawable.icn_monitor, R.drawable.icn_log, R.drawable.icn_help, R.drawable.icn_hide},
    };

    private static LinearLayout.LayoutParams weight(float d, int heightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, (int) (heightDp * d), 1);
        lp.setMargins((int) (3 * d), (int) (3 * d), (int) (3 * d), (int) (3 * d));
        return lp;
    }

    /** One icon tile. kind: 0 normal, 1 big accent, 2 big red. */
    private static View tile(final DeskPodSDLActivity activity, final android.app.AlertDialog sheet,
            String label, int iconRes, final int id, int kind) {
        float d = activity.getResources().getDisplayMetrics().density;
        int ink = activity.getResources().getColor(kind == 2 ? R.color.dpDanger
                : kind == 1 ? R.color.dpAccent2 : R.color.dpTextPrimary);
        LinearLayout tile = new LinearLayout(activity);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setBackgroundResource(kind == 2 ? R.drawable.dp_btn_danger_soft
                : kind == 1 ? R.drawable.dp_btn_accent_soft : R.drawable.dp_btn_soft);
        tile.setContentDescription(label);
        ImageView icon = new ImageView(activity);
        icon.setImageResource(iconRes);
        icon.setColorFilter(ink, PorterDuff.Mode.SRC_IN);
        int iconSize = (int) ((kind == 0 ? 26 : 30) * d);
        tile.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));
        TextView text = new TextView(activity);
        text.setText(label);
        text.setTextSize(kind == 0 ? 11 : 12);
        if (kind != 0) text.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        text.setGravity(Gravity.CENTER);
        text.setMaxLines(2);
        text.setTextColor(ink);
        text.setPadding(0, (int) (4 * d), 0, 0);
        tile.addView(text);
        tile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sheet.dismiss();
                if (id == 0) setHidden(true);
                else if (id < 0) activity.dpPillAction(-1 - id, v);
                else activity.dpPanel(id);
            }
        });
        return tile;
    }

    /**
     * The control panel of a running computer: its system logo, name and status, four big buttons,
     * then the other controls in groups that open when tapped.
     */
    static void panel(final DeskPodSDLActivity activity) {
        final float d = activity.getResources().getDisplayMetrics().density;
        final int cols = activity.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE ? 6 : 4;
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (14 * d);
        box.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(box);
        final android.app.AlertDialog sheet = new com.deskpod.core.dialog.DpSheet.Builder(activity)
                .setView(scroll).create();

        // header: system logo, name, disc, and a green "Running" chip
        String running = com.deskpod.core.machine.MachineController.getInstance().getMachineName();
        String disc = null;
        try {
            com.deskpod.core.machine.Machine m = running == null ? null
                    : com.deskpod.core.machine.MachineController.getInstance().readStoredMachine(running);
            String path = m == null ? null : m.getCdImagePath();
            if (path != null && path.length() > 0) disc = path.substring(path.lastIndexOf('/') + 1);
        } catch (Exception ignored) {
            // no disc line then
        }
        LinearLayout head = new LinearLayout(activity);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView logo = new TextView(activity);
        logo.setGravity(Gravity.CENTER);
        logo.setTextColor(0xFFFFFFFF);
        logo.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        logo.setTextSize(18);
        DpOs.apply(logo, running == null ? "Computer" : running, disc);
        int logoSize = (int) (48 * d);
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(logoSize, logoSize);
        logoLp.rightMargin = (int) (12 * d);
        head.addView(logo, logoLp);
        LinearLayout names = new LinearLayout(activity);
        names.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(activity);
        title.setText(running == null ? "Computer" : running);
        title.setTextSize(20);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setSingleLine();
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setTextColor(activity.getResources().getColor(R.color.dpTextPrimary));
        names.addView(title);
        if (disc != null) {
            TextView sub = new TextView(activity);
            sub.setText("Disc: " + disc);
            sub.setTextSize(13);
            sub.setSingleLine();
            sub.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            sub.setTextColor(activity.getResources().getColor(R.color.dpTextMuted));
            names.addView(sub);
        }
        head.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView chip = new TextView(activity);
        chip.setText(com.deskpod.core.machine.MachineController.getInstance().isPaused() ? "Paused" : "Running");
        chip.setTextSize(12);
        chip.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        chip.setTextColor(activity.getResources().getColor(R.color.dpChipGreenText));
        chip.setPadding((int) (10 * d), (int) (4 * d), (int) (10 * d), (int) (4 * d));
        GradientDrawable chipBg = new GradientDrawable();
        chipBg.setColor(activity.getResources().getColor(R.color.dpChipGreenBg));
        chipBg.setCornerRadius(14 * d);
        chip.setBackgroundDrawable(chipBg);
        head.addView(chip);
        box.addView(head);

        // four big buttons
        LinearLayout quick = new LinearLayout(activity);
        LinearLayout.LayoutParams quickLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        quickLp.topMargin = (int) (14 * d);
        for (int i = 0; i < QUICK_LABELS.length; i++) {
            int kind = QUICK_IDS[i] == R.id.itemShutdown ? 2 : 1;
            quick.addView(tile(activity, sheet, QUICK_LABELS[i], QUICK_ICONS[i], QUICK_IDS[i], kind),
                    weight(d, 88));
        }
        box.addView(quick, quickLp);

        // the other controls, one group at a time
        for (int g = 0; g < GROUPS.length; g++) {
            LinearLayout bar = new LinearLayout(activity);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.setPadding((int) (4 * d), (int) (14 * d), (int) (4 * d), (int) (6 * d));
            TextView caption = new TextView(activity);
            caption.setTextAppearance(activity, R.style.Text_DeskPod_Caption);
            caption.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            caption.setText(GROUPS[g]);
            bar.addView(caption, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            final TextView arrow = new TextView(activity);
            arrow.setText("+");
            arrow.setTextSize(20);
            arrow.setTextColor(activity.getResources().getColor(R.color.dpTextMuted));
            bar.addView(arrow);
            box.addView(bar);

            final LinearLayout rows = new LinearLayout(activity);
            rows.setOrientation(LinearLayout.VERTICAL);
            rows.setVisibility(View.GONE);
            LinearLayout row = null;
            int inRow = 0;
            for (int i = 0; i < LABELS[g].length; i++) {
                if (i % cols == 0) {
                    row = new LinearLayout(activity);
                    rows.addView(row);
                    inRow = 0;
                }
                row.addView(tile(activity, sheet, LABELS[g][i], ICONS[g][i], IDS[g][i], 0), weight(d, 76));
                inRow++;
                if (i == LABELS[g].length - 1) {
                    for (; inRow < cols; inRow++) row.addView(new View(activity), weight(d, 76)); // keep tile widths equal
                }
            }
            box.addView(rows);
            bar.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    boolean open = rows.getVisibility() != View.VISIBLE;
                    rows.setVisibility(open ? View.VISIBLE : View.GONE);
                    arrow.setText(open ? "\u2212" : "+");
                }
            });
        }
        sheet.show();
    }
}
