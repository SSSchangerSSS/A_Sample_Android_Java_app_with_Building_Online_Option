package com.example.test.ads;

import android.content.Context;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import org.json.JSONArray;
import org.json.JSONObject;

/** Persistent receipt store. Only the SDK's reward callback inserts a receipt. */
final class RewardLedger extends SQLiteOpenHelper {
    RewardLedger(Context context) { super(context.getApplicationContext(),"ad-rewards.db",null,1); }
    @Override public void onCreate(SQLiteDatabase db) { db.execSQL("CREATE TABLE rewards(tx TEXT PRIMARY KEY, placement TEXT NOT NULL, context TEXT NOT NULL, kind TEXT NOT NULL, amount INTEGER NOT NULL, earned INTEGER NOT NULL, ack INTEGER NOT NULL DEFAULT 0, UNIQUE(placement,context))"); }
    @Override public void onUpgrade(SQLiteDatabase db,int a,int b) { throw new IllegalStateException("Unknown schema"); }
    boolean earned(String placement,String context) {
        try(Cursor c=getReadableDatabase().query("rewards",new String[]{"tx"},"placement=? AND context=?",new String[]{placement,context},null,null,null)) { return c.moveToFirst(); }
    }
    boolean insert(String tx,String placement,String context,String kind,int amount) {
        ContentValues v=new ContentValues(); v.put("tx",tx); v.put("placement",placement); v.put("context",context); v.put("kind",kind); v.put("amount",amount); v.put("earned",System.currentTimeMillis());
        return getWritableDatabase().insertWithOnConflict("rewards",null,v,SQLiteDatabase.CONFLICT_IGNORE)!=-1;
    }
    JSONArray pending() {
        JSONArray result=new JSONArray();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT tx,placement,context,kind,amount,earned FROM rewards WHERE ack=0 ORDER BY earned",null)) {
            while(c.moveToNext()) result.put(AdManager.json("rewardTransactionId",c.getString(0),"placement",c.getString(1),"gameContext",c.getString(2),"rewardKind",c.getString(3),"rewardAmount",c.getInt(4),"earnedAt",c.getLong(5)));
        } return result;
    }
    boolean ack(String tx) { ContentValues v=new ContentValues();v.put("ack",1);return getWritableDatabase().update("rewards",v,"tx=?",new String[]{tx})>0; }
}
