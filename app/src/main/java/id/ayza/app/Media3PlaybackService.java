package id.ayza.app;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.media.audiofx.Equalizer;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
public class Media3PlaybackService extends MediaSessionService {
 public static final String PLAY_TRACK="id.ayza.media3.PLAY_TRACK",PLAY="id.ayza.media3.PLAY",PAUSE="id.ayza.media3.PAUSE",SEEK="id.ayza.media3.SEEK",RATE="id.ayza.media3.RATE",BASS="id.ayza.media3.BASS",ARTWORK="id.ayza.media3.ARTWORK";
 public static volatile long currentPositionMs=0,currentDurationMs=0; public static volatile boolean isPlaying=false; public static volatile int currentIndex=-1;
 private ExoPlayer player; private MediaSession session; private Equalizer equalizer; private int requestedBassFrequency=0; private String lastArtworkUrl=""; private final Handler handler=new Handler(Looper.getMainLooper()); private final Runnable ticker=new Runnable(){public void run(){if(player!=null){currentPositionMs=player.getCurrentPosition();currentDurationMs=player.getDuration();isPlaying=player.isPlaying();currentIndex=player.getCurrentMediaItemIndex();}handler.postDelayed(this,250);}};
 @Override public void onCreate(){super.onCreate();player=new ExoPlayer.Builder(this).build();player.setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT,true);player.addListener(new Player.Listener(){@Override public void onMediaItemTransition(MediaItem item,int reason){MainActivity.dispatchNativeTrackChanged(player.getCurrentMediaItemIndex());}@Override public void onIsPlayingChanged(boolean playing){isPlaying=playing;MainActivity.dispatchNativePlaybackChanged(playing,player.getCurrentPosition()/1000.0);}});session=new MediaSession.Builder(this,player).build();handler.post(ticker);}
 @Override public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo){return session;}
 @Override public int onStartCommand(Intent intent,int flags,int startId){if(intent!=null){String a=intent.getAction();if(PLAY_TRACK.equals(a))load(intent.getStringExtra("playlist"),intent.getIntExtra("index",0),intent.getFloatExtra("rate",1f));else if(PLAY.equals(a))player.play();else if(PAUSE.equals(a))player.pause();else if(SEEK.equals(a))player.seekTo(Math.max(0,intent.getLongExtra("position",0)));else if(RATE.equals(a))player.setPlaybackSpeed(Math.max(.5f,Math.min(2f,intent.getFloatExtra("rate",1f))));else if(BASS.equals(a))setBass(intent.getIntExtra("frequency",0));else if(ARTWORK.equals(a))setArtwork(intent.getStringExtra("url"));}return super.onStartCommand(intent,flags,startId);}
 private void setBass(int frequency){requestedBassFrequency=frequency;try{if(player==null||player.getAudioSessionId()==0)return;if(equalizer!=null){equalizer.release();equalizer=null;}if(frequency<=0)return;equalizer=new Equalizer(0,player.getAudioSessionId());short[] range=equalizer.getBandLevelRange();short chosen=0;int best=Integer.MAX_VALUE;for(short b=0;b<equalizer.getNumberOfBands();b++){int diff=Math.abs(equalizer.getCenterFreq(b)-frequency*1000);if(diff<best){best=diff;chosen=b;}}equalizer.setBandLevel(chosen,(short)Math.min(range[1],1000));equalizer.setEnabled(true);}catch(Exception ignored){}}
 private void setArtwork(String url){if(url==null||url.isEmpty()||url.equals(lastArtworkUrl)||player==null)return;try{int index=player.getCurrentMediaItemIndex();MediaItem current=player.getCurrentMediaItem();if(current==null||index<0)return;MediaMetadata old=current.mediaMetadata;MediaMetadata metadata=new MediaMetadata.Builder().setTitle(old.title).setArtist(old.artist).setAlbumTitle(old.albumTitle).setArtworkUri(Uri.parse(url)).build();player.replaceMediaItem(index,current.buildUpon().setMediaMetadata(metadata).build());lastArtworkUrl=url;}catch(Exception ignored){}}
 private void load(String raw,int selected,float rate){if(raw==null)return;try{JSONArray a=new JSONArray(raw);List<MediaItem> items=new ArrayList<>();for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);Uri uri=new Uri.Builder().scheme("asset").appendPath("audio").appendPath(o.getString("file")).build();MediaMetadata m=new MediaMetadata.Builder().setTitle(o.optString("title","Ayza")).setArtist(o.optString("artist","")).setAlbumTitle("Ayza").build();items.add(new MediaItem.Builder().setUri(uri).setMediaMetadata(m).build());}if(items.isEmpty())return;player.setMediaItems(items,Math.max(0,Math.min(selected,items.size()-1)),0);player.setPlaybackSpeed(Math.max(.5f,Math.min(2f,rate)));player.prepare();setBass(requestedBassFrequency);player.play();}catch(Exception ignored){player.pause();}}
 @Override public void onDestroy(){handler.removeCallbacks(ticker);if(equalizer!=null){equalizer.release();equalizer=null;}if(session!=null){session.release();session=null;}if(player!=null){player.release();player=null;}isPlaying=false;super.onDestroy();}
}