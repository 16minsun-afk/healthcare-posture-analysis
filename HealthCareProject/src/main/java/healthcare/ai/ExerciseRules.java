package healthcare.ai;

import healthcare.contract.AssessmentStatus;
import healthcare.contract.ExerciseType;
import healthcare.contract.Joint;
import healthcare.contract.PoseEstimation;
import healthcare.contract.PostureResult;
import healthcare.contract.RuleFinding;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * 운동별 판정 규칙의 선택과, 규칙들이 함께 쓰는 점수·결과 계산.
 */
public final class ExerciseRules {

    /** 관절을 판정에 사용할 수 있는 최소 신뢰도. */
    public static final double VISIBILITY_THRESHOLD = 0.5;

    /** 기준 적합일 때의 피드백 문구. */
    public static final String ACCEPTABLE_FEEDBACK = "기준에 적합한 자세입니다. 현재 자세를 유지하세요.";

    /** 범위를 1° 벗어날 때마다 깎이는 점수. */
    static final double PENALTY_PER_DEGREE = 2.5;

    private ExerciseRules() {
    }

    /**
     * 운동 종류에 맞는 판정 규칙을 돌려준다.
     *
     * @param type 운동 종류
     * @return 해당 운동의 판정 규칙
     * @throws IllegalArgumentException 지원하지 않는 운동 종류인 경우
     */
    public static ExerciseRule forType(ExerciseType type) {
        Objects.requireNonNull(type, "type");
        switch (type) {
            case SQUAT:
                return new SquatRule();
            case PUSHUP:
                return new PushupRule();
            default:
                throw new IllegalArgumentException("지원하지 않는 운동 종류입니다: " + type);
        }
    }

    /**
     * 카메라에 가까운 쪽(관절 신뢰도 합이 큰 쪽)이 왼쪽인지 판단한다.
     *
     * @param pose  관절 추정 정보
     * @param left  왼쪽 관절들
     * @param right 같은 순서의 오른쪽 관절들
     * @return 왼쪽의 신뢰도 합이 크거나 같으면 true
     */
    static boolean useLeftSide(PoseEstimation pose, Joint[] left, Joint[] right) {
        double leftSum = 0.0;
        double rightSum = 0.0;
        for (Joint joint : left) {
            leftSum += pose.confidenceOf(joint);
        }
        for (Joint joint : right) {
            rightSum += pose.confidenceOf(joint);
        }
        return leftSum >= rightSum;
    }

    /**
     * 주어진 관절이 모두 임계값 이상의 신뢰도로 관측되었는지 확인한다.
     *
     * @param pose   관절 추정 정보
     * @param joints 확인할 관절들
     * @return 모두 관측되었으면 true
     */
    static boolean allVisible(PoseEstimation pose, Joint... joints) {
        for (Joint joint : joints) {
            if (!pose.isVisible(joint, VISIBILITY_THRESHOLD)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 측정값을 허용 범위와 비교해 판정항목을 만든다.
     *
     * @param item         항목 이름
     * @param measured     측정값(도)
     * @param min          허용 최솟값(도)
     * @param max          허용 최댓값(도)
     * @param aboveMessage 최댓값을 넘었을 때의 교정 문구
     * @param belowMessage 최솟값에 못 미쳤을 때의 교정 문구
     * @param joints       계산에 사용한 관절
     * @return 판정항목
     */
    static RuleFinding finding(String item, double measured, double min, double max, String aboveMessage,
                               String belowMessage, Joint... joints) {
        boolean satisfied = measured >= min && measured <= max;
        String message = satisfied ? "적합" : (measured > max ? aboveMessage : belowMessage);
        return new RuleFinding(item, measured, min, max, satisfied, message, List.of(joints));
    }

    /**
     * 판정항목 하나의 점수를 계산한다.
     *
     * @param finding 판정항목
     * @return 범위 안이면 100, 밖이면 {@code max(0, 100 - 2.5 × 벗어난 각도)}
     */
    static double itemScore(RuleFinding finding) {
        if (finding.isSatisfied()) {
            return 100.0;
        }
        return Math.max(0.0, 100.0 - PENALTY_PER_DEGREE * finding.deviation());
    }

    /**
     * 판정항목들을 모아 자세판정결과를 만든다.
     *
     * <p>일처리 순서: ① 항목 점수의 평균을 반올림해 자세 점수를 구한다
     * ② 모든 항목이 적합이면 "기준 적합", 아니면 "교정 필요"로 정한다
     * ③ 교정 필요이면 벗어난 정도가 큰 항목부터 교정 문구를 줄바꿈으로 잇는다
     * ④ 항목별 측정값과 허용 범위를 판정 근거로 남긴다.</p>
     *
     * @param type     운동 종류
     * @param findings 판정항목(1개 이상)
     * @param pose     판정에 사용한 관절 추정 정보
     * @return 기준 적합 또는 교정 필요 결과
     */
    static PostureResult summarize(ExerciseType type, List<RuleFinding> findings, PoseEstimation pose) {
        double total = 0.0;
        List<RuleFinding> violated = new ArrayList<>();
        StringBuilder reason = new StringBuilder();
        for (RuleFinding finding : findings) {
            total += itemScore(finding);
            if (!finding.isSatisfied()) {
                violated.add(finding);
            }
            if (reason.length() > 0) {
                reason.append(" / ");
            }
            reason.append(String.format(Locale.ROOT, "%s %.1f° (허용 %.0f°~%.0f°)",
                    finding.getItem(), finding.getMeasured(), finding.getMin(), finding.getMax()));
        }
        int score = (int) Math.round(total / findings.size());
        if (violated.isEmpty()) {
            return new PostureResult(AssessmentStatus.ACCEPTABLE, type, ACCEPTABLE_FEEDBACK, reason.toString(),
                    score, findings, pose);
        }
        violated.sort(Comparator.comparingDouble(RuleFinding::deviation).reversed());
        StringBuilder feedback = new StringBuilder();
        for (RuleFinding finding : violated) {
            if (feedback.length() > 0) {
                feedback.append('\n');
            }
            feedback.append(finding.getMessage());
        }
        return new PostureResult(AssessmentStatus.NEEDS_CORRECTION, type, feedback.toString(), reason.toString(),
                score, findings, pose);
    }
}
