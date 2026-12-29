package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Resources;

import com.liskovsoft.smartyoutubetv2.tv.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 27)
public class SectionDrawerIconTest {
    @Test public void replacementActionUsesSameLogoAsTheTab() {
        Context app = RuntimeEnvironment.getApplication();
        Resources real = app.getResources();
        Resources labels = new Resources(real.getAssets(), real.getDisplayMetrics(), real.getConfiguration()) {
            @Override public CharSequence getText(int id) {
                return id == R.string.edify_tiktok_replace_tiktoks ? "Replace with TikToks" : super.getText(id);
            }
        };
        Context context = new ContextWrapper(app) {
            @Override public Resources getResources() { return labels; }
        };
        assertEquals(R.drawable.edify_tab_tiktok, SectionDrawer.defaultActionIcon(context, "Replace with TikToks"));
        assertEquals(R.drawable.edify_section_options, SectionDrawer.defaultActionIcon(context, "Replace with Playlists"));
    }
}
