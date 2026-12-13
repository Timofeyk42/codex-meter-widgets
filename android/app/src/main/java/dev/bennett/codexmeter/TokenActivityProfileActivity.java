package dev.bennett.codexmeter;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.NumberFormat;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public final class TokenActivityProfileActivity extends Activity {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private Button refresh;
    private TextView status;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        int pad = Math.round(32 * getResources().getDisplayMetrics().density);
        content.setPadding(pad, pad, pad, pad);
        content.setBackgroundColor(getColor(R.color.meter_home_base));
        TextView title = new TextView(this);
        title.setText(R.string.token_activity_name);
        title.setTextSize(28);
        title.setTextColor(getColor(R.color.meter_home_ink));
        content.addView(title);
        TextView help = new TextView(this);
        help.setText(R.string.token_activity_help);
        help.setTextSize(16);
        help.setTextColor(getColor(R.color.meter_home_secondary));
        help.setPadding(0, pad / 2, 0, pad / 2);
        content.addView(help);
        status = new TextView(this);
        status.setTextColor(getColor(R.color.meter_home_ink));
        content.addView(status);
        refresh = new Button(this);
        refresh.setText(R.string.token_activity_refresh);
        refresh.setOnClickListener(v -> {
            if (!SecureTokenStore.isSignedIn(this, UsageProvider.CODEX)) {
                startActivity(new Intent(this, MainActivity.class)
                        .putExtra(MainActivity.EXTRA_PROVIDER, UsageProvider.CODEX.id));
                return;
            }
            refresh.setEnabled(false);
            IO.execute(() -> {
                boolean ok = TokenActivityHistory.refresh(getApplicationContext(), true);
                runOnUiThread(() -> {
                    TokenActivityWidget.updateAll(this, AppWidgetManager.getInstance(this));
                    if (isDestroyed()) return;
                    refresh.setEnabled(true);
                    showHistory();
                    if (!ok) status.append("\n" + getString(R.string.token_activity_error));
                });
            });
        });
        content.addView(refresh);
        setContentView(content);
    }

    @Override protected void onResume() {
        super.onResume();
        showHistory();
        refresh.setText(SecureTokenStore.isSignedIn(this, UsageProvider.CODEX)
                ? R.string.token_activity_refresh : R.string.token_activity_signin);
    }

    private void showHistory() {
        TokenActivityHistory.Snapshot profile = TokenActivityHistory.load(this);
        if (!SecureTokenStore.isSignedIn(this, UsageProvider.CODEX)) {
            status.setText(R.string.token_activity_signed_out);
        } else if (profile == null) {
            status.setText(R.string.token_activity_empty);
        } else if (profile.days.isEmpty()) {
            status.setText(R.string.token_activity_no_days);
        } else {
            long active = profile.days.values().stream().filter(n -> n > 0).count();
            status.setText(getString(R.string.token_activity_loaded, profile.days.lastKey().toString(),
                    NumberFormat.getIntegerInstance().format(active)));
        }
    }
}
