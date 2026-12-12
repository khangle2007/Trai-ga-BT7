
package com.example.trai_ga_bt7;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.ContextCompat;

import java.util.HashMap;

public class BluetoothScanManager {

    public interface ScanListener {
        void onDeviceFound(BluetoothDeviceModel device);
        void onScanStarted();
        void onScanStopped();
        void onScanFailed(int errorCode);
    }

    private final Context context;
    private final BluetoothAdapter bluetoothAdapter;
    private BluetoothLeScanner bluetoothLeScanner;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ScanListener listener;

    private boolean isScanning = false;

    private final HashMap<String, BluetoothDeviceModel> deviceMap = new HashMap<>();

    public BluetoothScanManager(Context context, BluetoothAdapter bluetoothAdapter, ScanListener listener) {
        this.context = context;
        this.bluetoothAdapter = bluetoothAdapter;
        this.listener = listener;
    }

    private final ScanCallback scanCallback = new ScanCallback() {

        @Override
        public void onScanResult(int callbackType, ScanResult result) {
            super.onScanResult(callbackType, result);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                return;
            }

            BluetoothDevice device = result.getDevice();

            String name = device.getName();

            if (name == null || name.trim().isEmpty()) {
                name = "Unknown Device";
            }

            String address = device.getAddress();
            int rssi = result.getRssi();
            double meter = calculateDistance(rssi);

            BluetoothDeviceModel model = deviceMap.get(address);

            if (model == null) {
                model = new BluetoothDeviceModel(name, address, rssi, meter);
                deviceMap.put(address, model);
            } else {
                model.setName(name);
                model.setDbm(rssi);
                model.setMeter(meter);
            }

            listener.onDeviceFound(model);
        }

        @Override
        public void onScanFailed(int errorCode) {
            super.onScanFailed(errorCode);

            isScanning = false;
            handler.removeCallbacks(stopRunnable);

            listener.onScanFailed(errorCode);
        }
    };

    private final Runnable stopRunnable = this::stopScan;

    public void startScan() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            boolean scanGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED;

            boolean connectGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;

            if (!scanGranted || !connectGranted) {
                listener.onScanFailed(-2);
                return;
            }
        }

        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled()) {
            listener.onScanFailed(-1);
            return;
        }

        bluetoothLeScanner = bluetoothAdapter.getBluetoothLeScanner();

        if (bluetoothLeScanner == null) {
            listener.onScanFailed(-1);
            return;
        }

        if (isScanning) {
            return;
        }

        try {
            bluetoothLeScanner.startScan(scanCallback);
            isScanning = true;

            listener.onScanStarted();

            handler.postDelayed(stopRunnable, 15000);

        } catch (SecurityException e) {
            listener.onScanFailed(-2);
        }
    }

    public void stopScan() {

        if (bluetoothLeScanner == null || !isScanning) {
            return;
        }

        handler.removeCallbacks(stopRunnable);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {

                isScanning = false;
                listener.onScanFailed(-2);
                return;
            }

            bluetoothLeScanner.stopScan(scanCallback);

            isScanning = false;

            listener.onScanStopped();

        } catch (SecurityException e) {
            isScanning = false;
            listener.onScanFailed(-2);
        }
    }

    private double calculateDistance(int rssi) {
        int txPower = -59;
        double n = 2.0;

        return Math.pow(10, (txPower - rssi) / (10.0 * n));
    }

    public boolean isScanning() {
        return isScanning;
    }
}
