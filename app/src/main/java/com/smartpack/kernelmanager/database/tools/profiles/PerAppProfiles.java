package com.smartpack.kernelmanager.database.tools.profiles;

import android.content.Context;

import com.smartpack.kernelmanager.services.boot.ApplyOnBoot;
import com.smartpack.kernelmanager.utils.kernel.cpu.CPUFreq;
import com.smartpack.kernelmanager.utils.root.Control;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Persists package-to-profile mappings for automatic Per-App Profile switching.
 */
public final class PerAppProfiles {

    private static final String FILE_NAME = "per_app_profiles.json";

    private PerAppProfiles() {
    }

    public static synchronized Map<String, String> getMappings(Context context) {
        Map<String, String> map = new LinkedHashMap<>();
        if (context == null) return map;
        File file = new File(context.getFilesDir(), FILE_NAME);
        if (!file.exists()) return map;
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            if (sb.length() == 0) return map;
            JSONObject obj = new JSONObject(sb.toString());
            Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String pkg = keys.next();
                String profile = obj.optString(pkg, "");
                if (!pkg.isEmpty() && !profile.isEmpty()) {
                    map.put(pkg, profile);
                }
            }
        } catch (IOException | JSONException ignored) {
        }
        return map;
    }

    public static synchronized String getProfileForPackage(Context context, String packageName) {
        if (packageName == null || packageName.isEmpty()) return null;
        return getMappings(context).get(packageName);
    }

    public static synchronized void setProfileForPackage(Context context, String packageName, String profileName) {
        if (context == null || packageName == null || packageName.isEmpty()) return;
        Map<String, String> map = getMappings(context);
        if (profileName == null || profileName.trim().isEmpty()) {
            map.remove(packageName);
        } else {
            map.put(packageName, profileName.trim());
        }
        saveMappings(context, map);
    }

    private static void saveMappings(Context context, Map<String, String> map) {
        JSONObject obj = new JSONObject();
        try {
            for (Map.Entry<String, String> entry : map.entrySet()) {
                obj.put(entry.getKey(), entry.getValue());
            }
            File file = new File(context.getFilesDir(), FILE_NAME);
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(obj.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (JSONException | IOException ignored) {
        }
    }

    /**
     * Executes all commands stored in a named {@link Profiles.ProfileItem} without mutating Apply-on-Boot settings.
     */
    public static boolean applyProfileByName(Context context, String profileName) {
        if (context == null || profileName == null || profileName.isEmpty()) return false;
        Profiles profiles = new Profiles(context);
        for (Profiles.ProfileItem item : profiles.getAllProfiles()) {
            if (profileName.equals(item.getName())) {
                for (Profiles.ProfileItem.CommandItem command : item.getCommands()) {
                    CPUFreq.ApplyCpu applyCpu;
                    if (command.getCommand().startsWith("#")
                            && ((applyCpu = new CPUFreq.ApplyCpu(command.getCommand().substring(1))).toString() != null)) {
                        for (String cmd : ApplyOnBoot.getApplyCpu(applyCpu)) {
                            Control.runSetting(cmd, null, null, null);
                        }
                    } else {
                        Control.runSetting(command.getCommand(), null, null, null);
                    }
                }
                return true;
            }
        }
        return false;
    }
}
