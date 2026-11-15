import java.security.SecureRandom;
import java.util.Base64;

public class SecretGenerator {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    /**
     * Generates a 512-bit JWT signing secret.
     */
    public static String generateJwtSecret() {
        return generateSecret(64);
    }

    /**
     * Generates a 256-bit password pepper.
     */
    public static String generatePasswordPepper() {
        return generateSecret(32);
    }

    /**
     * Generates a cryptographically secure random secret.
     *
     * @param byteLength number of random bytes
     * @return URL-safe Base64 encoded secret
     */
    private static String generateSecret(int byteLength) {
        byte[] randomBytes = new byte[byteLength];
        SECURE_RANDOM.nextBytes(randomBytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);
    }

    public static void main(String[] args) {
        System.out.println("JWT_SECRET=" + generateJwtSecret());
        System.out.println("PASSWORD_PEPPER=" + generatePasswordPepper());
    }
}