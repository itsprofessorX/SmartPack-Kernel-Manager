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
package com.smartpack.kernelmanager.fragments.kernel;

import android.text.InputType;

import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.fragments.ApplyOnBootFragment;
import com.smartpack.kernelmanager.fragments.DescriptionFragment;
import com.smartpack.kernelmanager.fragments.RecyclerViewFragment;
import com.smartpack.kernelmanager.utils.Device;
import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.utils.kernel.cpuhotplug.Adrenoboost;
import com.smartpack.kernelmanager.utils.kernel.gpu.AdrenoIdler;
import com.smartpack.kernelmanager.utils.kernel.gpu.DevfreqBoost;
import com.smartpack.kernelmanager.utils.kernel.gpu.GPUFreq;
import com.smartpack.kernelmanager.utils.kernel.gpu.GPUMisc;
import com.smartpack.kernelmanager.utils.kernel.gpu.SimpleGPU;
import com.smartpack.kernelmanager.utils.tools.PathReader;
import com.smartpack.kernelmanager.views.recyclerview.CardView;
import com.smartpack.kernelmanager.views.recyclerview.DescriptionView;
import com.smartpack.kernelmanager.views.recyclerview.GenericSelectView;
import com.smartpack.kernelmanager.views.recyclerview.RecyclerViewItem;
import com.smartpack.kernelmanager.views.recyclerview.SeekBarView;
import com.smartpack.kernelmanager.views.recyclerview.SelectView;
import com.smartpack.kernelmanager.views.recyclerview.SwitchView;
import com.smartpack.kernelmanager.views.recyclerview.XYGraphView;
import com.smartpack.kernelmanager.views.recyclerview.overallstatistics.FrequencyTableView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Created by willi on 12.05.16.
 */
public class GPUFragment extends RecyclerViewFragment {

    private GPUFreq mGPUFreq;

    private XYGraphView m2dCurFreq;
    private XYGraphView mBusyGraph;
    private XYGraphView mCurFreq;

    private SelectView mMaxFreq;
    private SelectView mMinFreq;
    private SelectView mGovernor;
    private DescriptionView mMtkStatusView;

    @Override
    protected void init() {
        super.init();

        mGPUFreq = GPUFreq.getInstance();
        addViewPagerFragment(ApplyOnBootFragment.newInstance(this));

        String model = mGPUFreq.getModel();
        List<Integer> freqs = mGPUFreq.getAvailableFreqs();
        String freqRange = "";
        if (freqs != null && !freqs.isEmpty() && mGPUFreq.getAvailableFreqsOffset() > 0) {
            int offset = mGPUFreq.getAvailableFreqsOffset();
            freqRange = (freqs.get(0) / offset) + " - " + (freqs.get(freqs.size() - 1) / offset) + getString(R.string.mhz);
        }
        addViewPagerFragment(DescriptionFragment.newInstance(
                model.isEmpty() ? getString(R.string.gpu) : model,
                freqRange.isEmpty() ? Device.getBoard() : freqRange));
    }

    @Override
    protected void addItems(List<RecyclerViewItem> items) {
        gpuInit(items);
        if (GPUMisc.hasMtkSection()) {
            mtkGpuInit(items);
        }
        if (SimpleGPU.supported()) {
            simpleGpuInit(items);
        }
        if (AdrenoIdler.supported()) {
            adrenoIdlerInit(items);
        }
        if (Adrenoboost.supported()) {
            adrenoboostInit(items);
        }
        if (DevfreqBoost.supported()) {
            devfreqBoostInit(items);
        }
        gpuStatesInit(items);
    }

    private void gpuInit(List<RecyclerViewItem> items) {
        CardView gpuCard = new CardView(getActivity());
        gpuCard.setTitle(getString(R.string.gpu));

        if (mGPUFreq.has2dCurFreq() && mGPUFreq.get2dAvailableFreqs() != null) {
            m2dCurFreq = new XYGraphView();
            m2dCurFreq.setTitle(getString(R.string.gpu_2d_freq));
            gpuCard.addItem(m2dCurFreq);
        }

        if (mGPUFreq.hasBusy()) {
            mBusyGraph = new XYGraphView();
            mBusyGraph.setTitle(getString(R.string.gpu_usage));
            gpuCard.addItem(mBusyGraph);
        }

        if (mGPUFreq.hasCurFreq() && mGPUFreq.getAvailableFreqs() != null) {
            mCurFreq = new XYGraphView();
            mCurFreq.setTitle(getString(R.string.gpu_freq));
            gpuCard.addItem(mCurFreq);
        }

        if (mGPUFreq.has2dMaxFreq() && mGPUFreq.get2dAvailableFreqs() != null) {
            SelectView max2dFreq = new SelectView();
            max2dFreq.setTitle(getString(R.string.gpu_2d_max_freq));
            max2dFreq.setSummary(getString(R.string.gpu_2d_max_freq_summary));
            max2dFreq.setItems(mGPUFreq.get2dAdjustedFreqs(getActivity()));
            max2dFreq.setItem((mGPUFreq.get2dMaxFreq() / 1000000) + getString(R.string.mhz));
            max2dFreq.setOnItemSelected((selectView, position, item) -> mGPUFreq.set2dMaxFreq(mGPUFreq.get2dAvailableFreqs().get(position), getActivity()));

            gpuCard.addItem(max2dFreq);
        }

        if (mGPUFreq.hasMaxFreq() && mGPUFreq.getAvailableFreqs() != null && mGPUFreq.getMaxFreqOffset() > 0) {
            mMaxFreq = new SelectView();
            mMaxFreq.setTitle(getString(R.string.gpu_max_freq));
            mMaxFreq.setSummary(getString(R.string.gpu_max_freq_summary));
            mMaxFreq.setItems(mGPUFreq.getAdjustedFreqs(getActivity()));
            mMaxFreq.setItem((mGPUFreq.getMaxFreq() / mGPUFreq.getMaxFreqOffset()) + getString(R.string.mhz));
            mMaxFreq.setOnItemSelected((selectView, position, item) ->
                    mGPUFreq.setMaxFreq(mGPUFreq.getAvailableFreqs().get(position), getActivity()));

            gpuCard.addItem(mMaxFreq);
        }

        if (mGPUFreq.hasMinFreq() && mGPUFreq.getAvailableFreqs() != null && mGPUFreq.getMinFreqOffset() > 0) {
            mMinFreq = new SelectView();
            mMinFreq.setTitle(getString(R.string.gpu_min_freq));
            mMinFreq.setSummary(getString(R.string.gpu_min_freq_summary));
            mMinFreq.setItems(mGPUFreq.getAdjustedFreqs(getActivity()));
            mMinFreq.setItem((mGPUFreq.getMinFreq() / mGPUFreq.getMinFreqOffset()) + getString(R.string.mhz));
            mMinFreq.setOnItemSelected((selectView, position, item) ->
                    mGPUFreq.setMinFreq(mGPUFreq.getAvailableFreqs().get(position), getActivity()));

            gpuCard.addItem(mMinFreq);
        }

        if (mGPUFreq.has2dGovernor()) {
            SelectView governor2d = new SelectView();
            governor2d.setTitle(getString(R.string.gpu_2d_governor));
            governor2d.setSummary(getString(R.string.gpu_2d_governor_summary));
            governor2d.setItems(mGPUFreq.get2dAvailableGovernors());
            governor2d.setItem(mGPUFreq.get2dGovernor());
            governor2d.setOnItemSelected((selectView, position, item) -> mGPUFreq.set2dGovernor(item, getActivity()));

            gpuCard.addItem(governor2d);
        }

        if (mGPUFreq.hasGovernor()) {
            mGovernor = new SelectView();
            mGovernor.setTitle(getString(R.string.gpu_governor));
            mGovernor.setSummary(getString(R.string.gpu_governor_summary));
            mGovernor.setItems(mGPUFreq.getAvailableGovernors());
            mGovernor.setItem(mGPUFreq.getGovernor());
            mGovernor.setOnItemSelected((selectView, position, item) -> mGPUFreq.setGovernor(item, getActivity()));

            gpuCard.addItem(mGovernor);

            if (mGPUFreq.hasTunables(mGovernor.getValue())) {
                DescriptionView tunables = new DescriptionView();
                tunables.setTitle(getString(R.string.gpu_governor_tunables));
                tunables.setSummary(getString(R.string.governor_tunables_summary));
                tunables.setOnItemClickListener(item ->
                        new PathReader(-1, -1, mGPUFreq.getGovernor(), mGPUFreq.getTunables(mGPUFreq.getGovernor()), getString(
                                R.string.tunables_error, mGPUFreq.getGovernor()), ApplyOnBootFragment.GPU, requireActivity()).launch()
                );

                gpuCard.addItem(tunables);
            }
        }

        if (GPUMisc.hasMtkOppLock()) {
            final List<GPUMisc.MtkOppEntry> opps = GPUMisc.getMtkOppTable();
            if (!opps.isEmpty()) {
                List<String> oppItems = new ArrayList<>();
                oppItems.add(getString(R.string.gpu_dynamic));
                int currentIdx = GPUMisc.getMtkFixedOppIndex();
                String selectedLabel = oppItems.get(0);
                for (GPUMisc.MtkOppEntry opp : opps) {
                    String label = (opp.freqKhz / 1000) + getString(R.string.mhz) + " (OPP " + opp.index + ")";
                    oppItems.add(label);
                    if (opp.index == currentIdx) {
                        selectedLabel = label;
                    }
                }
                SelectView oppLock = new SelectView();
                oppLock.setTitle(getString(R.string.gpu_opp_lock));
                oppLock.setSummary(getString(R.string.gpu_opp_lock_summary));
                oppLock.setItems(oppItems);
                oppLock.setItem(selectedLabel);
                oppLock.setOnItemSelected((selectView, position, item) -> {
                    if (position == 0) {
                        GPUMisc.setMtkFixedOpp(-1, 0, getActivity());
                    } else {
                        GPUMisc.MtkOppEntry chosen = opps.get(position - 1);
                        GPUMisc.setMtkFixedOpp(chosen.index, chosen.freqKhz, getActivity());
                    }
                });
                gpuCard.addItem(oppLock);
            }
        }

        if (GPUMisc.hasPowerPolicy()) {
            List<String> policies = GPUMisc.getAvailablePowerPolicies();
            if (!policies.isEmpty()) {
                SelectView powerPolicy = new SelectView();
                powerPolicy.setTitle(getString(R.string.gpu_power_policy));
                powerPolicy.setSummary(getString(R.string.gpu_power_policy_summary));
                powerPolicy.setItems(policies);
                powerPolicy.setItem(GPUMisc.getPowerPolicy());
                powerPolicy.setOnItemSelected((selectView, position, item) ->
                        GPUMisc.setPowerPolicy(item, getActivity()));
                gpuCard.addItem(powerPolicy);
            }
        }

        if (GPUMisc.hasGPUThrottling()) {
            SwitchView throttling = new SwitchView();
            throttling.setTitle(getString(R.string.gpu_throttling));
            throttling.setSummary(getString(R.string.gpu_throttling_summary));
            throttling.setChecked(GPUMisc.isGPUThrottlingEnabled());
            throttling.addOnSwitchListener((switchView, isChecked) -> {
                GPUMisc.enableGPUThrottling(isChecked, getActivity());
                getHandler().postDelayed(() -> throttling.setChecked(GPUMisc.isGPUThrottlingEnabled()), 100);
            });

            gpuCard.addItem(throttling);
        }

        if (GPUMisc.hasBusSplit()) {
            SwitchView busSplit = new SwitchView();
            busSplit.setTitle(getString(R.string.gpu_bus_split));
            busSplit.setSummary(getString(R.string.gpu_bus_split_summary));
            busSplit.setChecked(GPUMisc.isBusSplitEnabled());
            busSplit.addOnSwitchListener((switchView, isChecked) -> {
                GPUMisc.enableBusSplit(isChecked, getActivity());
                getHandler().postDelayed(() -> busSplit.setChecked(GPUMisc.isBusSplitEnabled()), 100);
            });

            gpuCard.addItem(busSplit);
        }

        if (GPUMisc.hasgpuPwrLevel()) {
            addPwrLevelControl(gpuCard, getString(R.string.gpu_powelevel),
                    GPUMisc.getgpuPwrLevel(),
                    value -> GPUMisc.setgpuPwrLevel(value, getActivity()),
                    GPUMisc::getgpuPwrLevel);
        }
        if (GPUMisc.hasMinPwrLevel()) {
            addPwrLevelControl(gpuCard, getString(R.string.gpu_min_pwrlevel),
                    GPUMisc.getMinPwrLevel(),
                    value -> GPUMisc.setMinPwrLevel(value, getActivity()),
                    GPUMisc::getMinPwrLevel);
        }
        if (GPUMisc.hasMaxPwrLevel()) {
            addPwrLevelControl(gpuCard, getString(R.string.gpu_max_pwrlevel),
                    GPUMisc.getMaxPwrLevel(),
                    value -> GPUMisc.setMaxPwrLevel(value, getActivity()),
                    GPUMisc::getMaxPwrLevel);
        }
        if (GPUMisc.hasThermalPwrLevel()) {
            addPwrLevelControl(gpuCard, getString(R.string.gpu_thermal_pwrlevel),
                    GPUMisc.getThermalPwrLevel(),
                    value -> GPUMisc.setThermalPwrLevel(value, getActivity()),
                    GPUMisc::getThermalPwrLevel);
        }

        if (gpuCard.size() > 0) {
            items.add(gpuCard);
        }
    }

    private interface PwrLevelSetter {
        void set(String value);
    }

    private interface PwrLevelGetter {
        String get();
    }

    private void addPwrLevelControl(CardView card, String title, String initialValue,
                                    PwrLevelSetter setter, PwrLevelGetter getter) {
        GenericSelectView powerLevel = new GenericSelectView();
        powerLevel.setTitle(title);
        powerLevel.setSummary("Set " + title);
        powerLevel.setValue(initialValue);
        powerLevel.setInputType(InputType.TYPE_CLASS_NUMBER);
        powerLevel.setOnGenericValueListener((genericSelectView, value) -> {
            setter.set(value);
            genericSelectView.setValue(value);
            getHandler().postDelayed(() -> powerLevel.setValue(getter.get()), 500);
        });
        card.addItem(powerLevel);
    }

    private void mtkGpuInit(List<RecyclerViewItem> items) {
        CardView mtkCard = new CardView(getActivity());
        mtkCard.setTitle(getString(R.string.gpu_mtk_ged));

        if (GPUMisc.hasMtkGpufreqStatus()) {
            mMtkStatusView = new DescriptionView();
            mMtkStatusView.setTitle(getString(R.string.gpu_status));
            String summary = GPUMisc.getMtkGpufreqStatusSummary();
            mMtkStatusView.setSummary(summary.isEmpty() ? "-" : summary);
            mtkCard.addItem(mMtkStatusView);
        }

        if (GPUMisc.hasGpuDvfsEnable()) {
            SwitchView dvfs = new SwitchView();
            dvfs.setTitle(getString(R.string.gpu_dvfs));
            dvfs.setSummary(getString(R.string.gpu_dvfs_summary));
            dvfs.setChecked(GPUMisc.isGpuDvfsEnabled());
            dvfs.addOnSwitchListener((switchView, isChecked) -> {
                GPUMisc.enableGpuDvfs(isChecked, getActivity());
                getHandler().postDelayed(() -> dvfs.setChecked(GPUMisc.isGpuDvfsEnabled()), 100);
            });
            mtkCard.addItem(dvfs);
        }

        if (GPUMisc.hasGedBoostEnable()) {
            SwitchView gedBoost = new SwitchView();
            gedBoost.setTitle(getString(R.string.ged_boost));
            gedBoost.setSummary(getString(R.string.ged_boost_summary));
            gedBoost.setChecked(GPUMisc.isGedBoostEnabled());
            gedBoost.addOnSwitchListener((switchView, isChecked) -> {
                GPUMisc.enableGedBoost(isChecked, getActivity());
                getHandler().postDelayed(() -> gedBoost.setChecked(GPUMisc.isGedBoostEnabled()), 100);
            });
            mtkCard.addItem(gedBoost);
        }

        if (GPUMisc.hasGpuBoostEnable()) {
            SwitchView gpuBoost = new SwitchView();
            gpuBoost.setTitle(getString(R.string.gpu_boost));
            gpuBoost.setSummary(getString(R.string.gpu_boost_summary));
            gpuBoost.setChecked(GPUMisc.isGpuBoostEnabled());
            gpuBoost.addOnSwitchListener((switchView, isChecked) -> {
                GPUMisc.enableGpuBoost(isChecked, getActivity());
                getHandler().postDelayed(() -> gpuBoost.setChecked(GPUMisc.isGpuBoostEnabled()), 100);
            });
            mtkCard.addItem(gpuBoost);
        }

        if (GPUMisc.hasGameMode()) {
            SwitchView gameMode = new SwitchView();
            gameMode.setTitle(getString(R.string.gpu_game_mode));
            gameMode.setSummary(getString(R.string.gpu_game_mode_summary));
            gameMode.setChecked(GPUMisc.isGameModeEnabled());
            gameMode.addOnSwitchListener((switchView, isChecked) -> {
                GPUMisc.enableGameMode(isChecked, getActivity());
                getHandler().postDelayed(() -> gameMode.setChecked(GPUMisc.isGameModeEnabled()), 100);
            });
            mtkCard.addItem(gameMode);
        }

        if (GPUMisc.hasGedSmartBoost()) {
            addPwrLevelControl(mtkCard, getString(R.string.ged_smart_boost),
                    GPUMisc.getGedSmartBoost(),
                    value -> GPUMisc.setGedSmartBoost(value, getActivity()),
                    GPUMisc::getGedSmartBoost);
        }

        if (GPUMisc.hasGedHal()) {
            DescriptionView gedHal = new DescriptionView();
            gedHal.setTitle(getString(R.string.ged_hal_tunables));
            gedHal.setSummary(getString(R.string.governor_tunables_summary));
            gedHal.setOnItemClickListener(item ->
                    new PathReader(-1, -1, getString(R.string.ged_hal_tunables), GPUMisc.GED_HAL,
                            getString(R.string.tunables_error, getString(R.string.ged_hal_tunables)),
                            ApplyOnBootFragment.GPU, requireActivity()).launch());
            mtkCard.addItem(gedHal);
        }

        if (GPUMisc.hasGedParams()) {
            DescriptionView gedParams = new DescriptionView();
            gedParams.setTitle(getString(R.string.ged_params));
            gedParams.setSummary(getString(R.string.governor_tunables_summary));
            gedParams.setOnItemClickListener(item ->
                    new PathReader(-1, -1, getString(R.string.ged_params), GPUMisc.GED_PARAMS,
                            getString(R.string.tunables_error, getString(R.string.ged_params)),
                            ApplyOnBootFragment.GPU, requireActivity()).launch());
            mtkCard.addItem(gedParams);
        }

        if (mtkCard.size() > 0) {
            items.add(mtkCard);
        }
    }

    private void gpuStatesInit(List<RecyclerViewItem> items) {
        if (mGPUFreq.hasTransStat()) {
            List<GPUFreq.TransStatRow> rows = mGPUFreq.getTransStatRows();
            long totalMs = 0;
            for (GPUFreq.TransStatRow row : rows) {
                totalMs += row.timeMs;
            }
            CardView statesCard = new CardView(getActivity());
            statesCard.setTitle(getString(R.string.gpu_freq_states));
            for (GPUFreq.TransStatRow row : rows) {
                FrequencyTableView tableView = new FrequencyTableView();
                tableView.setFrequency(row.freqMhz + getString(R.string.mhz));
                int pct = totalMs > 0 ? Math.round((row.timeMs * 100f) / totalMs) : 0;
                tableView.setPercentage(Math.max(0, Math.min(100, pct)));
                tableView.setDuration(Utils.getDurationBreakdown(row.timeMs));
                statesCard.addItem(tableView);
            }
            if (statesCard.size() > 0) {
                items.add(statesCard);
            }
            return;
        }

        List<GPUMisc.MtkOppEntry> opps = GPUMisc.getMtkOppTable();
        if (!opps.isEmpty()) {
            CardView oppCard = new CardView(getActivity());
            oppCard.setTitle(getString(R.string.gpu_opp_table));
            oppCard.setShowLayout(false);
            for (GPUMisc.MtkOppEntry opp : opps) {
                DescriptionView row = new DescriptionView();
                row.setTitle(String.format(Locale.US, "OPP %02d — %d %s",
                        opp.index, opp.freqKhz / 1000, getString(R.string.mhz)));
                StringBuilder details = new StringBuilder();
                if (opp.volt > 0) {
                    details.append(String.format(Locale.US, "%.1f mV", opp.volt / 100.0));
                }
                if (opp.vsram > 0) {
                    if (details.length() > 0) details.append(" • ");
                    details.append(String.format(Locale.US, "Vsram: %.1f mV", opp.vsram / 100.0));
                }
                if (opp.power > 0) {
                    if (details.length() > 0) details.append(" • ");
                    details.append(opp.power).append(" mW");
                }
                row.setSummary(details.toString());
                oppCard.addItem(row);
            }
            if (oppCard.size() > 0) {
                items.add(oppCard);
            }
        }
    }

    private void simpleGpuInit(List<RecyclerViewItem> items) {
        CardView simpleGpu = new CardView(getActivity());
        simpleGpu.setTitle(getString(R.string.simple_gpu_algorithm));

        SeekBarView laziness = new SeekBarView();
        SeekBarView rampThreshold = new SeekBarView();

        SwitchView enable = new SwitchView();
        enable.setSummary(getString(R.string.simple_gpu_algorithm_summary));
        enable.setChecked(SimpleGPU.isSimpleGpuEnabled());
        enable.addOnSwitchListener((switchView, isChecked) -> {
            SimpleGPU.enableSimpleGpu(isChecked, getActivity());
            getHandler().postDelayed(() -> {
                // Show or hide other options on the basis of the main driver status
                if (SimpleGPU.isSimpleGpuEnabled()) {
                    if (SimpleGPU.hasSimpleGpuLaziness()) {
                        laziness.setProgress(SimpleGPU.getSimpleGpuLaziness());
                        simpleGpu.addItem(laziness);
                    }
                    if (SimpleGPU.hasSimpleGpuRampThreshold()) {
                        rampThreshold.setProgress(SimpleGPU.getSimpleGpuRampThreshold());
                        simpleGpu.addItem(rampThreshold);
                    }
                } else {
                    simpleGpu.removeItem(laziness);
                    simpleGpu.removeItem(rampThreshold);
                }
            }, 100);
        });

        simpleGpu.addItem(enable);

        laziness.setTitle(getString(R.string.laziness));
        laziness.setSummary(getString(R.string.laziness_summary));
        laziness.setMax(10);
        laziness.setProgress(SimpleGPU.getSimpleGpuLaziness());
        laziness.setOnSeekBarListener(new SeekBarView.OnSeekBarListener() {
            @Override
            public void onMove(SeekBarView seekBarView, int position, String value) {
            }

            @Override
            public void onStop(SeekBarView seekBarView, int position, String value) {
                SimpleGPU.setSimpleGpuLaziness(position, getActivity());
                getHandler().postDelayed(() -> laziness.setProgress(SimpleGPU.getSimpleGpuLaziness()), 500);
            }
        });

        if (SimpleGPU.isSimpleGpuEnabled() && SimpleGPU.hasSimpleGpuLaziness()) {
            simpleGpu.addItem(laziness);
        } else {
            simpleGpu.removeItem(laziness);
        }

        rampThreshold.setTitle(getString(R.string.ramp_thresold));
        rampThreshold.setSummary(getString(R.string.ramp_thresold_summary));
        rampThreshold.setMax(10);
        rampThreshold.setProgress(SimpleGPU.getSimpleGpuRampThreshold());
        rampThreshold.setOnSeekBarListener(new SeekBarView.OnSeekBarListener() {
            @Override
            public void onMove(SeekBarView seekBarView, int position, String value) {
            }

            @Override
            public void onStop(SeekBarView seekBarView, int position, String value) {
                SimpleGPU.setSimpleGpuRampThreshold(position, getActivity());
                getHandler().postDelayed(() -> rampThreshold.setProgress(SimpleGPU.getSimpleGpuRampThreshold()), 500);
            }
        });

        if (SimpleGPU.isSimpleGpuEnabled() && SimpleGPU.hasSimpleGpuRampThreshold()) {
            simpleGpu.addItem(rampThreshold);
        } else {
            simpleGpu.removeItem(rampThreshold);
        }

        if (simpleGpu.size() > 0) {
            items.add(simpleGpu);
        }
    }

    private void adrenoIdlerInit(List<RecyclerViewItem> items) {
        CardView adrenoIdler = new CardView(getActivity());
        adrenoIdler.setTitle(getString(R.string.adreno_idler));

        SeekBarView downDiff = new SeekBarView();
        SeekBarView idleWait = new SeekBarView();
        SeekBarView idleWorkload = new SeekBarView();

        SwitchView enable = new SwitchView();
        enable.setSummary(getString(R.string.adreno_idler_summary));
        enable.setChecked(AdrenoIdler.isAdrenoIdlerEnabled());
        enable.addOnSwitchListener((switchView, isChecked) -> {
            AdrenoIdler.enableAdrenoIdler(isChecked, getActivity());
            getHandler().postDelayed(() -> {
                // Show or hide other adreno idler options on the basis of the main driver status
                if (AdrenoIdler.isAdrenoIdlerEnabled()) {
                    if (AdrenoIdler.hasAdrenoIdlerDownDiff()) {
                        downDiff.setProgress(AdrenoIdler.getAdrenoIdlerDownDiff());
                        adrenoIdler.addItem(downDiff);
                    }
                    if (AdrenoIdler.hasAdrenoIdlerIdleWait()) {
                        idleWait.setProgress(AdrenoIdler.getAdrenoIdlerIdleWait());
                        adrenoIdler.addItem(idleWait);
                    }
                    if (AdrenoIdler.hasAdrenoIdlerIdleWorkload()) {
                        idleWorkload.setProgress(AdrenoIdler.getAdrenoIdlerIdleWorkload() - 1);
                        adrenoIdler.addItem(idleWorkload);
                    }
                } else {
                    adrenoIdler.removeItem(downDiff);
                    adrenoIdler.removeItem(idleWait);
                    adrenoIdler.removeItem(idleWorkload);
                }
            }, 100);
        });

        adrenoIdler.addItem(enable);

        downDiff.setTitle(getString(R.string.down_differential));
        downDiff.setSummary(getString(R.string.down_differential_summary));
        downDiff.setMax(99);
        downDiff.setProgress(AdrenoIdler.getAdrenoIdlerDownDiff());
        downDiff.setOnSeekBarListener(new SeekBarView.OnSeekBarListener() {
            @Override
            public void onMove(SeekBarView seekBarView, int position, String value) {
            }

            @Override
            public void onStop(SeekBarView seekBarView, int position, String value) {
                AdrenoIdler.setAdrenoIdlerDownDiff(position, getActivity());
                getHandler().postDelayed(() -> downDiff.setProgress(AdrenoIdler.getAdrenoIdlerDownDiff()), 500);
            }
        });

        if (AdrenoIdler.isAdrenoIdlerEnabled() && AdrenoIdler.hasAdrenoIdlerDownDiff()) {
            adrenoIdler.addItem(downDiff);
        } else {
            adrenoIdler.removeItem(downDiff);
        }

        idleWait.setTitle(getString(R.string.idle_wait));
        idleWait.setSummary(getString(R.string.idle_wait_summary));
        idleWait.setMax(99);
        idleWait.setProgress(AdrenoIdler.getAdrenoIdlerIdleWait());
        idleWait.setOnSeekBarListener(new SeekBarView.OnSeekBarListener() {
            @Override
            public void onMove(SeekBarView seekBarView, int position, String value) {
            }

            @Override
            public void onStop(SeekBarView seekBarView, int position, String value) {
                AdrenoIdler.setAdrenoIdlerIdleWait(position, getActivity());
                getHandler().postDelayed(() -> idleWait.setProgress(AdrenoIdler.getAdrenoIdlerIdleWait()), 500);
            }
        });

        if (AdrenoIdler.isAdrenoIdlerEnabled() && AdrenoIdler.hasAdrenoIdlerIdleWait()) {
            adrenoIdler.addItem(idleWait);
        } else {
            adrenoIdler.removeItem(idleWait);
        }

        idleWorkload.setTitle(getString(R.string.workload));
        idleWorkload.setSummary(getString(R.string.workload_summary));
        idleWorkload.setMax(10);
        idleWorkload.setMin(1);
        idleWorkload.setProgress(AdrenoIdler.getAdrenoIdlerIdleWorkload() - 1);
        idleWorkload.setOnSeekBarListener(new SeekBarView.OnSeekBarListener() {
            @Override
            public void onMove(SeekBarView seekBarView, int position, String value) {
            }

            @Override
            public void onStop(SeekBarView seekBarView, int position, String value) {
                AdrenoIdler.setAdrenoIdlerIdleWorkload(position + 1, getActivity());
                getHandler().postDelayed(() -> idleWorkload.setProgress(AdrenoIdler.getAdrenoIdlerIdleWorkload() - 1), 500);
            }
        });

        if (AdrenoIdler.isAdrenoIdlerEnabled() && AdrenoIdler.hasAdrenoIdlerIdleWorkload()) {
            adrenoIdler.addItem(idleWorkload);
        } else {
            adrenoIdler.removeItem(idleWorkload);
        }

        if (adrenoIdler.size() > 0) {
            items.add(adrenoIdler);
        }
    }

    private void adrenoboostInit(List<RecyclerViewItem> items) {
        CardView adrenoboost = new CardView(getActivity());
        adrenoboost.setTitle(getString(R.string.adrenoboost));

        if (Adrenoboost.supported()) {
            List<String> list = new ArrayList<>();
            list.add(getString(R.string.off));
            list.add(getString(R.string.low));
            list.add(getString(R.string.medium));
            list.add(getString(R.string.high));
            SeekBarView boost = new SeekBarView();
            boost.setSummary(getString(R.string.adrenoboost_summary));
            boost.setItems(list);
            boost.setProgress(Adrenoboost.getAdrenoBoost());
            boost.setOnSeekBarListener(new SeekBarView.OnSeekBarListener() {
                @Override
                public void onMove(SeekBarView seekBarView, int position, String value) {
                }

                @Override
                public void onStop(SeekBarView seekBarView, int position, String value) {
                    Adrenoboost.setAdrenoBoost(position, getActivity());
                    getHandler().postDelayed(() -> boost.setProgress(Adrenoboost.getAdrenoBoost()), 500);
                }
            });

            adrenoboost.addItem(boost);
        }
        if (adrenoboost.size() > 0) {
            items.add(adrenoboost);
        }
    }

    private void devfreqBoostInit(List<RecyclerViewItem> items) {
        CardView devfreqboost = new CardView(getActivity());
        devfreqboost.setTitle(getString(R.string.devfreq_boost));

        if (DevfreqBoost.hasDevfreqboostDuration()) {
            GenericSelectView dbduration = new GenericSelectView();
            dbduration.setTitle(getString(R.string.devfreq_boost_ms) + (" (ms)"));
            dbduration.setSummary(getString(R.string.devfreq_boost_ms_summary));
            dbduration.setValue(DevfreqBoost.getDevfreqboostDuration());
            dbduration.setInputType(InputType.TYPE_CLASS_NUMBER);
            dbduration.setOnGenericValueListener((genericSelectView, value) -> {
                DevfreqBoost.setDevfreqboostDuration(value, getActivity());
                genericSelectView.setValue(value);
                getHandler().postDelayed(() -> dbduration.setValue(DevfreqBoost.getDevfreqboostDuration()), 500);
            });

            devfreqboost.addItem(dbduration);
        }

        if (DevfreqBoost.haswakeboostduration()) {
            GenericSelectView wakeBoostMS = new GenericSelectView();
            wakeBoostMS.setTitle(getString(R.string.wake_boost_duration) + (" (ms)"));
            wakeBoostMS.setSummary(("Set ") + getString(R.string.wake_boost_duration));
            wakeBoostMS.setValue(DevfreqBoost.getwakeboostduration());
            wakeBoostMS.setInputType(InputType.TYPE_CLASS_NUMBER);
            wakeBoostMS.setOnGenericValueListener((genericSelectView, value) -> {
                DevfreqBoost.setwakeboostduration(value, getActivity());
                genericSelectView.setValue(value);
                getHandler().postDelayed(() -> wakeBoostMS.setValue(DevfreqBoost.getwakeboostduration()), 500);
            });

            devfreqboost.addItem(wakeBoostMS);
        }

        if (DevfreqBoost.hasDevfreqboostFreq()) {
            GenericSelectView dbfreq = new GenericSelectView();
            dbfreq.setTitle(getString(R.string.devfreq_boost_freq) + (" (Hz)"));
            dbfreq.setSummary(getString(R.string.devfreq_boost_freq_summary));
            dbfreq.setValue(DevfreqBoost.getDevfreqboostFreq());
            dbfreq.setInputType(InputType.TYPE_CLASS_NUMBER);
            dbfreq.setOnGenericValueListener((genericSelectView, value) -> {
                DevfreqBoost.setDevfreqboostFreq(value, getActivity());
                genericSelectView.setValue(value);
                getHandler().postDelayed(() -> dbfreq.setValue(DevfreqBoost.getDevfreqboostFreq()), 500);
            });

            devfreqboost.addItem(dbfreq);
        }

        if (devfreqboost.size() > 0) {
            items.add(devfreqboost);
        }
    }

    private Integer m2dFreq;
    private List<Integer> m2dFreqs;
    private Integer mBusy;
    private Integer mFreq;
    private List<Integer> mFreqs;
    private int mMaxFreqVal;
    private int mMinFreqVal;
    private String mGovernorStr;
    private String mMtkStatusStr;
    private int mLastMaxFreqVal = -1;
    private int mLastMinFreqVal = -1;
    private String mLastGovernorStr;
    private String mLastMtkStatusStr;

    @Override
    protected void refreshThread() {
        super.refreshThread();

        m2dFreq = mGPUFreq.has2dCurFreq() ? mGPUFreq.get2dCurFreq() : null;
        if (m2dFreqs == null) {
            m2dFreqs = mGPUFreq.get2dAvailableFreqs();
        }
        mBusy = mGPUFreq.hasBusy() ? mGPUFreq.getBusy() : null;
        mFreq = mGPUFreq.hasCurFreq() ? mGPUFreq.getCurFreqMhz() : null;
        if (mFreqs == null) {
            mFreqs = mGPUFreq.getAvailableFreqs();
        }
        if (mMaxFreq != null) {
            mMaxFreqVal = mGPUFreq.getMaxFreq();
        }
        if (mMinFreq != null) {
            mMinFreqVal = mGPUFreq.getMinFreq();
        }
        if (mGovernor != null) {
            mGovernorStr = mGPUFreq.getGovernor();
        }
        if (mMtkStatusView != null) {
            mMtkStatusStr = GPUMisc.getMtkGpufreqStatusSummary();
        }
    }

    @Override
    protected void refresh() {
        super.refresh();
        if (!isAdded() || getActivity() == null) {
            return;
        }

        if (m2dCurFreq != null && m2dFreq != null && m2dFreqs != null && !m2dFreqs.isEmpty()) {
            float maxFreq = m2dFreqs.get(m2dFreqs.size() - 1);
            m2dCurFreq.setText((m2dFreq / 1000000) + getString(R.string.mhz));
            float per = (float) m2dFreq / maxFreq * 100f;
            m2dCurFreq.addPercentage(Math.round(per > 100 ? 100 : per < 0 ? 0 : per));
        }

        if (mBusyGraph != null && mBusy != null) {
            int load = Math.max(0, Math.min(100, mBusy));
            mBusyGraph.setText(load + "%");
            mBusyGraph.addPercentage(load);
        }

        if (mCurFreq != null && mFreq != null && mFreqs != null && !mFreqs.isEmpty()) {
            int availOffset = mGPUFreq.getAvailableFreqsOffset();
            int freqMhz = mFreq;
            int maxFreqMhz = availOffset > 0 ? mFreqs.get(mFreqs.size() - 1) / availOffset
                    : GPUFreq.toMhz(mFreqs.get(mFreqs.size() - 1));

            String text = "";
            int load = -1;
            if (mBusyGraph == null && mBusy != null) {
                load = Math.max(0, Math.min(100, mBusy));
                text += load + "% - ";
            }
            text += freqMhz + getString(R.string.mhz);
            mCurFreq.setText(text);
            float per = maxFreqMhz > 0 ? (float) freqMhz / maxFreqMhz * 100f : 0f;
            mCurFreq.addPercentage(Math.round(Math.max(0f, Math.min(100f, per))));
        }

        if (mMaxFreq != null && mMaxFreqVal != 0 && mMaxFreqVal != mLastMaxFreqVal
                && mGPUFreq.getMaxFreqOffset() > 0) {
            mLastMaxFreqVal = mMaxFreqVal;
            mMaxFreq.setItem((mMaxFreqVal / mGPUFreq.getMaxFreqOffset()) + getString(R.string.mhz));
        }
        if (mMinFreq != null && mMinFreqVal != 0 && mMinFreqVal != mLastMinFreqVal
                && mGPUFreq.getMinFreqOffset() > 0) {
            mLastMinFreqVal = mMinFreqVal;
            mMinFreq.setItem((mMinFreqVal / mGPUFreq.getMinFreqOffset()) + getString(R.string.mhz));
        }
        if (mGovernor != null && mGovernorStr != null && !mGovernorStr.isEmpty()
                && !mGovernorStr.equals(mLastGovernorStr)) {
            mLastGovernorStr = mGovernorStr;
            mGovernor.setItem(mGovernorStr);
        }
        if (mMtkStatusView != null && mMtkStatusStr != null && !mMtkStatusStr.isEmpty()
                && !mMtkStatusStr.equals(mLastMtkStatusStr)) {
            mLastMtkStatusStr = mMtkStatusStr;
            mMtkStatusView.setSummary(mMtkStatusStr);
        }
    }

}
