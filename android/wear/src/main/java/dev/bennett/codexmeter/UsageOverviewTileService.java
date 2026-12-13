package dev.bennett.codexmeter;

import android.os.SystemClock;
import android.util.Log;
import androidx.wear.protolayout.DeviceParametersBuilders.DeviceParameters;
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement;
import androidx.wear.protolayout.ProtoLayoutScope;
import dev.bennett.codexmeter.wear.WearSyncPaths;

public final class UsageOverviewTileService extends CodexTileService {
    static final String REFRESH_CLICK_ID = "codex_overview_refresh";
    private static long lastRefreshTap = -1L;

    @Override
    protected void onTileClick(String clickableId) {
        if (!REFRESH_CLICK_ID.equals(clickableId)) return;
        long now = SystemClock.elapsedRealtime();
        if (lastRefreshTap >= 0L && now - lastRefreshTap < 3000L) return;
        lastRefreshTap = now;
        Log.d("UsageOverviewTile", "Requesting phone refresh from tile");
        WearPhoneSync.sendMessageToPhone(this, WearSyncPaths.MSG_REFRESH);
    }

    @Override
    protected LayoutElement tileLayout(DeviceParameters deviceParameters, ProtoLayoutScope scope) {
        return CodexTileLayouts.overview(this, deviceParameters, scope);
    }
}
