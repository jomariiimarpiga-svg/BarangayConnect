package com.barangayconnect.security;

import org.mindrot.jbcrypt.BCrypt;

import java.util.logging.Logger;

/**
 * Hashes and verifies passwords with BCrypt.
 *
 * <p>BCrypt adds a random salt to every hash and is intentionally slow,
 * which makes stolen hashes very expensive to crack. The salt is stored
 * inside the 60-character hash string, so no separate salt column is needed.</p>
 */
public final class PasswordHasher {

    private static final Logger LOGGER = Logger.getLogger(PasswordHasher.class.getName());

    /** Cost factor 10 = 2^10 hashing rounds; a common balance of speed and safety. */
    private static final int WORK_FACTOR = 10;

    private PasswordHasher() {
    }

    /**
     * Creates a salted BCrypt hash for storage in the database.
     *
     * @param plainPassword the password typed by the user
     * @return a 60-character BCrypt hash
     */
    public static String hash(String plainPassword) {
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt(WORK_FACTOR));
    }

    /**
     * Checks a typed password against a stored hash.
     *
     * @param plainPassword the password typed by the user
     * @param storedHash    the hash from the database
     * @return {@code true} if the password is correct
     */
    public static boolean matches(String plainPassword, String storedHash) {
        if (plainPassword == null || storedHash == null) {
            return false;
        }
        try {
            return BCrypt.checkpw(plainPassword, storedHash);
        } catch (IllegalArgumentException e) {
            // A damaged or non-BCrypt value in the database must never let the user in.
            LOGGER.warning("Stored password hash has an invalid format.");
            return false;
        }
    }
}
