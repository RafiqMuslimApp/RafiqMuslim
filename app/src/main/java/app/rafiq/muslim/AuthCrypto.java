package app.rafiq.muslim;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyStore;
import java.security.UnrecoverableKeyException;
import java.util.Arrays;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** AES-256-GCM storage encryption backed by a non-exportable Android Keystore key. */
final class AuthCrypto {
    private static final String ANDROID_KEY_STORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "rafiq.muslim.auth.session.v1";
    private static final int FORMAT_VERSION = 1;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final Object KEY_LOCK = new Object();

    enum DecryptStatus { OK, KEY_MISSING, KEY_UNAVAILABLE, INVALID }

    static final class DecryptResult {
        final DecryptStatus status;
        final byte[] plaintext;
        private DecryptResult(DecryptStatus status, byte[] plaintext) {
            this.status = status;
            this.plaintext = plaintext;
        }
        static DecryptResult of(DecryptStatus status, byte[] plaintext) {
            return new DecryptResult(status, plaintext);
        }
    }

    private AuthCrypto() { }

    static String encrypt(String entryName, byte[] plaintext) throws GeneralSecurityException {
        if (entryName == null || entryName.isEmpty() || plaintext == null) {
            throw new GeneralSecurityException("invalid_input");
        }
        SecretKey key = getOrCreateKey();
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        cipher.updateAAD(entryName.getBytes(StandardCharsets.UTF_8));
        byte[] iv = cipher.getIV();
        if (iv == null || iv.length != IV_BYTES) throw new GeneralSecurityException("invalid_iv");
        byte[] encrypted = cipher.doFinal(plaintext);
        ByteArrayOutputStream out = new ByteArrayOutputStream(2 + iv.length + encrypted.length);
        out.write(FORMAT_VERSION);
        out.write(iv.length);
        out.write(iv, 0, iv.length);
        out.write(encrypted, 0, encrypted.length);
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
    }

    static DecryptResult decrypt(String entryName, String encoded) {
        if (entryName == null || entryName.isEmpty() || encoded == null || encoded.isEmpty()) {
            return DecryptResult.of(DecryptStatus.INVALID, null);
        }
        final byte[] packed;
        try {
            packed = Base64.decode(encoded, Base64.NO_WRAP);
        } catch (IllegalArgumentException e) {
            return DecryptResult.of(DecryptStatus.INVALID, null);
        }
        if (packed.length < 2 + IV_BYTES + 16 || packed.length > 16 * 1024
                || (packed[0] & 0xff) != FORMAT_VERSION || (packed[1] & 0xff) != IV_BYTES) {
            Arrays.fill(packed, (byte) 0);
            return DecryptResult.of(DecryptStatus.INVALID, null);
        }
        byte[] iv = Arrays.copyOfRange(packed, 2, 2 + IV_BYTES);
        byte[] encrypted = Arrays.copyOfRange(packed, 2 + IV_BYTES, packed.length);
        Arrays.fill(packed, (byte) 0);
        SecretKey key;
        try {
            key = getExistingKey();
            if (key == null) return DecryptResult.of(DecryptStatus.KEY_MISSING, null);
        } catch (UnrecoverableKeyException e) {
            return DecryptResult.of(DecryptStatus.KEY_UNAVAILABLE, null);
        } catch (Exception e) {
            return DecryptResult.of(DecryptStatus.KEY_UNAVAILABLE, null);
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(entryName.getBytes(StandardCharsets.UTF_8));
            byte[] plain = cipher.doFinal(encrypted);
            return DecryptResult.of(DecryptStatus.OK, plain);
        } catch (AEADBadTagException e) {
            return DecryptResult.of(DecryptStatus.INVALID, null);
        } catch (GeneralSecurityException e) {
            return DecryptResult.of(DecryptStatus.KEY_UNAVAILABLE, null);
        } finally {
            Arrays.fill(iv, (byte) 0);
            Arrays.fill(encrypted, (byte) 0);
        }
    }

    private static SecretKey getOrCreateKey() throws GeneralSecurityException {
        synchronized (KEY_LOCK) {
            try {
                KeyStore store = KeyStore.getInstance(ANDROID_KEY_STORE);
                store.load(null);
                Key existing = store.getKey(KEY_ALIAS, null);
                if (existing instanceof SecretKey) return (SecretKey) existing;
                if (store.containsAlias(KEY_ALIAS)) throw new GeneralSecurityException("invalid_keystore_key");
                KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE);
                KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                        KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                        .setKeySize(256)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setRandomizedEncryptionRequired(true)
                        .build();
                generator.init(spec);
                return generator.generateKey();
            } catch (GeneralSecurityException e) {
                throw e;
            } catch (Exception e) {
                throw new GeneralSecurityException("keystore_unavailable", e);
            }
        }
    }

    private static SecretKey getExistingKey() throws Exception {
        synchronized (KEY_LOCK) {
            KeyStore store = KeyStore.getInstance(ANDROID_KEY_STORE);
            store.load(null);
            if (!store.containsAlias(KEY_ALIAS)) return null;
            Key key = store.getKey(KEY_ALIAS, null);
            if (key instanceof SecretKey) return (SecretKey) key;
            // The alias exists but Android returned no key: treat this as a transient/unavailable key,
            // not as proof that the encrypted refresh token is corrupt or should be deleted.
            if (key == null) throw new GeneralSecurityException("keystore_key_unavailable");
            throw new GeneralSecurityException("invalid_keystore_key");
        }
    }
}
