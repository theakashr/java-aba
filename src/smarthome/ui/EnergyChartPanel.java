package smarthome.ui;

import smarthome.model.EnergyMonitor.EnergyPoint;
import smarthome.model.SmartHomeState;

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
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/**
 * Custom Java 2D smooth spline line-and-area chart for energy monitoring.
 * Draws Y-axis ticks (0.0 - 2.0), X-axis timestamps, light grid lines,
 * smooth blue curve with translucent fill, data markers, and floating callout tooltip.
 */
public class EnergyChartPanel extends JPanel {

    private final SmartHomeState state;
    private int hoveredIndex = -1;

    public EnergyChartPanel(final SmartHomeState state) {
        this.state = state;
        setOpaque(false);
        setPreferredSize(new Dimension(170, 104));
        setMinimumSize(new Dimension(110, 82));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText("Simulated energy trend (kWh) — click any point to inspect");

        MouseAdapter mouseAdapter = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int idx = findNearestPoint(e.getX(), e.getY());
                if (idx != hoveredIndex) {
                    hoveredIndex = idx;
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoveredIndex = -1;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                int idx = findNearestPoint(e.getX(), e.getY());
                if (idx >= 0) {
                    state.setSelectedChartIndex(idx);
                }
            }
        };
        addMouseListener(mouseAdapter);
        addMouseMotionListener(mouseAdapter);

        state.addListener(new SmartHomeState.StateListener() {
            @Override
            public void onStateChanged() {
                repaint();
            }
        });
    }

    private int findNearestPoint(int mx, int my) {
        List<EnergyPoint> points = state.getHourlyEnergy();
        if (points.isEmpty()) {
            return -1;
        }
        int padLeft = 28;
        int padRight = 10;
        int plotW = Math.max(10, getWidth() - padLeft - padRight);
        if (mx < padLeft - 10 || mx > getWidth() - padRight + 10) {
            return -1;
        }
        int best = -1;
        double bestDist = Double.MAX_VALUE;
        for (int i = 0; i < points.size(); i++) {
            double px = padLeft + (plotW * i) / (double) Math.max(1, points.size() - 1);
            double d = Math.abs(mx - px);
            if (d < bestDist && d < 24) {
                bestDist = d;
                best = i;
            }
        }
        return best;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.applyQualityHints(g2);

        List<EnergyPoint> points = state.getHourlyEnergy();
        if (points.isEmpty()) {
            g2.dispose();
            return;
        }

        int w = getWidth();
        int h = getHeight();
        int padLeft = 26;
        int padRight = 8;
        int padTop = 26;
        int padBottom = 18;
        int plotW = Math.max(20, w - padLeft - padRight);
        int plotH = Math.max(20, h - padTop - padBottom);
        double peak = 0.0;
        for (EnergyPoint p : points) {
            if (p.getKwh() > peak) {
                peak = p.getKwh();
            }
        }
        double maxY = Math.max(2.0, Math.ceil(peak * 2.0) / 2.0);

        // Horizontal grid lines + Y-axis labels
        g2.setFont(Theme.regular(10f));
        FontMetrics fmY = g2.getFontMetrics();
        for (int t = 0; t <= 4; t++) {
            double val = maxY * (t / 4.0);
            double py = padTop + plotH * (1.0 - val / maxY);
            g2.setColor(new Color(224, 232, 245));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(new Line2D.Double(padLeft, py, padLeft + plotW, py));

            g2.setColor(Theme.TEXT_MUTED);
            String label = String.format("%.1f", val);
            g2.drawString(label, padLeft - fmY.stringWidth(label) - 5, (float) (py + fmY.getAscent() / 2.0 - 1));
        }

        int n = points.size();
        double[] xs = new double[n];
        double[] ys = new double[n];
        for (int i = 0; i < n; i++) {
            xs[i] = (n == 1) ? (padLeft + plotW * 0.5) : (padLeft + (plotW * i) / (double) (n - 1));
            double clamped = Math.max(0.0, Math.min(maxY, points.get(i).getKwh()));
            ys[i] = padTop + plotH * (1.0 - clamped / maxY);
        }

        if (n >= 2) {
            // Smooth Catmull-Rom to cubic Bezier spline path
            Path2D curve = new Path2D.Double();
            curve.moveTo(xs[0], ys[0]);
            for (int i = 0; i < n - 1; i++) {
                double x0 = xs[Math.max(0, i - 1)];
                double y0 = ys[Math.max(0, i - 1)];
                double x1 = xs[i];
                double y1 = ys[i];
                double x2 = xs[i + 1];
                double y2 = ys[i + 1];
                double x3 = xs[Math.min(n - 1, i + 2)];
                double y3 = ys[Math.min(n - 1, i + 2)];

                double cp1x = x1 + (x2 - x0) / 6.0;
                double cp1y = y1 + (y2 - y0) / 6.0;
                double cp2x = x2 - (x3 - x1) / 6.0;
                double cp2y = y2 - (y3 - y1) / 6.0;
                curve.curveTo(cp1x, cp1y, cp2x, cp2y, x2, y2);
            }

            // Translucent area gradient fill beneath curve
            Path2D area = new Path2D.Double(curve);
            area.lineTo(xs[n - 1], padTop + plotH);
            area.lineTo(xs[0], padTop + plotH);
            area.closePath();
            g2.setPaint(new GradientPaint(0, padTop, new Color(59, 130, 246, 65),
                    0, padTop + plotH, new Color(59, 130, 246, 4)));
            g2.fill(area);

            // Main blue line curve
            g2.setColor(Theme.PRIMARY_BLUE);
            g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(curve);
        } else {
            // Initial zero/single-point baseline line
            g2.setColor(new Color(59, 130, 246, 110));
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new Line2D.Double(padLeft, ys[0], padLeft + plotW, ys[0]));
        }

        // X-axis labels (non-overlapping)
        g2.setFont(Theme.regular(9.5f));
        FontMetrics fmX = g2.getFontMetrics();
        int xLabelY = padTop + plotH + 14;
        double lastLabelRight = -1000.0;
        for (int i = 0; i < n; i++) {
            if (points.get(i).isShowAxisLabel() || i == 0 || i == n - 1) {
                String t = points.get(i).getTimeLabel();
                int tw = fmX.stringWidth(t);
                double tx = Math.max(padLeft - 2, Math.min(w - tw - 2, xs[i] - tw / 2.0));
                if (tx >= lastLabelRight + 6) {
                    g2.setColor(Theme.TEXT_MUTED);
                    g2.drawString(t, (float) tx, xLabelY);
                    lastLabelRight = tx + tw;
                }
            }
        }

        // Circular data points
        int highlightIdx = hoveredIndex >= 0 ? hoveredIndex : state.getSelectedChartIndex();
        for (int i = 0; i < n; i++) {
            boolean selected = (i == highlightIdx);
            double r = selected ? 4.8 : 3.1;
            if (selected) {
                g2.setColor(new Color(37, 99, 235, 55));
                g2.fill(new Ellipse2D.Double(xs[i] - 9, ys[i] - 9, 18, 18));
            }
            g2.setColor(Color.WHITE);
            g2.fill(new Ellipse2D.Double(xs[i] - (r + 1.5), ys[i] - (r + 1.5), (r + 1.5) * 2, (r + 1.5) * 2));
            g2.setColor(Theme.PRIMARY_BLUE);
            g2.fill(new Ellipse2D.Double(xs[i] - r, ys[i] - r, r * 2, r * 2));
        }

        // Dark navy floating callout pill over selected/hovered point
        if (highlightIdx >= 0 && highlightIdx < n) {
            double px = xs[highlightIdx];
            double py = ys[highlightIdx];
            String tooltip = String.format("%.2f kWh", points.get(highlightIdx).getKwh());
            g2.setFont(Theme.bold(11f));
            FontMetrics fmTip = g2.getFontMetrics();
            int tipW = fmTip.stringWidth(tooltip) + 16;
            int tipH = 22;
            double tipX = Math.max(padLeft, Math.min(w - tipW - 4, px - tipW / 2.0));
            double tipY = Math.max(1, py - tipH - 9);

            // Soft shadow + dark pill
            g2.setColor(new Color(15, 23, 42, 45));
            g2.fill(new RoundRectangle2D.Double(tipX, tipY + 2, tipW, tipH, 9, 9));
            g2.setColor(new Color(20, 31, 56));
            g2.fill(new RoundRectangle2D.Double(tipX, tipY, tipW, tipH, 9, 9));

            // Pointer triangle
            Path2D tri = new Path2D.Double();
            double triCx = Math.max(tipX + 8, Math.min(tipX + tipW - 8, px));
            tri.moveTo(triCx - 4.5, tipY + tipH - 0.5);
            tri.lineTo(triCx + 4.5, tipY + tipH - 0.5);
            tri.lineTo(triCx, tipY + tipH + 5);
            tri.closePath();
            g2.fill(tri);

            g2.setColor(Color.WHITE);
            g2.drawString(tooltip, (float) (tipX + 8), (float) (tipY + (tipH - fmTip.getHeight()) / 2.0 + fmTip.getAscent()));
        }

        g2.dispose();
    }
}
