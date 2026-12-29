package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.view.View;
import android.widget.Button;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.tiktok.TikTokDestination;

import org.junit.Rule;
import org.junit.Test;

import static org.junit.Assert.*;

public class EdifyTikTokNavigationTest {
    @Rule public final ActivityTestRule<BrowseActivity> activity = new ActivityTestRule<>(BrowseActivity.class);

    @Test
    public void replacesTheExistingSlotAndRestoresThePlaylistLabel() {
        BrowseActivity host = activity.getActivity();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            boolean original = TikTokDestination.replacesPlaylists(host);
            View strip = host.getLayoutInflater().inflate(R.layout.edify_horizontal_navigation, null);
            BrowseFragment browse = (BrowseFragment) host.getSupportFragmentManager().findFragmentById(R.id.main_frame);
            assertNotNull(browse);
            EdifyHorizontalNavigation navigation = new EdifyHorizontalNavigation(host.getLayoutInflater(), strip, browse);
            Button slot = (Button) navigation.buttonFor(MediaGroup.TYPE_USER_PLAYLISTS);
            try {
                TikTokDestination.replacePlaylists(host, false);
                navigation.refreshPlaylistSlot();
                int parentPosition = ((android.view.ViewGroup) slot.getParent()).indexOfChild(slot);
                slot.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
                TikTokDestination.replacePlaylists(host, true);
                navigation.refreshPlaylistSlot();
                assertTrue(TikTokDestination.replacesPlaylists(host));
                assertEquals(host.getText(R.string.edify_tiktok_tab), slot.getText());
                assertEquals(host.getText(R.string.edify_tiktok_tab), slot.getContentDescription());
                View home = navigation.buttonFor(MediaGroup.TYPE_HOME);
                assertEquals(home.getBackground().getClass(), slot.getBackground().getClass());
                navigation.update(MediaGroup.TYPE_USER_PLAYLISTS);
                home.requestFocus();
                assertTrue(slot.isSelected());
                navigation.update(MediaGroup.TYPE_HOME);
                assertFalse(slot.isSelected());
                slot.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
                int labelWidth = (int) Math.ceil(slot.getPaint().measureText(slot.getText().toString()));
                assertTrue(slot.getMeasuredWidth() >= labelWidth + slot.getCompoundPaddingLeft()
                        + slot.getCompoundPaddingRight());
                assertEquals(parentPosition, ((android.view.ViewGroup) slot.getParent()).indexOfChild(slot));
                TikTokDestination.replacePlaylists(host, false);
                navigation.refreshPlaylistSlot();
                assertEquals(host.getText(R.string.header_playlists), slot.getText());
                assertNull(slot.getContentDescription());
                assertEquals(home.getPaddingStart(), slot.getPaddingStart());
                assertEquals(4, ((android.view.ViewGroup) slot.getParent()).getChildCount());
            } finally {
                TikTokDestination.replacePlaylists(host, original);
                navigation.refreshPlaylistSlot();
            }
        });
    }
}
