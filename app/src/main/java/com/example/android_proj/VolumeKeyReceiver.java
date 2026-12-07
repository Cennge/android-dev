package com.example.android_proj;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;

/**
 * Відстежує апаратні кнопки гучності.
 * Коли гучність змінюється, система надсилає broadcast VOLUME_CHANGED_ACTION
 * з новим і попереднім значенням: стало більше — натиснули «+», стало менше — «−».
 */
public class VolumeKeyReceiver extends BroadcastReceiver {

    public interface Listener {
        void onVolumeUp();

        void onVolumeDown();
    }

    // ці рядки є в AudioManager, але приховані від розробників (@hide)
    private static final String ACTION = "android.media.VOLUME_CHANGED_ACTION";
    private static final String EXTRA_STREAM = "android.media.EXTRA_VOLUME_STREAM_TYPE";
    private static final String EXTRA_VALUE = "android.media.EXTRA_VOLUME_STREAM_VALUE";
    private static final String EXTRA_PREVIOUS = "android.media.EXTRA_PREV_VOLUME_STREAM_VALUE";

    private static final int STREAM = AudioManager.STREAM_MUSIC;

    private final Listener listener;
    private AudioManager audio;
    private int userVolume;   // гучність, яка була до запуску
    private int middleVolume; // сюди повертаємо гучність після кожного натискання

    public VolumeKeyReceiver(Listener listener) {
        this.listener = listener;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent.getIntExtra(EXTRA_STREAM, -1) != STREAM) {
            return;
        }
        int value = intent.getIntExtra(EXTRA_VALUE, middleVolume);
        int previous = intent.getIntExtra(EXTRA_PREVIOUS, value);

        // це ми самі повернули гучність на середину, а не користувач натиснув кнопку
        if (value == middleVolume || value == previous) {
            return;
        }

        if (value > previous) {
            listener.onVolumeUp();
        } else {
            listener.onVolumeDown();
        }

        // на максимумі чи мінімумі гучність не змінюється і broadcast не приходить,
        // тому не даємо їй дійти до краю
        audio.setStreamVolume(STREAM, middleVolume, 0);
    }

    /** Змінює гучність на один крок без системної панелі; у відповідь прийде broadcast. */
    public void changeVolume(int direction) {
        audio.adjustStreamVolume(STREAM, direction, 0);
    }

    /** Починає слухати кнопки (викликати в onStart). */
    public void start(Context context) {
        audio = context.getSystemService(AudioManager.class);
        userVolume = audio.getStreamVolume(STREAM);
        middleVolume = (audio.getStreamMinVolume(STREAM) + audio.getStreamMaxVolume(STREAM)) / 2;
        audio.setStreamVolume(STREAM, middleVolume, 0);
        context.registerReceiver(this, new IntentFilter(ACTION), Context.RECEIVER_NOT_EXPORTED);
    }

    /** Перестає слухати і повертає гучність, яка була до запуску (викликати в onStop). */
    public void stop(Context context) {
        context.unregisterReceiver(this);
        audio.setStreamVolume(STREAM, userVolume, 0);
    }
}
