package dz.toggleball;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

public class BallService extends Service {

    WindowManager wm;
    View ball;
    WindowManager.LayoutParams lp;
    GestureDetector gd;
    SharedPreferences sp;
    UsageStatsManager usm;
    float downX, downY;
    int startX, startY;
    boolean dragging;

    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        sp = getSharedPreferences("cfg", MODE_PRIVATE);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            NotificationChannel ch = new NotificationChannel("ball", "الفقاعة", NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(ch);
            Notification n = new Notification.Builder(this, "ball")
                    .setSmallIcon(R.drawable.ic_ball)
                    .setContentTitle("الفقاعة خدامة")
                    .setContentText("نقرة مزدوجة = فتح / غلق")
                    .setOngoing(true)
                    .build();
            if (Build.VERSION.SDK_INT >= 34) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(7, n);
        }

        gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(MotionEvent e) { toggle(); return true; }
        });

        ball = new BubbleView(this);
        int size = dp(54);
        int type = Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        lp = new WindowManager.LayoutParams(size, size, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = dp(4);
        lp.y = dp(200);

        ball.setOnTouchListener((v, ev) -> {
            gd.onTouchEvent(ev);
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = ev.getRawX(); downY = ev.getRawY();
                    startX = lp.x; startY = lp.y; dragging = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = ev.getRawX() - downX, dy = ev.getRawY() - downY;
                    if (!dragging && (dx * dx + dy * dy) > dp(8) * dp(8)) dragging = true;
                    if (dragging) {
                        lp.x = startX + Math.round(dx);
                        lp.y = startY + Math.round(dy);
                        wm.updateViewLayout(ball, lp);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    return true;
            }
            return false;
        });

        try { wm.addView(ball, lp); } catch (Exception e) { }
    }

    String topPackage() {
        try {
            long now = System.currentTimeMillis();
            UsageEvents ev = usm.queryEvents(now - 15000, now);
            UsageEvents.Event e = new UsageEvents.Event();
            String last = null;
            while (ev != null && ev.hasNextEvent()) {
                ev.getNextEvent(e);
                if (e.getEventType() == 1) last = e.getPackageName();
            }
            return last;
        } catch (Exception ex) { return null; }
    }

    void toggle() {
        String target = sp.getString("pkg", null);
        if (target == null) return;
        String fg = topPackage();
        boolean close;
        if (fg != null) {
            close = target.equals(fg);
        } else {
            close = sp.getBoolean("state", false);
        }
        if (close) {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            home.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { startActivity(home); } catch (Exception e) { }
            try {
                ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                am.killBackgroundProcesses(target);
            } catch (Exception e) { }
            sp.edit().putBoolean("state", false).apply();
        } else {
            Intent li = getPackageManager().getLaunchIntentForPackage(target);
            if (li != null) {
                li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { startActivity(li); } catch (Exception e) { }
            }
            sp.edit().putBoolean("state", true).apply();
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try { if (ball != null) wm.removeView(ball); } catch (Exception e) { }
    }

    class BubbleView extends View {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        BubbleView(Context c) { super(c); }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float r = Math.min(w, h) / 2f;
            float cx = w / 2f, cy = h / 2f;

            p.setStyle(Paint.Style.FILL);
            p.setColor(0x40000000);
            canvas.drawCircle(cx, cy + r * 0.06f, r * 0.98f, p);

            p.setColor(0xF2E03131);
            canvas.drawCircle(cx, cy, r * 0.96f, p);

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(r * 0.09f);
            p.setColor(0xCCFFFFFF);
            canvas.drawCircle(cx, cy, r * 0.76f, p);

            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.WHITE);
            float bw = r * 0.16f, bh = r * 0.62f;
            canvas.drawRect(cx - r * 0.22f - bw / 2, cy - bh / 2, cx - r * 0.22f + bw / 2, cy + bh / 2, p);
            canvas.drawRect(cx + r * 0.22f - bw / 2, cy - bh / 2, cx + r * 0.22f + bw / 2, cy + bh / 2, p);
        }
    }
}
