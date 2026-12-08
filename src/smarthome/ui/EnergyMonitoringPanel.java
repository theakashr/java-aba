package smarthome.ui;

import smarthome.model.SmartHomeState;
import smarthome.model.SmartHomeState.NavSection;
import smarthome.ui.components.GradientButton;
import smarthome.ui.components.RoundedPanel;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

/**
 * Energy Monitoring card combining the custom Java 2D EnergyChartPanel
 * and the mint-green Total Energy / Estimated Cost summary box.
 */
public class EnergyMonitoringPanel extends RoundedPanel {

    private final SmartHomeState state;
    private final EnergyChartPanel chartPanel;
    private final RoundedPanel statsCard;

    public EnergyMonitoringPanel(final SmartHomeState state) {
        super(20);
        this.state = state;
        setLayout(new BorderLayout(0, 6));
        setBorder(BorderFactory.createEmptyBorder(11, 13, 12, 13));
        setShadowSize(6);
        setMinimumSize(new Dimension(210, 120));
        setPreferredSize(new Dimension(280, 148));
        setGradientColors(new Color(255, 255, 255, 245), new Color(247, 251, 255, 242));

        // Header
        JPanel header = new JPanel(new BorderLayout(6, 0));
        header.setOpaque(false);
        header.setPreferredSize(new Dimension(0, 24));

        JPanel titlePanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.applyQualityHints(g2);
                VectorArt.drawLightningIcon(g2, 0, (getHeight() - 16) / 2, 16, Theme.AMBER_LIGHT);
                String t = "Energy Monitoring";
                float fs = 13.5f;
                g2.setFont(Theme.bold(fs));
                int avail = Math.max(40, getWidth() - 22);
                while (fs > 10.5f && g2.getFontMetrics().stringWidth(t) > avail) {
                    fs -= 0.5f;
                    g2.setFont(Theme.bold(fs));
                }
                g2.setColor(Theme.TEXT_PRIMARY);
                int ty = (getHeight() - g2.getFontMetrics().getHeight()) / 2 + g2.getFontMetrics().getAscent();
                g2.drawString(t, 20, ty);
                g2.dispose();
            }
        };
        titlePanel.setOpaque(false);
        titlePanel.setPreferredSize(new Dimension(145, 22));
        titlePanel.setMinimumSize(new Dimension(115, 22));
        header.add(titlePanel, BorderLayout.CENTER);

        GradientButton detailsBtn = new GradientButton("View Details →", GradientButton.Style.SUBTLE_PILL);
        detailsBtn.setFont(Theme.bold(10.5f));
        detailsBtn.setPreferredSize(new Dimension(92, 22));
        detailsBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                state.setActiveSection(NavSection.ENERGY);
            }
        });
        header.add(detailsBtn, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // Body: Chart on left + Green summary sub-card on right
        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);

        chartPanel = new EnergyChartPanel(state);

        statsCard = new RoundedPanel(14) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.applyQualityHints(g2);

                int w = getWidth();
                int h = getHeight();
                int x = 9;
                boolean compact = h < 116 || w < 142;

                // Top line: Eco leaf + Total Energy value
                int topY = compact ? 7 : 10;
                int leafSz = compact ? 13 : 16;
                VectorArt.drawEcoLeaf(g2, x, topY, leafSz, false);
                g2.setFont(Theme.regular(compact ? 10f : 10.8f));
                g2.setColor(Theme.TEXT_SECONDARY);
                g2.drawString("Total", x + leafSz + 4, topY + leafSz - 2);

                String totalStr = String.format("%.2f kWh", state.getTotalEnergyKwh());
                g2.setFont(Theme.bold(compact ? 13f : 15.5f));
                FontMetrics fmTot = g2.getFontMetrics();
                g2.setColor(Theme.GREEN_DARK);
                g2.drawString(totalStr, w - fmTot.stringWidth(totalStr) - 9, topY + leafSz - 1);

                // Appliance-wise simulated breakdown (Light, Fan, AC + % share)
                int rowStart = topY + leafSz + (compact ? 11 : 15);
                int rowStep = compact ? 11 : (h > 135 ? 15 : 13);
                float rowFont = compact ? 9.3f : 10.2f;

                drawBreakdownRow(g2, x, rowStart, w - 18, rowFont,
                        Theme.AMBER_LIGHT, "Light", state.getLightsEnergyKwh(), state.getLightsSharePercent());
                drawBreakdownRow(g2, x, rowStart + rowStep, w - 18, rowFont,
                        Theme.PRIMARY_BLUE, "Fan", state.getFanEnergyKwh(), state.getFanSharePercent());
                drawBreakdownRow(g2, x, rowStart + rowStep * 2, w - 18, rowFont,
                        Theme.CYAN_ACCENT, "AC", state.getAcEnergyKwh(), state.getAcSharePercent());

                // Divider
                int divY = rowStart + rowStep * 2 + (compact ? 6 : 8);
                g2.setColor(new Color(187, 247, 208));
                g2.drawLine(x, divY, w - 9, divY);

                // Est. Cost + current tariff
                g2.setFont(Theme.regular(compact ? 9.3f : 10.2f));
                g2.setColor(Theme.TEXT_SECONDARY);
                int costLabelY = divY + (compact ? 12 : 14);
                g2.drawString("Cost @ " + state.getFormattedTariff(), x, costLabelY);

                g2.setFont(Theme.bold(compact ? 13.5f : 15.5f));
                g2.setColor(Theme.TEXT_PRIMARY);
                String cost = "≈ " + state.getFormattedCost();
                FontMetrics fmCost = g2.getFontMetrics();
                int costY = Math.min(h - 7, costLabelY + (compact ? 2 : 3) + fmCost.getAscent());
                g2.drawString(cost, x, costY);

                g2.dispose();
            }

            private void drawBreakdownRow(Graphics2D g2, int x, int baselineY, int availW,
                                          float fontSize, Color dotColor, String name, double kwh, double pct) {
                g2.setColor(dotColor);
                g2.fillOval(x, baselineY - 6, 5, 5);
                g2.setFont(Theme.regular(fontSize));
                g2.setColor(Theme.TEXT_PRIMARY);
                g2.drawString(name, x + 8, baselineY);

                String val = availW > 128
                        ? String.format("%.2f kWh (%.0f%%)", kwh, pct)
                        : String.format("%.2f (%.0f%%)", kwh, pct);
                g2.setFont(Theme.bold(fontSize));
                FontMetrics fm = g2.getFontMetrics();
                g2.setColor(Theme.TEXT_SECONDARY);
                g2.drawString(val, x + availW - fm.stringWidth(val), baselineY);
            }
        };
        statsCard.setToolTipText("Simulated breakdown via Power (W) × Time (h) / 1000 & Cost = Energy × Tariff (not real meter data)");
        statsCard.setDrawShadow(false);
        statsCard.setGradientColors(new Color(238, 253, 243), new Color(220, 249, 231));
        statsCard.setBorderColor(new Color(194, 240, 210));
        statsCard.setPreferredSize(new Dimension(138, 106));
        statsCard.setMinimumSize(new Dimension(116, 90));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0.56;
        gbc.weighty = 1.0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.insets = new Insets(0, 0, 0, 8);
        body.add(chartPanel, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.44;
        gbc.insets = new Insets(2, 0, 2, 0);
        body.add(statsCard, gbc);

        add(body, BorderLayout.CENTER);

        state.addListener(new SmartHomeState.StateListener() {
            @Override
            public void onStateChanged() {
                statsCard.repaint();
            }
        });
    }
}
