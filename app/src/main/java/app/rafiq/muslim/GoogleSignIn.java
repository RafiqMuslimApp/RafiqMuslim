package app.rafiq.muslim;

import android.app.Activity;
import android.os.CancellationSignal;
import android.util.Base64;

import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.GetCredentialInterruptedException;
import androidx.credentials.exceptions.NoCredentialException;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Native "Sign in with Google" through Android Credential Manager.
 * The Google ID token is handed to {@link SupabaseAuth} (op "google_signin"), which exchanges it with Supabase Auth.
 * Nothing here is reachable from the WebView, and no token is ever returned to JavaScript.
 * A fresh random nonce protects every attempt: Google receives its SHA-256 hash, Supabase receives the raw value.
 */
final class GoogleSignIn {
    /** Always called on the main thread. On success {@code error} is null; otherwise {@code idToken} is null. */
    interface Callback { void onResult(String idToken, String rawNonce, String error); }

    private static final AtomicBoolean RUNNING = new AtomicBoolean(false);

    private GoogleSignIn() { }

    /** The web client ID from res/values/google_signin.xml, or null while it is still empty / malformed. */
    static String webClientId(Activity activity) {
        try {
            String id = activity.getString(R.string.google_web_client_id).trim();
            return id.matches("[0-9]{6,}-[a-z0-9]{8,}\\.apps\\.googleusercontent\\.com") ? id : null;
        } catch (Throwable e) { return null; }
    }

    static boolean isConfigured(Activity activity) { return webClientId(activity) != null; }

    static void start(final Activity activity, final Callback callback) {
        final String clientId = webClientId(activity);
        if (clientId == null) { callback.onResult(null, null, "google_not_configured"); return; }
        if (activity.isFinishing() || activity.isDestroyed()) { callback.onResult(null, null, "google_failed"); return; }
        if (!RUNNING.compareAndSet(false, true)) return; // one attempt at a time
        final String rawNonce, hashedNonce;
        try { rawNonce = newNonce(); hashedNonce = sha256Hex(rawNonce); }
        catch (Exception e) { RUNNING.set(false); callback.onResult(null, null, "google_failed"); return; }
        try {
            CredentialManager manager = CredentialManager.create(activity);
            GetSignInWithGoogleOption option = new GetSignInWithGoogleOption.Builder(clientId).setNonce(hashedNonce).build();
            GetCredentialRequest request = new GetCredentialRequest.Builder().addCredentialOption(option).build();
            manager.getCredentialAsync(activity, request, new CancellationSignal(), ContextCompat.getMainExecutor(activity),
                    new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                        @Override public void onResult(GetCredentialResponse response) {
                            RUNNING.set(false);
                            String token = null;
                            try {
                                Credential credential = response.getCredential();
                                if (credential instanceof CustomCredential
                                        && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
                                    token = GoogleIdTokenCredential.createFrom(((CustomCredential) credential).getData()).getIdToken();
                                }
                            } catch (Exception ignored) { token = null; }
                            if (token == null || token.isEmpty()) callback.onResult(null, null, "google_failed");
                            else callback.onResult(token, rawNonce, null);
                        }
                        @Override public void onError(GetCredentialException e) {
                            RUNNING.set(false);
                            callback.onResult(null, null, errorCode(e));
                        }
                    });
        } catch (Throwable t) {
            RUNNING.set(false);
            callback.onResult(null, null, "google_unavailable");
        }
    }

    /** Forget the "signed in with Google" state on this phone (called on sign-out), so the next attempt starts clean. */
    static void clearState(Activity activity) {
        try {
            CredentialManager.create(activity).clearCredentialStateAsync(new ClearCredentialStateRequest(), new CancellationSignal(),
                    ContextCompat.getMainExecutor(activity), new CredentialManagerCallback<Void, ClearCredentialException>() {
                        @Override public void onResult(Void result) { }
                        @Override public void onError(ClearCredentialException e) { }
                    });
        } catch (Throwable ignored) { }
    }

    private static String errorCode(GetCredentialException e) {
        if (e instanceof GetCredentialCancellationException) return "google_cancelled";
        if (e instanceof NoCredentialException) return "google_unavailable"; // no Google account on the phone, or Google Play services missing
        if (e instanceof GetCredentialInterruptedException) return "google_failed";
        return "google_failed";
    }

    private static String newNonce() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.encodeToString(bytes, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
    }

    private static String sha256Hex(String value) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder out = new StringBuilder(digest.length * 2);
        for (byte b : digest) out.append(String.format(java.util.Locale.ROOT, "%02x", b));
        return out.toString();
    }
}
