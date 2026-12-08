package smarthome.ui.components;

import smarthome.ui.Theme;

import javax.swing.JButton;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * Modern pill/rounded button supporting both primary blue gradient style
 * and crisp white outlined secondary style with optional custom Graphics2D icon.
 */
public class GradientButton extends JButton {

    public interface IconPainter {
        void paint(Graphics2D g2, int x, int y, int size, Color color);
    }

    public enum Style {
        PRIMARY_BLUE,
        OUTLINE_WHITE,
        SUBTLE_PILL
    }

    private Style style;
    private IconPainter iconPainter;
    private boolean hovered = false;
    private boolean pressed = false;
    private int arcRadius = 24;
    private int iconSize = 14;

    public GradientButton(String text, Style style) {
        this(text, style, null);
    }

    public GradientButton(String text, Style style, IconPainter iconPainter) {
        super(text);
        this.style = style;
        this.iconPainter = iconPainter;

        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setFont(Theme.bold(12.5f));

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hovered = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovered = false;
                pressed = false;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                pressed = true;
                repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                pressed = false;
                repaint();
            }
        });
    }

    public void setArcRadius(int arcRadius) {
        this.arcRadius = arcRadius;
        repaint();
    }

    public void setIconPainter(IconPainter iconPainter) {
        this.iconPainter = iconPainter;
        repaint();
    }

    public void setButtonStyle(Style style) {
        this.style = style;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.applyQualityHints(g2);

        int w = getWidth();
        int h = getHeight();
        int pad = style == Style.SUBTLE_PILL ? 1 : 3;
        int bw = Math.max(1, w - pad * 2);
        int bh = Math.max(1, h - pad * 2);
        int arc = Math.min(arcRadius, bh);

        RoundRectangle2D shape = new RoundRectangle2D.Double(pad, pad, bw, bh, arc, arc);

        Color textColor;
        if (style == Style.PRIMARY_BLUE) {
            // Soft blue drop glow
            int glowAlpha = hovered ? 64 : 42;
            for (int i = 3; i >= 1; i--) {
                g2.setColor(new Color(37, 99, 235, glowAlpha / i));
                g2.fill(new RoundRectangle2D.Double(pad - i + 1, pad + i, bw + (i - 1) * 2.0, bh + (i - 1), arc + i, arc + i));
            }
            Color c1 = pressed ? new Color(29, 78, 216) : (hovered ? new Color(64, 140, 250) : new Color(47, 128, 237));
            Color c2 = pressed ? new Color(21, 61, 178) : (hovered ? new Color(37, 99, 235) : new Color(27, 92, 224));
            g2.setPaint(new GradientPaint(pad, pad, c1, pad + bw, pad + bh, c2));
            g2.fill(shape);
            textColor = Color.WHITE;
        } else if (style == Style.SUBTLE_PILL) {
            Color bg = pressed ? new Color(226, 234, 248) : (hovered ? new Color(238, 244, 255) : new Color(248, 250, 255));
            g2.setColor(bg);
            g2.fill(shape);
            g2.setStroke(new BasicStroke(1f));
            g2.setColor(hovered ? new Color(180, 198, 228) : new Color(220, 228, 242));
            g2.draw(shape);
            textColor = Theme.TEXT_PRIMARY;
        } else {
            // OUTLINE_WHITE
            g2.setColor(new Color(30, 50, 90, hovered ? 20 : 12));
            g2.fill(new RoundRectangle2D.Double(pad, pad + 1.5, bw, bh, arc, arc));
            Color bg = pressed ? new Color(235, 240, 248) : (hovered ? Theme.BTN_OUTLINE_HOVER : Color.WHITE);
            g2.setColor(bg);
            g2.fill(shape);
            g2.setStroke(new BasicStroke(1.2f));
            g2.setColor(hovered ? new Color(148, 163, 184) : Theme.BTN_OUTLINE_BORDER);
            g2.draw(shape);
            textColor = Theme.TEXT_PRIMARY;
        }

        // Draw icon and text centered horizontally
        g2.setFont(getFont());
        FontMetrics fm = g2.getFontMetrics();
        String text = getText() == null ? "" : getText();
        int textW = fm.stringWidth(text);
        int gap = (iconPainter != null && !text.isEmpty()) ? 7 : 0;
        int totalW = (iconPainter != null ? iconSize : 0) + gap + textW;
        int startX = pad + (bw - totalW) / 2;
        int centerY = pad + bh / 2;

        if (iconPainter != null) {
            iconPainter.paint(g2, startX, centerY - iconSize / 2, iconSize, textColor);
            startX += iconSize + gap;
        }

        g2.setColor(textColor);
        int textY = pad + (bh - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(text, startX, textY);

        g2.dispose();
    }
}
