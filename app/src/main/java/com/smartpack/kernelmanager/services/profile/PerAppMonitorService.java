package com.smartpack.kernelmanager.services.profile;

import android.app.AppOpsManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.Process;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.activities.MainActivity;
import com.smartpack.kernelmanager.database.tools.profiles.PerAppProfiles;
import com.smartpack.kernelmanager.utils.NotificationId;
import com.smartpack.kernelmanager.utils.Prefs;
import com.smartpack.kernelmanager.utils.root.RootUtils;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight foreground monitor applying linked kernel profiles when mapped apps come to foreground.
 */
public class PerAppMonitorService extends Service {

    public static final String CHANNEL_ID = "per_app_profile_channel";
    public static final String KEY_ENABLED = "per_app_profiles_enabled";
    public static final String KEY_DEFAULT_PROFILE = "per_app_default_profile";

    private static final Pattern DUMPSYS_PKG_PATTERN =
            Pattern.compile("(?:mResumedActivity|topResumedActivity|mCurrentFocus)[:=].*?\\s([a-zA-Z0-9._]+)/(?:[^\\s}]+)");

    private ScheduledExecutorService mScheduler;
    private ScheduledFuture<?> mPollTask;
    private volatile boolean mScreenInteractive = true;
    private String mLastPackage = "";
    private String mActiveProfile = "";

    private final BroadcastReceiver mScreenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                mScreenInteractive = false;
            } else if (Intent.ACTION_SCREEN_ON.equals(intent.getAction())) {
                mScreenInteractive = true;
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
        startForegroundWithType(buildNotification(getString(R.string.per_app_monitoring)));

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        mScreenInteractive = pm == null || pm.isInteractive();

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        ContextCompat.registerReceiver(this, mScreenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);

        mScheduler = Executors.newSingleThreadScheduledExecutor();
        mPollTask = mScheduler.scheduleWithFixedDelay(this::pollForegroundApp, 1, 2, TimeUnit.SECONDS);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!Prefs.getBoolean(KEY_ENABLED, false, this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        if (mPollTask != null) {
            mPollTask.cancel(true);
        }
        if (mScheduler != null) {
            mScheduler.shutdownNow();
        }
        try {
            unregisterReceiver(mScreenReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void pollForegroundApp() {
        try {
            if (!Prefs.getBoolean(KEY_ENABLED, false, this)) {
                stopSelf();
                return;
            }
            if (!mScreenInteractive) {
                return;
            }

            String foregroundPkg = detectForegroundPackage();
            if (foregroundPkg == null || foregroundPkg.isEmpty() || foregroundPkg.equals(mLastPackage)) {
                return;
            }
            mLastPackage = foregroundPkg;

            String mapped = PerAppProfiles.getProfileForPackage(this, foregroundPkg);
            String targetProfile = mapped != null ? mapped : Prefs.getString(KEY_DEFAULT_PROFILE, "", this);
            if (targetProfile == null || targetProfile.isEmpty() || targetProfile.equals(mActiveProfile)) {
                return;
            }

            if (PerAppProfiles.applyProfileByName(this, targetProfile)) {
                mActiveProfile = targetProfile;
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) {
                    nm.notify(NotificationId.PER_APP_MONITOR,
                            buildNotification(targetProfile + " • " + foregroundPkg));
                }
            }
        } catch (Exception ignored) {
        }
    }

    private String detectForegroundPackage() {
        if (hasUsageStatsPermission(this)) {
            UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm != null) {
                long end = System.currentTimeMillis();
                long begin = end - 10_000L;
                UsageEvents events = usm.queryEvents(begin, end);
                if (events != null) {
                    UsageEvents.Event event = new UsageEvents.Event();
                    String lastResumed = null;
                    while (events.hasNextEvent()) {
                        events.getNextEvent(event);
                        int type = event.getEventType();
                        if (type == UsageEvents.Event.MOVE_TO_FOREGROUND
                                || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && type == UsageEvents.Event.ACTIVITY_RESUMED)) {
                            lastResumed = event.getPackageName();
                        }
                    }
                    if (lastResumed != null && !lastResumed.isEmpty()) {
                        return lastResumed;
                    }
                }
            }
        }
        String raw = RootUtils.runAndGetOutput(
                "dumpsys activity activities 2>/dev/null | grep -m1 -E 'mResumedActivity|topResumedActivity'");
        return parseTopPackageFromDumpsys(raw);
    }

    public static String parseTopPackageFromDumpsys(String rawOutput) {
        if (rawOutput == null || rawOutput.isEmpty()) {
            return "";
        }
        Matcher matcher = DUMPSYS_PKG_PATTERN.matcher(rawOutput);
        if (matcher.find()) {
            String pkg = matcher.group(1);
            return pkg != null ? pkg.trim() : "";
        }
        return "";
    }

    public static boolean hasUsageStatsPermission(Context context) {
        if (context == null) return false;
        AppOpsManager appOps = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
        if (appOps == null) return false;
        int mode;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            mode = appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), context.getPackageName());
        } else {
            mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), context.getPackageName());
        }
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, getString(R.string.per_app_profiles), NotificationManager.IMPORTANCE_LOW);
            channel.setSound(null, null);
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.createNotificationChannel(channel);
            }
        }
    }

    private void startForegroundWithType(Notification notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NotificationId.PER_APP_MONITOR, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NotificationId.PER_APP_MONITOR, notification);
        }
    }

    private Notification buildNotification(String text) {
        Intent launch = new Intent(this, MainActivity.class);
        PendingIntent pending = PendingIntent.getActivity(this, 0, launch,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(getString(R.string.per_app_profiles))
                .setContentText(text)
                .setSmallIcon(R.drawable.ic_layers)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pending)
                .build();
    }
}
