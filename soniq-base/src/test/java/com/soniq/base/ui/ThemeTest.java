package com.soniq.base.ui;

import org.junit.Assert;
import org.junit.Test;

/** Verifies palette customization, reset, and opaque background blending. */
public class ThemeTest {

    @Test
    public void defaultsAndTypefacesAreNullSafeOnJvm() {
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
    public void customizePaletteSetsAllTokensAndResetRestoresAllDefaults() {
        Theme.customizePalette(
                0xFF030303,
                0xFF141414,
                0xFF212121,
                0xFF2B2B2B,
                0xFFFF0033,
                0xFF3EA6FF,
                0xFFFFFFFF,
                0xFFAAAAAA,
                0xFF888888);
        Theme.customizeTypography(null, null);

        Assert.assertEquals(0xFF030303, Theme.BG);
        Assert.assertEquals(0xFF141414, Theme.SURFACE);
        Assert.assertEquals(0xFF212121, Theme.SURFACE_HIGH);
        Assert.assertEquals(0xFF2B2B2B, Theme.OUTLINE);
        Assert.assertEquals(0xFFFF0033, Theme.ACCENT);
        Assert.assertEquals(0x33FF0033, Theme.ACCENT_SOFT);
        Assert.assertEquals(0xFF3EA6FF, Theme.SECONDARY);
        Assert.assertEquals(0xFFFFFFFF, Theme.TEXT);
        Assert.assertEquals(0xFFAAAAAA, Theme.TEXT_DIM);
        Assert.assertEquals(0xFF888888, Theme.TEXT_FAINT);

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
    public void customizeAccentAndSecondaryPreserveOtherPaletteTokens() {
        Theme.reset();
        Theme.customize(0xFF00A86B, 0xFF123456);
        Assert.assertEquals(0xFF00A86B, Theme.ACCENT);
        Assert.assertEquals(0x3300A86B, Theme.ACCENT_SOFT);
        Assert.assertEquals(0xFF123456, Theme.SECONDARY);
        Assert.assertEquals(Theme.DEFAULT_BG, Theme.BG);
        Theme.customize(0xFFABCDEF);
        Assert.assertEquals(0xFFABCDEF, Theme.ACCENT);
        Assert.assertEquals(0x33ABCDEF, Theme.ACCENT_SOFT);
        Assert.assertEquals(0xFF123456, Theme.SECONDARY);
        Theme.reset();
    }

    @Test
    public void blendOverBgProducesFullyOpaqueColor() {
        Theme.reset();
        int blended = Theme.blendOverBg(Theme.ACCENT, 0x38);
        Assert.assertEquals(0xFF000000, blended & 0xFF000000);
        // Red channel should sit strictly between BG (0x0B) and ACCENT (0xFF).
        int r = (blended >> 16) & 0xFF;
        Assert.assertTrue(r > 0x0B && r < 0xFF);
    }

    @Test
    public void blendOverBgRespectsZeroAndFullAlphaEndpoints() {
        Theme.reset();
        Assert.assertEquals(Theme.BG, Theme.blendOverBg(Theme.ACCENT, 0));
        Assert.assertEquals(Theme.BG, Theme.blendOverBg(Theme.ACCENT, -10));
        Assert.assertEquals(0xFF000000 | (Theme.ACCENT & 0x00FFFFFF),
                Theme.blendOverBg(Theme.ACCENT, 255));
        Assert.assertEquals(0xFF000000 | (Theme.ACCENT & 0x00FFFFFF),
                Theme.blendOverBg(Theme.ACCENT, 400));
    }
}
