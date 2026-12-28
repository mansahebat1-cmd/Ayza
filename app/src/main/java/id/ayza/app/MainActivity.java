package id.ayza.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.view.Window;

import java.lang.ref.WeakReference;

public class MainActivity extends Activity {
    private static WeakReference<MainActivity> activeActivity = new WeakReference<>(null);
    private WebView webView;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        activeActivity = new WeakReference<>(this);
        Window w = getWindow();
        w.setStatusBarColor(Color.BLACK);
        w.setNavigationBarColor(Color.BLACK);

        webView = new WebView(this);
        webView.setBackgroundColor(Color.BLACK);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowContentAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setSupportZoom(false);
        webView.addJavascriptInterface(new AyzaBridge(), "AyzaNative");
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
        setContentView(webView);
        webView.loadUrl("file:///android_asset/index.html");

        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 4202);
        }
    }

    private void runJs(String action, Double value) {
        if (webView == null) return;
        runOnUiThread(() -> {
            if (webView == null) return;
            String script = "window.ayzaNativeAction&&window.ayzaNativeAction('" + action + "'" +
                    (value == null ? "" : "," + value) + ")";
            webView.evaluateJavascript(script, null);
        });
    }

    public static void dispatchMediaAction(String action) {
        MainActivity activity = activeActivity.get();
        if (activity != null) activity.runJs(action, null);
    }

    public static void dispatchMediaSeek(double position) {
        MainActivity activity = activeActivity.get();
        if (activity != null) activity.runJs("seek", position);
    }

    private final class AyzaBridge {
        @JavascriptInterface
        public void update(String title, String artist, boolean playing,
                           double duration, double position, String coverUrl) {
            Intent intent = new Intent(MainActivity.this, MediaPlaybackService.class);
            intent.setAction(MediaPlaybackService.ACTION_UPDATE);
            intent.putExtra("title", title);
            intent.putExtra("artist", artist);
            intent.putExtra("playing", playing);
            intent.putExtra("duration", Double.isFinite(duration) ? (long) (duration * 1000) : 0);
            intent.putExtra("position", Double.isFinite(position) ? (long) (position * 1000) : 0);
            intent.putExtra("coverUrl", coverUrl == null ? "" : coverUrl);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && playing) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        }
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        activeActivity.clear();
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
