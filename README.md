# HTML5 Android Game Builder — Ads + Market + Billing (v2)

این نسخه از Java و WebView آفلاین، Android API 28+ (compile/target 36) و ساخت دستی GitHub Actions استفاده می‌کند. سه فایل ریشه `config.xml`، `game.html` و `icon.png` را برای بازی عوض کنید. فایل‌های جانبی در `game-assets/`.

**راهنمای جدید:** [docs/MARKET_BRIDGE_FA.md](docs/MARKET_BRIDGE_FA.md). این بخش مرجع تنظیمات جدید است و در صورت اختلاف بر متن تاریخی پایین اولویت دارد. نمونه اصلی پرداخت غیرفعال و تبلیغات تست تپسل فعال است. برای Build کم‌ریسک اولیه از `docs/config-core-only.xml` استفاده کنید. هیچ خرید آزمایشی ساختگی وجود ندارد. کامپایل Android و خرید/Intent روی دستگاه هنوز تأیید نشده‌اند.

---

## مستندات نسخه قبلی (مرجع تاریخی تبلیغات)

# Tapsell Bridge Lab — نسخه نمونه آزمایشی

این پروژه مستقل بر مبنای HTML5 Android Tapsell Builder ساخته شده است. Application ID نمونه `com.example.tapsellbridgelab` است تا کنار نسخه قبلی قابل نصب باشد. تمام پنج خانواده مستند تبلیغات با شناسه‌های عمومی Legacy در `config.xml` فعال هستند. این نسخه صرفاً برای تست است و نیازی به حساب/کلید اختصاصی تپسل ندارد. دریافت واقعی تبلیغ به اینترنت، دسترسی SDK و سرویس تست بستگی دارد.

## اجرای نمونه

1. محتویات ZIP را در ریشه مخزن قرار دهید و commit/push کنید.
2. در GitHub Actions → build → Run workflow اجرای دستی را شروع کنید. فایل `tapsell-bridge-lab.apk` از Artifact `android-apk` قابل دریافت است.
3. روی دستگاه نصب کنید، رضایت را با انتخاب واقعی خود ثبت کنید و هر کارت تبلیغ را جداگانه امتحان کنید. برای Rewarded ابتدا Load + Show را بزنید، سپس شمارنده پاداش و گزارش `reward_earned` را بررسی کنید. تکرار همان context نباید دوباره پاداش بدهد. برای آزمایش بعدی اجرای جدید بسازید. بنر و Native در یک host مشترک هستند؛ هر بار یکی دیده می‌شود.
4. PreRoll از URL عمومی نمونه محتوای ویدئویی مخزن رسمی تپسل استفاده می‌کند: https://github.com/tapsellorg/TapsellMediation-AndroidSample/blob/master/shared/src/main/java/ir/tapsell/shared/SampleVideos.kt . این URL تبلیغ نیست و دسترسی فعلی آن آزمایش نشده است.
5. فاصله میان‌صفحه‌ای فقط برای تست از 150 به 15 ثانیه تغییر یافته است (سقف 8 بار در session). در بازی تجاری نرخ نمایش را مجدداً تعیین کنید. انتشار Release به صورت پیش‌فرض خاموش است.

Native و PreRoll در نسخه نمونه فعال اما **کامپایل و تست دستگاه تأیید نشده‌اند**. اگر خطای Build مرتبط با یکی از آن‌ها بود، فقط همان placement را در config.xml غیرفعال کنید، یا `docs/config-core-only.xml` را به جای config.xml قرار دهید و دوباره Workflow را اجرا کنید. Multiple Native، App Open و Taproll پیاده‌سازی نشده‌اند؛ UI فقط برای دو مورد نخست پاسخ UNSUPPORTED را آزمایش می‌کند. نوع خلاقه Native (تصویر/ویدئو) به پاسخ SDK بستگی دارد. هیچ جایزه یا impression ساختگی تولید نمی‌شود.

شناسه‌های تست: بخش ۴.۴ راهنمای همراه، `docs/Tapsell_Java_HTML5_Bridge_Guide_FA.md` و https://developer.tapsell.ir/fa/docs/sdk/platforms/android/test/ . App ID در https://github.com/tapsellorg/TapsellMediation-AndroidSample/blob/master/build.gradle.kts نیز تأیید شده است. صفحه تست در زمان ساخت نمونه قابل بازخوانی نبود؛ zoneها از راهنمای قبلی استفاده شده‌اند.

---

# HTML5 → Android APK + Tapsell Bridge (Java)

## راه‌اندازی سریع

سه فایل ریشه تنها ورودی‌های اصلی هستند:

* `game.html`: فایل ورودی بازی (HTML واقعی، نه پوشه). تمام JS/CSS/تصاویر جانبی را در `game-assets/` بگذارید و مسیرها را نسبی بنویسید، مثلاً `game-assets/game.js`.
* `icon.png`: PNG تک‌تصویر دقیقاً 512×512. آیکون نمونه از پروژه قبلی بزرگ شده است؛ آن را با آیکون اصلی بازی جایگزین کنید.
* `config.xml`: نام برنامه، package/applicationId، نسخه، orientation، نام APK، انتشار Release و تنظیمات تبلیغ. Java namespace ثابت است و لازم نیست عوض شود. Package ثبت‌شده در پنل تپسل باید همان applicationId باشد.

1. فایل‌ها را در ریشه Repository قرار دهید و Push کنید. Push هیچ Workflow اجرا نمی‌کند.
2. Actions → build → Run workflow. هیچ input دستی لازم نیست؛ همه تنظیمات از XML خوانده می‌شود.
3. APK و SHA-256 در artifact به نام `android-apk` قرار می‌گیرند. `publishRelease="true"` در XML باعث انتشار GitHub Release می‌شود.

پلتفرم: Android 9 / API 28 و بالاتر، compile/target 36، بدون maxSdk. Java 17، AGP 8.13.2، Gradle 8.13. ترکیب مستند برای API 36.1: https://developer.android.com/build/releases/agp-8-13-0-release-notes . CI از Gradle نصب‌شده استفاده می‌کند (نه wrapper قدیمی پروژه). AppCompat 1.7.1، WebKit 1.12.1، تپسل 1.3.0 + Legacy. SDK بازی فقط از asset محلی بارگذاری می‌کند؛ شبکه WebView مسدود است و SDK تبلیغ مسیر شبکه مستقل دارد.

## ساخت محلی

Python 3 و ImageMagick (`magick` یا `convert` و `identify`) باید در PATH باشند. Android SDK 36، Build Tools 36.0.0 و JDK 17 لازم است. ابتدا `python3 tools/prepare.py` (ویندوز: `python tools/prepare.py`) سپس `gradle :app:assembleRelease` با Gradle 8.13، یا Android Studio Gradle Sync. Wrapper jar از پروژه قبلی مانده؛ برای جایگزینی رسمی از Gradle نصب‌شده `gradle wrapper --gradle-version 8.13` را دو بار اجرا کنید. CI نیاز به wrapper ندارد. خروجی‌های تولیدی در `app/build/generated/gameInput/` هستند و نباید commit شوند. آیکون با دستور ImageMagick به mipmap-mdpi (48)، hdpi (72)، xhdpi (96)، xxhdpi (144)، xxxhdpi (192) تبدیل می‌شود. آیکون adaptive مستقل ندارد؛ از launcher PNG استاندارد استفاده شده است.

## تنظیم تبلیغات

`ads mode="test"`: SDK با شناسه‌های تست رسمی Legacy (پیش‌فرض). هرگز روی تبلیغات تولیدی خود آزمایش کلیک نکنید.
`ads mode="off"`: بدون dependency تپسل؛ مناسب بررسی wrapper و بازی آفلاین. API JS خطای DISABLED می‌دهد.
`ads mode="production"`: App ID و zone های واقعی هر placement را جایگزین کنید. شناسه تست رد می‌شود. برای انتشار با کلید خصوصی، در Settings → Secrets and variables → Actions این چهار secret را تعریف کنید: `ANDROID_KEYSTORE_BASE64` (base64 فایل JKS)، `ANDROID_KEYSTORE_PASSWORD`، `ANDROID_KEY_ALIAS`، `ANDROID_KEY_PASSWORD`. کلید نمونه فقط برای تست/نسخه off است؛ برای انتشار تجاری حتی در mode=off هم کلید خصوصی تنظیم شود. برای تولید محلی همان پسوردها در متغیر محیطی و مسیر فایل در `ANDROID_KEYSTORE_FILE`. کلید عمومی قبلی حفظ شده و در صورت انتخاب امضای خصوصی جدید، APKهای قبلی با کلید متفاوت قابل update نیستند. هیچ کلید خصوصی را commit نکنید.

در XML می‌توان جایگاه‌ها را اضافه/غیرفعال کرد. `rewardKind` و `rewardAmount` ثابت native هستند و JavaScript فقط نام placement و context را می‌دهد. context در بازی واقعی باید به run/level معتبر مربوط باشد؛ wrapper عمومی از وضعیت واقعی موتور اطلاع ندارد. یک receipt برای هر placement/context ثبت می‌شود. ارز واقعی به تأیید سمت سرور نیاز دارد. فاصله و تعداد interstitial قابل تنظیم‌اند. رضایت در Java نگهداری می‌شود. حالت denied/unknown هیچ درخواست تبلیغ جدیدی نمی‌فرستد. UI واقعی رضایت و privacy policy وظیفه بازی است؛ auto-init تپسل 1.3 پیش از consent ممکن است رخ دهد، بنابراین برای قوانین نیازمند رضایت پیش از initialization با ناشر هماهنگ کنید. از SDK برای کودکان بدون بررسی شرایط ناشر استفاده نکنید.

## JavaScript API

در HTML بهتر است پیش از کد بازی این خط باشد (برای WebView قدیمی ضروری است؛ روی نسخه‌های دارای document-start به‌صورت خودکار تزریق می‌شود):

```html
<script src="./__bridge/ads.js"></script>
```

`window.GameAds` immutable API است؛ روی مرورگر معمولی با `supported=false` کار می‌کند. درخواست‌ها Promise دارند و نتیجه `ok`، `event` و در خطا `code` دارند. `hello()` اطلاعات قابلیت‌ها، وضعیت SDK و consent را می‌دهد. `loadAndShow` راحت است، اما برای بازی واقعی preload کنید. همه رویدادها با `onEvent(fn)` قابل دریافت‌اند؛ تابع برگشتی unsubscribe است. بسته شدن تبلیغ و دریافت پاداش مستقل‌اند.

```javascript
const info = await GameAds.hello();
// فقط پس از انتخاب واقعی کاربر:
// await GameAds.setConsent(true);
await GameAds.load('revive');
// بازی و ورودی و صدا را قبل از show متوقف کنید.
const result = await GameAds.show('revive', 'run_123');
// فقط در صورت بسته شدن واقعی و برگشت foreground، pause مربوط به تبلیغ را رفع کنید.
// هرگز از result.closed یا completion یا timeout جایزه نسازید.
```

| Method | Meaning |
| --- | --- |
| `hello()` | capabilities, mode, consent, initialized |
| `load(placement)` | preload; joins in-flight loads |
| `show(placement, gameContext)` | display ready ad, context required for rewarded |
| `loadAndShow(placement, gameContext)` | convenience |
| `rewarded(placement, context)` | load and show |
| `interstitial(placement)` | load and show |
| `banner(placement)` | load/show banner in native space below WebView |
| `status(placement)` | slot state, foreground, fullScreenBusy |
| `hide(placement)`, `destroy(placement)` | release banner/native slot |
| `getConsent()`, `setConsent(boolean)` | privacy |
| `getPendingRewards()`, `ackReward(txId)` | recover and acknowledge |
| `onEvent(fn)` | native events |
| `native(placement)` | optional Native image/video, enabled in this test sample |
| `loadNativeBatch(placement,count)` | currently UNSUPPORTED |
| `playPreRoll(placement,contentKey)` | optional IMA route, enabled in this test sample |
| `showAppOpen(placement)` | UNSUPPORTED |

### پاداش و توقف بازی

```javascript
GameAds.onEvent(async e => {
  if (e.event === 'reward_earned') {
    // Implementation specific to your game, atomic transaction:
    await GameStorage.applyRewardOnce(e.rewardTransactionId, e);
    await GameAds.ackReward(e.rewardTransactionId);
  }
});
const p = await GameAds.getPendingRewards();
// apply the same idempotent transaction to p.rewards after every reload.
```

صفحه نمونه `game.html` یک UI تست و پیاده‌سازی IndexedDB اتمیک برای سکه/احیای نمونه دارد. در بازی واقعی context را بررسی کنید؛ نمونه صرفاً شمارنده احیا را زیاد می‌کند، نه موتور واقعی بازی. رویدادهای `show_started`, `impression`, `clicked`, `reward_earned`, `closed`, `foreground`, `background`, `show_timeout`, `presentation_ended`, `consent_changed` از SDK یا چرخه عمر هستند. `shown` برای بنر یعنی attach، نه impression. در timeout قفل نمایش بومی تا callback نهایی باقی می‌ماند؛ `status` را بررسی کنید. خطای load مانع ادامه بازی نیست. WebView قدیمی که WebMessageListener ندارد بدون تبلیغ ادامه می‌دهد.

### PreRoll اختیاری

فقط برای محتوای ویدئویی واقعی، `enabled="true"` برای placement `video_preroll` و `<video key="intro" url="https://your-real-host/intro.mp4" />` در ads XML. سپس `GameAds.playPreRoll('video_preroll','intro')`. URL از config native می‌آید، نه JS. کد `app/src/preroll/.../PreRollSupport.java` فقط با فعال کردن گزینه وارد compilation می‌شود و dependency IMA extension 1.3.0 اضافه می‌شود. مسیر fallback برای شکست load، پخش محتوای اصلی است. هیچ پاداشی در PreRoll تعریف نشده. این مسیر آزمایشی/تأییدنشده است: dependency Media3 و signatures را در Gradle و دستگاه بررسی کنید. در نمونه فعال است؛ برای انتشار واقعی تا زمان تأیید غیرفعال نگه دارید.

### Native و سایر فرمت‌ها

طبق سند `docs/Tapsell_Java_HTML5_Bridge_Guide_FA.md`، نام دقیق کلاس NativeAdView و builder و multi-native در AAR نسخه 1.3.0 باید بررسی شود. در محیط فعلی AAR قابل دریافت نیست. Native image/video به صورت مسیر اختیاری با کد `tools/NativeSupport.java.in` ارائه شده است؛ `enabled="true"` را برای `menu_native` تنظیم کنید. Gradle با `generateNativeAdapter`، نام کلاس Builder را از AAR واقعی پیدا می‌کند و javac تمام امضاهای مستند را بررسی می‌کند. در صورت عدم تطابق، build متوقف می‌شود؛ این مسیر آزمایش واقعی نشده است؛ در نمونه فعال و در تنظیمات core-only خاموش است. `loadNativeBatch` و App Open فعلاً پیاده‌سازی عملی ندارند و `UNSUPPORTED` می‌دهند. Taproll/VAST نسخه alpha، آداپتورهای دیگر Mediation، SSV و revenue API اضافه نشده‌اند. راهنمای مرجع کامل داخل docs قرار دارد. SDK اصلی auto-init و legacy است.

## امنیت و تست

Bridge به origin `https://appassets.androidplatform.net` و main frame محدود است. WebView شبکه خارجی، file:// و mixed content ندارد. فایل‌های بازی مورد اعتماد هستند؛ کد JS شخص ثالث اجرا نکنید. SQLite native فقط بر اساس onRewarded رسید ایجاد می‌کند و با شناسه unique و context تکرار را رد می‌کند. IndexedDB نمونه ack را بعد از commit می‌فرستد. در برابر تغییر APK یا root، اقتصاد آفلاین تضمین امنیتی ندارد. SDK 16KB و R8 انتشار تجاری در این محیط آزمایش نشده‌اند. minify فعلاً خاموش است.

`python3 -m unittest discover -s tools -p 'test_*.py'` و `node tools/test_ads.js` تست‌های بسته‌بندی و JS هستند. `gradle :app:lintRelease :app:testDebugUnitTest :app:assembleRelease` در CI انجام می‌شود. Android SDK و Maven تپسل در محیط تحویل در دسترس نبوده‌اند؛ کامپایل Java/Gradle واقعی، نمایش تبلیغات، دستگاه Android، PreRoll و policy انتشار تأیید نشده‌اند. از گزارش CI برای عیب‌یابی استفاده کنید. برای build نخست اگر تپسل resolve نشد، `mode="off"` را برای جداسازی خطای wrapper آزمایش کنید.
