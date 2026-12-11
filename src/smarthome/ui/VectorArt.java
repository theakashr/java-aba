package smarthome.ui;

import smarthome.model.ACMode;
import smarthome.model.SmartHomeState.NavSection;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Custom Java 2D Graphics2D vector illustrations and icons for the Smart Home dashboard.
 * Every icon and appliance illustration scales crisply with antialiasing enabled.
 */
public final class VectorArt {

    private VectorArt() {
    }

    /**
     * Draws the Smart Home logo: blue outline house with chimney and cyan/blue Wi-Fi arcs inside.
     */
    public static void drawBrandHouseWifi(Graphics2D g2, int x, int y, int size) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);

        double s = size;
        // House roof & walls outline
        g.setStroke(new BasicStroke((float) (s * 0.065), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setPaint(new GradientPaint((float) x, (float) y, new Color(37, 99, 235),
                (float) (x + s), (float) (y + s), new Color(14, 116, 214)));

        Path2D house = new Path2D.Double();
        double cx = x + s * 0.50;
        double roofTopY = y + s * 0.14;
        double eaveY = y + s * 0.48;
        double leftWallX = x + s * 0.18;
        double rightWallX = x + s * 0.82;
        double baseY = y + s * 0.86;

        // Chimney on right slope
        Path2D chimney = new Path2D.Double();
        chimney.moveTo(x + s * 0.67, y + s * 0.29);
        chimney.lineTo(x + s * 0.67, y + s * 0.19);
        chimney.lineTo(x + s * 0.76, y + s * 0.19);
        chimney.lineTo(x + s * 0.76, y + s * 0.36);
        g.draw(chimney);

        // Roof
        house.moveTo(x + s * 0.09, eaveY);
        house.lineTo(cx, roofTopY);
        house.lineTo(x + s * 0.91, eaveY);
        g.draw(house);

        // Side walls + partial bottom corners
        Path2D walls = new Path2D.Double();
        walls.moveTo(leftWallX, eaveY - s * 0.03);
        walls.lineTo(leftWallX, baseY);
        walls.lineTo(x + s * 0.32, baseY);
        walls.moveTo(x + s * 0.68, baseY);
        walls.lineTo(rightWallX, baseY);
        walls.lineTo(rightWallX, eaveY - s * 0.03);
        g.draw(walls);

        // Inner Wi-Fi arcs
        double wy = y + s * 0.76;
        g.setStroke(new BasicStroke((float) (s * 0.062), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Color[] arcColors = {
                new Color(37, 99, 235),
                new Color(14, 165, 233),
                new Color(34, 197, 175)
        };
        double[] radii = {s * 0.32, s * 0.22, s * 0.12};
        for (int i = 0; i < radii.length; i++) {
            double r = radii[i];
            g.setColor(arcColors[i]);
            g.draw(new Arc2D.Double(cx - r, wy - r, r * 2, r * 2, 42, 96, Arc2D.OPEN));
        }
        double dotR = s * 0.048;
        g.setColor(new Color(14, 165, 233));
        g.fill(new Ellipse2D.Double(cx - dotR, wy - dotR, dotR * 2, dotR * 2));

        g.dispose();
    }

    /**
     * Draws sidebar navigation icons cleanly.
     */
    public static void drawNavIcon(Graphics2D g2, NavSection section, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        g.setColor(color);
        double s = size;

        switch (section) {
            case DASHBOARD: {
                Path2D p = new Path2D.Double();
                p.moveTo(x + s * 0.50, y + s * 0.12);
                p.lineTo(x + s * 0.90, y + s * 0.46);
                p.lineTo(x + s * 0.80, y + s * 0.46);
                p.lineTo(x + s * 0.80, y + s * 0.86);
                p.lineTo(x + s * 0.60, y + s * 0.86);
                p.lineTo(x + s * 0.60, y + s * 0.62);
                p.lineTo(x + s * 0.40, y + s * 0.62);
                p.lineTo(x + s * 0.40, y + s * 0.86);
                p.lineTo(x + s * 0.20, y + s * 0.86);
                p.lineTo(x + s * 0.20, y + s * 0.46);
                p.lineTo(x + s * 0.10, y + s * 0.46);
                p.closePath();
                g.fill(p);
                break;
            }
            case HOME_3D: {
                // Crisp 3D isometric cube icon
                double cx = x + s * 0.50;
                double cy = y + s * 0.50;
                double rx = s * 0.36;
                double ry = s * 0.19;
                double h = s * 0.36;
                Path2D cube = new Path2D.Double();
                cube.moveTo(cx, cy - h * 0.95);
                cube.lineTo(cx + rx, cy - h * 0.95 + ry);
                cube.lineTo(cx + rx, cy + h * 0.55);
                cube.lineTo(cx, cy + h * 0.55 + ry);
                cube.lineTo(cx - rx, cy + h * 0.55);
                cube.lineTo(cx - rx, cy - h * 0.95 + ry);
                cube.closePath();
                g.setStroke(new BasicStroke((float) Math.max(1.4, s * 0.10), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(cube);
                g.draw(new Line2D.Double(cx - rx, cy - h * 0.95 + ry, cx, cy - h * 0.95 + ry * 2.0));
                g.draw(new Line2D.Double(cx + rx, cy - h * 0.95 + ry, cx, cy - h * 0.95 + ry * 2.0));
                g.draw(new Line2D.Double(cx, cy - h * 0.95 + ry * 2.0, cx, cy + h * 0.55 + ry));
                break;
            }
            case APPLIANCES: {
                double pad = s * 0.14;
                double box = s * 0.31;
                double gap = s * 0.10;
                double r = s * 0.08;
                g.fill(new RoundRectangle2D.Double(x + pad, y + pad, box, box, r, r));
                g.fill(new RoundRectangle2D.Double(x + pad + box + gap, y + pad, box, box, r, r));
                g.fill(new RoundRectangle2D.Double(x + pad, y + pad + box + gap, box, box, r, r));
                g.fill(new RoundRectangle2D.Double(x + pad + box + gap, y + pad + box + gap, box, box, r, r));
                break;
            }
            case ENERGY: {
                drawLightningIcon(g, x, y, size, color);
                break;
            }
            case SCHEDULER: {
                drawClockIcon(g, x, y, size, color);
                break;
            }
            case SETTINGS: {
                drawGearIcon(g, x, y, size, color);
                break;
            }
            case ABOUT: {
                g.fill(new Ellipse2D.Double(x + s * 0.12, y + s * 0.12, s * 0.76, s * 0.76));
                g.setColor(color.equals(Color.WHITE) ? Theme.PRIMARY_BLUE : Color.WHITE);
                double dot = s * 0.11;
                g.fill(new Ellipse2D.Double(x + s * 0.50 - dot / 2, y + s * 0.28, dot, dot));
                g.setStroke(new BasicStroke((float) (s * 0.11), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(x + s * 0.50, y + s * 0.47, x + s * 0.50, y + s * 0.70));
                break;
            }
        }
        g.dispose();
    }

    /**
     * Draws a two-tone glossy green eco leaf with subtle ambient glow.
     */
    public static void drawEcoLeaf(Graphics2D g2, int x, int y, int size, boolean withGlow) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        double cx = x + size / 2.0;
        double cy = y + size / 2.0;

        if (withGlow) {
            RadialGradientPaint glow = new RadialGradientPaint(
                    new Point2D.Double(cx, cy), (float) (size * 0.65),
                    new float[]{0f, 0.6f, 1f},
                    new Color[]{new Color(74, 222, 128, 85), new Color(34, 197, 94, 30), new Color(34, 197, 94, 0)});
            g.setPaint(glow);
            g.fill(new Ellipse2D.Double(cx - size * 0.65, cy - size * 0.65, size * 1.3, size * 1.3));
        }

        g.rotate(Math.toRadians(36), cx, cy);
        double h = size * 0.80;
        double w = size * 0.54;
        double topY = cy - h * 0.52;
        double botY = cy + h * 0.44;

        // Left half of leaf (bright lime green)
        Path2D left = new Path2D.Double();
        left.moveTo(cx, topY);
        left.curveTo(cx - w * 0.78, topY + h * 0.28, cx - w * 0.72, botY - h * 0.14, cx, botY);
        left.closePath();
        g.setPaint(new GradientPaint((float) (cx - w * 0.4), (float) topY, new Color(134, 239, 172),
                (float) cx, (float) botY, new Color(34, 197, 94)));
        g.fill(left);

        // Right half of leaf (rich emerald)
        Path2D right = new Path2D.Double();
        right.moveTo(cx, topY);
        right.curveTo(cx + w * 0.78, topY + h * 0.28, cx + w * 0.72, botY - h * 0.14, cx, botY);
        right.closePath();
        g.setPaint(new GradientPaint((float) cx, (float) topY, new Color(34, 197, 94),
                (float) (cx + w * 0.4), (float) botY, new Color(21, 128, 61)));
        g.fill(right);

        // Stem and central vein
        g.setColor(new Color(220, 252, 231, 210));
        g.setStroke(new BasicStroke((float) Math.max(1.2, size * 0.048), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(cx, topY + h * 0.12, cx, botY + h * 0.13));

        g.setStroke(new BasicStroke((float) Math.max(1.0, size * 0.032), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(cx, topY + h * 0.36, cx - w * 0.25, topY + h * 0.24));
        g.draw(new Line2D.Double(cx, topY + h * 0.56, cx - w * 0.30, topY + h * 0.44));
        g.draw(new Line2D.Double(cx, topY + h * 0.45, cx + w * 0.25, topY + h * 0.33));
        g.draw(new Line2D.Double(cx, topY + h * 0.65, cx + w * 0.28, topY + h * 0.53));

        g.dispose();
    }

    /**
     * Draws a warm golden waving hand icon cleanly without OS emoji font issues.
     */
    public static void drawWavingHand(Graphics2D g2, int x, int y, int size) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        double s = size;
        double cx = x + s * 0.52;
        double cy = y + s * 0.55;

        // Motion arcs
        g.setColor(new Color(245, 158, 11, 180));
        g.setStroke(new BasicStroke((float) (s * 0.065), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(x + s * 0.05, y + s * 0.08, s * 0.28, s * 0.28, 115, 70, Arc2D.OPEN));
        g.draw(new Arc2D.Double(x + s * 0.66, y + s * 0.64, s * 0.24, s * 0.24, -60, 70, Arc2D.OPEN));

        g.rotate(Math.toRadians(-18), cx, cy);
        g.setPaint(new GradientPaint((float) (cx - s * 0.25), (float) (cy - s * 0.35), new Color(254, 224, 102),
                (float) (cx + s * 0.25), (float) (cy + s * 0.30), new Color(245, 166, 35)));

        // Palm
        g.fill(new RoundRectangle2D.Double(cx - s * 0.20, cy - s * 0.08, s * 0.38, s * 0.36, s * 0.24, s * 0.24));

        // Four fingers + thumb
        double[] fx = {-0.18, -0.07, 0.04, 0.14};
        double[] fh = {0.26, 0.31, 0.29, 0.22};
        for (int i = 0; i < 4; i++) {
            g.fill(new RoundRectangle2D.Double(cx + s * fx[i], cy - s * fh[i], s * 0.09, s * (fh[i] + 0.05), s * 0.09, s * 0.09));
        }
        // Thumb
        Graphics2D thumbG = (Graphics2D) g.create();
        thumbG.rotate(Math.toRadians(-38), cx - s * 0.20, cy + s * 0.10);
        thumbG.fill(new RoundRectangle2D.Double(cx - s * 0.24, cy - s * 0.08, s * 0.095, s * 0.24, s * 0.09, s * 0.09));
        thumbG.dispose();

        // Subtle finger crease lines
        g.setColor(new Color(217, 119, 6, 90));
        g.setStroke(new BasicStroke((float) (s * 0.03), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(cx - s * 0.06, cy + s * 0.04, s * 0.18, s * 0.14, 200, 90, Arc2D.OPEN));

        g.dispose();
    }

    /**
     * Draws a high-detail 3D glowing or dimmed light bulb illustration.
     */
    public static void drawLightBulbIllustration(Graphics2D g2, int cx, int cy, int size, boolean isOn, boolean mini) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);

        double s = size;
        double bulbCy = cy - s * 0.10;
        double r = s * 0.30;

        // Warm golden ambient halo when ON
        if (isOn) {
            float glowR = (float) (s * (mini ? 0.56 : 0.62));
            RadialGradientPaint halo = new RadialGradientPaint(
                    new Point2D.Double(cx, bulbCy), glowR,
                    new float[]{0f, 0.42f, 0.72f, 1f},
                    new Color[]{
                            new Color(254, 240, 138, 190),
                            new Color(250, 204, 21, 105),
                            new Color(251, 191, 36, 35),
                            new Color(251, 191, 36, 0)
                    });
            g.setPaint(halo);
            g.fill(new Ellipse2D.Double(cx - glowR, bulbCy - glowR, glowR * 2, glowR * 2));
        }

        // Glass envelope silhouette
        double neckHalfW = r * 0.46;
        double neckY = bulbCy + r * 1.15;
        Path2D bulb = new Path2D.Double();
        bulb.moveTo(cx - neckHalfW, neckY);
        bulb.curveTo(cx - neckHalfW * 1.05, bulbCy + r * 0.76,
                cx - r * 1.05, bulbCy + r * 0.46,
                cx - r, bulbCy);
        bulb.curveTo(cx - r, bulbCy - r * 0.96,
                cx + r, bulbCy - r * 0.96,
                cx + r, bulbCy);
        bulb.curveTo(cx + r * 1.05, bulbCy + r * 0.46,
                cx + neckHalfW * 1.05, bulbCy + r * 0.76,
                cx + neckHalfW, neckY);
        bulb.closePath();

        if (isOn) {
            RadialGradientPaint glassGrad = new RadialGradientPaint(
                    new Point2D.Double(cx, bulbCy - r * 0.08), (float) (r * 1.25),
                    new float[]{0f, 0.38f, 0.78f, 1f},
                    new Color[]{
                            new Color(255, 255, 242),
                            new Color(254, 240, 138),
                            new Color(251, 191, 36),
                            new Color(245, 158, 11)
                    });
            g.setPaint(glassGrad);
            g.fill(bulb);

            // Inner glowing filament
            g.setColor(new Color(255, 255, 255, 230));
            g.setStroke(new BasicStroke((float) Math.max(1.2, s * 0.022), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D fil = new Path2D.Double();
            fil.moveTo(cx - r * 0.18, neckY - r * 0.08);
            fil.lineTo(cx - r * 0.22, bulbCy + r * 0.12);
            fil.quadTo(cx - r * 0.08, bulbCy - r * 0.06, cx, bulbCy + r * 0.14);
            fil.quadTo(cx + r * 0.08, bulbCy - r * 0.06, cx + r * 0.22, bulbCy + r * 0.12);
            fil.lineTo(cx + r * 0.18, neckY - r * 0.08);
            g.draw(fil);

            g.setStroke(new BasicStroke(1.1f));
            g.setColor(new Color(245, 158, 11, 120));
            g.draw(bulb);
        } else {
            RadialGradientPaint offGrad = new RadialGradientPaint(
                    new Point2D.Double(cx - r * 0.25, bulbCy - r * 0.25), (float) (r * 1.3),
                    new float[]{0f, 0.6f, 1f},
                    new Color[]{
                            new Color(255, 255, 255),
                            new Color(235, 240, 248),
                            new Color(203, 213, 225)
                    });
            g.setPaint(offGrad);
            g.fill(bulb);
            g.setStroke(new BasicStroke(1.2f));
            g.setColor(new Color(180, 192, 210));
            g.draw(bulb);

            // Dim filament
            g.setColor(new Color(148, 163, 184));
            g.setStroke(new BasicStroke((float) Math.max(1.0, s * 0.018), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D fil = new Path2D.Double();
            fil.moveTo(cx - r * 0.16, neckY - r * 0.08);
            fil.lineTo(cx - r * 0.18, bulbCy + r * 0.14);
            fil.lineTo(cx + r * 0.18, bulbCy + r * 0.14);
            fil.lineTo(cx + r * 0.16, neckY - r * 0.08);
            g.draw(fil);
        }

        // Specular curved highlight on upper-left glass
        g.setColor(new Color(255, 255, 255, isOn ? 165 : 190));
        g.setStroke(new BasicStroke((float) Math.max(1.5, s * 0.036), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(cx - r * 0.72, bulbCy - r * 0.70, r * 0.85, r * 0.90, 118, 60, Arc2D.OPEN));

        // Metallic screw base (3 horizontal ribbed threads + bottom contact)
        double baseW = neckHalfW * 1.92;
        double baseX = cx - baseW / 2.0;
        double baseTop = neckY - s * 0.01;
        double ringH = s * 0.044;
        for (int i = 0; i < 3; i++) {
            double ry = baseTop + i * (ringH * 0.96);
            GradientPaint metal = new GradientPaint(
                    (float) baseX, (float) ry, new Color(148, 163, 184),
                    (float) (cx + baseW * 0.15), (float) ry, new Color(241, 245, 249), true);
            g.setPaint(metal);
            g.fill(new RoundRectangle2D.Double(baseX, ry, baseW, ringH, ringH, ringH));
            g.setColor(new Color(100, 116, 139, 130));
            g.setStroke(new BasicStroke(0.9f));
            g.draw(new RoundRectangle2D.Double(baseX, ry, baseW, ringH, ringH, ringH));
        }

        // Bottom contact tip
        double tipTop = baseTop + 3 * (ringH * 0.96);
        Path2D tip = new Path2D.Double();
        tip.moveTo(cx - baseW * 0.34, tipTop);
        tip.lineTo(cx + baseW * 0.34, tipTop);
        tip.quadTo(cx + baseW * 0.22, tipTop + s * 0.06, cx, tipTop + s * 0.065);
        tip.quadTo(cx - baseW * 0.22, tipTop + s * 0.06, cx - baseW * 0.34, tipTop);
        tip.closePath();
        g.setColor(new Color(51, 65, 85));
        g.fill(tip);

        g.dispose();
    }

    /**
     * Draws the sleek blue 4-blade electric fan with metallic safety grille (full) or glossy blades (mini).
     */
    public static void drawFanIllustration(Graphics2D g2, int cx, int cy, int size, boolean isOn, double angleRad, boolean mini) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);

        double s = size;
        double outerR = s * 0.45;
        double bladeR = mini ? s * 0.44 : s * 0.36;

        if (!mini) {
            // Subtle drop shadow under fan ring
            g.setColor(new Color(30, 64, 120, 24));
            g.fill(new Ellipse2D.Double(cx - outerR, cy - outerR + 3, outerR * 2, outerR * 2));

            // Light translucent glass backing inside cage
            RadialGradientPaint cageBg = new RadialGradientPaint(
                    new Point2D.Double(cx, cy), (float) outerR,
                    new float[]{0f, 0.8f, 1f},
                    new Color[]{new Color(248, 251, 255), new Color(238, 245, 254), new Color(224, 234, 248)});
            g.setPaint(cageBg);
            g.fill(new Ellipse2D.Double(cx - outerR, cy - outerR, outerR * 2, outerR * 2));

            // Back radial spokes
            g.setColor(new Color(186, 198, 216, 150));
            g.setStroke(new BasicStroke(1.0f));
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6.0;
                g.draw(new Line2D.Double(cx, cy, cx + Math.cos(a) * outerR, cy + Math.sin(a) * outerR));
            }
        }

        // Motion blur arc halo when spinning
        if (isOn && !mini) {
            g.setColor(new Color(59, 130, 246, 30));
            g.fill(new Ellipse2D.Double(cx - bladeR * 1.03, cy - bladeR * 1.03, bladeR * 2.06, bladeR * 2.06));
        }

        // 4 Sculpted Blue Blades
        for (int i = 0; i < 4; i++) {
            Graphics2D bg = (Graphics2D) g.create();
            bg.rotate(angleRad + i * (Math.PI / 2.0), cx, cy);

            Path2D blade = new Path2D.Double();
            blade.moveTo(cx, cy);
            blade.curveTo(cx + bladeR * 0.25, cy - bladeR * 0.45,
                    cx + bladeR * 0.96, cy - bladeR * 0.56,
                    cx + bladeR * 0.96, cy - bladeR * 0.08);
            blade.curveTo(cx + bladeR * 0.96, cy + bladeR * 0.36,
                    cx + bladeR * 0.36, cy + bladeR * 0.42,
                    cx, cy);
            blade.closePath();

            Color cLight = mini ? new Color(96, 165, 250) : new Color(59, 130, 246);
            Color cDark = new Color(29, 78, 216);
            bg.setPaint(new GradientPaint((float) cx, (float) (cy - bladeR * 0.4), cLight,
                    (float) (cx + bladeR), (float) (cy + bladeR * 0.3), cDark));
            bg.fill(blade);

            // Blade specular edge
            bg.setStroke(new BasicStroke(1.1f));
            bg.setColor(new Color(191, 219, 254, 150));
            bg.draw(blade);
            bg.dispose();
        }

        // Center hub cap
        double hubR = s * (mini ? 0.11 : 0.105);
        g.setPaint(new RadialGradientPaint(
                new Point2D.Double(cx - hubR * 0.25, cy - hubR * 0.25), (float) (hubR * 1.3),
                new float[]{0f, 0.7f, 1f},
                new Color[]{new Color(147, 197, 253), new Color(37, 99, 235), new Color(30, 64, 175)}));
        g.fill(new Ellipse2D.Double(cx - hubR, cy - hubR, hubR * 2, hubR * 2));
        g.setColor(new Color(224, 242, 254));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(new Ellipse2D.Double(cx - hubR, cy - hubR, hubR * 2, hubR * 2));

        // Front concentric wire grille + metallic outer rim
        if (!mini) {
            g.setStroke(new BasicStroke(1.0f));
            g.setColor(new Color(148, 163, 184, 135));
            for (double factor : new double[]{0.44, 0.66, 0.85}) {
                double rr = outerR * factor;
                g.draw(new Ellipse2D.Double(cx - rr, cy - rr, rr * 2, rr * 2));
            }
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4.0 + Math.PI / 8.0;
                g.draw(new Line2D.Double(cx + Math.cos(a) * hubR, cy + Math.sin(a) * hubR,
                        cx + Math.cos(a) * outerR, cy + Math.sin(a) * outerR));
            }

            // Outer chrome ring
            g.setStroke(new BasicStroke((float) Math.max(2.4, s * 0.032)));
            g.setPaint(new GradientPaint((float) (cx - outerR), (float) (cy - outerR), new Color(226, 232, 240),
                    (float) (cx + outerR), (float) (cy + outerR), new Color(148, 163, 184)));
            g.draw(new Ellipse2D.Double(cx - outerR, cy - outerR, outerR * 2, outerR * 2));
        }

        g.dispose();
    }

    /**
     * Draws a sleek split AC indoor unit with curved airflow ribbons when ON.
     */
    public static void drawACIllustration(Graphics2D g2, int cx, int cy, int width, int height,
                                          boolean isOn, ACMode mode, double wavePhase, boolean mini) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);

        double uw = width;
        double uh = mini ? height * 0.42 : height * 0.42;
        double ux = cx - uw / 2.0;
        double uy = mini ? cy - height * 0.40 : cy - height * 0.42;

        // Airflow waves below unit when ON
        if (isOn) {
            boolean heat = (mode == ACMode.HEAT);
            Color cTop = heat ? new Color(251, 146, 60, 165) : new Color(56, 189, 248, 175);
            Color cBot = heat ? new Color(251, 146, 60, 0) : new Color(56, 189, 248, 0);

            int streams = mini ? 3 : 5;
            double ventLeft = ux + uw * 0.16;
            double ventSpan = uw * 0.68;
            double flowLen = mini ? uh * 1.05 : height * 0.50;
            double startY = uy + uh - 2;

            for (int i = 0; i < streams; i++) {
                double frac = (streams == 1) ? 0.5 : (double) i / (streams - 1);
                double sx = ventLeft + ventSpan * frac;
                double spread = (frac - 0.5) * uw * 0.24;
                double sway = Math.sin(wavePhase + i * 0.9) * (mini ? 1.5 : 4.0);

                Path2D ribbon = new Path2D.Double();
                ribbon.moveTo(sx, startY);
                ribbon.curveTo(
                        sx + spread * 0.35 + sway, startY + flowLen * 0.36,
                        sx + spread * 0.75 - sway, startY + flowLen * 0.70,
                        sx + spread + sway * 0.5, startY + flowLen);

                g.setStroke(new BasicStroke((float) (mini ? 2.4 : 4.8), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setPaint(new GradientPaint((float) sx, (float) startY, cTop,
                        (float) (sx + spread), (float) (startY + flowLen), cBot));
                g.draw(ribbon);
            }
        }

        // Subtle shadow behind AC casing
        g.setColor(new Color(30, 58, 110, 26));
        g.fill(new RoundRectangle2D.Double(ux + 1, uy + 3, uw, uh, uh * 0.34, uh * 0.34));

        // Sleek white curved AC body
        RoundRectangle2D body = new RoundRectangle2D.Double(ux, uy, uw, uh, uh * 0.32, uh * 0.32);
        g.setPaint(new GradientPaint((float) ux, (float) uy, new Color(255, 255, 255),
                (float) ux, (float) (uy + uh), new Color(226, 234, 246)));
        g.fill(body);
        g.setStroke(new BasicStroke(1.1f));
        g.setColor(new Color(203, 213, 225));
        g.draw(body);

        // Front curved seam line
        g.setColor(new Color(214, 223, 236));
        g.draw(new Line2D.Double(ux + uw * 0.04, uy + uh * 0.62, ux + uw * 0.96, uy + uh * 0.62));

        // Bottom dark vent louver
        double ventH = uh * 0.20;
        double ventY = uy + uh - ventH - uh * 0.08;
        g.setPaint(new GradientPaint((float) ux, (float) ventY, new Color(30, 41, 59),
                (float) ux, (float) (ventY + ventH), new Color(71, 85, 105)));
        g.fill(new RoundRectangle2D.Double(ux + uw * 0.08, ventY, uw * 0.84, ventH, ventH, ventH));

        // Louver fin highlight
        g.setColor(new Color(148, 163, 184, 170));
        g.draw(new Line2D.Double(ux + uw * 0.10, ventY + ventH * 0.55, ux + uw * 0.90, ventY + ventH * 0.55));

        // Status indicator LED on right
        double ledR = Math.max(2.0, uh * 0.065);
        g.setColor(isOn ? (mode == ACMode.HEAT ? Theme.AMBER_LIGHT : Theme.CYAN_ACCENT) : new Color(148, 163, 184));
        g.fill(new Ellipse2D.Double(ux + uw * 0.85, uy + uh * 0.38, ledR * 2, ledR * 2));

        if (!mini) {
            // Subtle center badge strip
            g.setColor(new Color(148, 163, 184, 160));
            g.fill(new RoundRectangle2D.Double(cx - uw * 0.06, uy + uh * 0.25, uw * 0.12, uh * 0.08, 3, 3));
        } else {
            // Small snowflake below mini AC in Summary Card 3
            drawSnowflake(g, cx, (int) Math.round(cy + height * 0.33), (int) Math.max(7, height * 0.17), Theme.PRIMARY_BLUE);
        }

        g.dispose();
    }

    /**
     * Draws a crisp 6-branch geometric snowflake.
     */
    public static void drawSnowflake(Graphics2D g2, int cx, int cy, int radius, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        g.setColor(color);
        g.setStroke(new BasicStroke((float) Math.max(1.4, radius * 0.16), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3.0;
            double ex = cx + Math.cos(a) * radius;
            double ey = cy + Math.sin(a) * radius;
            g.draw(new Line2D.Double(cx, cy, ex, ey));

            double bx = cx + Math.cos(a) * radius * 0.60;
            double by = cy + Math.sin(a) * radius * 0.60;
            double arm = radius * 0.30;
            g.draw(new Line2D.Double(bx, by, bx + Math.cos(a + 0.85) * arm, by + Math.sin(a + 0.85) * arm));
            g.draw(new Line2D.Double(bx, by, bx + Math.cos(a - 0.85) * arm, by + Math.sin(a - 0.85) * arm));
        }
        g.dispose();
    }

    public static void drawFlameIcon(Graphics2D g2, int cx, int cy, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        g.setColor(color);
        double r = size * 0.42;
        Path2D p = new Path2D.Double();
        p.moveTo(cx, cy - r);
        p.curveTo(cx + r * 0.9, cy - r * 0.2, cx + r * 0.8, cy + r * 0.9, cx, cy + r);
        p.curveTo(cx - r * 0.8, cy + r * 0.9, cx - r * 0.9, cy - r * 0.2, cx, cy - r);
        p.closePath();
        g.fill(p);
        g.dispose();
    }

    public static void drawSparkleIcon(Graphics2D g2, int cx, int cy, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        g.setColor(color);
        double r = size * 0.46;
        double in = size * 0.15;
        Path2D p = new Path2D.Double();
        p.moveTo(cx, cy - r);
        p.quadTo(cx + in * 0.3, cy - in * 0.3, cx + r, cy);
        p.quadTo(cx + in * 0.3, cy + in * 0.3, cx, cy + r);
        p.quadTo(cx - in * 0.3, cy + in * 0.3, cx - r, cy);
        p.quadTo(cx - in * 0.3, cy - in * 0.3, cx, cy - r);
        p.closePath();
        g.fill(p);
        g.dispose();
    }

    public static void drawPowerIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        g.setColor(color);
        g.setStroke(new BasicStroke((float) Math.max(1.5, size * 0.14), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double cx = x + size / 2.0;
        double cy = y + size / 2.0;
        double r = size * 0.36;
        g.draw(new Arc2D.Double(cx - r, cy - r, r * 2, r * 2, 130, 280, Arc2D.OPEN));
        g.draw(new Line2D.Double(cx, cy - r * 1.15, cx, cy - r * 0.15));
        g.dispose();
    }

    public static void drawThermometerIcon(Graphics2D g2, int x, int y, int size) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        double cx = x + size * 0.50;
        double stemW = size * 0.24;
        double bulbR = size * 0.22;

        g.setColor(new Color(226, 232, 240));
        g.fill(new RoundRectangle2D.Double(cx - stemW / 2.0, y + size * 0.08, stemW, size * 0.65, stemW, stemW));
        g.fill(new Ellipse2D.Double(cx - bulbR, y + size * 0.54, bulbR * 2, bulbR * 2));

        g.setColor(new Color(239, 68, 68));
        double inW = stemW * 0.52;
        double inR = bulbR * 0.66;
        g.fill(new RoundRectangle2D.Double(cx - inW / 2.0, y + size * 0.28, inW, size * 0.42, inW, inW));
        g.fill(new Ellipse2D.Double(cx - inR, y + size * 0.54 + (bulbR - inR), inR * 2, inR * 2));
        g.dispose();
    }

    public static void drawCalendarIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        double pad = size * 0.12;
        double w = size - pad * 2;
        double h = size * 0.76;
        double top = y + size * 0.18;

        g.setColor(color);
        g.setStroke(new BasicStroke((float) Math.max(1.3, size * 0.09), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new RoundRectangle2D.Double(x + pad, top, w, h, size * 0.18, size * 0.18));
        g.draw(new Line2D.Double(x + pad, top + h * 0.30, x + pad + w, top + h * 0.30));
        g.draw(new Line2D.Double(x + size * 0.34, y + size * 0.08, x + size * 0.34, top + h * 0.12));
        g.draw(new Line2D.Double(x + size * 0.66, y + size * 0.08, x + size * 0.66, top + h * 0.12));

        double dot = size * 0.11;
        g.fill(new RoundRectangle2D.Double(x + size * 0.28, top + h * 0.48, dot, dot, 2, 2));
        g.fill(new RoundRectangle2D.Double(x + size * 0.45, top + h * 0.48, dot, dot, 2, 2));
        g.fill(new RoundRectangle2D.Double(x + size * 0.62, top + h * 0.48, dot, dot, 2, 2));
        g.fill(new RoundRectangle2D.Double(x + size * 0.28, top + h * 0.68, dot, dot, 2, 2));
        g.fill(new RoundRectangle2D.Double(x + size * 0.45, top + h * 0.68, dot, dot, 2, 2));
        g.dispose();
    }

    public static void drawClockIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        g.setColor(color);
        g.setStroke(new BasicStroke((float) Math.max(1.3, size * 0.10), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double pad = size * 0.14;
        double d = size - pad * 2;
        g.draw(new Ellipse2D.Double(x + pad, y + pad, d, d));
        double cx = x + size / 2.0;
        double cy = y + size / 2.0;
        g.draw(new Line2D.Double(cx, cy, cx, cy - d * 0.26));
        g.draw(new Line2D.Double(cx, cy, cx + d * 0.22, cy + d * 0.10));
        g.dispose();
    }

    public static void drawGearIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        g.setColor(color);
        double cx = x + size / 2.0;
        double cy = y + size / 2.0;
        double rOuter = size * 0.42;
        double rInner = size * 0.30;

        Path2D gear = new Path2D.Double();
        int teeth = 8;
        for (int i = 0; i < teeth * 2; i++) {
            double a1 = i * Math.PI / teeth - Math.PI / (teeth * 2.4);
            double a2 = i * Math.PI / teeth + Math.PI / (teeth * 2.4);
            double r = (i % 2 == 0) ? rOuter : rInner;
            if (i == 0) {
                gear.moveTo(cx + Math.cos(a1) * r, cy + Math.sin(a1) * r);
            } else {
                gear.lineTo(cx + Math.cos(a1) * r, cy + Math.sin(a1) * r);
            }
            gear.lineTo(cx + Math.cos(a2) * r, cy + Math.sin(a2) * r);
        }
        gear.closePath();

        // Subtract center hole using Area-free ring stroke trick: fill teeth + inner thick ring
        g.setStroke(new BasicStroke((float) (size * 0.16), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double ringR = size * 0.24;
        g.draw(new Ellipse2D.Double(cx - ringR, cy - ringR, ringR * 2, ringR * 2));
        for (int i = 0; i < teeth; i++) {
            double a = i * (2 * Math.PI / teeth);
            g.setStroke(new BasicStroke((float) (size * 0.15), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(cx + Math.cos(a) * ringR, cy + Math.sin(a) * ringR,
                    cx + Math.cos(a) * rOuter, cy + Math.sin(a) * rOuter));
        }
        g.dispose();
    }

    public static void drawLightningIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        g.setColor(color);
        double s = size;
        GeneralPath bolt = new GeneralPath();
        bolt.moveTo(x + s * 0.56, y + s * 0.08);
        bolt.lineTo(x + s * 0.22, y + s * 0.54);
        bolt.lineTo(x + s * 0.48, y + s * 0.54);
        bolt.lineTo(x + s * 0.40, y + s * 0.92);
        bolt.lineTo(x + s * 0.78, y + s * 0.44);
        bolt.lineTo(x + s * 0.52, y + s * 0.44);
        bolt.closePath();
        g.fill(bolt);
        g.dispose();
    }

    public static void drawStarIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        g.setColor(color);
        double cx = x + size / 2.0;
        double cy = y + size / 2.0;
        double rOuter = size * 0.45;
        double rInner = size * 0.20;
        Path2D star = new Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2.0 + i * Math.PI / 5.0;
            double r = (i % 2 == 0) ? rOuter : rInner;
            double px = cx + Math.cos(a) * r;
            double py = cy + Math.sin(a) * r;
            if (i == 0) {
                star.moveTo(px, py);
            } else {
                star.lineTo(px, py);
            }
        }
        star.closePath();
        g.fill(star);
        g.dispose();
    }

    public static void drawBarChartIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        g.setColor(color);
        double w = size * 0.19;
        double gap = size * 0.09;
        double base = y + size * 0.86;
        double[] heights = {0.34, 0.54, 0.74};
        double sx = x + size * 0.13;
        for (int i = 0; i < 3; i++) {
            double h = size * heights[i];
            g.fill(new RoundRectangle2D.Double(sx + i * (w + gap), base - h, w, h, w * 0.4, w * 0.4));
        }
        g.dispose();
    }

    public static void drawTrendUpIcon(Graphics2D g2, int cx, int cy, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        g.setColor(color);
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double h = size * 0.5;
        Path2D p = new Path2D.Double();
        p.moveTo(cx - h, cy + h * 0.45);
        p.lineTo(cx - h * 0.25, cy - h * 0.15);
        p.lineTo(cx + h * 0.15, cy + h * 0.15);
        p.lineTo(cx + h, cy - h * 0.50);
        g.draw(p);
        g.draw(new Line2D.Double(cx + h * 0.45, cy - h * 0.50, cx + h, cy - h * 0.50));
        g.draw(new Line2D.Double(cx + h, cy - h * 0.50, cx + h, cy + h * 0.02));
        g.dispose();
    }

    public static void drawArrowRight(Graphics2D g2, int cx, int cy, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        g.setColor(color);
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double r = size * 0.42;
        g.draw(new Line2D.Double(cx - r, cy, cx + r, cy));
        g.draw(new Line2D.Double(cx + r * 0.25, cy - r * 0.65, cx + r, cy));
        g.draw(new Line2D.Double(cx + r * 0.25, cy + r * 0.65, cx + r, cy));
        g.dispose();
    }

    public static void drawChevron(Graphics2D g2, int cx, int cy, int size, boolean up, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        g.setColor(color);
        g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double w = size * 0.42;
        double h = size * 0.24;
        if (up) {
            g.draw(new Line2D.Double(cx - w, cy + h, cx, cy - h));
            g.draw(new Line2D.Double(cx, cy - h, cx + w, cy + h));
        } else {
            g.draw(new Line2D.Double(cx - w, cy - h, cx, cy + h));
            g.draw(new Line2D.Double(cx, cy + h, cx + w, cy - h));
        }
        g.dispose();
    }

    public static void drawHouseOutline(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        g.setColor(color);
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double s = size;
        Path2D p = new Path2D.Double();
        p.moveTo(x + s * 0.14, y + s * 0.48);
        p.lineTo(x + s * 0.50, y + s * 0.15);
        p.lineTo(x + s * 0.86, y + s * 0.48);
        p.moveTo(x + s * 0.24, y + s * 0.42);
        p.lineTo(x + s * 0.24, y + s * 0.84);
        p.lineTo(x + s * 0.76, y + s * 0.84);
        p.lineTo(x + s * 0.76, y + s * 0.42);
        g.draw(p);
        g.dispose();
    }

    /**
     * Draws subtle flowing ambient wave accents and soft corner botanical leaves
     * matching the bottom corners of the reference dashboard.
     */
    public static void drawCornerBotanicalAccents(Graphics2D g2, int width, int height) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);

        // Soft glowing blue-cyan ambient waves along bottom-left
        Path2D wave1 = new Path2D.Double();
        wave1.moveTo(0, height - 48);
        wave1.curveTo(width * 0.10, height - 10, width * 0.22, height - 64, width * 0.34, height);
        wave1.lineTo(0, height);
        wave1.closePath();
        g.setPaint(new GradientPaint(0, height - 50, new Color(56, 189, 248, 36),
                width * 0.30f, height, new Color(34, 197, 94, 18)));
        g.fill(wave1);

        // Small decorative botanical sprout in bottom-right corner
        AffineTransform old = g.getTransform();
        g.translate(width - 28, height - 22);
        g.rotate(Math.toRadians(-25));
        g.setPaint(new GradientPaint(0, -18, new Color(74, 222, 128, 175), 0, 12, new Color(22, 163, 74, 190)));
        Path2D leafR = new Path2D.Double();
        leafR.moveTo(0, 14);
        leafR.curveTo(-12, 2, -10, -16, 4, -22);
        leafR.curveTo(14, -8, 12, 6, 0, 14);
        g.fill(leafR);
        g.setTransform(old);

        g.dispose();
    }

    /**
     * Draws a crisp procedural modern glass smart house fallback if the banner PNG asset isn't found.
     */
    public static void drawProceduralSmartHouse(Graphics2D g2, int x, int y, int w, int h) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);

        // Distant hills
        Path2D hill = new Path2D.Double();
        hill.moveTo(x, y + h * 0.78);
        hill.curveTo(x + w * 0.35, y + h * 0.56, x + w * 0.65, y + h * 0.62, x + w, y + h * 0.50);
        hill.lineTo(x + w, y + h);
        hill.lineTo(x, y + h);
        hill.closePath();
        g.setPaint(new GradientPaint(x, y + h * 0.5f, new Color(148, 182, 218, 150),
                x, y + h, new Color(112, 168, 134, 160)));
        g.fill(hill);

        // Modern house silhouette on right 52%
        double hx = x + w * 0.48;
        double hy = y + h * 0.18;
        double hw = w * 0.44;
        double hh = h * 0.66;

        // Upper floor
        g.setColor(new Color(241, 245, 249));
        g.fill(new RoundRectangle2D.Double(hx + hw * 0.16, hy, hw * 0.58, hh * 0.46, 4, 4));
        // Warm glowing upper windows
        g.setPaint(new GradientPaint((float) (hx + hw * 0.2), (float) hy, new Color(254, 240, 138),
                (float) (hx + hw * 0.6), (float) (hy + hh * 0.4), new Color(245, 158, 11)));
        g.fill(new RoundRectangle2D.Double(hx + hw * 0.22, hy + hh * 0.08, hw * 0.46, hh * 0.32, 3, 3));

        // Roof overhangs
        g.setColor(new Color(71, 85, 105));
        g.fill(new RoundRectangle2D.Double(hx + hw * 0.10, hy - 5, hw * 0.70, 9, 4, 4));

        // Lower floor
        g.setColor(new Color(248, 250, 252));
        g.fill(new RoundRectangle2D.Double(hx, hy + hh * 0.44, hw * 0.94, hh * 0.50, 4, 4));
        g.setPaint(new GradientPaint((float) hx, (float) (hy + hh * 0.44), new Color(254, 243, 199),
                (float) (hx + hw * 0.8), (float) (hy + hh * 0.9), new Color(251, 191, 36)));
        g.fill(new RoundRectangle2D.Double(hx + hw * 0.18, hy + hh * 0.52, hw * 0.68, hh * 0.36, 3, 3));

        // Lower roof overhang
        g.setColor(new Color(51, 65, 85));
        g.fill(new RoundRectangle2D.Double(hx - 6, hy + hh * 0.42, hw * 1.04, 8, 4, 4));

        g.dispose();
    }
}
