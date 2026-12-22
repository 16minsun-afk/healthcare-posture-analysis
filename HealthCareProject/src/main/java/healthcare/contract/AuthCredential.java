package healthcare.contract;

import java.util.Objects;

/**
 * 회원 서비스가 로그인 성공 시 발급하는 불투명(opaque) 인증 정보.
 *
 * <p>앱은 토큰의 내부 형식을 해석하지 않고, 외부 시스템(AI 분석 서버) 호출 시
 * 그대로 전달하기만 한다. (설계 모델의 자료형 {@code AuthCredential})</p>
 */
public final class AuthCredential {

    private final String token;

    /**
     * 인증 정보를 생성한다.
     *
     * @param token 회원 서비스가 발급한 토큰 문자열(null 불가)
     */
    public AuthCredential(String token) {
        this.token = Objects.requireNonNull(token, "token");
    }

    /**
     * 토큰 문자열을 돌려준다.
     *
     * @return 발급된 토큰
     */
    public String getToken() {
        return token;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof AuthCredential && ((AuthCredential) other).token.equals(token);
    }

    @Override
    public int hashCode() {
        return token.hashCode();
    }

    /**
     * 로그에 토큰이 노출되지 않도록 값을 가린 문자열을 돌려준다.
     *
     * @return 가려진 표현
     */
    @Override
    public String toString() {
        return "AuthCredential[****]";
    }
}
