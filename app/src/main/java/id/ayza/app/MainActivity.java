package id.ayza.app;

import android.Manifest;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.view.Window;

import java.lang.ref.WeakReference;

public class MainActivity extends Activity {
    private static final String CHANNEL_ID = "ayza_media";
    private static final int NOTIFICATION_ID = 4201;
    private static WeakReference<MainActivity> activeActivity = new WeakReference<>(null);
    private WebView webView;
    private MediaSession mediaSession;
    private NotificationManager notificationManager;
    private String trackTitle = "Ayza";
    private String trackArtist = "Pemutar musik";
    private boolean isPlaying = false;
    private long trackDuration = 0;
    private long trackPosition = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        activeActivity = new WeakReference<>(this);
        Window w = getWindow();
        w.setStatusBarColor(Color.BLACK);
        w.setNavigationBarColor(Color.BLACK);
        notificationManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        createNotificationChannel();

        mediaSession = new MediaSession(this, "Ayza");
        mediaSession.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        mediaSession.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { runJs("play"); }
            @Override public void onPause() { runJs("pause"); }
            @Override public void onSkipToNext() { runJs("next"); }
            @Override public void onSkipToPrevious() { runJs("previous"); }
            @Override public void onSeekTo(long position) { runJs("seek", position / 1000.0); }
        });

        webView = new WebView(this);
        webView.setBackgroundColor(Color.BLACK);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowContentAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setSupportZoom(false);
        webView.addJavascriptInterface(new AyzaBridge(), "AyzaNative");
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
        setContentView(webView);
        webView.loadUrl("file:///android_asset/index.html");

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 4202);
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Kontrol musik Ayza", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Kontrol pemutaran musik Ayza");
            channel.setShowBadge(false);
            notificationManager.createNotificationChannel(channel);
        }
    }

    private void runJs(String action) { runJs(action, null); }
    private void runJs(String action, Double value) {
        if (webView == null) return;
        runOnUiThread(() -> {
            if (webView == null) return;
            String script = "window.ayzaNativeAction&&window.ayzaNativeAction('" + action + "'" + (value == null ? "" : "," + value) + ")";
            webView.evaluateJavascript(script, null);
        });
    }

    public static void dispatchMediaAction(String action) {
        MainActivity activity = activeActivity.get();
        if (activity != null) activity.runJs(action);
    }

    private void updateMedia(String title, String artist, boolean playing, long duration, long position) {
        trackTitle = title == null || title.isEmpty() ? "Ayza" : title;
        trackArtist = artist == null ? "" : artist;
        isPlaying = playing;
        trackDuration = Math.max(0, duration);
        trackPosition = Math.max(0, position);

        mediaSession.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, trackTitle)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, trackArtist)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, "Ayza")
                .putLong(MediaMetadata.METADATA_KEY_DURATION, trackDuration)
                .build());

        long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE |
                PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT |
                PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_SEEK_TO;
        PlaybackState state = new PlaybackState.Builder()
                .setActions(actions)
                .setState(isPlaying ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, trackPosition, 1f)
                .build();
        mediaSession.setPlaybackState(state);
        if (!mediaSession.isActive()) mediaSession.setActive(true);
        showMediaNotification();
    }

    private PendingIntent actionIntent(String action, int requestCode) {
        Intent intent = new Intent(this, MediaActionReceiver.class);
        intent.setAction("id.ayza.app.MEDIA_" + action.toUpperCase());
        intent.putExtra("action", action);
        return PendingIntent.getBroadcast(this, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void showMediaNotification() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent content = PendingIntent.getActivity(this, 4203, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Action previous = new Notification.Action.Builder(
                android.R.drawable.ic_media_previous, "Sebelumnya", actionIntent("previous", 4204)).build();
        Notification.Action toggle = new Notification.Action.Builder(
                isPlaying ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                isPlaying ? "Jeda" : "Putar", actionIntent(isPlaying ? "pause" : "play", 4205)).build();
        Notification.Action next = new Notification.Action.Builder(
                android.R.drawable.ic_media_next, "Berikutnya", actionIntent("next", 4206)).build();

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID) : new Notification.Builder(this);
        builder.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(trackTitle)
                .setContentText(trackArtist)
                .setContentIntent(content)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOnlyAlertOnce(true)
                .setOngoing(isPlaying)
                .addAction(previous)
                .addAction(toggle)
                .addAction(next);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            builder.setStyle(new Notification.MediaStyle()
                    .setMediaSession(mediaSession.getSessionToken())
                    .setShowActionsInCompactView(0, 1, 2));
        }
        notificationManager.notify(NOTIFICATION_ID, builder.build());
    }

    private final class AyzaBridge {
        @JavascriptInterface
        public void update(String title, String artist, boolean playing, double duration, double position) {
            runOnUiThread(() -> updateMedia(title, artist, playing,
                    Double.isFinite(duration) ? (long) (duration * 1000) : 0,
                    Double.isFinite(position) ? (long) (position * 1000) : 0));
        }
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        activeActivity.clear();
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        if (mediaSession != null) {
            mediaSession.setActive(false);
            mediaSession.release();
            mediaSession = null;
        }
        if (notificationManager != null) notificationManager.cancel(NOTIFICATION_ID);
        super.onDestroy();
    }
}
