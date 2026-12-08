package smarthome.ui;

import smarthome.model.SmartHomeState;

import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * Fan Control Card featuring animated 4-blade circular fan with protective wire cage,
 * interactive 1..5 speed pill selector, and Turn ON / Turn OFF controls.
 */
public class FanControlPanel extends ApplianceControlCard {

    private final SmartHomeState state;
    private final JPanel fanCanvas;
    private final SpeedSelectorPanel speedSelector;
    private double bladeAngle = 0.25;
    private final Timer spinTimer;

    public FanControlPanel(final SmartHomeState state) {
        super("Fan Control", true);
        this.state = state;

        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);

        fanCanvas = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.applyQualityHints(g2);
                int s = Math.min(getWidth(), getHeight());
                int fanSize = Math.max(76, Math.min(118, Math.round(s * 0.94f)));
                VectorArt.drawFanIllustration(g2, getWidth() / 2, getHeight() / 2, fanSize,
                        state.isFanOn(), bladeAngle, false);
                g2.dispose();
            }
        };
        fanCanvas.setOpaque(false);
        fanCanvas.setPreferredSize(new Dimension(115, 110));

        speedSelector = new SpeedSelectorPanel();

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0.48;
        gbc.weighty = 1.0;
        gbc.fill = GridBagConstraints.BOTH;
        body.add(fanCanvas, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.52;
        gbc.insets = new Insets(0, 4, 0, 0);
        body.add(speedSelector, gbc);

        setBodyPanel(body);

        spinTimer = new Timer(30, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                bladeAngle += 0.09 * state.getFanSpeed();
                if (bladeAngle > Math.PI * 2) {
                    bladeAngle -= Math.PI * 2;
                }
                fanCanvas.repaint();
            }
        });

        state.addListener(new SmartHomeState.StateListener() {
            @Override
            public void onStateChanged() {
                syncFromState();
            }
        });
        syncFromState();
    }

    private void syncFromState() {
        boolean on = state.isFanOn();
        updateBadge(on);
        if (on && !spinTimer.isRunning()) {
            spinTimer.start();
        } else if (!on && spinTimer.isRunning()) {
            spinTimer.stop();
        }
        fanCanvas.repaint();
        speedSelector.repaint();
    }

    @Override
    protected void drawHeaderIcon(Graphics2D g2, int x, int y, int size) {
        VectorArt.drawFanIllustration(g2, x + size / 2, y + size / 2, size, false, 0.25, true);
    }

    @Override
    protected void onTurnOn() {
        state.setFanOn(true);
    }

    @Override
    protected void onTurnOff() {
        state.setFanOn(false);
    }

    private class SpeedSelectorPanel extends JPanel {
        private int hoveredSpeed = -1;

        SpeedSelectorPanel() {
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(145, 76));

            MouseAdapter adapter = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    int idx = hitTestSpeed(e.getX(), e.getY());
                    if (idx != hoveredSpeed) {
                        hoveredSpeed = idx;
                        repaint();
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hoveredSpeed = -1;
                    repaint();
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    int idx = hitTestSpeed(e.getX(), e.getY());
                    if (idx >= 1 && idx <= 5) {
                        state.trySetFanSpeed(FanControlPanel.this, idx);
                    }
                }
            };
            addMouseListener(adapter);
            addMouseMotionListener(adapter);
        }

        private int hitTestSpeed(int mx, int my) {
            int barX = 4;
            int barW = getWidth() - 8;
            int barH = 34;
            int barY = getHeight() / 2 - 4;
            if (mx < barX || mx > barX + barW || my < barY - 6 || my > barY + barH + 6) {
                return -1;
            }
            int cell = (mx - barX) * 5 / Math.max(1, barW);
            return Math.max(1, Math.min(5, cell + 1));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.applyQualityHints(g2);

            int w = getWidth();
            int h = getHeight();
            int barX = 4;
            int barW = Math.max(100, w - 8);
            int barH = 34;
            int barY = h / 2 - 2;

            // Label "Speed"
            g2.setFont(Theme.regular(12f));
            g2.setColor(Theme.TEXT_SECONDARY);
            FontMetrics fmLab = g2.getFontMetrics();
            String label = "Speed";
            g2.drawString(label, (w - fmLab.stringWidth(label)) / 2, barY - 10);

            // Outer pill bar
            RoundRectangle2D pill = new RoundRectangle2D.Double(barX, barY, barW, barH, 10, 10);
            g2.setColor(new Color(255, 255, 255, 240));
            g2.fill(pill);
            g2.setStroke(new BasicStroke(1.1f));
            g2.setColor(new Color(209, 219, 234));
            g2.draw(pill);

            double cellW = barW / 5.0;
            int selected = state.getFanSpeed();

            g2.setFont(Theme.bold(13f));
            FontMetrics fmNum = g2.getFontMetrics();

            for (int s = 1; s <= 5; s++) {
                double cx = barX + (s - 1) * cellW;
                if (s == selected) {
                    double pillW = cellW + 2;
                    double pillX = cx - 1;
                    double pillY = barY - 2;
                    double pillH = barH + 4;
                    g2.setColor(new Color(37, 99, 235, 45));
                    g2.fill(new RoundRectangle2D.Double(pillX, pillY + 2, pillW, pillH, 10, 10));
                    g2.setPaint(new GradientPaint((float) pillX, (float) pillY, new Color(56, 134, 248),
                            (float) (pillX + pillW), (float) (pillY + pillH), new Color(24, 90, 222)));
                    g2.fill(new RoundRectangle2D.Double(pillX, pillY, pillW, pillH, 10, 10));
                    g2.setColor(Color.WHITE);
                } else {
                    if (s == hoveredSpeed) {
                        g2.setColor(Theme.NAV_HOVER_BG);
                        g2.fill(new RoundRectangle2D.Double(cx + 2, barY + 2, cellW - 4, barH - 4, 8, 8));
                    }
                    g2.setColor(Theme.TEXT_PRIMARY);
                }

                String num = String.valueOf(s);
                int tx = (int) Math.round(cx + (cellW - fmNum.stringWidth(num)) / 2.0);
                int ty = barY + (barH - fmNum.getHeight()) / 2 + fmNum.getAscent();
                g2.drawString(num, tx, ty);
            }

            g2.dispose();
        }
    }
}
