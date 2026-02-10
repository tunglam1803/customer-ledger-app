package com.example.customer_ledger_app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

/**
 * Small helper to show Toasts using the Application context and ensuring execution on main thread.
 * Avoids context/window-related binder callbacks that can cause DeadObjectException when the
 * activity lifecycle changes or the app process is in a transient state.
 */
public class ToastUtils {

    public static void showShort(Context context, String message) {
        if (context == null) return; // fragment may be detached; don't crash
        final Context appCtx = context.getApplicationContext();
        if (appCtx == null) return;
        new Handler(Looper.getMainLooper()).post(() ->
            Toast.makeText(appCtx, message, Toast.LENGTH_SHORT).show()
        );
    }

    public static void showLong(Context context, String message) {
        if (context == null) return;
        final Context appCtx = context.getApplicationContext();
        if (appCtx == null) return;
        new Handler(Looper.getMainLooper()).post(() ->
            Toast.makeText(appCtx, message, Toast.LENGTH_LONG).show()
        );
    }
}
