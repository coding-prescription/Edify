package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.os.Bundle;
import android.view.KeyEvent;
import android.view.ViewGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.utils.EdifyStartup;

import androidx.fragment.app.Fragment;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity;

public class BrowseActivity extends LeanbackActivity {
    private EdifyLaunch launch;
    private boolean awaitingInput;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        EdifyStartup.mark("browse_create");
        super.onCreate(savedInstanceState);
        EdifyStartup.mark("browse_inflate_start");
        try {
            setContentView(R.layout.fragment_main);
            EdifyStartup.mark("browse_inflated");
            Fragment fragment = getSupportFragmentManager().findFragmentById(R.id.main_frame);
            if ("org.smarttube.beta".equals(getPackageName()) && fragment instanceof BrowseFragment) {
                boolean requested = getIntent().getBooleanExtra(EdifyStartup.LAUNCH, false);
                getIntent().removeExtra(EdifyStartup.LAUNCH);
                boolean show = EdifyLaunch.showLogo(requested, savedInstanceState != null,
                        PlaybackPresenter.instance(this).isRunningInBackground());
                if (show && android.os.Build.VERSION.SDK_INT >= 31) {
                    // Reveal the already drawn overlay without a second system exit animation.
                    getSplashScreen().setOnExitAnimationListener(splash -> {
                        EdifyStartup.mark("native_exit_callback");
                        splash.remove();
                        EdifyStartup.mark("native_handoff_complete");
                    });
                    EdifyStartup.mark("native_exit_registered");
                }
                launch = new EdifyLaunch((ViewGroup) getWindow().getDecorView(), ((BrowseFragment) fragment)::activeNavigationTab,
                        show);
            }
        } catch (NoClassDefFoundError e) {
            // Failed resolution of: Landroidx/lifecycle/ViewTreeLifecycleOwner;
            MessageHelpers.showMessage(this, e.getMessage());
        }
    }

    @Override protected void onResume() {
        super.onResume();
        awaitingInput = true;
        EdifyStartup.mark("browse_resume");
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && launch != null) launch.checkReady();
    }

    @Override protected void onPause() {
        long start = EdifyStartup.now();
        if (launch != null) launch.cancelLogo();
        super.onPause();
        EdifyStartup.end("browse_pause", start);
    }

    @Override protected void onStop() {
        long start = EdifyStartup.now();
        if (launch != null) launch.close();
        launch = null;
        super.onStop();
        EdifyStartup.end("browse_stop", start);
    }

    @Override protected void onDestroy() {
        if (launch != null) launch.close();
        super.onDestroy();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (awaitingInput && event.getAction() == KeyEvent.ACTION_DOWN) {
            awaitingInput = false;
            EdifyStartup.mark("first_key_dispatch");
        }
        Fragment fragment = getSupportFragmentManager().findFragmentById(R.id.main_frame);
        if (fragment instanceof BrowseFragment && ((BrowseFragment) fragment).handleImmersiveTikTokKey(event)) return true;
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean onSearchRequested() {
        Fragment fragment = getSupportFragmentManager().findFragmentById(R.id.main_frame);
        if (fragment instanceof BrowseFragment && ((BrowseFragment) fragment).openIntegratedSearch()) return true;
        return super.onSearchRequested();
    }

    @Override
    public void onBackPressed() {
        Fragment fragment = getSupportFragmentManager().findFragmentById(R.id.main_frame);
        if (fragment instanceof BrowseFragment && ((BrowseFragment) fragment).focusNavigationOnBack()) return;
        super.onBackPressed();
    }

    @Override
    protected void initTheme() {
        int browseThemeResId = MainUIData.instance(this).getColorScheme().browseThemeResId;
        if (browseThemeResId > 0) {
            setTheme(browseThemeResId);
        }
    }
}
