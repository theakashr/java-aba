package smarthome.ui;

import smarthome.model.SmartHomeState;
import smarthome.model.SmartHomeState.NavSection;
import smarthome.ui.components.RoundedPanel;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Quick Actions card with 4 tinted interactive action tiles:
 * View Appliances, Check Energy, Set Schedule, and Settings.
 */
public class QuickActionsPanel extends RoundedPanel {

    private interface TileIconPainter {
        void paint(Graphics2D g2, int x, int y, int size);
    }

    public QuickActionsPanel(final SmartHomeState state) {
        super(20);
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(11, 12, 12, 12));
        setShadowSize(6);
        setMinimumSize(new Dimension(190, 120));
        setPreferredSize(new Dimension(250, 148));
        setGradientColors(new Color(255, 255, 255, 245), new Color(247, 251, 255, 242));

        // Header
        JPanel header = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.applyQualityHints(g2);
                VectorArt.drawStarIcon(g2, 0, (getHeight() - 16) / 2, 16, Theme.AMBER_LIGHT);
                g2.setFont(Theme.bold(13.5f));
                g2.setColor(Theme.TEXT_PRIMARY);
                int ty = (getHeight() - g2.getFontMetrics().getHeight()) / 2 + g2.getFontMetrics().getAscent();
                g2.drawString("Quick Actions", 21, ty);
                g2.dispose();
            }
        };
        header.setOpaque(false);
        header.setPreferredSize(new Dimension(0, 24));
        add(header, BorderLayout.NORTH);

        JPanel tilesGrid = new JPanel(new GridLayout(1, 4, 6, 0));
        tilesGrid.setOpaque(false);

        tilesGrid.add(createTile(
                "View", "Appliances",
                new Color(244, 241, 255), new Color(233, 229, 255), new Color(216, 210, 250),
                new TileIconPainter() {
                    @Override
                    public void paint(Graphics2D g2, int x, int y, int size) {
                        VectorArt.drawNavIcon(g2, NavSection.DASHBOARD, x, y, size, Theme.PURPLE_ACCENT);
                    }
                },
                new Runnable() {
                    @Override
                    public void run() {
                        state.setActiveSection(NavSection.APPLIANCES);
                    }
                }));

        tilesGrid.add(createTile(
                "Check", "Energy",
                new Color(239, 253, 244), new Color(220, 249, 231), new Color(192, 238, 210),
                new TileIconPainter() {
                    @Override
                    public void paint(Graphics2D g2, int x, int y, int size) {
                        VectorArt.drawBarChartIcon(g2, x, y, size, Theme.GREEN_ON);
                    }
                },
                new Runnable() {
                    @Override
                    public void run() {
                        state.setActiveSection(NavSection.ENERGY);
                    }
                }));

        tilesGrid.add(createTile(
                "Set", "Schedule",
                new Color(255, 251, 235), new Color(254, 242, 200), new Color(248, 224, 160),
                new TileIconPainter() {
                    @Override
                    public void paint(Graphics2D g2, int x, int y, int size) {
                        VectorArt.drawCalendarIcon(g2, x, y, size, Theme.AMBER_LIGHT);
                    }
                },
                new Runnable() {
                    @Override
                    public void run() {
                        state.setActiveSection(NavSection.SCHEDULER);
                    }
                }));

        tilesGrid.add(createTile(
                "Settings", "",
                new Color(239, 246, 255), new Color(220, 235, 254), new Color(195, 218, 252),
                new TileIconPainter() {
                    @Override
                    public void paint(Graphics2D g2, int x, int y, int size) {
                        VectorArt.drawGearIcon(g2, x, y, size, Theme.PRIMARY_BLUE);
                    }
                },
                new Runnable() {
                    @Override
                    public void run() {
                        state.setActiveSection(NavSection.SETTINGS);
                    }
                }));

        add(tilesGrid, BorderLayout.CENTER);

        final JPanel viewAppliancesTile = (JPanel) tilesGrid.getComponent(0);
        final JPanel checkEnergyTile = (JPanel) tilesGrid.getComponent(1);
        final JPanel setScheduleTile = (JPanel) tilesGrid.getComponent(2);
        final JPanel settingsTile = (JPanel) tilesGrid.getComponent(3);

        final Runnable refreshTooltips = new Runnable() {
            @Override
            public void run() {
                viewAppliancesTile.setToolTipText(String.format("Manage appliances (%d W active load)", state.getTotalCurrentWatts()));
                checkEnergyTile.setToolTipText(String.format("Simulated usage: %.2f kWh (≈ %s)", state.getTotalEnergyKwh(), state.getFormattedCost()));
                int enabledSchedules = 0;
                for (smarthome.model.Schedule item : state.getSchedules()) {
                    if (item.isEnabled()) {
                        enabledSchedules++;
                    }
                }
                setScheduleTile.setToolTipText(enabledSchedules + " active schedule(s)");
                settingsTile.setToolTipText("Simulation: " + (state.isSimulationActive() ? "Active" : "Paused") + " • Currency: " + state.getCurrencySymbol());
            }
        };
        refreshTooltips.run();
        state.addListener(new SmartHomeState.StateListener() {
            @Override
            public void onStateChanged() {
                refreshTooltips.run();
            }
        });
    }

    private JPanel createTile(final String line1, final String line2,
                              final Color topBg, final Color botBg, final Color hoverBorder,
                              final TileIconPainter iconPainter, final Runnable onClick) {
        final RoundedPanel tile = new RoundedPanel(14) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.applyQualityHints(g2);

                int w = getWidth();
                int h = getHeight();
                int iconSize = Math.min(26, Math.max(20, Math.round(h * 0.25f)));
                int iconY = Math.max(10, Math.round(h * 0.17f));
                iconPainter.paint(g2, (w - iconSize) / 2, iconY, iconSize);

                float fontSize = w < 58 ? 9.6f : (w < 68 ? 10.4f : 11.2f);
                g2.setFont(Theme.bold(fontSize));
                FontMetrics fm = g2.getFontMetrics();
                while (fontSize > 8.2f && (fm.stringWidth(line1) > w - 6 || fm.stringWidth(line2) > w - 6)) {
                    fontSize -= 0.4f;
                    g2.setFont(Theme.bold(fontSize));
                    fm = g2.getFontMetrics();
                }

                g2.setColor(Theme.TEXT_PRIMARY);
                int textStartY = iconY + iconSize + 15;
                g2.drawString(line1, (w - fm.stringWidth(line1)) / 2, textStartY);
                if (!line2.isEmpty()) {
                    g2.drawString(line2, (w - fm.stringWidth(line2)) / 2, textStartY + 13);
                }

                g2.dispose();
            }
        };
        tile.setDrawShadow(false);
        tile.setGradientColors(topBg, botBg);
        tile.setBorderColor(new Color(235, 240, 250));
        tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        tile.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                tile.setBorderColor(hoverBorder);
                tile.setGradientColors(topBg.brighter(), botBg);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                tile.setBorderColor(new Color(235, 240, 250));
                tile.setGradientColors(topBg, botBg);
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (onClick != null) {
                    onClick.run();
                }
            }
        });

        return tile;
    }
}
