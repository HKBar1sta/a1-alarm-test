// THROWAWAY trial code (test A1). Not part of the app.
package trial.powercalendar.a1alarm;

import android.app.Service;
import android.content.Intent;
import android.media.AudioAttributes;
import android.os.IBinder;

import java.util.concurrent.atomic.AtomicInteger;

/** Shared body of the two foreground services; they differ only in their declared type. */
abstract class AlarmFgsBase extends Service {

    abstract int fgsType();

    abstract String typeName();

    abstract int notifId();

    private long createdAt;

    /** Foreground services of this app that exist right now (onCreate to onDestroy). */
    private static final AtomicInteger LIVE = new AtomicInteger();

    static int live() {
        return LIVE.get();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createdAt = System.currentTimeMillis();
        LIVE.incrementAndGet();
        Logx.log(this, "SVC", getClass().getSimpleName() + " onCreate");
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            Logx.log(this, "SVC", getClass().getSimpleName() + " onStartCommand with null intent; stopping");
            stopSelf();
            return START_NOT_STICKY;
        }
        String id = intent.getStringExtra(Sc.EXTRA_SCENARIO);
        if (id == null) id = "S?";
        long scheduled = intent.getLongExtra(Sc.EXTRA_SCHEDULED, 0L);
        String plan = intent.getStringExtra(Sc.EXTRA_PLAN);
        Logx.log(this, id, getClass().getSimpleName() + " onStartCommand startId=" + startId
                + " flags=" + flags + " plan=" + plan + " (onCreate at " + Logx.ts(createdAt) + ")"
                + " lateMs=" + (System.currentTimeMillis() - scheduled));

        boolean fg = false;
        try {
            startForeground(notifId(), Notifs.running(this, id, typeName() + " foreground service"), fgsType());
            int t = getForegroundServiceType();
            if (t != 0) {
                fg = true;
                Logx.log(this, id, "startForeground(" + typeName() + ") OK; getForegroundServiceType()="
                        + Env.fgsTypeNames(t));
            } else {
                Logx.log(this, id, "PROMOTION IGNORED: startForeground returned but the service type is 0");
            }
        } catch (RuntimeException e) {
            // Candidates: ForegroundServiceStartNotAllowedException, ForegroundServiceTypeNotAllowedException,
            // SecurityException (missing type permission).
            Logx.ex(this, id, "PROMOTION FAILED startForeground(" + typeName() + ")", e);
        }

        int usage = Sc.S4.equals(id) ? AudioAttributes.USAGE_MEDIA : AudioAttributes.USAGE_ALARM;
        if (fg) {
            Player.start(this, id, scheduled, usage, typeName() + " FGS", true);
        } else if (Sc.S5.equals(id)) {
            Logx.log(this, id, "FALLBACK: promotion failed or was ignored; playing without a foreground service");
            Notifs.postPlain(this, id, "promotion failed or ignored; played without FGS");
            Player.start(this, id, scheduled, usage, "service process, not foreground", false);
            stopSelf();
        } else {
            Logx.log(this, id, "not playing: no foreground service (only S5 falls back)");
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onTimeout(int startId, int fgsType) {
        Logx.log(this, "SVC", getClass().getSimpleName() + " onTimeout startId=" + startId
                + " type=" + Env.fgsTypeNames(fgsType));
        stopSelf();
    }

    @Override
    public void onDestroy() {
        Logx.log(this, "SVC", getClass().getSimpleName() + " onDestroy (player active=" + Player.isActive()
                + " underFgs=" + Player.isUnderFgs() + ")");
        // A sound started under this foreground service must not outlive it. The S5 fallback
        // (played without a foreground service, then stopSelf) is left alone.
        if (Player.isUnderFgs()) Player.stop(this, "foreground service destroyed");
        LIVE.decrementAndGet();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
