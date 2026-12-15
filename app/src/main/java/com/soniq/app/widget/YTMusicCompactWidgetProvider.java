package com.soniq.app.widget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.widget.RemoteViews;

import com.soniq.app.R;
import com.soniq.base.model.MediaItem;
import com.soniq.base.playback.PlaybackService;

/**
 * Compact 2x1 YT Music-themed now-playing widget with artwork, title,
 * Play/Pause pill, and Next control.
 */
public class YTMusicCompactWidgetProvider extends AppWidgetProvider {

    private static volatile YTMusicWidgetProvider.Snapshot latest;

    public static void publishState(Context context, MediaItem item, boolean playing, Bitmap artwork) {
        MediaItem copy = item == null ? null : item.copy();
        Bitmap scaled = YTMusicWidgetProvider.scaleForWidget(artwork);
        latest = new YTMusicWidgetProvider.Snapshot(copy, playing, scaled);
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
        ComponentName component = new ComponentName(context, YTMusicCompactWidgetProvider.class);
        int[] ids = manager.getAppWidgetIds(component);
        if (ids == null || ids.length == 0) {
            return;
        }
        YTMusicWidgetProvider.Snapshot snapshot = resolveSnapshot(context);
        for (int id : ids) {
            try {
                manager.updateAppWidget(id, buildViews(context, snapshot));
            } catch (RuntimeException ignored) {
            }
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        if (context == null || manager == null || appWidgetIds == null) {
            return;
        }
        YTMusicWidgetProvider.Snapshot snapshot = resolveSnapshot(context);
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

    private static YTMusicWidgetProvider.Snapshot resolveSnapshot(Context context) {
        YTMusicWidgetProvider.Snapshot current = latest;
        if (current != null) {
            return current;
        }
        return YTMusicWidgetProvider.resolveSnapshot(context);
    }

    private static RemoteViews buildViews(Context context, YTMusicWidgetProvider.Snapshot snapshot) {
        RemoteViews views = new RemoteViews(
                context.getPackageName(), R.layout.app_widget_now_playing_compact);
        boolean playing = snapshot != null && snapshot.playing;
        MediaItem item = snapshot == null ? null : snapshot.item;

        if (item == null) {
            views.setTextViewText(R.id.widget_compact_title,
                    context.getString(R.string.widget_idle_title));
            views.setTextViewText(R.id.widget_compact_subtitle,
                    context.getString(R.string.widget_idle_subtitle));
            views.setImageViewResource(R.id.widget_compact_art, R.drawable.ic_widget_music_note);
            views.setContentDescription(R.id.widget_compact_root,
                    context.getString(R.string.widget_open_player));
        } else {
            String title = item.title != null && !item.title.isEmpty()
                    ? item.title : context.getString(R.string.app_name);
            String subtitle = item.author != null && !item.author.isEmpty()
                    ? item.author : context.getString(R.string.widget_idle_subtitle);
            views.setTextViewText(R.id.widget_compact_title, title);
            views.setTextViewText(R.id.widget_compact_subtitle, subtitle);
            if (snapshot.artwork != null && !snapshot.artwork.isRecycled()) {
                views.setImageViewBitmap(R.id.widget_compact_art, snapshot.artwork);
            } else {
                views.setImageViewResource(R.id.widget_compact_art, R.drawable.ic_widget_music_note);
            }
            views.setContentDescription(R.id.widget_compact_root, title + ", " + subtitle);
        }

        views.setImageViewResource(R.id.widget_compact_toggle,
                playing ? R.drawable.ic_widget_pause : R.drawable.ic_widget_play);
        views.setContentDescription(R.id.widget_compact_toggle,
                context.getString(playing ? R.string.widget_action_pause : R.string.widget_action_play));
        views.setContentDescription(R.id.widget_compact_next,
                context.getString(R.string.widget_action_next));

        views.setOnClickPendingIntent(R.id.widget_compact_root,
                YTMusicWidgetProvider.openPlayerIntent(context));
        views.setOnClickPendingIntent(R.id.widget_compact_toggle,
                YTMusicWidgetProvider.serviceIntent(context, PlaybackService.ACTION_TOGGLE));
        views.setOnClickPendingIntent(R.id.widget_compact_next,
                YTMusicWidgetProvider.serviceIntent(context, PlaybackService.ACTION_NEXT));
        return views;
    }
}
