package smarthome.ui;

import smarthome.model.SmartHomeState;
import smarthome.ui.components.StatusBadge;

import javax.imageio.ImageIO;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;

/**
 * Top welcome banner showcasing a modern smart-home backdrop, greeting text,
 * Simulation Active pill, and simulated/live date & time badge.
 */
public class WelcomeBanner extends JPanel {

    private final SmartHomeState state;
    private BufferedImage houseImage;
    private final StatusBadge simulationBadge;

    public WelcomeBanner(final SmartHomeState state) {
        this.state = state;
        setOpaque(false);
        setLayout(null); // Used only to float the clickable simulation badge cleanly on top-right
        setPreferredSize(new Dimension(800, 146));
        setMinimumSize(new Dimension(600, 122));

        loadHouseImage();

        simulationBadge = new StatusBadge(StatusBadge.Mode.SIMULATION_ACTIVE);
        simulationBadge.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        simulationBadge.setToolTipText("Click to toggle simulation state");
        simulationBadge.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                state.setSimulationActive(!state.isSimulationActive());
            }
        });
        add(simulationBadge);

        state.addListener(new SmartHomeState.StateListener() {
            @Override
            public void onStateChanged() {
                simulationBadge.setMode(state.isSimulationActive()
                        ? StatusBadge.Mode.SIMULATION_ACTIVE
                        : StatusBadge.Mode.SIMULATION_PAUSED);
                repaint();
            }
        });
    }

    private void loadHouseImage() {
        try {
            File localFile = new File("assets/house-banner.png");
            if (localFile.exists()) {
                houseImage = ImageIO.read(localFile);
                return;
            }
            InputStream stream = getClass().getResourceAsStream("/assets/house-banner.png");
            if (stream != null) {
                houseImage = ImageIO.read(stream);
                stream.close();
            }
        } catch (Exception ignored) {
            houseImage = null;
        }
    }

    @Override
    public void doLayout() {
        super.doLayout();
        int w = getWidth();
        int badgeW = 148;
        int clockPillW = 198;
        int rightMargin = 16;
        int topMargin = 14;
        simulationBadge.setBounds(w - rightMargin - clockPillW - 10 - badgeW, topMargin, badgeW, 30);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.applyQualityHints(g2);

        int w = getWidth();
        int h = getHeight();
        int pad = 4;
        int bw = Math.max(1, w - pad * 2);
        int bh = Math.max(1, h - pad * 2);
        int arc = 22;

        // Soft ambient drop shadow
        for (int i = 4; i >= 1; i--) {
            g2.setColor(new Color(30, 64, 128, 16 / i));
            g2.fill(new RoundRectangle2D.Double(pad - i + 1, pad + i, bw + (i - 1) * 2.0, bh + (i - 1), arc + i, arc + i));
        }

        RoundRectangle2D clipShape = new RoundRectangle2D.Double(pad, pad, bw, bh, arc, arc);
        Shape prevClip = g2.getClip();
        g2.setClip(clipShape);

        // Sky-pastel gradient base
        g2.setPaint(new GradientPaint(pad, pad, new Color(252, 246, 242),
                pad + bw, pad + bh, new Color(218, 232, 248)));
        g2.fillRect(pad, pad, bw, bh);

        // Draw house illustration aligned nicely on the right half
        if (houseImage != null) {
            int imgW = houseImage.getWidth();
            int imgH = houseImage.getHeight();
            // Frame vertical band so the architectural house fills banner cleanly
            int srcY = Math.round(imgH * 0.16f);
            int srcH = Math.round(imgH * 0.76f);
            int drawW = Math.max(bw, Math.round(bh * ((float) imgW / srcH)));
            int drawX = pad + bw - drawW;
            g2.drawImage(houseImage, drawX, pad, drawX + drawW, pad + bh,
                    0, srcY, imgW, srcY + srcH, null);
        } else {
            VectorArt.drawProceduralSmartHouse(g2, pad, pad, bw, bh);
        }

        // Left-side warm pastel overlay to guarantee crisp text readability
        float[] dist = {0.0f, 0.34f, 0.56f, 1.0f};
        Color[] cols = {
                new Color(252, 249, 247, 242),
                new Color(248, 248, 252, 210),
                new Color(242, 246, 254, 70),
                new Color(242, 246, 254, 0)
        };
        g2.setPaint(new java.awt.LinearGradientPaint(
                new Point2D.Float(pad, pad),
                new Point2D.Float(pad + bw, pad),
                dist, cols, MultipleGradientPaint.CycleMethod.NO_CYCLE));
        g2.fillRect(pad, pad, bw, bh);

        // Subtle warm crescent halo behind "Welcome Back!"
        double haloCx = pad + 72;
        double haloCy = pad + Math.min(bh * 0.38, 52);
        double haloR = 46;
        g2.setPaint(new RadialGradientPaint(
                new Point2D.Double(haloCx, haloCy), (float) haloR,
                new float[]{0f, 0.65f, 1f},
                new Color[]{new Color(255, 255, 255, 190), new Color(253, 230, 196, 130), new Color(253, 230, 196, 0)}));
        g2.fill(new Ellipse2D.Double(haloCx - haloR, haloCy - haloR, haloR * 2, haloR * 2));
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(new Color(255, 255, 255, 210));
        g2.draw(new Arc2D.Double(haloCx - 34, haloCy - 30, 68, 60, 100, 185, Arc2D.OPEN));

        // Greeting headline & subtitle (kept in upper 70% above overlapping summary cards)
        int textX = pad + 26;
        int titleY = pad + (bh < 138 ? 42 : 48);
        g2.setFont(Theme.bold(bh < 138 ? 22f : 25f));
        g2.setColor(Theme.TEXT_PRIMARY);
        String greeting = "Welcome Back!";
        g2.drawString(greeting, textX, titleY);

        FontMetrics fmTitle = g2.getFontMetrics();
        int handX = textX + fmTitle.stringWidth(greeting) + 8;
        int handSize = bh < 138 ? 22 : 25;
        VectorArt.drawWavingHand(g2, handX, titleY - handSize + 4, handSize);

        g2.setFont(Theme.regular(bh < 138 ? 12.2f : 13.2f));
        g2.setColor(new Color(62, 76, 100));
        g2.drawString("Your Smart Home is ready to help you", textX, titleY + 23);

        // Date & Time pill on upper right (next to Simulation Active badge)
        int clockPillW = 198;
        int clockPillH = 30;
        int clockX = pad + bw - 12 - clockPillW;
        int clockY = pad + 10;

        g2.setColor(new Color(20, 40, 80, 18));
        g2.fill(new RoundRectangle2D.Double(clockX, clockY + 1, clockPillW, clockPillH, clockPillH, clockPillH));
        g2.setColor(new Color(255, 255, 255, 236));
        g2.fill(new RoundRectangle2D.Double(clockX, clockY, clockPillW, clockPillH, clockPillH, clockPillH));
        g2.setStroke(new BasicStroke(1f));
        g2.setColor(new Color(226, 234, 248));
        g2.draw(new RoundRectangle2D.Double(clockX, clockY, clockPillW, clockPillH, clockPillH, clockPillH));

        String dateStr = state.getSimulatedDate();
        String timeStr = state.getSimulatedTime();

        VectorArt.drawCalendarIcon(g2, clockX + 11, clockY + 7, 15, Theme.TEXT_SECONDARY);
        g2.setFont(Theme.bold(11.2f));
        g2.setColor(Theme.TEXT_PRIMARY);
        g2.drawString(dateStr, clockX + 30, clockY + 19);

        int clockIconX = clockX + 112;
        VectorArt.drawClockIcon(g2, clockIconX, clockY + 7, 15, Theme.TEXT_SECONDARY);
        g2.drawString(timeStr, clockIconX + 19, clockY + 19);

        g2.setClip(prevClip);

        // Crisp border around banner
        g2.setStroke(new BasicStroke(1.1f));
        g2.setColor(new Color(255, 255, 255, 210));
        g2.draw(clipShape);

        g2.dispose();
    }
}
