package smarthome.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Centralized design tokens, fonts, colors, and Graphics2D rendering utilities
 * for the Smart Home Appliance Controller Simulator.
 */
public final class Theme {

    private static final String PREFERRED_FONT = resolveFontFamily();

    // Window & background palette
    public static final Color BG_TOP_LEFT = new Color(239, 244, 253);
    public static final Color BG_MID = new Color(245, 248, 255);
    public static final Color BG_BOTTOM_RIGHT = new Color(233, 241, 253);

    // Sidebar palette
    public static final Color SIDEBAR_TOP = new Color(249, 251, 255);
    public static final Color SIDEBAR_BOTTOM = new Color(237, 243, 252);
    public static final Color SIDEBAR_BORDER = new Color(224, 232, 246);
    public static final Color NAV_HOVER_BG = new Color(232, 240, 254);

    // Brand & accent colors
    public static final Color PRIMARY_BLUE = new Color(37, 99, 235);
    public static final Color PRIMARY_BLUE_LIGHT = new Color(56, 130, 246);
    public static final Color PRIMARY_BLUE_DARK = new Color(24, 78, 212);
    public static final Color CYAN_ACCENT = new Color(14, 165, 233);
    public static final Color GREEN_ON = new Color(34, 197, 94);
    public static final Color GREEN_DARK = new Color(21, 128, 61);
    public static final Color GREEN_PILL_BG = new Color(34, 185, 88);
    public static final Color AMBER_LIGHT = new Color(245, 158, 11);
    public static final Color YELLOW_BULB = new Color(250, 204, 21);
    public static final Color PURPLE_ACCENT = new Color(99, 102, 241);

    // Neutral text & surface colors
    public static final Color TEXT_PRIMARY = new Color(24, 36, 62);
    public static final Color TEXT_SECONDARY = new Color(82, 98, 124);
    public static final Color TEXT_MUTED = new Color(118, 132, 156);
    public static final Color CARD_TOP = new Color(255, 255, 255, 242);
    public static final Color CARD_BOTTOM = new Color(248, 251, 255, 238);
    public static final Color CARD_BORDER = new Color(226, 235, 248);
    public static final Color SHADOW_COLOR = new Color(32, 64, 128, 22);

    // Summary card tints
    public static final Color SUMMARY_LIGHT_TOP = new Color(255, 254, 248, 245);
    public static final Color SUMMARY_LIGHT_BOTTOM = new Color(254, 245, 218, 238);
    public static final Color SUMMARY_FAN_TOP = new Color(252, 254, 255, 245);
    public static final Color SUMMARY_FAN_BOTTOM = new Color(231, 242, 255, 238);
    public static final Color SUMMARY_AC_TOP = new Color(251, 254, 255, 245);
    public static final Color SUMMARY_AC_BOTTOM = new Color(230, 244, 255, 238);
    public static final Color SUMMARY_ENERGY_TOP = new Color(250, 255, 252, 245);
    public static final Color SUMMARY_ENERGY_BOTTOM = new Color(225, 249, 234, 238);

    // Badge & button neutrals
    public static final Color BADGE_OFF_BG = new Color(164, 174, 194);
    public static final Color BTN_OUTLINE_BORDER = new Color(203, 214, 232);
    public static final Color BTN_OUTLINE_HOVER = new Color(241, 245, 252);

    private Theme() {
    }

    private static String resolveFontFamily() {
        Set<String> available = new HashSet<String>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        String[] candidates = {"Segoe UI", "Inter", "SF Pro Display", "Arial", "SansSerif"};
        for (String candidate : candidates) {
            if (available.contains(candidate)) {
                return candidate;
            }
        }
        return "SansSerif";
    }

    public static Font font(int style, float size) {
        return new Font(PREFERRED_FONT, style, Math.round(size)).deriveFont(size);
    }

    public static Font regular(float size) {
        return font(Font.PLAIN, size);
    }

    public static Font bold(float size) {
        return font(Font.BOLD, size);
    }

    /**
     * Enables high-quality antialiasing and fractional font rendering hints.
     */
    public static void applyQualityHints(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    }
}
