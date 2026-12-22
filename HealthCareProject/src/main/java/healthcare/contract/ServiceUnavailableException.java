package healthcare.contract;

/**
 * 회원 DB 서비스와의 통신 실패.
 *
 * <p>가입·로그인 처리 결과와 구분하기 위한 예외다. 통신 실패는 "계정 미생성"이나
 * "인증 실패"로 단정하지 않는다.</p>
 */
public class ServiceUnavailableException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * 사유로 예외를 생성한다.
     *
     * @param message 오류 사유
     */
    public ServiceUnavailableException(String message) {
        super(message);
    }

    /**
     * 사유와 원인으로 예외를 생성한다.
     *
     * @param message 오류 사유
     * @param cause   원인 예외
     */
    public ServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
