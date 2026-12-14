package com.example.provider;

import android.database.Cursor;
import android.os.Bundle;
import android.widget.ListView;
import android.widget.SimpleCursorAdapter;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/** Показує, які дані застосунок віддає через ContentProvider (читає власну базу напряму). */
public class MainActivity extends AppCompatActivity {

    private Cursor cursor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        cursor = new StudentDbHelper(this).getReadableDatabase().query(
                StudentDbHelper.TABLE, null, null, null, null, null, StudentDbHelper.COL_LAST_NAME);
        ((TextView) findViewById(R.id.textCount)).setText(getString(R.string.count, cursor.getCount()));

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
        ((ListView) findViewById(R.id.listView)).setAdapter(adapter);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cursor.close();
    }
}
