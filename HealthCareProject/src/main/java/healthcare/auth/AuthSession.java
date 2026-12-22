package healthcare.auth;

import healthcare.contract.AuthCredential;
import healthcare.contract.AuthInfo;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 인증세션: 현재 앱에 로그인한 사용자의 인증 상태.
 *
 * <p>영속 DB 엔티티가 아니라 앱이 실행되는 동안만 메모리에 유지되는 상태다.
 * 로그인 성공 응답을 받았을 때만 활성화되고, 로그아웃·인증 실패·만료 시 정리된다.</p>
 */
public final class AuthSession {

    private final Clock clock;
    private String userId;
    private AuthCredential credential;
    private LocalDateTime expiresAt;

    /**
     * 시스템 시계를 사용하는 빈 세션을 생성한다.
     */
    public AuthSession() {
        this(Clock.systemDefaultZone());
    }

    /**
     * 지정한 시계를 사용하는 빈 세션을 생성한다(시험용).
     *
     * @param clock 현재 시각을 제공하는 시계
     */
    public AuthSession(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * 세션이 유효한지 확인한다.
     *
     * @return 인증 정보가 있고 만료 시각이 지나지 않았으면 true
     */
    public synchronized boolean isValid() {
        if (credential == null) {
            return false;
        }
        return expiresAt == null || LocalDateTime.now(clock).isBefore(expiresAt);
    }

    /**
     * 인증정보로 세션을 활성화한다.
     *
     * @param authInfo 회원 서비스의 인증 성공 응답
     */
    public synchronized void activate(AuthInfo authInfo) {
        Objects.requireNonNull(authInfo, "authInfo");
        this.userId = authInfo.getUserId();
        this.credential = authInfo.getCredential();
        this.expiresAt = authInfo.getExpiresAt();
    }

    /**
     * 세션을 정리한다(로그아웃·인증 실패·인증 거부).
     */
    public synchronized void clear() {
        this.userId = null;
        this.credential = null;
        this.expiresAt = null;
    }

    /**
     * 로그인한 사용자 아이디를 돌려준다.
     *
     * @return 사용자 아이디, 로그인 전이면 null
     */
    public synchronized String getUserId() {
        return userId;
    }

    /**
     * 인증 정보를 돌려준다.
     *
     * @return 인증 정보, 로그인 전이면 null
     */
    public synchronized AuthCredential getCredential() {
        return credential;
    }

    /**
     * 만료 시각을 돌려준다.
     *
     * @return 만료 시각, 없으면 null
     */
    public synchronized LocalDateTime getExpiresAt() {
        return expiresAt;
    }
}
