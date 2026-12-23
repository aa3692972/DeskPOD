package com.deskpod.core.main;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import com.deskpod.core.files.DeskPodVault;
import com.deskpod.core.files.EncryptedDisk;
import com.deskpod.core.files.FileUtils;
import com.deskpod.core.files.KeystoreKeyWrapper;
import com.deskpod.core.machine.Machine;
import com.deskpod.core.machine.MachineAction;
import com.deskpod.core.machine.MachineController;
import com.deskpod.core.machine.MachineProperty;
import com.deskpod.core.toast.ToastUtils;
import com.deskpod.emu.lib.R;

import java.io.File;
import java.util.ArrayList;
import java.util.Locale;

/**
 * DeskPod's main screens, built from DeskPod_UI_mockup.html:
 * Home (list of computers), New computer and Settings.
 *
 * It sits on top of the original settings page, which stays alive underneath and is shown
 * as "Advanced settings". All changes go through the same code paths as before
 * (field changes and actions sent to the Dispatcher), so nothing in the machine engine changed.
 */
class DeskPodHome {

    static final String PREFS = "deskpod_ui";
    static final int REQ_BOOT = 7300;

    private static final int HOME = 0;
    private static final int NEW = 1;
    private static final int SETTINGS = 2;
    private static final int ADVANCED = 3;

    private static final long GIB = 1024L * 1024L * 1024L;
    private static final String[] RES_LABELS = {"1024\u00d7768", "1280\u00d7720", "1920\u00d71080"};
    private static final int DEFAULT_RES = 1;

    private static final int STATE_ISO = 0;
    private static final int STATE_DISK = 1;
    private static final int STATE_NONE = 2;

    private final DeskPodActivity host;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private ViewGroup root;
    private View oldRoot;
    private View home;
    private View screenNew;
    private View screenSettings;
    private LinearLayout list;
    private TextView empty;
    private int screen = HOME;

    // New computer
    private EditText newName;
    private CheckBox newEncrypt;
    private Button newCreate;
    private Slider newRam;
    private Slider newCpu;
    private Slider newDisk;
    private ResPicker newRes;
    private boolean creating;
    private String newIso;

    // Settings
    private String settingsName;
    private TextView setTitle;
    private TextView setIsoName;
    private TextView setIsoChange;
    private TextView setIsoRemove;
    private Slider setRam;
    private Slider setCpu;
    private Slider setDisk;
    private ResPicker setRes;
    private boolean settingsFilling;

    DeskPodHome(DeskPodActivity host) {
        this.host = host;
    }

    // ------------------------------------------------------------------------------------
    // Setup
    // ------------------------------------------------------------------------------------

    void install() {
        ViewGroup content = (ViewGroup) host.findViewById(android.R.id.content);
        root = (ViewGroup) LayoutInflater.from(host).inflate(R.layout.dp_root, content, false);
        content.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        oldRoot = host.findViewById(R.id.main_layout);
        home = root.findViewById(R.id.dp_screen_home);
        screenNew = root.findViewById(R.id.dp_screen_new);
        screenSettings = root.findViewById(R.id.dp_screen_settings);
        list = (LinearLayout) root.findViewById(R.id.dp_list);
        empty = (TextView) root.findViewById(R.id.dp_empty);

        root.findViewById(R.id.dp_btn_advanced).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.startActivity(new Intent(host, DeskPodSettingsManager.class));
            }
        });
        root.findViewById(R.id.dp_btn_security).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.onSecurityRequested();
            }
        });
        root.findViewById(R.id.dp_btn_tools).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DpAdvanced.tools(host, v);
            }
        });
        root.findViewById(R.id.dp_btn_new).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openNew();
            }
        });

        buildNewScreen();
        buildSettingsScreen();
        show(HOME);
        refreshList();
    }

    /** Back key. Returns true when the new screens handled it. */
    boolean onBack() {
        if (root == null) return false;
        if (screen == NEW && creating) return true;
        if (screen == NEW) {
            show(HOME);
            return true;
        }
        if (screen == SETTINGS) {
            finishSettings();
            return true;
        }
        if (screen == ADVANCED) {
            show(HOME);
            refreshList();
            return true;
        }
        return false;
    }

    void onResume() {
        if (root != null && screen == HOME) refreshList();
    }

    private void show(int s) {
        screen = s;
        hideKeyboard();
        boolean advanced = (s == ADVANCED);
        root.setVisibility(advanced ? View.GONE : View.VISIBLE);
        // The original page stays laid out underneath so its spinners keep working.
        oldRoot.setImportantForAccessibility(advanced
                ? View.IMPORTANT_FOR_ACCESSIBILITY_YES
                : View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        home.setVisibility(s == HOME ? View.VISIBLE : View.GONE);
        screenNew.setVisibility(s == NEW ? View.VISIBLE : View.GONE);
        screenSettings.setVisibility(s == SETTINGS ? View.VISIBLE : View.GONE);
        // soft fade-in for the screen that just appeared
        View shown = s == HOME ? home : (s == NEW ? screenNew : (s == SETTINGS ? screenSettings : null));
        if (shown != null) {
            shown.setAlpha(0f);
            shown.animate().alpha(1f).setDuration(180).start();
        }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) host.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && root != null) {
                imm.hideSoftInputFromWindow(root.getWindowToken(), 0);
            }
        } catch (Exception ignored) {
        }
    }

    private SharedPreferences prefs() {
        return host.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private void toast(String msg) {
        ToastUtils.toastShort(host, msg);
    }

    // ------------------------------------------------------------------------------------
    // Home: list of computers
    // ------------------------------------------------------------------------------------

    void refreshList() {
        if (root == null) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final ArrayList<Machine> machines = new ArrayList<Machine>();
                try {
                    ArrayList<String> names = MachineController.getInstance().getStoredMachines();
                    if (names != null) {
                        for (String name : names) {
                            if (name == null || name.length() == 0) continue;
                            Machine m = MachineController.getInstance().readStoredMachine(name);
                            if (m != null && m.getName() != null) machines.add(m);
                        }
                    }
                } catch (Exception e) {
                    // show whatever we managed to read
                }
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        fillList(machines);
                    }
                });
            }
        }, "deskpod-home-list").start();
    }

    private void fillList(ArrayList<Machine> machines) {
        // keep the "empty" note (child 0), drop the old cards
        while (list.getChildCount() > 1) {
            list.removeViewAt(1);
        }
        empty.setVisibility(machines.isEmpty() ? View.VISIBLE : View.GONE);
        LayoutInflater inf = LayoutInflater.from(host);
        for (final Machine m : machines) {
            final String name = m.getName();
            View item = inf.inflate(R.layout.dp_item_computer, list, false);
            ((TextView) item.findViewById(R.id.dp_item_name)).setText(name);
            ((TextView) item.findViewById(R.id.dp_item_info)).setText(infoLine(m));

            TextView shot = (TextView) item.findViewById(R.id.dp_item_chip);
            TextView go = (TextView) item.findViewById(R.id.dp_item_start);
            final int state = bootState(m, name);
            final boolean running = MachineController.getInstance().isRunning()
                    && name.equals(MachineController.getInstance().getMachineName());
            boolean iso = state == STATE_ISO;
            boolean disk = state == STATE_DISK;
            DpOs.apply((TextView) item.findViewById(R.id.dp_item_icon), name, m.getCdImagePath());
            if (running) ((TextView) item.findViewById(R.id.dp_item_info)).setText("Running, " + infoLine(m));
            shot.setText(iso ? isoLabel(m.getCdImagePath()) : disk ? "Boots from disk" : "No system installed yet");
            go.setText(running ? "Resume" : iso || disk ? "Start" : "Add ISO");
            if (!running) {
                go.setBackgroundResource(R.drawable.dp_btn_soft);
                go.setTextColor(host.getResources().getColor(R.color.dpTextPrimary));
            }
            go.setContentDescription(go.getText() + " " + name);
            android.graphics.Bitmap picture = Preview.load(host, name);
            if (picture != null) {
                androidx.core.graphics.drawable.RoundedBitmapDrawable r =
                        androidx.core.graphics.drawable.RoundedBitmapDrawableFactory.create(host.getResources(), picture);
                r.setCornerRadius(16 * host.getResources().getDisplayMetrics().density);
                shot.setText("");
                shot.setBackground(r);
            }
            item.setContentDescription(name + " settings");
            item.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    computerMenu(name);
                    return true;
                }
            });
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openSettings(name);
                }
            });
            go.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (running || state == STATE_ISO || state == STATE_DISK) startComputer(name);
                    else openSettings(name);
                }
            });
            list.addView(item);
        }
    }

    private void computerMenu(final String name) {
        new com.deskpod.core.dialog.DpSheet.Builder(host).setTitle(name).setItems(new String[]{"Rename", "Export this computer", "Delete"},
                new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int which) {
                        if (which == 1) com.deskpod.core.machine.MachineExporter.promptExport(host, name);
                        else if (isRunning()) toast("Shut the computer down first.");
                        else if (which == 0) promptRename(name);
                        else host.dpLoadMachine(name, new Runnable() {
                            @Override
                            public void run() {
                                host.promptDeleteMachine();
                            }
                        });
                    }
                }).show();
    }

    private void promptRename(final String old) {
        final EditText field = new EditText(host);
        field.setSingleLine();
        field.setText(old);
        new com.deskpod.core.dialog.DpSheet.Builder(host).setTitle("Rename").setView(field)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Rename", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface d, int which) {
                        rename(old, field.getText().toString().trim());
                    }
                }).show();
    }

    private void rename(String old, String name) {
        if (name.length() == 0 || name.indexOf('/') >= 0 || name.indexOf('\\') >= 0
                || name.equalsIgnoreCase("None") || name.equalsIgnoreCase("New")) {
            toast("Please choose a different name.");
            return;
        }
        for (String other : safeNames()) {
            if (other.equalsIgnoreCase(name)) {
                toast("That name is already used.");
                return;
            }
        }
        MachineController.getInstance().renameStored(old, name);
        SharedPreferences.Editor e = prefs().edit();
        for (String key : new String[]{"iso:", "iso_booted:", "new:", "res:"}) {
            Object value = prefs().getAll().get(key + old);
            if (value instanceof String) e.putString(key + name, (String) value);
            else if (value instanceof Boolean) e.putBoolean(key + name, (Boolean) value);
            else if (value instanceof Integer) e.putInt(key + name, (Integer) value);
            e.remove(key + old);
        }
        e.apply();
        Preview.file(host, old).renameTo(Preview.file(host, name));
        host.recreate();
    }

    private String infoLine(Machine m) {
        StringBuilder sb = new StringBuilder();
        sb.append(ramText(m.getMemory())).append(" RAM");
        String hda = m.getHdaImagePath();
        if (hda != null && hda.length() > 0) {
            boolean encrypted = hda.endsWith(".dpe");
            String size = diskGb(hda);
            sb.append(" \u00b7 ").append(size != null ? size + " disk" : "Disk attached");
            if (encrypted) sb.append(" \u00b7 Encrypted");
        }
        return sb.toString();
    }

    private static String ramText(int mb) {
        if (mb % 1024 == 0) return (mb / 1024) + " GB";
        return String.format(Locale.US, "%.1f GB", mb / 1024f);
    }

    /** Size in GB of an encrypted DeskPod disk (the file is sparse, so its length is its size). */
    private static String diskGb(String path) {
        try {
            if (path != null && path.endsWith(".dpe")) {
                File f = new File(path);
                if (f.exists()) {
                    long gb = Math.max(1L, Math.round(f.length() / (double) GIB));
                    return gb + " GB";
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static boolean has(String path) {
        return path != null && path.trim().length() > 0;
    }

    /**
     * ISO attached: the installer comes first. A disk counts as bootable when the computer was
     * not created here (so it may hold a system already) or once it has booted the ISO.
     */
    private int bootState(Machine m, String name) {
        if (has(m.getCdImagePath())) return STATE_ISO;
        if (has(m.getHdaImagePath())) {
            SharedPreferences p = prefs();
            boolean madeHere = p.getBoolean("new:" + name, false);
            boolean installed = p.getBoolean("iso_booted:" + name, false);
            if (!madeHere || installed) return STATE_DISK;
        }
        return STATE_NONE;
    }

    // ------------------------------------------------------------------------------------
    // Start flow
    // ------------------------------------------------------------------------------------

    private void startComputer(final String name) {
        try {
            if (MachineController.getInstance().isRunning()) {
                String running = MachineController.getInstance().getMachineName();
                if (running != null && !running.equals(name)) {
                    toast("Shut down " + running + " first.");
                    return;
                }
                host.dpStartVm(); // already running: open it again
                return;
            }
        } catch (Exception ignored) {
        }
        host.dpLoadMachine(name, new Runnable() {
            @Override
            public void run() {
                afterLoadedStart(name);
            }
        });
    }

    private void afterLoadedStart(String name) {
        Machine m = host.dpMachine();
        if (m == null) {
            toast("Could not open " + name + ".");
            return;
        }
        if ("n270".equals(m.getCpu())) { // old 32-bit default
            host.notifyFieldChange(MachineProperty.CPU, "qemu64");
        }
        String iso = prefs().getString("iso:" + name, null);
        if (iso != null && !iso.equals(m.getCdImagePath())) {
            host.notifyFieldChange(MachineProperty.DRIVE_ENABLED, new Object[]{MachineProperty.CDROM, true});
            host.notifyFieldChange(MachineProperty.REMOVABLE_DRIVE, new Object[]{MachineProperty.CDROM, iso});
        }
        int state = bootState(m, name);
        if (m.getPaused() == 1) { // saved state: resume straight away
            host.dpStartVm();
            return;
        }
        Intent i = new Intent(host, DeskPodBootActivity.class);
        i.putExtra(DeskPodBootActivity.EXTRA_MODE,
                state == STATE_ISO ? DeskPodBootActivity.MODE_PROMPT
                        : "CDROM".equals(m.getBootDevice()) ? DeskPodBootActivity.MODE_NO_DISC
                        : state == STATE_DISK ? DeskPodBootActivity.MODE_DISK : DeskPodBootActivity.MODE_NO_DISK);
        i.putExtra(DeskPodBootActivity.EXTRA_NAME, name);
        i.putExtra(DeskPodBootActivity.EXTRA_SPECS, specsLine(m, name));
        i.putExtra(DeskPodBootActivity.EXTRA_MEM, m.getMemory());
        i.putExtra(DeskPodBootActivity.EXTRA_CORES, Math.max(1, m.getCpuNum()));
        if (state == STATE_ISO) {
            i.putExtra(DeskPodBootActivity.EXTRA_ISO, isoLabel(m.getCdImagePath()));
        }
        if (state != STATE_NONE && has(m.getHdaImagePath())) {
            i.putExtra(DeskPodBootActivity.EXTRA_DISK, diskLabel(m.getHdaImagePath()));
        }
        host.startActivityForResult(i, REQ_BOOT);
    }

    /** Result of the boot screens (prompt, menu, no boot disk). */
    void onBootResult(int resultCode, Intent data) {
        if (resultCode != android.app.Activity.RESULT_OK || data == null) return;
        String action = data.getStringExtra(DeskPodBootActivity.RESULT_ACTION);
        Machine m = host.dpMachine();
        if (action == null || m == null) return;
        String name = m.getName();
        if (DeskPodBootActivity.ACTION_SETTINGS.equals(action)) {
            openSettings(name);
        } else if (DeskPodBootActivity.ACTION_ISO.equals(action)) {
            prefs().edit().putBoolean("iso_booted:" + name, true).apply();
            host.notifyFieldChange(MachineProperty.BOOT_CONFIG, "CDROM");
            host.dpStartVm();
        } else if (DeskPodBootActivity.ACTION_DISK.equals(action)) {
            host.notifyFieldChange(MachineProperty.BOOT_CONFIG, "Hard Disk");
            host.dpStartVm();
        }
    }

    private String specsLine(Machine m, String name) {
        int cores = Math.max(1, m.getCpuNum());
        return name + " \u00b7 " + ramText(m.getMemory()) + " \u00b7 " + cores
                + (cores == 1 ? " core" : " cores") + " \u00b7 " + RES_LABELS[resOf(name)];
    }

    private String isoLabel(String path) {
        String system = IsoInfo.systemName(path);
        return system == null ? isoFile(path) : system + " \u00b7 " + isoFile(path);
    }

    private String isoFile(String path) {
        String label = baseName(path);
        String size = fileSizeText(path);
        return size == null ? label : label + " \u00b7 " + size;
    }

    private String diskLabel(String path) {
        String gb = diskGb(path);
        StringBuilder sb = new StringBuilder();
        sb.append(gb != null ? gb : "Disk");
        if (path.endsWith(".dpe")) sb.append(" \u00b7 Encrypted");
        return sb.toString();
    }

    private static String baseName(String path) {
        if (path == null) return "";
        String p = path;
        try {
            if (p.startsWith("content://")) {
                String seg = Uri.parse(p).getLastPathSegment();
                if (seg != null) p = seg;
            }
        } catch (Exception ignored) {
        }
        int slash = Math.max(p.lastIndexOf('/'), p.lastIndexOf(':'));
        return slash >= 0 && slash < p.length() - 1 ? p.substring(slash + 1) : p;
    }

    private static String fileSizeText(String path) {
        try {
            if (path != null && !path.startsWith("content://")) {
                File f = new File(path);
                if (f.exists() && f.length() > 0) {
                    long len = f.length();
                    if (len >= GIB) return String.format(Locale.US, "%.1f GB", len / (double) GIB);
                    return Math.max(1L, len / (1024L * 1024L)) + " MB";
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private int resOf(String name) {
        int r = prefs().getInt("res:" + name, DEFAULT_RES);
        return (r < 0 || r >= RES_LABELS.length) ? DEFAULT_RES : r;
    }

    // ------------------------------------------------------------------------------------
    // Limits (70% of the phone, as the mockup says)
    // ------------------------------------------------------------------------------------

    private int maxRamGb() {
        try {
            ActivityManager am = (ActivityManager) host.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            int gb = (int) ((mi.totalMem * 0.7) / GIB);
            return Math.min(16, Math.max(1, gb));
        } catch (Exception e) {
            return 4;
        }
    }

    private int totalCores() {
        return Math.max(1, Runtime.getRuntime().availableProcessors());
    }

    private int maxCores() {
        return Math.max(1, (int) (totalCores() * 0.7));
    }

    private int maxDiskGb() {
        try {
            StatFs fs = new StatFs(DeskPodVault.dir(host).getAbsolutePath());
            long free = fs.getAvailableBytes();
            return Math.max(2, (int) ((free * 0.7) / GIB));
        } catch (Exception e) {
            return 32;
        }
    }

    // ------------------------------------------------------------------------------------
    // New computer
    // ------------------------------------------------------------------------------------

    private void buildNewScreen() {
        newName = (EditText) root.findViewById(R.id.dp_new_name);
        newEncrypt = (CheckBox) root.findViewById(R.id.dp_new_encrypt);
        newCreate = (Button) root.findViewById(R.id.dp_new_create);
        LinearLayout cards = (LinearLayout) root.findViewById(R.id.dp_new_cards);

        int ramMax = maxRamGb();
        newRam = new Slider(cards, "Memory (RAM)", Slider.KIND_RAM, 1, ramMax, Math.min(4, ramMax),
                "Up to " + ramMax + " GB (70% of this phone)");
        int coreMax = maxCores();
        newCpu = new Slider(cards, "Processor cores", Slider.KIND_CORES, 1, coreMax, Math.min(2, coreMax),
                "Up to " + coreMax + " of " + totalCores() + " cores (70%)");
        int diskMax = maxDiskGb();
        newDisk = new Slider(cards, "Disk size", Slider.KIND_GB, 2, diskMax, Math.min(32, diskMax),
                "Up to " + diskMax + " GB (70% of free space)");
        newRes = new ResPicker(cards, DEFAULT_RES, null);

        root.findViewById(R.id.dp_new_iso).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.dpPickIso();
            }
        });

        newCreate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                createComputer();
            }
        });
    }

    private void openNew() {
        creating = false;
        newCreate.setEnabled(true);
        newCreate.setText("Create computer");
        newName.setText("");
        newEncrypt.setChecked(true);
        newIso = null;
        ((TextView) root.findViewById(R.id.dp_new_iso)).setText("Installer ISO: tap to choose");
        int ramMax = maxRamGb();
        int coreMax = maxCores();
        int diskMax = maxDiskGb();
        newRam.set(Math.min(4, ramMax));
        newCpu.set(Math.min(2, coreMax));
        newDisk.set(Math.min(32, diskMax));
        newRes.select(DEFAULT_RES);
        show(NEW);
        showSystems(-1);
    }

    private void showSystems(final int picked) {
        final String[] names = {"Windows XP", "Windows 7", "Windows 10", "Windows 11", "Ubuntu", "Lubuntu",
                "Linux Mint", "Debian", "Fedora", "Arch Linux", "Alpine", "antiX", "Puppy Linux", "Tiny Core", "Other"};
        LinearLayout box = (LinearLayout) root.findViewById(R.id.dp_new_systems);
        box.removeAllViews();
        float d = host.getResources().getDisplayMetrics().density;
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            TextView t = new TextView(host);
            t.setGravity(android.view.Gravity.CENTER);
            t.setTextColor(host.getResources().getColor(R.color.dpOnAccent));
            t.setTextSize(19);
            DpOs.apply(t, names[i], null);
            t.setContentDescription(names[i]);
            t.setAlpha(picked < 0 || picked == i ? 1f : 0.35f);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    newName.setText(n == names.length - 1 ? "" : names[n]);
                    showSystems(n);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (56 * d), (int) (56 * d));
            lp.rightMargin = (int) (12 * d);
            box.addView(t, lp);
        }
    }

    private void bindDetails(Machine m, final String name) {
        final TextView preview = (TextView) root.findViewById(R.id.dp_set_preview);
        android.graphics.Bitmap picture = Preview.load(host, name);
        preview.setText(picture == null ? "Last screen" : "");
        if (picture == null) preview.setBackgroundResource(R.drawable.dp_preview);
        else preview.setBackground(new android.graphics.drawable.BitmapDrawable(host.getResources(), picture));
        final String hda = m.getHdaImagePath();
        String gb = diskGb(hda);
        final String disk = !has(hda) ? "No disk" : (gb == null ? "Disk attached" : gb)
                + (hda.endsWith(".dpe") ? ", encrypted" : "");
        ((TextView) root.findViewById(R.id.dp_set_disk_info)).setText(disk);
        final TextView boot = (TextView) root.findViewById(R.id.dp_set_boot_info);
        boot.setText("CDROM".equals(m.getBootDevice()) ? "Installer ISO" : "Hard disk");
        root.findViewById(R.id.dp_set_cards).setVisibility(View.GONE);
        root.findViewById(R.id.dp_set_disk_details).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new com.deskpod.core.dialog.DpSheet.Builder(host).setTitle("Hard disk")
                        .setMessage(disk + (has(hda) ? "\n" + hda : "")).setPositiveButton("Close", null).show();
            }
        });
        root.findViewById(R.id.dp_set_more).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                View cards = root.findViewById(R.id.dp_set_cards);
                cards.setVisibility(cards.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            }
        });
        root.findViewById(R.id.dp_set_boot_change).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isRunning()) {
                    toast("Shut the computer down to change its settings.");
                    return;
                }
                new com.deskpod.core.dialog.DpSheet.Builder(host).setTitle("Start from")
                        .setItems(new String[]{"Installer ISO", "Hard disk"}, new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                host.notifyFieldChange(MachineProperty.BOOT_CONFIG, which == 0 ? "CDROM" : "Hard Disk");
                                boot.setText(which == 0 ? "Installer ISO" : "Hard disk");
                            }
                        }).show();
            }
        });
        root.findViewById(R.id.dp_set_advanced).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DpAdvanced.show(host);
            }
        });
        Button start = (Button) root.findViewById(R.id.dp_set_start);
        start.setText(isRunning() ? "Resume computer" : "Start computer");
        start.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finishSettings();
                startComputer(name);
            }
        });
    }

    private void createComputer() {
        if (creating) return;
        final String name = newName.getText().toString().trim();
        if (name.length() == 0) {
            toast("Give the computer a name first.");
            return;
        }
        if (name.indexOf('/') >= 0 || name.indexOf('\\') >= 0) {
            toast("The name cannot contain / or \\.");
            return;
        }
        if (name.equalsIgnoreCase("None") || name.equalsIgnoreCase("New")) {
            toast("Please choose a different name.");
            return;
        }
        for (String existing : safeNames()) {
            if (existing.equalsIgnoreCase(name)) {
                toast("A computer called " + name + " already exists. Choose another name.");
                return;
            }
        }
        final boolean encrypt = newEncrypt.isChecked();
        if (!encrypt && DeskPodSettingsManager.getImagesDir(host) == null) {
            toast("Pick a folder for the plain disk, then tap Create computer again.");
            host.changeImagesDir();
            return;
        }
        final int ramMb = newRam.get() * 1024;
        final int cores = newCpu.get();
        final int diskGb = newDisk.get();
        final int res = newRes.selected();

        creating = true;
        newCreate.setEnabled(false);
        newCreate.setText("Creating\u2026");
        hideKeyboard();

        host.dpSuppressOsDialog = true;
        host.notifyAction(MachineAction.CREATE_VM, name);
        waitForCreated(name, ramMb, cores, diskGb, encrypt, res, 0);
    }

    private ArrayList<String> safeNames() {
        ArrayList<String> out = new ArrayList<String>();
        try {
            ArrayList<String> names = MachineController.getInstance().getStoredMachines();
            if (names != null) out.addAll(names);
        } catch (Exception ignored) {
        }
        return out;
    }

    /** Waits until the new computer is saved and the engine has selected it, then fills it in. */
    private void waitForCreated(final String name, final int ramMb, final int cores, final int diskGb,
                                final boolean encrypt, final int res, final int attempt) {
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                boolean saved = false;
                for (String n : safeNames()) {
                    if (name.equals(n)) saved = true;
                }
                Machine cur = host.dpMachine();
                boolean current = cur != null && name.equals(cur.getName());
                if (saved && current) {
                    // give the engine a moment to finish its own reload before we edit
                    ui.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            fillNewComputer(name, ramMb, cores, diskGb, encrypt, res, 0);
                        }
                    }, 1500);
                } else if (attempt < 40) {
                    waitForCreated(name, ramMb, cores, diskGb, encrypt, res, attempt + 1);
                } else {
                    createFinished(false, "Could not create the computer. Try again.");
                }
            }
        }, attempt == 0 ? 400 : 300);
    }

    private void fillNewComputer(final String name, final int ramMb, final int cores, final int diskGb,
                                 final boolean encrypt, final int res, final int attempt) {
        final Machine m = host.dpMachine();
        if (m == null || !name.equals(m.getName())) {
            if (attempt < 10) {
                ui.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        fillNewComputer(name, ramMb, cores, diskGb, encrypt, res, attempt + 1);
                    }
                }, 500);
            } else {
                createFinished(false, "Could not set up " + name + ".");
            }
            return;
        }
        // Create the disk off the main thread, then attach it together with the other settings.
        new Thread(new Runnable() {
            @Override
            public void run() {
                String diskPath = null;
                String warn = null;
                try {
                    if (encrypt) {
                        String safe = name.replaceAll("[^A-Za-z0-9._ -]", "_");
                        File target = new File(DeskPodVault.dir(host), safe + ".dpe");
                        int n = 2;
                        while (target.exists()) {
                            target = new File(DeskPodVault.dir(host), safe + "-" + n + ".dpe");
                            n++;
                        }
                        EncryptedDisk.create(target, diskGb * GIB, new KeystoreKeyWrapper());
                        diskPath = target.getAbsolutePath();
                    } else {
                        int[] sizes = {1, 2, 4, 10, 20};
                        String[] templates = {"hd1g.qcow2", "hd2g.qcow2", "hd4g.qcow2", "hd10g.qcow2", "hd20g.qcow2"};
                        int pick = sizes.length - 1;
                        for (int i = 0; i < sizes.length; i++) {
                            if (sizes[i] >= diskGb) {
                                pick = i;
                                break;
                            }
                        }
                        String safe = name.replaceAll("[^A-Za-z0-9._ -]", "_") + ".qcow2";
                        diskPath = FileUtils.createImgFromTemplate(host, templates[pick], safe, Machine.FileType.HDA);
                        if (sizes[pick] != diskGb) {
                            warn = "Plain disks come in 1, 2, 4, 10 or 20 GB, so " + name + " got a "
                                    + sizes[pick] + " GB disk.";
                        }
                    }
                } catch (Exception e) {
                    warn = "Could not create the disk: " + e.getMessage();
                }
                final String path = diskPath;
                final String warning = warn;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        applyNewComputer(name, ramMb, cores, path, res, warning, 0);
                    }
                });
            }
        }, "deskpod-create-disk").start();
    }

    private void applyNewComputer(final String name, final int ramMb, final int cores, final String diskPath,
                                  final int res, final String warning, final int attempt) {
        host.notifyFieldChange(MachineProperty.MEMORY, ramMb);
        host.notifyFieldChange(MachineProperty.CPUNUM, cores);
                host.notifyFieldChange(MachineProperty.CPU,
                        ((android.widget.Spinner) root.findViewById(R.id.dp_new_cpu)).getSelectedItemPosition() == 0 ? "qemu64" : "qemu32");
                host.notifyFieldChange(MachineProperty.BOOT_CONFIG,
                        ((android.widget.Spinner) root.findViewById(R.id.dp_new_boot)).getSelectedItemPosition() == 0 ? "CDROM" : "Hard Disk");
        if (newIso != null) {
            host.notifyFieldChange(MachineProperty.DRIVE_ENABLED, new Object[]{MachineProperty.CDROM, true});
            host.notifyFieldChange(MachineProperty.REMOVABLE_DRIVE, new Object[]{MachineProperty.CDROM, newIso});
            host.notifyAction(MachineAction.INSERT_FAV, new Object[]{Machine.FileType.CDROM, newIso});
            prefs().edit().putString("iso:" + name, newIso).apply();
        }
        if (cores > 1) {
            host.notifyFieldChange(MachineProperty.DISABLE_TSC, true);
        }
        if (diskPath != null) {
            host.notifyFieldChange(MachineProperty.NON_REMOVABLE_DRIVE,
                    new Object[]{MachineProperty.HDA, diskPath});
            host.notifyAction(MachineAction.INSERT_FAV, new Object[]{Machine.FileType.HDA, diskPath});
        }
        prefs().edit()
                .putBoolean("new:" + name, true)
                .putInt("res:" + name, res)
                .apply();

        // Check the values really landed on the saved computer; if the engine reloaded it in
        // between, apply them once more.
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                Machine m = host.dpMachine();
                boolean ok = m != null && name.equals(m.getName())
                        && m.getMemory() == ramMb && m.getCpuNum() == cores
                        && (diskPath == null || diskPath.equals(m.getHdaImagePath()));
                if (!ok && attempt < 3) {
                    applyNewComputer(name, ramMb, cores, diskPath, res, warning, attempt + 1);
                    return;
                }
                host.dpSyncEngine();
                if (warning != null) toast(warning);
                createFinished(ok, ok ? null : "Created " + name + ", but check its settings.");
            }
        }, 900);
    }

    private void createFinished(boolean ok, String message) {
        creating = false;
        host.dpSuppressOsDialog = false;
        newCreate.setEnabled(true);
        newCreate.setText("Create computer");
        if (message != null) toast(message);
        show(HOME);
        refreshList();
    }

    /** The engine reports that creating a computer failed (for example the name was taken). */
    void onCreateFailed() {
        if (!creating) return;
        creating = false;
        host.dpSuppressOsDialog = false;
        newCreate.setEnabled(true);
        newCreate.setText("Create computer");
    }

    // ------------------------------------------------------------------------------------
    // Settings
    // ------------------------------------------------------------------------------------

    private void buildSettingsScreen() {
        setTitle = (TextView) root.findViewById(R.id.dp_set_title);
        setIsoName = (TextView) root.findViewById(R.id.dp_set_iso_name);
        setIsoChange = (TextView) root.findViewById(R.id.dp_set_iso_change);
        setIsoRemove = (TextView) root.findViewById(R.id.dp_set_iso_remove);
        LinearLayout cards = (LinearLayout) root.findViewById(R.id.dp_set_cards);

        int ramMax = maxRamGb();
        setRam = new Slider(cards, "Memory (RAM)", Slider.KIND_RAM, 1, ramMax, 4,
                "Up to " + ramMax + " GB (70% of this phone)");
        int coreMax = maxCores();
        setCpu = new Slider(cards, "Processor cores", Slider.KIND_CORES, 1, coreMax, 2,
                "Up to " + coreMax + " of " + totalCores() + " cores (70%)");
        setDisk = new Slider(cards, "Storage", Slider.KIND_GB, 2, 90, 32,
                "Up to 90 GB (70% of free space)");
        setDisk.lock();
        setRes = new ResPicker(cards, DEFAULT_RES, new Runnable() {
            @Override
            public void run() {
                if (settingsFilling || settingsName == null) return;
                prefs().edit().putInt("res:" + settingsName, setRes.selected()).apply();
            }
        });

        Slider.Listener apply = new Slider.Listener() {
            @Override
            public void onChanged(Slider s) {
                showStats();
                if (settingsFilling) return;
                if (s == setRam) applyRam();
                else if (s == setCpu) applyCores();
            }
        };
        setRam.setListener(apply);
        setCpu.setListener(apply);

        setIsoChange.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isRunning()) {
                    toast("Shut the computer down before changing its ISO.");
                    return;
                }
                host.dpPickIso();
            }
        });
        setIsoRemove.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isRunning()) {
                    toast("Shut the computer down before changing its ISO.");
                    return;
                }
                host.notifyFieldChange(MachineProperty.DRIVE_ENABLED, new Object[]{MachineProperty.CDROM, false});
                if (host.dpMachine() != null) prefs().edit().remove("iso:" + host.dpMachine().getName()).apply();
                showIso(null);
                host.dpSyncEngineLater();
            }
        });
        root.findViewById(R.id.dp_set_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finishSettings();
            }
        });
        root.findViewById(R.id.dp_set_done).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String name = settingsName;
                finishSettings();
                // give the engine a moment to save before starting
                if (name != null) ui.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        startComputer(name);
                    }
                }, 500);
            }
        });
    }

    private void showStats() {
        ((TextView) root.findViewById(R.id.dp_set_stats)).setText("Memory " + setRam.get()
                + " GB    Cores " + setCpu.get() + "    Storage " + setDisk.value.getText());
    }

    private boolean isRunning() {
        try {
            return MachineController.getInstance().isRunning();
        } catch (Exception e) {
            return false;
        }
    }

    private void openSettings(final String name) {
        host.dpLoadMachine(name, new Runnable() {
            @Override
            public void run() {
                fillSettings(name);
            }
        });
    }

    private void fillSettings(String name) {
        Machine m = host.dpMachine();
        if (m == null) {
            toast("Could not open " + name + ".");
            return;
        }
        settingsFilling = true;
        settingsName = name;
        setTitle.setText(name);
        bindDetails(m, name);
        showIso(m.getCdImagePath());
        setRam.set(Math.max(1, Math.round(m.getMemory() / 1024f)));
        setCpu.set(Math.max(1, m.getCpuNum()));
        String hda = m.getHdaImagePath();
        String gb = diskGb(hda);
        if (gb != null) {
            setDisk.setRange(2, Math.max(90, parseGb(gb)));
            setDisk.set(parseGb(gb));
            setDisk.setHint("The size of a disk is fixed once it is created.");
        } else if (has(hda)) {
            setDisk.setRange(2, 90);
            setDisk.set(2);
            setDisk.setValueText("Disk attached");
            setDisk.setHint("The size of a disk is fixed once it is created.");
        } else {
            setDisk.setRange(2, 90);
            setDisk.set(2);
            setDisk.setValueText("No disk");
            setDisk.setHint("Add a disk under Advanced settings.");
        }
        setRes.select(resOf(name));
        boolean running = isRunning();
        setRam.setEnabledByState(!running);
        setCpu.setEnabledByState(!running);
        settingsFilling = false;
        showStats();
        show(SETTINGS);
        if (running) toast("Shut the computer down to change its settings.");
    }

    private static int parseGb(String text) {
        try {
            return Integer.parseInt(text.replace(" GB", "").trim());
        } catch (Exception e) {
            return 2;
        }
    }

    private void showIso(String path) {
        if (has(path)) {
            setIsoName.setText(isoLabel(path));
            setIsoChange.setText("Change");
            setIsoRemove.setVisibility(View.VISIBLE);
        } else {
            setIsoName.setText("No ISO attached");
            setIsoChange.setText("Choose ISO");
            setIsoRemove.setVisibility(View.GONE);
        }
    }

    private void applyRam() {
        if (isRunning()) return;
        host.notifyFieldChange(MachineProperty.MEMORY, setRam.get() * 1024);
    }

    private void applyCores() {
        if (isRunning()) return;
        int cores = setCpu.get();
        host.notifyFieldChange(MachineProperty.CPUNUM, cores);
        // the original page does the same: more than one core needs the TSC switched off
        host.notifyFieldChange(MachineProperty.DISABLE_TSC, cores > 1);
    }

    /** Called when the file picker returns an ISO for the open Settings screen. */
    void onIsoPicked(String path) {
        if (!has(path)) return;
        if (screen == NEW) {
            newIso = path;
            ((TextView) root.findViewById(R.id.dp_new_iso)).setText("Installer ISO: " + path.substring(path.lastIndexOf('/') + 1));
            return;
        }
        host.notifyFieldChange(MachineProperty.DRIVE_ENABLED, new Object[]{MachineProperty.CDROM, true});
        host.notifyFieldChange(MachineProperty.REMOVABLE_DRIVE, new Object[]{MachineProperty.CDROM, path});
        host.notifyAction(MachineAction.INSERT_FAV, new Object[]{Machine.FileType.CDROM, path});
        if (host.dpMachine() != null) {
            prefs().edit().putString("iso:" + host.dpMachine().getName(), path).apply();
        }
        showIso(path);
        host.dpSyncEngineLater();
    }

    private void finishSettings() {
        host.dpSyncEngineLater();
        settingsName = null;
        show(HOME);
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                refreshList();
            }
        }, 400);
    }

    // ------------------------------------------------------------------------------------
    // Small building blocks
    // ------------------------------------------------------------------------------------

    /** A card with a label, a value and a slider (the mockup's Memory / Cores / Storage cards). */
    private static class Slider {
        static final int KIND_RAM = 0;
        static final int KIND_CORES = 1;
        static final int KIND_GB = 2;

        interface Listener {
            void onChanged(Slider s);
        }

        private final TextView value;
        private final TextView hint;
        private final SeekBar seek;
        private final View card;
        private final int kind;
        private int min;
        private int max;
        private String forcedText;
        private Listener listener;
        private boolean tracking;

        Slider(LinearLayout parent, String label, int kind, int min, int max, int initial, String hintText) {
            this.kind = kind;
            this.min = min;
            this.max = Math.max(min, max);
            card = LayoutInflater.from(parent.getContext()).inflate(R.layout.dp_card_slider, parent, false);
            ((TextView) card.findViewById(R.id.dp_slider_label)).setText(label);
            value = (TextView) card.findViewById(R.id.dp_slider_value);
            hint = (TextView) card.findViewById(R.id.dp_slider_hint);
            hint.setText(hintText);
            seek = (SeekBar) card.findViewById(R.id.dp_slider_seek);
            seek.setMax(this.max - this.min);
            seek.setProgress(Math.max(this.min, Math.min(this.max, initial)) - this.min);
            refresh();
            seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                    forcedText = null;
                    refresh();
                    // keyboard or accessibility changes arrive without a touch
                    if (fromUser && !tracking && listener != null) listener.onChanged(Slider.this);
                }

                @Override
                public void onStartTrackingTouch(SeekBar bar) {
                    tracking = true;
                }

                @Override
                public void onStopTrackingTouch(SeekBar bar) {
                    tracking = false;
                    if (listener != null) listener.onChanged(Slider.this);
                }
            });
            parent.addView(card);
        }

        void setListener(Listener l) {
            listener = l;
        }

        int get() {
            return min + seek.getProgress();
        }

        void set(int v) {
            forcedText = null;
            seek.setProgress(Math.max(min, Math.min(max, v)) - min);
            refresh();
        }

        void setRange(int newMin, int newMax) {
            min = newMin;
            max = Math.max(newMin, newMax);
            seek.setMax(max - min);
        }

        void setHint(String text) {
            hint.setText(text);
        }

        void setValueText(String text) {
            forcedText = text;
            refresh();
        }

        /** Shows the slider greyed out: it only displays a value. */
        void lock() {
            seek.setEnabled(false);
            card.setAlpha(0.6f);
        }

        void setEnabledByState(boolean enabled) {
            seek.setEnabled(enabled);
            card.setAlpha(enabled ? 1f : 0.6f);
        }

        private void refresh() {
            if (forcedText != null) {
                value.setText(forcedText);
                return;
            }
            int v = get();
            if (kind == KIND_CORES) value.setText(v + (v == 1 ? " core" : " cores"));
            else value.setText(v + " GB");
        }
    }

    /** The "Screen resolution" card with three choices. */
    private class ResPicker {
        private final TextView[] views = new TextView[3];
        private int current;
        private final Runnable onChange;

        ResPicker(LinearLayout parent, int initial, Runnable onChange) {
            this.onChange = onChange;
            View card = LayoutInflater.from(parent.getContext()).inflate(R.layout.dp_card_resolution, parent, false);
            views[0] = (TextView) card.findViewById(R.id.dp_res_a);
            views[1] = (TextView) card.findViewById(R.id.dp_res_b);
            views[2] = (TextView) card.findViewById(R.id.dp_res_c);
            for (int i = 0; i < views.length; i++) {
                final int index = i;
                views[i].setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        select(index);
                        if (ResPicker.this.onChange != null) ResPicker.this.onChange.run();
                    }
                });
            }
            parent.addView(card);
            select(initial);
        }

        void select(int index) {
            current = index;
            for (int i = 0; i < views.length; i++) {
                boolean on = (i == index);
                views[i].setBackgroundResource(on ? R.drawable.dp_button : R.drawable.dp_btn_soft);
                views[i].setTextColor(host.getResources().getColor(on ? R.color.dpOnAccent : R.color.dpTextPrimary));
            }
        }

        int selected() {
            return current;
        }
    }
}
