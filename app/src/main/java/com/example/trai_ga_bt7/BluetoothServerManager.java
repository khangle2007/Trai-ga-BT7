
package com.example.trai_ga_bt7;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattServer;
import android.bluetooth.BluetoothGattServerCallback;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.BluetoothStatusCodes;
import android.bluetooth.le.AdvertiseCallback;
import android.bluetooth.le.AdvertiseData;
import android.bluetooth.le.AdvertiseSettings;
import android.bluetooth.le.BluetoothLeAdvertiser;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.content.ContextCompat;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@SuppressLint("MissingPermission")
public class BluetoothServerManager {

    private BluetoothDevice client;
    private Runnable clientListener;

    private ReceiveListener screenListener;

    public void setScreenListener(ReceiveListener listener) {
        screenListener = listener;
    }

    public void setClientListener(Runnable listener) {
        clientListener = listener;
    }

    public String getClientName() {
        if (client == null) return null;
        String name = client.getName();
        return name != null ? name : client.getAddress();
    }

    public static final UUID SERVICE_UUID =
            UUID.fromString("0000abcd-0000-1000-8000-00805f9b34fb");

    public static final UUID RX_UUID =
            UUID.fromString("0000abce-0000-1000-8000-00805f9b34fb");

    public static final UUID TX_UUID =
            UUID.fromString("0000abcf-0000-1000-8000-00805f9b34fb");

    private static final UUID CCCD_UUID =
            UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

    public interface ReceiveListener {
        void onMessageReceived(BluetoothDevice device, String message);
    }

    private final Context context;
    private final BluetoothAdapter bluetoothAdapter;

    private BluetoothGattServer gattServer;
    private BluetoothLeAdvertiser advertiser;

    private BluetoothGattCharacteristic txCharacteristic;

    private final Set<BluetoothDevice> subscribedDevices = new HashSet<>();

    private ReceiveListener receiveListener;

    public BluetoothServerManager(Context context) {
        this.context = context.getApplicationContext();

        BluetoothManager bluetoothManager = (BluetoothManager) this.context.getSystemService(Context.BLUETOOTH_SERVICE);

        bluetoothAdapter = bluetoothManager.getAdapter();
    }

    public void setReceiveListener(ReceiveListener listener) {
        receiveListener = listener;
    }

    private boolean hasPermission(String permission) {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED;
    }

    public boolean startServer() {

        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled()) {
            return false;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (!hasPermission(Manifest.permission.BLUETOOTH_CONNECT) || !hasPermission(Manifest.permission.BLUETOOTH_ADVERTISE)) {
                return false;
            }
        }

        advertiser = bluetoothAdapter.getBluetoothLeAdvertiser();

        if (advertiser == null) {
            return false;
        }

        BluetoothManager bluetoothManager = (BluetoothManager) context.getSystemService(Context.BLUETOOTH_SERVICE);

        gattServer = bluetoothManager.openGattServer(context, gattServerCallback);

        if (gattServer == null) {
            return false;
        }

        BluetoothGattService service = new BluetoothGattService(SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY);

        BluetoothGattCharacteristic rxCharacteristic =
                new BluetoothGattCharacteristic(
                        RX_UUID,
                        BluetoothGattCharacteristic.PROPERTY_WRITE
                                | BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
                        BluetoothGattCharacteristic.PERMISSION_WRITE
                );

        txCharacteristic = new BluetoothGattCharacteristic(
                TX_UUID,
                BluetoothGattCharacteristic.PROPERTY_NOTIFY,
                BluetoothGattCharacteristic.PERMISSION_READ
        );

        BluetoothGattDescriptor descriptor =
                new BluetoothGattDescriptor(
                        CCCD_UUID,
                        BluetoothGattDescriptor.PERMISSION_READ
                                | BluetoothGattDescriptor.PERMISSION_WRITE
                );

        txCharacteristic.addDescriptor(descriptor);

        service.addCharacteristic(rxCharacteristic);
        service.addCharacteristic(txCharacteristic);

        return gattServer.addService(service);
    }

    private void startAdvertising() {

        if (advertiser == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasPermission(Manifest.permission.BLUETOOTH_ADVERTISE)) {
            return;
        }

        AdvertiseSettings settings =
                new AdvertiseSettings.Builder()
                        .setAdvertiseMode(
                                AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY
                        )
                        .setTxPowerLevel(
                                AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM
                        )
                        .setConnectable(true)
                        .setTimeout(0)
                        .build();

        AdvertiseData advertiseData =
                new AdvertiseData.Builder()
                        .addServiceUuid(
                                new android.os.ParcelUuid(SERVICE_UUID)
                        )
                        .setIncludeDeviceName(false)
                        .build();

        advertiser.startAdvertising(settings, advertiseData, advertiseCallback);
    }

    private final BluetoothGattServerCallback gattServerCallback = new BluetoothGattServerCallback() {

                @Override
                public void onServiceAdded(int status, BluetoothGattService service) {
                    super.onServiceAdded(status, service);

                    if (status == BluetoothGatt.GATT_SUCCESS && SERVICE_UUID.equals(service.getUuid())) {
                        startAdvertising();
                    }
                }

                @Override
                public void onConnectionStateChange(BluetoothDevice device, int status, int newState) {
                    super.onConnectionStateChange(device, status, newState);

                    if (newState == BluetoothProfile.STATE_CONNECTED) {
                        client = device;
                    } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                        subscribedDevices.remove(device);
                        if (device.equals(client)) client = null;
                    }

                    if (clientListener != null) {
                        new android.os.Handler(android.os.Looper.getMainLooper()).post(clientListener);
                    }
                }

                @Override
                public void onCharacteristicWriteRequest(
                        BluetoothDevice device,
                        int requestId,
                        BluetoothGattCharacteristic characteristic,
                        boolean preparedWrite,
                        boolean responseNeeded,
                        int offset,
                        byte[] value
                ) {
                    super.onCharacteristicWriteRequest(
                            device,
                            requestId,
                            characteristic,
                            preparedWrite,
                            responseNeeded,
                            offset,
                            value
                    );

                    if (RX_UUID.equals(characteristic.getUuid())) {

                        client = device;
                        if (clientListener != null) {
                            new android.os.Handler(android.os.Looper.getMainLooper()).post(clientListener);
                        }

                        if (responseNeeded) {
                            gattServer.sendResponse(
                                    device,
                                    requestId,
                                    BluetoothGatt.GATT_SUCCESS,
                                    offset,
                                    value
                            );
                        }

                        String message = new String(
                                value,
                                java.nio.charset.StandardCharsets.UTF_8
                        );

                        if (receiveListener != null) {
                            receiveListener.onMessageReceived(device, message);
                        }

                        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                            if (screenListener != null) screenListener.onMessageReceived(device, message);
                        });
                    }
                }

                @Override
                public void onDescriptorWriteRequest(
                        BluetoothDevice device,
                        int requestId,
                        BluetoothGattDescriptor descriptor,
                        boolean preparedWrite,
                        boolean responseNeeded,
                        int offset,
                        byte[] value
                ) {
                    super.onDescriptorWriteRequest(
                            device,
                            requestId,
                            descriptor,
                            preparedWrite,
                            responseNeeded,
                            offset,
                            value
                    );

                    if (!CCCD_UUID.equals(descriptor.getUuid())) {
                        return;
                    }

                    if (java.util.Arrays.equals(
                            value,
                            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    )) {
                        subscribedDevices.add(device);

                    } else if (java.util.Arrays.equals(
                            value,
                            BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE
                    )) {
                        subscribedDevices.remove(device);
                    }

                    if (responseNeeded) {
                        gattServer.sendResponse(
                                device,
                                requestId,
                                BluetoothGatt.GATT_SUCCESS,
                                offset,
                                value
                        );
                    }
                }
            };

    private final AdvertiseCallback advertiseCallback =
            new AdvertiseCallback() {

                @Override
                public void onStartSuccess(AdvertiseSettings settings) {
                    super.onStartSuccess(settings);
                }

                @Override
                public void onStartFailure(int errorCode) {
                    super.onStartFailure(errorCode);
                }
            };

    public void sendMessage(String message) {

        if (gattServer == null || txCharacteristic == null
                || message == null || message.isEmpty()) {
            return;
        }

        byte[] data = message.getBytes(
                java.nio.charset.StandardCharsets.UTF_8
        );

        Set<BluetoothDevice> targets = new HashSet<>(subscribedDevices);
        if (client != null) targets.add(client);

        for (BluetoothDevice device : targets) {

            if (Build.VERSION.SDK_INT >= 33) {

                gattServer.notifyCharacteristicChanged(
                        device,
                        txCharacteristic,
                        false,
                        data
                );

            } else {
                txCharacteristic.setValue(data);

                gattServer.notifyCharacteristicChanged(
                        device,
                        txCharacteristic,
                        false
                );
            }
        }
    }

    public void stopServer() {

        if (advertiser != null) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                    || hasPermission(Manifest.permission.BLUETOOTH_ADVERTISE)) {
                advertiser.stopAdvertising(advertiseCallback);
            }
        }

        if (gattServer != null) {
            gattServer.close();
            gattServer = null;
        }

        subscribedDevices.clear();
        txCharacteristic = null;
    }

    public boolean hasSubscribers() {
        return client != null || !subscribedDevices.isEmpty();
    }
}
