package healthcare.member;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Objects;

/**
 * 비밀번호 해시기: 비밀번호를 평문으로 저장하지 않기 위한 단방향 해시.
 *
 * <p>PBKDF2WithHmacSHA256, 반복 {@value #ITERATIONS}회, 256비트 결과를 16진수 문자열로 다룬다.
 * 회원마다 다른 솔트를 사용하므로 같은 비밀번호라도 해시가 다르다.</p>
 */
public final class PasswordHasher {

    /** 해시 알고리즘 이름. */
    public static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    /** 반복 횟수. */
    public static final int ITERATIONS = 10_000;
    /** 해시 길이(비트). */
    public static final int KEY_LENGTH_BITS = 256;
    /** 솔트 길이(바이트). 16진수로는 32자. */
    public static final int SALT_BYTES = 16;

    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private final SecureRandom random = new SecureRandom();

    /**
     * 새 솔트를 만든다.
     *
     * @return 무작위 16바이트의 16진수 문자열(32자)
     */
    public String newSalt() {
        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);
        return toHex(salt);
    }

    /**
     * 비밀번호와 솔트로 해시를 계산한다.
     *
     * @param password 비밀번호 평문
     * @param salt     16진수 솔트
     * @return 16진수 해시(64자)
     * @throws IllegalStateException 실행 환경이 알고리즘을 지원하지 않는 경우
     */
    public String hash(String password, String salt) {
        Objects.requireNonNull(password, "password");
        Objects.requireNonNull(salt, "salt");
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt.getBytes(StandardCharsets.UTF_8),
                ITERATIONS, KEY_LENGTH_BITS);
        try {
            return toHex(SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("비밀번호 해시를 계산할 수 없습니다.", e);
        } finally {
            spec.clearPassword();
        }
    }

    /**
     * 입력한 비밀번호가 저장된 해시와 일치하는지 확인한다.
     *
     * <p>비교 시간으로 정보를 유추하지 못하도록 상수 시간 비교를 사용한다.</p>
     *
     * @param password     입력한 비밀번호
     * @param salt         저장된 솔트
     * @param expectedHash 저장된 해시
     * @return 일치하면 true
     */
    public boolean matches(String password, String salt, String expectedHash) {
        if (password == null || salt == null || expectedHash == null) {
            return false;
        }
        byte[] actual = hash(password, salt).getBytes(StandardCharsets.UTF_8);
        byte[] expected = expectedHash.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(actual, expected);
    }

    private static String toHex(byte[] bytes) {
        char[] chars = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            chars[i * 2] = HEX[(bytes[i] >> 4) & 0x0F];
            chars[i * 2 + 1] = HEX[bytes[i] & 0x0F];
        }
        return new String(chars);
    }
}
