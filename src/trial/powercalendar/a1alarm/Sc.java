// THROWAWAY trial code (test A1). Not part of the app.
package trial.powercalendar.a1alarm;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/** The scenarios, and scheduling / cancelling their alarms. */
final class Sc {
    private Sc() {}

    static final String S1 = "S1", S2 = "S2", S3 = "S3", S4 = "S4", S5 = "S5", S6 = "S6", S6B = "S6b";
    static final String[] ALL = {S1, S2, S3, S4, S5, S6, S6B};

    static final String ACTION_FIRE = "trial.powercalendar.a1alarm.FIRE";
    static final String ACTION_STOP = "trial.powercalendar.a1alarm.STOP";
    static final String EXTRA_SCENARIO = "scenario";
    static final String EXTRA_SCHEDULED = "scheduled";
    static final String EXTRA_PLAN = "plan";

    private static final String PREFS = "a1";

    static String label(String id) {
        switch (id) {
            case S1: return "S1  exact > mediaPlayback service > own sound as ALARM";
            case S2: return "S2  exact > systemExempted service > own sound as ALARM";
            case S3: return "S3  exact > NO service > own sound as ALARM from receiver (control)";
            case S4: return "S4  exact > mediaPlayback service > own sound as MEDIA (control)";
            case S5: return "S5  inexact > mediaPlayback service (may fail) > own sound as ALARM";
            case S6: return "S6  inexact > notification only (alarm category), phone's ALARM sound on channel";
            case S6B: return "S6b inexact > plain notification (no alarm category), phone's NOTIFICATION sound";
            default: return id;
        }
    }

    static boolean isExact(String id) {
        return S1.equals(id) || S2.equals(id) || S3.equals(id) || S4.equals(id);
    }

    static int requestCode(String id) {
        for (int i = 0; i < ALL.length; i++) if (ALL[i].equals(id)) return i + 1;
        return 99;
    }

    static Intent fireIntent(Context c, String id) {
        return new Intent(c, AlarmReceiver.class).setAction(ACTION_FIRE);
    }

    /** The PendingIntent of a scenario's alarm if it is still live, else null (never creates one). */
    private static PendingIntent livePending(Context c, String id) {
        return PendingIntent.getBroadcast(c, requestCode(id), fireIntent(c, id),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_NO_CREATE);
    }

    /** Called by the receiver when an alarm has fired: the label goes first, then the PendingIntent. */
    static void consumeFired(Context c, String id) {
        clearPending(c, id);
        try {
            PendingIntent pi = livePending(c, id);
            if (pi != null) pi.cancel();
        } catch (RuntimeException e) {
            Logx.ex(c, id, "cancel fired PendingIntent", e);
        }
    }

    /** Why a new run must not start now, or null when nothing else is pending or sounding. */
    private static String busyReason(Context c) {
        StringBuilder sb = new StringBuilder();
        for (String id : ALL) {
            if (livePending(c, id) != null) sb.append(" pending=").append(id);
        }
        if (Player.isActive()) sb.append(" playerActive=true");
        if (AlarmFgsBase.live() > 0) sb.append(" servicesAlive=").append(AlarmFgsBase.live());
        return sb.length() == 0 ? null : sb.toString().trim();
    }

    /** Schedules one alarm at now + minutes. Returns a short result text for the screen. */
    static String schedule(Context c, String id, int minutes, String plan) {
        // One run at a time. Checked before any PendingIntent of this call is created.
        String busy = busyReason(c);
        if (busy != null) {
            String msg = "SCHEDULE REFUSED: another run is pending or sounding";
            Logx.log(c, id, msg + " (" + busy + "); use Stop sound / Cancel pending alarms first");
            return msg;
        }
        AlarmManager am = c.getSystemService(AlarmManager.class);
        long due = System.currentTimeMillis() + minutes * 60_000L;
        Intent i = fireIntent(c, id)
                .putExtra(EXTRA_SCENARIO, id)
                .putExtra(EXTRA_SCHEDULED, due)
                .putExtra(EXTRA_PLAN, plan);
        PendingIntent op = PendingIntent.getBroadcast(c, requestCode(id), i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        String api;
        Logx.log(c, id, "SCHEDULE requested: " + label(id) + "; delay=" + minutes + " min; due="
                + Logx.ts(due) + "; canExact=" + Env.canExact(c) + "; plan=" + plan);
        try {
            if (isExact(id)) {
                api = "AlarmManager.setAlarmClock";
                PendingIntent show = PendingIntent.getActivity(c, 900,
                        new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(due, show), op);
            } else {
                api = "AlarmManager.setAndAllowWhileIdle(RTC_WAKEUP)";
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, op);
            }
        } catch (RuntimeException e) {
            // SecurityException expected for S1-S4 when exact timing is refused. No fallback.
            Logx.ex(c, id, "SCHEDULE FAILED", e);
            op.cancel();
            clearPending(c, id);
            return id + " NOT scheduled: " + e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        Logx.log(c, id, "SCHEDULED via " + api + "; due=" + Logx.ts(due) + "; plan=" + plan);
        prefs(c).edit().putString("pending_" + id, Logx.ts(due) + " via " + api).apply();
        return id + " scheduled via " + api + ", due " + Logx.ts(due);
    }

    static void cancelAll(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        int n = 0;
        for (String id : ALL) {
            PendingIntent pi = livePending(c, id);
            if (pi != null) {
                am.cancel(pi);
                pi.cancel();
                Logx.log(c, id, "CANCELLED pending alarm");
                n++;
            }
            clearPending(c, id);
        }
        if (n == 0) Logx.log(c, "--", "Cancel: no pending alarm found");
    }

    static void clearPending(Context c, String id) {
        prefs(c).edit().remove("pending_" + id).apply();
    }

    static String pendingText(Context c) {
        StringBuilder sb = new StringBuilder();
        for (String id : ALL) {
            String p = prefs(c).getString("pending_" + id, null);
            if (p == null) continue;
            if (livePending(c, id) == null) {
                String gone = id + " label says due " + p + " but the alarm is GONE"
                        + " (cancelled by the system, e.g. exact timing revoked or force stop)";
                sb.append(gone).append('\n');
                Logx.log(c, id, gone);
                clearPending(c, id);
            } else {
                sb.append(id).append(" due ").append(p).append('\n');
            }
        }
        return sb.length() == 0 ? "Pending: none" : "Pending:\n" + sb.toString().trim();
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
