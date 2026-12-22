package healthcare.contract;

import java.util.Objects;

/**
 * 로그인처리결과: 로그인(인증) 요청의 처리 결과.
 *
 * <p>{@code success=true}이면 {@code authInfo}가 반드시 존재한다.
 * 인증 실패 시 {@code authInfo}는 없으며(null) 세션을 활성화하지 않는다.</p>
 */
public final class LoginOutcome {

    private final boolean success;
    private final AuthInfo authInfo;
    private final String message;

    private LoginOutcome(boolean success, AuthInfo authInfo, String message) {
        this.success = success;
        this.authInfo = authInfo;
        this.message = message;
    }

    /**
     * 로그인 성공 결과를 만든다.
     *
     * @param authInfo 발급된 인증정보(null 불가)
     * @return 성공 결과
     */
    public static LoginOutcome success(AuthInfo authInfo) {
        return new LoginOutcome(true, Objects.requireNonNull(authInfo, "authInfo"), "로그인에 성공했습니다.");
    }

    /**
     * 로그인 실패 결과를 만든다.
     *
     * @param message 실패 사유
     * @return 실패 결과(인증정보 없음)
     */
    public static LoginOutcome failure(String message) {
        return new LoginOutcome(false, null, message);
    }

    /**
     * 로그인 성공 여부를 돌려준다.
     *
     * @return 인증에 성공했으면 true
     */
    public boolean isSuccess() {
        return success;
    }

    /**
     * 인증정보를 돌려준다.
     *
     * @return 성공 시 인증정보, 실패 시 null
     */
    public AuthInfo getAuthInfo() {
        return authInfo;
    }

    /**
     * 안내 문구 또는 실패 사유를 돌려준다.
     *
     * @return 메시지
     */
    public String getMessage() {
        return message;
    }
}
