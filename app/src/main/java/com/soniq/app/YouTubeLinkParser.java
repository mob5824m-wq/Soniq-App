package com.soniq.app;

import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Pure-Java parser for YouTube and YouTube Music share/deep links.
 * Kept free of Android framework imports so it runs directly in JVM unit tests.
 */
public final class YouTubeLinkParser {

    public enum Kind {
        TRACK,
        ALBUM,
        ARTIST,
        PLAYLIST,
        INVALID
    }

    public static final class ParsedLink {
        public final Kind kind;
        public final String id;
        public final String playlistId;
        public final String errorMessage;

        private ParsedLink(Kind kind, String id, String playlistId, String errorMessage) {
            this.kind = kind;
            this.id = id == null ? "" : id;
            this.playlistId = playlistId == null ? "" : playlistId;
            this.errorMessage = errorMessage == null ? "" : errorMessage;
        }

        public boolean isValid() {
            return kind != Kind.INVALID;
        }

        public static ParsedLink track(String videoId, String playlistId) {
            return new ParsedLink(Kind.TRACK, videoId, playlistId, "");
        }

        public static ParsedLink album(String browseId) {
            return new ParsedLink(Kind.ALBUM, browseId, "", "");
        }

        public static ParsedLink artist(String browseId) {
            return new ParsedLink(Kind.ARTIST, browseId, "", "");
        }

        public static ParsedLink playlist(String id, String playlistId) {
            return new ParsedLink(Kind.PLAYLIST, id, playlistId, "");
        }

        public static ParsedLink invalid(String errorMessage) {
            return new ParsedLink(Kind.INVALID, "", "", errorMessage);
        }
    }

    private static final Pattern SAFE_ID = Pattern.compile("^[A-Za-z0-9_-]+$");

    private YouTubeLinkParser() {
    }

    public static ParsedLink parse(String uriString) {
        if (uriString == null || uriString.trim().isEmpty()) {
            return ParsedLink.invalid("That link is empty.");
        }
        final URI uri;
        try {
            uri = new URI(uriString.trim());
        } catch (URISyntaxException error) {
            return ParsedLink.invalid("That link is malformed.");
        }

        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.US);
        if (!"https".equals(scheme) && !"http".equals(scheme)) {
            return ParsedLink.invalid("Unsupported link scheme.");
        }

        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.US);
        if (!isYouTubeHost(host)) {
            return ParsedLink.invalid("That link is not a YouTube or YouTube Music URL.");
        }

        List<String> segments = pathSegments(uri.getRawPath());
        Map<String, String> query = parseQuery(uri.getRawQuery());
        String listParam = query.get("list");
        String validList = isValidPlaylistId(listParam) ? listParam : "";

        if ("youtu.be".equals(host)) {
            String segment = segments.isEmpty() ? "" : segments.get(0);
            if ("playlist".equalsIgnoreCase(segment)) {
                if (!validList.isEmpty()) {
                    return ParsedLink.playlist(validList, validList);
                }
                return ParsedLink.invalid("That youtu.be playlist link does not contain a playlist id.");
            }
            if (!isReservedYouTubeSegment(segment) && isValidVideoId(segment)) {
                return ParsedLink.track(segment, validList);
            }
            return ParsedLink.invalid("That youtu.be link does not contain a valid video id.");
        }

        String route = segments.isEmpty() ? "" : segments.get(0).toLowerCase(Locale.US);
        String target = segments.size() > 1 ? segments.get(1) : "";
        String videoParam = query.get("v");

        if ("playlist".equals(route)) {
            if (isValidVideoId(videoParam)) {
                return ParsedLink.track(videoParam, validList);
            }
            if (!validList.isEmpty()) {
                return ParsedLink.playlist(validList, validList);
            }
            return ParsedLink.invalid("That playlist link does not contain a playlist id.");
        }

        if ("watch".equals(route)) {
            if (isValidVideoId(videoParam)) {
                return ParsedLink.track(videoParam, validList);
            }
            if (!validList.isEmpty()) {
                return ParsedLink.playlist(validList, validList);
            }
            return ParsedLink.invalid("That link does not contain a video or playlist id.");
        }

        if ("shorts".equals(route) || "live".equals(route)) {
            if (isValidVideoId(target)) {
                return ParsedLink.track(target, validList);
            }
            if (isValidVideoId(videoParam)) {
                return ParsedLink.track(videoParam, validList);
            }
            return ParsedLink.invalid("That link does not contain a valid video id.");
        }

        if ("browse".equals(route)) {
            if (isValidAlbumId(target)) {
                return ParsedLink.album(target);
            }
            if (isValidChannelId(target)) {
                return ParsedLink.artist(target);
            }
            if (isValidBrowsePlaylistId(target)) {
                return ParsedLink.playlist(target, target.substring(2));
            }
            return ParsedLink.invalid("That browse link is not a supported album, artist, or playlist.");
        }

        if ("channel".equals(route)) {
            if (isValidChannelId(target)) {
                return ParsedLink.artist(target);
            }
            return ParsedLink.invalid("That channel link does not contain a valid artist id.");
        }

        if (isValidVideoId(videoParam)) {
            return ParsedLink.track(videoParam, validList);
        }
        if (!validList.isEmpty()) {
            return ParsedLink.playlist(validList, validList);
        }
        return ParsedLink.invalid("That link does not contain a video, album, artist, or playlist id.");
    }

    private static boolean isYouTubeHost(String host) {
        return "youtu.be".equals(host)
                || "music.youtube.com".equals(host)
                || "www.youtube.com".equals(host)
                || "m.youtube.com".equals(host)
                || "youtube.com".equals(host);
    }

    private static List<String> pathSegments(String rawPath) {
        List<String> out = new ArrayList<>();
        if (rawPath == null || rawPath.isEmpty()) {
            return out;
        }
        String[] parts = rawPath.split("/");
        for (String part : parts) {
            if (part == null || part.isEmpty()) {
                continue;
            }
            out.add(decodeComponent(part));
        }
        return out;
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> out = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) {
            return out;
        }
        String[] pairs = rawQuery.split("&");
        for (String pair : pairs) {
            if (pair == null || pair.isEmpty()) {
                continue;
            }
            int eq = pair.indexOf('=');
            String key = eq < 0 ? pair : pair.substring(0, eq);
            String value = eq < 0 ? "" : pair.substring(eq + 1);
            out.put(decodeComponent(key), decodeComponent(value));
        }
        return out;
    }

    private static String decodeComponent(String raw) {
        try {
            return URLDecoder.decode(raw, "UTF-8");
        } catch (UnsupportedEncodingException | IllegalArgumentException ignored) {
            return raw;
        }
    }

    private static boolean isReservedYouTubeSegment(String segment) {
        if (segment == null || segment.isEmpty()) {
            return false;
        }
        String lower = segment.toLowerCase(Locale.US);
        return "playlist".equals(lower)
                || "watch".equals(lower)
                || "shorts".equals(lower)
                || "live".equals(lower)
                || "browse".equals(lower)
                || "channel".equals(lower)
                || "results".equals(lower)
                || "explore".equals(lower)
                || "library".equals(lower);
    }

    private static boolean isValidVideoId(String id) {
        return id != null && id.length() >= 8 && SAFE_ID.matcher(id).matches();
    }

    private static boolean isValidPlaylistId(String id) {
        return id != null && id.length() > 2 && SAFE_ID.matcher(id).matches();
    }

    private static boolean isValidChannelId(String id) {
        return id != null && id.startsWith("UC") && id.length() > 4 && SAFE_ID.matcher(id).matches();
    }

    private static boolean isValidAlbumId(String id) {
        return id != null && id.startsWith("MPRE") && id.length() > 4 && SAFE_ID.matcher(id).matches();
    }

    private static boolean isValidBrowsePlaylistId(String id) {
        return id != null && id.startsWith("VL") && id.length() > 4 && SAFE_ID.matcher(id).matches();
    }
}
