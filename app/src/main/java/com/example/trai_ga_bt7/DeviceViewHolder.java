package com.example.trai_ga_bt7;

import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import org.jspecify.annotations.NonNull;

public class DeviceViewHolder extends RecyclerView.ViewHolder {

    TextView txtName, txtAddress, txtdBm, txtMeter, txtDistance;
    ImageView imgSignal;
    View backgroundDistance;

    public DeviceViewHolder(@NonNull View itemView) {
        super(itemView);

        txtName = itemView.findViewById(R.id.deviceName);
        txtAddress = itemView.findViewById(R.id.deviceAddress);
        txtdBm = itemView.findViewById(R.id.dbm);
        txtMeter = itemView.findViewById(R.id.meter);
        txtDistance = itemView.findViewById(R.id.bluetoothStatus);
        backgroundDistance = itemView.findViewById(R.id.statusBackground);
        imgSignal = itemView.findViewById(R.id.signal);
    }
}
