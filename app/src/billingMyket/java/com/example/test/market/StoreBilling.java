package com.example.test.market;
import androidx.appcompat.app.AppCompatActivity;
import ir.myket.billingclient.IabHelper;
import ir.myket.billingclient.util.Purchase;
import org.json.*;
import java.util.*;
import java.util.function.Consumer;
import static com.example.test.market.MarketJson.*;
final class StoreBilling implements BillingProvider {
    final AppCompatActivity a; final String key; IabHelper helper; boolean ready; final Map<String,Purchase> known=new HashMap<>();
    StoreBilling(AppCompatActivity a,String key){this.a=a;this.key=key;}
    public void connect(Consumer<JSONObject> done){if(ready){done.accept(ok());return;}if(helper!=null)helper.dispose();helper=new IabHelper(a,key);helper.startSetup(r->{ready=r.isSuccess();done.accept(ready?ok():fail("CONNECTION_FAILED"));});}
    JSONObject verified(Purchase p){if(p==null||p.getPurchaseState()!=0||!a.getPackageName().equals(p.getPackageName()))return null;known.put(p.getToken(),p);return receipt(p.getSku(),p.getToken(),p.getDeveloperPayload(),p.getOrderId(),p.getOriginalJson(),p.getSignature());}
    public void query(Map<String,String> products,Consumer<JSONObject> done){if(!ready){done.accept(fail("NOT_READY"));return;}helper.queryInventoryAsync(true,new ArrayList<>(products.keySet()),(r,inv)->{if(!r.isSuccess()||inv==null){done.accept(fail("QUERY_FAILED"));return;}known.clear();JSONArray receipts=new JSONArray(),details=new JSONArray();for(String sku:products.keySet()){JSONObject p=verified(inv.getPurchase(sku));if(p!=null)receipts.put(p);var x=inv.getSkuDetails(sku);if(x!=null)details.put(json("sku",sku,"price",x.getPrice(),"title",x.getTitle(),"description",x.getDescription()));}done.accept(ok("purchases",receipts,"products",details));});}
    public void purchase(String sku,String kind,String payload,Consumer<JSONObject> done){if(!ready){done.accept(fail("NOT_READY"));return;}IabHelper.OnIabPurchaseFinishedListener cb=(r,p)->{if(!r.isSuccess()||p==null){done.accept(fail("PURCHASE_FAILED_OR_CANCELLED"));return;}JSONObject verified=verified(p);done.accept(verified==null||!sku.equals(p.getSku())||!payload.equals(p.getDeveloperPayload())?fail("VERIFICATION_FAILED"):ok("purchase",verified));};if(kind.equals("subscription")){if(!helper.subscriptionsSupported()){done.accept(fail("UNSUPPORTED"));return;}helper.launchSubscriptionPurchaseFlow(a,sku,cb,payload);}else helper.launchPurchaseFlow(a,sku,cb,payload);}
    public void consume(String token,Consumer<JSONObject> done){if(!ready){done.accept(fail("NOT_READY"));return;}Purchase p=known.get(token);if(p==null){done.accept(fail("UNKNOWN_PURCHASE"));return;}helper.consumeAsync(p,(purchase,r)->{if(r.isSuccess())known.remove(token);done.accept(r.isSuccess()?ok():fail("CONSUME_FAILED"));});}
    public void dispose(){ready=false;known.clear();if(helper!=null){helper.dispose();helper=null;}}
}
