package healthcare.ai;

import healthcare.contract.ExerciseType;
import healthcare.contract.Joint;
import healthcare.contract.PoseEstimation;
import healthcare.contract.PostureResult;
import healthcare.contract.RuleFinding;

import java.util.ArrayList;
import java.util.List;

/**
 * 푸시업규칙: 측면에서 촬영한 푸시업 최저점 자세의 판정 기준.
 *
 * <table>
 *   <caption>판정 항목과 허용 범위</caption>
 *   <tr><th>항목</th><th>계산</th><th>허용 범위</th></tr>
 *   <tr><td>몸통 일직선</td><td>어깨-엉덩이-발목 각도</td><td>160°~180°</td></tr>
 *   <tr><td>팔꿈치 각도</td><td>어깨-팔꿈치-손목 각도</td><td>60°~110°</td></tr>
 * </table>
 *
 * <p>어깨→발목 선이 수평에서 35°보다 더 기울어져 있으면 엎드린 자세가 아니라고 보고
 * 판정 불가로 처리한다.</p>
 */
public final class PushupRule implements ExerciseRule {

    /** 몸통 일직선 항목 이름. */
    public static final String ITEM_BODY_LINE = "몸통 일직선";
    /** 팔꿈치 각도 항목 이름. */
    public static final String ITEM_ELBOW = "팔꿈치 각도";

    /** 몸통 일직선 허용 최솟값(도). */
    public static final double BODY_LINE_MIN = 160.0;
    /** 팔꿈치 각도 허용 최솟값(도). */
    public static final double ELBOW_MIN = 60.0;
    /** 팔꿈치 각도 허용 최댓값(도). */
    public static final double ELBOW_MAX = 110.0;
    /** 엎드린 자세로 인정하는 몸의 수평 대비 최대 기울기(도). */
    public static final double MAX_BODY_INCLINATION = 35.0;

    /** 관절이 가려져 판정할 수 없을 때의 사유. */
    public static final String REASON_NOT_VISIBLE = "어깨·팔꿈치·손목·엉덩이·발목이 모두 보이도록 측면에서 전신을 촬영해 주세요.";
    /** 엎드린 자세가 아닐 때의 사유. */
    public static final String REASON_NOT_PUSHUP = "푸시업 자세(엎드린 측면 자세)가 확인되지 않습니다.";

    static final String MSG_HIP_SAG = "엉덩이가 아래로 처졌습니다. 복부에 힘을 주어 몸을 일직선으로 만드세요.";
    static final String MSG_HIP_PIKE = "엉덩이가 위로 들렸습니다. 엉덩이를 낮춰 몸을 일직선으로 만드세요.";
    static final String MSG_ELBOW_ABOVE = "팔꿈치를 90° 정도까지 굽혀 가슴을 더 내리세요.";
    static final String MSG_ELBOW_BELOW = "너무 깊이 내려갔습니다. 팔꿈치 각도를 90° 정도로 유지하세요.";

    private static final Joint[] LEFT = {Joint.LEFT_SHOULDER, Joint.LEFT_ELBOW, Joint.LEFT_WRIST,
        Joint.LEFT_HIP, Joint.LEFT_ANKLE};
    private static final Joint[] RIGHT = {Joint.RIGHT_SHOULDER, Joint.RIGHT_ELBOW, Joint.RIGHT_WRIST,
        Joint.RIGHT_HIP, Joint.RIGHT_ANKLE};

    /**
     * 푸시업 자세를 판정한다.
     *
     * <p>일처리 순서: ① 좌·우 중 어깨·팔꿈치·손목·엉덩이·발목의 신뢰도 합이 큰 쪽을 고른다
     * ② 다섯 관절 중 하나라도 신뢰도가 0.5 미만이면 판정 불가를 돌려준다
     * ③ 어깨→발목 선의 수평 대비 기울기가 35°를 넘으면 판정 불가를 돌려준다
     * ④ 몸통 일직선(어깨-엉덩이-발목)과 팔꿈치 각도를 허용 범위와 비교한다.
     * 엉덩이가 어깨-발목 선보다 아래에 있으면 "처짐", 위에 있으면 "들림"으로 안내한다.</p>
     *
     * @param pose 대표 인물의 관절 추정 정보
     * @return 푸시업 판정 결과
     */
    @Override
    public PostureResult evaluate(PoseEstimation pose) {
        Joint[] side = ExerciseRules.useLeftSide(pose, LEFT, RIGHT) ? LEFT : RIGHT;
        Joint shoulder = side[0];
        Joint elbow = side[1];
        Joint wrist = side[2];
        Joint hip = side[3];
        Joint ankle = side[4];
        if (!ExerciseRules.allVisible(pose, shoulder, elbow, wrist, hip, ankle)) {
            return PostureResult.unassessable(ExerciseType.PUSHUP, REASON_NOT_VISIBLE, pose);
        }
        double bodyInclination = AngleCalculator.inclinationFromHorizontal(pose.x(shoulder), pose.y(shoulder),
                pose.x(ankle), pose.y(ankle));
        if (Double.isNaN(bodyInclination) || bodyInclination > MAX_BODY_INCLINATION) {
            return PostureResult.unassessable(ExerciseType.PUSHUP, REASON_NOT_PUSHUP, pose);
        }
        double bodyLine = AngleCalculator.angle(pose.x(shoulder), pose.y(shoulder), pose.x(hip), pose.y(hip),
                pose.x(ankle), pose.y(ankle));
        double elbowAngle = AngleCalculator.angle(pose.x(shoulder), pose.y(shoulder), pose.x(elbow), pose.y(elbow),
                pose.x(wrist), pose.y(wrist));
        if (Double.isNaN(bodyLine) || Double.isNaN(elbowAngle)) {
            return PostureResult.unassessable(ExerciseType.PUSHUP, REASON_NOT_VISIBLE, pose);
        }
        // 어깨-발목 선 위에서 엉덩이의 x 위치에 해당하는 y. 엉덩이가 이보다 아래(y가 큼)이면 처진 것이다.
        double ratio = (pose.x(hip) - pose.x(shoulder)) / (pose.x(ankle) - pose.x(shoulder));
        double lineY = pose.y(shoulder) + (pose.y(ankle) - pose.y(shoulder)) * ratio;
        String hipMessage = pose.y(hip) > lineY ? MSG_HIP_SAG : MSG_HIP_PIKE;

        List<RuleFinding> findings = new ArrayList<>();
        findings.add(ExerciseRules.finding(ITEM_BODY_LINE, bodyLine, BODY_LINE_MIN, 180.0,
                hipMessage, hipMessage, shoulder, hip, ankle));
        findings.add(ExerciseRules.finding(ITEM_ELBOW, elbowAngle, ELBOW_MIN, ELBOW_MAX,
                MSG_ELBOW_ABOVE, MSG_ELBOW_BELOW, shoulder, elbow, wrist));
        return ExerciseRules.summarize(ExerciseType.PUSHUP, findings, pose);
    }
}
