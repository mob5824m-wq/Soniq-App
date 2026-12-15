package com.soniq.app;

import com.soniq.app.source.InnerTubeClient;
import com.soniq.app.source.YouTubeMusicApi;
import com.soniq.app.source.YouTubeMusicProvider;
import com.soniq.base.model.MediaItem;
import com.soniq.base.provider.MusicProvider;

import org.junit.Assert;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Pure JVM unit tests (no org.json or Android stubs) for YouTubeMusicProvider & YouTubeMusicApi helpers. */
public class YouTubeMusicApiPureTest {

    @Test
    public void modeForMapsStandardProviderFilters() {
        Assert.assertEquals(YouTubeMusicApi.MODE_SONGS,
                YouTubeMusicProvider.modeFor(MusicProvider.FILTER_SONGS));
        Assert.assertEquals(YouTubeMusicApi.MODE_ARTISTS,
                YouTubeMusicProvider.modeFor(MusicProvider.FILTER_ARTISTS));
        Assert.assertEquals(YouTubeMusicApi.MODE_ALBUMS,
                YouTubeMusicProvider.modeFor(MusicProvider.FILTER_ALBUMS));
        Assert.assertEquals(YouTubeMusicApi.MODE_PLAYLISTS,
                YouTubeMusicProvider.modeFor(MusicProvider.FILTER_PLAYLISTS));
        Assert.assertEquals(YouTubeMusicApi.MODE_SONGS,
                YouTubeMusicProvider.modeFor("unknown"));
        Assert.assertEquals(YouTubeMusicApi.MODE_SONGS,
                YouTubeMusicProvider.modeFor(null));
    }

    @Test
    public void providerFactoryHelpersCreateExpectedMediaItems() {
        MediaItem track = YouTubeMusicProvider.trackForVideoId("dQw4w9WgXcQ");
        Assert.assertEquals("dQw4w9WgXcQ", track.id);
        Assert.assertEquals(MediaItem.KIND_TRACK, track.kind);
        Assert.assertTrue(track.isPlayable());
        Assert.assertFalse(track.isBrowsable());
        Assert.assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", track.thumbnailUrl);

        MediaItem barePlaylist = YouTubeMusicProvider.playlistForId("PL1234567890");
        Assert.assertEquals("VLPL1234567890", barePlaylist.id);
        Assert.assertEquals(MediaItem.KIND_PLAYLIST, barePlaylist.kind);
        Assert.assertTrue(barePlaylist.isPlaylist());
        Assert.assertTrue(barePlaylist.isCollection());

        MediaItem vlPlaylist = YouTubeMusicProvider.playlistForId("VLPL1234567890");
        Assert.assertEquals("VLPL1234567890", vlPlaylist.id);

        MediaItem album = YouTubeMusicProvider.albumForId("MPREb_12345abcde");
        Assert.assertEquals("MPREb_12345abcde", album.id);
        Assert.assertEquals(MediaItem.KIND_ALBUM, album.kind);
        Assert.assertTrue(album.isAlbum());
        Assert.assertTrue(album.isCollection());

        MediaItem artist = YouTubeMusicProvider.artistForId("UCuAXFkgsw1L7xaCfnd5JJOw");
        Assert.assertEquals("UCuAXFkgsw1L7xaCfnd5JJOw", artist.id);
        Assert.assertEquals(MediaItem.KIND_ARTIST, artist.kind);
        Assert.assertTrue(artist.isArtist());
        Assert.assertTrue(artist.isBrowsable());
    }

    @Test
    public void browseIdValidationAndNormalizationHandlesAlbumsArtistsAndPlaylists() {
        Assert.assertTrue(YouTubeMusicApi.isValidAlbumBrowseId("MPREb_12345abcde"));
        Assert.assertFalse(YouTubeMusicApi.isValidAlbumBrowseId("VLPL12345"));
        Assert.assertFalse(YouTubeMusicApi.isValidAlbumBrowseId("MPRE"));

        Assert.assertTrue(YouTubeMusicApi.isValidArtistBrowseId("UCuAXFkgsw1L7xaCfnd5JJOw"));
        Assert.assertFalse(YouTubeMusicApi.isValidArtistBrowseId("PL12345"));
        Assert.assertFalse(YouTubeMusicApi.isValidArtistBrowseId(null));

        Assert.assertEquals("MPREb_12345",
                YouTubeMusicApi.normalizeCollectionBrowseId("MPREb_12345", MediaItem.KIND_ALBUM));
        Assert.assertEquals("",
                YouTubeMusicApi.normalizeCollectionBrowseId("PL12345", MediaItem.KIND_ALBUM));
        Assert.assertEquals("VLPL12345",
                YouTubeMusicApi.normalizeCollectionBrowseId("PL12345", MediaItem.KIND_PLAYLIST));
        Assert.assertEquals("VLPL12345",
                YouTubeMusicApi.normalizeCollectionBrowseId("VLPL12345", MediaItem.KIND_PLAYLIST));
        Assert.assertEquals("",
                YouTubeMusicApi.normalizeCollectionBrowseId("VL12", MediaItem.KIND_PLAYLIST));
    }

    @Test
    public void parseDurationSecHandlesMinuteSecondAndHourFormats() {
        Assert.assertEquals(0L, YouTubeMusicApi.parseDurationSec(null));
        Assert.assertEquals(0L, YouTubeMusicApi.parseDurationSec(""));
        Assert.assertEquals(0L, YouTubeMusicApi.parseDurationSec("invalid"));
        Assert.assertEquals(213L, YouTubeMusicApi.parseDurationSec("3:33"));
        Assert.assertEquals(3725L, YouTubeMusicApi.parseDurationSec("1:02:05"));
    }

    @Test
    public void filterForModeRoutesTracksAndEntitiesStrictly() {
        MediaItem track = YouTubeMusicProvider.trackForVideoId("dQw4w9WgXcQ");
        MediaItem artist = YouTubeMusicProvider.artistForId("UCuAXFkgsw1L7xaCfnd5JJOw");
        MediaItem album = YouTubeMusicProvider.albumForId("MPREb_12345abcde");
        MediaItem playlist = YouTubeMusicProvider.playlistForId("VLPL1234567890");
        List<MediaItem> mixed = Arrays.asList(null, track, artist, album, playlist);

        List<MediaItem> songs = YouTubeMusicApi.filterForMode(mixed, YouTubeMusicApi.MODE_SONGS);
        Assert.assertEquals(1, songs.size());
        Assert.assertSame(track, songs.get(0));

        List<MediaItem> artists = YouTubeMusicApi.filterForMode(mixed, YouTubeMusicApi.MODE_ARTISTS);
        Assert.assertEquals(1, artists.size());
        Assert.assertSame(artist, artists.get(0));

        List<MediaItem> albums = YouTubeMusicApi.filterForMode(mixed, YouTubeMusicApi.MODE_ALBUMS);
        Assert.assertEquals(1, albums.size());
        Assert.assertSame(album, albums.get(0));

        List<MediaItem> playlists = YouTubeMusicApi.filterForMode(mixed, YouTubeMusicApi.MODE_PLAYLISTS);
        Assert.assertEquals(1, playlists.size());
        Assert.assertSame(playlist, playlists.get(0));
    }

    @Test
    public void buildRadioItemAndFilterRadioItemsValidateDeduplicateAndExcludeSeed() {
        Assert.assertNull(YouTubeMusicApi.buildRadioItem("short", "Title", "Artist", "3:00", ""));
        Assert.assertNull(YouTubeMusicApi.buildRadioItem("dQw4w9WgXcQ", "   ", "Artist", "3:00", ""));

        MediaItem seed = YouTubeMusicApi.buildRadioItem(
                "dQw4w9WgXcQ", "Seed Song", "Artist A", "3:32", "//lh3.googleusercontent.com/art");
        Assert.assertNotNull(seed);
        Assert.assertEquals("https://lh3.googleusercontent.com/art", seed.thumbnailUrl);
        Assert.assertEquals(212L, seed.durationSec);

        MediaItem first = YouTubeMusicApi.buildRadioItem(
                "9bZkp7q19f0", "Next Track", "Artist B", "4:12", "");
        MediaItem duplicate = YouTubeMusicApi.buildRadioItem(
                "9bZkp7q19f0", "Duplicate Track", "Artist B", "4:12", "");
        MediaItem album = YouTubeMusicProvider.albumForId("MPREb_12345abcde");

        List<MediaItem> filtered = YouTubeMusicApi.filterRadioItems(
                Arrays.asList(null, seed, first, duplicate, album), "dQw4w9WgXcQ");
        Assert.assertEquals(1, filtered.size());
        Assert.assertEquals("9bZkp7q19f0", filtered.get(0).id);
        Assert.assertEquals("https://i.ytimg.com/vi/9bZkp7q19f0/hqdefault.jpg",
                filtered.get(0).thumbnailUrl);

        Assert.assertTrue(YouTubeMusicApi.filterRadioItems(
                Collections.<MediaItem>emptyList(), "dQw4w9WgXcQ").isEmpty());
    }

    @Test
    public void paramsForReturnsExpectedFilterTokens() {
        Assert.assertFalse(YouTubeMusicApi.paramsFor(YouTubeMusicApi.MODE_SONGS).isEmpty());
        Assert.assertFalse(YouTubeMusicApi.paramsFor(YouTubeMusicApi.MODE_ARTISTS).isEmpty());
        Assert.assertFalse(YouTubeMusicApi.paramsFor(YouTubeMusicApi.MODE_ALBUMS).isEmpty());
        Assert.assertFalse(YouTubeMusicApi.paramsFor(YouTubeMusicApi.MODE_PLAYLISTS).isEmpty());
        Assert.assertFalse(YouTubeMusicApi.paramsFor(YouTubeMusicApi.MODE_COMMUNITY).isEmpty());
        Assert.assertEquals("", YouTubeMusicApi.paramsFor("other"));
    }

    @Test
    public void normalizeThumbUrlUpgradesHttpToHttpsAndFallsBackToVideoId() {
        Assert.assertEquals("https://lh3.googleusercontent.com/cover.jpg",
                YouTubeMusicApi.normalizeThumbUrl("http://lh3.googleusercontent.com/cover.jpg", ""));
        Assert.assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
                YouTubeMusicApi.normalizeThumbUrl("http://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", ""));
        Assert.assertEquals("https://lh3.googleusercontent.com/art",
                YouTubeMusicApi.normalizeThumbUrl("//lh3.googleusercontent.com/art", ""));
        Assert.assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
                YouTubeMusicApi.normalizeThumbUrl("", "  dQw4w9WgXcQ  "));
        Assert.assertEquals("", YouTubeMusicApi.normalizeThumbUrl("ftp://example.com/a.jpg", ""));
    }

    @Test
    public void clientByKeyTrimsWhitespaceAndMatchesCaseInsensitively() {
        Assert.assertSame(InnerTubeClient.IOS, InnerTubeClient.clientByKey("  ios  "));
        Assert.assertSame(InnerTubeClient.VISIONOS, InnerTubeClient.clientByKey("\tViSiOnOs\n"));
        Assert.assertNull(InnerTubeClient.clientByKey("   "));
    }

    @Test
    public void filterForModeIsCaseInsensitiveAndTrimsModeAndSkipsNullIds() {
        MediaItem nullIdTrack = new MediaItem();
        nullIdTrack.id = null;
        nullIdTrack.kind = MediaItem.KIND_TRACK;
        MediaItem track = YouTubeMusicProvider.trackForVideoId("dQw4w9WgXcQ");
        MediaItem artist = YouTubeMusicProvider.artistForId("UCuAXFkgsw1L7xaCfnd5JJOw");
        MediaItem album = YouTubeMusicProvider.albumForId("MPREb_12345abcde");
        MediaItem playlist = YouTubeMusicProvider.playlistForId("VLPL1234567890");
        List<MediaItem> mixed = Arrays.asList(nullIdTrack, track, artist, album, playlist);

        Assert.assertEquals(1,
                YouTubeMusicApi.filterForMode(mixed, "  ARTISTS ").size());
        Assert.assertSame(artist,
                YouTubeMusicApi.filterForMode(mixed, "  ARTISTS ").get(0));
        Assert.assertSame(album,
                YouTubeMusicApi.filterForMode(mixed, "Albums").get(0));
        Assert.assertSame(playlist,
                YouTubeMusicApi.filterForMode(mixed, "PLAYLISTS").get(0));
        Assert.assertSame(track,
                YouTubeMusicApi.filterForMode(mixed, "  SONGS ").get(0));
    }
}
