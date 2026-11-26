package macroflow.auth;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PasswordHasherTest {
    private final PasswordHasher passwordHasher = new PasswordHasher();

    @Test
    void verifiesPasswordAndUsesUniqueSalt() {
        char[] password = "uma-senha-forte-123".toCharArray();
        String firstHash = passwordHasher.hash(password);
        String secondHash = passwordHasher.hash(password);

        assertTrue(passwordHasher.verify(password, firstHash));
        assertNotEquals(firstHash, secondHash);
    }

    @Test
    void rejectsWrongPasswordAndMalformedHash() {
        String hash = passwordHasher.hash("uma-senha-forte-123".toCharArray());

        assertFalse(passwordHasher.verify("senha-incorreta".toCharArray(), hash));
        assertFalse(passwordHasher.verify("qualquer-senha".toCharArray(), "plain-text"));
    }
}
