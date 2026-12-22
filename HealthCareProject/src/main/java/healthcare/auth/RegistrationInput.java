package healthcare.auth;

/**
 * 가입입력: 회원가입 화면에서 입력한 값.
 */
public final class RegistrationInput {

    private final String id;
    private final String password;
    private final String confirmation;

    /**
     * 가입입력을 생성한다. null은 빈 문자열로 바꾼다.
     *
     * @param id           아이디
     * @param password     비밀번호
     * @param confirmation 비밀번호 확인
     */
    public RegistrationInput(String id, String password, String confirmation) {
        this.id = id == null ? "" : id.trim();
        this.password = password == null ? "" : password;
        this.confirmation = confirmation == null ? "" : confirmation;
    }

    /**
     * 아이디를 돌려준다.
     *
     * @return 앞뒤 공백을 제거한 아이디
     */
    public String getId() {
        return id;
    }

    /**
     * 비밀번호를 돌려준다.
     *
     * @return 비밀번호
     */
    public String getPassword() {
        return password;
    }

    /**
     * 비밀번호 확인을 돌려준다.
     *
     * @return 비밀번호 확인
     */
    public String getConfirmation() {
        return confirmation;
    }
}
