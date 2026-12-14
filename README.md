# Практика — ContentProvider між двома застосунками

Завдання: перший застосунок — з контент-провайдером, другий отримує його дані через `ContentResolver`.
На одному скріні видно, які дані надавались, на другому — як їх отримали.

| «Провайдер»: які дані надає | «Резолвер»: що отримав |
|:---:|:---:|
| ![Провайдер](screenshots/01_provider.png) | ![Резолвер](screenshots/02_resolver.png) |

## Рішення (Java)

Один проєкт, два модулі — два окремі застосунки:

| Модуль | Що робить |
|---|---|
| [`provider`](provider/src/main/java/com/example/provider) | SQLite-база студентів ([`StudentDbHelper`](provider/src/main/java/com/example/provider/StudentDbHelper.java)) і [`StudentContentProvider`](provider/src/main/java/com/example/provider/StudentContentProvider.java), що віддає її назовні |
| [`resolver`](resolver/src/main/java/com/example/resolver/MainActivity.java) | `getContentResolver().query(...)` за адресою `content://com.example.provider.students/students`, показує результат у `ListView` через `SimpleCursorAdapter` |

- `UriMatcher` розрізняє `…/students` (усі студенти) і `…/students/3` (один студент за `_id`).
- Провайдер оголошено в маніфесті з `exported="true"`, тож його можуть читати інші застосунки.
  Система сама запускає процес «Провайдера», навіть якщо він закритий.
- У маніфесті «Резолвера» є `<queries><provider android:authorities="…"/></queries>`: з Android 11 інакше чужий провайдер не видно.

Перевірити з консолі: `adb shell content query --uri content://com.example.provider.students/students/3`

## Запуск

Встановити обидва застосунки (`./gradlew installDebug`, JDK 21, Android 13 / API 33+) і відкрити «Резолвер».
