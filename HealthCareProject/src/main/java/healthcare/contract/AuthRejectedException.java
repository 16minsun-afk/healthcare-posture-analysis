package healthcare.contract;

/**
 * AI 분석 서버의 인증 거부.
 *
 * <p>인증 정보가 없거나 만료된 요청에 대한 응답이다. 앱은 세션을 정리하고 재로그인을 안내한다.</p>
 */
public class AuthRejectedException extends AnalysisException {

    private static final long serialVersionUID = 1L;

    /**
     * 사유로 예외를 생성한다.
     *
     * @param message 거부 사유
     */
    public AuthRejectedException(String message) {
        super(message);
    }
}
