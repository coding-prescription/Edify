package com.liskovsoft.smartyoutubetv2.common.misc;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.Process;
import android.support.v4.media.session.MediaSessionCompat;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.media.app.NotificationCompat.MediaStyle;

import com.google.android.exoplayer2.util.EdifyAudioLog;
import com.liskovsoft.smartyoutubetv2.common.R;

/** Provides foreground service importance while the existing playback screen plays media. */
public class BackgroundPlaybackService extends Service {
    private static final String CHANNEL_ID = "edify_playback";
    private static final int NOTIFICATION_ID = 0x45444647;
    private static final String EXTRA_REQUEST_ID = "requestId";
    private static final String EXTRA_OPEN_PLAYER = "openPlayer";

    // These fields and all entry points are main-thread only. The request ID lets the service
    // acknowledge a pending start before stopping, even if playback stopped in the meantime.
    private static int sNextRequestId;
    private static int sRequestedId;
    private static BackgroundPlaybackService sService;
    private static MediaSessionCompat.Token sSessionToken;
    private int mRequestId;
    private int mStartId;
    private PendingIntent mOpenPlayer;

    public static int start(Activity activity, MediaSessionCompat.Token sessionToken) {
        if (Build.VERSION.SDK_INT < 26) {
            return 0;
        }
        int requestId = ++sNextRequestId;
        PendingIntent openPlayer = PendingIntent.getActivity(activity, 0,
                new Intent(activity, activity.getClass()), PendingIntent.FLAG_IMMUTABLE);
        Intent intent = new Intent(activity, BackgroundPlaybackService.class)
                .putExtra(EXTRA_REQUEST_ID, requestId)
                .putExtra(EXTRA_OPEN_PLAYER, openPlayer);
        try {
            activity.startForegroundService(intent);
            sRequestedId = requestId;
            sSessionToken = sessionToken;
            logImportance("startRequested", requestId);
            return requestId;
        } catch (IllegalStateException | SecurityException error) {
            Log.w(EdifyAudioLog.TAG, "fgs event=startRejected error=" + error.getClass().getSimpleName());
            return 0;
        }
    }

    public static boolean isRequested(int requestId) {
        return requestId != 0 && requestId == sRequestedId;
    }

    public static void updateMediaSession(int requestId, MediaSessionCompat.Token sessionToken) {
        if (!isRequested(requestId)) {
            return;
        }
        sSessionToken = sessionToken;
        if (sService != null && sService.mRequestId == requestId) {
            sService.getSystemService(NotificationManager.class)
                    .notify(NOTIFICATION_ID, sService.createPlaybackNotification(sessionToken));
        }
    }

    public static void stop(int requestId, String reason) {
        if (!isRequested(requestId)) {
            return;
        }
        sRequestedId = 0;
        sSessionToken = null;
        logImportance("stopRequested:" + reason, requestId);
        if (sService != null && sService.mRequestId == requestId) {
            sService.stopPlaybackForeground();
        }
    }

    public static void logImportance(String event, int requestId) {
        ActivityManager.RunningAppProcessInfo info = new ActivityManager.RunningAppProcessInfo();
        ActivityManager.getMyMemoryState(info);
        Log.i(EdifyAudioLog.TAG, "fgs event=" + event + " request=" + requestId
                + " pid=" + Process.myPid() + " importance=" + info.importance
                + " requested=" + isRequested(requestId));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        sService = this;
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(
                    CHANNEL_ID, getString(R.string.category_background_playback), NotificationManager.IMPORTANCE_LOW));
        }
        logImportance("create", sRequestedId);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        mRequestId = intent.getIntExtra(EXTRA_REQUEST_ID, 0);
        mStartId = startId;
        mOpenPlayer = intent.getParcelableExtra(EXTRA_OPEN_PLAYER);
        logImportance("startCommand", mRequestId);
        try {
            Notification notification = createPlaybackNotification(
                    isRequested(mRequestId) ? sSessionToken : null);
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
            logImportance("promoted", mRequestId);
            if (sRequestedId == 0) {
                stopPlaybackForeground();
            }
        } catch (IllegalStateException | SecurityException error) {
            Log.w(EdifyAudioLog.TAG, "fgs event=promotionRejected error=" + error.getClass().getSimpleName());
            if (isRequested(mRequestId)) {
                sRequestedId = 0;
                sSessionToken = null;
            }
            stopSelf(startId);
        }
        return START_NOT_STICKY;
    }

    private Notification createPlaybackNotification(MediaSessionCompat.Token token) {
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(getApplicationInfo().loadLabel(getPackageManager()))
                .setContentText(getString(R.string.category_background_playback))
                .setContentIntent(mOpenPlayer)
                .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOnlyAlertOnce(true)
                .setOngoing(true);
        if (token != null) {
            builder.setStyle(new MediaStyle().setMediaSession(token));
        }
        return builder.build();
    }

    private void stopPlaybackForeground() {
        if (stopSelfResult(mStartId)) {
            stopForeground(STOP_FOREGROUND_REMOVE);
            logImportance("foregroundRemoved", mRequestId);
        }
    }

    @Override
    public void onDestroy() {
        if (sService == this) {
            sService = null;
            if (isRequested(mRequestId)) {
                sRequestedId = 0;
                sSessionToken = null;
            }
        }
        logImportance("destroy", mRequestId);
        super.onDestroy();
    }
}
