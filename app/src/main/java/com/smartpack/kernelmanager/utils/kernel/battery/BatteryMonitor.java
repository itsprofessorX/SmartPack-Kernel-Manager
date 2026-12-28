package com.smartpack.kernelmanager.utils.kernel.battery;

import android.content.Context;
import android.os.SystemClock;

import com.smartpack.kernelmanager.utils.Prefs;

import java.util.Locale;

/**
 * Lightweight persisted battery drain rate and session estimator (Screen-On vs Screen-Off %/hr).
 */
public final class BatteryMonitor {

    private static final String KEY_SCREEN_ON_MS = "bat_mon_screen_on_ms";
    private static final String KEY_SCREEN_OFF_MS = "bat_mon_screen_off_ms";
    private static final String KEY_SCREEN_ON_DROP = "bat_mon_screen_on_drop";
    private static final String KEY_SCREEN_OFF_DROP = "bat_mon_screen_off_drop";
    private static final String KEY_LAST_TS = "bat_mon_last_ts";
    private static final String KEY_LAST_LEVEL = "bat_mon_last_level";
    private static final String KEY_LAST_SCREEN_ON = "bat_mon_last_screen_on";

    private BatteryMonitor() {
    }

    public static synchronized void recordSample(Context context, int level, boolean screenOn, boolean charging) {
        if (context == null || level < 0 || level > 100) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        long lastTs = Prefs.getLong(KEY_LAST_TS, 0L, context);
        int lastLevel = Prefs.getInt(KEY_LAST_LEVEL, -1, context);
        boolean wasScreenOn = Prefs.getBoolean(KEY_LAST_SCREEN_ON, screenOn, context);

        if (lastTs > 0 && now > lastTs && lastLevel >= 0 && !charging) {
            long deltaMs = now - lastTs;
            // Ignore unrealistically huge jumps (> 24h) in a single sample
            if (deltaMs > 0 && deltaMs < 86_400_000L) {
                int drop = Math.max(0, lastLevel - level);
                if (wasScreenOn) {
                    Prefs.saveLong(KEY_SCREEN_ON_MS, Prefs.getLong(KEY_SCREEN_ON_MS, 0L, context) + deltaMs, context);
                    Prefs.saveInt(KEY_SCREEN_ON_DROP, Prefs.getInt(KEY_SCREEN_ON_DROP, 0, context) + drop, context);
                } else {
                    Prefs.saveLong(KEY_SCREEN_OFF_MS, Prefs.getLong(KEY_SCREEN_OFF_MS, 0L, context) + deltaMs, context);
                    Prefs.saveInt(KEY_SCREEN_OFF_DROP, Prefs.getInt(KEY_SCREEN_OFF_DROP, 0, context) + drop, context);
                }
            }
        }

        Prefs.saveLong(KEY_LAST_TS, now, context);
        Prefs.saveInt(KEY_LAST_LEVEL, level, context);
        Prefs.saveBoolean(KEY_LAST_SCREEN_ON, screenOn, context);
    }

    public static synchronized void reset(Context context, int currentLevel, boolean screenOn) {
        if (context == null) return;
        Prefs.saveLong(KEY_SCREEN_ON_MS, 0L, context);
        Prefs.saveLong(KEY_SCREEN_OFF_MS, 0L, context);
        Prefs.saveInt(KEY_SCREEN_ON_DROP, 0, context);
        Prefs.saveInt(KEY_SCREEN_OFF_DROP, 0, context);
        Prefs.saveLong(KEY_LAST_TS, SystemClock.elapsedRealtime(), context);
        Prefs.saveInt(KEY_LAST_LEVEL, currentLevel, context);
        Prefs.saveBoolean(KEY_LAST_SCREEN_ON, screenOn, context);
    }

    public static double computeRatePerHour(int percentDrop, long elapsedMs) {
        if (elapsedMs < 60_000L || percentDrop <= 0) {
            return 0.0;
        }
        double hours = elapsedMs / 3_600_000.0;
        return percentDrop / hours;
    }

    public static String getDrainSummary(Context context) {
        long onMs = Prefs.getLong(KEY_SCREEN_ON_MS, 0L, context);
        long offMs = Prefs.getLong(KEY_SCREEN_OFF_MS, 0L, context);
        int onDrop = Prefs.getInt(KEY_SCREEN_ON_DROP, 0, context);
        int offDrop = Prefs.getInt(KEY_SCREEN_OFF_DROP, 0, context);

        double onRate = computeRatePerHour(onDrop, onMs);
        double offRate = computeRatePerHour(offDrop, offMs);

        return String.format(Locale.US,
                "Active (Screen On): %s\nIdle (Screen Off): %s",
                onMs >= 60_000L ? String.format(Locale.US, "%.2f%%/hr (-%d%%)", onRate, onDrop) : "Collecting...",
                offMs >= 60_000L ? String.format(Locale.US, "%.2f%%/hr (-%d%%)", offRate, offDrop) : "Collecting...");
    }

    public static String formatEta(int level, int currentMaAbs, boolean charging, int designCapacityMah) {
        if (currentMaAbs < 20 || designCapacityMah <= 0 || level < 0 || level > 100) {
            return "";
        }
        double remainingMah = charging
                ? designCapacityMah * ((100 - level) / 100.0)
                : designCapacityMah * (level / 100.0);
        if (remainingMah <= 0) return "";
        int totalMinutes = (int) Math.round((remainingMah / currentMaAbs) * 60.0);
        if (totalMinutes <= 0 || totalMinutes > 14400) return "";
        int hrs = totalMinutes / 60;
        int mins = totalMinutes % 60;
        return hrs > 0
                ? String.format(Locale.US, "%dh %02dm", hrs, mins)
                : String.format(Locale.US, "%dm", mins);
    }
}
