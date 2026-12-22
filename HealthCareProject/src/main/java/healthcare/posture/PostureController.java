package healthcare.posture;

import healthcare.auth.AuthSession;
import healthcare.contract.AnalysisException;
import healthcare.contract.AuthRejectedException;
import healthcare.contract.ExercisePhoto;
import healthcare.contract.ExerciseType;
import healthcare.contract.PostureResult;
import healthcare.photo.PhotoSelection;

import java.util.Objects;

/**
 * 자세판정제어: 운동 자세 판정(UC-04)의 흐름을 제어한다.
 *
 * <p>사전조건(로그인·사진·운동 종류)을 확인한 뒤 {@link AIAnalysisClient}로 분석을 요청하고,
 * 정상 응답은 결과로 받아들이며, 인증 거부와 통신 오류는 새 결과를 만들지 않고 화면에 알린다.
 * 화면에는 {@link Listener}로 통지한다.</p>
 */
public final class PostureController {

    /** 사진이 등록되지 않았을 때의 안내 문구. */
    public static final String MSG_PHOTO_REQUIRED = "분석할 사진을 먼저 등록해 주세요.";
    /** 운동 종류를 선택하지 않았을 때의 안내 문구. */
    public static final String MSG_EXERCISE_REQUIRED = "운동 종류를 선택해 주세요.";
    /** 로그인이 필요할 때의 안내 문구. */
    public static final String MSG_LOGIN_REQUIRED = "로그인이 필요합니다. 다시 로그인해 주세요.";

    /**
     * 자세 판정 화면이 구현하는 통지 계약.
     */
    public interface Listener {

        /**
         * 판정 결과를 보여 준다.
         *
         * @param result 판정 결과
         */
        void showResult(PostureResult result);

        /**
         * 판정을 수행하지 못한 사유를 보여 준다.
         *
         * @param reason 실패 사유
         */
        void showFailure(String reason);

        /**
         * 로그인이 필요함을 알리고 로그인 화면으로 이동시킨다.
         */
        void requestLogin();
    }

    private final AuthSession session;
    private final PhotoSelection selection;
    private final AIAnalysisClient analysisClient;
    private Listener listener;
    private ExerciseType requestedType;
    private PostureResult lastResult;

    /**
     * 자세판정제어를 생성한다.
     *
     * @param session        인증 세션
     * @param selection      사진 선택 상태
     * @param analysisClient AI 분석 클라이언트
     */
    public PostureController(AuthSession session, PhotoSelection selection, AIAnalysisClient analysisClient) {
        this.session = Objects.requireNonNull(session, "session");
        this.selection = Objects.requireNonNull(selection, "selection");
        this.analysisClient = Objects.requireNonNull(analysisClient, "analysisClient");
    }

    /**
     * 통지를 받을 화면을 지정한다.
     *
     * @param listener 자세 판정 화면
     */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * 자세 판정 화면을 연다. 로그인 상태가 아니면 로그인을 요청한다.
     */
    public void openAssessment() {
        if (!session.isValid() && listener != null) {
            listener.requestLogin();
        }
    }

    /**
     * 현재 등록된 사진의 운동 자세를 판정한다.
     *
     * <p>일처리 순서: ① 사전조건을 검사한다(세션 → 사진 → 운동 종류)
     * ② AI 분석 서버에 사진·운동 종류·인증 정보를 보내 분석을 요청한다
     * ③ 정상 응답이면 {@link #acceptResult(PostureResult)}로 결과를 받아들인다
     * ④ 인증 거부이면 세션을 정리하고 로그인을 요청한다
     * ⑤ 그 밖의 오류이면 {@link #handleFailure(String)}로 사유를 알린다.</p>
     *
     * @param exerciseType 사용자가 선택한 운동 종류
     */
    public void assess(ExerciseType exerciseType) {
        this.requestedType = exerciseType;
        PreconditionCheckResult check = checkPreconditions();
        if (!check.isValid()) {
            if (!session.isValid()) {
                session.clear();
                if (listener != null) {
                    listener.requestLogin();
                }
            } else {
                handleFailure(check.getReason());
            }
            return;
        }
        ExercisePhoto photo = selection.current();
        try {
            PostureResult result = analysisClient.analyze(photo, exerciseType, session.getCredential());
            acceptResult(result);
        } catch (AuthRejectedException e) {
            session.clear();
            if (listener != null) {
                listener.requestLogin();
            }
        } catch (AnalysisException e) {
            handleFailure(e.getMessage());
        }
    }

    /**
     * 판정 요청의 사전조건을 검사한다.
     *
     * @return ① 세션 유효 ② 사진 등록 ③ 운동 종류 선택을 순서대로 확인한 결과
     */
    private PreconditionCheckResult checkPreconditions() {
        if (!session.isValid()) {
            return PreconditionCheckResult.fail(MSG_LOGIN_REQUIRED);
        }
        if (selection.current() == null) {
            return PreconditionCheckResult.fail(MSG_PHOTO_REQUIRED);
        }
        if (requestedType == null) {
            return PreconditionCheckResult.fail(MSG_EXERCISE_REQUIRED);
        }
        return PreconditionCheckResult.ok();
    }

    /**
     * 서버의 정상 응답을 판정 결과로 받아들이고 화면에 보여 준다.
     *
     * @param result 판정 결과(판정 불가 포함)
     */
    public void acceptResult(PostureResult result) {
        this.lastResult = Objects.requireNonNull(result, "result");
        if (listener != null) {
            listener.showResult(result);
        }
    }

    /**
     * 판정을 수행하지 못한 사유를 화면에 알린다. 새 판정 결과는 만들지 않는다.
     *
     * @param reason 실패 사유
     */
    public void handleFailure(String reason) {
        if (listener != null) {
            listener.showFailure(reason);
        }
    }

    /**
     * 마지막으로 받아들인 판정 결과를 돌려준다.
     *
     * @return 판정 결과, 아직 없으면 null
     */
    public PostureResult getLastResult() {
        return lastResult;
    }

    /**
     * 보관 중인 판정 결과를 지운다(사진 교체·로그아웃 시).
     */
    public void clearResult() {
        this.lastResult = null;
    }
}
