package com.parking;

import com.parking.gui.MainFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Program entry point. Starts the Swing window on the Swing thread.
 */
public class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception e) {
                // If the system look and feel is not available, Java's default is used.
            }
            new MainFrame().setVisible(true);
        });
    }
}
