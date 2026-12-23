package com.deskpod.emu.main;

import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import com.deskpod.core.files.DeskPodVault;
import com.deskpod.core.files.VaultCrypto;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import com.deskpod.core.log.Logger;
import com.deskpod.core.main.Config;
import com.deskpod.core.main.DeskPodActivity;
import com.deskpod.core.links.LinksManager;
import com.deskpod.core.main.DeskPodApplication;

public class DeskPodEmuActivity extends DeskPodActivity {

    public void onCreate(Bundle bundle) {
        DeskPodApplication.arch = Config.Arch.x86_64;
        Config.clientClass = this.getClass();
        Config.enableKVM = true;
        //XXX; only for 64bit hosts, also make sure you have qemu 3.1.0 x86_64-softmmu and above compiled
        if(DeskPodApplication.isHost64Bit() && Config.enableMTTCG)
            Config.enableMTTCG = true;
        else
            Config.enableMTTCG = false;
        Config.osImages.put(getString(R.string.SlaxLinux), new LinksManager.LinkInfo(getString(R.string.SlaxLinux),
                getString(R.string.SlaxLinuxDescr),
                "https://www.slax.org/",
                LinksManager.LinkType.ISO));
        Config.osImages.put(getString(R.string.SlitazLinux), new LinksManager.LinkInfo(getString(R.string.SlitazLinux),
                getString(R.string.SlitazLinuxDescr),
                "https://www.slitaz.org/",
                LinksManager.LinkType.ISO));
        Config.osImages.put(getString(R.string.DSLLinux), new LinksManager.LinkInfo(getString(R.string.DSLLinux),
                getString(R.string.DSLLinuxDescr),
                "https://www.damnsmalllinux.org/",
                LinksManager.LinkType.ISO));
        Config.osImages.put(getString(R.string.DebianLinux), new LinksManager.LinkInfo(getString(R.string.DebianLinux),
                getString(R.string.DebianLinuxDescr),
                "https://www.debian.org/distrib/",
                LinksManager.LinkType.ISO));
        Config.osImages.put("Trinux", new LinksManager.LinkInfo(getString(R.string.Trinux),
                getString(R.string.TrinuxDescr),
                "https://www.kernel.org/",
                LinksManager.LinkType.ISO));
        Config.osImages.put(getString(R.string.Freedos), new LinksManager.LinkInfo(getString(R.string.Freedos),
                getString(R.string.FreedosDescr),
                "https://www.freedos.org/download/",
                LinksManager.LinkType.ISO));
        Config.osImages.put(getString(R.string.KolibriOS), new LinksManager.LinkInfo(getString(R.string.KolibriOS),
                getString(R.string.KolibriOSDescr),
                "https://kolibrios.org/en/",
                LinksManager.LinkType.ISO));
        super.onCreate(bundle);
        setupSimpleMode();
        checkAppLock();
        //TODO: change location to something that the user will have access outside of deskpod
        //  like internal storage
        Logger.setupLogFile("/deskpod/deskpod-x86-log.txt");
    }

    @Override
    protected void onSecurityRequested() {
        showSecurityDialog();
    }

    protected void loadQEMULib() {
        try {
            System.loadLibrary("qemu-system-i386");
        } catch (Error ex) {
            System.loadLibrary("qemu-system-x86_64");
        }

    }

    /**
     * DeskPod simple mode: hides the technical sections (display, graphics, audio,
     * network, advanced QEMU options) and adds one button to show or hide them.
     * Default values for the hidden sections are used as-is.
     */
    private void setupSimpleMode() {
        try {
            final View[] hidden = new View[]{
                    findViewById(R.id.graphicssectionl),
                    findViewById(R.id.audiosectionl),
                    findViewById(R.id.networksectionl),
                    findViewById(R.id.advancedSectionl)
            };
            final Button toggle = new Button(this);
            toggle.setText("Show advanced settings");
            toggle.setAllCaps(false);
            final boolean[] shown = new boolean[]{false};
            for (View v : hidden) {
                if (v != null) v.setVisibility(View.GONE);
            }
            // Mouse section: show only the mouse type, plus a plain-language hint.
            View displayRow = findViewById(R.id.uil);
            View keyboardRow = findViewById(R.id.keyboard);
            if (displayRow != null) displayRow.setVisibility(View.GONE);
            if (keyboardRow != null) keyboardRow.setVisibility(View.GONE);
            View mouseRow = findViewById(R.id.mouse);
            if (mouseRow != null && mouseRow.getParent() instanceof ViewGroup) {
                TextView hint = new TextView(this);
                hint.setText("Keep usb-tablet (recommended). It works with Direct touch and the corner touchpad. "
                        + "Pick ps2 only for very old systems. While the PC is running, tap the mouse icon in the top bar to switch between Direct touch, Corner touchpad and Full-screen touchpad.");
                hint.setTextSize(12);
                hint.setPadding(8, 4, 8, 12);
                ViewGroup mouseParent = (ViewGroup) mouseRow.getParent();
                mouseParent.addView(hint, mouseParent.indexOfChild(mouseRow) + 1);
            }
            toggle.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    shown[0] = !shown[0];
                    for (View v : hidden) {
                        if (v != null) v.setVisibility(shown[0] ? View.VISIBLE : View.GONE);
                    }
                    toggle.setText(shown[0] ? "Hide advanced settings" : "Show advanced settings");
                }
            });
            View last = hidden[hidden.length - 1];
            if (last != null && last.getParent() instanceof ViewGroup) {
                ((ViewGroup) last.getParent()).addView(toggle);
                Button security = new Button(this);
                security.setText("Security and backup");
                security.setAllCaps(false);
                security.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        showSecurityDialog();
                    }
                });
                ((ViewGroup) last.getParent()).addView(security);
            }
        } catch (Exception e) {
            // If anything goes wrong, just leave the full settings visible.
        }
    }

    // ------------------------------------------------------------------------------------
    // DeskPod security: app lock (phone PIN / fingerprint) and password-encrypted backups
    // ------------------------------------------------------------------------------------

    private static final int REQ_UNLOCK = 7100;
    private static final int REQ_EXPORT_DOC = 7101;
    private static final int REQ_IMPORT_DOC = 7102;
    private File pendingExportFile;
    private Uri pendingDocUri;

    private SharedPreferences dpPrefs() {
        return getSharedPreferences("deskpod", MODE_PRIVATE);
    }

    private void dpToast(String msg) {
        com.deskpod.core.toast.DpToast.make(this, msg, Toast.LENGTH_LONG).show();
    }

    /** Asks for the phone's PIN / pattern / fingerprint before DeskPod opens. */
    private void checkAppLock() {
        View content = findViewById(android.R.id.content);
        try {
            if (!dpPrefs().getBoolean("app_lock", false)) return;
            KeyguardManager km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
            if (km == null || !km.isKeyguardSecure()) return; // phone has no screen lock set
            Intent i = km.createConfirmDeviceCredentialIntent("DeskPod", "Unlock to open your virtual PCs");
            if (i == null) return;
            if (content != null) content.setVisibility(View.INVISIBLE);
            startActivityForResult(i, REQ_UNLOCK);
        } catch (Exception e) {
            if (content != null) content.setVisibility(View.VISIBLE);
        }
    }

    private void showSecurityDialog() {
        final boolean lockOn = dpPrefs().getBoolean("app_lock", false);
        String[] items = {
                "Export an unencrypted disk to a password file",
                "Import an encrypted file",
                "Where are my files?"
        };
        final android.widget.Switch lock = new android.widget.Switch(this);
        lock.setText("App lock (phone PIN or fingerprint)");
        lock.setPadding(48, 24, 48, 24);
        lock.setChecked(lockOn);
        lock.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton b, boolean on) {
                dpPrefs().edit().putBoolean("app_lock", on).apply();
            }
        });
        new com.deskpod.core.dialog.DpSheet.Builder(this)
                .setTitle("Security and backup")
                .setView(lock)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            startExport();
                        } else if (which == 1) {
                            startImport();
                        } else {
                            new com.deskpod.core.dialog.DpSheet.Builder(DeskPodEmuActivity.this)
                                    .setTitle("Where are my files?")
                                    .setMessage("Disks you create with \"Encrypt this disk\" ticked are stored encrypted (AES-256). "
                                            + "The key lives in your phone's secure hardware, so the file is unreadable outside DeskPod on this phone. "
                                            + "If you uninstall DeskPod, clear its data or reset the phone, those disks are gone for good.\n\n"
                                            + "Vault folder:\n" + DeskPodVault.dir(DeskPodEmuActivity.this).getAbsolutePath()
                                            + "\n\nThe ISO files you pick and a running PC's memory are not encrypted by DeskPod. "
                                            + "Saved states and snapshots need an unencrypted disk. "
                                            + "Export only works for unencrypted disks.")
                                    .setPositiveButton("OK", null)
                                    .show();
                        }
                    }
                })
                .show();
    }

    private void startExport() {
        File[] all = DeskPodVault.dir(this).listFiles();
        final List<File> disks = new ArrayList<File>();
        if (all != null) {
            for (File f : all) {
                if (f.isFile() && !f.getName().endsWith(".dpe")) disks.add(f);
            }
        }
        if (disks.isEmpty()) {
            dpToast("No plain (unencrypted) disks to export. Encrypted disks stay on this phone.");
            return;
        }
        String[] names = new String[disks.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = disks.get(i).getName() + "  (" + (disks.get(i).length() / (1024 * 1024)) + " MB)";
        }
        new com.deskpod.core.dialog.DpSheet.Builder(this)
                .setTitle("Which disk? Shut the PC down first.")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        pendingExportFile = disks.get(which);
                        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                        i.addCategory(Intent.CATEGORY_OPENABLE);
                        i.setType("application/octet-stream");
                        i.putExtra(Intent.EXTRA_TITLE, pendingExportFile.getName() + ".dpv");
                        startActivityForResult(i, REQ_EXPORT_DOC);
                    }
                })
                .show();
    }

    private void startImport() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_IMPORT_DOC);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_UNLOCK) {
            View content = findViewById(android.R.id.content);
            if (resultCode == RESULT_OK) {
                if (content != null) content.setVisibility(View.VISIBLE);
            } else {
                finish();
            }
            return;
        }
        if (requestCode == REQ_EXPORT_DOC || requestCode == REQ_IMPORT_DOC) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                pendingDocUri = data.getData();
                askPassword(requestCode == REQ_EXPORT_DOC);
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    private char[] dpChars(EditText field) {
        Editable e = field.getText();
        char[] c = new char[e.length()];
        e.getChars(0, c.length, c, 0);
        field.setText("");
        return c;
    }

    private void askPassword(final boolean forExport) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 24, 48, 0);
        final EditText p1 = new EditText(this);
        p1.setHint("Password");
        p1.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        box.addView(p1);
        final EditText p2 = new EditText(this);
        if (forExport) {
            p2.setHint("Repeat password");
            p2.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            box.addView(p2);
        }
        AlertDialog.Builder b = new com.deskpod.core.dialog.DpSheet.Builder(this);
        b.setTitle(forExport ? "Choose a password" : "Enter the password");
        if (forExport) {
            b.setMessage("Use at least 8 characters. If you forget it, the file cannot be recovered.");
        }
        b.setView(box);
        b.setNegativeButton("Cancel", null);
        b.setPositiveButton("OK", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                char[] pw = dpChars(p1);
                if (forExport) {
                    char[] pw2 = dpChars(p2);
                    boolean ok = pw.length >= 8 && Arrays.equals(pw, pw2);
                    Arrays.fill(pw2, '\0');
                    if (!ok) {
                        Arrays.fill(pw, '\0');
                        dpToast("The passwords must match and be at least 8 characters.");
                        askPassword(true);
                        return;
                    }
                    runExport(pw);
                } else {
                    if (pw.length == 0) {
                        dpToast("Enter the password.");
                        askPassword(false);
                        return;
                    }
                    runImport(pw);
                }
            }
        });
        b.show();
    }

    private void runExport(final char[] pw) {
        final File src = pendingExportFile;
        final Uri dest = pendingDocUri;
        final android.app.AlertDialog pd = com.deskpod.core.dialog.DpSheet.progress(this,
                "Encrypting. Please wait, large disks can take a few minutes.");
        new Thread(new Runnable() {
            @Override
            public void run() {
                String msg;
                try {
                    InputStream in = new FileInputStream(src);
                    OutputStream out = getContentResolver().openOutputStream(dest);
                    if (out == null) throw new IOException("Cannot write to that location");
                    try {
                        VaultCrypto.encrypt(in, out, pw, src.getName());
                    } finally {
                        in.close();
                        out.close();
                    }
                    msg = "Encrypted copy saved. Keep your password safe.";
                } catch (Exception e) {
                    msg = "Export failed: " + e.getMessage();
                } finally {
                    Arrays.fill(pw, '\0');
                }
                final String m = msg;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        pd.dismiss();
                        dpToast(m);
                    }
                });
            }
        }).start();
    }

    private void runImport(final char[] pw) {
        final Uri source = pendingDocUri;
        final android.app.AlertDialog pd = com.deskpod.core.dialog.DpSheet.progress(this,
                "Decrypting. Please wait, large disks can take a few minutes.");
        new Thread(new Runnable() {
            @Override
            public void run() {
                String msg;
                try {
                    InputStream in = getContentResolver().openInputStream(source);
                    if (in == null) throw new IOException("Cannot read that file");
                    File f;
                    try {
                        f = VaultCrypto.decrypt(in, DeskPodVault.dir(DeskPodEmuActivity.this), pw);
                    } finally {
                        in.close();
                    }
                    msg = "Imported: " + f.getName() + ". Pick it under Hard drive.";
                } catch (javax.crypto.BadPaddingException e) {
                    msg = "Wrong password, or the file is damaged.";
                } catch (Exception e) {
                    msg = "Import failed: " + e.getMessage();
                } finally {
                    Arrays.fill(pw, '\0');
                }
                final String m = msg;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        pd.dismiss();
                        dpToast(m);
                    }
                });
            }
        }).start();
    }
}
