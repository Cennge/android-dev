package com.example.android_proj;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.List;

public class MainActivity extends AppCompatActivity {

    /** Колекція, яку записуємо. */
    private final List<Cat> cats = List.of(
            new Cat("Мурчик", 3, 4.2f, true),
            new Cat("Сніжок", 1, 2.8f, false),
            new Cat("Барсик", 7, 5.6f, true),
            new Cat("Рудик", 2, 3.9f, true),
            new Cat("Багіра", 5, 4.7f, true),
            new Cat("Том", 4, 5.1f, false),
            new Cat("Пушинка", 6, 3.4f, true),
            new Cat("Вуглик", 2, 4.0f, false),
            new Cat("Симба", 8, 6.3f, true),
            new Cat("Кекс", 1, 2.5f, false));

    private CatStorage storage;
    private TextView textResult;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        storage = new CatStorage(this);
        textResult = findViewById(R.id.textResult);

        findViewById(R.id.btnSave).setOnClickListener(v -> {
            storage.save(cats);
            textResult.setText(getString(R.string.saved, cats.size()));
        });
        findViewById(R.id.btnLoad).setOnClickListener(v -> showCats(storage.load()));
    }

    private void showCats(List<Cat> loaded) {
        if (loaded.isEmpty()) {
            textResult.setText(R.string.empty);
            return;
        }
        StringBuilder text = new StringBuilder(getString(R.string.loaded, loaded.size())).append("\n");
        for (int i = 0; i < loaded.size(); i++) {
            Cat cat = loaded.get(i);
            text.append("\n").append(getString(R.string.cat_row,
                    i + 1, cat.getName(), cat.getAge(), cat.getWeight(),
                    getString(cat.isVaccinated() ? R.string.vaccinated : R.string.not_vaccinated)));
        }
        textResult.setText(text);
    }
}
