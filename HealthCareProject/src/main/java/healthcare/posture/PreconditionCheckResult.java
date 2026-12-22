package healthcare.posture;

/**
 * 사전조건검사결과: 자세 판정을 요청하기 전의 조건 검사 결과.
 */
public final class PreconditionCheckResult {

    private final boolean valid;
    private final String reason;

    private PreconditionCheckResult(boolean valid, String reason) {
        this.valid = valid;
        this.reason = reason;
    }

    /**
     * 모든 조건을 만족한 결과를 만든다.
     *
     * @return 유효 결과
     */
    public static PreconditionCheckResult ok() {
        return new PreconditionCheckResult(true, "");
    }

    /**
     * 조건을 만족하지 못한 결과를 만든다.
     *
     * @param reason 만족하지 못한 사유
     * @return 무효 결과
     */
    public static PreconditionCheckResult fail(String reason) {
        return new PreconditionCheckResult(false, reason);
    }

    /**
     * 조건 만족 여부를 돌려준다.
     *
     * @return 모든 사전조건을 만족하면 true
     */
    public boolean isValid() {
        return valid;
    }

    /**
     * 만족하지 못한 사유를 돌려준다.
     *
     * @return 사유, 유효하면 빈 문자열
     */
    public String getReason() {
        return reason;
    }
}
