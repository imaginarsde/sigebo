package ar.com.imaginar.sigebo;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.content.res.Configuration;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    private static final String START_URL = "https://guiabosques.imaginar.com.ar/login";

    private FrameLayout root;
    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        forceDesktopDensity();

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(10, 22, 17));
        setContentView(root);

        try {
            createWebView();
        } catch (Throwable t) {
            showNativeError("No se pudo iniciar SIGEBO", t);
        }

        immersive();
    }

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    private void createWebView() {
        webView = new WebView(this);
        webView.setBackgroundColor(Color.rgb(10, 22, 17));
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setLongClickable(false);
        webView.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                return true;
            }
        });

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        // Forzar comportamiento de navegador de escritorio.
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setTextZoom(100);
        settings.setLayoutAlgorithm(WebSettings.LayoutAlgorithm.NORMAL);
        webView.setInitialScale(100);
        settings.setUserAgentString(
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/60.0.3112.116 Safari/537.36"
        );
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);

        if (Build.VERSION.SDK_INT >= 17) {
            settings.setMediaPlaybackRequiresUserGesture(false);
        }

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= 21) {
            cookies.setAcceptThirdPartyCookies(webView, true);
        }

        webView.addJavascriptInterface(new RetryBridge(), "SIGEBOAndroid");

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage message) {
                return true;
            }
        });

        webView.setWebViewClient(new WebViewClient() {

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (Build.VERSION.SDK_INT >= 21 && request != null) {
                    Uri uri = request.getUrl();
                    if (uri == null) return true;
                    String scheme = uri.getScheme();
                    return !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme));
                }
                return false;
            }

            @SuppressWarnings("deprecation")
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url == null) return true;
                return !(url.startsWith("https://") || url.startsWith("http://"));
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (Build.VERSION.SDK_INT >= 23 && request != null && request.isForMainFrame()) {
                    String description = error == null ? "No se pudo conectar." : String.valueOf(error.getDescription());
                    showConnectionError(description);
                }
            }

            @SuppressWarnings("deprecation")
            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                if (Build.VERSION.SDK_INT < 23) {
                    showConnectionError(description == null ? "No se pudo conectar." : description);
                }
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                if (handler != null) handler.cancel();
                showConnectionError("No se pudo validar la conexión segura con SIGEBO.");
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);

                forceDesktopViewport(view);

                if (Build.VERSION.SDK_INT >= 21) {
                    CookieManager.getInstance().flush();
                }
                immersive();
            }
        });

        root.addView(
                webView,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                )
        );

        loadSigebo();
    }

    private void loadSigebo() {
        if (webView != null) {
            webView.loadUrl(START_URL);
        }
    }

    @SuppressWarnings("deprecation")
    private void forceDesktopDensity() {
        try {
            DisplayMetrics realMetrics = new DisplayMetrics();
            getWindowManager().getDefaultDisplay().getRealMetrics(realMetrics);

            int physicalWidth = Math.max(realMetrics.widthPixels, realMetrics.heightPixels);
            int physicalHeight = Math.min(realMetrics.widthPixels, realMetrics.heightPixels);

            DisplayMetrics metrics = getResources().getDisplayMetrics();
            metrics.density = 1.0f;
            metrics.scaledDensity = 1.0f;
            metrics.densityDpi = DisplayMetrics.DENSITY_MEDIUM;

            Configuration configuration = new Configuration(getResources().getConfiguration());
            configuration.densityDpi = DisplayMetrics.DENSITY_MEDIUM;
            configuration.screenWidthDp = physicalWidth;
            configuration.screenHeightDp = physicalHeight;
            configuration.smallestScreenWidthDp = physicalHeight;

            getResources().updateConfiguration(configuration, metrics);
        } catch (Throwable ignored) {
        }
    }

    private void forceDesktopViewport(WebView view) {
        if (view == null) return;

        String js =
                "(function(){" +
                "try{" +
                "var targetWidth=1440;" +
                "var currentWidth=Math.max(window.innerWidth||0,document.documentElement.clientWidth||0,1);" +
                "var scale=Math.min(1,currentWidth/targetWidth);" +
                "var meta=document.querySelector('meta[name=viewport]');" +
                "if(!meta){meta=document.createElement('meta');meta.name='viewport';document.head.appendChild(meta);}" +
                "meta.setAttribute('content','width='+targetWidth+', initial-scale='+scale+', maximum-scale='+scale+', user-scalable=no');" +
                "document.documentElement.style.minWidth=targetWidth+'px';" +
                "if(document.body){document.body.style.minWidth=targetWidth+'px';}" +
                "}catch(e){}" +
                "})();";

        if (Build.VERSION.SDK_INT >= 19) {
            view.evaluateJavascript(js, null);
        } else {
            view.loadUrl("javascript:" + js);
        }
    }

    private void showConnectionError(String detail) {
        if (webView == null) return;

        String safe = detail == null ? "Sin conexión." :
                detail.replace("&", "&amp;")
                      .replace("<", "&lt;")
                      .replace(">", "&gt;");

        String html =
                "<!doctype html><html><head>" +
                "<meta name='viewport' content='width=device-width,initial-scale=1'>" +
                "<style>" +
                "html,body{margin:0;width:100%;height:100%;background:#0c261c;color:#fff;font-family:Arial,sans-serif}" +
                ".box{height:100%;display:flex;align-items:center;justify-content:center;text-align:center;padding:40px;box-sizing:border-box}" +
                ".card{max-width:720px}" +
                "h1{font-size:42px;margin:0 0 18px}p{font-size:22px;line-height:1.45;color:#d9e8e1}" +
                "button{margin-top:22px;border:0;border-radius:14px;padding:18px 34px;font-size:22px;font-weight:bold;background:#20a96b;color:white}" +
                "</style></head><body><div class='box'><div class='card'>" +
                "<h1>SIGEBO</h1>" +
                "<p>No fue posible cargar el sistema.</p>" +
                "<p>" + safe + "</p>" +
                "<button onclick='SIGEBOAndroid.retry()'>REINTENTAR</button>" +
                "</div></div></body></html>";

        webView.loadDataWithBaseURL(
                "https://guiabosques.imaginar.com.ar/",
                html,
                "text/html",
                "UTF-8",
                null
        );
    }

    private class RetryBridge {
        @JavascriptInterface
        public void retry() {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    loadSigebo();
                }
            });
        }
    }

    private void showNativeError(String title, Throwable t) {
        TextView view = new TextView(this);
        view.setTextColor(Color.WHITE);
        view.setBackgroundColor(Color.rgb(125, 28, 28));
        view.setTextSize(20f);
        view.setGravity(Gravity.CENTER);
        view.setPadding(40, 40, 40, 40);
        view.setText(
                title + "\n\n" +
                t.getClass().getName() + "\n" +
                String.valueOf(t.getMessage())
        );

        root.removeAllViews();
        root.addView(
                view,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                )
        );
    }

    @SuppressWarnings("deprecation")
    private void immersive() {
        try {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
                    View.SYSTEM_UI_FLAG_FULLSCREEN |
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            );
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) immersive();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
        immersive();
    }

    @Override
    protected void onPause() {
        if (Build.VERSION.SDK_INT >= 21) {
            CookieManager.getInstance().flush();
        }
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            immersive();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            root.removeView(webView);
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
