package healthcare.contract;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 인증정보: 회원 DB 서비스의 인증 성공 응답.
 *
 * <p>로그인에 성공한 사용자 아이디, 발급된 인증 정보와 만료 시각을 담는다.
 * {@code expiresAt}이 없으면(null) 세션의 유효성은 서비스 정책으로 판단한다.</p>
 */
public final class AuthInfo {

    private final String userId;
    private final AuthCredential credential;
    private final LocalDateTime expiresAt;

    /**
     * 인증정보를 생성한다.
     *
     * @param userId     로그인한 사용자 아이디
     * @param credential 발급된 인증 정보
     * @param expiresAt  만료 시각(없으면 null)
     */
    public AuthInfo(String userId, AuthCredential credential, LocalDateTime expiresAt) {
        this.userId = Objects.requireNonNull(userId, "userId");
        this.credential = Objects.requireNonNull(credential, "credential");
        this.expiresAt = expiresAt;
    }

    /**
     * 사용자 아이디를 돌려준다.
     *
     * @return 사용자 아이디
     */
    public String getUserId() {
        return userId;
    }

    /**
     * 발급된 인증 정보를 돌려준다.
     *
     * @return 인증 정보
     */
    public AuthCredential getCredential() {
        return credential;
    }

    /**
     * 만료 시각을 돌려준다.
     *
     * @return 만료 시각(미제공이면 null)
     */
    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }
}
