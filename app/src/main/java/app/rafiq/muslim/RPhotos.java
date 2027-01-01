package app.rafiq.muslim;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Reciter photos saved inside the app (files/rphotos) the first time they are seen online, so they stay available offline. */
final class RPhotos {
    private RPhotos() { }

    static File dir(Context c) {
        File d = new File(c.getFilesDir(), "rphotos");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    static String safe(String id) { return id == null ? "" : id.replaceAll("[^A-Za-z0-9_-]", "_"); }

    static File file(Context c, String id) { return new File(dir(c), safe(id) + ".jpg"); }

    static boolean save(Context c, String id, String url) {
        if (id == null || id.isEmpty() || url == null || !url.startsWith("https://")) return false;
        File out = file(c, id);
        if (!id.startsWith("surah_") && out.exists() && out.length() > 1500) return true; // surah images are always re-fetched (source is now Arabic Wikipedia only)
        HttpURLConnection h = null;
        try {
            h = (HttpURLConnection) new URL(url).openConnection();
            h.setConnectTimeout(10000); h.setReadTimeout(10000);
            h.setRequestProperty("User-Agent", "RafiqMuslim/1.3 (Android; app.rafiq.muslim)");
            if (h.getResponseCode() != 200) return false;
            InputStream in = h.getInputStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384]; int k, tot = 0;
            while ((k = in.read(buf)) > 0) { tot += k; if (tot > 4 * 1024 * 1024) return false; bo.write(buf, 0, k); }
            byte[] d = bo.toByteArray();
            Bitmap src = BitmapFactory.decodeByteArray(d, 0, d.length);
            if (src == null) return false;
            int m = Math.max(src.getWidth(), src.getHeight());
            if (id.startsWith("surah_")) { // surah images: one uniform look (centred square, 512px max)
                int w = src.getWidth(), hh = src.getHeight(), sq = Math.min(w, hh);
                src = Bitmap.createBitmap(src, (w - sq) / 2, (hh - sq) / 2, sq, sq);
                if (sq > 512) src = Bitmap.createScaledBitmap(src, 512, 512, true);
            } else if (m > 900) { float f = 900f / m; src = Bitmap.createScaledBitmap(src, Math.max(1, Math.round(src.getWidth() * f)), Math.max(1, Math.round(src.getHeight() * f)), true); }
            File tmp = new File(out.getPath() + ".part");
            FileOutputStream fo = new FileOutputStream(tmp);
            boolean ok = src.compress(Bitmap.CompressFormat.JPEG, 90, fo);
            fo.close();
            if (!ok) { tmp.delete(); return false; }
            out.delete();
            return tmp.renameTo(out);
        } catch (Throwable e) { return false; } finally { if (h != null) h.disconnect(); }
    }
}
