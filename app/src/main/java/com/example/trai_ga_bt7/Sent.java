package com.example.trai_ga_bt7;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

public class Sent extends AppCompatActivity {

    private BluetoothConnectionManager connectionManager;

    private RecyclerView recyclerLogs;
    private LogAdapter logAdapter;
    private ArrayList<LogModel> logList = new ArrayList<>();

    private TextView deviceName;
    private EditText messageInput;
    private Button sentButton;
    private final Runnable sendTimeout = () -> {
        addLog("Thiết bị không phản hồi", null);
        updateDeviceName();
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_sent);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());

            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());

            v.setPadding(systemBars.left, systemBars.top, systemBars.right, Math.max(systemBars.bottom, ime.bottom));

            return insets;
        });

        connectionManager = BluetoothConnectionHolder.connectionManager;

        recyclerLogs = findViewById(R.id.recycleLogs);
        deviceName = findViewById(R.id.nameDevice);
        messageInput = findViewById(R.id.messageInput);
        sentButton = findViewById(R.id.sentButton);

        if (connectionManager != null && connectionManager.getConnectedModel() != null) {
            deviceName.setText(connectionManager.getConnectedModel().getName());
        }
        else {
            deviceName.setText("Chưa có thiết bị kết nối");
            sentButton.setEnabled(false);
        }

        recyclerLogs.setLayoutManager(new LinearLayoutManager(this));

        logAdapter = new LogAdapter(logList);
        recyclerLogs.setAdapter(logAdapter);

        updateDeviceName();

        if (connectionManager != null) {
            setupSendListener();
        }

        sentButton.setOnClickListener(v -> sendMessage());

        View scanPage = findViewById(R.id.scan_nav);

        scanPage.setOnClickListener(v -> {
            finish();
        });
    }

    private void updateDeviceName() {
        BluetoothServerManager server = BluetoothConnectionHolder.serverManager;
        String name = null;

        if (connectionManager != null && connectionManager.getConnectedModel() != null) {
            name = connectionManager.getConnectedModel().getName();
        } else if (server != null) {
            name = server.getClientName();
        }

        deviceName.setText(name != null ? name : "Chưa có thiết bị kết nối");
        sentButton.setEnabled(name != null);
    }

    private void addLog(String content, String name) {

        String time = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());

        logList.add(new LogModel(time, content, name));

        logAdapter.notifyItemInserted(logList.size() - 1);

        recyclerLogs.scrollToPosition(logList.size() - 1);
    }

    private void sendMessage() {

        String message = messageInput.getText().toString().trim();

        if (message.isEmpty()) {
            messageInput.setError("Hãy nhập tin nhắn");
            return;
        }

        BluetoothServerManager server = BluetoothConnectionHolder.serverManager;
        if ((connectionManager == null || !connectionManager.isConnected())
                && server != null && server.hasSubscribers()) {
            server.sendMessage(message);
            addLog("Đã Gửi: " + message, null);
            messageInput.setText("");
            return;
        }

        if (connectionManager == null || !connectionManager.isConnected()) {
            addLog("Chưa có thiết bị kết nối", null);
            return;
        }

        boolean accepted = connectionManager.sendMessage(message);

        if (accepted) {
            sentButton.setEnabled(false);
            sentButton.setAlpha(0.5f);
            addLog("Đang gửi: " + message, null);
            sentButton.postDelayed(sendTimeout, 5000);
        } else {
            addLog("Không thể gửi tin nhắn", null);
        }
    }

    private void setupSendListener() {

        connectionManager.setSendListener(new BluetoothConnectionManager.SendListener() {

            @Override
            public void onSendSuccess(String message) {
                sentButton.removeCallbacks(sendTimeout);
                sentButton.setAlpha(1f);

                String name = connectionManager.getConnectedModel() != null ? connectionManager.getConnectedModel().getName() : "";

                addLog(name + " | Đã gửi: " + message, name);

                messageInput.setText("");
                sentButton.setEnabled(true);
            }

            @Override
            public void onSendFailed(String message) {
                sentButton.removeCallbacks(sendTimeout);
                sentButton.setAlpha(1f);

                String name = connectionManager.getConnectedModel() != null ? connectionManager.getConnectedModel().getName() : "";

                addLog(name + " | Gửi thất bại: " + message, name);

                updateDeviceName();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();

        BluetoothServerManager server = BluetoothConnectionHolder.serverManager;
        if (server != null) {
            server.setClientListener(this::updateDeviceName);
            server.setScreenListener((device, message) -> addLog("Nhận: " + message, null));
        }

        updateDeviceName();
    }

    @Override
    protected void onDestroy() {
        if (connectionManager != null) {
            connectionManager.setSendListener(null);
        }

        BluetoothServerManager server = BluetoothConnectionHolder.serverManager;
        if (server != null) {
            server.setClientListener(null);
            server.setScreenListener(null);
        }

        super.onDestroy();
    }
}