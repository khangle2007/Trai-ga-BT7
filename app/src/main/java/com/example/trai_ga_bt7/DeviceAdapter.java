package com.example.trai_ga_bt7;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.recyclerview.widget.RecyclerView;

import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.Locale;

public class DeviceAdapter extends RecyclerView.Adapter<DeviceViewHolder>{

    private List<BluetoothDeviceModel> deviceList;
    private OnDeviceClickListener listener;

    public DeviceAdapter(List<BluetoothDeviceModel> deviceList, OnDeviceClickListener listener) {
        this.deviceList = deviceList;
        this.listener = listener;
    }

    @Override
    public DeviceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_device, parent, false);
        return new DeviceViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull DeviceViewHolder holder, int position) {
        BluetoothDeviceModel device = deviceList.get(position);
        holder.txtName.setText(device.getName());
        holder.txtAddress.setText(device.getAddress());
        holder.txtdBm.setText(String.valueOf(device.getDbm()) + "dBm");
        holder.txtMeter.setText(String.format(Locale.getDefault(), "~%.1f m", device.getMeter()));
        holder.imgSignal.setImageResource(device.getSignal());

        double meter = device.getMeter();

        if (meter < 1) {
            holder.txtDistance.setText("Gần");
            holder.txtDistance.setTextColor(holder.itemView.getResources().getColor(R.color.green_light));
            holder.backgroundDistance.setBackgroundResource(R.drawable.status_background);

        }
        else if (meter <= 5) {
            holder.txtDistance.setText("Trung bình");
            holder.txtDistance.setTextColor(holder.itemView.getResources().getColor(R.color.yellow_light));
            holder.backgroundDistance.setBackgroundResource(R.drawable.status_background_yellow);
        }
        else {
            holder.txtDistance.setText("Xa");
            holder.txtDistance.setTextColor(holder.itemView.getResources().getColor(R.color.red_light));
            holder.backgroundDistance.setBackgroundResource(R.drawable.status_background_red);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDeviceClick(device);
            }
        });
    }

    @Override
    public int getItemCount() {
        return deviceList.size();
    }

    public interface OnDeviceClickListener {
        void onDeviceClick(BluetoothDeviceModel device);
    }
}
