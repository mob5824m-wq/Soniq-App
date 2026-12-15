package com.soniq.app.challenger;

import com.soniq.app.source.YouTubeMusicApi;
import com.soniq.app.source.YouTubeMusicProvider;
import com.soniq.base.model.MediaItem;
import com.soniq.base.ui.Theme;

import org.junit.After;
import org.junit.Assert;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Gate 2 Challenger regression tests covering boundary, null-safety,
 * whitespace-normalization, and state-transition edge cases.
 */
public class YouTubeMusicApiChallengerTest {

    @After
    public void tearDown() {
        Theme.reset();
    }

    @Test
    public void filterForModeIgnoresItemsWithNullIdWithoutThrowingNpe() {
        MediaItem broken = new MediaItem();
        broken.id = null;
        broken.kind = MediaItem.KIND_TRACK;
        broken.title = "Broken Track";

        MediaItem valid = YouTubeMusicProvider.trackForVideoId("dQw4w9WgXcQ");

        List<MediaItem> filtered = YouTubeMusicApi.filterForMode(
                Arrays.asList(broken, valid), YouTubeMusicApi.MODE_SONGS);
        Assert.assertEquals(1, filtered.size());
        Assert.assertSame(valid, filtered.get(0));
    }

    @Test
    public void filterRadioItemsExcludesSeedAndDeduplicatesWhenIdsHaveWhitespace() {
        MediaItem paddedSeed = new MediaItem();
        paddedSeed.id = "  dQw4w9WgXcQ  ";
        paddedSeed.kind = MediaItem.KIND_TRACK;
        paddedSeed.title = "Seed";

        MediaItem dupA = new MediaItem();
        dupA.id = "  9bZkp7q19f0";
        dupA.kind = MediaItem.KIND_TRACK;
        dupA.title = "First";

        MediaItem dupB = new MediaItem();
        dupB.id = "9bZkp7q19f0  ";
        dupB.kind = MediaItem.KIND_TRACK;
        dupB.title = "Duplicate";

        List<MediaItem> filtered = YouTubeMusicApi.filterRadioItems(
                Arrays.asList(paddedSeed, dupA, dupB), "dQw4w9WgXcQ");
        Assert.assertEquals(1, filtered.size());
    }

    @Test
    public void sortAlphabeticallyHandlesNullTitlesWithoutThrowingNpe() {
        MediaItem withTitle = new MediaItem();
        withTitle.author = "Artist";
        withTitle.title = "Track B";

        MediaItem nullTitle = new MediaItem();
        nullTitle.author = "Artist";
        nullTitle.title = null;

        List<MediaItem> items = Arrays.asList(withTitle, nullTitle);
        YouTubeMusicApi.sortAlphabetically(items);
        Assert.assertEquals(2, items.size());
    }

    @Test
    public void parseDurationSecRejectsNegativeValues() {
        Assert.assertEquals(0L, YouTubeMusicApi.parseDurationSec("-1:30"));
        Assert.assertEquals(0L, YouTubeMusicApi.parseDurationSec("1:-30"));
        Assert.assertEquals(245L, YouTubeMusicApi.parseDurationSec("  4:05  "));
    }

    @Test
    public void themePaletteTransitionsAndBlendOverBgClampBoundariesCleanly() {
        Theme.customizePalette(0xFF030303, 0xFF141414, 0xFF212121, 0xFF2B2B2B,
                0xFFFF0033, 0xFF3EA6FF, 0xFFFFFFFF, 0xFFAAAAAA, 0xFF888888);
        Theme.customize(0xFF123456);
        Assert.assertEquals(0xFF030303, Theme.BG);
        Assert.assertEquals(0xFF141414, Theme.SURFACE);
        Assert.assertEquals(0xFF123456, Theme.ACCENT);
        Assert.assertEquals(0x33123456, Theme.ACCENT_SOFT);
        Assert.assertEquals(0xFF3EA6FF, Theme.SECONDARY);

        Assert.assertEquals(0xFF030303, Theme.blendOverBg(Theme.ACCENT, -50));
        Assert.assertEquals(0xFF030303, Theme.blendOverBg(Theme.ACCENT, 0));
        Assert.assertEquals(0xFF123456, Theme.blendOverBg(Theme.ACCENT, 255));
        Assert.assertEquals(0xFF123456, Theme.blendOverBg(Theme.ACCENT, 500));

        Theme.reset();
        Assert.assertEquals(Theme.DEFAULT_BG, Theme.BG);
        Assert.assertEquals(Theme.DEFAULT_ACCENT, Theme.ACCENT);
        Assert.assertEquals(Collections.emptyList().size(), 0);
    }
}
