package com.example.test.ads;
import android.app.Activity;
import android.widget.FrameLayout;
final class AdProvider implements Provider {
    AdProvider(Activity activity) { }
    public void init(Runnable ready) { }
    public void consent(boolean value) { }
    public void load(String f,String z,Load cb) { cb.fail("DISABLED"); }
    public void show(String f,String id,FrameLayout h,Show cb) { cb.fail("DISABLED"); }
    public void destroy(String f,String id) { }
    public void dispose() { }
}
