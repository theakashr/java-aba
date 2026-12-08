package smarthome.ui.components;

import smarthome.ui.Theme;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Pill status badge supporting ON, OFF, and Simulation Active states.
 */
public class StatusBadge extends JComponent {

    public enum Mode {
        ON,
        OFF,
        SIMULATION_ACTIVE,
        SIMULATION_PAUSED
    }

    private Mode mode;
    private String label;

    public StatusBadge(Mode mode) {
        this.mode = mode;
        this.label = defaultLabel(mode);
        setOpaque(false);
        updatePreferredSize();
    }

    private String defaultLabel(Mode m) {
        switch (m) {
            case ON: return "ON";
            case OFF: return "OFF";
            case SIMULATION_ACTIVE: return "Simulation Active";
            case SIMULATION_PAUSED: return "Simulation Paused";
            default: return "";
        }
    }

    public void setMode(Mode mode) {
        this.mode = mode;
        this.label = defaultLabel(mode);
        updatePreferredSize();
        revalidate();
        repaint();
    }

    private void updatePreferredSize() {
        if (mode == Mode.SIMULATION_ACTIVE || mode == Mode.SIMULATION_PAUSED) {
            setPreferredSize(new Dimension(146, 30));
            setMinimumSize(new Dimension(138, 28));
        } else {
            setPreferredSize(new Dimension(48, 22));
            setMinimumSize(new Dimension(44, 22));
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.applyQualityHints(g2);

        int w = getWidth();
        int h = getHeight();
        int arc = h;

        if (mode == Mode.ON) {
            g2.setPaint(new GradientPaint(0, 0, new Color(34, 197, 94), w, h, new Color(22, 163, 74)));
            g2.fill(new RoundRectangle2D.Double(0, 0, w, h, arc, arc));
            g2.setFont(Theme.bold(11.5f));
            g2.setColor(Color.WHITE);
            drawCenteredText(g2, label, 0, w, h);
        } else if (mode == Mode.OFF) {
            g2.setColor(new Color(221, 227, 238));
            g2.fill(new RoundRectangle2D.Double(0, 0, w, h, arc, arc));
            g2.setFont(Theme.bold(11.5f));
            g2.setColor(new Color(88, 102, 128));
            drawCenteredText(g2, label, 0, w, h);
        } else {
            // Frosted white pill with glowing green/amber status dot
            g2.setColor(new Color(20, 40, 80, 18));
            g2.fill(new RoundRectangle2D.Double(1, 2, w - 2, h - 2, arc, arc));
            g2.setColor(new Color(255, 255, 255, 240));
            g2.fill(new RoundRectangle2D.Double(1, 1, w - 2, h - 3, arc, arc));
            g2.setColor(new Color(226, 234, 248));
            g2.draw(new RoundRectangle2D.Double(1, 1, w - 2, h - 3, arc, arc));

            Color dotColor = (mode == Mode.SIMULATION_ACTIVE) ? Theme.GREEN_ON : Theme.AMBER_LIGHT;
            g2.setColor(new Color(dotColor.getRed(), dotColor.getGreen(), dotColor.getBlue(), 60));
            g2.fill(new Ellipse2D.Double(10, (h - 14) / 2.0 - 0.5, 13, 13));
            g2.setColor(dotColor);
            g2.fill(new Ellipse2D.Double(12.5, (h - 9) / 2.0 - 0.5, 8, 8));

            g2.setFont(Theme.bold(11.5f));
            g2.setColor(Theme.TEXT_PRIMARY);
            drawCenteredText(g2, label, 18, w - 18, h - 1);
        }

        g2.dispose();
    }

    private void drawCenteredText(Graphics2D g2, String text, int xOffset, int width, int height) {
        FontMetrics fm = g2.getFontMetrics();
        int tx = xOffset + (width - fm.stringWidth(text)) / 2;
        int ty = (height - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(text, tx, ty);
    }
}
