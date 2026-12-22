package com.deskpod.core.main;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.deskpod.emu.lib.R;

import java.util.ArrayList;

/**
 * The screens before a computer starts, drawn like a real PC: the BIOS power-on screen (logo,
 * CPU, memory test, drives found), the "Press DEL / F12" line, the blue boot-device menu and the
 * classic "No bootable device" messages. It starts nothing itself: it hands the choice back to Home.
 */
public class DeskPodBootActivity extends Activity {

    public static final String EXTRA_MODE = "dp_mode";
    public static final String EXTRA_NAME = "dp_name";
    public static final String EXTRA_SPECS = "dp_specs";
    public static final String EXTRA_ISO = "dp_iso";
    public static final String EXTRA_DISK = "dp_disk";
    public static final String EXTRA_MEM = "dp_mem";
    public static final String EXTRA_CORES = "dp_cores";
    public static final String RESULT_ACTION = "dp_action";

    public static final int MODE_PROMPT = 0;   // ISO attached, start from it
    public static final int MODE_NO_DISK = 1;  // nothing to start from
    public static final int MODE_NO_DISC = 2;  // start from the boot disc but no ISO
    public static final int MODE_DISK = 3;     // start from the hard disk

    public static final String ACTION_ISO = "iso";
    public static final String ACTION_DISK = "disk";
    public static final String ACTION_SETTINGS = "settings";

    private final Handler timer = new Handler(Looper.getMainLooper());
    private final StringBuilder done = new StringBuilder();
    private final ArrayList<String> menuActions = new ArrayList<String>();
    private final ArrayList<TextView> menuRows = new ArrayList<TextView>();

    private int mode;
    private int memMb;
    private int cores;
    private String name;
    private String iso;
    private String disk;

    private TextView post;
    private View menuRoot;
    private View screen;
    private long clock;
    private String live = "";
    private boolean postDone;
    private boolean waiting;
    private boolean cursorOn;
    private boolean menuShown;
    private int selected;
    private String tapAction = ACTION_SETTINGS;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemBars();
        setContentView(R.layout.dp_boot);

        Intent in = getIntent();
        mode = in.getIntExtra(EXTRA_MODE, MODE_NO_DISK);
        name = in.getStringExtra(EXTRA_NAME);
        iso = clean(in.getStringExtra(EXTRA_ISO));
        disk = clean(in.getStringExtra(EXTRA_DISK));
        memMb = in.getIntExtra(EXTRA_MEM, 1024);
        cores = in.getIntExtra(EXTRA_CORES, 1);

        post = (TextView) findViewById(R.id.dp_boot_post);
        menuRoot = findViewById(R.id.dp_boot_menu);
        screen = findViewById(R.id.dp_boot_screen);
        ((TextView) findViewById(R.id.dp_boot_title)).setText("DeskPod BIOS v1.0\n"
                + (name == null ? "" : name));

        findViewById(R.id.dp_boot_del).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finishWith(ACTION_SETTINGS);
            }
        });
        findViewById(R.id.dp_boot_menu_btn).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenu();
            }
        });
        post.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!postDone) skipPost();
                else finishWith(tapAction);
            }
        });
        startPost();
    }

    /** "Ubuntu · file.iso · 3 GB" becomes "Ubuntu, file.iso, 3 GB" (plain text, like a BIOS). */
    private static String clean(String s) {
        return s == null ? null : s.replace(" \u00b7 ", ", ");
    }

    // ---- Power-on screen ----

    private String headText() {
        return "Copyright (C) 2026 DeskPod. All rights reserved.\n\n"
                + "CPU : QEMU Virtual CPU, " + cores + (cores == 1 ? " core\n" : " cores\n");
    }

    private String memText() {
        return "Memory Test : " + memMb + "M OK\n\n";
    }

    private String driveText() {
        return "Detecting Primary Master   ... " + (disk != null ? disk : "None") + "\n"
                + "Detecting Secondary Master ... " + (iso != null ? "Boot disc, " + iso : "None") + "\n\n";
    }

    private void at(long delta, Runnable r) {
        clock += delta;
        timer.postDelayed(r, clock);
    }

    private void startPost() {
        clock = 0;
        at(200, new Runnable() {
            public void run() {
                print(headText());
            }
        });
        for (int i = 1; i <= 10; i++) {
            final int part = i;
            at(110, new Runnable() {
                public void run() {
                    live = "Memory Test : " + (memMb * part / 10) + "M";
                    render();
                }
            });
        }
        at(120, new Runnable() {
            public void run() {
                live = "";
                print(memText());
            }
        });
        at(350, new Runnable() {
            public void run() {
                print(driveText());
            }
        });
        at(350, new Runnable() {
            public void run() {
                finishPost();
            }
        });
    }

    private void skipPost() {
        timer.removeCallbacksAndMessages(null);
        live = "";
        done.setLength(0);
        done.append(headText()).append(memText()).append(driveText());
        finishPost();
    }

    private void finishPost() {
        postDone = true;
        if (mode == MODE_PROMPT) {
            tapAction = ACTION_ISO;
            print("Boot from ISO disc ...\n");
            autoBoot();
        } else if (mode == MODE_DISK) {
            tapAction = ACTION_DISK;
            print("Boot from Hard Disk ...\n");
            autoBoot();
        } else if (mode == MODE_NO_DISC) {
            tapAction = disk != null ? ACTION_DISK : ACTION_SETTINGS;
            print("Reboot and Select proper Boot device\nor Insert Boot Media in selected Boot device and press a key");
            blink();
        } else {
            tapAction = ACTION_SETTINGS;
            print("No bootable device -- insert boot disk and press any key");
            blink();
        }
    }

    private void autoBoot() {
        timer.postDelayed(new Runnable() {
            public void run() {
                if (!menuShown) finishWith(tapAction);
            }
        }, 1200);
    }

    private void blink() {
        waiting = true;
        timer.post(new Runnable() {
            public void run() {
                cursorOn = !cursorOn;
                render();
                timer.postDelayed(this, 500);
            }
        });
    }

    private void print(String s) {
        done.append(s);
        render();
    }

    private void render() {
        post.setText(done.toString() + live + (waiting && cursorOn ? "_" : ""));
    }

    // ---- Boot menu ----

    private String defaultAction() {
        if (mode == MODE_PROMPT) return ACTION_ISO;
        if (mode == MODE_DISK) return ACTION_DISK;
        return disk != null && mode == MODE_NO_DISC ? ACTION_DISK : ACTION_SETTINGS;
    }

    private void showMenu() {
        timer.removeCallbacksAndMessages(null);
        menuShown = true;
        LinearLayout list = (LinearLayout) findViewById(R.id.dp_boot_menu_list);
        list.removeAllViews();
        menuActions.clear();
        menuRows.clear();
        if (iso != null) addRow(list, "Boot disc (ISO): " + iso, ACTION_ISO);
        if (disk != null) addRow(list, "Hard Disk: " + disk, ACTION_DISK);
        addRow(list, "Enter Setup", ACTION_SETTINGS);
        selected = Math.max(0, menuActions.indexOf(defaultAction()));
        paintMenu();
        screen.setVisibility(View.GONE);
        menuRoot.setVisibility(View.VISIBLE);
    }

    private void hideMenu() {
        menuShown = false;
        menuRoot.setVisibility(View.GONE);
        screen.setVisibility(View.VISIBLE);
        if (postDone && !waiting) blink();
    }

    private void addRow(LinearLayout list, String text, String action) {
        final int index = menuActions.size();
        TextView row = new TextView(this);
        row.setText(text);
        row.setTypeface(Typeface.MONOSPACE);
        row.setTextSize(14);
        row.setSingleLine();
        row.setPadding(24, 18, 24, 18);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selected = index;
                paintMenu();
                finishWith(menuActions.get(index));
            }
        });
        list.addView(row);
        menuActions.add(action);
        menuRows.add(row);
    }

    private void paintMenu() {
        for (int i = 0; i < menuRows.size(); i++) {
            TextView row = menuRows.get(i);
            boolean on = i == selected;
            row.setBackgroundColor(on ? Color.parseColor("#C0C0C0") : Color.TRANSPARENT);
            row.setTextColor(on ? Color.BLACK : Color.parseColor("#C0C0C0"));
        }
    }

    // ---- Keys ----

    @Override
    public boolean onKeyDown(int key, KeyEvent event) {
        if (menuShown) {
            if (key == KeyEvent.KEYCODE_DPAD_UP) {
                selected = Math.max(0, selected - 1);
                paintMenu();
            } else if (key == KeyEvent.KEYCODE_DPAD_DOWN) {
                selected = Math.min(menuActions.size() - 1, selected + 1);
                paintMenu();
            } else if (key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_DPAD_CENTER) {
                finishWith(menuActions.get(selected));
            } else if (key == KeyEvent.KEYCODE_ESCAPE) {
                finishWith(defaultAction());
            } else if (key == KeyEvent.KEYCODE_BACK) {
                hideMenu();
            } else {
                return super.onKeyDown(key, event);
            }
            return true;
        }
        if (key == KeyEvent.KEYCODE_FORWARD_DEL) {
            finishWith(ACTION_SETTINGS);
        } else if (key == KeyEvent.KEYCODE_F12) {
            showMenu();
        } else if (key == KeyEvent.KEYCODE_BACK || key == KeyEvent.KEYCODE_ESCAPE) {
            setResult(Activity.RESULT_CANCELED);
            finish();
        } else if (postDone && waiting && !event.isSystem()) {
            finishWith(tapAction); // "press any key"
        } else {
            return super.onKeyDown(key, event);
        }
        return true;
    }

    // ---- Plumbing ----

    @Override
    protected void onPause() {
        timer.removeCallbacksAndMessages(null);
        super.onPause();
    }

    private void hideSystemBars() {
        try {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemBars();
    }

    private void finishWith(String action) {
        timer.removeCallbacksAndMessages(null);
        Intent out = new Intent();
        out.putExtra(RESULT_ACTION, action);
        setResult(RESULT_OK, out);
        finish();
    }
}
