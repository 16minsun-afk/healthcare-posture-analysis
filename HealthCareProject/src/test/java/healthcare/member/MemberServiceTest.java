package healthcare.member;

import healthcare.contract.AuthCredential;
import healthcare.contract.LoginOutcome;
import healthcare.contract.RegistrationOutcome;
import healthcare.testutil.MutableClock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link MemberService} 통합 시험: 메모리 H2 DB로 계정 생성·인증·인증 정보 검증을 확인한다.
 */
@DisplayName("회원 DB 서비스")
class MemberServiceTest {

    private DatabaseConnection database;
    private MemberRepository repository;
    private MutableClock clock;
    private MemberService service;

    @BeforeEach
    void setUp() throws SQLException {
        database = new DatabaseConnection("jdbc:h2:mem:member_" + UUID.randomUUID() + ";MODE=MySQL");
        database.initSchema();
        repository = new MemberRepository(database);
        clock = new MutableClock();
        service = new MemberService(repository, new PasswordHasher(), clock);
    }

    @AfterEach
    void tearDown() {
        database.close();
    }

    @Test
    @DisplayName("계정을 만들면 member 테이블에 해시와 솔트가 저장된다")
    void createAccountStoresHashedPassword() {
        RegistrationOutcome outcome = service.createAccount("daehee01", "health1234");

        assertTrue(outcome.isSuccess());
        assertEquals(MemberService.MSG_REGISTERED, outcome.getMessage());
        Member stored = repository.findById("daehee01");
        assertNotNull(stored);
        assertEquals("daehee01", stored.getMemberId());
        assertTrue(stored.getPasswordHash().matches("[0-9a-f]{64}"));
        assertTrue(stored.getSalt().matches("[0-9a-f]{32}"));
        assertNotEquals("health1234", stored.getPasswordHash());
        assertEquals(LocalDateTime.now(clock), stored.getCreatedAt());
    }

    @Test
    @DisplayName("이미 있는 아이디로는 계정을 만들 수 없다")
    void duplicateIdIsRejected() {
        service.createAccount("daehee01", "health1234");

        RegistrationOutcome outcome = service.createAccount("daehee01", "other5678");

        assertFalse(outcome.isSuccess());
        assertEquals(MemberService.MSG_DUPLICATE_ID, outcome.getMessage());
        assertTrue(service.authenticate("daehee01", "health1234").isSuccess());
    }

    @Test
    @DisplayName("없는 아이디는 조회되지 않는다")
    void unknownIdIsNotFound() {
        assertFalse(repository.existsById("nobody01"));
        assertNull(repository.findById("nobody01"));
    }

    @Test
    @DisplayName("올바른 아이디와 비밀번호로 인증하면 30분짜리 인증정보를 발급한다")
    void authenticateIssuesCredential() {
        service.createAccount("daehee01", "health1234");

        LoginOutcome outcome = service.authenticate("daehee01", "health1234");

        assertTrue(outcome.isSuccess());
        assertEquals("daehee01", outcome.getAuthInfo().getUserId());
        assertEquals(LocalDateTime.now(clock).plusMinutes(MemberService.SESSION_MINUTES),
                outcome.getAuthInfo().getExpiresAt());
        assertTrue(service.isValidCredential(outcome.getAuthInfo().getCredential()));
    }

    @Test
    @DisplayName("비밀번호가 틀리면 인증에 실패하고 인증정보를 주지 않는다")
    void wrongPasswordFails() {
        service.createAccount("daehee01", "health1234");

        LoginOutcome outcome = service.authenticate("daehee01", "health9999");

        assertFalse(outcome.isSuccess());
        assertNull(outcome.getAuthInfo());
        assertEquals(MemberService.MSG_LOGIN_FAILED, outcome.getMessage());
    }

    @Test
    @DisplayName("없는 아이디와 틀린 비밀번호는 같은 문구로 실패한다")
    void unknownIdFailsWithSameMessage() {
        service.createAccount("daehee01", "health1234");

        LoginOutcome unknownId = service.authenticate("nobody01", "health1234");
        LoginOutcome wrongPassword = service.authenticate("daehee01", "wrong1234");

        assertFalse(unknownId.isSuccess());
        assertEquals(wrongPassword.getMessage(), unknownId.getMessage());
    }

    @Test
    @DisplayName("SQL 구문이 섞인 입력으로는 인증을 우회할 수 없다")
    void sqlInjectionDoesNotBypassAuthentication() {
        service.createAccount("daehee01", "health1234");

        assertFalse(service.authenticate("daehee01' OR '1'='1", "x").isSuccess());
        assertFalse(service.authenticate("daehee01", "' OR '1'='1").isSuccess());
        assertFalse(repository.existsById("' OR '1'='1"));
    }

    @Test
    @DisplayName("입력이 비어 있으면 가입도 인증도 하지 않는다")
    void blankInputIsRejected() {
        assertFalse(service.createAccount("", "health1234").isSuccess());
        assertFalse(service.createAccount("daehee01", "").isSuccess());
        assertFalse(service.authenticate(null, null).isSuccess());
        assertFalse(repository.existsById("daehee01"));
    }

    @Test
    @DisplayName("발급하지 않은 인증 정보는 유효하지 않다")
    void unknownCredentialIsInvalid() {
        assertFalse(service.isValidCredential(new AuthCredential("forged-token")));
        assertFalse(service.isValidCredential(null));
    }

    @Test
    @DisplayName("인증 정보는 30분이 지나면 만료된다")
    void credentialExpires() {
        service.createAccount("daehee01", "health1234");
        AuthCredential credential = service.authenticate("daehee01", "health1234").getAuthInfo().getCredential();

        clock.advance(Duration.ofMinutes(29));
        assertTrue(service.isValidCredential(credential));

        clock.advance(Duration.ofMinutes(1));
        assertFalse(service.isValidCredential(credential));
    }

    @Test
    @DisplayName("로그인할 때마다 다른 인증 정보를 발급한다")
    void eachLoginIssuesNewCredential() {
        service.createAccount("daehee01", "health1234");

        AuthCredential first = service.authenticate("daehee01", "health1234").getAuthInfo().getCredential();
        AuthCredential second = service.authenticate("daehee01", "health1234").getAuthInfo().getCredential();

        assertNotEquals(first, second);
    }

    @Test
    @DisplayName("DB 연결이 끊기면 처리 결과 대신 예외로 알린다")
    void databaseFailureIsReportedAsException() {
        database.close();

        assertThrows(IllegalStateException.class, () -> service.createAccount("daehee01", "health1234"));
        assertThrows(IllegalStateException.class, () -> service.authenticate("daehee01", "health1234"));
    }

    @Test
    @DisplayName("스키마 초기화는 여러 번 실행해도 안전하다")
    void initSchemaIsIdempotent() throws SQLException {
        service.createAccount("daehee01", "health1234");

        database.initSchema();

        assertTrue(repository.existsById("daehee01"));
    }
}
