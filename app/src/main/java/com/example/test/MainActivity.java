package com.example.test;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.view.View;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import com.example.test.ads.AdBridge;
import com.example.test.ads.AdManager;
import com.example.test.market.MarketBridge;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.webkit.WebViewAssetLoader;

import java.io.ByteArrayInputStream;
import java.util.Collections;
import java.util.Locale;

/** A single-screen, offline HTML game host. */
public class MainActivity extends AppCompatActivity {
    private static final String ASSET_HOST = "appassets.androidplatform.net";
    private static final String ENTRY_URL = "https://" + ASSET_HOST + "/assets/game.html";
    private WebView webView;
    private AdManager ads;
    private AdBridge bridge;
    private MarketBridge market;

    @SuppressLint("SetJavaScriptEnabled") // Only trusted, bundled game content is loaded.
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });

        webView = new WebView(this);
        webView.setBackgroundColor(Color.BLACK);
        root.addView(webView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        FrameLayout host = new FrameLayout(this);
        root.addView(host, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        host.setVisibility(View.GONE);
        setContentView(root);
        ViewCompat.requestApplyInsets(root);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportMultipleWindows(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setSupportZoom(false);
        webView.setOverScrollMode(WebView.OVER_SCROLL_NEVER);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setVerticalScrollBarEnabled(false);
        WebView.setWebContentsDebuggingEnabled(false);

        WebViewAssetLoader.AssetsPathHandler assets =
                new WebViewAssetLoader.AssetsPathHandler(this);
        WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", path -> {
                    WebResourceResponse response = assets.handle(path);
                    // Ensure common HTML game formats have usable MIME types.
                    if (response != null) {
                        String name = path.toLowerCase(Locale.ROOT);
                        if (name.endsWith(".js") || name.endsWith(".mjs")) {
                            response.setMimeType("text/javascript");
                        } else if (name.endsWith(".wasm")) {
                            response.setMimeType("application/wasm");
                        } else if (name.endsWith(".json")) {
                            response.setMimeType("application/json");
                        } else if (name.endsWith(".glb")) {
                            response.setMimeType("model/gltf-binary");
                        } else if (name.endsWith(".gltf")) {
                            response.setMimeType("model/gltf+json");
                        }
                    }
                    return response;
                })
                .build();
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (isLocalAsset(request.getUrl())) {
                    WebResourceResponse response = loader.shouldInterceptRequest(request.getUrl());
                    if (response != null) return response;
                }
                // Never fall back to a network request for an unknown asset or URL.
                return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found",
                        Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
            }

            @Override public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                if (bridge != null) bridge.reset();
                if (market != null) market.reset();
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !isLocalAsset(request.getUrl());
            }
        });
        webView.setWebChromeClient(new WebChromeClient());
        ads = new AdManager(this, host);
        bridge = new AdBridge(webView, ads);
        bridge.install();
        market = new MarketBridge(this, webView, ads);
        market.install();
        // Automatic helper injection on WebView versions that support document-start.
        // Explicit script tag also works on older supported WebViews.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            for (String helper : new String[]{"ads.js", "market.js"}) try (InputStream in = getAssets().open("__bridge/"+helper)) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[4096]; int n;
                while ((n = in.read(chunk)) != -1) buffer.write(chunk, 0, n);
                WebViewCompat.addDocumentStartJavaScript(webView, buffer.toString("UTF-8"),
                    Collections.singleton("https://" + ASSET_HOST));
            } catch (java.io.IOException ex) { android.util.Log.e("Game", "Cannot read bridge helper", ex); }
        }

        webView.loadUrl(ENTRY_URL);
        enterImmersiveMode();
    }

    private static boolean isLocalAsset(Uri uri) {
        String path = uri.getPath();
        return "https".equalsIgnoreCase(uri.getScheme())
                && ASSET_HOST.equalsIgnoreCase(uri.getHost())
                && uri.getUserInfo() == null
                && (uri.getPort() == -1 || uri.getPort() == 443)
                && path != null && path.startsWith("/assets/");
    }

    private void enterImmersiveMode() {
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(
                getWindow(), getWindow().getDecorView());
        controller.setSystemBarsBehavior(
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        controller.hide(WindowInsetsCompat.Type.systemBars());
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) enterImmersiveMode();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (webView != null) webView.saveState(outState);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onPause() {
        if (market != null) market.foreground(false);
        if (ads != null) ads.setForeground(false);
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
        if (ads != null) ads.setForeground(true);
        if (market != null) market.foreground(true);
    }

    @Override
    protected void onDestroy() {
        if (market != null) market.dispose();
        if (bridge != null) bridge.dispose();
        if (ads != null) ads.destroy();
        if (webView != null) {
            webView.stopLoading();
            if (webView.getParent() instanceof android.view.ViewGroup) {
                ((android.view.ViewGroup) webView.getParent()).removeView(webView);
            }
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
