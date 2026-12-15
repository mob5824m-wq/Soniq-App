package com.soniq.app.auto;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.media.session.MediaSession;
import android.os.IBinder;

import com.soniq.base.SoniqApp;
import com.soniq.base.model.MediaItem;
import com.soniq.base.playback.PlaybackService;
import com.soniq.base.playback.SoniqMediaBrowserService;
import com.soniq.base.provider.MusicProvider;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Android Auto / Automotive media browser service exposing the local library
 * alongside YouTube Music Quick picks and Apple Podcasts Top podcasts.
 */
public final class AppMediaBrowserService extends SoniqMediaBrowserService {

    public static final String NODE_QUICK_PICKS = "quick_picks";
    public static final String NODE_TOP_PODCASTS = "top_podcasts";

    private boolean serviceBound;

    private final ServiceConnection playbackConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            if (getSessionToken() == null) {
                MediaSession.Token token = PlaybackService.sessionToken();
                if (token != null) {
                    try {
                        setSessionToken(token);
                    } catch (IllegalStateException ignored) {
                        // Session token was already attached concurrently.
                    }
                }
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        if (PlaybackService.sessionToken() == null && getSessionToken() == null) {
            Intent intent = new Intent(this, PlaybackService.class);
            try {
                serviceBound = bindService(intent, playbackConnection, Context.BIND_AUTO_CREATE);
            } catch (RuntimeException ignored) {
                serviceBound = false;
            }
        }
    }

    @Override
    public void onDestroy() {
        if (serviceBound) {
            try {
                unbindService(playbackConnection);
            } catch (RuntimeException ignored) {
            }
            serviceBound = false;
        }
        super.onDestroy();
    }

    @Override
    protected List<MediaItem> providerChildren() {
        List<MediaItem> children = new ArrayList<>(2);

        MediaItem quickPicks = new MediaItem();
        quickPicks.id = PROVIDER_PREFIX + NODE_QUICK_PICKS;
        quickPicks.kind = MediaItem.KIND_PLAYLIST;
        quickPicks.title = "Quick picks";
        quickPicks.author = "Recommended from YouTube Music";
        children.add(quickPicks);

        MediaItem topPodcasts = new MediaItem();
        topPodcasts.id = PROVIDER_PREFIX + NODE_TOP_PODCASTS;
        topPodcasts.kind = MediaItem.KIND_PLAYLIST;
        topPodcasts.title = "Top podcasts";
        topPodcasts.author = "Featured shows from Apple Podcasts";
        children.add(topPodcasts);

        return children;
    }

    @Override
    protected List<MediaItem> browseProviderNode(String id) {
        if (id == null) {
            return Collections.emptyList();
        }
        try {
            MusicProvider provider = SoniqApp.providerOf(this);
            if (NODE_QUICK_PICKS.equals(id)) {
                List<MediaItem> picks = provider.quickPicks();
                return picks != null ? picks : Collections.<MediaItem>emptyList();
            }
            if (NODE_TOP_PODCASTS.equals(id)) {
                List<MediaItem> shows = provider.podcasts();
                return shows != null ? shows : Collections.<MediaItem>emptyList();
            }
        } catch (IOException | RuntimeException ignored) {
            return Collections.emptyList();
        }
        return Collections.emptyList();
    }

    @Override
    public List<MediaItem> queueFor(String mediaId) {
        if ((PROVIDER_PREFIX + NODE_QUICK_PICKS).equals(mediaId)) {
            return browseProviderNode(NODE_QUICK_PICKS);
        }
        return super.queueFor(mediaId);
    }
}
