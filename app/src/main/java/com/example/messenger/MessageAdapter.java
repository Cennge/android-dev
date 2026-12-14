package com.example.messenger;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Два види рядків: свої повідомлення праворуч, чужі — ліворуч з аватаром та імʼям. */
public class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.Holder> {

    private static final int TYPE_IN = 0;
    private static final int TYPE_OUT = 1;

    /** кольори імен/аватарів — у кожного автора свій, залежить від імені */
    private static final int[] AUTHOR_COLORS = {
            0xFFFFB06D, 0xFFC4B5FD, 0xFF6EE7A0, 0xFF93C5FD, 0xFFFF9BA6, 0xFFFDE68A
    };

    private final List<Message> messages;
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private String myName;

    public MessageAdapter(List<Message> messages, String myName) {
        this.messages = messages;
        this.myName = myName;
    }

    public void setMyName(String myName) {
        this.myName = myName;
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return isMine(messages.get(position)) ? TYPE_OUT : TYPE_IN;
    }

    private boolean isMine(Message m) {
        return m.author != null && m.author.equals(myName);
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = viewType == TYPE_OUT ? R.layout.item_message_out : R.layout.item_message_in;
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(layout, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        Message m = messages.get(position);
        h.text.setText(m.text);
        h.time.setText(m.time > 0 ? timeFormat.format(new Date(m.time)) : "…");

        // кілька повідомлень поспіль від одного автора — одна група:
        // імʼя й аватар лише в першого, менший відступ між ними
        boolean firstInGroup = position == 0
                || !same(messages.get(position - 1).author, m.author);
        float density = h.itemView.getResources().getDisplayMetrics().density;
        ((RecyclerView.LayoutParams) h.itemView.getLayoutParams()).topMargin =
                (int) ((firstInGroup && position > 0 ? 12 : 3) * density);

        if (h.author != null) {
            String author = m.author == null || m.author.isEmpty() ? "?" : m.author;
            int color = AUTHOR_COLORS[Math.abs(author.hashCode()) % AUTHOR_COLORS.length];
            h.author.setText(author);
            h.author.setTextColor(color);
            h.author.setVisibility(firstInGroup ? View.VISIBLE : View.GONE);
            h.avatar.setText(author.substring(0, 1).toUpperCase(Locale.ROOT));
            h.avatar.setBackgroundTintList(ColorStateList.valueOf(color));
            // аватар біля останнього повідомлення групи, як у месенджерах
            boolean lastInGroup = position == messages.size() - 1
                    || !same(messages.get(position + 1).author, m.author);
            h.avatar.setVisibility(lastInGroup ? View.VISIBLE : View.INVISIBLE);
        }
    }

    private static boolean same(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView text, time, author, avatar; // author/avatar є лише у вхідних

        Holder(@NonNull View v) {
            super(v);
            text = v.findViewById(R.id.textMessage);
            time = v.findViewById(R.id.textTime);
            author = v.findViewById(R.id.textAuthor);
            avatar = v.findViewById(R.id.avatar);
        }
    }
}
