package com.example.resolver;

import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ListView;
import android.widget.SimpleCursorAdapter;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/** Читає студентів з іншого застосунку через ContentResolver. */
public class MainActivity extends AppCompatActivity {

    private static final Uri STUDENTS_URI =
            Uri.parse("content://com.example.provider.students/students");

    private SimpleCursorAdapter adapter;
    private TextView textStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        textStatus = findViewById(R.id.textCount);
        ((TextView) findViewById(R.id.textUri)).setText(STUDENTS_URI.toString());

        Cursor cursor = null;
        String[] from = {"firstName", "groupName"};
        int[] to = {R.id.textName, R.id.textInfo};
        SimpleCursorAdapter adapter = new SimpleCursorAdapter(this, R.layout.item_student, cursor, from, to, 0);
        // ім'я + прізвище в першому рядку, група й середній бал — у другому
        adapter.setViewBinder((view, c, column) -> {
            TextView text = (TextView) view;
            if (view.getId() == R.id.textName) {
                text.setText(c.getString(c.getColumnIndexOrThrow("firstName")) + " "
                        + c.getString(c.getColumnIndexOrThrow("lastName")));
            } else {
                text.setText(getString(R.string.student_info,
                        c.getString(c.getColumnIndexOrThrow("groupName")),
                        c.getDouble(c.getColumnIndexOrThrow("grade"))));
            }
            return true;
        });
        this.adapter = adapter;
        ((ListView) findViewById(R.id.listView)).setAdapter(adapter);

        findViewById(R.id.btnLoad).setOnClickListener(v -> loadStudents());
        loadStudents();
    }

    private void loadStudents() {
        Cursor cursor;
        try {
            cursor = getContentResolver().query(STUDENTS_URI, null, null, null, null);
        } catch (Exception e) {
            cursor = null;
        }
        if (cursor == null) {
            adapter.changeCursor(null);
            textStatus.setText(R.string.no_provider);
            return;
        }
        adapter.changeCursor(cursor); // старий курсор адаптер закриє сам
        textStatus.setText(getString(R.string.count, cursor.getCount()));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        adapter.changeCursor(null);
    }
}
