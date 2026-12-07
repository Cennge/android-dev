package com.example.sender;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class MainActivity extends AppCompatActivity {

    /** Айді повідомлення. Такий самий рядок стоїть в intent-filter ресівера. */
    private static final String MESSAGE_ID = "com.example.broadcast.MESSAGE_42";

    /** Інший айді: ресівер на нього не підписаний і має його пропустити. */
    private static final String OTHER_ID = "com.example.broadcast.MESSAGE_99";

    private static final String RECEIVER_PACKAGE = "com.example.receiver";
    private static final String EXTRA_TEXT = "text";

    private EditText editText;
    private TextView textStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        editText = findViewById(R.id.editText);
        textStatus = findViewById(R.id.textStatus);

        findViewById(R.id.btnSend).setOnClickListener(v -> send(MESSAGE_ID));
        findViewById(R.id.btnSendOther).setOnClickListener(v -> send(OTHER_ID));
    }

    /** Надсилає широкомовне повідомлення з указаним айді. */
    private void send(String id) {
        Intent intent = new Intent(id);
        intent.putExtra(EXTRA_TEXT, editText.getText().toString());

        // з Android 8 ресівер з маніфесту не отримує неявні broadcast, тому вказуємо пакет
        intent.setPackage(RECEIVER_PACKAGE);
        // доставити, навіть якщо застосунок зупинено («Force stop») або ще жодного разу не відкривали
        intent.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);

        sendBroadcast(intent);

        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        textStatus.setText(getString(R.string.sent, time, id));
    }
}
