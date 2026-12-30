package id.ayza.app;

import android.os.Bundle;
import java.lang.ref.WeakReference;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    private static volatile WeakReference<MainActivity> active = new WeakReference<>(null);

    @Override public void onCreate(Bundle savedInstanceState) {
        registerPlugin(AyzaMediaPlugin.class);
        super.onCreate(savedInstanceState);
        active = new WeakReference<>(this);
    }

    @Override public void onResume() {
        super.onResume();
        active = new WeakReference<>(this);
    }

    @Override protected void onDestroy() {
        MainActivity current = active.get();
        if (current == this) active = new WeakReference<>(null);
        super.onDestroy();
    }

    private static void runInWebView(String script) {
        MainActivity activity = active.get();
        if (activity == null) return;
        activity.runOnUiThread(() -> {
            if (activity.getBridge() != null && activity.getBridge().getWebView() != null) {
                activity.getBridge().getWebView().evaluateJavascript(script, null);
            }
        });
    }

    public static void dispatchMediaAction(String action) {
        if (action == null) return;
        String safe = action.replace("\\", "\\\\").replace("'", "\\'");
        runInWebView("if(window.ayzaNativeAction)window.ayzaNativeAction('" + safe + "')");
    }

    public static void dispatchMediaSeek(double positionSeconds) {
        if (!Double.isFinite(positionSeconds)) return;
        runInWebView("if(window.ayzaNativeAction)window.ayzaNativeAction('seek'," + Math.max(0, positionSeconds) + ")");
    }

    public static void dispatchNativePlaybackChanged(boolean playing, double positionSeconds) {
        runInWebView("if(window.ayzaNativePlaybackChanged)window.ayzaNativePlaybackChanged(" + playing + "," + Math.max(0, positionSeconds) + ")");
    }

    public static void dispatchNativeTrackChanged(int index) {
        runInWebView("if(window.ayzaNativeTrackChanged)window.ayzaNativeTrackChanged(" + index + ")");
    }
}
