package com.example.test.ads;

import android.app.Activity;
import android.app.Dialog;
import android.os.Handler;
import android.os.Looper;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.PlaybackException;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import ir.tapsell.mediation.Tapsell;
import ir.tapsell.mediation.ad.AdStateListener;
import ir.tapsell.mediation.ad.request.RequestResultListener;
import ir.tapsell.mediation.ad.show.AdShowCompletionState;

/** Optional IMA path, based on the documented Java API. Requires real content. */
final class PreRollSupport {
    interface Events { void event(String event); void finished(boolean ok); }
    private final Activity activity;
    private final Handler main=new Handler(Looper.getMainLooper());
    private Dialog dialog; private ExoPlayer player; private String adId; private boolean active,adShowing,contentStarted; private int generation; private Events events;
    PreRollSupport(Activity activity){this.activity=activity;}
    void play(String zone,String url,Events callback){
        if(active){callback.finished(false);return;}active=true;adShowing=false;contentStarted=false;events=callback;int gen=++generation;
        try {
            dialog=new Dialog(activity,android.R.style.Theme_Material_NoActionBar_Fullscreen);
            LinearLayout layout=new LinearLayout(activity);layout.setOrientation(LinearLayout.VERTICAL);
            FrameLayout video=new FrameLayout(activity);PlayerView view=new PlayerView(activity);video.addView(view,new FrameLayout.LayoutParams(-1,-1));layout.addView(video,new LinearLayout.LayoutParams(-1,0,1));
            FrameLayout companion=new FrameLayout(activity);layout.addView(companion,new LinearLayout.LayoutParams(-1,-2));
            Button close=new Button(activity);close.setText("Close video");close.setEnabled(false);layout.addView(close);close.setOnClickListener(v->finish(true));
            dialog.setContentView(layout);dialog.setCancelable(false);dialog.show();
            player=new ExoPlayer.Builder(activity).build();view.setPlayer(player);
            player.addListener(new Player.Listener(){
                @Override public void onPlaybackStateChanged(int state){if(state==Player.STATE_ENDED&&active&&generation==gen){events.event("video_content_ended");finish(true);}}
                @Override public void onPlayerError(PlaybackException error){if(active&&generation==gen){events.event("video_content_failed");finish(false);}}
            });
            Runnable fallback=()->{if(active&&generation==gen&&!adShowing)startContent(url,close,true);};
            main.postDelayed(fallback,25000);
            Tapsell.requestPreRollAd(zone,video,companion,view,url,new RequestResultListener(){
                @Override public void onSuccess(String id){main.post(()->{if(!active||generation!=gen||contentStarted){release(id);return;}main.removeCallbacks(fallback);adId=id;adShowing=true;
                    try{Tapsell.showPreRollAd(id,new AdStateListener.PreRoll(){
                        @Override public void onVastAvailable(String value){}
                        @Override public void onAdImpression(){main.post(()->{if(active&&generation==gen)events.event("impression");});}
                        @Override public void onAdClicked(){main.post(()->{if(active&&generation==gen)events.event("clicked");});}
                        @Override public void onAdClosed(AdShowCompletionState state){main.post(()->{if(active&&generation==gen){adShowing=false;events.event("preroll_closed");startContent(url,close,false);}});}
                        @Override public void onAdFailed(String msg){main.post(()->{if(active&&generation==gen){adShowing=false;startContent(url,close,true);}});}
                    });}catch(RuntimeException e){adShowing=false;startContent(url,close,true);}
                });}
                @Override public void onFailure(String msg){main.post(()->{if(active&&generation==gen){main.removeCallbacks(fallback);startContent(url,close,true);}});}
            });
        }catch(RuntimeException e){finish(false);}
    }
    private void startContent(String url,Button close,boolean fallback){if(!active||contentStarted)return;contentStarted=true;close.setEnabled(true);try{if(fallback){events.event("preroll_unavailable");player.setMediaItem(MediaItem.fromUri(url));player.prepare();}else if(player.getMediaItemCount()==0){player.setMediaItem(MediaItem.fromUri(url));player.prepare();}player.play();events.event("video_content_started");}catch(RuntimeException e){finish(false);}}
    private void release(String id){if(id!=null)try{Tapsell.destroyPreRollAd(id);}catch(RuntimeException ignored){}}
    private void finish(boolean ok){if(!active)return;active=false;generation++;Events cb=events;events=null;release(adId);adId=null;if(player!=null){player.release();player=null;}if(dialog!=null){dialog.dismiss();dialog=null;}if(cb!=null)cb.finished(ok);}
    void dispose(){finish(false);}
}
