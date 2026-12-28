package com.smartpack.kernelmanager.utils.kernel.cpu;

import android.content.Context;

import com.smartpack.kernelmanager.fragments.ApplyOnBootFragment;
import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.utils.root.Control;

import java.util.ArrayList;
import java.util.List;

/**
 * Utilization clamping (Uclamp) helper for modern Android GKI / EAS kernels (/dev/cpuctl/*).
 */
public final class Uclamp {

    private static final String CPUCTL_BASE = "/dev/cpuctl";
    private static final String[] GROUPS = {
            "top-app",
            "foreground",
            "background",
            "system-background"
    };

    public static final class GroupNode {
        public final String name;
        public final String minPath;
        public final String maxPath;

        GroupNode(String name, String minPath, String maxPath) {
            this.name = name;
            this.minPath = minPath;
            this.maxPath = maxPath;
        }
    }

    private Uclamp() {
    }

    public static List<GroupNode> getGroups() {
        List<GroupNode> list = new ArrayList<>();
        for (String group : GROUPS) {
            String dir = CPUCTL_BASE + "/" + group;
            String minPath = dir + "/cpu.uclamp.min";
            String maxPath = dir + "/cpu.uclamp.max";
            boolean hasMin = Utils.existFile(minPath);
            boolean hasMax = Utils.existFile(maxPath);
            if (hasMin || hasMax) {
                list.add(new GroupNode(group, hasMin ? minPath : null, hasMax ? maxPath : null));
            }
        }
        return list;
    }

    public static boolean supported() {
        return !getGroups().isEmpty();
    }

    public static int getValue(String path) {
        if (path == null) return 0;
        return parseUclampPercent(Utils.readFile(path));
    }

    public static void setValue(String path, int percent, boolean isMax, Context context) {
        if (path == null) return;
        String formatted = formatUclampValue(percent, isMax);
        Control.runSetting(Control.write(formatted, path), ApplyOnBootFragment.CPU, path, context);
    }

    /**
     * Parses uclamp node strings such as "max", "0.00", "25", or "85.50" into 0..100 integer %.
     */
    public static int parseUclampPercent(String rawValue) {
        if (rawValue == null) return 0;
        String trimmed = rawValue.trim();
        if (trimmed.isEmpty()) return 0;
        if ("max".equalsIgnoreCase(trimmed)) {
            return 100;
        }
        try {
            double val = Double.parseDouble(trimmed);
            return Math.max(0, Math.min(100, (int) Math.round(val)));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    /**
     * Formats a 0..100 slider percentage for kernel sysfs write ("max" when max == 100%).
     */
    public static String formatUclampValue(int percent, boolean isMax) {
        int clamped = Math.max(0, Math.min(100, percent));
        if (isMax && clamped >= 100) {
            return "max";
        }
        return String.valueOf(clamped);
    }
}
