package app.rafiq.muslim;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

/** Artwork helpers for the custom media notification cards (same frosted look as the Tilawa card). */
final class NotifArt {
    private NotifArt() { }

    /** Square radio cover: emerald gradient + fine geometric pattern + gold ring with broadcast waves. */
    static Bitmap radioCover() {
        final int S = 512;
        final int GOLD = 0xFFF3D683;
        Bitmap bm = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, S, S, 0xFF1B7A5A, 0xFF06241A, Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, S, S, p);
        p.setShader(new android.graphics.RadialGradient(S / 2f, S * 0.46f, 300, 0x40F3D683, 0x00F3D683, Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, S, S, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f); p.setColor(0x16F3D683);
        for (int gx = 0; gx <= S; gx += 128) for (int gy = 0; gy <= S; gy += 128) {
            cv.save(); cv.translate(gx, gy);
            cv.drawRect(-38, -38, 38, 38, p);
            cv.rotate(45); cv.drawRect(-38, -38, 38, 38, p);
            cv.restore();
        }
        float cx = S / 2f, cy = S * 0.5f;
        p.setColor(GOLD); p.setStrokeWidth(6f);
        cv.drawCircle(cx, cy, 150, p);
        p.setStrokeWidth(2f); p.setColor(0x66F3D683);
        cv.drawCircle(cx, cy, 166, p);
        // broadcast waves: dot + two arcs on each side
        p.setStyle(Paint.Style.FILL); p.setColor(GOLD);
        cv.drawCircle(cx, cy, 20, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(GOLD);
        float[] rs = {50f, 84f};
        for (float r : rs) {
            p.setStrokeWidth(r < 60 ? 15f : 13f);
            cv.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), -48, 96, false, p);
            cv.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), 132, 96, false, p);
        }
        p.setStrokeWidth(3f); p.setColor(0x66F3D683);
        cv.drawRoundRect(new RectF(14, 14, S - 14, S - 14), 40, 40, p);
        return bm;
    }

    static Bitmap roundArt(Bitmap src, int size, float radius) {
        try {
            Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bm);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            cv.drawRoundRect(new RectF(0, 0, size, size), radius, radius, p);
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
            int s = Math.min(src.getWidth(), src.getHeight());
            cv.drawBitmap(src, new Rect((src.getWidth() - s) / 2, 0, (src.getWidth() - s) / 2 + s, s), new Rect(0, 0, size, size), p);
            return bm;
        } catch (Throwable e) { return null; }
    }

    /** Frosted background: vivid blobs taken from the picture, blurred heavily and tinted dark so white text stays readable. */
    static Bitmap blurBg(Context c, Bitmap src, int w, int h, long seed) {
        try {
            int[] pal = palette(src);
            java.util.Random rnd = new java.util.Random(seed);
            int tw = 64, th = Math.max(8, Math.round(64f * h / w));
            Bitmap tiny = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888);
            Canvas tc = new Canvas(tiny);
            tc.drawColor(pal[0]);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            for (int i = 0; i < 6; i++) {
                int col = pal[1 + (i % 4)] & 0x00FFFFFF;
                float cx = tw * (-0.1f + 1.2f * rnd.nextFloat());
                float cy = th * (-0.2f + 1.4f * rnd.nextFloat());
                float r = tw * (0.35f + 0.45f * rnd.nextFloat());
                p.setShader(new android.graphics.RadialGradient(cx, cy, r, col | 0xD9000000, col, Shader.TileMode.CLAMP));
                tc.drawCircle(cx, cy, r, p);
            }
            p.setShader(null);
            int[] px = new int[tw * th];
            tiny.getPixels(px, 0, tw, 0, 0, tw, th);
            for (int i = 0; i < 3; i++) boxBlur(px, tw, th, 5);
            tiny.setPixels(px, 0, tw, 0, 0, tw, th);
            Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bm);
            cv.drawBitmap(tiny, new Rect(0, 0, tw, th), new Rect(0, 0, w, h), p);
            p.setColor(0x4D0C0A16); cv.drawRect(0, 0, w, h, p);
            p.setShader(new LinearGradient(0, 0, 0, h, 0x10FFFFFF, 0x33000000, Shader.TileMode.CLAMP));
            cv.drawRect(0, 0, w, h, p);
            p.setShader(null);
            return bm;
        } catch (Throwable e) { Diag.log(c, "RADIO_ERR", "nbg " + e); return null; }
    }

    private static int[] palette(Bitmap src) {
        int n = 24;
        Bitmap sm = Bitmap.createScaledBitmap(src, n, n, true);
        int[] px = new int[n * n];
        sm.getPixels(px, 0, n, 0, 0, n, n);
        float[] hsv = new float[3];
        long ar = 0, ag = 0, ab = 0;
        java.util.ArrayList<float[]> cand = new java.util.ArrayList<>();
        for (int v : px) {
            ar += Color.red(v); ag += Color.green(v); ab += Color.blue(v);
            Color.colorToHSV(v, hsv);
            if (hsv[1] > 0.22f && hsv[2] > 0.22f) cand.add(new float[]{hsv[0], hsv[1], hsv[2], hsv[1] * hsv[2]});
        }
        float[] ah = new float[3];
        Color.colorToHSV(Color.rgb((int) (ar / px.length), (int) (ag / px.length), (int) (ab / px.length)), ah);
        java.util.Collections.sort(cand, (a, b) -> Float.compare(b[3], a[3]));
        int[] out = new int[5];
        float[] hues = new float[4];
        int got = 0;
        for (float[] c : cand) {
            boolean ok = true;
            for (int i = 0; i < got; i++) { float d = Math.abs(c[0] - hues[i]); if (Math.min(d, 360f - d) < 28f) { ok = false; break; } }
            if (!ok) continue;
            hues[got] = c[0];
            out[1 + got] = Color.HSVToColor(new float[]{c[0], Math.max(0.55f, Math.min(1f, c[1] * 1.1f)), Math.max(0.6f, Math.min(0.95f, c[2] + 0.15f))});
            if (++got == 4) break;
        }
        float bs = Math.max(ah[1], 0.45f);
        for (int i = got; i < 4; i++) out[1 + i] = Color.HSVToColor(new float[]{(ah[0] + (i - got) * 24f + 360f) % 360f, bs, 0.55f + 0.1f * i});
        out[0] = Color.HSVToColor(new float[]{ah[0], Math.min(1f, ah[1] + 0.1f), 0.22f});
        return out;
    }

    private static void boxBlur(int[] a, int w, int h, int r) {
        int[] t = new int[a.length];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int sa = 0, sr = 0, sg = 0, sb = 0, c = 0;
            for (int k = -r; k <= r; k++) { int xx = Math.max(0, Math.min(w - 1, x + k)); int v = a[y * w + xx]; sa += v >>> 24; sr += (v >> 16) & 255; sg += (v >> 8) & 255; sb += v & 255; c++; }
            t[y * w + x] = ((sa / c) << 24) | ((sr / c) << 16) | ((sg / c) << 8) | (sb / c);
        }
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int sa = 0, sr = 0, sg = 0, sb = 0, c = 0;
            for (int k = -r; k <= r; k++) { int yy = Math.max(0, Math.min(h - 1, y + k)); int v = t[yy * w + x]; sa += v >>> 24; sr += (v >> 16) & 255; sg += (v >> 8) & 255; sb += v & 255; c++; }
            a[y * w + x] = ((sa / c) << 24) | ((sr / c) << 16) | ((sg / c) << 8) | (sb / c);
        }
    }
}
