package io.github.karaokeijo.tv;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

/** Abre o Karaokeijo em tela cheia. Todo o app vem do site, então cada mudança no site já aparece aqui. */
public class MainActivity extends Activity {

    private static final String HOME = "https://karaokeijo.github.io/";
    private static final String HOST = "karaokeijo.github.io";

    private WebView web;
    private FrameLayout root;
    private View fullscreenView;
    private WebChromeClient.CustomViewCallback fullscreenCallback;
    private WebChromeClient chrome;
    private static final int LOGIN_REQUEST = 7;

    private static final String OFFLINE_PAGE =
        "<!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width'>"
        + "<style>body{margin:0;height:100vh;display:flex;align-items:center;justify-content:center;background:#141414;color:#fff4d6;font-family:sans-serif;text-align:center}"
        + "h1{font-size:40px;font-weight:600;margin:0 0 12px}p{font-size:22px;color:#bdb5a0;margin:0 0 32px}"
        + "button{font:inherit;font-size:22px;font-weight:600;background:#f5bf00;color:#141414;border:0;border-radius:10px;padding:16px 32px}"
        + "button:focus{outline:3px solid #fff4d6;outline-offset:4px}</style></head><body><div>"
        + "<h1>Sem conexão</h1><p>Confira o Wi-Fi da TV. O app tenta de novo sozinho.</p>"
        + "<button id='b' autofocus onclick=\"location.href='" + HOME + "'\">Tentar agora</button>"
        + "<p style='font-size:14px;margin-top:24px;opacity:.6'>%ERRO%</p></div>"
        + "<script>document.getElementById('b').focus();setTimeout(function(){location.href='" + HOME + "'},8000)</script></body></html>";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#141414"));
        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#141414"));
        root.addView(web, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        hideSystemBars();

        // mais leve em projetores e TVs fracas
        web.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);

        // cookies do YouTube valem dentro do player do karaokê (conta e Premium)
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);
        web.addJavascriptInterface(new Bridge(), "KaraokeijoTV");

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setUserAgentString(s.getUserAgentString() + " KaraokeijoTV/1");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if (HOST.equals(u.getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
                return true;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) {
                    String why = "";
                    if (Build.VERSION.SDK_INT >= 23) why = error.getErrorCode() + " " + error.getDescription();
                    why = why.replace("<", "").replace(">", "") + " · " + request.getUrl().getPath();
                    view.loadDataWithBaseURL(HOME, OFFLINE_PAGE.replace("%ERRO%", why), "text/html", "utf-8", null);
                }
            }
        });

        chrome = new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (fullscreenView != null) { callback.onCustomViewHidden(); return; }
                fullscreenView = view;
                fullscreenCallback = callback;
                root.addView(view, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                web.setVisibility(View.GONE);
            }

            @Override
            public void onHideCustomView() {
                if (fullscreenView == null) return;
                root.removeView(fullscreenView);
                fullscreenView = null;
                web.setVisibility(View.VISIBLE);
                if (fullscreenCallback != null) fullscreenCallback.onCustomViewHidden();
                fullscreenCallback = null;
                web.requestFocus();
            }
        };
        web.setWebChromeClient(chrome);

        if (savedInstanceState != null) web.restoreState(savedInstanceState);
        else web.loadUrl(HOME);
        web.requestFocus();
    }

    /** Funções que o site chama dentro do app (window.KaraokeijoTV) */
    private class Bridge {
        @JavascriptInterface
        public void openYouTubeLogin() {
            runOnUiThread(() -> startActivityForResult(new Intent(MainActivity.this, LoginActivity.class), LOGIN_REQUEST));
        }

        @JavascriptInterface
        public boolean youtubeLoggedIn() {
            return LoginActivity.loggedIn();
        }

        @JavascriptInterface
        public void youtubeLogout() {
            runOnUiThread(() -> {
                CookieManager.getInstance().removeAllCookies(null);
                CookieManager.getInstance().flush();
            });
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == LOGIN_REQUEST) {
            web.evaluateJavascript("window.__ytLoginDone && window.__ytLoginDone()", null);
        }
    }

    private void hideSystemBars() {
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemBars();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        // "Voltar" do controle: o site fecha o que estiver aberto; se não houver nada aberto, sai do app
        if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP) {
                if (fullscreenView != null) { chrome.onHideCustomView(); return true; }
                web.evaluateJavascript("(window.__tvBack && window.__tvBack()) ? 1 : 0", value -> {
                    if (!"1".equals(value)) finish();
                });
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }

    @Override
    protected void onPause() { super.onPause(); web.onPause(); }

    @Override
    protected void onResume() { super.onResume(); web.onResume(); hideSystemBars(); }

    @Override
    protected void onDestroy() {
        if (web != null) { root.removeView(web); web.destroy(); }
        super.onDestroy();
    }
}
