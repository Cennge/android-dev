# Практика — анімація на актівіті

Завдання: обрати якусь безкоштовну анімацію, поставити її на актівіті.

Анімація — безкоштовна «Rocket» з [LottieFiles](https://lottiefiles.com) (240 кадрів, 30 fps),
відтворюється бібліотекою [Lottie](https://github.com/airbnb/lottie-android) від Airbnb.

| Анімація | Інший кадр | Пауза, швидкість ×2 |
|:---:|:---:|:---:|
| ![Анімація](screenshots/01_animation.png) | ![Кадр](screenshots/02_frame.png) | ![Пауза](screenshots/03_paused.png) |

## Рішення

- файл анімації — [`res/raw/rocket.json`](app/src/main/res/raw/rocket.json);
- на екрані — `LottieAnimationView` з `lottie_rawRes`, `lottie_autoPlay`, `lottie_loop`
  ([`activity_main.xml`](app/src/main/res/layout/activity_main.xml));
- [`MainActivity.java`](app/src/main/java/com/example/android_proj/MainActivity.java) (Java):
  - кнопка **Пауза / Відтворити** — `pauseAnimation()` / `resumeAnimation()`;
  - кнопка **Швидкість** перемикає ×1 → ×2 → ×0.5 (`setSpeed`);
  - повзунок показує прогрес анімації (`addAnimatorUpdateListener`) і перемотує її вручну (`setProgress`).

## Запуск

Android Studio → **Run** (Android 13 / API 33+), або `./gradlew installDebug` (JDK 21).
