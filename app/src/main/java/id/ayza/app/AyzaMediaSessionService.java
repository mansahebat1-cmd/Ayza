package id.ayza.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.support.v4.media.MediaMetadataCompat;
import android.support.v4.media.session.MediaSessionCompat;
import android.support.v4.media.session.PlaybackStateCompat;

import androidx.core.app.NotificationCompat;
import androidx.media.app.NotificationCompat.MediaStyle;

public class AyzaMediaSessionService extends Service {
    static final String ACTION_METADATA = "id.ayza.media.METADATA";
    static final String ACTION_STATE = "id.ayza.media.STATE";
    static final String ACTION_CONTROL = "id.ayza.media.CONTROL";
    static final String ACTION_PLAY = "id.ayza.media.PLAY";
    static final String ACTION_PAUSE = "id.ayza.media.PAUSE";
    static final String ACTION_NEXT = "id.ayza.media.NEXT";
    static final String ACTION_PREVIOUS = "id.ayza.media.PREVIOUS";
    static final String ACTION_SEEK = "id.ayza.media.SEEK";
    static final String EXTRA_CONTROL = "control";
    private static final String CHANNEL = "ayza_media_session";
    private static final int NOTIFICATION_ID = 4301;

    private MediaSessionCompat session;
    private String title = "Ayza";
    private String artist = "";
    private String album = "Ayza";
    private String artwork = "";
    private boolean playing = false;
    private long position = 0L;
    private long duration = 0L;
    private float speed = 1f;

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
        session = new MediaSessionCompat(this, "AyzaMediaSession");
        session.setFlags(MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS |
                MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS);
        Intent open = new Intent(this, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent content = PendingIntent.getActivity(this, 4300, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        session.setSessionActivity(content);
        session.setCallback(new MediaSessionCompat.Callback() {
            @Override public void onPlay() { dispatch(ACTION_PLAY); }
            @Override public void onPause() { dispatch(ACTION_PAUSE); }
            @Override public void onSkipToNext() { dispatch(ACTION_NEXT); }
            @Override public void onSkipToPrevious() { dispatch(ACTION_PREVIOUS); }
            @Override public void onSeekTo(long pos) {
                Intent event = new Intent(ACTION_CONTROL).setPackage(getPackageName())
                        .putExtra(EXTRA_CONTROL, "seek").putExtra("position", pos);
                sendBroadcast(event);
            }
        });
        session.setActive(true);
        updateSession();
        startForeground(NOTIFICATION_ID, buildNotification());
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            if (ACTION_METADATA.equals(action)) {
                title = value(intent.getStringExtra("title"), "Ayza");
                artist = value(intent.getStringExtra("artist"), "");
                album = value(intent.getStringExtra("album"), "Ayza");
                artwork = value(intent.getStringExtra("artwork"), "");
                updateSession();
            } else if (ACTION_STATE.equals(action)) {
                playing = intent.getBooleanExtra("playing", false);
                position = Math.max(0L, intent.getLongExtra("position", 0L));
                duration = Math.max(0L, intent.getLongExtra("duration", 0L));
                speed = Math.max(0.1f, intent.getFloatExtra("speed", 1f));
                updateSession();
            } else if (ACTION_PLAY.equals(action)) dispatch(ACTION_PLAY);
            else if (ACTION_PAUSE.equals(action)) dispatch(ACTION_PAUSE);
            else if (ACTION_NEXT.equals(action)) dispatch(ACTION_NEXT);
            else if (ACTION_PREVIOUS.equals(action)) dispatch(ACTION_PREVIOUS);
        }
        return START_STICKY;
    }

    private void dispatch(String action) {
        Intent event = new Intent(ACTION_CONTROL).setPackage(getPackageName())
                .putExtra(EXTRA_CONTROL, action);
        sendBroadcast(event);
    }

    private void updateSession() {
        if (session == null) return;
        MediaMetadataCompat.Builder metadata = new MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, artist)
                .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, album)
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, duration);
        if (!artwork.isEmpty()) metadata.putString(MediaMetadataCompat.METADATA_KEY_ART_URI, artwork);
        session.setMetadata(metadata.build());
        long actions = PlaybackStateCompat.ACTION_PLAY | PlaybackStateCompat.ACTION_PAUSE |
                PlaybackStateCompat.ACTION_PLAY_PAUSE | PlaybackStateCompat.ACTION_SKIP_TO_NEXT |
                PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS | PlaybackStateCompat.ACTION_SEEK_TO;
        PlaybackStateCompat state = new PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(playing ? PlaybackStateCompat.STATE_PLAYING : PlaybackStateCompat.STATE_PAUSED,
                        position, playing ? speed : 0f)
                .setBufferedPosition(duration)
                .build();
        session.setPlaybackState(state);
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) manager.notify(NOTIFICATION_ID, buildNotification());
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent content = PendingIntent.getActivity(this, 4300, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(getApplicationInfo().icon != 0 ? getApplicationInfo().icon : android.R.drawable.ic_media_play)
                .setContentTitle(title).setContentText(artist)
                .setContentIntent(content).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOnlyAlertOnce(true).setShowWhen(false)
                .setOngoing(playing)
                .addAction(action(android.R.drawable.ic_media_previous, "Sebelumnya", ACTION_PREVIOUS, 1))
                .addAction(action(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                        playing ? "Jeda" : "Putar", playing ? ACTION_PAUSE : ACTION_PLAY, 2))
                .addAction(action(android.R.drawable.ic_media_next, "Berikutnya", ACTION_NEXT, 3))
                .setStyle(new MediaStyle().setMediaSession(session == null ? null : session.getSessionToken())
                        .setShowActionsInCompactView(0, 1, 2));
        return builder.build();
    }

    private NotificationCompat.Action action(int icon, String label, String action, int requestCode) {
        Intent intent = new Intent(this, AyzaMediaSessionService.class).setAction(action);
        PendingIntent pending = PendingIntent.getService(this, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Action(icon, label, pending);
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Pemutar Ayza",
                    NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Kontrol musik Ayza untuk Android dan Mini Capsule");
            channel.setShowBadge(false);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    private String value(String value, String fallback) {
        return value == null || value.isEmpty() ? fallback : value;
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onDestroy() {
        if (session != null) {
            session.setActive(false);
            session.release();
            session = null;
        }
        super.onDestroy();
    }
}
