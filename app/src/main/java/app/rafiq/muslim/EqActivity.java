package app.rafiq.muslim;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.audiofx.AudioEffect;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/**
 * The sheet that opens from the equaliser button of the media widget: on / off, the phone's presets, one slider per band, bass boost,
 * volume, and a link to the system equaliser. It is drawn in code (no layout file) and slides over whatever is on screen.
 */
public class EqActivity extends Activity {
    private static final int BG = 0xF20F1A16, CARD = 0x1FFFFFFF, INK = 0xFFFFFFFF, MUTED = 0xB3FFFFFF, GOLD = 0xFF3FA37A;

    private boolean ar;
    private LinearLayout body;
    private final java.util.List<TextView> chips = new java.util.ArrayList<>();
    private final java.util.List<SeekBar> bandBars = new java.util.ArrayList<>();
    private final java.util.List<TextView> bandVals = new java.util.ArrayList<>();

    static Intent intent(Context c) {
        return new Intent(c, EqActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    private int px(float v) { return Math.round(dp(v)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        ar = !"en".equals(WidgetData.snap(this).optString("lang", "ar"));
        boolean ok = EqEngine.available(this);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x66000000);
        root.setOnClickListener(v -> finish()); // a tap outside the sheet closes it
        root.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(BG);
        g.setCornerRadii(new float[]{dp(26), dp(26), dp(26), dp(26), 0, 0, 0, 0});
        sheet.setBackground(g);
        sheet.setPadding(px(18), px(10), px(18), px(18));
        sheet.setClickable(true);

        View grip = new View(this);
        GradientDrawable gg = new GradientDrawable(); gg.setColor(0x55FFFFFF); gg.setCornerRadius(dp(3));
        grip.setBackground(gg);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(px(40), px(5));
        glp.gravity = Gravity.CENTER_HORIZONTAL; glp.bottomMargin = px(10);
        sheet.addView(grip, glp);

        // header: title + on/off switch
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text(ar ? "المعادل الصوتي" : "Equalizer", 20, INK, true);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(EqEngine.enabled(this) && ok);
        sw.setEnabled(ok);
        sw.setOnCheckedChangeListener((v, on) -> { EqEngine.setEnabled(this, on); body.setAlpha(on ? 1f : 0.45f); });
        head.addView(sw);
        sheet.addView(head);

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setAlpha(sw.isChecked() ? 1f : 0.45f);
        sv.addView(body);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = px(6);
        sheet.addView(sv, slp);

        if (ok) buildEq(); else buildUnavailable();
        buildVolume();

        TextView sys = text(ar ? "فتح معادل النظام" : "Open the system equalizer", 14, GOLD, true);
        sys.setGravity(Gravity.CENTER);
        sys.setPadding(0, px(10), 0, px(4));
        sys.setOnClickListener(v -> openSystemEq());
        body.addView(sys);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.82f);
        sv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sheet, lp);
        setContentView(root);
        sheet.post(() -> { if (sheet.getHeight() > maxH) { ViewGroup.LayoutParams p = sheet.getLayoutParams(); p.height = maxH; sheet.setLayoutParams(p); } });
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setTypeface(plexFace(bold));
        return t;
    }

    private Typeface plexFace(boolean bold) {
        try {
            return Typeface.createFromAsset(getAssets(), bold ? "www/fonts/IBMPlexSansArabic-Bold.ttf" : "www/fonts/IBMPlexSansArabic-Medium.ttf");
        } catch (Exception e) { return bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT; }
    }

    private GradientDrawable pill(int color, float r) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(r)); return d; }

    private void buildEq() {
        // presets (the phone's own)
        int np = EqEngine.presets();
        if (np > 0) {
            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(this);
            for (int i = 0; i < np; i++) {
                final int idx = i;
                TextView c = text(presetLabel(EqEngine.presetName(i)), 13, INK, false);
                c.setPadding(px(14), px(7), px(14), px(7));
                c.setOnClickListener(v -> {
                    EqEngine.usePreset(this, idx);
                    for (int k = 0; k < bandBars.size(); k++) bandBars.get(k).setProgress(EqEngine.level(this, k) - EqEngine.range()[0]);
                    markPreset(idx);
                });
                LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cl.setMarginEnd(px(8));
                row.addView(c, cl);
                chips.add(c);
            }
            hs.addView(row);
            LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hl.topMargin = px(6); hl.bottomMargin = px(6);
            body.addView(hs, hl);
            markPreset(EqEngine.preset(this));
        }
        // one slider per band
        final short lo = EqEngine.range()[0], hi = EqEngine.range()[1];
        for (int i = 0; i < EqEngine.bands(); i++) {
            final int band = i;
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // low → high always runs left → right, like a real equaliser
            int hz = EqEngine.freq(i);
            TextView f = text(hz >= 1000 ? (hz % 1000 == 0 ? (hz / 1000) + "kHz" : String.format(java.util.Locale.US, "%.1fkHz", hz / 1000f)) : hz + "Hz", 12, MUTED, false);
            f.setGravity(Gravity.CENTER);
            r.addView(f, new LinearLayout.LayoutParams(px(54), ViewGroup.LayoutParams.WRAP_CONTENT));
            SeekBar sb = new SeekBar(this);
            sb.setMax(hi - lo);
            sb.setProgress(EqEngine.level(this, i) - lo);
            tint(sb);
            r.addView(sb, new LinearLayout.LayoutParams(0, px(38), 1f));
            TextView v = text(db(EqEngine.level(this, i)), 12, INK, true);
            v.setGravity(Gravity.CENTER);
            r.addView(v, new LinearLayout.LayoutParams(px(50), ViewGroup.LayoutParams.WRAP_CONTENT));
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int p, boolean user) {
                    v.setText(db(p + lo));
                    if (user) { EqEngine.setLevel(EqActivity.this, band, p + lo); markPreset(-1); }
                }
                @Override public void onStartTrackingTouch(SeekBar s) { }
                @Override public void onStopTrackingTouch(SeekBar s) { }
            });
            bandBars.add(sb); bandVals.add(v);
            body.addView(r);
        }
        if (EqEngine.hasBass()) {
            LinearLayout r = row(ar ? "تعزيز الجهير" : "Bass boost");
            SeekBar sb = new SeekBar(this);
            sb.setMax(1000); sb.setProgress(EqEngine.bass(this)); tint(sb);
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int p, boolean user) { if (user) EqEngine.setBass(EqActivity.this, p); }
                @Override public void onStartTrackingTouch(SeekBar s) { }
                @Override public void onStopTrackingTouch(SeekBar s) { }
            });
            r.addView(sb, new LinearLayout.LayoutParams(0, px(38), 1f));
            body.addView(r);
        }
        TextView rs = text(ar ? "إعادة الضبط" : "Reset", 13, MUTED, false);
        rs.setGravity(Gravity.CENTER);
        rs.setPadding(0, px(8), 0, px(2));
        rs.setOnClickListener(v -> {
            EqEngine.reset(this);
            for (int k = 0; k < bandBars.size(); k++) bandBars.get(k).setProgress(-EqEngine.range()[0]);
            markPreset(-1);
        });
        body.addView(rs);
    }

    private void buildUnavailable() {
        TextView t = text(ar ? "هذا الهاتف لا يسمح بمعادل داخل التطبيق. استخدم معادل النظام من الزر بالأسفل."
                : "This phone does not allow an equalizer inside the app. Use the system equalizer below.", 14, MUTED, false);
        t.setPadding(0, px(10), 0, px(6));
        body.addView(t);
    }

    private void buildVolume() {
        final AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        LinearLayout r = row(ar ? "مستوى الصوت" : "Volume");
        SeekBar sb = new SeekBar(this);
        sb.setMax(am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        sb.setProgress(am.getStreamVolume(AudioManager.STREAM_MUSIC));
        tint(sb);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean user) { if (user) am.setStreamVolume(AudioManager.STREAM_MUSIC, p, 0); }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        r.addView(sb, new LinearLayout.LayoutParams(0, px(38), 1f));
        body.addView(r);
    }

    /** A label on the left + room for a slider; used by the bass and volume rows. */
    private LinearLayout row(String label) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rl.topMargin = px(8);
        r.setLayoutParams(rl);
        TextView t = text(label, 13, MUTED, false);
        r.addView(t, new LinearLayout.LayoutParams(px(96), ViewGroup.LayoutParams.WRAP_CONTENT));
        return r;
    }

    private void tint(SeekBar sb) {
        sb.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));
        sb.setThumbTintList(android.content.res.ColorStateList.valueOf(GOLD));
        sb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x40FFFFFF));
    }

    private void markPreset(int sel) {
        for (int i = 0; i < chips.size(); i++) {
            boolean on = i == sel;
            chips.get(i).setBackground(pill(on ? GOLD : CARD, 18));
            chips.get(i).setTextColor(on ? 0xFF0C1411 : INK);
        }
    }

    private static String db(int mb) { return String.format(java.util.Locale.US, "%+.1f dB", mb / 100f); }

    /** The phone's preset names are in English ("Normal", "Rock"...): translate the usual ones when the app is in Arabic. */
    private String presetLabel(String n) {
        if (!ar || n == null) return n;
        String k = n.toLowerCase(java.util.Locale.US);
        String[][] m = {{"normal", "عادي"}, {"flat", "مسطّح"}, {"classical", "كلاسيكي"}, {"dance", "رقص"}, {"folk", "فولك"}, {"heavy metal", "هيفي ميتال"},
                {"hip hop", "هيب هوب"}, {"jazz", "جاز"}, {"pop", "بوب"}, {"rock", "روك"}, {"bass", "جهير"}, {"treble", "حدة"}, {"vocal", "صوت بشري"}};
        for (String[] e : m) if (k.equals(e[0])) return e[1];
        return n;
    }

    /** The equaliser of the phone maker, when there is one. */
    private void openSystemEq() {
        try {
            Intent i = new Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
                    .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, getPackageName())
                    .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0)
                    .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC);
            if (i.resolveActivity(getPackageManager()) != null) { startActivityForResult(i, 77); return; }
        } catch (Throwable ignored) { }
        android.widget.Toast.makeText(this, ar ? "لا يوجد معادل للنظام في هذا الهاتف" : "No system equalizer on this phone", android.widget.Toast.LENGTH_SHORT).show();
    }
}
