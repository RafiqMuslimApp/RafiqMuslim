package app.rafiq.muslim;

import android.annotation.TargetApi;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;

/**
 * Optional "unlock the app with fingerprint / face / screen lock". Local only: no server, no secrets.
 * The flag lives in its own private preferences file (excluded from backup) and is switched off automatically
 * when the phone has no screen lock any more, so a person can never be locked out of the app.
 * Needs Android 10+ (the system prompt that accepts both biometrics and the screen lock).
 */
final class AppLock {
    private static final String PREFS = "rafiq_applock", KEY = "on", MODE_KEY = "mode";
    /** Which sensor the person picked. "any" = fingerprint or face (whatever the phone offers) + screen lock as backup. */
    static final String MODE_ANY = "any", MODE_FINGER = "finger", MODE_FACE = "face", MODE_BOTH = "both";
    private AppLock() { }

    interface Result { void done(boolean ok, String message); }

    static boolean enabled(Context c) { return c.getSharedPreferences(PREFS, 0).getBoolean(KEY, false); }
    static void setEnabled(Context c, boolean on) { c.getSharedPreferences(PREFS, 0).edit().putBoolean(KEY, on).apply(); }

    /** Face unlock was removed from the app: the lock is always "fingerprint only" (effectiveMode falls back to the phone's own prompt if no fingerprint can be used). */
    static String mode(Context c) { return MODE_FINGER; }
    static void setMode(Context c, String m) {
        c.getSharedPreferences(PREFS, 0).edit().putString(MODE_KEY, MODE_FINGER.equals(m) || MODE_FACE.equals(m) || MODE_BOTH.equals(m) ? m : MODE_ANY).apply();
    }

    static boolean hasFinger(Context c) {
        try { return c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_FINGERPRINT); } catch (Throwable t) { return false; }
    }
    static boolean hasFace(Context c) {
        try { return Build.VERSION.SDK_INT >= 29 && c.getPackageManager().hasSystemFeature("android.hardware.biometrics.face"); } catch (Throwable t) { return false; }
    }
    /** The "fingerprint only / face only" choice is offered only when the phone has both sensors (Android 11+ for the strength filter). */
    static boolean canChooseMode(Context c) { return Build.VERSION.SDK_INT >= 30 && hasFinger(c) && hasFace(c); }

    /** True when this mode can really be used right now (sensor exists and something of that kind is enrolled). */
    @TargetApi(30)
    private static boolean usable(Context c, String m) {
        if (MODE_ANY.equals(m)) return true;
        try {
            if (Build.VERSION.SDK_INT < 30) return false;
            BiometricManager bm = c.getSystemService(BiometricManager.class);
            if (bm == null) return false;
            if (MODE_BOTH.equals(m)) return hasFinger(c) && hasFace(c)
                    && bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
                    && bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS;
            if (MODE_FINGER.equals(m)) return hasFinger(c) && bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS;
            return hasFace(c) && bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS;
        } catch (Throwable t) { return false; }
    }
    /** The saved choice, or "any" when that sensor is gone / not enrolled any more, so a person is never locked out. */
    static String effectiveMode(Context c) { String m = mode(c); return usable(c, m) ? m : MODE_ANY; }

    /** True when the system can authenticate this person: Android 10+ and a screen lock / biometric is set up. */
    static boolean available(Context c) {
        if (Build.VERSION.SDK_INT < 29) return false;
        try {
            KeyguardManager km = (KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
            return km != null && km.isDeviceSecure();
        } catch (Throwable t) { return false; }
    }

    /** Shows the system prompt (biometric or screen-lock fallback). Calls back once, on the main thread. */
    @TargetApi(29)
    @SuppressWarnings("deprecation")
    static void authenticate(Activity a, String title, String subtitle, final Result r) { authenticate(a, title, subtitle, effectiveMode(a), r); }

    /** "Fingerprint AND face": two system prompts one after the other. Step 1 asks for a STRONG biometric (the fingerprint on nearly every phone),
     *  step 2 for any enrolled biometric (the face). Android does not let an app force a specific sensor, so this is the closest the system allows.
     *  The screen lock is offered only on step 1 (so a person whose sensor stops working can still get in); step 2 has a "Skip face" button for anyone who does not want face unlock. */
    @TargetApi(30)
    private static void authenticateBoth(final Activity a, final String title, final String subtitle, final Result r) {
        final boolean[] cred = {false};
        step(a, title, subtitle, BiometricManager.Authenticators.BIOMETRIC_STRONG | BiometricManager.Authenticators.DEVICE_CREDENTIAL, cred, false, new Result() {
            @Override public void done(boolean ok, String message) {
                if (!ok) { r.done(false, message); return; }
                if (cred[0]) { r.done(true, null); return; } // screen lock in step 1 is the emergency way in: no second step
                if (!a.isFinishing()) a.getWindow().getDecorView().postDelayed(new Runnable() { @Override public void run() {
                    step(a, title, subtitle, BiometricManager.Authenticators.BIOMETRIC_WEAK, null, true, r);
                } }, 350);
            }
        });
    }

    @TargetApi(30)
    @SuppressWarnings("deprecation")
    private static void step(Activity a, String title, String subtitle, int authenticators, final boolean[] usedCred, final boolean canSkip, final Result r) {
        final boolean[] finished = {false};
        try {
            BiometricPrompt.Builder b = new BiometricPrompt.Builder(a).setTitle(title);
            if (subtitle != null) b.setSubtitle(subtitle);
            b.setAllowedAuthenticators(authenticators);
            if ((authenticators & BiometricManager.Authenticators.DEVICE_CREDENTIAL) == 0) {
                // second step (face): the person may skip it and get in with the fingerprint alone
                final boolean en = !"ar".equals(java.util.Locale.getDefault().getLanguage());
                b.setNegativeButton(canSkip ? (en ? "Skip face" : "تخطي الوجه") : a.getString(android.R.string.cancel), a.getMainExecutor(), (d, w) -> {
                    if (canSkip && !finished[0]) { finished[0] = true; r.done(true, null); }
                });
            }
            b.build().authenticate(new CancellationSignal(), a.getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                    if (finished[0]) return; finished[0] = true;
                    try { if (usedCred != null) usedCred[0] = result.getAuthenticationType() == BiometricPrompt.AUTHENTICATION_RESULT_TYPE_DEVICE_CREDENTIAL; } catch (Throwable ignored) { }
                    r.done(true, null);
                }
                @Override public void onAuthenticationError(int code, CharSequence msg) { if (finished[0]) return; finished[0] = true; r.done(false, msg == null ? "" : msg.toString()); }
            });
        } catch (Throwable t) { if (!finished[0]) { finished[0] = true; r.done(false, ""); } }
    }

    @TargetApi(29)
    @SuppressWarnings("deprecation")
    static void authenticate(Activity a, String title, String subtitle, String mode, final Result r) {
        final String m = usable(a, mode) ? mode : MODE_ANY;
        if (MODE_BOTH.equals(m) && Build.VERSION.SDK_INT >= 30) { authenticateBoth(a, title, subtitle, r); return; }
        final boolean[] finished = {false};
        try {
            BiometricPrompt.Builder b = new BiometricPrompt.Builder(a).setTitle(title);
            if (subtitle != null) b.setSubtitle(subtitle);
            if (Build.VERSION.SDK_INT >= 30) {
                // fingerprint-only asks for a STRONG biometric (fingerprint on nearly every phone; face unlock is usually "weak");
                // face and "any" accept every enrolled biometric. The screen lock stays as the backup in all modes.
                int strength = MODE_FINGER.equals(m) ? BiometricManager.Authenticators.BIOMETRIC_STRONG : BiometricManager.Authenticators.BIOMETRIC_WEAK;
                b.setAllowedAuthenticators(strength | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
            } else {
                b.setDeviceCredentialAllowed(true);
            }
            BiometricPrompt prompt = b.build();
            prompt.authenticate(new CancellationSignal(), a.getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                    if (finished[0]) return; finished[0] = true; r.done(true, null);
                }
                @Override public void onAuthenticationError(int code, CharSequence msg) {
                    if (finished[0]) return; finished[0] = true; r.done(false, msg == null ? "" : msg.toString());
                }
            });
        } catch (Throwable t) {
            if (!finished[0]) { finished[0] = true; r.done(false, ""); }
        }
    }
}
