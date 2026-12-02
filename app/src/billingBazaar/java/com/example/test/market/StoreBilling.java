package com.example.test.market;
import androidx.appcompat.app.AppCompatActivity;
import ir.cafebazaar.poolakey.Payment;
import ir.cafebazaar.poolakey.Connection;
import ir.cafebazaar.poolakey.config.PaymentConfiguration;
import ir.cafebazaar.poolakey.config.SecurityCheck;
import ir.cafebazaar.poolakey.request.PurchaseRequest;
import ir.cafebazaar.poolakey.entity.PurchaseInfo;
import ir.cafebazaar.poolakey.entity.PurchaseState;
import kotlin.Unit;
import org.json.*;
import java.util.*;
import java.util.function.Consumer;
import static com.example.test.market.MarketJson.*;
final class StoreBilling implements BillingProvider {
    final AppCompatActivity a; final Payment payment; Connection connection; boolean ready;
    StoreBilling(AppCompatActivity a,String key){this.a=a;payment=new Payment(a,new PaymentConfiguration(new SecurityCheck.Enable(key)));}
    public void connect(Consumer<JSONObject> done){
        if(ready){done.accept(ok());return;} if(connection!=null)connection.disconnect();
        connection=payment.connect(c->{c.connectionSucceed(()->{ready=true;done.accept(ok());return Unit.INSTANCE;});c.connectionFailed(e->{ready=false;done.accept(fail("CONNECTION_FAILED"));return Unit.INSTANCE;});c.disconnected(()->{ready=false;done.accept(fail("DISCONNECTED"));return Unit.INSTANCE;});return Unit.INSTANCE;});
    }
    JSONObject verified(PurchaseInfo p){if(p.getPurchaseState()!=PurchaseState.PURCHASED||!a.getPackageName().equals(p.getPackageName()))return null;return receipt(p.getProductId(),p.getPurchaseToken(),p.getPayload(),p.getOrderId(),p.getOriginalJson(),p.getDataSignature());}
    public void query(Map<String,String> products,Consumer<JSONObject> done){
        if(!ready){done.accept(fail("NOT_READY"));return;}
        JSONArray receipts=new JSONArray(), details=new JSONArray(); List<String> inapp=new ArrayList<>(),subs=new ArrayList<>();products.forEach((sku,kind)->{if(kind.equals("subscription"))subs.add(sku);else inapp.add(sku);});
        Runnable querySubs=()->{if(subs.isEmpty()){done.accept(ok("purchases",receipts,"products",details));return;}payment.getSubscribedProducts(c->{c.querySucceed(items->{for(PurchaseInfo p:items){JSONObject r=verified(p);if(r!=null)receipts.put(r);}payment.getSubscriptionSkuDetails(subs,d->{d.getSkuDetailsSucceed(list->{for(var x:list)details.put(json("sku",x.getSku(),"title",x.getTitle(),"price",x.getPrice(),"description",x.getDescription()));done.accept(ok("purchases",receipts,"products",details));return Unit.INSTANCE;});d.getSkuDetailsFailed(e->{done.accept(fail("QUERY_FAILED"));return Unit.INSTANCE;});return Unit.INSTANCE;});return Unit.INSTANCE;});c.queryFailed(e->{done.accept(fail("QUERY_FAILED"));return Unit.INSTANCE;});return Unit.INSTANCE;});};
        if(inapp.isEmpty()){querySubs.run();return;} payment.getPurchasedProducts(c->{c.querySucceed(items->{for(PurchaseInfo p:items){JSONObject r=verified(p);if(r!=null)receipts.put(r);}payment.getInAppSkuDetails(inapp,d->{d.getSkuDetailsSucceed(list->{for(var x:list)details.put(json("sku",x.getSku(),"title",x.getTitle(),"price",x.getPrice(),"description",x.getDescription()));querySubs.run();return Unit.INSTANCE;});d.getSkuDetailsFailed(e->{done.accept(fail("QUERY_FAILED"));return Unit.INSTANCE;});return Unit.INSTANCE;});return Unit.INSTANCE;});c.queryFailed(e->{done.accept(fail("QUERY_FAILED"));return Unit.INSTANCE;});return Unit.INSTANCE;});
    }
    public void purchase(String sku,String kind,String payload,Consumer<JSONObject> done){if(!ready){done.accept(fail("NOT_READY"));return;}PurchaseRequest req=new PurchaseRequest(sku,payload,null);
        kotlin.jvm.functions.Function1<ir.cafebazaar.poolakey.callback.PurchaseCallback,Unit> cb=c->{c.purchaseFlowBegan(()->Unit.INSTANCE);c.failedToBeginFlow(e->{done.accept(fail("PURCHASE_FAILED"));return Unit.INSTANCE;});c.purchaseSucceed(p->{JSONObject r=verified(p);done.accept(r==null||!sku.equals(p.getProductId())||!payload.equals(p.getPayload())?fail("VERIFICATION_FAILED"):ok("purchase",r));return Unit.INSTANCE;});c.purchaseCanceled(()->{done.accept(fail("CANCELLED"));return Unit.INSTANCE;});c.purchaseFailed(e->{done.accept(fail("PURCHASE_FAILED"));return Unit.INSTANCE;});return Unit.INSTANCE;};
        if(kind.equals("subscription"))payment.subscribeProduct(a.getActivityResultRegistry(),req,cb);else payment.purchaseProduct(a.getActivityResultRegistry(),req,cb);
    }
    public void consume(String token,Consumer<JSONObject> done){if(!ready){done.accept(fail("NOT_READY"));return;}payment.consumeProduct(token,c->{c.consumeSucceed(()->{done.accept(ok());return Unit.INSTANCE;});c.consumeFailed(e->{done.accept(fail("CONSUME_FAILED"));return Unit.INSTANCE;});return Unit.INSTANCE;});}
    public void dispose(){ready=false;if(connection!=null)connection.disconnect();}
}
