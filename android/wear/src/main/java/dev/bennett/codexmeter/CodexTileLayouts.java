package dev.bennett.codexmeter;

import android.content.ComponentName;
import android.content.Context;
import androidx.core.graphics.ColorUtils;
import androidx.wear.protolayout.ActionBuilders;
import androidx.wear.protolayout.ColorBuilders;
import androidx.wear.protolayout.DeviceParametersBuilders;
import androidx.wear.protolayout.DeviceParametersBuilders.DeviceParameters;
import androidx.wear.protolayout.DimensionBuilders;
import androidx.wear.protolayout.LayoutElementBuilders;
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement;
import androidx.wear.protolayout.ModifiersBuilders;
import androidx.wear.protolayout.ProtoLayoutScope;
import androidx.wear.protolayout.ResourceBuilders;
import androidx.wear.protolayout.material3.ButtonColors;
import androidx.wear.protolayout.material3.ColorScheme;
import androidx.wear.protolayout.material3.EdgeButtonKt;
import androidx.wear.protolayout.material3.MaterialScopeKt;
import androidx.wear.protolayout.material3.PrimaryLayoutKt;
import androidx.wear.protolayout.material3.PrimaryLayoutMargins;
import androidx.wear.protolayout.modifiers.LayoutModifier;
import androidx.wear.protolayout.types.LayoutColor;
import dev.bennett.codexmeter.wear.WearSettingsState;
import java.util.concurrent.TimeUnit;

/** One UI Watch tile layouts shared by the full-screen and Samsung modular hosts. */
final class CodexTileLayouts {
    private static final int GRADIENT_FALLBACK = 0xFF1C197E;
    private static final int GRADIENT_START = 0xFF534FA7;
    private static final int GRADIENT_END = 0xFF1C197E;
    private static final int DIAL_BACKGROUND = 0xFF0B0B10;
    private static final int DIAL_PROGRESS = 0xFF6B6EE0;
    private static final int RESET_ACCENT = 0xFFFFC56E;
    private static final int MONITOR_ACCENT = 0xFF73E1B7;
    private static final int TEXT_PRIMARY = 0xFFFFFFFF;
    private static final int TEXT_SECONDARY = 0xCCFFFFFF;
    private static final int TEXT_TERTIARY = 0xCCFFFFFF;
    private static final int TEXT_DIVIDER = 0x66FFFFFF;

    private CodexTileLayouts() {
    }

    // Pixel-style overview tokens. Other tiles keep their existing design.
    private static final int OVERVIEW_BACKGROUND = 0xFF000000;
    private static final int OVERVIEW_HERO = 0xFF20242D;
    private static final int OVERVIEW_SURFACE = 0xFF292C34;
    private static final int OVERVIEW_ACTION = 0xFF34445E;
    private static final int OVERVIEW_BLUE = 0xFF8AB4F8;
    private static final int OVERVIEW_TRACK = 0xFF454C58;
    private static final int OVERVIEW_SECONDARY = 0xFFCDD2DB;

    static LayoutElement overview(Context context, DeviceParameters deviceParameters,
            ProtoLayoutScope scope) {
        UsageSnapshot snapshot = WearPreferences.loadSnapshot(context);
        long now = System.currentTimeMillis();
        WatchMeters.Meter first = WatchMeters.primary(snapshot, now);
        WatchMeters.Meter second = WatchMeters.secondary(snapshot, now);
        UsageWindow firstWindow = WatchMeters.window(first);
        UsageWindow secondWindow = WatchMeters.window(second);
        String firstLabel = first == null ? "5h" : first.shortLabel;
        String secondLabel = second == null ? WearGlanceFormat.longWindowShortLabel(snapshot)
                : second.shortLabel;
        if ("Week".equals(secondLabel)) secondLabel = "Weekly";
        boolean stale = snapshot != null && isStale(context);
        long observedAt = snapshot == null ? 0L : snapshot.fetchedAtMillis;
        String reset = overviewReset(firstWindow, observedAt, now);
        String status = overviewStatus(context, snapshot, stale);
        String provider = WearPreferences.selectedProviderName(context);
        String firstPercent = WearGlanceFormat.remainingPercentText(firstWindow);
        String secondPercent = WearGlanceFormat.remainingPercentText(secondWindow);

        if (deviceParameters != null && !smallCardHost(deviceParameters)
                && deviceParameters.getScreenShape() == DeviceParametersBuilders.SCREEN_SHAPE_ROUND) {
            String primaryLabel = capsuleLabel(context, first, R.string.tile_overview_5h);
            int longFallback = snapshot != null && snapshot.longWindowIsMonthly()
                    ? R.string.tile_overview_month : R.string.tile_overview_week;
            return capsuleOverview(context, deviceParameters, provider, primaryLabel,
                    firstWindow, capsuleReset(context, firstWindow, observedAt, now),
                    capsuleLabel(context, second, longFallback),
                    secondWindow, capsuleReset(context, secondWindow, observedAt, now));
        }

        float screenWidth = deviceParameters == null || deviceParameters.getScreenWidthDp() <= 0
                ? 192f : deviceParameters.getScreenWidthDp();
        float rowWidth = Math.min(172f, screenWidth * 0.80f);
        float gap = 6f;
        float heroWidth = rowWidth * 0.54f;
        float secondaryWidth = rowWidth - heroWidth - gap;
        float heroHeight = 96f;
        float ringSize = Math.min(64f, heroWidth - 12f);

        LayoutElement header = new LayoutElementBuilders.Row.Builder()
                .setWidth(DimensionBuilders.wrap())
                .setHeight(DimensionBuilders.wrap())
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .addContent(image(WearProviderIcons.forId(WearPreferences.selectedProviderId(context)),
                        "overview_provider_" + WearPreferences.selectedProviderId(context),
                        14f, scope))
                .addContent(horizontalSpacer(5f))
                .addContent(overviewText(provider, 12f, OVERVIEW_SECONDARY,
                        LayoutElementBuilders.FONT_WEIGHT_MEDIUM))
                .build();

        LayoutElement hero = overviewSurface(heroWidth, heroHeight, OVERVIEW_HERO,
                new LayoutElementBuilders.Column.Builder()
                        .setWidth(DimensionBuilders.expand())
                        .setHeight(DimensionBuilders.wrap())
                        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                        .addContent(overviewRing(firstWindow, ringSize, firstPercent))
                        .addContent(overviewText(firstLabel, 11f, OVERVIEW_SECONDARY,
                                LayoutElementBuilders.FONT_WEIGHT_MEDIUM))
                        .addContent(overviewText(reset, 10f, OVERVIEW_SECONDARY,
                                LayoutElementBuilders.FONT_WEIGHT_NORMAL))
                        .build());
        LayoutElement weekly = overviewSurface(secondaryWidth, 45f, OVERVIEW_SURFACE,
                new LayoutElementBuilders.Column.Builder()
                        .setWidth(DimensionBuilders.expand())
                        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                        .addContent(overviewText(secondLabel, 11f, OVERVIEW_SECONDARY,
                                LayoutElementBuilders.FONT_WEIGHT_NORMAL))
                        .addContent(overviewText(secondPercent, 17f, TEXT_PRIMARY,
                                LayoutElementBuilders.FONT_WEIGHT_BOLD))
                        .build());
        LayoutElement sync = overviewSurface(secondaryWidth, 45f, OVERVIEW_SURFACE,
                new LayoutElementBuilders.Column.Builder()
                        .setWidth(DimensionBuilders.expand())
                        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                        .addContent(overviewText("Phone", 10f, OVERVIEW_SECONDARY,
                                LayoutElementBuilders.FONT_WEIGHT_NORMAL))
                        .addContent(overviewText(status, 11f, TEXT_PRIMARY,
                                LayoutElementBuilders.FONT_WEIGHT_MEDIUM))
                        .build());
        LayoutElement row = new LayoutElementBuilders.Row.Builder()
                .setWidth(DimensionBuilders.dp(rowWidth))
                .setHeight(DimensionBuilders.dp(heroHeight))
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .addContent(hero)
                .addContent(horizontalSpacer(gap))
                .addContent(new LayoutElementBuilders.Column.Builder()
                        .setWidth(DimensionBuilders.dp(secondaryWidth))
                        .setHeight(DimensionBuilders.dp(heroHeight))
                        .addContent(weekly)
                        .addContent(verticalSpacer(6f))
                        .addContent(sync)
                        .build())
                .build();
        LayoutElement action = edgeAction(context, "overview", screenWidth, true);
        String description = provider + ". " + firstLabel + ", " + firstPercent
                + " remaining, " + reset + ". " + secondLabel + ", " + secondPercent
                + " remaining. Phone: " + status + ".";
        LayoutElement content = new LayoutElementBuilders.Column.Builder()
                .setWidth(DimensionBuilders.expand())
                .setHeight(DimensionBuilders.wrap())
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .addContent(header)
                .addContent(verticalSpacer(4f))
                .addContent(row)
                .addContent(verticalSpacer(4f))
                .addContent(action)
                .build();
        return new LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.expand())
                .setHeight(DimensionBuilders.expand())
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .setModifiers(new ModifiersBuilders.Modifiers.Builder()
                        .setBackground(new ModifiersBuilders.Background.Builder()
                                .setColor(ColorBuilders.argb(OVERVIEW_BACKGROUND)).build())
                        .setSemantics(new ModifiersBuilders.Semantics.Builder()
                                .setContentDescription(description).build())
                        .build())
                .addContent(content)
                .build();
    }

    private static LayoutElement capsuleOverview(Context context, DeviceParameters device,
            String provider, String firstLabel, UsageWindow first, String firstReset,
            String secondLabel, UsageWindow second, String secondReset) {
        float width = Math.min(196f, device.getScreenWidthDp() * 0.81f);
        float height = Math.min(56f, device.getScreenHeightDp() * 0.25f);
        String refresh = context.getString(R.string.wear_refresh);
        return MaterialScopeKt.materialScope(context, device, true, new ColorScheme(), material ->
                PrimaryLayoutKt.primaryLayout(material, main -> {
                    ColorScheme colors = main.getColorScheme();
                    return new LayoutElementBuilders.Column.Builder()
                            .setWidth(DimensionBuilders.wrap())
                            .setHeight(DimensionBuilders.wrap())
                            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                            .setModifiers(new ModifiersBuilders.Modifiers.Builder()
                                    .setSemantics(new ModifiersBuilders.Semantics.Builder()
                                            .setContentDescription(provider + ". " + firstLabel + " "
                                                    + WearGlanceFormat.remainingPercentText(first)
                                                    + ", " + firstReset + ". "
                                                    + secondLabel + " "
                                                    + WearGlanceFormat.remainingPercentText(second)
                                                    + ", " + secondReset)
                                            .build())
                                    .build())
                            .addContent(usageCapsule(firstLabel, first, firstReset, width, height,
                                    colors.getPrimaryContainer(), colors.getOnPrimaryContainer()))
                            .addContent(verticalSpacer(4f))
                            .addContent(usageCapsule(secondLabel, second, secondReset, width, height,
                                    colors.getTertiaryContainer(), colors.getOnTertiaryContainer()))
                            .build();
                }, null, bottom -> {
                    ColorScheme colors = bottom.getColorScheme();
                    LayoutColor onContainer = colors.getOnPrimary();
                    return EdgeButtonKt.textEdgeButton(bottom,
                            overviewRefreshClickable(), LayoutModifier.Companion,
                            new ButtonColors(colors.getPrimary(), onContainer,
                                    onContainer, onContainer),
                            label -> capsuleText(refresh, 14f, onContainer,
                                    LayoutElementBuilders.FONT_WEIGHT_MEDIUM));
                },
                        null, null, PrimaryLayoutMargins.MIN_PRIMARY_LAYOUT_MARGIN));
    }

    private static LayoutElement usageCapsule(String label, UsageWindow window, String reset,
            float width, float height, LayoutColor container, LayoutColor foreground) {
        float ringSize = height * 0.74f;
        boolean small = height < 44f;
        LayoutElement copy = new LayoutElementBuilders.Column.Builder()
                .setWidth(DimensionBuilders.expand()).setHeight(DimensionBuilders.wrap())
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_START)
                .addContent(capsuleText(WearGlanceFormat.remainingPercentText(window),
                        small ? 18f : 20f, foreground, LayoutElementBuilders.FONT_WEIGHT_MEDIUM,
                        LayoutElementBuilders.FontSetting.weight(600)))
                .addContent(capsuleText(label + " · " + reset, small ? 10f : 11f, foreground,
                        LayoutElementBuilders.FONT_WEIGHT_MEDIUM)).build();

        int track = ColorUtils.blendARGB(container.getStaticArgb(),
                foreground.getStaticArgb(), 0.27f);
        LayoutElement ring = capsuleRing(ringSize, WearGlanceFormat.remainingProgress(window),
                foreground.getProp(), ColorBuilders.argb(track));
        LayoutElement row = new LayoutElementBuilders.Row.Builder()
                .setWidth(DimensionBuilders.expand()).setHeight(DimensionBuilders.wrap())
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .addContent(horizontalSpacer(width * 0.145f))
                .addContent(copy)
                .addContent(horizontalSpacer(4f))
                .addContent(ring)
                .addContent(horizontalSpacer(width * 0.075f)).build();
        return new LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.dp(width)).setHeight(DimensionBuilders.dp(height))
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .setModifiers(new ModifiersBuilders.Modifiers.Builder()
                        .setBackground(new ModifiersBuilders.Background.Builder()
                                .setColor(container.getProp())
                                .setCorner(new ModifiersBuilders.Corner.Builder()
                                        .setRadius(DimensionBuilders.dp(height / 2f)).build())
                                .build()).build())
                .addContent(row).build();
    }

    @android.annotation.SuppressLint("WrongConstant") // Pixel Watch's installed OEM font family.
    private static LayoutElement capsuleText(String value, float size, LayoutColor color,
            int weight, LayoutElementBuilders.FontSetting... settings) {
        LayoutElementBuilders.FontStyle.Builder style = new LayoutElementBuilders.FontStyle.Builder()
                .setSize(DimensionBuilders.sp(size)).setColor(color.getProp())
                .setPreferredFontFamilies("google-sans-flex", "google-sans",
                        LayoutElementBuilders.FontStyle.ROBOTO_FLEX_FONT)
                .setWeight(weight);
        if (settings.length != 0) style.setSettings(settings);
        return new LayoutElementBuilders.Text.Builder()
                .setText(value)
                .setFontStyle(style.build())
                .setMaxLines(1)
                .setOverflow(LayoutElementBuilders.TEXT_OVERFLOW_ELLIPSIZE_END)
                .build();
    }

    private static final float CAPSULE_RING_STROKE_DP = 5.5f;

    private static LayoutElement capsuleRing(float size, float progress,
            ColorBuilders.ColorProp fill, ColorBuilders.ColorProp track) {
        LayoutElementBuilders.Box.Builder ring = new LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.dp(size)).setHeight(DimensionBuilders.dp(size));
        if (progress <= 0f || progress >= 1f) {
            return ring.addContent(capsuleArc(0f, 360f, progress >= 1f ? fill : track)).build();
        }
        float radius = (size - CAPSULE_RING_STROKE_DP) / 2f;
        float capAngle = (float) Math.toDegrees(Math.asin(CAPSULE_RING_STROKE_DP / (2f * radius)));
        float inset = capAngle + 3f;
        // Optically match the 12 o'clock seam to the moving seam on the round renderer.
        float topInset = inset + 1.5f;
        float minSegment = topInset + inset + 1f;
        float split = Math.max(minSegment, Math.min(360f - minSegment, progress * 360f));
        return ring.addContent(capsuleArc(topInset, split - topInset - inset, fill))
                .addContent(capsuleArc(split + inset, 360f - split - inset - topInset, track)).build();
    }

    private static LayoutElement capsuleArc(float anchor, float sweep, ColorBuilders.ColorProp color) {
        return new LayoutElementBuilders.Arc.Builder()
                .setAnchorType(LayoutElementBuilders.ARC_ANCHOR_START)
                .setAnchorAngle(DimensionBuilders.degrees(anchor))
                .setArcDirection(LayoutElementBuilders.ARC_DIRECTION_CLOCKWISE)
                .addContent(new LayoutElementBuilders.ArcLine.Builder()
                        .setLength(DimensionBuilders.degrees(sweep))
                        .setThickness(DimensionBuilders.dp(CAPSULE_RING_STROKE_DP))
                        .setColor(color).setStrokeCap(LayoutElementBuilders.STROKE_CAP_ROUND)
                        .build())
                .build();
    }

    private static String capsuleLabel(Context context, WatchMeters.Meter meter, int fallback) {
        if (meter == null) return context.getString(fallback);
        switch (meter.kind) {
            case WatchMeters.KIND_WEEKLY: return context.getString(R.string.tile_overview_week);
            case WatchMeters.KIND_MONTHLY: return context.getString(R.string.tile_overview_month);
            case WatchMeters.KIND_SHORT:
                long hours = Math.max(1L, Math.round(meter.window.windowSeconds / 3600.0));
                if (hours == 5L) return context.getString(R.string.tile_overview_5h);
                if (hours >= 20L) return context.getString(R.string.tile_overview_day);
                return context.getString(R.string.tile_overview_hours_count, hours);
            default: return meter.shortLabel;
        }
    }

    private static String capsuleReset(Context context, UsageWindow window, long observedAt, long now) {
        if (WearGlanceFormat.isIdleFiveHour(window)) return "5:00";
        if (window == null || !window.showsResetCountdown()) return "—";
        long at = window.effectiveResetAtMillis(observedAt);
        if (at <= 0L) return "—";
        long left = at - now;
        if (left <= 0L) return context.getString(R.string.tile_overview_reset_soon);
        long minutes = 1L + (left - 1L) / TimeUnit.MINUTES.toMillis(1);
        if (minutes < 60L) return context.getString(R.string.tile_overview_minutes, minutes);
        if (left < TimeUnit.DAYS.toMillis(1)) {
            return context.getString(R.string.tile_overview_clock, minutes / 60L, minutes % 60L);
        }
        long hours = TimeUnit.MILLISECONDS.toHours(left);
        long days = hours / 24L;
        long remainder = hours % 24L;
        return remainder == 0L ? context.getString(R.string.tile_overview_days, days)
                : context.getString(R.string.tile_overview_days_hours, days, remainder);
    }

    private static boolean smallCardHost(DeviceParameters device) {
        return device != null && device.getScreenHeightDp() > 0
                && device.getScreenHeightDp() < 156;
    }

    private static LayoutElement focusText(String value, String subtitle) {
        return new LayoutElementBuilders.Column.Builder()
                .setWidth(DimensionBuilders.expand()).setHeight(DimensionBuilders.wrap())
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .addContent(overviewText(value, 24f, TEXT_PRIMARY,
                        LayoutElementBuilders.FONT_WEIGHT_BOLD))
                .addContent(verticalSpacer(3f))
                .addContent(overviewText(subtitle, 10f, OVERVIEW_SECONDARY,
                        LayoutElementBuilders.FONT_WEIGHT_NORMAL)).build();
    }

    private static LayoutElement focusedPage(Context context, DeviceParameters device,
            ProtoLayoutScope scope, String title, LayoutElement body, int color) {
        float width = device == null || device.getScreenWidthDp() <= 0
                ? 192f : device.getScreenWidthDp();
        LayoutElement content = new LayoutElementBuilders.Column.Builder()
                .setWidth(DimensionBuilders.expand()).setHeight(DimensionBuilders.wrap())
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .addContent(overviewText(title, 13f, OVERVIEW_SECONDARY,
                        LayoutElementBuilders.FONT_WEIGHT_MEDIUM))
                .addContent(verticalSpacer(4f))
                .addContent(overviewSurface(Math.min(160f, width * 0.75f), 92f, color, body))
                .addContent(verticalSpacer(4f))
                .addContent(edgeAction(context, title, width, false)).build();
        return new LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.expand()).setHeight(DimensionBuilders.expand())
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .setModifiers(new ModifiersBuilders.Modifiers.Builder()
                        .setBackground(new ModifiersBuilders.Background.Builder()
                                .setColor(ColorBuilders.argb(OVERVIEW_BACKGROUND)).build())
                        .build()).addContent(content).build();
    }

    private static LayoutElement edgeAction(Context context, String id, float screenWidth, boolean refresh) {
        // Keep a 48 dp hit target while the filled pill follows the narrowing round edge.
        float width = Math.min(118f, screenWidth * 0.54f);
        String buttonText = refresh ? context.getString(R.string.wear_refresh) : "Open";
        LayoutElement label = overviewSurface(width, 31f, OVERVIEW_ACTION,
                overviewText(buttonText, 13f, TEXT_PRIMARY,
                        LayoutElementBuilders.FONT_WEIGHT_MEDIUM));
        return new LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.dp(width + 10f))
                .setHeight(DimensionBuilders.dp(48f))
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .setModifiers(new ModifiersBuilders.Modifiers.Builder()
                        .setClickable(refresh ? overviewRefreshClickable() : openClickable(context, "edge_" + id))
                        .setSemantics(new ModifiersBuilders.Semantics.Builder()
                                .setContentDescription(refresh ? buttonText : "Open Codex Meter")
                                .setRole(ModifiersBuilders.SEMANTICS_ROLE_BUTTON).build()).build())
                .addContent(label).build();
    }

    private static LayoutElement overviewSurface(float width, float height, int color,
            LayoutElement content) {
        return new LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.dp(width))
                .setHeight(DimensionBuilders.dp(height))
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .setModifiers(new ModifiersBuilders.Modifiers.Builder()
                        .setBackground(new ModifiersBuilders.Background.Builder()
                                .setColor(ColorBuilders.argb(color))
                                .setCorner(new ModifiersBuilders.Corner.Builder()
                                        .setRadius(DimensionBuilders.dp(20f)).build())
                                .build()).build())
                .addContent(content)
                .build();
    }

    private static LayoutElement overviewText(String value, float sizeSp, int color, int weight) {
        return new LayoutElementBuilders.Text.Builder()
                .setText(value == null ? "" : value)
                .setFontStyle(new LayoutElementBuilders.FontStyle.Builder()
                        .setSize(DimensionBuilders.sp(sizeSp))
                        .setColor(ColorBuilders.argb(color)).setWeight(weight).build())
                .setMaxLines(1)
                .setOverflow(LayoutElementBuilders.TEXT_OVERFLOW_ELLIPSIZE_END)
                .setMultilineAlignment(LayoutElementBuilders.TEXT_ALIGN_CENTER)
                .build();
    }

    private static LayoutElement overviewRing(UsageWindow window, float size, String percent) {
        LayoutElementBuilders.Arc.Builder track = new LayoutElementBuilders.Arc.Builder()
                .setAnchorType(LayoutElementBuilders.ARC_ANCHOR_START)
                .setAnchorAngle(DimensionBuilders.degrees(0f))
                .setArcDirection(LayoutElementBuilders.ARC_DIRECTION_CLOCKWISE)
                .addContent(overviewArcLine(360f, OVERVIEW_TRACK));
        LayoutElementBuilders.Arc.Builder fill = new LayoutElementBuilders.Arc.Builder()
                .setAnchorType(LayoutElementBuilders.ARC_ANCHOR_START)
                .setAnchorAngle(DimensionBuilders.degrees(0f))
                .setArcDirection(LayoutElementBuilders.ARC_DIRECTION_CLOCKWISE);
        if (window != null && WearGlanceFormat.remainingProgress(window) > 0f) {
            fill.addContent(overviewArcLine(
                    360f * WearGlanceFormat.remainingProgress(window), OVERVIEW_BLUE));
        }
        return new LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.dp(size)).setHeight(DimensionBuilders.dp(size))
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .addContent(track.build()).addContent(fill.build())
                .addContent(overviewText(percent, 21f, TEXT_PRIMARY,
                        LayoutElementBuilders.FONT_WEIGHT_BOLD))
                .build();
    }

    private static LayoutElementBuilders.ArcLine overviewArcLine(float degrees, int color) {
        return new LayoutElementBuilders.ArcLine.Builder()
                .setLength(DimensionBuilders.degrees(degrees))
                .setThickness(DimensionBuilders.dp(4f))
                .setColor(ColorBuilders.argb(color))
                .setStrokeCap(LayoutElementBuilders.STROKE_CAP_ROUND).build();
    }

    private static String overviewReset(UsageWindow window, long observedAt, long now) {
        if (WearGlanceFormat.isIdleFiveHour(window)) return "5:00";
        if (window == null || !window.showsResetCountdown()) return "No reset";
        long resetAt = window.effectiveResetAtMillis(observedAt);
        if (resetAt <= now) return "Reset soon";
        return "Reset " + WearGlanceFormat.resetComplicationCountdown(resetAt - now);
    }

    private static String overviewStatus(Context context, UsageSnapshot snapshot, boolean stale) {
        if (!WearPreferences.isSelectedSignedIn(context)) return "Sign in";
        if (WearPreferences.syncStatus(context).refreshInProgress) return "Syncing";
        if (!WearPreferences.selectedError(context).isEmpty()) return "Check phone";
        if (snapshot == null) return "Waiting";
        if (stale || !WearPreferences.isConnected(context)) {
            long minutes = TimeUnit.MILLISECONDS.toMinutes(Math.max(0L,
                    System.currentTimeMillis() - snapshot.fetchedAtMillis));
            if (snapshot.fetchedAtMillis <= 0L) return "Cached";
            if (minutes >= 60L) return minutes / 60L + "h ago";
            return minutes + "m ago";
        }
        return "Synced";
    }

    /**
     * A single-meter tile. {@code slot} 0 is the provider's first meter (5-hour for Codex),
     * 1 its second (weekly or monthly for Codex).
     */
    static LayoutElement meter(Context context, DeviceParameters deviceParameters, int slot,
            ProtoLayoutScope scope) {
        UsageSnapshot snapshot = WearPreferences.loadSnapshot(context);
        long now = System.currentTimeMillis();
        WatchMeters.Meter meter = slot == 0 ? WatchMeters.primary(snapshot, now)
                : WatchMeters.secondary(snapshot, now);
        String fallback = slot == 0 ? "5-hour" : WearGlanceFormat.longWindowLabel(snapshot);
        return progress(context, deviceParameters,
                meter == null ? fallback : meter.label,
                WatchMeters.window(meter), meter == null ? slot == 1 : meter.longCadence(),
                scope);
    }

    static LayoutElement progress(Context context, DeviceParameters deviceParameters,
            String label, UsageWindow window, boolean longCadence, ProtoLayoutScope scope) {
        OneUiTileText text = new OneUiTileText(context, scope);
        UsageSnapshot snapshot = WearPreferences.loadSnapshot(context);
        long observedAt = snapshot == null ? 0L : snapshot.fetchedAtMillis;
        String reset = overviewReset(window, observedAt, System.currentTimeMillis());
        String designLabel = "5-hour".equals(label) ? "5h" : label;
        if (!smallCardHost(deviceParameters)) {
            LayoutElement metric = new LayoutElementBuilders.Column.Builder()
                    .setWidth(DimensionBuilders.expand()).setHeight(DimensionBuilders.wrap())
                    .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                    .addContent(overviewRing(window, 61f,
                            WearGlanceFormat.remainingPercentText(window)))
                    .addContent(overviewText(designLabel, 13f, TEXT_PRIMARY,
                            LayoutElementBuilders.FONT_WEIGHT_MEDIUM))
                    .addContent(overviewText(reset, 10f, OVERVIEW_SECONDARY,
                            LayoutElementBuilders.FONT_WEIGHT_NORMAL)).build();
            return focusedPage(context, deviceParameters, scope, label, metric,
                    longCadence ? OVERVIEW_SURFACE : OVERVIEW_HERO);
        }
        boolean compact = isCompactViewport(deviceParameters);
        float gap = compact ? 9f : 14f;
        float inset = compact ? 8f : 14f;
        LayoutElement content = metricRow(context, window, designLabel, longCadence, reset, gap,
                text, scope);
        String description = WearPreferences.selectedProviderName(context) + " " + label + ", "
                + WearGlanceFormat.remainingPercentText(window)
                + " remaining, " + reset + ". Open Codex Meter.";
        return card(context, label, leadingInset(content, inset), 0f, 46f, 92f, description);
    }

    static LayoutElement reset(Context context, DeviceParameters deviceParameters,
            ProtoLayoutScope scope) {
        OneUiTileText text = new OneUiTileText(context, scope);
        UsageSnapshot snapshot = WearPreferences.loadSnapshot(context);
        long now = System.currentTimeMillis();
        boolean idle = snapshot != null && WearGlanceFormat.isIdleFiveHour(snapshot.fiveHour);
        WatchMeters.Meter next = idle ? null : WatchMeters.nextReset(snapshot, now);
        String windowLabel = idle ? "5h ready" : next == null ? "--" : next.shortLabel + " reset";
        String relative = idle ? "5:00" : next == null ? "--"
                : resetCopy(next.window, snapshot.fetchedAtMillis, now)
                        .replace("Resets in ", "");
        if (!smallCardHost(deviceParameters)) {
            return focusedPage(context, deviceParameters, scope, "Reset",
                    focusText(relative, windowLabel), OVERVIEW_HERO);
        }
        boolean weekly = next != null && next.longCadence();
        UsageWindow dialWindow = WatchMeters.window(next);
        String credits = WearGlanceFormat.resetCreditsText(snapshot);

        LayoutElementBuilders.Column.Builder copy = new LayoutElementBuilders.Column.Builder()
                .setWidth(DimensionBuilders.expand())
                .setHeight(DimensionBuilders.wrap())
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_START)
                .addContent(text.element("Next reset", 13f, TEXT_PRIMARY,
                        LayoutElementBuilders.FONT_WEIGHT_BOLD))
                .addContent(verticalSpacer(2f))
                .addContent(text.element(relative, 14f, RESET_ACCENT,
                        LayoutElementBuilders.FONT_WEIGHT_BOLD))
                .addContent(text.element(windowLabel, 9f, TEXT_TERTIARY,
                        LayoutElementBuilders.FONT_WEIGHT_NORMAL));
        if (!credits.isEmpty()) {
            copy.addContent(text.element(credits, 9f, TEXT_SECONDARY,
                    LayoutElementBuilders.FONT_WEIGHT_NORMAL));
        }
        String description = WearPreferences.selectedProviderName(context)
                + " next reset, " + relative + ", " + windowLabel
                + (credits.isEmpty() ? "" : ", " + credits) + ". Open Codex Meter.";
        return card(context, "reset", compactRow(
                usageDial(context, dialWindow, weekly, scope),
                copy.build()), 10f, 46f, 92f, description);
    }

    static LayoutElement monitor(Context context, DeviceParameters deviceParameters,
            ProtoLayoutScope scope) {
        OneUiTileText text = new OneUiTileText(context, scope);
        UsageSnapshot snapshot = WearPreferences.loadSnapshot(context);
        long now = System.currentTimeMillis();
        WatchMeters.Meter first = WatchMeters.primary(snapshot, now);
        WatchMeters.Meter second = WatchMeters.secondary(snapshot, now);
        UsageWindow focus = lowerRemaining(WatchMeters.window(first), WatchMeters.window(second));
        boolean focusWeekly = focus != null && second != null && focus == second.window
                ? second.longCadence() : first != null && first.longCadence();
        String summary = WatchMeters.pairLongText(snapshot, now);
        boolean active = WearOngoingMonitor.isActive(context);
        int accent = active ? MONITOR_ACCENT : DIAL_PROGRESS;
        if (!smallCardHost(deviceParameters)) {
            return focusedPage(context, deviceParameters, scope, "Live monitor",
                    focusText(active ? "Active" : "Off", summary), OVERVIEW_SURFACE);
        }

        LayoutElement copy = new LayoutElementBuilders.Column.Builder()
                .setWidth(DimensionBuilders.expand())
                .setHeight(DimensionBuilders.wrap())
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_START)
                .addContent(text.element("Live monitor", 13f, TEXT_PRIMARY,
                        LayoutElementBuilders.FONT_WEIGHT_BOLD))
                .addContent(verticalSpacer(2f))
                .addContent(text.element(active ? "Active" : "Off", 14f, accent,
                        LayoutElementBuilders.FONT_WEIGHT_BOLD))
                .addContent(text.element(summary, 9f, TEXT_TERTIARY,
                        LayoutElementBuilders.FONT_WEIGHT_NORMAL))
                .build();
        String description = "Live monitor " + (active ? "active" : "off") + ". "
                + WearPreferences.selectedProviderName(context) + ", " + summary
                + ". Open Codex Meter.";
        return card(context, "monitor", compactRow(
                usageDial(context, focus, focusWeekly, scope), copy),
                10f, 46f, 92f, description);
    }

    /** Tile copy for a meter: Codex keeps its "5hr" design label, others use their own. */
    private static String designLabel(WatchMeters.Meter meter, String fallback) {
        if (meter == null) return fallback;
        if (WatchMeters.KIND_SHORT.equals(meter.kind) && "5h".equals(meter.shortLabel)) {
            return "5hr";
        }
        return WatchMeters.KIND_LIMIT.equals(meter.kind) ? meter.shortLabel : meter.label;
    }

    /** Provider mark and name, so a glance says whose limits these are. */
    private static LayoutElement providerHeader(Context context, OneUiTileText text,
            ProtoLayoutScope scope) {
        String id = WearPreferences.selectedProviderId(context);
        return new LayoutElementBuilders.Row.Builder()
                .setWidth(DimensionBuilders.wrap())
                .setHeight(DimensionBuilders.wrap())
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .addContent(image(WearProviderIcons.forId(id), "provider_" + id, 14f, scope))
                .addContent(horizontalSpacer(5f))
                .addContent(text.element(WearPreferences.selectedProviderName(context), 12f,
                        TEXT_PRIMARY, LayoutElementBuilders.FONT_WEIGHT_BOLD))
                .build();
    }

    private static LayoutElement card(Context context, String idSuffix, LayoutElement content,
            float paddingDp, float cornerRadiusDp) {
        return card(context, idSuffix, content, paddingDp, cornerRadiusDp, 92f,
                "Open Codex Meter",
                DimensionBuilders.expand(), DimensionBuilders.expand());
    }

    private static LayoutElement card(Context context, String idSuffix, LayoutElement content,
            float paddingDp, float cornerRadiusDp, float gradientHeightDp,
            String contentDescription) {
        return card(context, idSuffix, content, paddingDp, cornerRadiusDp, gradientHeightDp,
                contentDescription, DimensionBuilders.expand(), DimensionBuilders.expand());
    }

    private static LayoutElement card(Context context, String idSuffix, LayoutElement content,
            float paddingDp, float cornerRadiusDp, float gradientHeightDp,
            String contentDescription,
            DimensionBuilders.ContainerDimension width,
            DimensionBuilders.ContainerDimension height) {
        ModifiersBuilders.Background background = new ModifiersBuilders.Background.Builder()
                .setColor(ColorBuilders.argb(GRADIENT_FALLBACK))
                .setBrush(new ColorBuilders.LinearGradient.Builder(
                        ColorBuilders.argb(GRADIENT_START),
                        ColorBuilders.argb(GRADIENT_END))
                        .setStartY(DimensionBuilders.dp(0f))
                        .setEndY(DimensionBuilders.dp(gradientHeightDp))
                        .build())
                .setCorner(new ModifiersBuilders.Corner.Builder()
                        .setRadius(DimensionBuilders.dp(cornerRadiusDp))
                        .build())
                .build();
        ModifiersBuilders.Modifiers modifiers = new ModifiersBuilders.Modifiers.Builder()
                .setBackground(background)
                .setClickable(openClickable(context, idSuffix))
                .setSemantics(new ModifiersBuilders.Semantics.Builder()
                        .setContentDescription(contentDescription)
                        .setRole(ModifiersBuilders.SEMANTICS_ROLE_BUTTON)
                        .build())
                .build();
        LayoutElement insetContent = content;
        if (paddingDp > 0f) {
            insetContent = new LayoutElementBuilders.Box.Builder()
                    .setWidth(DimensionBuilders.expand())
                    .setHeight(DimensionBuilders.expand())
                    .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                    .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                    .setModifiers(new ModifiersBuilders.Modifiers.Builder()
                            .setPadding(new ModifiersBuilders.Padding.Builder()
                                    .setAll(DimensionBuilders.dp(paddingDp))
                                    .build())
                            .build())
                    .addContent(content)
                    .build();
        }
        return new LayoutElementBuilders.Box.Builder()
                .setWidth(width)
                .setHeight(height)
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .setModifiers(modifiers)
                .addContent(insetContent)
                .build();
    }

    private static LayoutElement metricRow(Context context, UsageWindow window, String label,
            boolean weekly, String reset, float gapDp, OneUiTileText text,
            ProtoLayoutScope scope) {
        LayoutElement headline = new LayoutElementBuilders.Row.Builder()
                .setWidth(DimensionBuilders.wrap())
                .setHeight(DimensionBuilders.wrap())
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .addContent(text.element(WearGlanceFormat.remainingPercentText(window), 20f,
                        TEXT_PRIMARY, LayoutElementBuilders.FONT_WEIGHT_BOLD))
                .addContent(horizontalSpacer(5f))
                .addContent(new LayoutElementBuilders.Box.Builder()
                        .setWidth(DimensionBuilders.dp(4f))
                        .setHeight(DimensionBuilders.dp(4f))
                        .setModifiers(new ModifiersBuilders.Modifiers.Builder()
                                .setBackground(new ModifiersBuilders.Background.Builder()
                                        .setColor(ColorBuilders.argb(TEXT_DIVIDER))
                                        .setCorner(new ModifiersBuilders.Corner.Builder()
                                                .setRadius(DimensionBuilders.dp(2f))
                                                .build())
                                        .build())
                                .build())
                        .build())
                .addContent(horizontalSpacer(5f))
                .addContent(text.element(label, 20f, TEXT_SECONDARY,
                        LayoutElementBuilders.FONT_WEIGHT_NORMAL))
                .build();
        LayoutElement copy = new LayoutElementBuilders.Column.Builder()
                .setWidth(DimensionBuilders.expand())
                .setHeight(DimensionBuilders.wrap())
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_START)
                .addContent(headline)
                .addContent(verticalSpacer(4f))
                .addContent(text.element(reset, 13f, TEXT_SECONDARY,
                        LayoutElementBuilders.FONT_WEIGHT_NORMAL))
                .build();
        return new LayoutElementBuilders.Row.Builder()
                .setWidth(DimensionBuilders.expand())
                .setHeight(DimensionBuilders.wrap())
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .addContent(usageDial(context, window, weekly, scope))
                .addContent(horizontalSpacer(gapDp))
                .addContent(copy)
                .build();
    }

    private static LayoutElement usageDial(Context context, UsageWindow window, boolean weekly,
            ProtoLayoutScope scope) {
        return new LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.dp(56f))
                .setHeight(DimensionBuilders.dp(56f))
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .setModifiers(new ModifiersBuilders.Modifiers.Builder()
                        .setBackground(new ModifiersBuilders.Background.Builder()
                                .setColor(ColorBuilders.argb(DIAL_BACKGROUND))
                                .setCorner(new ModifiersBuilders.Corner.Builder()
                                        .setRadius(DimensionBuilders.dp(28f))
                                        .build())
                                .build())
                        .setSemantics(new ModifiersBuilders.Semantics.Builder()
                                .setContentDescription(WearGlanceFormat.remainingPercentText(window)
                                        + " remaining")
                                .build())
                        .build())
                .addContent(OneUiTileDial.element(window))
                .addContent(dialIcon(weekly, scope))
                .build();
    }

    private static LayoutElement dialIcon(boolean weekly, ProtoLayoutScope scope) {
        int resourceId = weekly ? R.drawable.tile_icon_weekly : R.drawable.tile_icon_time;
        String key = weekly ? "tile_icon_weekly" : "tile_icon_time";
        return image(resourceId, key, 24f, scope);
    }

    private static LayoutElement image(int resourceId, String key, float sizeDp,
            ProtoLayoutScope scope) {
        ResourceBuilders.AndroidImageResourceByResId androidResource =
                new ResourceBuilders.AndroidImageResourceByResId.Builder()
                        .setResourceId(resourceId)
                        .build();
        ResourceBuilders.ImageResource image =
                new ResourceBuilders.ImageResource.Builder()
                        .setAndroidResourceByResId(androidResource)
                        .build();
        return new LayoutElementBuilders.Image.Builder(scope)
                .setImageResource(image, key)
                .setWidth(DimensionBuilders.dp(sizeDp))
                .setHeight(DimensionBuilders.dp(sizeDp))
                .setContentScaleMode(LayoutElementBuilders.CONTENT_SCALE_MODE_FIT)
                .build();
    }

    private static LayoutElement compactRow(LayoutElement dial, LayoutElement copy) {
        return new LayoutElementBuilders.Row.Builder()
                .setWidth(DimensionBuilders.expand())
                .setHeight(DimensionBuilders.wrap())
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .addContent(dial)
                .addContent(horizontalSpacer(9f))
                .addContent(copy)
                .build();
    }

    private static LayoutElement leadingInset(LayoutElement content, float insetDp) {
        return new LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.expand())
                .setHeight(DimensionBuilders.wrap())
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_START)
                .setModifiers(new ModifiersBuilders.Modifiers.Builder()
                        .setPadding(new ModifiersBuilders.Padding.Builder()
                                .setStart(DimensionBuilders.dp(insetDp))
                                .build())
                        .build())
                .addContent(content)
                .build();
    }

    private static LayoutElement horizontalSpacer(float widthDp) {
        return new LayoutElementBuilders.Spacer.Builder()
                .setWidth(DimensionBuilders.dp(widthDp))
                .build();
    }

    private static LayoutElement verticalSpacer(float heightDp) {
        return new LayoutElementBuilders.Spacer.Builder()
                .setHeight(DimensionBuilders.dp(heightDp))
                .build();
    }

    private static ModifiersBuilders.Clickable overviewRefreshClickable() {
        return new ModifiersBuilders.Clickable.Builder()
                .setId(UsageOverviewTileService.REFRESH_CLICK_ID)
                .setOnClick(new ActionBuilders.LoadAction.Builder().build())
                .build();
    }

    private static ModifiersBuilders.Clickable openClickable(Context context, String idSuffix) {
        ComponentName activity = new ComponentName(context, WearMainActivity.class);
        return new ModifiersBuilders.Clickable.Builder()
                .setId("codex_open_" + idSuffix)
                .setOnClick(ActionBuilders.launchAction(activity))
                .build();
    }

    private static UsageWindow lowerRemaining(UsageWindow first, UsageWindow second) {
        if (first == null) return second;
        if (second == null) return first;
        return first.remainingPercent() <= second.remainingPercent() ? first : second;
    }

    private static String resetCopy(UsageWindow window, long observedAtMillis, long nowMillis) {
        if (WearGlanceFormat.isIdleFiveHour(window)) return "5:00";
        if (window == null || !window.showsResetCountdown()) return "Reset unavailable";
        long resetAt = window.effectiveResetAtMillis(observedAtMillis);
        if (resetAt <= nowMillis) return "Resets soon";
        long minutes = Math.max(1L,
                (resetAt - nowMillis + TimeUnit.MINUTES.toMillis(1) - 1L)
                        / TimeUnit.MINUTES.toMillis(1));
        long days = minutes / TimeUnit.DAYS.toMinutes(1);
        long hours = (minutes % TimeUnit.DAYS.toMinutes(1)) / TimeUnit.HOURS.toMinutes(1);
        long remainderMinutes = minutes % TimeUnit.HOURS.toMinutes(1);
        StringBuilder copy = new StringBuilder("Resets in ");
        if (days > 0L) copy.append(days).append('d');
        if (hours > 0L) {
            if (days > 0L) copy.append(' ');
            copy.append(hours).append("hr");
        }
        if (days == 0L && remainderMinutes > 0L) {
            if (hours > 0L) copy.append(' ');
            copy.append(remainderMinutes).append(remainderMinutes == 1L ? "min" : "mins");
        }
        return copy.toString();
    }

    private static boolean isCompactViewport(DeviceParameters deviceParameters) {
        return deviceParameters != null
                && deviceParameters.getScreenWidthDp() > 0
                && deviceParameters.getScreenWidthDp() < 217;
    }

    private static boolean isStale(Context context) {
        WearSettingsState settings = WearPreferences.settingsState(context, 0L,
                WearSettingsState.SOURCE_WEAR);
        return WearGlanceFormat.isStale(WearPreferences.lastUsageAt(context),
                settings.refreshMinutes, System.currentTimeMillis());
    }

}
