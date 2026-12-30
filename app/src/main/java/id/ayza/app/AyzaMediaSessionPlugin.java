package id.ayza.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

import androidx.core.content.ContextCompat;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "AyzaMediaSession")
public class AyzaMediaSessionPlugin extends Plugin {
    private BroadcastReceiver controlReceiver;

    @Override public void load() {
        controlReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                JSObject data = new JSObject();
                data.put("action", intent.getStringExtra(AyzaMediaSessionService.EXTRA_CONTROL));
                if (intent.hasExtra("position")) data.put("position", intent.getLongExtra("position", 0L));
                notifyListeners("mediaAction", data);
            }
        };
        IntentFilter filter = new IntentFilter(AyzaMediaSessionService.ACTION_CONTROL);
        ContextCompat.registerReceiver(getContext(), controlReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    @PluginMethod public void updateMetadata(PluginCall call) {
        Intent intent = new Intent(getContext(), AyzaMediaSessionService.class)
                .setAction(AyzaMediaSessionService.ACTION_METADATA)
                .putExtra("title", call.getString("title", "Ayza"))
                .putExtra("artist", call.getString("artist", ""))
                .putExtra("album", call.getString("album", "Ayza"))
                .putExtra("artwork", call.getString("artwork", ""));
        startService(intent);
        call.resolve();
    }

    @PluginMethod public void updatePlaybackState(PluginCall call) {
        Intent intent = new Intent(getContext(), AyzaMediaSessionService.class)
                .setAction(AyzaMediaSessionService.ACTION_STATE)
                .putExtra("playing", call.getBoolean("playing", false))
                .putExtra("position", (long) (call.getDouble("position", 0.0) * 1000.0))
                .putExtra("duration", (long) (call.getDouble("duration", 0.0) * 1000.0))
                .putExtra("speed", call.getDouble("speed", 1.0).floatValue());
        startService(intent);
        call.resolve();
    }

    private void startService(Intent intent) {
        ContextCompat.startForegroundService(getContext(), intent);
    }

    @Override protected void handleOnDestroy() {
        if (controlReceiver != null) {
            try { getContext().unregisterReceiver(controlReceiver); } catch (Exception ignored) {}
            controlReceiver = null;
        }
        super.handleOnDestroy();
    }
}
