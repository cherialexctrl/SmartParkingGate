package com.parking.gui;

import com.parking.connection.ParkingConnection;
import com.parking.connection.SerialConnection;
import com.parking.connection.SimulatorConnection;
import com.parking.model.ParkingData;
import com.parking.protocol.ProtocolParser;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.text.BadLocationException;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The whole dashboard: connection bar, four status cards, gate controls,
 * simulator controls and the serial monitor. MainFrame just puts this panel in a window.
 */
public class DashboardPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String SIMULATOR_NAME = "SIMULATOR";
    private static final int MAX_MONITOR_LINES = 500;
    private static final int VEHICLE_DISTANCE_CM = 10;  // "Simulate Vehicle" button
    private static final int CLEAR_DISTANCE_CM = 80;    // "Clear Vehicle" button

    // Colours: dark text on a light background; green = open/connected/safe, red = closed/disconnected/warning
    private static final Color BACKGROUND = new Color(243, 246, 250);
    private static final Color CARD_BORDER = new Color(214, 220, 228);
    private static final Color TEXT = new Color(30, 35, 45);
    private static final Color MUTED = new Color(100, 110, 125);
    private static final Color GREEN = new Color(22, 130, 60);
    private static final Color RED = new Color(197, 40, 40);
    private static final Color BLUE = new Color(37, 99, 235);
    private static final Color SLATE = new Color(90, 104, 122);
    private static final Color AMBER = new Color(200, 120, 0);

    // Connection bar
    private final JComboBox<String> portCombo = new JComboBox<>();
    private final ColorButton refreshButton = new ColorButton("Refresh Ports", SLATE, 13);
    private final ColorButton connectButton = new ColorButton("Connect", BLUE, 13);
    private final ColorButton disconnectButton = new ColorButton("Disconnect", SLATE, 13);
    private final StatusDot statusDot = new StatusDot();
    private final JLabel statusLabel = new JLabel("Disconnected");

    // Status cards
    private final Card distanceCard = new Card("DISTANCE");
    private final Card gateCard = new Card("GATE STATUS");
    private final Card vehicleCard = new Card("VEHICLE STATUS");
    private final Card modeCard = new Card("OPERATING MODE");

    // Gate controls
    private final ColorButton openButton = new ColorButton("OPEN GATE", GREEN, 20);
    private final ColorButton closeButton = new ColorButton("CLOSE GATE", RED, 20);
    private final JRadioButton autoRadio = new JRadioButton("Automatic");
    private final JRadioButton manualRadio = new JRadioButton("Manual");
    private final JLabel messageLabel = new JLabel(" ", SwingConstants.CENTER);

    // Simulator controls
    private JPanel simulatorSection;
    private final JSlider distanceSlider = new JSlider(0, 100, CLEAR_DISTANCE_CM);
    private final JLabel simValueLabel = new JLabel(CLEAR_DISTANCE_CM + " cm");
    private final ColorButton simulateVehicleButton = new ColorButton("Simulate Vehicle", RED, 13);
    private final ColorButton clearVehicleButton = new ColorButton("Clear Vehicle", GREEN, 13);
    private final JCheckBox animateCheck = new JCheckBox("Animate", true);
    private boolean sliderChangedByCode = false;

    // Serial monitor
    private final JTextArea monitorArea = new JTextArea(8, 60);
    private final JCheckBox hideDataCheck = new JCheckBox("Hide DATA lines");
    private final ColorButton clearLogButton = new ColorButton("Clear Log", SLATE, 13);
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss.SSS");

    private ParkingConnection connection;
    private boolean autoModeShown = true;

    public DashboardPanel() {
        super(new BorderLayout(0, 10));
        setBackground(BACKGROUND);
        setBorder(new EmptyBorder(14, 16, 14, 16));
        setPreferredSize(new Dimension(1000, 800));

        add(buildTop(), BorderLayout.NORTH);
        add(buildMonitor(), BorderLayout.CENTER);

        refreshPorts();
        showDisconnected();
    }

    // ==================================================================
    // Building the panel
    // ==================================================================

    private JPanel buildTop() {
        JPanel top = new JPanel(new GridBagLayout());
        top.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.weightx = 1;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.insets = new Insets(0, 0, 10, 0);

        gc.gridy = 0;
        top.add(buildHeader(), gc);
        gc.gridy = 1;
        top.add(buildCards(), gc);
        gc.gridy = 2;
        top.add(buildControls(), gc);
        gc.gridy = 3;
        simulatorSection = buildSimulator();
        top.add(simulatorSection, gc);
        return top;
    }

    private JPanel buildHeader() {
        JPanel panel = whitePanel(new BorderLayout(0, 8));

        JLabel title = new JLabel("SMART PARKING GATE SYSTEM");
        title.setFont(font(Font.BOLD, 24));
        title.setForeground(TEXT);
        panel.add(title, BorderLayout.NORTH);

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row.setOpaque(false);
        row.add(smallLabel("COM port:"));
        portCombo.setPreferredSize(new Dimension(170, 30));
        row.add(portCombo);
        row.add(refreshButton);
        row.add(connectButton);
        row.add(disconnectButton);
        row.add(Box.createHorizontalStrut(14));
        row.add(statusDot);
        statusLabel.setFont(font(Font.BOLD, 14));
        row.add(statusLabel);
        panel.add(row, BorderLayout.CENTER);

        portCombo.addActionListener(e -> updateSimulatorVisibility());
        refreshButton.addActionListener(e -> refreshPorts());
        connectButton.addActionListener(e -> connect());
        disconnectButton.addActionListener(e -> disconnect());
        return panel;
    }

    private JPanel buildCards() {
        JPanel cards = new JPanel(new GridLayout(1, 4, 12, 0));
        cards.setOpaque(false);
        cards.add(distanceCard);
        cards.add(gateCard);
        cards.add(vehicleCard);
        cards.add(modeCard);
        return cards;
    }

    private JPanel buildControls() {
        JPanel panel = whitePanel(new BorderLayout(16, 6));
        panel.add(sectionTitle("GATE CONTROLS"), BorderLayout.NORTH);

        openButton.setPreferredSize(new Dimension(250, 66));
        closeButton.setPreferredSize(new Dimension(250, 66));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 18, 6));
        buttons.setOpaque(false);
        buttons.add(openButton);
        buttons.add(closeButton);
        panel.add(buttons, BorderLayout.CENTER);

        JPanel mode = new JPanel();
        mode.setOpaque(false);
        mode.setLayout(new BoxLayout(mode, BoxLayout.Y_AXIS));
        mode.add(smallLabel("MODE SELECTION"));
        for (JRadioButton r : new JRadioButton[]{autoRadio, manualRadio}) {
            r.setOpaque(false);
            r.setFont(font(Font.PLAIN, 15));
            r.setForeground(TEXT);
            mode.add(r);
        }
        ButtonGroup group = new ButtonGroup();
        group.add(autoRadio);
        group.add(manualRadio);
        autoRadio.setSelected(true);
        panel.add(mode, BorderLayout.EAST);

        messageLabel.setFont(font(Font.BOLD, 14));
        panel.add(messageLabel, BorderLayout.SOUTH);

        // ActionListeners fire only when the USER clicks, not when the code changes the selection.
        autoRadio.addActionListener(e -> sendAndRefresh(ProtocolParser.CMD_MODE_AUTO));
        manualRadio.addActionListener(e -> sendAndRefresh(ProtocolParser.CMD_MODE_MANUAL));
        openButton.addActionListener(e -> manualCommand(ProtocolParser.CMD_OPEN));
        closeButton.addActionListener(e -> manualCommand(ProtocolParser.CMD_CLOSE));
        return panel;
    }

    private JPanel buildSimulator() {
        JPanel panel = whitePanel(new BorderLayout(0, 4));
        panel.add(sectionTitle("SIMULATOR CONTROLS"), BorderLayout.NORTH);

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        row.setOpaque(false);
        row.add(smallLabel("Distance:"));
        distanceSlider.setOpaque(false);
        distanceSlider.setMajorTickSpacing(25);
        distanceSlider.setMinorTickSpacing(5);
        distanceSlider.setPaintTicks(true);
        distanceSlider.setPaintLabels(true);
        distanceSlider.setPreferredSize(new Dimension(260, 50));
        row.add(distanceSlider);
        simValueLabel.setFont(font(Font.BOLD, 18));
        simValueLabel.setForeground(TEXT);
        simValueLabel.setPreferredSize(new Dimension(70, 28));
        row.add(simValueLabel);
        row.add(simulateVehicleButton);
        row.add(clearVehicleButton);
        animateCheck.setOpaque(false);
        animateCheck.setForeground(TEXT);
        row.add(animateCheck);
        panel.add(row, BorderLayout.CENTER);

        JLabel hint = new JLabel("Below 15 cm = vehicle detected. In AUTOMATIC mode the gate closes 2 seconds after the vehicle is gone.");
        hint.setFont(font(Font.PLAIN, 12));
        hint.setForeground(MUTED);
        panel.add(hint, BorderLayout.SOUTH);

        distanceSlider.addChangeListener(e -> {
            simValueLabel.setText(distanceSlider.getValue() + " cm");
            if (!sliderChangedByCode && simulatorActive()) {
                applySimulatedDistance(distanceSlider.getValue());
            }
        });
        simulateVehicleButton.addActionListener(e -> setSimulatedDistanceFromButton(VEHICLE_DISTANCE_CM));
        clearVehicleButton.addActionListener(e -> setSimulatedDistanceFromButton(CLEAR_DISTANCE_CM));
        animateCheck.addActionListener(e -> {
            if (simulatorActive()) {
                connection.setAnimate(animateCheck.isSelected());
            }
        });
        return panel;
    }

    private JPanel buildMonitor() {
        JPanel panel = whitePanel(new BorderLayout(0, 6));
        panel.add(sectionTitle("SERIAL MONITOR   ( -> sent to Arduino,  <- received )"), BorderLayout.NORTH);

        monitorArea.setEditable(false);
        monitorArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        monitorArea.setForeground(TEXT);
        monitorArea.setBackground(new Color(250, 251, 253));
        JScrollPane scroll = new JScrollPane(monitorArea);
        scroll.setBorder(new LineBorder(CARD_BORDER));
        panel.add(scroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        bottom.setOpaque(false);
        bottom.add(clearLogButton);
        hideDataCheck.setOpaque(false);
        hideDataCheck.setForeground(TEXT);
        bottom.add(hideDataCheck);
        panel.add(bottom, BorderLayout.SOUTH);

        clearLogButton.addActionListener(e -> monitorArea.setText(""));
        return panel;
    }

    // ---- small helpers for building ----

    private static Font font(int style, int size) {
        return new Font(Font.SANS_SERIF, style, size);
    }

    private static JPanel whitePanel(LayoutManager layout) {
        JPanel p = new JPanel(layout);
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(CARD_BORDER, 1, true), new EmptyBorder(10, 14, 12, 14)));
        return p;
    }

    private static JLabel sectionTitle(String text) {
        JLabel l = new JLabel(text);
        l.setFont(font(Font.BOLD, 12));
        l.setForeground(MUTED);
        return l;
    }

    private static JLabel smallLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(font(Font.BOLD, 13));
        l.setForeground(TEXT);
        return l;
    }

    /** A white rounded card with a small title and one big value. */
    private static class Card extends JPanel {
        private static final long serialVersionUID = 1L;
        private final JLabel valueLabel = new JLabel("--", SwingConstants.CENTER);

        Card(String title) {
            super(new BorderLayout(0, 8));
            setBackground(Color.WHITE);
            setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(CARD_BORDER, 1, true), new EmptyBorder(12, 14, 16, 14)));
            JLabel titleLabel = new JLabel(title, SwingConstants.CENTER);
            titleLabel.setFont(font(Font.BOLD, 13));
            titleLabel.setForeground(MUTED);
            valueLabel.setFont(font(Font.BOLD, 30));
            valueLabel.setPreferredSize(new Dimension(180, 56));
            add(titleLabel, BorderLayout.NORTH);
            add(valueLabel, BorderLayout.CENTER);
        }

        void set(String text, Color color) {
            valueLabel.setText(text);
            valueLabel.setForeground(color);
        }
    }

    /** A button with a solid rounded colour, so the colours look the same on every system. */
    private static class ColorButton extends JButton {
        private static final long serialVersionUID = 1L;
        private final Color base;

        ColorButton(String text, Color base, int fontSize) {
            super(text);
            this.base = base;
            setFont(font(Font.BOLD, fontSize));
            setForeground(Color.WHITE);
            setContentAreaFilled(false);
            setOpaque(false);
            setFocusPainted(false);
            setBorder(new EmptyBorder(7, 16, 7, 16));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            setForeground(enabled ? Color.WHITE : new Color(130, 136, 145));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fill;
            if (!isEnabled()) {
                fill = new Color(214, 218, 224);
            } else if (getModel().isPressed()) {
                fill = base.darker();
            } else if (getModel().isRollover()) {
                fill = base.brighter();
            } else {
                fill = base;
            }
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** The small coloured circle next to the connection text. */
    private static class StatusDot extends JComponent {
        private static final long serialVersionUID = 1L;
        private Color color = RED;

        StatusDot() {
            setPreferredSize(new Dimension(16, 16));
        }

        void setColor(Color color) {
            this.color = color;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            g2.fillOval(1, 1, getWidth() - 2, getHeight() - 2);
            g2.dispose();
        }
    }

    // ==================================================================
    // Connect / disconnect
    // ==================================================================

    private void refreshPorts() {
        String previous = (String) portCombo.getSelectedItem();
        portCombo.removeAllItems();
        portCombo.addItem(SIMULATOR_NAME);
        for (String name : SerialConnection.listPortNames()) {
            portCombo.addItem(name);
        }
        if (previous != null) {
            portCombo.setSelectedItem(previous);
        }
        updateSimulatorVisibility();
        log("Ports refreshed: " + portCombo.getItemCount() + " device(s) in the list.");
    }

    private void updateSimulatorVisibility() {
        if (simulatorSection != null) {
            simulatorSection.setVisible(SIMULATOR_NAME.equals(portCombo.getSelectedItem()));
            revalidate();
            repaint();
        }
    }

    private void connect() {
        final String selected = (String) portCombo.getSelectedItem();
        if (selected == null) {
            return;
        }
        final ParkingConnection newConnection = selected.equals(SIMULATOR_NAME)
                ? new SimulatorConnection()
                : new SerialConnection(selected);

        connectButton.setEnabled(false);
        portCombo.setEnabled(false);
        refreshButton.setEnabled(false);
        statusDot.setColor(AMBER);
        statusLabel.setText("Connecting to " + selected + " ...");
        statusLabel.setForeground(AMBER);

        // Opening a real port takes about 2 seconds, so do it outside the Swing thread.
        new Thread(() -> {
            try {
                newConnection.connect(new ParkingConnection.Listener() {
                    @Override
                    public void onLineReceived(String line) {
                        SwingUtilities.invokeLater(() -> handleLine(newConnection, line));
                    }

                    @Override
                    public void onConnectionLost(String reason) {
                        SwingUtilities.invokeLater(() -> handleConnectionLost(newConnection, reason));
                    }
                });
                SwingUtilities.invokeLater(() -> onConnected(newConnection, selected));
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> {
                    showDisconnected();
                    log("ERROR: " + e.getMessage());
                    JOptionPane.showMessageDialog(this, e.getMessage(), "Connection failed",
                            JOptionPane.ERROR_MESSAGE);
                });
            }
        }, "connect").start();
    }

    private void onConnected(ParkingConnection newConnection, String name) {
        connection = newConnection;
        statusDot.setColor(GREEN);
        statusLabel.setText("Connected to " + name);
        statusLabel.setForeground(GREEN);
        connectButton.setEnabled(false);
        disconnectButton.setEnabled(true);
        portCombo.setEnabled(false);
        refreshButton.setEnabled(false);
        openButton.setEnabled(true);
        closeButton.setEnabled(true);
        autoRadio.setEnabled(true);
        manualRadio.setEnabled(true);
        setSimulatorControlsEnabled(connection.supportsDistanceControl());
        if (connection.supportsDistanceControl()) {
            animateCheck.setSelected(true);
        }
        log("Connected to " + name + ".");
        send(ProtocolParser.CMD_PING);
        send(ProtocolParser.CMD_STATUS);
    }

    private void disconnect() {
        if (connection != null) {
            connection.disconnect();
            connection = null;
        }
        showDisconnected();
        log("Disconnected.");
    }

    /** Stops the connection; called when the window is closed. */
    public void shutdown() {
        if (connection != null) {
            connection.disconnect();
            connection = null;
        }
    }

    private void handleConnectionLost(ParkingConnection lostConnection, String reason) {
        if (connection != lostConnection) {
            return; // an old connection that was already closed
        }
        connection.disconnect();
        connection = null;
        showDisconnected();
        log("ERROR: " + reason);
        JOptionPane.showMessageDialog(this, reason, "Connection lost", JOptionPane.WARNING_MESSAGE);
    }

    /** Puts every control into the "not connected" state. */
    private void showDisconnected() {
        statusDot.setColor(RED);
        statusLabel.setText("Disconnected");
        statusLabel.setForeground(RED);
        connectButton.setEnabled(true);
        disconnectButton.setEnabled(false);
        portCombo.setEnabled(true);
        refreshButton.setEnabled(true);

        distanceCard.set("-- cm", MUTED);
        gateCard.set("--", MUTED);
        vehicleCard.set("--", MUTED);
        modeCard.set("--", MUTED);
        messageLabel.setText(" ");
        openButton.setEnabled(false);
        closeButton.setEnabled(false);
        autoRadio.setEnabled(false);
        manualRadio.setEnabled(false);
        autoRadio.setSelected(true);
        autoModeShown = true;
        setSimulatorControlsEnabled(false);
    }

    // ==================================================================
    // Sending and receiving
    // ==================================================================

    private void send(String command) {
        if (connection == null || !connection.isConnected()) {
            return;
        }
        try {
            connection.sendLine(command);
            log("-> " + command);
        } catch (IOException e) {
            handleConnectionLost(connection, "Could not send data: " + e.getMessage());
        }
    }

    /** Sends a command and then asks for fresh data, so the cards update immediately. */
    private void sendAndRefresh(String command) {
        send(command);
        send(ProtocolParser.CMD_STATUS);
    }

    /** OPEN / CLOSE only make sense in MANUAL mode, so switch to it first if needed. */
    private void manualCommand(String command) {
        if (connection == null) {
            return;
        }
        if (autoModeShown) {
            autoModeShown = false;
            manualRadio.setSelected(true);
            send(ProtocolParser.CMD_MODE_MANUAL);
        }
        sendAndRefresh(command);
    }

    private void handleLine(ParkingConnection source, String line) {
        if (source != connection) {
            return; // a message from a connection that is already closed
        }
        boolean isData = ProtocolParser.isTelemetry(line);
        if (!(isData && hideDataCheck.isSelected())) {
            log("<- " + line);
        }

        if (isData) {
            ParkingData data = ProtocolParser.parseTelemetry(line);
            if (data != null) {
                updateDashboard(data);
            }
        } else if (line.equals(ProtocolParser.RESP_ERR_OBSTACLE)) {
            showMessage("WARNING: obstacle detected - the gate cannot close!", RED);
        } else if (line.equals(ProtocolParser.RESP_ERR_INVALID)) {
            showMessage("The Arduino did not understand the command.", AMBER);
        } else if (line.equals(ProtocolParser.RESP_ACK_CLOSE) || line.equals(ProtocolParser.RESP_ACK_OPEN)
                || line.equals(ProtocolParser.RESP_ACK_MODE_AUTO)) {
            showMessage(" ", TEXT);
        }
    }

    private void updateDashboard(ParkingData data) {
        boolean vehicle = data.isVehicleDetected();
        distanceCard.set(String.format(Locale.US, "%.1f cm", data.getDistanceCm()), TEXT);
        gateCard.set(data.isGateOpen() ? "OPEN" : "CLOSED", data.isGateOpen() ? GREEN : RED);
        vehicleCard.set(vehicle ? "DETECTED" : "NOT DETECTED", vehicle ? RED : GREEN);
        modeCard.set(data.isAutoMode() ? "AUTOMATIC" : "MANUAL", BLUE);

        autoModeShown = data.isAutoMode();
        autoRadio.setSelected(data.isAutoMode());
        manualRadio.setSelected(!data.isAutoMode());

        if (!vehicle && messageLabel.getText().startsWith("WARNING")) {
            showMessage(" ", TEXT);   // the obstacle is gone
        }
    }

    private void showMessage(String text, Color color) {
        messageLabel.setText(text);
        messageLabel.setForeground(color);
    }

    // ==================================================================
    // Simulator controls
    // ==================================================================

    private boolean simulatorActive() {
        return connection != null && connection.supportsDistanceControl();
    }

    private void setSimulatorControlsEnabled(boolean enabled) {
        distanceSlider.setEnabled(enabled);
        simulateVehicleButton.setEnabled(enabled);
        clearVehicleButton.setEnabled(enabled);
        animateCheck.setEnabled(enabled);
    }

    private void applySimulatedDistance(int cm) {
        connection.setSimulatedDistance(cm);   // the simulator also sends fresh data right away
        animateCheck.setSelected(false);
    }

    private void setSimulatedDistanceFromButton(int cm) {
        if (!simulatorActive()) {
            return;
        }
        sliderChangedByCode = true;
        distanceSlider.setValue(cm);
        sliderChangedByCode = false;
        applySimulatedDistance(cm);
    }

    // ==================================================================
    // Serial monitor
    // ==================================================================

    private void log(String text) {
        monitorArea.append(timeFormat.format(new Date()) + "  " + text + "\n");
        if (monitorArea.getLineCount() > MAX_MONITOR_LINES) {
            try {
                monitorArea.replaceRange("", 0, monitorArea.getLineEndOffset(100));
            } catch (BadLocationException e) {
                monitorArea.setText("");
            }
        }
        monitorArea.setCaretPosition(monitorArea.getDocument().getLength());
    }
}
