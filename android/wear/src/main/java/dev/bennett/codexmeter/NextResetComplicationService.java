package dev.bennett.codexmeter;

import android.os.Build;
import androidx.wear.watchface.complications.data.ComplicationData;
import androidx.wear.watchface.complications.data.ComplicationType;
import androidx.wear.watchface.complications.data.ComplicationText;
import androidx.wear.watchface.complications.data.CountDownTimeReference;
import androidx.wear.watchface.complications.data.TimeDifferenceComplicationText;
import androidx.wear.watchface.complications.data.TimeDifferenceStyle;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

public final class NextResetComplicationService extends CodexComplicationService {
    @Override
    protected ComplicationData dataForType(ComplicationType type, boolean preview) {
        UsageSnapshot snapshot = snapshot(preview);
        long now = System.currentTimeMillis();
        boolean idle = snapshot != null && WearGlanceFormat.isIdleFiveHour(snapshot.fiveHour);
        WatchMeters.Meter next = idle ? null : WatchMeters.nextReset(snapshot, now);
        String relative = next == null ? "--" : durationUntil(next, snapshot, now);
        String compact = idle ? "5:00" : next == null ? "--"
                : WearGlanceFormat.resetComplicationCountdown(
                        Math.max(0L, next.window.effectiveResetAtMillis(snapshot.fetchedAtMillis) - now));
        String shortText = surfaceText(preview, compact);
        String longText = surfaceText(preview, idle ? "5h · 5:00" : next == null
                ? "No reset yet" : next.shortLabel + " resets in " + relative);
        float progress = resetProgress(next, snapshot, now);
        String description = providerName(preview) + " next reset: " + longText;
        ComplicationText display = plain(shortText);
        ComplicationText longDisplay = plain(longText);
        if (next != null && shortText.equals(compact)) {
            long resetAt = next.window.effectiveResetAtMillis(snapshot.fetchedAtMillis);
            TimeDifferenceStyle style = resetAt - now >= TimeUnit.HOURS.toMillis(10)
                    ? TimeDifferenceStyle.SHORT_SINGLE_UNIT : TimeDifferenceStyle.STOPWATCH;
            CountDownTimeReference reference =
                    new CountDownTimeReference(Instant.ofEpochMilli(resetAt));
            // Wear OS renders the countdown itself; the provider need not wake up each minute.
            display = new TimeDifferenceComplicationText.Builder(style, reference)
                    .setMinimumTimeUnit(TimeUnit.MINUTES)
                    .setDisplayAsNow(false)
                    .build();
            longDisplay = new TimeDifferenceComplicationText.Builder(style, reference)
                    .setMinimumTimeUnit(TimeUnit.MINUTES)
                    .setDisplayAsNow(false)
                    .setText(next.shortLabel + " resets in ^1")
                    .build();
        }
        if (type == ComplicationType.RANGED_VALUE) {
            return rangedValue(progress, display, "", description);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && type == ComplicationType.GOAL_PROGRESS) {
            return goalProgress(progress, display, "", description);
        } else if (type == ComplicationType.SHORT_TEXT) {
            return shortText(display, "", description);
        } else if (type == ComplicationType.LONG_TEXT) {
            return longText(longDisplay, description);
        }
        return imageForType(type, description);
    }

    private static String durationUntil(WatchMeters.Meter meter, UsageSnapshot snapshot,
            long nowMillis) {
        long resetAt = meter.window.effectiveResetAtMillis(snapshot.fetchedAtMillis);
        return NowBarCopy.compactDuration(Math.max(0L, resetAt - nowMillis));
    }

    private static float resetProgress(WatchMeters.Meter next, UsageSnapshot snapshot,
            long nowMillis) {
        if (next == null || snapshot == null || next.window.windowSeconds <= 0L) return 0f;
        long resetAt = next.window.effectiveResetAtMillis(snapshot.fetchedAtMillis);
        long totalMillis = next.window.windowSeconds * 1000L;
        long remainingMillis = Math.max(0L, resetAt - nowMillis);
        return Math.max(0f, Math.min(100f,
                100f * (1f - (float) remainingMillis / (float) totalMillis)));
    }
}
