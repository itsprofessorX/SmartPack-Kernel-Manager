/*
 * Copyright (C) 2021-2022 sunilpaulmathew <sunil.kde@gmail.com>
 *
 * This file is part of SmartPack Kernel Manager, which is a heavily modified version of Kernel Adiutor,
 * originally developed by Willi Ye <williye97@gmail.com>
 *
 * Both SmartPack Kernel Manager & Kernel Adiutor are free softwares: you can redistribute it
 * and/or modify it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * SmartPack Kernel Manager is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with SmartPack Kernel Manager.  If not, see <http://www.gnu.org/licenses/>.
 *
 */

package com.smartpack.kernelmanager.utils.kernel.gpu;

import android.content.Context;

import com.smartpack.kernelmanager.fragments.ApplyOnBootFragment;
import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.utils.root.Control;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/*
 * Created by sunilpaulmathew <sunil.kde@gmail.com> on July 08, 2019
 */
public class GPUMisc {

    // Qualcomm Snapdragon (KGSL)
    private static final String KGSL = "/sys/class/kgsl/kgsl-3d0";
    private static final String GPU_POWER_LEVEL = KGSL + "/default_pwrlevel";
    private static final String GPU_MIN_POWER_LEVEL = KGSL + "/min_pwrlevel";
    private static final String GPU_MAX_POWER_LEVEL = KGSL + "/max_pwrlevel";
    private static final String GPU_THERMAL_POWER_LEVEL = KGSL + "/thermal_pwrlevel";
    private static final String GPU_THROTTLING = KGSL + "/throttling";
    private static final String GPU_BUS_SPLIT = KGSL + "/bus_split";

    // ARM Mali / MediaTek GED & gpufreq
    private static final String MALI_POWER_POLICY = "/sys/class/misc/mali0/device/power_policy";
    public static final String GED_HAL = "/sys/kernel/ged/hal";
    public static final String GED_PARAMS = "/sys/module/ged/parameters";
    private static final String GED_GPU_DVFS_ENABLE = GED_PARAMS + "/gpu_dvfs_enable";
    private static final String GED_BOOST_ENABLE = GED_PARAMS + "/ged_boost_enable";
    private static final String GED_GPU_BOOST_ENABLE = GED_PARAMS + "/boost_gpu_enable";
    private static final String GED_GAME_MODE = GED_PARAMS + "/gx_game_mode";
    private static final String GED_SMART_BOOST = GED_PARAMS + "/ged_smart_boost";

    private static final String GPUFREQV2_DIR = "/proc/gpufreqv2";
    private static final String GPUFREQV2_OPP_TABLE = GPUFREQV2_DIR + "/gpu_working_opp_table";
    private static final String GPUFREQV2_STATUS = GPUFREQV2_DIR + "/gpufreq_status";
    private static final String GPUFREQV2_FIX_OPP = GPUFREQV2_DIR + "/fix_target_opp_index";

    private static final String GPUFREQ_DIR = "/proc/gpufreq";
    private static final String GPUFREQ_OPP_DUMP = GPUFREQ_DIR + "/gpufreq_opp_dump";
    private static final String GPUFREQ_OPP_FREQ = GPUFREQ_DIR + "/gpufreq_opp_freq";

    public static class MtkOppEntry {
        public final int index;
        public final int freqKhz;
        public final int volt;
        public final int vsram;
        public final int power;

        MtkOppEntry(int index, int freqKhz, int volt, int vsram, int power) {
            this.index = index;
            this.freqKhz = freqKhz;
            this.volt = volt;
            this.vsram = vsram;
            this.power = power;
        }
    }

    public static String getgpuPwrLevel() {
        return Utils.readFile(GPU_POWER_LEVEL);
    }

    public static void setgpuPwrLevel(String value, Context context) {
        run(Control.write(String.valueOf(value), GPU_POWER_LEVEL), GPU_POWER_LEVEL, context);
    }

    public static boolean hasgpuPwrLevel() {
        return Utils.existFile(GPU_POWER_LEVEL);
    }

    public static boolean hasMinPwrLevel() {
        return Utils.existFile(GPU_MIN_POWER_LEVEL);
    }

    public static String getMinPwrLevel() {
        return Utils.readFile(GPU_MIN_POWER_LEVEL);
    }

    public static void setMinPwrLevel(String value, Context context) {
        run(Control.write(String.valueOf(value), GPU_MIN_POWER_LEVEL), GPU_MIN_POWER_LEVEL, context);
    }

    public static boolean hasMaxPwrLevel() {
        return Utils.existFile(GPU_MAX_POWER_LEVEL);
    }

    public static String getMaxPwrLevel() {
        return Utils.readFile(GPU_MAX_POWER_LEVEL);
    }

    public static void setMaxPwrLevel(String value, Context context) {
        run(Control.write(String.valueOf(value), GPU_MAX_POWER_LEVEL), GPU_MAX_POWER_LEVEL, context);
    }

    public static boolean hasThermalPwrLevel() {
        return Utils.existFile(GPU_THERMAL_POWER_LEVEL);
    }

    public static String getThermalPwrLevel() {
        return Utils.readFile(GPU_THERMAL_POWER_LEVEL);
    }

    public static void setThermalPwrLevel(String value, Context context) {
        run(Control.write(String.valueOf(value), GPU_THERMAL_POWER_LEVEL), GPU_THERMAL_POWER_LEVEL, context);
    }

    public static boolean hasGPUThrottling() {
        return Utils.existFile(GPU_THROTTLING);
    }

    public static void enableGPUThrottling(boolean enable, Context context) {
        run(Control.write(enable ? "1" : "0", GPU_THROTTLING), GPU_THROTTLING, context);
    }

    public static boolean isGPUThrottlingEnabled() {
        return Utils.readFile(GPU_THROTTLING).equals("1");
    }

    public static boolean hasBusSplit() {
        return Utils.existFile(GPU_BUS_SPLIT);
    }

    public static boolean isBusSplitEnabled() {
        return Utils.readFile(GPU_BUS_SPLIT).equals("1");
    }

    public static void enableBusSplit(boolean enable, Context context) {
        run(Control.write(enable ? "1" : "0", GPU_BUS_SPLIT), GPU_BUS_SPLIT, context);
    }

    // Mali Power Policy
    public static boolean hasPowerPolicy() {
        return Utils.existFile(MALI_POWER_POLICY);
    }

    public static List<String> getAvailablePowerPolicies() {
        List<String> list = new ArrayList<>();
        String content = Utils.readFile(MALI_POWER_POLICY).trim();
        for (String token : content.split("\\s+")) {
            String cleaned = token.replace("[", "").replace("]", "").trim();
            if (!cleaned.isEmpty()) {
                list.add(cleaned);
            }
        }
        return list;
    }

    public static String getPowerPolicy() {
        String content = Utils.readFile(MALI_POWER_POLICY).trim();
        for (String token : content.split("\\s+")) {
            if (token.startsWith("[") && token.endsWith("]")) {
                return token.substring(1, token.length() - 1);
            }
        }
        return "";
    }

    public static void setPowerPolicy(String policy, Context context) {
        run(Control.write(policy, MALI_POWER_POLICY), MALI_POWER_POLICY, context);
    }

    // MediaTek GED controls
    public static boolean hasGedHal() {
        return Utils.existFile(GED_HAL);
    }

    public static boolean hasGedParams() {
        return Utils.existFile(GED_PARAMS);
    }

    public static boolean hasGpuDvfsEnable() {
        return Utils.existFile(GED_GPU_DVFS_ENABLE);
    }

    public static boolean isGpuDvfsEnabled() {
        return Utils.readFile(GED_GPU_DVFS_ENABLE).trim().equals("1");
    }

    public static void enableGpuDvfs(boolean enable, Context context) {
        run(Control.write(enable ? "1" : "0", GED_GPU_DVFS_ENABLE), GED_GPU_DVFS_ENABLE, context);
    }

    public static boolean hasGedBoostEnable() {
        return Utils.existFile(GED_BOOST_ENABLE);
    }

    public static boolean isGedBoostEnabled() {
        return Utils.readFile(GED_BOOST_ENABLE).trim().equals("1");
    }

    public static void enableGedBoost(boolean enable, Context context) {
        run(Control.write(enable ? "1" : "0", GED_BOOST_ENABLE), GED_BOOST_ENABLE, context);
    }

    public static boolean hasGpuBoostEnable() {
        return Utils.existFile(GED_GPU_BOOST_ENABLE);
    }

    public static boolean isGpuBoostEnabled() {
        return Utils.readFile(GED_GPU_BOOST_ENABLE).trim().equals("1");
    }

    public static void enableGpuBoost(boolean enable, Context context) {
        run(Control.write(enable ? "1" : "0", GED_GPU_BOOST_ENABLE), GED_GPU_BOOST_ENABLE, context);
    }

    public static boolean hasGameMode() {
        return Utils.existFile(GED_GAME_MODE);
    }

    public static boolean isGameModeEnabled() {
        return Utils.readFile(GED_GAME_MODE).trim().equals("1");
    }

    public static void enableGameMode(boolean enable, Context context) {
        run(Control.write(enable ? "1" : "0", GED_GAME_MODE), GED_GAME_MODE, context);
    }

    public static boolean hasGedSmartBoost() {
        return Utils.existFile(GED_SMART_BOOST);
    }

    public static String getGedSmartBoost() {
        return Utils.readFile(GED_SMART_BOOST).trim();
    }

    public static void setGedSmartBoost(String value, Context context) {
        run(Control.write(String.valueOf(value), GED_SMART_BOOST), GED_SMART_BOOST, context);
    }

    // MediaTek gpufreq / gpufreqv2
    public static boolean hasMtkGpufreqV2() {
        return Utils.existFile(GPUFREQV2_OPP_TABLE);
    }

    public static boolean hasMtkOppLock() {
        return (Utils.existFile(GPUFREQV2_FIX_OPP) && Utils.existFile(GPUFREQV2_OPP_TABLE))
                || (Utils.existFile(GPUFREQ_OPP_FREQ) && Utils.existFile(GPUFREQ_OPP_DUMP));
    }

    public static List<MtkOppEntry> getMtkOppTable() {
        if (Utils.existFile(GPUFREQV2_OPP_TABLE)) {
            return parseMtkOppTable(Utils.readFile(GPUFREQV2_OPP_TABLE), true);
        }
        if (Utils.existFile(GPUFREQ_OPP_DUMP)) {
            return parseMtkOppTable(Utils.readFile(GPUFREQ_OPP_DUMP), false);
        }
        return new ArrayList<>();
    }

    public static List<MtkOppEntry> parseMtkOppTable(String content, boolean isV2) {
        List<MtkOppEntry> list = new ArrayList<>();
        if (content == null || content.isEmpty()) {
            return list;
        }
        if (isV2) {
            Pattern pattern = Pattern.compile(
                    "\\[(\\d+)\\]\\s*freq:\\s*(\\d+)(?:,\\s*volt:\\s*(\\d+))?(?:,\\s*vsram:\\s*(\\d+))?(?:.*power:\\s*(\\d+))?");
            for (String line : content.split("\\r?\\n")) {
                Matcher m = pattern.matcher(line);
                if (m.find()) {
                    list.add(new MtkOppEntry(
                            Utils.strToInt(m.group(1)),
                            Utils.strToInt(m.group(2)),
                            m.group(3) != null ? Utils.strToInt(m.group(3)) : 0,
                            m.group(4) != null ? Utils.strToInt(m.group(4)) : 0,
                            m.group(5) != null ? Utils.strToInt(m.group(5)) : 0
                    ));
                }
            }
        } else {
            Pattern pattern = Pattern.compile("\\[(\\d+)\\].*?freq\\s*=\\s*(\\d+).*?volt\\s*=\\s*(\\d+)");
            for (String line : content.split("\\r?\\n")) {
                Matcher m = pattern.matcher(line);
                if (m.find()) {
                    list.add(new MtkOppEntry(
                            Utils.strToInt(m.group(1)),
                            Utils.strToInt(m.group(2)),
                            Utils.strToInt(m.group(3)),
                            0,
                            0
                    ));
                }
            }
        }
        return list;
    }

    public static int getMtkFixedOppIndex() {
        if (Utils.existFile(GPUFREQV2_FIX_OPP)) {
            String raw = Utils.readFile(GPUFREQV2_FIX_OPP).trim();
            Matcher m = Pattern.compile("(-?\\d+)\\s*$").matcher(raw);
            if (m.find()) {
                try {
                    return Integer.parseInt(m.group(1));
                } catch (NumberFormatException ignored) {
                }
            }
            return -1;
        }
        if (Utils.existFile(GPUFREQ_OPP_FREQ)) {
            String raw = Utils.readFile(GPUFREQ_OPP_FREQ).trim();
            Matcher m = Pattern.compile("(\\d+)\\s*$").matcher(raw);
            if (m.find()) {
                int freq = Utils.strToInt(m.group(1));
                if (freq > 0) {
                    List<MtkOppEntry> opps = getMtkOppTable();
                    for (int i = 0; i < opps.size(); i++) {
                        if (opps.get(i).freqKhz == freq) {
                            return opps.get(i).index;
                        }
                    }
                }
            }
        }
        return -1;
    }

    public static void setMtkFixedOpp(int oppIndex, int freqKhz, Context context) {
        if (Utils.existFile(GPUFREQV2_FIX_OPP)) {
            run(Control.write(String.valueOf(oppIndex), GPUFREQV2_FIX_OPP), GPUFREQV2_FIX_OPP, context);
        } else if (Utils.existFile(GPUFREQ_OPP_FREQ)) {
            run(Control.write(oppIndex < 0 ? "0" : String.valueOf(freqKhz), GPUFREQ_OPP_FREQ), GPUFREQ_OPP_FREQ, context);
        }
    }

    public static boolean hasMtkGpufreqStatus() {
        return Utils.existFile(GPUFREQV2_STATUS);
    }

    public static String getMtkGpufreqStatusSummary() {
        return parseMtkGpufreqStatusSummary(Utils.readFile(GPUFREQV2_STATUS));
    }

    public static String parseMtkGpufreqStatusSummary(String content) {
        if (content == null || content.isEmpty()) {
            return "";
        }
        String opp = "", freq = "", volt = "", temp = "";
        Matcher oppM = Pattern.compile("\\[GPU\\s+OPP\\]\\s*Index:\\s*(\\d+),\\s*Freq:\\s*(\\d+),\\s*Volt:\\s*(\\d+)").matcher(content);
        if (oppM.find()) {
            opp = oppM.group(1);
            freq = String.valueOf(Utils.strToInt(oppM.group(2)) / 1000);
            volt = String.format(Locale.US, "%.1f", Utils.strToInt(oppM.group(3)) / 100.0);
        }
        Matcher tempM = Pattern.compile("Temperature:\\s*([^,\\r\\n]+)").matcher(content);
        if (tempM.find()) {
            temp = tempM.group(1).trim().replace("'C", "°C");
        }
        StringBuilder sb = new StringBuilder();
        if (!opp.isEmpty()) {
            sb.append("OPP ").append(opp).append(" • ").append(freq).append(" MHz • ").append(volt).append(" mV");
        }
        if (!temp.isEmpty()) {
            if (sb.length() > 0) sb.append(" • ");
            sb.append(temp);
        }
        return sb.toString();
    }

    public static boolean hasMtkSection() {
        return hasGedHal() || hasGedParams() || hasMtkGpufreqV2() || hasMtkGpufreqStatus() || hasPowerPolicy();
    }

    public static boolean supported() {
        return hasgpuPwrLevel() || hasMinPwrLevel() || hasMaxPwrLevel() || hasThermalPwrLevel()
                || hasGPUThrottling() || hasBusSplit() || hasMtkSection();
    }

    private static void run(String command, String id, Context context) {
        Control.runSetting(command, ApplyOnBootFragment.GPU, id, context);
    }

}
