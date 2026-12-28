package com.smartpack.kernelmanager.services.overlay;

import android.annotation.SuppressLint;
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
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.activities.MainActivity;
import com.smartpack.kernelmanager.utils.NotificationId;
import com.smartpack.kernelmanager.utils.Prefs;
import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.utils.kernel.battery.Battery;
import com.smartpack.kernelmanager.utils.kernel.cpu.CPUFreq;
import com.smartpack.kernelmanager.utils.kernel.cpu.Temperature;
import com.smartpack.kernelmanager.utils.kernel.gpu.GPUFreq;

import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Compact draggable floating HUD pill showing live CPU, GPU, Battery W/Temp, and optional kernel FPS.
 */
public class PerformanceOverlayService extends Service {

    public static final String CHANNEL_ID = "performance_overlay_channel";
    public static final String KEY_ENABLED = "performance_overlay_enabled";

    private static final String[] FPS_NODES = {
            "/sys/class/drm/sde-crtc-0/measured_fps",
            "/sys/class/graphics/fb0/measured_fps",
            "/sys/kernel/fpsgo/fstb/fpsgo_status"
    };
    private static final Pattern FPS_PATTERN = Pattern.compile("(?:fps[:=\\s]*)?(\\d{1,3}(?:\\.\\d{1,2})?)");

    private WindowManager mWindowManager;
    private View mOverlayView;
    private TextView mStatsText;
    private WindowManager.LayoutParams mParams;

    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private ScheduledExecutorService mScheduler;
    private ScheduledFuture<?> mSampleTask;
    private volatile boolean mScreenInteractive = true;
    private volatile double mBatteryTempC;
    private String mFpsPath;

    private final BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (Intent.ACTION_BATTERY_CHANGED.equals(action)) {
                mBatteryTempC = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0;
            } else if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                mScreenInteractive = false;
            } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                mScreenInteractive = true;
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            Prefs.saveBoolean(KEY_ENABLED, false, this);
            stopSelf();
            return;
        }

        createChannel();
        startForegroundWithType(buildNotification());

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        mScreenInteractive = pm == null || pm.isInteractive();

        for (String node : FPS_NODES) {
            if (Utils.existFile(node)) {
                mFpsPath = node;
                break;
            }
        }

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        Intent sticky = ContextCompat.registerReceiver(this, mReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
        if (sticky != null) {
            mBatteryTempC = sticky.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0;
        }

        attachOverlayView();
        mScheduler = Executors.newSingleThreadScheduledExecutor();
        mSampleTask = mScheduler.scheduleWithFixedDelay(this::sampleMetrics, 0, 1, TimeUnit.SECONDS);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            Prefs.saveBoolean(KEY_ENABLED, false, this);
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        if (mSampleTask != null) {
            mSampleTask.cancel(true);
        }
        if (mScheduler != null) {
            mScheduler.shutdownNow();
        }
        try {
            unregisterReceiver(mReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        if (mWindowManager != null && mOverlayView != null) {
            try {
                mWindowManager.removeView(mOverlayView);
            } catch (IllegalArgumentException ignored) {
            }
            mOverlayView = null;
        }
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @SuppressLint("ClickableViewAccessibility")
    private void attachOverlayView() {
        mWindowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (mWindowManager == null) {
            stopSelf();
            return;
        }

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.HORIZONTAL);
        container.setGravity(Gravity.CENTER_VERTICAL);
        int padH = dp(10);
        int padV = dp(6);
        container.setPadding(padH, padV, padH, padV);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xDD080808);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), 0x44FFFFFF);
        container.setBackground(bg);

        mStatsText = new TextView(this);
        mStatsText.setTextColor(Color.WHITE);
        mStatsText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        mStatsText.setTypeface(Typeface.MONOSPACE);
        mStatsText.setText("CPU --  GPU --");
        container.addView(mStatsText);

        TextView closeBtn = new TextView(this);
        closeBtn.setText("  ✕");
        closeBtn.setTextColor(0xFFCCCCCC);
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        closeBtn.setOnClickListener(v -> {
            Prefs.saveBoolean(KEY_ENABLED, false, this);
            stopSelf();
        });
        container.addView(closeBtn);

        int overlayType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        mParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        mParams.gravity = Gravity.TOP | Gravity.START;
        mParams.x = dp(16);
        mParams.y = dp(48);

        container.setOnTouchListener(new View.OnTouchListener() {
            private int initialX, initialY;
            private float initialTouchX, initialTouchY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = mParams.x;
                        initialY = mParams.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        mParams.x = initialX + Math.round(event.getRawX() - initialTouchX);
                        mParams.y = initialY + Math.round(event.getRawY() - initialTouchY);
                        if (mWindowManager != null && mOverlayView != null) {
                            mWindowManager.updateViewLayout(mOverlayView, mParams);
                        }
                        return true;
                }
                return false;
            }
        });

        mOverlayView = container;
        mWindowManager.addView(mOverlayView, mParams);
    }

    private void sampleMetrics() {
        try {
            if (!mScreenInteractive || mOverlayView == null) return;

            CPUFreq cpuFreq = CPUFreq.getInstance(this);
            int maxCpuMhz = 0;
            int coreCount = cpuFreq.getCpuCount();
            for (int i = 0; i < coreCount; i++) {
                int khz = cpuFreq.getCurFreq(i);
                if (khz > maxCpuMhz * 1000) {
                    maxCpuMhz = khz / 1000;
                }
            }

            GPUFreq gpuFreq = GPUFreq.getInstance();
            int gpuMhz = gpuFreq.hasCurFreq() ? gpuFreq.getCurFreqMhz() : -1;
            int gpuLoad = gpuFreq.hasBusy() ? Math.max(0, Math.min(100, gpuFreq.getBusy())) : -1;

            Battery battery = Battery.getInstance(this);
            double watts = battery.getPowerWatts();
            double tempC = mBatteryTempC > 0 ? mBatteryTempC
                    : (battery.hasBatteryTempSysfs() ? battery.getBatteryTempCelsius() : 0.0);

            String cpuTemp = Temperature.getInstance(this).hasCPU()
                    ? Temperature.getInstance(this).getCPU(this) : "";

            double fps = -1;
            if (mFpsPath != null) {
                fps = parseFpsString(Utils.readFile(mFpsPath));
            }

            StringBuilder sb = new StringBuilder();
            sb.append("CPU ").append(maxCpuMhz > 0 ? maxCpuMhz + "MHz" : "--");
            if (!cpuTemp.isEmpty()) {
                sb.append(" ").append(cpuTemp);
            }
            if (gpuMhz >= 0) {
                sb.append(" | GPU ").append(gpuMhz).append("MHz");
                if (gpuLoad >= 0) {
                    sb.append(" ").append(gpuLoad).append("%");
                }
            }
            sb.append("\nBAT ");
            if (tempC > 0) {
                sb.append(String.format(Locale.US, "%.1f°C ", tempC));
            }
            sb.append(String.format(Locale.US, "%.2fW", watts));
            if (fps >= 1.0 && fps <= 240.0) {
                sb.append(String.format(Locale.US, " | %.0f FPS", fps));
            }

            final String line = sb.toString();
            mMainHandler.post(() -> {
                if (mStatsText != null) {
                    mStatsText.setText(line);
                }
            });
        } catch (Exception ignored) {
        }
    }

    public static double parseFpsString(String raw) {
        if (raw == null || raw.trim().isEmpty()) return -1;
        Matcher m = FPS_PATTERN.matcher(raw.trim());
        if (m.find()) {
            try {
                double val = Double.parseDouble(m.group(1));
                if (val >= 1.0 && val <= 240.0) return val;
            } catch (NumberFormatException ignored) {
            }
        }
        return -1;
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, getString(R.string.performance_overlay), NotificationManager.IMPORTANCE_LOW);
            channel.setSound(null, null);
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.createNotificationChannel(channel);
            }
        }
    }

    private void startForegroundWithType(Notification notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NotificationId.PERFORMANCE_OVERLAY, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NotificationId.PERFORMANCE_OVERLAY, notification);
        }
    }

    private Notification buildNotification() {
        Intent launch = new Intent(this, MainActivity.class);
        PendingIntent pending = PendingIntent.getActivity(this, 0, launch,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(getString(R.string.performance_overlay))
                .setContentText(getString(R.string.performance_overlay_running))
                .setSmallIcon(R.drawable.ic_dashboard)
                .setOngoing(true)
                .setContentIntent(pending)
                .build();
    }
}
