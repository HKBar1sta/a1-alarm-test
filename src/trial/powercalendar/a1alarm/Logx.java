// THROWAWAY trial code (test A1). Not part of the app.
package trial.powercalendar.a1alarm;

import android.content.Context;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

/**
 * One logging helper. Every line goes to logcat (tag A1ALARM) and is appended to
 * files/a1-log.txt (internal; adb shell run-as) and, when available,
 * to Android/data/&lt;pkg&gt;/files/a1-log.txt (external app folder; adb pull).
 * Line format: "&lt;id&gt; &lt;yyyy-MM-dd HH:mm:ss.SSS&gt; &lt;message&gt;", where id is the
 * scenario id (S1 ... S6b) or UI / SVC / -- for lines that belong to no scenario.
 */
final class Logx {
    static final String TAG = "A1ALARM";
    static final String FILE = "a1-log.txt";

    private static final SimpleDateFormat FMT =
            new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US);

    private Logx() {}

    static synchronized String ts(long ms) {
        return FMT.format(new Date(ms));
    }

    static synchronized void log(Context c, String id, String msg) {
        Context ctx = app(c);
        String line = id + " " + ts(System.currentTimeMillis()) + " " + msg;
        Log.i(TAG, line);
        append(internalFile(ctx), line);
        File ext = externalFile(ctx);
        if (ext != null) append(ext, line);
    }

    static void ex(Context c, String id, String what, Throwable t) {
        log(c, id, what + " -> EXCEPTION " + t.getClass().getName() + ": " + t.getMessage());
    }

    static File internalFile(Context c) {
        return new File(app(c).getFilesDir(), FILE);
    }

    static File externalFile(Context c) {
        try {
            File dir = app(c).getExternalFilesDir(null);
            return dir == null ? null : new File(dir, FILE);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The last maxLines lines of the internal copy. */
    static synchronized String readTail(Context c, int maxLines) {
        ArrayDeque<String> q = new ArrayDeque<>();
        File f = internalFile(c);
        if (!f.exists()) return "(log is empty)";
        try (BufferedReader r = new BufferedReader(new FileReader(f, StandardCharsets.UTF_8))) {
            String s;
            while ((s = r.readLine()) != null) {
                q.addLast(s);
                if (q.size() > maxLines) q.removeFirst();
            }
        } catch (IOException e) {
            return "(could not read log: " + e + ")";
        }
        StringBuilder sb = new StringBuilder();
        for (String s : q) sb.append(s).append('\n');
        return sb.toString();
    }

    static synchronized String readAll(Context c) {
        return readTail(c, Integer.MAX_VALUE);
    }

    static synchronized void clear(Context c) {
        internalFile(c).delete();
        File ext = externalFile(c);
        if (ext != null) ext.delete();
    }

    private static void append(File f, String line) {
        try (FileOutputStream out = new FileOutputStream(f, true)) {
            out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            Log.w(TAG, "could not append to " + f + ": " + e);
        }
    }

    private static Context app(Context c) {
        Context a = c.getApplicationContext();
        return a != null ? a : c;
    }
}
