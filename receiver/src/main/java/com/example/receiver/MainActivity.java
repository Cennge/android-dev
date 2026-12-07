package com.example.receiver;

import android.Manifest;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

/** Показує останнє перехоплене повідомлення. Саме перехоплення — у {@link MessageReceiver}. */
public class MainActivity extends AppCompatActivity {

    /** Чи видно екран зараз. У щойно запущеному системою процесі — false. */
    static boolean isOpen = false;

    private SharedPreferences prefs;
    private TextView textCount;
    private TextView textLast;

    // поле, а не локальна змінна: SharedPreferences тримає слухача слабким посиланням
    private final SharedPreferences.OnSharedPreferenceChangeListener listener =
            (p, key) -> showMessages();

    // без дозволу сповіщення не з'явиться, але повідомлення все одно збережеться
    private final ActivityResultLauncher<String> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences(MessageReceiver.PREFS, MODE_PRIVATE);
        textCount = findViewById(R.id.textCount);
        textLast = findViewById(R.id.textLast);

        if (savedInstanceState == null) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        isOpen = true;
        prefs.registerOnSharedPreferenceChangeListener(listener);
        showMessages();
    }

    @Override
    protected void onStop() {
        super.onStop();
        isOpen = false;
        prefs.unregisterOnSharedPreferenceChangeListener(listener);
    }

    private void showMessages() {
        textCount.setText(String.valueOf(prefs.getInt(MessageReceiver.KEY_COUNT, 0)));
        textLast.setText(prefs.getString(MessageReceiver.KEY_LAST, getString(R.string.empty)));
    }
}
