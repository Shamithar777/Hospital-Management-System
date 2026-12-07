package hospital.security;

import org.mindrot.jbcrypt.BCrypt;

/**
 * BCrypt password hashing utility. Never stores or compares plaintext passwords.
 */
public final class PasswordHasher {
    private static final int WORK_FACTOR = 10;

    private PasswordHasher() {}

    public static String hash(String plainPassword) {
        if (plainPassword == null || plainPassword.isEmpty()) {
            throw new IllegalArgumentException("Password cannot be empty");
        }
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt(WORK_FACTOR));
    }

    public static boolean verify(String plainPassword, String hashedPassword) {
        if (plainPassword == null || hashedPassword == null || hashedPassword.isEmpty()) {
            return false;
        }
        try {
            return BCrypt.checkpw(plainPassword, hashedPassword);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
