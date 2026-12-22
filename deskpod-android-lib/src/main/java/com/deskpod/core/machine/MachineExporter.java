/*
Copyright (C) Max Kastanas 2012

 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place, Suite 330, Boston, MA  02111-1307  USA
 *
 */
package com.deskpod.core.machine;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.net.Uri;
import android.os.AsyncTask;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.deskpod.emu.lib.R;
import com.deskpod.core.files.FileUtils;
import com.deskpod.core.machine.Machine.FileType;
import com.deskpod.core.main.Config;
import com.deskpod.core.main.DeskPodFileManager;
import com.deskpod.core.main.DeskPodSettingsManager;
import com.deskpod.core.toast.ToastUtils;

import java.io.File;

public class MachineExporter extends AsyncTask<Void, Void, Void> {
    private static final String TAG = "MachineExporter";
    public String exportFilePath;
    private Activity activity;
    private String displayName;
    private String onlyName; // null = export every computer

    public MachineExporter(Activity activity, String filePath) {
        this.activity = activity;
        this.exportFilePath = filePath;
    }

    public static void promptExport(final Activity activity) {
        promptExport(activity, null);
    }

    /** Exports one computer (onlyName) or all of them (null). The file name starts as the computer's name. */
    public static void promptExport(final Activity activity, final String onlyName) {

        final AlertDialog alertDialog;
        alertDialog = new com.deskpod.core.dialog.DpSheet.Builder(activity).create();
        alertDialog.setTitle(activity.getString(R.string.ExportFilename));

        LinearLayout mLayout = new LinearLayout(activity);
        mLayout.setPadding(20, 20, 20, 20);
        mLayout.setOrientation(LinearLayout.VERTICAL);

        final EditText exportNameView = new EditText(activity);
        exportNameView.setEnabled(true);
        exportNameView.setVisibility(View.VISIBLE);
        exportNameView.setSingleLine();
        if (onlyName != null) exportNameView.setText(onlyName.replaceAll("[^A-Za-z0-9._ -]", "_"));
        LinearLayout.LayoutParams imageNameViewParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mLayout.addView(exportNameView, imageNameViewParams);

        alertDialog.setView(mLayout);

        alertDialog.setButton(DialogInterface.BUTTON_POSITIVE, activity.getString(R.string.Export),
                (DialogInterface.OnClickListener) null);
        alertDialog.setButton(DialogInterface.BUTTON_NEGATIVE, activity.getString(R.string.ChangeDirectory),
                (DialogInterface.OnClickListener) null);

        alertDialog.show();

        Button positiveButton = alertDialog.getButton(AlertDialog.BUTTON_POSITIVE);
        positiveButton.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View view) {
                if (DeskPodSettingsManager.getExportDir(activity) == null) {
                    changeExportDir(activity);
                    return;
                }

                String exportFilename = exportNameView.getText().toString();
                if (exportFilename.trim().equals(""))
                    ToastUtils.toastShort(activity, activity.getString(R.string.ExportFilenameCannotBeEmpty));
                else {

                    if (!exportFilename.endsWith(".csv"))
                        exportFilename += ".csv";

                    exportMachines(activity, exportFilename, onlyName);
                    alertDialog.dismiss();
                }
            }
        });

        Button negativeButton = alertDialog.getButton(AlertDialog.BUTTON_NEGATIVE);
        negativeButton.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View view) {
                changeExportDir(activity);
            }
        });

    }

    public static void exportMachines(Activity activity, String filePath) {
        exportMachines(activity, filePath, null);
    }

    public static void exportMachines(Activity activity, String filePath, String onlyName) {
        MachineExporter exporter = new MachineExporter(activity, filePath);
        exporter.onlyName = onlyName;
        exporter.execute();
    }

    public static void changeExportDir(Activity activity) {
        ToastUtils.toastLong(activity, activity.getString(R.string.ChooseDirForVMExport));
        DeskPodFileManager.browse(activity, FileType.EXPORT_DIR, Config.OPEN_EXPORT_DIR_REQUEST_CODE);
    }

    public static String exportMachinesFile(Activity activity, String destDir, String destFile) {
        return exportMachinesFile(activity, destDir, destFile, null);
    }

    public static String exportMachinesFile(Activity activity, String destDir, String destFile, String onlyName) {
        String filePath = null;
        File destFileF = new File(destDir, destFile);

        try {
            String machinesToExport = MachineOpenHelper.getInstance().exportMachines(onlyName);
            FileUtils.saveFileContents(destFileF.getAbsolutePath(), machinesToExport);
            filePath = destFileF.getAbsolutePath();
        } catch (Exception ex) {
            ToastUtils.toastShort(activity, activity.getString(R.string.FailedToExportFile)
                    + ": " + destFileF.getAbsolutePath() + ", " + activity.getString(R.string.Error) + ":" + ex.getMessage());
        }
        return filePath;
    }

    private android.app.AlertDialog busy;

    @Override
    protected void onPreExecute() {
        busy = com.deskpod.core.dialog.DpSheet.progress(activity, onlyName != null ? "Exporting " + onlyName + "\u2026" : "Exporting computers\u2026");
    }

    @Override
    protected Void doInBackground(Void... arg0) {
        displayName = exportMachinesToFile(exportFilePath);
        return null;
    }

    @Override
    protected void onPostExecute(Void test) {
        if (busy != null && busy.isShowing() && !activity.isFinishing()) busy.dismiss();
        if (displayName != null)
            ToastUtils.toastLong(activity, activity.getString(R.string.MachinesExported) + ": " + displayName);
    }

    protected String exportMachinesToFile(String exportFileName) {

        String exportDir = DeskPodSettingsManager.getExportDir(activity);
        String displayName = null;
        if (exportDir.startsWith("content://")) {
            Uri exportDirUri = Uri.parse(exportDir);
            String machinesToExport = MachineOpenHelper.getInstance().exportMachines(onlyName);
            byte [] contents = machinesToExport.getBytes();
            Uri fileCreatedUri = FileUtils.exportFileContents(activity, exportDirUri, exportFileName, contents);
            displayName = FileUtils.getFullPathFromDocumentFilePath(fileCreatedUri.toString());
        } else {
            String filePath = exportMachinesFile(activity, exportDir, exportFileName, onlyName);
            displayName = filePath;
        }
        return displayName;
    }
}
