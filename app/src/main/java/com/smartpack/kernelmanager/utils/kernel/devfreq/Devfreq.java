package com.smartpack.kernelmanager.utils.kernel.devfreq;

import android.content.Context;

import com.smartpack.kernelmanager.fragments.ApplyOnBootFragment;
import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.utils.root.Control;
import com.smartpack.kernelmanager.utils.root.RootUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Discovers and controls non-shader-GPU Linux devfreq buses (MediaTek DVFSRC, Qualcomm DDR/LLCC/BW, UFS).
 */
public final class Devfreq {

    private static final String DEVFREQ_DIR = "/sys/class/devfreq";

    public static final class DeviceNode {
        public final String id;
        public final String displayName;
        public final String basePath;

        DeviceNode(String id, String displayName, String basePath) {
            this.id = id;
            this.displayName = displayName;
            this.basePath = basePath;
        }

        public List<Long> getAvailableFrequencies() {
            return parseFrequencies(Utils.readFile(basePath + "/available_frequencies"));
        }

        public List<String> getAvailableGovernors() {
            String raw = Utils.readFile(basePath + "/available_governors").trim();
            List<String> govs = new ArrayList<>();
            if (raw.isEmpty()) return govs;
            for (String token : raw.split("\\s+")) {
                if (!token.isEmpty()) govs.add(token);
            }
            return govs;
        }

        public long getCurFreq() {
            return parseLongSafe(Utils.readFile(basePath + "/cur_freq"));
        }

        public long getMinFreq() {
            return parseLongSafe(Utils.readFile(basePath + "/min_freq"));
        }

        public long getMaxFreq() {
            return parseLongSafe(Utils.readFile(basePath + "/max_freq"));
        }

        public String getGovernor() {
            return Utils.readFile(basePath + "/governor").trim();
        }

        public boolean hasMinFreq() {
            return Utils.existFile(basePath + "/min_freq");
        }

        public boolean hasMaxFreq() {
            return Utils.existFile(basePath + "/max_freq");
        }

        public boolean hasGovernor() {
            return Utils.existFile(basePath + "/governor") && !getAvailableGovernors().isEmpty();
        }

        public void setMinFreq(long freq, Context context) {
            String path = basePath + "/min_freq";
            Control.runSetting(Control.write(String.valueOf(freq), path),
                    ApplyOnBootFragment.DEVFREQ, path, context);
        }

        public void setMaxFreq(long freq, Context context) {
            String path = basePath + "/max_freq";
            Control.runSetting(Control.write(String.valueOf(freq), path),
                    ApplyOnBootFragment.DEVFREQ, path, context);
        }

        public void setGovernor(String governor, Context context) {
            String path = basePath + "/governor";
            Control.runSetting(Control.write(governor, path),
                    ApplyOnBootFragment.DEVFREQ, path, context);
        }
    }

    private Devfreq() {
    }

    public static List<DeviceNode> getDevices() {
        List<DeviceNode> devices = new ArrayList<>();
        List<String> names = new ArrayList<>();
        File dir = new File(DEVFREQ_DIR);
        File[] children = dir.listFiles();
        if (children != null) {
            for (File child : children) {
                names.add(child.getName());
            }
        } else {
            String ls = RootUtils.runAndGetOutput("ls -1 " + DEVFREQ_DIR + " 2>/dev/null");
            if (!ls.isEmpty()) {
                for (String line : ls.split("\\r?\\n")) {
                    String t = line.trim();
                    if (!t.isEmpty()) names.add(t);
                }
            }
        }
        Collections.sort(names);
        for (String name : names) {
            if (isShaderGpuDevfreq(name)) {
                continue;
            }
            String base = DEVFREQ_DIR + "/" + name;
            if (Utils.existFile(base + "/available_frequencies")
                    || Utils.existFile(base + "/available_governors")) {
                devices.add(new DeviceNode(name, formatDisplayName(name), base));
            }
        }
        return devices;
    }

    public static boolean supported() {
        return !getDevices().isEmpty();
    }

    /**
     * Excludes 3D GPU shader devfreq entries (handled by GPUFreq) while keeping GPU/DDR bus monitors.
     */
    public static boolean isShaderGpuDevfreq(String nodeName) {
        if (nodeName == null) return false;
        String lower = nodeName.toLowerCase(Locale.US);
        if (lower.contains("bw") || lower.contains("busmon") || lower.contains("dvfsrc")) {
            return false;
        }
        return lower.contains("kgsl-3d0") || lower.endsWith(".mali") || lower.equals("mali0")
                || lower.endsWith("gpu");
    }

    public static String formatDisplayName(String nodeName) {
        if (nodeName == null) return "";
        String cleaned = nodeName.replace("soc:qcom,", "").replace("mtk-", "MTK ");
        return cleaned.toUpperCase(Locale.US).equals(cleaned) ? cleaned : cleaned;
    }

    public static List<Long> parseFrequencies(String raw) {
        List<Long> freqs = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) {
            return freqs;
        }
        for (String token : raw.trim().split("\\s+")) {
            long val = parseLongSafe(token);
            if (val >= 0 && !freqs.contains(val)) {
                freqs.add(val);
            }
        }
        Collections.sort(freqs);
        return freqs;
    }

    public static String formatDevfreqValue(long raw) {
        if (raw <= 0) {
            return String.valueOf(Math.max(0L, raw));
        }
        if (raw >= 1_000_000L) {
            return (raw / 1_000_000L) + " MHz";
        }
        if (raw >= 100_000L) {
            return (raw / 1_000L) + " MHz";
        }
        return String.valueOf(raw);
    }

    private static long parseLongSafe(String raw) {
        if (raw == null) return -1L;
        String t = raw.trim();
        if (t.isEmpty()) return -1L;
        try {
            return Long.parseLong(t);
        } catch (NumberFormatException ignored) {
            return -1L;
        }
    }
}
