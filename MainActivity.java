package com.me.launcher;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.BatteryManager;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private final List<App> apps = new ArrayList<>();
    private Backdrop back;
    private LinearLayout content, dots;
    private Pager pager;
    private Glass widget, dock;
    private TextView battery;
    private SharedPreferences prefs;
    private String shown = "";

    static class App {
        String name, key; ComponentName component; Bitmap icon;
    }

    private final BroadcastReceiver power = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
            int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            boolean charging = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
            if (battery != null)
                battery.setText("Battery " + (level * 100 / Math.max(1, scale)) + "%"
                        + (charging ? "  \u26A1" : ""));
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("home", MODE_PRIVATE);
        Window w = getWindow();
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);

        FrameLayout root = new FrameLayout(this);
        back = new Backdrop(this);
        root.addView(back);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setFitsSystemWindows(true);
        root.addView(content);

        pager = new Pager(this);
        content.addView(pager, new LinearLayout.LayoutParams(-1, 0, 1));
        dots = new LinearLayout(this);
        dots.setGravity(Gravity.CENTER);
        content.addView(dots, new LinearLayout.LayoutParams(-1, dp(24)));
        dock = new Glass(this, back);
        dock.setPadding(dp(6), dp(12), dp(6), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(12), 0, dp(12), dp(12));
        content.addView(dock, lp);
        setContentView(root);

        pager.listener = (x, page) -> {
            if (widget != null) widget.invalidate();
            markDot(Math.round(x / (float) Math.max(1, pager.getWidth())));
        };
    }

    @Override protected void onStart() {
        super.onStart();
        registerReceiver(power, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    }

    @Override protected void onStop() {
        super.onStop();
        unregisterReceiver(power);
    }

    @Override protected void onResume() {
        super.onResume();
        loadApps();
        content.post(() -> {
            StringBuilder sig = new StringBuilder();
            for (App a : apps) sig.append(a.key).append(';');
            if (!sig.toString().equals(shown)) {
                shown = sig.toString();
                build();
            }
            settle();
        });
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); pager.snapTo(0); }
    @Override public void onBackPressed() { pager.snapTo(0); }

    /** Zoom-and-fade when returning home. */
    private void settle() {
        content.setScaleX(1.12f);
        content.setScaleY(1.12f);
        content.setAlpha(0f);
        content.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(420)
                .setInterpolator(new PathInterpolator(.2f, .9f, .25f, 1f))
                .setUpdateListener(v -> {
                    dock.invalidate();
                    if (widget != null) widget.invalidate();
                }).start();
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        apps.clear();
        for (ResolveInfo r : pm.queryIntentActivities(main, 0)) {
            if (r.activityInfo.packageName.equals(getPackageName())) continue;
            App a = new App();
            a.name = r.loadLabel(pm).toString();
            a.component = new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
            a.key = a.component.flattenToString();
            a.icon = squircle(r.loadIcon(pm));
            apps.add(a);
        }
        apps.sort((x, y) -> x.name.compareToIgnoreCase(y.name));
    }

    private Bitmap squircle(Drawable d) {
        int s = dp(60);
        Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Path p = new Path();
        p.addRoundRect(new RectF(0, 0, s, s), s * .26f, s * .26f, Path.Direction.CW);
        c.clipPath(p);
        if (d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
            int extra = s / 4;
            for (Drawable layer : new Drawable[]{a.getBackground(), a.getForeground()}) {
                if (layer == null) continue;
                layer.setBounds(-extra, -extra, s + extra, s + extra);
                layer.draw(c);
            }
        } else {
            c.drawColor(Color.WHITE);
            d.setBounds(s / 10, s / 10, s - s / 10, s - s / 10);
            d.draw(c);
        }
        return out;
    }

    private List<String> dockKeys() {
        String saved = prefs.getString("dock", null);
        if (saved != null)
            return new ArrayList<>(Arrays.asList(TextUtils.split(saved, ";")));
        Intent[] wanted = {
                new Intent(Intent.ACTION_DIAL),
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING),
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER),
                new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                new Intent(Settings.ACTION_SETTINGS)};
        List<String> keys = new ArrayList<>();
        for (Intent i : wanted) {
            ResolveInfo r = getPackageManager().resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            if (r == null || keys.size() == 4) continue;
            for (App a : apps)
                if (a.component.getPackageName().equals(r.activityInfo.packageName)) {
                    if (!keys.contains(a.key)) keys.add(a.key);
                    break;
                }
        }
        return keys;
    }

    private void build() {
        pager.removeAllViews();
        dock.removeAllViews();
        widget = null;
        List<String> docked = dockKeys();
        List<App> rest = new ArrayList<>(apps);
        for (String key : docked)
            for (App a : apps)
                if (a.key.equals(key)) {
                    dock.addView(icon(a, false), new LinearLayout.LayoutParams(0, -2, 1));
                    rest.remove(a);
                }

        int cell = dp(98);
        int rows = Math.max(3, pager.getHeight() / cell);
        int next = 0;
        boolean first = true;
        while (first || next < rest.size()) {
            LinearLayout pageView = new LinearLayout(this);
            pageView.setOrientation(LinearLayout.VERTICAL);
            pageView.setPadding(dp(8), dp(8), dp(8), 0);
            int use = rows;
            if (first) {
                pageView.addView(makeWidget());
                use = Math.max(1, (pager.getHeight() - dp(180)) / cell);
                first = false;
            }
            for (int y = 0; y < use && next < rest.size(); y++) {
                LinearLayout row = new LinearLayout(this);
                for (int x = 0; x < 4; x++) {
                    View v = next < rest.size() ? icon(rest.get(next++), true) : new Space(this);
                    row.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
                }
                pageView.addView(row, new LinearLayout.LayoutParams(-1, cell));
            }
            pager.addView(pageView);
        }

        dots.removeAllViews();
        for (int i = 0; i < pager.getChildCount(); i++) {
            View dot = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(Color.WHITE);
            dot.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(7), dp(7));
            lp.setMargins(dp(4), 0, dp(4), 0);
            dots.addView(dot, lp);
        }
        pager.scrollTo(0, 0);
        pager.snapTo(0);
        markDot(0);
    }

    private void markDot(int page) {
        for (int i = 0; i < dots.getChildCount(); i++)
            dots.getChildAt(i).setAlpha(i == page ? 1f : .4f);
    }

    private View makeWidget() {
        widget = new Glass(this, back);
        widget.setOrientation(LinearLayout.VERTICAL);
        widget.setPadding(dp(22), dp(14), dp(22), dp(16));
        TextClock time = new TextClock(this);
        time.setFormat12Hour("h:mm");
        time.setFormat24Hour("HH:mm");
        time.setTextSize(58);
        time.setTextColor(Color.WHITE);
        time.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEEE, d MMMM");
        date.setFormat24Hour("EEEE, d MMMM");
        date.setTextColor(Color.WHITE);
        date.setTextSize(17);
        battery = new TextView(this);
        battery.setTextColor(0xDDFFFFFF);
        battery.setTextSize(14);
        widget.addView(time);
        widget.addView(date);
        widget.addView(battery);
        Intent now = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (now != null) power.onReceive(this, now);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(8), dp(4), dp(8), dp(16));
        widget.setLayoutParams(lp);
        return widget;
    }

    private View icon(App a, boolean label) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView image = new ImageView(this);
        image.setImageBitmap(a.icon);
        box.addView(image, new LinearLayout.LayoutParams(dp(60), dp(60)));
        if (label) {
            TextView t = new TextView(this);
            t.setText(a.name);
            t.setTextSize(12);
            t.setTextColor(Color.WHITE);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(4), dp(5), dp(4), 0);
            box.addView(t, new LinearLayout.LayoutParams(-1, -2));
        }
        box.setContentDescription(a.name);
        box.setOnTouchListener((v, e) -> {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN)
                image.animate().scaleX(.86f).scaleY(.86f).setDuration(90).start();
            else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)
                image.animate().scaleX(1f).scaleY(1f).setDuration(220).start();
            return false;
        });
        box.setOnClickListener(v -> open(a, image));
        box.setOnLongClickListener(v -> { toggleDock(a); return true; });
        return box;
    }

    private void open(App a, View from) {
        try {
            startActivity(new Intent(Intent.ACTION_MAIN)
                            .addCategory(Intent.CATEGORY_LAUNCHER)
                            .setComponent(a.component)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    ActivityOptions.makeClipRevealAnimation(
                            from, 0, 0, from.getWidth(), from.getHeight()).toBundle());
        } catch (Exception e) {
            Toast.makeText(this, "Can't open " + a.name, Toast.LENGTH_SHORT).show();
        }
    }

    private void toggleDock(App a) {
        List<String> keys = dockKeys();
        if (!keys.remove(a.key)) {
            if (keys.size() >= 4) {
                Toast.makeText(this, "Dock is full. Long-press a dock app to remove it.",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            keys.add(a.key);
        }
        prefs.edit().putString("dock", TextUtils.join(";", keys)).apply();
        build();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
