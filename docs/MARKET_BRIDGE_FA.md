# راهنمای Bridge مارکت، پرداخت و ایمیل

## ۱. ورودی‌های ساخت

`config.xml` در ریشه، مرجع تنظیمات است. Workflow فقط `workflow_dispatch` دارد. `store.target` یکی از `bazaar`، `myket` یا `standalone` است. برای تغییر مارکت کافی است XML را عوض کنید؛ فقط یک APK در هر اجرا ساخته می‌شود. `developerId` شناسه توسعه‌دهنده همان مارکت است. `developerUrl` اختیاری و باید HTTPS دامنه همان مارکت باشد؛ برای fallback صفحه سازنده بازار، URL دقیق پنل خود را درج کنید. `webFallback` اجازه باز کردن مرورگر در نبود handler بومی می‌دهد. `contact.email` آدرس واقعی سازنده و `subject` موضوع پیش‌فرض است؛ `gmailFallback` اجازه باز کردن کلاینت ایمیل دیگر را می‌دهد. مقدار خالی خطای `NOT_CONFIGURED` می‌دهد. ایمیل خودکار ارسال نمی‌شود.

```xml
<store target="myket" developerId="" developerUrl="" webFallback="true" />
<contact email="" subject="Game support" gmailFallback="true" />
<billing enabled="false" publicKey="">
  <product sku="coins_100" type="consumable" />
  <product sku="premium" type="nonconsumable" />
  <product sku="monthly" type="subscription" />
</billing>
```

برای فعال کردن پرداخت، پکیج و امضا را در پنل همان مارکت ثبت کنید، محصولات را با شناسه دقیق بسازید و کلید عمومی Base64 RSA همان برنامه را وارد کنید؛ سپس `enabled="true"`. کلید عمومی برای بررسی امضا است، نه کلید خصوصی یا توکن REST. هیچ کلید خصوصی در XML قرار ندهید. برنامه نمونه عمداً بدون کلید و با پرداخت خاموش تحویل داده شده است. هیچ test SKU عمومی همگانی مانند تست تپسل در منابع بررسی‌شده تأیید نشد. شرایط خرید آزمایشی را در پنل مارکت بررسی کنید. ممکن است خرید واقعی نیازمند پرداخت باشد؛ از حساب آزمایشی طبق سیاست مارکت استفاده کنید.

Release با پرداخت فعال یا تبلیغات production نیاز به امضای خصوصی دارد. در GitHub Secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. نمونه debug.keystore فقط برای آزمایش بدون پرداخت یا تبلیغات production است. برای به‌روزرسانی بازی قبلی پکیج، کلید امضا و versionCode را مطابق نسخه قبلی حفظ/افزایش دهید.

## ۲. انتخاب تبلیغات و اندازه APK

`ads.mode=off|test|production`؛ `ads.formats` فهرست جداشده با ویرگول از `rewarded,interstitial,banner,native,preroll` است. placement فقط اگر در formats باشد و enabled آن false نباشد فعال می‌شود. برای حذف همه SDKها `mode="off"` یا `formats=""` قرار دهید. با هیچ placement فعالی، runtime mode به off تبدیل می‌شود. `native` و `preroll` اختیاری و هنوز کامپایل روی SDK واقعی نشده‌اند. Multiple Native و App Open همچنان UNSUPPORTED هستند.

- پرداخت بازار: Poolakey 2.2.0، بدون Myket؛ پرداخت مایکت: `ir.myket:billing:2.2`، بدون Poolakey؛ پرداخت خاموش: هیچ‌کدام.
- تپسل پایه و legacy میان فرمت‌های تبلیغ مشترک‌اند. با غیرفعال کردن یک فرمت به‌تنهایی نمی‌توان تمام کلاس‌های آن فرمت را از AAR مشترک حذف کرد. IMA/PreRoll تنها با جایگاه فعال PreRoll اضافه می‌شود؛ Native generator تنها در صورت نیاز اجرا می‌شود. `build.shrink="true"` برای release، R8 و resource shrinking را فعال می‌کند؛ اگر SDK با R8 مشکل دارد، موقتاً false و تست مجدد کنید. حجم نهایی باید با ساخت واقعی اندازه‌گیری شود.
- Workflow گراف `releaseRuntimeClasspath` را در `audit/dependencies.txt` و اندازه APK را در `audit/apk-size-bytes.txt` قرار می‌دهد. بررسی خودکار وابستگی‌های اصلی از ورود SDK اشتباه جلوگیری می‌کند. وابستگی‌های transitive لازم همچنان باقی می‌مانند. هیچ تخمین اندازه ساختگی ارائه نشده است.

## ۳. API JavaScript

در HTML قبل از کد بازی: `<script src="./__bridge/market.js"></script>` و برای تبلیغات `<script src="./__bridge/ads.js"></script>`. روی WebView دارای document-start به صورت خودکار نیز تزریق می‌شوند. همه توابع Promise برمی‌گردانند؛ `ok` یعنی عملیات در سطح Bridge موفق بوده است. باز شدن Intent به معنی امتیاز دادن، ارسال ایمیل یا انجام به‌روزرسانی نیست.

| API | عملکرد |
|---|---|
| `GameMarket.hello()` | مارکت و قابلیت‌های فعال، فهرست SKUها |
| `GameMarket.openApp()` | صفحه همین بازی، package از Android |
| `GameMarket.openDeveloper()` | صفحه سایر برنامه‌های سازنده |
| `GameMarket.rate()` | صفحه ثبت نظر/امتیاز |
| `GameMarket.update()` | صفحه بازی برای به‌روزرسانی (نصب خودکار نیست) |
| `GameMarket.email()` | باز کردن Gmail با گیرنده XML، fallback اختیاری |
| `GameMarket.connect()` | اتصال SDK پرداخت منتخب |
| `GameMarket.query()` | محصولات/قیمت‌های مارکت و خریدهای معتبر فعلی |
| `GameMarket.restore()` | همان query، بازیابی خرید/اشتراک |
| `GameMarket.purchase(sku)` | خرید یا اشتراک بر اساس type ثبت‌شده در XML |
| `GameMarket.consume(token)` | مصرف محصول مصرفی پس از تحویل اتمیک |

همه درخواست‌های خرید باید از تعامل واقعی کاربر شروع شوند. JS نمی‌تواند مبلغ، مقصد ایمیل، URL دلخواه، package یا SKU تعریف‌نشده را به Native تحمیل کند. `consume` فقط token شناخته‌شده از خرید/بازیابی و نوع consumable را می‌پذیرد. برای محصولات غیرمصرفی و اشتراک مصرف انجام ندهید؛ وضعیت آن‌ها را با query مجدد تعیین کنید.

```js
const c = await GameMarket.connect();
if (c.ok) {
  const r = await GameMarket.purchase('coins_100');
  if (r.ok && r.purchase.type === 'consumable') {
    // تابع اختصاصی بازی: ثبت token و افزایش موجودی در یک transaction.
    await GameStorage.applyPurchaseOnce(r.purchase.store, r.purchase.token, r.purchase.sku);
    const consumed = await GameMarket.consume(r.purchase.token);
    // اگر خطا رخ داد، پس از اتصال و restore دوباره تلاش کنید؛ دوباره سکه ندهید.
  }
}
```

`GameStorage` در این قطعه صرفاً رابط اختصاصی بازی است؛ در `game-assets/market-lab.js` نمونه واقعی IndexedDB برای SKU `coins_100` وجود دارد. ابتدا تحویل اتمیک و ثبت token، سپس consume؛ اگر برنامه بین این دو قطع شود، restore خرید باقی‌مانده را برمی‌گرداند و ثبت token مانع تحویل دوباره می‌شود. پس از حذف داده برنامه/نصب مجدد، مصرف‌شده‌ها در inventory بازنمی‌گردند؛ برای اقتصاد واقعی، حساب کاربری، پایگاه داده سرور و اعتبارسنجی REST مارکت لازم است. بازی نمونه backend ندارد و امنیت در برابر root یا APK دستکاری‌شده تضمین نمی‌شود. `purchase` شامل `sku`, `token`, `orderId`, `payload`, `originalJson`, `signature`, `type`, `store` است؛ رسید خام را در گزارش عمومی ثبت نکنید. اطلاعات قیمت از SDK می‌آید. callback پرداخت و بسته‌شدن تبلیغ مستقل‌اند. هنگام checkout/تبلیغ، قفل مشترک مانع شروع همزمان می‌شود؛ بازی باید simulation را قبل از نمایش Native متوقف کند. timeout Native به معنی شکست قطعی خرید نیست؛ مجدداً برنامه را باز و restore کنید.

## ۴. تست و انتشار

فایل‌های `docs/config-bazaar.xml`، `docs/config-myket.xml` و `docs/config-standalone.xml` نمونه بدون پرداخت‌اند. برای آزمایش تبلیغات اصلی `docs/config-core-only.xml`. پس از انتخاب، آن را در ریشه با نام `config.xml` قرار دهید. تنظیمات حقیقی خودتان را وارد کنید. در Actions → build → Run workflow، APK در Artifact `android-apk` و گزارش در `build-reports` است. `publishRelease=true` انتشار GitHub Release را فعال می‌کند و انتشار در خود مارکت انجام نمی‌دهد.

پیش از انتشار روی دستگاه API 28 و API 36+ تست کنید: شروع برنامه بدون مارکت، Gmail نصب/حذف، صفحه بازی و توسعه‌دهنده، اتصال خرید، لغو، خرید موفق، query بعد از توقف process، consume و خرید دوباره، اشتراک و انقضا، عدم ورود SDK مارکت دیگر، تبلیغات و خرید همزمان، R8، نبود اینترنت، و جایگاه‌های خاموش. Intent مایکت برای صفحه سازنده از نمونه عمومی و fallback وب استفاده می‌کند؛ عملکرد روی نسخه واقعی مارکت باید بررسی شود. SDKهای پرداخت از نمونه‌های رسمی انتخاب شده‌اند ولی AARها و کامپایل واقعی در محیط ساخت این ZIP قابل آزمایش نبودند؛ در CI باید هر variant جداگانه ساخته شود.

## ۵. منابع

- بازار Java: https://github.com/cafebazaar/Poolakey-Sample/wiki/Java-Implementation
- Poolakey: https://github.com/cafebazaar/Poolakey/tree/2.2.0
- مایکت SDK: https://github.com/myketstore/billing-sample-android
- نمونه Intent بازار (غیررسمی، با ارجاع به مستندات بازار): https://github.com/ssshojaei/expo-cafebazaar-intents
- نمونه Intent مایکت (غیررسمی): https://github.com/IVIR3zaM/myket
- نمونه deep link مایکت: https://github.com/DeepLinkX/DeeplinkX/blob/master/doc/apps/stores/myket_store.md
- مستندات تبلیغات: `Tapsell_Java_HTML5_Bridge_Guide_FA.md` در همین پوشه.
