package app.rafiq.muslim;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayDeque;
import java.util.Locale;

/** Native voice-message recorder for the chat: bottom panel with timer and a live microphone level wave. */
final class VoiceRecorder {
    interface Done { void onDone(File file, long ms, String error); }

    private static final long MAX_MS = 5 * 60 * 1000L;
    private static Dialog current;

    static void cancel() {
        if (current != null) current.dismiss();
    }

    static void show(final Activity act, File dir, boolean en, String sfHex, String txHex, String grHex, final Done done) {
        if (current != null) { done.onDone(null, 0, null); return; }
        final File out = new File(dir, "v" + System.currentTimeMillis() + ".m4a");
        final MediaRecorder rec = new MediaRecorder();
        try {
            rec.setAudioSource(MediaRecorder.AudioSource.MIC);
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            rec.setAudioSamplingRate(44100);
            rec.setAudioEncodingBitRate(48000);
            rec.setOutputFile(out.getAbsolutePath());
            rec.prepare();
            rec.start();
        } catch (Exception e) {
            rec.release();
            out.delete();
            done.onDone(null, 0, "mic");
            return;
        }

        final float dp = act.getResources().getDisplayMetrics().density;
        final int surface = hex(sfHex, Color.WHITE), ink = hex(txHex, Color.rgb(20, 33, 27)),
                accent = hex(grHex, Color.rgb(31, 122, 85)), red = Color.rgb(229, 72, 77);
        final long start = SystemClock.elapsedRealtime();
        final boolean[] send = { false };

        final Dialog d = new Dialog(act);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        box.setPadding(px(dp, 18), px(dp, 16), px(dp, 18), px(dp, 14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(surface);
        bg.setCornerRadius(30 * dp);
        bg.setStroke(px(dp, 1), alpha(ink, 36));
        box.setBackground(bg);

        // top line: blinking red dot, timer, live wave
        LinearLayout top = new LinearLayout(act);
        top.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(act);
        GradientDrawable round = new GradientDrawable();
        round.setShape(GradientDrawable.OVAL);
        round.setColor(red);
        dot.setBackground(round);
        AlphaAnimation blink = new AlphaAnimation(1f, 0.2f);
        blink.setDuration(650);
        blink.setRepeatMode(Animation.REVERSE);
        blink.setRepeatCount(Animation.INFINITE);
        dot.startAnimation(blink);
        final TextView time = text(act, "0:00", 18, ink);
        final Wave wave = new Wave(act, dp, accent);
        top.addView(dot, new LinearLayout.LayoutParams(px(dp, 10), px(dp, 10)));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(px(dp, 58), ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.setMargins(px(dp, 4), 0, px(dp, 8), 0);
        top.addView(time, tp);
        top.addView(wave, new LinearLayout.LayoutParams(0, px(dp, 46), 1));
        box.addView(top);

        // bottom line: delete and send, send on the side where the mic button is
        Icon no = new Icon(act, dp, false, alpha(red, 30), red);
        no.setContentDescription(en ? "Delete recording" : "حذف التسجيل");
        Icon yes = new Icon(act, dp, true, accent, Color.WHITE);
        yes.setContentDescription(en ? "Send" : "إرسال");
        yes.flip = !en; // the plane points the reading direction
        TextView title = text(act, en ? "Recording…" : "جارٍ التسجيل…", 13, alpha(ink, 150));
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, px(dp, 10), 0, 0);
        LinearLayout.LayoutParams small = new LinearLayout.LayoutParams(px(dp, 44), px(dp, 44));
        LinearLayout.LayoutParams big = new LinearLayout.LayoutParams(px(dp, 46), px(dp, 46));
        row.addView(en ? no : yes, en ? small : big);
        row.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(en ? yes : no, en ? big : small);
        box.addView(row);

        FrameLayout frame = new FrameLayout(act);
        frame.setPadding(px(dp, 10), 0, px(dp, 10), px(dp, 10));
        frame.addView(box);

        final Handler h = new Handler(Looper.getMainLooper());
        final Runnable tick = new Runnable() {
            @Override public void run() {
                long ms = SystemClock.elapsedRealtime() - start;
                int level = 0;
                try { level = rec.getMaxAmplitude(); } catch (Exception ignored) { }
                wave.push(level);
                long s = ms / 1000;
                time.setText(String.format(Locale.US, "%d:%02d", s / 60, s % 60));
                if (ms >= MAX_MS) { send[0] = true; d.dismiss(); return; }
                h.postDelayed(this, 80);
            }
        };

        no.setOnClickListener(v -> d.dismiss());
        yes.setOnClickListener(v -> { send[0] = true; d.dismiss(); });
        d.setOnDismissListener(x -> {
            h.removeCallbacks(tick);
            current = null;
            long ms = SystemClock.elapsedRealtime() - start;
            boolean ok = true;
            try { rec.stop(); } catch (Exception e) { ok = false; }
            rec.release();
            act.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            if (send[0] && ok && ms > 700) done.onDone(out, ms, null);
            else { out.delete(); done.onDone(null, 0, send[0] ? "short" : null); }
        });

        d.setContentView(frame);
        d.setCanceledOnTouchOutside(false);
        current = d;
        d.show();
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setDimAmount(0.25f);
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        act.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        h.post(tick);
    }

    /* press-and-hold recording: the page draws the bar, this only records */
    private static MediaRecorder held;
    private static File heldFile;
    private static long heldAt;

    static synchronized boolean holdStart(Activity act, File dir) {
        if (current != null || held != null) return false;
        MediaRecorder r = new MediaRecorder();
        File out = new File(dir, "v" + System.currentTimeMillis() + ".m4a");
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC);
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            r.setAudioSamplingRate(44100);
            r.setAudioEncodingBitRate(48000);
            r.setOutputFile(out.getAbsolutePath());
            r.prepare();
            r.start();
        } catch (Exception e) {
            r.release();
            out.delete();
            return false;
        }
        held = r; heldFile = out; heldAt = SystemClock.elapsedRealtime();
        return true;
    }

    static synchronized void holdStop(boolean send, Done done) {
        if (held == null) { done.onDone(null, 0, null); return; }
        long ms = SystemClock.elapsedRealtime() - heldAt;
        boolean ok = true;
        try { held.stop(); } catch (Exception e) { ok = false; }
        held.release();
        held = null;
        if (send && ok && ms > 700) done.onDone(heldFile, ms, null);
        else { heldFile.delete(); done.onDone(null, 0, send ? "short" : null); }
    }

    private static TextView text(Activity a, String s, int sp, int color) {
        TextView t = new TextView(a); t.setTypeface(android.graphics.Typeface.createFromAsset(a.getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private static int px(float dp, int v) { return (int) (v * dp + 0.5f); }

    private static int alpha(int color, int a) {
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }

    /** Accepts #rgb or #rrggbb coming from the page's theme; anything else falls back. */
    private static int hex(String s, int fallback) {
        if (s == null) return fallback;
        s = s.trim();
        if (s.matches("#[0-9a-fA-F]{3}")) s = "#" + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2) + s.charAt(3) + s.charAt(3);
        return s.matches("#[0-9a-fA-F]{6}") ? Color.parseColor(s) : fallback;
    }

    /** Round button with a drawn send arrow or trash can. */
    private static final class Icon extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean arrow;
        boolean flip;

        Icon(Activity a, float dp, boolean arrow, int background, int color) {
            super(a);
            this.arrow = arrow;
            fill.setColor(background);
            line.setColor(color);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(2.2f * dp);
            line.setStrokeCap(Paint.Cap.ROUND);
            line.setStrokeJoin(Paint.Join.ROUND);
            setClickable(true);
            setFocusable(true);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), u = w / 24f;
            c.drawCircle(w / 2f, h / 2f, Math.min(w, h) / 2f, fill);
            Path p = new Path();
            if (arrow) {
                if (flip) c.scale(-1f, 1f, w / 2f, h / 2f);
                line.setStyle(Paint.Style.FILL_AND_STROKE);
                p.moveTo(7.5f * u, 7 * u); p.lineTo(17.5f * u, 12 * u); p.lineTo(7.5f * u, 17 * u);
                p.lineTo(9.3f * u, 12 * u); p.close();
            } else {
                p.moveTo(7 * u, 8.5f * u); p.lineTo(17 * u, 8.5f * u);
                p.moveTo(10 * u, 6.5f * u); p.lineTo(14 * u, 6.5f * u);
                p.moveTo(8.5f * u, 8.5f * u); p.lineTo(9.3f * u, 17.5f * u); p.lineTo(14.7f * u, 17.5f * u); p.lineTo(15.5f * u, 8.5f * u);
            }
            c.drawPath(p, line);
        }
    }

    /** Scrolling bars, newest on the right; height follows the microphone level. */
    private static final class Wave extends View {
        private final ArrayDeque<Float> levels = new ArrayDeque<>();
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float dp;

        Wave(Activity a, float dp, int color) {
            super(a);
            this.dp = dp;
            p.setColor(color);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(3.5f * dp);
        }

        void push(int amplitude) {
            levels.addLast((float) Math.sqrt(Math.min(1f, amplitude / 20000f)));
            while (levels.size() > 120) levels.removeFirst();
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float x = getWidth() - 3 * dp, mid = getHeight() / 2f;
            java.util.Iterator<Float> it = levels.descendingIterator();
            while (it.hasNext() && x > 0) {
                float half = 2 * dp + it.next() * (mid - 5 * dp);
                c.drawLine(x, mid - half, x, mid + half, p);
                x -= 6.5f * dp;
            }
        }
    }
}
