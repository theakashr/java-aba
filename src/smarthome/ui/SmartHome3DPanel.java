package smarthome.ui;

import smarthome.model.ACMode;
import smarthome.model.AirConditioner;
import smarthome.model.Appliance;
import smarthome.model.Fan;
import smarthome.model.Light;
import smarthome.model.SmartHomeManager;
import smarthome.model.SmartHomeState;

import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Cursor;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.RadialGradientPaint;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Advanced Pure-Java 3D Architectural Smart Home Renderer:
 * - Perspective projection with depth-sorted shaded polygons & soft translucency
 * - Curved 3D frustum/cylindrical meshes (lamps, 5-blade fan, potted plant)
 * - Auto Day/Night atmosphere with dramatic PointLight room illumination & floor pools
 * - Smooth camera preset tweening, orbit/pan/zoom, 360-degree Tour, and ray-picked 3D devices
 * - Glassmorphic Jarvis HUD & hovered appliance inspector
 */
public class SmartHome3DPanel extends JPanel {

    public enum CameraPreset {
        ISOMETRIC("Isometric", -35.0, 26.0, 14.2, 0.0, 1.20, 0.0),
        LIVING_ROOM("Living Room", -22.0, 18.0, 10.6, -2.3, 1.25, -0.4),
        BEDROOM("Bedroom", 34.0, 22.0, 10.8, 2.5, 1.15, -0.6),
        TOP_DOWN("Top View", -2.0, 72.0, 14.8, 0.0, 0.60, 0.0);

        private final String label;
        private final double yawDeg;
        private final double pitchDeg;
        private final double distance;
        private final double targetX;
        private final double targetY;
        private final double targetZ;

        CameraPreset(String label, double yawDeg, double pitchDeg, double distance,
                     double targetX, double targetY, double targetZ) {
            this.label = label;
            this.yawDeg = yawDeg;
            this.pitchDeg = pitchDeg;
            this.distance = distance;
            this.targetX = targetX;
            this.targetY = targetY;
            this.targetZ = targetZ;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum LightingMode {
        AUTO("Auto"),
        DAY("Day"),
        NIGHT("Night");

        private final String label;

        LightingMode(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    private static final class Vec3 {
        final double x;
        final double y;
        final double z;

        Vec3(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        Vec3 sub(Vec3 o) {
            return new Vec3(x - o.x, y - o.y, z - o.z);
        }

        Vec3 cross(Vec3 o) {
            return new Vec3(
                    y * o.z - z * o.y,
                    z * o.x - x * o.z,
                    x * o.y - y * o.x);
        }

        double dot(Vec3 o) {
            return x * o.x + y * o.y + z * o.z;
        }

        double length() {
            return Math.sqrt(x * x + y * y + z * z);
        }

        Vec3 normalize() {
            double len = length();
            if (len < 1e-9) {
                return new Vec3(0, 1, 0);
            }
            return new Vec3(x / len, y / len, z / len);
        }
    }

    private static final class ProjectedPoint {
        final double sx;
        final double sy;
        final double camZ;
        final boolean visible;

        ProjectedPoint(double sx, double sy, double camZ, boolean visible) {
            this.sx = sx;
            this.sy = sy;
            this.camZ = camZ;
            this.visible = visible;
        }
    }

    private static final class Face3D {
        final Polygon polygon;
        final double avgDepth;
        final Color fill;
        final Color stroke;
        final String applianceId;

        Face3D(Polygon polygon, double avgDepth, Color fill, Color stroke, String applianceId) {
            this.polygon = polygon;
            this.avgDepth = avgDepth;
            this.fill = fill;
            this.stroke = stroke;
            this.applianceId = applianceId;
        }
    }

    private static final class Line3D {
        final double x1, y1, x2, y2, depth;
        final Color color;
        final float width;

        Line3D(double x1, double y1, double x2, double y2, double depth, Color color, float width) {
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
            this.depth = depth;
            this.color = color;
            this.width = width;
        }
    }

    private static final class HitRegion {
        final String applianceId;
        final Polygon bounds;
        final double depth;

        HitRegion(String applianceId, Polygon bounds, double depth) {
            this.applianceId = applianceId;
            this.bounds = bounds;
            this.depth = depth;
        }
    }

    private final SmartHomeState state;
    private final Timer animTimer;

    // Live camera state & tween targets
    private double yawDeg = CameraPreset.ISOMETRIC.yawDeg;
    private double pitchDeg = CameraPreset.ISOMETRIC.pitchDeg;
    private double cameraDistance = CameraPreset.ISOMETRIC.distance;
    private double targetX = CameraPreset.ISOMETRIC.targetX;
    private double targetY = CameraPreset.ISOMETRIC.targetY;
    private double targetZ = CameraPreset.ISOMETRIC.targetZ;

    private double goalYawDeg = yawDeg;
    private double goalPitchDeg = pitchDeg;
    private double goalDistance = cameraDistance;
    private double goalTargetX = targetX;
    private double goalTargetY = targetY;
    private double goalTargetZ = targetZ;

    private LightingMode lightingMode = LightingMode.AUTO;
    private boolean autoTourEnabled = false;
    private String hudBannerText = "Nova ready — say \"Nova, turn on the light\"";

    // Animation state
    private double fanAngleRad = 0.0;
    private double airflowPhase = 0.0;
    private long lastTickNanos = System.nanoTime();

    // Mouse & picking state
    private Point dragStartPoint;
    private Point mousePoint;
    private double dragStartYaw;
    private double dragStartPitch;
    private double dragStartTargetX;
    private double dragStartTargetZ;
    private boolean panning = false;
    private boolean dragged = false;
    private String hoveredApplianceId = null;

    private final List<HitRegion> hitRegions = new ArrayList<HitRegion>();
    private final Map<String, Point2D.Double> applianceScreenCenters = new HashMap<String, Point2D.Double>();

    public SmartHome3DPanel(final SmartHomeState state) {
        this.state = state;
        setOpaque(false);
        setToolTipText("Left-drag: Orbit • Right-drag: Pan • Scroll: Zoom • Click 3D appliance to toggle");

        MouseAdapter mouseAdapter = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                dragStartPoint = e.getPoint();
                dragStartYaw = goalYawDeg;
                dragStartPitch = goalPitchDeg;
                dragStartTargetX = goalTargetX;
                dragStartTargetZ = goalTargetZ;
                panning = e.getButton() == MouseEvent.BUTTON3 || e.isShiftDown();
                dragged = false;
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (!dragged && e.getButton() == MouseEvent.BUTTON1) {
                    String picked = pickApplianceAt(e.getPoint());
                    if (picked != null) {
                        toggleAppliance(picked);
                    }
                }
                dragStartPoint = null;
                panning = false;
            }

            @Override
            public void mouseExited(MouseEvent e) {
                mousePoint = null;
                if (hoveredApplianceId != null) {
                    hoveredApplianceId = null;
                    setCursor(Cursor.getDefaultCursor());
                    repaint();
                }
            }
        };

        MouseMotionAdapter motionAdapter = new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                mousePoint = e.getPoint();
                if (dragStartPoint != null) {
                    int dx = e.getX() - dragStartPoint.x;
                    int dy = e.getY() - dragStartPoint.y;
                    if (Math.abs(dx) > 3 || Math.abs(dy) > 3) {
                        dragged = true;
                    }
                    if (panning) {
                        double yawRad = Math.toRadians(yawDeg);
                        double rx = Math.cos(yawRad);
                        double rz = -Math.sin(yawRad);
                        double fx = -Math.sin(yawRad);
                        double fz = -Math.cos(yawRad);
                        double scale = cameraDistance * 0.0014;
                        goalTargetX = clamp(dragStartTargetX - (dx * rx - dy * fx) * scale, -4.5, 4.5);
                        goalTargetZ = clamp(dragStartTargetZ - (dx * rz - dy * fz) * scale, -3.5, 3.5);
                    } else {
                        goalYawDeg = dragStartYaw + dx * 0.45;
                        goalPitchDeg = clamp(dragStartPitch + dy * 0.35, 8.0, 78.0);
                    }
                    repaint();
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                mousePoint = e.getPoint();
                String picked = pickApplianceAt(e.getPoint());
                if ((picked == null && hoveredApplianceId != null)
                        || (picked != null && !picked.equals(hoveredApplianceId))) {
                    hoveredApplianceId = picked;
                    setCursor(Cursor.getPredefinedCursor(picked != null ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                    repaint();
                } else if (picked != null) {
                    repaint();
                }
            }
        };

        addMouseListener(mouseAdapter);
        addMouseMotionListener(motionAdapter);
        addMouseWheelListener(new MouseAdapter() {
            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                goalDistance = clamp(goalDistance + e.getPreciseWheelRotation() * 0.90, 6.8, 22.0);
                repaint();
            }
        });

        animTimer = new Timer(30, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                long now = System.nanoTime();
                double dt = Math.min(0.1, (now - lastTickNanos) / 1_000_000_000.0);
                lastTickNanos = now;

                boolean needsRepaint = false;

                if (autoTourEnabled && dragStartPoint == null) {
                    goalYawDeg += dt * 16.0;
                    needsRepaint = true;
                }

                // Smooth camera easing
                if (Math.abs(goalYawDeg - yawDeg) > 0.04
                        || Math.abs(goalPitchDeg - pitchDeg) > 0.04
                        || Math.abs(goalDistance - cameraDistance) > 0.01
                        || Math.abs(goalTargetX - targetX) > 0.01
                        || Math.abs(goalTargetY - targetY) > 0.01
                        || Math.abs(goalTargetZ - targetZ) > 0.01) {
                    double ease = 0.22;
                    yawDeg += (goalYawDeg - yawDeg) * ease;
                    pitchDeg += (goalPitchDeg - pitchDeg) * ease;
                    cameraDistance += (goalDistance - cameraDistance) * ease;
                    targetX += (goalTargetX - targetX) * ease;
                    targetY += (goalTargetY - targetY) * ease;
                    targetZ += (goalTargetZ - targetZ) * ease;
                    needsRepaint = true;
                }

                if (state.isFanOn()) {
                    double speedFactor = 1.8 + state.getFanSpeed() * 1.55;
                    fanAngleRad = (fanAngleRad + dt * speedFactor * Math.PI) % (Math.PI * 2.0);
                    needsRepaint = true;
                }
                if (state.isAcOn()) {
                    airflowPhase = (airflowPhase + dt * 1.45) % 1.0;
                    needsRepaint = true;
                }
                if (needsRepaint && isShowing()) {
                    repaint();
                }
            }
        });
        animTimer.start();

        state.addListener(new SmartHomeState.StateListener() {
            @Override
            public void onStateChanged() {
                repaint();
            }
        });
    }

    public void setCameraPreset(CameraPreset preset) {
        if (preset != null) {
            this.goalYawDeg = preset.yawDeg;
            this.goalPitchDeg = preset.pitchDeg;
            this.goalDistance = preset.distance;
            this.goalTargetX = preset.targetX;
            this.goalTargetY = preset.targetY;
            this.goalTargetZ = preset.targetZ;
            repaint();
        }
    }

    public void setLightingMode(LightingMode mode) {
        if (mode != null) {
            this.lightingMode = mode;
            repaint();
        }
    }

    public LightingMode getLightingMode() {
        return lightingMode;
    }

    public void setAutoTourEnabled(boolean enabled) {
        this.autoTourEnabled = enabled;
        repaint();
    }

    public boolean isAutoTourEnabled() {
        return autoTourEnabled;
    }

    public void setHudBannerText(String text) {
        if (text != null && !text.trim().isEmpty()) {
            this.hudBannerText = text.trim();
            repaint();
        }
    }

    public void stopAnimation() {
        animTimer.stop();
    }

    private void toggleAppliance(String id) {
        Appliance app = state.getManager().findById(id);
        if (app != null) {
            boolean next = !app.isOn();
            state.setApplianceOn(id, next);
            setHudBannerText(app.getName() + " switched " + (next ? "ON" : "OFF"));
        }
    }

    private String pickApplianceAt(Point p) {
        String bestId = null;
        double bestDepth = Double.MAX_VALUE;
        for (HitRegion region : hitRegions) {
            if (region.bounds.contains(p) && region.depth < bestDepth) {
                bestDepth = region.depth;
                bestId = region.applianceId;
            }
        }
        return bestId;
    }

    private double resolveNightFactor() {
        if (lightingMode == LightingMode.DAY) {
            return 0.0;
        }
        if (lightingMode == LightingMode.NIGHT) {
            return 1.0;
        }
        int hour = state.getActiveClockCopy().get(Calendar.HOUR_OF_DAY);
        if (hour >= 19 || hour < 6) {
            return 1.0;
        }
        if (hour == 18 || hour == 6) {
            return 0.55;
        }
        return 0.0;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.applyQualityHints(g2);

        int w = getWidth();
        int h = getHeight();
        if (w <= 20 || h <= 20) {
            g2.dispose();
            return;
        }

        double nightFactor = resolveNightFactor();
        boolean l1On = state.isLight1On();
        boolean l2On = state.isLight2On();

        // Architectural studio backdrop shifting smoothly between Crisp Daylight & Deep Twilight
        Color bgTop = lerpColor(new Color(205, 226, 252), new Color(15, 23, 42), nightFactor);
        Color bgBot = lerpColor(new Color(238, 246, 255), new Color(30, 41, 66), nightFactor);
        RoundRectangle2D clipRect = new RoundRectangle2D.Double(0, 0, w, h, 20, 20);
        g2.setClip(clipRect);
        g2.setPaint(new GradientPaint(0, 0, bgTop, 0, h, bgBot));
        g2.fillRect(0, 0, w, h);

        // Ambient stars in Night mode backdrop
        if (nightFactor > 0.35) {
            g2.setColor(new Color(226, 232, 240, (int) Math.round(110 * nightFactor)));
            for (int i = 0; i < 24; i++) {
                int sx = (int) (((i * 197 + 43) % 997) / 997.0 * w);
                int sy = (int) (((i * 313 + 19) % 499) / 499.0 * (h * 0.42));
                int r = (i % 3 == 0) ? 2 : 1;
                g2.fillOval(sx, sy, r, r);
            }
        }

        // Studio floor vignette shadow under the house
        RadialGradientPaint floorHalo = new RadialGradientPaint(
                new Point2D.Double(w * 0.50, h * 0.64),
                (float) Math.max(120, Math.min(w, h) * 0.52),
                new float[]{0.0f, 0.7f, 1.0f},
                new Color[]{
                        new Color(15, 23, 42, (int) Math.round(45 + nightFactor * 55)),
                        new Color(15, 23, 42, 16),
                        new Color(15, 23, 42, 0)
                });
        g2.setPaint(floorHalo);
        g2.fill(new Ellipse2D.Double(w * 0.14, h * 0.42, w * 0.72, h * 0.46));

        // Camera vectors
        Vec3 target = new Vec3(targetX, targetY, targetZ);
        double yaw = Math.toRadians(yawDeg);
        double pitch = Math.toRadians(pitchDeg);
        double cosP = Math.cos(pitch);
        Vec3 camPos = new Vec3(
                target.x + cameraDistance * cosP * Math.sin(yaw),
                target.y + cameraDistance * Math.sin(pitch),
                target.z + cameraDistance * cosP * Math.cos(yaw));

        Vec3 forward = target.sub(camPos).normalize();
        Vec3 worldUp = new Vec3(0, 1, 0);
        Vec3 right = forward.cross(worldUp).normalize();
        Vec3 camUp = right.cross(forward).normalize();
        double fovScale = Math.min(w, h) * 1.18;

        List<Face3D> faces = new ArrayList<Face3D>();
        List<Line3D> detailLines = new ArrayList<Line3D>();
        hitRegions.clear();
        applianceScreenCenters.clear();

        Vec3 light1Pos = new Vec3(-2.65, 2.55, 0.25);
        Vec3 light2Pos = new Vec3(4.55, 1.45, -2.95);

        // 1. Architectural Base Slab & Two-Tone Room Floors
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -5.35, -0.30, -3.75, 5.35, 0.0, 3.75,
                new Color(100, 116, 139), new Color(71, 85, 105, 90), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);

        // Living Room Hardwood Floor
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -5.15, 0.0, -3.55, 0.15, 0.05, 3.55,
                new Color(214, 178, 134), new Color(172, 138, 96, 85), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);

        // Hardwood plank perspective lines in Living Room
        for (double px = -4.5; px < 0.0; px += 0.65) {
            addLine3D(detailLines, new Vec3(px, 0.055, -3.5), new Vec3(px, 0.055, 3.5),
                    camPos, forward, right, camUp, w, h, fovScale,
                    new Color(146, 108, 66, 70), 1.0f);
        }

        // Bedroom Stone/Tile Floor
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                0.22, 0.0, -3.55, 5.15, 0.05, 3.55,
                new Color(216, 224, 236), new Color(180, 192, 212, 85), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);

        for (double bx = 1.0; bx < 5.0; bx += 0.9) {
            addLine3D(detailLines, new Vec3(bx, 0.055, -3.5), new Vec3(bx, 0.055, 3.5),
                    camPos, forward, right, camUp, w, h, fovScale,
                    new Color(148, 163, 184, 55), 1.0f);
        }

        // 2. Walls, Baseboards, Doorway & Translucent Window
        // Back wall
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -5.35, 0.0, -3.75, 5.35, 3.22, -3.50,
                new Color(240, 244, 250), new Color(188, 200, 220, 90), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        // Back wall baseboard
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -5.15, 0.05, -3.50, 5.15, 0.20, -3.45,
                new Color(148, 163, 184), null, null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);

        // Left wall (split around window opening X: -5.35..-5.10, Z: -1.4..+1.0, Y: 1.05..2.45)
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -5.35, 0.0, -3.50, -5.10, 3.22, -1.40,
                new Color(232, 238, 248), new Color(184, 196, 216, 90), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -5.35, 0.0, 1.00, -5.10, 3.22, 3.75,
                new Color(232, 238, 248), new Color(184, 196, 216, 90), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -5.35, 0.0, -1.40, -5.10, 1.05, 1.00,
                new Color(232, 238, 248), new Color(184, 196, 216, 90), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -5.35, 2.45, -1.40, -5.10, 3.22, 1.00,
                new Color(232, 238, 248), new Color(184, 196, 216, 90), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);

        // Translucent Window Glass + Mullions
        Color glassCol = nightFactor > 0.5 ? new Color(30, 58, 110, 155) : new Color(147, 210, 252, 145);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -5.24, 1.06, -1.38, -5.18, 2.44, 0.98,
                glassCol, new Color(255, 255, 255, 160), null,
                0.0, false, light1Pos, false, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -5.26, 1.72, -1.40, -5.12, 1.78, 1.00,
                new Color(71, 85, 105), null, null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -5.26, 1.05, -0.23, -5.12, 2.45, -0.17,
                new Color(71, 85, 105), null, null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);

        // Right low architectural cutaway wall
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                5.10, 0.0, -3.50, 5.35, 1.65, 3.75,
                new Color(232, 238, 248), new Color(184, 196, 216, 90), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);

        // Partition wall between Living Room and Bedroom with wood doorframe
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                0.08, 0.0, -3.50, 0.28, 3.22, -0.75,
                new Color(236, 242, 250), new Color(184, 196, 216, 90), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                0.08, 0.0, 1.35, 0.28, 1.95, 3.50,
                new Color(236, 242, 250), new Color(184, 196, 216, 90), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                0.08, 2.25, -0.75, 0.28, 3.22, 1.35,
                new Color(236, 242, 250), new Color(184, 196, 216, 90), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);

        // Ceiling structural beams supporting Light 1 & Ceiling Fan
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -5.15, 3.08, -1.80, 0.15, 3.22, -1.50,
                new Color(190, 202, 220), new Color(148, 163, 184, 80), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -5.15, 3.08, 0.10, 0.15, 3.22, 0.40,
                new Color(190, 202, 220), new Color(148, 163, 184, 80), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);

        // Wall framed art in Living Room
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -4.45, 1.55, -3.50, -3.65, 2.35, -3.43,
                new Color(51, 65, 85), null, null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -4.38, 1.62, -3.45, -3.72, 2.28, -3.41,
                new Color(56, 189, 248), null, null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);

        // 3. Living Room Furniture + Contact Shadows
        // Plush area rug
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -4.15, 0.05, -1.35, -1.05, 0.08, 1.85,
                new Color(192, 212, 242), new Color(156, 182, 220, 70), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);

        // Modern Sectional Sofa + Cushions + Throw Pillows
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -4.85, 0.06, -1.10, -3.75, 0.50, 1.65,
                new Color(78, 114, 182), new Color(54, 84, 146, 80), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -4.95, 0.50, -1.10, -4.60, 1.04, 1.65,
                new Color(65, 98, 162), new Color(46, 72, 130, 80), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        // Throw pillows
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -4.58, 0.52, -0.90, -4.30, 0.86, -0.45,
                new Color(245, 158, 11), null, null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -4.58, 0.52, 0.95, -4.30, 0.86, 1.40,
                new Color(56, 189, 248), null, null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);

        // Translucent Glass-top Coffee Table + Steel Frame
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -3.15, 0.08, -0.35, -3.07, 0.42, -0.27, new Color(51, 65, 85), null, null, nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -2.05, 0.08, -0.35, -1.97, 0.42, -0.27, new Color(51, 65, 85), null, null, nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -3.15, 0.08, 0.82, -3.07, 0.42, 0.90, new Color(51, 65, 85), null, null, nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -2.05, 0.08, 0.82, -1.97, 0.42, 0.90, new Color(51, 65, 85), null, null, nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -3.22, 0.42, -0.42, -1.90, 0.47, 0.96,
                new Color(147, 210, 252, 165), new Color(255, 255, 255, 160), null,
                0.0, false, light1Pos, false, light2Pos);

        // Media Console & Glowing Smart TV against Partition Wall
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -0.55, 0.05, -3.05, 0.05, 0.56, -1.10,
                new Color(120, 86, 56), new Color(92, 64, 40, 85), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -0.16, 0.66, -2.85, -0.04, 1.62, -1.30,
                new Color(15, 23, 42), new Color(51, 65, 85), null,
                0.0, false, light1Pos, false, light2Pos);
        // Subtle glowing TV display panel
        Color tvGlow = (l1On || state.isFanOn() || state.isAcOn())
                ? new Color(56, 139, 246, 210)
                : new Color(30, 41, 59, 235);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                -0.19, 0.72, -2.79, -0.15, 1.56, -1.36,
                tvGlow, null, null,
                0.0, false, light1Pos, false, light2Pos);

        // Potted Indoor Plant (Curved 3D Pot + Angled Leaves)
        addFrustum3D(faces, camPos, forward, right, camUp, w, h, fovScale,
                -4.55, 0.05, 2.75, 0.24, 0.34, 0.52, 10,
                new Color(180, 96, 58), new Color(140, 72, 42, 80), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        for (int leaf = 0; leaf < 6; leaf++) {
            double ang = leaf * (Math.PI / 3.0);
            double lx = -4.55 + Math.cos(ang) * 0.42;
            double lz = 2.75 + Math.sin(ang) * 0.42;
            Vec3 p0 = new Vec3(-4.55, 0.56, 2.75);
            Vec3 p1 = new Vec3(-4.55 + Math.cos(ang - 0.25) * 0.24, 0.92, 2.75 + Math.sin(ang - 0.25) * 0.24);
            Vec3 p2 = new Vec3(lx, 1.05, lz);
            Vec3 p3 = new Vec3(-4.55 + Math.cos(ang + 0.25) * 0.24, 0.92, 2.75 + Math.sin(ang + 0.25) * 0.24);
            addQuad(faces, p0, p1, p2, p3, camPos, forward, right, camUp, w, h, fovScale,
                    new Color(34, 197, 94), new Color(21, 128, 61, 90), null,
                    nightFactor, l1On, light1Pos, l2On, light2Pos, false);
        }

        // 4. Bedroom Furniture
        // Cozy bedroom rug
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                1.50, 0.05, -2.50, 4.45, 0.08, 0.40,
                new Color(224, 232, 246), new Color(190, 202, 224, 70), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        // Bed frame + Headboard + Mattress + Layered Duvet + Pillows
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                1.85, 0.06, -3.40, 4.15, 0.46, -0.50,
                new Color(128, 90, 58), new Color(96, 66, 42, 85), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                1.85, 0.46, -3.45, 4.15, 1.32, -3.28,
                new Color(114, 78, 48), new Color(84, 58, 34, 85), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                1.92, 0.46, -3.26, 4.08, 0.72, -0.56,
                new Color(248, 250, 252), new Color(216, 224, 236, 70), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                1.92, 0.48, -2.25, 4.08, 0.76, -0.54,
                new Color(99, 152, 235), new Color(74, 124, 206, 70), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        // Pillows
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                2.08, 0.72, -3.16, 2.92, 0.90, -2.62,
                new Color(255, 255, 255), new Color(216, 224, 236, 80), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                3.08, 0.72, -3.16, 3.92, 0.90, -2.62,
                new Color(255, 255, 255), new Color(216, 224, 236, 80), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);
        // Bedside Nightstand
        addBox(faces, camPos, forward, right, camUp, w, h, fovScale,
                4.25, 0.05, -3.38, 4.95, 0.68, -2.62,
                new Color(146, 104, 68), new Color(110, 78, 50, 85), null,
                nightFactor, l1On, light1Pos, l2On, light2Pos);

        // 5. Interactive 3D Smart Appliances
        // A) Living Room Pendant Chandelier (Light 1)
        addPendantLight3D(faces, camPos, forward, right, camUp, w, h, fovScale,
                SmartHomeManager.LIGHT_1_ID, -2.65, 3.08, 0.25, l1On, nightFactor, l1On, light1Pos, l2On, light2Pos);

        // B) Bedroom Designer Nightstand Lamp (Light 2)
        addTableLamp3D(faces, camPos, forward, right, camUp, w, h, fovScale,
                SmartHomeManager.LIGHT_2_ID, 4.60, 0.68, -3.00, l2On, nightFactor, l1On, light1Pos, l2On, light2Pos);

        // C) Living Room 5-Blade Ceiling Fan (Fan 1)
        addCeilingFan3D(faces, camPos, forward, right, camUp, w, h, fovScale,
                SmartHomeManager.FAN_ID, -1.65, 3.08, -1.65, state.isFanOn(), state.getFanSpeed(),
                nightFactor, l1On, light1Pos, l2On, light2Pos);

        // D) Master Split Air Conditioner (AC 1)
        addAC3D(faces, camPos, forward, right, camUp, w, h, fovScale,
                SmartHomeManager.AC_ID, -2.65, 2.48, -3.48, state.isAcOn(), state.getAcMode(),
                nightFactor, l1On, light1Pos, l2On, light2Pos);

        // E) Custom user-added appliances
        addCustomAppliances3D(faces, camPos, forward, right, camUp, w, h, fovScale,
                nightFactor, l1On, light1Pos, l2On, light2Pos);

        // Sort faces back-to-front
        Collections.sort(faces, new Comparator<Face3D>() {
            @Override
            public int compare(Face3D a, Face3D b) {
                return Double.compare(b.avgDepth, a.avgDepth);
            }
        });

        // Paint floor lines before furniture/appliances? Sort carefully or paint with depth check:
        // Floor plank lines sit on Y=0.055; paint them right after the floor slab or interleaved:
        for (Line3D line : detailLines) {
            g2.setColor(line.color);
            g2.setStroke(new BasicStroke(line.width));
            g2.draw(new Line2D.Double(line.x1, line.y1, line.x2, line.y2));
        }

        for (Face3D face : faces) {
            g2.setColor(face.fill);
            g2.fillPolygon(face.polygon);
            if (face.stroke != null) {
                boolean highlighted = face.applianceId != null && face.applianceId.equals(hoveredApplianceId);
                g2.setStroke(new BasicStroke(highlighted ? 2.2f : 0.95f));
                g2.setColor(highlighted ? Theme.PRIMARY_BLUE : face.stroke);
                g2.drawPolygon(face.polygon);
            }
        }

        // Volumetric floor & bulb light pools
        drawLightPoolOverlay(g2, camPos, forward, right, camUp, w, h, fovScale,
                -2.65, 0.07, 0.25, SmartHomeManager.LIGHT_1_ID, l1On, 130, nightFactor);
        drawLightPoolOverlay(g2, camPos, forward, right, camUp, w, h, fovScale,
                4.55, 0.07, -2.95, SmartHomeManager.LIGHT_2_ID, l2On, 110, nightFactor);

        // Fan speed motion blur ring & swirling breeze
        if (state.isFanOn()) {
            drawFanMotionOverlay(g2, camPos, forward, right, camUp, w, h, fovScale,
                    -1.65, 2.66, -1.65, state.getFanSpeed());
        }

        // AC animated curved airflow waves
        if (state.isAcOn()) {
            drawAcAirflowOverlay(g2, camPos, forward, right, camUp, w, h, fovScale,
                    -2.65, 2.26, -3.05, state.getAcMode());
        }

        // Crisp appliance tags
        drawApplianceLabels(g2);

        // Glassmorphic HUD overlays (Jarvis status + Day/Night badge + Hover inspector)
        drawGlassmorphicHud(g2, w, h, nightFactor);

        g2.dispose();
    }

    private void addPendantLight3D(List<Face3D> faces, Vec3 camPos, Vec3 forward, Vec3 right, Vec3 camUp,
                                   int w, int h, double fov, String id, double cx, double ceilingY, double cz,
                                   boolean isOn, double nightFactor, boolean l1On, Vec3 l1Pos, boolean l2On, Vec3 l2Pos) {
        // Canopy + stem
        addFrustum3D(faces, camPos, forward, right, camUp, w, h, fov,
                cx, ceilingY - 0.06, cz, 0.16, 0.12, 0.06, 10,
                new Color(71, 85, 105), null, id, nightFactor, l1On, l1Pos, l2On, l2Pos);
        addBox(faces, camPos, forward, right, camUp, w, h, fov,
                cx - 0.03, ceilingY - 0.42, cz - 0.03, cx + 0.03, ceilingY - 0.06, cz + 0.03,
                new Color(71, 85, 105), null, id, nightFactor, l1On, l1Pos, l2On, l2Pos);

        // 10-sided flared pendant lampshade
        Color shade = isOn ? new Color(254, 240, 138) : new Color(203, 213, 225);
        addFrustum3D(faces, camPos, forward, right, camUp, w, h, fov,
                cx, ceilingY - 0.66, cz, 0.36, 0.14, 0.25, 10,
                shade, new Color(148, 163, 184, 110), id, isOn ? 0.0 : nightFactor, l1On, l1Pos, l2On, l2Pos);

        // Glowing bulb core (emissive when ON)
        Color bulb = isOn ? new Color(253, 224, 71) : new Color(148, 163, 184);
        addFrustum3D(faces, camPos, forward, right, camUp, w, h, fov,
                cx, ceilingY - 0.76, cz, 0.14, 0.14, 0.12, 8,
                bulb, isOn ? new Color(245, 158, 11) : null, id, isOn ? 0.0 : nightFactor, false, l1Pos, false, l2Pos);

        recordApplianceCenter(id, new Vec3(cx, ceilingY - 0.56, cz), camPos, forward, right, camUp, w, h, fov);
    }

    private void addTableLamp3D(List<Face3D> faces, Vec3 camPos, Vec3 forward, Vec3 right, Vec3 camUp,
                                int w, int h, double fov, String id, double cx, double baseY, double cz,
                                boolean isOn, double nightFactor, boolean l1On, Vec3 l1Pos, boolean l2On, Vec3 l2Pos) {
        // Cylindrical brass/slate stand
        addFrustum3D(faces, camPos, forward, right, camUp, w, h, fov,
                cx, baseY, cz, 0.15, 0.06, 0.10, 10,
                new Color(71, 85, 105), null, id, nightFactor, l1On, l1Pos, l2On, l2Pos);
        addFrustum3D(faces, camPos, forward, right, camUp, w, h, fov,
                cx, baseY + 0.10, cz, 0.04, 0.04, 0.32, 8,
                new Color(148, 163, 184), null, id, nightFactor, l1On, l1Pos, l2On, l2Pos);

        // Warm fabric drum/conical shade
        Color shade = isOn ? new Color(254, 240, 138) : new Color(226, 232, 240);
        addFrustum3D(faces, camPos, forward, right, camUp, w, h, fov,
                cx, baseY + 0.36, cz, 0.28, 0.20, 0.30, 10,
                shade, new Color(148, 163, 184, 100), id, isOn ? 0.0 : nightFactor, l1On, l1Pos, l2On, l2Pos);

        recordApplianceCenter(id, new Vec3(cx, baseY + 0.52, cz), camPos, forward, right, camUp, w, h, fov);
    }

    private void addCeilingFan3D(List<Face3D> faces, Vec3 camPos, Vec3 forward, Vec3 right, Vec3 camUp,
                                 int w, int h, double fov, String id, double cx, double ceilingY, double cz,
                                 boolean isOn, int speed, double nightFactor,
                                 boolean l1On, Vec3 l1Pos, boolean l2On, Vec3 l2Pos) {
        // Downrod
        addFrustum3D(faces, camPos, forward, right, camUp, w, h, fov,
                cx, ceilingY - 0.34, cz, 0.05, 0.05, 0.34, 8,
                new Color(100, 116, 139), null, id, nightFactor, l1On, l1Pos, l2On, l2Pos);
        // 10-sided motor housing
        Color hubColor = isOn ? new Color(37, 99, 235) : new Color(148, 163, 184);
        addFrustum3D(faces, camPos, forward, right, camUp, w, h, fov,
                cx, ceilingY - 0.50, cz, 0.26, 0.26, 0.16, 10,
                hubColor, new Color(30, 58, 138, 120), id, nightFactor, l1On, l1Pos, l2On, l2Pos);

        // 5 Tapered aerodynamic 3D blades
        double bladeLen = 1.12;
        double bladeY = ceilingY - 0.42;
        Color bladeCol = isOn ? new Color(224, 242, 254) : new Color(203, 213, 225);
        Color bladeStroke = isOn ? new Color(56, 139, 246, 180) : new Color(148, 163, 184, 130);

        for (int i = 0; i < 5; i++) {
            double angle = fanAngleRad + i * (Math.PI * 2.0 / 5.0);
            double cosA = Math.cos(angle);
            double sinA = Math.sin(angle);
            double px = -sinA;
            double pz = cosA;

            double r0 = 0.24;
            double w0 = 0.08;
            double w1 = 0.15;
            Vec3 p0 = new Vec3(cx + cosA * r0 - px * w0, bladeY + 0.025, cz + sinA * r0 - pz * w0);
            Vec3 p1 = new Vec3(cx + cosA * bladeLen - px * w1, bladeY - 0.025, cz + sinA * bladeLen - pz * w1);
            Vec3 p2 = new Vec3(cx + cosA * bladeLen + px * w1, bladeY + 0.025, cz + sinA * bladeLen + pz * w1);
            Vec3 p3 = new Vec3(cx + cosA * r0 + px * w0, bladeY + 0.045, cz + sinA * r0 + pz * w0);

            addQuad(faces, p0, p1, p2, p3, camPos, forward, right, camUp, w, h, fov,
                    bladeCol, bladeStroke, id, nightFactor, l1On, l1Pos, l2On, l2Pos, false);
        }
        recordApplianceCenter(id, new Vec3(cx, bladeY, cz), camPos, forward, right, camUp, w, h, fov);
    }

    private void addAC3D(List<Face3D> faces, Vec3 camPos, Vec3 forward, Vec3 right, Vec3 camUp,
                         int w, int h, double fov, String id, double cx, double cy, double cz,
                         boolean isOn, ACMode mode, double nightFactor,
                         boolean l1On, Vec3 l1Pos, boolean l2On, Vec3 l2Pos) {
        // Sleek split AC body
        addBox(faces, camPos, forward, right, camUp, w, h, fov,
                cx - 1.10, cy - 0.26, cz, cx + 1.10, cy + 0.26, cz + 0.44,
                new Color(248, 250, 252), new Color(186, 198, 216, 120), id,
                nightFactor, l1On, l1Pos, l2On, l2Pos);
        // Dark top intake vent
        addBox(faces, camPos, forward, right, camUp, w, h, fov,
                cx - 0.96, cy + 0.25, cz + 0.08, cx + 0.96, cy + 0.27, cz + 0.36,
                new Color(71, 85, 105), null, id, nightFactor, l1On, l1Pos, l2On, l2Pos);

        // Status LED bar
        Color stripColor = !isOn ? new Color(148, 163, 184)
                : (mode == ACMode.HEAT ? new Color(249, 115, 22)
                : (mode == ACMode.AUTO ? new Color(34, 197, 94) : new Color(14, 165, 233)));
        addBox(faces, camPos, forward, right, camUp, w, h, fov,
                cx - 0.92, cy - 0.04, cz + 0.43, cx + 0.92, cy + 0.04, cz + 0.46,
                stripColor, null, id, isOn ? 0.0 : nightFactor, false, l1Pos, false, l2Pos);

        // Articulated Louver Flap (tilts open when ON)
        double louverTilt = isOn ? 0.14 : 0.0;
        Vec3 l0 = new Vec3(cx - 0.95, cy - 0.22, cz + 0.42);
        Vec3 l1 = new Vec3(cx + 0.95, cy - 0.22, cz + 0.42);
        Vec3 l2 = new Vec3(cx + 0.95, cy - 0.22 - louverTilt, cz + 0.42 + (isOn ? 0.20 : 0.04));
        Vec3 l3 = new Vec3(cx - 0.95, cy - 0.22 - louverTilt, cz + 0.42 + (isOn ? 0.20 : 0.04));
        addQuad(faces, l0, l1, l2, l3, camPos, forward, right, camUp, w, h, fov,
                new Color(226, 232, 240), new Color(148, 163, 184, 110), id,
                nightFactor, l1On, l1Pos, l2On, l2Pos, false);

        recordApplianceCenter(id, new Vec3(cx, cy + 0.05, cz + 0.26), camPos, forward, right, camUp, w, h, fov);
    }

    private void addCustomAppliances3D(List<Face3D> faces, Vec3 camPos, Vec3 forward, Vec3 right, Vec3 camUp,
                                       int w, int h, double fov, double nightFactor,
                                       boolean l1On, Vec3 l1Pos, boolean l2On, Vec3 l2Pos) {
        int slot = 0;
        for (Appliance app : state.getManager().getAppliances()) {
            String id = app.getId();
            if (SmartHomeManager.LIGHT_1_ID.equals(id) || SmartHomeManager.LIGHT_2_ID.equals(id)
                    || SmartHomeManager.FAN_ID.equals(id) || SmartHomeManager.AC_ID.equals(id)) {
                continue;
            }
            double cx = 1.1 + (slot % 3) * 1.35;
            double cz = 2.45 - (slot / 3) * 1.15;
            Color body = app.isOn() ? new Color(34, 197, 94) : new Color(148, 163, 184);
            addFrustum3D(faces, camPos, forward, right, camUp, w, h, fov,
                    cx, 0.05, cz, 0.34, 0.28, 0.56, 8,
                    body, new Color(71, 85, 105, 120), id, app.isOn() ? 0.0 : nightFactor, l1On, l1Pos, l2On, l2Pos);
            recordApplianceCenter(id, new Vec3(cx, 0.64, cz), camPos, forward, right, camUp, w, h, fov);
            slot++;
        }
    }

    private void drawLightPoolOverlay(Graphics2D g2, Vec3 camPos, Vec3 forward, Vec3 right, Vec3 camUp,
                                      int w, int h, double fov,
                                      double fx, double fy, double fz,
                                      String lightId, boolean on, int radius, double nightFactor) {
        if (!on) {
            return;
        }
        Composite prev = g2.getComposite();
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1.0f));

        // Bulb halo
        Point2D.Double center = applianceScreenCenters.get(lightId);
        if (center != null) {
            int r = (int) Math.round(radius * (1.0 + nightFactor * 0.28));
            int alphaCore = (int) Math.round(145 + nightFactor * 75);
            RadialGradientPaint glow = new RadialGradientPaint(
                    new Point2D.Double(center.x, center.y + 12),
                    r,
                    new float[]{0.0f, 0.42f, 1.0f},
                    new Color[]{
                            new Color(254, 240, 138, alphaCore),
                            new Color(253, 224, 71, 55),
                            new Color(253, 224, 71, 0)
                    });
            g2.setPaint(glow);
            g2.fill(new Ellipse2D.Double(center.x - r, center.y + 12 - r, r * 2.0, r * 2.0));
        }

        // Floor light pool
        ProjectedPoint floorPt = project(new Vec3(fx, fy, fz), camPos, forward, right, camUp, w, h, fov);
        if (floorPt.visible) {
            int pr = (int) Math.round(radius * 1.15);
            RadialGradientPaint floorGlow = new RadialGradientPaint(
                    new Point2D.Double(floorPt.sx, floorPt.sy),
                    pr,
                    new float[]{0.0f, 0.55f, 1.0f},
                    new Color[]{
                            new Color(254, 240, 138, (int) Math.round(65 + nightFactor * 85)),
                            new Color(253, 224, 71, (int) Math.round(20 + nightFactor * 35)),
                            new Color(253, 224, 71, 0)
                    });
            g2.setPaint(floorGlow);
            g2.fill(new Ellipse2D.Double(floorPt.sx - pr, floorPt.sy - pr * 0.55, pr * 2.0, pr * 1.1));
        }
        g2.setComposite(prev);
    }

    private void drawFanMotionOverlay(Graphics2D g2, Vec3 camPos, Vec3 forward, Vec3 right, Vec3 camUp,
                                      int w, int h, double fov, double cx, double cy, double cz, int speed) {
        g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int alpha = 45 + speed * 22;
        g2.setColor(new Color(56, 189, 248, alpha));
        for (int arc = 0; arc < 2; arc++) {
            double start = fanAngleRad + arc * Math.PI;
            double r = 1.18;
            ProjectedPoint prev = null;
            for (int step = 0; step <= 8; step++) {
                double a = start + step * 0.16;
                ProjectedPoint pt = project(
                        new Vec3(cx + Math.cos(a) * r, cy, cz + Math.sin(a) * r),
                        camPos, forward, right, camUp, w, h, fov);
                if (prev != null && prev.visible && pt.visible) {
                    g2.draw(new Line2D.Double(prev.sx, prev.sy, pt.sx, pt.sy));
                }
                prev = pt;
            }
        }
    }

    private void drawAcAirflowOverlay(Graphics2D g2, Vec3 camPos, Vec3 forward, Vec3 right, Vec3 camUp,
                                      int w, int h, double fov, double cx, double cy, double cz, ACMode mode) {
        Color flowColor = mode == ACMode.HEAT
                ? new Color(249, 115, 22, 165)
                : (mode == ACMode.AUTO ? new Color(34, 197, 94, 165) : new Color(56, 189, 248, 175));
        g2.setColor(flowColor);
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        for (int stream = -2; stream <= 2; stream++) {
            double sx = cx + stream * 0.38;
            double offset = (airflowPhase + (stream + 2) * 0.18) % 1.0;
            Vec3 pStart = new Vec3(sx, cy - offset * 1.05, cz + offset * 1.75);
            Vec3 pEnd = new Vec3(sx, cy - (offset + 0.20) * 1.05, cz + (offset + 0.20) * 1.75);
            ProjectedPoint a = project(pStart, camPos, forward, right, camUp, w, h, fov);
            ProjectedPoint b = project(pEnd, camPos, forward, right, camUp, w, h, fov);
            if (a.visible && b.visible) {
                g2.draw(new Line2D.Double(a.sx, a.sy, b.sx, b.sy));
            }
        }
    }

    private void drawApplianceLabels(Graphics2D g2) {
        g2.setFont(Theme.bold(11.0f));
        FontMetrics fm = g2.getFontMetrics();

        for (Map.Entry<String, Point2D.Double> entry : applianceScreenCenters.entrySet()) {
            String id = entry.getKey();
            Appliance app = state.getManager().findById(id);
            if (app == null) {
                continue;
            }
            Point2D.Double pt = entry.getValue();
            String shortTitle = shortLabelFor(app);
            boolean on = app.isOn();
            boolean hovered = id.equals(hoveredApplianceId);

            int textW = fm.stringWidth(shortTitle);
            int pillW = textW + 18;
            int pillH = 22;
            int px = (int) Math.round(pt.x - pillW / 2.0);
            int py = (int) Math.round(pt.y - pillH - 8);

            g2.setColor(hovered ? Theme.PRIMARY_BLUE
                    : (on ? new Color(22, 163, 74, 232) : new Color(51, 65, 85, 205)));
            g2.fill(new RoundRectangle2D.Double(px, py, pillW, pillH, pillH, pillH));
            g2.setColor(new Color(255, 255, 255, 225));
            g2.setStroke(new BasicStroke(hovered ? 1.6f : 1.0f));
            g2.draw(new RoundRectangle2D.Double(px, py, pillW, pillH, pillH, pillH));

            g2.setColor(Color.WHITE);
            g2.drawString(shortTitle, px + 9, py + (pillH - fm.getHeight()) / 2 + fm.getAscent());
        }
    }

    private void drawGlassmorphicHud(Graphics2D g2, int w, int h, double nightFactor) {
        // Top-left Jarvis Reply Glass Pill
        g2.setFont(Theme.bold(11.5f));
        FontMetrics fm = g2.getFontMetrics();
        String msg = hudBannerText;
        if (msg.length() > 64) {
            msg = msg.substring(0, 61) + "...";
        }
        int pillW = Math.min(w - 220, fm.stringWidth(msg) + 34);
        int pillH = 30;
        g2.setColor(new Color(15, 23, 42, 170));
        g2.fill(new RoundRectangle2D.Double(14, 14, pillW, pillH, pillH, pillH));
        g2.setColor(new Color(255, 255, 255, 70));
        g2.setStroke(new BasicStroke(1.0f));
        g2.draw(new RoundRectangle2D.Double(14, 14, pillW, pillH, pillH, pillH));

        g2.setColor(new Color(56, 189, 248));
        g2.fillOval(24, 24, 9, 9);
        g2.setColor(Color.WHITE);
        g2.drawString(msg, 40, 14 + (pillH - fm.getHeight()) / 2 + fm.getAscent());

        // Top-right Atmosphere + Power HUD Pill
        String envLabel = (nightFactor >= 0.5 ? "Night Mode" : "Daylight") + " • " + state.getTotalCurrentWatts() + " W";
        int rw = fm.stringWidth(envLabel) + 26;
        int rx = w - rw - 14;
        g2.setColor(new Color(15, 23, 42, 170));
        g2.fill(new RoundRectangle2D.Double(rx, 14, rw, pillH, pillH, pillH));
        g2.setColor(new Color(255, 255, 255, 70));
        g2.draw(new RoundRectangle2D.Double(rx, 14, rw, pillH, pillH, pillH));
        g2.setColor(Color.WHITE);
        g2.drawString(envLabel, rx + 13, 14 + (pillH - fm.getHeight()) / 2 + fm.getAscent());

        // Hovered 3D Device Inspector Tooltip
        if (hoveredApplianceId != null && mousePoint != null) {
            Appliance hovered = state.getManager().findById(hoveredApplianceId);
            if (hovered != null) {
                String info = String.format("%s • %s (%.0f W) — Click to toggle",
                        hovered.getName(), hovered.isOn() ? "ON" : "OFF", hovered.getCurrentPowerWatts());
                int iw = fm.stringWidth(info) + 22;
                int ix = clampInt(mousePoint.x + 14, 10, Math.max(10, w - iw - 10));
                int iy = clampInt(mousePoint.y + 18, 48, Math.max(48, h - 36));
                g2.setColor(new Color(15, 23, 42, 215));
                g2.fill(new RoundRectangle2D.Double(ix, iy, iw, 28, 12, 12));
                g2.setColor(new Color(56, 189, 248, 180));
                g2.draw(new RoundRectangle2D.Double(ix, iy, iw, 28, 12, 12));
                g2.setColor(Color.WHITE);
                g2.drawString(info, ix + 11, iy + (28 - fm.getHeight()) / 2 + fm.getAscent());
            }
        }
    }

    private String shortLabelFor(Appliance app) {
        String status = app.isOn() ? "ON" : "OFF";
        if (app instanceof Fan) {
            return "Fan (" + (app.isOn() ? "Spd " + ((Fan) app).getSpeed() : "OFF") + ")";
        }
        if (app instanceof AirConditioner) {
            AirConditioner ac = (AirConditioner) app;
            return "AC (" + (ac.isOn() ? ac.getTemperatureC() + "°C" : "OFF") + ")";
        }
        if (app instanceof Light) {
            if (SmartHomeManager.LIGHT_1_ID.equals(app.getId())) {
                return "Light 1 (" + status + ")";
            }
            if (SmartHomeManager.LIGHT_2_ID.equals(app.getId())) {
                return "Light 2 (" + status + ")";
            }
        }
        return app.getName() + " (" + status + ")";
    }

    private void recordApplianceCenter(String id, Vec3 worldPos, Vec3 camPos, Vec3 forward, Vec3 right, Vec3 camUp,
                                       int w, int h, double fov) {
        ProjectedPoint pt = project(worldPos, camPos, forward, right, camUp, w, h, fov);
        if (pt.visible) {
            applianceScreenCenters.put(id, new Point2D.Double(pt.sx, pt.sy));
        }
    }

    private void addLine3D(List<Line3D> lines, Vec3 a, Vec3 b,
                           Vec3 camPos, Vec3 forward, Vec3 right, Vec3 camUp,
                           int w, int h, double fov, Color color, float width) {
        ProjectedPoint pa = project(a, camPos, forward, right, camUp, w, h, fov);
        ProjectedPoint pb = project(b, camPos, forward, right, camUp, w, h, fov);
        if (pa.visible && pb.visible) {
            lines.add(new Line3D(pa.sx, pa.sy, pb.sx, pb.sy, (pa.camZ + pb.camZ) * 0.5, color, width));
        }
    }

    private void addFrustum3D(List<Face3D> faces, Vec3 camPos, Vec3 forward, Vec3 right, Vec3 camUp,
                              int w, int h, double fov,
                              double cx, double baseY, double cz,
                              double rBottom, double rTop, double height, int segments,
                              Color baseColor, Color strokeColor, String applianceId,
                              double nightFactor, boolean l1On, Vec3 l1Pos, boolean l2On, Vec3 l2Pos) {
        Vec3[] bot = new Vec3[segments];
        Vec3[] top = new Vec3[segments];
        for (int i = 0; i < segments; i++) {
            double ang = i * (Math.PI * 2.0 / segments);
            double cosA = Math.cos(ang);
            double sinA = Math.sin(ang);
            bot[i] = new Vec3(cx + cosA * rBottom, baseY, cz + sinA * rBottom);
            top[i] = new Vec3(cx + cosA * rTop, baseY + height, cz + sinA * rTop);
        }
        for (int i = 0; i < segments; i++) {
            int next = (i + 1) % segments;
            addQuad(faces, bot[i], bot[next], top[next], top[i],
                    camPos, forward, right, camUp, w, h, fov,
                    baseColor, strokeColor, applianceId, nightFactor, l1On, l1Pos, l2On, l2Pos, false);
        }
    }

    private void addBox(List<Face3D> faces, Vec3 camPos, Vec3 forward, Vec3 right, Vec3 camUp,
                        int w, int h, double fov,
                        double x0, double y0, double z0, double x1, double y1, double z1,
                        Color baseColor, Color strokeColor, String applianceId,
                        double nightFactor, boolean l1On, Vec3 l1Pos, boolean l2On, Vec3 l2Pos) {
        Vec3 v000 = new Vec3(x0, y0, z0);
        Vec3 v100 = new Vec3(x1, y0, z0);
        Vec3 v110 = new Vec3(x1, y1, z0);
        Vec3 v010 = new Vec3(x0, y1, z0);

        Vec3 v001 = new Vec3(x0, y0, z1);
        Vec3 v101 = new Vec3(x1, y0, z1);
        Vec3 v111 = new Vec3(x1, y1, z1);
        Vec3 v011 = new Vec3(x0, y1, z1);

        addQuad(faces, v001, v101, v111, v011, camPos, forward, right, camUp, w, h, fov, baseColor, strokeColor, applianceId, nightFactor, l1On, l1Pos, l2On, l2Pos, true);
        addQuad(faces, v100, v000, v010, v110, camPos, forward, right, camUp, w, h, fov, baseColor, strokeColor, applianceId, nightFactor, l1On, l1Pos, l2On, l2Pos, true);
        addQuad(faces, v000, v001, v011, v010, camPos, forward, right, camUp, w, h, fov, baseColor, strokeColor, applianceId, nightFactor, l1On, l1Pos, l2On, l2Pos, true);
        addQuad(faces, v101, v100, v110, v111, camPos, forward, right, camUp, w, h, fov, baseColor, strokeColor, applianceId, nightFactor, l1On, l1Pos, l2On, l2Pos, true);
        addQuad(faces, v011, v111, v110, v010, camPos, forward, right, camUp, w, h, fov, baseColor, strokeColor, applianceId, nightFactor, l1On, l1Pos, l2On, l2Pos, true);
        addQuad(faces, v000, v100, v101, v001, camPos, forward, right, camUp, w, h, fov, baseColor, strokeColor, applianceId, nightFactor, l1On, l1Pos, l2On, l2Pos, true);
    }

    private void addQuad(List<Face3D> faces, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                         Vec3 camPos, Vec3 forward, Vec3 right, Vec3 camUp,
                         int w, int h, double fov,
                         Color baseColor, Color strokeColor, String applianceId,
                         double nightFactor, boolean l1On, Vec3 l1Pos, boolean l2On, Vec3 l2Pos,
                         boolean cullBackface) {
        Vec3 center = new Vec3(
                (a.x + b.x + c.x + d.x) * 0.25,
                (a.y + b.y + c.y + d.y) * 0.25,
                (a.z + b.z + c.z + d.z) * 0.25);
        Vec3 normal = b.sub(a).cross(d.sub(a)).normalize();
        if (cullBackface && normal.dot(camPos.sub(center)) <= 0.0) {
            return;
        }

        ProjectedPoint pa = project(a, camPos, forward, right, camUp, w, h, fov);
        ProjectedPoint pb = project(b, camPos, forward, right, camUp, w, h, fov);
        ProjectedPoint pc = project(c, camPos, forward, right, camUp, w, h, fov);
        ProjectedPoint pd = project(d, camPos, forward, right, camUp, w, h, fov);
        if (!pa.visible || !pb.visible || !pc.visible || !pd.visible) {
            return;
        }

        Polygon poly = new Polygon(
                new int[]{(int) Math.round(pa.sx), (int) Math.round(pb.sx), (int) Math.round(pc.sx), (int) Math.round(pd.sx)},
                new int[]{(int) Math.round(pa.sy), (int) Math.round(pb.sy), (int) Math.round(pc.sy), (int) Math.round(pd.sy)},
                4);
        double avgDepth = (pa.camZ + pb.camZ + pc.camZ + pd.camZ) * 0.25;

        Color shaded = shadeColor(baseColor, center, normal, nightFactor, l1On, l1Pos, l2On, l2Pos);
        faces.add(new Face3D(poly, avgDepth, shaded, strokeColor, applianceId));
        if (applianceId != null) {
            hitRegions.add(new HitRegion(applianceId, poly, avgDepth));
        }
    }

    private Color shadeColor(Color base, Vec3 pos, Vec3 normal,
                             double nightFactor, boolean l1On, Vec3 l1Pos, boolean l2On, Vec3 l2Pos) {
        Vec3 sunDir = new Vec3(-0.45, 0.82, 0.35).normalize();
        double diffuse = Math.max(0.0, normal.dot(sunDir));
        double ambient = 0.62 - nightFactor * 0.36;
        double sunContrib = diffuse * (0.36 - nightFactor * 0.24);
        double intensity = ambient + sunContrib;

        double warmR = 0.0;
        double warmG = 0.0;
        double warmB = 0.0;

        if (l1On) {
            double d = pos.sub(l1Pos).length();
            double atten = Math.max(0.0, 1.0 - d / 6.2);
            double boost = atten * atten * (0.45 + nightFactor * 0.38);
            warmR += boost * 52.0;
            warmG += boost * 40.0;
            warmB += boost * 12.0;
            intensity += boost * 0.48;
        }
        if (l2On) {
            double d = pos.sub(l2Pos).length();
            double atten = Math.max(0.0, 1.0 - d / 5.8);
            double boost = atten * atten * (0.45 + nightFactor * 0.38);
            warmR += boost * 52.0;
            warmG += boost * 40.0;
            warmB += boost * 12.0;
            intensity += boost * 0.48;
        }

        int r = clampInt((int) Math.round(base.getRed() * intensity + warmR), 0, 255);
        int g = clampInt((int) Math.round(base.getGreen() * intensity + warmG), 0, 255);
        int b = clampInt((int) Math.round(base.getBlue() * intensity + warmB), 0, 255);
        return new Color(r, g, b, base.getAlpha());
    }

    private ProjectedPoint project(Vec3 world, Vec3 camPos, Vec3 forward, Vec3 right, Vec3 camUp,
                                   int w, int h, double fov) {
        Vec3 rel = world.sub(camPos);
        double camZ = rel.dot(forward);
        if (camZ <= 0.3) {
            return new ProjectedPoint(0, 0, camZ, false);
        }
        double camX = rel.dot(right);
        double camY = rel.dot(camUp);
        double sx = w * 0.5 + (camX / camZ) * fov;
        double sy = h * 0.54 - (camY / camZ) * fov;
        return new ProjectedPoint(sx, sy, camZ, true);
    }

    private static Color lerpColor(Color a, Color b, double t) {
        double k = clamp(t, 0.0, 1.0);
        return new Color(
                clampInt((int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * k), 0, 255),
                clampInt((int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * k), 0, 255),
                clampInt((int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * k), 0, 255));
    }

    private static double clamp(double val, double min, double max) {
        return Math.max(min, Math.min(max, val));
    }

    private static int clampInt(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }
}
