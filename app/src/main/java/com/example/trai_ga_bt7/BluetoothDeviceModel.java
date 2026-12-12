package com.example.trai_ga_bt7;

public class BluetoothDeviceModel {
    private String name;
    private String address;
    private int dbm;
    private double meter;

    public BluetoothDeviceModel(String name, String address, int dbm, double meter) {
        setName(name);
        setAddress(address);
        setDbm(dbm);
        setMeter(meter);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public int getDbm() {
        return dbm;
    }

    public void setDbm(int dbm) {
        this.dbm = dbm;
    }

    public double getMeter() {
        return meter;
    }

    public void setMeter(double meter) {
        this.meter = meter;
    }

    public int getSignal() {
        if (meter < 1) {
            return R.drawable.signal_4_green;
        } else if (meter <= 5) {
            return R.drawable.signal_2_orange;
        } else {
            return R.drawable.signal_1_red;
        }
    }
}
