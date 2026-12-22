package healthcare.contract;

import java.util.List;
import java.util.Objects;

/**
 * 자세판정결과: AI 분석 서버의 정상 응답으로 만들어지는 도메인 결과.
 *
 * <p>"판정 불가"도 정상 도메인 상태이며, 통신·서버 오류는 이 엔티티가 아니라
 * {@link AnalysisException}으로 전달한다.</p>
 */
public final class PostureResult {

    /** 판정 불가일 때의 피드백 문구. */
    public static final String UNASSESSABLE_FEEDBACK = "판정 불가";

    private final AssessmentStatus status;
    private final ExerciseType exerciseType;
    private final String feedback;
    private final String reason;
    private final int score;
    private final List<RuleFinding> findings;
    private final PoseEstimation pose;

    /**
     * 자세판정결과를 생성한다.
     *
     * @param status       판정상태
     * @param exerciseType 판정한 운동 종류
     * @param feedback     사용자에게 보여 줄 교정 피드백
     * @param reason       판정 근거(판정 불가이면 그 사유)
     * @param score        자세 점수(0~100)
     * @param findings     판정 항목 목록
     * @param pose         판정에 사용한 관절 추정 정보
     */
    public PostureResult(AssessmentStatus status, ExerciseType exerciseType, String feedback, String reason,
                         int score, List<RuleFinding> findings, PoseEstimation pose) {
        this.status = Objects.requireNonNull(status, "status");
        this.exerciseType = Objects.requireNonNull(exerciseType, "exerciseType");
        this.feedback = Objects.requireNonNull(feedback, "feedback");
        this.reason = Objects.requireNonNull(reason, "reason");
        if (score < 0 || score > 100) {
            throw new IllegalArgumentException("score는 0~100이어야 합니다: " + score);
        }
        this.score = score;
        this.findings = List.copyOf(findings);
        this.pose = Objects.requireNonNull(pose, "pose");
    }

    /**
     * 판정 불가 결과를 만든다.
     *
     * @param exerciseType 요청한 운동 종류
     * @param reason       판정할 수 없는 사유
     * @param pose         관절 추정 정보(사람이 없으면 {@link PoseEstimation#empty()})
     * @return 상태가 UNASSESSABLE이고 점수가 0인 결과
     */
    public static PostureResult unassessable(ExerciseType exerciseType, String reason, PoseEstimation pose) {
        return new PostureResult(AssessmentStatus.UNASSESSABLE, exerciseType, UNASSESSABLE_FEEDBACK, reason, 0,
                List.of(), pose);
    }

    /**
     * 판정이 가능했는지 돌려준다.
     *
     * @return 기준 적합 또는 교정 필요이면 true, 판정 불가이면 false
     */
    public boolean isAssessable() {
        return status != AssessmentStatus.UNASSESSABLE;
    }

    /**
     * 판정상태를 돌려준다.
     *
     * @return 판정상태
     */
    public AssessmentStatus getStatus() {
        return status;
    }

    /**
     * 판정한 운동 종류를 돌려준다.
     *
     * @return 운동 종류
     */
    public ExerciseType getExerciseType() {
        return exerciseType;
    }

    /**
     * 교정 피드백을 돌려준다.
     *
     * @return 피드백 문구(여러 항목이면 줄바꿈으로 구분)
     */
    public String getFeedback() {
        return feedback;
    }

    /**
     * 판정 근거 또는 판정 불가 사유를 돌려준다.
     *
     * @return 근거·사유
     */
    public String getReason() {
        return reason;
    }

    /**
     * 자세 점수를 돌려준다.
     *
     * @return 0~100점
     */
    public int getScore() {
        return score;
    }

    /**
     * 판정 항목 목록을 돌려준다.
     *
     * @return 변경할 수 없는 항목 목록(판정 불가이면 빈 목록)
     */
    public List<RuleFinding> getFindings() {
        return findings;
    }

    /**
     * 판정에 사용한 관절 추정 정보를 돌려준다.
     *
     * @return 관절 추정 정보
     */
    public PoseEstimation getPose() {
        return pose;
    }
}
