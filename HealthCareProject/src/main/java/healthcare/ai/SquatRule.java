package healthcare.ai;

import healthcare.contract.ExerciseType;
import healthcare.contract.Joint;
import healthcare.contract.PoseEstimation;
import healthcare.contract.PostureResult;
import healthcare.contract.RuleFinding;

import java.util.ArrayList;
import java.util.List;

/**
 * 스쿼트규칙: 측면에서 촬영한 맨몸 스쿼트 최저점 자세의 판정 기준.
 *
 * <table>
 *   <caption>판정 항목과 허용 범위</caption>
 *   <tr><th>항목</th><th>계산</th><th>허용 범위</th></tr>
 *   <tr><td>무릎 각도</td><td>엉덩이-무릎-발목 각도</td><td>70°~110°</td></tr>
 *   <tr><td>상체 기울기</td><td>엉덩이→어깨 선의 수직 대비 기울기</td><td>0°~50°</td></tr>
 *   <tr><td>정강이 기울기</td><td>발목→무릎 선의 수직 대비 기울기</td><td>0°~40°</td></tr>
 * </table>
 */
public final class SquatRule implements ExerciseRule {

    /** 무릎 각도 항목 이름. */
    public static final String ITEM_KNEE = "무릎 각도";
    /** 상체 기울기 항목 이름. */
    public static final String ITEM_TORSO = "상체 기울기";
    /** 정강이 기울기 항목 이름. */
    public static final String ITEM_SHIN = "정강이 기울기";

    /** 무릎 각도 허용 최솟값(도). */
    public static final double KNEE_MIN = 70.0;
    /** 무릎 각도 허용 최댓값(도). */
    public static final double KNEE_MAX = 110.0;
    /** 상체 기울기 허용 최댓값(도). */
    public static final double TORSO_MAX = 50.0;
    /** 정강이 기울기 허용 최댓값(도). */
    public static final double SHIN_MAX = 40.0;

    /** 관절이 가려져 판정할 수 없을 때의 사유. */
    public static final String REASON_NOT_VISIBLE = "어깨·엉덩이·무릎·발목이 모두 보이도록 측면에서 전신을 촬영해 주세요.";

    static final String MSG_KNEE_ABOVE = "무릎을 더 굽혀 허벅지가 지면과 평행이 되도록 앉으세요.";
    static final String MSG_KNEE_BELOW = "너무 깊이 앉았습니다. 무릎 각도를 90° 정도로 유지하세요.";
    static final String MSG_TORSO = "상체가 너무 앞으로 숙여졌습니다. 가슴을 펴고 허리를 곧게 세우세요.";
    static final String MSG_SHIN = "무릎이 발끝보다 과도하게 앞으로 나왔습니다. 엉덩이를 뒤로 빼며 앉으세요.";

    private static final Joint[] LEFT = {Joint.LEFT_SHOULDER, Joint.LEFT_HIP, Joint.LEFT_KNEE, Joint.LEFT_ANKLE};
    private static final Joint[] RIGHT = {Joint.RIGHT_SHOULDER, Joint.RIGHT_HIP, Joint.RIGHT_KNEE, Joint.RIGHT_ANKLE};

    /**
     * 스쿼트 자세를 판정한다.
     *
     * <p>일처리 순서: ① 좌·우 중 어깨·엉덩이·무릎·발목의 신뢰도 합이 큰 쪽을 고른다
     * ② 네 관절 중 하나라도 신뢰도가 0.5 미만이면 판정 불가를 돌려준다
     * ③ 무릎 각도, 상체 기울기, 정강이 기울기를 계산해 허용 범위와 비교한다
     * ④ 항목들을 모아 점수·상태·피드백을 만든다.</p>
     *
     * @param pose 대표 인물의 관절 추정 정보
     * @return 스쿼트 판정 결과
     */
    @Override
    public PostureResult evaluate(PoseEstimation pose) {
        Joint[] side = ExerciseRules.useLeftSide(pose, LEFT, RIGHT) ? LEFT : RIGHT;
        Joint shoulder = side[0];
        Joint hip = side[1];
        Joint knee = side[2];
        Joint ankle = side[3];
        if (!ExerciseRules.allVisible(pose, shoulder, hip, knee, ankle)) {
            return PostureResult.unassessable(ExerciseType.SQUAT, REASON_NOT_VISIBLE, pose);
        }
        double kneeAngle = AngleCalculator.angle(pose.x(hip), pose.y(hip), pose.x(knee), pose.y(knee),
                pose.x(ankle), pose.y(ankle));
        double torsoLean = AngleCalculator.inclinationFromVertical(pose.x(hip), pose.y(hip),
                pose.x(shoulder), pose.y(shoulder));
        double shinLean = AngleCalculator.inclinationFromVertical(pose.x(ankle), pose.y(ankle),
                pose.x(knee), pose.y(knee));
        if (Double.isNaN(kneeAngle) || Double.isNaN(torsoLean) || Double.isNaN(shinLean)) {
            return PostureResult.unassessable(ExerciseType.SQUAT, REASON_NOT_VISIBLE, pose);
        }
        List<RuleFinding> findings = new ArrayList<>();
        findings.add(ExerciseRules.finding(ITEM_KNEE, kneeAngle, KNEE_MIN, KNEE_MAX,
                MSG_KNEE_ABOVE, MSG_KNEE_BELOW, hip, knee, ankle));
        findings.add(ExerciseRules.finding(ITEM_TORSO, torsoLean, 0.0, TORSO_MAX,
                MSG_TORSO, MSG_TORSO, shoulder, hip));
        findings.add(ExerciseRules.finding(ITEM_SHIN, shinLean, 0.0, SHIN_MAX,
                MSG_SHIN, MSG_SHIN, knee, ankle));
        return ExerciseRules.summarize(ExerciseType.SQUAT, findings, pose);
    }
}
