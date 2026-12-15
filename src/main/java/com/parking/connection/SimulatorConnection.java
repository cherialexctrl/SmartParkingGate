package com.parking.connection;

import com.parking.model.ParkingData;
import com.parking.protocol.ProtocolParser;

import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * A software "fake Arduino". It follows the same protocol and the same rules as
 * Arduino/SmartParkingGate.ino, so the whole GUI can be tested without hardware.
 *
 * Rules (same as the real sketch):
 *  - Vehicle detected = distance below 15 cm.
 *  - AUTO mode: gate opens when a vehicle is detected and closes 2 seconds after it is gone.
 *  - CLOSE is refused with ERR:OBSTACLE_DETECTED while a vehicle/obstacle is within 15 cm,
 *    in every mode. OPEN is always allowed.
 */
public class SimulatorConnection implements ParkingConnection {

    private static final long TICK_MS = 100;           // internal update step
    private static final int TELEMETRY_EVERY_TICKS = 5; // 5 x 100 ms = 500 ms
    private static final long CLOSE_DELAY_MS = 2000;   // wait before auto-closing

    private ScheduledExecutorService timer;
    private Listener listener;
    private volatile boolean connected = false;

    // Simulated Arduino state. Always accessed inside "synchronized (this)".
    private double distanceCm = 100.0;
    private boolean gateOpen = false;
    private boolean autoMode = true;
    private boolean animate = true;
    private long animationStartMs;
    private long lastVehicleMs = 0;
    private int tickCounter = 0;

    @Override
    public void connect(Listener listener) throws IOException {
        this.listener = listener;
        synchronized (this) {
            distanceCm = 100.0;
            gateOpen = false;
            autoMode = true;
            animate = true;
            animationStartMs = System.currentTimeMillis();
            tickCounter = 0;
        }
        connected = true;
        timer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "simulator");
            t.setDaemon(true);
            return t;
        });
        timer.scheduleAtFixedRate(this::tick, TICK_MS, TICK_MS, TimeUnit.MILLISECONDS);
    }

    @Override
    public void disconnect() {
        connected = false;
        if (timer != null) {
            timer.shutdownNow();
            timer = null;
        }
    }

    @Override
    public boolean isConnected() {
        return connected;
    }

    /** One simulation step (every 100 ms). */
    private void tick() {
        String telemetry = null;
        synchronized (this) {
            long now = System.currentTimeMillis();

            // 1. Generate a changing distance: a slow wave between about 3 cm and 97 cm.
            if (animate) {
                double seconds = (now - animationStartMs) / 1000.0;
                distanceCm = 50.0 + 47.0 * Math.sin(2 * Math.PI * seconds / 16.0);
            }

            // 2. Vehicle detection and automatic mode.
            updateGate(now);

            // 3. Telemetry every 500 ms.
            tickCounter++;
            if (tickCounter >= TELEMETRY_EVERY_TICKS) {
                tickCounter = 0;
                telemetry = currentTelemetry();
            }
        }
        if (telemetry != null) {
            deliver(telemetry);
        }
    }

    /** Vehicle detection and the AUTO-mode gate logic. Call only inside "synchronized (this)". */
    private void updateGate(long now) {
        boolean vehicle = distanceCm < ParkingData.DETECTION_THRESHOLD_CM;
        if (vehicle) {
            lastVehicleMs = now;
        }

        if (autoMode) {
            if (vehicle) {
                gateOpen = true;
            } else if (gateOpen && now - lastVehicleMs >= CLOSE_DELAY_MS) {
                gateOpen = false;
            }
        }
    }

    private String currentTelemetry() {
        return ProtocolParser.buildTelemetry(distanceCm, gateOpen, autoMode);
    }

    private void deliver(String line) {
        if (connected && listener != null) {
            listener.onLineReceived(line);
        }
    }

    @Override
    public void sendLine(String line) throws IOException {
        if (!connected) {
            throw new IOException("Simulator is not connected.");
        }
        String command = line.trim().toUpperCase();
        String response;

        synchronized (this) {
            switch (command) {
                case ProtocolParser.CMD_PING:
                    response = ProtocolParser.RESP_PONG;
                    break;
                case ProtocolParser.CMD_STATUS:
                    response = currentTelemetry();
                    break;
                case ProtocolParser.CMD_OPEN:
                    gateOpen = true;               // OPEN is always allowed
                    lastVehicleMs = System.currentTimeMillis(); // start the hold time for AUTO mode
                    response = ProtocolParser.RESP_ACK_OPEN;
                    break;
                case ProtocolParser.CMD_CLOSE:
                    if (distanceCm < ParkingData.DETECTION_THRESHOLD_CM) {
                        response = ProtocolParser.RESP_ERR_OBSTACLE; // safety: never close on a vehicle
                    } else {
                        gateOpen = false;
                        response = ProtocolParser.RESP_ACK_CLOSE;
                    }
                    break;
                case ProtocolParser.CMD_MODE_AUTO:
                    autoMode = true;
                    response = ProtocolParser.RESP_ACK_MODE_AUTO;
                    break;
                case ProtocolParser.CMD_MODE_MANUAL:
                    autoMode = false;
                    response = ProtocolParser.RESP_ACK_MODE_MANUAL;
                    break;
                default:
                    response = ProtocolParser.RESP_ERR_INVALID;
                    break;
            }
        }
        deliver(response);
    }

    // ---- Simulator-only controls used by the GUI slider ----

    @Override
    public boolean supportsDistanceControl() {
        return true;
    }

    @Override
    public void setSimulatedDistance(double distanceCm) {
        String telemetry;
        synchronized (this) {
            this.animate = false;
            this.distanceCm = distanceCm;
            updateGate(System.currentTimeMillis());   // react immediately, do not wait for the next tick
            telemetry = currentTelemetry();
        }
        deliver(telemetry);                            // and update the GUI immediately
    }

    @Override
    public synchronized void setAnimate(boolean animate) {
        if (animate && !this.animate) {
            animationStartMs = System.currentTimeMillis();
        }
        this.animate = animate;
    }
}
