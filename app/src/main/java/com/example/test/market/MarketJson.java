package com.example.test.market;
import org.json.*;
final class MarketJson {
    static JSONObject json(Object... fields){JSONObject j=new JSONObject();try{for(int i=0;i<fields.length;i+=2)j.put((String)fields[i],fields[i+1]);}catch(JSONException e){throw new IllegalArgumentException(e);}return j;}
    static JSONObject ok(Object... fields){JSONObject j=json(fields);try{j.put("ok",true);}catch(JSONException e){throw new IllegalArgumentException(e);}return j;}
    static JSONObject fail(String code){return json("ok",false,"code",code);}
    static JSONObject receipt(String sku,String token,String payload,String order,String raw,String signature){return json("sku",sku,"token",token,"payload",payload,"orderId",order,"originalJson",raw,"signature",signature);}
}
