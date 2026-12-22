package com.deskpod.core.toast;

import android.content.Context;
import com.deskpod.emu.lib.R;
import android.view.LayoutInflater;
import android.widget.TextView;
import android.widget.Toast;

/** Message bar used in place of the system toast. */
public class DpToast {
    public static Toast make(Context context, CharSequence text, int length) {
        TextView view = (TextView) LayoutInflater.from(context).inflate(R.layout.dp_toast, null);
        view.setText(text);
        Toast toast = new Toast(context.getApplicationContext());
        toast.setView(view);
        toast.setDuration(length);
        return toast;
    }

    public static Toast make(Context context, int id, int length) {
        return make(context, context.getText(id), length);
    }
}
