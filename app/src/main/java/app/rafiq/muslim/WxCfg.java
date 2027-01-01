package app.rafiq.muslim;

import java.util.Map;

/** Settings of one styled widget (plain data, no Android classes, so it can also be unit-rendered on a desktop JVM). */
public final class WxCfg {
    public String style = "clk_classic";
    public boolean bgOn = true;
    public int bgColor = 0x0E211B, bgAlpha = 94, radius = 30;      // radius: % of the shorter side (50 = full pill / circle)
    public int color = 0xF7FCF9, color2 = 0xF3D683;                // main (text / hands) and accent (second hand, highlights)
    public int size = 100, size2 = 100;                            // content zoom %, secondary text zoom %
    public String font = "plex";                                   // plex | amiri | serif
    public boolean bold = false, shadow = false;
    public boolean borderOn = false;
    public int borderColor = 0xFFFFFF, borderW = 2;                // borderW in tenths of a percent of the shorter side
    public String lang = "auto", nums = "auto", cal = "greg";     // lang: auto|ar|en  nums: auto|latin|indic  cal: greg|hijri
    public boolean h24 = false, sec = false, dateOn = true;
    public int dateColor = -1, dateSize = 100, track = 0;          // dateColor -1 = soft version of the main colour
    public String text = "", author = "", img = "";
    public int imgZ = 100, imgX = 50, imgY = 50;                   // photo frame: zoom % (100 = fill the frame) and the visible part of the photo, 0-100 on each axis (50 = centred)
    public String align = "c";
    public int pad = 6;                                            // inner margin, % of the shorter side
    // "وسائط غلاف" (media_cover): fill = cover | blur | color, glass = 0 off / 1 soft / 2 strong, btn = circle | square | flat
    public String mFill = "cover", mBtn = "circle";
    public int mGlass = 1;
    public boolean mFade = true, mKeep = true, mAdv = false;
    public boolean mLive = true, mVoice = true;                    // media: draw live frames of local videos / show new voice notes ("جديد") from chat apps
    public boolean mMin = false;                                   // media: only the play / pause button (bottom right) with "title • artist" beside it; no equaliser, previous or next
    public int mTS = 100, mSS = 100;                               // media: title size % and artist size % (100 = fitted automatically)
    // glass look for ANY widget: 0 off, 1 clear glass (transparent + soft sheen + bright rim), 2 glossy glass (stronger sheen + frosted wash). The tint strength is bgAlpha.
    public int glass = 0;
    // «حارس النت» (net_usage): period day | week | month, network all | mob | wifi
    public String nPer = "day", nNet = "all";

    static int rgb(String s, int def) {
        if (s == null) return def;
        s = s.trim();
        if (s.startsWith("#")) s = s.substring(1);
        try {
            if (s.length() == 6 || s.length() == 8) return (int) (Long.parseLong(s, 16) & 0xFFFFFFL);
        } catch (Exception ignored) { }
        return def;
    }

    static int num(String s, int def, int lo, int hi) {
        try { return Math.max(lo, Math.min(hi, (int) Math.round(Double.parseDouble(s.trim())))); } catch (Exception e) { return def; }
    }

    static boolean flag(String s, boolean def) {
        if (s == null) return def;
        s = s.trim();
        return "1".equals(s) || "true".equalsIgnoreCase(s) ? true : ("0".equals(s) || "false".equalsIgnoreCase(s) ? false : def);
    }

    static String pick(String s, String def, String... ok) {
        if (s != null) for (String o : ok) if (o.equals(s)) return s;
        return def;
    }

    public static WxCfg fromMap(Map<String, String> m) {
        WxCfg c = new WxCfg();
        if (m == null) return c;
        String v;
        if ((v = m.get("style")) != null && v.matches("[a-z0-9_]{2,20}")) c.style = v;
        c.bgOn = flag(m.get("bgOn"), c.bgOn);
        c.bgColor = rgb(m.get("bgColor"), c.bgColor);
        c.bgAlpha = num(String.valueOf(m.get("bgAlpha")), c.bgAlpha, 0, 100);
        c.radius = num(String.valueOf(m.get("radius")), c.radius, 0, 50);
        c.color = rgb(m.get("color"), c.color);
        c.color2 = rgb(m.get("color2"), c.color2);
        c.size = num(String.valueOf(m.get("size")), c.size, 30, 250);
        c.size2 = num(String.valueOf(m.get("size2")), c.size2, 30, 250);
        c.font = pick(m.get("font"), c.font, "plex", "amiri", "serif", "light", "semi");
        c.bold = flag(m.get("bold"), c.bold);
        c.shadow = flag(m.get("shadow"), c.shadow);
        c.borderOn = flag(m.get("borderOn"), c.borderOn);
        c.borderColor = rgb(m.get("borderColor"), c.borderColor);
        c.borderW = num(String.valueOf(m.get("borderW")), c.borderW, 1, 40);
        c.lang = pick(m.get("lang"), c.lang, "auto", "ar", "en");
        c.nums = pick(m.get("nums"), c.nums, "auto", "latin", "indic");
        c.cal = pick(m.get("cal"), c.cal, "greg", "hijri");
        c.h24 = flag(m.get("h24"), c.h24);
        c.sec = flag(m.get("sec"), c.sec);
        c.dateOn = flag(m.get("dateOn"), c.dateOn);
        String dc = m.get("dateColor");
        c.dateColor = (dc == null || dc.isEmpty() || "auto".equals(dc)) ? -1 : rgb(dc, -1);
        c.dateSize = num(String.valueOf(m.get("dateSize")), c.dateSize, 30, 250);
        c.track = num(String.valueOf(m.get("track")), c.track, 0, 60);
        c.text = clip(m.get("text"), 300);
        c.author = clip(m.get("author"), 60);
        c.img = m.get("img") == null ? "" : m.get("img").replaceAll("[^A-Za-z0-9_.-]", "");
        c.imgZ = num(String.valueOf(m.get("imgZ")), c.imgZ, 100, 400);
        c.imgX = num(String.valueOf(m.get("imgX")), c.imgX, 0, 100);
        c.imgY = num(String.valueOf(m.get("imgY")), c.imgY, 0, 100);
        c.align = pick(m.get("align"), c.align, "c", "s", "e");
        c.pad = num(String.valueOf(m.get("pad")), c.pad, 0, 30);
        c.mFill = pick(m.get("mFill"), c.mFill, "cover", "blur", "color");
        c.mBtn = pick(m.get("mBtn"), c.mBtn, "circle", "square", "flat");
        c.mGlass = num(String.valueOf(m.get("mGlass")), c.mGlass, 0, 2);
        c.mFade = flag(m.get("mFade"), c.mFade);
        c.mKeep = flag(m.get("mKeep"), c.mKeep);
        c.mAdv = flag(m.get("mAdv"), c.mAdv);
        c.mMin = flag(m.get("mMin"), c.mMin);
        c.mLive = flag(m.get("mLive"), c.mLive);
        c.mVoice = flag(m.get("mVoice"), c.mVoice);
        c.mTS = num(String.valueOf(m.get("mTS")), c.mTS, 40, 200);
        c.mSS = num(String.valueOf(m.get("mSS")), c.mSS, 40, 200);
        c.glass = num(String.valueOf(m.get("glass")), c.glass, 0, 2);
        c.nPer = pick(m.get("nPer"), c.nPer, "day", "week", "month");
        c.nNet = pick(m.get("nNet"), c.nNet, "all", "mob", "wifi");
        return c;
    }

    static String clip(String s, int n) { return s == null ? "" : (s.length() > n ? s.substring(0, n) : s); }

    /** Styles that change every minute and therefore need the per-minute alarm. */
    public boolean needsMinuteTick() {
        return style.startsWith("clk_") || style.startsWith("dig_") || style.startsWith("pr_") || style.equals("sys_info") || style.equals("net_usage");
    }
}
