// THROWAWAY trial code (test A1). Not part of the app.
package trial.powercalendar.a1alarm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.provider.Settings;

/**
 * Notification channels and notifications. No content intent and no full-screen intent:
 * nothing here ever opens an activity by itself.
 */
final class Notifs {
    private Notifs() {}

    /** Silent channel for the services' ongoing notification and for S3/S5 fallback. */
    static final String CH_RUNNING = "a1_running_silent";
    /** S6: channel sound = the phone's default alarm sound, USAGE_ALARM. Fixed at creation. */
    static final String CH_S6 = "a1_s6_alarm_sound_v2";
    /** S6b: channel sound = the phone's default notification sound, USAGE_NOTIFICATION. */
    static final String CH_S6B = "a1_s6b_notification_sound_v2";

    /** Channels of the first build: deleted, so no old setting can survive an update. */
    private static final String OLD_CH_S6 = "a1_s6_alarm_sound_v1";
    private static final String OLD_CH_S6B = "a1_s6b_notification_sound_v1";

    static final int ID_MEDIA_FGS = 101;
    static final int ID_EXEMPT_FGS = 102;
    static final int ID_PLAIN = 103;
    static final int ID_S6 = 106;
    static final int ID_S6B = 107;

    static void ensureChannels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);

        if (nm.getNotificationChannel(CH_RUNNING) == null) {
            NotificationChannel ch = new NotificationChannel(CH_RUNNING,
                    "A1 test running (silent)", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setSound(null, null);
            ch.enableVibration(false);
            nm.createNotificationChannel(ch);
        }

        try {
            nm.deleteNotificationChannel(OLD_CH_S6);
            nm.deleteNotificationChannel(OLD_CH_S6B);
        } catch (RuntimeException e) {
            Logx.ex(c, "--", "delete old v1 channels", e);
        }

        if (nm.getNotificationChannel(CH_S6) == null) {
            Uri sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            NotificationChannel ch = new NotificationChannel(CH_S6,
                    "A1 S6: phone's alarm sound", NotificationManager.IMPORTANCE_HIGH);
            ch.setSound(sound, new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            nm.createNotificationChannel(ch);
            Logx.log(c, "--", "Created channel " + CH_S6 + " sound=" + sound + " " + defaultSounds(c));
        }

        if (nm.getNotificationChannel(CH_S6B) == null) {
            NotificationChannel ch = new NotificationChannel(CH_S6B,
                    "A1 S6b: phone's notification sound", NotificationManager.IMPORTANCE_HIGH);
            ch.setSound(Settings.System.DEFAULT_NOTIFICATION_URI, new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            nm.createNotificationChannel(ch);
            Logx.log(c, "--", "Created channel " + CH_S6B + " sound=" + Settings.System.DEFAULT_NOTIFICATION_URI
                    + " " + defaultSounds(c));
        }
    }

    /** What the phone has actually set as default alarm / notification sound (null = none). */
    static String defaultSounds(Context c) {
        try {
            return "actualDefaultAlarm=" + RingtoneManager.getActualDefaultRingtoneUri(c, RingtoneManager.TYPE_ALARM)
                    + " actualDefaultNotification="
                    + RingtoneManager.getActualDefaultRingtoneUri(c, RingtoneManager.TYPE_NOTIFICATION);
        } catch (RuntimeException e) {
            return "actualDefaults=ERR(" + e + ")";
        }
    }

    /** Logged at every fire: the silent channel must still have sound=null and its importance. */
    static void logRunningChannel(Context c, String id) {
        try {
            NotificationChannel ch = c.getSystemService(NotificationManager.class)
                    .getNotificationChannel(CH_RUNNING);
            if (ch == null) {
                Logx.log(c, id, "silent channel " + CH_RUNNING + " MISSING");
            } else {
                Logx.log(c, id, "silent channel " + CH_RUNNING + " importance=" + ch.getImportance()
                        + " sound=" + ch.getSound() + " (should be null)");
            }
        } catch (RuntimeException e) {
            Logx.ex(c, id, "read silent channel", e);
        }
    }

    static PendingIntent stopPi(Context c) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction(Sc.ACTION_STOP);
        return PendingIntent.getBroadcast(c, 50, i, PendingIntent.FLAG_IMMUTABLE);
    }

    private static Notification.Action stopAction(Context c) {
        return new Notification.Action.Builder(
                Icon.createWithResource("android", android.R.drawable.ic_media_pause),
                "Stop", stopPi(c)).build();
    }

    /** The ongoing notification for a service (and the S3/S5 fallback). Silent channel. */
    static Notification running(Context c, String id, String text) {
        return new Notification.Builder(c, CH_RUNNING)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("A1 test " + id + " sounding")
                .setContentText(text)
                .setOngoing(true)
                .addAction(stopAction(c))
                .build();
    }

    static void postPlain(Context c, String id, String text) {
        try {
            c.getSystemService(NotificationManager.class).notify(ID_PLAIN, running(c, id, text));
            Logx.log(c, id, "posted plain (silent) notification with Stop");
        } catch (RuntimeException e) {
            Logx.ex(c, id, "post plain notification", e);
        }
    }

    /** S6 / S6b: the notification is the whole alarm; the app plays nothing. */
    static void postChannelAlarm(Context c, String id, long scheduled) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        String chId = Sc.S6.equals(id) ? CH_S6 : CH_S6B;
        int nid = Sc.S6.equals(id) ? ID_S6 : ID_S6B;
        NotificationChannel ch = nm.getNotificationChannel(chId);
        if (ch != null) {
            AudioAttributes aa = ch.getAudioAttributes();
            Logx.log(c, id, "channel " + chId + " importance=" + ch.getImportance()
                    + " sound=" + ch.getSound()
                    + " usage=" + (aa == null ? "null" : Env.usageName(aa.getUsage()))
                    + " canBypassDnd=" + ch.canBypassDnd()
                    + " notifsEnabled=" + nm.areNotificationsEnabled());
        } else {
            Logx.log(c, id, "channel " + chId + " MISSING");
        }
        Logx.log(c, id, "default sounds now: " + defaultSounds(c));
        Notification.Builder nb = new Notification.Builder(c, chId)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("A1 test " + id + " (notification only)")
                .setContentText("Due " + Logx.ts(scheduled))
                .setAutoCancel(true)
                .setTimeoutAfter(45_000)
                .addAction(stopAction(c));
        // S6 keeps the alarm category; S6b is a plain notification (no category at all).
        if (Sc.S6.equals(id)) nb.setCategory(Notification.CATEGORY_ALARM);
        Notification n = nb.build();
        try {
            nm.notify(nid, n);
            Logx.log(c, id, "notify() called on channel " + chId + " (app plays nothing; listen for the channel sound)");
        } catch (RuntimeException e) {
            Logx.ex(c, id, "notify()", e);
        }
    }
}
