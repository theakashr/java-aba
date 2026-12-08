package smarthome.ui.components;

import smarthome.ui.Theme;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.geom.RoundRectangle2D;

/**
 * Reusable frosted glass / gradient rounded card with soft multi-layered drop shadow
 * and crisp inner highlight border.
 */
public class RoundedPanel extends JPanel {

    private int arcRadius = 20;
    private int shadowSize = 7;
    private Color topColor = Theme.CARD_TOP;
    private Color bottomColor = Theme.CARD_BOTTOM;
    private Color borderColor = Theme.CARD_BORDER;
    private Color shadowColor = Theme.SHADOW_COLOR;
    private boolean drawShadow = true;
    private boolean drawBorder = true;
    private boolean diagonalGradient = false;

    public RoundedPanel() {
        this(20);
    }

    public RoundedPanel(int arcRadius) {
        this.arcRadius = arcRadius;
        setOpaque(false);
    }

    public RoundedPanel(LayoutManager layout, int arcRadius) {
        super(layout);
        this.arcRadius = arcRadius;
        setOpaque(false);
    }

    public void setArcRadius(int arcRadius) {
        this.arcRadius = arcRadius;
        repaint();
    }

    public void setShadowSize(int shadowSize) {
        this.shadowSize = shadowSize;
        repaint();
    }

    public void setGradientColors(Color topColor, Color bottomColor) {
        this.topColor = topColor;
        this.bottomColor = bottomColor;
        repaint();
    }

    public void setBorderColor(Color borderColor) {
        this.borderColor = borderColor;
        repaint();
    }

    public void setShadowColor(Color shadowColor) {
        this.shadowColor = shadowColor;
        repaint();
    }

    public void setDrawShadow(boolean drawShadow) {
        this.drawShadow = drawShadow;
        repaint();
    }

    public void setDrawBorder(boolean drawBorder) {
        this.drawBorder = drawBorder;
        repaint();
    }

    public void setDiagonalGradient(boolean diagonalGradient) {
        this.diagonalGradient = diagonalGradient;
        repaint();
    }

    protected int getContentInset() {
        return drawShadow ? shadowSize : 0;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.applyQualityHints(g2);

        int w = getWidth();
        int h = getHeight();
        int pad = drawShadow ? shadowSize : 1;
        int cw = Math.max(1, w - pad * 2);
        int ch = Math.max(1, h - pad * 2);

        if (drawShadow && shadowSize > 0) {
            for (int i = shadowSize; i >= 1; i--) {
                float progress = (float) (shadowSize - i + 1) / shadowSize;
                int alpha = Math.max(2, Math.round(shadowColor.getAlpha() * progress * 0.42f));
                g2.setColor(new Color(shadowColor.getRed(), shadowColor.getGreen(), shadowColor.getBlue(), alpha));
                int yOffset = Math.max(1, i / 2);
                RoundRectangle2D shadowShape = new RoundRectangle2D.Double(
                        pad - i + 1,
                        pad - i + 1 + yOffset,
                        cw + (i - 1) * 2.0,
                        ch + (i - 1) * 2.0,
                        arcRadius + i,
                        arcRadius + i
                );
                g2.fill(shadowShape);
            }
        }

        RoundRectangle2D cardShape = new RoundRectangle2D.Double(pad, pad, cw, ch, arcRadius, arcRadius);
        GradientPaint gp = diagonalGradient
                ? new GradientPaint(pad, pad, topColor, pad + cw, pad + ch, bottomColor)
                : new GradientPaint(pad, pad, topColor, pad, pad + ch, bottomColor);
        g2.setPaint(gp);
        g2.fill(cardShape);

        // Subtle glass highlight across top edge
        GradientPaint glassSheen = new GradientPaint(
                pad, pad, new Color(255, 255, 255, 130),
                pad, pad + ch * 0.45f, new Color(255, 255, 255, 0));
        g2.setPaint(glassSheen);
        g2.fill(cardShape);

        if (drawBorder && borderColor != null) {
            g2.setStroke(new BasicStroke(1.15f));
            g2.setColor(borderColor);
            g2.draw(cardShape);
        }

        g2.dispose();
        super.paintComponent(g);
    }
}
