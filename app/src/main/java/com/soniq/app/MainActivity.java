package com.soniq.app;

import android.content.Intent;
import android.net.Uri;

import com.soniq.app.source.YouTubeMusicProvider;
import com.soniq.base.data.NetworkPolicy;
import com.soniq.base.model.MediaItem;
import com.soniq.base.playback.NetworkStatus;
import com.soniq.base.playback.PlaybackSession;
import com.soniq.base.ui.MusicActivity;

/**
 * Launcher activity for Soniq Music: handles YouTube / YouTube Music deep links,
 * widget tap player navigation, and upfront Wi-Fi-only download gating.
 */
public final class MainActivity extends MusicActivity {

    public static final String ACTION_OPEN_PLAYER = "com.soniq.app.action.OPEN_PLAYER";

    @Override
    protected void onHandleViewIntent(Uri data) {
        YouTubeLinkParser.ParsedLink parsed =
                YouTubeLinkParser.parse(data == null ? null : data.toString());
        if (!parsed.isValid()) {
            showToast(parsed.errorMessage);
            return;
        }
        new PlaybackSession(this).clearResumePoint();
        switch (parsed.kind) {
            case TRACK:
                playSingle(YouTubeMusicProvider.trackForVideoId(parsed.id));
                break;
            case PLAYLIST:
                openCollection(YouTubeMusicProvider.playlistForId(parsed.id));
                break;
            case ALBUM:
                openCollection(YouTubeMusicProvider.albumForId(parsed.id));
                break;
            case ARTIST:
                openArtist(YouTubeMusicProvider.artistForId(parsed.id));
                break;
            default:
                showToast("That link could not be opened.");
                break;
        }
    }

    @Override
    protected void onHandleActionIntent(Intent intent) {
        if (intent == null || !ACTION_OPEN_PLAYER.equals(intent.getAction())) {
            return;
        }
        if (service() != null && service().current() != null) {
            openPlayer();
        } else if (service() == null || new PlaybackSession(this).hasQueue()) {
            restoreSession();
        }
    }

    @Override
    public void download(MediaItem item) {
        if (item == null || !isAlive()) {
            return;
        }
        if (settings().wifiOnly()) {
            NetworkPolicy policy = new NetworkPolicy(true);
            int networkType = NetworkStatus.currentType(this);
            if (!policy.allowsDownload(networkType)) {
                showToast(policy.blockedReason(networkType, true));
                return;
            }
        }
        super.download(item);
    }
}
