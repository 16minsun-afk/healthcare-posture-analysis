package healthcare.ai;

import healthcare.contract.AssessmentStatus;
import healthcare.contract.ExerciseType;
import healthcare.contract.Joint;
import healthcare.contract.PoseEstimation;
import healthcare.contract.PostureResult;
import healthcare.contract.RuleFinding;
import healthcare.testutil.PoseFixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link SquatRule} 단위 시험: 스쿼트 판정 기준(무릎 각도·상체 기울기·정강이 기울기).
 */
@DisplayName("스쿼트 판정 규칙")
class SquatRuleTest {

    private static final double EPS = 1e-6;

    private final SquatRule rule = new SquatRule();

    private static RuleFinding finding(PostureResult result, String item) {
        return result.getFindings().stream().filter(f -> f.getItem().equals(item)).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("TC-11 기준 범위 안의 스쿼트는 '기준 적합' 100점이다")
    void goodSquatIsAcceptable() {
        PostureResult result = rule.evaluate(PoseFixtures.squat(90, 30, 20));

        assertEquals(AssessmentStatus.ACCEPTABLE, result.getStatus());
        assertEquals(ExerciseType.SQUAT, result.getExerciseType());
        assertEquals(100, result.getScore());
        assertEquals(ExerciseRules.ACCEPTABLE_FEEDBACK, result.getFeedback());
        assertTrue(result.isAssessable());
        assertEquals(3, result.getFindings().size());
        assertTrue(result.getFindings().stream().allMatch(RuleFinding::isSatisfied));
    }

    @Test
    @DisplayName("관절 좌표에서 세 항목의 각도를 정확히 계산한다")
    void measuresAngles() {
        PostureResult result = rule.evaluate(PoseFixtures.squat(95, 35, 25));

        assertEquals(95.0, finding(result, SquatRule.ITEM_KNEE).getMeasured(), EPS);
        assertEquals(35.0, finding(result, SquatRule.ITEM_TORSO).getMeasured(), EPS);
        assertEquals(25.0, finding(result, SquatRule.ITEM_SHIN).getMeasured(), EPS);
        assertEquals(70.0, finding(result, SquatRule.ITEM_KNEE).getMin(), EPS);
        assertEquals(110.0, finding(result, SquatRule.ITEM_KNEE).getMax(), EPS);
    }

    @Test
    @DisplayName("TC-12 덜 앉은 스쿼트(무릎 140°)는 '교정 필요'이며 더 앉도록 안내한다")
    void shallowSquatNeedsCorrection() {
        PostureResult result = rule.evaluate(PoseFixtures.squat(140, 20, 15));

        assertEquals(AssessmentStatus.NEEDS_CORRECTION, result.getStatus());
        assertEquals(SquatRule.MSG_KNEE_ABOVE, result.getFeedback());
        assertFalse(finding(result, SquatRule.ITEM_KNEE).isSatisfied());
        // 무릎 30° 초과 → 100 - 2.5×30 = 25점, 나머지 100점 → (25+100+100)/3 = 75
        assertEquals(75, result.getScore());
    }

    @Test
    @DisplayName("너무 깊이 앉은 스쿼트(무릎 50°)는 각도를 유지하도록 안내한다")
    void tooDeepSquatNeedsCorrection() {
        PostureResult result = rule.evaluate(PoseFixtures.squat(50, 30, 20));

        assertEquals(AssessmentStatus.NEEDS_CORRECTION, result.getStatus());
        assertEquals(SquatRule.MSG_KNEE_BELOW, result.getFeedback());
        assertEquals(83, result.getScore());
    }

    @Test
    @DisplayName("TC-13 상체를 과도하게 숙이면(65°) 허리를 세우도록 안내한다")
    void leaningTorsoNeedsCorrection() {
        PostureResult result = rule.evaluate(PoseFixtures.squat(90, 65, 20));

        assertEquals(AssessmentStatus.NEEDS_CORRECTION, result.getStatus());
        assertEquals(SquatRule.MSG_TORSO, result.getFeedback());
        // 상체 15° 초과 → 62.5점 → (100+62.5+100)/3 = 87.5 → 반올림 88
        assertEquals(88, result.getScore());
    }

    @Test
    @DisplayName("무릎이 과도하게 앞으로 나오면(정강이 55°) 엉덩이를 빼도록 안내한다")
    void forwardKneeNeedsCorrection() {
        PostureResult result = rule.evaluate(PoseFixtures.squat(90, 30, 55));

        assertEquals(AssessmentStatus.NEEDS_CORRECTION, result.getStatus());
        assertEquals(SquatRule.MSG_SHIN, result.getFeedback());
        assertFalse(finding(result, SquatRule.ITEM_SHIN).isSatisfied());
    }

    @Test
    @DisplayName("여러 항목이 벗어나면 많이 벗어난 항목부터 줄바꿈으로 안내한다")
    void feedbackIsOrderedByDeviation() {
        PostureResult result = rule.evaluate(PoseFixtures.squat(150, 60, 20));

        assertEquals(SquatRule.MSG_KNEE_ABOVE + "\n" + SquatRule.MSG_TORSO, result.getFeedback());
        // 무릎 40° 초과 → 0점, 상체 10° 초과 → 75점, 정강이 100점 → 175/3 = 58.3 → 58
        assertEquals(58, result.getScore());
    }

    @Test
    @DisplayName("항목 점수는 0점 아래로 내려가지 않는다")
    void itemScoreHasFloor() {
        PostureResult result = rule.evaluate(PoseFixtures.squat(178, 5, 3));

        assertEquals(AssessmentStatus.NEEDS_CORRECTION, result.getStatus());
        // 무릎 68° 초과 → 0점, 나머지 100점 → 200/3 = 66.7 → 67
        assertEquals(67, result.getScore());
    }

    @Test
    @DisplayName("허용 범위의 경계값은 적합으로 판정한다")
    void boundariesAreInclusive() {
        assertTrue(ExerciseRules.finding("무릎 각도", 110.0, 70, 110, "초과", "미만", Joint.LEFT_KNEE).isSatisfied());
        assertTrue(ExerciseRules.finding("무릎 각도", 70.0, 70, 110, "초과", "미만", Joint.LEFT_KNEE).isSatisfied());
        RuleFinding above = ExerciseRules.finding("무릎 각도", 110.1, 70, 110, "초과", "미만", Joint.LEFT_KNEE);
        RuleFinding below = ExerciseRules.finding("무릎 각도", 69.9, 70, 110, "초과", "미만", Joint.LEFT_KNEE);
        assertFalse(above.isSatisfied());
        assertEquals("초과", above.getMessage());
        assertFalse(below.isSatisfied());
        assertEquals("미만", below.getMessage());
        assertEquals(100.0 - 2.5 * 0.1, ExerciseRules.itemScore(above), 1e-6);
    }

    @Test
    @DisplayName("TC-14 발목이 가려지면 '판정 불가'이며 점수와 항목이 없다")
    void hiddenJointIsUnassessable() {
        PoseEstimation pose = PoseFixtures.squatBuilder(90, 30, 20)
                .confidence(Joint.RIGHT_ANKLE, 0.2)
                .confidence(Joint.LEFT_ANKLE, 0.1)
                .build(1);

        PostureResult result = rule.evaluate(pose);

        assertEquals(AssessmentStatus.UNASSESSABLE, result.getStatus());
        assertEquals(SquatRule.REASON_NOT_VISIBLE, result.getReason());
        assertEquals(PostureResult.UNASSESSABLE_FEEDBACK, result.getFeedback());
        assertEquals(0, result.getScore());
        assertTrue(result.getFindings().isEmpty());
        assertFalse(result.isAssessable());
    }

    @Test
    @DisplayName("신뢰도 0.5는 관측된 것으로, 0.49는 가려진 것으로 본다")
    void visibilityThreshold() {
        PoseEstimation atThreshold = PoseFixtures.squatBuilder(90, 30, 20)
                .confidence(Joint.RIGHT_KNEE, 0.5).confidence(Joint.LEFT_KNEE, 0.0).build(1);
        PoseEstimation belowThreshold = PoseFixtures.squatBuilder(90, 30, 20)
                .confidence(Joint.RIGHT_KNEE, 0.49).confidence(Joint.LEFT_KNEE, 0.0).build(1);

        assertTrue(rule.evaluate(atThreshold).isAssessable());
        assertFalse(rule.evaluate(belowThreshold).isAssessable());
    }

    @Test
    @DisplayName("좌·우 중 신뢰도 합이 큰 쪽(카메라에 가까운 쪽)의 관절로 판정한다")
    void usesMoreConfidentSide() {
        PostureResult right = rule.evaluate(PoseFixtures.squat(90, 30, 20));
        assertTrue(finding(right, SquatRule.ITEM_KNEE).getJoints().contains(Joint.RIGHT_KNEE));

        PoseEstimation leftNear = PoseFixtures.squatBuilder(90, 30, 20)
                .confidence(Joint.RIGHT_SHOULDER, 0.3).confidence(Joint.RIGHT_HIP, 0.3)
                .confidence(Joint.RIGHT_KNEE, 0.3).confidence(Joint.RIGHT_ANKLE, 0.3)
                .build(1);
        PostureResult left = rule.evaluate(leftNear);
        assertTrue(left.isAssessable());
        assertTrue(finding(left, SquatRule.ITEM_KNEE).getJoints().contains(Joint.LEFT_KNEE));
    }

    @Test
    @DisplayName("반대 방향을 보고 있어도 같은 결과가 나온다")
    void mirroredPoseGivesSameResult() {
        PostureResult facingRight = rule.evaluate(PoseFixtures.squat(140, 55, 20));
        PostureResult facingLeft = rule.evaluate(PoseFixtures.squatBuilder(140, 55, 20).mirror(960).build(1));

        assertEquals(facingRight.getStatus(), facingLeft.getStatus());
        assertEquals(facingRight.getScore(), facingLeft.getScore());
        assertEquals(facingRight.getFeedback(), facingLeft.getFeedback());
    }

    @Test
    @DisplayName("판정 근거에 항목별 측정값과 허용 범위를 남긴다")
    void reasonListsMeasurements() {
        PostureResult result = rule.evaluate(PoseFixtures.squat(90, 30, 20));

        assertEquals("무릎 각도 90.0° (허용 70°~110°) / 상체 기울기 30.0° (허용 0°~50°) / 정강이 기울기 20.0° (허용 0°~40°)",
                result.getReason());
    }

    @Test
    @DisplayName("운동 종류에 맞는 규칙을 고른다")
    void rulesAreSelectedByType() {
        assertTrue(ExerciseRules.forType(ExerciseType.SQUAT) instanceof SquatRule);
        assertTrue(ExerciseRules.forType(ExerciseType.PUSHUP) instanceof PushupRule);
    }
}
