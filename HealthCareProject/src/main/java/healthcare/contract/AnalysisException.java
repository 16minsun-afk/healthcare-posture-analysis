package healthcare.contract;

/**
 * AI 분석 서버와의 통신 또는 분석 처리 오류.
 *
 * <p>정상 판정 결과({@link PostureResult})와 구분하기 위한 예외다.
 * 이 예외가 발생하면 새 판정 결과를 만들지 않는다.</p>
 */
public class AnalysisException extends Exception {

    private static final long serialVersionUID = 1L;

    /**
     * 사유만으로 예외를 생성한다.
     *
     * @param message 오류 사유
     */
    public AnalysisException(String message) {
        super(message);
    }

    /**
     * 사유와 원인으로 예외를 생성한다.
     *
     * @param message 오류 사유
     * @param cause   원인 예외
     */
    public AnalysisException(String message, Throwable cause) {
        super(message, cause);
    }
}
