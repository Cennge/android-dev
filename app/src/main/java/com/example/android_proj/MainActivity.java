package com.example.android_proj;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private static final String PREFS = "rate_prefs";
    private static final String KEY_LAUNCHES = "launches";
    private static final String KEY_RATED = "rated";
    /** Діалог з'являється після 3-го входу. */
    private static final int LAUNCHES_BEFORE_DIALOG = 3;
    /** Улюблений застосунок, на який ведемо в Google Play. */
    private static final String FAVORITE_APP = "org.telegram.messenger";

    private SharedPreferences prefs;
    private TextView launchCount;
    private TextView hint;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        launchCount = findViewById(R.id.launchCount);
        hint = findViewById(R.id.hint);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        // рахуємо входи (поворот екрана — не новий вхід)
        int launches = prefs.getInt(KEY_LAUNCHES, 0);
        if (savedInstanceState == null) {
            launches++;
            prefs.edit().putInt(KEY_LAUNCHES, launches).apply();
        }
        updateInfo();

        boolean rated = prefs.getBoolean(KEY_RATED, false);
        if (savedInstanceState == null && launches >= LAUNCHES_BEFORE_DIALOG && !rated) {
            showRateDialog();
        }

        findViewById(R.id.btnShow).setOnClickListener(v -> showRateDialog());
        findViewById(R.id.btnReset).setOnClickListener(v -> {
            prefs.edit().clear().apply();
            updateInfo();
            Toast.makeText(this, R.string.reset_done, Toast.LENGTH_SHORT).show();
        });
    }

    private void updateInfo() {
        int launches = prefs.getInt(KEY_LAUNCHES, 0);
        launchCount.setText(getString(R.string.launch_count, launches));
        if (prefs.getBoolean(KEY_RATED, false)) {
            hint.setText(R.string.hint_rated);
        } else if (launches >= LAUNCHES_BEFORE_DIALOG) {
            hint.setText(R.string.hint_shown);
        } else {
            hint.setText(getString(R.string.hint_wait, LAUNCHES_BEFORE_DIALOG - launches));
        }
    }

    /** AlertDialog з власною версткою; стандартний фон прибираємо, щоб було видно наш bg_dialog. */
    private AlertDialog createDialog(View view) {
        AlertDialog dialog = new AlertDialog.Builder(this).setView(view).create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        return dialog;
    }

    /** «Tell us what you think» — діалог з рейтинг-баром. */
    private void showRateDialog() {
        View view = getLayoutInflater().inflate(R.layout.dialog_rate, null);
        RatingBar ratingBar = view.findViewById(R.id.ratingBar);
        TextView ratingLabel = view.findViewById(R.id.ratingLabel);
        TextView btnRate = view.findViewById(R.id.btnRate);
        String[] labels = getResources().getStringArray(R.array.rating_labels);

        AlertDialog dialog = createDialog(view);

        ratingLabel.setText(labels[0]);
        setEnabled(btnRate, false); // поки не вибрано жодної зірки

        ratingBar.setOnRatingBarChangeListener((bar, rating, fromUser) -> {
            int stars = (int) rating;
            ratingLabel.setText(labels[stars]);
            setEnabled(btnRate, stars > 0);
        });

        view.findViewById(R.id.btnLater).setOnClickListener(v -> dialog.dismiss());
        btnRate.setOnClickListener(v -> {
            int stars = (int) ratingBar.getRating();
            prefs.edit().putBoolean(KEY_RATED, true).apply();
            updateInfo();
            dialog.dismiss();
            if (stars <= 3) {
                showFeedbackDialog(stars);   // 1–3 зірки → фідбек
            } else {
                showPlayDialog(stars);       // 4–5 зірок → Google Play
            }
        });

        dialog.show();
    }

    /** 1–3 зірки: «Чи не хотіли б ви написати, що саме не так?». */
    private void showFeedbackDialog(int stars) {
        View view = getLayoutInflater().inflate(R.layout.dialog_feedback, null);
        ((TextView) view.findViewById(R.id.stars)).setText(starsText(stars));
        EditText feedback = view.findViewById(R.id.feedback);
        AlertDialog dialog = createDialog(view);

        view.findViewById(R.id.btnCancel).setOnClickListener(v -> dialog.dismiss());
        view.findViewById(R.id.btnSend).setOnClickListener(v -> {
            if (feedback.getText().toString().trim().isEmpty()) {
                feedback.setError(getString(R.string.feedback_empty));
                return;
            }
            dialog.dismiss();
            Toast.makeText(this, R.string.feedback_thanks, Toast.LENGTH_LONG).show();
        });

        dialog.show();
    }

    /** 4–5 зірок: пропонуємо перейти в Google Play на улюблений застосунок. */
    private void showPlayDialog(int stars) {
        View view = getLayoutInflater().inflate(R.layout.dialog_play, null);
        ((TextView) view.findViewById(R.id.stars)).setText(starsText(stars));
        AlertDialog dialog = createDialog(view);

        view.findViewById(R.id.btnLater).setOnClickListener(v -> dialog.dismiss());
        view.findViewById(R.id.btnPlay).setOnClickListener(v -> {
            dialog.dismiss();
            openPlayStore();
        });

        dialog.show();
    }

    private void openPlayStore() {
        try {
            // застосунок Google Play
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + FAVORITE_APP)));
        } catch (ActivityNotFoundException e) {
            // якщо Google Play немає — відкриваємо сторінку в браузері
            startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=" + FAVORITE_APP)));
        }
    }

    private static String starsText(int stars) {
        return "★".repeat(stars) + "☆".repeat(5 - stars);
    }

    private static void setEnabled(View button, boolean enabled) {
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : 0.4f);
    }
}
