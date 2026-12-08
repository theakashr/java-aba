package smarthome.ui;

import smarthome.model.Appliance;
import smarthome.model.Fan;
import smarthome.model.Light;
import smarthome.model.Schedule;
import smarthome.model.SmartHomeState;
import smarthome.model.SmartHomeState.NavSection;
import smarthome.ui.components.CustomToggleButton;
import smarthome.ui.components.GradientButton;
import smarthome.ui.components.RoundedPanel;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;

/**
 * Scheduled Operations card displaying upcoming and executed automated
 * appliance schedules with modern rounded rows and animated pill toggle controls.
 */
public class ScheduledOperationsPanel extends RoundedPanel {

    private final SmartHomeState state;
    private final JPanel rowsContainer;
    private int lastBuiltCount = -1;
    private final List<CustomToggleButton> rowToggles = new ArrayList<CustomToggleButton>();
    private final List<String> rowScheduleIds = new ArrayList<String>();

    public ScheduledOperationsPanel(final SmartHomeState state) {
        super(20);
        this.state = state;
        setLayout(new BorderLayout(0, 6));
        setBorder(BorderFactory.createEmptyBorder(11, 13, 12, 13));
        setShadowSize(6);
        setMinimumSize(new Dimension(200, 120));
        setPreferredSize(new Dimension(260, 148));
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
                VectorArt.drawCalendarIcon(g2, 0, (getHeight() - 16) / 2, 16, Theme.PRIMARY_BLUE);
                String t = "Scheduled Operations";
                float fs = 13.5f;
                g2.setFont(Theme.bold(fs));
                int avail = Math.max(40, getWidth() - 24);
                while (fs > 10.0f && g2.getFontMetrics().stringWidth(t) > avail) {
                    fs -= 0.4f;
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

        GradientButton viewAllBtn = new GradientButton("View All →", GradientButton.Style.SUBTLE_PILL);
        viewAllBtn.setFont(Theme.bold(10.5f));
        viewAllBtn.setPreferredSize(new Dimension(72, 22));
        viewAllBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                state.setActiveSection(NavSection.SCHEDULER);
            }
        });
        header.add(viewAllBtn, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        rowsContainer = new JPanel(new GridLayout(2, 1, 0, 6));
        rowsContainer.setOpaque(false);
        add(rowsContainer, BorderLayout.CENTER);

        rebuildRows();
        state.addListener(new SmartHomeState.StateListener() {
            @Override
            public void onStateChanged() {
                syncRows();
            }
        });
    }

    private void syncRows() {
        List<Schedule> items = state.getSchedules();
        int count = Math.min(2, items.size());
        boolean structureChanged = count != lastBuiltCount;
        if (!structureChanged) {
            for (int i = 0; i < count; i++) {
                if (!items.get(i).getId().equals(rowScheduleIds.get(i))) {
                    structureChanged = true;
                    break;
                }
            }
        }
        if (structureChanged) {
            rebuildRows();
            return;
        }
        for (int i = 0; i < count; i++) {
            CustomToggleButton btn = rowToggles.get(i);
            boolean enabled = items.get(i).isEnabled();
            if (btn.isSelected() != enabled) {
                btn.setSelected(enabled);
            }
        }
        java.util.List<String> execLog = state.getScheduler().getExecutionLog();
        if (!execLog.isEmpty()) {
            StringBuilder tip = new StringBuilder("<html><b>Recent Schedule Executions:</b>");
            int max = Math.min(5, execLog.size());
            for (int i = 0; i < max; i++) {
                tip.append("<br>• ").append(execLog.get(i));
            }
            tip.append("</html>");
            setToolTipText(tip.toString());
        } else {
            String lastBanner = state.getLastScheduleExecutionMessage();
            if (lastBanner != null && !lastBanner.isEmpty()) {
                setToolTipText("Latest automated execution: " + lastBanner);
            }
        }
        rowsContainer.repaint();
    }

    private void rebuildRows() {
        rowsContainer.removeAll();
        rowToggles.clear();
        rowScheduleIds.clear();
        List<Schedule> items = state.getSchedules();
        int count = Math.min(2, items.size());
        lastBuiltCount = count;
        for (int i = 0; i < count; i++) {
            Schedule s = items.get(i);
            rowScheduleIds.add(s.getId());
            rowsContainer.add(createScheduleRow(s));
        }
        rowsContainer.revalidate();
        rowsContainer.repaint();
    }

    private JPanel createScheduleRow(final Schedule item) {
        final String scheduleId = item.getId();
        RoundedPanel row = new RoundedPanel(14);
        row.setDrawShadow(false);
        row.setGradientColors(new Color(249, 251, 255), new Color(243, 247, 253));
        row.setBorderColor(new Color(224, 232, 245));
        row.setLayout(new GridBagLayout());
        row.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        row.setMinimumSize(new Dimension(160, 38));

        JPanel iconPanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.applyQualityHints(g2);
                Schedule current = state.getScheduler().findById(scheduleId);
                Appliance app = current != null ? state.getManager().findById(current.getApplianceId()) : null;
                int cx = getWidth() / 2;
                int cy = getHeight() / 2;
                if (app instanceof Light) {
                    VectorArt.drawLightBulbIllustration(g2, cx, cy + 2, 28, true, true);
                } else if (app instanceof Fan) {
                    VectorArt.drawFanIllustration(g2, cx, cy, 26, false, 0.25, true);
                } else {
                    VectorArt.drawSnowflake(g2, cx, cy, 10, Theme.PRIMARY_BLUE);
                }
                g2.dispose();
            }
        };
        iconPanel.setOpaque(false);
        iconPanel.setPreferredSize(new Dimension(32, 32));
        iconPanel.setMinimumSize(new Dimension(30, 30));

        JPanel textPanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.applyQualityHints(g2);

                Schedule current = state.getScheduler().findById(scheduleId);
                if (current == null) {
                    g2.dispose();
                    return;
                }

                int h = getHeight();
                g2.setFont(Theme.bold(12f));
                g2.setColor(Theme.TEXT_PRIMARY);
                g2.drawString(current.getName(), 2, Math.max(12, h / 2 - 2));

                g2.setFont(Theme.regular(10.5f));
                g2.setColor(current.isCompleted() ? Theme.GREEN_DARK : Theme.TEXT_SECONDARY);
                g2.drawString(current.getDashboardSubtitle(), 2, Math.min(h - 3, h / 2 + 12));

                g2.dispose();
            }
        };
        textPanel.setOpaque(false);
        textPanel.setPreferredSize(new Dimension(120, 32));
        textPanel.setMinimumSize(new Dimension(95, 30));

        final CustomToggleButton toggle = new CustomToggleButton(item.isEnabled());
        rowToggles.add(toggle);
        toggle.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                state.toggleSchedule(scheduleId);
            }
        });

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.insets = new Insets(0, 0, 0, 8);
        row.add(iconPanel, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.insets = new Insets(0, 0, 0, 8);
        row.add(textPanel, gbc);

        gbc.gridx = 2;
        gbc.weightx = 0.0;
        gbc.fill = GridBagConstraints.NONE;
        gbc.insets = new Insets(0, 0, 0, 0);
        row.add(toggle, gbc);

        return row;
    }
}
