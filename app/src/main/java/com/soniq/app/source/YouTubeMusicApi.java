package com.soniq.app.source;

import android.content.Context;
import android.content.SharedPreferences;

import com.soniq.base.data.Settings;
import com.soniq.base.model.MediaItem;
import com.soniq.base.model.StreamSource;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Public YouTube Music API: search, browse, radio, and audio-only stream resolution.
 *
 * <p>No account, cookie, OAuth, PO token, or protected signature deciphering is used.
 * Provider-side restrictions are reported to the user, never bypassed.
 */
public final class YouTubeMusicApi {

    public static final String MODE_SONGS = "songs";
    public static final String MODE_ARTISTS = "artists";
    public static final String MODE_ALBUMS = "albums";
    public static final String MODE_PLAYLISTS = "playlists";
    public static final String MODE_COMMUNITY = "community_playlists";

    private static final String KEY_PREFERRED_CLIENT = "preferred_client";
    private static final Pattern VIDEO_ID_PATTERN = Pattern.compile("[A-Za-z0-9_-]{8,}");
    private static final Pattern BROWSE_ID_PATTERN = Pattern.compile("[A-Za-z0-9_-]{5,200}");
    private static final Pattern ARTIST_ID_PATTERN = Pattern.compile("UC[A-Za-z0-9_-]{22}");

    private final InnerTubeClient client;
    private final Settings settings;
    private final SharedPreferences prefs;

    public YouTubeMusicApi(Context context) {
        this.client = new InnerTubeClient(context);
        this.settings = new Settings(context);
        this.prefs = context.getApplicationContext()
                .getSharedPreferences("soniq_youtube_settings", Context.MODE_PRIVATE);
    }

    /* ================================================================== search */

    /** "auto" or an {@link InnerTubeClient} key; see {@link InnerTubeClient#clientByKey(String)}. */
    public String preferredClient() {
        String key = prefs.getString(KEY_PREFERRED_CLIENT, "auto");
        return key == null ? "auto" : key;
    }

    public void setPreferredClient(String clientKey) {
        prefs.edit().putString(KEY_PREFERRED_CLIENT, clientKey == null ? "auto" : clientKey).apply();
    }

    public List<MediaItem> search(String query, String mode) throws IOException {
        if (query == null || query.trim().length() == 0) {
            return new ArrayList<>();
        }
        final String clean = query.trim();
        final String normalized = mode == null ? MODE_SONGS : mode.trim().toLowerCase(Locale.US);
        final boolean entitiesOnly = MODE_ARTISTS.equals(normalized)
                || MODE_ALBUMS.equals(normalized)
                || normalized.contains("playlist");

        try {
            JSONObject raw = client.search(InnerTubeClient.WEB_REMIX, clean, paramsFor(normalized));
            List<MediaItem> items = filterForMode(parseItems(raw, true), normalized);
            if (!items.isEmpty() || entitiesOnly) {
                return items;
            }
        } catch (IOException error) {
            // Entity searches must never silently turn into unrelated song results.
            if (entitiesOnly) {
                throw error;
            }
        }

        // Fallback: plain YouTube search. Mark everything as a music track and let
        // the resolver pick the audio-only stream, so the result is still playable.
        JSONObject raw = client.search(InnerTubeClient.WEB, clean + " official audio", null);
        List<MediaItem> items = parseItems(raw, false);
        return filterForMode(items, MODE_SONGS);
    }

    public static String paramsFor(String mode) {
        if (MODE_SONGS.equals(mode)) {
            return "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D";
        }
        if (MODE_ARTISTS.equals(mode)) {
            return "EgWKAQIgAWoMEA4QChADEAQQCRAF";
        }
        if (MODE_ALBUMS.equals(mode)) {
            return "EgWKAQIYAWoMEA4QChADEAQQCRAF";
        }
        if (MODE_PLAYLISTS.equals(mode)) {
            return "Eg-KAQwIABAAGAAgACgBMABqChAEEAMQCRAFEAo%3D";
        }
        if (MODE_COMMUNITY.equals(mode)) {
            return "EgeKAQQoAEABagwQDhAKEAMQBBAJEAU%3D";
        }
        return "";
    }

    public static List<MediaItem> filterForMode(List<MediaItem> items, String mode) {
        List<MediaItem> out = new ArrayList<>();
        if (items == null) {
            return out;
        }
        String normalized = mode == null ? MODE_SONGS : mode.trim().toLowerCase(Locale.US);
        for (MediaItem item : items) {
            if (item == null || item.id == null || item.id.trim().length() == 0) {
                continue;
            }
            boolean matches;
            if (MODE_ARTISTS.equals(normalized)) {
                matches = item.isArtist();
            } else if (MODE_ALBUMS.equals(normalized)) {
                matches = item.isAlbum();
            } else if (normalized.contains("playlist")) {
                matches = item.isPlaylist();
            } else {
                matches = !item.isBrowsable();
            }
            if (matches) {
                out.add(item);
            }
        }
        return out;
    }

    /* ================================================================== radio */

    /**
     * Builds a radio mix seeded by {@code videoId} via InnerTube {@code /youtubei/v1/next}.
     * Malformed or empty responses degrade gracefully to an empty list.
     */
    public List<MediaItem> radio(String videoId) throws IOException {
        if (!isValidVideoId(videoId)) {
            return Collections.emptyList();
        }
        String cleanId = videoId.trim();
        JSONObject raw = client.next(cleanId, radioPlaylistId(cleanId));
        return parseRadioResponse(raw, cleanId);
    }

    public static String radioPlaylistId(String videoId) {
        if (!isValidVideoId(videoId)) {
            return "";
        }
        return "RDAMVM" + videoId.trim();
    }

    public static boolean isValidVideoId(String id) {
        return id != null && VIDEO_ID_PATTERN.matcher(id.trim()).matches();
    }

    public static boolean isValidAlbumBrowseId(String id) {
        if (id == null) {
            return false;
        }
        String trimmed = id.trim();
        return trimmed.startsWith("MPRE") && BROWSE_ID_PATTERN.matcher(trimmed).matches();
    }

    public static boolean isValidArtistBrowseId(String id) {
        if (id == null) {
            return false;
        }
        String trimmed = id.trim();
        return trimmed.startsWith("UC") && BROWSE_ID_PATTERN.matcher(trimmed).matches();
    }

    public static String normalizeCollectionBrowseId(String id, String kind) {
        if (id == null) {
            return "";
        }
        String trimmed = id.trim();
        if (!BROWSE_ID_PATTERN.matcher(trimmed).matches()) {
            return "";
        }
        if (MediaItem.KIND_ALBUM.equals(kind)) {
            return trimmed.startsWith("MPRE") ? trimmed : "";
        }
        if (MediaItem.KIND_PLAYLIST.equals(kind)) {
            if (trimmed.startsWith("VL")) {
                return trimmed.length() > 4 ? trimmed : "";
            }
            return "VL" + trimmed;
        }
        return trimmed;
    }

    /**
     * Pure JSON-free constructor for radio items; returns {@code null} if {@code videoId}
     * is invalid or {@code title} is empty.
     */
    public static MediaItem buildRadioItem(String videoId, String title, String author,
                                           String durationText, String thumbnailUrl) {
        if (!isValidVideoId(videoId)) {
            return null;
        }
        String cleanTitle = title == null ? "" : title.trim();
        if (cleanTitle.length() == 0) {
            return null;
        }
        String cleanId = videoId.trim();
        MediaItem item = new MediaItem();
        item.id = cleanId;
        item.kind = MediaItem.KIND_TRACK;
        item.title = cleanTitle;
        item.author = author == null ? "" : author.trim();
        item.durationText = durationText == null ? "" : durationText.trim();
        item.durationSec = parseDurationSec(item.durationText);
        item.thumbnailUrl = normalizeThumbUrl(thumbnailUrl, cleanId);
        return item;
    }

    /** Pure filter for radio candidates: deduplicates by id, drops non-tracks and seed track. */
    public static List<MediaItem> filterRadioItems(List<MediaItem> items, String seedVideoId) {
        List<MediaItem> out = new ArrayList<>();
        if (items == null || items.isEmpty()) {
            return out;
        }
        LinkedHashMap<String, MediaItem> dedup = new LinkedHashMap<>();
        String cleanSeed = seedVideoId == null ? "" : seedVideoId.trim();
        for (MediaItem item : items) {
            if (item == null || item.id == null) {
                continue;
            }
            String cleanId = item.id.trim();
            if (item.isBrowsable() || !isValidVideoId(cleanId)) {
                continue;
            }
            if (cleanSeed.length() > 0 && cleanSeed.equals(cleanId)) {
                continue;
            }
            if (!dedup.containsKey(cleanId)) {
                dedup.put(cleanId, item);
            }
            if (dedup.size() >= 60) {
                break;
            }
        }
        out.addAll(dedup.values());
        return out;
    }

    static List<MediaItem> parseRadioResponse(JSONObject root, String seedVideoId) {
        if (root == null) {
            return Collections.emptyList();
        }
        List<MediaItem> collected = new ArrayList<>();
        walkRadioRenderers(root, collected, 0);
        return filterRadioItems(collected, seedVideoId);
    }

    private static void walkRadioRenderers(Object node, List<MediaItem> out, int depth) {
        if (node == null || depth > 28 || out.size() >= 80) {
            return;
        }
        if (node instanceof JSONArray) {
            JSONArray array = (JSONArray) node;
            for (int i = 0; i < array.length(); i++) {
                walkRadioRenderers(array.opt(i), out, depth + 1);
            }
            return;
        }
        if (!(node instanceof JSONObject)) {
            return;
        }
        JSONObject object = (JSONObject) node;
        if (object.has("adSlotRenderer") || object.has("promotedSparklesWebRenderer")
                || object.has("searchPyvRenderer") || object.has("displayAdRenderer")) {
            return;
        }

        JSONObject panelVideo = object.optJSONObject("playlistPanelVideoRenderer");
        if (panelVideo != null) {
            MediaItem item = parsePlaylistPanelVideo(panelVideo);
            if (item != null) {
                out.add(item);
            }
        }

        JSONObject automix = object.optJSONObject("automixPreviewVideoRenderer");
        if (automix != null) {
            JSONObject content = automix.optJSONObject("content");
            JSONObject innerPanel = content == null
                    ? null : content.optJSONObject("playlistPanelVideoRenderer");
            if (innerPanel != null) {
                MediaItem item = parsePlaylistPanelVideo(innerPanel);
                if (item != null) {
                    out.add(item);
                }
            } else {
                MediaItem item = parseAutomixPreview(automix);
                if (item != null) {
                    out.add(item);
                }
            }
        }

        JSONArray names = object.names();
        if (names != null) {
            for (int i = 0; i < names.length(); i++) {
                String key = names.optString(i, "");
                if ("playlistPanelVideoRenderer".equals(key)
                        || "automixPreviewVideoRenderer".equals(key)) {
                    continue;
                }
                walkRadioRenderers(object.opt(key), out, depth + 1);
            }
        }
    }

    private static MediaItem parsePlaylistPanelVideo(JSONObject renderer) {
        if (renderer == null) {
            return null;
        }
        String videoId = renderer.optString("videoId", "").trim();
        if (!isValidVideoId(videoId)) {
            JSONObject nav = renderer.optJSONObject("navigationEndpoint");
            JSONObject watch = nav == null ? null : nav.optJSONObject("watchEndpoint");
            videoId = watch == null ? "" : watch.optString("videoId", "").trim();
        }
        String title = readRunsText(renderer.optJSONObject("title"));
        String author = readRunsText(renderer.optJSONObject("shortBylineText"));
        if (author.length() == 0) {
            author = readRunsText(renderer.optJSONObject("longBylineText"));
        }
        if (author.length() > 0) {
            int dot = author.indexOf('•');
            if (dot > 0) {
                author = author.substring(0, dot).trim();
            }
        }
        String duration = readRunsText(renderer.optJSONObject("lengthText"));
        String thumb = bestThumb(renderer.optJSONObject("thumbnail"), videoId);
        return buildRadioItem(videoId, title, author, duration, thumb);
    }

    private static MediaItem parseAutomixPreview(JSONObject renderer) {
        if (renderer == null) {
            return null;
        }
        JSONObject content = renderer.optJSONObject("content");
        JSONObject videoRenderer = content == null
                ? null : content.optJSONObject("automixPlaylistVideoRenderer");
        if (videoRenderer == null) {
            return null;
        }
        String videoId = findNestedVideoId(videoRenderer);
        String title = readRunsText(videoRenderer.optJSONObject("title"));
        String author = readRunsText(videoRenderer.optJSONObject("shortBylineText"));
        if (author.length() == 0) {
            author = readRunsText(videoRenderer.optJSONObject("subtitle"));
        }
        String duration = readRunsText(videoRenderer.optJSONObject("lengthText"));
        String thumb = bestThumb(videoRenderer.optJSONObject("thumbnail"), videoId);
        return buildRadioItem(videoId, title, author, duration, thumb);
    }

    /* ================================================================== browse */

    public List<MediaItem> browseCollection(MediaItem item) throws IOException {
        if (item == null || !item.isCollection()) {
            throw new IOException("Choose an album or playlist");
        }
        String browse = normalizeCollectionBrowseId(item.id, item.kind);
        if (browse.length() == 0) {
            throw new IOException("Invalid album or playlist id");
        }
        JSONObject raw = client.browse(InnerTubeClient.WEB_REMIX, browse);
        if (raw == null) {
            throw new IOException("No public tracks returned.");
        }
        JSONObject shelf = findMusicShelf(raw, "musicPlaylistShelfRenderer", 0);
        if (shelf == null) {
            shelf = findMusicShelf(raw, "musicShelfRenderer", 0);
        }
        List<MediaItem> tracks = new ArrayList<>();
        if (shelf != null) {
            for (MediaItem track : parseItems(shelf, true)) {
                if (!track.isBrowsable() && track.id.length() > 0) {
                    tracks.add(track);
                }
            }
        }
        if (tracks.isEmpty()) {
            throw new IOException("No public tracks returned. The playlist may be private, "
                    + "empty, require sign-in or use an unsupported layout.");
        }
        return tracks;
    }

    public List<MediaItem> browseArtist(MediaItem artist) throws IOException {
        if (artist == null || !artist.isArtist() || !isValidArtistBrowseId(artist.id)) {
            throw new IOException("Invalid music artist identity");
        }
        JSONObject raw = client.browse(InnerTubeClient.WEB_REMIX, artist.id.trim());
        return parseArtistPage(raw);
    }

    private static List<MediaItem> parseArtistPage(JSONObject page) throws IOException {
        if (page == null) {
            throw new IOException("No public artist songs or albums returned.");
        }
        JSONObject contents = page.optJSONObject("contents");
        JSONObject primary = contents == null
                ? null : contents.optJSONObject("singleColumnBrowseResultsRenderer");
        if (primary == null && contents != null) {
            primary = contents.optJSONObject("twoColumnBrowseResultsRenderer");
        }
        JSONArray tabs = primary == null ? null : primary.optJSONArray("tabs");
        JSONObject selected = null;
        if (tabs != null) {
            for (int i = 0; i < tabs.length(); i++) {
                JSONObject tab = tabs.optJSONObject(i);
                JSONObject renderer = tab == null ? null : tab.optJSONObject("tabRenderer");
                if (renderer != null && (selected == null || renderer.optBoolean("selected", false))) {
                    selected = renderer;
                    if (renderer.optBoolean("selected", false)) {
                        break;
                    }
                }
            }
        }
        JSONObject sections = selected == null
                ? null : findMusicShelf(selected.optJSONObject("content"), "sectionListRenderer", 0);
        JSONArray rows = sections == null ? null : sections.optJSONArray("contents");
        LinkedHashMap<String, MediaItem> results = new LinkedHashMap<>();
        if (rows != null) {
            for (int i = 0; i < rows.length() && i < 100 && results.size() < 60; i++) {
                JSONObject row = rows.optJSONObject(i);
                if (row == null) {
                    continue;
                }
                JSONObject shelf = row.optJSONObject("musicShelfRenderer");
                boolean directSongs = shelf != null;
                if (shelf == null) {
                    shelf = row.optJSONObject("musicCarouselShelfRenderer");
                }
                if (shelf == null) {
                    continue;
                }
                String title = readRunsText(shelf.optJSONObject("title"));
                JSONObject header = shelf.optJSONObject("header");
                JSONObject basic = header == null
                        ? null : header.optJSONObject("musicCarouselShelfBasicHeaderRenderer");
                if (title.length() == 0 && basic != null) {
                    title = readRunsText(basic.optJSONObject("title"));
                }
                title = title.toLowerCase(Locale.US).trim();
                boolean songs = "songs".equals(title) || "top songs".equals(title)
                        || "popular songs".equals(title) || (directSongs && title.length() == 0);
                boolean releases = "albums".equals(title) || "singles".equals(title)
                        || "singles & eps".equals(title) || "singles and eps".equals(title)
                        || "eps".equals(title);
                if (!songs && !releases) {
                    continue;
                }
                JSONArray entries = shelf.optJSONArray("contents");
                if (entries == null) {
                    continue;
                }
                LinkedHashMap<String, MediaItem> parsed = new LinkedHashMap<>();
                walkRenderers(entries, parsed, true, 0);
                for (MediaItem item : parsed.values()) {
                    if (songs && !item.isBrowsable() && item.id.length() > 0) {
                        results.put(item.identity(), item);
                    } else if (releases
                            && item.isAlbum()
                            && item.isCollection()) {
                        results.put(item.identity(), item);
                    }
                    if (results.size() >= 60) {
                        break;
                    }
                }
            }
        }
        if (results.isEmpty()) {
            throw new IOException("No public artist songs or albums returned. "
                    + "The page may require sign-in or use an unsupported layout.");
        }
        return new ArrayList<>(results.values());
    }

    /* ================================================================ resolve */

    public StreamSource resolve(String videoId) throws IOException {
        if (!isValidVideoId(videoId)) {
            throw new IOException("Missing video id");
        }
        String cleanId = videoId.trim();
        List<InnerTubeClient.Client> order = playerOrderFor(preferredClient());

        StringBuilder failures = new StringBuilder();
        IOException last = null;
        for (InnerTubeClient.Client candidate : order) {
            try {
                StreamSource track = resolveWith(candidate, cleanId);
                if (track != null && track.hasStream()) {
                    return track;
                }
                failures.append(candidate.key).append(":no-stream ");
            } catch (IOException error) {
                last = error;
                failures.append(candidate.key).append(':')
                        .append(shortMessage(error)).append(' ');
            }
        }
        String message = "No playable audio stream for " + cleanId
                + " (" + failures.toString().trim() + "). If YouTube asks for sign-in, "
                + "this app cannot bypass it.";
        throw last == null ? new IOException(message) : new IOException(message, last);
    }

    /**
     * Player client attempt order for {@code /youtubei/v1/player}: an explicit
     * playable override first (when configured), followed by
     * {@link InnerTubeClient#PLAYER_ORDER} ({@code VISIONOS} -> {@code IOS} -> {@code ANDROID}).
     */
    public static List<InnerTubeClient.Client> playerOrderFor(String preferredKey) {
        List<InnerTubeClient.Client> order = new ArrayList<>();
        InnerTubeClient.Client preferred = InnerTubeClient.clientByKey(preferredKey);
        if (preferred != null
                && preferred != InnerTubeClient.WEB_REMIX
                && preferred != InnerTubeClient.WEB
                && !order.contains(preferred)) {
            order.add(preferred);
        }
        for (InnerTubeClient.Client candidate : InnerTubeClient.PLAYER_ORDER) {
            if (!order.contains(candidate)) {
                order.add(candidate);
            }
        }
        return order;
    }

    private StreamSource resolveWith(InnerTubeClient.Client candidate, String videoId)
            throws IOException {
        return parsePlayer(client.player(candidate, videoId), videoId, candidate);
    }

    private StreamSource parsePlayer(JSONObject response, String expectedVideoId,
                                     InnerTubeClient.Client source) throws IOException {
        JSONObject playability = response.optJSONObject("playabilityStatus");
        String status = playability == null ? "OK" : playability.optString("status", "OK");
        if (!"OK".equalsIgnoreCase(status)) {
            String reason = playability == null ? "" : playability.optString("reason", "");
            throw new IOException("Playback refused (" + status + "): " + reason);
        }
        JSONObject details = response.optJSONObject("videoDetails");
        JSONObject streaming = response.optJSONObject("streamingData");
        if (details == null || streaming == null) {
            return null;
        }
        String returnedId = details.optString("videoId", "");
        // Guard against YouTube's placeholder "update app" video substitution.
        if (expectedVideoId.length() > 0 && !expectedVideoId.equals(returnedId)) {
            return null;
        }

        StreamSource out = new StreamSource();
        out.title = details.optString("title", "Track");
        out.author = details.optString("author", "");
        try {
            out.durationSec = Long.parseLong(details.optString("lengthSeconds", "0"));
        } catch (Exception ignored) {
        }
        out.artworkUrl = bestThumb(details.optJSONObject("thumbnail"), returnedId);
        out.sourceLabel = source.key;

        List<StreamCandidate> aac = new ArrayList<>();
        List<StreamCandidate> opus = new ArrayList<>();
        List<StreamCandidate> muxed = new ArrayList<>();

        JSONArray adaptive = streaming.optJSONArray("adaptiveFormats");
        if (adaptive != null) {
            for (int i = 0; i < adaptive.length(); i++) {
                JSONObject format = adaptive.optJSONObject(i);
                if (format == null) {
                    continue;
                }
                String url = directUrl(format);
                if (url.length() == 0) {
                    continue;
                }
                String mime = format.optString("mimeType", "").toLowerCase(Locale.US);
                int bitrate = format.optInt("averageBitrate", format.optInt("bitrate", 0));
                JSONObject audioTrack = format.optJSONObject("audioTrack");
                StreamCandidate candidate = new StreamCandidate();
                candidate.url = url;
                candidate.itag = format.optInt("itag", 0);
                candidate.bitrate = bitrate > 0 ? bitrate : defaultBitrate(candidate.itag);
                candidate.mime = mime;
                candidate.hls = false;
                candidate.muxed = false;
                candidate.defaultAudio = audioTrack == null
                        || audioTrack.optBoolean("audioIsDefault", true);
                if (mime.startsWith("audio/mp4") && (mime.contains("mp4a") || mime.contains("aac"))) {
                    aac.add(candidate);
                } else if (mime.startsWith("audio/webm") && mime.contains("opus")) {
                    opus.add(candidate);
                }
            }
        }

        JSONArray formats = streaming.optJSONArray("formats");
        if (formats != null) {
            for (int i = 0; i < formats.length(); i++) {
                JSONObject format = formats.optJSONObject(i);
                if (format == null) {
                    continue;
                }
                String url = directUrl(format);
                if (url.length() == 0) {
                    continue;
                }
                String mime = format.optString("mimeType", "").toLowerCase(Locale.US);
                if (!mime.startsWith("video/mp4") || !mime.contains("mp4a")) {
                    continue;
                }
                StreamCandidate candidate = new StreamCandidate();
                candidate.url = url;
                candidate.itag = format.optInt("itag", 18);
                candidate.bitrate = format.optInt("bitrate", 500000);
                candidate.mime = mime;
                candidate.hls = false;
                candidate.muxed = true;
                muxed.add(candidate);
            }
        }

        int target = settings.targetBitrate();
        StreamCandidate chosen = pickBest(aac, target);
        if (chosen == null) {
            chosen = pickBest(opus, target);
        }
        if (chosen == null && !muxed.isEmpty()) {
            chosen = muxed.get(0);
        }
        if (chosen == null) {
            String hls = streaming.optString("hlsManifestUrl", "");
            if (hls.length() > 0) {
                chosen = new StreamCandidate();
                chosen.url = hls;
                chosen.hls = true;
                chosen.mime = "application/x-mpegURL";
            }
        }
        if (chosen == null) {
            return null;
        }

        out.url = chosen.url;
        out.bitrate = chosen.bitrate;
        out.hls = chosen.hls;
        out.mimeType = chosen.hls ? "application/x-mpegURL"
                : chosen.muxed ? "video/mp4"
                : chosen.mime.startsWith("audio/webm") ? "audio/webm" : "audio/mp4";
        out.headers.put("User-Agent", source.userAgent);
        out.headers.put("Accept", "*/*");
        return out;
    }

    private static int defaultBitrate(int itag) {
        if (itag == 141) {
            return 256000;
        }
        if (itag == 140) {
            return 128000;
        }
        if (itag == 139) {
            return 48000;
        }
        if (itag == 251 || itag == 250) {
            return 160000;
        }
        return 128000;
    }

    private static StreamCandidate pickBest(List<StreamCandidate> candidates, int targetBitrate) {
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        List<StreamCandidate> pool = candidates;
        List<StreamCandidate> defaults = new ArrayList<>();
        for (StreamCandidate candidate : candidates) {
            if (candidate.defaultAudio) {
                defaults.add(candidate);
            }
        }
        if (!defaults.isEmpty()) {
            pool = defaults;
        }
        StreamCandidate bestUnder = null;
        for (StreamCandidate candidate : pool) {
            if (candidate.bitrate <= targetBitrate
                    && (bestUnder == null || candidate.bitrate > bestUnder.bitrate)) {
                bestUnder = candidate;
            }
        }
        if (bestUnder != null) {
            return bestUnder;
        }
        StreamCandidate lowest = pool.get(0);
        for (StreamCandidate candidate : pool) {
            if (candidate.bitrate < lowest.bitrate) {
                lowest = candidate;
            }
        }
        return lowest;
    }

    /** Extracts a directly usable URL, resolving clear signatureCipher parameters. */
    static String directUrl(JSONObject format) {
        if (format == null) {
            return "";
        }
        String direct = format.optString("url", "");
        if (direct.length() > 0) {
            return direct;
        }
        String cipher = format.optString("signatureCipher", "");
        if (cipher.length() == 0) {
            cipher = format.optString("cipher", "");
        }
        if (cipher.length() == 0) {
            return "";
        }
        Map<String, String> params = parseQuery(cipher);
        String url = params.get("url");
        String signature = params.get("sig");
        if (signature == null || signature.length() == 0) {
            signature = params.get("signature");
        }
        if (url == null || url.length() == 0 || signature == null || signature.length() == 0) {
            return "";
        }
        String key = params.get("sp");
        if (key == null || !key.matches("[A-Za-z0-9_-]{1,32}")) {
            key = "signature";
        }
        return url + (url.indexOf('?') >= 0 ? "&" : "?") + key + "=" + encode(signature);
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> out = new LinkedHashMap<>();
        if (query == null) {
            return out;
        }
        String[] pairs = query.split("&");
        for (String pair : pairs) {
            int eq = pair.indexOf('=');
            String key = eq < 0 ? pair : pair.substring(0, eq);
            String value = eq < 0 ? "" : pair.substring(eq + 1);
            try {
                out.put(URLDecoder.decode(key, "UTF-8"), URLDecoder.decode(value, "UTF-8"));
            } catch (UnsupportedEncodingException | IllegalArgumentException ignored) {
                // Keep the raw pair if it is not valid percent-encoding.
                out.put(key, value);
            }
        }
        return out;
    }

    private static String encode(String value) {
        try {
            return java.net.URLEncoder.encode(value, "UTF-8");
        } catch (Exception ignored) {
            return value;
        }
    }

    /* ================================================================ parsing */

    public static List<MediaItem> parseItems(JSONObject root, boolean musicMode) {
        LinkedHashMap<String, MediaItem> dedup = new LinkedHashMap<>();
        walkRenderers(root, dedup, musicMode, 0);
        return new ArrayList<>(dedup.values());
    }

    private static void walkRenderers(Object node, LinkedHashMap<String, MediaItem> out,
                                      boolean musicMode, int depth) {
        if (node == null || depth > 28 || out.size() >= 60) {
            return;
        }
        if (node instanceof JSONArray) {
            JSONArray array = (JSONArray) node;
            for (int i = 0; i < array.length(); i++) {
                walkRenderers(array.opt(i), out, musicMode, depth + 1);
            }
            return;
        }
        if (!(node instanceof JSONObject)) {
            return;
        }
        JSONObject object = (JSONObject) node;

        // Skip ad slots entirely.
        if (object.has("adSlotRenderer") || object.has("promotedSparklesWebRenderer")
                || object.has("searchPyvRenderer") || object.has("displayAdRenderer")) {
            return;
        }

        String[] videoKeys = {"videoRenderer", "compactVideoRenderer",
                "gridVideoRenderer", "playlistVideoRenderer"};
        for (String key : videoKeys) {
            JSONObject renderer = object.optJSONObject(key);
            if (renderer != null) {
                MediaItem item = parseVideoRenderer(renderer, musicMode);
                if (item != null && item.id.length() >= 8 && !out.containsKey(item.id)) {
                    out.put(item.id, item);
                }
            }
        }

        JSONObject listItem = object.optJSONObject("musicResponsiveListItemRenderer");
        if (listItem != null) {
            MediaItem collection = musicMode ? parseMusicEntity(listItem) : null;
            if (collection != null) {
                String key = collection.id;
                out.put(key, collection);
                return;
            }
            MediaItem item = parseMusicListItem(listItem);
            if (item != null && item.id.length() >= 8 && !out.containsKey(item.id)) {
                out.put(item.id, item);
            }
        }

        JSONObject twoRow = object.optJSONObject("musicTwoRowItemRenderer");
        if (twoRow != null) {
            MediaItem collection = musicMode ? parseMusicEntity(twoRow) : null;
            if (collection != null) {
                String key = collection.id;
                out.put(key, collection);
                return;
            }
            MediaItem item = parseMusicTwoRow(twoRow);
            if (item != null && item.id.length() >= 8 && !out.containsKey(item.id)) {
                out.put(item.id, item);
            }
        }

        JSONArray names = object.names();
        if (names != null) {
            for (int i = 0; i < names.length(); i++) {
                String key = names.optString(i, "");
                walkRenderers(object.opt(key), out, musicMode, depth + 1);
            }
        }
    }

    private static MediaItem parseVideoRenderer(JSONObject renderer, boolean musicMode) {
        String videoId = renderer.optString("videoId", "");
        if (videoId.length() < 8) {
            return null;
        }
        MediaItem item = new MediaItem();
        item.id = videoId;
        item.title = readRunsText(renderer.optJSONObject("title"));
        if (item.title.length() == 0) {
            return null;
        }
        item.author = readRunsText(renderer.optJSONObject("ownerText"));
        if (item.author.length() == 0) {
            item.author = readRunsText(renderer.optJSONObject("longBylineText"));
        }
        if (item.author.length() == 0) {
            item.author = readRunsText(renderer.optJSONObject("shortBylineText"));
        }
        item.durationText = readRunsText(renderer.optJSONObject("lengthText"));
        item.durationSec = parseDurationSec(item.durationText);
        item.thumbnailUrl = bestThumb(renderer.optJSONObject("thumbnail"), videoId);
        if (item.durationText.length() == 0) {
            item.isLive = true;
            item.durationText = "LIVE";
        }
        return item;
    }

    private static MediaItem parseMusicEntity(JSONObject renderer) {
        JSONObject title = renderer.optJSONObject("title");
        JSONArray flex = renderer.optJSONArray("flexColumns");
        if (title == null && flex != null && flex.length() > 0 && flex.optJSONObject(0) != null) {
            JSONObject column = flex.optJSONObject(0)
                    .optJSONObject("musicResponsiveListItemFlexColumnRenderer");
            if (column != null) {
                title = column.optJSONObject("text");
            }
        }
        JSONObject navigation = renderer.optJSONObject("navigationEndpoint");
        if (navigation == null && title != null && title.optJSONArray("runs") != null) {
            JSONArray runs = title.optJSONArray("runs");
            for (int i = 0; i < runs.length(); i++) {
                JSONObject run = runs.optJSONObject(i);
                JSONObject endpoint = run == null ? null : run.optJSONObject("navigationEndpoint");
                if (endpoint != null && endpoint.optJSONObject("browseEndpoint") != null) {
                    navigation = endpoint;
                    break;
                }
            }
        }
        if (navigation == null) {
            return null;
        }
        JSONObject browse = navigation.optJSONObject("browseEndpoint");
        JSONObject watch = navigation.optJSONObject("watchPlaylistEndpoint");
        String browseId = browse == null ? "" : browse.optString("browseId", "");
        String playlistId = watch == null ? "" : watch.optString("playlistId", "");
        String pageType = "";
        if (browse != null) {
            JSONObject supported = browse.optJSONObject("browseEndpointContextSupportedConfigs");
            JSONObject config = supported == null
                    ? null : supported.optJSONObject("browseEndpointContextMusicConfig");
            if (config != null) {
                pageType = config.optString("pageType", "");
            }
        }
        String type = ARTIST_ID_PATTERN.matcher(browseId).matches()
                && (pageType.length() == 0 || "MUSIC_PAGE_TYPE_ARTIST".equals(pageType))
                ? MediaItem.KIND_ARTIST
                : browseId.startsWith("MPRE")
                ? MediaItem.KIND_ALBUM
                : (browseId.startsWith("VL") || playlistId.length() > 0)
                ? MediaItem.KIND_PLAYLIST : "";
        if (type.length() == 0) {
            return null;
        }
        MediaItem item = new MediaItem();
        // Keep the browse form ("VL...") as the id; the bare playlist id is derivable.
        item.id = browseId.length() > 0 ? browseId
                : (playlistId.startsWith("VL") ? playlistId : "VL" + playlistId);
        item.kind = type;
        item.title = readRunsText(title);
        item.author = readRunsText(renderer.optJSONObject("subtitle"));
        if (item.author.length() == 0 && flex != null && flex.length() > 1
                && flex.optJSONObject(1) != null) {
            JSONObject column = flex.optJSONObject(1)
                    .optJSONObject("musicResponsiveListItemFlexColumnRenderer");
            if (column != null) {
                item.author = readRunsText(column.optJSONObject("text"));
            }
        }
        JSONObject thumbnail = renderer.optJSONObject("thumbnailRenderer");
        if (thumbnail == null) {
            thumbnail = renderer.optJSONObject("thumbnail");
        }
        if (thumbnail != null && thumbnail.optJSONObject("musicThumbnailRenderer") != null) {
            thumbnail = thumbnail.optJSONObject("musicThumbnailRenderer")
                    .optJSONObject("thumbnail");
        }
        item.thumbnailUrl = bestThumb(thumbnail, "");
        return item.title.length() > 0 ? item : null;
    }

    private static MediaItem parseMusicListItem(JSONObject renderer) {
        String videoId = findNestedVideoId(renderer);
        if (videoId == null || videoId.length() < 8) {
            return null;
        }
        MediaItem item = new MediaItem();
        item.id = videoId;
        JSONArray columns = renderer.optJSONArray("flexColumns");
        if (columns != null && columns.length() > 0) {
            JSONObject first = columns.optJSONObject(0);
            if (first != null) {
                JSONObject text = first.optJSONObject("musicResponsiveListItemFlexColumnRenderer");
                if (text != null) {
                    item.title = readRunsText(text.optJSONObject("text"));
                }
            }
            if (columns.length() > 1) {
                JSONObject second = columns.optJSONObject(1);
                if (second != null) {
                    JSONObject text = second
                            .optJSONObject("musicResponsiveListItemFlexColumnRenderer");
                    if (text != null) {
                        String meta = readRunsText(text.optJSONObject("text"));
                        String[] parts = meta.split("•");
                        item.author = parts.length > 0 ? parts[0].trim() : meta;
                        if (parts.length > 1) {
                            item.album = parts[1].trim();
                        }
                        if (parts.length > 0) {
                            String last = parts[parts.length - 1].trim();
                            if (last.matches("^\\d+:\\d{2}(:\\d{2})?$")) {
                                item.durationText = last;
                                item.durationSec = parseDurationSec(last);
                            }
                        }
                    }
                }
            }
        }
        if (item.title.length() == 0) {
            return null;
        }
        JSONArray fixedColumns = renderer.optJSONArray("fixedColumns");
        JSONObject fixed = fixedColumns != null && fixedColumns.length() > 0
                ? fixedColumns.optJSONObject(0) : null;
        if (fixed != null && item.durationText.length() == 0) {
            JSONObject column = fixed.optJSONObject("musicResponsiveListItemFixedColumnRenderer");
            if (column != null) {
                item.durationText = readRunsText(column.optJSONObject("text"));
                item.durationSec = parseDurationSec(item.durationText);
            }
        }
        JSONObject thumbnail = renderer.optJSONObject("thumbnail");
        if (thumbnail != null && thumbnail.optJSONObject("musicThumbnailRenderer") != null) {
            item.thumbnailUrl = bestThumb(thumbnail.optJSONObject("musicThumbnailRenderer")
                    .optJSONObject("thumbnail"), videoId);
        } else {
            item.thumbnailUrl = "https://i.ytimg.com/vi/" + videoId + "/hqdefault.jpg";
        }
        return item;
    }

    private static MediaItem parseMusicTwoRow(JSONObject renderer) {
        String videoId = findNestedVideoId(renderer);
        if (videoId == null || videoId.length() < 8) {
            return null;
        }
        MediaItem item = new MediaItem();
        item.id = videoId;
        item.title = readRunsText(renderer.optJSONObject("title"));
        item.author = readRunsText(renderer.optJSONObject("subtitle"));
        if (item.title.length() == 0) {
            return null;
        }
        item.thumbnailUrl = "https://i.ytimg.com/vi/" + videoId + "/hqdefault.jpg";
        return item;
    }

    private static String findNestedVideoId(JSONObject object) {
        if (object == null) {
            return null;
        }
        JSONObject playlistItem = object.optJSONObject("playlistItemData");
        if (playlistItem != null && playlistItem.optString("videoId", "").length() >= 8) {
            return playlistItem.optString("videoId");
        }
        JSONObject navigation = object.optJSONObject("navigationEndpoint");
        if (navigation != null && navigation.optJSONObject("watchEndpoint") != null) {
            String videoId = navigation.optJSONObject("watchEndpoint").optString("videoId", "");
            if (videoId.length() >= 8) {
                return videoId;
            }
        }
        Matcher matcher = Pattern.compile("\"videoId\"\\s*:\\s*\"([A-Za-z0-9_-]{11})\"")
                .matcher(object.toString());
        return matcher.find() ? matcher.group(1) : null;
    }

    private static JSONObject findMusicShelf(Object node, String renderer, int depth) {
        if (node == null || depth > 16) {
            return null;
        }
        if (node instanceof JSONObject) {
            JSONObject object = (JSONObject) node;
            JSONObject shelf = object.optJSONObject(renderer);
            if (shelf != null) {
                return shelf;
            }
            JSONArray names = object.names();
            if (names != null) {
                for (int i = 0; i < names.length(); i++) {
                    String key = names.optString(i, "");
                    if ("musicCarouselShelfRenderer".equals(key)
                            || "header".equals(key) || "menu".equals(key)) {
                        continue;
                    }
                    shelf = findMusicShelf(object.opt(key), renderer, depth + 1);
                    if (shelf != null) {
                        return shelf;
                    }
                }
            }
        } else if (node instanceof JSONArray) {
            JSONArray array = (JSONArray) node;
            for (int i = 0; i < array.length(); i++) {
                JSONObject shelf = findMusicShelf(array.opt(i), renderer, depth + 1);
                if (shelf != null) {
                    return shelf;
                }
            }
        }
        return null;
    }

    private static String readRunsText(JSONObject textObject) {
        if (textObject == null) {
            return "";
        }
        if (textObject.has("simpleText")) {
            return textObject.optString("simpleText", "");
        }
        JSONArray runs = textObject.optJSONArray("runs");
        if (runs == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < runs.length(); i++) {
            JSONObject run = runs.optJSONObject(i);
            if (run != null) {
                builder.append(run.optString("text", ""));
            }
        }
        return builder.toString().trim();
    }

    public static String normalizeThumbUrl(String rawUrl, String fallbackVideoId) {
        if (rawUrl != null) {
            String url = rawUrl.trim();
            if (url.startsWith("//")) {
                url = "https:" + url;
            } else if (url.regionMatches(true, 0, "http://", 0, 7)) {
                url = "https://" + url.substring(7);
            }
            if (url.regionMatches(true, 0, "https://", 0, 8)) {
                return "https://" + url.substring(8);
            }
        }
        String cleanId = fallbackVideoId == null ? "" : fallbackVideoId.trim();
        return cleanId.length() > 0
                ? "https://i.ytimg.com/vi/" + cleanId + "/hqdefault.jpg" : "";
    }

    private static String bestThumb(JSONObject thumbObject, String fallbackVideoId) {
        if (thumbObject != null) {
            JSONArray thumbnails = thumbObject.optJSONArray("thumbnails");
            if (thumbnails != null && thumbnails.length() > 0) {
                JSONObject best = thumbnails.optJSONObject(thumbnails.length() - 1);
                if (best != null) {
                    String url = normalizeThumbUrl(best.optString("url", ""), "");
                    if (url.length() > 0) {
                        return url;
                    }
                }
            }
        }
        return normalizeThumbUrl("", fallbackVideoId);
    }

    public static long parseDurationSec(String text) {
        if (text == null) {
            return 0L;
        }
        String trimmed = text.trim();
        if (trimmed.length() == 0 || trimmed.indexOf('-') >= 0) {
            return 0L;
        }
        String[] parts = trimmed.split(":");
        try {
            if (parts.length == 3) {
                long hours = Long.parseLong(parts[0].trim());
                long minutes = Long.parseLong(parts[1].trim());
                long seconds = Long.parseLong(parts[2].trim());
                if (hours < 0L || minutes < 0L || seconds < 0L) {
                    return 0L;
                }
                return hours * 3600L + minutes * 60L + seconds;
            }
            if (parts.length == 2) {
                long minutes = Long.parseLong(parts[0].trim());
                long seconds = Long.parseLong(parts[1].trim());
                if (minutes < 0L || seconds < 0L) {
                    return 0L;
                }
                return minutes * 60L + seconds;
            }
        } catch (Exception ignored) {
        }
        return 0L;
    }

    private static String shortMessage(Throwable error) {
        String message = error == null ? "" : error.getMessage();
        if (message == null) {
            return error == null ? "" : error.getClass().getSimpleName();
        }
        int newline = message.indexOf('\n');
        if (newline > 0) {
            message = message.substring(0, newline);
        }
        return message.length() > 90 ? message.substring(0, 90) : message;
    }

    /* --------------------------------------------------------------- helpers */

    private static final class StreamCandidate {
        String url = "";
        String mime = "";
        int bitrate;
        int itag;
        boolean hls;
        boolean muxed;
        boolean defaultAudio = true;
    }

    /** Sorts tracks by author then title; used by offline and playlist views. */
    public static void sortAlphabetically(List<MediaItem> items) {
        if (items == null || items.size() < 2) {
            return;
        }
        Collections.sort(items, new Comparator<MediaItem>() {
            @Override
            public int compare(MediaItem left, MediaItem right) {
                if (left == right) {
                    return 0;
                }
                if (left == null) {
                    return -1;
                }
                if (right == null) {
                    return 1;
                }
                String a = left.author == null ? "" : left.author;
                String b = right.author == null ? "" : right.author;
                int order = a.compareToIgnoreCase(b);
                if (order == 0) {
                    String tA = left.title == null ? "" : left.title;
                    String tB = right.title == null ? "" : right.title;
                    order = tA.compareToIgnoreCase(tB);
                }
                return order;
            }
        });
    }
}
