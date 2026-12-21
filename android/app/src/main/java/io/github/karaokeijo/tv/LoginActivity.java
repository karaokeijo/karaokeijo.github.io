package io.github.karaokeijo.tv;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.KeyEvent;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/** Tela de login do Google/YouTube. Os cookies ficam no app e o player do karaokê passa a usar a conta (Premium sem anúncios). */
public class LoginActivity extends Activity {

    static final String LOGIN_URL = "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2F";

    private WebView web;

    /** O Google recusa login em "navegador embutido"; o app se apresenta como o Chrome comum do Android. */
    static String chromeUserAgent(String ua) {
        return ua.replace("; wv)", ")").replaceAll("Version/[0-9.]+ ", "");
    }

    static boolean loggedIn() {
        String c = CookieManager.getInstance().getCookie("https://www.youtube.com");
        return c != null && (c.contains("LOGIN_INFO=") || c.contains("SAPISID="));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        web.setBackgroundColor(Color.WHITE);
        setContentView(web);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setUserAgentString(chromeUserAgent(s.getUserAgentString()));

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return false;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                // voltou pro YouTube já com a conta: login feito
                if (url != null && url.contains("youtube.com") && loggedIn()) done();
            }
        });
        web.loadUrl(LOGIN_URL);
        web.requestFocus();
    }

    private void done() {
        CookieManager.getInstance().flush();
        setResult(RESULT_OK);
        finish();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (web.canGoBack()) { web.goBack(); return true; }
            done();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }
}
