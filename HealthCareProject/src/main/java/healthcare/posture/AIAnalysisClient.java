package healthcare.posture;

import healthcare.ai.AIAnalysisServer;
import healthcare.contract.AnalysisException;
import healthcare.contract.AuthCredential;
import healthcare.contract.ExercisePhoto;
import healthcare.contract.ExerciseType;
import healthcare.contract.PostureResult;

import java.util.Objects;

/**
 * AI분석클라이언트: 앱과 AI 분석 서버 사이의 통신 경계.
 *
 * <p>사진·운동 종류·인증 정보를 서버로 보내고 판정 결과를 받는다. 정상 응답(판정 불가 포함)은
 * {@link PostureResult}로, 인증 거부와 통신·서버 오류는 예외로 구분해 돌려준다.</p>
 */
public final class AIAnalysisClient {

    /** 통신 실패 안내 문구. */
    public static final String MSG_UNAVAILABLE = "AI 분석 서버와 통신할 수 없습니다. 잠시 후 다시 시도해 주세요.";

    private final AIAnalysisServer server;

    /**
     * 클라이언트를 생성한다.
     *
     * @param server AI 분석 서버
     */
    public AIAnalysisClient(AIAnalysisServer server) {
        this.server = Objects.requireNonNull(server, "server");
    }

    /**
     * 자세 분석을 요청한다.
     *
     * @param photo        분석할 사진
     * @param exerciseType 운동 종류
     * @param credential   인증 정보
     * @return 판정 결과(기준 적합 / 교정 필요 / 판정 불가)
     * @throws healthcare.contract.AuthRejectedException 서버가 인증을 거부한 경우
     * @throws AnalysisException                         통신 또는 분석 처리에 실패한 경우
     */
    public PostureResult analyze(ExercisePhoto photo, ExerciseType exerciseType, AuthCredential credential)
            throws AnalysisException {
        try {
            return server.analyze(photo, exerciseType, credential);
        } catch (RuntimeException e) {
            throw new AnalysisException(MSG_UNAVAILABLE, e);
        }
    }
}
