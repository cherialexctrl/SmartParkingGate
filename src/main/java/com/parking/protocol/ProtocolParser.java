package com.parking.protocol;

import com.parking.model.ParkingData;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Constants and parsing for the line-based serial protocol.
 * Every message is one line of text ending with a newline. Baud rate: 9600.
 */
public class ProtocolParser {

    public static final int BAUD_RATE = 9600;

    // Java -> Arduino
    public static final String CMD_PING = "PING";
    public static final String CMD_STATUS = "STATUS";
    public static final String CMD_OPEN = "OPEN";
    public static final String CMD_CLOSE = "CLOSE";
    public static final String CMD_MODE_AUTO = "MODE:AUTO";
    public static final String CMD_MODE_MANUAL = "MODE:MANUAL";

    // Arduino -> Java
    public static final String RESP_PONG = "PONG";
    public static final String RESP_ACK_OPEN = "ACK:OPEN";
    public static final String RESP_ACK_CLOSE = "ACK:CLOSE";
    public static final String RESP_ACK_MODE_AUTO = "ACK:MODE:AUTO";
    public static final String RESP_ACK_MODE_MANUAL = "ACK:MODE:MANUAL";
    public static final String RESP_ERR_OBSTACLE = "ERR:OBSTACLE_DETECTED";
    public static final String RESP_ERR_INVALID = "ERR:INVALID_COMMAND";

    private static final Pattern NUMBER = Pattern.compile("-?\\d+(?:\\.\\d+)?");

    /** True if the line contains distance + gate status (old or new Arduino format). */
    public static boolean isTelemetry(String line) {
        return parseTelemetry(line) != null;
    }

    /**
     * Accepts for example:  DATA:10.2,OPEN,AUTO   or   236.2,CLOSED
     * Returns null for PONG / ACK / ERR lines and anything without a number and OPEN/CLOSED.
     */
    public static ParkingData parseTelemetry(String line) {
        if (line == null) {
            return null;
        }
        String text = line.trim().toUpperCase();
        if (text.startsWith("ACK:") || text.startsWith("ERR:") || text.equals("PONG")) {
            return null;
        }
        Matcher m = NUMBER.matcher(text);
        if (!m.find()) {
            return null;
        }
        double distance;
        try {
            distance = Double.parseDouble(m.group());
        } catch (NumberFormatException e) {
            return null;
        }
        boolean gateOpen;
        if (text.contains("CLOSED")) {
            gateOpen = false;
        } else if (text.contains("OPEN")) {
            gateOpen = true;
        } else {
            return null;
        }
        boolean autoMode = !text.contains("MANUAL");
        return new ParkingData(distance, gateOpen, autoMode);
    }

    /** Builds a telemetry line. Used by the simulator so it speaks exactly like the Arduino. */
    public static String buildTelemetry(double distanceCm, boolean gateOpen, boolean autoMode) {
        return String.format(Locale.US, "DATA:%.1f,%s,%s",
                distanceCm, gateOpen ? "OPEN" : "CLOSED", autoMode ? "AUTO" : "MANUAL");
    }
}
