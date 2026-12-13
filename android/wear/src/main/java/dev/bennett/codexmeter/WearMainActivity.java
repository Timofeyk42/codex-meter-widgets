package dev.bennett.codexmeter;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateUtils;
import android.view.InputDevice;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import com.google.android.gms.wearable.DataClient;
import com.google.android.gms.wearable.DataEvent;
import com.google.android.gms.wearable.DataEventBuffer;
import com.google.android.gms.wearable.Wearable;
import dev.bennett.codexmeter.wear.WearProvidersState;
import dev.bennett.codexmeter.wear.WearSettingsState;
import dev.bennett.codexmeter.wear.WearSyncPaths;
import dev.bennett.codexmeter.wear.WearSyncStatus;
import java.util.List;
import java.util.concurrent.TimeUnit;

public final class WearMainActivity extends Activity implements DataClient.OnDataChangedListener {
    private static final int REQUEST_NOTIFICATIONS = 8714;
    private ScrollView scroll;
    private DashboardPalette palette;
    private TextView shortReset;
    private TextView longReset;
    private TextView secondaryLabel;
    private ProgressBar shortProgress;
    private ProgressBar longProgress;
    private View longCard;
    private final Runnable meterTick = new Runnable() {
        @Override public void run() {
            renderMeters(WearPreferences.loadSnapshot(WearMainActivity.this),
                    System.currentTimeMillis());
            scroll.postDelayed(this, 15_000L);
        }
    };
    private TextView accountValue;
    private TextView creditsValue;
    private TextView fiveHourValue;
    private TextView primaryLabel;
    private ImageView providerIcon;
    private TextView providersHeader;
    private TextView providersHint;
    private LinearLayout providersList;
    private TextView title;
    private TextView statusValue;
    private Button toggleMonitorButton;
    private TextView weeklyValue;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_wear_main);
        scroll = findViewById(R.id.dashboard_scroll);
        shortReset = findViewById(R.id.short_reset);
        longReset = findViewById(R.id.long_reset);
        shortProgress = findViewById(R.id.short_progress);
        longProgress = findViewById(R.id.long_progress);
        secondaryLabel = findViewById(R.id.secondary_label);
        longCard = findViewById(R.id.long_card);
        accountValue = findViewById(R.id.account_value);
        creditsValue = findViewById(R.id.credits_value);
        fiveHourValue = findViewById(R.id.five_hour_value);
        primaryLabel = findViewById(R.id.primary_label);
        providerIcon = findViewById(R.id.provider_icon);
        providersHeader = findViewById(R.id.providers_header);
        providersHint = findViewById(R.id.providers_hint);
        providersList = findViewById(R.id.providers_list);
        title = findViewById(R.id.title);
        weeklyValue = findViewById(R.id.weekly_value);
        statusValue = findViewById(R.id.status_value);
        toggleMonitorButton = findViewById(R.id.toggle_monitor_button);
        findViewById(R.id.refresh_button).setOnClickListener(view -> {
            WearPhoneSync.sendMessageToPhone(this, WearSyncPaths.MSG_REFRESH);
            statusValue.setText(R.string.wear_refresh_requested);
        });
        toggleMonitorButton.setOnClickListener(view -> toggleMonitor());
        findViewById(R.id.settings_button)
                .setOnClickListener(view -> startActivity(new Intent(this,
                        WearSettingsActivity.class)));
        applyPalette();
        refreshUi();
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        // Route the crown directly to the platform scroller, even after a button gains focus.
        if (scroll != null && event.getActionMasked() == MotionEvent.ACTION_SCROLL
                && event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)
                && scroll.onGenericMotionEvent(event)) {
            return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyPalette();
        refreshUi();
        scroll.postDelayed(meterTick, 15_000L);
        WearPhoneSync.syncFromPhone(this, this::refreshUi);
        Wearable.getNodeClient(this).getConnectedNodes()
                .addOnSuccessListener(nodes -> {
                    WearPreferences.markConnected(this, nodes != null && !nodes.isEmpty());
                    refreshUi();
                });
    }

    @Override
    protected void onPause() {
        scroll.removeCallbacks(meterTick);
        super.onPause();
    }

    @Override
    protected void onStart() {
        super.onStart();
        Wearable.getDataClient(this).addListener(this);
    }

    @Override
    protected void onStop() {
        Wearable.getDataClient(this).removeListener(this);
        super.onStop();
    }

    @Override
    public void onDataChanged(DataEventBuffer dataEvents) {
        for (DataEvent event : dataEvents) {
            if (event.getType() == DataEvent.TYPE_CHANGED && event.getDataItem() != null) {
                WearPhoneSync.applyDataItem(this, event.getDataItem());
            }
        }
        refreshUi();
    }

    private void toggleMonitor() {
        if (WearOngoingMonitor.isActive(this)) {
            WearOngoingMonitor.stop(this, true);
        } else {
            if (!WearOngoingMonitor.canPostNotifications(this)) {
                requestNotificationPermission();
                return;
            }
            startMonitor();
        }
        refreshUi();
    }

    private void startMonitor() {
        WearPreferences.setMonitorActive(this, true);
        WearPhoneSync.pushSettings(this);
        WearPhoneSync.sendMessageToPhone(this, WearSyncPaths.MSG_START_MONITOR);
        if (!WearOngoingMonitor.start(this)) {
            statusValue.setText(R.string.wear_monitor_waiting);
        }
    }

    private void refreshUi() {
        UsageSnapshot snapshot = WearPreferences.loadSnapshot(this);
        long now = System.currentTimeMillis();
        String providerId = WearPreferences.selectedProviderId(this);
        String providerName = WearPreferences.selectedProviderName(this);
        title.setText(providerName);
        providerIcon.setImageResource(WearProviderIcons.forId(providerId));
        renderMeters(snapshot, now);
        accountValue.setText(accountText(snapshot, providerName));
        accountValue.setVisibility(snapshot == null ? View.GONE : View.VISIBLE);
        String details = snapshot != null && snapshot.resetCreditsAvailable >= 0
                ? getResources().getQuantityString(R.plurals.dashboard_reset_credits,
                        snapshot.resetCreditsAvailable, snapshot.resetCreditsAvailable)
                : "";
        WearSettingsState settings = WearPreferences.settingsState(this, 0L,
                WearSettingsState.SOURCE_WEAR);
        String pace = "";
        if (settings.usagePaceEnabled) {
            switch (UsagePace.mostAcceleratedWindow(snapshot, now, settings.usagePaceSensitivity)) {
                case UsagePace.WINDOW_FIVE_HOUR: pace = getString(R.string.dashboard_fast_short); break;
                case UsagePace.WINDOW_WEEKLY: pace = getString(R.string.dashboard_fast_week); break;
                case UsagePace.WINDOW_MONTHLY: pace = getString(R.string.dashboard_fast_month); break;
                default: break;
            }
        }
        if (!pace.isEmpty()) {
            details = details.isEmpty() ? pace : details + " · " + pace;
        }
        creditsValue.setText(details);
        creditsValue.setVisibility(details.isEmpty() ? View.GONE : View.VISIBLE);
        toggleMonitorButton.setText(WearOngoingMonitor.isActive(this)
                ? R.string.wear_stop_monitor : R.string.wear_start_monitor);
        statusValue.setText(statusText());
        renderProviders(providerId, now);
    }

    private void renderMeters(UsageSnapshot snapshot, long now) {
        List<WatchMeters.Meter> meters = WatchMeters.all(snapshot, now);
        WatchMeters.Meter first = meters.isEmpty() ? null : meters.get(0);
        WatchMeters.Meter second = meters.size() > 1 ? meters.get(1) : null;
        long observed = snapshot == null ? 0L : snapshot.fetchedAtMillis;
        bindMeter(first, R.string.tile_overview_5h, observed, now,
                primaryLabel, fiveHourValue, shortReset, shortProgress);
        longCard.setVisibility(second != null || first == null ? View.VISIBLE : View.GONE);
        bindMeter(second, R.string.tile_overview_week, observed, now,
                secondaryLabel, weeklyValue, longReset, longProgress);
    }

    private String meterLabel(WatchMeters.Meter meter, int fallback) {
        if (meter == null) return getString(fallback);
        switch (meter.kind) {
            case WatchMeters.KIND_WEEKLY: return getString(R.string.tile_overview_week);
            case WatchMeters.KIND_MONTHLY: return getString(R.string.tile_overview_month);
            case WatchMeters.KIND_SHORT:
                long seconds = meter.window.windowSeconds;
                if (seconds <= 0L) return getString(R.string.dashboard_current);
                long hours = Math.max(1L, Math.round(seconds / 3600.0));
                if (hours == 5L) return getString(R.string.tile_overview_5h);
                if (hours >= 20L) return getString(R.string.tile_overview_day);
                return getString(R.string.tile_overview_hours_count, hours);
            default: return meter.label;
        }
    }

    private String providerSummary(UsageSnapshot usage, long now) {
        List<WatchMeters.Meter> meters = WatchMeters.all(usage, now);
        if (meters.isEmpty()) return getString(R.string.wear_provider_waiting);
        WatchMeters.Meter first = meters.get(0);
        String summary = meterLabel(first, R.string.tile_overview_5h) + " "
                + WearGlanceFormat.remainingPercentText(first.window);
        if (meters.size() < 2) return summary;
        WatchMeters.Meter second = meters.get(1);
        return summary + " · " + meterLabel(second, R.string.tile_overview_week) + " "
                + WearGlanceFormat.remainingPercentText(second.window);
    }

    private void bindMeter(WatchMeters.Meter meter, int fallback, long observed, long now,
            TextView label, TextView percent, TextView reset, ProgressBar progress) {
        UsageWindow window = WatchMeters.window(meter);
        label.setText(meterLabel(meter, fallback));
        percent.setText(window == null ? "—" : WearGlanceFormat.remainingPercentText(window));
        reset.setText(resetText(window, observed, now));
        progress.setProgress(window == null ? 0 : window.remainingPercent());
    }

    private String resetText(UsageWindow window, long observed, long now) {
        if (WearGlanceFormat.isIdleFiveHour(window)) return "5:00";
        if (window == null || !window.showsResetCountdown()) return "—";
        long at = window.effectiveResetAtMillis(observed);
        if (at <= 0L) return "—";
        long left = at - now;
        if (left <= 0L) return getString(R.string.tile_overview_reset_soon);
        long minutes = 1L + (left - 1L) / TimeUnit.MINUTES.toMillis(1);
        if (minutes < 60L) return getString(R.string.tile_overview_minutes, minutes);
        if (minutes < 1440L) {
            return getString(R.string.tile_overview_clock, minutes / 60L, minutes % 60L);
        }
        long hours = minutes / 60L;
        return hours % 24L == 0L ? getString(R.string.tile_overview_days, hours / 24L)
                : getString(R.string.tile_overview_days_hours, hours / 24L, hours % 24L);
    }

    private void applyPalette() {
        palette = new DashboardPalette();
        scroll.setBackgroundColor(Color.BLACK);
        findViewById(R.id.short_card).setBackground(palette.shape(palette.shortCard, 23));
        longCard.setBackground(palette.shape(palette.week, 23));
        for (TextView view : new TextView[] {primaryLabel, fiveHourValue, shortReset}) {
            view.setTextColor(palette.onShort);
        }
        for (TextView view : new TextView[] {secondaryLabel, weeklyValue, longReset}) {
            view.setTextColor(palette.onWeek);
        }
        for (TextView view : new TextView[] {statusValue, accountValue, creditsValue, providersHint}) {
            view.setTextColor(palette.muted);
        }
        title.setTextColor(palette.onSurface);
        providersHeader.setTextColor(palette.onSurface);
        shortProgress.setProgressTintList(ColorStateList.valueOf(palette.onShort));
        shortProgress.setProgressBackgroundTintList(ColorStateList.valueOf(
                (palette.onShort & 0x00ffffff) | 0x52000000));
        longProgress.setProgressTintList(ColorStateList.valueOf(palette.onWeek));
        longProgress.setProgressBackgroundTintList(ColorStateList.valueOf(
                (palette.onWeek & 0x00ffffff) | 0x52000000));
        Button refresh = findViewById(R.id.refresh_button);
        refresh.setBackground(palette.action(palette.primary, palette.onPrimary));
        refresh.setTextColor(palette.onPrimary);
        for (Button button : new Button[] {toggleMonitorButton, findViewById(R.id.settings_button)}) {
            button.setBackground(palette.action(palette.surface, palette.onSurface));
            button.setTextColor(palette.onSurface);
        }
    }

    private final class DashboardPalette {
        // Use the same Android color roles as the Wear Material 3 dynamic color scheme.
        final int primary = role(android.R.color.system_primary_fixed, 0xffc4c6ff);
        final int onPrimary = role(android.R.color.system_on_primary_fixed, 0xff252456);
        final int shortCard = role(android.R.color.system_primary_container_dark, 0xff414277);
        final int onShort = role(android.R.color.system_on_primary_container_dark, 0xffe2e0ff);
        final int week = role(android.R.color.system_secondary_container_dark, 0xff404456);
        final int onWeek = role(android.R.color.system_on_secondary_container_dark, 0xffdce2f9);
        final int surface = role(android.R.color.system_surface_container_high_dark, 0xff252631);
        final int onSurface = role(android.R.color.system_on_surface_dark, 0xffe5e3ee);
        final int muted = role(android.R.color.system_on_surface_variant_dark, 0xffc6c5d0);

        int role(int resource, int fallback) {
            return Build.VERSION.SDK_INT >= 34 ? getColor(resource) : fallback;
        }

        GradientDrawable shape(int color, int radiusDp) {
            GradientDrawable drawable = new GradientDrawable();
            drawable.setColor(color);
            drawable.setCornerRadius(radiusDp * getResources().getDisplayMetrics().density);
            return drawable;
        }

        RippleDrawable action(int color, int ink) {
            int pressed = (ink & 0x00ffffff) | 0x33000000;
            ColorStateList ripple = new ColorStateList(
                    new int[][] {{android.R.attr.state_focused}, {}},
                    new int[] {pressed, pressed});
            return new RippleDrawable(ripple, shape(color, 28), shape(Color.WHITE, 28));
        }
    }

    /**
     * Plan badge for the followed provider; "Claude Code usage" when it reports no plan, and
     * "Sign in on phone" when it is signed out there.
     */
    private String accountText(UsageSnapshot snapshot, String providerName) {
        if (!WearPreferences.isSelectedSignedIn(this)) {
            return getString(R.string.wear_provider_signed_out);
        }
        if (snapshot != null && snapshot.allowed && !snapshot.limitReached
                && snapshot.planType.trim().isEmpty()) {
            return getString(R.string.wear_provider_usage, providerName);
        }
        if (snapshot == null) return getString(R.string.wear_provider_waiting);
        if (!snapshot.allowed) return getString(R.string.dashboard_unavailable);
        if (snapshot.limitReached) return getString(R.string.dashboard_limit_reached);
        return getString(R.string.dashboard_plan, snapshot.planType.trim());
    }

    /**
     * Every provider the phone shows, so the watch can switch between them. Hidden when the
     * phone has only one (or is an older build that sends Codex alone).
     */
    private void renderProviders(String selectedId, long now) {
        WearProvidersState state = WearPreferences.providersState(this);
        boolean show = state != null && state.providers.size() > 1;
        providersHeader.setVisibility(show ? View.VISIBLE : View.GONE);
        providersHint.setVisibility(show ? View.VISIBLE : View.GONE);
        providersList.setVisibility(show ? View.VISIBLE : View.GONE);
        providersList.removeAllViews();
        if (!show) return;
        LayoutInflater inflater = LayoutInflater.from(this);
        for (WearProvidersState.Entry entry : state.providers) {
            View row = inflater.inflate(R.layout.wear_provider_row, providersList, false);
            ((ImageView) row.findViewById(R.id.provider_row_icon))
                    .setImageResource(WearProviderIcons.forId(entry.id));
            ((TextView) row.findViewById(R.id.provider_row_name)).setText(entry.displayName);
            UsageSnapshot usage = WearPreferences.CODEX_ID.equals(entry.id)
                    && WearPreferences.loadCodexSnapshot(this) != null
                    ? WearPreferences.loadCodexSnapshot(this) : entry.snapshot;
            String summary = !entry.signedIn ? getString(R.string.wear_provider_signed_out)
                    : usage == null ? getString(R.string.wear_provider_waiting)
                    : providerSummary(usage, now);
            boolean selected = entry.id.equals(selectedId);
            ((TextView) row.findViewById(R.id.provider_row_summary)).setText(selected
                    ? getString(R.string.wear_provider_following, summary) : summary);
            row.setSelected(selected);
            row.setFocusable(true);
            row.setBackground(palette.action(selected ? palette.week : palette.surface,
                    selected ? palette.onWeek : palette.onSurface));
            ((TextView) row.findViewById(R.id.provider_row_name))
                    .setTextColor(selected ? palette.onWeek : palette.onSurface);
            ((TextView) row.findViewById(R.id.provider_row_summary))
                    .setTextColor(selected ? palette.onWeek : palette.muted);
            row.setContentDescription(entry.displayName + ", " + summary);
            row.setOnClickListener(view -> {
                WearPreferences.setWatchProvider(this, entry.id);
                WearOngoingMonitor.updateFromSnapshot(this, WearPreferences.loadSnapshot(this));
                refreshUi();
            });
            providersList.addView(row);
        }
    }

    private String statusText() {
        if (!WearPreferences.isConnected(this)) {
            return getString(R.string.wear_waiting_phone);
        }
        WearSyncStatus status = WearPreferences.syncStatus(this);
        if (!WearPreferences.isSelectedSignedIn(this)) {
            return getString(R.string.wear_sign_in_phone);
        }
        if (status.refreshInProgress) return getString(R.string.wear_refreshing);
        String error = WearPreferences.selectedError(this);
        if (!error.isEmpty()) {
            return getString(R.string.wear_refresh_failed, error);
        }
        if (!WearPreferences.hasSyncedUsage(this)) {
            return getString(R.string.wear_waiting_sync);
        }
        if (WearPreferences.isMonitorDesired(this)
                && !WearOngoingMonitor.canPostNotifications(this)) {
            return getString(R.string.wear_enable_notifications);
        }
        long last = WearPreferences.lastUsageAt(this);
        String ago = last <= 0L ? getString(R.string.wear_waiting_sync) : DateUtils.getRelativeTimeSpanString(
                last, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString();
        WearSettingsState settings = WearPreferences.settingsState(this, 0L,
                WearSettingsState.SOURCE_WEAR);
        if (WearGlanceFormat.isStale(last, settings.refreshMinutes,
                System.currentTimeMillis())) {
            return getString(R.string.wear_stale_updated, ago);
        }
        return getString(R.string.wear_phone_updated, ago);
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS},
                    REQUEST_NOTIFICATIONS);
        } else {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
            int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_NOTIFICATIONS) return;
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startMonitor();
        }
        refreshUi();
    }
}
