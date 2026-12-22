package healthcare.auth;

import healthcare.contract.AuthInfo;
import healthcare.contract.LoginOutcome;
import healthcare.contract.RegistrationOutcome;
import healthcare.contract.ServiceUnavailableException;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 인증제어: 회원가입(UC-01)과 로그인(UC-02)의 흐름을 제어한다.
 *
 * <p>입력을 먼저 검증하고, 유효한 경우에만 {@link MemberApiClient}로 회원 서비스에 요청한다.
 * 로그인 성공 응답을 받은 경우에만 {@link AuthSession}을 활성화하며, 인증 실패나 통신 오류에서는
 * 세션을 정리한다.</p>
 */
public final class AuthController {

    /** 아이디 규칙: 영문자로 시작하는 4~15자의 영문자·숫자. */
    public static final Pattern ID_PATTERN = Pattern.compile("^[A-Za-z][A-Za-z0-9]{3,14}$");
    /** 비밀번호 최소 길이. */
    public static final int PASSWORD_MIN = 8;
    /** 비밀번호 최대 길이. */
    public static final int PASSWORD_MAX = 20;

    /** 아이디 미입력 문구. */
    public static final String MSG_ID_REQUIRED = "아이디를 입력해 주세요.";
    /** 아이디 형식 오류 문구. */
    public static final String MSG_ID_FORMAT = "아이디는 영문자로 시작하는 4~15자의 영문자·숫자여야 합니다.";
    /** 비밀번호 미입력 문구. */
    public static final String MSG_PASSWORD_REQUIRED = "비밀번호를 입력해 주세요.";
    /** 비밀번호 형식 오류 문구. */
    public static final String MSG_PASSWORD_FORMAT = "비밀번호는 8~20자이며 영문자와 숫자를 각각 1자 이상 포함해야 합니다.";
    /** 비밀번호 확인 불일치 문구. */
    public static final String MSG_CONFIRMATION_MISMATCH = "비밀번호와 비밀번호 확인이 일치하지 않습니다.";

    private final MemberApiClient memberApiClient;
    private final AuthSession session;
    private String lastValidationMessage = "";

    /**
     * 인증제어를 생성한다.
     *
     * @param memberApiClient 회원 서비스 클라이언트
     * @param session         인증 세션
     */
    public AuthController(MemberApiClient memberApiClient, AuthSession session) {
        this.memberApiClient = Objects.requireNonNull(memberApiClient, "memberApiClient");
        this.session = Objects.requireNonNull(session, "session");
    }

    /**
     * 회원가입을 처리한다.
     *
     * <p>일처리 순서: ① 입력을 검증한다(실패 시 서비스에 요청하지 않는다)
     * ② 회원 서비스에 계정 생성을 요청한다 ③ 응답을 그대로 돌려준다.
     * 가입에 성공해도 자동으로 로그인하지 않는다.</p>
     *
     * @param id           아이디
     * @param password     비밀번호
     * @param confirmation 비밀번호 확인
     * @return 가입 처리 결과(검증 실패·통신 실패도 실패 결과로 돌려준다)
     */
    public RegistrationOutcome register(String id, String password, String confirmation) {
        RegistrationInput input = new RegistrationInput(id, password, confirmation);
        if (!validateRegistration(input)) {
            return RegistrationOutcome.failure(lastValidationMessage);
        }
        try {
            return memberApiClient.createAccount(input.getId(), input.getPassword());
        } catch (ServiceUnavailableException e) {
            return RegistrationOutcome.failure(e.getMessage());
        }
    }

    /**
     * 로그인을 처리한다.
     *
     * <p>일처리 순서: ① 입력을 검증한다 ② 회원 서비스에 인증을 요청한다
     * ③ 성공 응답이면 세션을 활성화하고, 인증 실패·통신 오류이면 세션을 정리한다.</p>
     *
     * @param id       아이디
     * @param password 비밀번호
     * @return 로그인 처리 결과(검증 실패·통신 실패도 실패 결과로 돌려준다)
     */
    public LoginOutcome login(String id, String password) {
        LoginInput input = new LoginInput(id, password);
        if (!validateLogin(input)) {
            clearSession();
            return LoginOutcome.failure(lastValidationMessage);
        }
        LoginOutcome outcome;
        try {
            outcome = memberApiClient.authenticate(input.getId(), input.getPassword());
        } catch (ServiceUnavailableException e) {
            clearSession();
            return LoginOutcome.failure(e.getMessage());
        }
        if (outcome.isSuccess()) {
            activateSession(outcome.getAuthInfo());
        } else {
            clearSession();
        }
        return outcome;
    }

    /**
     * 회원가입 입력을 검증한다.
     *
     * @param input 가입입력
     * @return 모든 규칙을 만족하면 true. 거짓이면 사유를 {@link #getLastValidationMessage()}로 알 수 있다.
     */
    private boolean validateRegistration(RegistrationInput input) {
        if (input.getId().isEmpty()) {
            return invalid(MSG_ID_REQUIRED);
        }
        if (!ID_PATTERN.matcher(input.getId()).matches()) {
            return invalid(MSG_ID_FORMAT);
        }
        if (input.getPassword().isEmpty()) {
            return invalid(MSG_PASSWORD_REQUIRED);
        }
        if (!isValidPassword(input.getPassword())) {
            return invalid(MSG_PASSWORD_FORMAT);
        }
        if (!input.getPassword().equals(input.getConfirmation())) {
            return invalid(MSG_CONFIRMATION_MISMATCH);
        }
        lastValidationMessage = "";
        return true;
    }

    /**
     * 로그인 입력을 검증한다(필수 입력 여부만 확인한다).
     *
     * @param input 로그인입력
     * @return 아이디와 비밀번호가 모두 입력되었으면 true
     */
    private boolean validateLogin(LoginInput input) {
        if (input.getId().isEmpty()) {
            return invalid(MSG_ID_REQUIRED);
        }
        if (input.getPassword().isEmpty()) {
            return invalid(MSG_PASSWORD_REQUIRED);
        }
        lastValidationMessage = "";
        return true;
    }

    private static boolean isValidPassword(String password) {
        if (password.length() < PASSWORD_MIN || password.length() > PASSWORD_MAX) {
            return false;
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')) {
                hasLetter = true;
            } else if (c >= '0' && c <= '9') {
                hasDigit = true;
            }
        }
        return hasLetter && hasDigit;
    }

    private boolean invalid(String message) {
        lastValidationMessage = message;
        return false;
    }

    /**
     * 인증 성공 응답으로 세션을 활성화한다.
     *
     * @param authInfo 인증정보
     */
    public void activateSession(AuthInfo authInfo) {
        session.activate(authInfo);
    }

    /**
     * 세션을 정리한다(로그아웃, 인증 실패).
     */
    public void clearSession() {
        session.clear();
    }

    /**
     * 마지막 입력 검증의 실패 사유를 돌려준다.
     *
     * @return 실패 사유, 검증에 성공했으면 빈 문자열
     */
    public String getLastValidationMessage() {
        return lastValidationMessage;
    }

    /**
     * 인증 세션을 돌려준다.
     *
     * @return 인증 세션
     */
    public AuthSession getSession() {
        return session;
    }
}
