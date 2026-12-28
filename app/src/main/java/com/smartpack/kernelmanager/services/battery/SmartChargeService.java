package com.smartpack.kernelmanager.services.battery;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.BatteryManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.activities.MainActivity;
import com.smartpack.kernelmanager.utils.NotificationId;
import com.smartpack.kernelmanager.utils.Prefs;
import com.smartpack.kernelmanager.utils.kernel.battery.Battery;
import com.smartpack.kernelmanager.utils.kernel.battery.BatteryMonitor;

import java.util.Locale;

/**
 * Enforces an automatic charge ceiling (Smart Charge Limiter) and updates battery drain metrics.
 */
public class SmartChargeService extends Service {

    public static final String CHANNEL_ID = "smart_charge_channel";
    public static final String KEY_ENABLED = "smart_charge_enabled";
    public static final String KEY_LIMIT = "smart_charge_limit";
    public static final String KEY_HYSTERESIS = "smart_charge_hysteresis";

    private boolean mChargingPausedByLimit;

    private final BroadcastReceiver mBatteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            evaluateBatteryIntent(intent);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
        startForegroundWithType(buildNotification("Monitoring battery limit..."));
        Intent sticky = ContextCompat.registerReceiver(this, mBatteryReceiver,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED);
        if (sticky != null) {
            evaluateBatteryIntent(sticky);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!Prefs.getBoolean(KEY_ENABLED, false, this)) {
            restoreChargingIfPaused();
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        try {
            unregisterReceiver(mBatteryReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        restoreChargingIfPaused();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void evaluateBatteryIntent(Intent intent) {
        if (intent == null) return;
        int rawLevel = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);

        int level = (rawLevel >= 0 && scale > 0) ? Math.round((rawLevel * 100f) / scale) : Battery.getBatteryLevel();
        boolean isPlugged = plugged > 0 || status == BatteryManager.BATTERY_STATUS_CHARGING;
        boolean isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING;

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        boolean screenOn = pm != null && pm.isInteractive();
        BatteryMonitor.recordSample(this, level, screenOn, isCharging);

        boolean enabled = Prefs.getBoolean(KEY_ENABLED, false, this);
        if (!enabled) {
            restoreChargingIfPaused();
            stopSelf();
            return;
        }

        int limit = Prefs.getInt(KEY_LIMIT, 80, this);
        int hysteresis = Prefs.getInt(KEY_HYSTERESIS, 5, this);
        Battery battery = Battery.getInstance(this);

        if (battery.hasUniversalChargingControl()) {
            if (isPlugged && Battery.shouldPauseCharging(true, limit, level)) {
                if (!mChargingPausedByLimit || battery.isUniversalChargingEnabled()) {
                    mChargingPausedByLimit = true;
                    battery.setUniversalChargingEnabled(false, null);
                }
            } else if (mChargingPausedByLimit && (!isPlugged || Battery.shouldResumeCharging(true, limit, hysteresis, level))) {
                mChargingPausedByLimit = false;
                battery.setUniversalChargingEnabled(true, null);
            }
        }

        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            String statusText = mChargingPausedByLimit
                    ? String.format(Locale.US, "%d%% • Charging paused at %d%% limit", level, limit)
                    : String.format(Locale.US, "%d%% • Target limit: %d%% (%.2f W)",
                    level, limit, battery.getPowerWatts());
            nm.notify(NotificationId.SMART_CHARGE, buildNotification(statusText));
        }
    }

    private void restoreChargingIfPaused() {
        if (mChargingPausedByLimit) {
            mChargingPausedByLimit = false;
            Battery battery = Battery.getInstance(this);
            if (battery.hasUniversalChargingControl()) {
                battery.setUniversalChargingEnabled(true, null);
            }
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, getString(R.string.smart_charge_limit), NotificationManager.IMPORTANCE_LOW);
            channel.setSound(null, null);
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.createNotificationChannel(channel);
            }
        }
    }

    private void startForegroundWithType(Notification notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NotificationId.SMART_CHARGE, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NotificationId.SMART_CHARGE, notification);
        }
    }

    private Notification buildNotification(String text) {
        Intent launch = new Intent(this, MainActivity.class);
        PendingIntent pending = PendingIntent.getActivity(this, 0, launch,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(getString(R.string.smart_charge_limit))
                .setContentText(text)
                .setSmallIcon(R.drawable.ic_battery)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pending)
                .build();
    }
}
