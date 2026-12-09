// THROWAWAY trial code (test A1). Not part of the app.
package trial.powercalendar.a1alarm;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.os.PowerManager;

/**
 * Receives every alarm (exported=false; explicit intents only). Relies on nothing from the
 * Activity: the scenario id and scheduled time come in the intent's extras, so it works
 * when the app's process was killed. Never starts an activity.
 */
public class AlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        final Context c = context.getApplicationContext();
        String action = intent.getAction();

        if (Sc.ACTION_STOP.equals(action)) {
            Player.stopAll(c, "notification Stop action");
            return;
        }
        if (!Sc.ACTION_FIRE.equals(action)) return;

        long now = System.currentTimeMillis();
        String id = intent.getStringExtra(Sc.EXTRA_SCENARIO);
        if (id == null) id = "S?";
        long scheduled = intent.getLongExtra(Sc.EXTRA_SCHEDULED, 0L);
        String plan = intent.getStringExtra(Sc.EXTRA_PLAN);
        if (plan == null) plan = "?";

        PowerManager pm = c.getSystemService(PowerManager.class);
        PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "a1alarm:receiver");
        wl.acquire(10_000); // short; released by its timeout so the service has time to start

        Logx.log(c, id, "RECEIVER entered; scheduled=" + Logx.ts(scheduled)
                + " lateMs=" + (now - scheduled) + " plan=" + plan + " " + Env.snapshot(c));
        Logx.log(c, id, "RECEIVER state2: " + Env.snapshot2(c));
        // Label first, then the fired PendingIntent, so a later "is it still live" check is true to life.
        Sc.consumeFired(c, id);
        if (Player.isActive() || AlarmFgsBase.live() > 0) {
            Logx.log(c, id, "OVERLAP: another run's player/service is still alive; THIS RESULT IS INVALID"
                    + " (playerActive=" + Player.isActive() + " servicesAlive=" + AlarmFgsBase.live() + ")");
        }
        Notifs.ensureChannels(c);
        Notifs.logRunningChannel(c, id);

        switch (id) {
            case Sc.S1:
            case Sc.S4:
                startFgs(c, id, scheduled, plan, MediaFgsService.class);
                break;
            case Sc.S2:
                startFgs(c, id, scheduled, plan, ExemptFgsService.class);
                break;
            case Sc.S3:
                Logx.log(c, id, "no foreground service by design: playing from the receiver's process");
                Notifs.postPlain(c, id, "Played from receiver, no foreground service");
                Player.start(c, id, scheduled, AudioAttributes.USAGE_ALARM, "receiver, no FGS", false);
                break;
            case Sc.S5:
                if (!startFgs(c, id, scheduled, plan, MediaFgsService.class)) {
                    Logx.log(c, id, "FALLBACK: service could not start; playing from the receiver's process");
                    Notifs.postPlain(c, id, "FGS start failed; played from receiver");
                    Player.start(c, id, scheduled, AudioAttributes.USAGE_ALARM,
                            "receiver after startForegroundService failed", false);
                }
                break;
            case Sc.S6:
            case Sc.S6B:
                Notifs.postChannelAlarm(c, id, scheduled);
                break;
            default:
                Logx.log(c, id, "unknown scenario id");
        }
        Logx.log(c, id, "RECEIVER returning");
    }

    /** Returns true when startForegroundService did not throw and returned a component. */
    private static boolean startFgs(Context c, String id, long scheduled, String plan, Class<?> svc) {
        Intent i = new Intent(c, svc)
                .putExtra(Sc.EXTRA_SCENARIO, id)
                .putExtra(Sc.EXTRA_SCHEDULED, scheduled)
                .putExtra(Sc.EXTRA_PLAN, plan);
        try {
            ComponentName cn = c.startForegroundService(i);
            Logx.log(c, id, "startForegroundService(" + svc.getSimpleName() + ") returned " + cn
                    + " (a launch request only; the service's own log lines show what followed)");
            if (cn == null) Logx.log(c, id, "LAUNCH DENIED: startForegroundService returned null (no such service, or a silent denial by the system)");
            return cn != null;
        } catch (RuntimeException e) {
            // Expected candidate: android.app.ForegroundServiceStartNotAllowedException
            Logx.ex(c, id, "LAUNCH DENIED startForegroundService(" + svc.getSimpleName() + ")", e);
            return false;
        }
    }
}
