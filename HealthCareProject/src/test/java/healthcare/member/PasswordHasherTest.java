package healthcare.member;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link PasswordHasher} 단위 시험: 비밀번호를 평문으로 저장하지 않는다.
 */
@DisplayName("비밀번호 해시")
class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    @DisplayName("솔트는 16진수 32자이며 매번 다르다")
    void saltIsRandomHex() {
        String first = hasher.newSalt();
        String second = hasher.newSalt();

        assertTrue(first.matches("[0-9a-f]{32}"));
        assertTrue(second.matches("[0-9a-f]{32}"));
        assertNotEquals(first, second);
    }

    @Test
    @DisplayName("해시는 16진수 64자이며 평문과 다르다")
    void hashIsHexAndNotPlainText() {
        String hash = hasher.hash("health1234", hasher.newSalt());

        assertTrue(hash.matches("[0-9a-f]{64}"));
        assertFalse(hash.contains("health1234"));
    }

    @Test
    @DisplayName("같은 비밀번호와 솔트는 항상 같은 해시가 된다")
    void hashIsDeterministic() {
        String salt = hasher.newSalt();

        assertEquals(hasher.hash("health1234", salt), hasher.hash("health1234", salt));
    }

    @Test
    @DisplayName("솔트가 다르면 같은 비밀번호라도 해시가 다르다")
    void differentSaltGivesDifferentHash() {
        assertNotEquals(hasher.hash("health1234", hasher.newSalt()), hasher.hash("health1234", hasher.newSalt()));
    }

    @Test
    @DisplayName("올바른 비밀번호만 저장된 해시와 일치한다")
    void matchesOnlyCorrectPassword() {
        String salt = hasher.newSalt();
        String hash = hasher.hash("health1234", salt);

        assertTrue(hasher.matches("health1234", salt, hash));
        assertFalse(hasher.matches("health1235", salt, hash));
        assertFalse(hasher.matches("HEALTH1234", salt, hash));
        assertFalse(hasher.matches("health1234", hasher.newSalt(), hash));
    }

    @Test
    @DisplayName("값이 없으면 일치하지 않는 것으로 본다")
    void nullNeverMatches() {
        String salt = hasher.newSalt();
        String hash = hasher.hash("health1234", salt);

        assertFalse(hasher.matches(null, salt, hash));
        assertFalse(hasher.matches("health1234", null, hash));
        assertFalse(hasher.matches("health1234", salt, null));
    }
}
