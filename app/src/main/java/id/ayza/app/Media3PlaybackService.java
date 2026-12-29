package id.ayza.app;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import androidx.annotation.Nullable;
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
 public static final String PLAY_TRACK="id.ayza.media3.PLAY_TRACK",PLAY="id.ayza.media3.PLAY",PAUSE="id.ayza.media3.PAUSE",SEEK="id.ayza.media3.SEEK",RATE="id.ayza.media3.RATE";
 private ExoPlayer player; private MediaSession session;
 @Override public void onCreate(){super.onCreate();player=new ExoPlayer.Builder(this).build();player.setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT,true);player.addListener(new Player.Listener(){@Override public void onMediaItemTransition(@Nullable MediaItem item,int reason){MainActivity.dispatchNativeTrackChanged(player.getCurrentMediaItemIndex());}});session=new MediaSession.Builder(this,player).build();}
 @Nullable @Override public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo){return session;}
 @Override public int onStartCommand(Intent intent,int flags,int startId){if(intent!=null){String a=intent.getAction();if(PLAY_TRACK.equals(a))load(intent.getStringExtra("playlist"),intent.getIntExtra("index",0),intent.getFloatExtra("rate",1f));else if(PLAY.equals(a))player.play();else if(PAUSE.equals(a))player.pause();else if(SEEK.equals(a))player.seekTo(Math.max(0,intent.getLongExtra("position",0)));else if(RATE.equals(a))player.setPlaybackSpeed(Math.max(.5f,Math.min(2f,intent.getFloatExtra("rate",1f))));}return super.onStartCommand(intent,flags,startId);}
 private void load(String raw,int selected,float rate){if(raw==null)return;try{JSONArray a=new JSONArray(raw);List<MediaItem> items=new ArrayList<>();for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);Uri uri=new Uri.Builder().scheme("asset").appendPath("audio").appendPath(o.getString("file")).build();MediaMetadata m=new MediaMetadata.Builder().setTitle(o.optString("title","Ayza")).setArtist(o.optString("artist","")).setAlbumTitle("Ayza").build();items.add(new MediaItem.Builder().setUri(uri).setMediaMetadata(m).build());}if(items.isEmpty())return;player.setMediaItems(items,Math.max(0,Math.min(selected,items.size()-1)),0);player.setPlaybackSpeed(Math.max(.5f,Math.min(2f,rate)));player.prepare();player.play();}catch(Exception ignored){player.pause();}}
 @Override public void onDestroy(){if(session!=null){session.release();session=null;}if(player!=null){player.release();player=null;}super.onDestroy();}
}