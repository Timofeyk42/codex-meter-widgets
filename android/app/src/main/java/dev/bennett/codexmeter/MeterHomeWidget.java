package dev.bennett.codexmeter;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.util.Log;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;
import java.text.NumberFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Material home-screen widget. The original widget and the watch keep their own layouts. */
public final class MeterHomeWidget extends AppWidgetProvider {
    private static final int FLAGS =
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
    private static final long OLD_SNAPSHOT_MS = TimeUnit.HOURS.toMillis(6);

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        update(context, manager, ids);
        RefreshScheduler.schedulePeriodic(context);
        RefreshScheduler.scheduleImmediate(context);
    }

    @Override public void onAppWidgetOptionsChanged(
            Context context, AppWidgetManager manager, int id, Bundle options) {
        update(context, manager, new int[] {id});
    }

    static void updateAll(Context context, AppWidgetManager manager) {
        if (manager == null) return;
        update(context, manager, manager.getAppWidgetIds(
                new ComponentName(context, MeterHomeWidget.class)));
    }

    private static void update(Context context, AppWidgetManager manager, int[] ids) {
        if (ids == null || ids.length == 0) return;
        boolean signedIn = SecureTokenStore.isSignedIn(context, UsageProvider.CODEX);
        UsageSnapshot snapshot = signedIn ? AppPreferences.loadSnapshot(context) : null;
        long now = System.currentTimeMillis();
        for (int id : ids) {
            try {
                RemoteViews views;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Map<SizeF, RemoteViews> sizes = new LinkedHashMap<>();
                    add(sizes, context, id, 44, 44, R.layout.meter_home_badge, signedIn, snapshot, now);
                    add(sizes, context, id, 104, 44, R.layout.meter_home_pair, signedIn, snapshot, now);
                    add(sizes, context, id, 44, 114, R.layout.meter_home_stack, signedIn, snapshot, now);
                    add(sizes, context, id, 50, 278, R.layout.meter_home_rail, signedIn, snapshot, now);
                    add(sizes, context, id, 230, 57, R.layout.meter_home_bar, signedIn, snapshot, now);
                    add(sizes, context, id, 177, 127, R.layout.meter_home_board, signedIn, snapshot, now);
                    add(sizes, context, id, 230, 127, R.layout.meter_home_board, signedIn, snapshot, now);
                    add(sizes, context, id, 236, 206, R.layout.meter_home_panel, signedIn, snapshot, now);
                    views = new RemoteViews(sizes);
                } else {
                    Bundle b = manager.getAppWidgetOptions(id);
                    int width = b.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 177);
                    int height = b.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 127);
                    int layout = width >= 177 && height >= 127 ? R.layout.meter_home_board
                            : width >= 104 ? R.layout.meter_home_pair
                            : height >= 114 ? R.layout.meter_home_stack : R.layout.meter_home_badge;
                    views = render(context, id, layout, signedIn, snapshot, now);
                }
                manager.updateAppWidget(id, views);
            } catch (RuntimeException error) {
                Log.w("MeterHomeWidget", "Could not update widget " + id, error);
            }
        }
    }

    private static void add(Map<SizeF, RemoteViews> sizes, Context context, int id,
            int w, int h, int layout, boolean signedIn, UsageSnapshot snapshot, long now) {
        sizes.put(new SizeF(w, h), render(context, id, layout, signedIn, snapshot, now));
    }

    private static RemoteViews render(Context c, int id, int layout, boolean signedIn,
            UsageSnapshot snapshot, long now) {
        RemoteViews v = new RemoteViews(c.getPackageName(), layout);
        PendingIntent open = activity(c, id, MainActivity.class);
        v.setOnClickPendingIntent(android.R.id.background, open);
        boolean detailed = layout == R.layout.meter_home_board || layout == R.layout.meter_home_panel;
        boolean actions = layout == R.layout.meter_home_bar || layout == R.layout.meter_home_rail;
        if (detailed || actions || layout == R.layout.meter_home_badge) {
            v.setOnClickPendingIntent(R.id.meter_home_open, open);
        }
        if (layout != R.layout.meter_home_badge) {
            String longer = c.getString(snapshot != null && snapshot.longWindowIsMonthly()
                    ? R.string.meter_home_month : R.string.meter_home_week);
            bindLimit(c, v, R.id.meter_home_five, R.id.meter_home_five_value, R.id.meter_home_five_label,
                    R.id.meter_home_five_reset, c.getString(R.string.meter_home_five),
                    snapshot == null ? null : snapshot.fiveHour, snapshot, now, true, detailed, open);
            bindLimit(c, v, R.id.meter_home_long, R.id.meter_home_long_value, R.id.meter_home_long_label,
                    R.id.meter_home_long_reset, longer, snapshot == null ? null : snapshot.longWindow(),
                    snapshot, now, false, detailed, open);
        }
        if (detailed || actions) {
            Intent refresh = new Intent(c, WidgetRefreshReceiver.class)
                    .setAction(AppConstants.ACTION_REFRESH_WIDGET);
            v.setOnClickPendingIntent(R.id.meter_home_refresh, signedIn
                    ? PendingIntent.getBroadcast(c, id, refresh, FLAGS) : open);
            v.setContentDescription(R.id.meter_home_refresh, c.getString(
                    signedIn ? R.string.meter_home_refresh : R.string.meter_home_signed_out));
            v.setOnClickPendingIntent(R.id.meter_home_history, activity(c, id, UsageHistoryActivity.class));
            v.setContentDescription(R.id.meter_home_history, c.getString(R.string.meter_home_history));
        }
        if (detailed) {
            int status = !signedIn ? R.string.meter_home_signed_out
                    : snapshot == null ? R.string.meter_home_empty
                    : now - snapshot.fetchedAtMillis > OLD_SNAPSHOT_MS ? R.string.meter_home_cached : 0;
            v.setViewVisibility(R.id.meter_home_status, status == 0 ? View.GONE : View.VISIBLE);
            if (status != 0) v.setTextViewText(R.id.meter_home_status, c.getString(status));
        }
        if (layout == R.layout.meter_home_panel) {
            long next = snapshot == null ? 0L : snapshot.nextResetMillis(now);
            v.setTextViewText(R.id.meter_home_next_value, time(c, next, now));
            v.setTextViewText(R.id.meter_home_updated_value,
                    time(c, snapshot == null ? 0L : snapshot.fetchedAtMillis, now));
            v.setOnClickPendingIntent(R.id.meter_home_settings, activity(c, id, SettingsActivity.class));
            v.setContentDescription(R.id.meter_home_settings, c.getString(R.string.meter_home_settings));
        }
        return v;
    }

    private static void bindLimit(Context c, RemoteViews v, int tile, int valueId, int labelId,
            int resetId, String label, UsageWindow raw, UsageSnapshot snapshot, long now,
            boolean fiveHour, boolean detailed, PendingIntent open) {
        long fetched = snapshot == null ? 0L : snapshot.fetchedAtMillis;
        UsageWindow window = UsageSnapshot.currentWindow(raw, fetched, now);
        String value = window == null ? c.getString(R.string.meter_home_dash)
                : NumberFormat.getPercentInstance().format(window.remainingPercent() / 100.0);
        v.setTextViewText(valueId, value);
        v.setTextViewText(labelId, label);
        String reset = window == null ? c.getString(R.string.meter_home_dash)
                : fiveHour && window.remainingPercent() == 100
                    ? c.getString(R.string.meter_home_full_window)
                    : time(c, window.effectiveResetAtMillis(fetched), now);
        if (detailed) v.setTextViewText(resetId, reset);
        v.setContentDescription(tile, label + ", " + value + (detailed ? ", " + reset : ""));
        v.setOnClickPendingIntent(tile, open);
    }

    private static String time(Context c, long at, long now) {
        if (at <= 0) return c.getString(R.string.meter_home_dash);
        Date date = new Date(at);
        java.util.Calendar value = java.util.Calendar.getInstance();
        value.setTimeInMillis(at);
        java.util.Calendar today = java.util.Calendar.getInstance();
        today.setTimeInMillis(now);
        if (value.get(java.util.Calendar.YEAR) == today.get(java.util.Calendar.YEAR)
                && value.get(java.util.Calendar.DAY_OF_YEAR) == today.get(java.util.Calendar.DAY_OF_YEAR)) {
            return DateFormat.getTimeFormat(c).format(date);
        }
        return DateFormat.getDateFormat(c).format(date);
    }

    private static PendingIntent activity(Context c, int id, Class<?> activity) {
        return PendingIntent.getActivity(c, id, new Intent(c, activity)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS);
    }
}
