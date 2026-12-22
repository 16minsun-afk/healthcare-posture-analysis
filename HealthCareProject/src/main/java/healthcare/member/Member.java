package healthcare.member;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 회원: member 테이블의 한 행.
 *
 * <p>비밀번호는 평문으로 저장하지 않고 솔트와 해시만 보관한다.</p>
 */
public final class Member {

    private final String memberId;
    private final String passwordHash;
    private final String salt;
    private final LocalDateTime createdAt;

    /**
     * 회원을 생성한다.
     *
     * @param memberId     회원 아이디(기본 키)
     * @param passwordHash 비밀번호 해시(16진수 64자)
     * @param salt         솔트(16진수 32자)
     * @param createdAt    가입 일시
     */
    public Member(String memberId, String passwordHash, String salt, LocalDateTime createdAt) {
        this.memberId = Objects.requireNonNull(memberId, "memberId");
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
        this.salt = Objects.requireNonNull(salt, "salt");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    /**
     * 회원 아이디를 돌려준다.
     *
     * @return 회원 아이디
     */
    public String getMemberId() {
        return memberId;
    }

    /**
     * 비밀번호 해시를 돌려준다.
     *
     * @return 16진수 해시
     */
    public String getPasswordHash() {
        return passwordHash;
    }

    /**
     * 솔트를 돌려준다.
     *
     * @return 16진수 솔트
     */
    public String getSalt() {
        return salt;
    }

    /**
     * 가입 일시를 돌려준다.
     *
     * @return 가입 일시
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
