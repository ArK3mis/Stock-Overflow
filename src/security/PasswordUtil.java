package src.security;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * Salted PBKDF2-HMAC-SHA256 password hashing.
 *
 * Stored format:  pbkdf2_sha256$<iterations>$<salt base64>$<hash base64>
 * (about 90 characters, so users.password must be VARCHAR(255) or similar).
 */
public final class PasswordUtil {

    private static final String PREFIX = "pbkdf2_sha256";
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 600_000;
    private static final int MIN_ITERATIONS = 100_000;
    private static final int MAX_ITERATIONS = 5_000_000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static String dummyHash;

    private PasswordUtil() {}

    public static String hash(char[] password) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] key = derive(password, salt, ITERATIONS);
        return PREFIX + "$" + ITERATIONS + "$"
                + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(key);
    }

    public static boolean isHashed(String stored) {
        return stored != null && stored.startsWith(PREFIX + "$");
    }

    /** Verifies a password against a stored hash in constant time. */
    public static boolean verify(char[] password, String stored) {
        if (!isHashed(stored)) {
            return false;
        }
        try {
            String[] parts = stored.split("\\$");
            if (parts.length != 4) {
                return false;
            }
            int iterations = Integer.parseInt(parts[1]);
            if (iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS) {
                return false;
            }
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            byte[] actual = derive(password, salt, iterations);
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Compares against an OLD plaintext password (rows created before hashing was added).
     * Only used so existing accounts can log in once and be upgraded to a hash.
     */
    public static boolean legacyEquals(char[] password, String stored) {
        if (stored == null) {
            return false;
        }
        byte[] a = new String(password).getBytes(StandardCharsets.UTF_8);
        byte[] b = stored.getBytes(StandardCharsets.UTF_8);
        boolean result = MessageDigest.isEqual(a, b);
        Arrays.fill(a, (byte) 0);
        return result;
    }

    /** Burns the same time as a real check, so "unknown user" is not faster than "wrong password". */
    public static synchronized void verifyDummy(char[] password) {
        if (dummyHash == null) {
            dummyHash = hash("not-a-real-password".toCharArray());
        }
        verify(password, dummyHash);
    }

    private static byte[] derive(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, KEY_BITS);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password hashing is unavailable.", e);
        } finally {
            spec.clearPassword();
        }
    }
}
