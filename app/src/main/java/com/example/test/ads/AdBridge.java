package com.example.test.ads;
import android.net.Uri;
import android.webkit.WebView;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import androidx.webkit.JavaScriptReplyProxy;
import java.util.Collections;
import org.json.JSONObject;

public final class AdBridge {
    private static final String ORIGIN="https://appassets.androidplatform.net";
    private final WebView web;private final AdManager manager;private JavaScriptReplyProxy channel;private long page;private boolean installed;
    public AdBridge(WebView web,AdManager manager){this.web=web;this.manager=manager;}
    public void install(){if(!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER))return;installed=true;
        WebViewCompat.addWebMessageListener(web,"NativeAds",Collections.singleton(ORIGIN),(view,message,origin,mainFrame,reply)->{
            if(!mainFrame||!allowed(origin))return;String raw=message.getData();if(raw==null||raw.length()>8192)return;
            try{JSONObject q=new JSONObject(raw);String id=q.optString("id");if(!id.matches("[a-zA-Z0-9_-]{1,96}"))return;
                long current=page;
                if(q.optInt("v")!=1||!(q.opt("action") instanceof String)){reply.postMessage(AdManager.json("v",1,"id",id,"event","error","terminal",true,"ok",false,"code","BAD_REQUEST").toString());return;}
                if("hello".equals(q.optString("action"))){channel=reply;manager.setSink(e->send(current,e));}
                if(channel==null){reply.postMessage(AdManager.json("v",1,"id",id,"event","error","terminal",true,"ok",false,"code","HANDSHAKE_REQUIRED").toString());return;}
                manager.handle(q,e->send(current,e));
            }catch(Exception ignored){}
        });
    }
    private boolean allowed(Uri u){return "https".equals(u.getScheme())&&"appassets.androidplatform.net".equals(u.getHost())&&(u.getPort()==-1||u.getPort()==443);}
    private void send(long generation,JSONObject e){if(installed&&page==generation&&channel!=null)try{channel.postMessage(e.toString());}catch(RuntimeException ignored){}}
    public void reset(){page++;channel=null;manager.pageReset();}
    public void dispose(){reset();if(installed)WebViewCompat.removeWebMessageListener(web,"NativeAds");installed=false;}
}
