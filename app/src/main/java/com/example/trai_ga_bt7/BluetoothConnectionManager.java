
package com.example.trai_ga_bt7;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.BluetoothStatusCodes;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

public class BluetoothConnectionManager {

    public interface ConnectionListener {
        void onConnected(BluetoothDeviceModel model);

        void onDisconnected(BluetoothDeviceModel model);

        void onConnectionFailed(BluetoothDeviceModel model);

        void onConnecting(BluetoothDeviceModel model);

        void onSwitchingDevice();
    }

    public interface SendListener {
        void onSendSuccess(String message);

        void onSendFailed(String message);
    }

    private final Context context;
    private final BluetoothAdapter bluetoothAdapter;
    private final ConnectionListener listener;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private BluetoothGatt bluetoothGatt;
    private BluetoothGattCharacteristic writeCharacteristic;

    private boolean isConnected = false;

    private BluetoothDeviceModel connectingModel;
    private BluetoothDeviceModel connectedModel;
    private BluetoothDeviceModel pendingModel;
    private long connectionId = 0;
    private Runnable connectTimeoutRunnable;
    private SendListener sendListener;
    private String pendingMessage;

    public BluetoothConnectionManager(Context context, BluetoothAdapter bluetoothAdapter, ConnectionListener listener) {

        this.context = context;
        this.bluetoothAdapter = bluetoothAdapter;
        this.listener = listener;
    }

    private boolean hasConnectPermission() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    public void connectDevice(BluetoothDeviceModel model) {

        if (!hasConnectPermission()) {
            Toast.makeText(context, "Chưa có quyền Bluetooth", Toast.LENGTH_SHORT).show();
            return;
        }

        if (pendingModel != null) {
            Toast.makeText(context, "Đang chuyển thiết bị, vui lòng chờ", Toast.LENGTH_SHORT).show();
            return;
        }

        if (connectedModel != null &&
                connectedModel.getAddress().equals(model.getAddress())) {
            return;
        }

        if (connectingModel != null) {
            Toast.makeText(context, "Đang kết nối thiết bị khác, vui lòng chờ", Toast.LENGTH_SHORT).show();
            return;
        }

        if (bluetoothGatt != null && isConnected) {

            pendingModel = model;

            listener.onSwitchingDevice();

            Toast.makeText(context, "Đang ngắt kết nối thiết bị cũ...", Toast.LENGTH_SHORT).show();

            try {
                bluetoothGatt.disconnect();
            } catch (SecurityException e) {
                pendingModel = null;
                Toast.makeText(context, "Không có quyền ngắt kết nối Bluetooth", Toast.LENGTH_SHORT).show();
            }

            return;
        }

        connectNewDevice(model);
    }

    private void connectNewDevice(BluetoothDeviceModel model) {

        if (!hasConnectPermission()) {
            listener.onConnectionFailed(model);
            return;
        }

        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled()) {
            listener.onConnectionFailed(model);
            Toast.makeText(context, "Bluetooth chưa được bật", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            BluetoothDevice device = bluetoothAdapter.getRemoteDevice(model.getAddress());

            long currentId = ++connectionId;

            connectingModel = model;
            isConnected = false;

            listener.onConnecting(model);

            BluetoothGatt newGatt = device.connectGatt(
                    context,
                    false,
                    createGattCallback(model, currentId)
            );

            if (newGatt == null) {
                connectingModel = null;
                connectionId++;

                listener.onConnectionFailed(model);
                return;
            }

            bluetoothGatt = newGatt;

            Toast.makeText(context, "Đang kết nối " + model.getName(), Toast.LENGTH_SHORT).show();

            connectTimeoutRunnable = () -> {
                if (currentId != connectionId || connectingModel == null || isConnected) {
                    return;
                }

                BluetoothGatt timeoutGatt = bluetoothGatt;

                connectionId++;

                bluetoothGatt = null;
                connectingModel = null;
                isConnected = false;

                if (timeoutGatt != null) {
                    closeGatt(timeoutGatt);
                }

                listener.onConnectionFailed(model);

                Toast.makeText(context, "Kết nối quá thời gian chờ", Toast.LENGTH_SHORT).show();
            };

            handler.postDelayed(connectTimeoutRunnable, 15000);

        } catch (SecurityException e) {
            connectingModel = null;
            connectionId++;

            listener.onConnectionFailed(model);

            Toast.makeText(context, "Không có quyền kết nối Bluetooth", Toast.LENGTH_SHORT).show();

        } catch (IllegalArgumentException e) {
            connectingModel = null;
            connectionId++;

            listener.onConnectionFailed(model);

            Toast.makeText(context, "Địa chỉ thiết bị không hợp lệ", Toast.LENGTH_SHORT).show();
        }
    }

    private BluetoothGattCallback createGattCallback(BluetoothDeviceModel attemptModel, long attemptId) {

        return new BluetoothGattCallback() {

            @Override
            public void onConnectionStateChange(BluetoothGatt gatt, int status, int newState) {

                super.onConnectionStateChange(gatt, status, newState);

                handler.post(() -> {

                    if (attemptId != connectionId) {
                        closeGatt(gatt);
                        return;
                    }

                    if (bluetoothGatt == null) {
                        bluetoothGatt = gatt;
                    }
                    else if (gatt != bluetoothGatt) {
                        closeGatt(gatt);
                        return;
                    }

                    if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {

                        if (connectTimeoutRunnable != null) {
                            handler.removeCallbacks(connectTimeoutRunnable);
                            connectTimeoutRunnable = null;
                        }

                        isConnected = true;
                        connectedModel = attemptModel;
                        connectingModel = null;

                        writeCharacteristic = null;

                        try {
                            if (!gatt.discoverServices()) {
                                Toast.makeText(context, "Không thể tìm dịch vụ Bluetooth", Toast.LENGTH_SHORT).show();
                            }
                        } catch (SecurityException e) {
                            Toast.makeText(context, "Không có quyền tìm dịch vụ Bluetooth", Toast.LENGTH_SHORT).show();
                        }

                        listener.onConnected(connectedModel);

                        Toast.makeText(context, "Kết nối thành công", Toast.LENGTH_SHORT).show();
                    }

                    else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {

                        if (connectTimeoutRunnable != null) {
                            handler.removeCallbacks(connectTimeoutRunnable);
                            connectTimeoutRunnable = null;
                        }

                        boolean wasConnected = isConnected;

                        BluetoothDeviceModel oldModel = wasConnected ? connectedModel : attemptModel;

                        isConnected = false;
                        connectedModel = null;
                        connectingModel = null;
                        bluetoothGatt = null;
                        writeCharacteristic = null;

                        if (pendingMessage != null) {
                            String failed = pendingMessage;
                            pendingMessage = null;
                            if (sendListener != null) sendListener.onSendFailed(failed);
                        }

                        closeGatt(gatt);

                        if (wasConnected) {
                            listener.onDisconnected(oldModel);
                        } else {
                            listener.onConnectionFailed(attemptModel);
                        }

                        if (pendingModel != null) {

                            BluetoothDeviceModel nextModel = pendingModel;
                            pendingModel = null;

                            connectNewDevice(nextModel);

                        } else if (wasConnected) {

                            Toast.makeText(context, "Đã ngắt kết nối", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }

            @Override
            public void onServicesDiscovered(BluetoothGatt gatt, int status) {

                if (status != BluetoothGatt.GATT_SUCCESS) {
                    return;
                }

                BluetoothGattCharacteristic foundCharacteristic = null;

                for (BluetoothGattService service : gatt.getServices()) {

                    String uuid = service.getUuid().toString();

                    if (uuid.startsWith("00001800") || uuid.startsWith("00001801")) {
                        continue;
                    }
                        for (BluetoothGattCharacteristic characteristic
                            : service.getCharacteristics()) {

                        int properties = characteristic.getProperties();

                        if ((properties & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
                                || (properties & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {

                            foundCharacteristic = characteristic;
                            break;
                        }
                    }

                    if (foundCharacteristic != null) {
                        break;
                    }
                }

                writeCharacteristic = foundCharacteristic;

                handler.post(() -> {
                    if (writeCharacteristic == null) {
                        Toast.makeText(context, "Thiết bị không có Characteristic hỗ trợ ghi", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(context, "Đã tìm thấy kênh gửi dữ liệu", Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onCharacteristicWrite(BluetoothGatt gatt, BluetoothGattCharacteristic characteristic, int status) {

                android.util.Log.d("BLE", "write status=" + status);

                if (gatt != bluetoothGatt) {
                    return;
                }

                handler.post(() -> {
                    String completedMessage = pendingMessage;
                    pendingMessage = null;

                    if (sendListener == null) return;

                    if (status == BluetoothGatt.GATT_SUCCESS) {
                        sendListener.onSendSuccess(completedMessage);
                    } else {
                        sendListener.onSendFailed(completedMessage);
                    }
                });
            }
        };
    }

    private void closeGatt(BluetoothGatt gatt) {

        if (!hasConnectPermission()) {
            return;
        }

        try {
            gatt.close();
        } catch (SecurityException e) {
            e.printStackTrace();
        }
    }

    public void disconnectDevice() {

        if (bluetoothGatt == null) {
            Toast.makeText(context, "Không có thiết bị đang kết nối", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!hasConnectPermission()) {
            Toast.makeText(context, "Chưa có quyền Bluetooth", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            pendingModel = null;

            bluetoothGatt.disconnect();

            Toast.makeText(context, "Đang ngắt kết nối...", Toast.LENGTH_SHORT).show();

        } catch (SecurityException e) {
            Toast.makeText(context, "Không có quyền ngắt kết nối Bluetooth", Toast.LENGTH_SHORT).show();
        }
    }

    public boolean isConnected() {
        return isConnected;
    }

    public BluetoothDeviceModel getConnectedModel() {

        return connectedModel;
    }

    public boolean sendMessage(String message) {

        if (!isConnected || bluetoothGatt == null) {
            Toast.makeText(context, "Chưa kết nối thiết bị", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (writeCharacteristic == null) {
            Toast.makeText(context, "Chưa tìm thấy kênh gửi dữ liệu", Toast.LENGTH_SHORT).show();
            return false;
        }

        if (message == null || message.trim().isEmpty()) {
            return false;
        }

        byte[] data = message.getBytes(java.nio.charset.StandardCharsets.UTF_8);

        try {
            pendingMessage = message;

            int properties = writeCharacteristic.getProperties();

            int writeType;

            if ((properties & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) {
                writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT;
            } else {
                writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE;
            }

            boolean accepted;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {

                int result = bluetoothGatt.writeCharacteristic(writeCharacteristic, data, writeType);

                accepted = result == BluetoothStatusCodes.SUCCESS;

            } else {

                writeCharacteristic.setWriteType(writeType);
                writeCharacteristic.setValue(data);

                accepted = bluetoothGatt.writeCharacteristic(writeCharacteristic);
            }

            if (!accepted) {
                pendingMessage = null;
            }

            return accepted;

        } catch (SecurityException e) {
            pendingMessage = null;

            Toast.makeText(context, "Không có quyền gửi dữ liệu Bluetooth", Toast.LENGTH_SHORT).show();

            return false;
        }
    }

    public void setSendListener(SendListener listener) {
        this.sendListener = listener;
    }
}
