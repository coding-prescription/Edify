package com.liskovsoft.smartyoutubetv2.common.misc;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Resources;

import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27)
public class EdifySettingsMenuTest {
    @Test public void settingsOnlyRegistersCurrentActionsInTheirOriginalOrder() {
        Context app = RuntimeEnvironment.getApplication();
        Resources real = app.getResources();
        Resources labels = new Resources(real.getAssets(), real.getDisplayMetrics(), real.getConfiguration()) {
            @Override public String getString(int id) { return "setting " + id; }
        };
        Context context = new ContextWrapper(app) {
            @Override public Resources getResources() { return labels; }
        };
        List<SettingsItem> items = AppDataSourceManager.instance().getSettingItems(context);
        assertEquals(Arrays.asList(R.drawable.settings_account, R.drawable.settings_cast,
                R.drawable.settings_language, R.drawable.settings_app, R.drawable.settings_main_ui,
                R.drawable.settings_player, R.drawable.settings_search, R.drawable.settings_block),
                items.stream().map(item -> item.imageResId).collect(Collectors.toList()));
        items.forEach(item -> assertNotNull(item.onClick));
    }
}
