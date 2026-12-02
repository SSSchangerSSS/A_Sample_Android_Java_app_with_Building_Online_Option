package com.example.test.market;
import androidx.appcompat.app.AppCompatActivity;
import java.util.Map;
import java.util.function.Consumer;
import org.json.JSONObject;
final class StoreBilling implements BillingProvider {
    StoreBilling(AppCompatActivity a,String key){}
    public void connect(Consumer<JSONObject> done){done.accept(MarketJson.fail("DISABLED"));}
    public void query(Map<String,String> p,Consumer<JSONObject> done){done.accept(MarketJson.fail("DISABLED"));}
    public void purchase(String sku,String kind,String payload,Consumer<JSONObject> done){done.accept(MarketJson.fail("DISABLED"));}
    public void consume(String token,Consumer<JSONObject> done){done.accept(MarketJson.fail("DISABLED"));}
    public void dispose(){}
}
