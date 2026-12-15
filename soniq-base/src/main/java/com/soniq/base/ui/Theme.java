package com.soniq.base.ui;

import android.graphics.Typeface;

import com.soniq.base.model.MediaItem;

/**
 * Palette, typography and small formatting helpers for the dark, music-first UI.
 *
 * <p>Colours and typefaces are non-final so an app can rebrand in
 * {@code Application.onCreate()}, before any view is built:
 * {@code Theme.customize(0xFF00A86B)} or {@link #customizePalette}. Views read
 * the fields when they are constructed, so later changes only affect new views.
 */
public final class Theme {

    public static final int DEFAULT_BG = 0xFF0B0B0F;
    public static final int DEFAULT_SURFACE = 0xFF15151B;
    public static final int DEFAULT_SURFACE_HIGH = 0xFF1E1E26;
    public static final int DEFAULT_OUTLINE = 0xFF2C2C36;
    public static final int DEFAULT_ACCENT = 0xFFFF3B5C;
    public static final int DEFAULT_SECONDARY = 0xFF7C5CFF;
    public static final int DEFAULT_TEXT = 0xFFF5F5F7;
    public static final int DEFAULT_TEXT_DIM = 0xFF9A9AA6;
    public static final int DEFAULT_TEXT_FAINT = 0xFF6E6E7A;

    public static int BG = DEFAULT_BG;
    public static int SURFACE = DEFAULT_SURFACE;
    public static int SURFACE_HIGH = DEFAULT_SURFACE_HIGH;
    public static int OUTLINE = DEFAULT_OUTLINE;
    public static int ACCENT = DEFAULT_ACCENT;
    /** Accent at ~20 % alpha for the active-row highlight; derived by {@link #customize}. */
    public static int ACCENT_SOFT = 0x33FF3B5C;
    public static int SECONDARY = DEFAULT_SECONDARY;
    public static int TEXT = DEFAULT_TEXT;
    public static int TEXT_DIM = DEFAULT_TEXT_DIM;
    public static int TEXT_FAINT = DEFAULT_TEXT_FAINT;

    /** Optional app-level typefaces; null falls back to system default bold/normal. */
    public static Typeface TYPEFACE_TITLE = null;
    public static Typeface TYPEFACE_BODY = null;

    private Theme() {
    }

    /** Replaces the full colour palette and derives {@link #ACCENT_SOFT}. */
    public static void customizePalette(int bg, int surface, int surfaceHigh, int outline,
                                        int accent, int secondary,
                                        int text, int textDim, int textFaint) {
        BG = bg;
        SURFACE = surface;
        SURFACE_HIGH = surfaceHigh;
        OUTLINE = outline;
        ACCENT = accent;
        ACCENT_SOFT = withAlpha(accent, 0x33);
        SECONDARY = secondary;
        TEXT = text;
        TEXT_DIM = textDim;
        TEXT_FAINT = textFaint;
    }

    /** Replaces the title (bold/active) and body typefaces; null falls back to defaults. */
    public static void customizeTypography(Typeface title, Typeface body) {
        TYPEFACE_TITLE = title;
        TYPEFACE_BODY = body;
    }

    /** Replaces the accent (and derives the soft highlight) and secondary colour. */
    public static void customize(int accent, int secondary) {
        ACCENT = accent;
        ACCENT_SOFT = withAlpha(accent, 0x33);
        SECONDARY = secondary;
    }

    /** Replaces only the accent colour. */
    public static void customize(int accent) {
        customize(accent, SECONDARY);
    }

    /** Restores the default dark palette and typography. */
    public static void reset() {
        customizePalette(DEFAULT_BG, DEFAULT_SURFACE, DEFAULT_SURFACE_HIGH, DEFAULT_OUTLINE,
                DEFAULT_ACCENT, DEFAULT_SECONDARY, DEFAULT_TEXT, DEFAULT_TEXT_DIM,
                DEFAULT_TEXT_FAINT);
        customizeTypography(null, null);
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    /**
     * Composites {@code color} at {@code alpha} (0..255) over {@link #BG},
     * returning a fully opaque {@code 0xFFRRGGBB} colour so full-screen overlay
     * gradients never let the underlying tab screen bleed through.
     */
    public static int blendOverBg(int color, int alpha) {
        int a = Math.max(0, Math.min(255, alpha));
        int inv = 255 - a;
        int r = (((color >> 16) & 0xFF) * a + ((BG >> 16) & 0xFF) * inv) / 255;
        int g = (((color >> 8) & 0xFF) * a + ((BG >> 8) & 0xFF) * inv) / 255;
        int b = ((color & 0xFF) * a + (BG & 0xFF) * inv) / 255;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** {@code "m:ss"} / {@code "h:mm:ss"} for a duration in milliseconds. */
    public static String formatDuration(long millis) {
        return MediaItem.formatDuration(millis);
    }
}
