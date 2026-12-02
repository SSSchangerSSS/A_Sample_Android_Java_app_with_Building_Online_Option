package com.example.test.ads;
import android.app.Activity;
final class PreRollSupport {
    interface Events { void event(String event); void finished(boolean ok); }
    PreRollSupport(Activity activity) {}
    void play(String zone,String url,Events events){events.finished(false);}
    void dispose(){}
}
