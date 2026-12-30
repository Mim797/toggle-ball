package dz.toggleball;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class MainActivity extends Activity {

    SharedPreferences sp;
    TextView hint;
    List<String> labels = new ArrayList<>();
    List<String> pkgs = new ArrayList<>();
    ArrayAdapter<String> adapter;

    int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = getSharedPreferences("cfg", MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(8));
        root.setBackgroundColor(Color.parseColor("#F7F8FA"));

        TextView title = new TextView(this);
        title.setText("نقرة مزدوجة");
        title.setTextSize(24);
        title.setTextColor(0xFF1A1A1A);
        root.addView(title);

        hint = new TextView(this);
        hint.setTextSize(15);
        hint.setTextColor(0xFF555555);
        hint.setPadding(0, dp(8), 0, dp(10));
        root.addView(hint);

        Button perm = new Button(this);
        perm.setText("إذن الفقاعة فوق التطبيقات");
        perm.setOnClickListener(v -> {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
            startActivity(i);
        });
        root.addView(perm, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Button usage = new Button(this);
        usage.setText("إذن الاستعمال (باش يعرف واش مفتوح)");
        usage.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        root.addView(usage, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ListView list = new ListView(this);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            sp.edit().putString("pkg", pkgs.get(position)).putBoolean("state", false).apply();
            if (!Settings.canDrawOverlays(MainActivity.this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            } else {
                startBall();
            }
            refreshHint();
        });
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        loadApps();
        refreshHint();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshHint();
        if (sp.getString("pkg", null) != null && Settings.canDrawOverlays(this)) startBall();
    }

    void startBall() {
        Intent i = new Intent(this, BallService.class);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
    }

    void refreshHint() {
        String p = sp.getString("pkg", null);
        String t = "اختر التطبيق اللي تحب تفتحو و تغلقو بالفقاعة";
        if (p != null) {
            String name = p;
            for (int k = 0; k < pkgs.size(); k++) if (pkgs.get(k).equals(p)) name = labels.get(k);
            t = "الفقاعة جاهزة: نقرة مزدوجة = فتح / غلق " + name + "\nالفقاعة تتحرك بالسحب.";
        }
        if (!Settings.canDrawOverlays(this)) t = "لازم إذن الفقاعة (الزر الأول).\n" + t;
        hint.setText(t);
    }

    void loadApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN, null);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris = pm.queryIntentActivities(main, 0);
        List<String[]> items = new ArrayList<>();
        for (ResolveInfo ri : ris) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            String label = ri.loadLabel(pm).toString();
            items.add(new String[]{label, pkg});
        }
        Collections.sort(items, new Comparator<String[]>() {
            public int compare(String[] a, String[] b) {
                return a[0].compareToIgnoreCase(b[0]);
            }
        });
        labels.clear(); pkgs.clear();
        for (String[] it : items) { labels.add(it[0]); pkgs.add(it[1]); }
        adapter.notifyDataSetChanged();
    }
}
