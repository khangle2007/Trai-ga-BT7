package com.example.trai_ga_bt7;

public class LogModel {
    private String time;
    private String content;
    private String deviceName;

    public LogModel(String time, String content, String deviceName) {
        this.time = time;
        this.content = content;
        this.deviceName = deviceName;
    }

    public String getTime() {
        return time;
    }

    public void setTime(String time) {
        this.time = time;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getDeviceName() {
        return deviceName;
    }

    public void setDeviceName(String deviceName) {
        this.deviceName = deviceName;
    }

}