package com.example.android_proj;

import android.os.Bundle;
import android.widget.Button;
import android.widget.SeekBar;

import androidx.appcompat.app.AppCompatActivity;

import com.airbnb.lottie.LottieAnimationView;

/**
 * Безкоштовна Lottie-анімація (LottieFiles) на актівіті.
 * Файл анімації лежить у res/raw/rocket.json, відтворюється бібліотекою Lottie від Airbnb.
 */
public class MainActivity extends AppCompatActivity {

    private static final float[] SPEEDS = {1f, 2f, 0.5f};

    private LottieAnimationView animation;
    private Button btnPlay, btnSpeed;
    private int speedIndex = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        animation = findViewById(R.id.animation);
        btnPlay = findViewById(R.id.btnPlay);
        btnSpeed = findViewById(R.id.btnSpeed);
        SeekBar progress = findViewById(R.id.progress);

        // пауза / відтворення
        btnPlay.setOnClickListener(v -> {
            if (animation.isAnimating()) {
                animation.pauseAnimation();
            } else {
                animation.resumeAnimation();
            }
            updatePlayButton();
        });

        // швидкість ×1 → ×2 → ×0.5
        updateSpeedButton();
        btnSpeed.setOnClickListener(v -> {
            speedIndex = (speedIndex + 1) % SPEEDS.length;
            animation.setSpeed(SPEEDS[speedIndex]);
            updateSpeedButton();
        });

        // повзунок показує поточний прогрес анімації
        animation.addAnimatorUpdateListener(a ->
                progress.setProgress(Math.round(animation.getProgress() * progress.getMax())));

        // ... і дозволяє перемотати її вручну
        progress.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int value, boolean fromUser) {
                if (fromUser) {
                    animation.setProgress(value / (float) seekBar.getMax());
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                animation.pauseAnimation();
                updatePlayButton();
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
    }

    private void updatePlayButton() {
        btnPlay.setText(animation.isAnimating() ? R.string.pause : R.string.play);
    }

    private void updateSpeedButton() {
        float s = SPEEDS[speedIndex];
        String label = s == (int) s ? String.valueOf((int) s) : String.valueOf(s);
        btnSpeed.setText(getString(R.string.speed, label));
    }
}
