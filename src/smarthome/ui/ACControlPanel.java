package smarthome.ui;

import smarthome.model.ACMode;
import smarthome.model.SmartHomeState;

import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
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
 * AC Control Card with split AC unit & animated airflow streams,
 * temperature stepper (16°C-30°C), mode selector (COOL/HEAT/FAN/AUTO),
 * and Turn ON / Turn OFF controls.
 */
public class ACControlPanel extends ApplianceControlCard {

    private final SmartHomeState state;
    private final JPanel acCanvas;
    private final TempControlWidget tempWidget;
    private final ModeSelectorWidget modeWidget;
    private double wavePhase = 0.0;
    private final Timer waveTimer;

    public ACControlPanel(final SmartHomeState state) {
        super("AC Control", false);
        this.state = state;

        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);

        acCanvas = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.applyQualityHints(g2);
                int w = Math.max(78, Math.min(getWidth() - 10, 144));
                int h = Math.max(70, Math.min(getHeight() - 6, 110));
                VectorArt.drawACIllustration(g2, getWidth() / 2, getHeight() / 2 + 2, w, h,
                        state.isAcOn(), state.getAcMode(), wavePhase, false);
                g2.dispose();
            }
        };
        acCanvas.setOpaque(false);
        acCanvas.setPreferredSize(new Dimension(112, 92));
        acCanvas.setMinimumSize(new Dimension(88, 74));

        JPanel controlsCol = new JPanel(new GridLayout(2, 1, 0, 3));
        controlsCol.setOpaque(false);
        tempWidget = new TempControlWidget();
        modeWidget = new ModeSelectorWidget();
        controlsCol.add(tempWidget);
        controlsCol.add(modeWidget);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0.50;
        gbc.weighty = 1.0;
        gbc.fill = GridBagConstraints.BOTH;
        body.add(acCanvas, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.50;
        gbc.insets = new Insets(0, 6, 0, 0);
        body.add(controlsCol, gbc);

        setBodyPanel(body);

        waveTimer = new Timer(55, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                wavePhase += 0.14;
                acCanvas.repaint();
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
        boolean on = state.isAcOn();
        updateBadge(on);
        if (on && !waveTimer.isRunning()) {
            waveTimer.start();
        } else if (!on && waveTimer.isRunning()) {
            waveTimer.stop();
        }
        acCanvas.repaint();
        tempWidget.repaint();
        modeWidget.repaint();
    }

    @Override
    protected void drawHeaderIcon(Graphics2D g2, int x, int y, int size) {
        VectorArt.drawSnowflake(g2, x + size / 2, y + size / 2, size / 2 - 1, Theme.PRIMARY_BLUE);
    }

    @Override
    protected void onTurnOn() {
        state.setAcOn(true);
    }

    @Override
    protected void onTurnOff() {
        state.setAcOn(false);
    }

    private class TempControlWidget extends JPanel {
        private boolean hoverUp = false;
        private boolean hoverDown = false;

        TempControlWidget() {
            setOpaque(false);
            setPreferredSize(new Dimension(122, 42));
            setMinimumSize(new Dimension(102, 38));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText("Click upper/lower arrow to adjust target temperature");

            MouseAdapter adapter = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    updateHover(e.getX(), e.getY());
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hoverUp = false;
                    hoverDown = false;
                    repaint();
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    int h = getHeight();
                    int boxH = Math.max(24, Math.min(28, h - 15));
                    int boxY = h - boxH - 1;
                    if (e.getY() >= boxY && e.getY() <= boxY + boxH) {
                        if (e.getY() < boxY + boxH / 2) {
                            state.trySetAcTemperature(ACControlPanel.this, state.getAcTemperature() + 1);
                        } else {
                            state.trySetAcTemperature(ACControlPanel.this, state.getAcTemperature() - 1);
                        }
                    }
                }
            };
            addMouseListener(adapter);
            addMouseMotionListener(adapter);
        }

        private void updateHover(int mx, int my) {
            int h = getHeight();
            int boxH = Math.max(24, Math.min(28, h - 15));
            int boxY = h - boxH - 1;
            boolean inSteppers = mx >= getWidth() - 30 && my >= boxY && my <= boxY + boxH;
            hoverUp = inSteppers && my < boxY + boxH / 2;
            hoverDown = inSteppers && my >= boxY + boxH / 2;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.applyQualityHints(g2);

            int w = getWidth();
            int h = getHeight();
            int boxH = Math.max(24, Math.min(28, h - 15));
            int boxY = h - boxH - 1;

            g2.setFont(Theme.regular(11f));
            g2.setColor(Theme.TEXT_SECONDARY);
            g2.drawString("Temperature", 2, Math.max(10, boxY - 4));

            RoundRectangle2D box = new RoundRectangle2D.Double(1, boxY, w - 2, boxH, 9, 9);
            g2.setColor(Color.WHITE);
            g2.fill(box);
            g2.setStroke(new BasicStroke(1.05f));
            g2.setColor(new Color(214, 224, 238));
            g2.draw(box);

            VectorArt.drawThermometerIcon(g2, 8, boxY + (boxH - 16) / 2, 16);

            g2.setFont(Theme.bold(13f));
            g2.setColor(Theme.TEXT_PRIMARY);
            String temp = state.getAcTemperature() + " °C";
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(temp, 28, boxY + (boxH - fm.getHeight()) / 2 + fm.getAscent());

            // Up & Down micro steppers on right
            int cx = w - 14;
            VectorArt.drawChevron(g2, cx, boxY + boxH / 2 - 4, 7, true, hoverUp ? Theme.PRIMARY_BLUE : Theme.TEXT_SECONDARY);
            VectorArt.drawChevron(g2, cx, boxY + boxH / 2 + 5, 7, false, hoverDown ? Theme.PRIMARY_BLUE : Theme.TEXT_SECONDARY);

            g2.dispose();
        }
    }

    private class ModeSelectorWidget extends JPanel {
        private boolean hovered = false;

        ModeSelectorWidget() {
            setOpaque(false);
            setPreferredSize(new Dimension(122, 42));
            setMinimumSize(new Dimension(102, 38));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText("Click to select AC mode");

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    showModePopup();
                }
            });
        }

        private void showModePopup() {
            JPopupMenu menu = new JPopupMenu();
            for (final ACMode mode : ACMode.values()) {
                JMenuItem item = new JMenuItem(mode.getLabel());
                item.setFont(state.getAcMode() == mode ? Theme.bold(12f) : Theme.regular(12f));
                item.addActionListener(new ActionListener() {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        state.trySetAcMode(ACControlPanel.this, mode);
                    }
                });
                menu.add(item);
            }
            menu.show(this, 2, getHeight() - 2);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.applyQualityHints(g2);

            int w = getWidth();
            int h = getHeight();
            int boxH = Math.max(24, Math.min(28, h - 15));
            int boxY = h - boxH - 1;

            g2.setFont(Theme.regular(11f));
            g2.setColor(Theme.TEXT_SECONDARY);
            g2.drawString("Mode", 2, Math.max(10, boxY - 4));

            RoundRectangle2D box = new RoundRectangle2D.Double(1, boxY, w - 2, boxH, 9, 9);
            g2.setColor(hovered ? new Color(246, 250, 255) : Color.WHITE);
            g2.fill(box);
            g2.setStroke(new BasicStroke(1.05f));
            g2.setColor(hovered ? Theme.PRIMARY_BLUE_LIGHT : new Color(214, 224, 238));
            g2.draw(box);

            ACMode mode = state.getAcMode();
            int icX = 16;
            int icY = boxY + boxH / 2;
            switch (mode) {
                case COOL:
                    VectorArt.drawSnowflake(g2, icX, icY, 6, Theme.PRIMARY_BLUE);
                    break;
                case HEAT:
                    VectorArt.drawFlameIcon(g2, icX, icY, 13, Theme.AMBER_LIGHT);
                    break;
                case FAN:
                    VectorArt.drawFanIllustration(g2, icX, icY, 13, false, 0.25, true);
                    break;
                case AUTO:
                    VectorArt.drawSparkleIcon(g2, icX, icY, 13, Theme.PURPLE_ACCENT);
                    break;
            }

            g2.setFont(Theme.bold(12.5f));
            g2.setColor(Theme.TEXT_PRIMARY);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(mode.getLabel(), 30, boxY + (boxH - fm.getHeight()) / 2 + fm.getAscent());

            VectorArt.drawChevron(g2, w - 14, boxY + boxH / 2, 8, false, Theme.TEXT_SECONDARY);

            g2.dispose();
        }
    }
}
