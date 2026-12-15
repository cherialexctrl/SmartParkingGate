package com.parking.model;

/**
 * One telemetry reading sent by the Arduino (or the simulator).
 * Example line: DATA:10.2,OPEN,AUTO
 */
public class ParkingData {

    /** A vehicle is "detected" when it is closer than this many centimetres. */
    public static final double DETECTION_THRESHOLD_CM = 15.0;

    private final double distanceCm;
    private final boolean gateOpen;
    private final boolean autoMode;

    public ParkingData(double distanceCm, boolean gateOpen, boolean autoMode) {
        this.distanceCm = distanceCm;
        this.gateOpen = gateOpen;
        this.autoMode = autoMode;
    }

    public double getDistanceCm() {
        return distanceCm;
    }

    public boolean isGateOpen() {
        return gateOpen;
    }

    public boolean isAutoMode() {
        return autoMode;
    }

    public boolean isVehicleDetected() {
        return distanceCm < DETECTION_THRESHOLD_CM;
    }
}
