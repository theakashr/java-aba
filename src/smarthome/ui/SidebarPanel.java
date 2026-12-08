package smarthome.ui;

import smarthome.model.SmartHomeState;
import smarthome.model.SmartHomeState.NavSection;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.EnumMap;
import java.util.Map;

/**
 * Fixed-width frosted sidebar with Smart Home branding, active-glow navigation items,
 * and bottom eco motto.
 */
public class SidebarPanel extends JPanel {

    private final SmartHomeState state;
    private final Map<NavSection, NavItemButton> navButtons = new EnumMap<NavSection, NavItemButton>(NavSection.class);

    public SidebarPanel(SmartHomeState state) {
        this.state = state;
        setPreferredSize(new Dimension(206, 0));
        setMinimumSize(new Dimension(192, 0));
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(16, 12, 16, 12));
        setOpaque(false);

        add(createBrandingHeader());
        add(Box.createVerticalStrut(18));

        for (NavSection section : NavSection.values()) {
            NavItemButton btn = new NavItemButton(section);
            navButtons.put(section, btn);
            add(btn);
            add(Box.createVerticalStrut(6));
        }

        add(Box.createVerticalGlue());
        add(createEcoFooter());

        state.addListener(new SmartHomeState.StateListener() {
            @Override
            public void onStateChanged() {
                refreshSelection();
            }
        });
        refreshSelection();
    }

    private JPanel createBrandingHeader() {
        JPanel header = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.applyQualityHints(g2);

                int w = getWidth();
                int logoSize = 48;
                VectorArt.drawBrandHouseWifi(g2, (w - logoSize) / 2, 2, logoSize);

                g2.setFont(Theme.bold(20f));
                g2.setColor(Theme.TEXT_PRIMARY);
                String title = "Smart Home";
                FontMetrics fmTitle = g2.getFontMetrics();
                g2.drawString(title, (w - fmTitle.stringWidth(title)) / 2, 74);

                g2.setFont(Theme.regular(11.2f));
                g2.setColor(Theme.TEXT_SECONDARY);
                String sub = "Smarter. Greener. Better.";
                FontMetrics fmSub = g2.getFontMetrics();
                g2.drawString(sub, (w - fmSub.stringWidth(sub)) / 2, 92);

                g2.dispose();
            }
        };
        header.setOpaque(false);
        header.setPreferredSize(new Dimension(196, 102));
        header.setMaximumSize(new Dimension(220, 102));
        header.setAlignmentX(CENTER_ALIGNMENT);
        return header;
    }

    private JPanel createEcoFooter() {
        JPanel footer = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.applyQualityHints(g2);

                int w = getWidth();
                int leafSize = 36;
                VectorArt.drawEcoLeaf(g2, (w - leafSize) / 2, 0, leafSize, true);

                g2.setFont(Theme.bold(12.2f));
                g2.setColor(Theme.TEXT_PRIMARY);
                String l1 = "Save Energy,";
                String l2 = "Save Tomorrow";
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(l1, (w - fm.stringWidth(l1)) / 2, 50);
                g2.drawString(l2, (w - fm.stringWidth(l2)) / 2, 66);

                g2.dispose();
            }
        };
        footer.setOpaque(false);
        footer.setPreferredSize(new Dimension(196, 76));
        footer.setMaximumSize(new Dimension(220, 76));
        footer.setAlignmentX(CENTER_ALIGNMENT);
        return footer;
    }

    private void refreshSelection() {
        NavSection active = state.getActiveSection();
        for (Map.Entry<NavSection, NavItemButton> entry : navButtons.entrySet()) {
            entry.getValue().setActive(entry.getKey() == active);
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.applyQualityHints(g2);

        int w = getWidth();
        int h = getHeight();

        // Frosted sidebar gradient
        g2.setPaint(new GradientPaint(0, 0, Theme.SIDEBAR_TOP, 0, h, Theme.SIDEBAR_BOTTOM));
        g2.fillRect(0, 0, w, h);

        // Soft decorative cyan-green wave glow at very bottom-left
        Path2D wave = new Path2D.Double();
        wave.moveTo(0, h - 55);
        wave.curveTo(w * 0.35, h - 22, w * 0.65, h - 42, w, h - 8);
        wave.lineTo(w, h);
        wave.lineTo(0, h);
        wave.closePath();
        g2.setPaint(new GradientPaint(0, h - 55, new Color(56, 189, 248, 42),
                w, h, new Color(34, 197, 94, 24)));
        g2.fill(wave);

        // Small decorative plant leaves in very bottom-left corner
        g2.setPaint(new GradientPaint(8, h - 48, new Color(34, 197, 94, 175),
                26, h - 10, new Color(21, 128, 61, 190)));
        Path2D sprout1 = new Path2D.Double();
        sprout1.moveTo(12, h - 2);
        sprout1.curveTo(2, h - 20, 8, h - 38, 22, h - 44);
        sprout1.curveTo(28, h - 26, 22, h - 10, 12, h - 2);
        g2.fill(sprout1);

        Path2D sprout2 = new Path2D.Double();
        sprout2.moveTo(16, h - 2);
        sprout2.curveTo(20, h - 22, 34, h - 32, 46, h - 30);
        sprout2.curveTo(40, h - 16, 28, h - 6, 16, h - 2);
        g2.fill(sprout2);

        // Right divider border + soft shadow
        g2.setColor(new Color(30, 64, 128, 12));
        g2.fillRect(w - 3, 0, 3, h);
        g2.setColor(Theme.SIDEBAR_BORDER);
        g2.setStroke(new BasicStroke(1f));
        g2.drawLine(w - 1, 0, w - 1, h);

        g2.dispose();
        super.paintComponent(g);
    }

    private class NavItemButton extends JPanel {
        private final NavSection section;
        private boolean active = false;
        private boolean hovered = false;

        NavItemButton(final NavSection section) {
            this.section = section;
            setOpaque(false);
            setPreferredSize(new Dimension(196, 40));
            setMaximumSize(new Dimension(220, 42));
            setMinimumSize(new Dimension(170, 36));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setAlignmentX(CENTER_ALIGNMENT);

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
                    state.setActiveSection(section);
                }
            });
        }

        void setActive(boolean active) {
            this.active = active;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.applyQualityHints(g2);

            int w = getWidth();
            int h = getHeight();
            int padX = 2;
            int padY = 2;
            int bw = w - padX * 2;
            int bh = h - padY * 2;
            int arc = 12;

            if (active) {
                // Soft blue glow shadow under active pill
                for (int i = 3; i >= 1; i--) {
                    g2.setColor(new Color(37, 99, 235, 36 / i));
                    g2.fill(new RoundRectangle2D.Double(padX - i + 1, padY + i, bw + (i - 1) * 2.0, bh + (i - 1), arc + i, arc + i));
                }
                g2.setPaint(new GradientPaint(padX, padY, new Color(53, 134, 248),
                        padX + bw, padY + bh, new Color(25, 92, 224)));
                g2.fill(new RoundRectangle2D.Double(padX, padY, bw, bh, arc, arc));
            } else if (hovered) {
                g2.setColor(Theme.NAV_HOVER_BG);
                g2.fill(new RoundRectangle2D.Double(padX, padY, bw, bh, arc, arc));
            }

            Color fg = active ? Color.WHITE : (hovered ? Theme.PRIMARY_BLUE_DARK : Theme.TEXT_PRIMARY);
            VectorArt.drawNavIcon(g2, section, padX + 12, (h - 17) / 2, 17, fg);

            g2.setFont(active ? Theme.bold(13f) : Theme.regular(13f));
            g2.setColor(fg);
            FontMetrics fm = g2.getFontMetrics();
            int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(section.getLabel(), padX + 38, ty);

            g2.dispose();
        }
    }
}
