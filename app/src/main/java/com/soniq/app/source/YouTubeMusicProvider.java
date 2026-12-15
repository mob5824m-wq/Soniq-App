package com.soniq.app.source;

import android.content.Context;

import com.soniq.base.model.LyricsState;
import com.soniq.base.model.MediaItem;
import com.soniq.base.model.StreamSource;
import com.soniq.base.provider.MusicProvider;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

/**
 * Adapts YouTube Music ({@link YouTubeMusicApi}) and public podcasts
 * ({@link PublicPodcastsApi}) to the framework's {@link MusicProvider} SPI.
 */
public final class YouTubeMusicProvider implements MusicProvider {

    public static final String ID = "youtube-music";
    public static final String MUSIC_SERVICE = "music.youtube.com";
    private static final String ORIGIN_PREFIX = "https://music.youtube.com/watch?v=";
    private static final String PODCAST_SOURCE = "Apple Podcasts";

    private final YouTubeMusicApi api;
    private final PublicPodcastsApi podcastApi;

    public YouTubeMusicProvider(Context context) {
        this.api = new YouTubeMusicApi(context);
        this.podcastApi = new PublicPodcastsApi();
    }

    public YouTubeMusicApi api() {
        return api;
    }

    public PublicPodcastsApi podcastsApi() {
        return podcastApi;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String displayName() {
        return "YouTube Music";
    }

    @Override
    public String tagline() {
        return "YouTube Music \u00b7 public catalogue & podcasts \u00b7 no sign-in";
    }

    @Override
    public List<MediaItem> search(String query, String filter) throws IOException {
        if (FILTER_PODCASTS.equals(filter)) {
            return podcastApi.searchShows(query, 25);
        }
        return api.search(query, modeFor(filter));
    }

    @Override
    public List<MediaItem> quickPicks() throws IOException {
        return api.search("popular music official audio", YouTubeMusicApi.MODE_SONGS);
    }

    @Override
    public List<MediaItem> radio(MediaItem seed) throws IOException {
        if (seed == null || seed.isEpisode() || seed.id == null || seed.id.isEmpty()) {
            return Collections.emptyList();
        }
        return api.radio(seed.id);
    }

    @Override
    public List<MediaItem> podcasts() throws IOException {
        return podcastApi.featuredShows();
    }

    @Override
    public String podcastSourceName() {
        return PODCAST_SOURCE;
    }

    @Override
    public List<MediaItem> browse(MediaItem item) throws IOException {
        if (item == null) {
            throw new IOException("Nothing to browse.");
        }
        if (item.isPodcast()) {
            return podcastApi.episodes(item);
        }
        return item.isArtist() ? api.browseArtist(item) : api.browseCollection(item);
    }

    @Override
    public StreamSource resolve(MediaItem track) throws IOException {
        if (track != null && track.isEpisode()) {
            return podcastApi.resolve(track);
        }
        if (track == null || track.id == null || track.id.isEmpty()) {
            throw new IOException("This track has no video id.");
        }
        return api.resolve(track.id);
    }

    @Override
    public String musicService() {
        return MUSIC_SERVICE;
    }

    @Override
    public String originUrl(MediaItem track) {
        if (track == null || track.isEpisode()) {
            return "";
        }
        return track.id != null && track.id.length() > 0 ? ORIGIN_PREFIX + track.id : "";
    }

    @Override
    public String lyricsState(MediaItem track) {
        return LyricsState.UNKNOWN;
    }

    /** Maps the framework's standard filters onto this API's search modes. */
    public static String modeFor(String filter) {
        if (FILTER_ARTISTS.equals(filter)) {
            return YouTubeMusicApi.MODE_ARTISTS;
        }
        if (FILTER_ALBUMS.equals(filter)) {
            return YouTubeMusicApi.MODE_ALBUMS;
        }
        if (FILTER_PLAYLISTS.equals(filter)) {
            return YouTubeMusicApi.MODE_PLAYLISTS;
        }
        return YouTubeMusicApi.MODE_SONGS;
    }

    /** Placeholder track for a watch link; the resolver fills in the real metadata. */
    public static MediaItem trackForVideoId(String videoId) {
        String clean = videoId == null ? "" : videoId.trim();
        MediaItem item = new MediaItem();
        item.id = clean;
        item.kind = MediaItem.KIND_TRACK;
        item.title = "Opening link\u2026";
        item.thumbnailUrl = clean.length() > 0
                ? "https://i.ytimg.com/vi/" + clean + "/hqdefault.jpg"
                : "";
        return item;
    }

    /** Placeholder playlist for a {@code list=} link; ids are kept in browse ("VL...") form. */
    public static MediaItem playlistForId(String playlistId) {
        String clean = playlistId == null ? "" : playlistId.trim();
        MediaItem item = new MediaItem();
        if (clean.length() > 0) {
            item.id = clean.startsWith("VL") ? clean : "VL" + clean;
        }
        item.kind = MediaItem.KIND_PLAYLIST;
        item.title = "YouTube playlist";
        return item;
    }

    /** Placeholder album for a {@code browse/MPRE...} link. */
    public static MediaItem albumForId(String browseId) {
        String clean = browseId == null ? "" : browseId.trim();
        MediaItem item = new MediaItem();
        item.id = clean;
        item.kind = MediaItem.KIND_ALBUM;
        item.title = "YouTube album";
        return item;
    }

    /** Placeholder artist for a {@code browse/UC...} or {@code channel/UC...} link. */
    public static MediaItem artistForId(String browseId) {
        String clean = browseId == null ? "" : browseId.trim();
        MediaItem item = new MediaItem();
        item.id = clean;
        item.kind = MediaItem.KIND_ARTIST;
        item.title = "YouTube artist";
        return item;
    }
}
