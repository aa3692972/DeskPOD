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
package com.deskpod.core.main;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.ScrollView;
import android.widget.TextView;

import com.deskpod.emu.lib.R;
import com.deskpod.core.dialog.DialogUtils;
import com.deskpod.core.files.FileUtils;
import com.deskpod.core.help.Help;
import com.deskpod.core.install.Installer;
import com.deskpod.core.machine.Machine;
import com.deskpod.core.machine.MachineAction;
import com.deskpod.core.network.NetworkUtils;
import com.deskpod.core.toast.ToastUtils;

import java.io.IOException;
import java.util.ArrayList;

public class DeskPodActivityCommon {
    private static final String TAG = "DeskPodActivityCommon";

    public static void promptStopVM(final Activity activity, final ViewListener viewListener) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                new com.deskpod.core.dialog.DpSheet.Builder(activity).setTitle(R.string.ShutdownVM)
                        .setMessage(R.string.ShutdownVMWarning)
                        .setPositiveButton(activity.getString(android.R.string.ok), new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface dialog, int which) {
                                viewListener.onAction(MachineAction.STOP_VM, null);
                            }
                        }).setNegativeButton(activity.getString(android.R.string.cancel), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                    }
                }).show();
            }
        });
    }

    public static void promptPausedErrorVM(final Activity activity, final String msg, final ViewListener viewListener) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {

                String message = msg != null ? msg : activity.getString(R.string.CouldNotPauseVMViewLogFileDetails);
                new com.deskpod.core.dialog.DpSheet.Builder(activity).setTitle(R.string.Error).setMessage(message)
                        .setPositiveButton(activity.getString(android.R.string.ok), new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface dialog, int which) {
                                Thread t = new Thread(new Runnable() {
                                    public void run() {
                                        viewListener.onAction(MachineAction.CONTINUE_VM, 0);
                                    }
                                });
                                t.start();
                            }
                        }).show();

            }
        });
    }

    public static void promptPause(final Activity activity, final ViewListener viewListener) {
        if (!DeskPodSettingsManager.getEnableQmp(activity)) {
            ToastUtils.toastShort(activity, activity.getString(R.string.EnableQMPForSavingVMState));
            return;
        }

        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {

                final AlertDialog alertDialog;
                alertDialog = new com.deskpod.core.dialog.DpSheet.Builder(activity).create();
                alertDialog.setTitle(activity.getString(R.string.PauseVM));
                TextView stateView = new TextView(activity);
                stateView.setText(R.string.pauseVMWarning);
                stateView.setPadding(20, 20, 20, 20);
                alertDialog.setView(stateView);

                alertDialog.setButton(DialogInterface.BUTTON_POSITIVE, activity.getString(R.string.Pause), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        viewListener.onAction(MachineAction.PAUSE_VM, null);
                    }
                });
                alertDialog.show();
            }
        });
    }

    public static void promptResetVM(final Activity activity, final ViewListener viewListener) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {

                new com.deskpod.core.dialog.DpSheet.Builder(activity).setTitle(R.string.ResetVM)
                        .setMessage(R.string.ResetVMWarning)
                        .setPositiveButton(activity.getString(android.R.string.yes), new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface dialog, int which) {
                                viewListener.onAction(MachineAction.RESET_VM, null);
                            }
                        }).setNegativeButton(activity.getString(android.R.string.no), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                    }
                }).show();

            }
        });
    }

    public static void promptPausedVM(final Activity activity, final ViewListener viewListener) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {

                new com.deskpod.core.dialog.DpSheet.Builder(activity).setCancelable(false).setTitle(R.string.Paused)
                        .setMessage(R.string.VMPausedPressOkToExit)
                        .setPositiveButton(R.string.Ok, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface dialog, int which) {
                                viewListener.onAction(MachineAction.STOP_VM, null);
                            }
                        }).show();

            }
        });
    }

    public static void promptVNCServer(final Context context, final String msg, final ViewListener viewListener) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                final AlertDialog alertDialog;
                alertDialog = new com.deskpod.core.dialog.DpSheet.Builder(context).create();
                alertDialog.setTitle(context.getString(R.string.vncServer));

                alertDialog.setMessage(context.getString(R.string.vncServer) + ": "
                        + NetworkUtils.getVNCAddress(context)
                        + ":" + Config.defaultVNCPort + "\n"
                        + "\n" + msg);

                alertDialog.setButton(DialogInterface.BUTTON_POSITIVE, context.getString(android.R.string.ok),
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface dialog, int which) {
                                viewListener.onAction(MachineAction.START_VM, null);
                            }
                        });
                alertDialog.setButton(DialogInterface.BUTTON_NEGATIVE, context.getString(R.string.Cancel),
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface dialog, int which) {
                                alertDialog.dismiss();
                            }
                        });

                alertDialog.show();
            }
        });
    }

    public static void promptMachinesImported(final Activity activity, final ArrayList<Machine> machines) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {

                DialogUtils.UIAlert(activity, activity.getString(R.string.importMachines),
                        activity.getString(R.string.machinesImported)
                                + ": " + machines.size() + "\n" + activity.getString(R.string.reassignDiskFilesInstructions),
                        16, false,
                        activity.getString(android.R.string.ok), new DialogInterface.OnClickListener() {

                            @Override
                            public void onClick(DialogInterface dialogInterface, int i) {
                            }
                        }, null, null, null, null);

            }
        });
    }

    public static void promptLicense(final Activity activity, final String title, final String body) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                final android.app.Dialog screen = new android.app.Dialog(activity, com.deskpod.emu.lib.R.style.Theme_DeskPod);
                screen.setContentView(com.deskpod.emu.lib.R.layout.dp_license);
                ((TextView) screen.findViewById(com.deskpod.emu.lib.R.id.dp_license_title)).setText(title);
                ((TextView) screen.findViewById(com.deskpod.emu.lib.R.id.dp_license_body)).setText(body);
                screen.findViewById(com.deskpod.emu.lib.R.id.dp_license_accept).setOnClickListener(new android.view.View.OnClickListener() {
                    @Override
                    public void onClick(android.view.View v) {
                        if (DeskPodSettingsManager.isFirstLaunch(activity)) {
                            Installer.installFiles(activity, true);
                            Help.showHelp(activity);
                            showChangelog(activity);
                        }
                        DeskPodSettingsManager.setFirstLaunch(activity);
                        screen.dismiss();
                    }
                });
                screen.setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override
                    public void onCancel(DialogInterface dialog) {
                        if (DeskPodSettingsManager.isFirstLaunch(activity)) {
                            if (activity.getParent() != null) {
                                activity.getParent().finish();
                            } else {
                                activity.finish();
                            }
                        }
                    }
                });
                screen.show();
            }
        });
    }

    public static void tapNotSupported(final Activity activity, final String userid) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {

                DialogUtils.UIAlert(activity, activity.getString(R.string.tapUserId) + ": " + userid,
                        activity.getString(R.string.tapNotSupportInstructions));

            }
        });
    }

    public static void promptTap(final Activity activity, final String userid) {

        final DialogInterface.OnClickListener okListener = new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int which) {

            }
        };

        final DialogInterface.OnClickListener helpListener =
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        goToURL(activity, Config.faqLink);
                    }
                };

        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                DialogUtils.UIAlert(activity,
                        activity.getString(R.string.TapDeviceFound),
                        activity.getString(R.string.tunDeviceWarning) + ": " + userid + "\n",
                        16, false, activity.getString(android.R.string.ok), okListener,
                        null, null, activity.getString(R.string.TAPHelp), helpListener);
            }
        });
    }

    public static void goToURL(Context context, String url) {
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setData(Uri.parse(url));
        context.startActivity(i);
    }

    public static void onNetworkUser(final Activity activity) {
        final DialogInterface.OnClickListener okListener = new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int which) {

            }
        };

        final DialogInterface.OnClickListener helpListener =
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        DeskPodActivityCommon.goToURL(activity, Config.faqLink);
                    }
                };

        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                DialogUtils.UIAlert(activity,
                        activity.getString(R.string.network),
                        activity.getString(R.string.externalNetworkWarning),
                        16, false, activity.getString(android.R.string.ok), okListener,
                        null, null, activity.getString(R.string.faq), helpListener);
            }
        });
    }


    public static void showChangelog(Activity activity) {
        try {
            AlertDialog alertDialog;
            alertDialog = new com.deskpod.core.dialog.DpSheet.Builder(activity).create();
            alertDialog.setTitle(activity.getString(R.string.CHANGELOG));
            alertDialog.setCanceledOnTouchOutside(false);
            TextView textView = new TextView(activity);
            textView.setPadding(20, 20, 20, 20);
            textView.setText(FileUtils.LoadFile(activity, "CHANGELOG", false));
            textView.setBackgroundColor(Color.WHITE);
            textView.setTextColor(Color.BLACK);
            ScrollView view = new ScrollView(activity);
            view.addView(textView);
            alertDialog.setView(view);
            alertDialog.setButton(AlertDialog.BUTTON_POSITIVE, activity.getString(android.R.string.ok),
                    (DialogInterface.OnClickListener) null);
            alertDialog.show();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
