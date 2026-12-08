package smarthome.ui;

import smarthome.model.SmartHomeState;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;

/**
 * Light Control Card with large glowing light bulb illustration, live wattage,
 * status dot indicator, and Turn ON / Turn OFF controls.
 */
public class LightControlPanel extends ApplianceControlCard {

    private final SmartHomeState state;
    private final JPanel bulbCanvas;
    private final JPanel infoCanvas;

    public LightControlPanel(final SmartHomeState state) {
        super("Light Control", true);
        this.state = state;

        JPanel body = new JPanel(new GridLayout(1, 2, 6, 0));
        body.setOpaque(false);

        bulbCanvas = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.applyQualityHints(g2);
                int s = Math.min(getWidth(), getHeight());
                int bulbSize = Math.max(76, Math.min(122, Math.round(s * 0.94f)));
                VectorArt.drawLightBulbIllustration(g2, getWidth() / 2, getHeight() / 2 + 2, bulbSize, state.isAnyLightOn(), false);
                g2.dispose();
            }
        };
        bulbCanvas.setOpaque(false);
        bulbCanvas.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        bulbCanvas.setToolTipText("Click bulb to toggle Light 1");
        bulbCanvas.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                state.setLight1On(!state.isLight1On());
            }
        });

        infoCanvas = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.applyQualityHints(g2);

                int x = 8;
                int cy = getHeight() / 2;
                boolean on = state.isAnyLightOn();

                g2.setFont(Theme.regular(12f));
                g2.setColor(Theme.TEXT_SECONDARY);
                g2.drawString("Power", x, cy - 26);

                g2.setFont(Theme.bold(16f));
                g2.setColor(Theme.TEXT_PRIMARY);
                g2.drawString(state.getLightsPowerWatts() + " W", x, cy - 6);

                g2.setFont(Theme.regular(12f));
                g2.setColor(Theme.TEXT_SECONDARY);
                g2.drawString("Status", x, cy + 18);

                Color dot = on ? Theme.GREEN_ON : Theme.BADGE_OFF_BG;
                g2.setColor(new Color(dot.getRed(), dot.getGreen(), dot.getBlue(), 60));
                g2.fill(new Ellipse2D.Double(x - 1, cy + 28, 12, 12));
                g2.setColor(dot);
                g2.fill(new Ellipse2D.Double(x + 1, cy + 30, 8, 8));

                g2.setFont(Theme.bold(13.5f));
                g2.setColor(on ? Theme.GREEN_DARK : Theme.TEXT_SECONDARY);
                g2.drawString(on ? "ON" : "OFF", x + 16, cy + 39);

                g2.dispose();
            }
        };
        infoCanvas.setOpaque(false);
        infoCanvas.setPreferredSize(new Dimension(110, 100));

        body.add(bulbCanvas);
        body.add(infoCanvas);
        setBodyPanel(body);

        state.addListener(new SmartHomeState.StateListener() {
            @Override
            public void onStateChanged() {
                syncFromState();
            }
        });
        syncFromState();
    }

    private void syncFromState() {
        updateBadge(state.isAnyLightOn());
        bulbCanvas.repaint();
        infoCanvas.repaint();
    }

    @Override
    protected void drawHeaderIcon(Graphics2D g2, int x, int y, int size) {
        VectorArt.drawLightBulbIllustration(g2, x + size / 2, y + size / 2 + 1, size + 4, true, true);
    }

    @Override
    protected void onTurnOn() {
        state.setAllLightsOn(true);
    }

    @Override
    protected void onTurnOff() {
        state.setAllLightsOn(false);
    }
}
