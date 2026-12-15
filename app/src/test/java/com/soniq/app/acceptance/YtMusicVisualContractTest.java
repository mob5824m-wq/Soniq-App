package com.soniq.app.acceptance;

import com.soniq.base.ui.Theme;

import org.junit.After;
import org.junit.Assert;
import org.junit.Test;

/**
 * Black-box acceptance tests for the YT Music visual theme, WCAG contrast
 * thresholds, opaque gradient blending, and JVM-safe typography hooks.
 */
public class YtMusicVisualContractTest {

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
    public void resetThemeAfterEachTest() {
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
    public void customizePaletteAndResetMaintainFullTokenLifecycle() {
        Theme.reset();
        Assert.assertEquals(Theme.DEFAULT_BG, Theme.BG);
        Assert.assertEquals(Theme.DEFAULT_SURFACE, Theme.SURFACE);
        Assert.assertEquals(Theme.DEFAULT_SURFACE_HIGH, Theme.SURFACE_HIGH);
        Assert.assertEquals(Theme.DEFAULT_OUTLINE, Theme.OUTLINE);
        Assert.assertEquals(Theme.DEFAULT_ACCENT, Theme.ACCENT);
        Assert.assertEquals(Theme.DEFAULT_SECONDARY, Theme.SECONDARY);
        Assert.assertEquals(Theme.DEFAULT_TEXT, Theme.TEXT);
        Assert.assertEquals(Theme.DEFAULT_TEXT_DIM, Theme.TEXT_DIM);
        Assert.assertEquals(Theme.DEFAULT_TEXT_FAINT, Theme.TEXT_FAINT);
        Assert.assertNull(Theme.TYPEFACE_TITLE);
        Assert.assertNull(Theme.TYPEFACE_BODY);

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
        Assert.assertNull(Theme.TYPEFACE_TITLE);
        Assert.assertNull(Theme.TYPEFACE_BODY);
    }

    @Test
    public void textAndAccentTokensMeetWcagContrastTargetsOnDarkSurfaces() {
        applyYtMusicPalette();

        // Primary, dim, and faint text must meet WCAG AA normal text (>= 4.5:1)
        // on both the deep OLED canvas (#030303) and elevated card surface (#141414).
        int[] textColors = {Theme.TEXT, Theme.TEXT_DIM, Theme.TEXT_FAINT};
        int[] darkSurfaces = {Theme.BG, Theme.SURFACE};
        for (int fg : textColors) {
            for (int bg : darkSurfaces) {
                double ratio = contrastRatio(fg, bg);
                Assert.assertTrue(
                        String.format("Expected contrast >= 4.5 for 0x%08X on 0x%08X, got %.2f", fg, bg, ratio),
                        ratio >= 4.5);
            }
        }

        // Primary crimson accent (#FF0033) and secondary blue (#3EA6FF) must meet
        // WCAG AA large text / UI component contrast (>= 3.0:1) on #030303 and #141414.
        int[] accents = {Theme.ACCENT, Theme.SECONDARY};
        for (int accent : accents) {
            for (int bg : darkSurfaces) {
                double ratio = contrastRatio(accent, bg);
                Assert.assertTrue(
                        String.format("Expected contrast >= 3.0 for 0x%08X on 0x%08X, got %.2f", accent, bg, ratio),
                        ratio >= 3.0);
            }
        }

        // White text/icons over crimson FAB (#FF0033) must remain legible (>= 3.0:1).
        Assert.assertTrue(contrastRatio(Theme.TEXT, Theme.ACCENT) >= 3.0);
    }

    @Test
    public void blendOverBgProducesFullyOpaqueGradientStopsOverYtMusicBg() {
        applyYtMusicPalette();

        int[] alphas = {-10, 0, 16, 64, 128, 200, 255, 300};
        for (int alpha : alphas) {
            int blendedAccent = Theme.blendOverBg(Theme.ACCENT, alpha);
            int blendedSecondary = Theme.blendOverBg(Theme.SECONDARY, alpha);
            Assert.assertEquals("Alpha channel must be 0xFF", 0xFF000000, blendedAccent & 0xFF000000);
            Assert.assertEquals("Alpha channel must be 0xFF", 0xFF000000, blendedSecondary & 0xFF000000);
        }

        Assert.assertEquals(YT_BG, Theme.blendOverBg(Theme.ACCENT, 0));
        Assert.assertEquals(YT_ACCENT, Theme.blendOverBg(Theme.ACCENT, 255));
        Assert.assertEquals(YT_BG, Theme.blendOverBg(Theme.SECONDARY, 0));
        Assert.assertEquals(YT_SECONDARY, Theme.blendOverBg(Theme.SECONDARY, 255));

        int midRed = Theme.blendOverBg(Theme.ACCENT, 128);
        int r = (midRed >> 16) & 0xFF;
        Assert.assertTrue("Blended red channel should lie between BG and ACCENT", r > 0x03 && r < 0xFF);
    }

    @Test
    public void typographyFieldsAreNullSafeOnPureJvm() {
        Theme.customizeTypography(null, null);
        Assert.assertNull(Theme.TYPEFACE_TITLE);
        Assert.assertNull(Theme.TYPEFACE_BODY);

        Theme.reset();
        Assert.assertNull(Theme.TYPEFACE_TITLE);
        Assert.assertNull(Theme.TYPEFACE_BODY);
    }

    @Test
    public void singleAndDualAccentCustomizePreservePaletteSurfaceHierarchy() {
        applyYtMusicPalette();
        Theme.customize(0xFFE50914);
        Assert.assertEquals(YT_BG, Theme.BG);
        Assert.assertEquals(YT_SURFACE, Theme.SURFACE);
        Assert.assertEquals(0xFFE50914, Theme.ACCENT);
        Assert.assertEquals(0x33E50914, Theme.ACCENT_SOFT);
        Assert.assertEquals(YT_SECONDARY, Theme.SECONDARY);

        Theme.customize(0xFFFF0033, 0xFF1DB954);
        Assert.assertEquals(0xFFFF0033, Theme.ACCENT);
        Assert.assertEquals(0xFF1DB954, Theme.SECONDARY);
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
