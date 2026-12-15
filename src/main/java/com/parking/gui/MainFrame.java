package com.parking.gui;

import javax.swing.JFrame;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * The application window. All the actual user interface is in DashboardPanel.
 * The window can be resized freely.
 */
public class MainFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    public MainFrame() {
        super("Smart Parking Gate System");
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        final DashboardPanel dashboard = new DashboardPanel();
        setContentPane(dashboard);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                dashboard.shutdown();
            }
        });

        setMinimumSize(new Dimension(960, 720));
        pack();
        setLocationRelativeTo(null);
    }
}
