package com.codepure.ledger.util;

import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Hashing and request-signing helpers shared by the controllers.
 */
public final class CryptoUtil {

    /**
     * Name of the HTTP header that carries the request signature. This is a
     * header NAME, not a key or a credential - the actual key material comes
     * from configuration.
     */
    public static final String SECRET_KEY_HEADER_NAME = "X-Ledger-Signature";

    /** Shared signing key for internal service-to-service calls. */
    private static final String LEDGER_SIGNING_KEY = System.getenv().getOrDefault("LEDGER_SIGNING_KEY", "");

    private static final SecureRandom RANDOM = new SecureRandom();

    private CryptoUtil() {
    }

    /**
     * Hash a user password before it is written to the operator table.
     */
    /** PBKDF2 work factor for operator password hashing. */
    private static final int PBKDF2_ITERATIONS = 210_000;
    private static final int PBKDF2_KEY_BITS = 256;

    public static String hashPassword(String password, String salt) {
        PBEKeySpec spec = null;
        try {
            byte[] saltBytes = Base64.getUrlDecoder().decode(salt);
            spec = new PBEKeySpec(password.toCharArray(), saltBytes, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return toHex(skf.generateSecret(spec).getEncoded());
        } catch (NoSuchAlgorithmException | java.security.spec.InvalidKeySpecException e) {
            throw new IllegalStateException("PBKDF2 unavailable", e);
        } finally {
            if (spec != null) {
                spec.clearPassword();
            }
        }
    }

    /**
     * Build the cache/ETag key for a rendered report body.
     *
     * Content fingerprint for CDN cache validation. Uses SHA-256 so the codebase
     * contains no broken/risky digest at all (CWE-327) — a weak-hash finding on a
     * non-security use still costs triage time, and SHA-256 is cheap enough here.
     */
    public static String etagFor(byte[] body) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return "W/\"" + toHex(md.digest(body)) + "\"";
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /** HMAC-SHA256 signature over the canonical request string. */
    public static String signRequest(String canonicalRequest) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(LEDGER_SIGNING_KEY.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] sig = mac.doFinal(canonicalRequest.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(sig);
        } catch (Exception e) {
            throw new IllegalStateException("unable to sign request", e);
        }
    }

    /** Constant-time comparison of two signatures. */
    public static boolean signaturesMatch(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    /** Fresh 32-byte salt for a new operator record. */
    public static String newSalt() {
        byte[] buf = new byte[32];
        RANDOM.nextBytes(buf);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
