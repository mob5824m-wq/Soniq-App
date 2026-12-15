package com.soniq.app.acceptance;

import com.soniq.app.YouTubeLinkParser;
import com.soniq.app.source.InnerTubeClient;
import com.soniq.app.source.YouTubeMusicApi;
import com.soniq.app.source.YouTubeMusicProvider;
import com.soniq.base.model.MediaItem;
import com.soniq.base.provider.MusicProvider;

import org.junit.Assert;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Black-box acceptance tests for YT Music deep-link routing, provider item
 * contracts, API pure helpers, InnerTube client profile contracts, and the
 * provider-agnostic :soniq-base invariant.
 */
public class YtMusicFlowAcceptanceTest {

    private static final Pattern SERVICE_LEAK_PATTERN = Pattern.compile(
            "(youtube|innertube|googlevideo|ytimg|itunes|apple\\.com|spotify|soundcloud)",
            Pattern.CASE_INSENSITIVE);

    private static Path repoRoot() {
        Path current = Paths.get("").toAbsolutePath().normalize();
        while (current != null) {
            if (Files.isRegularFile(current.resolve("settings.gradle.kts"))
                    && Files.isDirectory(current.resolve("soniq-base"))) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("Could not locate Soniq-App repository root from "
                + Paths.get("").toAbsolutePath());
    }

    @Test
    public void deepLinkParserRoutesAllSupportedShareAndBrowseFlows() {
        // youtu.be short links
        YouTubeLinkParser.ParsedLink shortLink = YouTubeLinkParser.parse("https://youtu.be/dQw4w9WgXcQ");
        Assert.assertTrue(shortLink.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.TRACK, shortLink.kind);
        Assert.assertEquals("dQw4w9WgXcQ", shortLink.id);
        Assert.assertEquals("", shortLink.playlistId);

        YouTubeLinkParser.ParsedLink shortWithList =
                YouTubeLinkParser.parse("https://youtu.be/dQw4w9WgXcQ?list=PL_abc12345&t=30");
        Assert.assertTrue(shortWithList.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.TRACK, shortWithList.kind);
        Assert.assertEquals("dQw4w9WgXcQ", shortWithList.id);
        Assert.assertEquals("PL_abc12345", shortWithList.playlistId);

        // watch?v= across YT Music, www, m, and apex hosts
        for (String host : new String[]{"music.youtube.com", "www.youtube.com", "m.youtube.com", "youtube.com"}) {
            YouTubeLinkParser.ParsedLink watch =
                    YouTubeLinkParser.parse("https://" + host + "/watch?v=9bZkp7q19f0");
            Assert.assertTrue("Expected valid watch link for " + host, watch.isValid());
            Assert.assertEquals(YouTubeLinkParser.Kind.TRACK, watch.kind);
            Assert.assertEquals("9bZkp7q19f0", watch.id);
        }

        // shorts & live routes
        YouTubeLinkParser.ParsedLink shorts =
                YouTubeLinkParser.parse("https://www.youtube.com/shorts/abcdefghijk?feature=share");
        Assert.assertTrue(shorts.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.TRACK, shorts.kind);
        Assert.assertEquals("abcdefghijk", shorts.id);

        YouTubeLinkParser.ParsedLink live =
                YouTubeLinkParser.parse("https://www.youtube.com/live/zyxwvutsrq1");
        Assert.assertTrue(live.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.TRACK, live.kind);
        Assert.assertEquals("zyxwvutsrq1", live.id);

        // playlist?list=
        YouTubeLinkParser.ParsedLink playlist =
                YouTubeLinkParser.parse("https://music.youtube.com/playlist?list=OLAK5uy_abc12345");
        Assert.assertTrue(playlist.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.PLAYLIST, playlist.kind);
        Assert.assertEquals("OLAK5uy_abc12345", playlist.id);
        Assert.assertEquals("OLAK5uy_abc12345", playlist.playlistId);

        // browse/MPRE..., browse/UC..., browse/VL..., and channel/UC...
        YouTubeLinkParser.ParsedLink album =
                YouTubeLinkParser.parse("https://music.youtube.com/browse/MPREb_12345abc");
        Assert.assertTrue(album.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.ALBUM, album.kind);
        Assert.assertEquals("MPREb_12345abc", album.id);

        YouTubeLinkParser.ParsedLink browseArtist =
                YouTubeLinkParser.parse("https://music.youtube.com/browse/UCuAXFkgsw1L7xaCfnd5JJOw");
        Assert.assertTrue(browseArtist.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.ARTIST, browseArtist.kind);
        Assert.assertEquals("UCuAXFkgsw1L7xaCfnd5JJOw", browseArtist.id);

        YouTubeLinkParser.ParsedLink browsePlaylist =
                YouTubeLinkParser.parse("https://music.youtube.com/browse/VLPL1234567890");
        Assert.assertTrue(browsePlaylist.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.PLAYLIST, browsePlaylist.kind);
        Assert.assertEquals("VLPL1234567890", browsePlaylist.id);
        Assert.assertEquals("PL1234567890", browsePlaylist.playlistId);

        YouTubeLinkParser.ParsedLink channelArtist =
                YouTubeLinkParser.parse("https://www.youtube.com/channel/UCuAXFkgsw1L7xaCfnd5JJOw");
        Assert.assertTrue(channelArtist.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.ARTIST, channelArtist.kind);
        Assert.assertEquals("UCuAXFkgsw1L7xaCfnd5JJOw", channelArtist.id);
    }

    @Test
    public void deepLinkParserGivesTrackPrecedenceWhenBothVideoAndListArePresentAndRejectsMalformed() {
        YouTubeLinkParser.ParsedLink watchCombo = YouTubeLinkParser.parse(
                "https://music.youtube.com/watch?v=dQw4w9WgXcQ&list=RDAMVMdQw4w9WgXcQ");
        Assert.assertTrue(watchCombo.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.TRACK, watchCombo.kind);
        Assert.assertEquals("dQw4w9WgXcQ", watchCombo.id);
        Assert.assertEquals("RDAMVMdQw4w9WgXcQ", watchCombo.playlistId);

        YouTubeLinkParser.ParsedLink playlistCombo = YouTubeLinkParser.parse(
                "https://www.youtube.com/playlist?v=dQw4w9WgXcQ&list=PLabcdef123456");
        Assert.assertTrue(playlistCombo.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.TRACK, playlistCombo.kind);
        Assert.assertEquals("dQw4w9WgXcQ", playlistCombo.id);
        Assert.assertEquals("PLabcdef123456", playlistCombo.playlistId);

        String[] badInputs = {
                null,
                "",
                "   ",
                "://not-a-uri",
                "javascript:alert(1)",
                "https://example.com/watch?v=dQw4w9WgXcQ",
                "https://youtu.be/abc",
                "https://music.youtube.com/watch?v=1234567",
                "https://music.youtube.com/shorts/tiny",
                "https://music.youtube.com/live/tiny",
                "https://music.youtube.com/playlist?list=x",
                "https://music.youtube.com/browse/MPRE",
                "https://music.youtube.com/browse/UC12",
                "https://music.youtube.com/browse/VL12",
                "https://music.youtube.com/browse/OTHER_ID",
                "https://www.youtube.com/channel/NOT_A_CHANNEL",
                "https://music.youtube.com/watch?v=invalid$chars!"
        };
        for (String input : badInputs) {
            YouTubeLinkParser.ParsedLink parsed = YouTubeLinkParser.parse(input);
            Assert.assertFalse("Expected invalid link for: " + input, parsed.isValid());
            Assert.assertEquals(YouTubeLinkParser.Kind.INVALID, parsed.kind);
            Assert.assertFalse("Expected readable error message for: " + input,
                    parsed.errorMessage.trim().isEmpty());
        }
    }

    @Test
    public void providerFilterMappingAndFactoryMediaItemsExposeStableKindsAndCapabilities() {
        Assert.assertEquals(YouTubeMusicApi.MODE_SONGS,
                YouTubeMusicProvider.modeFor(MusicProvider.FILTER_SONGS));
        Assert.assertEquals(YouTubeMusicApi.MODE_ARTISTS,
                YouTubeMusicProvider.modeFor(MusicProvider.FILTER_ARTISTS));
        Assert.assertEquals(YouTubeMusicApi.MODE_ALBUMS,
                YouTubeMusicProvider.modeFor(MusicProvider.FILTER_ALBUMS));
        Assert.assertEquals(YouTubeMusicApi.MODE_PLAYLISTS,
                YouTubeMusicProvider.modeFor(MusicProvider.FILTER_PLAYLISTS));
        Assert.assertEquals(YouTubeMusicApi.MODE_SONGS,
                YouTubeMusicProvider.modeFor(null));

        MediaItem track = YouTubeMusicProvider.trackForVideoId("dQw4w9WgXcQ");
        Assert.assertEquals("dQw4w9WgXcQ", track.id);
        Assert.assertEquals(MediaItem.KIND_TRACK, track.kind);
        Assert.assertTrue(track.isPlayable());
        Assert.assertFalse(track.isBrowsable());

        MediaItem playlistFromRaw = YouTubeMusicProvider.playlistForId("PL1234567890");
        Assert.assertEquals("VLPL1234567890", playlistFromRaw.id);
        Assert.assertEquals(MediaItem.KIND_PLAYLIST, playlistFromRaw.kind);
        Assert.assertTrue(playlistFromRaw.isPlaylist());
        Assert.assertTrue(playlistFromRaw.isCollection());
        Assert.assertTrue(playlistFromRaw.isBrowsable());
        Assert.assertFalse(playlistFromRaw.isPlayable());

        MediaItem playlistFromVl = YouTubeMusicProvider.playlistForId("VLPL1234567890");
        Assert.assertEquals("VLPL1234567890", playlistFromVl.id);
        Assert.assertTrue(playlistFromVl.isBrowsable());
        Assert.assertFalse(playlistFromVl.isPlayable());

        MediaItem album = YouTubeMusicProvider.albumForId("MPREb_12345abcde");
        Assert.assertEquals("MPREb_12345abcde", album.id);
        Assert.assertEquals(MediaItem.KIND_ALBUM, album.kind);
        Assert.assertTrue(album.isAlbum());
        Assert.assertTrue(album.isCollection());
        Assert.assertTrue(album.isBrowsable());
        Assert.assertFalse(album.isPlayable());

        MediaItem artist = YouTubeMusicProvider.artistForId("UCuAXFkgsw1L7xaCfnd5JJOw");
        Assert.assertEquals("UCuAXFkgsw1L7xaCfnd5JJOw", artist.id);
        Assert.assertEquals(MediaItem.KIND_ARTIST, artist.kind);
        Assert.assertTrue(artist.isArtist());
        Assert.assertTrue(artist.isBrowsable());
        Assert.assertFalse(artist.isPlayable());
    }

    @Test
    public void pureApiHelpersAndInnerTubeOrderPreserveCatalogueAndRadioContracts() {
        // Player order contract: VISIONOS -> IOS -> ANDROID; WEB_REMIX/WEB ignored as overrides
        List<InnerTubeClient.Client> defaultOrder = YouTubeMusicApi.playerOrderFor("auto");
        Assert.assertEquals(Arrays.asList(
                InnerTubeClient.VISIONOS, InnerTubeClient.IOS, InnerTubeClient.ANDROID),
                defaultOrder);
        Assert.assertEquals(defaultOrder, YouTubeMusicApi.playerOrderFor("WEB_REMIX"));
        Assert.assertEquals(defaultOrder, YouTubeMusicApi.playerOrderFor("WEB"));

        // Radio helpers
        Assert.assertEquals("RDAMVMdQw4w9WgXcQ", YouTubeMusicApi.radioPlaylistId("dQw4w9WgXcQ"));
        Assert.assertEquals("", YouTubeMusicApi.radioPlaylistId("short"));

        MediaItem seed = YouTubeMusicApi.buildRadioItem(
                "dQw4w9WgXcQ", "Seed", "Artist", "3:33", "//i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg");
        MediaItem next1 = YouTubeMusicApi.buildRadioItem("9bZkp7q19f0", "Next One", "Artist 2", "4:12", "");
        MediaItem dup = YouTubeMusicApi.buildRadioItem("9bZkp7q19f0", "Next One Dup", "Artist 2", "4:12", "");
        MediaItem album = YouTubeMusicProvider.albumForId("MPREb_12345abcde");
        Assert.assertNotNull(seed);
        Assert.assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", seed.thumbnailUrl);
        Assert.assertEquals(213L, seed.durationSec);

        List<MediaItem> filtered = YouTubeMusicApi.filterRadioItems(
                Arrays.asList(seed, next1, dup, album, null), "dQw4w9WgXcQ");
        Assert.assertEquals(1, filtered.size());
        Assert.assertEquals("9bZkp7q19f0", filtered.get(0).id);
        Assert.assertTrue(YouTubeMusicApi.filterRadioItems(Collections.emptyList(), "dQw4w9WgXcQ").isEmpty());

        // Filter-for-mode strictness
        List<MediaItem> mixed = Arrays.asList(seed, album,
                YouTubeMusicProvider.artistForId("UCuAXFkgsw1L7xaCfnd5JJOw"),
                YouTubeMusicProvider.playlistForId("VLPL1234567890"));
        Assert.assertEquals(1, YouTubeMusicApi.filterForMode(mixed, YouTubeMusicApi.MODE_SONGS).size());
        Assert.assertEquals(1, YouTubeMusicApi.filterForMode(mixed, YouTubeMusicApi.MODE_ALBUMS).size());
        Assert.assertEquals(1, YouTubeMusicApi.filterForMode(mixed, YouTubeMusicApi.MODE_ARTISTS).size());
        Assert.assertEquals(1, YouTubeMusicApi.filterForMode(mixed, YouTubeMusicApi.MODE_PLAYLISTS).size());

        // Search params non-empty for all advertised modes
        Assert.assertFalse(YouTubeMusicApi.paramsFor(YouTubeMusicApi.MODE_SONGS).isEmpty());
        Assert.assertFalse(YouTubeMusicApi.paramsFor(YouTubeMusicApi.MODE_ARTISTS).isEmpty());
        Assert.assertFalse(YouTubeMusicApi.paramsFor(YouTubeMusicApi.MODE_ALBUMS).isEmpty());
        Assert.assertFalse(YouTubeMusicApi.paramsFor(YouTubeMusicApi.MODE_PLAYLISTS).isEmpty());
        Assert.assertFalse(YouTubeMusicApi.paramsFor(YouTubeMusicApi.MODE_COMMUNITY).isEmpty());
    }

    @Test
    public void soniqBaseContainsZeroServiceSpecificCodeEndpointsStringsOrDefaults() throws Exception {
        Path baseMain = repoRoot().resolve("soniq-base/src/main");
        Assert.assertTrue(Files.isDirectory(baseMain));

        List<String> violations = new ArrayList<>();
        try (Stream<Path> files = Files.walk(baseMain)) {
            List<Path> paths = files.filter(Files::isRegularFile).collect(Collectors.toList());
            for (Path file : paths) {
                String rel = baseMain.relativize(file).toString();
                if (rel.startsWith("res/") && !rel.startsWith("res/values/") && !rel.startsWith("res/layout/")
                        && !rel.startsWith("res/drawable/") && !rel.startsWith("res/xml/")) {
                    continue;
                }
                if ((rel.startsWith("res/drawable/") || rel.startsWith("res/layout/") || rel.startsWith("res/xml/"))
                        && rel.endsWith(".xml")) {
                    String name = file.getFileName().toString();
                    if (!name.startsWith("soniq_")) {
                        violations.add("Non-soniq_ resource file in soniq-base: " + rel);
                    }
                }
                String content = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                String stripped = stripJavadocAndBlockComments(content);
                String[] lines = stripped.split("\\R");
                for (int i = 0; i < lines.length; i++) {
                    String line = lines[i];
                    String trimmed = line.trim();
                    if (trimmed.startsWith("//") || trimmed.startsWith("*")) {
                        continue;
                    }
                    String normalized = line
                            .replace("<itunes:", "<rss_tag:")
                            .replace("application/vnd.apple.mpegurl", "application/vnd.hls.mpegurl")
                            .replace("AppleWebKit", "BrowserEngine");
                    if (SERVICE_LEAK_PATTERN.matcher(normalized).find()) {
                        violations.add(rel + ":" + (i + 1) + ": " + trimmed);
                    }
                }
            }
        } catch (IOException ioError) {
            Assert.fail("Failed to walk soniq-base: " + ioError.getMessage());
        }

        Assert.assertTrue(
                "soniq-base/ must remain strictly provider-agnostic, found:\n" + String.join("\n", violations),
                violations.isEmpty());
    }

    private static String stripJavadocAndBlockComments(String source) {
        StringBuilder out = new StringBuilder(source.length());
        int n = source.length();
        boolean inBlockComment = false;
        boolean inString = false;
        for (int i = 0; i < n; i++) {
            char c = source.charAt(i);
            char next = (i + 1 < n) ? source.charAt(i + 1) : '\0';
            if (inBlockComment) {
                if (c == '*' && next == '/') {
                    inBlockComment = false;
                    i++;
                } else if (c == '\n') {
                    out.append('\n');
                }
                continue;
            }
            if (inString) {
                out.append(c);
                if (c == '\\' && i + 1 < n) {
                    out.append(next);
                    i++;
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }
            if (c == '/' && next == '*') {
                inBlockComment = true;
                i++;
                continue;
            }
            if (c == '"') {
                inString = true;
            }
            out.append(c);
        }
        return out.toString();
    }
}
