package smarthome.ui;

import smarthome.ui.components.GradientButton;
import smarthome.ui.components.RoundedPanel;
import smarthome.ui.components.StatusBadge;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Reusable base card for appliance control panels (Light, Fan, AC) with consistent
 * header, status badge, custom body container, and Turn ON / Turn OFF action buttons.
 */
public abstract class ApplianceControlCard extends RoundedPanel {

    private final StatusBadge statusBadge;
    private final String title;
    private final boolean showHeaderArrow;
    private Runnable onNavigateDetails;

    protected ApplianceControlCard(String title, boolean showHeaderArrow) {
        super(20);
        this.title = title;
        this.showHeaderArrow = showHeaderArrow;
        setLayout(new BorderLayout(0, 4));
        setBorder(BorderFactory.createEmptyBorder(11, 15, 12, 15));
        setShadowSize(6);
        setGradientColors(new Color(255, 255, 255, 245), new Color(246, 250, 255, 242));

        // Header
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setPreferredSize(new Dimension(0, 24));

        JPanel leftHeader = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.applyQualityHints(g2);
                drawHeaderIcon(g2, 0, (getHeight() - 20) / 2, 20);
                g2.setFont(Theme.bold(15f));
                g2.setColor(Theme.TEXT_PRIMARY);
                int ty = (getHeight() - g2.getFontMetrics().getHeight()) / 2 + g2.getFontMetrics().getAscent();
                g2.drawString(ApplianceControlCard.this.title, 28, ty);
                g2.dispose();
            }
        };
        leftHeader.setOpaque(false);
        leftHeader.setPreferredSize(new Dimension(170, 24));
        header.add(leftHeader, BorderLayout.WEST);

        JPanel rightHeader = new JPanel();
        rightHeader.setOpaque(false);
        rightHeader.setLayout(new BoxLayout(rightHeader, BoxLayout.X_AXIS));
        statusBadge = new StatusBadge(StatusBadge.Mode.ON);
        rightHeader.add(statusBadge);

        if (showHeaderArrow) {
            rightHeader.add(Box.createHorizontalStrut(6));
            JPanel arrowBtn = new JPanel() {
                @Override
                protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    Graphics2D g2 = (Graphics2D) g.create();
                    VectorArt.drawArrowRight(g2, getWidth() / 2, getHeight() / 2, 11, Theme.TEXT_MUTED);
                    g2.dispose();
                }
            };
            arrowBtn.setOpaque(false);
            arrowBtn.setPreferredSize(new Dimension(18, 22));
            arrowBtn.setMaximumSize(new Dimension(18, 22));
            arrowBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            arrowBtn.addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (onNavigateDetails != null) {
                        onNavigateDetails.run();
                    }
                }
            });
            rightHeader.add(arrowBtn);
        }

        header.add(rightHeader, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // Footer Turn ON / Turn OFF buttons
        JPanel footer = new JPanel(new GridLayout(1, 2, 10, 0));
        footer.setOpaque(false);
        footer.setPreferredSize(new Dimension(0, 34));

        GradientButton turnOnBtn = new GradientButton("Turn ON", GradientButton.Style.PRIMARY_BLUE,
                new GradientButton.IconPainter() {
                    @Override
                    public void paint(Graphics2D g2, int x, int y, int size, Color color) {
                        VectorArt.drawPowerIcon(g2, x, y, size, color);
                    }
                });
        turnOnBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                onTurnOn();
            }
        });

        GradientButton turnOffBtn = new GradientButton("Turn OFF", GradientButton.Style.OUTLINE_WHITE,
                new GradientButton.IconPainter() {
                    @Override
                    public void paint(Graphics2D g2, int x, int y, int size, Color color) {
                        VectorArt.drawPowerIcon(g2, x, y, size, color);
                    }
                });
        turnOffBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                onTurnOff();
            }
        });

        footer.add(turnOnBtn);
        footer.add(turnOffBtn);
        add(footer, BorderLayout.SOUTH);
    }

    protected void setBodyPanel(JPanel body) {
        add(body, BorderLayout.CENTER);
    }

    protected void updateBadge(boolean isOn) {
        statusBadge.setMode(isOn ? StatusBadge.Mode.ON : StatusBadge.Mode.OFF);
    }

    public void setOnNavigateDetails(Runnable onNavigateDetails) {
        this.onNavigateDetails = onNavigateDetails;
    }

    protected abstract void drawHeaderIcon(Graphics2D g2, int x, int y, int size);

    protected abstract void onTurnOn();

    protected abstract void onTurnOff();
}
