package com.example.test.ads;

import android.app.Activity;
import android.widget.FrameLayout;
import android.view.Gravity;
import android.view.ViewGroup;
import ir.tapsell.mediation.Tapsell;
import ir.tapsell.mediation.ad.AdStateListener;
import ir.tapsell.mediation.ad.request.RequestResultListener;
import ir.tapsell.mediation.ad.request.BannerSize;
import ir.tapsell.mediation.ad.show.AdShowCompletionState;
import ir.tapsell.mediation.ad.views.banner.BannerContainer;

final class AdProvider implements Provider {
    private final Activity activity;
    private final NativeSupport nativeSupport;
    AdProvider(Activity activity) { this.activity=activity;this.nativeSupport=new NativeSupport(activity); }
    public void init(Runnable ready) { Tapsell.setInitializationListener(() -> ready.run()); }
    public void consent(boolean value) { Tapsell.setUserConsent(activity,value); }
    public void load(String format,String zone,Load cb) {
        RequestResultListener listener=new RequestResultListener() {
            @Override public void onSuccess(String id) { cb.success(id); }
            @Override public void onFailure(String message) { cb.fail(message); }
        };
        switch(format) {
            case "rewarded": Tapsell.requestRewardedAd(zone,listener); break;
            case "interstitial": Tapsell.requestInterstitialAd(zone,listener); break;
            case "native": nativeSupport.load(zone,cb); break;
            case "banner": Tapsell.requestBannerAd(zone,BannerSize.BANNER_320_50,listener); break;
            default: cb.fail("UNSUPPORTED");
        }
    }
    public void show(String format,String id,FrameLayout host,Show cb) {
        switch(format) {
            case "rewarded": Tapsell.showRewardedAd(id,activity,new AdStateListener.Rewarded() {
                @Override public void onAdImpression(){cb.impression();}
                @Override public void onAdClicked(){cb.click();}
                @Override public void onRewarded(){cb.reward();}
                @Override public void onAdClosed(AdShowCompletionState s){cb.close(s.name());}
                @Override public void onAdFailed(String s){cb.fail(s);}
            }); break;
            case "interstitial": Tapsell.showInterstitialAd(id,activity,new AdStateListener.Interstitial() {
                @Override public void onAdImpression(){cb.impression();}
                @Override public void onAdClicked(){cb.click();}
                @Override public void onAdClosed(AdShowCompletionState s){cb.close(s.name());}
                @Override public void onAdFailed(String s){cb.fail(s);}
            }); break;
            case "native": nativeSupport.show(id,host,cb); break;
            case "banner":
                BannerContainer banner=new BannerContainer(activity);
                host.addView(banner,new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT,Gravity.CENTER));
                Tapsell.showBannerAd(id,banner,activity,new AdStateListener.Banner() {
                    @Override public void onAdImpression(){cb.impression();}
                    @Override public void onAdClicked(){cb.click();}
                    @Override public void onAdFailed(String s){cb.fail(s);}
                }); break;
            default: cb.fail("UNSUPPORTED");
        }
    }
    public void destroy(String format,String id) { if ("banner".equals(format) && id!=null) Tapsell.destroyBannerAd(id); else if ("native".equals(format)) nativeSupport.destroy(id); }
    public void dispose() { }
}
