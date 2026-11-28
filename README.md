# Android HTML game wrapper — online APK build

A minimal Java Android WebView host for an offline HTML game, built on GitHub Actions.

## Replace the game (no Java changes required)

The repository root contains a directory literally named `game.html`. Its entry file is `game.html/game.html`.

```text
game.html/
  game.html       # required entry file
  scripts/        # optional JavaScript
  styles/         # optional CSS
  assets/         # optional images, audio, models, etc.
```

Replace the provided test page and add any dependencies inside this directory. Use relative paths (e.g. `./scripts/game.js` or `./assets/player.png`). Gradle packages the contents of this directory into the APK's assets directly, for both local and CI builds. The entry is loaded via `https://appassets.androidplatform.net/assets/game.html` using AndroidX WebViewAssetLoader; it is a local virtual URL, not a website. The workflow checks that the packaged entry matches the source file byte for byte.

The app has one fullscreen WebView, JavaScript, DOM storage (including localStorage), hardware acceleration and standard Web APIs supported by the device's Android System WebView. Device rotation is handled without recreating the activity; orientation is not locked. Audio playback requires a user gesture. In-game progress should be explicitly saved to localStorage or IndexedDB; WebView state restoration does not guarantee restoration of JavaScript runtime state after process death.

This wrapper intentionally has no Internet permission and blocks external navigation/requests. Bundle libraries (e.g. Phaser), fonts and all game assets locally rather than relying on a CDN. It does not expose any JavaScript-to-native bridge, file chooser, or native camera/microphone permissions. Game changes require rebuilding and installing the APK. WebGL, media codecs and other advanced APIs depend on device hardware and installed WebView version.


## Supported Android versions

- Minimum: Android 9 (API 28).
- Compile and target: Android 16 (API 36).
- One APK for API 28–36 and potentially newer Android versions; no `maxSdkVersion` is set.
- Android Gradle Plugin 9.5.1, Gradle 9.6.0, JDK 17, SDK Build Tools 36.0.0 (AGP's documented default), AndroidX AppCompat 1.7.1, AndroidX WebKit 1.15.0.
- Java 17 language level. New Android/Java runtime APIs still need API guards or appropriate desugaring when adding new code; do not assume every Java 17 API is available on API 28.

API 37 is not required to install on Android 17: the APK has no maximum SDK restriction. Runtime compatibility with Android 17 still needs device testing. The CI uses API 36 because the previous runner could not resolve `platforms;android-37`.

## Build online (no local SDK needed)

1. Extract this ZIP and copy the project contents (including `.github`) into your GitHub repository. Commit and push to `main` or your desired branch. Do not overwrite an existing `.git` directory.
2. In GitHub open **Actions → build → Run workflow** and choose your branch.
3. Leave `publish_release` enabled to create a GitHub Release, or disable it to build without publishing.
4. Open the workflow run. The `android-release-apk` artifact contains `example.apk` and its SHA-256 checksum. The same files appear under **Releases** when publication is enabled.
5. The workflow also runs release lint and any existing JVM unit tests, verifies the APK signature, and uploads reports. The workflow runs only when manually dispatched; pushes and pull requests do not trigger builds.

The workflow uses a dedicated release job with `contents: write`; the build job only needs read access. If publishing is blocked by repository/organization policy, check Actions permissions. The APK remains downloadable from the build artifact.

## Gradle Wrapper migration

The supplied archive originally contained a Gradle 2.10 wrapper JAR with settings for Gradle 6.5. Its SHA-256 matches the official Gradle 2.10 checksum. The wrapper properties now pin Gradle 9.6.0 and its official distribution SHA-256. Because this editing environment could not download the new binary, the original bootstrap JAR and launcher scripts remain (the Unix script now has LF line endings and executable mode).

GitHub Actions installs Gradle 9.6.0 independently, generates the official current wrapper, verifies its JAR checksum, and uses that regenerated wrapper for the actual build. Download `updated-gradle-wrapper` from the first workflow run and replace the corresponding `gradlew`, `gradlew.bat`, and `gradle/wrapper/` files in your repository, preserving their directory structure. Commit the replacement; on Unix run `chmod +x gradlew`. This is recommended before local development or Android Studio sync.

Alternatively, with Gradle 9.6.0 installed locally, run the following in the project root:

```sh
gradle wrapper --gradle-version 9.6.0 --distribution-type bin --gradle-distribution-sha256-sum bbaeb2fef8710818cf0e261201dab964c572f92b942812df0c3620d62a529a01
```

## Local build (optional)

Install JDK 17 and Android SDK command-line tools, set `JAVA_HOME` and `ANDROID_HOME`, and accept the SDK licenses. Install the SDK components:

```sh
sdkmanager --licenses
sdkmanager "platforms;android-36" "build-tools;36.0.0" "platform-tools"
```

After the wrapper migration, on Linux/macOS:

```sh
./gradlew :app:lintRelease :app:testDebugUnitTest :app:assembleRelease
```

On Windows PowerShell:

```powershell
.\gradlew.bat :app:lintRelease :app:testDebugUnitTest :app:assembleRelease
```

APK: `app/build/outputs/apk/release/app-release.apk`. Android Studio requires a version supporting API 36 and AGP 9.5.1.

## Signing and validation

The original application ID and original public debug keystore are intentionally preserved for sample APK upgrade compatibility. Version code is increased to 3 (version 1.2). Both debug and sample release use the same public key. It is an old 1024-bit RSA key: **never use it for production or Google Play**. Create a private production signing key, keep its credentials in secrets, and configure separate release signing before distribution. Changing signing keys normally prevents in-place upgrades of an already installed APK signed with the old key.

The configured minimum SDK and lint checks do not prove runtime compatibility. Test a built APK on API 28 and API 36 (and newer versions when available), and ideally intermediate releases, before production use. This project has no pre-existing unit or instrumentation tests; the unit-test task is ready for future tests. No APK or emulator run was verified in the editing environment (SDK missing and network downloads unavailable). The old `tutorial.mp4` is retained as historical material; follow this README for the current workflow.

## فارسی — راهنمای استفاده

این پروژه یک پوستهٔ Java با WebView تمام‌صفحه است که فقط فایل HTML بازی را اجرا می‌کند. فایل ورودی در مسیر `game.html/game.html` (داخل پوشه‌ای به نام `game.html` در ریشهٔ مخزن) قرار دارد. فایل نمونه را با بازی خود جایگزین کنید و فایل‌های JavaScript، CSS، تصاویر، صدا و سایر وابستگی‌ها را در همین پوشه قرار دهید. از مسیر نسبی استفاده کنید. Gradle تمام محتویات این پوشه را هنگام ساخت APK بسته‌بندی می‌کند و Workflow صحت فایل ورودی داخل APK را بررسی می‌کند. برنامه آفلاین است؛ کتابخانه‌ها را به جای CDN داخل پوشه بگذارید. JavaScript و localStorage فعال هستند و جهت صفحه قفل نشده است. برای هر تغییر بازی، APK را دوباره بسازید. حداقل نسخهٔ اندروید ۹ (API 28) و SDK هدف اندروید ۱۶ (API 36) است. برای ساخت APK روی گیت‌هاب نیازی به نصب Android Studio یا SDK روی کامپیوتر شخصی ندارید.

1. فایل‌های پروژه، از جمله پوشهٔ مخفی `.github` را در مخزن خود کپی و Push کنید. پوشهٔ `.git` مخزن فعلی خود را تغییر ندهید.
2. در GitHub وارد Actions شوید و Workflow با نام `build` را انتخاب کنید. ساخت فقط به‌صورت دستی انجام می‌شود؛ Push و Pull Request باعث اجرای خودکار Workflow نمی‌شوند.
3. گزینهٔ Run workflow را بزنید و شاخه را انتخاب کنید. گزینهٔ `publish_release` به‌صورت پیش‌فرض فعال است.
4. بعد از موفقیت Build، فایل `example.apk` را از بخش Releases یا Artifacts همان اجرا دریافت کنید.
5. از Artifact با نام `updated-gradle-wrapper` نیز فایل‌های Wrapper رسمی جدید را دریافت و جایگزین فایل‌های متناظر پروژه کنید و تغییرات را Commit کنید. به علت محدودیت دسترسی شبکه در محیط ویرایش، این فایل باینری به‌صورت خودکار در Workflow تولید می‌شود.

امضای APK با کلید عمومی آزمایشی قبلی حفظ شده است و برای انتشار تجاری امن نیست. برای پروژه واقعی از کلید خصوصی و تنظیمات امضای مستقل استفاده کنید. اجرای واقعی Build و تست روی دستگاه در محیط ویرایش ممکن نبود؛ نخستین اجرای Actions نتیجهٔ واقعی کامپایل را مشخص می‌کند.

## References

- https://developer.android.com/about/versions/16/setup-sdk
- https://developer.android.com/build/releases/agp-9-5-0-release-notes
- https://developer.android.com/jetpack/androidx/releases/appcompat
- https://gradle.org/release-checksums/
- https://github.com/gradle/actions/blob/main/docs/setup-gradle.md
- https://cli.github.com/manual/gh_release_create

- https://developer.android.com/develop/ui/views/layout/webapps/load-local-content
- https://developer.android.com/jetpack/androidx/releases/webkit
