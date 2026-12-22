package com.deskpod.core.main;

import android.app.Activity;
import android.app.Dialog;
import android.view.*;
import android.widget.*;
import android.view.Gravity;
import com.deskpod.emu.lib.R;

/**
 * Advanced settings: a tab bar and one card of rows per tab. The old widgets stay hidden
 * underneath and still do the saving.
 */
class DpAdvanced {
    private static final String[] TABS = {"Processor", "Disks", "Boot", "Devices", "More"};
    // widget id, title, plain explanation
    private static final String[][][] ROWS = {
        {{"machinetypeval", "Machine type", "The kind of PC board to imitate"},
            {"cpuval", "CPU model", "The processor the PC sees"}, {"cpunumval", "Cores", ""},
            {"rammemval", "Memory", ""}, {"enablemttcgval", "Multi-thread", "Use several phone cores"},
            {"enablekvmval", "KVM", "Hardware speed-up, few phones support it"},
            {"hpetval", "Disable HPET", "A PC timer. Try if Windows is slow"},
            {"tscval", "Disable TSC", "Try if the clock runs wrong"},
            {"acpival", "Disable ACPI", "PC power control. For very old systems"}},
        {{"hdaimgval", "Hard disk A", "Main disk"}, {"hdbimgval", "Hard disk B", ""},
            {"hdcimgval", "Hard disk C", ""}, {"hddimgval", "Hard disk D", ""},
            {"sharedfolderval", "Shared folder", "Phone folder the PC can read"}},
        {{"bootfromval", "Start from", ""}, {"kernelval", "Kernel file", "Linux experts only"},
            {"initrdval", "Initrd file", "Linux experts only"}, {"appendval", "Kernel options", ""}},
        {{"vgacfgval", "Video card", ""}, {"soundcfgval", "Sound card", ""}, {"netcfgval", "Network", ""},
            {"netDevicesVal", "Network card", ""}, {"dnsval", "DNS server", "Turns web names into addresses"},
            {"hostfwdval", "Port forwarding", "Reach a service inside the PC"}},
        {{"uival", "Display type", ""}, {"keyboardval", "Keyboard", ""}, {"mouseval", "Mouse", ""},
            {"extraparamsval", "Extra QEMU options", "For experts"}},
    };
    private static final int[] HIDEABLE = {R.id.kvml, R.id.tscl, R.id.acpil, R.id.hpetl,
            R.id.sharedfolderl};

    private final DeskPodActivity host;
    private final LinearLayout tabs;
    private final LinearLayout card;
    private int tab = 0;

    static void show(DeskPodActivity host) {
        new DpAdvanced(host);
    }

    private DpAdvanced(final DeskPodActivity host) {
        this.host = host;
        final Dialog d = new Dialog(host, R.style.Theme_DeskPod);
        LinearLayout page = column();
        page.setPadding(dp(16), dp(16), dp(16), dp(16));
        TextView back = DpUi.text(page, "\u2039 Back", R.style.Text_DeskPod_Card);
        back.setTextColor(color(R.color.colorAccent));
        back.setPadding(0, 0, 0, dp(8));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        DpUi.text(page, "Advanced", R.style.Text_DeskPod_Title);
        HorizontalScrollView bar = new HorizontalScrollView(host);
        bar.setHorizontalScrollBarEnabled(false);
        tabs = new LinearLayout(host);
        tabs.setPadding(0, dp(12), 0, dp(12));
        bar.addView(tabs);
        page.addView(bar);
        ScrollView scroll = new ScrollView(host);
        card = column();
        card.setBackgroundResource(R.drawable.dp_card);
        scroll.addView(card);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        d.setContentView(page);
        d.show();
        d.getWindow().setLayout(-1, -1);
        // redraw after a sheet or the file picker closes
        page.getViewTreeObserver().addOnWindowFocusChangeListener(new ViewTreeObserver.OnWindowFocusChangeListener() {
            @Override
            public void onWindowFocusChanged(boolean focused) {
                if (focused) refresh();
            }
        });
        refresh();
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(host);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private int dp(int v) {
        return Math.round(v * host.getResources().getDisplayMetrics().density);
    }

    private int color(int id) {
        return host.getResources().getColor(id);
    }

    private boolean hidden(View v) {
        for (int id : HIDEABLE) {
            View parent = host.findViewById(id);
            if (parent == null || parent.getVisibility() != View.GONE) continue;
            for (ViewParent p = v.getParent(); p != null; p = p.getParent()) {
                if (p == parent) return true;
            }
        }
        return false;
    }

    private void refresh() {
        tabs.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int n = i;
            TextView t = new TextView(host);
            t.setText(TABS[i]);
            t.setPadding(dp(18), dp(10), dp(18), dp(10));
            t.setBackgroundResource(i == tab ? R.drawable.dp_button : R.drawable.dp_btn_soft);
            t.setTextColor(color(i == tab ? R.color.dpOnAccent : R.color.dpTextPrimary));
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tab = n;
                    refresh();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = dp(8);
            tabs.addView(t, lp);
        }
        card.removeAllViews();
        for (String[] row : ROWS[tab]) {
            int id = host.getResources().getIdentifier(row[0], "id", host.getPackageName());
            View v = id == 0 ? null : host.findViewById(id);
            if (v != null && !hidden(v)) add(v, row[1], row[2]);
        }
        if (tab == TABS.length - 1) {
            TextView t = DpUi.text(card, "Tools: import, BIOS, logs, help", R.style.Text_DeskPod_Card);
            t.setPadding(dp(16), dp(16), dp(16), dp(16));
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tools(host, v);
                }
            });
        }
    }

    private void later() {
        card.postDelayed(new Runnable() {
            @Override
            public void run() {
                refresh();
            }
        }, 500);
    }

    private void add(final View v, final String title, String hint) {
        LinearLayout row = new LinearLayout(host);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout words = column();
        DpUi.text(words, title, R.style.Text_DeskPod_Card);
        if (hint.length() > 0) DpUi.text(words, hint, R.style.Text_DeskPod_Caption);
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        View.OnClickListener click;
        if (v instanceof CompoundButton) {
            Switch s = new Switch(host);
            s.setChecked(((CompoundButton) v).isChecked());
            s.setClickable(false);
            row.addView(s);
            click = new View.OnClickListener() {
                @Override
                public void onClick(View x) {
                    ((CompoundButton) v).toggle();
                    later();
                }
            };
        } else {
            String value = v instanceof Spinner ? String.valueOf(((Spinner) v).getSelectedItem())
                    : ((TextView) v).getText().toString();
            value = value.substring(value.lastIndexOf('/') + 1);
            TextView t = new TextView(host);
            t.setText((value.length() == 0 ? "Not set" : value) + "  \u203a");
            t.setTextColor(color(R.color.colorAccent));
            t.setGravity(Gravity.END);
            t.setMaxWidth(dp(150));
            row.addView(t);
            click = new View.OnClickListener() {
                @Override
                public void onClick(View x) {
                    if (v instanceof Spinner) pick((Spinner) v, title);
                    else type((EditText) v, title);
                }
            };
        }
        if (v.isEnabled()) row.setOnClickListener(click);
        else row.setAlpha(0.4f);
        card.addView(row);
    }

    private void pick(final Spinner s, String label) {
        if (s.getAdapter() == null) return;
        String[] items = new String[s.getAdapter().getCount()];
        for (int i = 0; i < items.length; i++) items[i] = String.valueOf(s.getAdapter().getItem(i));
        new com.deskpod.core.dialog.DpSheet.Builder(host).setTitle(label)
                .setItems(items, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int which) {
                        // the no-animation form also notifies when the old section is collapsed
                        s.setSelection(which, false);
                        later();
                    }
                }).show();
    }

    private void type(final EditText old, String label) {
        final EditText field = new EditText(host);
        field.setText(old.getText());
        new com.deskpod.core.dialog.DpSheet.Builder(host).setTitle(label).setView(field)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int which) {
                        String s = field.getText().toString();
                        old.setText(s);
                        if (old.getId() == R.id.dnsval) DeskPodSettingsManager.setDNSServer(host, s);
                        else host.notifyFieldChange(old.getId() == R.id.appendval ? com.deskpod.core.machine.MachineProperty.APPEND
                                : old.getId() == R.id.hostfwdval ? com.deskpod.core.machine.MachineProperty.HOSTFWD
                                : com.deskpod.core.machine.MachineProperty.EXTRA_PARAMS, s);
                        later();
                    }
                }).show();
    }

    static void tools(final DeskPodActivity host, View anchor) {
        PopupMenu source = new PopupMenu(host, anchor); // used only to collect the items
        host.dpFillMenu(source.getMenu());
        final java.util.ArrayList<MenuItem> items = new java.util.ArrayList<MenuItem>();
        java.util.ArrayList<String> names = new java.util.ArrayList<String>();
        for (int i = 0; i < source.getMenu().size(); i++) {
            MenuItem item = source.getMenu().getItem(i);
            if (!item.isVisible()) continue;
            items.add(item);
            names.add(String.valueOf(item.getTitle()));
        }
        new com.deskpod.core.dialog.DpSheet.Builder(host).setTitle("Tools")
                .setItems(names.toArray(new String[0]), new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int which) {
                        host.onOptionsItemSelected(items.get(which));
                    }
                }).show();
    }
}
