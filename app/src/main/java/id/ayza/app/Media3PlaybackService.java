package id.ayza.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.media.audiofx.Equalizer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.datasource.AssetDataSource;
import androidx.media3.datasource.DataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class Media3PlaybackService extends MediaSessionService {
    public static final String PLAY_TRACK = "id.ayza.media3.PLAY_TRACK";
    public static final String PLAY = "id.ayza.media3.PLAY";
    public static final String PAUSE = "id.ayza.media3.PAUSE";
    public static final String SEEK = "id.ayza.media3.SEEK";
    public static final String RATE = "id.ayza.media3.RATE";
    public static final String BASS = "id.ayza.media3.BASS";
    public static final String ARTWORK = "id.ayza.media3.ARTWORK";
    public static final String SHUFFLE = "id.ayza.media3.SHUFFLE";
    public static final String REPEAT = "id.ayza.media3.REPEAT";
    public static final String QUEUE = "id.ayza.media3.QUEUE";
    public static final String NEXT = "id.ayza.media3.NEXT";
    public static final String PREVIOUS = "id.ayza.media3.PREVIOUS";
    private static final int NOTIFICATION_ID = 4201;
    private static final String CHANNEL_ID = "ayza_media_playback";

    public static volatile long currentPositionMs = 0;
    public static volatile long currentDurationMs = 0;
    public static volatile boolean isPlaying = false;
    public static volatile int currentIndex = -1;

    private ExoPlayer player;
    private ExoPlayer fadePlayer;
    private MediaSession session;
    private Equalizer equalizer;
    private int requestedBassFrequency = 0;
    private String lastArtworkUrl = "";
    private List<MediaItem> playlist = new ArrayList<>();
    private boolean crossfading = false;
    private long crossfadeStartMs = 0;
    private Player.Listener activeListener;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (player != null) {
                currentPositionMs = Math.max(0, player.getCurrentPosition());
                currentDurationMs = player.getDuration();
                isPlaying = player.isPlaying();
                currentIndex = catalogIndex(player.getCurrentMediaItem());
                updateCrossfade();
            }
            handler.postDelayed(this, 100);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        createMediaNotificationChannel();
        DataSource.Factory assetDataSourceFactory = () -> new AssetDataSource(getApplicationContext());
        DefaultMediaSourceFactory mediaSourceFactory = new DefaultMediaSourceFactory(assetDataSourceFactory);
        AudioAttributes audioAttributes = new AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build();
        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(mediaSourceFactory)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build();
        player.setAudioAttributes(audioAttributes, true);
        player.setHandleAudioBecomingNoisy(true);
        fadePlayer = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(mediaSourceFactory)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build();
        fadePlayer.setAudioAttributes(audioAttributes, false);
        fadePlayer.setHandleAudioBecomingNoisy(true);
        fadePlayer.setVolume(0f);
        attachActiveListener();
        Intent openApp = new Intent(this, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent sessionActivity = PendingIntent.getActivity(this, 4204, openApp,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        session = new MediaSession.Builder(this, player).setSessionActivity(sessionActivity).build();
        handler.post(ticker);
    }

    private void attachActiveListener() {
        activeListener = new Player.Listener() {
            @Override public void onMediaItemTransition(MediaItem item, int reason) {
                currentIndex = catalogIndex(player.getCurrentMediaItem());
                lastArtworkUrl = "";
                MainActivity.dispatchNativeTrackChanged(currentIndex);
            }
            @Override public void onPlayerError(androidx.media3.common.PlaybackException error) {
                android.util.Log.e("AyzaMedia3", "Playback error: " + error.getErrorCodeName(), error);
            }
            @Override public void onIsPlayingChanged(boolean playing) {
                isPlaying = playing;
                if (crossfading) {
                    if (playing) fadePlayer.play();
                    else fadePlayer.pause();
                }
                MainActivity.dispatchNativePlaybackChanged(playing, player.getCurrentPosition() / 1000.0);
            }
        };
        player.addListener(activeListener);
    }

    @Override
    public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo) {
        return session;
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            if (PLAY_TRACK.equals(action)) {
                loadPlaylist(intent.getStringExtra("playlist"),
                        intent.getIntExtra("index", 0),
                        intent.getFloatExtra("rate", 1f), 0);
            } else if (PLAY.equals(action)) {
                player.play();
                if (crossfading) fadePlayer.play();
            } else if (PAUSE.equals(action)) {
                player.pause();
                if (crossfading) fadePlayer.pause();
            } else if (SEEK.equals(action)) {
                cancelCrossfade();
                player.seekTo(Math.max(0, intent.getLongExtra("position", 0)));
            } else if (RATE.equals(action)) {
                float rate = Math.max(.5f, Math.min(2f, intent.getFloatExtra("rate", 1f)));
                player.setPlaybackSpeed(rate);
                if (crossfading) fadePlayer.setPlaybackSpeed(rate);
            } else if (BASS.equals(action)) {
                setBass(intent.getIntExtra("frequency", 0));
            } else if (ARTWORK.equals(action)) {
                setArtwork(intent.getStringExtra("url"));
            } else if (QUEUE.equals(action)) {
                loadPlaylist(intent.getStringExtra("playlist"), 0,
                        intent.getFloatExtra("rate", 1f),
                        Math.max(0, intent.getLongExtra("position", 0)));
            } else if (SHUFFLE.equals(action)) {
                boolean enabled = intent.getBooleanExtra("enabled", false);
                player.setShuffleModeEnabled(enabled);
                fadePlayer.setShuffleModeEnabled(enabled);
            } else if (REPEAT.equals(action)) {
                int mode = intent.getIntExtra("mode", Player.REPEAT_MODE_OFF);
                player.setRepeatMode(mode);
                fadePlayer.setRepeatMode(mode);
            } else if (NEXT.equals(action)) {
                if (player.hasNextMediaItem()) player.seekToNextMediaItem();
            } else if (PREVIOUS.equals(action)) {
                if (player.getCurrentPosition() > 3000) player.seekTo(0);
                else if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem();
            }
        }
        return super.onStartCommand(intent, flags, startId);
    }

    private void loadPlaylist(String raw, int selected, float rate, long position) {
        android.util.Log.i("AyzaMedia3", "Playlist request received; payload length=" + (raw == null ? -1 : raw.length()));
        if (raw == null) return;
        try {
            JSONArray array = new JSONArray(raw);
            List<MediaItem> items = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                JSONObject row = array.getJSONObject(i);
                Uri uri = Uri.parse("asset:///audio/" + Uri.encode(row.getString("file"), "/"));
                MediaMetadata metadata = new MediaMetadata.Builder()
                        .setTitle(row.optString("title", "Ayza"))
                        .setArtist(row.optString("artist", ""))
                        .setAlbumTitle("Ayza").build();
                items.add(new MediaItem.Builder().setMediaId(String.valueOf(row.optInt("index", i)))
                        .setUri(uri).setMediaMetadata(metadata).build());
            }
            if (items.isEmpty()) {
                android.util.Log.e("AyzaMedia3", "Playlist kosong: tidak ada file audio lokal yang cocok");
                return;
            }
            android.util.Log.i("AyzaMedia3", "Playlist native siap: " + items.size() + " lagu");
            cancelCrossfade();
            playlist = items;
            int index = Math.max(0, Math.min(selected, items.size() - 1));
            float safeRate = Math.max(.5f, Math.min(2f, rate));
            player.setVolume(1f);
            player.setShuffleModeEnabled(false);
            fadePlayer.setShuffleModeEnabled(false);
            player.setMediaItems(playlist, index, position);
            player.setPlaybackSpeed(safeRate);
            player.prepare();
            setBass(requestedBassFrequency);
            player.play();
        } catch (Exception error) {
            cancelCrossfade();
            player.pause();
            android.util.Log.e("AyzaMedia3", "Gagal memuat audio lokal", error);
        }
    }

    private void startCrossfade() {
        int nextIndex = player.getNextMediaItemIndex();
        if (crossfading || nextIndex < 0 || playlist.isEmpty()) return;
        try {
            fadePlayer.clearMediaItems();
            fadePlayer.setVolume(0f);
            fadePlayer.setMediaItems(playlist, nextIndex, 0);
            fadePlayer.setRepeatMode(player.getRepeatMode());
            fadePlayer.setShuffleModeEnabled(player.getShuffleModeEnabled());
            fadePlayer.setPlaybackSpeed(player.getPlaybackParameters().speed);
            fadePlayer.prepare();
            fadePlayer.play();
            crossfading = true;
            crossfadeStartMs = SystemClock.elapsedRealtime();
        } catch (Exception ignored) {
            crossfading = false;
            fadePlayer.pause();
            fadePlayer.clearMediaItems();
            fadePlayer.setVolume(0f);
            player.setVolume(1f);
        }
    }

    private void updateCrossfade() {
        if (!crossfading) {
            long duration = player.getDuration();
            long position = player.getCurrentPosition();
            if (player.isPlaying() && duration > 0 && duration - position <= 4000
                    && duration - position > 0 && player.hasNextMediaItem()
                    && player.getRepeatMode() != Player.REPEAT_MODE_ONE) {
                startCrossfade();
            }
            return;
        }
        float progress = Math.min(1f, Math.max(0f,
                (SystemClock.elapsedRealtime() - crossfadeStartMs) / 4000f));
        player.setVolume((float) Math.cos(progress * Math.PI / 2));
        fadePlayer.setVolume((float) Math.sin(progress * Math.PI / 2));
        if (progress >= 1f) {
            ExoPlayer oldPlayer = player;
            oldPlayer.removeListener(activeListener);
            player = fadePlayer;
            fadePlayer = oldPlayer;
            session.setPlayer(player);
            fadePlayer.pause();
            fadePlayer.clearMediaItems();
            fadePlayer.setVolume(0f);
            player.setVolume(1f);
            crossfading = false;
            attachActiveListener();
            currentIndex = catalogIndex(player.getCurrentMediaItem());
            currentPositionMs = Math.max(0, player.getCurrentPosition());
            currentDurationMs = player.getDuration();
            isPlaying = player.isPlaying();
            setBass(requestedBassFrequency);
            MainActivity.dispatchNativeTrackChanged(currentIndex);
        }
    }

    private void cancelCrossfade() {
        if (fadePlayer != null) {
            fadePlayer.pause();
            fadePlayer.clearMediaItems();
            fadePlayer.setVolume(0f);
        }
        if (player != null) player.setVolume(1f);
        crossfading = false;
    }

    private void setBass(int frequency) {
        requestedBassFrequency = frequency;
        try {
            if (player == null || player.getAudioSessionId() == 0) return;
            if (equalizer != null) {
                equalizer.release();
                equalizer = null;
            }
            if (frequency <= 0) return;
            equalizer = new Equalizer(0, player.getAudioSessionId());
            short[] range = equalizer.getBandLevelRange();
            short chosen = 0;
            int best = Integer.MAX_VALUE;
            for (short band = 0; band < equalizer.getNumberOfBands(); band++) {
                int difference = Math.abs(equalizer.getCenterFreq(band) - frequency * 1000);
                if (difference < best) {
                    best = difference;
                    chosen = band;
                }
            }
            equalizer.setBandLevel(chosen, (short) Math.min(range[1], 1000));
            equalizer.setEnabled(true);
        } catch (Exception ignored) {
        }
    }

    private int catalogIndex(MediaItem item) { try { return item == null ? -1 : Integer.parseInt(item.mediaId); } catch (Exception ignored) { return -1; } }

    private void setArtwork(String url) {
        if (url == null || url.isEmpty() || url.equals(lastArtworkUrl) || player == null) return;
        try {
            int index = player.getCurrentMediaItemIndex();
            MediaItem current = player.getCurrentMediaItem();
            if (current == null || index < 0) return;
            MediaMetadata old = current.mediaMetadata;
            MediaMetadata metadata = new MediaMetadata.Builder()
                    .setTitle(old.title).setArtist(old.artist).setAlbumTitle(old.albumTitle)
                    .setArtworkUri(Uri.parse(url)).build();
            player.replaceMediaItem(index,
                    current.buildUpon().setMediaMetadata(metadata).build());
            lastArtworkUrl = url;
        } catch (Exception ignored) {
        }
    }

    private void createMediaNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Pemutaran Ayza", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Kontrol pemutaran musik Ayza");
            channel.setShowBadge(false);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    private PendingIntent serviceAction(String action, int requestCode) {
        Intent intent = new Intent(this, Media3PlaybackService.class).setAction(action);
        return PendingIntent.getService(this, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
    }

    @Override public void onUpdateNotification(MediaSession mediaSession, boolean startInForegroundRequired) {
        MediaItem item = player == null ? null : player.getCurrentMediaItem();
        CharSequence title = item == null ? "Ayza" : item.mediaMetadata.title;
        CharSequence artist = item == null ? "Pemutar musik" : item.mediaMetadata.artist;
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID) : new Notification.Builder(this);
        builder.setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title == null || title.length() == 0 ? "Ayza" : title)
                .setContentText(artist == null ? "Pemutar musik" : artist)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setContentIntent(mediaSession.getSessionActivity())
                .addAction(android.R.drawable.ic_media_previous, "Sebelumnya", serviceAction(PREVIOUS, 4205))
                .addAction(player != null && player.isPlaying() ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                        player != null && player.isPlaying() ? "Jeda" : "Putar",
                        serviceAction(player != null && player.isPlaying() ? PAUSE : PLAY, 4206))
                .addAction(android.R.drawable.ic_media_next, "Berikutnya", serviceAction(NEXT, 4207))
                .setStyle(new Notification.MediaStyle().setMediaSession(mediaSession.getPlatformToken()).setShowActionsInCompactView(0, 1, 2));
        Notification notification = builder.build();
        if (startInForegroundRequired) {
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(NOTIFICATION_ID, notification);
        } else {
            NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (manager != null) manager.notify(NOTIFICATION_ID, notification);
            stopForeground(false);
        }
    }

    @Override public void onDestroy() {
        stopForeground(true);
        NotificationManager notificationManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (notificationManager != null) notificationManager.cancel(NOTIFICATION_ID);
        handler.removeCallbacks(ticker);
        if (equalizer != null) {
            equalizer.release();
            equalizer = null;
        }
        if (session != null) {
            session.release();
            session = null;
        }
        if (player != null) {
            player.release();
            player = null;
        }
        if (fadePlayer != null) {
            fadePlayer.release();
            fadePlayer = null;
        }
        isPlaying = false;
        super.onDestroy();
    }
}