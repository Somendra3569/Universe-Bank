package com.universe.bank;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.lang.ref.WeakReference;

public class MainActivity extends Activity {
    private static final int ASK_ALERTS = 1;
    private static WeakReference<MainActivity> open = new WeakReference<>(null);
    private WebView web;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);          // balances, name, theme, lists
        s.setAllowFileAccess(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMediaPlaybackRequiresUserGesture(false);

        web.setWebViewClient(new WebViewClient());   // keep navigation inside the app
        web.setBackgroundColor(0xFF120A24);
        web.addJavascriptInterface(new Bridge(), "UBNative");

        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE);

        web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onStart() {
        super.onStart();
        Abundance.clearShown(this);   // opened: the app now shows what was waiting
    }

    @Override
    protected void onResume() {
        super.onResume();
        open = new WeakReference<>(this);
        refresh();
    }

    @Override
    protected void onPause() {
        open.clear();
        super.onPause();
    }

    static void refreshIfOpen() {
        MainActivity a = open.get();
        if (a != null) a.refresh();
    }

    private void refresh() {
        web.evaluateJavascript("window.ubRefresh&&ubRefresh()", null);
    }

    private boolean mustAsk() {
        return Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED;
    }

    private void turnOn() {
        Abundance.setOn(this, true);
        if (mustAsk()) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, ASK_ALERTS);
        } else {
            Abundance.arrive(this);     // the first one, straight away
            refresh();
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != ASK_ALERTS) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            Abundance.arrive(this);
        }
        refresh();
    }

    /** What index.html can call, as window.UBNative. */
    private class Bridge {
        @JavascriptInterface
        public String state() {
            return Abundance.state(MainActivity.this);
        }

        @JavascriptInterface
        public String drain() {
            return Abundance.drain(MainActivity.this);
        }

        @JavascriptInterface
        public void setAlerts(boolean on) {
            runOnUiThread(() -> {
                if (on) {
                    turnOn();
                } else {
                    Abundance.setOn(MainActivity.this, false);
                    refresh();
                }
            });
        }

        @JavascriptInterface
        public void test() {
            runOnUiThread(() -> {
                Abundance.arrive(MainActivity.this);
                refresh();
            });
        }

        @JavascriptInterface
        public void openSettings() {
            runOnUiThread(() -> {
                Intent i = new Intent();
                if (Build.VERSION.SDK_INT >= 26) {
                    i.setAction(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                } else {
                    i.setAction(Settings.ACTION_SETTINGS);
                }
                startActivity(i);
            });
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
