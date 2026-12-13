package dev.bennett.codexmeter;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.util.SizeF;
import android.widget.RemoteViews;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** ChatGPT shortcuts plus a read-only glance at the existing Codex snapshot. */
public final class GptHomeWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        if (ids != null) for (int id : ids) update(context, manager, id, manager.getAppWidgetOptions(id));
    }

    @Override public void onAppWidgetOptionsChanged(
            Context context, AppWidgetManager manager, int id, Bundle options) {
        update(context, manager, id, options);
    }

    static void updateAll(Context c, AppWidgetManager manager) {
        if (manager == null) return;
        for (int id : manager.getAppWidgetIds(new ComponentName(c, GptHomeWidget.class))) {
            try {
                update(c, manager, id, manager.getAppWidgetOptions(id));
            } catch (RuntimeException error) {
                Log.w("GptHomeWidget", "Could not update widget " + id, error);
            }
        }
    }

    @SuppressWarnings("deprecation")
    private static void update(Context c, AppWidgetManager manager, int id, Bundle options) {
        Bundle b = options == null ? Bundle.EMPTY : options;
        int w = b.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250);
        // Pre-Android 12 launchers report the portrait height as MAX_HEIGHT.
        int h = b.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 175);
        RemoteViews current = render(c, id, layoutForSize(w, h));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ArrayList<SizeF> hostSizes =
                    b.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
            if (hostSizes != null && !hostSizes.isEmpty() && hostSizes.size() <= 16) {
                Map<SizeF, RemoteViews> variants = new LinkedHashMap<>();
                for (SizeF size : hostSizes) {
                    if (size != null) variants.put(size,
                            render(c, id, layoutForSize(size.getWidth(), size.getHeight())));
                }
                if (!variants.isEmpty()) current = new RemoteViews(variants);
            }
        }
        manager.updateAppWidget(id, current);
    }

    // Breakpoints are minimum usable content widths/heights, not device or grid names.
    static int layoutForSize(float w, float h) {
        if (w < 116) {
            if (h >= 270) return R.layout.gpt_home_rail;
            return h >= 135 ? R.layout.gpt_home_stack : R.layout.gpt_home_badge;
        }
        if (h < 143) {
            if (w >= 319) return R.layout.gpt_home_strip;
            return w >= 220 ? R.layout.gpt_home_strip_medium : R.layout.gpt_home_pair;
        }
        if (w < 220) return R.layout.gpt_home_board_compact;
        return h >= 244 ? R.layout.gpt_home_panel : R.layout.gpt_home_board;
    }

    private static RemoteViews render(Context c, int id, int layout) {
        RemoteViews v = new RemoteViews(c.getPackageName(), layout);
        bind(c, v, id, R.id.gpt_home_open, "open");
        bind(c, v, id, android.R.id.background, "open");
        boolean strip = layout == R.layout.gpt_home_strip || layout == R.layout.gpt_home_rail;
        boolean board = layout == R.layout.gpt_home_board || layout == R.layout.gpt_home_panel;
        boolean medium = layout == R.layout.gpt_home_strip_medium;
        boolean compact = layout == R.layout.gpt_home_board_compact;
        if (strip || board || medium || compact) {
            bind(c, v, id, R.id.gpt_home_camera, "camera");
            bind(c, v, id, R.id.gpt_home_photo, "photo");
        }
        if (strip || board || medium) bind(c, v, id, R.id.gpt_home_file, "file");
        if (layout == R.layout.gpt_home_pair || layout == R.layout.gpt_home_stack) {
            bind(c, v, id, R.id.gpt_home_camera, "camera");
        }
        if (layout == R.layout.gpt_home_panel) bind(c, v, id, R.id.gpt_home_web, "web");
        if (layout == R.layout.gpt_home_strip) bindFiveHour(c, v, id);
        return v;
    }

    private static void bindFiveHour(Context c, RemoteViews v, int id) {
        UsageSnapshot snapshot = SecureTokenStore.isSignedIn(c, UsageProvider.CODEX)
                ? AppPreferences.loadSnapshot(c) : null;
        long now = System.currentTimeMillis();
        UsageWindow window = snapshot == null ? null
                : UsageSnapshot.currentWindow(snapshot.fiveHour, snapshot.fetchedAtMillis, now);
        int percent = window == null ? 0 : window.remainingPercent();
        String value = window == null ? c.getString(R.string.meter_home_dash)
                : NumberFormat.getPercentInstance().format(percent / 100.0);
        v.setTextViewText(R.id.gpt_home_five_value, value);
        v.setProgressBar(R.id.gpt_home_five_progress, 100, percent, false);
        v.setContentDescription(R.id.gpt_home_five,
                c.getString(R.string.meter_home_five) + ", " + value);
        Intent open = new Intent(c, MainActivity.class)
                .putExtra(MainActivity.EXTRA_PROVIDER, UsageProvider.CODEX.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        v.setOnClickPendingIntent(R.id.gpt_home_five, PendingIntent.getActivity(c, id, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    }

    private static void bind(Context c, RemoteViews v, int id, int view, String action) {
        Intent intent = new Intent(c, GptWidgetActionActivity.class)
                .setAction("dev.bennett.codexmeter.gptwidget." + action);
        v.setOnClickPendingIntent(view, PendingIntent.getActivity(c, id, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    }
}
