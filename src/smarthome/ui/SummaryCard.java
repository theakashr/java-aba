package smarthome.ui;

import smarthome.ui.components.RoundedPanel;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;

/**
 * Reusable horizontal KPI summary card overlapping the bottom edge of the Welcome Banner.
 */
public class SummaryCard extends RoundedPanel {

    public interface IconRenderer {
        void draw(Graphics2D g2, int cx, int cy, int size);
    }

    private String title;
    private String primaryValue;
    private String secondaryValue;
    private IconRenderer iconRenderer;
    private boolean analyticsAction = false;
    private boolean hovered = false;
    private Color pillBg = new Color(230, 240, 254);
    private Color pillFg = Theme.PRIMARY_BLUE;
    private Runnable onClick;

    public SummaryCard(String title, String primaryValue, String secondaryValue,
                       Color topGrad, Color bottomGrad, IconRenderer iconRenderer) {
        super(18);
        this.title = title;
        this.primaryValue = primaryValue;
        this.secondaryValue = secondaryValue;
        this.iconRenderer = iconRenderer;
        setGradientColors(topGrad, bottomGrad);
        setBorderColor(new Color(255, 255, 255, 225));
        setShadowSize(6);
        setDiagonalGradient(true);
        setPreferredSize(new Dimension(210, 84));
        setMinimumSize(new Dimension(170, 76));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hovered = true;
                setBorderColor(new Color(147, 197, 253, 210));
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovered = false;
                setBorderColor(new Color(255, 255, 255, 225));
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (onClick != null) {
                    onClick.run();
                }
            }
        });
    }

    public void setValues(String primaryValue, String secondaryValue) {
        this.primaryValue = primaryValue;
        this.secondaryValue = secondaryValue;
        repaint();
    }

    public void setAnalyticsAction(boolean analyticsAction) {
        this.analyticsAction = analyticsAction;
        if (analyticsAction) {
            pillBg = new Color(214, 247, 226);
            pillFg = Theme.GREEN_DARK;
        } else {
            pillBg = new Color(230, 240, 254);
            pillFg = Theme.PRIMARY_BLUE;
        }
        repaint();
    }

    public void setOnClick(Runnable onClick) {
        this.onClick = onClick;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        Graphics2D g2 = (Graphics2D) g.create();
        Theme.applyQualityHints(g2);

        int w = getWidth();
        int h = getHeight();
        int inset = getContentInset();
        int cw = w - inset * 2;
        int ch = h - inset * 2;

        // Left illustration
        int iconAreaW = Math.min(54, Math.max(42, Math.round(cw * 0.25f)));
        int iconCx = inset + iconAreaW / 2 + 2;
        int iconCy = inset + ch / 2;
        if (iconRenderer != null) {
            iconRenderer.draw(g2, iconCx, iconCy, Math.min(44, Math.round(ch * 0.62f)));
        }

        // Center text stack (fitted dynamically so it never collides with right action pill)
        int pillSize = 20;
        int pillX = w - inset - pillSize - 8;
        int pillY = h - inset - pillSize - 7;
        int textX = inset + iconAreaW + 4;
        int maxTextW = Math.max(60, w - inset - 10 - textX);
        int maxMidW = Math.max(54, pillX - 6 - textX);

        g2.setFont(Theme.regular(11.5f));
        g2.setColor(Theme.TEXT_SECONDARY);
        FontMetrics fmTitle = g2.getFontMetrics();
        int blockTop = inset + Math.max(8, (ch - 50) / 2);
        g2.drawString(title, textX, blockTop + fmTitle.getAscent());

        float valFontSize = cw < 205 ? 16f : 17.5f;
        g2.setFont(Theme.bold(valFontSize));
        while (valFontSize > 11.5f && g2.getFontMetrics().stringWidth(primaryValue) > maxTextW) {
            valFontSize -= 0.75f;
            g2.setFont(Theme.bold(valFontSize));
        }
        g2.setColor(Theme.TEXT_PRIMARY);
        FontMetrics fmVal = g2.getFontMetrics();
        int valY = blockTop + fmTitle.getHeight() + 1 + fmVal.getAscent();
        g2.drawString(primaryValue, textX, valY);

        float subFontSize = 11f;
        g2.setFont(Theme.regular(subFontSize));
        while (subFontSize > 9.5f && g2.getFontMetrics().stringWidth(secondaryValue) > maxMidW) {
            subFontSize -= 0.5f;
            g2.setFont(Theme.regular(subFontSize));
        }
        g2.setColor(Theme.TEXT_SECONDARY);
        FontMetrics fmSub = g2.getFontMetrics();
        int subY = valY + 3 + fmSub.getAscent();
        g2.drawString(secondaryValue, textX, subY);

        // Subtle top-right micro indicator
        g2.setColor(new Color(148, 163, 184, 150));
        g2.setFont(Theme.regular(11f));
        g2.drawString("›", w - inset - 14, inset + 15);

        // Bottom-right circular action badge
        g2.setColor(hovered ? pillFg : pillBg);
        g2.fill(new Ellipse2D.Double(pillX, pillY, pillSize, pillSize));

        Color arrowCol = hovered ? Color.WHITE : pillFg;
        if (analyticsAction) {
            VectorArt.drawTrendUpIcon(g2, pillX + pillSize / 2, pillY + pillSize / 2, 10, arrowCol);
        } else {
            VectorArt.drawArrowRight(g2, pillX + pillSize / 2, pillY + pillSize / 2, 9, arrowCol);
        }

        g2.dispose();
    }
}
