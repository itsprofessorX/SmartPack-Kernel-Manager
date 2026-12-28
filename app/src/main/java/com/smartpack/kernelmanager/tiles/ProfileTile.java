package com.smartpack.kernelmanager.tiles;

import android.annotation.TargetApi;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.database.tools.profiles.PerAppProfiles;
import com.smartpack.kernelmanager.database.tools.profiles.Profiles;
import com.smartpack.kernelmanager.utils.Prefs;

import java.util.List;
import java.util.concurrent.Executors;

/**
 * Android Quick Settings tile cycling through user-created Kernel Manager Profiles.
 */
@TargetApi(Build.VERSION_CODES.N)
public class ProfileTile extends TileService {

    private static final String KEY_ACTIVE_PROFILE = "qs_active_profile_name";

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileUi();
    }

    @Override
    public void onClick() {
        super.onClick();
        List<Profiles.ProfileItem> items = new Profiles(this).getAllProfiles();
        if (items.isEmpty()) {
            updateTileUi();
            return;
        }
        String current = Prefs.getString(KEY_ACTIVE_PROFILE, "", this);
        int nextIdx = 0;
        for (int i = 0; i < items.size(); i++) {
            if (current.equals(items.get(i).getName())) {
                nextIdx = (i + 1) % items.size();
                break;
            }
        }
        final String nextName = items.get(nextIdx).getName();
        if (nextName == null || nextName.isEmpty()) return;

        Prefs.saveString(KEY_ACTIVE_PROFILE, nextName, this);
        updateTileUi();

        Executors.newSingleThreadExecutor().execute(() ->
                PerAppProfiles.applyProfileByName(getApplicationContext(), nextName));
    }

    private void updateTileUi() {
        Tile tile = getQsTile();
        if (tile == null) return;

        List<Profiles.ProfileItem> items = new Profiles(this).getAllProfiles();
        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_layers));
        if (items.isEmpty()) {
            tile.setLabel(getString(R.string.no_profiles));
            tile.setState(Tile.STATE_INACTIVE);
        } else {
            String active = Prefs.getString(KEY_ACTIVE_PROFILE, items.get(0).getName(), this);
            tile.setLabel(active != null && !active.isEmpty() ? active : getString(R.string.profile));
            tile.setState(Tile.STATE_ACTIVE);
        }
        tile.updateTile();
    }
}
