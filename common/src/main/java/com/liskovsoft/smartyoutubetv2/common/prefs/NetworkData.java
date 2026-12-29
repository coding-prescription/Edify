package com.liskovsoft.smartyoutubetv2.common.prefs;

import android.content.Context;
import android.os.Build.VERSION;
import com.liskovsoft.sharedutils.prefs.SharedPreferencesBase;
import com.liskovsoft.sharedutils.helpers.FileHelpers;
import com.liskovsoft.sharedutils.helpers.Helpers;
import java.io.File;

import com.liskovsoft.smartyoutubetv2.common.prefs.common.DataSaverBase;

public class NetworkData extends DataSaverBase {
    private static NetworkData sInstance;

    private NetworkData(Context context) {
        super(context, true);
    }

    public static NetworkData instance(Context context) {
        if (sInstance == null) {
            sInstance = new NetworkData(context);
        }

        return sInstance;
    }

    // Read the same global slot as DataSaverBase, without constructing AppPrefs.
    // AppPrefs registers with the account manager, which can immediately start HTTP work.
    // Leave migration and writes to the canonical preference owner.
    public static boolean startupConscryptEnabled(Context context) {
        String key = NetworkData.class.getSimpleName();
        File file = new File(FileHelpers.getFilesDir(context), AppPrefs.PREFS_DIR + "/" + key);
        String raw = AppPrefs.readSnapshot(file);
        if (raw == null) raw = new SharedPreferencesBase(context).getString(key, null);
        return conscryptFlag(raw, VERSION.SDK_INT);
    }

    static boolean conscryptFlag(String raw, int sdk) {
        String[] parts = Helpers.splitData(raw);
        return parts == null || parts.length == 0 ? sdk < 21 : Helpers.parseBoolean(parts[0]);
    }

    public boolean isConscryptEnabled() {
        // Android 4.x: no TLS 1.2 by default, no GCM/SHA-2 suites -> GitHub rejects the handshake
        // (breaks "Check for updates"). Other hosts work fine. Not needed on Android 5.0+.
        return getBoolean(0, VERSION.SDK_INT < 21);
    }

    public void setConscryptEnabled(boolean enable) {
        setBoolean(0, enable);
    }
}
