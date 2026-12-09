// THROWAWAY trial code (test A1). Not part of the app.
package trial.powercalendar.a1alarm;

import android.Manifest;
import android.app.ActivityManager;
import android.app.AlarmManager;
import android.app.KeyguardManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.PowerManager;
import android.os.Process;
import android.os.SystemClock;

/** Reads (never changes) the phone's state that matters for the test. */
final class Env {
    private Env() {}

    static boolean canExact(Context c) {
        return c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    static String vol(AudioManager am, int stream) {
        return am.getStreamVolume(stream) + "/" + am.getStreamMaxVolume(stream);
    }

    /** One line, logged at fire time. */
    static String snapshot(Context c) {
        AudioManager am = c.getSystemService(AudioManager.class);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        ActivityManager.RunningAppProcessInfo pi = new ActivityManager.RunningAppProcessInfo();
        ActivityManager.getMyMemoryState(pi);
        return "SDK_INT=" + Build.VERSION.SDK_INT
                + " canExact=" + canExact(c)
                + " ringer=" + ringerName(am.getRingerMode())
                + " dnd=" + filterName(nm.getCurrentInterruptionFilter())
                + " alarmVol=" + vol(am, AudioManager.STREAM_ALARM)
                + " mediaVol=" + vol(am, AudioManager.STREAM_MUSIC)
                + " notifVol=" + vol(am, AudioManager.STREAM_NOTIFICATION)
                + " notifsEnabled=" + nm.areNotificationsEnabled()
                + " procImportance=" + pi.importance
                + " activityVisible=" + MainActivity.visible;
    }

    /** A second line logged at fire time: lock, screen, process, notification policy, outputs. */
    static String snapshot2(Context c) {
        StringBuilder sb = new StringBuilder();
        try {
            KeyguardManager km = c.getSystemService(KeyguardManager.class);
            sb.append("keyguardLocked=").append(km.isKeyguardLocked())
                    .append(" deviceLocked=").append(km.isDeviceLocked());
        } catch (RuntimeException e) {
            sb.append("keyguard=ERR(").append(e).append(')');
        }
        try {
            sb.append(" interactive=").append(c.getSystemService(PowerManager.class).isInteractive());
        } catch (RuntimeException e) {
            sb.append(" interactive=ERR(").append(e).append(')');
        }
        sb.append(" pid=").append(Process.myPid());
        sb.append(" processAliveMs=")
                .append(SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime())
                .append(" (small = cold start)");
        try {
            sb.append(" notifsEnabled=")
                    .append(c.getSystemService(NotificationManager.class).areNotificationsEnabled());
        } catch (RuntimeException e) {
            sb.append(" notifsEnabled=ERR(").append(e).append(')');
        }
        try {
            NotificationManager.Policy p = c.getSystemService(NotificationManager.class)
                    .getConsolidatedNotificationPolicy();
            if (p == null) {
                sb.append(" dndPolicy=null");
            } else {
                sb.append(" dndPolicy.priorityCategories=").append(p.priorityCategories)
                        .append(" alarmsAllowed=")
                        .append((p.priorityCategories & NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS) != 0)
                        .append(" mediaAllowed=")
                        .append((p.priorityCategories & NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA) != 0);
            }
        } catch (RuntimeException e) {
            sb.append(" dndPolicy=ERR(").append(e).append(')');
        }
        try {
            AudioDeviceInfo[] devs = c.getSystemService(AudioManager.class)
                    .getDevices(AudioManager.GET_DEVICES_OUTPUTS);
            sb.append(" outputs=[");
            for (int i = 0; i < devs.length; i++) {
                if (i > 0) sb.append(", ");
                sb.append("type").append(devs[i].getType()).append(':').append(devs[i].getProductName());
            }
            sb.append(']');
        } catch (RuntimeException e) {
            sb.append(" outputs=ERR(").append(e).append(')');
        }
        return sb.toString();
    }

    /** Several lines, for the status block on screen. */
    static String statusBlock(Context c) {
        AudioManager am = c.getSystemService(AudioManager.class);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        AlarmManager alm = c.getSystemService(AlarmManager.class);
        boolean notifPerm = c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
        StringBuilder sb = new StringBuilder();
        sb.append("Android: SDK_INT ").append(Build.VERSION.SDK_INT)
                .append(", release ").append(Build.VERSION.RELEASE).append('\n');
        sb.append("Model: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
        sb.append("targetSdk: ").append(c.getApplicationInfo().targetSdkVersion).append('\n');
        sb.append("Notifications permitted: ").append(notifPerm ? "yes" : "NO")
                .append(" (areNotificationsEnabled=").append(nm.areNotificationsEnabled()).append(")\n");
        sb.append("Exact timing (canScheduleExactAlarms): ").append(alm.canScheduleExactAlarms() ? "yes" : "NO").append('\n');
        sb.append("Ringer mode: ").append(ringerName(am.getRingerMode())).append('\n');
        sb.append("Do Not Disturb: ").append(filterName(nm.getCurrentInterruptionFilter())).append('\n');
        sb.append("Alarm volume: ").append(vol(am, AudioManager.STREAM_ALARM))
                .append("   Media volume: ").append(vol(am, AudioManager.STREAM_MUSIC)).append('\n');
        AlarmManager.AlarmClockInfo next = alm.getNextAlarmClock();
        sb.append("Next alarm clock on phone: ");
        if (next == null) {
            sb.append("none");
        } else {
            String who = next.getShowIntent() == null ? "?" : next.getShowIntent().getCreatorPackage();
            sb.append(Logx.ts(next.getTriggerTime())).append(" (set by ").append(who).append(')');
        }
        sb.append('\n');
        sb.append("Log file: ").append(Logx.internalFile(c));
        java.io.File ext = Logx.externalFile(c);
        if (ext != null) sb.append("\n  and ").append(ext);
        return sb.toString();
    }

    static String ringerName(int m) {
        switch (m) {
            case AudioManager.RINGER_MODE_NORMAL: return "normal";
            case AudioManager.RINGER_MODE_VIBRATE: return "vibrate";
            case AudioManager.RINGER_MODE_SILENT: return "silent";
            default: return "unknown(" + m + ")";
        }
    }

    static String filterName(int f) {
        switch (f) {
            case NotificationManager.INTERRUPTION_FILTER_ALL: return "off (ALL)";
            case NotificationManager.INTERRUPTION_FILTER_PRIORITY: return "ON (PRIORITY)";
            case NotificationManager.INTERRUPTION_FILTER_ALARMS: return "ON (ALARMS only)";
            case NotificationManager.INTERRUPTION_FILTER_NONE: return "ON (NONE, total silence)";
            case NotificationManager.INTERRUPTION_FILTER_UNKNOWN: return "unknown";
            default: return "?(" + f + ")";
        }
    }

    static String usageName(int u) {
        switch (u) {
            case AudioAttributes.USAGE_ALARM: return "USAGE_ALARM";
            case AudioAttributes.USAGE_MEDIA: return "USAGE_MEDIA";
            case AudioAttributes.USAGE_NOTIFICATION: return "USAGE_NOTIFICATION";
            default: return "usage(" + u + ")";
        }
    }

    static String focusResultName(int r) {
        switch (r) {
            case AudioManager.AUDIOFOCUS_REQUEST_GRANTED: return "AUDIOFOCUS_REQUEST_GRANTED";
            case AudioManager.AUDIOFOCUS_REQUEST_FAILED: return "AUDIOFOCUS_REQUEST_FAILED";
            case AudioManager.AUDIOFOCUS_REQUEST_DELAYED: return "AUDIOFOCUS_REQUEST_DELAYED";
            default: return "unknown(" + r + ")";
        }
    }

    static String focusChangeName(int c) {
        switch (c) {
            case AudioManager.AUDIOFOCUS_GAIN: return "AUDIOFOCUS_GAIN";
            case AudioManager.AUDIOFOCUS_LOSS: return "AUDIOFOCUS_LOSS";
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT: return "AUDIOFOCUS_LOSS_TRANSIENT";
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK: return "AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK";
            default: return "change(" + c + ")";
        }
    }

    static String fgsTypeNames(int t) {
        if (t == 0) return "0 (none)";
        StringBuilder sb = new StringBuilder();
        if ((t & ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) != 0) sb.append("mediaPlayback ");
        if ((t & ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED) != 0) sb.append("systemExempted ");
        return t + " (" + sb.toString().trim() + ")";
    }
}
