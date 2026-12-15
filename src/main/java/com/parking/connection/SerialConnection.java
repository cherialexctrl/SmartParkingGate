package com.parking.connection;

import com.fazecast.jSerialComm.SerialPort;
import com.parking.protocol.ProtocolParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Talks to a real Arduino through a USB serial (COM) port using jSerialComm.
 */
public class SerialConnection implements ParkingConnection {

    private static final int MAX_LINE_LENGTH = 200;

    private final String portName;
    private SerialPort port;
    private Thread readerThread;
    private volatile boolean running = false;
    private Listener listener;

    public SerialConnection(String portName) {
        this.portName = portName;
    }

    /** Returns the names of all serial ports found on this computer, e.g. "COM3". */
    public static String[] listPortNames() {
        SerialPort[] ports = SerialPort.getCommPorts();
        String[] names = new String[ports.length];
        for (int i = 0; i < ports.length; i++) {
            names[i] = ports[i].getSystemPortName();
        }
        return names;
    }

    @Override
    public void connect(Listener listener) throws IOException {
        this.listener = listener;
        port = SerialPort.getCommPort(portName);
        port.setComPortParameters(ProtocolParser.BAUD_RATE, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
        // Wait up to 200 ms for data so the reader thread can notice when we stop.
        port.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING, 200, 0);

        if (!port.openPort()) {
            port = null;
            throw new IOException("Could not open " + portName
                    + ". Is it used by another program (Arduino IDE Serial Monitor)?");
        }

        // An Arduino UNO restarts when the port opens. Give it time to boot.
        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        running = true;
        readerThread = new Thread(this::readLoop, "serial-reader");
        readerThread.setDaemon(true);
        readerThread.start();
    }

    /** Reads bytes and cuts them into lines at every newline. */
    private void readLoop() {
        byte[] buffer = new byte[256];
        StringBuilder line = new StringBuilder();

        while (running) {
            SerialPort currentPort = port;
            if (currentPort == null || !currentPort.isOpen()) {
                break;
            }
            int count = currentPort.readBytes(buffer, buffer.length);
            if (count < 0) {
                break; // read error: usually the cable was unplugged
            }
            for (int i = 0; i < count; i++) {
                char c = (char) (buffer[i] & 0xFF);
                if (c == '\n') {
                    String text = line.toString().trim();
                    line.setLength(0);
                    if (!text.isEmpty()) {
                        listener.onLineReceived(text);
                    }
                } else if (c != '\r') {
                    if (line.length() < MAX_LINE_LENGTH) {
                        line.append(c);
                    } else {
                        line.setLength(0); // garbage without newline: start over
                    }
                }
            }
        }

        // If we get here while "running" is still true, the loss was not requested by the user.
        if (running) {
            running = false;
            closePort();
            listener.onConnectionLost("Serial port " + portName + " was disconnected.");
        }
    }

    @Override
    public synchronized void sendLine(String line) throws IOException {
        if (port == null || !port.isOpen()) {
            throw new IOException("Not connected.");
        }
        byte[] data = (line + "\n").getBytes(StandardCharsets.US_ASCII);
        int written = port.writeBytes(data, data.length);
        if (written < 0) {
            throw new IOException("Could not write to " + portName);
        }
    }

    @Override
    public void disconnect() {
        running = false;
        closePort();
    }

    private synchronized void closePort() {
        if (port != null) {
            port.closePort();
            port = null;
        }
    }

    @Override
    public boolean isConnected() {
        return running && port != null && port.isOpen();
    }
}
