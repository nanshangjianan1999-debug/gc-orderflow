package com.nandi.jetourdesktop;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private TextView clockView, dateView, goldView;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(12, 16, 28));
        root.setPadding(dp(28), dp(20), dp(28), dp(16));

        LinearLayout cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.HORIZONTAL);
        cards.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(cards);

        // 左：应用卡片
        LinearLayout left = card();
        left.addView(title("应用卡片"));
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(4);
        String[][] apps = {
            {"导航", "com.autonavi.amapauto"},
            {"音乐", "com.tencent.qqmusiccar"},
            {"空调", "com.desaysv.svhvac"},
            {"设置", "com.android.settings"},
            {"电话", "com.desaysv.bluetooth.phone"},
            {"天气", "com.desaysv.jetour.weather"},
            {"车辆", "com.desaysv.launcher"},
            {"全部应用", ""}
        };
        for (String[] a : apps) {
            Button b = bigButton(a[0]);
            final String pkg = a[1];
            b.setOnClickListener(v -> { if (pkg.isEmpty()) showAllApps(); else launchPackage(pkg, a[0]); });
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0; lp.height = dp(110);
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.setMargins(dp(8), dp(8), dp(8), dp(8));
            grid.addView(b, lp);
        }
        left.addView(grid);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, -1, 1.25f);
        llp.setMargins(0, 0, dp(14), 0);
        cards.addView(left, llp);

        // 右：车辆概况 + 时间 + 黄金
        LinearLayout right = card();
        right.addView(title("车辆概况"));
        clockView = text("--:--", 64, true);
        dateView = text("", 20, false);
        right.addView(clockView);
        right.addView(dateView);
        right.addView(text("天气：--（占位，点天气看原车天气）", 20, false));
        right.addView(text("现货黄金（美元/盎司）", 20, false));
        goldView = text("--", 48, true);
        goldView.setTextColor(Color.rgb(255, 201, 77));
        right.addView(goldView);
        Button refresh = bigButton("刷新金价");
        refresh.setOnClickListener(v -> fetchGold());
        right.addView(refresh);
        Button about = bigButton("关于");
        about.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("关于淑楠桌面")
            .setMessage("淑楠桌面\n作者：楠哥\n捷途山海 L7 Plus 车机桌面，空调接原车空调。")
            .setPositiveButton("知道了", null).show());
        right.addView(about);
        cards.addView(right, new LinearLayout.LayoutParams(0, -1, 1f));

        // 底部 Dock
        LinearLayout dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER);
        dock.setPadding(0, dp(14), 0, 0);
        String[][] dockApps = {
            {"主页", ""}, {"空调", "com.desaysv.svhvac"}, {"导航", "com.autonavi.amapauto"},
            {"音乐", "com.tencent.qqmusiccar"}, {"电话", "com.desaysv.bluetooth.phone"},
            {"全部应用", "ALL"}, {"设置", "com.android.settings"}
        };
        for (String[] a : dockApps) {
            Button b = bigButton(a[0]);
            if (a[0].equals("空调")) b.setTextColor(Color.rgb(120, 220, 255));
            final String pkg = a[1];
            b.setOnClickListener(v -> {
                if (pkg.isEmpty()) toast("已经在桌面啦");
                else if (pkg.equals("ALL")) showAllApps();
                else launchPackage(pkg, a[0]);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(76), 1f);
            lp.setMargins(dp(6), 0, dp(6), 0);
            dock.addView(b, lp);
        }
        root.addView(dock);
        setContentView(root);

        tickClock();
        fetchGold();
    }

    private void tickClock() {
        Date now = new Date();
        clockView.setText(new SimpleDateFormat("HH:mm", Locale.CHINA).format(now));
        dateView.setText(new SimpleDateFormat("yyyy年M月d日 EEEE", Locale.CHINA).format(now));
        handler.postDelayed(this::tickClock, 10000);
    }

    private void fetchGold() {
        goldView.setText("加载中…");
        new Thread(() -> {
            String result = "--";
            try {
                HttpURLConnection c = (HttpURLConnection) new URL("https://api.gold-api.com/price/XAU").openConnection();
                c.setConnectTimeout(6000); c.setReadTimeout(6000);
                BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()));
                StringBuilder sb = new StringBuilder(); String line;
                while ((line = r.readLine()) != null) sb.append(line);
                double price = new JSONObject(sb.toString()).getDouble("price");
                result = String.format(Locale.CHINA, "%.2f", price);
            } catch (Exception ignored) { }
            final String show = result;
            handler.post(() -> goldView.setText(show));
        }).start();
    }

    /** 启动指定包：先 getLaunchIntentForPackage，失败用 MAIN/LAUNCHER 指定 package，再失败提示。 */
    private void launchPackage(String pkg, String name) {
        PackageManager pm = getPackageManager();
        try {
            Intent intent = pm.getLaunchIntentForPackage(pkg);
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                return;
            }
        } catch (Exception ignored) { }
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            intent.setPackage(pkg);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            List<ResolveInfo> list = pm.queryIntentActivities(intent, 0);
            if (!list.isEmpty()) {
                ResolveInfo ri = list.get(0);
                intent.setComponent(new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name));
                startActivity(intent);
                return;
            }
        } catch (Exception ignored) { }
        if (pkg.equals("com.android.settings")) {
            try { startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; }
            catch (Exception ignored) { }
        }
        toast(name + "打不开（包名 " + pkg + "）");
    }

    private void showAllApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(main, 0);
        Collections.sort(list, (a, b) -> String.valueOf(a.loadLabel(pm)).compareTo(String.valueOf(b.loadLabel(pm))));
        List<String> names = new ArrayList<>(), pkgs = new ArrayList<>();
        for (ResolveInfo ri : list) {
            names.add(String.valueOf(ri.loadLabel(pm)));
            pkgs.add(ri.activityInfo.packageName);
        }
        if (names.isEmpty()) { toast("没找到应用"); return; }
        new AlertDialog.Builder(this)
            .setTitle("全部应用")
            .setItems(names.toArray(new String[0]), (d, which) -> launchPackage(pkgs.get(which), names.get(which)))
            .show();
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(22), dp(18), dp(22), dp(18));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(24, 32, 52));
        bg.setCornerRadius(dp(24));
        l.setBackground(bg);
        return l;
    }

    private TextView title(String s) { TextView t = text(s, 26, true); t.setPadding(0, 0, 0, dp(12)); return t; }

    private TextView text(String s, int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(Color.WHITE);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    private Button bigButton(String s) {
        Button b = new Button(this);
        b.setText(s); b.setTextSize(22); b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(38, 50, 80));
        bg.setCornerRadius(dp(18));
        b.setBackground(bg);
        return b;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
