package com.somendraadithya.infinitymoney;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;

import java.lang.ref.WeakReference;

public class MainActivity extends Activity {
    private static final int ASK_ALERTS = 1;
    private static WeakReference<MainActivity> open = new WeakReference<>(null);
    private static WeakReference<MainActivity> alive = new WeakReference<>(null);
    private static final int GROUND = 0xFF160D08;
    private WebView web;
    private FrameLayout root;
    private Pro pro;
    private volatile String opening = "";     // the place a notification leads to

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (savedInstanceState == null) lead(getIntent());
        alive = new WeakReference<>(this);
        web = new WebView(this);
        root = new FrameLayout(this);
        root.setBackgroundColor(GROUND);
        pro = new Pro(this, () -> runOnUiThread(
                () -> web.evaluateJavascript("window.ubPro&&ubPro()", null)));
        root.addView(web);
        setContentView(root);
        fitBetweenBars();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);          // balances, name, theme, lists
        s.setAllowFileAccess(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMediaPlaybackRequiresUserGesture(false);

        web.setWebViewClient(new WebViewClient());   // keep navigation inside the app
        web.setBackgroundColor(Color.TRANSPARENT);
        web.addJavascriptInterface(new Bridge(), "UBNative");

        web.loadUrl("file:///android_asset/index.html");

        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        }
    }

    /** Android draws apps behind the system bars: keep the page clear of them and the keyboard. */
    private void fitBetweenBars() {
        if (Build.VERSION.SDK_INT < 30) return;     // older versions do this themselves
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets i = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsets.CONSUMED;
        });
    }

    private void lead(Intent i) {
        String place = i.getStringExtra("open");
        if (place != null) opening = place;
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        lead(i);
    }

    /** Back closes a sheet or returns Home inside the page, and otherwise leaves the app. */
    private void back() {
        web.evaluateJavascript("!!(window.ubBack&&ubBack())", handled -> {
            if (!"true".equals(handled)) finish();
        });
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
        Abundance.keepGoing(this);
        refresh();
        pro.check();
        Journal.schedule(this);
    }

    @Override
    protected void onPause() {
        open.clear();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (alive.get() == this) alive.clear();
        pro.close();
        super.onDestroy();
    }

    @Override
    protected void onStop() {
        super.onStop();
        AppIcon.apply(this);
    }

    /** Has the page draw the widgets again, also when the app is in the background. */
    static void drawWidgets() {
        MainActivity a = alive.get();
        if (a != null) a.runOnUiThread(
                () -> a.web.evaluateJavascript("window.ubWidgets&&ubWidgets()", null));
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
        public String health() {
            return Abundance.health(MainActivity.this);
        }

        /** The phone's own battery page for this app. */
        @JavascriptInterface
        public void openBattery() {
            runOnUiThread(() -> startActivity(new Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null))));
        }

        @JavascriptInterface
        public void test() {
            runOnUiThread(() -> {
                Abundance.arrive(MainActivity.this);
                refresh();
            });
        }

        @JavascriptInterface
        public String widgets(boolean all) {
            return Widgets.wanted(MainActivity.this, all);
        }

        @JavascriptInterface
        public void putWidget(String key, String id, int count, int i, String picture) {
            Widgets.put(MainActivity.this, key, count, i, picture);
        }

        @JavascriptInterface
        public void widgetsDone() {
            Widgets.refresh(MainActivity.this);
        }

        @JavascriptInterface
        public void addWidget(String id) {
            runOnUiThread(() -> {
                if (!Widgets.add(MainActivity.this, id)) {
                    Toast.makeText(MainActivity.this, "Hold an empty spot on your home screen, "
                            + "choose Widgets, then Infinity Money.", Toast.LENGTH_LONG).show();
                }
            });
        }

        /** Where a tapped notification or widget leads, once. */
        @JavascriptInterface
        public String opening() {
            String place = opening;
            opening = "";
            return place;
        }

        @JavascriptInterface
        public boolean journal() {
            return Journal.isOn(MainActivity.this);
        }

        @JavascriptInterface
        public void setJournal(boolean on) {
            Journal.setOn(MainActivity.this, on);
        }

        @JavascriptInterface
        public void wroteToday() {
            Journal.written(MainActivity.this);
        }

        /** Keeps the screen on during a meditation. */
        @JavascriptInterface
        public void keepAwake(boolean on) {
            runOnUiThread(() -> web.setKeepScreenOn(on));
        }

        @JavascriptInterface
        public String proState() {
            return pro.state();
        }

        @JavascriptInterface
        public void buyPro() {
            runOnUiThread(pro::buy);
        }

        @JavascriptInterface
        public void restorePro() {
            runOnUiThread(pro::check);
        }

        /** A JSON list of lines to use in the hourly alerts; empty for the standard text. */
        @JavascriptInterface
        public void setWords(String lines) {
            Abundance.setWords(MainActivity.this, lines);
        }

        @JavascriptInterface
        public void share(String text) {
            runOnUiThread(() -> startActivity(Intent.createChooser(
                    new Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, text), null)));
        }

        /** Applied when the app is left. */
        @JavascriptInterface
        public void setIcon(String colour) {
            AppIcon.choose(MainActivity.this, colour);
        }

        /** The page's theme colour, shown behind the system bars. */
        @JavascriptInterface
        public void setGround(String hex) {
            runOnUiThread(() -> root.setBackgroundColor(Color.parseColor(hex)));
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

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {      // Android 12 and older
        back();
    }
}
