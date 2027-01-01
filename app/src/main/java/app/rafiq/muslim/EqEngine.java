package app.rafiq.muslim;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;

/**
 * The equaliser behind the media widget's equaliser button. It is attached to the global output mix (audio session 0), so it shapes
 * whatever the phone is playing: songs, videos, YouTube... The effect objects are kept in static fields (the effect stops when the
 * object is released) and the user's choice is saved, so it is applied again whenever the media service starts.
 * Some phones refuse a global effect; then {@link #available} is false and EqActivity offers the system equaliser instead.
 */
final class EqEngine {
    private static Equalizer eq;
    private static BassBoost bass;

    private static SharedPreferences p(Context c) { return WidgetData.prefs(c); }

    /** Creates the effects if needed. False when this phone does not allow an equaliser on the global mix. */
    static synchronized boolean available(Context c) {
        if (eq != null) return true;
        try {
            eq = new Equalizer(1000, 0);
            try { bass = new BassBoost(1000, 0); if (!bass.getStrengthSupported()) { bass.release(); bass = null; } } catch (Throwable t) { bass = null; }
            apply(c);
            return true;
        } catch (Throwable t) {
            eq = null;
            Diag.log(c, "EQ_INIT", String.valueOf(t));
            return false;
        }
    }

    /** Puts the saved settings on the effects (called when the effects are created and when the media service starts). */
    static synchronized void restore(Context c) {
        if (!enabled(c)) return; // never create an effect nobody asked for
        available(c);
    }

    private static void apply(Context c) {
        try {
            if (eq == null) return;
            boolean on = enabled(c);
            short n = eq.getNumberOfBands();
            short[] r = eq.getBandLevelRange();
            for (short i = 0; i < n; i++) {
                int v = p(c).getInt("eq_b" + i, 0);
                eq.setBandLevel(i, (short) Math.max(r[0], Math.min(r[1], v)));
            }
            eq.setEnabled(on);
            if (bass != null) { bass.setStrength((short) p(c).getInt("eq_bass", 0)); bass.setEnabled(on && p(c).getInt("eq_bass", 0) > 0); }
        } catch (Throwable t) { Diag.log(c, "EQ_APPLY", String.valueOf(t)); }
    }

    static boolean enabled(Context c) { return p(c).getBoolean("eq_on", false); }

    static synchronized void setEnabled(Context c, boolean on) {
        p(c).edit().putBoolean("eq_on", on).apply();
        if (on) available(c);
        apply(c);
    }

    static synchronized int bands() { return eq == null ? 0 : eq.getNumberOfBands(); }

    /** Lowest and highest level of a band, in millibel. */
    static synchronized short[] range() { return eq == null ? new short[]{-1500, 1500} : eq.getBandLevelRange(); }

    /** Centre frequency of a band in Hz. */
    static synchronized int freq(int band) { return eq == null ? 0 : eq.getCenterFreq((short) band) / 1000; }

    static int level(Context c, int band) { return p(c).getInt("eq_b" + band, 0); }

    static synchronized void setLevel(Context c, int band, int mb) {
        p(c).edit().putInt("eq_b" + band, mb).putInt("eq_preset", -1).apply();
        apply(c);
    }

    static synchronized int presets() { return eq == null ? 0 : eq.getNumberOfPresets(); }

    static synchronized String presetName(int i) { return eq == null ? "" : eq.getPresetName((short) i); }

    static int preset(Context c) { return p(c).getInt("eq_preset", -1); }

    /** Uses one of the phone's own presets and stores the band levels it sets, so the sliders can show them. */
    static synchronized void usePreset(Context c, int i) {
        try {
            if (eq == null) return;
            eq.usePreset((short) i);
            SharedPreferences.Editor e = p(c).edit();
            for (short b = 0; b < eq.getNumberOfBands(); b++) e.putInt("eq_b" + b, eq.getBandLevel(b));
            e.putInt("eq_preset", i).apply();
            apply(c);
        } catch (Throwable t) { Diag.log(c, "EQ_PRESET", String.valueOf(t)); }
    }

    static synchronized boolean hasBass() { return bass != null; }

    static int bass(Context c) { return p(c).getInt("eq_bass", 0); }

    static synchronized void setBass(Context c, int strength) {
        p(c).edit().putInt("eq_bass", strength).apply();
        apply(c);
    }

    /** Back to flat. */
    static synchronized void reset(Context c) {
        SharedPreferences.Editor e = p(c).edit();
        for (int b = 0; b < 12; b++) e.putInt("eq_b" + b, 0);
        e.putInt("eq_bass", 0).putInt("eq_preset", -1).apply();
        apply(c);
    }
}
