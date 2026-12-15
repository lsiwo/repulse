package io.reborn.repulse;
import android.app.*;
import android.content.*;
import android.media.*;
import android.media.audiofx.*;
import android.media.session.*;
import android.net.Uri;
import android.os.*;
import java.util.*;

public final class PlaybackService extends Service {
    static final String CHANNEL="repulse.playback";
    final class LocalBinder extends Binder { PlaybackService service(){return PlaybackService.this;} }
    private final IBinder binder=new LocalBinder();
    private MediaPlayer player; private MediaSession session; private AudioManager audio; private AudioFocusRequest focus;
    private Equalizer eq; private BassBoost bass; private boolean ready, pending, resumeOnFocus, hasFocus;
    private final Random random=new Random(); private final ArrayList<Library.Track> queue=new ArrayList<>();
    private final Handler sleepHandler=new Handler(Looper.getMainLooper()); private long sleepDeadline; private float speed=1f;
    private final Runnable sleepEnd=()->{sleepDeadline=0;pause();};
    void setSleep(int minutes){sleepHandler.removeCallbacks(sleepEnd);sleepDeadline=minutes>0?SystemClock.elapsedRealtime()+minutes*60000L:0;if(minutes>0)sleepHandler.postDelayed(sleepEnd,minutes*60000L);}
    long sleepRemaining(){return Math.max(0,sleepDeadline-SystemClock.elapsedRealtime());}
    void setSpeed(float v){if(v<.75f||v>2f)return;speed=v;if(ready&&playing())applySpeed();}
    private void applySpeed(){if(player!=null&&ready)try{player.setPlaybackParams(player.getPlaybackParams().setSpeed(speed).setPitch(1f));}catch(RuntimeException ignored){speed=1f;}}
    private int index=-1; boolean shuffle=false, repeat=false; String error=""; String dspStatus="Выключен";
    private final BroadcastReceiver noisy=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){pause();}};
    @Override public void onCreate(){super.onCreate();audio=(AudioManager)getSystemService(AUDIO_SERVICE);focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes()).setOnAudioFocusChangeListener(this::focusChanged).setWillPauseWhenDucked(true).build();
        session=new MediaSession(this,"RePulse");session.setCallback(new MediaSession.Callback(){@Override public void onPlay(){resume();}@Override public void onPause(){pause();}@Override public void onSkipToNext(){next(false);}@Override public void onSkipToPrevious(){previous();}@Override public void onSeekTo(long p){seek((int)Math.min(Integer.MAX_VALUE,p));}@Override public void onStop(){stopPlayback();}});session.setActive(true);
        NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Re:Pulse — воспроизведение",NotificationManager.IMPORTANCE_LOW));
        IntentFilter filter=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);if(Build.VERSION.SDK_INT>=33)registerReceiver(noisy,filter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(noisy,filter);
        Library l=new Library(this);shuffle=l.prefs.getBoolean("shuffle",false);repeat=l.prefs.getBoolean("repeat",false);
    }
    static AudioAttributes attributes(){return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();}
    @Override public IBinder onBind(Intent intent){return binder;}
    @Override public int onStartCommand(Intent intent,int flags,int id){if(intent==null)return START_NOT_STICKY;String a=intent.getAction();if("play".equals(a)){Library l=new Library(this);int i=l.find(intent.getStringExtra("uri"));if(i>=0){queue.clear();queue.addAll(l.tracks);startForeground(42,notification());load(i);}else stopSelf();}else if("toggle".equals(a)){if(playing()||pending)pause();else resume();}else if("next".equals(a))next(false);else if("prev".equals(a))previous();else if("stop".equals(a))stopPlayback();return START_NOT_STICKY;}
    private boolean focus(){if(hasFocus)return true;hasFocus=audio.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;return hasFocus;}
    private void focusChanged(int f){if(f==AudioManager.AUDIOFOCUS_GAIN){hasFocus=true;if(resumeOnFocus){resumeOnFocus=false;resume();}}else if(f==AudioManager.AUDIOFOCUS_LOSS){hasFocus=false;resumeOnFocus=false;pause();}else if(f==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT||f==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK){resumeOnFocus=resumeOnFocus||playing()||pending;hasFocus=false;pauseInternal();}}
    private void load(int i){if(i<0||i>=queue.size())return;releasePlayer();index=i;error="";pending=true;ready=false;MediaPlayer p=new MediaPlayer();player=p;try{p.setAudioAttributes(attributes());p.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);p.setDataSource(this,Uri.parse(queue.get(i).uri));p.setOnPreparedListener(mp->{if(player!=mp)return;ready=true;applyDsp();if(pending){pending=false;if(focus()){try{mp.start();applySpeed();}catch(IllegalStateException ex){fail("Не удалось начать воспроизведение");return;}}else error="Не получен аудиофокус";}publish();});p.setOnCompletionListener(mp->{if(player==mp)next(true);});p.setOnErrorListener((mp,w,e)->{if(player==mp)fail("Ошибка воспроизведения ("+w+"/"+e+")");return true;});p.prepareAsync();publish();}catch(Exception ex){fail("Файл или поток недоступен");}}
    private void fail(String msg){error=msg;releasePlayer();abandon();publish();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
    void toggle(){if(playing()||pending)pause();else resume();}
    void resume(){if(player==null){if(index>=0){startForeground(42,notification());load(index);}return;}if(!ready){pending=true;publish();return;}if(!focus()){error="Не получен аудиофокус";publish();return;}try{player.start();applySpeed();error="";startForeground(42,notification());publish();}catch(IllegalStateException e){fail("Не удалось продолжить");}}
    private void pauseInternal(){pending=false;if(ready&&player!=null)try{player.pause();}catch(IllegalStateException ignored){}publish();}
    void pause(){resumeOnFocus=false;pauseInternal();abandon();}
    private void abandon(){audio.abandonAudioFocusRequest(focus);hasFocus=false;}
    void next(boolean completion){if(queue.isEmpty())return;if(completion&&repeat){load(index);return;}int n=index+1;if(shuffle&&queue.size()>1){n=random.nextInt(queue.size()-1);if(n>=index)n++;}else if(n>=queue.size()){if(completion){pause();seek(0);return;}n=0;}load(n);}
    void previous(){if(position()>3000){seek(0);return;}if(!queue.isEmpty())load((index-1+queue.size())%queue.size());}
    void seek(int ms){if(ready&&player!=null)try{player.seekTo(Math.max(0,Math.min(ms,duration())));publish();}catch(IllegalStateException ignored){}}
    boolean playing(){try{return ready&&player!=null&&player.isPlaying();}catch(Exception e){return false;}}
    int duration(){try{return ready?Math.max(0,player.getDuration()):0;}catch(Exception e){return 0;}}
    int position(){try{return ready?Math.max(0,player.getCurrentPosition()):0;}catch(Exception e){return 0;}}
    Library.Track current(){return index>=0&&index<queue.size()?queue.get(index):null;}
    boolean loading(){return pending;}
    void applyDsp(){releaseEffects();Library l=new Library(this);if(!l.prefs.getBoolean("dsp",false)){dspStatus="Выключен · внешний режим";return;}if(!ready||player==null){dspStatus="Ожидает трек";return;}int intensity=l.prefs.getInt("intensity",40), warmth=l.prefs.getInt("warmth",25);try{int id=player.getAudioSessionId();eq=new Equalizer(0,id);short[] range=eq.getBandLevelRange();for(short b=0;b<eq.getNumberOfBands();b++){float hz=eq.getCenterFreq(b)/1000f;int shape=hz<180?(-100+warmth*2):hz<700?-120:hz<4000?(-160+intensity*2):(-180+intensity*2);short level=(short)Math.max(range[0],Math.min(range[1],shape));eq.setBandLevel(b,level);}if(eq.setEnabled(true)!=AudioEffect.SUCCESS)throw new IllegalStateException("EQ");dspStatus="Активен · Core DSP";try{bass=new BassBoost(0,id);if(bass.getStrengthSupported())bass.setStrength((short)(warmth*4));if(bass.setEnabled(true)!=AudioEffect.SUCCESS){bass.release();bass=null;}}catch(RuntimeException ignored){if(bass!=null){bass.release();bass=null;}}}catch(RuntimeException ex){releaseEffects();dspStatus="DSP недоступен на устройстве";}}
    private void releaseEffects(){if(eq!=null){try{eq.setEnabled(false);eq.release();}catch(Exception ignored){}eq=null;}if(bass!=null){try{bass.setEnabled(false);bass.release();}catch(Exception ignored){}bass=null;}}
    private void releasePlayer(){releaseEffects();ready=false;pending=false;if(player!=null){player.release();player=null;}}
    private PendingIntent action(String a){return PendingIntent.getService(this,a.hashCode(),new Intent(this,PlaybackService.class).setAction(a),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
    private Notification notification(){Library.Track t=current();PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_pulse).setContentTitle(t==null?"Re:Pulse":t.title).setContentText(t==null?"Музыка":t.artist).setContentIntent(open).setOngoing(playing()||pending).setVisibility(Notification.VISIBILITY_PUBLIC).setOnlyAlertOnce(true).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_previous,"Назад",action("prev")).build()).addAction(new Notification.Action.Builder(playing()||pending?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,playing()||pending?"Пауза":"Играть",action("toggle")).build()).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_next,"Вперёд",action("next")).build()).addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"Стоп",action("stop")).build()).setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1,2)).build();}
    private void publish(){if(session==null)return;Library.Track t=current();if(t!=null)session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,t.title).putString(MediaMetadata.METADATA_KEY_ARTIST,t.artist).putLong(MediaMetadata.METADATA_KEY_DURATION,duration()).build());int state=!error.isEmpty()?PlaybackState.STATE_ERROR:pending?PlaybackState.STATE_BUFFERING:playing()?PlaybackState.STATE_PLAYING:PlaybackState.STATE_PAUSED;session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS|PlaybackState.ACTION_SEEK_TO|PlaybackState.ACTION_STOP).setState(state,position(),playing()?speed:0f).build());if(t!=null)getSystemService(NotificationManager.class).notify(42,notification());}
    void stopPlayback(){setSleep(0);releasePlayer();abandon();index=-1;queue.clear();session.setPlaybackState(new PlaybackState.Builder().setState(PlaybackState.STATE_STOPPED,0,0).build());stopForeground(STOP_FOREGROUND_REMOVE);getSystemService(NotificationManager.class).cancel(42);stopSelf();}
    @Override public void onDestroy(){setSleep(0);unregisterReceiver(noisy);releasePlayer();abandon();if(session!=null){session.setActive(false);session.release();}super.onDestroy();}
}