package app.rafiq.muslim;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws every styled widget into a bitmap of the widget's REAL size, so any size the user resizes to is laid out correctly.
 * Only android.graphics is used (no views), which keeps rendering fast and lets the same code run on a desktop JVM for tests.
 */
public final class WxRender {
    public interface Fonts { Typeface get(String key); }   // keys: plex plexb amiri amirib serif serifb

    static final String[] AR_DAYS = {"الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};
    static final String[] EN_DAYS = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
    static final String[] AR_MON = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};
    static final String[] EN_MON = {"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"};
    static final String[] AR_HMON = {"محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"};
    static final String[] EN_HMON = {"Muharram", "Safar", "Rabi I", "Rabi II", "Jumada I", "Jumada II", "Rajab", "Shaban", "Ramadan", "Shawwal", "Dhu al-Qadah", "Dhu al-Hijjah"};
    static final String[] EN_PRAY = {"Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"};
    static final String[] AR_HEAD = {"ح", "ن", "ث", "ر", "خ", "ج", "س"};
    static final String[] EN_HEAD = {"S", "M", "T", "W", "T", "F", "S"};

    private static final class X {
        Canvas cv; WxCfg c; WxData d; Fonts f;
        float w, h, u;           // u = 1% of the shorter side
        boolean ar;
        ZonedDateTime t;
    }

    public static Bitmap render(WxCfg c, WxData d, Fonts f, int w, int h) {
        Bitmap bm = Bitmap.createBitmap(Math.max(8, w), Math.max(8, h), Bitmap.Config.ARGB_8888);
        X x = new X();
        x.cv = new Canvas(bm); x.c = c; x.d = d; x.f = f; x.w = bm.getWidth(); x.h = bm.getHeight();
        x.u = Math.min(x.w, x.h) / 100f;
        x.ar = "ar".equals(c.lang) || ("auto".equals(c.lang) && !"en".equals(d.appLang));
        x.t = Instant.ofEpochMilli(d.now).atZone(ZoneId.systemDefault());
        try { draw(x); } catch (RuntimeException e) { error(x); }
        return bm;
    }

    // ------------------------------------------------------------------ frame
    private static void draw(X x) {
        float r = x.c.radius / 100f * Math.min(x.w, x.h);
        RectF all = new RectF(0, 0, x.w, x.h);
        boolean media = "media_cover".equals(x.c.style); // the media widget paints its own background (cover / blur / colour + glass)
        boolean gl = x.c.glass > 0 && x.c.bgOn && !media; // transparent glass look (any style)
        if (x.c.bgOn && !media) { if (gl) x.cv.drawRoundRect(all, r, r, fill(argb(x.c.bgColor, Math.round(x.c.bgAlpha * 2.55f)))); else richBase(x, all, r); }
        if (media) mediaBack(x, all, r);
        x.cv.save();
        if (x.c.bgOn || x.c.borderOn) { Path clip = new Path(); clip.addRoundRect(all, r, r, Path.Direction.CW); x.cv.clipPath(clip); }
        if (gl) glassBase(x, all, r);
        float k = x.c.size / 100f;
        x.cv.scale(k, k, x.w / 2f, x.h / 2f);
        String s = x.c.style;
        switch (s) {
            case "clk_classic": analog(x, "classic"); break;
            case "clk_lines": analog(x, "lines"); break;
            case "clk_wide": analog(x, "wide"); break;
            case "clk_arab": analog(x, "arab"); break;
            case "clk_damas": analog(x, "damas"); break;
            case "dig_big": digital(x, 0); break;
            case "dig_serif": digital(x, 1); break;
            case "dig_ar": digital(x, 2); break;
            case "txt_day": textDay(x); break;
            case "txt_month": textMonth(x); break;
            case "cal_month": calMonth(x); break;
            case "cal_simple": calSimple(x); break;
            case "cal_dual": calDual(x); break;
            case "cal_bar": calBar(x); break;
            case "pr_ring": prRing(x, false); break;
            case "pr_simple": prRing(x, true); break;
            case "pr_row": prRow(x, false); break;
            case "pr_next": prRow(x, true); break;
            case "pr_list": prList(x); break;
            case "q_aya": quote(x, 0); break;
            case "q_dhikr": quote(x, 1); break;
            case "q_hadith": quote(x, 2); break;
            case "q_text": quote(x, 3); break;
            case "q_quote": quote(x, 4); break;
            case "sys_info": sysInfo(x); break;
            case "wx_now": weather(x); break;
            case "tb_count": tasbeeh(x); break;
            case "tl_ctl": tilawa(x); break;
            case "q_quran": quote(x, 5); break;
            case "media_cover": mediaFront(x); break;
            case "net_usage": netGuard(x); break;
            case "bar_search": searchBar(x); break;
            case "yr_dots": yearDots(x); break;
            case "photo": photo(x); break;
            case "pr_classic": prClassic(x); break;
            case "dt_classic": dtClassic(x); break;
            case "wx_classic": wxClassic(x); break;
            case "ad_classic": adClassic(x); break;
            case "tb_classic": tbClassic(x); break;
            case "qr_classic": qrClassic(x); break;
            case "tl_classic": tlClassic(x); break;
            default: analog(x, "classic");
        }
        x.cv.restore();
        if (x.c.borderOn) {
            float bw = x.c.borderW * 0.3f * x.u;
            RectF in = new RectF(bw / 2, bw / 2, x.w - bw / 2, x.h - bw / 2);
            Paint p = stroke(argb(x.c.borderColor, 255), bw);
            x.cv.drawRoundRect(in, Math.max(0, r - bw / 2), Math.max(0, r - bw / 2), p);
        }
    }

    /** Shade a colour: k > 0 mixes towards white, k < 0 towards black. */
    static int shade(int rgb, float k) {
        float t = Math.abs(k), to = k >= 0 ? 255f : 0f;
        int rr = Math.round(((rgb >> 16) & 255) * (1 - t) + to * t), gg = Math.round(((rgb >> 8) & 255) * (1 - t) + to * t), bb = Math.round((rgb & 255) * (1 - t) + to * t);
        return (rr << 16) | (gg << 8) | bb;
    }

    /** Rim-light colour for the corner glow: the background pushed towards the brand emerald (a plain lighter grey would look dull). */
    static int rimTint(int rgb) {
        int er = 0x2F, eg = 0xA0, eb = 0x77;
        int rr = Math.round(((rgb >> 16) & 255) * 0.55f + er * 0.45f), gg = Math.round(((rgb >> 8) & 255) * 0.55f + eg * 0.45f), bb = Math.round((rgb & 255) * 0.55f + eb * 0.45f);
        return (rr << 16) | (gg << 8) | bb;
    }

    /** Readable ink on top of the accent colour (dark on light accents such as gold, white on dark ones). */
    static int onAccent(int rgb) {
        double l = (0.2126 * ((rgb >> 16) & 255) + 0.7152 * ((rgb >> 8) & 255) + 0.0722 * (rgb & 255)) / 255.0;
        return l > 0.62 ? 0xFF14201B : 0xFFFFFFFF;
    }

    static boolean isLight(int rgb) {
        return (0.2126 * ((rgb >> 16) & 255) + 0.7152 * ((rgb >> 8) & 255) + 0.0722 * (rgb & 255)) / 255.0 > 0.62;
    }

    /** Eight-point-star lattice (two overlapping squares per cell, the classic khatam construction), faded out away from the start corner. */
    static void pattern(X x, RectF all, float r, int tint, int alpha) {
        float w = x.w, h = x.h, m = Math.min(w, h), cell = Math.max(m * 0.25f, 22f), s = cell * 0.34f, d = s * 1.4142f;
        Path p = new Path();
        for (float cy = cell * 0.5f - cell; cy < h + cell; cy += cell)
            for (float cx = cell * 0.5f - cell; cx < w + cell; cx += cell) {
                p.moveTo(cx - s, cy - s); p.lineTo(cx + s, cy - s); p.lineTo(cx + s, cy + s); p.lineTo(cx - s, cy + s); p.close();
                p.moveTo(cx - d, cy); p.lineTo(cx, cy - d); p.lineTo(cx + d, cy); p.lineTo(cx, cy + d); p.close();
            }
        Paint st = stroke(0xFFFFFFFF, Math.max(1f, x.u * 0.3f));
        float x0 = x.ar ? w : 0, x1 = x.ar ? w * 0.25f : w * 0.75f;
        st.setShader(new LinearGradient(x0, 0, x1, h * 0.95f, argb(tint, alpha), argb(tint, 0), Shader.TileMode.CLAMP));
        x.cv.save();
        Path clip = new Path(); clip.addRoundRect(all, r, r, Path.Direction.CW); x.cv.clipPath(clip);
        x.cv.drawPath(p, st);
        x.cv.restore();
    }

    /** The shared premium frame of every widget: a depth gradient of the background colour, a soft glow of the brand emerald from the top corner and of the accent from the bottom corner, a faint Islamic star lattice and a hairline metallic edge. Light backgrounds get a lighter, flatter treatment. */
    static void richBase(X x, RectF all, float r) {
        int a = Math.round(x.c.bgAlpha * 2.55f);
        float w = x.w, h = x.h, ka = a / 255f, m = Math.max(w, h);
        boolean light = isLight(x.c.bgColor);
        int tint = rimTint(x.c.bgColor);
        Paint g = new Paint(Paint.ANTI_ALIAS_FLAG);
        g.setShader(new LinearGradient(0, 0, w, h, new int[]{argb(shade(x.c.bgColor, light ? 0.6f : 0.14f), a), argb(x.c.bgColor, a), argb(shade(x.c.bgColor, light ? -0.08f : -0.45f), a)}, new float[]{0f, 0.48f, 1f}, Shader.TileMode.CLAMP));
        x.cv.drawRoundRect(all, r, r, g);
        // two soft aurora lights
        aurora(x, all, r, x.ar ? w * 0.92f : w * 0.08f, -h * 0.1f, m * 0.8f, tint, Math.round((light ? 80 : 150) * ka));
        aurora(x, all, r, x.ar ? 0 : w, h * 1.1f, m * 0.7f, x.c.color2, Math.round((light ? 45 : 75) * ka));
        // thin concentric rings in the far corner
        if (!"clk_arab".equals(x.c.style) && !"clk_damas".equals(x.c.style) && !"yr_dots".equals(x.c.style)) {
            x.cv.save();
            Path clip = new Path(); clip.addRoundRect(all, r, r, Path.Direction.CW); x.cv.clipPath(clip);
            for (int i = 1; i <= 4; i++)
                x.cv.drawCircle(x.ar ? 0 : w, 0, Math.min(w, h) * 0.2f * i, stroke(argb(light ? 0x1B2A24 : 0xFFFFFF, Math.round((22 - i * 4) * ka)), Math.max(1f, x.u * 0.6f)));
            x.cv.restore();
        }
        Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
        sheen.setShader(new LinearGradient(0, 0, 0, h * 0.45f, argb(0xFFFFFF, Math.round((light ? 70 : 22) * ka)), argb(0xFFFFFF, 0), Shader.TileMode.CLAMP));
        x.cv.drawRoundRect(all, r, r, sheen);
        float hw = Math.max(1f, x.u * 0.5f);
        Paint edge = stroke(0xFFFFFFFF, hw);
        edge.setShader(new LinearGradient(0, 0, w * 0.4f, h, argb(light ? 0x1B2A24 : 0xFFFFFF, Math.round((light ? 36 : 70) * ka)), argb(light ? 0x1B2A24 : 0xFFFFFF, Math.round((light ? 10 : 8) * ka)), Shader.TileMode.CLAMP));
        float rr = Math.max(0f, r - hw / 2f);
        x.cv.drawRoundRect(new RectF(hw / 2f, hw / 2f, w - hw / 2f, h - hw / 2f), rr, rr, edge);
    }

    static void aurora(X x, RectF all, float r, float cx, float cy, float rad, int rgb, int alpha) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(cx, cy, rad, argb(rgb, alpha), argb(rgb, 0), Shader.TileMode.CLAMP));
        x.cv.drawRoundRect(all, r, r, p);
    }

    /** Modern surface for inner cards and the highlighted item. */
    static void surface(X x, RectF b, float rad, boolean on) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int c = on ? x.c.color2 : x.c.color;
        p.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom, argb(c, on ? 105 : 38), argb(c, on ? 40 : 14), Shader.TileMode.CLAMP));
        x.cv.drawRoundRect(b, rad, rad, p);
        Paint e = stroke(0xFFFFFFFF, Math.max(1f, x.u * 0.45f));
        e.setShader(new LinearGradient(0, b.top, 0, b.bottom, argb(c, on ? 190 : 75), argb(c, 8), Shader.TileMode.CLAMP));
        x.cv.drawRoundRect(b, rad, rad, e);
    }

    private static void error(X x) {
        Paint p = tp(x, "plex", false, x.c.color, 255, Math.min(x.w, x.h) * 0.12f, Paint.Align.CENTER, 0);
        x.cv.drawText("!", x.w / 2, x.h / 2, p);
    }

    // ------------------------------------------------------------------ paints & text
    static int argb(int rgb, int a) { return (Math.max(0, Math.min(255, a)) << 24) | (rgb & 0xFFFFFF); }

    static Paint fill(int argb) { Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setStyle(Paint.Style.FILL); p.setColor(argb); return p; }

    static Paint stroke(int argb, float w) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(argb);
        return p;
    }

    static boolean hasArabic(String s) {
        for (int i = 0; i < s.length(); i++) { char ch = s.charAt(i); if (ch >= 0x0600 && ch <= 0x06FF) return true; }
        return false;
    }

    static Paint tp(X x, String font, boolean bold, int rgb, int alpha, float size, Paint.Align al, float trackEm) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        String fnt = ("plex".equals(font) || "amiri".equals(font) || "serif".equals(font) || "light".equals(font) || "semi".equals(font)) ? font : "plex";
        String key = fnt + (bold ? "b" : "");
        Typeface tf = x.f == null ? null : x.f.get(key);
        if (tf != null) p.setTypeface(tf);
        p.setTextSize(size); p.setColor(argb(rgb, alpha)); p.setTextAlign(al);
        if (trackEm > 0) p.setLetterSpacing(trackEm);
        if (x.c.shadow) p.setShadowLayer(size * 0.07f + 1f, 0, size * 0.04f + 1f, 0x99000000);
        return p;
    }

    /** Main text colour paint using the widget's chosen font. */
    static Paint mt(X x, float size, int alpha, boolean bold) { return tp(x, x.c.font, bold, x.c.color, alpha, size, Paint.Align.CENTER, 0); }

    static int softAlpha() { return 165; }

    static int dateRgb(X x) { return x.c.dateColor >= 0 ? x.c.dateColor : x.c.color; }
    static int dateAlpha(X x) { return x.c.dateColor >= 0 ? 255 : softAlpha(); }
    static float k2(X x) { return x.c.size2 / 100f; }

    static void drawC(X x, Paint p, String s, float cx, float cy, boolean digits) {
        p.setTextAlign(Paint.Align.CENTER);
        float base;
        if (digits) base = cy + p.getTextSize() * 0.36f;
        else { Paint.FontMetrics fm = p.getFontMetrics(); base = cy - (fm.ascent + fm.descent) / 2f; }
        x.cv.drawText(s, cx, base, p);
    }

    static float fit(Paint p, String s, float maxW, float maxH, float hi) {
        float lo = 6, best = 6;
        for (int i = 0; i < 16; i++) {
            float mid = (lo + hi) / 2f;
            p.setTextSize(mid);
            if (p.measureText(s) <= maxW && mid <= maxH) { best = mid; lo = mid; } else hi = mid;
        }
        p.setTextSize(best);
        return best;
    }

    static String nm(X x, String s) {
        boolean indic = "indic".equals(x.c.nums) || ("auto".equals(x.c.nums) && x.ar);
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') b.append(indic ? (char) ('٠' + (ch - '0')) : ch);
            else if (ch >= '٠' && ch <= '٩') b.append(indic ? ch : (char) ('0' + (ch - '٠')));
            // بالأرقام العربية النقطة شبه الصفر (٠)، فالكسر يتكتب بفاصلة: ١،٠
            else if (ch == '.' && indic && i > 0 && i + 1 < s.length() && Character.isDigit(s.charAt(i - 1)) && Character.isDigit(s.charAt(i + 1))) b.append('،');
            else b.append(ch);
        }
        return b.toString();
    }

    static String two(int v) { return v < 10 ? "0" + v : String.valueOf(v); }

    // ------------------------------------------------------------------ dates
    private static final class D { int wd, day, mon, year; String wdName, monName; }

    static D date(X x, boolean hijri) {
        D o = new D();
        o.wd = x.t.getDayOfWeek().getValue() % 7;
        o.wdName = x.ar ? AR_DAYS[o.wd] : EN_DAYS[o.wd];
        if (hijri) {
            HijrahDate hd = HijrahDate.from(x.t.toLocalDate().plusDays(x.d.hoff));
            o.day = hd.get(ChronoField.DAY_OF_MONTH); o.mon = hd.get(ChronoField.MONTH_OF_YEAR) - 1; o.year = hd.get(ChronoField.YEAR_OF_ERA);
            o.monName = x.ar ? AR_HMON[o.mon] : EN_HMON[o.mon];
        } else {
            o.day = x.t.getDayOfMonth(); o.mon = x.t.getMonthValue() - 1; o.year = x.t.getYear();
            o.monName = x.ar ? AR_MON[o.mon] : EN_MON[o.mon];
        }
        return o;
    }

    static String dateLine(X x) {
        D o = date(x, "hijri".equals(x.c.cal));
        return nm(x, o.wdName + (x.ar ? "، " : ", ") + o.day + " " + o.monName + " " + o.year);
    }

    // ------------------------------------------------------------------ analog clocks
    static void hand(X x, float cx, float cy, float ang, float len, float tail, float wid, int argb) {
        double a = Math.toRadians(ang);
        float dx = (float) Math.sin(a), dy = (float) -Math.cos(a);
        x.cv.drawLine(cx - dx * tail, cy - dy * tail, cx + dx * len, cy + dy * len, stroke(argb, wid));
    }

    /** Intersection of a ray from the centre (angle clockwise from 12) with the rectangle |x|<=hw, |y|<=hh: {dx, dy, distance}. */
    static float[] ray(float hw, float hh, double deg) {
        double a = Math.toRadians(deg), dx = Math.sin(a), dy = -Math.cos(a);
        double tx = Math.abs(dx) < 1e-6 ? 1e9 : hw / Math.abs(dx), ty = Math.abs(dy) < 1e-6 ? 1e9 : hh / Math.abs(dy);
        return new float[]{(float) dx, (float) dy, (float) Math.min(tx, ty)};
    }

    static void analog(X x, String v) {
        int hr = x.t.getHour(), mi = x.t.getMinute(), se = x.t.getSecond();
        float aH = ((hr % 12) + mi / 60f) * 30f, aM = (mi + se / 60f) * 6f, aS = se * 6f;
        float cx = x.w / 2f, cy = x.h / 2f;
        float R = Math.min(x.w, x.h) / 2f * ("wide".equals(v) ? 1f : 0.9f);
        int col = argb(x.c.color, 255), acc = argb(x.c.color2, 255);
        boolean showSec = x.c.sec;
        float hw = 0, hh = 0;
        if ("wide".equals(v)) {
            float m = x.h * 0.09f;
            hw = x.w / 2f - m; hh = x.h / 2f - m;
            String hs = nm(x, x.c.h24 ? two(hr) : String.valueOf(hr % 12 == 0 ? 12 : hr % 12)), ms = two(mi);
            ms = nm(x, ms);
            Paint p = tp(x, x.c.font, true, x.c.color, 255, Math.min(x.h * 0.5f, hw * 0.46f), Paint.Align.CENTER, 0);
            drawC(x, p, hs, cx - hw * 0.5f, cy, true);
            drawC(x, p, ms, cx + hw * 0.5f, cy, true);
            for (int i = 0; i < 12; i++) {
                float[] rr = ray(hw, hh, i * 30.0);
                boolean q = i % 3 == 0;
                float L = (q ? 0.16f : 0.09f) * x.h;
                x.cv.drawLine(cx + rr[0] * rr[2], cy + rr[1] * rr[2], cx + rr[0] * (rr[2] - L), cy + rr[1] * (rr[2] - L), stroke(argb(x.c.color, q ? 255 : 150), q ? x.h * 0.03f : x.h * 0.02f));
            }
            float[] a1 = ray(hw, hh, aH), a2 = ray(hw, hh, aM);
            float dr = x.h * 0.05f;
            Paint halo = fill(argb(x.c.color2, 110));
            halo.setMaskFilter(new BlurMaskFilter(dr * 1.4f, BlurMaskFilter.Blur.NORMAL));
            float mxp = cx + a2[0] * (a2[2] - x.h * 0.05f), myp = cy + a2[1] * (a2[2] - x.h * 0.05f);
            x.cv.drawCircle(mxp, myp, dr * 1.5f, halo);
            x.cv.drawCircle(mxp, myp, dr, fill(acc));
            float hxp = cx + a1[0] * (a1[2] - x.h * 0.05f), hyp = cy + a1[1] * (a1[2] - x.h * 0.05f);
            x.cv.drawCircle(hxp, hyp, dr * 0.8f, fill(argb(x.c.dateColor >= 0 ? x.c.dateColor : 0x0E211B, 255)));
            x.cv.drawCircle(hxp, hyp, dr * 0.8f, stroke(col, dr * 0.34f));
            return;
        }
        if ("classic".equals(v)) {
            x.cv.drawCircle(cx, cy, R * 0.98f, fill(argb(x.c.color, 12)));
            x.cv.drawCircle(cx, cy, R * 0.98f, stroke(argb(x.c.color2, 120), R * 0.016f));
            for (int i = 0; i < 60; i++) {
                double a = Math.toRadians(i * 6.0);
                boolean q = i % 5 == 0;
                float L = (q ? 0.075f : 0.03f) * R, o = R * 0.925f;
                x.cv.drawLine(cx + (float) Math.sin(a) * o, cy - (float) Math.cos(a) * o, cx + (float) Math.sin(a) * (o - L), cy - (float) Math.cos(a) * (o - L),
                        stroke(q ? argb(x.c.color2, 235) : argb(x.c.color, 90), q ? 0.03f * R : 0.012f * R));
            }
            Paint p = tp(x, x.c.font, true, x.c.color, 245, R * 0.145f, Paint.Align.CENTER, 0);
            for (int n = 1; n <= 12; n++) {
                double a = Math.toRadians(n * 30.0);
                drawC(x, p, nm(x, String.valueOf(n)), cx + (float) Math.sin(a) * R * 0.71f, cy - (float) Math.cos(a) * R * 0.71f, true);
            }
        } else if ("lines".equals(v)) {
            for (int i = 0; i < 60; i++) {
                double a = Math.toRadians(i * 6.0);
                float L = (i % 5 == 0 ? 0.13f : 0.06f) * R, o = R * 0.97f;
                x.cv.drawLine(cx + (float) Math.sin(a) * o, cy - (float) Math.cos(a) * o, cx + (float) Math.sin(a) * (o - L), cy - (float) Math.cos(a) * (o - L),
                        stroke(argb(x.c.color, i % 5 == 0 ? 255 : 140), (i % 5 == 0 ? 0.03f : 0.014f) * R));
            }
        } else if ("arab".equals(v)) {
            Path petal = new Path();
            petal.moveTo(cx, cy - R * 0.28f); petal.lineTo(cx + R * 0.19f, cy - R * 0.58f); petal.lineTo(cx, cy - R * 0.9f); petal.lineTo(cx - R * 0.19f, cy - R * 0.58f); petal.close();
            for (int k = 0; k < 12; k++) {
                x.cv.save(); x.cv.rotate(k * 30f, cx, cy);
                x.cv.drawPath(petal, fill(argb(x.c.color, 34)));
                x.cv.drawPath(petal, stroke(argb(x.c.color, 70), R * 0.012f));
                x.cv.restore();
            }
            x.cv.drawCircle(cx, cy, R * 0.26f, fill(argb(x.c.color, 22)));
            x.cv.drawCircle(cx, cy, R * 0.96f, stroke(argb(x.c.color, 60), R * 0.012f));
            Paint p = tp(x, x.c.font, true, x.c.color, 230, R * 0.12f, Paint.Align.CENTER, 0);
            int[] ns = {12, 3, 6, 9};
            for (int i = 0; i < 4; i++) { double a = Math.toRadians(i * 90.0); drawC(x, p, nm(x, String.valueOf(ns[i])), cx + (float) Math.sin(a) * R * 0.74f, cy - (float) Math.cos(a) * R * 0.74f, true); }
        } else { // damas: 8-point star lattice
            for (int sq = 0; sq < 2; sq++) {
                Path s = new Path();
                for (int i = 0; i < 4; i++) {
                    double a = Math.toRadians(45.0 + i * 90.0 + sq * 45.0);
                    float px = cx + (float) Math.sin(a) * R * 0.92f, py = cy - (float) Math.cos(a) * R * 0.92f;
                    if (i == 0) s.moveTo(px, py); else s.lineTo(px, py);
                }
                s.close();
                x.cv.drawPath(s, fill(argb(x.c.color, 30)));
                x.cv.drawPath(s, stroke(argb(x.c.color, 80), R * 0.014f));
            }
            Path oct = new Path();
            for (int i = 0; i < 8; i++) {
                double a = Math.toRadians(i * 45.0 + 22.5);
                float px = cx + (float) Math.sin(a) * R * 0.5f, py = cy - (float) Math.cos(a) * R * 0.5f;
                if (i == 0) oct.moveTo(px, py); else oct.lineTo(px, py);
            }
            oct.close();
            x.cv.drawPath(oct, stroke(argb(x.c.color, 90), R * 0.014f));
            for (int i = 0; i < 8; i++) { double a = Math.toRadians(i * 45.0); x.cv.drawCircle(cx + (float) Math.sin(a) * R * 0.72f, cy - (float) Math.cos(a) * R * 0.72f, R * 0.03f, fill(argb(x.c.color, 120))); }
            x.cv.drawCircle(cx, cy, R * 0.96f, stroke(argb(x.c.color, 60), R * 0.012f));
            Paint p = tp(x, x.c.font, true, x.c.color, 235, R * 0.11f, Paint.Align.CENTER, 0);
            int[] ns = {12, 3, 6, 9};
            for (int i = 0; i < 4; i++) { double a = Math.toRadians(i * 90.0); drawC(x, p, nm(x, String.valueOf(ns[i])), cx + (float) Math.sin(a) * R * 0.86f, cy - (float) Math.cos(a) * R * 0.86f, true); }
        }
        if (x.c.dateOn && !"arab".equals(v) && !"damas".equals(v)) {
            D o = date(x, "hijri".equals(x.c.cal));
            Paint p = tp(x, x.c.font, false, dateRgb(x), dateAlpha(x), R * 0.105f * k2(x) * x.c.dateSize / 100f, Paint.Align.CENTER, 0);
            drawC(x, p, nm(x, o.wdName), cx, cy + R * 0.42f, false);
        }
        boolean thin = "lines".equals(v);
        float hwid = R * (thin ? 0.05f : 0.075f), mwid = R * (thin ? 0.035f : 0.058f);
        boolean cls = "classic".equals(v);
        hand(x, cx, cy, aH, R * 0.48f, cls ? R * 0.1f : 0, hwid, cls ? acc : col);
        hand(x, cx, cy, aM, R * 0.76f, cls ? R * 0.12f : 0, mwid, col);
        if (showSec) hand(x, cx, cy, aS, R * 0.86f, R * 0.16f, R * 0.018f, cls ? col : acc);
        if (cls) {
            x.cv.drawCircle(cx, cy, R * 0.075f, fill(acc));
            x.cv.drawCircle(cx, cy, R * 0.03f, fill(argb(x.c.bgColor, 255)));
        } else x.cv.drawCircle(cx, cy, R * (showSec ? 0.055f : 0.045f), fill(showSec ? acc : col));
    }

    // ------------------------------------------------------------------ digital & text styles
    static void digital(X x, int variant) {
        int hr = x.t.getHour(), mi = x.t.getMinute();
        String hs = x.c.h24 ? two(hr) : String.valueOf(hr % 12 == 0 ? 12 : hr % 12);
        String s = nm(x, hs + ":" + two(mi));
        boolean bold = variant == 0 || variant == 2 || x.c.bold;
        String font = variant == 2 && "plex".equals(x.c.font) ? "amiri" : x.c.font;
        Paint p = tp(x, font, bold, x.c.color, 255, 40, Paint.Align.CENTER, x.c.track > 0 ? x.c.track / 100f : (variant == 1 ? 0.04f : 0));
        if (variant == 0) p.setTextScaleX(0.74f);
        float pad = x.c.pad * x.u;
        boolean line = x.c.dateOn;
        float maxH = (x.h - 2 * pad) * (line ? 0.62f : 0.82f);
        fit(p, s, x.w - 2 * pad, maxH, 600f);
        float cy = line ? x.h * 0.44f : x.h / 2f;
        drawC(x, p, s, x.w / 2f, cy, true);
        if (line) {
            Paint q = tp(x, x.c.font, false, dateRgb(x), dateAlpha(x), Math.min(x.h * 0.11f, x.w * 0.06f) * k2(x) * x.c.dateSize / 100f, Paint.Align.CENTER, 0);
            drawC(x, q, dateLine(x), x.w / 2f, x.h * 0.86f, false);
        }
    }

    static float trackFor(X x, boolean latinWord) { return x.c.track > 0 ? x.c.track / 100f : (latinWord ? 0.12f : 0f); }

    static void textDay(X x) {
        D o = date(x, "hijri".equals(x.c.cal));
        String s = x.ar ? o.wdName : o.wdName.toUpperCase();
        String font = x.ar && "plex".equals(x.c.font) ? "amiri" : (!x.ar && "plex".equals(x.c.font) ? "serif" : x.c.font);
        Paint p = tp(x, font, x.ar || x.c.bold, x.c.color, 255, 40, Paint.Align.CENTER, x.ar ? 0 : trackFor(x, true));
        float pad = x.c.pad * x.u;
        fit(p, s, x.w - 2 * pad - x.w * 0.04f, (x.h - 2 * pad) * (x.c.dateOn ? 0.6f : 0.8f), 600f);
        drawC(x, p, s, x.w / 2f, x.c.dateOn ? x.h * 0.45f : x.h / 2f, false);
        if (x.c.dateOn) {
            Paint q = tp(x, x.c.font, false, dateRgb(x), dateAlpha(x), Math.min(x.h * 0.11f, x.w * 0.06f) * k2(x) * x.c.dateSize / 100f, Paint.Align.CENTER, 0);
            drawC(x, q, nm(x, o.day + " " + o.monName + " " + o.year), x.w / 2f, x.h * 0.86f, false);
        }
    }

    static void textMonth(X x) {
        D o = date(x, "hijri".equals(x.c.cal));
        String s = x.ar ? o.monName : o.monName.toUpperCase();
        String font = x.ar && "plex".equals(x.c.font) ? "amiri" : (!x.ar && "plex".equals(x.c.font) ? "serif" : x.c.font);
        float pad = x.c.pad * x.u;
        Paint p = tp(x, font, x.ar || x.c.bold, x.c.color, 255, 40, Paint.Align.CENTER, x.ar ? 0 : trackFor(x, true));
        fit(p, s, x.w - 2 * pad - x.w * 0.04f, (x.h - 2 * pad) * (x.c.dateOn ? 0.6f : 0.8f), 600f);
        drawC(x, p, s, x.w / 2f, x.c.dateOn ? x.h * 0.45f : x.h / 2f, false);
        if (x.c.dateOn) {
            Paint q = tp(x, x.c.font, false, x.c.color2, 255, Math.min(x.h * 0.11f, x.w * 0.06f) * k2(x) * x.c.dateSize / 100f, Paint.Align.CENTER, 0);
            drawC(x, q, nm(x, o.wdName + (x.ar ? "، " : ", ") + o.day), x.w / 2f, x.h * 0.86f, false);
        }
    }

    // ------------------------------------------------------------------ calendars
    static void calMonth(X x) {
        boolean hj = "hijri".equals(x.c.cal);
        LocalDate first; int days, today;
        D o = date(x, hj);
        if (hj) {
            HijrahDate hd = HijrahDate.from(x.t.toLocalDate().plusDays(x.d.hoff));
            first = LocalDate.from(hd.with(ChronoField.DAY_OF_MONTH, 1)); days = hd.lengthOfMonth(); today = hd.get(ChronoField.DAY_OF_MONTH);
        } else {
            first = x.t.toLocalDate().withDayOfMonth(1); days = x.t.toLocalDate().lengthOfMonth(); today = x.t.getDayOfMonth();
        }
        int off = first.getDayOfWeek().getValue() % 7;
        int rows = (off + days + 6) / 7;
        float padX = Math.max(x.w * 0.05f, x.c.pad * x.u), padY = Math.max(x.h * 0.05f, x.c.pad * x.u * 0.8f);
        int lines = rows + 1 + (x.c.dateOn ? 1 : 0);
        float cw = (x.w - 2 * padX) / 7f, ch = (x.h - 2 * padY) / lines;
        float fs = Math.min(cw, ch) * 0.5f;
        float top = padY;
        if (x.c.dateOn) {
            Paint tpnt = tp(x, x.c.font, true, x.c.color2, 255, ch * 0.55f * k2(x), Paint.Align.CENTER, 0);
            drawC(x, tpnt, nm(x, o.monName + " " + o.year), x.w / 2f, top + ch / 2f, false);
            top += ch;
        }
        String[] head = x.ar ? AR_HEAD : EN_HEAD;
        Paint hp = tp(x, x.c.font, false, x.c.color, 150, fs * 0.82f * k2(x), Paint.Align.CENTER, 0);
        Paint np = tp(x, x.c.font, false, x.c.color, 235, fs * k2(x), Paint.Align.CENTER, 0);
        for (int i = 0; i < 7; i++) drawC(x, hp, head[i], colX(x, i, padX, cw), top + ch / 2f, false);
        for (int d = 1; d <= days; d++) {
            int idx = off + d - 1, r = idx / 7, c = idx % 7;
            float px = colX(x, c, padX, cw), py = top + ch * (r + 1) + ch / 2f;
            Paint pp = np;
            if (d == today) {
                x.cv.drawCircle(px, py, Math.min(cw, ch) * 0.46f, fill(argb(x.c.color2, 255)));
                pp = tp(x, x.c.font, true, onAccent(argb(x.c.color2, 255)) & 0xFFFFFF, 255, fs * k2(x), Paint.Align.CENTER, 0);
            }
            drawC(x, pp, nm(x, String.valueOf(d)), px, py, true);
        }
    }

    static float colX(X x, int i, float padX, float cw) { return x.ar ? x.w - padX - (i + 0.5f) * cw : padX + (i + 0.5f) * cw; }

    static void calSimple(X x) {
        D o = date(x, "hijri".equals(x.c.cal));
        String font = x.c.font;
        float k = k2(x) * x.c.dateSize / 100f;
        Paint a = tp(x, font, false, dateRgb(x), dateAlpha(x), x.h * 0.12f * k, Paint.Align.CENTER, 0);
        drawC(x, a, o.wdName, x.w / 2f, x.h * 0.2f, false);
        Paint n = tp(x, font, true, x.c.color, 255, 40, Paint.Align.CENTER, 0);
        String ds = nm(x, String.valueOf(o.day));
        fit(n, ds, x.w * 0.8f, x.h * 0.46f, 500f);
        drawC(x, n, ds, x.w / 2f, x.h * 0.5f, true);
        Paint m = tp(x, font, false, dateRgb(x), dateAlpha(x), x.h * 0.13f * k, Paint.Align.CENTER, 0);
        drawC(x, m, o.monName, x.w / 2f, x.h * 0.8f, false);
    }

    static void calDual(X x) {
        D g = date(x, false), hj = date(x, true);
        String font = x.ar && "plex".equals(x.c.font) ? "amiri" : x.c.font;
        D left = x.ar ? g : hj, right = x.ar ? hj : g;
        D[] side = {right, left};
        float pad = x.c.pad * x.u;
        for (int i = 0; i < 2; i++) {
            float cx = i == 0 ? x.w * 0.75f : x.w * 0.25f, hw = x.w * 0.5f - 2 * pad;
            Paint n = tp(x, "plex", true, x.c.color, 255, 40, Paint.Align.CENTER, 0);
            String ds = nm(x, String.valueOf(side[i].day));
            fit(n, ds, hw * 0.9f, (x.h - 2 * pad) * 0.55f, 500f);
            drawC(x, n, ds, cx, x.h * 0.42f, true);
            Paint m = tp(x, font, x.ar, i == 0 ? x.c.color : x.c.color, 255, 40, Paint.Align.CENTER, 0);
            fit(m, side[i].monName, hw * 0.95f, x.h * 0.2f * k2(x), 300f);
            drawC(x, m, side[i].monName, cx, x.h * 0.78f, false);
        }
        x.cv.drawLine(x.w / 2f, x.h * 0.18f, x.w / 2f, x.h * 0.82f, stroke(argb(x.c.color, 60), x.u * 0.5f));
    }

    static void calBar(X x) {
        String s = dateLine(x);
        Paint p = tp(x, x.c.font, x.c.bold, x.c.color, 255, 40, Paint.Align.CENTER, 0);
        float pad = Math.max(x.c.pad * x.u, x.h * 0.12f);
        fit(p, s, x.w - 2 * pad, x.h * 0.5f * k2(x), 200f);
        drawC(x, p, s, x.w / 2f, x.h / 2f, false);
    }

    // ------------------------------------------------------------------ prayer styles
    static String pname(X x, int i) { return x.ar ? x.d.pname[i] : EN_PRAY[i]; }

    static String plab(X x, int i) {
        String s = x.d.plab[i] == null ? "--:--" : x.d.plab[i];
        if (!x.ar) s = s.replace("ص", "AM").replace("م", "PM");
        return nm(x, s);
    }

    static String countdown(X x) {
        long mins = Math.max(0, (x.d.nextAt - x.d.now + 59999L) / 60000L);
        return nm(x, two((int) (mins / 60)) + ":" + two((int) (mins % 60)));
    }

    static float progress(X x) {
        if (x.d.nextAt <= x.d.prevAt) return 0f;
        return Math.max(0f, Math.min(1f, (x.d.now - x.d.prevAt) / (float) (x.d.nextAt - x.d.prevAt)));
    }

    static boolean noPrayer(X x) {
        if (x.d.hasPrayer) return false;
        Paint p = tp(x, x.c.font, false, x.c.color, 200, Math.min(x.w * 0.07f, x.h * 0.16f), Paint.Align.CENTER, 0);
        drawC(x, p, x.ar ? "افتح التطبيق لتحميل المواقيت" : "Open the app to load prayer times", x.w / 2f, x.h / 2f, false);
        return true;
    }

    static void prRing(X x, boolean simple) {
        if (noPrayer(x)) return;
        float cx = x.w / 2f, cy = x.h / 2f, R = Math.min(x.w, x.h) / 2f * 0.9f;
        float sw = R * (simple ? 0.06f : 0.1f), rr = R - sw / 2f;
        RectF ov = new RectF(cx - rr, cy - rr, cx + rr, cy + rr);
        x.cv.drawCircle(cx, cy, rr, stroke(argb(x.c.color, 38), sw));
        float pr = progress(x);
        if (pr > 0.004f) {
            Paint gl = stroke(argb(x.c.color2, 95), sw * 1.9f);
            gl.setMaskFilter(new BlurMaskFilter(Math.max(2f, sw * 1.1f), BlurMaskFilter.Blur.NORMAL));
            x.cv.drawArc(ov, -90f, 360f * pr, false, gl);
            x.cv.drawArc(ov, -90f, 360f * pr, false, stroke(argb(x.c.color2, 255), sw));
        }
        String name = pname(x, x.d.next), time = plab(x, x.d.next), cd = countdown(x);
        if (simple) {
            Paint p = tp(x, "plex".equals(x.c.font) && x.ar ? "amiri" : x.c.font, true, x.c.color, 255, 40, Paint.Align.CENTER, 0);
            fit(p, name, R * 1.25f, R * 0.5f, 300f);
            drawC(x, p, name, cx, cy - R * 0.06f, false);
            Paint q = tp(x, x.c.font, false, dateRgb(x), dateAlpha(x), R * 0.16f * k2(x), Paint.Align.CENTER, 0);
            drawC(x, q, (x.ar ? "بعد " : "in ") + cd, cx, cy + R * 0.34f, false);
            Paint t = tp(x, x.c.font, false, x.c.color, 190, R * 0.14f * k2(x), Paint.Align.CENTER, 0);
            drawC(x, t, time, cx, cy - R * 0.42f, false);
        } else {
            Paint a = tp(x, x.c.font, false, dateRgb(x), dateAlpha(x), R * 0.15f * k2(x), Paint.Align.CENTER, 0);
            drawC(x, a, name, cx, cy - R * 0.38f, false);
            Paint p = tp(x, x.c.font, true, x.c.color, 255, 40, Paint.Align.CENTER, 0);
            fit(p, cd, R * 1.3f, R * 0.5f, 300f);
            drawC(x, p, cd, cx, cy + R * 0.02f, true);
            Paint b = tp(x, x.c.font, false, dateRgb(x), dateAlpha(x), R * 0.15f * k2(x), Paint.Align.CENTER, 0);
            drawC(x, b, time, cx, cy + R * 0.42f, false);
        }
    }

    static final int[] FIVE = {0, 2, 3, 4, 5};

    static void prRow(X x, boolean nextStyle) {
        if (noPrayer(x)) return;
        float pad = Math.max(x.c.pad * x.u, x.w * 0.04f), w = x.w, h = x.h;
        float k = k2(x);
        String name = pname(x, x.d.next), cd = countdown(x);
        if (nextStyle) {
            Paint p = tp(x, "plex".equals(x.c.font) && x.ar ? "amiri" : x.c.font, true, x.c.color, 255, 40, Paint.Align.CENTER, 0);
            fit(p, name, w * 0.42f, h * 0.3f * k, 300f);
            p.setTextAlign(x.ar ? Paint.Align.RIGHT : Paint.Align.LEFT);
            Paint.FontMetrics fm = p.getFontMetrics();
            x.cv.drawText(name, x.ar ? w - pad : pad, h * 0.24f - (fm.ascent + fm.descent) / 2f, p);
            Paint t = tp(x, x.c.font, true, x.c.color, 255, h * 0.2f * k, x.ar ? Paint.Align.LEFT : Paint.Align.RIGHT, 0);
            x.cv.drawText(plab(x, x.d.next), x.ar ? pad : w - pad, h * 0.2f + h * 0.2f * k * 0.36f, t);
            Paint s = tp(x, x.c.font, false, dateRgb(x), dateAlpha(x), h * 0.1f * k, x.ar ? Paint.Align.LEFT : Paint.Align.RIGHT, 0);
            x.cv.drawText((x.ar ? "بعد " : "in ") + cd, x.ar ? pad : w - pad, h * 0.38f, s);
        } else {
            D o = date(x, "hijri".equals(x.c.cal)), g = date(x, false);
            Paint a = tp(x, x.c.font, false, dateRgb(x), dateAlpha(x), h * 0.095f * k, x.ar ? Paint.Align.RIGHT : Paint.Align.LEFT, 0);
            x.cv.drawText(nm(x, o.wdName + (x.ar ? "، " : ", ") + o.day + " " + o.monName), x.ar ? w - pad : pad, h * 0.16f, a);
            Paint b = tp(x, x.c.font, true, x.c.color, 255, h * 0.15f * k, x.ar ? Paint.Align.RIGHT : Paint.Align.LEFT, 0);
            x.cv.drawText(nm(x, g.day + " " + g.monName), x.ar ? w - pad : pad, h * 0.34f, b);
            Paint c = tp(x, x.c.font, false, dateRgb(x), dateAlpha(x), h * 0.095f * k, x.ar ? Paint.Align.LEFT : Paint.Align.RIGHT, 0);
            x.cv.drawText(name, x.ar ? pad : w - pad, h * 0.16f, c);
            Paint d = tp(x, x.c.font, true, x.c.color, 255, h * 0.15f * k, x.ar ? Paint.Align.LEFT : Paint.Align.RIGHT, 0);
            x.cv.drawText((x.ar ? "بعد " : "in ") + cd, x.ar ? pad : w - pad, h * 0.34f, d);
        }
        float colW = (w - 2 * pad) / 5f, y0 = h * 0.5f;
        for (int i = 0; i < 5; i++) {
            int pi = FIVE[i];
            float cx = x.ar ? w - pad - (i + 0.5f) * colW : pad + (i + 0.5f) * colW;
            boolean on = pi == x.d.next;
            x.cv.drawCircle(cx, y0, h * (on ? 0.024f : 0.017f), on ? fill(argb(x.c.color2, 255)) : fill(argb(x.c.color, 90)));
            Paint nme = tp(x, x.c.font, on, on ? x.c.color2 : x.c.color, on ? 255 : 185, Math.min(h * 0.082f * k, colW * 0.2f), Paint.Align.CENTER, 0);
            drawC(x, nme, pname(x, pi), cx, y0 + h * 0.11f, false);
            float ty = y0 + h * 0.24f, th = h * 0.115f;
            if (on) {
                RectF chip = new RectF(cx - colW * 0.46f, ty - th / 2f, cx + colW * 0.46f, ty + th / 2f);
                surface(x, chip, th / 2f, true);
            }
            Paint tm = tp(x, x.c.font, on, x.c.color, 255, Math.min(h * 0.082f * k, colW * 0.24f), Paint.Align.CENTER, 0);
            drawC(x, tm, plab(x, pi), cx, ty, false);
        }
        float by = h - Math.max(pad * 0.9f, h * 0.06f), bh = Math.max(2f, h * 0.022f);
        x.cv.drawRoundRect(new RectF(pad, by - bh / 2f, w - pad, by + bh / 2f), bh / 2f, bh / 2f, fill(argb(x.c.color, 55)));
        float q = x.d.pat[5] > x.d.pat[0] ? Math.max(0f, Math.min(1f, (x.d.now - x.d.pat[0]) / (float) (x.d.pat[5] - x.d.pat[0]))) : 0f;
        if (q > 0.01f) {
            float len = (w - 2 * pad) * q;
            RectF f = x.ar ? new RectF(w - pad - len, by - bh / 2f, w - pad, by + bh / 2f) : new RectF(pad, by - bh / 2f, pad + len, by + bh / 2f);
            x.cv.drawRoundRect(f, bh / 2f, bh / 2f, fill(argb(x.c.color2, 255)));
        }
    }

    static void prList(X x) {
        if (noPrayer(x)) return;
        float pad = Math.max(x.c.pad * x.u, x.w * 0.05f), w = x.w, h = x.h, k = k2(x);
        float cardH = h * 0.27f;
        RectF card = new RectF(pad, pad, w - pad, pad + cardH);
        surface(x, card, cardH * 0.28f, false);
        Paint a = tp(x, x.c.font, false, dateRgb(x), dateAlpha(x), cardH * 0.22f * k, x.ar ? Paint.Align.RIGHT : Paint.Align.LEFT, 0);
        float ix = x.ar ? card.right - cardH * 0.22f : card.left + cardH * 0.22f;
        x.cv.drawText(pname(x, x.d.next), ix, card.top + cardH * 0.36f, a);
        x.cv.drawText((x.ar ? "بعد " : "in ") + countdown(x), ix, card.top + cardH * 0.74f, a);
        Paint t = tp(x, x.c.font, true, x.c.color, 255, 40, x.ar ? Paint.Align.LEFT : Paint.Align.RIGHT, 0);
        String tm = plab(x, x.d.next);
        fit(t, tm, w * 0.4f, cardH * 0.5f * k, 200f);
        x.cv.drawText(tm, x.ar ? card.left + cardH * 0.22f : card.right - cardH * 0.22f, card.centerY() - (t.getFontMetrics().ascent + t.getFontMetrics().descent) / 2f, t);
        float top = card.bottom + pad * 0.6f, rh = (h - pad - top) / 6f;
        for (int i = 0; i < 6; i++) {
            float cy = top + rh * (i + 0.5f);
            boolean on = i == x.d.next;
            if (on) {
                RectF rowR = new RectF(pad, cy - rh * 0.46f, w - pad, cy + rh * 0.46f);
                surface(x, rowR, rh * 0.3f, true);
            }
            float fs = Math.min(rh * 0.44f, w * 0.06f) * k;
            float ex = x.ar ? w - pad - rh * 0.25f : pad + rh * 0.25f;
            x.cv.drawCircle(x.ar ? w - pad - rh * 0.4f : pad + rh * 0.4f, cy, rh * 0.11f, on ? fill(argb(x.c.color2, 255)) : fill(argb(x.c.color, 110)));
            Paint n = tp(x, x.c.font, on, x.c.color, on ? 255 : 200, fs, x.ar ? Paint.Align.RIGHT : Paint.Align.LEFT, 0);
            Paint.FontMetrics fm = n.getFontMetrics();
            x.cv.drawText(pname(x, i), x.ar ? ex - rh * 0.55f : ex + rh * 0.55f, cy - (fm.ascent + fm.descent) / 2f, n);
            Paint l = tp(x, x.c.font, on, x.c.color, on ? 255 : 200, fs, x.ar ? Paint.Align.LEFT : Paint.Align.RIGHT, 0);
            x.cv.drawText(plab(x, i), x.ar ? pad + rh * 0.3f : w - pad - rh * 0.3f, cy - (fm.ascent + fm.descent) / 2f, l);
        }
    }

    // ------------------------------------------------------------------ quotes
    static List<String> wrap(Paint p, String s, float maxW) {
        List<String> out = new ArrayList<>();
        String[] words = s.trim().split("\\s+");
        StringBuilder cur = new StringBuilder();
        for (String wd : words) {
            if (wd.isEmpty()) continue;
            String tryS = cur.length() == 0 ? wd : cur + " " + wd;
            if (cur.length() > 0 && p.measureText(tryS) > maxW) { out.add(cur.toString()); cur = new StringBuilder(wd); }
            else { cur = new StringBuilder(tryS); }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    static void para(X x, String s, RectF box, String font, boolean bold, int rgb, float maxSz, float minSz, float lineK) {
        Paint p = tp(x, font, bold, rgb, 255, maxSz, Paint.Align.CENTER, 0);
        float lo = minSz, hi = maxSz, best = minSz;
        for (int i = 0; i < 16; i++) {
            float mid = (lo + hi) / 2f;
            p.setTextSize(mid);
            List<String> ls = wrap(p, s, box.width());
            if (ls.size() * mid * lineK <= box.height()) { best = mid; lo = mid; } else hi = mid;
        }
        p.setTextSize(best);
        List<String> ls = wrap(p, s, box.width());
        int maxLines = Math.max(1, (int) (box.height() / (best * lineK)));
        if (ls.size() > maxLines) {
            ls = new ArrayList<>(ls.subList(0, maxLines));
            ls.set(maxLines - 1, ls.get(maxLines - 1) + "…");
        }
        float th = ls.size() * best * lineK, y = box.top + (box.height() - th) / 2f;
        boolean rtl = hasArabic(s);
        Paint.Align al = Paint.Align.CENTER; float ax = box.centerX();
        if ("s".equals(x.c.align)) { al = rtl ? Paint.Align.RIGHT : Paint.Align.LEFT; ax = rtl ? box.right : box.left; }
        else if ("e".equals(x.c.align)) { al = rtl ? Paint.Align.LEFT : Paint.Align.RIGHT; ax = rtl ? box.left : box.right; }
        p.setTextAlign(al);
        Paint.FontMetrics fm = p.getFontMetrics();
        for (int i = 0; i < ls.size(); i++) {
            float cy = y + best * lineK * (i + 0.5f);
            x.cv.drawText(ls.get(i), ax, cy - (fm.ascent + fm.descent) / 2f, p);
        }
    }

    static void quote(X x, int kind) {
        String body, src = "", ph = x.ar ? "اكتب ما تريد على شاشتك الرئيسية" : "Write anything on your home screen";
        switch (kind) {
            case 0: body = x.d.aya.isEmpty() ? "" : "﴿ " + x.d.aya + " ﴾"; src = x.d.ayaSrc; break;
            case 1: body = x.d.dhikr; src = x.d.dhikrSrc; break;
            case 2: body = x.d.hadith; src = x.d.hadithSrc; break;
            case 3: body = x.c.text; break;
            case 5: body = x.d.aya.isEmpty() ? "" : "﴿ " + x.d.aya + " ﴾"; src = x.d.qRef; break;
            default: body = x.c.text; src = x.c.author;
        }
        if (body == null || body.trim().isEmpty()) body = kind <= 2 ? (x.ar ? "افتح التطبيق لتحميل المحتوى" : "Open the app to load content") : (kind == 4 ? (x.ar ? "ضع اقتباس خاص هنا" : "Put your own quote here") : ph);
        float pad = Math.max(x.c.pad * x.u, x.w * 0.06f), w = x.w, h = x.h;
        boolean hasSrc = src != null && !src.trim().isEmpty() && (kind <= 2 || kind == 4 || kind == 5);
        if (kind == 4 && src != null && src.trim().isEmpty()) { src = x.ar ? "الكاتب" : "Author"; hasSrc = true; }
        float srcH = hasSrc ? h * 0.15f : 0;
        RectF box = new RectF(pad, pad * 0.8f, w - pad, h - pad * 0.8f - srcH);
        if (kind == 5 && h >= w * 0.45f) {
            float hdr = h * 0.14f;
            box.top += hdr;
            Paint tt = tp(x, x.c.font, true, x.c.color2, 255, Math.min(hdr * 0.72f, w * 0.075f) * k2(x), Paint.Align.CENTER, 0);
            drawC(x, tt, x.d.qKursi ? (x.ar ? "آية الكرسي" : "Ayat al-Kursi") : (x.ar ? "تابع القراءة" : "Continue reading"), w / 2f, pad * 0.8f + hdr / 2f, false);
        }
        String font = kind == 3 || kind == 4 ? x.c.font : ("plex".equals(x.c.font) ? "amiri" : x.c.font);
        if (kind == 4) {
            Paint q = tp(x, "serif", true, x.c.color, 45, h * 0.7f, Paint.Align.LEFT, 0);
            x.cv.drawText("\u201C", pad * 0.5f, h * 1.2f, q);
        }
        float lineK = hasArabic(body) ? 1.65f : 1.35f;
        para(x, body, box, font, x.c.bold, x.c.color, Math.min(h * 0.26f, w * 0.12f), Math.max(8f, h * 0.06f), lineK);
        if (hasSrc) {
            Paint p = tp(x, x.c.font, false, kind == 4 ? dateRgb(x) : x.c.color2, kind == 4 ? dateAlpha(x) : 255, Math.min(srcH * 0.62f, w * 0.06f) * k2(x), Paint.Align.CENTER, 0);
            drawC(x, p, kind == 4 ? "— " + src + " —" : src, w / 2f, h - pad * 0.8f - srcH / 2f, false);
        }
    }


    // ------------------------------------------------------------------ weather, tasbeeh, tilawa (the classic widgets, now any size)
    static void cloud(X x, float cx, float cy, float s, int argb) {
        Paint p = fill(argb);
        x.cv.drawCircle(cx - 0.18f * s, cy + 0.05f * s, 0.2f * s, p);
        x.cv.drawCircle(cx + 0.02f * s, cy - 0.08f * s, 0.26f * s, p);
        x.cv.drawCircle(cx + 0.22f * s, cy + 0.04f * s, 0.18f * s, p);
        x.cv.drawRoundRect(new RectF(cx - 0.38f * s, cy + 0.02f * s, cx + 0.4f * s, cy + 0.24f * s), 0.11f * s, 0.11f * s, p);
    }

    static void sun(X x, float cx, float cy, float s, int rgb) {
        x.cv.drawCircle(cx, cy, 0.2f * s, fill(argb(rgb, 255)));
        Paint r = stroke(argb(rgb, 255), Math.max(2f, 0.05f * s));
        r.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i;
            x.cv.drawLine(cx + (float) Math.cos(a) * 0.3f * s, cy + (float) Math.sin(a) * 0.3f * s, cx + (float) Math.cos(a) * 0.43f * s, cy + (float) Math.sin(a) * 0.43f * s, r);
        }
    }

    /** WMO code -> simple vector weather icon centred at (cx, cy) inside an s x s box. */
    static void wxIcon(X x, int code, float cx, float cy, float s) {
        int main = argb(x.c.color, 255), acc = x.c.color2;
        Paint line = stroke(argb(acc, 255), Math.max(2f, 0.05f * s));
        line.setStrokeCap(Paint.Cap.ROUND);
        if (code == 0) { sun(x, cx, cy, s, acc); return; }
        if (code == 1 || code == 2) { sun(x, cx + 0.14f * s, cy - 0.16f * s, s * 0.8f, acc); cloud(x, cx - 0.02f * s, cy + 0.08f * s, s * 0.9f, main); return; }
        if (code >= 45 && code <= 48) {
            for (int i = 0; i < 4; i++) x.cv.drawLine(cx - 0.34f * s + (i % 2) * 0.06f * s, cy - 0.18f * s + i * 0.12f * s, cx + 0.34f * s - (i % 2) * 0.06f * s, cy - 0.18f * s + i * 0.12f * s, stroke(argb(x.c.color, 200), Math.max(2f, 0.055f * s)));
            return;
        }
        cloud(x, cx, cy - 0.12f * s, s, main);
        if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) {
            for (int i = 0; i < 3; i++) x.cv.drawLine(cx - 0.2f * s + i * 0.2f * s, cy + 0.2f * s, cx - 0.26f * s + i * 0.2f * s, cy + 0.38f * s, line);
        } else if ((code >= 71 && code <= 77) || code == 85 || code == 86) {
            for (int i = 0; i < 3; i++) x.cv.drawCircle(cx - 0.2f * s + i * 0.2f * s, cy + 0.3f * s, 0.045f * s, fill(argb(acc, 255)));
        } else if (code >= 95) {
            Path b = new Path();
            b.moveTo(cx + 0.04f * s, cy + 0.14f * s); b.lineTo(cx - 0.1f * s, cy + 0.32f * s); b.lineTo(cx + 0.0f * s, cy + 0.32f * s);
            b.lineTo(cx - 0.06f * s, cy + 0.5f * s); b.lineTo(cx + 0.14f * s, cy + 0.26f * s); b.lineTo(cx + 0.04f * s, cy + 0.26f * s); b.close();
            x.cv.drawPath(b, fill(argb(acc, 255)));
        }
    }

    static void weather(X x) {
        float w = x.w, h = x.h, m = Math.min(w, h), pad = Math.max(x.c.pad * x.u, m * 0.07f), k = k2(x);
        String temp = x.d.wxHas ? nm(x, x.d.wxTemp + "°") : "--°";
        String label = x.d.wxHas ? x.d.wxLabel : (x.ar ? "افتح التطبيق لتحديد موقعك" : "Open the app to set your location");
        String city = x.d.wxCity.isEmpty() ? (x.ar ? "الطقس" : "Weather") : x.d.wxCity;
        int code = x.d.wxHas ? x.d.wxCode : -1;
        boolean wide = w / h > 1.55f;
        if (wide) {
            float ics = Math.min(h - 2 * pad, w * 0.4f);
            float icx = x.ar ? w - pad - ics / 2f : pad + ics / 2f, icy = h / 2f;
            wxIcon(x, code, icx, icy, ics);
            float tx0 = x.ar ? pad : pad + ics + pad * 0.6f, tx1 = x.ar ? w - pad - ics - pad * 0.6f : w - pad, tw = Math.max(10f, tx1 - tx0), tcx = (tx0 + tx1) / 2f;
            Paint pt = mt(x, 10, 255, true);
            float ts = fit(pt, temp, tw, (h - 2 * pad) * 0.5f, 400f);
            drawC(x, pt, temp, tcx, pad + (h - 2 * pad) * 0.3f, true);
            Paint pl = mt(x, 10, 230, false);
            fit(pl, label, tw, (h - 2 * pad) * 0.17f * k, 120f);
            drawC(x, pl, label, tcx, pad + (h - 2 * pad) * 0.62f, false);
            Paint pc = tp(x, x.c.font, true, x.c.color2, 255, 10, Paint.Align.CENTER, 0);
            fit(pc, city, tw, (h - 2 * pad) * 0.15f * k, 100f);
            drawC(x, pc, city, tcx, pad + (h - 2 * pad) * 0.86f, false);
        } else {
            float ics = Math.min(w - 2 * pad, (h - 2 * pad) * 0.42f);
            wxIcon(x, code, w / 2f, pad + (h - 2 * pad) * 0.2f, ics);
            Paint pt = mt(x, 10, 255, true);
            fit(pt, temp, w - 2 * pad, (h - 2 * pad) * 0.34f, 400f);
            drawC(x, pt, temp, w / 2f, pad + (h - 2 * pad) * 0.55f, true);
            Paint pl = mt(x, 10, 230, false);
            fit(pl, label, w - 2 * pad, (h - 2 * pad) * 0.12f * k, 100f);
            drawC(x, pl, label, w / 2f, pad + (h - 2 * pad) * 0.77f, false);
            Paint pc = tp(x, x.c.font, true, x.c.color2, 255, 10, Paint.Align.CENTER, 0);
            fit(pc, city, w - 2 * pad, (h - 2 * pad) * 0.11f * k, 100f);
            drawC(x, pc, city, w / 2f, pad + (h - 2 * pad) * 0.92f, false);
        }
    }

    static void tasbeeh(X x) {
        float w = x.w, h = x.h, m = Math.min(w, h), pad = Math.max(x.c.pad * x.u, m * 0.07f), k = k2(x);
        boolean wide = w / h > 1.7f;
        String cnt = nm(x, String.valueOf(x.d.tbCount));
        String name = x.d.tbName.isEmpty() ? (x.ar ? "التسبيح" : "Tasbeeh") : x.d.tbName;
        String sub = x.ar ? "من " + nm(x, String.valueOf(x.d.tbTarget)) + " · اليوم " + nm(x, String.valueOf(x.d.tbToday)) : x.d.tbTarget + " target · today " + x.d.tbToday;
        float frac = Math.max(0f, Math.min(1f, x.d.tbCount / (float) Math.max(1, x.d.tbTarget)));
        float rad, cx, cy;
        if (wide) { rad = (h - 2 * pad) / 2f; cx = x.ar ? w - pad - rad : pad + rad; cy = h / 2f; }
        else { rad = Math.min((w - 2 * pad) / 2f, (h - 2 * pad) * 0.34f); cx = w / 2f; cy = pad + (h - 2 * pad) * 0.5f; }
        float sw = Math.max(3f, rad * 0.14f);
        RectF ring = new RectF(cx - rad + sw / 2, cy - rad + sw / 2, cx + rad - sw / 2, cy + rad - sw / 2);
        x.cv.drawCircle(cx, cy, rad - sw / 2, fill(argb(x.c.color, 22)));
        Paint tr = stroke(argb(x.c.color, 45), sw);
        x.cv.drawArc(ring, 0, 360, false, tr);
        Paint ar = stroke(argb(x.c.color2, 255), sw);
        ar.setStrokeCap(Paint.Cap.ROUND);
        if (frac > 0) {
            Paint gl = stroke(argb(x.c.color2, 90), sw * 1.8f);
            gl.setMaskFilter(new BlurMaskFilter(Math.max(2f, sw), BlurMaskFilter.Blur.NORMAL));
            x.cv.drawArc(ring, -90, 360f * frac, false, gl);
            x.cv.drawArc(ring, -90, 360f * frac, false, ar);
        }
        Paint pc = mt(x, 10, 255, true);
        fit(pc, cnt, rad * 1.25f, rad * 0.95f, 400f);
        drawC(x, pc, cnt, cx, cy, true);
        if (wide) {
            float tx0 = x.ar ? pad : cx + rad + pad, tx1 = x.ar ? cx - rad - pad : w - pad, tw = Math.max(10f, tx1 - tx0), tcx = (tx0 + tx1) / 2f;
            Paint pn = tp(x, x.c.font, true, x.c.color2, 255, 10, Paint.Align.CENTER, 0);
            fit(pn, name, tw, (h - 2 * pad) * 0.26f * k, 100f);
            drawC(x, pn, name, tcx, h * 0.38f, false);
            Paint ps = mt(x, 10, softAlpha(), false);
            fit(ps, sub, tw, (h - 2 * pad) * 0.18f * k, 80f);
            drawC(x, ps, sub, tcx, h * 0.66f, false);
        } else {
            Paint pn = tp(x, x.c.font, true, x.c.color2, 255, 10, Paint.Align.CENTER, 0);
            fit(pn, name, w - 2 * pad, (cy - rad - pad * 0.5f) * 0.7f * k, 100f);
            drawC(x, pn, name, w / 2f, (pad + cy - rad) / 2f, false);
            Paint ps = mt(x, 10, softAlpha(), false);
            fit(ps, sub, w - 2 * pad, (h - (cy + rad) - pad * 0.5f) * 0.6f * k, 80f);
            drawC(x, ps, sub, w / 2f, (cy + rad + h - pad * 0.3f) / 2f, false);
        }
    }

    /** Equaliser share of the widget width (only the single-button layout still uses it; the four-button capsule has four equal slots, like the tap zones in widget_wx.xml). */
    static final float EQ_STRIP = 0.14f;

    /** Equaliser button: three vertical sliders with a knob each, in a small round (or square) button like the transport ones. */
    static void eqIcon(X x, float cx, float cy, float r, boolean flat, boolean sq) {
        if (!flat) {
            RectF b = new RectF(cx - r, cy - r, cx + r, cy + r);
            Paint f = fill(argb(x.c.color, 36)), ring = stroke(argb(x.c.color2, 90), Math.max(1.2f, x.u * 0.45f));
            if (sq) { float q = r * 0.42f; x.cv.drawRoundRect(b, q, q, f); x.cv.drawRoundRect(b, q, q, ring); }
            else { x.cv.drawCircle(cx, cy, r, f); x.cv.drawCircle(cx, cy, r, ring); }
        }
        float s = r * (flat ? 1.25f : 1f), lw = Math.max(1.4f, s * 0.11f), top = cy - s * 0.42f, bot = cy + s * 0.42f;
        float[] gx = {cx - s * 0.34f, cx, cx + s * 0.34f}, kn = {0.32f, 0.68f, 0.45f}; // knob heights (0 = top, 1 = bottom)
        Paint line = stroke(argb(x.c.color, 255), lw), knob = fill(argb(x.c.color, 255));
        line.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 3; i++) {
            x.cv.drawLine(gx[i], top, gx[i], bot, line);
            x.cv.drawCircle(gx[i], top + (bot - top) * kn[i], s * 0.12f, knob);
        }
    }

    /** Skip icons: bar + triangle. dir = -1 draws the "previous" shape (points left), +1 the "next" shape (points right). */
    static void skip(X x, float cx, float cy, float s, int dir, int argb) {
        Paint f = fill(argb);
        Path t = new Path();
        float d = dir;
        t.moveTo(cx + d * 0.32f * s, cy); t.lineTo(cx - d * 0.18f * s, cy - 0.3f * s); t.lineTo(cx - d * 0.18f * s, cy + 0.3f * s); t.close();
        x.cv.drawPath(t, f);
        x.cv.drawRoundRect(new RectF(cx + d * 0.32f * s - 0.05f * s, cy - 0.3f * s, cx + d * 0.32f * s + 0.05f * s, cy + 0.3f * s), 0.04f * s, 0.04f * s, f);
    }

    /**
     * Soft transport glyphs for the media widget: the same geometry as the recitation player's icons (24-unit grid, round joins and round caps),
     * so play / pause / skip look rounded and gentle instead of sharp. kind: 0 play, 1 pause, 2 skip (dir -1 previous, +1 next). sz = the 24-unit box in px, centred on (cx, cy).
     */
    static void softGlyph(X x, int kind, float cx, float cy, float sz, int dir, int argb) {
        float u = sz / 24f, ox = 0f;
        if (kind == 2) ox = -dir * 0.4f; // the skip shape is not symmetric inside its box: shift it so it is optically centred
        Paint f = fill(argb);
        if (kind == 1) {
            Paint sp = stroke(argb, 4.4f * u);
            x.cv.drawLine(cx + (8.6f - 12f) * u, cy + (7.4f - 12f) * u, cx + (8.6f - 12f) * u, cy + (16.6f - 12f) * u, sp);
            x.cv.drawLine(cx + (15.4f - 12f) * u, cy + (7.4f - 12f) * u, cx + (15.4f - 12f) * u, cy + (16.6f - 12f) * u, sp);
            return;
        }
        Path t = new Path();
        float sw;
        if (kind == 0) {
            sw = 3.2f;
            t.moveTo(cx + (9.3f - 12f) * u, cy + (6.9f - 12f) * u);
            t.lineTo(cx + (17.2f - 12f) * u, cy);
            t.lineTo(cx + (9.3f - 12f) * u, cy + (17.1f - 12f) * u);
        } else {
            sw = 2.6f;
            float a = dir < 0 ? 17.4f : 6.6f, b = dir < 0 ? 9.8f : 14.2f;
            t.moveTo(cx + (a - 12f + ox) * u, cy + (7.6f - 12f) * u);
            t.lineTo(cx + (b - 12f + ox) * u, cy);
            t.lineTo(cx + (a - 12f + ox) * u, cy + (16.4f - 12f) * u);
        }
        t.close();
        x.cv.drawPath(t, f);
        x.cv.drawPath(t, stroke(argb, sw * u));
        if (kind == 2) {
            float bx = cx + ((dir < 0 ? 6f : 18f) - 12f + ox) * u;
            x.cv.drawLine(bx, cy + (7.6f - 12f) * u, bx, cy + (16.4f - 12f) * u, stroke(argb, 3f * u));
        }
    }

    /** Remote for the recitation player. The bottom 60% is split in three tap zones (see WxWidget): previous | play / pause | next. */
    static void tilawa(X x) {
        float w = x.w, h = x.h, m = Math.min(w, h), pad = Math.max(x.c.pad * x.u, m * 0.07f), k = k2(x);
        String title = x.d.tlTitle.isEmpty() ? (x.ar ? "روضة التلاوة" : "Recitation") : x.d.tlTitle;
        String sub = x.d.tlSub.isEmpty() ? (x.ar ? "اختر قارئًا من التطبيق أولًا" : "Pick a reciter in the app first") : x.d.tlSub;
        float topH = h * 0.4f;
        Paint pt = tp(x, x.c.font, true, x.c.color, 255, 10, Paint.Align.CENTER, 0);
        fit(pt, title, w - 2 * pad, topH * 0.42f * k, 200f);
        drawC(x, pt, title, w / 2f, topH * 0.4f, false);
        Paint ps = tp(x, x.c.font, false, x.c.color, softAlpha(), 10, Paint.Align.CENTER, 0);
        fit(ps, sub, w - 2 * pad, topH * 0.26f * k, 120f);
        drawC(x, ps, sub, w / 2f, topH * 0.8f, false);
        float cy = h * 0.7f, bs = Math.min(h * 0.56f, w * 0.3f) * 0.5f * 2f * 0.62f;
        float side = bs * 0.78f;
        skip(x, w / 6f, cy, side, -1, argb(x.c.color, 235));
        skip(x, w * 5f / 6f, cy, side, 1, argb(x.c.color, 235));
        float r = bs * 0.5f;
        x.cv.drawCircle(w / 2f, cy, r, fill(argb(x.c.color2, 255)));
        Paint ic = fill(onAccent(x.c.color2));
        if (x.d.tlPlaying) {
            x.cv.drawRoundRect(new RectF(w / 2f - r * 0.34f, cy - r * 0.38f, w / 2f - r * 0.1f, cy + r * 0.38f), r * 0.06f, r * 0.06f, ic);
            x.cv.drawRoundRect(new RectF(w / 2f + r * 0.1f, cy - r * 0.38f, w / 2f + r * 0.34f, cy + r * 0.38f), r * 0.06f, r * 0.06f, ic);
        } else {
            Path t = new Path();
            t.moveTo(w / 2f - r * 0.2f, cy - r * 0.42f); t.lineTo(w / 2f + r * 0.44f, cy); t.lineTo(w / 2f - r * 0.2f, cy + r * 0.42f); t.close();
            x.cv.drawPath(t, ic);
        }
    }


    // ------------------------------------------------------------------ the original (classic) widgets: same look, any size, every gallery option
    static float cpad(X x) { return Math.max(x.c.pad * x.u, Math.min(x.w, x.h) * 0.07f); }

    /** Small header icons: 0 mosque, 1 calendar, 2 pin, 3 spark, 4 book, 5 beads, 6 headphones. Centred at (cx, cy) inside an s x s box. */
    static void icon(X x, int kind, float cx, float cy, float s, int argb) {
        Paint f = fill(argb), l = stroke(argb, Math.max(1.5f, s * 0.11f));
        Path p = new Path();
        switch (kind) {
            case 0:
                p.moveTo(cx - s * 0.3f, cy - s * 0.02f); p.quadTo(cx - s * 0.3f, cy - s * 0.5f, cx, cy - s * 0.5f);
                p.quadTo(cx + s * 0.3f, cy - s * 0.5f, cx + s * 0.3f, cy - s * 0.02f); p.close();
                x.cv.drawPath(p, f);
                x.cv.drawRoundRect(new RectF(cx - s * 0.42f, cy + s * 0.04f, cx + s * 0.42f, cy + s * 0.46f), s * 0.05f, s * 0.05f, f);
                break;
            case 1:
                x.cv.drawRoundRect(new RectF(cx - s * 0.4f, cy - s * 0.32f, cx + s * 0.4f, cy + s * 0.44f), s * 0.1f, s * 0.1f, l);
                x.cv.drawLine(cx - s * 0.4f, cy - s * 0.06f, cx + s * 0.4f, cy - s * 0.06f, l);
                x.cv.drawLine(cx - s * 0.18f, cy - s * 0.46f, cx - s * 0.18f, cy - s * 0.2f, l);
                x.cv.drawLine(cx + s * 0.18f, cy - s * 0.46f, cx + s * 0.18f, cy - s * 0.2f, l);
                break;
            case 2:
                x.cv.drawCircle(cx, cy - s * 0.12f, s * 0.3f, f);
                p.moveTo(cx - s * 0.22f, cy + s * 0.06f); p.lineTo(cx, cy + s * 0.5f); p.lineTo(cx + s * 0.22f, cy + s * 0.06f); p.close();
                x.cv.drawPath(p, f);
                break;
            case 3:
                p.moveTo(cx, cy - s * 0.5f); p.lineTo(cx + s * 0.12f, cy - s * 0.12f); p.lineTo(cx + s * 0.5f, cy); p.lineTo(cx + s * 0.12f, cy + s * 0.12f);
                p.lineTo(cx, cy + s * 0.5f); p.lineTo(cx - s * 0.12f, cy + s * 0.12f); p.lineTo(cx - s * 0.5f, cy); p.lineTo(cx - s * 0.12f, cy - s * 0.12f); p.close();
                x.cv.drawPath(p, f);
                break;
            case 4:
                x.cv.drawRoundRect(new RectF(cx - s * 0.46f, cy - s * 0.3f, cx - s * 0.03f, cy + s * 0.36f), s * 0.07f, s * 0.07f, f);
                x.cv.drawRoundRect(new RectF(cx + s * 0.03f, cy - s * 0.3f, cx + s * 0.46f, cy + s * 0.36f), s * 0.07f, s * 0.07f, f);
                break;
            case 5:
                for (int i = 0; i < 7; i++) {
                    double a = Math.PI * 2 / 7 * i;
                    x.cv.drawCircle(cx + (float) Math.cos(a) * s * 0.34f, cy + (float) Math.sin(a) * s * 0.34f, s * 0.1f, f);
                }
                break;
            default:
                x.cv.drawArc(new RectF(cx - s * 0.4f, cy - s * 0.42f, cx + s * 0.4f, cy + s * 0.38f), 180, 180, false, l);
                x.cv.drawRoundRect(new RectF(cx - s * 0.5f, cy - s * 0.02f, cx - s * 0.28f, cy + s * 0.42f), s * 0.07f, s * 0.07f, f);
                x.cv.drawRoundRect(new RectF(cx + s * 0.28f, cy - s * 0.02f, cx + s * 0.5f, cy + s * 0.42f), s * 0.07f, s * 0.07f, f);
        }
    }

    /** Rounded badge with the icon + small label at the start side (right in Arabic). Shrinks the text to fit maxW. */
    static void head(X x, int kind, String text, float y, float size, float maxW, boolean accent) {
        float pad = cpad(x);
        Paint p = tp(x, x.c.font, accent, accent ? x.c.color2 : x.c.color, accent ? 255 : 200, size, x.ar ? Paint.Align.RIGHT : Paint.Align.LEFT, 0);
        float bd = size * 1.8f, gap = size * 0.55f;
        fit(p, text, Math.max(10f, maxW - bd - gap), size, size);
        float bx = x.ar ? x.w - pad - bd / 2f : pad + bd / 2f, tx = x.ar ? x.w - pad - bd - gap : pad + bd + gap;
        RectF b = new RectF(bx - bd / 2f, y - bd / 2f, bx + bd / 2f, y + bd / 2f);
        surface(x, b, bd * 0.34f, true);
        icon(x, kind, bx, y, bd * 0.62f, argb(x.c.color2, 255));
        Paint.FontMetrics fm = p.getFontMetrics();
        x.cv.drawText(text, tx, y - (fm.ascent + fm.descent) / 2f, p);
    }

    static void chip(X x, String t, float cx, float cy, float size) {
        Paint p = tp(x, x.c.font, true, x.c.color, 255, size, Paint.Align.CENTER, 0);
        float tw = p.measureText(t), hh = size * 1.6f, hp = size * 0.8f;
        RectF r = new RectF(cx - tw / 2f - hp, cy - hh / 2f, cx + tw / 2f + hp, cy + hh / 2f);
        surface(x, r, hh / 2f, true);
        drawC(x, p, t, cx, cy, true);
    }

    /** Thin accent rule that fades out at both ends, used under the header of the card widgets. */
    static void rule(X x, float y, float x0, float x1) {
        Paint p = stroke(0xFFFFFFFF, Math.max(1f, x.u * 0.35f));
        p.setShader(new LinearGradient(x0, y, x1, y, new int[]{argb(x.c.color2, 0), argb(x.c.color2, 150), argb(x.c.color2, 0)}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        x.cv.drawLine(x0, y, x1, y, p);
    }

    static void prClassic(X x) {
        if (noPrayer(x)) return;
        float w = x.w, h = x.h, pad = cpad(x), k = k2(x);
        boolean wide = w / h > 1.5f;
        String name = pname(x, x.d.next), tm = plab(x, x.d.next), cd = countdown(x);
        String lab = x.ar ? "الصلاة القادمة" : "Next prayer";
        if (wide && !x.d.wxCity.isEmpty()) lab += " · " + x.d.wxCity;
        if (wide) {
            float hs = Math.min(h * 0.08f * k, w * 0.04f * k);
            head(x, 0, lab, h * 0.15f, hs, w * 0.5f, false);
            Paint pn = tp(x, x.c.font, true, x.c.color, 255, 10, x.ar ? Paint.Align.RIGHT : Paint.Align.LEFT, 0);
            fit(pn, name, w * 0.3f, h * 0.2f * k, 300f);
            float nb = h * 0.4f - (pn.getFontMetrics().ascent + pn.getFontMetrics().descent) / 2f;
            x.cv.drawText(name, x.ar ? w - pad : pad, nb, pn);
            float nw = pn.measureText(name);
            Paint pt = tp(x, x.c.font, true, x.c.color2, 255, pn.getTextSize() * 0.6f, x.ar ? Paint.Align.RIGHT : Paint.Align.LEFT, 0);
            x.cv.drawText(tm, x.ar ? w - pad - nw - pn.getTextSize() * 0.3f : pad + nw + pn.getTextSize() * 0.3f, nb, pt);
            chip(x, cd, w * 0.5f, h * 0.3f, Math.min(h * 0.075f * k, w * 0.04f));
            float cxw = x.ar ? pad + w * 0.1f : w - pad - w * 0.1f;
            if (x.d.wxHas) {
                wxIcon(x, x.d.wxCode, cxw, h * 0.17f, h * 0.2f);
                Paint pw = mt(x, 10, 255, true);
                fit(pw, nm(x, x.d.wxTemp + "°"), w * 0.18f, h * 0.15f * k, 200f);
                drawC(x, pw, nm(x, x.d.wxTemp + "°"), cxw, h * 0.36f, true);
                Paint pl = mt(x, 10, softAlpha(), false);
                fit(pl, x.d.wxLabel, w * 0.2f, h * 0.07f * k, 80f);
                drawC(x, pl, x.d.wxLabel, cxw, h * 0.49f, false);
            }
            float colW = (w - 2 * pad) / 4f, gap = Math.max(2f, colW * 0.06f);
            float top = h * 0.6f, bot = h - pad * 0.8f, ch = bot - top;
            for (int i = 0; i < 4; i++) {
                int pi = (x.d.next + 1 + i) % 6;
                float cx = x.ar ? w - pad - (i + 0.5f) * colW : pad + (i + 0.5f) * colW;
                RectF cell = new RectF(cx - colW / 2f + gap, top, cx + colW / 2f - gap, bot);
                surface(x, cell, ch * 0.28f, false);
                Paint a = tp(x, x.c.font, false, x.c.color, 190, Math.min(ch * 0.27f * k, colW * 0.19f), Paint.Align.CENTER, 0);
                drawC(x, a, pname(x, pi), cx, top + ch * 0.3f, false);
                Paint b = tp(x, x.c.font, true, x.c.color2, 255, Math.min(ch * 0.31f * k, colW * 0.2f), Paint.Align.CENTER, 0);
                drawC(x, b, plab(x, pi), cx, top + ch * 0.7f, false);
            }
        } else {
            head(x, 0, lab, h * 0.14f, Math.min(h * 0.075f, w * 0.06f) * k, w - 2 * pad, false);
            Paint pn = tp(x, x.c.font, true, x.c.color, 255, 10, Paint.Align.CENTER, 0);
            fit(pn, name, w - 2 * pad, h * 0.24f * k, 300f);
            drawC(x, pn, name, w / 2f, h * 0.4f, false);
            Paint pt = tp(x, x.c.font, true, x.c.color2, 255, 10, Paint.Align.CENTER, 0);
            fit(pt, tm, w - 2 * pad, h * 0.13f * k, 200f);
            drawC(x, pt, tm, w / 2f, h * 0.6f, false);
            chip(x, cd, w / 2f, h * 0.8f, Math.min(h * 0.075f * k, w * 0.07f));
        }
    }

    static void dtClassic(X x) {
        float w = x.w, h = x.h, pad = cpad(x), k = k2(x);
        D o = date(x, false), hj = date(x, true);
        head(x, 1, x.ar ? "التاريخ" : "Date", h * 0.14f, Math.min(h * 0.08f, w * 0.062f) * k, w - 2 * pad, false);
        Paint a = tp(x, x.c.font, true, x.c.color, 255, 10, Paint.Align.CENTER, 0);
        fit(a, o.wdName, w - 2 * pad, h * 0.2f * k, 300f);
        drawC(x, a, o.wdName, w / 2f, h * 0.41f, false);
        String g = nm(x, o.day + " " + o.monName);
        Paint b = tp(x, x.c.font, true, x.c.color2, 255, 10, Paint.Align.CENTER, 0);
        fit(b, g, w - 2 * pad, h * 0.14f * k, 200f);
        drawC(x, b, g, w / 2f, h * 0.6f, false);
        chip(x, nm(x, hj.day + " " + hj.monName + " " + hj.year + (x.ar ? " هـ" : " AH")), w / 2f, h * 0.81f, Math.min(h * 0.065f * k, w * 0.05f));
    }

    static void wxClassic(X x) {
        float w = x.w, h = x.h, pad = cpad(x), k = k2(x);
        String temp = x.d.wxHas ? nm(x, x.d.wxTemp + "°") : "--°";
        String label = x.d.wxHas ? x.d.wxLabel : (x.ar ? "افتح التطبيق لتحديد موقعك" : "Open the app to set your location");
        String city = x.d.wxCity.isEmpty() ? (x.ar ? "الطقس" : "Weather") : x.d.wxCity;
        head(x, 2, city, h * 0.14f, Math.min(h * 0.085f, w * 0.068f) * k, w - 2 * pad, true);
        float is = Math.min(h * 0.3f, w * 0.3f);
        Paint pt = mt(x, 10, 255, true);
        fit(pt, temp, w * 0.5f - pad, h * 0.3f, 300f);
        float tw = pt.measureText(temp), tot = tw + is * 1.1f, sx = (w - tot) / 2f;
        Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        halo.setShader(new RadialGradient(sx + is * 0.45f, h * 0.5f, is * 1.25f, argb(x.c.color2, 80), argb(x.c.color2, 0), Shader.TileMode.CLAMP));
        x.cv.drawCircle(sx + is * 0.45f, h * 0.5f, is * 1.25f, halo);
        wxIcon(x, x.d.wxHas ? x.d.wxCode : -1, sx + is * 0.45f, h * 0.5f, is);
        drawC(x, pt, temp, sx + is * 1.1f + tw / 2f, h * 0.5f, true);
        Paint pl = mt(x, 10, 225, false);
        fit(pl, label, w - 2 * pad, h * 0.12f * k, 120f);
        drawC(x, pl, label, w / 2f, h * 0.78f, false);
    }

    static void adClassic(X x) {
        float w = x.w, h = x.h, pad = cpad(x), k = k2(x), ip = pad * 1.35f;
        head(x, 3, x.ar ? "ذكر الساعة" : "Dhikr of the hour", h * 0.13f, Math.min(h * 0.08f, w * 0.06f) * k, w - 2 * pad, false);
        rule(x, h * 0.245f, ip, w - ip);
        String body = x.d.dhikr == null || x.d.dhikr.trim().isEmpty() ? (x.ar ? "افتح التطبيق لتحميل المحتوى" : "Open the app to load content") : x.d.dhikr;
        RectF box = new RectF(ip, h * 0.29f, w - ip, h * 0.75f);
        String font = "plex".equals(x.c.font) ? "amiri" : x.c.font;
        para(x, body, box, font, x.c.bold, x.c.color, Math.min(h * 0.19f, w * 0.095f), Math.max(8f, h * 0.05f), hasArabic(body) ? 1.6f : 1.35f);
        float by = h * 0.88f, ch = Math.min(h * 0.075f * k, w * 0.055f);
        chip(x, x.ar ? "التالي ‹" : "Next ›", x.ar ? pad + w * 0.15f : w - pad - w * 0.15f, by, ch);
        if (x.d.dhikrSrc != null && !x.d.dhikrSrc.isEmpty()) {
            Paint ps = tp(x, x.c.font, false, x.c.color2, 215, ch, x.ar ? Paint.Align.RIGHT : Paint.Align.LEFT, 0);
            fit(ps, x.d.dhikrSrc, w * 0.5f, ch, ch);
            Paint.FontMetrics fm = ps.getFontMetrics();
            x.cv.drawText(x.d.dhikrSrc, x.ar ? w - ip : ip, by - (fm.ascent + fm.descent) / 2f, ps);
        }
    }

    static void tbClassic(X x) {
        float w = x.w, h = x.h, pad = cpad(x), k = k2(x);
        String name = x.d.tbName.isEmpty() ? (x.ar ? "التسبيح" : "Tasbeeh") : x.d.tbName;
        head(x, 5, name, h * 0.13f, Math.min(h * 0.08f, w * 0.062f) * k, w - 2 * pad, false);
        float frac = Math.max(0f, Math.min(1f, x.d.tbCount / (float) Math.max(1, x.d.tbTarget)));
        float cx = w / 2f, cy = h * 0.55f, rad = Math.min((w - 2 * pad) / 2f, h * 0.28f), sw = Math.max(3f, rad * 0.15f);
        RectF ring = new RectF(cx - rad + sw / 2, cy - rad + sw / 2, cx + rad - sw / 2, cy + rad - sw / 2);
        x.cv.drawCircle(cx, cy, rad - sw / 2, fill(argb(x.c.color, 18)));
        x.cv.drawArc(ring, 0, 360, false, stroke(argb(x.c.color, 40), sw));
        if (frac > 0) {
            Paint gl = stroke(argb(x.c.color2, 100), sw * 1.8f);
            gl.setMaskFilter(new BlurMaskFilter(Math.max(2f, sw), BlurMaskFilter.Blur.NORMAL));
            x.cv.drawArc(ring, -90, 360f * frac, false, gl);
            x.cv.drawArc(ring, -90, 360f * frac, false, stroke(argb(x.c.color2, 255), sw));
        }
        String cnt = nm(x, String.valueOf(x.d.tbCount));
        Paint pc = mt(x, 10, 255, true);
        fit(pc, cnt, rad * 1.15f, rad * 0.8f, 400f);
        drawC(x, pc, cnt, cx, cy - rad * 0.1f, true);
        String of = (x.ar ? "من " : "of ") + nm(x, String.valueOf(x.d.tbTarget));
        Paint po = mt(x, 10, softAlpha(), false);
        fit(po, of, rad * 1.0f, rad * 0.26f * k, 60f);
        drawC(x, po, of, cx, cy + rad * 0.5f, false);
        String td = (x.ar ? "اليوم: " : "Today: ") + nm(x, String.valueOf(x.d.tbToday));
        chip(x, td, w / 2f, h * 0.9f, Math.min(h * 0.062f * k, w * 0.05f));
    }

    static void qrClassic(X x) {
        float w = x.w, h = x.h, pad = cpad(x), k = k2(x), ip = pad * 1.35f;
        head(x, 4, x.d.qKursi ? (x.ar ? "آية الكرسي" : "Ayat al-Kursi") : (x.ar ? "تابع القراءة" : "Continue reading"), h * 0.13f, Math.min(h * 0.085f, w * 0.065f) * k, w - 2 * pad, true);
        rule(x, h * 0.245f, ip, w - ip);
        String body = x.d.aya == null || x.d.aya.trim().isEmpty() ? (x.ar ? "افتح التطبيق لتحميل المحتوى" : "Open the app to load content") : x.d.aya;
        RectF box = new RectF(ip, h * 0.29f, w - ip, h * 0.8f);
        String font = "plex".equals(x.c.font) ? "amiri" : x.c.font;
        para(x, body, box, font, x.c.bold, x.c.color, Math.min(h * 0.19f, w * 0.095f), Math.max(8f, h * 0.05f), hasArabic(body) ? 1.7f : 1.35f);
        if (x.d.qRef != null && !x.d.qRef.isEmpty()) {
            Paint ps = tp(x, x.c.font, true, x.c.color2, 215, 10, x.ar ? Paint.Align.RIGHT : Paint.Align.LEFT, 0);
            fit(ps, x.d.qRef, w - 2 * ip, h * 0.075f * k, 80f);
            Paint.FontMetrics fm = ps.getFontMetrics();
            x.cv.drawText(x.d.qRef, x.ar ? w - ip : ip, h * 0.9f - (fm.ascent + fm.descent) / 2f, ps);
        }
    }

    static void tlClassic(X x) {
        float w = x.w, h = x.h, pad = cpad(x), k = k2(x);
        String title = x.d.tlTitle.isEmpty() ? (x.ar ? "روضة التلاوة" : "Recitation") : x.d.tlTitle;
        String sub = x.d.tlSub.isEmpty() ? (x.ar ? "اختر قارئًا من التطبيق أولًا" : "Pick a reciter in the app first") : x.d.tlSub;
        head(x, 6, x.ar ? "روضة التلاوة" : "Recitation", h * 0.11f, Math.min(h * 0.07f, w * 0.055f) * k, w - 2 * pad, false);
        Paint pt = tp(x, x.c.font, true, x.c.color, 255, 10, Paint.Align.CENTER, 0);
        fit(pt, title, w - 2 * pad, h * 0.17f * k, 200f);
        drawC(x, pt, title, w / 2f, h * 0.32f, false);
        Paint ps = tp(x, x.c.font, false, x.c.color2, 230, 10, Paint.Align.CENTER, 0);
        fit(ps, sub, w - 2 * pad, h * 0.085f * k, 120f);
        drawC(x, ps, sub, w / 2f, h * 0.47f, false);
        float cy = h * 0.75f, bs = Math.min(h * 0.4f, w * 0.26f);
        float r = bs * 0.5f;
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            float bx = w / 2f + sgn * w * 0.3f;
            x.cv.drawCircle(bx, cy, r * 0.8f, fill(argb(x.c.color, 22)));
            x.cv.drawCircle(bx, cy, r * 0.8f, stroke(argb(x.c.color, 40), Math.max(1f, h * 0.005f)));
            skip(x, bx, cy, bs * 0.4f, sgn, argb(x.c.color, 240));
        }
        Paint halo = fill(argb(x.c.color2, 110));
        halo.setMaskFilter(new BlurMaskFilter(Math.max(3f, r * 0.55f), BlurMaskFilter.Blur.NORMAL));
        x.cv.drawCircle(w / 2f, cy + r * 0.08f, r * 1.02f, halo);
        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        bp.setShader(new LinearGradient(0, cy - r, 0, cy + r, argb(shade(x.c.color2, 0.2f), 255), argb(shade(x.c.color2, -0.12f), 255), Shader.TileMode.CLAMP));
        x.cv.drawCircle(w / 2f, cy, r, bp);
        x.cv.drawCircle(w / 2f, cy, r, stroke(argb(0xFFFFFF, 90), Math.max(1f, h * 0.007f)));
        Paint ic = fill(argb(onAccent(x.c.color2), 255));
        if (x.d.tlPlaying) {
            x.cv.drawRoundRect(new RectF(w / 2f - r * 0.34f, cy - r * 0.38f, w / 2f - r * 0.1f, cy + r * 0.38f), r * 0.06f, r * 0.06f, ic);
            x.cv.drawRoundRect(new RectF(w / 2f + r * 0.1f, cy - r * 0.38f, w / 2f + r * 0.34f, cy + r * 0.38f), r * 0.06f, r * 0.06f, ic);
        } else {
            Path t = new Path();
            t.moveTo(w / 2f - r * 0.2f, cy - r * 0.42f); t.lineTo(w / 2f + r * 0.44f, cy); t.lineTo(w / 2f - r * 0.2f, cy + r * 0.42f); t.close();
            x.cv.drawPath(t, ic);
        }
    }

    // ------------------------------------------------------------------ "وسائط غلاف": cover, glass effect and transport controls
    /** Cover used when the player gives none (and for the preview): a soft four-colour gradient; the seed picks the palette. */
    static Bitmap defaultArt(int seed) {
        int s = 256;
        int[][] pal = {
            {0xFF0E5A45, 0xFF2FA37A, 0xFFE2B85A, 0xFF123B4A},
            {0xFF24506E, 0xFF5A47A0, 0xFF3FA796, 0xFF1E3A5F},
            {0xFF7A2E3B, 0xFFD9694F, 0xFFE0A94E, 0xFF4A3A7A},
            {0xFF1F6B5C, 0xFF3E9FA0, 0xFF86C27A, 0xFF22405E},
            {0xFF3A3F8F, 0xFF8E5AD0, 0xFFE07FA8, 0xFF2B7FA8}};
        int[] p = pal[Math.abs(seed % pal.length)];
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint a = new Paint(Paint.ANTI_ALIAS_FLAG);
        a.setShader(new LinearGradient(0, 0, s * 0.6f, s, p[0], p[3], Shader.TileMode.CLAMP));
        c.drawRect(0, 0, s, s, a);
        Paint r1 = new Paint(Paint.ANTI_ALIAS_FLAG);
        r1.setShader(new RadialGradient(s * 0.2f, s * 0.28f, s * 0.75f, argb(p[1], 240), argb(p[1], 0), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, s, s, r1);
        Paint r2 = new Paint(Paint.ANTI_ALIAS_FLAG);
        r2.setShader(new RadialGradient(s * 0.88f, s * 0.1f, s * 0.62f, argb(p[2], 240), argb(p[2], 0), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, s, s, r2);
        return b;
    }

    private static Bitmap mediaArt(X x) { return x.d.mArt != null ? x.d.mArt : defaultArt(x.d.mSample ? 0 : x.d.mTitle.hashCode()); }

    /** Draws bm so that it fills dst completely (centre crop). */
    static void drawCrop(Canvas cv, Bitmap bm, RectF dst, Paint p) {
        float sw = bm.getWidth(), sh = bm.getHeight(), k = Math.max(dst.width() / sw, dst.height() / sh);
        float cw = dst.width() / k, ch = dst.height() / k;
        Rect src = new Rect(Math.round((sw - cw) / 2f), Math.round((sh - ch) / 2f), Math.round((sw + cw) / 2f), Math.round((sh + ch) / 2f));
        cv.drawBitmap(bm, src, dst, p);
    }

    /** Background of the media widget: the cover (sharp or blurred) or a plain colour, the fade-out into the background colour, and the glass effect. */
    static void mediaBack(X x, RectF all, float r) {
        if (!x.c.bgOn) return;
        Canvas cv = x.cv;
        float w = x.w, h = x.h, ka = x.c.bgAlpha / 100f;
        int a = Math.round(x.c.bgAlpha * 2.55f);
        cv.save();
        Path clip = new Path();
        clip.addRoundRect(all, r, r, Path.Direction.CW);
        cv.clipPath(clip);
        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        bp.setAlpha(a);
        String mode = x.c.mFill;
        if ("color".equals(mode)) {
            cv.drawRect(all, fill(argb(x.c.bgColor, a)));
        } else {
            Bitmap art = mediaArt(x);
            if ("blur".equals(mode)) {
                int bw = 20, bh = Math.max(8, Math.round(bw * (float) art.getHeight() / art.getWidth()));
                Bitmap sm = Bitmap.createScaledBitmap(art, bw, bh, true);
                drawCrop(cv, sm, all, bp);
                if (sm != art) sm.recycle();
                cv.drawRect(all, fill(argb(0x000000, Math.round(70 * ka))));
            } else drawCrop(cv, art, all, bp);
            Paint g = new Paint(Paint.ANTI_ALIAS_FLAG);
            if (x.c.mFade) g.setShader(new LinearGradient(0, h * 0.34f, 0, h, argb(x.c.bgColor, 0), argb(x.c.bgColor, Math.round(250 * ka)), Shader.TileMode.CLAMP));
            else g.setShader(new LinearGradient(0, h * 0.36f, 0, h, argb(0x000000, 0), argb(0x000000, Math.round(185 * ka)), Shader.TileMode.CLAMP));
            cv.drawRect(all, g);
        }
        if (x.c.mGlass > 0) glass(x, all, r, x.c.mGlass, false); // no curved highlight line across the cover
        cv.restore();
    }

    /** Crystal (glass) effect: a light sheen from the top, the curved highlight, a thin bright edge (and a frosted wash when strong). */
    static void glass(X x, RectF all, float r) { glass(x, all, r, x.c.mGlass); }

    static void glass(X x, RectF all, float r, int lvl) { glass(x, all, r, lvl, false); }

    static void glass(X x, RectF all, float r, int lvl, boolean arcLine) {
        Canvas cv = x.cv;
        float w = x.w, h = x.h, g = lvl >= 2 ? 1f : 0.62f;
        Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG);
        sh.setShader(new LinearGradient(0, 0, 0, h * 0.6f, argb(0xFFFFFF, Math.round(70 * g)), argb(0xFFFFFF, 0), Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, w, h * 0.6f, sh);
        if (lvl >= 2) cv.drawRect(all, fill(argb(0xFFFFFF, 20)));
        if (arcLine) {
            Path arc = new Path();
            arc.moveTo(-w * 0.06f, h * 0.15f);
            arc.quadTo(w * 0.5f, h * 0.43f, w * 1.06f, h * 0.15f);
            float aw = Math.max(2f, h * 0.03f);
            Paint soft = stroke(argb(0xFFFFFF, Math.round(80 * g)), aw * 1.8f);
            soft.setMaskFilter(new BlurMaskFilter(Math.max(2f, aw * 1.2f), BlurMaskFilter.Blur.NORMAL));
            cv.drawPath(arc, soft);
            cv.drawPath(arc, stroke(argb(0xFFFFFF, Math.round(120 * g)), Math.max(1f, aw * 0.28f)));
        }
        float ew = Math.max(1.4f, x.u * 0.7f);
        Paint edge = stroke(0xFFFFFFFF, ew);
        edge.setShader(new LinearGradient(0, 0, w, h, argb(0xFFFFFF, Math.round(170 * g)), argb(0xFFFFFF, Math.round(25 * g)), Shader.TileMode.CLAMP));
        float rr = Math.max(0f, r - ew / 2);
        cv.drawRoundRect(new RectF(ew / 2, ew / 2, w - ew / 2, h - ew / 2), rr, rr, edge);
    }

    /** Transparent glass for any widget: a faint diagonal light wash, a darker lower edge (depth), then the shared sheen / arc / bright rim.
     *  Painted inside the rounded clip and BELOW the content; the tint itself is the normal background fill (bgAlpha). */
    static void glassBase(X x, RectF all, float r) {
        Canvas cv = x.cv;
        float w = x.w, h = x.h, g = x.c.glass >= 2 ? 1f : 0.7f;
        Paint wash = new Paint(Paint.ANTI_ALIAS_FLAG);
        wash.setShader(new LinearGradient(0, 0, w, h, argb(0xFFFFFF, Math.round(38 * g)), argb(0xFFFFFF, Math.round(6 * g)), Shader.TileMode.CLAMP));
        cv.drawRect(all, wash);
        Paint depth = new Paint(Paint.ANTI_ALIAS_FLAG);
        depth.setShader(new LinearGradient(0, h * 0.55f, 0, h, argb(0x000000, 0), argb(0x000000, Math.round(46 * g)), Shader.TileMode.CLAMP));
        cv.drawRect(all, depth);
        glass(x, all, r, x.c.glass);
    }

    /** "نقاط السنة": one dot per day of the current year (passed days solid, today in the accent colour, the rest faint), the year on one side and the % passed on the other. */
    static void yearDots(X x) {
        float w = x.w, h = x.h, m = Math.min(w, h), pad = Math.max(x.c.pad * x.u, m * 0.075f), k = k2(x);
        int total = x.t.toLocalDate().lengthOfYear(), doy = x.t.getDayOfYear();
        int pct = Math.max(0, Math.min(100, (int) Math.floor(doy * 100f / total)));
        float hh = Math.min(h * 0.24f, (h - 2 * pad) * 0.30f);
        String yr = nm(x, String.valueOf(x.t.getYear())), pc = nm(x, pct + "%");
        Paint py = tp(x, x.c.font, true, x.c.color, softAlpha(), 10, x.ar ? Paint.Align.RIGHT : Paint.Align.LEFT, 0);
        fit(py, yr, (w - 2 * pad) * 0.45f, hh * 0.78f * k, 120f);
        drawA(x, py, yr, x.ar ? w - pad : pad, pad + hh / 2f);
        Paint pp = tp(x, x.c.font, true, x.c.color, 255, 10, x.ar ? Paint.Align.LEFT : Paint.Align.RIGHT, 0);
        fit(pp, pc, (w - 2 * pad) * 0.4f, hh * 0.78f * k, 120f);
        drawA(x, pp, pc, x.ar ? pad : w - pad, pad + hh / 2f);
        float gx = pad, gy = pad + hh + pad * 0.35f, gw = w - 2 * pad, gh = h - gy - pad;
        if (gw < 8 || gh < 8) return;
        int bestC = 20; float bestCell = 0;
        for (int c = 8; c <= 60; c++) {
            int rows = (int) Math.ceil(total / (double) c);
            float cell = Math.min(gw / c, gh / rows);
            if (cell > bestCell) { bestCell = cell; bestC = c; }
        }
        int cols = bestC, rows = (int) Math.ceil(total / (double) cols);
        float cell = bestCell, ox = gx + (gw - cols * cell) / 2f, oy = gy + (gh - rows * cell) / 2f;
        Paint on = fill(argb(x.c.color, 255)), off = fill(argb(x.c.color, 70)), now = fill(argb(x.c.color2, 255));
        for (int i = 0; i < total; i++) {
            int cx0 = i % cols, ry = i / cols;
            float cx = x.ar ? ox + (cols - 1 - cx0 + 0.5f) * cell : ox + (cx0 + 0.5f) * cell, cy = oy + (ry + 0.5f) * cell;
            if (i + 1 < doy) x.cv.drawCircle(cx, cy, cell * 0.36f, on);
            else if (i + 1 == doy) x.cv.drawCircle(cx, cy, cell * 0.44f, now);
            else x.cv.drawCircle(cx, cy, cell * 0.24f, off);
        }
    }

    static String fitLine(Paint p, String s, float maxW, float maxH) {
        float sz = fit(p, s, maxW, maxH, 200f);
        float floor = Math.max(6f, maxH * 0.5f);
        if (sz >= floor) return s;
        p.setTextSize(floor);
        return TextUtils.ellipsize(s, new TextPaint(p), maxW, TextUtils.TruncateAt.END).toString();
    }

    /** The user's text-size slider for the media widget: the automatically fitted size times k, never taller than maxPx (longer text is cut with "…" by ellipsized()). */
    static void scaleText(Paint p, String s, float maxW, float k, float maxPx) {
        if (Math.abs(k - 1f) < 0.01f) return;
        p.setTextSize(Math.max(6f, Math.min(p.getTextSize() * k, Math.max(maxPx, p.getTextSize()))));
    }

    static String ellipsized(Paint p, String s, float maxW) {
        return p.measureText(s) <= maxW ? s : TextUtils.ellipsize(s, new TextPaint(p), maxW, TextUtils.TruncateAt.END).toString();
    }

    static void drawA(X x, Paint p, String s, float ax, float cy) {
        Paint.FontMetrics fm = p.getFontMetrics();
        x.cv.drawText(s, ax, cy - (fm.ascent + fm.descent) / 2f, p);
    }

    /** Share of the height (from the top) that is the "open the player" tap zone; the controls row below it is the rest (widget_wx.xml uses the same split). */
    static final float MEDIA_SPLIT = 0.54f;

    /** One frosted-glass capsule that holds the four media buttons: same flat milky body, thin edge and top-left / bottom-right glint as glassBtn, stretched into a pill. */
    static void glassCap(X x, RectF b, boolean sq, float glow) {
        Canvas cv = x.cv;
        float cx = b.centerX(), cy = b.centerY(), hw = b.width() / 2f, hh = b.height() / 2f;
        float q = sq ? hh * 0.62f : hh;
        Path shape = new Path();
        shape.addRoundRect(b, q, q, Path.Direction.CW);
        Paint sh = fill(argb(0x000000, Math.round(10 - 4 * glow)));
        sh.setMaskFilter(new BlurMaskFilter(Math.max(2f, hh * 0.3f), BlurMaskFilter.Blur.NORMAL));
        cv.save(); cv.translate(0, hh * 0.05f);
        cv.drawPath(shape, sh);
        cv.restore();
        cv.save();
        cv.clipPath(shape);
        int top = Math.round(47 + 60 * glow), bot = Math.round(43 + 46 * glow);
        Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        body.setShader(new LinearGradient(0, b.top, 0, b.bottom, argb(0xFFFFFF, top), argb(0xFFFFFF, bot), Shader.TileMode.CLAMP));
        cv.drawPath(shape, body);
        cv.drawPath(shape, fill(argb(x.c.color2, 8)));
        cv.restore();
        float rw = Math.max(1.2f, hh * 0.04f);
        Paint rim = stroke(0xFFFFFFFF, rw);
        rim.setShader(new LinearGradient(cx - hw * 0.9f, cy - hh * 0.72f, cx + hw * 0.9f, cy + hh * 0.72f,
                new int[]{argb(0xFFFFFF, Math.round(190 + 40 * glow)), argb(0xFFFFFF, 30), argb(0xFFFFFF, 150)}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        cv.drawRoundRect(new RectF(b.left + rw / 2, b.top + rw / 2, b.right - rw / 2, b.bottom - rw / 2), Math.max(0f, q - rw / 2), Math.max(0f, q - rw / 2), rim);
    }

    /** Soft frosted-glass button: flat even milky body (about 15% white) and a thin edge that catches the light at the top-left / bottom-right; no gloss, no real shadow.
     *  sc / glow come from the press animation (1 / 0 at rest). The caller draws the icon after it, inside the same scale. */
    static void glassBtn(X x, float cx, float cy, float r, boolean sq, boolean main, float glow) {
        Canvas cv = x.cv;
        float q = r * 0.62f; // softer, rounder corners for the square shape
        RectF b = new RectF(cx - r, cy - r, cx + r, cy + r);
        Path shape = new Path();
        if (sq) shape.addRoundRect(b, q, q, Path.Direction.CW); else shape.addCircle(cx, cy, r, Path.Direction.CW);
        // no real shadow: the reference disc is flat frosted glass lying on the background (only a hint of depth)
        Paint sh = fill(argb(0x000000, Math.round(10 - 4 * glow)));
        sh.setMaskFilter(new BlurMaskFilter(Math.max(2f, r * 0.3f), BlurMaskFilter.Blur.NORMAL));
        cv.save(); cv.translate(0, r * 0.05f);
        cv.drawPath(shape, sh);
        cv.restore();
        cv.save();
        cv.clipPath(shape);
        // body: flat, even frosted glass, about 15% white (measured on the reference), a hair lighter at the top; brighter while pressed
        int top = Math.round((main ? 47 : 42) + 60 * glow), bot = Math.round((main ? 43 : 38) + 46 * glow); // flat frosted body (about 18% white) like the reference disc
        Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
        body.setShader(new LinearGradient(0, cy - r, 0, cy + r, argb(0xFFFFFF, top), argb(0xFFFFFF, bot), Shader.TileMode.CLAMP));
        cv.drawPath(shape, body);
        cv.drawPath(shape, fill(argb(x.c.color2, Math.round(main ? 8 : 4))));
        cv.restore();
        // thin glass edge: bright where the light catches it (top-left, and a little at the bottom-right), calm along the other two sides
        float rw = Math.max(1.2f, r * 0.04f); // thin edge
        Paint rim = stroke(0xFFFFFFFF, rw);
        rim.setShader(new LinearGradient(cx - r * 0.72f, cy - r * 0.72f, cx + r * 0.72f, cy + r * 0.72f,
                new int[]{argb(0xFFFFFF, Math.round(190 + 40 * glow)), argb(0xFFFFFF, 30), argb(0xFFFFFF, 150)}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        if (sq) cv.drawRoundRect(new RectF(b.left + rw / 2, b.top + rw / 2, b.right - rw / 2, b.bottom - rw / 2), q, q, rim);
        else cv.drawCircle(cx, cy, r - rw / 2, rim);
    }

    /** Small \"جديد\" pill at the top corner (the start side) of the media widget: a received voice note that has not been played yet. */
    static void newBadge(X x, float pad) {
        float w = x.w, h = x.h;
        String t = x.ar ? "جديد" : "NEW";
        float ts = Math.max(8f, Math.min(h * 0.075f, w * 0.05f));
        Paint p = tp(x, x.c.font, true, 0x1A1A1A, 255, ts, Paint.Align.CENTER, 0);
        float tw = p.measureText(t), ph = ts * 1.9f, pw = tw + ts * 1.6f;
        float left = x.ar ? w - pad - pw : pad;
        RectF r = new RectF(left, pad, left + pw, pad + ph);
        x.cv.drawRoundRect(r, ph / 2f, ph / 2f, fill(argb(x.c.color2, 255)));
        Paint.FontMetrics fm = p.getFontMetrics();
        x.cv.drawText(t, r.centerX(), r.centerY() - (fm.ascent + fm.descent) / 2f, p);
    }

    /** Title and artist on ONE line, right above the controls (they take the lower part of the widget so the cover stays visible);
     *  the controls are soft glass buttons with a small press animation (MediaNow.press*, driven by WxWidget). */
    static void mediaFront(X x) {
        float w = x.w, h = x.h, m = Math.min(w, h), k = k2(x);
        float pad = Math.max((x.c.mAdv ? x.c.pad : 6) * x.u, m * 0.035f);
        boolean has = x.d.mHas;
        if (has && x.d.mNew && !x.d.mSample) newBadge(x, pad);
        String title, sub;
        if (has && x.d.mSample) { title = x.ar ? "نسمات الفجر" : "Dawn Breeze"; sub = x.ar ? "رفيق المسلم" : "Rafiq Muslim"; }
        else if (has) { title = x.d.mTitle.isEmpty() ? (x.ar ? "مقطع" : "Media") : x.d.mTitle; sub = x.d.mArtist; }
        else if (!x.d.mAccess) { title = x.ar ? "فعّل الوصول إلى الوسائط" : "Turn on media access"; sub = x.ar ? "من إعدادات «رفيق المسلم»" : "In the app's widget settings"; }
        else { title = x.ar ? "لا يوجد تشغيل الآن" : "Nothing playing"; sub = x.ar ? "شغّل أي صوت أو فيديو من جهازك" : "Play any audio or video on your phone"; }

        // ---- controls row: low in the widget; equaliser | previous | play / pause | next
        float ew = w * EQ_STRIP, rw = w - ew;
        float bs = Math.min(h * 0.46f, rw * 0.3f) * 0.62f, R = bs * 0.55f * 0.71f, S = R * 0.8f; // all media buttons: smaller discs, about 0.71 of the old size
        final float CAPK = 0.6f, CAPW = 0.345f; // the four-button capsule: height = CAPK x the play disc, width = CAPW of the widget (centred, three equal slots: previous | play / pause | next)
        float hh = x.c.mMin ? R : R * CAPK; // half of the row height
        float cy = x.c.mMin ? h - Math.max(pad * 0.9f, h * 0.07f) - R : h - pad - hh; // four buttons: the same gap below as at the sides
        boolean flat = "flat".equals(x.c.mBtn), sq = "square".equals(x.c.mBtn);
        float[] cx = {ew + rw / 6f, ew + rw / 2f, ew + rw * 5f / 6f}, rad = {S, R, S};
        final boolean mn = x.c.mMin;      // only play / pause: bottom right, the text sits beside it on the same line
        final float pcx = w - pad - R;

        // ---- text line directly above the buttons
        float lineH = Math.min(h * 0.15f, w * 0.075f), gapY = Math.max(h * 0.012f, pad * 0.2f); // text sits close to the buttons
        float textCy = mn ? cy : cy - hh - gapY - lineH / 2f;
        float x0 = pad, x1 = mn ? pcx - R - Math.max(pad * 0.4f, R * 0.25f) : w - pad;
        if ("color".equals(x.c.mFill) && has) { // plain-colour background: the cover becomes a small rounded picture in the free space above the text
            float room = textCy - lineH / 2f - pad * 1.6f;
            float ts = Math.max(8f, Math.min(room, w * 0.34f));
            float ty = pad * 0.8f + Math.max(0f, (room - ts) / 2f);
            RectF th = x.ar ? new RectF(w - pad - ts, ty, w - pad, ty + ts) : new RectF(pad, ty, pad + ts, ty + ts);
            Path cp = new Path();
            float cr = ts * 0.2f;
            cp.addRoundRect(th, cr, cr, Path.Direction.CW);
            x.cv.save();
            x.cv.clipPath(cp);
            drawCrop(x.cv, mediaArt(x), th, new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
            x.cv.restore();
        }
        float maxW = Math.max(10f, x1 - x0), ax = x.ar ? x1 : x0, dir = x.ar ? -1f : 1f;
        Paint.Align al = x.ar ? Paint.Align.RIGHT : Paint.Align.LEFT;
        boolean hasSub = sub != null && !sub.isEmpty();
        float gap = Math.max(pad * 1.1f, lineH * 0.6f);
        Paint pt = tp(x, x.c.font, true, x.c.color, 255, 10, al, 0);
        title = fitLine(pt, title, maxW, lineH); // the title may use the whole line; it is cut with "…" only when it would run out of the widget
        scaleText(pt, title, maxW, x.c.mTS / 100f, lineH * 1.35f);
        title = ellipsized(pt, title, maxW);
        pt.setShadowLayer(pt.getTextSize() * 0.18f, 0, pt.getTextSize() * 0.05f, 0x73000000);
        Paint.FontMetrics fm = pt.getFontMetrics();
        float base = textCy - (fm.ascent + fm.descent) / 2f;
        float tw = pt.measureText(title);
        Paint ps = null;
        boolean showSub = false;
        if (hasSub) {
            float room = maxW - tw - gap;
            ps = tp(x, x.c.font, false, x.c.color2, 235, Math.max(6f, pt.getTextSize() * 0.84f), al, 0);
            scaleText(ps, sub, room, x.c.mSS / 100f, lineH * 1.2f);
            if (room > ps.getTextSize() * 1.5f) {
                sub = ellipsized(ps, sub, room);
                ps.setShadowLayer(ps.getTextSize() * 0.18f, 0, ps.getTextSize() * 0.05f, 0x73000000);
                showSub = true;
            }
        }
        if (!mn) ax = w / 2f - dir * (tw + (showSub ? gap + ps.measureText(sub) : 0f)) / 2f; // four buttons: the text is centred above the capsule
        x.cv.drawText(title, ax, base, pt);
        if (showSub) {
            float dx = ax + dir * (tw + gap / 2f);
            x.cv.drawCircle(dx, textCy, Math.max(1.3f, lineH * 0.06f), fill(argb(x.c.color2, 200)));
            x.cv.drawText(sub, ax + dir * (tw + gap), base, ps);
        }

        // ---- three buttons (previous | play / pause | next): one shared glass capsule, three equal slots inside it
        final float cw = w * CAPW, slot = cw / 3f, cl = (w - cw) / 2f;
        if (!mn && !flat) glassCap(x, new RectF(cl, cy - hh, cl + cw, cy + hh), sq, 0f);
        // ---- the buttons (each scaled around its own centre by the press animation)
        int ink = argb(x.c.color, 255);
        for (int i = 0; i < 4; i++) {
            if (mn && i != 2) continue;
            if (!mn && i == 0) continue; // no equaliser button any more
            boolean on = MediaNow.pressBtn == i;
            float sc = on ? MediaNow.pressScale : 1f, glow = on ? MediaNow.pressGlow : 0f;
            float bx = (mn && i == 2) ? pcx : (cl + (i - 0.5f) * slot), br = i == 0 ? S : rad[i - 1];
            x.cv.save();
            x.cv.scale(sc, sc, bx, cy);
            if (!flat && mn) glassBtn(x, bx, cy, br, sq, i == 2, glow); // the single play button keeps its own disc; with four buttons the capsule is the glass
            float zoom = flat ? 1.25f : 1f;
            if (glow > 0f && flat) x.cv.drawCircle(bx, cy, br * 1.1f, fill(argb(0xFFFFFF, Math.round(60 * glow))));
            if (glow > 0f && !flat && !mn) x.cv.drawCircle(bx, cy, hh * 0.95f, fill(argb(0xFFFFFF, Math.round(70 * glow)))); // press highlight inside the capsule
            if (i == 0) eqIcon(x, bx, cy, br * 0.8f * (mn ? 1f : CAPK), true, sq); // glyph only (the glass is drawn above)
            else if (i == 1) softGlyph(x, 2, bx, cy, S * 1.15f * zoom * 1.15f * (mn ? 1f : CAPK), -1, ink); // soft, rounded glyphs (same shapes as the recitation player)
            else if (i == 3) softGlyph(x, 2, bx, cy, S * 1.15f * zoom * 1.15f * (mn ? 1f : CAPK), 1, ink);
            else {
                float ri = R * zoom;
                softGlyph(x, x.d.mPlaying ? 1 : 0, bx, cy, ri * 1.08f * (mn ? 1f : CAPK), 0, ink); // smaller glyph inside the smaller button
            }
            x.cv.restore();
        }
    }

    // ------------------------------------------------------------------ system info, search, photo
    static void sysInfo(X x) {
        float pad = Math.max(x.c.pad * x.u, x.w * 0.06f), w = x.w, h = x.h, k = k2(x);
        String[] names = x.ar ? new String[]{"البطارية", "التخزين", "الذاكرة"} : new String[]{"Battery", "Storage", "Memory"};
        int[] pct = {x.d.battery, x.d.storagePct, x.d.ramPct};
        String[] sub = {"", x.d.storageFree.isEmpty() ? "" : x.d.storageFree + (x.ar ? " متاح" : " free"), x.d.ramFree.isEmpty() ? "" : x.d.ramFree + (x.ar ? " متاح" : " free")};
        float rh = (h - 2 * pad) / 3f;
        for (int i = 0; i < 3; i++) {
            float top = pad + rh * i, barH = Math.max(3f, rh * 0.13f), by = top + rh * 0.72f;
            Paint a = tp(x, x.c.font, true, x.c.color, 255, Math.min(rh * 0.3f, w * 0.055f) * k, x.ar ? Paint.Align.RIGHT : Paint.Align.LEFT, 0);
            String lab = pct[i] < 0 ? names[i] : names[i] + "  " + (x.ar ? nm(x, pct[i] + "%") : pct[i] + "%");
            x.cv.drawText(lab, x.ar ? w - pad : pad, top + rh * 0.38f + a.getTextSize() * 0.3f, a);
            if (!sub[i].isEmpty()) {
                Paint s = tp(x, x.c.font, false, dateRgb(x), dateAlpha(x), Math.min(rh * 0.24f, w * 0.045f) * k, x.ar ? Paint.Align.LEFT : Paint.Align.RIGHT, 0);
                x.cv.drawText(nm(x, sub[i]), x.ar ? pad : w - pad, top + rh * 0.38f + s.getTextSize() * 0.3f, s);
            }
            RectF tr = new RectF(pad, by - barH / 2f, w - pad, by + barH / 2f);
            x.cv.drawRoundRect(tr, barH / 2f, barH / 2f, fill(argb(x.c.color, 34)));
            if (pct[i] > 0) {
                float len = (w - 2 * pad) * Math.min(100, pct[i]) / 100f;
                RectF f = x.ar ? new RectF(w - pad - len, tr.top, w - pad, tr.bottom) : new RectF(pad, tr.top, pad + len, tr.bottom);
                x.cv.drawRoundRect(f, barH / 2f, barH / 2f, fill(argb(x.c.color2, 255)));
            }
        }
    }

    static void searchBar(X x) {
        float h = x.h, w = x.w, cy = h / 2f, pad = Math.max(x.c.pad * x.u, h * 0.25f);
        float ic = Math.min(h * 0.38f, w * 0.1f);
        float sx = x.ar ? w - pad - ic * 0.5f : pad + ic * 0.5f;
        float dir = x.ar ? -1f : 1f;
        x.cv.drawCircle(sx - dir * ic * 0.1f, cy - ic * 0.1f, ic * 0.38f, stroke(argb(x.c.color, 255), Math.max(2f, ic * 0.12f)));
        x.cv.drawLine(sx + dir * ic * 0.18f, cy + ic * 0.2f, sx + dir * ic * 0.45f, cy + ic * 0.47f, stroke(argb(x.c.color, 255), Math.max(2f, ic * 0.14f)));
        String s = x.c.text.isEmpty() ? (x.ar ? "ابحث في جوجل" : "Search Google") : x.c.text;
        Paint p = tp(x, x.c.font, x.c.bold, x.c.color, 200, Math.min(h * 0.3f, w * 0.06f) * k2(x), x.ar ? Paint.Align.RIGHT : Paint.Align.LEFT, 0);
        Paint.FontMetrics fm = p.getFontMetrics();
        x.cv.drawText(s, x.ar ? w - pad - ic * 1.5f : pad + ic * 1.5f, cy - (fm.ascent + fm.descent) / 2f, p);
        float mx = x.ar ? pad + ic * 0.4f : w - pad - ic * 0.4f;
        x.cv.drawRoundRect(new RectF(mx - ic * 0.17f, cy - ic * 0.46f, mx + ic * 0.17f, cy + ic * 0.14f), ic * 0.17f, ic * 0.17f, fill(argb(x.c.color2, 255)));
        x.cv.drawArc(new RectF(mx - ic * 0.3f, cy - ic * 0.3f, mx + ic * 0.3f, cy + ic * 0.3f), 20f, 140f, false, stroke(argb(x.c.color2, 255), Math.max(2f, ic * 0.09f)));
        x.cv.drawLine(mx, cy + ic * 0.3f, mx, cy + ic * 0.48f, stroke(argb(x.c.color2, 255), Math.max(2f, ic * 0.09f)));
    }

    static void photo(X x) {
        float r = x.c.radius / 100f * Math.min(x.w, x.h);
        RectF all = new RectF(0, 0, x.w, x.h);
        if (x.d.photo != null) {
            Bitmap b = x.d.photo;
            float zoom = Math.max(1f, x.c.imgZ / 100f);
            float sc = Math.max((float) x.w / b.getWidth(), (float) x.h / b.getHeight()) * zoom;
            int sw = Math.max(1, Math.min(b.getWidth(), Math.round(x.w / sc))), sh = Math.max(1, Math.min(b.getHeight(), Math.round(x.h / sc)));
            int sx = Math.max(0, Math.min(b.getWidth() - sw, Math.round((b.getWidth() - sw) * x.c.imgX / 100f)));
            int sy = Math.max(0, Math.min(b.getHeight() - sh, Math.round((b.getHeight() - sh) * x.c.imgY / 100f)));
            x.cv.save();
            Path clip = new Path(); clip.addRoundRect(all, r, r, Path.Direction.CW);
            x.cv.clipPath(clip);
            x.cv.drawBitmap(b, new Rect(sx, sy, sx + sw, sy + sh), all, new Paint(Paint.FILTER_BITMAP_FLAG));
            x.cv.restore();
            return;
        }
        float cx = x.w / 2f, cy = x.h / 2f, s = Math.min(x.w, x.h) * 0.2f;
        x.cv.drawRoundRect(new RectF(cx - s * 1.1f, cy - s * 0.85f, cx + s * 1.1f, cy + s * 0.85f), s * 0.2f, s * 0.2f, stroke(argb(x.c.color, 140), Math.max(2f, s * 0.08f)));
        x.cv.drawCircle(cx + s * 0.45f, cy - s * 0.32f, s * 0.17f, fill(argb(x.c.color, 140)));
        Path m = new Path();
        m.moveTo(cx - s * 0.95f, cy + s * 0.7f); m.lineTo(cx - s * 0.3f, cy - s * 0.05f); m.lineTo(cx + s * 0.1f, cy + s * 0.4f); m.lineTo(cx + s * 0.35f, cy + s * 0.12f); m.lineTo(cx + s * 0.95f, cy + s * 0.7f);
        x.cv.drawPath(m, stroke(argb(x.c.color, 140), Math.max(2f, s * 0.08f)));
        Paint p = tp(x, x.c.font, false, x.c.color, 170, Math.min(x.h * 0.09f, x.w * 0.06f), Paint.Align.CENTER, 0);
        drawC(x, p, x.ar ? "اختر صورة من الإعدادات" : "Pick a photo in settings", cx, cy + s * 1.3f, false);
    }

    // ------------------------------------------------------------------ «حارس النت» (net_usage)
    /** Share of the height taken by the header. WxWidget / widget_wx.xml lay their tap zones on the same split (20 : 80, rows share the 80). */
    static final float NET_HDR = 0.20f;
    static final int NET_MAX = 8;
    static final int NET_RED = 0xFF5A52, NET_GREEN = 0x34C77B, NET_AMBER = 0xFFB020;

    /** Rows that fit: one per ~40 dp of the area under the header (dp = real pixels per dp of the bitmap; 0 = in-app preview). */
    static int netRows(float hPx, float dp) {
        float d = dp > 0f ? dp : 1.2f;
        return Math.max(1, Math.min(NET_MAX, (int) Math.floor(hPx * (1f - NET_HDR) / (40f * d))));
    }

    static String bytesText(long b) {
        if (b < 1048576L) return String.format(java.util.Locale.US, "%d KB", Math.max(0L, b / 1024L));
        double mb = b / 1048576.0;
        if (mb < 1000.0) return mb < 10.0 ? String.format(java.util.Locale.US, "%.1f MB", mb) : String.format(java.util.Locale.US, "%d MB", Math.round(mb));
        return String.format(java.util.Locale.US, "%.2f GB", mb / 1024.0);
    }

    static String netPeriod(X x) {
        String p = x.d.nPer, n = x.d.nNet;
        String per = x.ar ? ("week".equals(p) ? "آخر ٧ أيام" : "month".equals(p) ? "هذا الشهر" : "اليوم") : ("week".equals(p) ? "Last 7 days" : "month".equals(p) ? "This month" : "Today");
        String net = x.ar ? ("mob".equals(n) ? "بيانات الجوال" : "wifi".equals(n) ? "واي فاي" : "الكل") : ("mob".equals(n) ? "Mobile" : "wifi".equals(n) ? "Wi-Fi" : "All");
        return per + " · " + net;
    }

    /** Internet switch: green + knob toward the end = the app is online, red + knob toward the start = blocked. */
    static void netSwitch(X x, float cx, float cy, float w, float h, boolean on) {
        RectF r = new RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f);
        x.cv.drawRoundRect(r, h / 2f, h / 2f, fill(argb(on ? NET_GREEN : NET_RED, 240)));
        float kr = h / 2f - h * 0.13f;
        boolean right = x.ar ? !on : on;
        float kx = right ? r.right - h / 2f : r.left + h / 2f;
        x.cv.drawCircle(kx, cy + h * 0.015f, kr, fill(argb(0x000000, 50)));
        x.cv.drawCircle(kx, cy, kr, fill(0xFFFFFFFF));
    }

    static void netIcon(X x, WxData.NetRow r, float cx, float cy, float s) {
        float rad = s / 2f;
        if (r.icon != null && !r.icon.isRecycled()) {
            BitmapShader sh = new BitmapShader(r.icon, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            float k = s / Math.max(1, r.icon.getWidth());
            m.setScale(k, k);
            m.postTranslate(cx - rad, cy - rad);
            sh.setLocalMatrix(m);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            p.setShader(sh);
            if (r.blocked) p.setAlpha(120);
            x.cv.drawCircle(cx, cy, rad, p);
        } else {
            x.cv.drawCircle(cx, cy, rad, fill(argb(r.tint, r.blocked ? 140 : 255)));
            String ch = r.label.isEmpty() ? "?" : r.label.substring(0, r.label.offsetByCodePoints(0, 1));
            drawC(x, tp(x, x.c.font, true, 0xFFFFFF, 255, s * 0.5f, Paint.Align.CENTER, 0), ch, cx, cy, false);
        }
    }

    static void netMsg(X x, String a, String b) {
        float pad = Math.max(x.c.pad * x.u, x.w * 0.06f), top = x.h * NET_HDR, bh = x.h - top;
        para(x, a, new RectF(pad, top + bh * 0.08f, x.w - pad, top + bh * 0.62f), x.c.font, true, x.c.color, bh * 0.14f, 8f, 1.5f);
        if (!b.isEmpty()) para(x, b, new RectF(pad, top + bh * 0.64f, x.w - pad, top + bh * 0.92f), x.c.font, false, x.c.color2, bh * 0.11f, 8f, 1.4f);
    }

    /** One app: icon | name + usage bar (or "internet off") | size | switch. The switch sits on the end side, where the widget's tap zone toggles the block. */
    static void netRow(X x, WxData.NetRow r, float top, float rh, long maxB, float pad) {
        final float w = x.w, dir = x.ar ? -1f : 1f;
        final Paint.Align aS = x.ar ? Paint.Align.RIGHT : Paint.Align.LEFT, aE = x.ar ? Paint.Align.LEFT : Paint.Align.RIGHT;
        RectF card = new RectF(pad * 0.55f, top + rh * 0.07f, w - pad * 0.55f, top + rh * 0.93f);
        float ch = card.height(), cr = ch * 0.30f;
        x.cv.drawRoundRect(card, cr, cr, fill(r.blocked ? argb(NET_RED, 44) : argb(x.c.color, 22)));
        if (r.blocked) x.cv.drawRoundRect(card, cr, cr, stroke(argb(NET_RED, 120), Math.max(1f, ch * 0.025f)));
        final float base = x.ar ? card.right : card.left, inner = ch * 0.16f, cy = card.centerY();
        float ic = ch * 0.64f;
        netIcon(x, r, base + dir * (inner + ic / 2f), cy, ic);
        float sh = ch * 0.44f, sw = sh * 1.8f;
        netSwitch(x, base + dir * (card.width() - inner - sw / 2f), cy, sw, sh, !r.blocked);
        Paint bp = tp(x, x.c.font, true, x.c.color, r.blocked ? 140 : 255, ch * 0.30f, aE, 0);
        String bs = r.bytes > 0 ? nm(x, bytesText(r.bytes)) : "—";
        fit(bp, bs, w * 0.20f, ch * 0.30f, 200f);
        float bw = bp.measureText(bs), bEdge = card.width() - inner - sw - inner * 0.9f;
        drawA(x, bp, bs, base + dir * bEdge, cy);
        float nameOff = inner + ic + inner * 0.9f, room = Math.max(ch, bEdge - bw - inner * 0.8f - nameOff);
        Paint np = tp(x, x.c.font, true, x.c.color, 255, ch * 0.30f, aS, 0);
        String name = fitLine(np, r.label, room, ch * 0.30f);
        drawA(x, np, name, base + dir * nameOff, card.top + ch * 0.36f);
        if (r.blocked) {
            Paint rp = tp(x, x.c.font, false, NET_RED, 255, ch * 0.22f, aS, 0);
            drawA(x, rp, x.ar ? "الإنترنت مقفول" : "Internet off", base + dir * nameOff, card.top + ch * 0.72f);
        } else {
            float barH = Math.max(2f, ch * 0.085f), by = card.top + ch * 0.72f, frac = Math.max(0.04f, Math.min(1f, r.bytes / (float) Math.max(1L, maxB)));
            float s0 = base + dir * nameOff, s1 = s0 + dir * room, f1 = s0 + dir * room * frac;
            RectF tr = new RectF(Math.min(s0, s1), by - barH / 2f, Math.max(s0, s1), by + barH / 2f);
            x.cv.drawRoundRect(tr, barH / 2f, barH / 2f, fill(argb(x.c.color, 34)));
            RectF fr = new RectF(Math.min(s0, f1), tr.top, Math.max(s0, f1), tr.bottom);
            x.cv.drawRoundRect(fr, barH / 2f, barH / 2f, fill(argb(x.c.color2, 255)));
        }
    }

    /** «حارس النت»: header (title, period, total, blocked count) on the top 20 %, then one row per app. */
    static void netGuard(X x) {
        final WxData d = x.d;
        final float w = x.w, h = x.h, pad = Math.max(x.c.pad * x.u, w * 0.045f), hdrH = h * NET_HDR, dir = x.ar ? -1f : 1f;
        final Paint.Align aS = x.ar ? Paint.Align.RIGHT : Paint.Align.LEFT, aE = x.ar ? Paint.Align.LEFT : Paint.Align.RIGHT;
        final float sx0 = x.ar ? w - pad : pad, ex0 = x.ar ? pad : w - pad;
        Paint t = tp(x, x.c.font, true, x.c.color, 255, hdrH * 0.40f, aS, 0);
        String ttl = x.ar ? "حارس النت" : "Net Guard";
        fit(t, ttl, w * 0.46f, hdrH * 0.40f, 200f);
        drawA(x, t, ttl, sx0, hdrH * 0.38f);
        if (d.nBlocked > 0) { // green light = the blocking is running, amber = the saved list is not being enforced right now
            float tw = t.measureText(ttl), rr = hdrH * 0.06f;
            x.cv.drawCircle(sx0 + dir * (tw + rr * 2.8f), hdrH * 0.38f, rr, fill(argb(d.nRun ? NET_GREEN : NET_AMBER, 255)));
        }
        Paint sb = tp(x, x.c.font, false, dateRgb(x), dateAlpha(x), hdrH * 0.26f, aS, 0);
        String per = nm(x, netPeriod(x));
        fit(sb, per, w * 0.46f, hdrH * 0.26f, 200f);
        drawA(x, sb, per, sx0, hdrH * 0.76f);
        boolean ok = d.nAccess || d.nSample;
        if (ok) {
            Paint tt = tp(x, x.c.font, true, x.c.color2, 255, hdrH * 0.46f, aE, 0);
            String ts = nm(x, bytesText(d.nTotal));
            fit(tt, ts, w * 0.40f, hdrH * 0.46f, 200f);
            drawA(x, tt, ts, ex0, hdrH * 0.38f);
            if (d.nBlocked > 0) {
                Paint bl = tp(x, x.c.font, true, NET_RED, 255, hdrH * 0.26f, aE, 0);
                String bt = nm(x, d.nBlocked + (x.ar ? " محجوب" : " blocked"));
                fit(bl, bt, w * 0.40f, hdrH * 0.26f, 200f);
                drawA(x, bl, bt, ex0, hdrH * 0.76f);
            }
        }
        if (!ok) { netMsg(x, x.ar ? "فعّل «الوصول إلى بيانات الاستخدام» لتشوف استهلاك كل تطبيق" : "Turn on “Usage access” to see each app’s data", x.ar ? "اضغط هنا ثم اختر «رفيق المسلم»" : "Tap here, then choose Rafiq Muslim"); return; }
        if (d.nRows.isEmpty()) { netMsg(x, x.ar ? "لا يوجد استهلاك في هذه الفترة" : "No data used in this period", ""); return; }
        int n = netRows(h, d.dp);
        float rh = (h - hdrH) / n;
        long maxB = 1;
        for (WxData.NetRow r : d.nRows) maxB = Math.max(maxB, r.bytes);
        for (int i = 0; i < n && i < d.nRows.size(); i++) netRow(x, d.nRows.get(i), hdrH + rh * i, rh, maxB, pad);
    }
}
