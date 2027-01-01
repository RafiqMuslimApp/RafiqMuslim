package app.rafiq.muslim;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

/** A small draggable bubble over other apps for a new channel post. Drag it to the bottom to close it. */
final class ChannelBubble {
    private static View shown;

    static void show(Context c, String title, String body, Intent open) {
        final Context app = c.getApplicationContext();
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                if (Build.VERSION.SDK_INT < 26 || !Settings.canDrawOverlays(app)
                        || !RafiqFcm.prefs(app).getBoolean("ch_bubble", true)) return;
                final WindowManager wm = (WindowManager) app.getSystemService(Context.WINDOW_SERVICE);
                close(wm);
                float dp = app.getResources().getDisplayMetrics().density;
                int height = app.getResources().getDisplayMetrics().heightPixels;
                TextView v = new TextView(app); v.setTypeface(android.graphics.Typeface.createFromAsset(app.getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
                v.setText("\u262A  " + (body.length() > 40 ? body.substring(0, 40) + "\u2026" : body));
                v.setContentDescription(title);
                v.setTextColor(Color.WHITE);
                v.setTextSize(14);
                v.setMaxWidth((int) (240 * dp));
                v.setPadding((int) (18 * dp), (int) (14 * dp), (int) (18 * dp), (int) (14 * dp));
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(Color.parseColor("#1F7A55"));
                bg.setCornerRadius(32 * dp);
                v.setBackground(bg);
                v.setElevation(8 * dp);
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
                lp.gravity = Gravity.TOP | Gravity.LEFT;
                lp.x = (int) (8 * dp);
                lp.y = height / 5;
                final float[] from = new float[4];
                v.setOnTouchListener((view, e) -> {
                    if (e.getAction() == MotionEvent.ACTION_DOWN) {
                        from[0] = e.getRawX(); from[1] = e.getRawY(); from[2] = lp.x; from[3] = lp.y;
                    } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        lp.x = (int) (from[2] + e.getRawX() - from[0]);
                        lp.y = (int) (from[3] + e.getRawY() - from[1]);
                        try { wm.updateViewLayout(view, lp); } catch (Exception ignored) { }
                    } else if (e.getAction() == MotionEvent.ACTION_UP) {
                        if (Math.hypot(e.getRawX() - from[0], e.getRawY() - from[1]) < 10 * dp) {
                            close(wm);
                            try { app.startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception ignored) { }
                        } else if (e.getRawY() > height * 0.85f) close(wm);
                    }
                    return true;
                });
                wm.addView(v, lp);
                shown = v;
            } catch (Throwable t) { Diag.log(app, "FCM_ERR", "bubble " + t); }
        });
    }

    private static void close(WindowManager wm) {
        if (shown != null) try { wm.removeView(shown); } catch (Exception ignored) { }
        shown = null;
    }
}
