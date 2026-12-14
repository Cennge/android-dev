package com.example.messenger;

import com.google.firebase.database.Exclude;

/**
 * Одне повідомлення чату. Саме в такому вигляді воно лежить у Firebase:
 * messages/{push-ключ}/author, text, time.
 * Порожній конструктор і публічні поля потрібні Firebase для getValue(Message.class).
 */
public class Message {
    public String author;
    public String text;
    /** мілісекунди; при надсиланні ставить сервер (ServerValue.TIMESTAMP) */
    public long time;

    /** push-ключ вузла; у базу не пишеться, бо це і так назва вузла */
    @Exclude
    public String key;

    public Message() {
    }
}
