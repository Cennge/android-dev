package com.example.messenger;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private static final String PREFS = "messenger";
    private static final String KEY_NAME = "name";

    private final List<Message> messages = new ArrayList<>();
    private MessageAdapter adapter;
    private RecyclerView recycler;
    private EditText editMessage;
    private TextView textStatus, textEmpty, btnName;

    /** вузол messages у Realtime Database; адресу бази SDK бере з google-services.json */
    private DatabaseReference messagesRef;
    private Query lastMessages;
    private DatabaseReference connectedRef;
    private ChildEventListener messagesListener;
    private ValueEventListener connectedListener;
    private boolean connected;
    private String myName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        recycler = findViewById(R.id.recycler);
        editMessage = findViewById(R.id.editMessage);
        textStatus = findViewById(R.id.textStatus);
        textEmpty = findViewById(R.id.textEmpty);
        btnName = findViewById(R.id.btnName);
        applyInsets();

        myName = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_NAME, "");
        btnName.setText(myName);
        btnName.setOnClickListener(v -> askName());

        adapter = new MessageAdapter(messages, myName);
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true); // нові повідомлення внизу, як у месенджерах
        recycler.setLayoutManager(lm);
        recycler.setAdapter(adapter);

        findViewById(R.id.btnSend).setOnClickListener(v -> {
            send(editMessage.getText().toString());
            editMessage.setText("");
        });
        setupQuickReplies();

        FirebaseDatabase db = FirebaseDatabase.getInstance();
        messagesRef = db.getReference("messages");
        connectedRef = db.getReference(".info/connected");
        // push-ключі Firebase ростуть за часом створення, тож останні 200 — це limitToLast
        lastMessages = messagesRef.limitToLast(200);

        if (myName.isEmpty()) askName();
    }

    @Override
    protected void onStart() {
        super.onStart();
        messages.clear();
        adapter.notifyDataSetChanged();
        // ChildEventListener: спершу віддає всі наявні повідомлення,
        // далі — кожне нове одразу, як тільки воно зʼявиться в базі
        messagesListener = lastMessages.addChildEventListener(new ChildEventListener() {
            @Override
            public void onChildAdded(@NonNull DataSnapshot s, @Nullable String previousKey) {
                Message m = read(s);
                if (m == null) return;
                messages.add(m);
                int pos = messages.size() - 1;
                adapter.notifyItemInserted(pos);
                if (pos > 0) adapter.notifyItemChanged(pos - 1); // групування за автором
                recycler.scrollToPosition(pos);
                updateStatus();
            }

            @Override
            public void onChildChanged(@NonNull DataSnapshot s, @Nullable String previousKey) {
                // наприклад, сервер підставив точний час замість ServerValue.TIMESTAMP
                int i = indexOf(s.getKey());
                Message m = read(s);
                if (i >= 0 && m != null) {
                    messages.set(i, m);
                    adapter.notifyItemChanged(i);
                }
            }

            @Override
            public void onChildRemoved(@NonNull DataSnapshot s) {
                int i = indexOf(s.getKey());
                if (i >= 0) {
                    messages.remove(i);
                    adapter.notifyDataSetChanged();
                    updateStatus();
                }
            }

            @Override
            public void onChildMoved(@NonNull DataSnapshot s, @Nullable String previousKey) {
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                toast(getString(R.string.read_error, error.getMessage()));
            }
        });

        // службовий вузол .info/connected — чи є зараз зʼєднання з Firebase
        connectedListener = connectedRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot s) {
                connected = Boolean.TRUE.equals(s.getValue(Boolean.class));
                updateStatus();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
            }
        });
    }

    @Override
    protected void onStop() {
        lastMessages.removeEventListener(messagesListener);
        connectedRef.removeEventListener(connectedListener);
        super.onStop();
    }

    /** Запис у базу: push() створює унікальний ключ, час ставить сервер Firebase. */
    private void send(String raw) {
        String text = raw.trim();
        if (text.isEmpty()) return;
        if (myName.isEmpty()) {
            askName();
            return;
        }
        Map<String, Object> message = new HashMap<>();
        message.put("author", myName);
        message.put("text", text);
        message.put("time", ServerValue.TIMESTAMP);
        messagesRef.push().setValue(message)
                .addOnFailureListener(e -> toast(getString(R.string.send_error, e.getMessage())));
    }

    @Nullable
    private static Message read(DataSnapshot s) {
        Message m = s.getValue(Message.class);
        if (m != null) m.key = s.getKey();
        return m;
    }

    private int indexOf(String key) {
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i).key.equals(key)) return i;
        }
        return -1;
    }

    private void updateStatus() {
        textEmpty.setVisibility(messages.isEmpty() ? View.VISIBLE : View.GONE);
        if (connected) {
            String count = getResources().getQuantityString(
                    R.plurals.messages_count, messages.size(), messages.size());
            textStatus.setText(getString(R.string.status_online, count));
            textStatus.setTextColor(getColor(R.color.cennge_success_text));
        } else {
            textStatus.setText(R.string.status_offline);
            textStatus.setTextColor(getColor(R.color.cennge_muted));
        }
    }

    private void setupQuickReplies() {
        LinearLayout row = findViewById(R.id.quickReplies);
        LayoutInflater inflater = getLayoutInflater();
        for (String reply : getResources().getStringArray(R.array.quick_replies)) {
            TextView chip = (TextView) inflater.inflate(R.layout.item_quick_reply, row, false);
            chip.setText(reply);
            chip.setOnClickListener(v -> send(reply));
            row.addView(chip);
        }
    }

    /** Імʼя автора зберігається в SharedPreferences і підписує кожне повідомлення. */
    private void askName() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setHint(R.string.name_hint);
        input.setText(myName);
        input.setSelection(myName.length());
        FrameLayout box = new FrameLayout(this);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 3, pad, 0);
        box.addView(input);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.name_title)
                .setView(box)
                .setCancelable(!myName.isEmpty())
                .setPositiveButton(R.string.ok, (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        if (myName.isEmpty()) askName();
                        return;
                    }
                    myName = name;
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_NAME, name).apply();
                    btnName.setText(name);
                    adapter.setMyName(name);
                })
                .show();
    }

    /** Edge-to-edge: шапка під статус-бар, панель вводу над навігацією / клавіатурою. */
    private void applyInsets() {
        View header = findViewById(R.id.header);
        View inputBar = findViewById(R.id.inputBar);
        int headerTop = header.getPaddingTop();
        int barBottom = inputBar.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, 0, bars.right, 0);
            header.setPadding(header.getPaddingLeft(), headerTop + bars.top,
                    header.getPaddingRight(), header.getPaddingBottom());
            inputBar.setPadding(inputBar.getPaddingLeft(), inputBar.getPaddingTop(),
                    inputBar.getPaddingRight(), barBottom + Math.max(bars.bottom, ime.bottom));
            return WindowInsetsCompat.CONSUMED;
        });
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }
}
