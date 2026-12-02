package com.example.test.market;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.webkit.WebView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.webkit.*;
import com.example.test.ads.AdManager;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.function.Consumer;
import static com.example.test.market.MarketJson.*;
/** Origin-limited bridge; never accepts arbitrary URLs, packages, email recipients or purchase prices. */
public final class MarketBridge {
    private final AppCompatActivity a;private final WebView web;private final AdManager ads;private final Handler main=new Handler(Looper.getMainLooper());
    private JSONObject config=new JSONObject();private final Map<String,String> products=new LinkedHashMap<>(),known=new HashMap<>();private final Set<String> ids=new LinkedHashSet<>();private StoreBilling billing;private boolean enabled,installed,disposed,foreground,busy,blocked;private long page;private String target="standalone";
    public MarketBridge(AppCompatActivity a,WebView web,AdManager ads){this.a=a;this.web=web;this.ads=ads;try(InputStream in=a.getAssets().open("__bridge/config.json")){ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)b.write(buf,0,n);config=new JSONObject(b.toString("UTF-8")).getJSONObject("market");target=config.getString("target");enabled=config.getBoolean("billingEnabled");JSONObject p=config.getJSONObject("products");Iterator<String> it=p.keys();while(it.hasNext()){String k=it.next();products.put(k,p.getString(k));}if(enabled)billing=new StoreBilling(a,config.getString("publicKey"));}catch(Exception e){enabled=false;android.util.Log.e("MarketBridge","Invalid configuration",e);}}
    public void install(){if(!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER))return;installed=true;WebViewCompat.addWebMessageListener(web,"NativeMarket",Collections.singleton("https://appassets.androidplatform.net"),(view,msg,origin,mainFrame,reply)->{
        if(!mainFrame||!"https".equals(origin.getScheme())||!"appassets.androidplatform.net".equals(origin.getHost())||(origin.getPort()!=-1&&origin.getPort()!=443))return;String raw=msg.getData();if(raw==null||raw.length()>8192)return;
        try{JSONObject q=new JSONObject(raw);String id=q.optString("id");if(!id.matches("[A-Za-z0-9_-]{1,96}"))return;long g=page;Consumer<JSONObject> out=r->{if(!disposed&&g==page)try{r.put("id",id).put("v",1);reply.postMessage(r.toString());}catch(Exception ignored){}};
            if(q.optInt("v")!=1||!(q.opt("action") instanceof String)){out.accept(fail("BAD_REQUEST"));return;}if(!ids.add(id)){out.accept(fail("DUPLICATE_REQUEST"));return;}if(ids.size()>512)ids.remove(ids.iterator().next());handle(q,out);
        }catch(Exception ignored){}
    });}
    public void reset(){page++;ids.clear();} public void foreground(boolean f){foreground=f;}
    private void handle(JSONObject q,Consumer<JSONObject> out){String action=q.optString("action");if(action.equals("hello")){out.accept(ok("store",target,"billingEnabled",enabled,"products",new JSONObject(products),"emailConfigured",!config.optString("email").isEmpty(),"developerConfigured",!config.optString("developerId").isEmpty()||!config.optString("developerUrl").isEmpty(),"busy",busy||blocked));return;}
        if(!foreground){out.accept(fail("NOT_FOREGROUND"));return;}if(busy||blocked||ads.isPresentationBusy()){out.accept(fail("BUSY"));return;}
        switch(action){case "openApp":case "openDeveloper":case "rate":case "update":case "email":out.accept(open(action));return;}
        if(!enabled||billing==null){out.accept(fail("DISABLED"));return;}
        String sku=q.optString("sku"),token=q.optString("token"),kind=products.get(sku);if(action.equals("purchase")&&kind==null){out.accept(fail("UNKNOWN_PRODUCT"));return;}if(action.equals("consume")&&(!"consumable".equals(products.get(known.get(token)))||!q.optBoolean("delivered",false))){out.accept(fail("NOT_CONSUMABLE_OR_NOT_DELIVERED"));return;}
        if(!Arrays.asList("connect","query","purchase","consume").contains(action)){out.accept(fail("UNSUPPORTED"));return;}
        busy=true;ads.setExternalBusy(true);final boolean[] ended={false};Runnable timeout=()->{if(ended[0])return;ended[0]=true;busy=false;blocked=true;out.accept(fail("TIMEOUT_RESTART_REQUIRED"));};main.postDelayed(timeout,action.equals("purchase")?300000:45000);
        Consumer<JSONObject> finish=r->main.post(()->{if(disposed||ended[0])return;ended[0]=true;main.removeCallbacks(timeout);busy=false;ads.setExternalBusy(false);
            if(r.optBoolean("ok")){if(action.equals("query")){known.clear();JSONArray input=r.optJSONArray("purchases"),filtered=new JSONArray();if(input!=null)for(int i=0;i<input.length();i++){JSONObject item=input.optJSONObject(i);if(accept(item))filtered.put(item);}try{r.put("purchases",filtered);}catch(JSONException ignored){}}else if(action.equals("purchase")&&!accept(r.optJSONObject("purchase"))){out.accept(fail("VERIFICATION_FAILED"));return;}else if(action.equals("consume"))known.remove(token);}
            out.accept(r);});
        try{switch(action){case "connect":billing.connect(finish);break;case "query":billing.query(products,finish);break;case "purchase":billing.purchase(sku,kind,UUID.randomUUID().toString(),finish);break;case "consume":billing.consume(token,finish);break;}}catch(RuntimeException e){finish.accept(fail("SDK_ERROR"));}
    }
    private boolean accept(JSONObject r){if(r==null)return false;String sku=r.optString("sku"),token=r.optString("token");if(!products.containsKey(sku)||token.isEmpty()||token.length()>4096)return false;known.put(token,sku);try{r.put("type",products.get(sku)).put("store",target);}catch(JSONException ignored){}return true;}
    private boolean start(Intent i){try{a.startActivity(i);return true;}catch(ActivityNotFoundException|SecurityException e){return false;}}
    private JSONObject open(String action){if(action.equals("email")){String mail=config.optString("email");if(mail.isEmpty())return fail("NOT_CONFIGURED");Uri uri=Uri.parse("mailto:"+Uri.encode(mail,"@")+"?subject="+Uri.encode(config.optString("subject")));Intent intent=new Intent(Intent.ACTION_SENDTO,uri).setPackage("com.google.android.gm");if(start(intent))return ok("handler","gmail");if(config.optBoolean("gmailFallback")&&start(new Intent(Intent.ACTION_SENDTO,uri)))return ok("handler","email");return fail("NO_EMAIL_APP");}
        if(target.equals("standalone"))return fail("DISABLED");boolean bazaar=target.equals("bazaar");String pkg=bazaar?"com.farsitel.bazaar":"ir.mservices.market",scheme=bazaar?"bazaar":"myket",id=a.getPackageName(),webUrl=(bazaar?"https://cafebazaar.ir/app/":"https://myket.ir/app/")+Uri.encode(id),url=scheme+"://details?id="+Uri.encode(id);String intentAction=Intent.ACTION_VIEW;
        if(action.equals("rate")){if(bazaar)intentAction=Intent.ACTION_EDIT;else url="myket://comment?id="+Uri.encode(id);}
        if(action.equals("openDeveloper")){String dev=config.optString("developerId");webUrl=config.optString("developerUrl");if(dev.isEmpty()&&webUrl.isEmpty())return fail("NOT_CONFIGURED");if(bazaar){url=dev.isEmpty()?webUrl:"bazaar://collection?slug=by_author&aid="+Uri.encode(dev);}else{url=dev.isEmpty()?webUrl:"myket://developer?id="+Uri.encode(dev);if(webUrl.isEmpty())webUrl="https://myket.ir/developer/"+Uri.encode(dev);}}
        if(start(new Intent(intentAction,Uri.parse(url)).setPackage(pkg)))return ok("handler",target);if(config.optBoolean("webFallback")&&!webUrl.isEmpty()&&start(new Intent(Intent.ACTION_VIEW,Uri.parse(webUrl))))return ok("handler","browser");return fail("STORE_UNAVAILABLE");}
    public void dispose(){disposed=true;reset();if(installed)WebViewCompat.removeWebMessageListener(web,"NativeMarket");if(billing!=null)try{billing.dispose();}catch(RuntimeException ignored){}ads.setExternalBusy(false);}
}
