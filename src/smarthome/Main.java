package smarthome;

import smarthome.model.PersistenceManager;
import smarthome.model.SmartHomeState;
import smarthome.ui.SmartHomeDashboard;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Application entry point for the Smart Home Appliance Controller Simulator.
 * Loads persisted application state from local user storage before opening the dashboard.
 */
public class Main {

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");

        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Fall back to default Swing Look & Feel if system LAF is unavailable
        }

        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                PersistenceManager persistence = PersistenceManager.createDefault();
                final SmartHomeState restoredState = persistence.loadApplicationState();
                final SmartHomeDashboard dashboard = new SmartHomeDashboard(restoredState);
                dashboard.setVisible(true);
                dashboard.startVoiceAssistantIfSupported();

                final String warning = persistence.consumeRecoveryWarningSummary();
                if (warning != null) {
                    JOptionPane.showMessageDialog(
                            dashboard,
                            "Some saved data required safe recovery:\n" + warning,
                            "Storage Recovery Notice",
                            JOptionPane.WARNING_MESSAGE);
                }
            }
        });
    }
}
