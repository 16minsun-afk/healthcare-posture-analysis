package healthcare.contract;

/**
 * 인증 정보 검증 계약.
 *
 * <p>AI 분석 서버가 분석 요청에 실린 인증 정보의 유효성을 회원 서비스에 확인할 때 사용한다.</p>
 */
public interface CredentialVerifier {

    /**
     * 인증 정보가 발급되었고 아직 만료되지 않았는지 확인한다.
     *
     * @param credential 확인할 인증 정보(null이면 무효)
     * @return 유효하면 true
     */
    boolean isValidCredential(AuthCredential credential);
}
