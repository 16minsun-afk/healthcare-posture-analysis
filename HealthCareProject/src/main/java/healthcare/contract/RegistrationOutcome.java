package healthcare.contract;

/**
 * 가입처리결과: 회원가입 요청의 처리 결과.
 *
 * <p>{@code success=true}는 회원 DB 서비스의 계정 생성 성공 응답을 받은 경우다.
 * 통신 실패는 이 결과가 아니라 {@link ServiceUnavailableException}으로 구분한다.</p>
 */
public final class RegistrationOutcome {

    private final boolean success;
    private final String message;

    private RegistrationOutcome(boolean success, String message) {
        this.success = success;
        this.message = message;
    }

    /**
     * 가입 성공 결과를 만든다.
     *
     * @param message 사용자에게 보여 줄 안내 문구
     * @return 성공 결과
     */
    public static RegistrationOutcome success(String message) {
        return new RegistrationOutcome(true, message);
    }

    /**
     * 가입 실패 결과를 만든다.
     *
     * @param message 실패 사유
     * @return 실패 결과
     */
    public static RegistrationOutcome failure(String message) {
        return new RegistrationOutcome(false, message);
    }

    /**
     * 가입 성공 여부를 돌려준다.
     *
     * @return 계정이 생성되었으면 true
     */
    public boolean isSuccess() {
        return success;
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
