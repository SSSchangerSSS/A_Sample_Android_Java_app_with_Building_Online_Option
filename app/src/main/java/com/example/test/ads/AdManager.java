package com.example.test.ads;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.FrameLayout;
import android.util.Log;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import org.json.*;

public final class AdManager {
    private static final long LOAD_TIMEOUT=25000, TTL=300000, SHOW_TIMEOUT=170000;
    private static final ExecutorService DB=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Activity activity;
    private final FrameLayout host;
    private final Provider provider;
    private final RewardLedger ledger;
    private final PreRollSupport preRoll;
    private JSONObject videos=new JSONObject();
    private final SharedPreferences prefs;
    private final Map<String,Slot> slots=new LinkedHashMap<>();
    private final Set<String> inFlight=new HashSet<>();
    private final LinkedHashSet<String> finished=new LinkedHashSet<>();
    private Consumer<JSONObject> sink=e->{};
    private String mode="off", consent="unknown";
    private long cooldown=150000,lastInterstitial=-1;
    private int maxInterstitial=8,interstitialCount;
    private boolean initialized,foreground,disposed,blocked;
    private Session full;
    private Slot visual;
    private static final class Slot {
        String name,format,zone,kind,adId,state="IDLE";
        int amount,generation; boolean enabled;
        long loadedAt,retryAt;
        final List<Consumer<JSONObject>> waiters=new ArrayList<>();
    }
    private static final class Session {
        final Slot slot; final String tx=UUID.randomUUID().toString(),context,id;
        final Consumer<JSONObject> reply; boolean ended,terminal,rewardSeen;
        Session(Slot s,String c,String id,Consumer<JSONObject> reply){slot=s;context=c;this.id=id;this.reply=reply;}
    }
    public AdManager(Activity a,FrameLayout host) {
        this.activity=a;this.host=host; provider=new AdProvider(a);preRoll=new PreRollSupport(a);ledger=new RewardLedger(a);prefs=a.getSharedPreferences("ad-consent-v1",0);
        consent=prefs.getString("consent","unknown");
        try(InputStream in=a.getAssets().open("__bridge/config.json")) {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)bytes.write(buf,0,n);
            JSONObject cfg=new JSONObject(bytes.toString(StandardCharsets.UTF_8.name()));mode=cfg.getString("mode");videos=cfg.getJSONObject("videos");cooldown=cfg.getLong("cooldown")*1000;maxInterstitial=cfg.getInt("maximum");JSONObject placements=cfg.getJSONObject("placements");Iterator<String> names=placements.keys();
            while(names.hasNext()) {String name=names.next();JSONObject p=placements.getJSONObject(name);Slot s=new Slot();s.name=name;s.format=p.getString("format");s.zone=p.getString("zoneId");s.enabled=p.getBoolean("enabled");s.kind=p.getString("rewardKind");s.amount=p.getInt("rewardAmount");slots.put(name,s);}
            if(!mode.equals("off")) {
                provider.init(()->post(()->{if(disposed)return;initialized=true;emit(json("event","initialized","initialized",true));}));
                if(!consent.equals("unknown")) provider.consent(consent.equals("granted"));
            }
        } catch(Exception e){Log.e("AdManager","Initialization/config failed",e);mode="off";}
    }
    static JSONObject json(Object... kv) {JSONObject j=new JSONObject();try{for(int i=0;i<kv.length;i+=2)j.put((String)kv[i],kv[i+1]);}catch(JSONException e){throw new IllegalArgumentException(e);}return j;}
    private static JSONObject ok(String event,Object... fields){JSONObject j=json(fields);try{j.put("ok",true).put("terminal",true).put("event",event);}catch(JSONException e){throw new IllegalArgumentException(e);}return j;}
    private static JSONObject error(String code){return json("ok",false,"terminal",true,"event","error","code",code);}
    private void post(Runnable r){main.post(r);}
    private void emit(JSONObject j){if(disposed)return;try{j.put("v",1);if(!j.has("terminal"))j.put("terminal",false);}catch(JSONException ignored){}sink.accept(j);}
    public void setSink(Consumer<JSONObject> s){sink=s;}
    public void setForeground(boolean value){foreground=value;emit(json("event",value?"foreground":"background","foreground",value));}
    private boolean visual(Slot s){return s.format.equals("banner")||s.format.equals("native");}
    private boolean fullFormat(Slot s){return s.format.equals("rewarded")||s.format.equals("interstitial");}
    private boolean externalBusy;
    public void setExternalBusy(boolean value){externalBusy=value;}
    public boolean isPresentationBusy(){return full!=null||blocked;}
    private boolean busy(){return isPresentationBusy()||externalBusy;}
    public void handle(JSONObject q,Consumer<JSONObject> rawReply) {
        if(disposed)return;
        String id=q.optString("id"),action=q.optString("action"),name=q.optString("placement");
        if(inFlight.contains(id)||finished.contains(id))return;
        inFlight.add(id);
        Consumer<JSONObject> reply=j->{if(!inFlight.remove(id))return;finished.add(id);if(finished.size()>512)finished.remove(finished.iterator().next());try{j.put("id",id).put("v",1).put("placement",name);}catch(JSONException ignored){}rawReply.accept(j);};
        try {
            switch(action){
                case "hello": {
                    JSONObject caps=json("rewarded",false,"interstitial",false,"banner",false,"native",false,"preroll",false,"nativeBatch",false,"appOpen",false);
                    for(Slot s:slots.values())if(s.enabled&&!mode.equals("off"))caps.put(s.format,true);
                    reply.accept(ok("hello","mode",mode,"initialized",initialized,"foreground",foreground,"fullScreenBusy",busy(),"consent",consent,"capabilities",caps));return;
                }
                case "getConsent":reply.accept(ok("consent","consent",consent));return;
                case "setConsent": {
                    if(!(q.opt("value") instanceof Boolean)){reply.accept(error("BAD_REQUEST"));return;}
                    boolean value=q.getBoolean("value");
                    // Conservative policy: deny means no ad requests, not non-personalized ads.
                    if(!mode.equals("off"))provider.consent(value);
                    consent=value?"granted":"denied";if(!prefs.edit().putString("consent",consent).commit()){reply.accept(error("STORAGE_ERROR"));return;}
                    if(!value)for(Slot s:slots.values())if(!s.state.equals("SHOWING"))clear(s);
                    emit(json("event","consent_changed","consent",consent));reply.accept(ok("consent","consent",consent));return;
                }
                case "getPendingRewards":DB.execute(()->{try{JSONArray r=ledger.pending();post(()->reply.accept(ok("pending_rewards","rewards",r)));}catch(Exception ex){post(()->reply.accept(error("STORAGE_ERROR")));}});return;
                case "ackReward": {
                    String tx=q.optString("transactionId");if(!tx.matches("[a-fA-F0-9-]{36}")){reply.accept(error("BAD_REQUEST"));return;}
                    DB.execute(()->{try{boolean ack=ledger.ack(tx);post(()->reply.accept(ack?ok("acknowledged"):error("UNKNOWN_TRANSACTION")));}catch(Exception ex){post(()->reply.accept(error("STORAGE_ERROR")));}});return;
                }
                case "loadNativeBatch":case "showAppOpen":reply.accept(error("UNSUPPORTED"));return;
                case "playPreRoll":playPreRoll(name,q,reply);return;
                case "load":case "show":case "status":case "hide":case "destroy":break;
                default:reply.accept(error("UNSUPPORTED"));return;
            }
            Slot s=slots.get(name);if(s==null){reply.accept(error("UNKNOWN_PLACEMENT"));return;}
            if(mode.equals("off")){reply.accept(error("DISABLED"));return;}
            if(!s.enabled){reply.accept(error("UNSUPPORTED"));return;}
            expire(s);
            if(action.equals("status")){reply.accept(ok("status","state",s.state,"initialized",initialized,"foreground",foreground,"fullScreenBusy",busy()));return;}
            if(action.equals("hide")||action.equals("destroy")){if(!visual(s)){reply.accept(error("UNSUPPORTED"));return;}clear(s);reply.accept(ok(action.equals("hide")?"hidden":"destroyed"));return;}
            if(!consent.equals("granted")){reply.accept(error("CONSENT_REQUIRED"));return;}
            if(!foreground){reply.accept(error("NOT_FOREGROUND"));return;}
            // Auto-init may complete before listener registration. Request result is authoritative.
            if(s.format.equals("preroll")){reply.accept(error("USE_PLAY_PREROLL"));return;}
            if(action.equals("load")){load(s,reply);return;}
            show(s,q,reply);
        }catch(Exception e){Log.w("AdManager","Command failed",e);reply.accept(error("INTERNAL"));}
    }
    private void playPreRoll(String name,JSONObject q,Consumer<JSONObject> reply){
        Slot s=slots.get(name); if(s==null||!s.enabled||!s.format.equals("preroll")||mode.equals("off")){reply.accept(error("UNSUPPORTED"));return;}
        if(!foreground||!consent.equals("granted")||busy()){reply.accept(error(busy()?"BUSY":!foreground?"NOT_FOREGROUND":"CONSENT_REQUIRED"));return;}
        String url=videos.optString(q.optString("contentKey"),"");if(url.isEmpty()){reply.accept(error("UNKNOWN_CONTENT"));return;}
        Session x=new Session(s,"",q.optString("id"),reply);full=x;s.state="SHOWING";emit(json("event","show_started","placement",name));
        preRoll.play(s.zone,url,new PreRollSupport.Events(){public void event(String e){emit(json("event",e,"placement",name));}public void finished(boolean ok){end(x,ok?AdManager.ok("video_finished"):error("SHOW_FAILED"));}});
    }
    private void expire(Slot s){if(s.state.equals("READY")&&SystemClock.elapsedRealtime()-s.loadedAt>TTL)clear(s);}
    private void finishLoad(Slot s,JSONObject result){List<Consumer<JSONObject>> w=new ArrayList<>(s.waiters);s.waiters.clear();for(Consumer<JSONObject> cb:w)cb.accept(new JSONObjectCopy(result).value);}
    private static final class JSONObjectCopy { final JSONObject value;JSONObjectCopy(JSONObject j){try{value=new JSONObject(j.toString());}catch(JSONException e){throw new IllegalArgumentException(e);}} }
    private void load(Slot s,Consumer<JSONObject> reply){
        if(s.state.equals("READY")||s.state.equals("VISIBLE")){reply.accept(ok("loaded","state",s.state));return;}
        if(s.state.equals("LOADING")){s.waiters.add(reply);return;}
        if(s.state.equals("SHOWING")||SystemClock.elapsedRealtime()<s.retryAt){reply.accept(error(s.state.equals("SHOWING")?"BUSY":"COOLDOWN"));return;}
        s.state="LOADING";int gen=++s.generation;s.waiters.add(reply);
        Runnable timeout=()->{if(s.generation==gen&&s.state.equals("LOADING")){s.generation++;s.state="IDLE";s.retryAt=SystemClock.elapsedRealtime()+10000;finishLoad(s,error("TIMEOUT"));}};
        main.postDelayed(timeout,LOAD_TIMEOUT);
        Provider.Load cb=new Provider.Load(){
            public void success(String id){post(()->{if(disposed||s.generation!=gen||!s.state.equals("LOADING")){release(s,id);return;}main.removeCallbacks(timeout);if(id==null||id.isEmpty()){failed();return;}s.adId=id;s.loadedAt=SystemClock.elapsedRealtime();s.state="READY";finishLoad(s,ok("loaded","state","READY"));});}
            private void failed(){if(s.generation!=gen||!s.state.equals("LOADING"))return;main.removeCallbacks(timeout);s.state="IDLE";s.retryAt=SystemClock.elapsedRealtime()+10000;finishLoad(s,error("NO_AD_OR_LOAD_FAILED"));}
            public void fail(String message){post(()->{Log.w("AdManager","Load failed: "+message);failed();});}
        };try{provider.load(s.format,s.zone,cb);}catch(RuntimeException e){cb.fail("SDK_REQUEST_EXCEPTION");}
    }
    private void show(Slot s,JSONObject q,Consumer<JSONObject> reply){
        if(!s.state.equals("READY")){reply.accept(error("NOT_READY"));return;}
        if(busy()){reply.accept(error("BUSY"));return;}
        if(fullFormat(s)){
            if(s.format.equals("interstitial")&&(interstitialCount>=maxInterstitial||(lastInterstitial>=0&&SystemClock.elapsedRealtime()-lastInterstitial<cooldown))){reply.accept(error("COOLDOWN"));return;}
            String ctx=q.optString("gameContext","");
            if(s.format.equals("rewarded")&&!ctx.matches("[a-zA-Z0-9_-]{1,96}")){reply.accept(error("BAD_CONTEXT"));return;}
            String adId=s.adId;s.adId=null;s.state="SHOWING";Session session=new Session(s,ctx,q.optString("id"),reply);full=session;
            if(s.format.equals("rewarded"))DB.execute(()->{try{boolean used=ledger.earned(s.name,ctx);post(()->{if(disposed||full!=session)return;if(used||!foreground||!consent.equals("granted")){end(session,error(used?"ALREADY_USED":"NOT_FOREGROUND"));return;}present(session,adId);});}catch(Exception e){post(()->end(session,error("STORAGE_ERROR")));}});
            else {lastInterstitial=SystemClock.elapsedRealtime();interstitialCount++;present(session,adId);}
        } else if(visual(s)){
            if(visual!=null&&visual!=s)clear(visual);
            if(s.format.equals("banner")&&activity.getResources().getDisplayMetrics().widthPixels/activity.getResources().getDisplayMetrics().density<320){reply.accept(error("VIEW_TOO_SMALL"));return;}
            visual=s;s.state="VISIBLE";int gen=++s.generation;host.removeAllViews();host.setVisibility(View.VISIBLE);
            try{provider.show(s.format,s.adId,host,new Provider.Show(){
                private void signal(String event){post(()->{if(!disposed&&s.generation==gen)emit(json("event",event,"placement",s.name));});}
                public void impression(){signal("impression");}public void click(){signal("clicked");}public void reward(){}public void close(String c){post(()->{if(!disposed&&s.generation==gen)emit(json("event","native_closed","placement",s.name,"completion",c));});}public void fail(String m){post(()->{if(s.generation==gen){clear(s);emit(json("event","show_failed","placement",s.name,"code","SHOW_FAILED"));}});}
            });reply.accept(ok("shown","state","VISIBLE"));}catch(RuntimeException e){clear(s);reply.accept(error("SHOW_FAILED"));}
        }else reply.accept(error("UNSUPPORTED"));
    }
    private void present(Session x,String adId){
        emit(json("event","show_started","placement",x.slot.name,"id",x.id));
        main.postDelayed(()->{if(full==x&&!x.ended&&!x.terminal){x.terminal=true;blocked=true;x.reply.accept(error("TIMEOUT"));emit(json("event","show_timeout","placement",x.slot.name));}},SHOW_TIMEOUT);
        try{provider.show(x.slot.format,adId,host,new Provider.Show(){
            private void signal(String e){post(()->emit(json("event",e,"placement",x.slot.name,"id",x.id)));}
            public void impression(){signal("impression");}public void click(){signal("clicked");}
            public void reward(){post(()->recordReward(x));}
            public void close(String c){post(()->end(x,ok("closed","completion",c,"rewardCallbackSeen",x.rewardSeen)));}
            public void fail(String message){post(()->{Log.w("AdManager","Show failed: "+message);end(x,error("SHOW_FAILED"));});}
        });}catch(RuntimeException e){end(x,error("SHOW_FAILED"));}
    }
    private void recordReward(Session x){
        if(!x.slot.format.equals("rewarded")||x.rewardSeen)return;x.rewardSeen=true;
        DB.execute(()->{try{boolean added=ledger.insert(x.tx,x.slot.name,x.context,x.slot.kind,x.slot.amount);if(added)post(()->emit(json("event","reward_earned","placement",x.slot.name,"id",x.id,"rewardTransactionId",x.tx,"gameContext",x.context,"rewardKind",x.slot.kind,"rewardAmount",x.slot.amount)));}catch(Exception e){Log.e("AdManager","Reward persist failed",e);post(()->emit(json("event","reward_storage_failed","placement",x.slot.name)));}});
    }
    private void end(Session x,JSONObject result){if(x.ended)return;x.ended=true;if(full==x){full=null;blocked=false;x.slot.state="IDLE";}if(!x.terminal){x.terminal=true;x.reply.accept(result);}else emit(json("event","presentation_ended","placement",x.slot.name));}
    private void release(Slot s,String adId){if(adId!=null)try{provider.destroy(s.format,adId);}catch(RuntimeException e){Log.w("AdManager","Destroy failed",e);}}
    private void clear(Slot s){s.generation++;release(s,s.adId);s.adId=null;s.state="IDLE";finishLoad(s,error("CANCELLED"));if(visual==s){visual=null;host.removeAllViews();host.setVisibility(View.GONE);}}
    public void pageReset(){sink=e->{};for(Slot s:slots.values())if(visual(s))clear(s);}
    public void destroy(){disposed=true;sink=e->{};for(Slot s:slots.values())if(!s.state.equals("SHOWING"))clear(s);preRoll.dispose();provider.dispose();/* keep ledger alive for legitimate late SDK receipts */}
}
