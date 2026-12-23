package com.deskpod.core.dialog;

import android.content.Context;
import com.deskpod.emu.lib.R;
import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.Button;

/** Every popup is a bottom sheet. Shut down, reset and delete get a red button. */
public class DpSheet {
    public static AlertDialog progress(Context context, String message) {
        AlertDialog d = new Builder(context).setMessage(message)
                .setView(new android.widget.ProgressBar(context)).setCancelable(false).create();
        d.show();
        return d;
    }

    public static class Builder extends AlertDialog.Builder {
        private boolean danger;

        public Builder(Context context) {
            super(context, R.style.Dialog_DeskPod);
        }

        @Override
        public AlertDialog.Builder setTitle(int id) {
            danger = id == R.string.ShutdownVM || id == R.string.ResetVM;
            return super.setTitle(id);
        }

        @Override
        public AlertDialog.Builder setTitle(CharSequence title) {
            danger = title != null && title.toString().startsWith(getContext().getString(R.string.DeleteVM));
            return super.setTitle(title);
        }

        @Override
        public AlertDialog create() {
            final AlertDialog dialog = super.create();
            if (dialog.getWindow() != null) dialog.getWindow().setGravity(Gravity.BOTTOM);
            if (danger) {
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    @Override
                    public void run() {
                        Button go = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
                        if (go != null) go.setBackgroundResource(R.drawable.dp_btn_danger);
                    }
                });
            }
            return dialog;
        }
    }
}
