package smarthome.ui;

import smarthome.model.ACMode;
import smarthome.model.Appliance;
import smarthome.model.EnergyMonitor.EnergyPoint;
import smarthome.model.Schedule;
import smarthome.model.ScheduleAction;
import smarthome.model.ScheduleRepeat;
import smarthome.model.SmartHomeManager;
import smarthome.model.SmartHomeState;
import smarthome.model.SmartHomeState.NavSection;
import smarthome.ui.components.CustomToggleButton;
import smarthome.ui.components.GradientButton;
import smarthome.ui.components.RoundedPanel;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.time.DayOfWeek;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Clean secondary views linked from sidebar navigation, summary arrows, and Quick Actions.
 * Styled consistently with the glassmorphic Smart Home theme.
 */
public final class SecondaryViews {

    private SecondaryViews() {
    }

    private static JPanel createPageHeader(final SmartHomeState state, String title, String subtitle) {
        RoundedPanel header = new RoundedPanel(18);
        header.setLayout(new BorderLayout());
        header.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
        header.setGradientColors(new Color(255, 255, 255, 245), new Color(241, 247, 255, 240));
        header.setPreferredSize(new Dimension(0, 74));

        JPanel titles = new JPanel(new GridLayout(2, 1, 0, 2));
        titles.setOpaque(false);
        JLabel t = new JLabel(title);
        t.setFont(Theme.bold(20f));
        t.setForeground(Theme.TEXT_PRIMARY);
        JLabel s = new JLabel(subtitle);
        s.setFont(Theme.regular(12.5f));
        s.setForeground(Theme.TEXT_SECONDARY);
        titles.add(t);
        titles.add(s);

        GradientButton backBtn = new GradientButton("← Back to Dashboard", GradientButton.Style.SUBTLE_PILL);
        backBtn.setFont(Theme.bold(12f));
        backBtn.setPreferredSize(new Dimension(164, 34));
        backBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                state.setActiveSection(NavSection.DASHBOARD);
            }
        });

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 8));
        right.setOpaque(false);
        right.add(backBtn);

        header.add(titles, BorderLayout.CENTER);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    public static JPanel createApplianceManagementView(final SmartHomeState state) {
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setOpaque(false);
        root.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        root.add(createPageHeader(state, "Appliance Management",
                "Manage individual smart bulbs, fan speeds, and climate settings"), BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(2, 2, 14, 14));
        grid.setOpaque(false);

        // Light 1 & Light 2 individual switches card
        RoundedPanel lightsCard = new RoundedPanel(18);
        lightsCard.setLayout(new BorderLayout(0, 10));
        lightsCard.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        JLabel lTitle = new JLabel("Smart Lighting Zones");
        lTitle.setFont(Theme.bold(15.5f));
        lTitle.setForeground(Theme.TEXT_PRIMARY);
        lightsCard.add(lTitle, BorderLayout.NORTH);

        JPanel lightRows = new JPanel();
        lightRows.setOpaque(false);
        lightRows.setLayout(new BoxLayout(lightRows, BoxLayout.Y_AXIS));

        final CustomToggleButton l1Toggle = new CustomToggleButton(state.isLight1On());
        l1Toggle.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                state.setLight1On(l1Toggle.isSelected());
            }
        });
        final CustomToggleButton l2Toggle = new CustomToggleButton(state.isLight2On());
        l2Toggle.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                state.setLight2On(l2Toggle.isSelected());
            }
        });

        lightRows.add(createDeviceRow("Living Room Light 1", "LED Bulb • 10 W", l1Toggle));
        lightRows.add(Box.createVerticalStrut(10));
        lightRows.add(createDeviceRow("Bedroom Light 2", "LED Bulb • 10 W", l2Toggle));
        lightsCard.add(lightRows, BorderLayout.CENTER);

        // Live load + validation controls card
        final RoundedPanel loadCard = new RoundedPanel(18);
        loadCard.setLayout(new BorderLayout(0, 8));
        loadCard.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        JLabel loadTitle = new JLabel("Real-Time Load & Parameter Validation");
        loadTitle.setFont(Theme.bold(15f));
        loadTitle.setForeground(Theme.TEXT_PRIMARY);
        loadCard.add(loadTitle, BorderLayout.NORTH);

        final JLabel totalWattsLabel = new JLabel();
        totalWattsLabel.setFont(Theme.bold(24f));
        totalWattsLabel.setForeground(Theme.PRIMARY_BLUE);
        final JLabel breakdownLabel = new JLabel();
        breakdownLabel.setFont(Theme.regular(12.2f));
        breakdownLabel.setForeground(Theme.TEXT_SECONDARY);
        final JLabel simTelemetryLabel = new JLabel();
        simTelemetryLabel.setFont(Theme.regular(11.5f));
        simTelemetryLabel.setForeground(Theme.GREEN_DARK);

        JPanel validatorRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        validatorRow.setOpaque(false);
        final JTextField speedInput = new JTextField(String.valueOf(state.getFanSpeed()), 3);
        speedInput.setFont(Theme.regular(12f));
        GradientButton applySpeedBtn = new GradientButton("Set Speed (1-5)", GradientButton.Style.SUBTLE_PILL);
        applySpeedBtn.setFont(Theme.bold(11f));
        applySpeedBtn.setPreferredSize(new Dimension(106, 26));
        applySpeedBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                try {
                    int val = Integer.parseInt(speedInput.getText().trim());
                    state.trySetFanSpeed(loadCard, val);
                } catch (NumberFormatException ex) {
                    SmartHomeState.showValidationWarning(loadCard, "Please enter a valid whole number between 1 and 5.");
                }
            }
        });

        final JTextField tempInput = new JTextField(String.valueOf(state.getAcTemperature()), 3);
        tempInput.setFont(Theme.regular(12f));
        GradientButton applyTempBtn = new GradientButton("Set Temp (16-30)", GradientButton.Style.SUBTLE_PILL);
        applyTempBtn.setFont(Theme.bold(11f));
        applyTempBtn.setPreferredSize(new Dimension(112, 26));
        applyTempBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                try {
                    int val = Integer.parseInt(tempInput.getText().trim());
                    state.trySetAcTemperature(loadCard, val);
                } catch (NumberFormatException ex) {
                    SmartHomeState.showValidationWarning(loadCard, "Please enter a valid whole temperature between 16°C and 30°C.");
                }
            }
        });
        validatorRow.add(speedInput);
        validatorRow.add(applySpeedBtn);
        validatorRow.add(tempInput);
        validatorRow.add(applyTempBtn);

        JPanel loadBody = new JPanel();
        loadBody.setOpaque(false);
        loadBody.setLayout(new BoxLayout(loadBody, BoxLayout.Y_AXIS));
        loadBody.add(Box.createVerticalStrut(4));
        loadBody.add(totalWattsLabel);
        loadBody.add(Box.createVerticalStrut(5));
        loadBody.add(breakdownLabel);
        loadBody.add(Box.createVerticalStrut(5));
        loadBody.add(simTelemetryLabel);
        loadBody.add(Box.createVerticalStrut(10));
        loadBody.add(validatorRow);
        loadCard.add(loadBody, BorderLayout.CENTER);

        // Reusable Fan and AC cards for direct adjustment
        FanControlPanel fanCopy = new FanControlPanel(state);
        ACControlPanel acCopy = new ACControlPanel(state);

        grid.add(lightsCard);
        grid.add(loadCard);
        grid.add(fanCopy);
        grid.add(acCopy);

        final Runnable syncLoadText = new Runnable() {
            @Override
            public void run() {
                if (l1Toggle.isSelected() != state.isLight1On()) {
                    l1Toggle.setSelected(state.isLight1On());
                }
                if (l2Toggle.isSelected() != state.isLight2On()) {
                    l2Toggle.setSelected(state.isLight2On());
                }
                if (!speedInput.isFocusOwner()) {
                    String sp = String.valueOf(state.getFanSpeed());
                    if (!sp.equals(speedInput.getText())) {
                        speedInput.setText(sp);
                    }
                }
                if (!tempInput.isFocusOwner()) {
                    String tp = String.valueOf(state.getAcTemperature());
                    if (!tp.equals(tempInput.getText())) {
                        tempInput.setText(tp);
                    }
                }
                totalWattsLabel.setText(state.getTotalCurrentWatts() + " W Active Draw");
                breakdownLabel.setText(String.format("Lights: %d W  •  Fan: %d W  •  AC: %d W",
                        state.getLightsPowerWatts(),
                        state.getFanSummaryPowerWatts(),
                        state.getAcPowerWatts()));
                StringBuilder sb = new StringBuilder("Simulated Energy: ");
                for (Appliance a : state.getManager().getAppliances()) {
                    sb.append(String.format("%s %.3f kWh (%s)  ",
                            a.getApplianceType(), a.getEnergyConsumptionKwh(), a.getFormattedOperatingDuration()));
                }
                simTelemetryLabel.setText("<html>" + sb.toString() + "</html>");
            }
        };

        state.addListener(new SmartHomeState.StateListener() {
            @Override
            public void onStateChanged() {
                syncLoadText.run();
            }
        });
        syncLoadText.run();

        root.add(grid, BorderLayout.CENTER);
        return root;
    }

    private static JPanel createDeviceRow(String name, String subtitle, CustomToggleButton toggle) {
        RoundedPanel row = new RoundedPanel(14);
        row.setDrawShadow(false);
        row.setGradientColors(new Color(249, 251, 255), new Color(242, 246, 253));
        row.setBorderColor(new Color(224, 232, 245));
        row.setLayout(new BorderLayout(10, 0));
        row.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JPanel text = new JPanel(new GridLayout(2, 1, 0, 1));
        text.setOpaque(false);
        JLabel n = new JLabel(name);
        n.setFont(Theme.bold(13.5f));
        n.setForeground(Theme.TEXT_PRIMARY);
        JLabel sub = new JLabel(subtitle);
        sub.setFont(Theme.regular(11.5f));
        sub.setForeground(Theme.TEXT_SECONDARY);
        text.add(n);
        text.add(sub);

        row.add(text, BorderLayout.CENTER);
        row.add(toggle, BorderLayout.EAST);
        return row;
    }

    public static JPanel createEnergyDetailView(final SmartHomeState state) {
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setOpaque(false);
        root.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        root.add(createPageHeader(state, "Energy Monitoring & Cost Estimation",
                "Simulated appliance-wise usage, tariff calculation, and hourly trend"), BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setOpaque(false);

        // Top 4 breakdown KPI cards: Light, Fan, AC, Total & Cost
        JPanel breakdownGrid = new JPanel(new GridLayout(1, 4, 12, 0));
        breakdownGrid.setOpaque(false);
        breakdownGrid.setPreferredSize(new Dimension(0, 96));

        final SummaryCard lightEnergyCard = new SummaryCard("Lights Energy", "0.05 kWh", "Share: 3% • 10 W",
                Theme.SUMMARY_LIGHT_TOP, Theme.SUMMARY_LIGHT_BOTTOM,
                new SummaryCard.IconRenderer() {
                    @Override
                    public void draw(Graphics2D g2, int cx, int cy, int size) {
                        VectorArt.drawLightBulbIllustration(g2, cx, cy + 2, size, state.isAnyLightOn(), true);
                    }
                });
        lightEnergyCard.setOnClick(new Runnable() {
            @Override
            public void run() {
                state.setActiveSection(NavSection.APPLIANCES);
            }
        });

        final SummaryCard fanEnergyCard = new SummaryCard("Fan Energy", "0.20 kWh", "Share: 14% • 0 W",
                Theme.SUMMARY_FAN_TOP, Theme.SUMMARY_FAN_BOTTOM,
                new SummaryCard.IconRenderer() {
                    @Override
                    public void draw(Graphics2D g2, int cx, int cy, int size) {
                        VectorArt.drawFanIllustration(g2, cx, cy, size, state.isFanOn(), 0.25, true);
                    }
                });
        fanEnergyCard.setOnClick(new Runnable() {
            @Override
            public void run() {
                state.setActiveSection(NavSection.APPLIANCES);
            }
        });

        final SummaryCard acEnergyCard = new SummaryCard("AC Energy", "1.20 kWh", "Share: 83% • 1200 W",
                Theme.SUMMARY_AC_TOP, Theme.SUMMARY_AC_BOTTOM,
                new SummaryCard.IconRenderer() {
                    @Override
                    public void draw(Graphics2D g2, int cx, int cy, int size) {
                        VectorArt.drawACIllustration(g2, cx + 2, cy, size - 2, size, state.isAcOn(), state.getAcMode(), 0.4, true);
                    }
                });
        acEnergyCard.setOnClick(new Runnable() {
            @Override
            public void run() {
                state.setActiveSection(NavSection.APPLIANCES);
            }
        });

        final SummaryCard totalCostCard = new SummaryCard("Total & Est. Cost", "1.45 kWh", "≈ ₹17.40 @ ₹12/kWh",
                Theme.SUMMARY_ENERGY_TOP, Theme.SUMMARY_ENERGY_BOTTOM,
                new SummaryCard.IconRenderer() {
                    @Override
                    public void draw(Graphics2D g2, int cx, int cy, int size) {
                        VectorArt.drawEcoLeaf(g2, cx - size / 2, cy - size / 2, size, true);
                    }
                });
        totalCostCard.setAnalyticsAction(true);
        totalCostCard.setOnClick(new Runnable() {
            @Override
            public void run() {
                state.setActiveSection(NavSection.SETTINGS);
            }
        });

        breakdownGrid.add(lightEnergyCard);
        breakdownGrid.add(fanEnergyCard);
        breakdownGrid.add(acEnergyCard);
        breakdownGrid.add(totalCostCard);

        RoundedPanel chartWrapper = new RoundedPanel(20);
        chartWrapper.setLayout(new BorderLayout(12, 8));
        chartWrapper.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        JLabel h = new JLabel("Simulated Energy Timeline (kWh) — Click any point to inspect");
        h.setFont(Theme.bold(14.5f));
        h.setForeground(Theme.TEXT_PRIMARY);
        chartWrapper.add(h, BorderLayout.NORTH);
        chartWrapper.add(new EnergyChartPanel(state), BorderLayout.CENTER);

        JPanel footBox = new JPanel();
        footBox.setOpaque(false);
        footBox.setLayout(new BoxLayout(footBox, BoxLayout.Y_AXIS));
        final JLabel summaryFoot = new JLabel();
        summaryFoot.setFont(Theme.bold(12.5f));
        summaryFoot.setForeground(Theme.GREEN_DARK);
        final JLabel perApplianceFoot = new JLabel();
        perApplianceFoot.setFont(Theme.regular(11.5f));
        perApplianceFoot.setForeground(Theme.TEXT_SECONDARY);
        JLabel simNotice = new JLabel("Simulation Notice: Values use Energy = Power (W) × Time (h) / 1000 and Cost = Energy × Tariff (not real electrical meter readings).");
        simNotice.setFont(Theme.regular(10.8f));
        simNotice.setForeground(Theme.TEXT_MUTED);
        footBox.add(summaryFoot);
        footBox.add(Box.createVerticalStrut(3));
        footBox.add(perApplianceFoot);
        footBox.add(Box.createVerticalStrut(2));
        footBox.add(simNotice);
        chartWrapper.add(footBox, BorderLayout.SOUTH);

        final Runnable refreshEnergyView = new Runnable() {
            @Override
            public void run() {
                lightEnergyCard.setValues(
                        String.format("%.2f kWh", state.getLightsEnergyKwh()),
                        String.format("%.0f%% share • %d W", state.getLightsSharePercent(), state.getLightsPowerWatts()));
                fanEnergyCard.setValues(
                        String.format("%.2f kWh", state.getFanEnergyKwh()),
                        String.format("%.0f%% share • %d W", state.getFanSharePercent(), state.getFanSummaryPowerWatts()));
                acEnergyCard.setValues(
                        String.format("%.2f kWh", state.getAcEnergyKwh()),
                        String.format("%.0f%% share • %d W", state.getAcSharePercent(), state.getAcPowerWatts()));
                totalCostCard.setValues(
                        String.format("%.2f kWh", state.getTotalEnergyKwh()),
                        "≈ " + state.getFormattedCost() + " @ " + state.getFormattedTariff());

                java.util.List<EnergyPoint> pts = state.getHourlyEnergy();
                int idx = state.getSelectedChartIndex();
                String pointText = (idx >= 0 && idx < pts.size())
                        ? String.format("%s (%.3f kWh)", pts.get(idx).getTimeLabel(), pts.get(idx).getKwh())
                        : "N/A";
                summaryFoot.setText(String.format("Selected Point: %s   |   Active Devices: %d/%d (%d W)   |   Tariff: %s   |   Est. Cost: %s",
                        pointText, state.getActiveAppliancesCount(), state.getTotalAppliancesCount(),
                        state.getTotalCurrentWatts(), state.getFormattedTariff(), state.getFormattedCost()));

                StringBuilder bd = new StringBuilder("Appliance Usage: ");
                for (Appliance a : state.getManager().getAppliances()) {
                    bd.append(String.format("%s [%s]: %.3f kWh (%s)   ",
                            a.getName(), a.getState().getLabel(), a.getEnergyConsumptionKwh(), a.getFormattedOperatingDuration()));
                }
                perApplianceFoot.setText(bd.toString());
            }
        };
        state.addListener(new SmartHomeState.StateListener() {
            @Override
            public void onStateChanged() {
                refreshEnergyView.run();
            }
        });
        refreshEnergyView.run();

        content.add(breakdownGrid, BorderLayout.NORTH);
        content.add(chartWrapper, BorderLayout.CENTER);
        root.add(content, BorderLayout.CENTER);
        return root;
    }

    public static JPanel createSchedulerView(final SmartHomeState state) {
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setOpaque(false);
        root.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        root.add(createPageHeader(state, "Smart Appliance Scheduler",
                "Automate Light, Fan, and AC actions using the simulation clock"), BorderLayout.NORTH);

        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);

        final RoundedPanel listCard = new RoundedPanel(20);
        listCard.setLayout(new BorderLayout(0, 8));
        listCard.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        JPanel listTop = new JPanel(new BorderLayout(0, 3));
        listTop.setOpaque(false);
        JLabel lTitle = new JLabel("Configured Schedules");
        lTitle.setFont(Theme.bold(15.5f));
        lTitle.setForeground(Theme.TEXT_PRIMARY);
        final JLabel statusBanner = new JLabel();
        statusBanner.setFont(Theme.regular(11.5f));
        statusBanner.setForeground(Theme.PRIMARY_BLUE_DARK);
        listTop.add(lTitle, BorderLayout.NORTH);
        listTop.add(statusBanner, BorderLayout.SOUTH);
        listCard.add(listTop, BorderLayout.NORTH);

        final JPanel rowsPanel = new JPanel();
        rowsPanel.setOpaque(false);
        rowsPanel.setLayout(new BoxLayout(rowsPanel, BoxLayout.Y_AXIS));

        JScrollPane scrollPane = new JScrollPane(rowsPanel);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getVerticalScrollBar().setUnitIncrement(14);
        listCard.add(scrollPane, BorderLayout.CENTER);

        // Right-hand Add / Edit schedule form
        final RoundedPanel formCard = new RoundedPanel(20);
        formCard.setLayout(new BorderLayout(0, 10));
        formCard.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        final JLabel formTitle = new JLabel("Create New Schedule");
        formTitle.setFont(Theme.bold(15.5f));
        formTitle.setForeground(Theme.TEXT_PRIMARY);
        formCard.add(formTitle, BorderLayout.NORTH);

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

        final JTextField nameField = new JTextField("Morning Light");
        nameField.setFont(Theme.regular(12.5f));

        final List<Appliance> appliances = state.getManager().getAppliances();
        String[] appNames = new String[appliances.size()];
        for (int i = 0; i < appliances.size(); i++) {
            appNames[i] = appliances.get(i).getName();
        }
        final JComboBox<String> applianceBox = new JComboBox<String>(appNames);
        applianceBox.setFont(Theme.regular(12.5f));

        final JComboBox<String> actionBox = new JComboBox<String>(new String[]{"Turn ON", "Turn OFF"});
        actionBox.setFont(Theme.regular(12.5f));

        JPanel timePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        timePanel.setOpaque(false);
        final JTextField hourField = new JTextField("10", 3);
        hourField.setFont(Theme.bold(12.5f));
        final JTextField minuteField = new JTextField("30", 3);
        minuteField.setFont(Theme.bold(12.5f));
        final JComboBox<String> amPmBox = new JComboBox<String>(new String[]{"AM", "PM"});
        amPmBox.setFont(Theme.regular(12.5f));
        timePanel.add(hourField);
        timePanel.add(new JLabel(":"));
        timePanel.add(minuteField);
        timePanel.add(amPmBox);

        final JComboBox<String> repeatBox = new JComboBox<String>(new String[]{"Once", "Every Day (Daily)", "Specific Weekdays"});
        repeatBox.setFont(Theme.regular(12.5f));

        final JPanel weekdaysPanel = new JPanel(new GridLayout(2, 4, 2, 1));
        weekdaysPanel.setOpaque(false);
        final Map<DayOfWeek, JCheckBox> dayChecks = new EnumMap<DayOfWeek, JCheckBox>(DayOfWeek.class);
        String[] shortDays = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
        DayOfWeek[] dows = DayOfWeek.values();
        for (int i = 0; i < dows.length; i++) {
            JCheckBox cb = new JCheckBox(shortDays[i]);
            cb.setOpaque(false);
            cb.setFont(Theme.regular(10.8f));
            cb.setEnabled(false);
            dayChecks.put(dows[i], cb);
            weekdaysPanel.add(cb);
        }

        repeatBox.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                boolean isWeekdays = repeatBox.getSelectedIndex() == 2;
                for (JCheckBox cb : dayChecks.values()) {
                    cb.setEnabled(isWeekdays);
                }
            }
        });

        final String[] editingIdHolder = new String[]{null};
        final GradientButton submitBtn = new GradientButton("Add Schedule", GradientButton.Style.PRIMARY_BLUE);
        submitBtn.setPreferredSize(new Dimension(140, 32));
        final GradientButton cancelEditBtn = new GradientButton("Cancel", GradientButton.Style.OUTLINE_WHITE);
        cancelEditBtn.setPreferredSize(new Dimension(88, 32));
        cancelEditBtn.setVisible(false);

        final Runnable resetForm = new Runnable() {
            @Override
            public void run() {
                editingIdHolder[0] = null;
                formTitle.setText("Create New Schedule");
                submitBtn.setText("Add Schedule");
                cancelEditBtn.setVisible(false);
                nameField.setText("Morning Light");
                applianceBox.setSelectedIndex(0);
                actionBox.setSelectedIndex(0);
                hourField.setText("10");
                minuteField.setText("30");
                amPmBox.setSelectedItem("AM");
                repeatBox.setSelectedIndex(0);
                for (JCheckBox cb : dayChecks.values()) {
                    cb.setSelected(false);
                    cb.setEnabled(false);
                }
            }
        };

        cancelEditBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                resetForm.run();
            }
        });

        submitBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String schedName = nameField.getText() == null ? "" : nameField.getText().trim();
                int appIdx = applianceBox.getSelectedIndex();
                if (appIdx < 0 || appIdx >= appliances.size()) {
                    SmartHomeState.showValidationWarning(formCard, "Please select an appliance.");
                    return;
                }
                String targetAppId = appliances.get(appIdx).getId();
                ScheduleAction action = actionBox.getSelectedIndex() == 0 ? ScheduleAction.ON : ScheduleAction.OFF;

                int hour12;
                int min;
                try {
                    hour12 = Integer.parseInt(hourField.getText().trim());
                    min = Integer.parseInt(minuteField.getText().trim());
                } catch (NumberFormatException ex) {
                    SmartHomeState.showValidationWarning(formCard, "Please enter numeric Hour (1-12) and Minute (00-59) values.");
                    return;
                }
                if (hour12 < 1 || hour12 > 12) {
                    SmartHomeState.showValidationWarning(formCard, "Hour in 12-hour format must be between 1 and 12 (received: " + hour12 + ").");
                    return;
                }
                if (min < 0 || min > 59) {
                    SmartHomeState.showValidationWarning(formCard, "Minute must be between 0 and 59 (received: " + min + ").");
                    return;
                }

                boolean isPm = "PM".equals(amPmBox.getSelectedItem());
                int hour24 = (hour12 % 12) + (isPm ? 12 : 0);

                int rIdx = repeatBox.getSelectedIndex();
                ScheduleRepeat repeat = rIdx == 1 ? ScheduleRepeat.DAILY
                        : (rIdx == 2 ? ScheduleRepeat.WEEKDAYS : ScheduleRepeat.ONCE);

                Set<DayOfWeek> selectedDays = EnumSet.noneOf(DayOfWeek.class);
                if (repeat == ScheduleRepeat.WEEKDAYS) {
                    for (Map.Entry<DayOfWeek, JCheckBox> entry : dayChecks.entrySet()) {
                        if (entry.getValue().isSelected()) {
                            selectedDays.add(entry.getKey());
                        }
                    }
                }

                boolean ok;
                if (editingIdHolder[0] == null) {
                    ok = state.tryCreateSchedule(formCard, schedName, targetAppId, action,
                            hour24, min, repeat, selectedDays, true);
                } else {
                    ok = state.tryEditSchedule(formCard, editingIdHolder[0], schedName, targetAppId, action,
                            hour24, min, repeat, selectedDays, true);
                }
                if (ok) {
                    resetForm.run();
                }
            }
        });

        form.add(labeledField("Schedule Name", nameField));
        form.add(Box.createVerticalStrut(5));
        form.add(labeledField("Appliance", applianceBox));
        form.add(Box.createVerticalStrut(5));
        form.add(labeledField("Action", actionBox));
        form.add(Box.createVerticalStrut(5));
        form.add(labeledField("Scheduled Time (12h)", timePanel));
        form.add(Box.createVerticalStrut(5));
        form.add(labeledField("Repeat", repeatBox));
        form.add(Box.createVerticalStrut(3));
        form.add(weekdaysPanel);
        form.add(Box.createVerticalStrut(8));

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        btnRow.setOpaque(false);
        btnRow.add(submitBtn);
        btnRow.add(cancelEditBtn);
        form.add(btnRow);

        JScrollPane formScroll = new JScrollPane(form);
        formScroll.setOpaque(false);
        formScroll.getViewport().setOpaque(false);
        formScroll.setBorder(BorderFactory.createEmptyBorder());
        formScroll.getVerticalScrollBar().setUnitIncrement(12);
        formCard.add(formScroll, BorderLayout.CENTER);

        final int[] lastSignature = new int[]{-1};
        final Runnable refreshList = new Runnable() {
            @Override
            public void run() {
                String lastExec = state.getLastScheduleExecutionMessage();
                String execPart = (lastExec == null || lastExec.isEmpty())
                        ? "Waiting for scheduled trigger"
                        : lastExec;
                String clockPrefix = state.isLiveClockEnabled() ? "Live Clock: " : "Sim Clock: ";
                statusBanner.setText(clockPrefix + state.getSimulatedDayAndDateTime() + "  |  " + execPart);

                java.util.List<String> execLog = state.getScheduler().getExecutionLog();
                if (!execLog.isEmpty()) {
                    StringBuilder tip = new StringBuilder("<html><b>Recent Schedule Executions:</b>");
                    int maxEntries = Math.min(8, execLog.size());
                    for (int i = 0; i < maxEntries; i++) {
                        tip.append("<br>• ").append(execLog.get(i));
                    }
                    tip.append("</html>");
                    statusBanner.setToolTipText(tip.toString());
                } else {
                    statusBanner.setToolTipText("No scheduled actions have executed yet.");
                }

                List<Schedule> current = state.getSchedules();
                int sig = current.size() * 31;
                for (Schedule s : current) {
                    sig = sig * 17 + s.getId().hashCode() + (int) s.getUpdatedAtMillis()
                            + (s.isEnabled() ? 3 : 5) + (s.isCompleted() ? 7 : 11)
                            + (s.getLastExecutedDateKey() == null ? 0 : s.getLastExecutedDateKey().hashCode());
                }
                if (sig == lastSignature[0]) {
                    return;
                }
                lastSignature[0] = sig;

                rowsPanel.removeAll();
                for (final Schedule item : current) {
                    Appliance targetApp = state.getManager().findById(item.getApplianceId());
                    String appLabel = targetApp != null ? targetApp.getName() : item.getApplianceId();

                    RoundedPanel row = new RoundedPanel(14);
                    row.setDrawShadow(false);
                    row.setGradientColors(new Color(249, 251, 255), new Color(242, 246, 253));
                    row.setBorderColor(new Color(224, 232, 245));
                    row.setLayout(new BorderLayout(8, 4));
                    row.setBorder(BorderFactory.createEmptyBorder(9, 12, 9, 12));
                    row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));

                    JPanel textCol = new JPanel();
                    textCol.setOpaque(false);
                    textCol.setLayout(new BoxLayout(textCol, BoxLayout.Y_AXIS));
                    JLabel titleLbl = new JLabel(item.getName() + "  [" + item.getStatusLabel() + "]");
                    titleLbl.setFont(Theme.bold(13f));
                    titleLbl.setForeground(item.isCompleted() ? Theme.GREEN_DARK : Theme.TEXT_PRIMARY);
                    JLabel detailLbl = new JLabel(String.format("%s • %s • %s • %s",
                            appLabel, item.getAction().getLabel(), item.getFormattedTime(), item.getRepeatSummary()));
                    detailLbl.setFont(Theme.regular(11.3f));
                    detailLbl.setForeground(Theme.TEXT_SECONDARY);
                    textCol.add(titleLbl);
                    textCol.add(Box.createVerticalStrut(2));
                    textCol.add(detailLbl);

                    JPanel actionsCol = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 4));
                    actionsCol.setOpaque(false);

                    final CustomToggleButton toggle = new CustomToggleButton(item.isEnabled());
                    toggle.addActionListener(new ActionListener() {
                        @Override
                        public void actionPerformed(ActionEvent e) {
                            state.toggleSchedule(item.getId());
                        }
                    });
                    actionsCol.add(toggle);

                    if (item.getRepeat() == ScheduleRepeat.ONCE && item.isCompleted()) {
                        GradientButton resetBtn = new GradientButton("Reset", GradientButton.Style.SUBTLE_PILL);
                        resetBtn.setFont(Theme.bold(10.5f));
                        resetBtn.setPreferredSize(new Dimension(54, 24));
                        resetBtn.addActionListener(new ActionListener() {
                            @Override
                            public void actionPerformed(ActionEvent e) {
                                state.resetCompletedSchedule(item.getId());
                            }
                        });
                        actionsCol.add(resetBtn);
                    }

                    GradientButton editBtn = new GradientButton("Edit", GradientButton.Style.SUBTLE_PILL);
                    editBtn.setFont(Theme.bold(10.5f));
                    editBtn.setPreferredSize(new Dimension(48, 24));
                    editBtn.addActionListener(new ActionListener() {
                        @Override
                        public void actionPerformed(ActionEvent e) {
                            editingIdHolder[0] = item.getId();
                            formTitle.setText("Edit Schedule");
                            submitBtn.setText("Save Changes");
                            cancelEditBtn.setVisible(true);
                            nameField.setText(item.getName());
                            for (int idx = 0; idx < appliances.size(); idx++) {
                                if (appliances.get(idx).getId().equals(item.getApplianceId())) {
                                    applianceBox.setSelectedIndex(idx);
                                    break;
                                }
                            }
                            actionBox.setSelectedIndex(item.getAction() == ScheduleAction.ON ? 0 : 1);
                            int h24 = item.getHour24();
                            int h12 = h24 % 12;
                            if (h12 == 0) {
                                h12 = 12;
                            }
                            hourField.setText(String.valueOf(h12));
                            minuteField.setText(String.format("%02d", item.getMinute()));
                            amPmBox.setSelectedItem(h24 >= 12 ? "PM" : "AM");
                            repeatBox.setSelectedIndex(item.getRepeat() == ScheduleRepeat.DAILY ? 1
                                    : (item.getRepeat() == ScheduleRepeat.WEEKDAYS ? 2 : 0));
                            Set<DayOfWeek> days = item.getWeekdays();
                            for (Map.Entry<DayOfWeek, JCheckBox> entry : dayChecks.entrySet()) {
                                entry.getValue().setEnabled(item.getRepeat() == ScheduleRepeat.WEEKDAYS);
                                entry.getValue().setSelected(days.contains(entry.getKey()));
                            }
                        }
                    });

                    GradientButton delBtn = new GradientButton("Delete", GradientButton.Style.OUTLINE_WHITE);
                    delBtn.setFont(Theme.bold(10.5f));
                    delBtn.setPreferredSize(new Dimension(56, 24));
                    delBtn.addActionListener(new ActionListener() {
                        @Override
                        public void actionPerformed(ActionEvent e) {
                            if (item.getId().equals(editingIdHolder[0])) {
                                resetForm.run();
                            }
                            state.deleteSchedule(item.getId());
                        }
                    });

                    actionsCol.add(editBtn);
                    actionsCol.add(delBtn);

                    row.add(textCol, BorderLayout.CENTER);
                    row.add(actionsCol, BorderLayout.EAST);
                    rowsPanel.add(row);
                    rowsPanel.add(Box.createVerticalStrut(8));
                }
                rowsPanel.revalidate();
                rowsPanel.repaint();
            }
        };
        refreshList.run();
        state.addListener(new SmartHomeState.StateListener() {
            @Override
            public void onStateChanged() {
                refreshList.run();
            }
        });

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0.58;
        gbc.weighty = 1.0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.insets = new Insets(0, 0, 0, 12);
        body.add(listCard, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.42;
        gbc.insets = new Insets(0, 0, 0, 0);
        body.add(formCard, gbc);

        root.add(body, BorderLayout.CENTER);
        return root;
    }

    private static JPanel labeledField(String label, java.awt.Component comp) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setOpaque(false);
        JLabel l = new JLabel(label);
        l.setFont(Theme.bold(12f));
        l.setForeground(Theme.TEXT_SECONDARY);
        p.add(l, BorderLayout.NORTH);
        p.add(comp, BorderLayout.CENTER);
        return p;
    }

    public static JPanel createSettingsView(final SmartHomeState state) {
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setOpaque(false);
        root.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        root.add(createPageHeader(state, "Simulation Settings",
                "Configure electricity tariff (₹/kWh), currency, simulation speed, and clock mode"), BorderLayout.NORTH);

        final RoundedPanel card = new RoundedPanel(20);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));

        final CustomToggleButton simToggle = new CustomToggleButton(state.isSimulationActive());
        simToggle.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                state.setSimulationActive(simToggle.isSelected());
            }
        });

        final CustomToggleButton clockToggle = new CustomToggleButton(state.isLiveClockEnabled());
        clockToggle.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                state.setLiveClockEnabled(clockToggle.isSelected());
            }
        });

        // Tariff configuration row (₹ per kWh)
        RoundedPanel tariffRow = new RoundedPanel(14);
        tariffRow.setDrawShadow(false);
        tariffRow.setGradientColors(new Color(249, 251, 255), new Color(242, 246, 253));
        tariffRow.setBorderColor(new Color(224, 232, 245));
        tariffRow.setLayout(new BorderLayout(10, 0));
        tariffRow.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JPanel tariffText = new JPanel(new GridLayout(2, 1, 0, 1));
        tariffText.setOpaque(false);
        JLabel tariffTitle = new JLabel("Simulated Electricity Tariff (₹ per kWh)");
        tariffTitle.setFont(Theme.bold(13.5f));
        tariffTitle.setForeground(Theme.TEXT_PRIMARY);
        final JLabel tariffCurrentSub = new JLabel("Current Tariff: " + state.getFormattedTariff() + " • Simulated value only");
        tariffCurrentSub.setFont(Theme.regular(11.5f));
        tariffCurrentSub.setForeground(Theme.TEXT_SECONDARY);
        tariffText.add(tariffTitle);
        tariffText.add(tariffCurrentSub);

        JPanel tariffControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        tariffControls.setOpaque(false);
        final JTextField tariffField = new JTextField(String.format("%.2f", state.getRatePerKwh()), 6);
        tariffField.setFont(Theme.bold(13f));
        GradientButton applyTariffBtn = new GradientButton("Apply Tariff", GradientButton.Style.PRIMARY_BLUE);
        applyTariffBtn.setFont(Theme.bold(11.5f));
        applyTariffBtn.setPreferredSize(new Dimension(108, 30));
        applyTariffBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String raw = tariffField.getText() == null ? "" : tariffField.getText().trim();
                if (raw.isEmpty()) {
                    SmartHomeState.showValidationWarning(card, "Please enter a valid tariff amount (e.g. 12.00).");
                    tariffField.setText(String.format("%.2f", state.getRatePerKwh()));
                    return;
                }
                try {
                    double parsed = Double.parseDouble(raw);
                    if (!state.trySetRatePerKwh(card, parsed)) {
                        tariffField.setText(String.format("%.2f", state.getRatePerKwh()));
                    }
                } catch (NumberFormatException ex) {
                    SmartHomeState.showValidationWarning(card, "Invalid numeric tariff value '" + raw + "'. Please enter a number between 0 and 500.");
                    tariffField.setText(String.format("%.2f", state.getRatePerKwh()));
                }
            }
        });
        tariffControls.add(tariffField);
        tariffControls.add(applyTariffBtn);
        tariffRow.add(tariffText, BorderLayout.CENTER);
        tariffRow.add(tariffControls, BorderLayout.EAST);

        // Currency display row
        final boolean[] syncingSettingsUi = new boolean[]{false};
        final JComboBox<String> currencyBox = new JComboBox<String>(new String[]{"₹ (INR)", "$ (USD)", "€ (EUR)", "£ (GBP)"});
        currencyBox.setFont(Theme.regular(13f));
        currencyBox.setPreferredSize(new Dimension(130, 30));
        selectCurrencyItem(currencyBox, state.getCurrencySymbol());
        currencyBox.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (syncingSettingsUi[0]) {
                    return;
                }
                String sel = (String) currencyBox.getSelectedItem();
                if (sel != null) {
                    state.setCurrencySymbol(sel.substring(0, 1));
                }
            }
        });

        RoundedPanel currencyRow = new RoundedPanel(14);
        currencyRow.setDrawShadow(false);
        currencyRow.setGradientColors(new Color(249, 251, 255), new Color(242, 246, 253));
        currencyRow.setBorderColor(new Color(224, 232, 245));
        currencyRow.setLayout(new BorderLayout(10, 0));
        currencyRow.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        JLabel curLabel = new JLabel("Display Currency Symbol (Default: ₹ INR)");
        curLabel.setFont(Theme.bold(13.5f));
        curLabel.setForeground(Theme.TEXT_PRIMARY);
        JPanel curControlWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 2));
        curControlWrap.setOpaque(false);
        curControlWrap.add(currencyBox);
        currencyRow.add(curLabel, BorderLayout.CENTER);
        currencyRow.add(curControlWrap, BorderLayout.EAST);

        // Simulation speed & reset row
        RoundedPanel speedRow = new RoundedPanel(14);
        speedRow.setDrawShadow(false);
        speedRow.setGradientColors(new Color(249, 251, 255), new Color(242, 246, 253));
        speedRow.setBorderColor(new Color(224, 232, 245));
        speedRow.setLayout(new BorderLayout(10, 0));
        speedRow.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        JPanel speedTextCol = new JPanel(new GridLayout(2, 1, 0, 1));
        speedTextCol.setOpaque(false);
        JLabel speedLabel = new JLabel("Simulation Time Scale & Data Recovery");
        speedLabel.setFont(Theme.bold(13.5f));
        speedLabel.setForeground(Theme.TEXT_PRIMARY);
        JLabel storageLabel = new JLabel("Saved locally in: " + state.getStoragePathSummary());
        storageLabel.setFont(Theme.regular(10.8f));
        storageLabel.setForeground(Theme.TEXT_MUTED);
        speedTextCol.add(speedLabel);
        speedTextCol.add(storageLabel);

        JPanel speedControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        speedControls.setOpaque(false);
        final JComboBox<String> speedBox = new JComboBox<String>(new String[]{
                "15s / tick (Default)", "1m / tick", "5m / tick", "Real-Time (1s / tick)"
        });
        speedBox.setFont(Theme.regular(12f));
        selectSpeedItem(speedBox, state.getSimulationStepSeconds());
        speedBox.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (syncingSettingsUi[0]) {
                    return;
                }
                int idx = speedBox.getSelectedIndex();
                if (idx == 0) {
                    state.setSimulationStepSeconds(15.0);
                } else if (idx == 1) {
                    state.setSimulationStepSeconds(60.0);
                } else if (idx == 2) {
                    state.setSimulationStepSeconds(300.0);
                } else {
                    state.setSimulationStepSeconds(1.0);
                }
            }
        });
        GradientButton resetEnergyBtn = new GradientButton("Reset Energy", GradientButton.Style.OUTLINE_WHITE);
        resetEnergyBtn.setFont(Theme.bold(11f));
        resetEnergyBtn.setPreferredSize(new Dimension(102, 28));
        resetEnergyBtn.setToolTipText("Reset energy counters & chart history while preserving settings and schedules");
        resetEnergyBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                int choice = JOptionPane.showConfirmDialog(
                        card,
                        "Reset accumulated energy counters and chart history to zero?\nYour tariff, settings, and schedules will be preserved.",
                        "Confirm Energy Reset",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.QUESTION_MESSAGE);
                if (choice == JOptionPane.YES_OPTION) {
                    state.resetEnergySimulation();
                }
            }
        });
        GradientButton resetAllBtn = new GradientButton("Reset All", GradientButton.Style.OUTLINE_WHITE);
        resetAllBtn.setFont(Theme.bold(11f));
        resetAllBtn.setPreferredSize(new Dimension(84, 28));
        resetAllBtn.setToolTipText("Restore default appliances, energy baseline, tariff, and schedules");
        resetAllBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                int choice = JOptionPane.showConfirmDialog(
                        card,
                        "Perform a COMPLETE reset of all appliances, energy history, schedules, and settings back to factory defaults?",
                        "Confirm Complete Reset",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE);
                if (choice == JOptionPane.YES_OPTION) {
                    state.resetAllToDefaults();
                }
            }
        });
        speedControls.add(speedBox);
        speedControls.add(resetEnergyBtn);
        speedControls.add(resetAllBtn);
        speedRow.add(speedTextCol, BorderLayout.CENTER);
        speedRow.add(speedControls, BorderLayout.EAST);

        card.add(createDeviceRow("Simulation Active", "Enable or pause simulated energy accumulation & clock", simToggle));
        card.add(Box.createVerticalStrut(10));
        card.add(createDeviceRow("Use Live System Date & Time", "Switch between simulated clock and host OS clock", clockToggle));
        card.add(Box.createVerticalStrut(10));
        card.add(tariffRow);
        card.add(Box.createVerticalStrut(10));
        card.add(currencyRow);
        card.add(Box.createVerticalStrut(10));
        card.add(speedRow);
        card.add(Box.createVerticalGlue());

        state.addListener(new SmartHomeState.StateListener() {
            @Override
            public void onStateChanged() {
                syncingSettingsUi[0] = true;
                try {
                    if (simToggle.isSelected() != state.isSimulationActive()) {
                        simToggle.setSelected(state.isSimulationActive());
                    }
                    if (clockToggle.isSelected() != state.isLiveClockEnabled()) {
                        clockToggle.setSelected(state.isLiveClockEnabled());
                    }
                    if (!tariffField.isFocusOwner()) {
                        String expected = String.format("%.2f", state.getRatePerKwh());
                        if (!expected.equals(tariffField.getText())) {
                            tariffField.setText(expected);
                        }
                    }
                    selectCurrencyItem(currencyBox, state.getCurrencySymbol());
                    selectSpeedItem(speedBox, state.getSimulationStepSeconds());
                    tariffCurrentSub.setText(String.format("Current Tariff: %s • Est. Cost: %s (Simulated)",
                            state.getFormattedTariff(), state.getFormattedCost()));
                } finally {
                    syncingSettingsUi[0] = false;
                }
            }
        });

        root.add(card, BorderLayout.CENTER);
        return root;
    }

    private static void selectCurrencyItem(JComboBox<String> box, String symbol) {
        for (int i = 0; i < box.getItemCount(); i++) {
            if (box.getItemAt(i).startsWith(symbol)) {
                if (box.getSelectedIndex() != i) {
                    box.setSelectedIndex(i);
                }
                return;
            }
        }
    }

    private static void selectSpeedItem(JComboBox<String> box, double stepSec) {
        int idx = 0;
        if (Math.abs(stepSec - 60.0) < 0.5) {
            idx = 1;
        } else if (Math.abs(stepSec - 300.0) < 0.5) {
            idx = 2;
        } else if (Math.abs(stepSec - 1.0) < 0.5) {
            idx = 3;
        }
        if (box.getSelectedIndex() != idx) {
            box.setSelectedIndex(idx);
        }
    }

    public static JPanel createAboutView(final SmartHomeState state) {
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setOpaque(false);
        root.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        root.add(createPageHeader(state, "About Smart Home Simulator",
                "Native Java Swing & Java 2D Desktop Control Center"), BorderLayout.NORTH);

        RoundedPanel card = new RoundedPanel(20);
        card.setLayout(new BorderLayout(18, 12));
        card.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        JPanel logo = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                VectorArt.drawBrandHouseWifi(g2, (getWidth() - 78) / 2, 16, 78);
                g2.dispose();
            }
        };
        logo.setOpaque(false);
        logo.setPreferredSize(new Dimension(110, 110));

        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        JLabel appTitle = new JLabel("Smart Home Appliance Controller Simulator");
        appTitle.setFont(Theme.bold(19f));
        appTitle.setForeground(Theme.TEXT_PRIMARY);
        JLabel motto = new JLabel("Smarter. Greener. Better.");
        motto.setFont(Theme.bold(13.5f));
        motto.setForeground(Theme.PRIMARY_BLUE);
        JLabel desc = new JLabel("<html><body style='width:540px;color:#475569;font-size:12pt;'>"
                + "Built exclusively with native Java, Java Swing, AWT, and custom Graphics2D vector rendering. "
                + "Designed with modular state and reusable UI components ready for appliance logic, real-time telemetry, "
                + "and automated scheduling integration.</body></html>");

        info.add(appTitle);
        info.add(Box.createVerticalStrut(4));
        info.add(motto);
        info.add(Box.createVerticalStrut(12));
        info.add(desc);

        card.add(logo, BorderLayout.WEST);
        card.add(info, BorderLayout.CENTER);
        root.add(card, BorderLayout.CENTER);
        return root;
    }
}
