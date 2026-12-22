package healthcare.auth;

import healthcare.contract.LoginOutcome;
import healthcare.contract.RegistrationOutcome;
import healthcare.member.DatabaseConnection;
import healthcare.member.MemberRepository;
import healthcare.member.MemberService;
import healthcare.member.PasswordHasher;
import healthcare.testutil.MutableClock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.sql.SQLException;
import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link AuthController} 시험: 회원가입(UC-01)과 로그인(UC-02)의 기본·대안 흐름.
 *
 * <p>회원 DB 서비스는 메모리 H2 DB로 실제 동작시킨다.</p>
 */
@DisplayName("인증제어(회원가입·로그인)")
class AuthControllerTest {

    private static final String ID = "daehee01";
    private static final String PASSWORD = "health1234";

    private DatabaseConnection database;
    private MemberRepository repository;
    private MutableClock clock;
    private AuthSession session;
    private AuthController controller;

    @BeforeEach
    void setUp() throws SQLException {
        database = new DatabaseConnection("jdbc:h2:mem:auth_" + UUID.randomUUID() + ";MODE=MySQL");
        database.initSchema();
        repository = new MemberRepository(database);
        clock = new MutableClock();
        MemberService service = new MemberService(repository, new PasswordHasher(), clock);
        session = new AuthSession(clock);
        controller = new AuthController(new MemberApiClient(service), session);
    }

    @AfterEach
    void tearDown() {
        database.close();
    }

    // ---------- UC-01 회원가입 ----------

    @Test
    @DisplayName("TC-01 올바른 입력으로 가입하면 계정이 만들어진다")
    void registerSucceeds() {
        RegistrationOutcome outcome = controller.register(ID, PASSWORD, PASSWORD);

        assertTrue(outcome.isSuccess());
        assertTrue(repository.existsById(ID));
        assertEquals("", controller.getLastValidationMessage());
    }

    @Test
    @DisplayName("가입에 성공해도 자동으로 로그인되지 않는다")
    void registerDoesNotLogin() {
        controller.register(ID, PASSWORD, PASSWORD);

        assertFalse(session.isValid());
        assertNull(session.getUserId());
    }

    @Test
    @DisplayName("아이디를 입력하지 않으면 가입을 요청하지 않는다")
    void registerRequiresId() {
        RegistrationOutcome outcome = controller.register("  ", PASSWORD, PASSWORD);

        assertFalse(outcome.isSuccess());
        assertEquals(AuthController.MSG_ID_REQUIRED, outcome.getMessage());
        assertEquals(AuthController.MSG_ID_REQUIRED, controller.getLastValidationMessage());
    }

    @ParameterizedTest(name = "아이디 \"{0}\"")
    @ValueSource(strings = {"abc", "1abcd", "abcd_12", "abcdefghijklmnop", "김대희1234", "ab cd"})
    @DisplayName("TC-02 아이디 규칙(영문자로 시작, 영문자·숫자 4~15자)에 맞지 않으면 거부한다")
    void registerRejectsInvalidId(String id) {
        RegistrationOutcome outcome = controller.register(id, PASSWORD, PASSWORD);

        assertFalse(outcome.isSuccess());
        assertEquals(AuthController.MSG_ID_FORMAT, outcome.getMessage());
        assertFalse(repository.existsById(id));
    }

    @ParameterizedTest(name = "아이디 \"{0}\"")
    @ValueSource(strings = {"abcd", "a123", "abcdefghijklmno", "Daehee01"})
    @DisplayName("아이디 길이의 경계값(4자, 15자)은 허용한다")
    void registerAcceptsBoundaryIds(String id) {
        assertTrue(controller.register(id, PASSWORD, PASSWORD).isSuccess());
    }

    @Test
    @DisplayName("비밀번호를 입력하지 않으면 가입을 요청하지 않는다")
    void registerRequiresPassword() {
        RegistrationOutcome outcome = controller.register(ID, "", "");

        assertFalse(outcome.isSuccess());
        assertEquals(AuthController.MSG_PASSWORD_REQUIRED, outcome.getMessage());
    }

    @ParameterizedTest(name = "비밀번호 \"{0}\"")
    @ValueSource(strings = {"abc1234", "abcdefgh", "12345678", "abcdefghij12345678901", "!@#$%^&*()"})
    @DisplayName("TC-03 비밀번호 규칙(8~20자, 영문자·숫자 포함)에 맞지 않으면 거부한다")
    void registerRejectsInvalidPassword(String password) {
        RegistrationOutcome outcome = controller.register(ID, password, password);

        assertFalse(outcome.isSuccess());
        assertEquals(AuthController.MSG_PASSWORD_FORMAT, outcome.getMessage());
        assertFalse(repository.existsById(ID));
    }

    @ParameterizedTest(name = "비밀번호 \"{0}\"")
    @ValueSource(strings = {"abcd1234", "abcdefghij1234567890", "Pass!word1"})
    @DisplayName("비밀번호 길이의 경계값(8자, 20자)은 허용한다")
    void registerAcceptsBoundaryPasswords(String password) {
        assertTrue(controller.register(ID, password, password).isSuccess());
    }

    @Test
    @DisplayName("TC-04 비밀번호 확인이 다르면 거부한다")
    void registerRejectsMismatchedConfirmation() {
        RegistrationOutcome outcome = controller.register(ID, PASSWORD, "health1235");

        assertFalse(outcome.isSuccess());
        assertEquals(AuthController.MSG_CONFIRMATION_MISMATCH, outcome.getMessage());
        assertFalse(repository.existsById(ID));
    }

    @Test
    @DisplayName("TC-05 이미 사용 중인 아이디로는 가입할 수 없다")
    void registerRejectsDuplicateId() {
        controller.register(ID, PASSWORD, PASSWORD);

        RegistrationOutcome outcome = controller.register(ID, "other5678", "other5678");

        assertFalse(outcome.isSuccess());
        assertEquals(MemberService.MSG_DUPLICATE_ID, outcome.getMessage());
    }

    @Test
    @DisplayName("회원 서비스와 통신할 수 없으면 가입 결과를 단정하지 않고 통신 오류를 알린다")
    void registerReportsCommunicationFailure() {
        database.close();

        RegistrationOutcome outcome = controller.register(ID, PASSWORD, PASSWORD);

        assertFalse(outcome.isSuccess());
        assertEquals(MemberApiClient.MSG_UNAVAILABLE, outcome.getMessage());
    }

    // ---------- UC-02 로그인 ----------

    @Test
    @DisplayName("TC-06 가입한 아이디와 비밀번호로 로그인하면 세션이 활성화된다")
    void loginSucceeds() {
        controller.register(ID, PASSWORD, PASSWORD);

        LoginOutcome outcome = controller.login(ID, PASSWORD);

        assertTrue(outcome.isSuccess());
        assertNotNull(outcome.getAuthInfo());
        assertTrue(session.isValid());
        assertEquals(ID, session.getUserId());
        assertEquals(outcome.getAuthInfo().getCredential(), session.getCredential());
    }

    @Test
    @DisplayName("TC-07 비밀번호가 틀리면 로그인에 실패하고 세션을 만들지 않는다")
    void loginFailsWithWrongPassword() {
        controller.register(ID, PASSWORD, PASSWORD);

        LoginOutcome outcome = controller.login(ID, "health9999");

        assertFalse(outcome.isSuccess());
        assertEquals(MemberService.MSG_LOGIN_FAILED, outcome.getMessage());
        assertFalse(session.isValid());
        assertNull(session.getCredential());
    }

    @Test
    @DisplayName("TC-08 가입하지 않은 아이디도 같은 문구로 실패한다")
    void loginFailsWithUnknownId() {
        LoginOutcome outcome = controller.login("nobody01", PASSWORD);

        assertFalse(outcome.isSuccess());
        assertEquals(MemberService.MSG_LOGIN_FAILED, outcome.getMessage());
        assertFalse(session.isValid());
    }

    @ParameterizedTest(name = "아이디 \"{0}\", 비밀번호 \"{1}\"")
    @CsvSource(value = {"'',health1234,아이디를 입력해 주세요.", "daehee01,'',비밀번호를 입력해 주세요."})
    @DisplayName("TC-09 아이디나 비밀번호를 입력하지 않으면 인증을 요청하지 않는다")
    void loginRequiresInput(String id, String password, String expectedMessage) {
        LoginOutcome outcome = controller.login(id, password);

        assertFalse(outcome.isSuccess());
        assertEquals(expectedMessage, outcome.getMessage());
        assertEquals(expectedMessage, controller.getLastValidationMessage());
        assertFalse(session.isValid());
    }

    @Test
    @DisplayName("로그인에 실패하면 이전 세션도 정리된다")
    void failedLoginClearsPreviousSession() {
        controller.register(ID, PASSWORD, PASSWORD);
        controller.login(ID, PASSWORD);

        controller.login(ID, "health9999");

        assertFalse(session.isValid());
    }

    @Test
    @DisplayName("회원 서비스와 통신할 수 없으면 로그인하지 않고 통신 오류를 알린다")
    void loginReportsCommunicationFailure() {
        controller.register(ID, PASSWORD, PASSWORD);
        database.close();

        LoginOutcome outcome = controller.login(ID, PASSWORD);

        assertFalse(outcome.isSuccess());
        assertEquals(MemberApiClient.MSG_UNAVAILABLE, outcome.getMessage());
        assertFalse(session.isValid());
    }

    @Test
    @DisplayName("TC-10 로그아웃하면 세션이 정리된다")
    void clearSessionLogsOut() {
        controller.register(ID, PASSWORD, PASSWORD);
        controller.login(ID, PASSWORD);

        controller.clearSession();

        assertFalse(session.isValid());
        assertNull(session.getUserId());
        assertNull(session.getExpiresAt());
    }

    @Test
    @DisplayName("세션은 30분이 지나면 만료된다")
    void sessionExpiresAfterThirtyMinutes() {
        controller.register(ID, PASSWORD, PASSWORD);
        controller.login(ID, PASSWORD);

        clock.advance(Duration.ofMinutes(29));
        assertTrue(session.isValid());

        clock.advance(Duration.ofMinutes(1));
        assertFalse(session.isValid());
    }

    @Test
    @DisplayName("아이디 앞뒤의 공백은 무시한다")
    void idIsTrimmed() {
        controller.register("  " + ID + " ", PASSWORD, PASSWORD);

        assertTrue(controller.login(" " + ID + "  ", PASSWORD).isSuccess());
    }
}
