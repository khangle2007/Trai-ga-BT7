package com.example.trai_ga_bt7;

import android.content.Intent;
import android.location.LocationManager;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.location.LocationManagerCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.provider.Settings;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;

public class MainActivity extends AppCompatActivity {

    private BluetoothManager bluetoothManager;
    private BluetoothAdapter bluetoothAdapter;
    private ArrayList<BluetoothDeviceModel> deviceList = BluetoothDataHolder.deviceList;
    private ArrayList<BluetoothDeviceModel> connectedList = BluetoothDataHolder.connectedList;
    private DeviceAdapter connectedAdapter;
    private DeviceAdapter availableAdapter;
    private Button scanButton;
    private RecyclerView connectedDevices;
    private ActivityResultLauncher<String[]> bluetoothPermissionLauncher;
    private BluetoothScanManager scanManager;

    private BluetoothConnectionManager connectionManager;
    private ArrayList<BluetoothDeviceModel> filteredList = new ArrayList<>();
    private String currentFilter = "Tất cả";

    private BluetoothServerManager serverManager;

    private ActivityResultLauncher<String[]> serverPermissionLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        bluetoothManager = getSystemService(BluetoothManager.class);

        if (bluetoothManager != null) {
            bluetoothAdapter = bluetoothManager.getAdapter();
        }

        View bluetoothStatusBackground = findViewById(R.id.statusBackground);
        TextView bluetoothStatus = findViewById(R.id.bluetoothStatus);


        if (bluetoothAdapter == null) {
            Toast.makeText(this, "Thiết bị không hỗ trợ Bluetooth",
                    Toast.LENGTH_SHORT).show();
        }
        else if (!bluetoothAdapter.isEnabled()) {
            bluetoothStatusBackground.setBackgroundResource(R.drawable.status_background_gray);
            bluetoothStatus.setText("Bluetooth: OFF");
            bluetoothStatus.setTextColor(getResources().getColor(R.color.gray_light));
        }
        else {
            bluetoothStatusBackground.setBackgroundResource(R.drawable.status_background);
            bluetoothStatus.setText("Bluetooth: ON");
            bluetoothStatus.setTextColor(getResources().getColor(R.color.green_light));
        }

        AutoCompleteTextView filterButton = findViewById(R.id.filter_button);

        String[] filterOptions = {
                "Tất cả",
                "Gần",
                "Trung bình",
                "Xa",
                "Ẩn unknown device"
        };

        ArrayAdapter<String> filterAdapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, filterOptions);

        filterButton.setAdapter(filterAdapter);
        filterButton.setText("Tất cả", false);

        filterButton.setOnItemClickListener((parent, view, position, id) -> {
            currentFilter = filterOptions[position];
            filterDevices();
        });

        serverPermissionLauncher = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {

                            boolean granted = true;

                            for (Boolean value : result.values()) {
                                if (!Boolean.TRUE.equals(value)) {
                                    granted = false;
                                    break;
                                }
                            }

                            if (granted) {
                                startBluetoothServer();
                            } else {
                                Toast.makeText(this, "Cần cấp quyền Bluetooth để sử dụng chức năng này", Toast.LENGTH_LONG
                                ).show();
                            }
                        }
                );

        requestServerPermissions();

        scanManager = new BluetoothScanManager(this, bluetoothAdapter, new BluetoothScanManager.ScanListener() {

                    @Override
                    public void onDeviceFound(BluetoothDeviceModel model) {
                        BluetoothDeviceModel currentConnected = connectionManager != null ? connectionManager.getConnectedModel() : null;

                        if (currentConnected != null && currentConnected.getAddress().equals(model.getAddress())) {
                            return;
                        }

                        boolean exists = false;

                        for (BluetoothDeviceModel item : deviceList) {
                            if (item.getAddress().equals(model.getAddress())) {
                                exists = true;
                                break;
                            }
                        }

                        if (!exists) {
                            deviceList.add(model);
                        }

                        filterDevices();
                    }

                    @Override
                    public void onScanStarted() {
                        scanButton.setText("Đang quét");
                    }

                    @Override
                    public void onScanStopped() {
                        scanButton.setText("Quét (15s)");
                    }

                    @Override
                    public void onScanFailed(int errorCode) {
                        scanButton.setText("Quét (15s)");
                        Toast.makeText(MainActivity.this, "Quét thất bại: " + errorCode, Toast.LENGTH_SHORT).show();
                    }
                }
        );

        scanButton = findViewById(R.id.scan_button);

        scanButton.setOnClickListener(v -> {
            if (scanManager.isScanning()) {
                scanManager.stopScan();
            } else {
                startBluetoothScan();
            }
        });

        bluetoothPermissionLauncher = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
            for (String p : result.keySet()) {
                android.util.Log.d("BLE", p + " = " + result.get(p));
                if (!Boolean.TRUE.equals(result.get(p))) {
                    Toast.makeText(this, "Thiếu: " + p.replace("android.permission.", ""),
                            Toast.LENGTH_LONG).show();
                }
            }

            if (!result.isEmpty() && !result.containsValue(false)) {
                Toast.makeText(this, "Đã cấp quyền Bluetooth. Hãy thao tác lại.", Toast.LENGTH_SHORT).show();
            }
            else {
                Toast.makeText(this, "Bạn chưa cấp đủ quyền Bluetooth.", Toast.LENGTH_SHORT).show();
            }
            }
        );

        connectedDevices = findViewById(R.id.Conected_device);
        RecyclerView availableDevice = findViewById(R.id.Available_device);

        connectedAdapter = new DeviceAdapter(connectedList, device -> {
            disconnectBluetoothDevice();
        });

        availableAdapter = new DeviceAdapter(filteredList, device -> {
            connectBluetoothDevice(device);
        });

        connectedDevices.setLayoutManager(new LinearLayoutManager(this));
        connectedDevices.setAdapter(connectedAdapter);

        availableDevice.setLayoutManager(new LinearLayoutManager(this));
        availableDevice.setAdapter(availableAdapter);

        connectionManager = new BluetoothConnectionManager(getApplicationContext(), bluetoothAdapter, new BluetoothConnectionManager.ConnectionListener() {

            @Override
            public void onConnected(BluetoothDeviceModel model) {

                deviceList.remove(model);

                connectedList.clear();
                connectedList.add(model);

                filterDevices();
                connectedAdapter.notifyDataSetChanged();
            }

            @Override
            public void onDisconnected(BluetoothDeviceModel model) {

                connectedList.clear();

                if (model != null && !deviceList.contains(model)) {
                    deviceList.add(model);
                }

                filterDevices();
                connectedAdapter.notifyDataSetChanged();
            }

            @Override
            public void onConnectionFailed(BluetoothDeviceModel model) {

                if (model != null && !deviceList.contains(model)) {
                    deviceList.add(model);
                }

                availableAdapter.notifyDataSetChanged();
                connectedAdapter.notifyDataSetChanged();

                Toast.makeText(MainActivity.this, "Kết nối thất bại", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onConnecting(BluetoothDeviceModel model) {
            }

            @Override
            public void onSwitchingDevice() {
            }
        });
        BluetoothConnectionHolder.connectionManager = connectionManager;

        View sentPage = findViewById(R.id.Sent_nav);

        sentPage.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, Sent.class));
        });
    }

    private void connectBluetoothDevice(BluetoothDeviceModel model) {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {

            bluetoothPermissionLauncher.launch(new String[]{
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
            });
            return;
        }

        connectionManager.connectDevice(model);
    }

    private void disconnectBluetoothDevice() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {

            bluetoothPermissionLauncher.launch(new String[]{
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
            });
            return;
        }

        connectionManager.disconnectDevice();
    }

    private String[] requiredPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return new String[]{
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            };
        }
        return new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
        };
    }

    private void startBluetoothScan() {
        for (String permission : requiredPermissions()) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                bluetoothPermissionLauncher.launch(requiredPermissions());
                return;
            }
        }

        LocationManager locationManager = getSystemService(LocationManager.class);
        if (locationManager != null && !LocationManagerCompat.isLocationEnabled(locationManager)) {
            Toast.makeText(this, "Hãy bật Vị trí (GPS) để quét", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
            return;
        }

        scanManager.startScan();
    }

    private void filterDevices() {
        filteredList.clear();

        for (BluetoothDeviceModel device : deviceList) {

            double meter = device.getMeter();

            switch (currentFilter) {
                case "Gần":
                    if (meter < 1) filteredList.add(device);
                    break;

                case "Trung bình":
                    if (meter >= 1 && meter <= 5) filteredList.add(device);
                    break;

                case "Xa":
                    if (meter > 5) filteredList.add(device);
                    break;

                case "Ẩn unknown device":
                    if (device.getName() != null && !device.getName().isEmpty() && !device.getName().equals("Unknown Device")) {
                        filteredList.add(device);
                    }
                    break;

                default:
                    filteredList.add(device);
                    break;
            }
        }

        availableAdapter.notifyDataSetChanged();
    }

    private void requestServerPermissions() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

            String[] permissions = {
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_ADVERTISE
            };

            boolean allGranted = true;

            for (String permission : permissions) {
                if (ContextCompat.checkSelfPermission(
                        this, permission
                ) != PackageManager.PERMISSION_GRANTED) {

                    allGranted = false;
                    break;
                }
            }

            if (allGranted) {
                startBluetoothServer();
            } else {
                serverPermissionLauncher.launch(permissions);
            }

        } else {
            startBluetoothServer();
        }
    }

    private void startBluetoothServer() {
        serverManager = BluetoothConnectionHolder.serverManager;
        if (serverManager != null) return;

        serverManager = new BluetoothServerManager(this);

        if (serverManager.startServer()) {
            BluetoothConnectionHolder.serverManager = serverManager;
            Toast.makeText(this, "Đang khởi tạo Bluetooth Server", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Không thể khởi tạo Bluetooth Server", Toast.LENGTH_SHORT).show();
        }
    }
}