package healthcare.auth;

import healthcare.contract.LoginOutcome;
import healthcare.contract.RegistrationOutcome;
import healthcare.contract.ServiceUnavailableException;
import healthcare.member.MemberService;

import java.util.Objects;

/**
 * 회원서비스클라이언트: 앱과 회원 DB 서비스 사이의 통신 경계.
 *
 * <p>가입·로그인 요청을 회원 서비스로 보내고 응답을 그대로 돌려준다. 서비스에 도달하지
 * 못했거나 처리 중 오류가 나면 "가입 실패"나 "인증 실패"로 단정하지 않고
 * {@link ServiceUnavailableException}으로 알린다.</p>
 */
public class MemberApiClient {

    /** 통신 실패 안내 문구. */
    public static final String MSG_UNAVAILABLE = "회원 서비스에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요.";

    private final MemberService memberService;

    /**
     * 클라이언트를 생성한다.
     *
     * @param memberService 회원 DB 서비스
     */
    public MemberApiClient(MemberService memberService) {
        this.memberService = Objects.requireNonNull(memberService, "memberService");
    }

    /**
     * 계정 생성을 요청한다.
     *
     * @param id       회원 아이디
     * @param password 비밀번호
     * @return 가입 처리 결과
     * @throws ServiceUnavailableException 회원 서비스와 통신할 수 없는 경우
     */
    public RegistrationOutcome createAccount(String id, String password) {
        try {
            return memberService.createAccount(id, password);
        } catch (RuntimeException e) {
            throw new ServiceUnavailableException(MSG_UNAVAILABLE, e);
        }
    }

    /**
     * 인증을 요청한다.
     *
     * @param id       회원 아이디
     * @param password 비밀번호
     * @return 로그인 처리 결과
     * @throws ServiceUnavailableException 회원 서비스와 통신할 수 없는 경우
     */
    public LoginOutcome authenticate(String id, String password) {
        try {
            return memberService.authenticate(id, password);
        } catch (RuntimeException e) {
            throw new ServiceUnavailableException(MSG_UNAVAILABLE, e);
        }
    }
}
