package smarthome.ui.components;

import smarthome.ui.Theme;

import javax.swing.JToggleButton;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Smooth animated pill toggle switch styled for modern smart home dashboards.
 */
public class CustomToggleButton extends JToggleButton {

    private float thumbProgress; // 0.0f = OFF (left), 1.0f = ON (right)
    private boolean hovered = false;
    private final Timer animTimer;

    public CustomToggleButton(boolean initiallyOn) {
        super("", initiallyOn);
        this.thumbProgress = initiallyOn ? 1.0f : 0.0f;
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension(46, 25));
        setMinimumSize(new Dimension(46, 25));
        setMaximumSize(new Dimension(46, 25));

        animTimer = new Timer(16, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                float target = isSelected() ? 1.0f : 0.0f;
                float diff = target - thumbProgress;
                if (Math.abs(diff) < 0.04f) {
                    thumbProgress = target;
                    ((Timer) e.getSource()).stop();
                } else {
                    thumbProgress += diff * 0.30f;
                }
                repaint();
            }
        });

        addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                animTimer.start();
            }
        });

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
        });
    }

    @Override
    public void setSelected(boolean selected) {
        super.setSelected(selected);
        if (animTimer != null) {
            animTimer.start();
        } else {
            thumbProgress = selected ? 1.0f : 0.0f;
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.applyQualityHints(g2);

        int w = getWidth();
        int h = getHeight();
        int trackH = Math.min(h - 2, 23);
        int trackW = Math.min(w - 2, 44);
        int tx = (w - trackW) / 2;
        int ty = (h - trackH) / 2;

        // Interpolate track colors between cool slate-gray and vibrant royal blue
        Color offBg = hovered ? new Color(192, 203, 220) : new Color(205, 214, 228);
        Color onLeft = hovered ? new Color(59, 130, 246) : new Color(37, 99, 235);
        Color onRight = hovered ? new Color(37, 99, 235) : new Color(29, 78, 216);

        Color startC = blend(offBg, onLeft, thumbProgress);
        Color endC = blend(offBg, onRight, thumbProgress);

        RoundRectangle2D track = new RoundRectangle2D.Double(tx, ty, trackW, trackH, trackH, trackH);
        g2.setPaint(new GradientPaint(tx, ty, startC, tx + trackW, ty, endC));
        g2.fill(track);

        // Subtle thumb shadow + white knob
        double knobSize = trackH - 4.0;
        double minX = tx + 2.0;
        double maxX = tx + trackW - knobSize - 2.0;
        double kx = minX + (maxX - minX) * thumbProgress;
        double ky = ty + 2.0;

        g2.setColor(new Color(15, 23, 42, 40));
        g2.fill(new Ellipse2D.Double(kx, ky + 1.2, knobSize, knobSize));
        g2.setColor(Color.WHITE);
        g2.fill(new Ellipse2D.Double(kx, ky, knobSize, knobSize));

        g2.dispose();
    }

    private Color blend(Color a, Color b, float t) {
        float clamped = Math.max(0f, Math.min(1f, t));
        int r = Math.round(a.getRed() + (b.getRed() - a.getRed()) * clamped);
        int g = Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * clamped);
        int bl = Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * clamped);
        return new Color(r, g, bl);
    }
}
