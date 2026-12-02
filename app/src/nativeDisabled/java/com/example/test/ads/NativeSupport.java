package com.example.test.ads;
import android.app.Activity;
import android.widget.FrameLayout;
final class NativeSupport {
    NativeSupport(Activity activity){}
    void load(String zone,Provider.Load cb){cb.fail("UNSUPPORTED");}
    void show(String id,FrameLayout host,Provider.Show cb){cb.fail("UNSUPPORTED");}
    void destroy(String id){}
}
