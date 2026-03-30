package com.example.customer_ledger_app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

public class ToastUtils {

    public static void showShort(Context context, String message) {
        if (context == null)
            return;
        final Context appCtx = context.getApplicationContext();
        if (appCtx == null)
            return;
        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(appCtx, message, Toast.LENGTH_SHORT).show());
    }

    public static void showLong(Context context, String message) {
        if (context == null)
            return;
        final Context appCtx = context.getApplicationContext();
        if (appCtx == null)
            return;
        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(appCtx, message, Toast.LENGTH_LONG).show());
    }
}
