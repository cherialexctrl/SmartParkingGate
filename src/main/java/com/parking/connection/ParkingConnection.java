package com.parking.connection;

import java.io.IOException;

/**
 * Common interface for a real Arduino (SerialConnection) and the built-in
 * simulator (SimulatorConnection). The GUI only talks to this interface,
 * so it works the same way with both.
 */
public interface ParkingConnection {

    /** Receives events from the connection. Called from a background thread. */
    interface Listener {
        /** A complete line arrived (without the newline). */
        void onLineReceived(String line);

        /** The connection was lost unexpectedly (e.g. the USB cable was pulled out). */
        void onConnectionLost(String reason);
    }

    /** Opens the connection. May take a couple of seconds, so do not call it on the Swing thread. */
    void connect(Listener listener) throws IOException;

    /** Closes the connection. Safe to call more than once. */
    void disconnect();

    boolean isConnected();

    /** Sends one command line. The newline is added automatically. */
    void sendLine(String line) throws IOException;

    // ---- Optional features, only used by the simulator ----

    /** True if the distance can be changed by hand (simulator only). */
    default boolean supportsDistanceControl() {
        return false;
    }

    /** Sets the simulated distance in centimetres and stops the automatic animation. */
    default void setSimulatedDistance(double distanceCm) {
    }

    /** Turns the automatic distance animation on or off (simulator only). */
    default void setAnimate(boolean animate) {
    }
}
