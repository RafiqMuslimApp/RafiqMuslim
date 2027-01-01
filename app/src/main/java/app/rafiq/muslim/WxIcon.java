package app.rafiq.muslim;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/**
 * Large icon of the weather notification: a glossy drawing that follows the weather (sun / moon / clouds / rain / snow / fog / storm) on a transparent background. Drawn in code, so it works offline and needs no image files.
 * The system shows it at the far end of the notification, away from the text.
 */
final class WxIcon {
    private WxIcon() { }

    static final int S = 256;
    static final int CLEAR = 0, PARTLY = 1, CLOUDY = 2, FOG = 3, RAIN = 4, SNOW = 5, STORM = 6;

    /** Open-Meteo (WMO) weather code to the drawing. */
    static int kind(int code) {
        if (code == 0 || code == 1) return CLEAR;
        if (code == 2) return PARTLY;
        if (code == 3) return CLOUDY;
        if (code == 45 || code == 48) return FOG;
        if (code >= 95) return STORM;
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return SNOW;
        if (code >= 51) return RAIN;
        return CLOUDY;
    }


    /** Single-colour symbol for the status bar and the notification header (the small icon): a cloud inside a crescent for every kind of weather. */
    static int small(int code, boolean night) { return R.drawable.ic_wxn_crescent_cloud; } // always a cloud inside a crescent

    /** True when the phone is in dark mode (the notification background is dark, so dim colours disappear). */
    static boolean dark(android.content.Context c) {
        try { return (c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES; }
        catch (Throwable t) { return false; }
    }

    /** Same as {@link #tint(int, boolean)} but with lighter, higher-contrast colours when the phone is in dark mode. */
    static int tint(android.content.Context c, int code, boolean night) {
        if (!dark(c)) return tint(code, night);
        switch (kind(code)) {
            case CLEAR:
            case PARTLY: return night ? 0xFFAAB4F0 : 0xFFFFB74D;
            case RAIN: return 0xFF64B5F6;
            case SNOW: return 0xFF9CC8F5;
            case STORM: return 0xFFB9A8F0;
            default: return 0xFF8FCBFF;
        }
    }

    /** Accent colour the system uses to tint the small icon in the notification header. */
    static int tint(int code, boolean night) {
        switch (kind(code)) {
            case CLEAR: return night ? 0xFF5C6BC0 : 0xFFF29900;
            case PARTLY: return night ? 0xFF5C6BC0 : 0xFFF29900;
            case RAIN: return 0xFF2F86E8;
            case SNOW: return 0xFF4FA8FF;
            case STORM: return 0xFF6A5ACD;
            default: return 0xFF4FA8FF;
        }
    }

    /**
     * The glossy weather drawing, in the same soft 3D style for every kind: a scalloped orange sun, a golden crescent moon, puffy white clouds
     * with a light grey-blue underside, blue raindrops, snowflakes and a yellow bolt. Nothing here is black or dark grey, so the drawing stays
     * clear on both the light and the dark notification background (no tile and no text, only the drawing on a transparent background).
     */
    static Bitmap make(int code, boolean night, int temp, boolean en) {
        Bitmap bm = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        int k = kind(code);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        switch (k) {
            case CLEAR:
                if (night) { moon(c, 122, 128, 58); sparkle(c, 190, 74, 11); sparkle(c, 206, 126, 7); sparkle(c, 172, 188, 6); }
                else sun(c, 128, 128, 52);
                break;
            case PARTLY:
                if (night) { moon(c, 94, 100, 42); sparkle(c, 170, 62, 8); }
                else sun(c, 94, 102, 44);
                cloud(c, 134, 146, 150, 0xFFFFFFFF, 0xFFD6EBFF);
                break;
            case CLOUDY:
                cloud(c, 92, 102, 108, 0xFFF2F8FF, 0xFFBBD9F7);
                cloud(c, 138, 140, 152, 0xFFFFFFFF, 0xFFD6EBFF);
                break;
            case FOG:
                cloud(c, 128, 92, 146, 0xFFFFFFFF, 0xFFD6EBFF);
                p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(11);
                p.setColor(0xFFA9D4FF);
                c.drawLine(54, 152, 202, 152, p);
                p.setColor(0xFFC4E2FF);
                c.drawLine(76, 176, 180, 176, p);
                p.setColor(0xFFA9D4FF);
                c.drawLine(96, 200, 160, 200, p);
                break;
            case RAIN:
                cloud(c, 128, 94, 152, 0xFFF4F7FB, 0xFFCBE4FF);
                drop(c, 90, 178, 11);
                drop(c, 128, 190, 11);
                drop(c, 166, 178, 11);
                drop(c, 109, 214, 9);
                drop(c, 147, 214, 9);
                break;
            case SNOW:
                cloud(c, 128, 94, 152, 0xFFF4F7FB, 0xFFCBE4FF);
                flake(c, 90, 184, 15);
                flake(c, 128, 200, 15);
                flake(c, 166, 184, 15);
                break;
            default: // STORM
                cloud(c, 128, 88, 156, 0xFFF0F6FF, 0xFFB9D5F5);
                Path bolt = new Path();
                bolt.moveTo(142, 120); bolt.lineTo(106, 172); bolt.lineTo(128, 172); bolt.lineTo(114, 220);
                bolt.lineTo(162, 154); bolt.lineTo(139, 154); bolt.lineTo(156, 120); bolt.close();
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(0, 120, 0, 220, 0xFFFFE770, 0xFFFFA726, Shader.TileMode.CLAMP));
                c.drawPath(bolt, p);
                p.setShader(null);
                break;
        }
        return bm;
    }

    /** Scalloped orange sun (a round disc with a wavy edge), a soft glow and a small highlight. */
    private static void sun(Canvas c, float cx, float cy, float r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(cx, cy, r * 1.9f, 0x55FFB74D, 0x00FFB74D, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r * 1.9f, p);
        Path path = new Path();
        for (int i = 0; i <= 180; i++) {
            double a = Math.PI * 2 * i / 180;
            float rr = (float) (r * (1 + 0.055 * Math.cos(a * 10)));
            float x = cx + (float) Math.cos(a) * rr, y = cy + (float) Math.sin(a) * rr;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
        p.setShader(new RadialGradient(cx - r * 0.35f, cy - r * 0.4f, r * 1.5f, new int[]{0xFFFFD27A, 0xFFFFA82E, 0xFFF57C00}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        p.setShader(null);
        p.setColor(0x40FFFFFF);
        c.drawOval(new RectF(cx - r * 0.62f, cy - r * 0.8f, cx + r * 0.1f, cy - r * 0.36f), p);
    }

    /** Golden crescent moon with a soft glow. */
    private static void moon(Canvas c, float cx, float cy, float r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(cx, cy, r * 1.9f, 0x44FFC94D, 0x00FFC94D, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r * 1.9f, p);
        Path m = new Path(), cut = new Path();
        m.addCircle(cx, cy, r, Path.Direction.CW);
        cut.addCircle(cx + r * 0.52f, cy - r * 0.3f, r * 0.86f, Path.Direction.CW);
        m.op(cut, Path.Op.DIFFERENCE);
        p.setShader(new LinearGradient(cx - r, cy - r, cx + r * 0.7f, cy + r, 0xFFFFE9A8, 0xFFF5A623, Shader.TileMode.CLAMP));
        c.drawPath(m, p);
        p.setShader(null);
    }

    /** Small four-point star. */
    private static void sparkle(Canvas c, float cx, float cy, float s) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL); p.setColor(0xFFFFD866);
        Path st = new Path();
        st.moveTo(cx, cy - s); st.quadTo(cx, cy, cx + s, cy); st.quadTo(cx, cy, cx, cy + s);
        st.quadTo(cx, cy, cx - s, cy); st.quadTo(cx, cy, cx, cy - s); st.close();
        c.drawPath(st, p);
    }

    /** Blue raindrop whose round bottom centre is (x, y) and radius r. */
    private static void drop(Canvas c, float x, float y, float r) {
        Path d = new Path();
        d.addCircle(x, y, r, Path.Direction.CW);
        d.moveTo(x - 0.93f * r, y - 0.38f * r);
        d.quadTo(x - 0.45f * r, y - 1.15f * r, x, y - 2.3f * r);
        d.quadTo(x + 0.45f * r, y - 1.15f * r, x + 0.93f * r, y - 0.38f * r);
        d.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(x, y - 2.3f * r, x, y + r, 0xFF8FD3FF, 0xFF2F86E8, Shader.TileMode.CLAMP));
        c.drawPath(d, p);
    }

    /** Six-arm snowflake. */
    private static void flake(Canvas c, float cx, float cy, float r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(r * 0.28f);
        p.setColor(0xFF7DB8F5);
        for (int i = 0; i < 3; i++) {
            double a = Math.PI / 3 * i + Math.PI / 6;
            float dx = (float) Math.cos(a) * r, dy = (float) Math.sin(a) * r;
            c.drawLine(cx - dx, cy - dy, cx + dx, cy + dy, p);
        }
        p.setStyle(Paint.Style.FILL); p.setColor(0xFFB5D8FA);
        c.drawCircle(cx, cy, r * 0.2f, p);
    }

    /** A puffy cloud of width w whose centre is (cx, cy): light top, soft grey-blue underside and a faint blue shadow (never black). */
    private static void cloud(Canvas c, float cx, float cy, float w, int top, int bottom) {
        Path path = new Path();
        path.addRoundRect(new RectF(cx - 0.5f * w, cy - 0.04f * w, cx + 0.5f * w, cy + 0.22f * w), 0.13f * w, 0.13f * w, Path.Direction.CW);
        path.addCircle(cx - 0.18f * w, cy, 0.16f * w, Path.Direction.CW);
        path.addCircle(cx + 0.02f * w, cy - 0.12f * w, 0.24f * w, Path.Direction.CW);
        path.addCircle(cx + 0.24f * w, cy, 0.17f * w, Path.Direction.CW);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x455C7BA8);
        c.save(); c.translate(0, 6); c.drawPath(path, p); c.restore();
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(10); p.setColor(0xFF4FA8FF);
        c.drawPath(path, p); // outline: visible on both light and dark notification backgrounds
        p.setStyle(Paint.Style.FILL); p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(cx, cy - 0.36f * w, cx, cy + 0.22f * w, new int[]{top, top, bottom}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
    }
}
