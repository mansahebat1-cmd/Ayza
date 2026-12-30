package id.ayza.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MediaPlaybackService extends Service {
    // Keeps Android media controls alive while the existing WebView remains the audio engine.
    public static final String ACTION_UPDATE = "id.ayza.app.UPDATE_MEDIA";
    private static final String CHANNEL_ID = "ayza_media";
    private static final int NOTIFICATION_ID = 4201;

    private MediaSession mediaSession;
    private NotificationManager notificationManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService artworkExecutor = Executors.newSingleThreadExecutor();
    private String title = "Ayza";
    private String artist = "Pemutar musik";
    private String coverUrl = "";
    private boolean playing;
    private long duration;
    private long position;
    private Bitmap artwork;
    private boolean foreground;

    @Override public void onCreate() {
        super.onCreate();
        notificationManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        createNotificationChannel();
        mediaSession = new MediaSession(this, "Ayza");
        mediaSession.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS |
                MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        Intent sessionOpen = new Intent(this, MainActivity.class);
        sessionOpen.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent sessionActivity = PendingIntent.getActivity(this, 4202, sessionOpen,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        mediaSession.setSessionActivity(sessionActivity);
        mediaSession.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { MainActivity.dispatchMediaAction("play"); }
            @Override public void onPause() { MainActivity.dispatchMediaAction("pause"); }
            @Override public void onSkipToNext() { MainActivity.dispatchMediaAction("next"); }
            @Override public void onSkipToPrevious() { MainActivity.dispatchMediaAction("previous"); }
            @Override public void onSeekTo(long value) {
                MainActivity.dispatchMediaSeek(value / 1000.0);
            }
        });
        mediaSession.setActive(true);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Kontrol musik Ayza", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Kontrol pemutaran musik Ayza");
            channel.setShowBadge(false);
            notificationManager.createNotificationChannel(channel);
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_UPDATE.equals(intent.getAction())) {
            title = safe(intent.getStringExtra("title"), "Ayza");
            artist = safe(intent.getStringExtra("artist"), "");
            playing = intent.getBooleanExtra("playing", false);
            duration = Math.max(0, intent.getLongExtra("duration", 0));
            position = Math.max(0, intent.getLongExtra("position", 0));
            String nextCover = safe(intent.getStringExtra("coverUrl"), "");
            updateArtwork(nextCover);
            updateSession();
            Notification notification = buildNotification();
            if (playing) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(NOTIFICATION_ID, notification,
                            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
                } else {
                    startForeground(NOTIFICATION_ID, notification);
                }
                foreground = true;
            } else {
                if (foreground) {
                    stopForeground(false);
                    foreground = false;
                }
                notificationManager.notify(NOTIFICATION_ID, notification);
            }
        }
        return START_NOT_STICKY;
    }

    private String safe(String value, String fallback) {
        return value == null || value.isEmpty() ? fallback : value;
    }

    private void updateSession() {
        MediaMetadata.Builder metadata = new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, "Ayza")
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, artist)
                .putString(MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION, "Diputar musik di Ayza")
                .putLong(MediaMetadata.METADATA_KEY_DURATION, duration);
        if (artwork != null) {
            metadata.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork);
            metadata.putBitmap(MediaMetadata.METADATA_KEY_ART, artwork);
            metadata.putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, artwork);
        }
        mediaSession.setMetadata(metadata.build());

        long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE |
                PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT |
                PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_SEEK_TO;
        mediaSession.setPlaybackState(new PlaybackState.Builder()
                .setActions(actions)
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                        position, 1f)
                .build());
    }

    private void updateArtwork(String nextUrl) {
        if (nextUrl.equals(coverUrl)) return;
        coverUrl = nextUrl;
        artwork = null;
        if (!nextUrl.startsWith("https://") && !nextUrl.startsWith("http://")) {
            updateSession();
            return;
        }
        artworkExecutor.execute(() -> {
            Bitmap loaded = null;
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(nextUrl).openConnection();
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);
                connection.setInstanceFollowRedirects(true);
                connection.connect();
                try (InputStream input = connection.getInputStream()) {
                    loaded = BitmapFactory.decodeStream(input);
                }
            } catch (Exception ignored) {
            } finally {
                if (connection != null) connection.disconnect();
            }
            Bitmap result = loaded;
            mainHandler.post(() -> {
                if (nextUrl.equals(coverUrl) && result != null) {
                    artwork = result;
                    updateSession();
                    notificationManager.notify(NOTIFICATION_ID, buildNotification());
                }
            });
        });
    }

    private PendingIntent actionIntent(String action, int requestCode) {
        Intent intent = new Intent(this, MediaActionReceiver.class);
        intent.setAction("id.ayza.app.MEDIA_" + action.toUpperCase());
        intent.putExtra("action", action);
        return PendingIntent.getBroadcast(this, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent content = PendingIntent.getActivity(this, 4203, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Action previous = new Notification.Action.Builder(
                android.R.drawable.ic_media_previous, "Sebelumnya",
                actionIntent("previous", 4204)).build();
        Notification.Action toggle = new Notification.Action.Builder(
                playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                playing ? "Jeda" : "Putar",
                actionIntent(playing ? "pause" : "play", 4205)).build();
        Notification.Action next = new Notification.Action.Builder(
                android.R.drawable.ic_media_next, "Berikutnya",
                actionIntent("next", 4206)).build();

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID) : new Notification.Builder(this);
        builder.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(title)
                .setContentText(artist)
                .setContentIntent(content)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setOnlyAlertOnce(true)
                .setOngoing(playing)
                .addAction(previous)
                .addAction(toggle)
                .addAction(next);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            builder.setStyle(new Notification.MediaStyle()
                    .setMediaSession(mediaSession.getSessionToken())
                    .setShowActionsInCompactView(0, 1, 2));
        }
        if (artwork != null) builder.setLargeIcon(artwork);
        return builder.build();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onDestroy() {
        if (mediaSession != null) {
            mediaSession.setActive(false);
            mediaSession.release();
        }
        artworkExecutor.shutdownNow();
        super.onDestroy();
    }
}
