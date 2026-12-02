# راهنمای جامع پیاده‌سازی Tapsell Mediation Bridge برای بازی HTML5 اندرویدی

**زبان اپلیکیشن: Java (نه Kotlin)** | **رابط بازی: HTML/CSS/JavaScript** | **تاریخ بررسی: ۲۹ نوامبر ۲۰۲۶**

این سند یک مشخصات فنی و دستورالعمل پیاده‌سازی برای توسعه‌دهنده یا عامل کدنویسی است. کدهای نمونه به زبان Java و JavaScript نوشته شده‌اند. هدف این است که بتوان همین Bridge را در چندین بازی استفاده کرد، بدون وابستگی منطق بازی به SDK تپسل. نمونه‌ها در این محیط روی دستگاه واقعی یا با AAR تپسل کامپایل نشده‌اند؛ قبل از انتشار باید آزمون‌های انتهای سند اجرا شوند.

## فهرست مطالب

۱. هدف و محدوده — ۲. معماری — ۳. ساختار پروژه — ۴. نصب و پیکربندی SDK — ۵. امنیت WebView — ۶. قرارداد Bridge — ۷. مدیریت state — ۸. Provider و همه فرمت‌های مستند — ۹. Reward ledger — ۱۰. API جاوااسکریپت — ۱۱. رضایت و حریم خصوصی — ۱۲. Mediation — ۱۳. Analytics — ۱۴. تست — ۱۵. دستور تحویل به عامل — ۱۶. منابع و محدودیت‌ها.

## ۱. هدف و محدوده

بازی از فایل‌های محلی APK در WebView اجرا می‌شود. تبلیغات از SDK بومی Android درخواست و نمایش داده می‌شوند. JavaScript فقط فرمان صادر می‌کند و رویداد نتیجه را دریافت می‌کند. دامنه وب عمومی برای اجرای این معماری لازم نیست. اینترنت برای دریافت تبلیغ ضروری است، نه برای خود بازی.

| قابلیت | وضعیت در Bridge |
|---|---|
| Rewarded video | ضروری؛ دریافت جایزه فقط از callback معتبر |
| Interstitial | ضروری؛ ادامه عادی بازی پس از پایان یا خطا |
| Banner | درخواست، نمایش، مخفی‌سازی و آزادسازی |
| Native image/video | نمایش در Android View با عناصر قابل طراحی |
| Native multiple | اختیاری؛ دریافت چند تبلیغ تا سقف ۵، پس از تأیید امضای API نسخه انتخابی |
| PreRoll | اختیاری؛ پیش از ویدئوی واقعی، با Media3 و IMA |
| VAST/Taproll | مسیر جداگانه نسخه ۱.۴ آزمایشی؛ نه پیش‌نیاز بازی |
| App Open | در توضیحات نمونه مخزن اشاره شده، اما API عمومی و پشتیبانی پایدار در مستندات پنج فرمت تأیید نشد؛ غیرفعال تا تأیید رسمی |
| Consent | ثبت تصمیم واقعی کاربر، انتقال به SDK، امکان تغییر |
| Initialization / readiness | دریافت وضعیت آماده‌سازی، بدون مسدود کردن بازی |
| Mediation adapters | افزودن شبکه‌های مجاز به Gradle و پنل؛ نه API عمومی دلخواه از JS |
| Analytics | ثبت چرخه رویدادهای واقعی، بدون شبیه‌سازی impression یا click |

### تصمیم نسخه

طبق [تاریخچه رسمی انتشار](https://developer.tapsell.ir/fa/docs/sdk/changelog/)، آخرین نسخه پایدار مشاهده‌شده `1.3.0` و آخرین نسخه آزمایشی `1.4.0-alpha05` است. مبنای سند ۱.۳ است؛ سایت پیش‌فرض مستندات ۱.۴ را نمایش می‌دهد، پس هر قابلیت جدید باید با نسخه واقعی dependency تطبیق داده شود. در ۱.۴-alpha03 اصلاح گزارش وضعیت بسته‌شدن rewarded و رفع مشکل مربوط به thread هنگام بسته‌شدن تبلیغ ثبت شده است. بنابراین تکیه بر `onRewarded()` مهم است، و تست واقعی روی ۱.۳ الزامی است. پشتیبانی 16KB در تاریخچه ۱.۴-alpha01 ذکر شده؛ اگر انتشار در Google Play هدف است، سازگاری تمامی فایل‌های native با 16KB و قوانین target SDK را مستقلاً بررسی کن. از alpha صرفاً به دلیل جدیدتر بودن استفاده نکن؛ در صورت شکست آزمون، انتشار را متوقف و با تپسل نسخه مناسب را تعیین کن.

## ۲. معماری

```mermaid
flowchart TD
  G[HTML5 game] --> J[ads.js: Promise and events]
  J --> W[Origin-scoped WebView message bridge]
  W --> M[Java AdManager: state machine]
  M --> T[Tapsell Mediation SDK]
  T --> C[Native callbacks]
  C --> L[Reward ledger and event dispatcher]
  L --> J
  M --> B[Banner and Native containers]
  M --> P[Optional Media3 video screen]
```

قوانین معماری:

- تمام عملیات SDK و Android View روی Main/UI thread اجرا شوند. Callbackها نیز پیش از تغییر state روی همان thread سریال شوند.
- بازی قبل از نمایش تمام‌صفحه، simulation، ورودی، صدا و timerهای حساس را متوقف کند. `WebView.pauseTimers()` راهکار توقف بازی نیست؛ روی همه WebViewهای process اثر دارد.
- `onAdClosed` فقط بسته‌شدن است؛ `onRewarded` اجازه جایزه است. این دو رویداد را جدا نگه دار.
- `adId` دریافتی از SDK، `zoneId`، `requestId` و `rewardTransactionId` چهار مفهوم متفاوت‌اند. شناسه SDK را به JS تحویل نده؛ Java آن را مدیریت کند.
- هیچ دو تبلیغ تمام‌صفحه‌ای نباید هم‌زمان نمایش داده شوند. هر شناسه تبلیغ تمام‌صفحه یک بار مصرف شود.
- جایگاه‌ها، مبلغ جایزه، نوع و محدودیت دفعات نمایش توسط Java یا سرور تعریف شوند، نه از طریق پارامتر آزاد JavaScript.
- SDK آماده نیست یا اینترنت قطع است؟ بازی ادامه یابد. خرید یا ادامه معمولی بازی نباید به دریافت تبلیغ وابسته باشد.

## ۳. ساختار پروژه

```text
app/
  build.gradle
  proguard-rules.pro
  src/main/
    AndroidManifest.xml
    java/com/example/htmlgame/
      MainActivity.java
      ads/
        AdBridge.java
        AdManager.java
        TapsellProvider.java
        AdPlacement.java
        RewardLedger.java
        NativeAdHost.java
        PreRollController.java
    res/layout/
      activity_main.xml
      native_ad.xml
    assets/game/
      index.html
      ads.js
      game.js
      style.css
```

اگر پروژه موجود است، موتور، package name، مسیر فایل‌ها، نسخه‌های AGP و Gradle فعلی را حفظ کن مگر تغییر ضروری باشد. ساختار بالا یک پیشنهاد است. همه کلاس‌های Android که خود پروژه می‌نویسد Java هستند؛ dependency داخلی SDK ممکن است Kotlin باشد و این مانعی ندارد.

## ۴. نصب و پیکربندی SDK

مرجع: [تنظیمات اولیه Android](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/quick-start/). در پنل [تپسل](https://app.tapsell.ir/) برنامه Android را با package name واقعی ثبت کن. برای `revive`, `double_coins`, `level_end`, `menu_banner`, `menu_native` و در صورت نیاز `video_preroll` جایگاه جدا بساز. هر جایگاه باید از نوع درست باشد.

حداقل‌های مستند فعلی: Android Studio 2023+، AGP 7.4.2+، minSdk 21+ و compileSdk 35+. برای نمونه این سند minSdk 23 و compileSdk 35 در نظر گرفته شده است؛ در انتشار واقعی، حداقل SDK آداپتورها و نسخه هدف موردنیاز مارکت را بررسی کن. JDK 17 با AGP 8.x مناسب است. برای پروژه تازه، قالب Empty Views Activity با Java و Gradle سازگار با Android Studio نصب‌شده ایجاد کن.

### ۴.۱. settings.gradle (Groovy)

در فایل موجود، مخزن را اضافه کن؛ کل فایل را کورکورانه جایگزین نکن.

```groovy
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url 'https://maven.tapsell.ir' }
    }
}
```

### ۴.۲. app/build.gradle (Groovy)

```groovy
plugins {
    id 'com.android.application'
}

def tapsellVersion = '1.3.0'
def testAppId = '76798342-99a7-4a5f-bf5a-60a088d5dcfb'
def prodAppId = providers.gradleProperty('TAPSELL_APP_ID').orElse('').get()

android {
    namespace 'com.example.htmlgame'
    compileSdk 35
    defaultConfig {
        applicationId 'com.example.htmlgame'
        minSdk 23
        targetSdk 35 // نمونه؛ نسخه هدف مارکت را هنگام انتشار بازبینی کن
        versionCode 1
        versionName '1.0'
    }
    buildFeatures { buildConfig true }
    compileOptions {
        sourceCompatibility JavaVersion.VERSION_17
        targetCompatibility JavaVersion.VERSION_17
    }
    buildTypes {
        debug {
            manifestPlaceholders['TapsellMediationAppKey'] = testAppId
            buildConfigField 'boolean', 'ADS_TEST_MODE', 'true'
        }
        release {
            manifestPlaceholders['TapsellMediationAppKey'] = prodAppId
            buildConfigField 'boolean', 'ADS_TEST_MODE', 'false'
            minifyEnabled true
            proguardFiles getDefaultProguardFile('proguard-android-optimize.txt'), 'proguard-rules.pro'
        }
    }
}

dependencies {
    implementation 'androidx.appcompat:appcompat:1.7.1'
    implementation 'androidx.webkit:webkit:1.12.1' // نسخه نمونه؛ با پروژه تطبیق داده شود
    implementation "ir.tapsell:tapsell:${tapsellVersion}"
    implementation "ir.tapsell.mediation.adapter:legacy:${tapsellVersion}"
    // فقط اگر PreRoll فعال است:
    // implementation "ir.tapsell.mediation.adapter:legacy-ima-extension:${tapsellVersion}"
}
```

شناسه تولید را در `~/.gradle/gradle.properties` یا secret محیط CI تنظیم کن. App ID عمومی برنامه لزوماً راز سرور نیست؛ توکن API گزارش‌گیری و کلیدهای خصوصی سرور را هرگز در APK قرار نده. CI باید release تولیدی با App ID خالی، شناسه تست یا zone placeholder را رد کند؛ برای آزمایش release با R8 یک variant داخلی جدا با کلید تست بساز. برای SDK تپسل قواعد consumer R8 موجودند؛ Bridge پیام‌رسان نیازی به annotation reflection ندارد. اگر از fallback مبتنی بر `@JavascriptInterface` استفاده شد، قواعد keep لازم را بررسی کن.

### ۴.۳. Manifest

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <!-- فقط اگر برای مخاطب، سیاست مارکت و شرایط حریم خصوصی مجاز است -->
    <uses-permission android:name="com.google.android.gms.permission.AD_ID" />
    <application android:theme="@style/Theme.AppCompat.DayNight.NoActionBar"
        android:usesCleartextTraffic="false">
        <activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

مجوز `uses-permission` باید فرزند `manifest` باشد. اگر پروژه manifest موجود دارد، آن را merge کن؛ Application و componentهای SDK را بی‌دلیل بازنویسی نکن. تنظیم orientation بازی را مطابق پروژه تعیین کن؛ Android در نمایش تبلیغ ممکن است جهت متفاوتی داشته باشد. وضعیت بازی باید محفوظ بماند.

SDK از ContentProvider برای آماده‌سازی خودکار استفاده می‌کند. در ۱.۳ فراخوانی اختیاری `Tapsell.initialize(Context)` یا `AUTO_INIT=false` را اضافه نکن؛ این مسیر کنترل دستی از ۱.۴-alpha03 مستند است. برای اطلاع از initialization از `Tapsell.setInitializationListener` استفاده کن؛ callback آماده‌شدن حداقل یک شبکه است، نه تضمین fill همه شبکه‌ها. اگر callback قبل از ثبت listener رخ دهد، رفتار بازپخش را با نسخه واقعی آزمایش کن؛ هرگز بازی را پشت spinner آماده‌سازی قفل نکن.

### ۴.۴. شناسه‌های تست رسمی

منبع: [تست تبلیغات](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/test/). ابتدا فقط Legacy را نصب کن تا عیب‌یابی ساده باشد.

| فرمت | Legacy test zone | All networks test zone |
|---|---|---|
| Rewarded | `63b92f04-3d0f-4805-84a4-abeccf4edc18` | `1d710cc7-5e96-46ac-a3e9-8463300333e6` |
| Interstitial | `0c4e2849-feea-4688-8280-0b0ae2ee0728` | `b3972749-f62a-475a-9ff2-cfc9e2a40f87` |
| Banner | `4bf4e11d-0967-41e6-91f6-a128d9462f2a` | `e3d5999c-5990-4e31-8ce9-642ce040a7f4` |
| Native | `b1b92bca-8a54-4b82-9f53-90ea2b1a912c` | `d217e3e6-0070-4120-925d-5d39d0298893` |
| PreRoll | `ca7355fa-2b59-436f-9f73-70b408d54b6a` | `6977a96f-e265-4895-b219-33bb6ba3df85` |

شناسه تست برنامه: `76798342-99a7-4a5f-bf5a-60a088d5dcfb`. اگر AdMob اضافه شد، شناسه تست آن `ca-app-pub-3940256099942544~3347511713` است. هیچ شناسه تست نباید به variant تولید نهایی وارد شود.

## ۵. امنیت و WebView

به‌جای `file:///android_asset/` از `WebViewAssetLoader` و origin ثابت `https://appassets.androidplatform.net` استفاده کن. این URL مجازی به فایل داخل APK نگاشت می‌شود؛ درخواست به هاست واقعی لازم نیست. راهکار پیشنهادی `WebViewCompat.addWebMessageListener` است چون origin را محدود می‌کند، برخلاف `addJavascriptInterface` که برای iframeها هم قابل دسترس است.

نمونه layout با فضای جداگانه برای بنر؛ در صورت نیاز Native host هم به همین شکل زیر WebView یا در صفحه منو اضافه می‌شود. تبلیغ نباید روی دکمه‌های بازی یا ناحیه لمس قرار گیرد.

```xml
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent" android:layout_height="match_parent"
    android:orientation="vertical">
    <WebView android:id="@+id/game_webview"
        android:layout_width="match_parent" android:layout_height="0dp"
        android:layout_weight="1" />
    <FrameLayout android:id="@+id/ad_host"
        android:layout_width="match_parent" android:layout_height="wrap_content"
        android:visibility="gone" />
</LinearLayout>
```

### نمونه MainActivity.java (اتصال اجزا)

```java
package com.example.htmlgame;

import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
import android.widget.FrameLayout;
import androidx.appcompat.app.AppCompatActivity;
import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import com.example.htmlgame.ads.AdBridge;
import com.example.htmlgame.ads.AdManager;

public class MainActivity extends AppCompatActivity {
    private static final String ORIGIN = "https://appassets.androidplatform.net";
    private static final String ENTRY = ORIGIN + "/assets/game/index.html";
    private WebView game;
    private AdBridge bridge;
    private AdManager ads;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        game = findViewById(R.id.game_webview);
        FrameLayout host = findViewById(R.id.ad_host);
        WebSettings s = game.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(false);
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG);

        WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
            .build();
        game.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(
                    WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if (isLocal(u)) {
                    WebResourceResponse r = loader.shouldInterceptRequest(u);
                    if (r != null) return r;
                }
                // بازی کاملاً آفلاین: مسدود کردن درخواست‌های شبکه WebView بازی.
                // SDK تبلیغ، WebView/Activity مستقل خود را دارد.
                return new WebResourceResponse("text/plain", "UTF-8", 403,
                    "Forbidden", java.util.Collections.emptyMap(),
                    new java.io.ByteArrayInputStream(new byte[0]));
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !isLocal(r.getUrl());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
                return !isLocal(Uri.parse(url));
            }
            @Override public void onPageStarted(WebView v, String url, android.graphics.Bitmap icon) {
                if (bridge != null) bridge.pageReset();
            }
        });
        ads = new AdManager(this, host);
        bridge = new AdBridge(game, ads);
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            bridge.install();
        } // اگر پشتیبانی نشد، ads.js بازی را در حالت بدون تبلیغ اجرا می‌کند.
        game.loadUrl(ENTRY);
    }
    private boolean isLocal(Uri u) {
        return "https".equals(u.getScheme()) && "appassets.androidplatform.net".equals(u.getHost())
            && (u.getPort() == -1 || u.getPort() == 443)
            && u.getEncodedUserInfo() == null
            && u.getPath() != null && u.getPath().startsWith("/assets/game/");
    }
    @Override protected void onResume() {
        super.onResume();
        if (game != null) game.onResume();
        if (ads != null) ads.setForeground(true);
    }
    @Override protected void onPause() {
        if (ads != null) ads.setForeground(false);
        if (game != null) game.onPause();
        super.onPause();
    }
    @Override protected void onDestroy() {
        if (ads != null) ads.destroy();
        if (bridge != null) bridge.dispose();
        if (game != null) {
            game.stopLoading();
            if (game.getParent() instanceof android.view.ViewGroup)
                ((android.view.ViewGroup) game.getParent()).removeView(game);
            game.destroy();
        }
        super.onDestroy();
    }
}
```

این کد اسکلت اتصال است و `AdManager`/`AdBridge` باید مطابق بخش‌های بعد ساخته شوند. برای بازی دارای API خارجی، شبکه را فقط برای URLهای HTTPS مورد اعتماد باز کن و CSP را به‌روز کن؛ اجازه navigation به سایت خارجی در WebView دارای Bridge نده. CSP پیشنهادی در HTML (بسته به engine تنظیم شود):

```html
<meta http-equiv="Content-Security-Policy"
 content="default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data: blob:; media-src 'self' blob:; connect-src 'self'; object-src 'none'; frame-src 'none'; base-uri 'none'">
```

اگر بازی inline style/script یا worker نیاز دارد، منابع را به فایل محلی منتقل یا CSP را دقیق تنظیم کن. از wildcard برای origin استفاده نکن. خطای SSL را bypass نکن. محتوای تبلیغ از SDK جداست و CSP بازی نباید آن را به DOM وارد کند. دانلود و اجرای کد JavaScript شخص ثالث در WebView بازی ممنوع باشد مگر بررسی امنیتی مستقل.

مراجع Android: [WebViewAssetLoader](https://developer.android.com/reference/androidx/webkit/WebViewAssetLoader)، [JavaScript bridge](https://developer.android.com/develop/ui/views/layout/webapps/native-api-access-jsbridge)، [WebViewCompat](https://developer.android.com/reference/androidx/webkit/WebViewCompat).

## ۶. قرارداد عمومی Bridge (نسخه ۱)

فرمت درخواست JS به Java:

```json
{"v":1,"id":"uuid-unique","action":"show","placement":"revive"}
```

فرمت پاسخ نهایی یا event از Java:

```json
{"v":1,"id":"uuid-unique","placement":"revive","event":"closed","terminal":true,"ok":true,"completion":"COMPLETED","rewarded":true,"rewardTransactionId":"native-generated-uuid"}
```

این پاسخ فقط نمونه قرارداد داخلی است؛ API رسمی Tapsell نیست. `rewarded` از `onRewarded` می‌آید، نه از `completion`. اگر رویداد جایزه بعد از بسته‌شدن رسید، یک event مستقل `reward_earned` با همان transaction ارسال می‌شود؛ نتیجه `closed` به‌تنهایی هیچ جایزه‌ای نمی‌دهد.

| action | ورودی | نتیجه |
|---|---|---|
| `hello` | بدون placement | capabilities، وضعیت init، foreground، fullScreenBusy |
| `load` | placement | `loaded` یا `load_failed` |
| `show` | placement | `closed`/`show_failed` برای تمام‌صفحه، `shown` برای درخواست اتصال بنر/همسان به UI (نه impression) |
| `status` | placement | وضعیت slot و آماده‌بودن |
| `hide` | banner/native | حذف از دید و آزادسازی SDK به‌عنوان پیش‌فرض |
| `destroy` | banner/native/preroll | پاکسازی و بی‌اعتبار کردن callbackهای قدیمی |
| `setConsent` | boolean | پس از تعامل واقعی کاربر و اعتبارسنجی، وضعیت ثبت‌شده |
| `getConsent` | — | unknown/granted/denied |
| `getPendingRewards` | — | تراکنش‌های جایزه تأییدشده و تأیید دریافت‌نشده |
| `ackReward` | transactionId | فقط پس از commit اتمیک جایزه در بازی |
| `loadNativeBatch` | placement,count 1..5 | اختیاری، مجموعه شناسه داخلی |
| `playPreRoll` | placement,contentKey | باز کردن صفحه ویدئوی مورد اعتماد؛ اختیاری |

رویدادهای عمومی: `initialized`, `loaded`, `load_failed`, `show_started`, `impression`, `clicked`, `reward_earned`, `closed`, `show_failed`, `hidden`, `destroyed`, `foreground`, `background`, `consent_changed`, `video_content_started`, `video_content_ended`. هیچ callback ساختگی برای impression/click ایجاد نکن؛ اگر SDK گزارش نداد، وضعیت unknown باقی بماند. `show_started` صرفاً بیانگر درخواست Native است و نمایش قطعی نیست.

کدهای خطای داخلی: `BAD_REQUEST`, `UNSUPPORTED`, `NOT_READY`, `NOT_FOREGROUND`, `BUSY`, `NO_AD_OR_LOAD_FAILED`, `SHOW_FAILED`, `TIMEOUT`, `CONSENT_REQUIRED`, `DISABLED`, `UNKNOWN_PLACEMENT`, `ALREADY_USED`, `COOLDOWN`, `INTERNAL`. متن خام خطای SDK را صرفاً به لاگ توسعه و diagnostics محدود کن. اگر SDK نوع خطا را به صورت ساخت‌یافته ارائه نکرد، از متن خطا نتیجه قطعی درباره no-fill نگیر.

### ۶.۱. اسکلت AdBridge.java

این لایه مستقل از SDK است. `AdManager.handle(JSONObject, Consumer<JSONObject>)` و `pageReset()` قرارداد داخلی هستند که توسعه‌دهنده طبق بخش ۷ پیاده می‌کند.

```java
package com.example.htmlgame.ads;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebView;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import androidx.webkit.JavaScriptReplyProxy;
import org.json.JSONObject;
import java.util.Collections;

public final class AdBridge {
    private static final String ORIGIN = "https://appassets.androidplatform.net";
    private final WebView web;
    private final AdManager manager;
    private final Handler main = new Handler(Looper.getMainLooper());
    private JavaScriptReplyProxy channel;
    private boolean disposed;
    private long generation;

    public AdBridge(WebView web, AdManager manager) {
        this.web = web; this.manager = manager;
    }
    public void install() {
        WebViewCompat.addWebMessageListener(web, "NativeAds",
            Collections.singleton(ORIGIN), (view, message, source, isMainFrame, reply) -> {
                if (!isMainFrame || !allowed(source)) return;
                String raw = message.getData();
                if (raw == null || raw.length() > 8192) return;
                long page = generation;
                main.post(() -> {
                    if (disposed || page != generation) return;
                    try {
                        JSONObject request = new JSONObject(raw);
                        if (request.optInt("v") != 1) return;
                        String id = request.optString("id", "");
                        if (!id.matches("[a-zA-Z0-9_-]{1,96}")) return;
                        // hello establishes the current trusted page's event channel.
                        if ("hello".equals(request.optString("action"))) {
                            channel = reply;
                            manager.setEventSink(event -> send(page, event));
                        }
                        if (channel == null) return;
                        manager.handle(request, event -> send(page, event));
                    } catch (Exception e) {
                        android.util.Log.w("AdBridge", "Invalid command", e);
                    }
                });
            });
    }
    private boolean allowed(Uri u) {
        return "https".equals(u.getScheme()) && "appassets.androidplatform.net".equals(u.getHost())
            && (u.getPort() == -1 || u.getPort() == 443);
    }
    private void send(long page, JSONObject event) {
        main.post(() -> {
            if (!disposed && generation == page && channel != null) {
                try { channel.postMessage(event.toString()); }
                catch (RuntimeException e) { android.util.Log.w("AdBridge", "Page detached", e); }
            }
        });
    }
    public void pageReset() {
        generation++;
        channel = null;
        manager.pageReset();
    }
    public void dispose() {
        disposed = true; generation++; channel = null;
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER))
            WebViewCompat.removeWebMessageListener(web, "NativeAds");
    }
}
```

در پیاده‌سازی نهایی، JSON ناقص با id معتبر باید خطای terminal ساخت‌یافته بگیرد، نه سکوت؛ محدودیت حجم و اعتبارسنجی نوع فیلدها نیز اعمال شود. callbackهای page قدیمی به page جدید تحویل داده نشوند، اما پاداش واقعی در ledger باقی بماند. برای `hello` تکراری، session جدید یا idempotent handshake تعریف کن. هیچ `evaluateJavascript` با string ورودی کاربر نساز. اگر پشتیبانی WebMessageListener وجود ندارد، حالت بدون تبلیغ امن است؛ fallback `@JavascriptInterface` فقط در WebView کاملاً بسته و بدون iframe/محتوای خارجی، پس از بررسی امنیتی، قابل افزودن است.

## ۷. طراحی AdManager.java و مدیریت state

برای جلوگیری از ساخت API خیالی، این بخش قرارداد اجرایی و الگوریتم کامل Manager را مشخص می‌کند؛ نمونه‌های SDK در بخش بعد جدا هستند. عامل پیاده‌سازی باید کلاس را به صورت Java واقعی بسازد و با SDK کامپایل کند، نه اینکه متن pseudocode را مستقیماً کپی کند.

### ۷.۱. Placement ثابت

```java
public enum Format { REWARDED, INTERSTITIAL, BANNER, NATIVE, PREROLL }
```

| نام منطقی | نوع | جایزه | سیاست |
|---|---|---|---|
| revive | REWARDED | یک احیا برای runId مشخص | opt-in، حداکثر یک احیا برای هر run (پیشنهادی) |
| double_coins | REWARDED | افزایش پاداش مرحله مشخص | opt-in، یک بار برای levelResultId |
| level_end | INTERSTITIAL | هیچ | فقط مرز مرحله؛ فاصله ۱۲۰ تا ۱۸۰ ثانیه به‌عنوان نقطه شروع قابل تنظیم |
| menu_banner | BANNER | هیچ | فقط منو و صفحات غیر گیم‌پلی |
| menu_native | NATIVE | هیچ | جایگاه مشخص و برچسب تبلیغ |
| video_preroll | PREROLL | هیچ | فقط قبل از محتوای ویدئویی واقعی |

Zone ID در native config بر اساس build variant نگاشت شود. جایزه احیا به `runId` محدود باشد؛ برای بازی دارای حساب کاربری و ارز قابل مبادله، سرور باید مرجع نهایی باشد. JS اجازه تعیین مقدار دلخواه جایزه را نداشته باشد. برای `runId` و نتیجه مرحله اعتبارسنجی دامنه بازی انجام شود.

### ۷.۲. State machine

```text
IDLE -> LOADING -> READY -> SHOWING -> CONSUMED -> IDLE
           |         |         |
           v         v         v
       LOAD_FAILED  EXPIRED  SHOW_FAILED -> IDLE
```

برای BANNER/NATIVE حالت `VISIBLE` و `DESTROYED` نیز لازم است. State هر slot شامل placement، SDK adId، loadGeneration، loadedAt (elapsedRealtime)، requestId، وضعیت و retry count باشد. برای هر نمایش تمام‌صفحه یک ShowSession جدا شامل UUID تراکنش، placement، id درخواست، adId مصرف‌شده، rewardGranted، closeSeen، terminalSent و زمان‌ها ایجاد کن. callbackهای هر session با session خودش تطبیق داده شوند؛ callback قدیمی نباید session جدید را ببندد. تراکنش برای reward در لحظه نمایش ایجاد شود، نه از id دلخواه JS.

### ۷.۳. الگوریتم مدیریت فرمان‌ها

```text
handle(request, reply):
  validate schema, version, id, action, placement, consent, limits
  reject unknown actions/placement; validate allowed action per format
  deduplicate in-flight requestId; do not start duplicate work
  HELLO: reply capabilities + state; publish pending rewards separately or via query
  LOAD: if READY and not expired -> cached result
        if LOADING -> join existing load (each waiting id gets one result)
        else mark LOADING, increment generation, start timeout, call provider
        onSuccess matching generation -> READY, cancel timeout, resolve callers
        onFailure matching generation -> IDLE, cancel timeout, resolve callers with failure
        late success -> discard; release banner/native/preroll resource if applicable
  SHOW: if not foreground or fullscreen busy -> terminal error
        if not READY -> NOT_READY; caller may preload or load explicitly
        consume the ready ID BEFORE calling SDK
        fullscreen -> reserve global lock and create show session
        issue SDK show call; catch synchronous exceptions -> terminal failure
        banner/native -> attach visible host; wait for real impression event if any
  REWARD CALLBACK: verify matching rewarded session, native transaction ID
        persist once; emit reward_earned only after successful durable commit
  CLOSE CALLBACK: release fullscreen lock once, emit closed once
        retain reward session for late legitimate callbacks; never infer reward
  SHOW FAILURE: release lock only if presentation actually failed/ended
        emit terminal failure; never synthesize reward
  HIDE/DESTROY: invalidate generation, release real SDK resource, remove native views
  ACK REWARD: record delivery only after game commits the reward atomically
```

`load` timeout پیشنهادی ۱۵–۳۰ ثانیه؛ retry بعد از خطا با backoff (مثلاً ۱۰، ۲۰، ۴۰، ۶۰ ثانیه + jitter)، فقط اگر جایگاه هنوز موردنیاز است و Activity فعال است. از حلقه سریع درخواست جلوگیری کن. TTL محلی cache مثلاً ۵ دقیقه به‌عنوان سیاست پروژه، نه TTL رسمی تپسل؛ پس از تأیید محدودیت واقعی SDK تنظیم شود. اگر timeout نمایش رخ داد، نباید Activity تبلیغ را به زور ببندی یا قفل نمایش را تا وقتی احتمال وجود تبلیغ هست آزاد کنی. هنگام برگشت focus و lifecycle، state را reconcile کن؛ اگر وضعیت مبهم باقی ماند، تبلیغات تمام‌صفحه را تا شروع session جدید برنامه غیرفعال کن و بازی را از حالت انتظار خارج کن. هیچ timeout یا onResume نباید جایزه بسازد.

### ۷.۴. چرخه عمر و بازیابی

- `setForeground(false)` ارسال نمایش جدید را متوقف کند، ولی تبلیغ جاری را destroy نکند. باز شدن Activity تبلیغ ممکن است Activity بازی را pause کند.
- `setForeground(true)` صرفاً حضور مجدد را ثبت کند؛ بسته‌شدن یا دریافت جایزه را از آن استنباط نکن.
- `pageReset()` نمایش جاری را به session قبلی مرتبط نگه دارد، پاسخ‌های قدیمی را از صفحه جدید جدا کند، پاداش را در ledger نگه دارد، و slotهای بصری وابسته به صفحه را آزاد کند.
- `destroy()` همه viewهای SDK، timeoutها و منابع Player را آزاد کند؛ callbackهای بدون UI را فقط به ledger مستقل application ارسال کن. Activity و WebView در singleton نگه داشته نشوند.
- چرخش صفحه، process death، رفتن به launcher و بازگشت از کلیک تبلیغ باید تست شوند. وضعیت بازی پیش از درخواست show ذخیره شود.

## ۸. پیاده‌سازی Provider با API واقعی تپسل

کدهای این فصل نمونه‌های Java برای اتصال به AdManager هستند. کلاس `TapsellProvider` باید یک لایه مستقل برای request/show/destroy باشد. در کدهای زیر callbackهای `sink` یا `loaded` مربوط به پروژه‌اند و باید طبق قرارداد Manager پیاده‌سازی شوند؛ API SDK نیستند.

Importهای مشترک:

```java
import android.app.Activity;
import ir.tapsell.mediation.Tapsell;
import ir.tapsell.mediation.ad.AdStateListener;
import ir.tapsell.mediation.ad.request.RequestResultListener;
import ir.tapsell.mediation.ad.show.AdShowCompletionState;
import ir.tapsell.mediation.ad.request.BannerSize;
import ir.tapsell.mediation.ad.views.banner.BannerContainer;
import ir.tapsell.mediation.ad.views.ntv.NativeAdViewContainer;
```

### ۸.۱. نمونه Java برای عملیات تمام‌صفحه (کلاس کامل لایه Provider)

```java
package com.example.htmlgame.ads;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import ir.tapsell.mediation.Tapsell;
import ir.tapsell.mediation.ad.AdStateListener;
import ir.tapsell.mediation.ad.request.RequestResultListener;
import ir.tapsell.mediation.ad.show.AdShowCompletionState;

public final class TapsellProvider {
    public interface LoadCallback {
        void loaded(String sdkAdId);
        void failed(String message);
    }
    public interface ShowCallback {
        void impression();
        void clicked();
        void rewarded();
        void closed(String completion);
        void failed(String message);
    }
    private final Handler main = new Handler(Looper.getMainLooper());
    private void dispatch(Runnable r) { main.post(r); }

    public void loadFullscreen(String zoneId, boolean rewarded, LoadCallback cb) {
        dispatch(() -> {
            RequestResultListener listener = new RequestResultListener() {
                @Override public void onSuccess(String adId) {
                    dispatch(() -> cb.loaded(adId));
                }
                @Override public void onFailure(String message) {
                    dispatch(() -> cb.failed(message));
                }
            };
            try {
                if (rewarded) Tapsell.requestRewardedAd(zoneId, listener);
                else Tapsell.requestInterstitialAd(zoneId, listener);
            } catch (RuntimeException ex) {
                cb.failed("SDK_REQUEST_EXCEPTION");
            }
        });
    }
    public void showFullscreen(Activity activity, String adId, boolean rewarded,
                               ShowCallback cb) {
        dispatch(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) {
                cb.failed("ACTIVITY_NOT_AVAILABLE"); return;
            }
            try {
                if (rewarded) {
                    Tapsell.showRewardedAd(adId, activity, new AdStateListener.Rewarded() {
                        @Override public void onAdImpression() { dispatch(cb::impression); }
                        @Override public void onAdClicked() { dispatch(cb::clicked); }
                        @Override public void onRewarded() { dispatch(cb::rewarded); }
                        @Override public void onAdClosed(AdShowCompletionState state) {
                            dispatch(() -> cb.closed(state.name()));
                        }
                        @Override public void onAdFailed(String message) {
                            dispatch(() -> cb.failed(message));
                        }
                    });
                } else {
                    Tapsell.showInterstitialAd(adId, activity, new AdStateListener.Interstitial() {
                        @Override public void onAdImpression() { dispatch(cb::impression); }
                        @Override public void onAdClicked() { dispatch(cb::clicked); }
                        @Override public void onAdClosed(AdShowCompletionState state) {
                            dispatch(() -> cb.closed(state.name()));
                        }
                        @Override public void onAdFailed(String message) {
                            dispatch(() -> cb.failed(message));
                        }
                    });
                }
            } catch (RuntimeException ex) {
                cb.failed("SDK_SHOW_EXCEPTION");
            }
        });
    }
}
```

منابع: [Rewarded](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/ad-formats/rewarded/)، [Interstitial](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/ad-formats/interstitial/)، [نمونه Java رسمی](https://github.com/tapsellorg/TapsellMediation-AndroidSample/blob/master/sample-java/src/main/java/ir/tapsell/sample/RewardedVideoActivity.java). برای آداپتور AppLovin overload دریافت `Activity` هنگام request لازم است. قبل از فعال‌سازی شبکه دیگر، overload متناظر را در SDK منتخب تأیید کن. `onAdImpression` و `onAdClicked` تنها برای analytics هستند؛ جایزه ایجاد نمی‌کنند.

### ۸.۲. Banner

در SDK، `BannerContainer` یک Android View است؛ HTML مستقیماً آن را رسم نمی‌کند. برای ظاهر هماهنگ با بازی، فضای نمایش در layout اصلی رزرو شود. برای جایگاه 320x50، اندازه از dp به px تبدیل شود و `wrap_content` یا اندازه مناسب خود SDK در نظر گرفته شود؛ بنر بزرگ‌تر از viewport را crop نکن. روی تبلت یا landscape اندازه مناسب تعیین شود.

```java
// On main thread. Create once per visible ad slot.
BannerContainer banner = new BannerContainer(activity);
android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(
    android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
    android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
    android.view.Gravity.CENTER);
host.addView(banner, lp);
Tapsell.requestBannerAd(zoneId, BannerSize.BANNER_320_50, new RequestResultListener() {
    @Override public void onSuccess(String adId) {
        // Manager stores adId; do not auto-show if page changed.
        loaded.loaded(adId);
    }
    @Override public void onFailure(String message) { loaded.failed(message); }
});
```

پس از درخواست معتبر show از JS:

```java
host.setVisibility(android.view.View.VISIBLE);
Tapsell.showBannerAd(adId, banner, activity, new AdStateListener.Banner() {
    @Override public void onAdImpression() { sink.impression(); }
    @Override public void onAdClicked() { sink.clicked(); }
    @Override public void onAdFailed(String message) { sink.failed(message); }
});
```

هنگام خروج از منو یا destroy، فقط یک بار `Tapsell.destroyBannerAd(adId)` را برای id معتبر فراخوانی کن، سپس View را حذف و host را GONE کن. اگر یک host مشترک با Native دارد، فقط view متعلق به همین slot حذف شود. همه callbackها را در Main thread dispatch کن. در صورت load دیرهنگام بعد از hide/destroy، همان adId را آزاد کن. به‌روزرسانی بنر را SDK یا تنظیم شبکه مدیریت کند؛ JavaScript با timer سریع آن را reload نکند.

اندازه‌های مستند: `BANNER_320_50`, `BANNER_320_90`, `BANNER_320_100`, `BANNER_250_250`, `BANNER_300_250`, `BANNER_468_60`, `BANNER_728_90`, `BANNER_160_600`, `BANNER_ADAPTIVE`. وجود هر enum و پشتیبانی آداپتور را در نسخه انتخابی بررسی کن. AppLovin و Unity Ads در request Banner به Activity نیاز دارند.

مرجع: [Banner](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/ad-formats/banner/).

### ۸.۳. Native image/video

تبلیغ همسان به‌صورت بومی رندر می‌شود، نه تصویر استخراج‌شده و click جعلی در Canvas. تمام بخش‌های تبلیغ داخل `NativeAdViewContainer` قرار گیرند. مثال `res/layout/native_ad.xml`:

```xml
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent" android:layout_height="wrap_content"
    android:orientation="vertical" android:padding="12dp">
    <TextView android:id="@+id/ad_label" android:layout_width="wrap_content"
        android:layout_height="wrap_content" android:text="تبلیغ" />
    <ImageView android:id="@+id/ad_logo" android:layout_width="48dp"
        android:layout_height="48dp" />
    <TextView android:id="@+id/ad_title" android:layout_width="match_parent"
        android:layout_height="wrap_content" />
    <TextView android:id="@+id/ad_description" android:layout_width="match_parent"
        android:layout_height="wrap_content" />
    <FrameLayout android:id="@+id/ad_media" android:layout_width="match_parent"
        android:layout_height="160dp" />
    <Button android:id="@+id/ad_cta" android:layout_width="wrap_content"
        android:layout_height="wrap_content" />
</LinearLayout>
```

در Java، container را ایجاد و layout را داخل آن inflate کن. علاوه بر برچسب ثابت و واضح تبلیغ در صورت نیاز، view مربوط به sponsored و دیگر عناصر را طبق SDK register کن. سازنده و namespace دقیق `NativeAdView` را از IDE/AAR نسخه پین‌شده تأیید کن؛ نمونه Java لینک‌شده در صفحه Native هنگام بررسی 404 بود و یکی از نمونه‌های Kotlin مستندات با امضای builder ناسازگاری دارد. امضای مستند اصلی به صورت `showNativeAd(adId, NativeAdView, Activity, listener)` است. این snippet بر اساس همان امضا است:

```java
NativeAdViewContainer container = new NativeAdViewContainer(activity);
activity.getLayoutInflater().inflate(R.layout.native_ad, container, true);
host.addView(container);
// Import NativeAdView from the actual SDK resolved by Gradle.
NativeAdView nativeView = new NativeAdView.Builder(container)
    .withLogo(container.findViewById(R.id.ad_logo))
    .withTitle(container.findViewById(R.id.ad_title))
    .withSponsored(container.findViewById(R.id.ad_label))
    .withDescription(container.findViewById(R.id.ad_description))
    .withCtaButton(container.findViewById(R.id.ad_cta))
    .withMedia(container.findViewById(R.id.ad_media))
    .build();
Tapsell.requestNativeAd(zoneId, new RequestResultListener() {
    @Override public void onSuccess(String adId) { loaded.loaded(adId); }
    @Override public void onFailure(String message) { loaded.failed(message); }
});
// After the manager validates the loaded adId and requested show:
Tapsell.showNativeAd(adId, nativeView, activity, new AdStateListener.Native() {
    @Override public void onAdImpression() { sink.impression(); }
    @Override public void onAdClicked() { sink.clicked(); }
    @Override public void onAdFailed(String message) { sink.failed(message); }
});
```

پاکسازی: `Tapsell.destroyNativeAd(adId)`، سپس حذف view و reference. برای multi-native، مستندات از `requestMultipleNativeAds` نام می‌برد ولی signature را به صورت overload `requestNativeAd(zoneId, maximumCount, activity, listener)` ارائه می‌کند. نام واقعی Java را با AAR بررسی کن؛ حداکثر ۵ و callback جداگانه برای هر تبلیغ. هر adId فقط یک بار به یک container متصل شود و موارد نمایش‌نداده نیز آزاد شوند. تا زمان تأیید، capability چندتایی `false` اعلام شود.

مرجع: [Native](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/ad-formats/native/) و [نمونه RecyclerView](https://github.com/tapsellorg/MediationSample-NativeAd-RecyclerView).

### ۸.۴. PreRoll (پیش از محتوای ویدئویی واقعی)

برای بازی‌ای که صرفاً Canvas دارد، PreRoll ضروری نیست و جایگزین Rewarded نیست. اگر بازی صفحه ویدئویی واقعی دارد، یک View/Activity اندروید اختصاصی با `androidx.media3.ui.PlayerView` و container ایجاد کن. برای ۱.۳ مسیر IMA را انتخاب کن. وابستگی `ir.tapsell.mediation.adapter:legacy-ima-extension:1.3.0` را اضافه کن؛ وابستگی‌های Media3 را مطابق نسخه transitive آداپتور هماهنگ کن، نه نسخه تصادفی.

```java
// contentUrl is chosen from a Java-side allowlist, not arbitrary JS input.
Tapsell.requestPreRollAd(zoneId, videoContainer, companionContainer,
    playerView, contentUrl, new RequestResultListener() {
        @Override public void onSuccess(String adId) { loaded.loaded(adId); }
        @Override public void onFailure(String message) { loaded.failed(message); }
    });
// After valid show request:
Tapsell.showPreRollAd(adId, new AdStateListener.PreRoll() {
    @Override public void onAdImpression() { sink.impression(); }
    @Override public void onAdClicked() { sink.clicked(); }
    @Override public void onAdClosed(AdShowCompletionState state) { sink.closed(state.name()); }
    @Override public void onVastAvailable(String value) { /* internal diagnostic; no raw URL to JS */ }
    @Override public void onAdFailed(String message) { sink.failed(message); }
});
```

پارامتر `companionContainer` اختیاری است. متد `Tapsell.destroyPreRollAd(adId)` و آزادسازی Player هنگام خروج ضروری است. `onAdClosed` در این فرمت پایان تبلیغ است، نه لزوماً پایان ویدئوی اصلی؛ Player.Listener جداگانه برای `video_content_started/ended` داشته باش. در no-fill، محتوای اصلی بدون آگهی پخش شود. جایزه نده. اگر برنامه محتوا ندارد، command `playPreRoll` پاسخ `UNSUPPORTED` بدهد.

در نسخه‌های آزمایشی ۱.۴-alpha02+ مسیر Taproll نیز مستند است: `requestPreRollAd(zoneId,listener)`، سپس `getPreRollVastUrl(adId, PreRollAdListener)` و استفاده از `TaprollAdLoader` با Media3 AdsConfiguration. API این مسیر در alpha03 تغییر داشته؛ برای آن build و تست مستقل لازم است. `getPreRollVastUrl` را به API عمومی JS برای پخش تبلیغ در DOM تبدیل نکن. Tracking و lifecycle Player باید حفظ شود.

مراجع: [PreRoll](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/ad-formats/preroll/)، [نمونه Java](https://github.com/tapsellorg/TapsellMediation-AndroidSample/blob/master/sample-java/src/main/java/ir/tapsell/sample/PreRollActivity.java).

### ۸.۵. App Open و فرمت‌های نامستند

در منوی رسمی Android، پنج خانواده بالا مستندند. از مشاهده نام App Open در یک توضیح repository نمی‌توان امضای Java، zone یا شرایط پشتیبانی آن را نتیجه گرفت. تا دریافت مستندات معتبر نسخه، `appOpen:false` در capabilities و پاسخ `UNSUPPORTED` استفاده شود. Interstitial خودکار در هر onResume را معادل App Open معرفی نکن. تبلیغ هنگام بازگشت از تبلیغ قبلی نباید بلافاصله تبلیغ دیگری ایجاد کند.

## ۹. Reward ledger؛ اصل اعطای دقیقاً یک جایزه

فقط `onRewarded()` مجاز به ثبت پاداش است. اگر `onAdClosed(COMPLETED)` رسید ولی reward callback نرسید، بازی نباید پاداش را حدس بزند. اگر `onRewarded` قبل از close رسید، می‌توان پاداش را همان لحظه ثبت کرد و تا بسته‌شدن تبلیغ UI را تغییر نداد. اگر بعد از close رسید، بازی باید event دیرهنگام را دریافت کند. نتیجه `SKIPPED` یا `UNKNOWN` بدون reward callback هیچ پاداشی ندارد. اگر callbackهای SDK در یک session متناقض بودند، ثبت diagnostic و بررسی با تپسل لازم است؛ فقط entitlement رسمی را بپذیر، نه حدس از close.

جدول SQLite/Room (در Java):

```sql
CREATE TABLE reward_ledger (
  tx_id TEXT PRIMARY KEY,
  placement TEXT NOT NULL,
  game_context TEXT NOT NULL,
  reward_kind TEXT NOT NULL,
  reward_amount INTEGER NOT NULL,
  earned_at INTEGER NOT NULL,
  acknowledged INTEGER NOT NULL DEFAULT 0
);
```

برای قانون یک‌بار احیا، unique constraint جدا روی `(placement, game_context)` لازم است. برای double_coins نیز context باید شناسه نتیجه مرحله باشد. برای سایر جایزه‌های قابل تکرار، فقط tx_id یکتا کافی است. callback تکراری با `INSERT OR IGNORE` در transaction مدیریت شود؛ نتیجه ثبت موفق قبل از event ارسال شود. DB روی worker thread تک‌نخی اجرا شود و نتیجه روی Main thread به Bridge برسد. نگه‌داری session مستقل از Activity برای callback معتبر دیرهنگام ضروری است. اگر process قبل از receipt رسمی کشته شد، entitlement را نمی‌توان از حدس بازیابی کرد؛ در صورت پشتیبانی رسمی از SSV و بازی آنلاین، از تأیید سرور استفاده کن. وجود SSV تپسل برای این نسخه در این بررسی تأیید نشد؛ قبل از طراحی ارز واقعی با پشتیبانی استعلام شود.

JS باید اعطای جایزه و ثبت txId مصرف‌شده را در **یک transaction** ذخیره کند (IndexedDB یا backend). بعد از commit به Java `ackReward` بفرستد. در reload، `getPendingRewards` را اجرا کند و فقط تراکنش مصرف‌نشده را اعمال کند. `localStorage` ساده بدون commit اتمیک برای اقتصاد حساس کافی نیست. امنیت در برابر کاربر دارای root یا تغییر APK برای بازی آفلاین تضمین‌پذیر نیست.

## ۱۰. فایل ads.js — API پیشنهادی سمت بازی

این پیاده‌سازی مستقل از Phaser است و از پیام‌رسان origin-scoped استفاده می‌کند. Promise هر فرمان با event دارای `terminal:true` خاتمه می‌یابد. رویدادهای پاداش از مسیر مستقل به بازی می‌رسند، حتی اگر Promise قبلاً تمام شده باشد.

```javascript
(() => {
  'use strict';
  const pending = new Map();
  const listeners = new Set();
  const native = window.NativeAds;
  const supported = !!native && typeof native.postMessage === 'function';
  let counter = 0;
  const newId = () => globalThis.crypto?.randomUUID?.() || `${Date.now()}-${++counter}-${Math.random().toString(36).slice(2)}`;
  const fail = (code, extra = {}) => ({ok:false, terminal:true, code, ...extra});
  function notify(event) {
    for (const fn of listeners) {
      try { fn(event); } catch (e) { console.error(e); }
    }
  }
  if (supported) {
    native.onmessage = ({data}) => {
      let e;
      try { e = JSON.parse(data); } catch { return; }
      if (e.v !== 1 || typeof e.event !== 'string') return;
      notify(e);
      if (e.terminal === true && pending.has(e.id)) {
        const entry = pending.get(e.id);
        pending.delete(e.id);
        clearTimeout(entry.timer);
        entry.resolve(e);
      }
    };
  }
  function call(action, payload = {}, timeout = 30000) {
    if (!supported) return Promise.resolve(fail('UNSUPPORTED'));
    const id = newId();
    return new Promise(resolve => {
      const timer = setTimeout(() => {
        pending.delete(id);
        resolve(fail('TIMEOUT', {id, action}));
      }, timeout);
      pending.set(id, {resolve, timer});
      try { native.postMessage(JSON.stringify({...payload, v:1, id, action})); }
      catch { clearTimeout(timer); pending.delete(id); resolve(fail('BRIDGE_ERROR')); }
    });
  }
  window.GameAds = Object.freeze({
    supported,
    hello: () => call('hello', {}, 5000),
    load: placement => call('load', {placement}),
    show: placement => call('show', {placement}, 180000),
    status: placement => call('status', {placement}, 5000),
    hide: placement => call('hide', {placement}, 5000),
    destroy: placement => call('destroy', {placement}, 5000),
    getConsent: () => call('getConsent', {}, 5000),
    setConsent: value => typeof value === 'boolean' ? call('setConsent', {value}) : Promise.resolve(fail('BAD_REQUEST')),
    getPendingRewards: () => call('getPendingRewards', {}, 5000),
    ackReward: transactionId => call('ackReward', {transactionId}, 5000),
    loadNativeBatch: (placement,count) => call('loadNativeBatch', {placement,count}),
    playPreRoll: (placement,contentKey) => call('playPreRoll', {placement,contentKey}, 300000),
    onEvent: fn => { listeners.add(fn); return () => listeners.delete(fn); }
  });
})();
```

JS timeout صرفاً انتظار Promise را پایان می‌دهد، نه نمایش واقعی Native. پس از timeout نمایش، تا وقتی `status` و lifecycle نشان نداده‌اند که قفل Native آزاد و بازی visible است، درخواست تمام‌صفحه دیگری نده. اگر خروجی بازی به browser عادی هم ارائه می‌شود، `supported=false` مسیر بدون تبلیغ را فراهم می‌کند. برای تست مرورگر mock جدا بساز که در release APK وجود نداشته باشد.

### ۱۰.۱. نحوه استفاده در بازی

در HTML، `ads.js` قبل از `game.js` بارگذاری شود. `GameController` و `GameStorage` در این مثال رابط‌های اختصاصی بازی هستند؛ باید با engine موجود تطبیق داده شوند.

```javascript
let adUiBusy = false;
let rewardQueue = Promise.resolve();

async function applyReward(tx) {
  // One atomic transaction: update game data and record the tx id.
  await GameStorage.applyRewardOnce(tx.rewardTransactionId, tx);
  await GameAds.ackReward(tx.rewardTransactionId);
}

function enqueueReward(tx) {
  rewardQueue = rewardQueue.then(() => applyReward(tx)).catch(console.error);
  return rewardQueue;
}

GameAds.onEvent(e => {
  if (e.event === 'reward_earned') enqueueReward(e);
  if (e.event === 'loaded' && e.placement === 'revive') {
    GameController.setReviveAdAvailable(true);
  }
});

async function startAds() {
  const hello = await GameAds.hello();
  if (!hello.ok) return;
  const pending = await GameAds.getPendingRewards();
  if (pending.ok) for (const tx of pending.rewards || []) await enqueueReward(tx);
  // Only load once consent/config policy is satisfied.
  GameAds.load('revive');
  GameAds.load('level_end');
}

async function onReviveAdButton() {
  if (adUiBusy) return;
  adUiBusy = true;
  // Set native-validated reward context using the agreed game-specific mechanism.
  GameController.pauseForAd();
  try {
    const state = await GameAds.status('revive');
    if (state.state !== 'READY') {
      GameController.showAdUnavailable();
      GameAds.load('revive');
      return;
    }
    const result = await GameAds.show('revive');
    if (!result.ok && result.code !== 'TIMEOUT') GameController.showAdUnavailable();
    // Do not grant reward here. reward_earned / pending ledger is authoritative.
    // In a late reward case the game can offer a pending revive in the same run.
  } finally {
    adUiBusy = false;
    GameController.clearAdPauseWhenVisible();
    // Remain on Game Over until a valid revive transaction is applied.
  }
}

async function onLevelFinished() {
  if (adUiBusy) return;
  adUiBusy = true;
  GameController.pauseForAd();
  try {
    const state = await GameAds.status('level_end');
    if (state.state === 'READY') await GameAds.show('level_end');
    else GameAds.load('level_end');
  } finally {
    adUiBusy = false;
    GameController.continueNormallyWhenVisible();
  }
}
```

در مثال بالا pause باید reason-based باشد: `ad`, `background`, `user_pause`, `game_over` مستقل هستند. رفع `ad` نباید reasonهای دیگر را حذف کند. پس از reward، ادامه همان run فقط زمانی انجام شود که تبلیغ تمام شده و صفحه فعال است. اگر run قبلی تمام یا عوض شده، طبق سیاست بازی پاداش را در همان context بازیابی یا به entitlement معادل تبدیل کن؛ نه احیای تصادفی run جدید. `GameStorage.applyRewardOnce` و تطبیق context باید در پروژه واقعی پیاده‌سازی شوند.

### ۱۰.۲. بنر و Native در منو

```javascript
async function enterMenu() {
  const r = await GameAds.load('menu_banner');
  if (r.ok && GameController.isMenuActive()) await GameAds.show('menu_banner');
}
async function exitMenu() {
  await GameAds.hide('menu_banner');
  await GameAds.hide('menu_native');
}
```

در صورت نیاز به هم‌ترازی دقیق با یک div، JS می‌تواند rectangle جایگاه از `getBoundingClientRect()` و `visualViewport` ارسال کند؛ اما این نیازمند action اضافی و تبدیل دقیق CSS px به مختصات واقعی WebView، insets، scroll، resize و device scale است. تمام مقادیر در Java clamp شوند و View خارج از viewport یا پوشاننده کنترل بازی ممنوع باشد. راهکار ساده‌تر و مطمئن‌تر همان فضای رزروشده در layout بومی است.

## ۱۱. آماده‌سازی SDK، رضایت کاربر و سیاست انتشار

در Java listener آماده‌سازی را مطابق [Quick Start](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/quick-start/) ثبت کن. نمونه (بدنه lambda باید به مدیر مستقل application یا Activity فعال منتقل شود):

```java
Tapsell.setInitializationListener(() -> {
    // Post to main thread, update SDK readiness, emit initialized.
});
```

پس از آماده‌سازی، اگر تصمیم معتبر کاربر ذخیره شده است، همان تصمیم را منتقل کن:

```java
// consent is the user's actual explicit choice, not a hard-coded true.
Tapsell.setUserConsent(activity, consent);
```

رضایت را در SharedPreferences یا ذخیره‌ساز مناسب با نسخه سیاست حریم خصوصی نگه دار: `UNKNOWN`, `GRANTED`, `DENIED`. در حالت unknown، UI رضایت مناسب شرایط بازار نمایش بده و درخواست تبلیغ را تا تعیین سیاست مجاز به تعویق بینداز. رد رضایت را به true تبدیل نکن؛ ممکن است شبکه اجازه تبلیغات غیرشخصی‌سازی‌شده بدهد، اما باید با سیاست هر شبکه و قوانین محل انتشار تطبیق داده شود. API جدید راه‌اندازی دستی در نسخه‌های alpha تنها در صورت نیاز واقعی و بعد از تأیید رسمی استفاده شود؛ در ۱.۳ auto-init از قبل رخ می‌دهد، بنابراین اگر مقررات یا سیاست شبکه نیاز به رضایت قبل از هر نوع initialization دارد، صرفاً gating درخواست تبلیغ کافی نیست و نسخه/معماری مناسب باید از تپسل تأیید شود. تصمیم رضایت را در هر بار راه‌اندازی مطابق مستند SDK دوباره اعمال کن.

مستند فعلی تپسل محدودیتی برای مخاطبان زیر ۱۳ سال در Google Play اعلام می‌کند. مخاطب واقعی بازی را صادقانه تعیین کن؛ اگر بازی کودکان را هم هدف قرار می‌دهد، با این SDK بدون تأیید شرایط Family Policy و شبکه‌های مجاز منتشر نکن. اطلاعات جمع‌آوری‌شده، SDKهای third-party، تبلیغات و سیاست حریم خصوصی را مطابق واقع در فرم Data Safety و صفحه مارکت اعلام کن. App ID و Package Name واقعی در پنل مطابقت داشته باشند.

## ۱۲. Mediation و شبکه‌های تبلیغاتی اضافی

برای شروع فقط Tapsell Legacy را نصب کن و بعد از اثبات عملکرد، آداپتور اضافه کن. سازگاری نسخه آداپتور و SDK و مخازن آن را از [مستندات Android](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/) و [version catalog نمونه رسمی](https://github.com/tapsellorg/TapsellMediation-AndroidSample/blob/master/gradle/libs.versions.toml) بررسی کن. کد Bridge به نام شبکه خاص وابسته نشود؛ انتخاب شبکه از طریق تنظیمات و قابلیت‌های Mediation انجام می‌شود.

| شبکه/آداپتور | artifact در گروه `ir.tapsell.mediation.adapter` |
|---|---|
| Tapsell Legacy | `legacy` |
| Google AdMob | `admob` |
| Unity Ads | `unityads` |
| Mintegral | `mintegral` |
| DT Exchange / Fyber | `fyber` |
| AppLovin | `applovin` |
| ironSource / LevelPlay | `ironsource` |
| Liftoff / Vungle | `liftoff` |
| Yandex | `yandex` |
| Chartboost | `chartboost` |
| Wortise | `wortise` |

فهرست فوق از version catalog نمونه ۱.۴ استخراج شده؛ برای افزودن هر artifact به ۱.۳ وجود آن و matrix سازگاری را بررسی کن. همه شبکه‌ها همه فرمت‌ها را ندارند و داشتن dependency به معنی داشتن حساب، دسترسی منطقه‌ای یا تأیید ناشر نیست. پیش‌نیازهای مالی/حقوقی، تنظیم شناسه‌های هر شبکه، مخزن Maven، privacy و حداقل SDK را کنترل کن. برای نمونه AdMob ممکن است نیاز به manifest placeholder اختصاصی طبق صفحه همان آداپتور داشته باشد. تمام dependencyها را بدون نیاز اضافه نکن؛ حجم APK، ریسک تداخل و Data Safety را افزایش می‌دهد.

## ۱۳. Analytics، کنترل نرخ و درآمد

رویدادهایی که باید در analytics داخلی ثبت شوند: request، load success/failure، show requested، impression واقعی، click واقعی، reward earned، closed، show failed، latency و placement. با `requestId`، شناسه داخلی session و فرمت correlation برقرار کن. از ثبت GAID، IP، raw VAST URL یا داده خصوصی غیرضروری اجتناب کن. درآمد را از پنل معتبر شبکه دریافت کن؛ تعداد impression ضربدر تعرفه فرضی معادل درآمد واقعی نیست. در صورت نیاز به گزارش خودکار، API گزارش‌گیری تپسل را جداگانه با توکن سمت سرور بررسی کن؛ وجود API سطح impression یا متد Java مبلغ درآمد در این بررسی تأیید نشد.

پیکربندی نمونه (پیشنهاد داخلی پروژه، نه تعرفه یا قانون رسمی SDK):

```json
{
  "adsEnabled": true,
  "rewardedEnabled": true,
  "interstitialEnabled": true,
  "bannerEnabled": true,
  "nativeEnabled": true,
  "prerollEnabled": false,
  "appOpenEnabled": false,
  "interstitialMinIntervalSec": 150,
  "interstitialMaxPerSession": 8,
  "loadTimeoutMs": 25000,
  "localCacheTtlMs": 300000
}
```

اگر Remote Config می‌سازی، فقط از HTTPS و تنظیمات allowlist استفاده کن و cache آخرین تنظیم معتبر داشته باش. خاموش شدن تبلیغ نباید state نمایش جاری را خراب کند. از کلیک اجباری، جایزه برای کلیک تبلیغ، impression مصنوعی، refresh سریع، تبلیغ هم‌پوشان با کنترل بازی و جایگاه گمراه‌کننده پرهیز کن. قبل از تماشای Rewarded، جایزه دقیق و اختیاری بودن مشاهده را نشان بده.

## ۱۴. برنامه تست اجباری

### ۱۴.۱. تست خودکار با FakeProvider

یک interface مشترک Provider تعریف کن؛ FakeProvider فقط در test/debug استفاده شود. ترتیب و تعداد callbackها را کنترل‌پذیر کن. تست unit برای AdManager و RewardLedger بدون شبکه و UI نیز لازم است.

| سناریو | انتظار |
|---|---|
| request موفق، show موفق، reward سپس close | یک پاداش و یک پایان session |
| close سپس reward | بازی از انتظار خارج؛ تراکنش دیرهنگام فقط یک بار ثبت شود |
| دو callback reward | یک رکورد در ledger |
| close COMPLETED بدون reward | هیچ جایزه‌ای ثبت نشود |
| close SKIPPED بدون reward | عدم احیا؛ بازگشت به Game Over |
| close UNKNOWN بدون reward | عدم اعطای جایزه |
| request fail / no-fill | نمایش پیام مناسب، بازی قابل استفاده |
| show fail | هیچ جایزه‌ای؛ رفع pause وقتی نمایش فعال نیست |
| خطای هم‌زمان با close | یک پاسخ terminal؛ بدون بازنویسی state session دیگر |
| دو درخواست show هم‌زمان | یکی مجاز، دیگری BUSY |
| show بدون load | NOT_READY؛ adId جعلی ساخته نشود |
| استفاده دوباره از adId مصرف‌شده | رد شود |
| load timeout + success دیرهنگام | callback نسل قبلی نادیده گرفته یا آزاد شود |
| timeout نمایش + تبلیغ هنوز باز | قفل نمایش دوم برقرار بماند |
| destroy بنر حین load | callback قدیمی نتواند View را دوباره نمایش دهد |
| reload صفحه بین show و reward | ledger تراکنش را نگه دارد؛ page جدید آن را recover کند |
| ack تکراری | بدون اعطای دوباره جایزه |
| crash بعد از commit بازی و قبل از ack | بازیابی و ack، بدون افزایش دوباره پاداش |
| context بازی تغییر کرده | پاداش به run اشتباه تعلق نگیرد |
| ورودی نامعتبر، zone جعلی، پیام بزرگ | هیچ عملیات SDK غیرمجاز رخ ندهد |
| iframe / origin خارجی | به Bridge دسترسی نداشته باشد |
| رضایت نامشخص یا تغییر رضایت | درخواست مطابق سیاست واقعی برنامه کنترل شود |
| مرورگر دسکتاپ یا WebView قدیمی | بازی بدون تبلیغ ادامه یابد |

### ۱۴.۲. تست واقعی Android

از شناسه‌های تست رسمی بخش ۴.۴ استفاده کن؛ روی تبلیغ واقعی خودت کلیک یا نمایش آزمایشی عمدی ایجاد نکن. حداقل یک گوشی واقعی با Google Play Services و یک دستگاه با شرایط شبکه مشابه مخاطبان، نسخه Android پایین‌تر و جدید، حالت portrait/landscape، اینترنت ضعیف، airplane mode، بازگشت از مرورگر و وضعیت low-memory را بررسی کن.

- [ ] Gradle sync، manifest merge و resolve شدن artifactهای نسخه پین‌شده.
- [ ] درخواست هر پنج فرمت فعال و مشاهده callbackهای SDK؛ فرمت اختیاری بدون نیاز واقعی فعال نشود.
- [ ] بستن کامل ویدئوی جایزه‌دار و خروج زودهنگام؛ مقدار سکه و تعداد احیا دقیق باشد.
- [ ] عدم پخش موسیقی و حرکت simulation بازی هنگام تبلیغ تمام‌صفحه؛ ادامه صحیح پس از بازگشت.
- [ ] بنر و native در جایگاه واقعی بدون پوشاندن لمس، بدون leak بعد از خروج از منو.
- [ ] قفل تمام‌صفحه هنگام خروج/بازگشت به اپ، rotation و external click.
- [ ] نمایش روی Android 15+ با edge-to-edge و insets درست، و بررسی سازگاری 16KB در صورت الزام انتشار.
- [ ] تست variant داخلی با minifyEnabled/R8؛ حفظ عملکرد Bridge و SDK.
- [ ] چک کردن اینکه نسخه production هیچ zone تست یا mock reward ندارد.
- [ ] بررسی مصرف حافظه، CPU، ANR، حجم APK و عدم نگه‌داشتن Activity در callback یا singleton پس از پایان.
- [ ] بررسی dashboard و تطبیق رویدادهای واقعی با لاگ؛ تأخیر گزارش‌گیری را در نظر بگیر.

### ۱۴.۳. فرمان‌های Build و عیب‌یابی

Windows (PowerShell/CMD):

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
.\gradlew.bat :app:dependencies --configuration debugRuntimeClasspath
.\gradlew.bat :app:connectedDebugAndroidTest
adb devices
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb logcat -s AdBridge AdManager Tapsell AndroidRuntime
```

Linux/macOS: از `./gradlew` و مسیرهای `/` استفاده کن. اگر نام ماژول یا build variant متفاوت است، task واقعی را از `gradlew tasks` پیدا کن. برای release به signing معتبر و app/zone ID تولید نیاز داری؛ ابتدا variant داخلی را بیلد کن. از `chrome://inspect/#devices` فقط برای debug WebView استفاده کن.

| مشکل | اقدام عیب‌یابی |
|---|---|
| dependency not found | مخازن، نسخه و دسترسی Maven را کنترل کن |
| SDK init callback نمی‌آید | manifest placeholder، شبکه، adapter، logcat و رفتار listener نسخه را بررسی کن |
| onFailure در load | test app/zone سازگار، نوع zone، اتصال، وضعیت پنل و آداپتور |
| SDK Java API resolve نمی‌شود | import و signature را از AAR همان نسخه و نمونه هم‌نسخه تطبیق بده؛ Plus API را ترکیب نکن |
| JS NativeAds undefined | feature support، origin، ثبت قبل از loadUrl و اجرای main frame |
| JS Promise گیر می‌کند | handshake، terminal event، request ID و timeout را بررسی کن |
| پاداش دوبار | txId یکتا، INSERT OR IGNORE، اتمیک بودن commit بازی |
| بازی بعد از تبلیغ freeze | onPause/onResume، reason-based pause و terminal callback را بررسی کن |
| بنر سفید | اندازه host، visibility، adId معتبر، impression واقعی، destroy قبلی |
| Native کار نمی‌کند | builder/container واقعی SDK، ثبت عناصر، سازگاری آداپتور |
| تبلیغ در release کار نمی‌کند | R8، manifest merge، app ID، zone ID، ABI و سیاست شبکه |

## ۱۵. دستورالعمل تحویل به عامل کدنویسی

عامل موظف است این سند را به پیاده‌سازی واقعی تبدیل کند. ابتدا پروژه موجود را بررسی کند. نسخه SDK را pin کند، APIهای Java را از resolved artifact با IDE/`javap` تأیید کند و نسخه نمونه GitHub را با dependency واقعی تطبیق دهد. برای فرمت‌های مستند (Rewarded، Interstitial، Banner، Native، PreRoll) adapter واقعی بسازد؛ PreRoll فقط در صورت وجود محتوای واقعی فعال شود. از ساخت متد SDK غیرموجود یا reflection برای حدس نام API خودداری کند. قابلیت نامستند یا ناقص را `UNSUPPORTED` گزارش کند و صریحاً در گزارش نهایی ذکر کند. سپس:

1. Android wrapper فعلی و فایل‌های بازی را حفظ کند؛ فقط تغییرات ضروری را انجام دهد.
2. WebView امن، قرارداد نسخه‌دار و Java Bridge را بسازد.
3. `AdManager` را طبق state machine، request correlation، lifecycle و cooldown با تست واحد تکمیل کند.
4. پاداش را با ledger مستقل و بازیابی پس از reload پیاده کند.
5. Native host و بنر و در صورت نیاز Media3 را به layout متصل کند.
6. یک صفحه debug برای load/show/status/hide، ثبت رویدادها و شبیه‌سازی خطا فقط در debug بسازد.
7. `ads.js` را به UI موجود بازی متصل کند؛ تغییر GameController را محدود و مشخص کند.
8. تمام تست‌های خودکار و Gradle build را اجرا و خروجی واقعی را ثبت کند؛ اگر دستگاه یا سرویس SDK در دسترس نیست، آن را به عنوان تست اجرا نشده گزارش دهد.
9. خروجی نهایی شامل کد Java و JS، Gradle، فایل‌های layout، فهرست تغییرات، نحوه تنظیم شناسه‌های واقعی، راهنمای debug و چک‌لیست release باشد.

### تعریف پایان کار (Definition of Done)

پیاده‌سازی فقط زمانی کامل است که همه فرمت‌های فعال روی نسخه پین‌شده کامپایل شده باشند؛ تبلیغات واقعی تست SDK اجرا شوند؛ Rewarded در مسیر کامل/ناقص به درستی عمل کند؛ resume بازی به close/failed و visibility وابسته باشد؛ برنامه آفلاین از کار نیفتد؛ callback تکراری و دیرهنگام و صفحه reload شده باعث اعطای دوباره پاداش نشود؛ فرمت‌های غیرقابل تأیید غیرفعال باشند؛ امنیت origin و انتشار release بررسی شده باشد. سند حاضر راهنماست، نه ادعای تحویل یک APK کامپایل و آزمایش‌شده.

## ۱۶. منابع رسمی و وضعیت اعتبارسنجی

منابع زیر در ۲۹ نوامبر ۲۰۲۶ بررسی شدند. مستندات رسمی ناشر اولویت دارند. در صورت تغییر نسخه، لینک‌ها و امضای API را دوباره بررسی کن.

- [تپسل مدیشن Android — فهرست](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/)
- [تنظیمات اولیه و رضایت](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/quick-start/)
- [فهرست فرمت‌های Android](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/ad-formats/)
- [Rewarded](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/ad-formats/rewarded/)
- [Interstitial](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/ad-formats/interstitial/)
- [Banner](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/ad-formats/banner/)
- [Native](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/ad-formats/native/)
- [PreRoll](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/ad-formats/preroll/)
- [تست و شناسه‌های نمونه](https://developer.tapsell.ir/fa/docs/sdk/platforms/android/test/)
- [تاریخچه انتشار](https://developer.tapsell.ir/fa/docs/sdk/changelog/)
- [مخزن رسمی Android Sample (Java/Kotlin/Compose)](https://github.com/tapsellorg/TapsellMediation-AndroidSample)
- [نمونه رسمی Java Rewarded](https://github.com/tapsellorg/TapsellMediation-AndroidSample/blob/master/sample-java/src/main/java/ir/tapsell/sample/RewardedVideoActivity.java)
- [نمونه رسمی Java PreRoll](https://github.com/tapsellorg/TapsellMediation-AndroidSample/blob/master/sample-java/src/main/java/ir/tapsell/sample/PreRollActivity.java)
- [Android: بارگذاری محتوای محلی](https://developer.android.com/develop/ui/views/layout/webapps/load-local-content)
- [Android: JavaScript Bridge محدود به origin](https://developer.android.com/develop/ui/views/layout/webapps/native-api-access-jsbridge)
- [Android: WebViewCompat](https://developer.android.com/reference/androidx/webkit/WebViewCompat)

**محدودیت‌ها:** مستندات آنلاین به نسخه ۱.۴ آزمایشی اشاره دارند؛ نسخه پایدار انتخابی ۱.۳ است. نمونه لینک‌شده Java Native در زمان بررسی 404 بود، و نام متد multi-native در متن و signature یکسان نبود. از این رو namespace و امضای دقیق این دو در نسخه ۱.۳ باید در IDE/AAR تأیید شود. App Open، تأیید سمت سرور پاداش (SSV)، و API درآمد per-impression در منابع عمومی بررسی‌شده به صورت قابل استفاده برای این نسخه تأیید نشدند. هیچ تست عملی SDK، build Android، اعتبارسنجی پنل ناشر یا اندازه‌گیری درآمد در تهیه این سند انجام نشده است. `AdManager`، ذخیره‌ساز تراکنش و integration با موتور بازی به صورت قرارداد و دستور پیاده‌سازی شرح داده شده‌اند، نه یک پروژه آماده کامپایل. هدف انتخاب معماری قابل اتکا و قابل توسعه است، نه ارائه ادعای پوشش APIهای خصوصی یا نامستند SDK.
