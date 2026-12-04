package com.gathin.tvhome;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Forest Sage Material 3 Quick Settings Side Sheet.
 * Opened from the Home Settings button (settings_button_panel=true) or the remote Settings key.
 */
public final class QuickSettingsActivity extends Activity {

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_quick_settings);
        findViewById(R.id.scrim).setOnClickListener(v -> finish());

        LinearLayout rows = findViewById(R.id.rows);

        String ssid = currentWifiSsid();
        addRow(rows, R.drawable.ic_wifi, "Wi-Fi", ssid,
                SystemSettings.intent(this, Settings.ACTION_WIFI_SETTINGS));

        addRow(rows, R.drawable.ic_bluetooth, "Bluetooth & remotes", "",
                new Intent("com.android.tv.settings.ACCESSORIES_CONNECTED_DEVICES"),
                new Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
                SystemSettings.intent(this, Settings.ACTION_SETTINGS));

        addRow(rows, R.drawable.ic_picture, "Picture", "",
                SystemSettings.displayIntent(this));

        addRow(rows, R.drawable.ic_sound, "Sound", "",
                new Intent(Settings.ACTION_SOUND_SETTINGS));

        addRow(rows, R.drawable.ic_timer, "Sleep timer", "",
                new Intent("com.android.tv.settings.SLEEP_TIMER"));

        addActionRow(rows, R.drawable.ic_restart, "Power Off / Restart", "", () -> {
            if (!HomeKeyService.openPowerDialog()) {
                try {
                    startActivity(new Intent("com.android.tv.settings.DEVICES").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (ActivityNotFoundException | SecurityException e) {
                    Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
                }
            }
            finish();
        });

        addRow(rows, R.drawable.ic_settings, "All TV settings", "",
                SystemSettings.intent(this, Settings.ACTION_SETTINGS));

        addRow(rows, R.drawable.ic_home_settings, "Launcher settings", "",
                new Intent(this, MainActivity.class).setAction(MainActivity.ACTION_LAUNCHER_SETTINGS));

        if (rows.getChildCount() > 0) {
            rows.getChildAt(0).requestFocus();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        finish();
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onPause() {
        super.onPause();
        finish();
        overridePendingTransition(0, 0);
    }

    private String currentWifiSsid() {
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                WifiInfo info = wm.getConnectionInfo();
                if (info != null && info.getSSID() != null) {
                    String s = info.getSSID().replace("\"", "");
                    if (!s.isEmpty() && !"<unknown ssid>".equals(s)) return s;
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    private void addRow(LinearLayout rows, int iconRes, String title, String hint, Intent... targets) {
        addActionRow(rows, iconRes, title, hint, () -> {
            boolean launched = false;
            for (Intent target : targets) {
                if (target == null) continue;
                try {
                    startActivity(new Intent(target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    launched = true;
                    break;
                } catch (ActivityNotFoundException | SecurityException ignored) {
                }
            }
            if (!launched) {
                Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
            }
            finish();
        });
    }

    private void addActionRow(LinearLayout rows, int iconRes, String title, String hint, Runnable action) {
        View row = getLayoutInflater().inflate(R.layout.item_quick_row, rows, false);
        ImageView icon = row.findViewById(R.id.qsIcon);
        TextView tvTitle = row.findViewById(R.id.qsTitle);
        TextView tvHint = row.findViewById(R.id.qsHint);

        icon.setImageResource(iconRes);
        tvTitle.setText(title);
        if (hint != null && !hint.isEmpty()) {
            tvHint.setText(hint);
            tvHint.setVisibility(View.VISIBLE);
        } else {
            tvHint.setVisibility(View.GONE);
        }

        Runnable styleUnfocused = () -> {
            icon.setColorFilter(0xFFB2BDB5);
            tvTitle.setTextColor(0xFFE2E6E3);
            tvHint.setTextColor(0xFFB2BDB5);
        };
        Runnable styleFocused = () -> {
            icon.setColorFilter(0xFF0B331C);
            tvTitle.setTextColor(0xFF0B331C);
            tvHint.setTextColor(0xFF1A472A);
        };
        styleUnfocused.run();

        row.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) styleFocused.run();
            else styleUnfocused.run();
        });

        row.setOnClickListener(v -> action.run());
        rows.addView(row);
    }
}
