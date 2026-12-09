// THROWAWAY trial code (test A1). Not part of the app.
package trial.powercalendar.a1alarm;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;

/**
 * Static holder for the one sounding player in this process. Started from a service or
 * straight from the receiver. Never touches volumes or ringer mode.
 */
final class Player {
    private Player() {}

    private static MediaPlayer mp;
    private static AudioFocusRequest focus;
    private static PowerManager.WakeLock wl;
    private static String curId = "--";
    /** True when the current playback was started by a foreground service that is promoted. */
    private static boolean underFgs;
    private static int session;
    private static final Handler H = new Handler(Looper.getMainLooper());

    static final long AUTO_STOP_MS = 45_000;

    static synchronized void start(Context c, final String id, long scheduled, int usage, String route,
                                   boolean startedUnderFgs) {
        final Context ctx = c.getApplicationContext();
        if (mp != null || focus != null) stop(ctx, "replaced by " + id);
        final int s = ++session;
        curId = id;
        underFgs = startedUnderFgs;
        long now = System.currentTimeMillis();

        PowerManager pm = ctx.getSystemService(PowerManager.class);
        wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "a1alarm:play");
        wl.acquire(15_000); // covers the polls at 1, 3 and 10 s

        AudioAttributes aa = new AudioAttributes.Builder()
                .setUsage(usage)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        Logx.log(ctx, id, "PLAY route=" + route + " usage=" + Env.usageName(usage)
                + " scheduled=" + Logx.ts(scheduled) + " lateMs=" + (now - scheduled)
                + " activityVisible=" + MainActivity.visible + " underFgs=" + startedUnderFgs);

        AudioManager am = ctx.getSystemService(AudioManager.class);
        try {
            focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(aa)
                    .setOnAudioFocusChangeListener(
                            fc -> Logx.log(ctx, id, "audio focus change: " + Env.focusChangeName(fc)), H)
                    .build();
            int r = am.requestAudioFocus(focus);
            Logx.log(ctx, id, "requestAudioFocus -> " + Env.focusResultName(r) + " (" + r + ")");
        } catch (RuntimeException e) {
            Logx.ex(ctx, id, "requestAudioFocus", e);
        }

        try {
            mp = new MediaPlayer();
            mp.setAudioAttributes(aa);
            mp.setWakeMode(ctx, PowerManager.PARTIAL_WAKE_LOCK);
            mp.setOnErrorListener((p, what, extra) -> {
                Logx.log(ctx, id, "MediaPlayer onError what=" + what + " extra=" + extra + "; stopping everything");
                stopAll(ctx, "MediaPlayer error");
                return true;
            });
            try (AssetFileDescriptor afd = ctx.getResources().openRawResourceFd(R.raw.a1_beep)) {
                mp.setDataSource(afd);
            }
            mp.setLooping(true);
            mp.prepare();
            Logx.log(ctx, id, "MediaPlayer prepared (duration " + mp.getDuration() + " ms, looping)");
            mp.start();
            Logx.log(ctx, id, "MediaPlayer started; isPlaying=" + mp.isPlaying());
        } catch (Exception e) {
            Logx.ex(ctx, id, "MediaPlayer setup/start", e);
            // Do not leave cleanup to a timer that a frozen process may never run.
            stopAll(ctx, "MediaPlayer setup/start failed");
            return;
        }

        poll(ctx, id, s, 1_000);
        poll(ctx, id, s, 3_000);
        poll(ctx, id, s, 10_000);
        H.postDelayed(() -> {
            synchronized (Player.class) {
                if (session == s) stopAll(ctx, "auto-stop after " + (AUTO_STOP_MS / 1000) + " s");
            }
        }, AUTO_STOP_MS);
    }

    private static void poll(final Context ctx, final String id, final int s, final long after) {
        H.postDelayed(() -> {
            synchronized (Player.class) {
                if (session != s) return;
                String st;
                if (mp == null) {
                    st = "no player";
                } else {
                    try {
                        st = "isPlaying=" + mp.isPlaying() + " position=" + mp.getCurrentPosition() + " ms";
                        android.media.AudioDeviceInfo rd = mp.getRoutedDevice();
                        st += " routedDevice=" + (rd == null ? "null" : "type" + rd.getType() + ":" + rd.getProductName());
                    } catch (IllegalStateException e) {
                        st = "player in error state: " + e;
                    }
                }
                Logx.log(ctx, id, "poll +" + (after / 1000) + " s: " + st
                        + " activityVisible=" + MainActivity.visible
                        + " (silenced playback may still report playing; the ear is the judge)");
            }
        }, after);
    }

    static synchronized boolean isActive() {
        return mp != null;
    }

    /** True when the playing sound was started under a promoted foreground service. */
    static synchronized boolean isUnderFgs() {
        return mp != null && underFgs;
    }

    static synchronized void stop(Context c, String why) {
        Context ctx = c.getApplicationContext();
        session++;
        if (mp == null && focus == null) {
            Logx.log(ctx, "--", "stop (" + why + "): nothing playing in this process");
            return;
        }
        String pos = "";
        if (mp != null) {
            try {
                pos = " position=" + mp.getCurrentPosition() + " ms";
                mp.stop();
            } catch (IllegalStateException ignored) {
                // already in an error state
            }
            mp.release();
            mp = null;
        }
        if (focus != null) {
            ctx.getSystemService(AudioManager.class).abandonAudioFocusRequest(focus);
            focus = null;
        }
        if (wl != null && wl.isHeld()) wl.release();
        wl = null;
        underFgs = false;
        Logx.log(ctx, curId, "STOP (" + why + ")" + pos);
        curId = "--";
    }

    /** Stops the sound, both services and every notification of this app. */
    static void stopAll(Context c, String why) {
        Context ctx = c.getApplicationContext();
        stop(ctx, why);
        try {
            ctx.stopService(new Intent(ctx, MediaFgsService.class));
            ctx.stopService(new Intent(ctx, ExemptFgsService.class));
        } catch (RuntimeException e) {
            Logx.ex(ctx, "--", "stopService", e);
        }
        ctx.getSystemService(NotificationManager.class).cancelAll();
    }
}
