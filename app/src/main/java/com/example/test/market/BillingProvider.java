package com.example.test.market;
import java.util.Map;
import java.util.function.Consumer;
import org.json.JSONObject;
interface BillingProvider {
    void connect(Consumer<JSONObject> done);
    void query(Map<String,String> products, Consumer<JSONObject> done);
    void purchase(String sku,String kind,String payload,Consumer<JSONObject> done);
    void consume(String token, Consumer<JSONObject> done);
    void dispose();
}
