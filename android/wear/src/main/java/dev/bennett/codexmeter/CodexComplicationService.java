package dev.bennett.codexmeter;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.RemoteException;
import android.util.Log;
import androidx.annotation.RequiresApi;
import androidx.wear.watchface.complications.data.ComplicationData;
import androidx.wear.watchface.complications.data.ComplicationText;
import androidx.wear.watchface.complications.data.ComplicationType;
import androidx.wear.watchface.complications.data.GoalProgressComplicationData;
import androidx.wear.watchface.complications.data.LongTextComplicationData;
import androidx.wear.watchface.complications.data.MonochromaticImage;
import androidx.wear.watchface.complications.data.MonochromaticImageComplicationData;
import androidx.wear.watchface.complications.data.PlainComplicationText;
import androidx.wear.watchface.complications.data.RangedValueComplicationData;
import androidx.wear.watchface.complications.data.SmallImage;
import androidx.wear.watchface.complications.data.SmallImageComplicationData;
import androidx.wear.watchface.complications.data.SmallImageType;
import androidx.wear.watchface.complications.data.ShortTextComplicationData;
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceService;
import androidx.wear.watchface.complications.datasource.ComplicationRequest;
import java.util.concurrent.TimeUnit;

abstract class CodexComplicationService extends ComplicationDataSourceService {
    private static final int REQUEST_COMPLICATION_TAP = 8720;
    private static final String TAG = "CodexComplication";

    @Override
    public final void onComplicationRequest(ComplicationRequest request,
            ComplicationRequestListener listener) {
        try {
            listener.onComplicationData(request == null ? null
                    : dataForType(request.getComplicationType(), false));
        } catch (RemoteException exception) {
            Log.w(TAG, "Could not deliver complication data", exception);
        }
    }

    @Override
    public final ComplicationData getPreviewData(ComplicationType type) {
        return dataForType(type, true);
    }

    protected abstract ComplicationData dataForType(ComplicationType type, boolean preview);

    /** A single-meter complication for the followed provider's meter at {@code slot}. */
    protected ComplicationData meterData(ComplicationType type, boolean preview, int slot) {
        UsageSnapshot snapshot = snapshot(preview);
        long now = System.currentTimeMillis();
        WatchMeters.Meter meter = slot == 0 ? WatchMeters.primary(snapshot, now)
                : WatchMeters.secondary(snapshot, now);
        UsageWindow window = WatchMeters.window(meter);
        String shortLabel = meter == null ? (slot == 0 ? "5h"
                : WearGlanceFormat.longWindowShortLabel(snapshot)) : meter.shortLabel;
        String label = meter == null ? (slot == 0 ? "5-hour"
                : WearGlanceFormat.longWindowLabel(snapshot)) : meter.label;
        String percent = surfaceText(preview, WearGlanceFormat.remainingPercentText(window));
        String description = label + " " + providerName(preview) + " usage remaining: " + percent;
        int remaining = WearGlanceFormat.remainingPercentOrZero(window);
        // A weekly meter shows only the percentage; other meters keep their label.
        boolean weekly = "week".equalsIgnoreCase(shortLabel);
        String text = weekly ? percent : smallerLabel(shortLabel);
        String title = weekly ? "" : percent;
        if (type == ComplicationType.RANGED_VALUE) {
            return rangedValue(remaining, text, title, description);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && type == ComplicationType.GOAL_PROGRESS) {
            return goalProgress(remaining, text, title, description);
        } else if (type == ComplicationType.SHORT_TEXT) {
            return shortText(text, title, description);
        } else if (type == ComplicationType.LONG_TEXT) {
            return longText(label + " " + percent + " left", description);
        }
        return imageForType(type, label + " " + providerName(preview) + " usage");
    }

    protected String providerName(boolean preview) {
        return preview ? "Codex" : WearPreferences.selectedProviderName(this);
    }

    /** First word of the provider name, so "Claude Code" fits a complication title. */
    protected static String shortProviderName(String name) {
        if (name == null || name.isEmpty()) return "Codex";
        int space = name.indexOf(' ');
        String first = space > 0 ? name.substring(0, space) : name;
        return first.length() <= 7 ? first : first.substring(0, 7);
    }

    protected ShortTextComplicationData shortText(String text, String title, String description) {
        return shortText(plain(text), title, description);
    }

    protected ShortTextComplicationData shortText(ComplicationText text, String title,
            String description) {
        ShortTextComplicationData.Builder builder = new ShortTextComplicationData.Builder(
                text, plain(description))
                .setMonochromaticImage(monochromaticImage())
                .setTapAction(tapAction(this));
        if (title != null && !title.isEmpty()) {
            builder.setTitle(plain(title));
        }
        return builder.build();
    }

    protected LongTextComplicationData longText(String text, String description) {
        return longText(plain(text), description);
    }

    protected LongTextComplicationData longText(ComplicationText text, String description) {
        return new LongTextComplicationData.Builder(text, plain(description))
                .setMonochromaticImage(monochromaticImage())
                .setTapAction(tapAction(this))
                .build();
    }

    protected RangedValueComplicationData rangedValue(float value, String text, String title,
            String description) {
        return rangedValue(value, plain(text), title, description);
    }

    protected RangedValueComplicationData rangedValue(float value, ComplicationText text,
            String title, String description) {
        float clamped = Math.max(0f, Math.min(100f, value));
        RangedValueComplicationData.Builder builder = new RangedValueComplicationData.Builder(
                clamped, 0f, 100f, plain(description))
                .setText(text)
                .setMonochromaticImage(monochromaticImage())
                .setTapAction(tapAction(this));
        if (title != null && !title.isEmpty()) {
            builder.setTitle(plain(title));
        }
        return builder.build();
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    protected GoalProgressComplicationData goalProgress(float value, String text, String title,
            String description) {
        return goalProgress(value, plain(text), title, description);
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    protected GoalProgressComplicationData goalProgress(float value, ComplicationText text,
            String title, String description) {
        float clamped = Math.max(0f, Math.min(100f, value));
        GoalProgressComplicationData.Builder builder = new GoalProgressComplicationData.Builder(
                clamped, 100f, plain(description))
                .setText(text)
                .setMonochromaticImage(monochromaticImage())
                .setTapAction(tapAction(this));
        if (title != null && !title.isEmpty()) {
            builder.setTitle(plain(title));
        }
        return builder.build();
    }

    /** Image-only fallback keeps Codex selectable in icon slots on Samsung faces. */
    protected ComplicationData imageForType(ComplicationType type, String description) {
        if (type == ComplicationType.MONOCHROMATIC_IMAGE) {
            return new MonochromaticImageComplicationData.Builder(
                    monochromaticImage(), plain(description))
                    .setTapAction(tapAction(this))
                    .build();
        }
        if (type == ComplicationType.SMALL_IMAGE) {
            return new SmallImageComplicationData.Builder(smallImage(), plain(description))
                    .setTapAction(tapAction(this))
                    .build();
        }
        return null;
    }

    /** The followed provider's mark; the watch face tints it. */
    private MonochromaticImage monochromaticImage() {
        return new MonochromaticImage.Builder(Icon.createWithResource(this, providerIcon()))
                .build();
    }

    private SmallImage smallImage() {
        return new SmallImage.Builder(Icon.createWithResource(this, providerIcon()),
                SmallImageType.ICON).build();
    }

    private int providerIcon() {
        return WearProviderIcons.forId(WearPreferences.selectedProviderId(this));
    }

    private static String smallerLabel(String label) {
        // Watch Face Format can ignore text-size spans. Modifier letters retain their
        // smaller glyphs even when the watch face applies its own font size.
        if ("5h".equalsIgnoreCase(label)) return "⁵ʰ";
        return label;
    }

    protected static ComplicationText plain(String text) {
        return new PlainComplicationText.Builder(text == null ? "--" : text).build();
    }

    protected static PendingIntent tapAction(Context context) {
        Intent intent = new Intent(context, WearMainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(context, REQUEST_COMPLICATION_TAP, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    protected UsageSnapshot snapshot(boolean preview) {
        return preview ? previewSnapshot()
                : WearPreferences.loadSnapshot(this);
    }

    protected String surfaceText(boolean preview, String currentText) {
        if (preview) return currentText;
        if (!WearPreferences.isSelectedSignedIn(this)) return "sign in";
        // Keep the last reading visible; age is shown in the tile and watch app.
        return currentText;
    }

    private static UsageSnapshot previewSnapshot() {
        long now = System.currentTimeMillis();
        return new UsageSnapshot("preview", true, false,
                new UsageWindow(62, TimeUnit.HOURS.toSeconds(5),
                        TimeUnit.MINUTES.toSeconds(84),
                        (now + TimeUnit.MINUTES.toMillis(84)) / 1000L),
                new UsageWindow(41, TimeUnit.DAYS.toSeconds(7),
                        TimeUnit.DAYS.toSeconds(3),
                        (now + TimeUnit.DAYS.toMillis(3)) / 1000L),
                now);
    }
}
