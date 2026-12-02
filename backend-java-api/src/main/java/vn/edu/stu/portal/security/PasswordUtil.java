package vn.edu.stu.portal.security;

import org.mindrot.jbcrypt.BCrypt;

/**
 * BCrypt password & OTP hashing/verification utility (NFR-01, BR-01).
 * Uses cost 10 ($2a$10$) compatible with seeded SQL Server hashes.
 */
public final class PasswordUtil {

    private static final int BCRYPT_ROUNDS = 10;

    private PasswordUtil() {
    }

    public static String hash(String plainText) {
        if (plainText == null || plainText.isEmpty()) {
            throw new IllegalArgumentException("Plain text cannot be null or empty");
        }
        return BCrypt.hashpw(plainText, BCrypt.gensalt(BCRYPT_ROUNDS));
    }

    public static boolean verify(String plainText, String hashed) {
        if (plainText == null || hashed == null || hashed.isBlank()) {
            return false;
        }
        try {
            return BCrypt.checkpw(plainText, hashed);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
