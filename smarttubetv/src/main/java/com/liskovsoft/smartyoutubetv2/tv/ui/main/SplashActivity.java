package com.liskovsoft.smartyoutubetv2.tv.ui.main;

import com.liskovsoft.smartyoutubetv2.common.utils.EdifyStartup;

import android.content.Intent;
import android.os.Bundle;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SplashPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.SplashView;
import com.liskovsoft.smartyoutubetv2.common.misc.MotherActivity;

public class SplashActivity extends MotherActivity implements SplashView {
    private static final String TAG = SplashActivity.class.getSimpleName();
    private Intent mNewIntent;
    private SplashPresenter mPresenter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdifyStartup.mark("router_create");
        super.onCreate(savedInstanceState);

        if (android.os.Build.VERSION.SDK_INT >= 31 && "org.smarttube.beta".equals(getPackageName())) {
            EdifyStartup.mark("router_native_theme");
        }
        mNewIntent = getIntent();

        mPresenter = SplashPresenter.instance(this);
        mPresenter.setView(this);
        mPresenter.onViewInitialized();

        EdifyStartup.mark("router_initialized");
    }

    @Override
    protected void onNewIntent(Intent intent) {
        EdifyStartup.mark("router_new_intent");
        super.onNewIntent(intent);

        mNewIntent = intent;

        mPresenter.onViewInitialized();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mPresenter.onViewDestroyed();
    }

    @Override
    public Intent getNewIntent() {
        return mNewIntent;
    }

    @Override
    public void finishView() {
        try {
            EdifyStartup.mark("router_finish");
            finish();
        } catch (NullPointerException e) {
            // NullPointerException: Attempt to invoke virtual method 'void com.android.server.wm.DisplayContent.moveStack(com.android.server.wm.TaskStack, boolean)'
            e.printStackTrace();
        }
    }
}
