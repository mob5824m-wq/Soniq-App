package com.soniq.app;

import com.soniq.app.source.InnerTubeClient;
import com.soniq.app.source.YouTubeMusicApi;

import org.junit.Assert;
import org.junit.Test;

import java.util.List;
import java.util.Map;

/**
 * Verifies InnerTube stream routing order (visionOS -> iOS -> Android),
 * client profiles/headers, pacing/backoff constants, and radio next() id helpers.
 */
public class InnerTubeRoutingTest {

    @Test
    public void defaultPlayerOrderRoutesVisionOsThenIosThenAndroid() {
        Assert.assertEquals(3, InnerTubeClient.PLAYER_ORDER.length);
        Assert.assertSame(InnerTubeClient.VISIONOS, InnerTubeClient.PLAYER_ORDER[0]);
        Assert.assertSame(InnerTubeClient.IOS, InnerTubeClient.PLAYER_ORDER[1]);
        Assert.assertSame(InnerTubeClient.ANDROID, InnerTubeClient.PLAYER_ORDER[2]);

        List<InnerTubeClient.Client> auto = YouTubeMusicApi.playerOrderFor("auto");
        Assert.assertEquals(3, auto.size());
        Assert.assertSame(InnerTubeClient.VISIONOS, auto.get(0));
        Assert.assertSame(InnerTubeClient.IOS, auto.get(1));
        Assert.assertSame(InnerTubeClient.ANDROID, auto.get(2));

        List<InnerTubeClient.Client> empty = YouTubeMusicApi.playerOrderFor("");
        Assert.assertEquals(auto, empty);

        List<InnerTubeClient.Client> nil = YouTubeMusicApi.playerOrderFor(null);
        Assert.assertEquals(auto, nil);
    }

    @Test
    public void webSearchClientsAreNotUsedAsPreferredPlayerOverrides() {
        List<InnerTubeClient.Client> remix = YouTubeMusicApi.playerOrderFor("WEB_REMIX");
        Assert.assertEquals(3, remix.size());
        Assert.assertSame(InnerTubeClient.VISIONOS, remix.get(0));
        Assert.assertSame(InnerTubeClient.IOS, remix.get(1));
        Assert.assertSame(InnerTubeClient.ANDROID, remix.get(2));

        List<InnerTubeClient.Client> web = YouTubeMusicApi.playerOrderFor("WEB");
        Assert.assertEquals(3, web.size());
        Assert.assertSame(InnerTubeClient.VISIONOS, web.get(0));
        Assert.assertSame(InnerTubeClient.IOS, web.get(1));
        Assert.assertSame(InnerTubeClient.ANDROID, web.get(2));
    }

    @Test
    public void explicitPreferredClientMovesToFrontAndKeepsFallbackChain() {
        List<InnerTubeClient.Client> iosFirst = YouTubeMusicApi.playerOrderFor("ios");
        Assert.assertEquals(3, iosFirst.size());
        Assert.assertSame(InnerTubeClient.IOS, iosFirst.get(0));
        Assert.assertSame(InnerTubeClient.VISIONOS, iosFirst.get(1));
        Assert.assertSame(InnerTubeClient.ANDROID, iosFirst.get(2));

        List<InnerTubeClient.Client> legacyMusic = YouTubeMusicApi.playerOrderFor("ANDROID_MUSIC");
        Assert.assertEquals(4, legacyMusic.size());
        Assert.assertSame(InnerTubeClient.ANDROID_MUSIC, legacyMusic.get(0));
        Assert.assertSame(InnerTubeClient.VISIONOS, legacyMusic.get(1));
        Assert.assertSame(InnerTubeClient.IOS, legacyMusic.get(2));
        Assert.assertSame(InnerTubeClient.ANDROID, legacyMusic.get(3));

        List<InnerTubeClient.Client> tvFirst = YouTubeMusicApi.playerOrderFor("TVHTML5_SIMPLY");
        Assert.assertEquals(4, tvFirst.size());
        Assert.assertSame(InnerTubeClient.TV_SIMPLY, tvFirst.get(0));
        Assert.assertSame(InnerTubeClient.VISIONOS, tvFirst.get(1));
    }

    @Test
    public void clientIdentitiesAndHeadersMatchExpectedProfiles() {
        Assert.assertEquals(7, InnerTubeClient.ALL_CLIENTS.length);
        Assert.assertSame(InnerTubeClient.VISIONOS, InnerTubeClient.clientByKey("visionos"));
        Assert.assertSame(InnerTubeClient.IOS, InnerTubeClient.clientByKey("ios"));
        Assert.assertSame(InnerTubeClient.ANDROID, InnerTubeClient.clientByKey("android"));
        Assert.assertSame(InnerTubeClient.WEB_REMIX, InnerTubeClient.clientByKey("WEB_REMIX"));
        Assert.assertSame(InnerTubeClient.WEB, InnerTubeClient.clientByKey("web"));
        Assert.assertSame(InnerTubeClient.TV_SIMPLY, InnerTubeClient.clientByKey("TVHTML5_SIMPLY"));
        Assert.assertNull(InnerTubeClient.clientByKey(null));
        Assert.assertNull(InnerTubeClient.clientByKey(""));
        Assert.assertNull(InnerTubeClient.clientByKey("unknown"));

        Map<String, String> visionHeaders =
                InnerTubeClient.headersFor(InnerTubeClient.VISIONOS, "visitor123");
        Assert.assertEquals("101", visionHeaders.get("X-YouTube-Client-Name"));
        Assert.assertEquals("1.02", visionHeaders.get("X-YouTube-Client-Version"));
        Assert.assertEquals("https://www.youtube.com", visionHeaders.get("Origin"));
        Assert.assertEquals("https://www.youtube.com/", visionHeaders.get("Referer"));
        Assert.assertEquals("visitor123", visionHeaders.get("X-Goog-Visitor-Id"));

        Map<String, String> remixHeaders =
                InnerTubeClient.headersFor(InnerTubeClient.WEB_REMIX, "remixVisitor");
        Assert.assertEquals("67", remixHeaders.get("X-YouTube-Client-Name"));
        Assert.assertEquals("https://music.youtube.com", remixHeaders.get("Origin"));
        Assert.assertEquals("https://music.youtube.com/", remixHeaders.get("Referer"));
        Assert.assertEquals("remixVisitor", remixHeaders.get("X-Goog-Visitor-Id"));

        Map<String, String> iosHeaders =
                InnerTubeClient.headersFor(InnerTubeClient.IOS, "");
        Assert.assertEquals("5", iosHeaders.get("X-YouTube-Client-Name"));
        Assert.assertFalse(iosHeaders.containsKey("Origin"));
        Assert.assertFalse(iosHeaders.containsKey("X-Goog-Visitor-Id"));

        Map<String, String> androidHeaders =
                InnerTubeClient.headersFor(InnerTubeClient.ANDROID, null);
        Assert.assertEquals("3", androidHeaders.get("X-YouTube-Client-Name"));
        Assert.assertFalse(androidHeaders.containsKey("Origin"));
    }

    @Test
    public void pacingVisitorCacheAndBackoffContractsMatchSpec() {
        Assert.assertEquals(1200L, InnerTubeClient.MIN_YOUTUBE_INTERVAL_MS);
        Assert.assertEquals(6L * 3600L * 1000L, InnerTubeClient.VISITOR_TTL_MS);
        Assert.assertEquals(60000L, InnerTubeClient.RATE_LIMIT_BACKOFF_MS);
    }

    @Test
    public void radioNextPlaylistIdUsesRdamvmPrefixForValidVideoIds() {
        Assert.assertEquals("RDAMVMdQw4w9WgXcQ",
                YouTubeMusicApi.radioPlaylistId("dQw4w9WgXcQ"));
        Assert.assertEquals("RDAMVMabcDEF_12-3",
                YouTubeMusicApi.radioPlaylistId("  abcDEF_12-3  "));
        Assert.assertEquals("", YouTubeMusicApi.radioPlaylistId(null));
        Assert.assertEquals("", YouTubeMusicApi.radioPlaylistId("short"));
        Assert.assertEquals("", YouTubeMusicApi.radioPlaylistId("bad id!!"));
    }
}
