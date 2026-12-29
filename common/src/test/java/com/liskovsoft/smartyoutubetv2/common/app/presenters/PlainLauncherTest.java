package com.liskovsoft.smartyoutubetv2.common.app.presenters;

import android.app.Application;
import android.content.Intent;
import android.net.Uri;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 27, application = Application.class)
public class PlainLauncherTest {
    private static final String EDIFY = "org.smarttube.beta";

    @Test public void emptyMainOnlySkipsParsingForEdify() {
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        assertTrue(SplashPresenter.isPlainLauncher(main, EDIFY));
        assertFalse(SplashPresenter.isPlainLauncher(main, "org.smarttube.stable"));
        assertFalse(SplashPresenter.isPlainLauncher(null, EDIFY));
    }

    @Test public void preserveExternalAndAccountRouting() {
        assertFalse(SplashPresenter.isPlainLauncher(new Intent(Intent.ACTION_VIEW), EDIFY));
        assertFalse(SplashPresenter.isPlainLauncher(new Intent(Intent.ACTION_MAIN, Uri.parse("https://youtu.be/test")), EDIFY));
        assertFalse(SplashPresenter.isPlainLauncher(new Intent(Intent.ACTION_MAIN).putExtra("account_name", "a"), EDIFY));
    }
}
