package com.smartpack.kernelmanager.tiles;

import android.annotation.TargetApi;
import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.services.overlay.PerformanceOverlayService;
import com.smartpack.kernelmanager.utils.Prefs;
import com.smartpack.kernelmanager.utils.Utils;

/**
 * Android Quick Settings tile toggling the Floating Performance Monitor HUD overlay.
 */
@TargetApi(Build.VERSION_CODES.N)
public class OverlayTile extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileUi(Utils.isServiceRunning(PerformanceOverlayService.class, this));
    }

    @Override
    public void onClick() {
        super.onClick();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            Intent permIntent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            permIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                PendingIntent pending = PendingIntent.getActivity(this, 0, permIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                startActivityAndCollapse(pending);
            } else {
                startActivityAndCollapse(permIntent);
            }
            return;
        }

        boolean running = Utils.isServiceRunning(PerformanceOverlayService.class, this);
        Intent svc = new Intent(this, PerformanceOverlayService.class);
        if (running) {
            Prefs.saveBoolean(PerformanceOverlayService.KEY_ENABLED, false, this);
            stopService(svc);
            updateTileUi(false);
        } else {
            Prefs.saveBoolean(PerformanceOverlayService.KEY_ENABLED, true, this);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(svc);
            } else {
                startService(svc);
            }
            updateTileUi(true);
        }
    }

    private void updateTileUi(boolean active) {
        Tile tile = getQsTile();
        if (tile == null) return;
        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_dashboard));
        tile.setLabel(getString(R.string.performance_overlay));
        tile.setState(active ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.updateTile();
    }
}
