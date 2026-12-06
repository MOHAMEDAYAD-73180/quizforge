package pl.vistula.quizforge.auth;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    void correctPasswordMatches() {
        String hash = hasher.hash("secret123");
        assertTrue(hash.startsWith("pbkdf2$"));
        assertTrue(hasher.matches("secret123", hash));
    }

    @Test
    void wrongPasswordDoesNotMatch() {
        assertTrue(!hasher.matches("secret124", hasher.hash("secret123")));
    }

    @Test
    void samePasswordGetsDifferentHashes() {
        assertTrue(!hasher.hash("secret123").equals(hasher.hash("secret123")), "salt must be random");
    }
}
