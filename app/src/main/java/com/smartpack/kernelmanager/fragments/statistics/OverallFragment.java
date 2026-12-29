/*
 * Copyright (C) 2015-2016 Willi Ye <williye97@gmail.com>
 *
 * This file is part of Kernel Adiutor.
 *
 * Kernel Adiutor is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Kernel Adiutor is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Kernel Adiutor.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package com.smartpack.kernelmanager.fragments.statistics;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.SystemClock;
import android.view.Menu;

import androidx.core.content.ContextCompat;

import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.activities.LaunchFragmentActivity;
import com.smartpack.kernelmanager.activities.OverallActivity;
import com.smartpack.kernelmanager.fragments.DescriptionFragment;
import com.smartpack.kernelmanager.fragments.RecyclerViewFragment;
import com.smartpack.kernelmanager.fragments.kernel.BatteryFragment;
import com.smartpack.kernelmanager.fragments.kernel.CPUFragment;
import com.smartpack.kernelmanager.fragments.kernel.GPUFragment;
import com.smartpack.kernelmanager.fragments.kernel.VMFragment;
import com.smartpack.kernelmanager.utils.Common;
import com.smartpack.kernelmanager.utils.Device;
import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.utils.ViewUtils;
import com.smartpack.kernelmanager.utils.kernel.battery.Battery;
import com.smartpack.kernelmanager.utils.kernel.cpu.CPUFreq;
import com.smartpack.kernelmanager.utils.kernel.gpu.GPUFreq;
import com.smartpack.kernelmanager.views.recyclerview.CardView;
import com.smartpack.kernelmanager.views.recyclerview.CircularProgressView;
import com.smartpack.kernelmanager.views.recyclerview.MultiItemsView;
import com.smartpack.kernelmanager.views.recyclerview.MultiStatsView;
import com.smartpack.kernelmanager.views.recyclerview.RecyclerViewItem;
import com.smartpack.kernelmanager.views.recyclerview.overallstatistics.OverallStatsView;
import com.smartpack.kernelmanager.views.recyclerview.overallstatistics.TemperatureView;

import java.util.List;

/**
 * Created by willi on 19.04.16.
 */
public class OverallFragment extends RecyclerViewFragment {

    private double mBatteryRaw;

    private Device.MemInfo mMemInfo;

    private CPUFreq mCPUFreq;
    private GPUFreq mGPUFreq;

    private Integer mGPUCurFreqMhz;
    private String mCPUCurFreqText;
    private String mCpuGovernorText, mGpuGovernorText;
    private int mCpuLoadPercent = -1, mGpuLoadPercent = -1;
    private long[] mPrevCpuCounters;

    private MultiStatsView mUpTime, mBatteryInfo;
    private CircularProgressView mVM;

    private OverallStatsView mOverallStats;

    private String mDeviceToatlTime, mDeviceAwakeTime, mDeviceDeepsleepTime;
    private String mBatteryChargingStatus, mBatteryInfoTile;
    private int mBatteryVolt, mBatteryLevel, mMemTotal, mMemFree, mSwapTotal, mSwapFree,
            mAwakePercentage, mDeepSleepPercentage;

    private TemperatureView mTemperature;

    @Override
    protected void init() {
        super.init();

        mCPUFreq = CPUFreq.getInstance(getActivity());
        mGPUFreq = GPUFreq.getInstance();
        mMemInfo = Device.MemInfo.getInstance();

        addViewPagerFragment(DescriptionFragment.newInstance(getString(R.string.overall),
                getString(R.string.overall_summary)));
    }

    @Override
    protected void addItems(List<RecyclerViewItem> items) {
        statsInit(items);
    }

    @SuppressLint("UseCompatLoadingForDrawables")
    private void statsInit(List<RecyclerViewItem> items) {
        final Activity activity = getActivity();
        if (activity == null || !isAdded()) {
            return;
        }

        CardView cardView = new CardView(activity);
        cardView.setDrawable(ViewUtils.getColoredIcon(R.drawable.ic_chart, activity));
        cardView.setTitle(activity.getString(R.string.overall) + " " + activity.getString(R.string.statistics));
        cardView.setOnMenuListener((cardView1, popupMenu) -> {
            Menu menu = popupMenu.getMenu();
            menu.add(Menu.NONE, 0, Menu.NONE, activity.getString(R.string.more));
            popupMenu.setOnMenuItemClickListener(item -> {
                if (isAdded() && getActivity() != null) {
                    Intent intent = new Intent(getActivity(), OverallActivity.class);
                    startActivity(intent);
                }
                return false;
            });
        });
        mOverallStats = new OverallStatsView();
        boolean showGpu = mGPUFreq.hasCurFreq() || mGPUFreq.hasBusy();
        mOverallStats.setShowGpu(showGpu);
        mOverallStats.setOnCpuClickListener(v -> {
            Common.setSelectedFragment(new CPUFragment());
            switchFragment();
        });
        if (showGpu) {
            mOverallStats.setOnGpuClickListener(v -> {
                Common.setSelectedFragment(new GPUFragment());
                switchFragment();
            });
        }
        cardView.addItem(mOverallStats);

        mTemperature = new TemperatureView();
        mTemperature.setFullSpan(true);
        cardView.addItem(mTemperature);
        items.add(cardView);

        CardView device = new CardView(activity);
        device.setDrawable(ViewUtils.getColoredIcon(R.drawable.ic_device, activity));
        device.setTitle(Device.getModel());
        device.setOnMenuListener((device1, popupMenu) -> {
            Menu menu = popupMenu.getMenu();
            menu.add(Menu.NONE, 0, Menu.NONE, activity.getString(R.string.more));

            popupMenu.setOnMenuItemClickListener(item -> {
                Common.setSelectedFragment(new DeviceFragment());
                switchFragment();
                return false;
            });
        });
        mUpTime = new MultiStatsView();
        mUpTime.setTitle(activity.getString(R.string.device) + " " + activity.getString(R.string.uptime));
        device.addItem(mUpTime);
        items.add(device);

        if (Battery.haschargingstatus() || Battery.hasBatteryVoltage()) {
            CardView battery = new CardView(activity);
            battery.setDrawable(ViewUtils.getColoredIcon(R.drawable.ic_battery, activity));
            battery.setTitle(activity.getString(R.string.battery));
            Battery batteryHelper = Battery.getInstance(activity);
            if (batteryHelper.supported()) {
                battery.setOnMenuListener((battery1, popupMenu) -> {
                    Menu menu = popupMenu.getMenu();
                    menu.add(Menu.NONE, 0, Menu.NONE, activity.getString(R.string.more));

                    popupMenu.setOnMenuItemClickListener(item -> {
                        Common.setSelectedFragment(new BatteryFragment());
                        switchFragment();
                        return false;
                    });
                });
            }

            mBatteryInfo = new MultiStatsView();
            mBatteryInfo.setTitle(("Health: ") + Battery.BatteryHealth());
            if (batteryHelper.hasCapacity()) {
                mBatteryInfo.setStatsTwo(activity.getString(R.string.capacity) + ": "
                        + batteryHelper.getCapacity() + activity.getString(R.string.mah));
            }
            if (Utils.isPackageInstalled("com.paget96.batteryguru")) {
                mBatteryInfo.setIcon(ContextCompat.getDrawable(activity, R.drawable.ic_batteryguru));
                mBatteryInfo.setOnItemClickListener(v -> {
                    Activity current = getActivity();
                    if (current != null) {
                        Intent launchIntent = current.getPackageManager()
                                .getLaunchIntentForPackage("com.paget96.batteryguru");
                        if (launchIntent != null) {
                            startActivity(launchIntent);
                        }
                    }
                });
            }
            battery.addItem(mBatteryInfo);
            items.add(battery);
        }

        if (mMemInfo.getItemMb("MemTotal") != 0 || Device.MemInfo.getInstance().
                getItemMb("SwapTotal") != 0) {
            CardView memmory = new CardView(activity);
            memmory.setDrawable(ViewUtils.getColoredIcon(R.drawable.ic_cpu, activity));
            memmory.setTitle(activity.getString(R.string.memory));
            memmory.setOnMenuListener((memmory1, popupMenu) -> {
                Menu menu = popupMenu.getMenu();
                menu.add(Menu.NONE, 0, Menu.NONE, activity.getString(R.string.more));

                popupMenu.setOnMenuItemClickListener(item -> {
                    Common.setSelectedFragment(new VMFragment());
                    switchFragment();
                    return false;
                });
            });
            mVM = new CircularProgressView();
            memmory.addItem(mVM);

            items.add(memmory);
        }

        MultiItemsView mMenu = new MultiItemsView();
        mMenu.setFullSpan(true);
        items.add(mMenu);
    }

    private void switchFragment() {
        Activity activity = getActivity();
        if (activity != null && isAdded()) {
            Intent intent = new Intent(activity, LaunchFragmentActivity.class);
            startActivity(intent);
        }
    }

    private String getClusterFreqText(List<Integer> cores) {
        int maxActive = 0;
        for (int core : cores) {
            int cur = mCPUFreq.getCurFreq(core);
            if (cur > maxActive && mCPUFreq.isCPUOnline(core)) {
                maxActive = cur;
            }
        }
        return maxActive > 0 ? String.valueOf(maxActive / 1000) : "--";
    }

    @Override
    protected void refreshThread() {
        super.refreshThread();

        if (mCPUFreq != null) {
            if (mCPUFreq.isBigLITTLE()) {
                String little = getClusterFreqText(mCPUFreq.getLITTLECpuRange());
                String big = getClusterFreqText(mCPUFreq.getBigCpuRange());
                if (mCPUFreq.hasMidCpu()) {
                    String mid = getClusterFreqText(mCPUFreq.getMidCpuRange());
                    mCPUCurFreqText = little + " / " + mid + " / " + big;
                } else {
                    mCPUCurFreqText = little + " / " + big;
                }
            } else {
                mCPUCurFreqText = getClusterFreqText(mCPUFreq.getBigCpuRange());
            }

            long[] currCounters = mCPUFreq.getTotalCpuCounters();
            if (currCounters != null && mPrevCpuCounters == null) {
                mPrevCpuCounters = currCounters;
                try {
                    Thread.sleep(120);
                } catch (InterruptedException ignored) {
                }
                currCounters = mCPUFreq.getTotalCpuCounters();
            }
            if (currCounters != null && mPrevCpuCounters != null) {
                int load = CPUFreq.computeTotalCpuUsagePercent(mPrevCpuCounters, currCounters);
                if (load >= 0) {
                    mCpuLoadPercent = load;
                }
                mPrevCpuCounters = currCounters;
            }
            String cpuGov = mCPUFreq.getGovernor(mCPUFreq.getBigCpu(), false);
            mCpuGovernorText = cpuGov != null ? cpuGov.trim() : "";
        }

        if (mGPUFreq.hasCurFreq()) {
            mGPUCurFreqMhz = mGPUFreq.getCurFreqMhz();
        } else {
            mGPUCurFreqMhz = null;
        }
        if (mGPUFreq.hasBusy()) {
            mGpuLoadPercent = Math.max(0, Math.min(100, mGPUFreq.getBusy()));
        } else {
            mGpuLoadPercent = -1;
        }
        String gpuGov = mGPUFreq.hasGovernor() ? mGPUFreq.getGovernor().trim() : "";
        mGpuGovernorText = "dummy".equalsIgnoreCase(gpuGov) ? "" : gpuGov;

        mDeviceToatlTime = Utils.getDurationBreakdown(SystemClock.elapsedRealtime());
        mDeviceAwakeTime = Utils.getDurationBreakdown(SystemClock.uptimeMillis());
        mAwakePercentage = Math.round((float) (SystemClock.uptimeMillis() * 100) / SystemClock.elapsedRealtime());
        mDeviceDeepsleepTime = Utils.getDurationBreakdown(SystemClock.elapsedRealtime() - SystemClock.uptimeMillis());
        mDeepSleepPercentage = Math.round((float) ((SystemClock.elapsedRealtime() - SystemClock.uptimeMillis()) * 100) / SystemClock.elapsedRealtime());

        mBatteryLevel = Battery.getBatteryLevel();
        mBatteryVolt = Battery.getBatteryVoltage();
        mBatteryInfoTile = Battery.ChargingInfoTitle();
        mBatteryChargingStatus = Battery.getchargingstatus();

        mMemInfo.refresh();
        mMemTotal = (int) mMemInfo.getItemMb("MemTotal");
        if (mMemTotal != 0) {
            mMemFree = Math.max(0, (int) (mMemInfo.getItemMb("MemTotal")
                    - (mMemInfo.getItemMb("Cached") + mMemInfo.getItemMb("MemFree"))));
        }
        mSwapTotal = (int) mMemInfo.getItemMb("SwapTotal");
        if (mSwapTotal != 0) {
            mSwapFree = Math.max(0, (int) (mMemInfo.getItemMb("SwapTotal") - mMemInfo.getItemMb("SwapFree")));
        }
    }

    @Override
    protected void refresh() {
        super.refresh();
        if (!isAdded() || getActivity() == null) {
            return;
        }

        if (mOverallStats != null) {
            String cpuFreqStr = mCPUCurFreqText != null ? mCPUCurFreqText + getString(R.string.mhz) : "--";
            String cpuSub = (mCpuGovernorText != null && !mCpuGovernorText.isEmpty())
                    ? mCpuGovernorText : getString(R.string.cpu_freq);
            mOverallStats.setCpuMetrics(cpuFreqStr, mCpuLoadPercent, cpuSub);

            String gpuFreqStr = mGPUCurFreqMhz != null ? mGPUCurFreqMhz + getString(R.string.mhz) : "--";
            String gpuSub = (mGpuGovernorText != null && !mGpuGovernorText.isEmpty())
                    ? mGpuGovernorText : getString(R.string.gpu_freq);
            mOverallStats.setGpuMetrics(gpuFreqStr, mGpuLoadPercent, gpuSub);
        }
        if (mTemperature != null) {
            mTemperature.setBattery(mBatteryRaw);
        }
        if (mUpTime != null) {
            mUpTime.setStatsOne(("Total: ") + mDeviceToatlTime);
            mUpTime.setStatsTwo(("Awake: ") + mDeviceAwakeTime + " (" + mAwakePercentage + "%)");
            mUpTime.setStatsThree(("Deep Sleep: ") + mDeviceDeepsleepTime + " (" + mDeepSleepPercentage + "%)");
        }
        if (mBatteryInfo != null) {
            mBatteryInfo.setStatsOne(("Voltage: ") + mBatteryVolt + (" mV"));
            double watts = Battery.computePowerWatts(mBatteryVolt, Utils.strToInt(mBatteryChargingStatus));
            String rateText = watts > 0.0
                    ? String.format(java.util.Locale.US, "%s mA • %.2f W", mBatteryChargingStatus, watts)
                    : mBatteryChargingStatus + " mA";
            mBatteryInfo.setStatsThree(mBatteryInfoTile + (": ") + rateText);
            if (Battery.hasBatteryLevel()) {
                mBatteryInfo.setMax(100);
                mBatteryInfo.setProgress(mBatteryLevel);
                mBatteryInfo.setProgressTitle(mBatteryLevel + "%");
            }
        }
        if (mVM != null) {
            // RAM
            mVM.setTitleLeft(getString(R.string.ram));
            mVM.setMaxLeft(mMemTotal);
            mVM.setProgressLeft(mMemFree);
            mVM.setHeadingOneLeft("Total");
            mVM.setHeadingTwoLeft("Used");
            mVM.setSummaryOneLeft(mMemTotal + " MB");
            mVM.setSummaryTwoLeft(mMemFree + " MB");
            // Swap
            mVM.setTitleRight("Swap");
            mVM.setMaxRight(mSwapTotal);
            mVM.setProgressRight(mSwapFree);
            mVM.setHeadingOneRight("Total");
            mVM.setHeadingTwoRight("Used");
            mVM.setSummaryOneRight(mSwapTotal + " MB");
            mVM.setSummaryTwoRight(mSwapFree + " MB");
        }
    }

    private final BroadcastReceiver mBatteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            mBatteryRaw = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10D;
        }
    };

    @Override
    public void onResume() {
        super.onResume();
        Activity activity = getActivity();
        if (activity != null) {
            Intent batteryIntent = ContextCompat.registerReceiver(activity, mBatteryReceiver,
                    new IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED);
            if (batteryIntent != null) {
                mBatteryRaw = batteryIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10D;
            }
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        Activity activity = getActivity();
        if (activity != null) {
            try {
                activity.unregisterReceiver(mBatteryReceiver);
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

}