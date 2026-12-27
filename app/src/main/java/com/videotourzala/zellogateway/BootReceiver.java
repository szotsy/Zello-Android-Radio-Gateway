package com.videotourzala.zellogateway;

import android.app.BroadcastReceiver;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

/**
 * Schedules a user-visible recovery entry point after device boot.
 *
 * Android 14+ restricts starting microphone foreground services from BOOT_COMPLETED.
 * The receiver therefore never starts the radio service or launches an Activity directly.
 */
public final class BootReceiver extends android.content.BroadcastReceiver {
    private static final String CHANNEL_ID = "orfeusz_boot_recovery";
    private static final int NOTIFICATION_ID = 1903;
    private static final String ACTION_BOOT_RECOVERY =
            "com.videotourzala.zellogateway.BOOT_RECOVERY";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;

        SharedPreferences prefs = context.getSharedPreferences("orfeusz_gateway", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("auto_start_on_boot", true)) return;

        // Keep the recovery request until MainActivity consumes it. This also
        // covers devices where Android 13+ notification permission is disabled.
        prefs.edit().putBoolean("boot_recovery_pending", true).apply();

        if (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Orfeusz Gateway helyreállítás",
                    NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("Értesítés az Android újraindítása utáni Gateway-helyreállításhoz.");
            channel.setSound(null, null);
            channel.enableVibration(false);
            manager.createNotificationChannel(channel);
        }

        Intent openApp = new Intent(context, MainActivity.class);
        openApp.setAction(ACTION_BOOT_RECOVERY);
        openApp.putExtra("boot_recovery", true);
        openApp.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) pendingFlags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent contentIntent = PendingIntent.getActivity(
                context, 1903, openApp, pendingFlags);

        String language = prefs.getString("ui_language", "");
        if (language == null || language.isEmpty()) {
            language = java.util.Locale.getDefault().getLanguage();
        }
        String title;
        String message;
        if ("en".equals(language)) {
            title = "Orfeusz Gateway is ready to recover";
            message = "Tap to reconnect the radio adapter after the device restart.";
        } else if ("de".equals(language)) {
            title = "Orfeusz Gateway kann wiederhergestellt werden";
            message = "Tippen, um den Funkadapter nach dem Neustart erneut zu verbinden.";
        } else if ("ru".equals(language)) {
            title = "Orfeusz Gateway: восстановление";
            message = "Нажмите, чтобы восстановить подключение радиоадаптера после перезапуска.";
        } else {
            title = "Orfeusz Gateway – helyreállítás";
            message = "Érintsd meg az USB/BLE rádióadapter újracsatlakoztatásához.";
        }

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);
        Notification notification = builder
                .setSmallIcon(R.drawable.ic_stat_walkie_talkie)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(new Notification.BigTextStyle().bigText(message))
                .setContentIntent(contentIntent)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setAutoCancel(true)
                .setOngoing(false)
                .setPriority(Notification.PRIORITY_DEFAULT)
                .build();
        manager.notify(NOTIFICATION_ID, notification);
    }
}
