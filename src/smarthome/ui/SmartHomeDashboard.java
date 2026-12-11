package smarthome.ui;

import smarthome.model.SmartHomeState;
import smarthome.model.SmartHomeState.NavSection;
import smarthome.voice.VoiceControlService;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;

/**
 * Main desktop window for the Smart Home Appliance Controller Simulator.
 * Assembles the frosted sidebar, overlapping banner + KPI summary cards,
 * three appliance control cards, analytics & scheduling row, and footer.
 */
public class SmartHomeDashboard extends JFrame {

    private final SmartHomeState state;
    private final VoiceControlService voiceService;
    private final CardLayout cardLayout;
    private final JPanel cardsContainer;

    private SummaryCard lightsSummary;
    private SummaryCard fanSummary;
    private SummaryCard acSummary;
    private SummaryCard energySummary;
    private SmartHome3DView view3D;
    private Timer simulationTimer;

    public SmartHomeDashboard() {
        this(new SmartHomeState());
    }

    public SmartHomeDashboard(final SmartHomeState initialState) {
        super("Smart Home Appliance Controller Simulator");
        this.state = initialState;
        this.voiceService = new VoiceControlService(initialState);

        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setIconImage(createAppIcon());

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (simulationTimer != null) {
                    simulationTimer.stop();
                }
                if (view3D != null) {
                    view3D.getCanvas3D().stopAnimation();
                }
                voiceService.dispose();
                state.saveNow();
            }
        });

        // Adaptive window sizing so the entire dashboard fits cleanly with zero scrollbars
        Rectangle usableBounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int targetW = Math.min(1380, Math.max(1060, usableBounds.width - 16));
        int targetH = Math.min(820, Math.max(596, usableBounds.height - 14));
        setSize(targetW, targetH);
        setMinimumSize(new Dimension(Math.min(1040, usableBounds.width), Math.min(585, usableBounds.height)));
        setLocationRelativeTo(null);

        // Ambient root canvas with light blue gradient and subtle botanical corners
        JPanel root = new JPanel(new BorderLayout(0, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.applyQualityHints(g2);
                int w = getWidth();
                int h = getHeight();
                g2.setPaint(new GradientPaint(0, 0, Theme.BG_TOP_LEFT, w, h, Theme.BG_BOTTOM_RIGHT));
                g2.fillRect(0, 0, w, h);
                VectorArt.drawCornerBotanicalAccents(g2, w, h);
                g2.dispose();
            }
        };
        setContentPane(root);

        SidebarPanel sidebar = new SidebarPanel(state);
        root.add(sidebar, BorderLayout.WEST);

        cardLayout = new CardLayout();
        cardsContainer = new JPanel(cardLayout);
        cardsContainer.setOpaque(false);

        view3D = new SmartHome3DView(state, voiceService);
        cardsContainer.add(buildMainDashboardView(), NavSection.DASHBOARD.name());
        cardsContainer.add(view3D, NavSection.HOME_3D.name());
        cardsContainer.add(SecondaryViews.createApplianceManagementView(state), NavSection.APPLIANCES.name());
        cardsContainer.add(SecondaryViews.createEnergyDetailView(state), NavSection.ENERGY.name());
        cardsContainer.add(SecondaryViews.createSchedulerView(state), NavSection.SCHEDULER.name());
        cardsContainer.add(SecondaryViews.createSettingsView(state), NavSection.SETTINGS.name());
        cardsContainer.add(SecondaryViews.createAboutView(state), NavSection.ABOUT.name());

        root.add(cardsContainer, BorderLayout.CENTER);

        state.addListener(new SmartHomeState.StateListener() {
            @Override
            public void onStateChanged() {
                cardLayout.show(cardsContainer, state.getActiveSection().name());
                refreshSummaryCards();
            }
        });
        refreshSummaryCards();

        // Live EDT simulation timer: advances simulated operating duration,
        // clock, and energy monitor every second when Simulation Active is enabled.
        simulationTimer = new Timer(1000, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (state.isSimulationActive()) {
                    state.tickSimulation(state.getSimulationStepSeconds());
                } else if (state.isLiveClockEnabled()) {
                    repaint();
                }
            }
        });
        simulationTimer.start();
    }

    public void startVoiceAssistantIfSupported() {
        if (voiceService != null && voiceService.isSpeechEngineSupported()) {
            voiceService.startListening();
            voiceService.speakIntroduction();
        }
    }

    @Override
    public void dispose() {
        if (simulationTimer != null) {
            simulationTimer.stop();
        }
        if (view3D != null) {
            view3D.getCanvas3D().stopAnimation();
        }
        if (voiceService != null) {
            voiceService.dispose();
        }
        super.dispose();
    }

    private BufferedImage createAppIcon() {
        BufferedImage img = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        VectorArt.drawBrandHouseWifi(g2, 4, 4, 40);
        g2.dispose();
        return img;
    }

    private JPanel buildMainDashboardView() {
        JPanel view = new JPanel(new GridBagLayout());
        view.setOpaque(false);
        view.setBorder(BorderFactory.createEmptyBorder(8, 12, 4, 14));

        // Row 0: Welcome Banner + 4 overlapping Summary Cards
        BannerPlusSummaryPanel headerPlusSummary = createBannerPlusSummary();

        // Row 1: 3 Appliance Control Cards
        JPanel controlRow = new JPanel(new GridLayout(1, 3, 12, 0));
        controlRow.setOpaque(false);
        LightControlPanel lightCard = new LightControlPanel(state);
        lightCard.setOnNavigateDetails(new Runnable() {
            @Override
            public void run() {
                state.setActiveSection(NavSection.APPLIANCES);
            }
        });
        FanControlPanel fanCard = new FanControlPanel(state);
        fanCard.setOnNavigateDetails(new Runnable() {
            @Override
            public void run() {
                state.setActiveSection(NavSection.APPLIANCES);
            }
        });
        ACControlPanel acCard = new ACControlPanel(state);
        controlRow.add(lightCard);
        controlRow.add(fanCard);
        controlRow.add(acCard);

        // Row 2: Energy Monitoring + Scheduled Operations + Quick Actions
        JPanel bottomRow = new JPanel(new GridBagLayout());
        bottomRow.setOpaque(false);
        EnergyMonitoringPanel energyPanel = new EnergyMonitoringPanel(state);
        ScheduledOperationsPanel schedulePanel = new ScheduledOperationsPanel(state);
        QuickActionsPanel quickPanel = new QuickActionsPanel(state);

        GridBagConstraints bGbc = new GridBagConstraints();
        bGbc.gridy = 0;
        bGbc.weighty = 1.0;
        bGbc.fill = GridBagConstraints.BOTH;

        bGbc.gridx = 0;
        bGbc.weightx = 0.36;
        bGbc.insets = new Insets(0, 0, 0, 10);
        bottomRow.add(energyPanel, bGbc);

        bGbc.gridx = 1;
        bGbc.weightx = 0.33;
        bGbc.insets = new Insets(0, 0, 0, 10);
        bottomRow.add(schedulePanel, bGbc);

        bGbc.gridx = 2;
        bGbc.weightx = 0.31;
        bGbc.insets = new Insets(0, 0, 0, 0);
        bottomRow.add(quickPanel, bGbc);

        // Row 3: Voice Assistant Bar + Row 4: Decorative Footer
        VoiceAssistantBar voiceBar = new VoiceAssistantBar(voiceService);
        JPanel footer = createBottomFooter();

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.BOTH;

        gbc.gridy = 0;
        gbc.weighty = 0.29;
        gbc.insets = new Insets(0, 0, 6, 0);
        view.add(headerPlusSummary, gbc);

        gbc.gridy = 1;
        gbc.weighty = 0.37;
        gbc.insets = new Insets(0, 0, 7, 0);
        view.add(controlRow, gbc);

        gbc.gridy = 2;
        gbc.weighty = 0.34;
        gbc.insets = new Insets(0, 0, 6, 0);
        view.add(bottomRow, gbc);

        gbc.gridy = 3;
        gbc.weighty = 0.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 0, 4, 0);
        view.add(voiceBar, gbc);

        gbc.gridy = 4;
        gbc.weighty = 0.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 0, 0, 0);
        view.add(footer, gbc);

        return view;
    }

    private BannerPlusSummaryPanel createBannerPlusSummary() {
        WelcomeBanner banner = new WelcomeBanner(state);

        lightsSummary = new SummaryCard("Lights", "1 / 2 ON", "Power: 10 W",
                Theme.SUMMARY_LIGHT_TOP, Theme.SUMMARY_LIGHT_BOTTOM,
                new SummaryCard.IconRenderer() {
                    @Override
                    public void draw(Graphics2D g2, int cx, int cy, int size) {
                        VectorArt.drawLightBulbIllustration(g2, cx, cy + 2, size, state.isAnyLightOn(), true);
                    }
                });
        lightsSummary.setOnClick(new Runnable() {
            @Override
            public void run() {
                state.setActiveSection(NavSection.APPLIANCES);
            }
        });

        fanSummary = new SummaryCard("Fan", "Speed: 3", "Power: 0 W",
                Theme.SUMMARY_FAN_TOP, Theme.SUMMARY_FAN_BOTTOM,
                new SummaryCard.IconRenderer() {
                    @Override
                    public void draw(Graphics2D g2, int cx, int cy, int size) {
                        VectorArt.drawFanIllustration(g2, cx, cy, size, state.isFanOn(), 0.25, true);
                    }
                });
        fanSummary.setOnClick(new Runnable() {
            @Override
            public void run() {
                state.setActiveSection(NavSection.APPLIANCES);
            }
        });

        acSummary = new SummaryCard("AC", "24 °C • COOL", "Power: 1200 W",
                Theme.SUMMARY_AC_TOP, Theme.SUMMARY_AC_BOTTOM,
                new SummaryCard.IconRenderer() {
                    @Override
                    public void draw(Graphics2D g2, int cx, int cy, int size) {
                        VectorArt.drawACIllustration(g2, cx + 2, cy, size - 2, size, state.isAcOn(), state.getAcMode(), 0.4, true);
                    }
                });
        acSummary.setOnClick(new Runnable() {
            @Override
            public void run() {
                state.setActiveSection(NavSection.APPLIANCES);
            }
        });

        energySummary = new SummaryCard("Total Energy", "1.45 kWh", "Today",
                Theme.SUMMARY_ENERGY_TOP, Theme.SUMMARY_ENERGY_BOTTOM,
                new SummaryCard.IconRenderer() {
                    @Override
                    public void draw(Graphics2D g2, int cx, int cy, int size) {
                        VectorArt.drawEcoLeaf(g2, cx - size / 2, cy - size / 2, size, true);
                    }
                });
        energySummary.setAnalyticsAction(true);
        energySummary.setOnClick(new Runnable() {
            @Override
            public void run() {
                state.setActiveSection(NavSection.ENERGY);
            }
        });

        JPanel summaryRow = new JPanel(new GridLayout(1, 4, 12, 0));
        summaryRow.setOpaque(false);
        summaryRow.add(lightsSummary);
        summaryRow.add(fanSummary);
        summaryRow.add(acSummary);
        summaryRow.add(energySummary);

        return new BannerPlusSummaryPanel(banner, summaryRow);
    }

    private void refreshSummaryCards() {
        lightsSummary.setValues(
                state.getActiveLightsCount() + " / " + state.getTotalLightsCount() + " ON",
                "Power: " + state.getLightsPowerWatts() + " W");

        fanSummary.setValues(
                "Speed: " + state.getFanSpeed(),
                "Power: " + state.getFanSummaryPowerWatts() + " W");

        acSummary.setValues(
                state.getAcTemperature() + " °C • " + state.getAcMode().getLabel(),
                "Power: " + state.getAcPowerWatts() + " W");

        energySummary.setValues(
                String.format("%.2f kWh", state.getTotalEnergyKwh()),
                "≈ " + state.getFormattedCost() + " • " + state.getActiveAppliancesCount() + " ON");
    }

    private JPanel createBottomFooter() {
        JPanel footer = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.applyQualityHints(g2);

                int w = getWidth();
                int h = getHeight();
                String text = "Smart Home  •  Control  •  Monitor  •  Save Energy";
                g2.setFont(Theme.regular(11.5f));
                FontMetrics fm = g2.getFontMetrics();
                int iconSize = 16;
                int totalW = iconSize + 7 + fm.stringWidth(text);
                int sx = (w - totalW) / 2;

                VectorArt.drawHouseOutline(g2, sx, (h - iconSize) / 2, iconSize, Theme.PRIMARY_BLUE);
                g2.setColor(Theme.TEXT_SECONDARY);
                int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(text, sx + iconSize + 7, ty);

                g2.dispose();
            }
        };
        footer.setOpaque(false);
        footer.setPreferredSize(new Dimension(0, 24));
        footer.setMinimumSize(new Dimension(0, 22));
        return footer;
    }

    /**
     * Layered container ensuring the 4 SummaryCards overlap the bottom edge of
     * the WelcomeBanner cleanly and remain responsive on window resize.
     */
    private static class BannerPlusSummaryPanel extends JLayeredPane {
        private final WelcomeBanner banner;
        private final JPanel summaryRow;

        BannerPlusSummaryPanel(WelcomeBanner banner, JPanel summaryRow) {
            this.banner = banner;
            this.summaryRow = summaryRow;
            setOpaque(false);
            setPreferredSize(new Dimension(800, 174));
            setMinimumSize(new Dimension(560, 154));
            add(banner, JLayeredPane.DEFAULT_LAYER);
            add(summaryRow, JLayeredPane.PALETTE_LAYER);
        }

        @Override
        public void doLayout() {
            int w = getWidth();
            int h = getHeight();
            int summaryH = Math.max(72, Math.min(96, Math.round(h * 0.46f)));
            int overlap = Math.max(22, Math.min(34, Math.round(summaryH * 0.34f)));
            int bannerH = Math.max(106, h - summaryH + overlap);

            banner.setBounds(0, 0, w, bannerH);
            int insetX = Math.max(12, Math.min(20, Math.round(w * 0.015f)));
            summaryRow.setBounds(insetX, bannerH - overlap, Math.max(100, w - insetX * 2), summaryH);
        }
    }
}
