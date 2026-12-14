package com.example.provider;

import android.content.ContentProvider;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.UriMatcher;
import android.database.Cursor;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Віддає таблицю students іншим застосункам.
 * content://com.example.provider.students/students     — усі студенти
 * content://com.example.provider.students/students/3   — студент з _id = 3
 */
public class StudentContentProvider extends ContentProvider {

    // має збігатися з android:authorities у маніфесті і з адресою в застосунку, що читає
    public static final String AUTHORITY = "com.example.provider.students";
    private static final String PATH = "students";

    private static final int CODE_STUDENTS = 100;
    private static final int CODE_STUDENT_ID = 101;

    private static final UriMatcher uriMatcher = new UriMatcher(UriMatcher.NO_MATCH);

    static {
        uriMatcher.addURI(AUTHORITY, PATH, CODE_STUDENTS);
        uriMatcher.addURI(AUTHORITY, PATH + "/#", CODE_STUDENT_ID);
    }

    private StudentDbHelper dbHelper;

    @Override
    public boolean onCreate() {
        dbHelper = new StudentDbHelper(getContext());
        return true;
    }

    @Nullable
    @Override
    public Cursor query(@NonNull Uri uri, @Nullable String[] projection, @Nullable String selection,
                        @Nullable String[] selectionArgs, @Nullable String sortOrder) {
        String where = switch (uriMatcher.match(uri)) {
            case CODE_STUDENTS -> selection;
            case CODE_STUDENT_ID -> StudentDbHelper.COL_ID + " = " + ContentUris.parseId(uri);
            default -> throw new IllegalArgumentException("Unknown URI: " + uri);
        };
        String order = sortOrder != null ? sortOrder : StudentDbHelper.COL_LAST_NAME;

        Cursor cursor = dbHelper.getReadableDatabase().query(
                StudentDbHelper.TABLE, projection, where, selectionArgs, null, null, order);
        cursor.setNotificationUri(getContext().getContentResolver(), uri);
        return cursor;
    }

    @Nullable
    @Override
    public String getType(@NonNull Uri uri) {
        return switch (uriMatcher.match(uri)) {
            case CODE_STUDENTS -> "vnd.android.cursor.dir/vnd." + AUTHORITY + "." + PATH;
            case CODE_STUDENT_ID -> "vnd.android.cursor.item/vnd." + AUTHORITY + "." + PATH;
            default -> throw new IllegalArgumentException("Unknown URI: " + uri);
        };
    }

    // дані віддаємо лише на читання

    @Nullable
    @Override
    public Uri insert(@NonNull Uri uri, @Nullable ContentValues values) {
        return null;
    }

    @Override
    public int delete(@NonNull Uri uri, @Nullable String selection, @Nullable String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(@NonNull Uri uri, @Nullable ContentValues values,
                      @Nullable String selection, @Nullable String[] selectionArgs) {
        return 0;
    }
}
