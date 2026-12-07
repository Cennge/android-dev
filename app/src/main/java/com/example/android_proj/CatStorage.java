package com.example.android_proj;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * Зберігає колекцію котів у SharedPreferences.
 * Файл: /data/data/com.example.android_proj/shared_prefs/cats.xml
 * SharedPreferences не вміє зберігати об'єкти, тому кожне поле кожного кота — окремий ключ:
 * cat_0_name, cat_0_age, cat_0_weight, cat_0_vaccinated, cat_1_name...
 */
public class CatStorage {

    private static final String FILE_NAME = "cats";
    private static final String KEY_COUNT = "count";

    private final SharedPreferences prefs;

    public CatStorage(Context context) {
        prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE);
    }

    public void save(List<Cat> cats) {
        SharedPreferences.Editor editor = prefs.edit();
        editor.clear(); // прибираємо попередній запис, щоб не лишилося зайвих котів
        editor.putInt(KEY_COUNT, cats.size());
        for (int i = 0; i < cats.size(); i++) {
            Cat cat = cats.get(i);
            String key = "cat_" + i + "_";
            editor.putString(key + "name", cat.getName());
            editor.putInt(key + "age", cat.getAge());
            editor.putFloat(key + "weight", cat.getWeight());
            editor.putBoolean(key + "vaccinated", cat.isVaccinated());
        }
        editor.apply();
    }

    /** Повертає збережених котів або порожній список, якщо ще нічого не записували. */
    public List<Cat> load() {
        List<Cat> cats = new ArrayList<>();
        int count = prefs.getInt(KEY_COUNT, 0);
        for (int i = 0; i < count; i++) {
            String key = "cat_" + i + "_";
            cats.add(new Cat(
                    prefs.getString(key + "name", ""),
                    prefs.getInt(key + "age", 0),
                    prefs.getFloat(key + "weight", 0f),
                    prefs.getBoolean(key + "vaccinated", false)));
        }
        return cats;
    }
}
