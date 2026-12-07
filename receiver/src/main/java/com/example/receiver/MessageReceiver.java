package com.example.receiver;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Перехоплює повідомлення з айді MESSAGE_42, навіть коли застосунок закритий. */
public class MessageReceiver extends BroadcastReceiver {

    static final String MESSAGE_ID = "com.example.broadcast.MESSAGE_42";
    static final String EXTRA_TEXT = "text";

    static final String PREFS = "messages";
    static final String KEY_COUNT = "count";
    static final String KEY_LAST = "last";

    private static final String CHANNEL_ID = "messages";

    @Override
    public void onReceive(Context context, Intent intent) {
        // ресівер відкритий для інших застосунків, тому айді перевіряємо ще й тут
        if (!MESSAGE_ID.equals(intent.getAction())) {
            return;
        }

        String text = intent.getStringExtra(EXTRA_TEXT);
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        String state = context.getString(
                MainActivity.isOpen ? R.string.state_open : R.string.state_closed);
        Log.d("MessageReceiver", "Перехоплено " + intent.getAction() + ": " + text + " (" + state + ")");

        // зберігаємо, щоб показати на екрані, коли застосунок відкриють
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        prefs.edit()
                .putInt(KEY_COUNT, prefs.getInt(KEY_COUNT, 0) + 1)
                .putString(KEY_LAST, text + "\n\n" + time + " · " + state)
                .apply();

        showNotification(context, text, state);
    }

    private void showNotification(Context context, String text, String state) {
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        NotificationManager manager = context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(
                CHANNEL_ID, context.getString(R.string.channel_name), NotificationManager.IMPORTANCE_HIGH));

        PendingIntent openApp = PendingIntent.getActivity(
                context, 0, new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);

        Notification notification = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.notification_title))
                .setContentText(text)
                .setSubText(state)
                .setColor(context.getColor(R.color.cennge_secondary))
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .build();
        manager.notify(1, notification);
    }
}
