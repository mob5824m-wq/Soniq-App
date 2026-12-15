package com.soniq.app.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.widget.RemoteViews;

import com.soniq.app.MainActivity;
import com.soniq.app.R;
import com.soniq.base.model.MediaItem;
import com.soniq.base.playback.PlaybackService;
import com.soniq.base.playback.PlaybackSession;

import java.util.List;

/**
 * Full 4x1 YT Music-themed now-playing widget with artwork, track metadata,
 * and Previous / Play-Pause / Next transport controls.
 */
public class YTMusicWidgetProvider extends AppWidgetProvider {

    static final int MAX_WIDGET_ART_PX = 256;

    static final class Snapshot {
        final MediaItem item;
        final boolean playing;
        final Bitmap artwork;

        Snapshot(MediaItem item, boolean playing, Bitmap artwork) {
            this.item = item;
            this.playing = playing;
            this.artwork = artwork;
        }
    }

    private static volatile Snapshot latest;

    public static void publishState(Context context, MediaItem item, boolean playing, Bitmap artwork) {
        MediaItem copy = item == null ? null : item.copy();
        Bitmap scaled = scaleForWidget(artwork);
        latest = new Snapshot(copy, playing, scaled);
        if (context != null) {
            updateAll(context);
        }
    }

    public static void updateAll(Context context) {
        if (context == null) {
            return;
        }
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        if (manager == null) {
            return;
        }
        ComponentName component = new ComponentName(context, YTMusicWidgetProvider.class);
        int[] ids = manager.getAppWidgetIds(component);
        if (ids == null || ids.length == 0) {
            return;
        }
        Snapshot snapshot = resolveSnapshot(context);
        for (int id : ids) {
            try {
                manager.updateAppWidget(id, buildViews(context, snapshot));
            } catch (RuntimeException ignored) {
                // Guard against launcher IPC limits or transient binder errors.
            }
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        if (context == null || manager == null || appWidgetIds == null) {
            return;
        }
        Snapshot snapshot = resolveSnapshot(context);
        for (int id : appWidgetIds) {
            try {
                manager.updateAppWidget(id, buildViews(context, snapshot));
            } catch (RuntimeException ignored) {
            }
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager,
                                          int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions);
        if (context == null || manager == null) {
            return;
        }
        try {
            manager.updateAppWidget(appWidgetId, buildViews(context, resolveSnapshot(context)));
        } catch (RuntimeException ignored) {
        }
    }

    static Snapshot resolveSnapshot(Context context) {
        Snapshot current = latest;
        if (current != null) {
            return current;
        }
        if (context == null) {
            return null;
        }
        try {
            PlaybackSession session = new PlaybackSession(context);
            List<MediaItem> queue = session.queue();
            if (queue.isEmpty()) {
                return null;
            }
            int idx = Math.max(0, Math.min(session.index(), queue.size() - 1));
            return new Snapshot(queue.get(idx), false, null);
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    static RemoteViews buildViews(Context context, Snapshot snapshot) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.app_widget_now_playing);
        boolean playing = snapshot != null && snapshot.playing;
        MediaItem item = snapshot == null ? null : snapshot.item;

        if (item == null) {
            views.setTextViewText(R.id.widget_title,
                    context.getString(R.string.widget_idle_title));
            views.setTextViewText(R.id.widget_subtitle,
                    context.getString(R.string.widget_idle_subtitle));
            views.setImageViewResource(R.id.widget_art, R.drawable.ic_widget_music_note);
            views.setContentDescription(R.id.widget_root,
                    context.getString(R.string.widget_open_player));
        } else {
            String title = item.title != null && !item.title.isEmpty()
                    ? item.title : context.getString(R.string.app_name);
            String subtitle = item.author != null && !item.author.isEmpty()
                    ? item.author : context.getString(R.string.widget_idle_subtitle);
            views.setTextViewText(R.id.widget_title, title);
            views.setTextViewText(R.id.widget_subtitle, subtitle);
            if (snapshot.artwork != null && !snapshot.artwork.isRecycled()) {
                views.setImageViewBitmap(R.id.widget_art, snapshot.artwork);
            } else {
                views.setImageViewResource(R.id.widget_art, R.drawable.ic_widget_music_note);
            }
            views.setContentDescription(R.id.widget_root, title + ", " + subtitle);
        }

        views.setImageViewResource(R.id.widget_toggle,
                playing ? R.drawable.ic_widget_pause : R.drawable.ic_widget_play);
        views.setContentDescription(R.id.widget_prev,
                context.getString(R.string.widget_action_previous));
        views.setContentDescription(R.id.widget_toggle,
                context.getString(playing ? R.string.widget_action_pause : R.string.widget_action_play));
        views.setContentDescription(R.id.widget_next,
                context.getString(R.string.widget_action_next));

        views.setOnClickPendingIntent(R.id.widget_root, openPlayerIntent(context));
        views.setOnClickPendingIntent(R.id.widget_prev,
                serviceIntent(context, PlaybackService.ACTION_PREVIOUS));
        views.setOnClickPendingIntent(R.id.widget_toggle,
                serviceIntent(context, PlaybackService.ACTION_TOGGLE));
        views.setOnClickPendingIntent(R.id.widget_next,
                serviceIntent(context, PlaybackService.ACTION_NEXT));
        return views;
    }

    static PendingIntent openPlayerIntent(Context context) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.setAction(MainActivity.ACTION_OPEN_PLAYER);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(context, 1001, intent, pendingFlags());
    }

    static PendingIntent serviceIntent(Context context, String action) {
        Intent intent = new Intent(context, PlaybackService.class);
        intent.setAction(action);
        int requestCode = action.hashCode();
        if (Build.VERSION.SDK_INT >= 26) {
            return PendingIntent.getForegroundService(context, requestCode, intent, pendingFlags());
        }
        return PendingIntent.getService(context, requestCode, intent, pendingFlags());
    }

    static int pendingFlags() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return flags;
    }

    static Bitmap scaleForWidget(Bitmap source) {
        if (source == null || source.isRecycled()) {
            return null;
        }
        int width = source.getWidth();
        int height = source.getHeight();
        if (width <= 0 || height <= 0) {
            return null;
        }
        if (width <= MAX_WIDGET_ART_PX && height <= MAX_WIDGET_ART_PX) {
            return source;
        }
        float scale = Math.min((float) MAX_WIDGET_ART_PX / width,
                (float) MAX_WIDGET_ART_PX / height);
        int targetW = Math.max(1, Math.round(width * scale));
        int targetH = Math.max(1, Math.round(height * scale));
        try {
            return Bitmap.createScaledBitmap(source, targetW, targetH, true);
        } catch (RuntimeException | OutOfMemoryError ignored) {
            return null;
        }
    }
}
