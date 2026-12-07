package com.example.android_proj;

import android.media.AudioManager;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity implements VolumeKeyReceiver.Listener {

    private static final int STEP_DP = 48;

    private final VolumeKeyReceiver receiver = new VolumeKeyReceiver(this);

    private View platform;
    private View hero;
    private float targetX; // куди йде персонаж; рахуємо від неї, щоб швидкі натискання не губилися

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        platform = findViewById(R.id.platform);
        hero = findViewById(R.id.hero);
    }

    @Override
    protected void onStart() {
        super.onStart();
        receiver.start(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        receiver.stop(this);
    }

    /**
     * Змінюємо гучність самі, без системної панелі. Якщо віддати кнопку системі, то перше натискання
     * лише показує панель гучності, broadcast не приходить, і крок губиться.
     */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            receiver.changeVolume(AudioManager.ADJUST_RAISE);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            receiver.changeVolume(AudioManager.ADJUST_LOWER);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    /** «+» — крок ліворуч. */
    @Override
    public void onVolumeUp() {
        move(-1);
    }

    /** «−» — крок праворуч. */
    @Override
    public void onVolumeDown() {
        move(1);
    }

    private void move(int direction) {
        float step = STEP_DP * getResources().getDisplayMetrics().density;
        float maxX = platform.getWidth() - hero.getWidth(); // далі — край платформи
        targetX = Math.max(0, Math.min(maxX, targetX + direction * step));

        hero.setScaleX(direction); // персонаж дивиться туди, куди йде
        hero.animate().translationX(targetX).setDuration(180);
    }
}
