# Практика — колекція об'єктів у SharedPreferences

Завдання: зробити клас з 2–4 полями різних типів, створити колекцію на 10 об'єктів, записати їхній стан
у SharedPreferences. На актівіті дві кнопки: «Записати» і «Прочитати».

| Записано | Прочитано після перезапуску |
|:---:|:---:|
| ![Записано](screenshots/01_saved.png) | ![Прочитано](screenshots/02_loaded.png) |

## Рішення (Java)

- [`Cat.java`](app/src/main/java/com/example/android_proj/Cat.java) — клас з полями `String name`, `int age`,
  `float weight`, `boolean vaccinated`.
- [`CatStorage.java`](app/src/main/java/com/example/android_proj/CatStorage.java) — запис і читання. SharedPreferences
  не вміє зберігати об'єкти, тому кожне поле кожного кота має свій ключ: `cat_0_name`, `cat_0_age`…
  Окремо зберігається кількість котів `count`, щоб знати, скільки читати.
- [`MainActivity.java`](app/src/main/java/com/example/android_proj/MainActivity.java) — колекція з 10 котів і дві кнопки.

## Файл налаштувань

На пристрої: `/data/data/com.example.android_proj/shared_prefs/cats.xml`. Копія з емулятора — [`cats.xml`](cats.xml).
Порядок рядків довільний: SharedPreferences тримає дані в `HashMap`.

Подивитися в Android Studio: **View → Tool Windows → Device Explorer** →
`data/data/com.example.android_proj/shared_prefs` → подвійний клік на `cats.xml`.

## Запуск

Android Studio → **Run** (Android 13 / API 33+), або `./gradlew installDebug` (JDK 21).
