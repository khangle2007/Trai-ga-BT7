package com.example.trai_ga_bt7;

import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

public class LogViewHolder extends RecyclerView.ViewHolder {

    TextView time, content;

    public LogViewHolder(@NonNull View itemView) {
        super(itemView);

        time = itemView.findViewById(R.id.time);
        content = itemView.findViewById(R.id.content);
    }
}