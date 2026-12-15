package com.soniq.app;

import com.soniq.base.ui.Theme;

import org.junit.After;
import org.junit.Assert;
import org.junit.Test;

/**
 * Verifies the YT Music palette tokens, WCAG contrast ratios, customization,
 * reset behavior, and opaque background blending.
 */
public class YouTubeMusicThemeTest {

    private static final int YT_BG = 0xFF030303;
    private static final int YT_SURFACE = 0xFF141414;
    private static final int YT_SURFACE_HIGH = 0xFF212121;
    private static final int YT_OUTLINE = 0xFF2B2B2B;
    private static final int YT_ACCENT = 0xFFFF0033;
    private static final int YT_SECONDARY = 0xFF3EA6FF;
    private static final int YT_TEXT = 0xFFFFFFFF;
    private static final int YT_TEXT_DIM = 0xFFAAAAAA;
    private static final int YT_TEXT_FAINT = 0xFF888888;

    @After
    public void tearDown() {
        Theme.reset();
    }

    private static void applyYtMusicPalette() {
        Theme.customizePalette(
                YT_BG,
                YT_SURFACE,
                YT_SURFACE_HIGH,
                YT_OUTLINE,
                YT_ACCENT,
                YT_SECONDARY,
                YT_TEXT,
                YT_TEXT_DIM,
                YT_TEXT_FAINT
        );
    }

    @Test
    public void customizePaletteAppliesYtMusicTokensAndResetRestoresDefaults() {
        applyYtMusicPalette();

        Assert.assertEquals(YT_BG, Theme.BG);
        Assert.assertEquals(YT_SURFACE, Theme.SURFACE);
        Assert.assertEquals(YT_SURFACE_HIGH, Theme.SURFACE_HIGH);
        Assert.assertEquals(YT_OUTLINE, Theme.OUTLINE);
        Assert.assertEquals(YT_ACCENT, Theme.ACCENT);
        Assert.assertEquals(0x33FF0033, Theme.ACCENT_SOFT);
        Assert.assertEquals(YT_SECONDARY, Theme.SECONDARY);
        Assert.assertEquals(YT_TEXT, Theme.TEXT);
        Assert.assertEquals(YT_TEXT_DIM, Theme.TEXT_DIM);
        Assert.assertEquals(YT_TEXT_FAINT, Theme.TEXT_FAINT);

        Theme.reset();
        Assert.assertEquals(Theme.DEFAULT_BG, Theme.BG);
        Assert.assertEquals(Theme.DEFAULT_SURFACE, Theme.SURFACE);
        Assert.assertEquals(Theme.DEFAULT_SURFACE_HIGH, Theme.SURFACE_HIGH);
        Assert.assertEquals(Theme.DEFAULT_OUTLINE, Theme.OUTLINE);
        Assert.assertEquals(Theme.DEFAULT_ACCENT, Theme.ACCENT);
        Assert.assertEquals(Theme.withAlpha(Theme.DEFAULT_ACCENT, 0x33), Theme.ACCENT_SOFT);
        Assert.assertEquals(Theme.DEFAULT_SECONDARY, Theme.SECONDARY);
        Assert.assertEquals(Theme.DEFAULT_TEXT, Theme.TEXT);
        Assert.assertEquals(Theme.DEFAULT_TEXT_DIM, Theme.TEXT_DIM);
        Assert.assertEquals(Theme.DEFAULT_TEXT_FAINT, Theme.TEXT_FAINT);
    }

    @Test
    public void ytMusicTextAndAccentsMeetWcagContrastThresholds() {
        applyYtMusicPalette();

        // Normal text >= 4.5:1 on both BG and SURFACE
        Assert.assertTrue("TEXT on BG", contrastRatio(Theme.TEXT, Theme.BG) >= 4.5);
        Assert.assertTrue("TEXT on SURFACE", contrastRatio(Theme.TEXT, Theme.SURFACE) >= 4.5);
        Assert.assertTrue("TEXT_DIM on BG", contrastRatio(Theme.TEXT_DIM, Theme.BG) >= 4.5);
        Assert.assertTrue("TEXT_DIM on SURFACE", contrastRatio(Theme.TEXT_DIM, Theme.SURFACE) >= 4.5);
        Assert.assertTrue("TEXT_FAINT on BG", contrastRatio(Theme.TEXT_FAINT, Theme.BG) >= 4.5);
        Assert.assertTrue("TEXT_FAINT on SURFACE", contrastRatio(Theme.TEXT_FAINT, Theme.SURFACE) >= 4.5);

        // UI / accent components >= 3.0:1 on BG and SURFACE
        Assert.assertTrue("ACCENT on BG", contrastRatio(Theme.ACCENT, Theme.BG) >= 3.0);
        Assert.assertTrue("ACCENT on SURFACE", contrastRatio(Theme.ACCENT, Theme.SURFACE) >= 3.0);
        Assert.assertTrue("SECONDARY on BG", contrastRatio(Theme.SECONDARY, Theme.BG) >= 3.0);
        Assert.assertTrue("SECONDARY on SURFACE", contrastRatio(Theme.SECONDARY, Theme.SURFACE) >= 3.0);
    }

    @Test
    public void blendOverBgProducesOpaqueInterpolatedColorOverYtMusicBg() {
        applyYtMusicPalette();

        int blended = Theme.blendOverBg(Theme.ACCENT, 0x40);
        Assert.assertEquals(0xFF000000, blended & 0xFF000000);
        int red = (blended >> 16) & 0xFF;
        Assert.assertTrue(red > 0x03 && red < 0xFF);

        Assert.assertEquals(YT_BG, Theme.blendOverBg(Theme.ACCENT, 0));
        Assert.assertEquals(YT_ACCENT, Theme.blendOverBg(Theme.ACCENT, 255));
    }

    private static double contrastRatio(int foreground, int background) {
        double l1 = relativeLuminance(foreground);
        double l2 = relativeLuminance(background);
        double lighter = Math.max(l1, l2);
        double darker = Math.min(l1, l2);
        return (lighter + 0.05) / (darker + 0.05);
    }

    private static double relativeLuminance(int argb) {
        double r = linearize(((argb >> 16) & 0xFF) / 255.0);
        double g = linearize(((argb >> 8) & 0xFF) / 255.0);
        double b = linearize((argb & 0xFF) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double linearize(double channel) {
        return channel <= 0.03928
                ? channel / 12.92
                : Math.pow((channel + 0.055) / 1.055, 2.4);
    }
}
