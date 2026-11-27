# Практика — діалог «Tell us what you think»

Завдання: діалог «Tell us what you think» з рейтинг-баром (кастомна верстка). 1–3 зірки → діалог фідбеку
(«чи не хотіли б ви написати, що саме не так?»), 4–5 зірок → діалог з переходом у Google Play на улюблений
застосунок. Діалог з'являється після 3-го входу в програму.

| 3-й вхід — діалог | 1–3 зірки | Фідбек |
|:---:|:---:|:---:|
| ![Діалог](screenshots/02_rate_dialog.png) | ![2 зірки](screenshots/03_two_stars.png) | ![Фідбек](screenshots/04_feedback.png) |

| 2-й вхід | 4–5 зірок | Google Play |
|:---:|:---:|:---:|
| ![2-й вхід](screenshots/01_launch2.png) | ![5 зірок](screenshots/05_five_stars.png) | ![Google Play](screenshots/06_play_dialog.png) |

## Рішення

Код — [`MainActivity.java`](app/src/main/java/com/example/android_proj/MainActivity.java) (Java):

- **лічильник входів** у `SharedPreferences`; на 3-му вході (і далі, поки не оцінено) діалог показується сам,
  поворот екрана не рахується як новий вхід;
- **кастомна верстка** — [`dialog_rate.xml`](app/src/main/res/layout/dialog_rate.xml): `RatingBar`
  у кольорах теми, підпис під зірками («Жахливо 😞» … «Чудово 😍»), кнопка «Оцінити» активна після вибору;
  `AlertDialog.Builder().setView(...)` з прозорим вікном, щоб був видно власний фон;
- **1–3 зірки** → [`dialog_feedback.xml`](app/src/main/res/layout/dialog_feedback.xml) з полем для відгуку;
- **4–5 зірок** → [`dialog_play.xml`](app/src/main/res/layout/dialog_play.xml), кнопка відкриває
  `market://details?id=org.telegram.messenger` (якщо Google Play немає — сторінку в браузері);
- кнопки «Показати діалог зараз» і «Скинути лічильник» — для перевірки.

## Запуск

Android Studio → **Run** (Android 13 / API 33+), або `./gradlew installDebug` (JDK 21).
Щоб побачити автоматичний показ — закрити й відкрити застосунок 3 рази.
