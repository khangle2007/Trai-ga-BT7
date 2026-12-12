package com.example.trai_ga_bt7;

import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import java.util.List;

public class LogAdapter extends RecyclerView.Adapter<LogViewHolder> {

    private List<LogModel> logList;

    public LogAdapter(List<LogModel> logList) {
        this.logList = logList;
    }

    @NonNull
    @Override
    public LogViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_log, parent, false);

        return new LogViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull LogViewHolder holder, int position) {
        LogModel log = logList.get(position);

        holder.time.setText(log.getTime());

        String message = log.getContent();
        String deviceName = log.getDeviceName();

        SpannableString spannable = new SpannableString(message);

        if (deviceName != null && !deviceName.isEmpty()) {
            int start = message.indexOf(deviceName);

            if (start >= 0) {
                int end = start + deviceName.length();

                int yellow = ContextCompat.getColor(
                        holder.itemView.getContext(),
                        R.color.yellow_light
                );

                spannable.setSpan(
                        new ForegroundColorSpan(yellow),
                        start,
                        end,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                );
            }
        }

        holder.content.setText(spannable);
    }

    @Override
    public int getItemCount() {
        return logList.size();
    }
}
