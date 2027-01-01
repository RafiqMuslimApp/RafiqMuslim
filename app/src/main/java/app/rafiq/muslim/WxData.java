package app.rafiq.muslim;

import android.graphics.Bitmap;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Everything a styled widget needs besides its settings. Filled by the Android layer (or by sample() for previews / tests). */
public final class WxData {
    public long now;
    public int hoff;                       // user's hijri correction in days (the app's own setting)
    public String appLang = "ar";          // app language, used when the widget language is "auto"
    public boolean hasPrayer;
    public String[] pname = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};
    public String[] plab = new String[6];  // times as formatted by the app
    public long[] pat = new long[6];       // epoch ms of today's six times (0 = unknown)
    public int next = 0;                   // index (0..5) of the next prayer / sunrise
    public long nextAt, prevAt;
    public String dhikr = "", dhikrSrc = "", aya = "", ayaSrc = "", hadith = "", hadithSrc = "";
    public int battery = -1, storagePct = -1, ramPct = -1;
    public String storageFree = "", ramFree = "";
    public Bitmap photo;
    // weather (cached by WeatherWorker), tasbeeh, tilawa remote, last Quran position
    public boolean wxHas;
    public int wxTemp, wxCode;
    public String wxLabel = "", wxCity = "";
    public String tbName = "";
    public int tbCount, tbTarget = 33, tbToday;
    public String tlTitle = "", tlSub = "";
    public boolean tlPlaying;
    public String qRef = "";
    public boolean qKursi;
    // "وسائط غلاف": the track playing on the phone (mSample = illustrative values for the preview)
    public boolean mHas, mSample, mPlaying, mAccess, mNew, mVoice; // mNew: a received voice note not played yet (the "جديد" badge)
    public String mTitle = "", mArtist = "";
    public Bitmap mArt;
    public float dp;                       // real pixels per dp of the bitmap being drawn (0 = unknown)
    // «حارس النت» (net_usage): data used per app in the chosen period, and the state of the blocking
    public boolean nSample, nAccess, nVpn, nRun;           // nSample = illustrative rows (gallery preview while "Usage access" is off); nRun = the blocking VPN is running
    public String nPer = "day", nNet = "all";               // period: day | week | month, network: all | mob | wifi
    public long nTotal, nMob, nWifi;                        // bytes
    public int nBlocked;                                    // how many apps are blocked
    public List<NetRow> nRows = new ArrayList<>();          // biggest users first (blocked apps that used nothing come last)
    public static final class NetRow { public String label = ""; public long bytes; public boolean blocked; public Bitmap icon; public int tint = 0x2F6B8F; }


    public static WxData sample(long now) {
        WxData d = new WxData();
        d.now = now;
        d.hasPrayer = true;
        LocalDate day = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate();
        int[][] hm = {{5, 2}, {6, 32}, {12, 34}, {15, 45}, {18, 32}, {20, 0}};
        String[] lb = {"٥:٠٢ ص", "٦:٣٢ ص", "١٢:٣٤ م", "٣:٤٥ م", "٦:٣٢ م", "٨:٠٠ م"};
        d.next = 6;
        for (int i = 0; i < 6; i++) {
            d.pat[i] = day.atTime(hm[i][0], hm[i][1]).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            d.plab[i] = lb[i];
            if (d.next == 6 && d.pat[i] > now) d.next = i;
        }
        if (d.next == 6) { d.next = 0; d.nextAt = d.pat[0] + 86400000L; d.prevAt = d.pat[5]; }
        else { d.nextAt = d.pat[d.next]; d.prevAt = d.next == 0 ? d.pat[5] - 86400000L : d.pat[d.next - 1]; }
        d.dhikr = "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ";
        d.dhikrSrc = "متفق عليه";
        d.aya = "وَإِذَا سَأَلَكَ عِبَادِي عَنِّي فَإِنِّي قَرِيبٌ ۖ أُجِيبُ دَعْوَةَ الدَّاعِ إِذَا دَعَانِ";
        d.ayaSrc = "البقرة ١٨٦";
        d.hadith = "قال رسول الله ﷺ: «مَنْ سَلَكَ طَرِيقًا يَلْتَمِسُ فِيهِ عِلْمًا سَهَّلَ اللَّهُ لَهُ بِهِ طَرِيقًا إِلَى الْجَنَّةِ»";
        d.hadithSrc = "رواه مسلم";
        d.wxHas = true; d.wxTemp = 27; d.wxCode = 1; d.wxLabel = "غالبًا صافٍ"; d.wxCity = "القاهرة";
        d.tbName = "سبحان الله"; d.tbCount = 17; d.tbTarget = 33; d.tbToday = 124;
        d.tlTitle = "سورة الكهف"; d.tlSub = "مشاري العفاسي"; d.tlPlaying = false;
        d.qRef = "سورة البقرة · الآية ١٨٦";
        String[] nl = {"يوتيوب", "واتساب", "تيك توك", "كروم", "إنستجرام", "تيليجرام", "سبوتيفاي", "خرائط"};
        long[] nb = {1240L << 20, 412L << 20, 380L << 20, 206L << 20, 154L << 20, 98L << 20, 76L << 20, 41L << 20};
        int[] nt = {0xE5322D, 0x25A55A, 0x2B2B30, 0x4285F4, 0xC13584, 0x2AABEE, 0x1DB954, 0x34A853};
        for (int i = 0; i < nl.length; i++) {
            NetRow r = new NetRow();
            r.label = nl[i]; r.bytes = nb[i]; r.tint = nt[i]; r.blocked = i == 2;
            d.nRows.add(r);
            d.nTotal += r.bytes;
        }
        d.nTotal += 560L << 20; d.nMob = d.nTotal * 32 / 100; d.nWifi = d.nTotal - d.nMob; d.nBlocked = 1; d.nRun = true; d.nVpn = true;
        d.battery = 67; d.storagePct = 19; d.storageFree = "189.1GB"; d.ramPct = 45; d.ramFree = "3.2GB";
        return d;
    }
}
