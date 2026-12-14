package com.example.provider;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/** База даних застосунку: таблиця students, при створенні заповнюється студентами. */
public class StudentDbHelper extends SQLiteOpenHelper {

    public static final String TABLE = "students";
    public static final String COL_ID = "_id"; // саме "_id" потрібне для CursorAdapter
    public static final String COL_FIRST_NAME = "firstName";
    public static final String COL_LAST_NAME = "lastName";
    public static final String COL_GROUP = "groupName";
    public static final String COL_GRADE = "grade";

    private static final String[][] STUDENTS = {
            {"Олена", "Коваль", "ПВ-211", "11.4"},
            {"Андрій", "Мельник", "ПВ-211", "10.2"},
            {"Ірина", "Шевченко", "ПВ-212", "11.9"},
            {"Максим", "Бондаренко", "ПВ-212", "9.6"},
            {"Софія", "Ткаченко", "ПВ-211", "10.8"},
            {"Дмитро", "Кравченко", "ПВ-213", "8.7"},
            {"Анна", "Олійник", "ПВ-213", "11.1"},
            {"Тарас", "Лисенко", "ПВ-212", "10.5"},
    };

    public StudentDbHelper(Context context) {
        super(context, "students.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " ("
                + COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_FIRST_NAME + " TEXT NOT NULL, "
                + COL_LAST_NAME + " TEXT NOT NULL, "
                + COL_GROUP + " TEXT NOT NULL, "
                + COL_GRADE + " REAL NOT NULL)");
        for (String[] s : STUDENTS) {
            ContentValues values = new ContentValues();
            values.put(COL_FIRST_NAME, s[0]);
            values.put(COL_LAST_NAME, s[1]);
            values.put(COL_GROUP, s[2]);
            values.put(COL_GRADE, Double.parseDouble(s[3]));
            db.insert(TABLE, null, values);
        }
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE);
        onCreate(db);
    }
}
