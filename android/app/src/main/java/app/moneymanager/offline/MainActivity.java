package app.moneymanager.offline;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsetsController;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;

/** Shows the bundled web app and gives it the few phone features a web page can't have. */
public class MainActivity extends Activity {
    // Entries are stored under this address. Changing it would make existing entries disappear.
    // The domain is reserved by Google for in-app files; nothing is ever fetched from it.
    private static final String HOST = "appassets.androidplatform.net", HOME = "https://" + HOST + "/index.html";
    private static final int ASK_SMS = 1, SAVE = 2, OPEN = 3, MAX_IMPORT = 5_000_000;
    private static WeakReference<MainActivity> live = new WeakReference<>(null);

    private WebView web;
    private FrameLayout root;
    private String toSave;
    private int openId;

    static void pendingChanged() {
        MainActivity a = live.get();
        if (a != null) a.runOnUiThread(() -> a.js("refresh()"));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        // Keep balances out of the recent-apps preview.
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false);
        if (state == null) openId = getIntent().getIntExtra("suggestion", 0);

        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.ground));
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        web.addJavascriptInterface(new Bridge(), "MoneyNative");
        web.setWebViewClient(new LocalOnly());

        root = new FrameLayout(this);
        root.setBackgroundColor(getColor(R.color.ground));
        root.addView(web);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            pad(v, in);
            return in.consumeSystemWindowInsets();
        });
        setContentView(root);
        live = new WeakReference<>(this);
        web.loadUrl(HOME);
    }

    /** Keeps the page clear of the status bar, navigation bar and keyboard. */
    private static void pad(View v, WindowInsets in) {
        if (Build.VERSION.SDK_INT >= 30) {
            Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            v.setPadding(i.left, i.top, i.right, i.bottom);
        } else {
            v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(),
                    in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
        }
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        openId = i.getIntExtra("suggestion", 0);
        js("refresh()");
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        js("refresh()");
    }

    @Override
    protected void onPause() {
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (live.get() == this) live.clear();
        web.destroy();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("!!(window.moneyApp&&moneyApp.back())", handled -> {
            if (!"true".equals(handled)) moveTaskToBack(true);
        });
    }

    private void js(String call) {
        web.evaluateJavascript("window.moneyApp&&moneyApp." + call, null);
    }

    private boolean has(String permission) {
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        if (code != ASK_SMS) return;
        boolean ok = has(Manifest.permission.RECEIVE_SMS);
        Pending.setEnabled(this, ok);
        js("smsAnswer(" + ok + ")");
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        Uri uri = result == RESULT_OK && data != null ? data.getData() : null;
        if (code == SAVE) {
            String text = toSave;
            toSave = null;
            if (uri == null) return;
            // If Android restarted the app while the picker was open, the text is gone.
            if (text == null) { js("saved(false)"); return; }
            try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                out.write(text.getBytes(StandardCharsets.UTF_8));
                js("saved(true)");
            } catch (IOException | RuntimeException e) {
                js("saved(false)");
            }
        } else if (code == OPEN && uri != null) {
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] b = new byte[16384];
                for (int n; (n = in.read(b)) > 0; ) {
                    buf.write(b, 0, n);
                    if (buf.size() > MAX_IMPORT) { js("imported(null)"); return; }
                }
                js("imported(" + JSONObject.quote(new String(buf.toByteArray(), StandardCharsets.UTF_8)) + ")");
            } catch (IOException | RuntimeException e) {
                js("imported(null)");
            }
        }
    }

    private void launch(Intent i, int code) {
        try {
            startActivityForResult(i, code);
        } catch (ActivityNotFoundException e) {
            js(code == SAVE ? "saved(false)" : "imported(null)");
        }
    }

    /** Serves the bundled files and refuses everything else. */
    private final class LocalOnly extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if ("blob".equals(u.getScheme()) || "data".equals(u.getScheme())) return null;
            // Sync requests go to the network. The page's Content-Security-Policy decides which
            // server they may reach; pages can never be opened from anywhere else.
            if ("https".equals(u.getScheme()) && !HOST.equals(u.getHost()) && !r.isForMainFrame()) return null;
            String path = u.getPath() == null ? "" : u.getPath().replaceFirst("^/", "");
            if (HOST.equals(u.getHost()) && !path.contains("..")) {
                try {
                    return new WebResourceResponse(type(path), path.endsWith(".html") ? "utf-8" : null, getAssets().open(path));
                } catch (IOException notBundled) {
                    // Falls through to "not found".
                }
            }
            return new WebResourceResponse("text/plain", "utf-8", 404, "Not found", null, new ByteArrayInputStream(new byte[0]));
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            return !HOME.equals(r.getUrl().toString());
        }

        private String type(String path) {
            if (path.endsWith(".html")) return "text/html";
            if (path.endsWith(".woff2")) return "font/woff2";
            if (path.endsWith(".png")) return "image/png";
            return "application/manifest+json";
        }
    }

    /** Called from index.html. Methods run on a background thread. */
    private final class Bridge {
        @JavascriptInterface
        public String pending() {
            return Pending.all(MainActivity.this).toString();
        }

        @JavascriptInterface
        public void resolve(int id) {
            Pending.remove(MainActivity.this, id);
            getSystemService(NotificationManager.class).cancel(id);
        }

        /** The suggestion whose notification was tapped, once. */
        @JavascriptInterface
        public int takeOpenId() {
            int id = openId;
            openId = 0;
            return id;
        }

        @JavascriptInterface
        public String smsState() throws JSONException {
            NotificationManager nm = getSystemService(NotificationManager.class);
            return new JSONObject()
                    .put("on", Pending.enabled(MainActivity.this) && has(Manifest.permission.RECEIVE_SMS))
                    .put("alerts", nm.areNotificationsEnabled()).toString();
        }

        @JavascriptInterface
        public void setSms(boolean on) {
            runOnUiThread(() -> {
                if (!on) {
                    Pending.setEnabled(MainActivity.this, false);
                    js("refresh()");
                } else {
                    requestPermissions(Build.VERSION.SDK_INT >= 33
                            ? new String[]{Manifest.permission.RECEIVE_SMS, Manifest.permission.POST_NOTIFICATIONS}
                            : new String[]{Manifest.permission.RECEIVE_SMS}, ASK_SMS);
                }
            });
        }

        @JavascriptInterface
        public void openSettings() {
            runOnUiThread(() -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", getPackageName(), null))));
        }

        @JavascriptInterface
        public void save(String name, String text) {
            runOnUiThread(() -> {
                toSave = text;
                launch(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType(name.endsWith(".csv") ? "text/csv" : "application/json")
                        .putExtra(Intent.EXTRA_TITLE, name), SAVE);
            });
        }

        /** The page's theme, which can differ from the phone's when chosen in Settings. */
        @JavascriptInterface
        public void theme(boolean dark) {
            runOnUiThread(() -> {
                int ground = dark ? 0xFF11100F : 0xFFFAF9F7;
                root.setBackgroundColor(ground);
                web.setBackgroundColor(ground);
                getWindow().setStatusBarColor(ground);
                getWindow().setNavigationBarColor(ground);
                if (Build.VERSION.SDK_INT >= 30) {
                    int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    getWindow().getInsetsController().setSystemBarsAppearance(dark ? 0 : light, light);
                } else {
                    View d = getWindow().getDecorView();
                    int light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | (Build.VERSION.SDK_INT >= 27 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
                    d.setSystemUiVisibility(dark ? d.getSystemUiVisibility() & ~light : d.getSystemUiVisibility() | light);
                }
            });
        }

        @JavascriptInterface
        public void pick() {
            runOnUiThread(() -> launch(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), OPEN));
        }
    }
}
