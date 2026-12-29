package com.liskovsoft.smartyoutubetv2.tv;

import android.app.Application;
import android.graphics.drawable.InsetDrawable;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class LaunchIconTest {
    @Test public void preRasterizationAndFinalSlotKeepSameLogoProportions() {
        InsetDrawable icon = (InsetDrawable) RuntimeEnvironment.getApplication().getDrawable(R.drawable.edify_launch_icon);
        for (int slot : new int[]{162, 288, 324, 576}) {
            icon.setBounds(0, 0, slot, slot);
            assertEquals(slot * 4 / 9, icon.getDrawable().getBounds().width());
            assertEquals(slot * 4 / 9, icon.getDrawable().getBounds().height());
            assertEquals(slot / 2, icon.getDrawable().getBounds().centerX());
        }
    }
}
