package com.example.test.ads;

import android.app.Activity;
import android.widget.FrameLayout;

interface Provider {
    interface Load { void success(String adId); void fail(String message); }
    interface Show { void impression(); void click(); void reward(); void close(String completion); void fail(String message); }
    void init(Runnable ready);
    void consent(boolean value);
    void load(String format, String zone, Load cb);
    void show(String format, String adId, FrameLayout host, Show cb);
    void destroy(String format, String adId);
    void dispose();
}
