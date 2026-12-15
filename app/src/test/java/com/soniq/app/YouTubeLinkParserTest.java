package com.soniq.app;

import org.junit.Assert;
import org.junit.Test;

/** Unit tests for {@link YouTubeLinkParser}. */
public class YouTubeLinkParserTest {

    @Test
    public void parsesShortYoutuBeLinks() {
        YouTubeLinkParser.ParsedLink plain = YouTubeLinkParser.parse("https://youtu.be/dQw4w9WgXcQ");
        Assert.assertTrue(plain.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.TRACK, plain.kind);
        Assert.assertEquals("dQw4w9WgXcQ", plain.id);
        Assert.assertEquals("", plain.playlistId);

        YouTubeLinkParser.ParsedLink withList =
                YouTubeLinkParser.parse("https://youtu.be/dQw4w9WgXcQ?t=42&list=PL1234567890");
        Assert.assertTrue(withList.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.TRACK, withList.kind);
        Assert.assertEquals("dQw4w9WgXcQ", withList.id);
        Assert.assertEquals("PL1234567890", withList.playlistId);
    }

    @Test
    public void parsesWatchLinksAcrossAllYouTubeHosts() {
        String[] hosts = {
                "https://music.youtube.com/watch?v=9bZkp7q19f0",
                "https://www.youtube.com/watch?v=9bZkp7q19f0",
                "https://m.youtube.com/watch?v=9bZkp7q19f0",
                "http://youtube.com/watch?v=9bZkp7q19f0"
        };
        for (String url : hosts) {
            YouTubeLinkParser.ParsedLink parsed = YouTubeLinkParser.parse(url);
            Assert.assertTrue("Expected valid for " + url, parsed.isValid());
            Assert.assertEquals(YouTubeLinkParser.Kind.TRACK, parsed.kind);
            Assert.assertEquals("9bZkp7q19f0", parsed.id);
        }
    }

    @Test
    public void parsesCombinedVideoAndListWithTrackPrecedence() {
        YouTubeLinkParser.ParsedLink watchWithList = YouTubeLinkParser.parse(
                "https://music.youtube.com/watch?v=dQw4w9WgXcQ&list=RDAMVMdQw4w9WgXcQ&index=2");
        Assert.assertTrue(watchWithList.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.TRACK, watchWithList.kind);
        Assert.assertEquals("dQw4w9WgXcQ", watchWithList.id);
        Assert.assertEquals("RDAMVMdQw4w9WgXcQ", watchWithList.playlistId);

        YouTubeLinkParser.ParsedLink playlistWithVideo = YouTubeLinkParser.parse(
                "https://www.youtube.com/playlist?v=dQw4w9WgXcQ&list=PLabcdef123456");
        Assert.assertTrue(playlistWithVideo.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.TRACK, playlistWithVideo.kind);
        Assert.assertEquals("dQw4w9WgXcQ", playlistWithVideo.id);
        Assert.assertEquals("PLabcdef123456", playlistWithVideo.playlistId);
    }

    @Test
    public void parsesShortsAndLiveLinks() {
        YouTubeLinkParser.ParsedLink shorts =
                YouTubeLinkParser.parse("https://www.youtube.com/shorts/abcdefghijk?feature=share");
        Assert.assertTrue(shorts.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.TRACK, shorts.kind);
        Assert.assertEquals("abcdefghijk", shorts.id);

        YouTubeLinkParser.ParsedLink live =
                YouTubeLinkParser.parse("https://www.youtube.com/live/zyxwvutsrq1?si=token");
        Assert.assertTrue(live.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.TRACK, live.kind);
        Assert.assertEquals("zyxwvutsrq1", live.id);
    }

    @Test
    public void parsesPlaylistLinks() {
        YouTubeLinkParser.ParsedLink pl =
                YouTubeLinkParser.parse("https://music.youtube.com/playlist?list=OLAK5uy_abc123456");
        Assert.assertTrue(pl.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.PLAYLIST, pl.kind);
        Assert.assertEquals("OLAK5uy_abc123456", pl.id);
        Assert.assertEquals("OLAK5uy_abc123456", pl.playlistId);

        YouTubeLinkParser.ParsedLink shortPl =
                YouTubeLinkParser.parse("https://youtu.be/playlist?list=PL1234567890");
        Assert.assertTrue(shortPl.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.PLAYLIST, shortPl.kind);
        Assert.assertEquals("PL1234567890", shortPl.id);
        Assert.assertEquals("PL1234567890", shortPl.playlistId);
    }

    @Test
    public void parsesBrowseAlbumArtistAndPlaylistLinks() {
        YouTubeLinkParser.ParsedLink album =
                YouTubeLinkParser.parse("https://music.youtube.com/browse/MPREb_12345abcde");
        Assert.assertTrue(album.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.ALBUM, album.kind);
        Assert.assertEquals("MPREb_12345abcde", album.id);

        YouTubeLinkParser.ParsedLink artist =
                YouTubeLinkParser.parse("https://music.youtube.com/browse/UC1234567890abcdefghijkl");
        Assert.assertTrue(artist.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.ARTIST, artist.kind);
        Assert.assertEquals("UC1234567890abcdefghijkl", artist.id);

        YouTubeLinkParser.ParsedLink browsePlaylist =
                YouTubeLinkParser.parse("https://music.youtube.com/browse/VLPL1234567890");
        Assert.assertTrue(browsePlaylist.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.PLAYLIST, browsePlaylist.kind);
        Assert.assertEquals("VLPL1234567890", browsePlaylist.id);
        Assert.assertEquals("PL1234567890", browsePlaylist.playlistId);
    }

    @Test
    public void parsesChannelLinksAsArtist() {
        YouTubeLinkParser.ParsedLink channel =
                YouTubeLinkParser.parse("https://www.youtube.com/channel/UCuAXFkgsw1L7xaCfnd5JJOw");
        Assert.assertTrue(channel.isValid());
        Assert.assertEquals(YouTubeLinkParser.Kind.ARTIST, channel.kind);
        Assert.assertEquals("UCuAXFkgsw1L7xaCfnd5JJOw", channel.id);
    }

    @Test
    public void rejectsInvalidMalformedAndShortLinks() {
        String[] invalidUrls = {
                null,
                "",
                "   ",
                "not a valid uri ::::",
                "ftp://music.youtube.com/watch?v=dQw4w9WgXcQ",
                "https://open.spotify.com/track/1234567890",
                "https://youtu.be/",
                "https://youtu.be/short",
                "https://music.youtube.com/watch?v=short",
                "https://music.youtube.com/playlist?list=x",
                "https://music.youtube.com/browse/MPRE",
                "https://music.youtube.com/browse/UC12",
                "https://music.youtube.com/browse/VL12",
                "https://music.youtube.com/browse/UNKNOWN12345",
                "https://www.youtube.com/channel/NOTUC12345678",
                "https://music.youtube.com/shorts/abc",
                "https://music.youtube.com/watch?v=bad$id!1234"
        };
        for (String url : invalidUrls) {
            YouTubeLinkParser.ParsedLink parsed = YouTubeLinkParser.parse(url);
            Assert.assertFalse("Expected invalid for " + url, parsed.isValid());
            Assert.assertEquals(YouTubeLinkParser.Kind.INVALID, parsed.kind);
            Assert.assertTrue("Expected non-empty error message for " + url,
                    parsed.errorMessage.length() > 0);
        }
    }
}
