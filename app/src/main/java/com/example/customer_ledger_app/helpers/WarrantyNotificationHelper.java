package com.example.customer_ledger_app.helpers;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.example.customer_ledger_app.R;
import com.example.customer_ledger_app.models.Warranty;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Helper kiểm tra và gửi thông báo cho các bảo hành sắp hết hạn (trong vòng 7
 * ngày).
 * Gọi checkAndNotifyExpiringWarranties() sau khi đăng nhập hoặc khi mở app.
 */
public class WarrantyNotificationHelper {

    private static final String CHANNEL_ID = "warranty_channel";
    private static final String CHANNEL_NAME = "Nhắc bảo hành";
    private static final int EXPIRY_THRESHOLD_SECONDS = 7 * 24 * 3600; // 7 ngày

    public static void createNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription(context.getString(R.string.notification_warranty_expiring));
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    /**
     * Kiểm tra tất cả bảo hành của user và gửi thông báo nếu có bảo hành sắp hết /
     * đã hết hạn.
     */
    public static void checkAndNotifyExpiringWarranties(Context context, String userId) {
        createNotificationChannel(context);
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        long now = System.currentTimeMillis() / 1000L;

        db.collection("warranties")
                .whereEqualTo("user_id", userId)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    if (querySnapshot == null || querySnapshot.isEmpty())
                        return;
                    int notifId = 10000;
                    SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        Warranty warranty = doc.toObject(Warranty.class);
                        if (warranty == null)
                            continue;

                        long endDate = warranty.getEnd_date();
                        if (endDate <= 0)
                            continue;

                        long diff = endDate - now;

                        String productName = warranty.getProduct_name() != null
                                ? warranty.getProduct_name()
                                : context.getString(R.string.unnamed_product);
                        String endDateStr = sdf.format(new Date(endDate * 1000L));

                        String title = null;
                        String message = null;

                        if (diff < 0) {
                            // Đã hết hạn
                            title = context.getString(R.string.warranty_expired_alert);
                            message = productName + context.getString(R.string.warranty_expired_on) + endDateStr;
                        } else if (diff <= EXPIRY_THRESHOLD_SECONDS) {
                            // Sắp hết hạn
                            long daysLeft = diff / 86400;
                            title = context.getString(R.string.warranty_expiring_soon_alert);
                            message = productName + " " + context.getString(R.string.remaining_mid) + " " + daysLeft
                                    + " " + context.getString(R.string.warranty_days_left) + " " + endDateStr + ")";
                        }

                        if (title != null) {
                            sendNotification(context, notifId++, title, message);
                        }
                    }
                });
    }

    private static void sendNotification(Context context, int notifId, String title, String message) {
        try {
            NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true);

            NotificationManagerCompat.from(context).notify(notifId, builder.build());
        } catch (SecurityException ignored) {
            // Người dùng chưa cấp quyền POST_NOTIFICATIONS (Android 13+)
        }
    }
}
