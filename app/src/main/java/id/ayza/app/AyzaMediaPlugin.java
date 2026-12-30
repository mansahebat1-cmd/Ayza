package id.ayza.app;

import android.content.Intent;
import android.os.Build;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "AyzaMedia")
public class AyzaMediaPlugin extends Plugin {
    @PluginMethod
    public void update(PluginCall call) {
        String title = call.getString("title", "Ayza");
        String artist = call.getString("artist", "");
        boolean playing = call.getBoolean("playing", false);
        long duration = Math.max(0, call.getLong("duration", 0L));
        long position = Math.max(0, call.getLong("position", 0L));
        String coverUrl = call.getString("coverUrl", "");

        Intent intent = new Intent(getContext(), MediaPlaybackService.class);
        intent.setAction(MediaPlaybackService.ACTION_UPDATE);
        intent.putExtra("title", title);
        intent.putExtra("artist", artist);
        intent.putExtra("playing", playing);
        intent.putExtra("duration", duration);
        intent.putExtra("position", position);
        intent.putExtra("coverUrl", coverUrl);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && playing) {
                getContext().startForegroundService(intent);
            } else {
                getContext().startService(intent);
            }
            call.resolve();
        } catch (Exception error) {
            call.reject("Tidak dapat memperbarui sesi media Ayza", error);
        }
    }
}
