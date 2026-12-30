package id.ayza.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.content.res.AssetManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {
    private static MainActivity active;
    private static final int BG=Color.rgb(7,7,9), CARD=Color.rgb(24,24,28), WHITE=Color.WHITE, MUTED=Color.rgb(164,164,174), ACCENT=Color.rgb(255,93,162);
    private final ArrayList<Track> tracks=new ArrayList<>();
    private final Set<String> favorites=new HashSet<>();
    private SharedPreferences prefs;
    private LinearLayout root, content, header;
    private TextView nowTitle, nowArtist, playButton, playerTitle, playerArtist, elapsed, total;
    private SeekBar seek;
    private EditText search;
    private boolean playerOpen=false, seeking=false;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable ticker=new Runnable(){@Override public void run(){syncPlayer();handler.postDelayed(this,500);}};

    private static class Track {
        String file,title,artist; int index;
        Track(String f,int i){file=f;index=i;String s=f.replaceFirst("^SpotiDown\\.App - ","").replaceFirst("^Pesan Terakhir_spotdown\\.org","Pesan Terakhir").replaceFirst("\\.mp3$","");String[] p=s.split(" - ",2);title=p[0].replace('_',' ').trim();artist=p.length>1?p[1].replace('_',' ').trim():"";if(title.equalsIgnoreCase("iqro"))title="Iqro'";if(title.equalsIgnoreCase("Gala bunga matahari"))title="Gala Bunga Matahari";if(title.equalsIgnoreCase("Pura Pura Lupa"))title="Pura-Pura Lupa";if(title.equalsIgnoreCase("Untungnya, Hidup Harus Tetap Berjalan"))title="Untungnya, Hidup Harus Tetap Berjalan";if(artist.isEmpty()&&title.equals("Pesan Terakhir"))artist="Lyodra";}
    }

    @Override public void onCreate(Bundle state){super.onCreate(state);active=this;getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);getWindow().getDecorView().setSystemUiVisibility(0);prefs=getSharedPreferences("ayza_native",MODE_PRIVATE);favorites.addAll(prefs.getStringSet("favorites",new HashSet<>()));loadTracks();buildShell();showHome();handler.post(ticker);if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},4202);}
    private void loadTracks(){try{String[] files=getAssets().list("audio");if(files!=null){for(String f:files)if(f.toLowerCase(Locale.ROOT).endsWith(".mp3"))tracks.add(new Track(f,tracks.size()));}}catch(Exception ignored){}Collections.sort(tracks,new Comparator<Track>(){@Override public int compare(Track a,Track b){return a.title.compareToIgnoreCase(b.title);}});for(int i=0;i<tracks.size();i++)tracks.get(i).index=i;}
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(String value,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void buildShell(){root=column();root.setBackgroundColor(BG);setContentView(root);header=row();header.setPadding(dp(20),dp(18),dp(20),dp(12));root.addView(header,new LinearLayout.LayoutParams(-1,-2));content=column();ScrollView sc=new ScrollView(this);sc.setFillViewport(false);sc.addView(content);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));}
    private void setHeader(String title, String action, Runnable callback){header.removeAllViews();TextView brand=text(title,28,WHITE,true);header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));if(action!=null){Button b=button(action);b.setOnClickListener(v->callback.run());header.addView(b);}}
    private Button button(String value){Button b=new Button(this);b.setText(value);b.setTextColor(WHITE);b.setTextSize(13);b.setAllCaps(false);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(CARD));return b;}
    private void clearContent(){content.removeAllViews();}
    private void addLabel(String value){TextView t=text(value,20,WHITE,true);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(dp(20),dp(20),dp(20),dp(10));content.addView(t,p);}
    private void showHome(){playerOpen=false;setHeader("Ayza","Cari",()->showSearch());clearContent();LinearLayout hero=column();hero.setPadding(dp(20),dp(22),dp(20),dp(22));hero.setBackgroundColor(CARD);TextView tag=text("✦  PILIHAN BUAT KAMU",12,ACCENT,true);hero.addView(tag);TextView h=text("Musik yang menemani harimu.",25,WHITE,true);LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);hp.topMargin=dp(10);hero.addView(h,hp);TextView sub=text(tracks.size()+" lagu tersedia secara offline",14,MUTED,false);hero.addView(sub);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(dp(16),dp(10),dp(16),0);content.addView(hero,p);addLabel("Baru ditambahkan");addTrackList(tracks);addBottomBar();}
    private void showSearch(){playerOpen=false;setHeader("Cari lagu","Beranda",()->showHome());clearContent();search=new EditText(this);search.setSingleLine(true);search.setTextColor(WHITE);search.setHintTextColor(MUTED);search.setHint("Judul atau penyanyi...");search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);search.setPadding(dp(16),dp(12),dp(16),dp(12));search.setBackgroundTintList(android.content.res.ColorStateList.valueOf(MUTED));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(dp(18),dp(8),dp(18),dp(8));content.addView(search,p);LinearLayout results=column();content.addView(results);Runnable filter=()->{results.removeAllViews();String q=search.getText().toString().toLowerCase(Locale.ROOT);for(Track t:tracks)if((t.title+" "+t.artist).toLowerCase(Locale.ROOT).contains(q))addTrack(results,t);};search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){filter.run();}public void afterTextChanged(android.text.Editable e){}});filter.run();addBottomBar();}
    private void showLibrary(){playerOpen=false;setHeader("Koleksi kamu","Beranda",()->showHome());clearContent();ArrayList<Track> list=new ArrayList<>();for(Track t:tracks)if(favorites.contains(t.file))list.add(t);addLabel("Favorit • "+list.size());if(list.isEmpty())addEmpty("Belum ada lagu favorit.");else addTrackList(list);addBottomBar();}
    private void addBottomBar(){LinearLayout bar=row();bar.setPadding(dp(12),dp(8),dp(12),dp(8));bar.setBackgroundColor(Color.rgb(17,17,20));String[] names={"Beranda","Cari","Favorit"};Runnable[] actions={()->showHome(),()->showSearch(),()->showLibrary()};for(int i=0;i<names.length;i++){final int n=i;Button b=button(names[i]);b.setOnClickListener(v->actions[n].run());bar.addView(b,new LinearLayout.LayoutParams(0,-2,1));}root.addView(bar);}
    private void addTrackList(List<Track> list){LinearLayout wrap=column();content.addView(wrap);for(Track t:list)addTrack(wrap,t);}
    private void addTrack(LinearLayout parent,Track track){LinearLayout item=row();item.setPadding(dp(14),dp(10),dp(14),dp(10));item.setBackgroundColor(CARD);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(dp(14),dp(4),dp(14),dp(4));parent.addView(item,p);TextView disc=text("♫",22,ACCENT,true);item.addView(disc,new LinearLayout.LayoutParams(dp(42),-2));LinearLayout info=column();info.addView(text(track.title,15,WHITE,true));info.addView(text(track.artist,12,MUTED,false));item.addView(info,new LinearLayout.LayoutParams(0,-2,1));TextView fav=text(favorites.contains(track.file)?"♥":"♡",24,ACCENT,true);item.addView(fav);fav.setOnClickListener(v->{if(!favorites.add(track.file))favorites.remove(track.file);prefs.edit().putStringSet("favorites",new HashSet<>(favorites)).apply();fav.setText(favorites.contains(track.file)?"♥":"♡");});item.setOnClickListener(v->playTrack(track));}
    private void addEmpty(String s){TextView t=text(s,14,MUTED,false);t.setGravity(Gravity.CENTER);content.addView(t,new LinearLayout.LayoutParams(-1,dp(100)));}
    private void playTrack(Track selected){try{JSONArray queue=new JSONArray();ArrayList<Track> ordered=new ArrayList<>();ordered.add(selected);for(Track t:tracks)if(t!=selected)ordered.add(t);for(Track t:ordered){JSONObject o=new JSONObject();o.put("file",t.file);o.put("title",t.title);o.put("artist",t.artist);o.put("index",t.index);queue.put(o);}Intent i=new Intent(this,Media3PlaybackService.class);i.setAction(Media3PlaybackService.PLAY_TRACK);i.putExtra("playlist",queue.toString());i.putExtra("index",0);i.putExtra("rate",1f);if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);showPlayer();}catch(Exception e){Toast.makeText(this,"Lagu gagal diputar",Toast.LENGTH_SHORT).show();}}
    private void showPlayer(){playerOpen=true;setHeader("Sedang diputar","Tutup",()->showHome());clearContent();TextView vinyl=text("♫",104,ACCENT,true);vinyl.setGravity(Gravity.CENTER);vinyl.setBackgroundColor(CARD);LinearLayout.LayoutParams art=new LinearLayout.LayoutParams(dp(250),dp(250));art.gravity=Gravity.CENTER;art.topMargin=dp(28);content.addView(vinyl,art);playerTitle=text("Memuat lagu...",23,WHITE,true);playerTitle.setGravity(Gravity.CENTER);LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2);tp.setMargins(dp(20),dp(24),dp(20),dp(4));content.addView(playerTitle,tp);playerArtist=text("",15,MUTED,false);playerArtist.setGravity(Gravity.CENTER);content.addView(playerArtist);seek=new SeekBar(this);content.addView(seek,new LinearLayout.LayoutParams(-1,-2));seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){seeking=true;}public void onStopTrackingTouch(SeekBar s){seeking=false;send(Media3PlaybackService.SEEK,Math.max(0,s.getProgress())*1000L);}public void onProgressChanged(SeekBar s,int p,boolean u){}});LinearLayout times=row();elapsed=text("0:00",12,MUTED,false);total=text("0:00",12,MUTED,false);times.addView(elapsed,new LinearLayout.LayoutParams(0,-2,1));times.addView(total);content.addView(times);LinearLayout controls=row();controls.setGravity(Gravity.CENTER);Button prev=button("⏮");playButton=text("Ⅱ",38,WHITE,true);Button next=button("⏭");controls.addView(prev);controls.addView(playButton,new LinearLayout.LayoutParams(dp(100),dp(72)));controls.addView(next);content.addView(controls);prev.setOnClickListener(v->send(Media3PlaybackService.PREVIOUS,0));next.setOnClickListener(v->send(Media3PlaybackService.NEXT,0));playButton.setGravity(Gravity.CENTER);playButton.setOnClickListener(v->{send(Media3PlaybackService.isPlaying?Media3PlaybackService.PAUSE:Media3PlaybackService.PLAY,0);});syncPlayer();}
    private void send(String action,long position){Intent i=new Intent(this,Media3PlaybackService.class);i.setAction(action);i.putExtra("position",position);if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);}
    private void syncPlayer(){if(!playerOpen)return;int index=Media3PlaybackService.currentIndex;if(index>=0&&index<tracks.size()){Track t=tracks.get(index);if(playerTitle!=null&&!t.title.contentEquals(playerTitle.getText())){playerTitle.setText(t.title);playerArtist.setText(t.artist);}}if(playButton!=null)playButton.setText(Media3PlaybackService.isPlaying?"Ⅱ":"▶");long pos=Media3PlaybackService.currentPositionMs,dur=Media3PlaybackService.currentDurationMs;if(seek!=null&&!seeking){seek.setMax((int)Math.min(Integer.MAX_VALUE,Math.max(1,dur/1000)));seek.setProgress((int)(pos/1000));}if(elapsed!=null)elapsed.setText(time(pos));if(total!=null)total.setText(time(dur));}
    private String time(long ms){long s=Math.max(0,ms/1000);return String.format(Locale.ROOT,"%d:%02d",s/60,s%60);}
    public static void dispatchMediaAction(String action){MainActivity a=active;if(a==null)return;a.runOnUiThread(()->{if("play".equals(action))a.send(Media3PlaybackService.PLAY,0);else if("pause".equals(action))a.send(Media3PlaybackService.PAUSE,0);else if("next".equals(action))a.send(Media3PlaybackService.NEXT,0);else if("previous".equals(action))a.send(Media3PlaybackService.PREVIOUS,0);});}
    public static void dispatchMediaSeek(double position){MainActivity a=active;if(a!=null)a.runOnUiThread(()->a.send(Media3PlaybackService.SEEK,(long)(Math.max(0,position)*1000)));}
    public static void dispatchNativePlaybackChanged(boolean playing,double position){MainActivity a=active;if(a!=null)a.runOnUiThread(a::syncPlayer);}
    public static void dispatchNativeTrackChanged(int index){MainActivity a=active;if(a!=null)a.runOnUiThread(a::syncPlayer);}
    @Override protected void onResume(){super.onResume();active=this;syncPlayer();}
    @Override protected void onDestroy(){if(active==this)active=null;handler.removeCallbacks(ticker);super.onDestroy();}
}
