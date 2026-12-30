package id.ayza.app;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

/**
 * Capacitor host for the original Ayza HTML interface.
 * The complete UI remains in the existing index.html; this activity only hosts the bridge.
 */
public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(AyzaMediaSessionPlugin.class);
        super.onCreate(savedInstanceState);
    }

    // Compatibility hooks retained for the existing Media3 service and receiver.
    public static void dispatchMediaAction(String action) { }
    public static void dispatchMediaSeek(double positionSeconds) { }
    public static void dispatchNativePlaybackChanged(boolean playing, double positionSeconds) { }
    public static void dispatchNativeTrackChanged(int index) { }
}
