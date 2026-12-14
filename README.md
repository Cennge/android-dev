# Практика — месенджер на Firebase Realtime Database

Завдання: зібрати приклад месенджера, який відправляє повідомлення в БД Firebase;
зробити зовнішній вигляд кращим, мають бути видні повідомлення.

<img src="screenshots/01_chat.png" width="360" alt="Чат">

## Що вміє (Java)

- Повідомлення пишуться у вузол `messages` Realtime Database: `push()` дає унікальний ключ,
  а час ставить сервер (`ServerValue.TIMESTAMP`).
  Кожне повідомлення — [`Message`](app/src/main/java/com/example/messenger/Message.java): `author`, `text`, `time`.
- `ChildEventListener` спершу віддає наявні повідомлення, потім кожне нове одразу, як воно зʼявиться в базі.
  Якщо відкрити чат на двох пристроях, повідомлення приходять без оновлення.
- У шапці — статус зʼєднання (службовий вузол `.info/connected`) і кількість повідомлень.
- Свої повідомлення — помаранчеві праворуч, чужі — ліворуч з аватаром-літерою та імʼям; у кожного автора свій колір.
  Кілька повідомлень поспіль від одного автора складаються в групу.
- Швидкі відповіді-чіпи над полем вводу; імʼя в чаті зберігається в SharedPreferences, змінюється кнопкою в шапці.

Код: [`MainActivity`](app/src/main/java/com/example/messenger/MainActivity.java),
[`MessageAdapter`](app/src/main/java/com/example/messenger/MessageAdapter.java).

## Запуск

1. У консолі Firebase створити **Realtime Database** (режим *test mode*).
2. Додати Android-застосунок з package name `com.example.messenger`, завантажити `google-services.json`
   і покласти його в папку `app/`. Файл не публікується в репозиторії (є в `.gitignore`).
3. `./gradlew installDebug` (JDK 21, Android 13 / API 33+).
