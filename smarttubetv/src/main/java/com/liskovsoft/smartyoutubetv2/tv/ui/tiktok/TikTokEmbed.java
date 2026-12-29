package com.liskovsoft.smartyoutubetv2.tv.ui.tiktok;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.graphics.Outline;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;

final class TikTokEmbed {
    static final String TAG = "EDIFY_TIKTOK";
    private static final String WRAPPER = "https://edify-tiktok.invalid";
    private static final String BRIDGE = "EdifyTikTok";
    private static final AtomicInteger ATTEMPTS = new AtomicInteger();

    private final int attemptId = ATTEMPTS.incrementAndGet();
    private final long created = SystemClock.uptimeMillis();
    private final TikTokPlaybackAttempt attempt;
    private final String id;
    private WebView web;
    private int resourceErrors;
    private int transportRequest;
    private int rewindRequest;

    @SuppressLint("SetJavaScriptEnabled")
    TikTokEmbed(Context context, ViewGroup parent, String id, TikTokPlaybackAttempt.Events events) throws IOException {
        this.id = id;
        attempt = new TikTokPlaybackAttempt(new Handler(Looper.getMainLooper()), id, events, this::log, false);
        PackageInfo provider = WebViewCompat.getCurrentWebViewPackage(context);
        log("initialize provider=" + (provider == null ? "unknown" : provider.packageName + " version="
                + provider.versionName) + " api=" + Build.VERSION.SDK_INT);
        if (!id.matches("[1-9][0-9]{0,19}")) throw new IOException("Invalid stored post ID");
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            log("secure bridge unsupported");
            throw new UnsupportedOperationException();
        }
        String wrapper;
        try (InputStream input = context.getAssets().open("edify_tiktok_player.html")) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] bytes = new byte[2048];
            int count;
            while ((count = input.read(bytes)) != -1) output.write(bytes, 0, count);
            wrapper = output.toString("UTF-8").replace("POST_ID", id);
        }
        web = new WebView(context);
        try {
            WebSettings settings = web.getSettings();
            settings.setJavaScriptEnabled(true);
            settings.setDomStorageEnabled(true);
            settings.setAllowFileAccess(false);
            settings.setAllowContentAccess(false);
            settings.setAllowFileAccessFromFileURLs(false);
            settings.setAllowUniversalAccessFromFileURLs(false);
            settings.setSupportMultipleWindows(false);
            settings.setJavaScriptCanOpenWindowsAutomatically(false);
            settings.setMediaPlaybackRequiresUserGesture(false);
            if (Build.VERSION.SDK_INT >= 21) {
                settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
                float radius = 16 * context.getResources().getDisplayMetrics().density;
                web.setOutlineProvider(new ViewOutlineProvider() {
                    @Override
                    public void getOutline(View view, Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                    }
                });
                web.setClipToOutline(true);
            }
            web.setFocusable(false);
            web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            web.setWebChromeClient(new WebChromeClient() {
                @Override
                public void onPermissionRequest(PermissionRequest request) {
                    request.deny();
                    if (web != null) log("webview permission request denied");
                }
            });
            web.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    boolean blocked = request.isForMainFrame() || !isEmbed(request.getUrl());
                    if (blocked && view == web) resourceError("navigation_blocked", 0, request.isForMainFrame(), false);
                    return blocked;
                }

                @Override
                public boolean shouldOverrideUrlLoading(WebView view, String url) {
                    boolean blocked = !isEmbed(Uri.parse(url));
                    if (blocked && view == web) log("webview legacy navigation blocked");
                    return blocked;
                }

                @Override
                public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                    if (view == web) resourceError("resource", error.getErrorCode(),
                            request.isForMainFrame(), isEmbed(request.getUrl()));
                }

                @Override
                public void onReceivedError(WebView view, int code, String description, String failingUrl) {
                    if (Build.VERSION.SDK_INT < 23 && view == web) resourceError("resource", code, true, false);
                }

                @Override
                public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                    if (view == web) resourceError("http", response.getStatusCode(),
                            request.isForMainFrame(), isEmbed(request.getUrl()));
                }

                @Override
                public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                    handler.cancel();
                    if (view == web) {
                        String failingUrl = error.getUrl();
                        Uri url = failingUrl == null ? Uri.EMPTY : Uri.parse(failingUrl);
                        resourceError("tls", error.getPrimaryError(), (WRAPPER + "/").equals(url.toString()),
                                isEmbed(url));
                    }
                }

                @Override
                public void onPageFinished(WebView view, String url) {
                    if (view == web && (WRAPPER + "/").equals(url)) {
                        log("wrapper page finished");
                    }
                }

                @Override
                public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
                    if (view == web) {
                        log("renderer exited crashed=" + detail.didCrash());
                        attempt.report(TikTokPlaybackAttempt.Issue.RENDERER_EXIT);
                    }
                    return true;
                }
            });
            WebViewCompat.addWebMessageListener(web, BRIDGE, Collections.singleton(WRAPPER),
                    (view, message, sourceOrigin, mainFrame, reply) -> {
                        if (view != web) return;
                        if (mainFrame && WRAPPER.equals(sourceOrigin.toString())) {
                            attempt.receive(message.getData());
                        } else {
                            attempt.rejectedMessage();
                        }
                    });
            parent.addView(web, new ViewGroup.LayoutParams(-1, -1));
            log("load wrapper javascript=true domStorage=true mediaGestureRequired=false accelerated="
                    + web.isHardwareAccelerated() + " startup=embedded-manual");
            attempt.start();
            web.loadDataWithBaseURL(WRAPPER + "/", wrapper, "text/html", "UTF-8", null);
        } catch (RuntimeException failure) {
            close();
            throw failure;
        }
    }

    private boolean isEmbed(Uri url) {
        return "https".equals(url.getScheme()) && "www.tiktok.com".equals(url.getEncodedAuthority())
                && ("/player/v1/" + id).equals(url.getEncodedPath());
    }

    private void resourceError(String type, int code, boolean mainFrame, boolean playerFrame) {
        if (mainFrame || playerFrame || resourceErrors++ < 12) {
            log("webview " + type + " code=" + code + " scope="
                    + (mainFrame ? "wrapper" : playerFrame ? "player" : "subresource"));
        }
        if ((mainFrame || playerFrame) && !"navigation_blocked".equals(type)) {
            attempt.report(TikTokPlaybackAttempt.Issue.WEBVIEW_LOAD);
        }
    }

    void play() {
        attempt.playRequested(TikTokPlaybackAttempt.Play.REMOTE);
    }

    void repeat() {
        attempt.playRequested(TikTokPlaybackAttempt.Play.REPEAT);
    }

    void sendPlay(TikTokPlaybackAttempt.Play source, boolean rewind) {
        if (web == null) return;
        log("play request source=" + source + " rewind=" + rewind);
        String commands = source == TikTokPlaybackAttempt.Play.EARLY_REPEAT ? "window.command('seekTo',0)"
                : rewind ? "window.command('seekTo',0) && window.command('play',null)"
                : "window.command('play',null)";
        if (source == TikTokPlaybackAttempt.Play.EARLY_REPEAT) {
            WebView view = web;
            int request = ++rewindRequest;
            long requested = SystemClock.uptimeMillis();
            view.evaluateJavascript("typeof window.command === 'function' && " + commands, result -> {
                if (view == web && request == rewindRequest) attempt.rewindDispatchResult(SystemClock.uptimeMillis() - requested,
                        "true".equals(result));
            });
        } else {
            transport(rewind ? "repeat" : "play", commands);
        }
    }

    void pause() {
        if (web == null) return;
        log("pause request source=remote");
        attempt.pauseRequested();
        transport("pause", "window.command('pause',null)");
    }

    void configureLoop(boolean repeatOne, double endpoint) {
        attempt.configureLoop(repeatOne, endpoint);
    }

    boolean hasLoopClock() {
        return attempt.hasLoopClock();
    }

    double confirmedLoopPosition() {
        return attempt.confirmedLoopPosition();
    }

    void seek(double time) {
        if (web != null && attempt.isReady() && time >= 0 && time <= 86_400) {
            attempt.seekRequested(time);
            transport("seek", "window.command('seekTo'," + time + ")");
        }
    }

    private void transport(String name, String commands) {
        WebView view = web;
        int request = ++transportRequest;
        view.evaluateJavascript("typeof window.command === 'function' && " + commands, result -> {
            if (view != web || request != transportRequest) return;
            boolean posted = "true".equals(result);
            log("bridge command=" + name + " posted=" + posted);
            if (!posted) attempt.commandRejected();
        });
    }

    boolean endpointNearNaturalEnd(double endpoint) {
        return attempt.endpointNearNaturalEnd(endpoint);
    }

    void focusProvider() {
        if (web == null) return;
        web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        web.setFocusableInTouchMode(true);
        // Let WebView choose its initial focus on entry, as in the original embedded navigation.
        log("embedded controls focus=" + web.requestFocus());
    }

    boolean leaveProvider() {
        if (web == null || !web.isFocusable()) return false;
        web.setFocusableInTouchMode(false);
        web.setFocusable(false);
        web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        return true;
    }

    void close() {
        attempt.close();
        WebView old = web;
        web = null;
        if (old == null) return;
        log("release");
        if (old.getParent() instanceof ViewGroup) ((ViewGroup) old.getParent()).removeView(old);
        old.onPause();
        old.destroy();
    }

    private void log(String message) {
        Log.i(TAG, "attempt=" + attemptId + " ageMs=" + (SystemClock.uptimeMillis() - created) + " " + message);
    }
}
