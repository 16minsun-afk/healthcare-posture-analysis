package healthcare.member;

import healthcare.contract.AuthCredential;
import healthcare.contract.AuthInfo;
import healthcare.contract.CredentialVerifier;
import healthcare.contract.LoginOutcome;
import healthcare.contract.RegistrationOutcome;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 회원 DB 서비스(외부 시스템): 계정 생성과 인증을 처리한다.
 *
 * <p>설계 모델에서는 앱 외부의 지원 액터이며, 이 프로토타입에서는 같은 프로세스 안의 모듈로
 * 시뮬레이션한다. 앱은 {@code MemberApiClient}를 통해서만 이 서비스에 접근한다.
 * 로그인에 성공하면 {@value #SESSION_MINUTES}분 동안 유효한 인증 정보를 발급하며,
 * AI 분석 서버는 {@link #isValidCredential(AuthCredential)}로 그 유효성을 확인한다.</p>
 */
public final class MemberService implements CredentialVerifier {

    /** 발급한 인증 정보의 유효 시간(분). */
    public static final int SESSION_MINUTES = 30;

    /** 아이디·비밀번호 중 무엇이 틀렸는지 구분하지 않는 인증 실패 문구. */
    public static final String MSG_LOGIN_FAILED = "아이디 또는 비밀번호가 올바르지 않습니다.";
    /** 아이디 중복 문구. */
    public static final String MSG_DUPLICATE_ID = "이미 사용 중인 아이디입니다.";
    /** 가입 완료 문구. */
    public static final String MSG_REGISTERED = "회원가입이 완료되었습니다. 로그인해 주세요.";
    /** 입력 누락 문구. */
    public static final String MSG_MISSING_INPUT = "아이디와 비밀번호를 입력해 주세요.";

    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private final MemberRepository repository;
    private final PasswordHasher hasher;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, LocalDateTime> issuedTokens = new ConcurrentHashMap<>();

    /**
     * 시스템 시계를 사용하는 서비스를 생성한다.
     *
     * @param repository 회원 저장소
     * @param hasher     비밀번호 해시기
     */
    public MemberService(MemberRepository repository, PasswordHasher hasher) {
        this(repository, hasher, Clock.systemDefaultZone());
    }

    /**
     * 지정한 시계를 사용하는 서비스를 생성한다(시험용).
     *
     * @param repository 회원 저장소
     * @param hasher     비밀번호 해시기
     * @param clock      현재 시각을 제공하는 시계
     */
    public MemberService(MemberRepository repository, PasswordHasher hasher, Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.hasher = Objects.requireNonNull(hasher, "hasher");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * 계정을 생성한다.
     *
     * <p>일처리 순서: ① 아이디 중복을 확인한다 ② 새 솔트로 비밀번호 해시를 계산한다
     * ③ 회원을 member 테이블에 저장한다.</p>
     *
     * @param id       회원 아이디
     * @param password 비밀번호 평문(저장하지 않는다)
     * @return 가입 처리 결과
     * @throws IllegalStateException DB 처리에 실패한 경우
     */
    public synchronized RegistrationOutcome createAccount(String id, String password) {
        if (id == null || id.isEmpty() || password == null || password.isEmpty()) {
            return RegistrationOutcome.failure(MSG_MISSING_INPUT);
        }
        if (repository.existsById(id)) {
            return RegistrationOutcome.failure(MSG_DUPLICATE_ID);
        }
        String salt = hasher.newSalt();
        String hash = hasher.hash(password, salt);
        repository.insert(new Member(id, hash, salt, LocalDateTime.now(clock)));
        return RegistrationOutcome.success(MSG_REGISTERED);
    }

    /**
     * 아이디와 비밀번호를 검증하고 인증정보를 발급한다.
     *
     * <p>일처리 순서: ① 아이디로 회원을 찾는다 ② 저장된 솔트로 입력 비밀번호의 해시를 계산해
     * 저장된 해시와 비교한다 ③ 일치하면 무작위 토큰을 발급하고 만료 시각을 기록한다.
     * 실패 사유는 아이디·비밀번호를 구분하지 않고 같은 문구로 알린다.</p>
     *
     * @param id       회원 아이디
     * @param password 비밀번호 평문
     * @return 로그인 처리 결과(성공 시 인증정보 포함)
     * @throws IllegalStateException DB 처리에 실패한 경우
     */
    public LoginOutcome authenticate(String id, String password) {
        if (id == null || id.isEmpty() || password == null || password.isEmpty()) {
            return LoginOutcome.failure(MSG_LOGIN_FAILED);
        }
        Member member = repository.findById(id);
        if (member == null || !hasher.matches(password, member.getSalt(), member.getPasswordHash())) {
            return LoginOutcome.failure(MSG_LOGIN_FAILED);
        }
        String token = newToken();
        LocalDateTime expiresAt = LocalDateTime.now(clock).plusMinutes(SESSION_MINUTES);
        issuedTokens.put(token, expiresAt);
        return LoginOutcome.success(new AuthInfo(member.getMemberId(), new AuthCredential(token), expiresAt));
    }

    /**
     * 인증 정보가 이 서비스에서 발급되었고 아직 만료되지 않았는지 확인한다.
     *
     * @param credential 확인할 인증 정보
     * @return 유효하면 true
     */
    @Override
    public boolean isValidCredential(AuthCredential credential) {
        if (credential == null) {
            return false;
        }
        LocalDateTime expiresAt = issuedTokens.get(credential.getToken());
        if (expiresAt == null) {
            return false;
        }
        if (!LocalDateTime.now(clock).isBefore(expiresAt)) {
            issuedTokens.remove(credential.getToken());
            return false;
        }
        return true;
    }

    private String newToken() {
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        char[] chars = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            chars[i * 2] = HEX[(bytes[i] >> 4) & 0x0F];
            chars[i * 2 + 1] = HEX[bytes[i] & 0x0F];
        }
        return new String(chars);
    }
}
