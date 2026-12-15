package com.soniq.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.os.Build;
import android.util.Log;

import com.soniq.app.source.YouTubeMusicProvider;
import com.soniq.app.widget.YTMusicCompactWidgetProvider;
import com.soniq.app.widget.YTMusicWidgetProvider;
import com.soniq.base.SoniqApp;
import com.soniq.base.data.Settings;
import com.soniq.base.model.MediaItem;
import com.soniq.base.playback.SoniqWidgetProvider;
import com.soniq.base.provider.MusicProvider;
import com.soniq.base.ui.Theme;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Application entry point for Soniq Music: configures crash logging, the YT Music
 * theme palette and typography, branded home-screen widget sync, and the
 * YouTube Music + Apple Podcasts {@link MusicProvider}.
 */
public final class SoniqMusicApp extends SoniqApp {

    private static final String TAG = "SoniqMusicApp";
    /** Written on an uncaught exception to {@code Android/data/<package>/files/last-crash.txt}. */
    public static final String CRASH_FILE = "last-crash.txt";

    @Override
    public void onCreate() {
        installCrashLog();
        Theme.customizePalette(
                0xFF030303,
                0xFF141414,
                0xFF212121,
                0xFF2B2B2B,
                0xFFFF0033,
                0xFF3EA6FF,
                0xFFFFFFFF,
                0xFFAAAAAA,
                0xFF888888
        );
        Theme.customizeTypography(
                Typeface.create("sans-serif-medium", Typeface.BOLD),
                Typeface.create("sans-serif", Typeface.NORMAL)
        );
        new Settings(this).setWidgetEnabled(false);
        SoniqWidgetProvider.setObserver(new SoniqWidgetProvider.Observer() {
            @Override
            public void onWidgetStateChanged(Context context, MediaItem item,
                                             boolean playing, Bitmap artwork) {
                Context appContext = context != null ? context : SoniqMusicApp.this;
                YTMusicWidgetProvider.publishState(appContext, item, playing, artwork);
                YTMusicCompactWidgetProvider.publishState(appContext, item, playing, artwork);
            }
        });
        super.onCreate();
    }

    @Override
    protected MusicProvider createProvider() {
        return new YouTubeMusicProvider(this);
    }

    private void installCrashLog() {
        final Thread.UncaughtExceptionHandler previous =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread thread, Throwable failure) {
                writeCrash(thread, failure);
                if (previous != null) {
                    previous.uncaughtException(thread, failure);
                }
            }
        });
    }

    private void writeCrash(Thread thread, Throwable failure) {
        try {
            Log.e(TAG, "Uncaught exception on " + thread.getName(), failure);
        } catch (Throwable ignored) {
        }
        try {
            File directory = getExternalFilesDir(null);
            if (directory == null) {
                directory = getFilesDir();
            }
            if (directory == null) {
                return;
            }
            File target = new File(directory, CRASH_FILE);
            StringWriter trace = new StringWriter();
            PrintWriter writer = new PrintWriter(trace);
            writer.println(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                    .format(new Date()));
            writer.println("Android " + Build.VERSION.RELEASE
                    + " (API " + Build.VERSION.SDK_INT + "), "
                    + Build.MANUFACTURER + " " + Build.MODEL);
            writer.println("Thread: " + thread.getName());
            writer.println();
            failure.printStackTrace(writer);
            writer.flush();
            FileWriter out = new FileWriter(target, false);
            try {
                out.write(trace.toString());
            } finally {
                out.close();
            }
            Log.e(TAG, "Crash written to " + target.getAbsolutePath());
        } catch (Throwable ignored) {
        }
    }
}
