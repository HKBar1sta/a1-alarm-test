// THROWAWAY trial code (test A1). Not part of the app.
package trial.powercalendar.a1alarm;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * One plain screen, built in code. Schedule a scenario, then leave the app (home or swipe it
 * away, lock the screen) before the alarm is due: this activity must NOT be visible when it fires.
 */
public class MainActivity extends Activity {

    /** Read by the receiver at fire time; false whenever this process has no resumed activity. */
    static volatile boolean visible;

    private TextView status;
    private TextView pending;
    private TextView logView;
    private int delayMin = 2;
    /** What the tester will do before the alarm fires; recorded in the log as plan=. */
    private String plan = "home-locked";

    private static final String[] PLANS = {
            "open-unlocked (control: app stays on screen)",
            "home-unlocked",
            "home-locked",
            "swiped-unlocked",
            "swiped-locked",
            "open-then-locked"};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Notifs.ensureChannels(this);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(12);
        col.setPadding(pad, pad, pad, pad);

        col.addView(heading("A1 alarm test (throwaway trial)"));
        status = mono(13);
        col.addView(status);

        col.addView(button("Ask for notifications", v -> {
            Logx.log(this, "UI", "requesting POST_NOTIFICATIONS");
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }));
        col.addView(button("Open exact-timing settings", v -> {
            Logx.log(this, "UI", "opening ACTION_REQUEST_SCHEDULE_EXACT_ALARM");
            startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:" + getPackageName())));
        }));

        col.addView(heading("Delay"));
        RadioGroup rg = new RadioGroup(this);
        rg.setOrientation(RadioGroup.HORIZONTAL);
        int[] mins = {1, 2, 5};
        for (int m : mins) {
            RadioButton r = new RadioButton(this);
            r.setText(m + " min");
            r.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            r.setMinHeight(dp(56));
            r.setPadding(dp(4), 0, dp(20), 0);
            r.setId(View.generateViewId());
            final int mm = m;
            r.setOnCheckedChangeListener((btn, on) -> { if (on) delayMin = mm; });
            rg.addView(r);
            if (m == 2) r.setChecked(true);
        }
        col.addView(rg);

        col.addView(heading("What I will do before it fires"));
        RadioGroup pg = new RadioGroup(this);
        pg.setOrientation(RadioGroup.VERTICAL);
        for (String p : PLANS) {
            RadioButton r = new RadioButton(this);
            r.setText(p);
            r.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            r.setMinHeight(dp(48));
            r.setId(View.generateViewId());
            // The plan name is the text up to the first space.
            final String key = p.split(" ")[0];
            r.setOnCheckedChangeListener((btn, on) -> { if (on) plan = key; });
            pg.addView(r);
            if (key.equals(plan)) r.setChecked(true);
        }
        col.addView(pg);

        col.addView(heading("Scenarios (one run at a time; then do what you chose above)"));
        for (String id : Sc.ALL) {
            final String sid = id;
            col.addView(button(Sc.label(id), v -> {
                String res = Sc.schedule(this, sid, delayMin, plan);
                Toast.makeText(this, res, Toast.LENGTH_LONG).show();
                refresh();
            }));
        }
        pending = mono(14);
        col.addView(pending);

        col.addView(heading("Controls"));
        col.addView(button("Stop sound", v -> { Player.stopAll(this, "Stop button"); refresh(); }));
        col.addView(button("Cancel pending alarms", v -> { Sc.cancelAll(this); refresh(); }));
        col.addView(button("Refresh status and log", v -> refresh()));
        col.addView(button("Clear log", v -> { Logx.clear(this); refresh(); }));
        col.addView(button("Copy log", v -> {
            ClipboardManager cm = getSystemService(ClipboardManager.class);
            cm.setPrimaryClip(ClipData.newPlainText("A1 log", Logx.readAll(this)));
            Toast.makeText(this, "Log copied", Toast.LENGTH_SHORT).show();
        }));

        col.addView(heading("Log (newest last)"));
        logView = mono(11);
        logView.setTextIsSelectable(true);
        col.addView(logView);

        ScrollView sv = new ScrollView(this);
        sv.addView(col);
        // targetSdk 35+ draws edge to edge: keep content clear of the system bars.
        sv.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
        Logx.log(this, "UI", "activity onResume (visible)");
        refresh();
    }

    @Override
    protected void onPause() {
        visible = false;
        Logx.log(this, "UI", "activity onPause (no longer in front)");
        super.onPause();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        Logx.log(this, "UI", "permission result: " + (results.length > 0 && results[0] == 0 ? "granted" : "refused"));
        refresh();
    }

    private void refresh() {
        status.setText(Env.statusBlock(this));
        pending.setText(Sc.pendingText(this));
        logView.setText(Logx.readTail(this, 400));
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setMinHeight(dp(56));
        b.setOnClickListener(l);
        return b;
    }

    private TextView heading(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(16), 0, dp(4));
        return t;
    }

    private TextView mono(int sp) {
        TextView t = new TextView(this);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
