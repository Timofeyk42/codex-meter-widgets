package dev.bennett.codexmeter;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;

import java.text.NumberFormat;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.time.ZoneOffset;

public final class TokenActivityWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        updateAll(c, manager);
        if (SecureTokenStore.isSignedIn(c, UsageProvider.CODEX)) {
            RefreshScheduler.scheduleImmediate(c);
        }
    }

    @Override public void onAppWidgetOptionsChanged(
            Context c, AppWidgetManager manager, int id, Bundle options) {
        update(c, manager, id, TokenActivityHistory.load(c));
    }

    static void updateAll(Context c, AppWidgetManager manager) {
        if (manager == null) return;
        int[] ids = manager.getAppWidgetIds(new ComponentName(c, TokenActivityWidget.class));
        if (ids.length == 0) return;
        TokenActivityHistory.Snapshot profile = TokenActivityHistory.load(c);
        for (int id : ids) update(c, manager, id, profile);
    }

    static boolean hasInstances(Context c) {
        return AppWidgetManager.getInstance(c).getAppWidgetIds(
                new ComponentName(c, TokenActivityWidget.class)).length != 0;
    }

    private static void update(Context c, AppWidgetManager manager, int id,
            TokenActivityHistory.Snapshot profile) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        RemoteViews views;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Map<SizeF, RemoteViews> variants = new LinkedHashMap<>();
            variants.put(new SizeF(122, 102), render(c, id, today, profile, 7));
            variants.put(new SizeF(202, 102), render(c, id, today, profile, 10));
            variants.put(new SizeF(290, 102), render(c, id, today, profile, 14));
            views = new RemoteViews(variants);
        } else {
            Bundle options = manager.getAppWidgetOptions(id);
            int width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 290);
            views = render(c, id, today, profile, width >= 290 ? 14 : width >= 202 ? 10 : 7);
        }
        manager.updateAppWidget(id, views);
    }

    private static RemoteViews render(Context c, int id, LocalDate today,
            TokenActivityHistory.Snapshot profile, int weeks) {
        RemoteViews root = new RemoteViews(c.getPackageName(), R.layout.token_activity_widget);
        Intent open = new Intent(c, TokenActivityProfileActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        root.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(c, id, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        if (profile == null) {
            root.setTextViewText(R.id.token_activity_empty, c.getString(
                    SecureTokenStore.isSignedIn(c, UsageProvider.CODEX)
                            ? R.string.token_activity_empty : R.string.token_activity_signed_out));
            root.setViewVisibility(R.id.token_activity_empty, View.VISIBLE);
            root.setViewVisibility(R.id.token_activity_columns, View.GONE);
            return root;
        }
        NavigableMap<LocalDate, Long> history = profile.days;
        root.setViewVisibility(R.id.token_activity_empty, View.GONE);
        root.setViewVisibility(R.id.token_activity_columns, View.VISIBLE);
        LocalDate first = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .minusWeeks(weeks - 1L);
        var visibleDays = history.subMap(first, true, today, true).values();
        long reference = TokenActivityScale.reference(visibleDays);
        long total = 0;
        for (long value : visibleDays) {
            total = Long.MAX_VALUE - total < value ? Long.MAX_VALUE : total + value;
        }
        root.setContentDescription(android.R.id.background, c.getString(R.string.token_activity_summary,
                weeks, NumberFormat.getIntegerInstance().format(total)));
        root.removeAllViews(R.id.token_activity_columns);
        int[] cells = {R.drawable.token_activity_0, R.drawable.token_activity_1,
                R.drawable.token_activity_2, R.drawable.token_activity_3, R.drawable.token_activity_4, R.drawable.token_activity_5, R.drawable.token_activity_6};
        for (int week = 0; week < weeks; week++) {
            RemoteViews column = new RemoteViews(c.getPackageName(), R.layout.token_activity_column);
            for (int day = 0; day < 7; day++) {
                LocalDate date = first.plusDays(week * 7L + day);
                RemoteViews cell = new RemoteViews(c.getPackageName(), R.layout.token_activity_cell);
                if (date.isAfter(today)) cell.setViewVisibility(R.id.token_activity_cell, View.INVISIBLE);
                else cell.setImageViewResource(R.id.token_activity_cell,
                        cells[TokenActivityScale.level(history.getOrDefault(date, 0L), reference)]);
                column.addView(R.id.token_activity_column, cell);
            }
            root.addView(R.id.token_activity_columns, column);
        }
        return root;
    }
}
