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
 * {@link PushupRule} 단위 시험: 푸시업 판정 기준(몸통 일직선·팔꿈치 각도).
 */
@DisplayName("푸시업 판정 규칙")
class PushupRuleTest {

    private static final double EPS = 1e-6;

    private final PushupRule rule = new PushupRule();

    private static RuleFinding finding(PostureResult result, String item) {
        return result.getFindings().stream().filter(f -> f.getItem().equals(item)).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("TC-15 몸이 일직선이고 팔꿈치가 90°이면 '기준 적합' 100점이다")
    void goodPushupIsAcceptable() {
        PostureResult result = rule.evaluate(PoseFixtures.pushup(175, true, 90, 5));

        assertEquals(AssessmentStatus.ACCEPTABLE, result.getStatus());
        assertEquals(ExerciseType.PUSHUP, result.getExerciseType());
        assertEquals(100, result.getScore());
        assertEquals(ExerciseRules.ACCEPTABLE_FEEDBACK, result.getFeedback());
        assertEquals(2, result.getFindings().size());
    }

    @Test
    @DisplayName("관절 좌표에서 두 항목의 각도를 정확히 계산한다")
    void measuresAngles() {
        PostureResult result = rule.evaluate(PoseFixtures.pushup(168, true, 75, 10));

        assertEquals(168.0, finding(result, PushupRule.ITEM_BODY_LINE).getMeasured(), EPS);
        assertEquals(75.0, finding(result, PushupRule.ITEM_ELBOW).getMeasured(), EPS);
    }

    @Test
    @DisplayName("TC-16 엉덩이가 처지면(140°) '교정 필요'이며 복부에 힘을 주도록 안내한다")
    void saggingHipNeedsCorrection() {
        PostureResult result = rule.evaluate(PoseFixtures.pushup(140, true, 90, 5));

        assertEquals(AssessmentStatus.NEEDS_CORRECTION, result.getStatus());
        assertEquals(PushupRule.MSG_HIP_SAG, result.getFeedback());
        // 몸통 20° 미달 → 50점, 팔꿈치 100점 → 75
        assertEquals(75, result.getScore());
    }

    @Test
    @DisplayName("엉덩이가 들리면 엉덩이를 낮추도록 안내한다")
    void pikedHipNeedsCorrection() {
        PostureResult result = rule.evaluate(PoseFixtures.pushup(140, false, 90, 5));

        assertEquals(AssessmentStatus.NEEDS_CORRECTION, result.getStatus());
        assertEquals(PushupRule.MSG_HIP_PIKE, result.getFeedback());
    }

    @Test
    @DisplayName("팔을 덜 굽히면(150°) 더 내려가도록 안내한다")
    void straightArmNeedsCorrection() {
        PostureResult result = rule.evaluate(PoseFixtures.pushup(178, true, 150, 5));

        assertEquals(AssessmentStatus.NEEDS_CORRECTION, result.getStatus());
        assertEquals(PushupRule.MSG_ELBOW_ABOVE, result.getFeedback());
        // 팔꿈치 40° 초과 → 0점 → (100+0)/2 = 50
        assertEquals(50, result.getScore());
    }

    @Test
    @DisplayName("너무 깊이 내려가면(40°) 각도를 유지하도록 안내한다")
    void tooDeepNeedsCorrection() {
        PostureResult result = rule.evaluate(PoseFixtures.pushup(178, true, 40, 5));

        assertEquals(PushupRule.MSG_ELBOW_BELOW, result.getFeedback());
        assertEquals(75, result.getScore());
    }

    @Test
    @DisplayName("두 항목이 모두 벗어나면 많이 벗어난 항목부터 안내한다")
    void feedbackIsOrderedByDeviation() {
        PostureResult result = rule.evaluate(PoseFixtures.pushup(150, true, 140, 5));

        // 팔꿈치 30° 초과, 몸통 10° 미달
        assertEquals(PushupRule.MSG_ELBOW_ABOVE + "\n" + PushupRule.MSG_HIP_SAG, result.getFeedback());
        assertEquals(50, result.getScore());
    }

    @Test
    @DisplayName("TC-17 서 있는 자세는 푸시업으로 볼 수 없어 '판정 불가'이다")
    void standingPersonIsUnassessable() {
        PostureResult result = rule.evaluate(PoseFixtures.pushup(178, true, 160, 85));

        assertEquals(AssessmentStatus.UNASSESSABLE, result.getStatus());
        assertEquals(PushupRule.REASON_NOT_PUSHUP, result.getReason());
        assertEquals(0, result.getScore());
        assertTrue(result.getFindings().isEmpty());
    }

    @Test
    @DisplayName("몸의 기울기 35°까지는 엎드린 자세로 인정한다")
    void bodyInclinationLimit() {
        assertTrue(rule.evaluate(PoseFixtures.pushup(175, true, 90, 34)).isAssessable());
        assertFalse(rule.evaluate(PoseFixtures.pushup(175, true, 90, 36)).isAssessable());
    }

    @Test
    @DisplayName("손목이 가려지면 '판정 불가'이다")
    void hiddenWristIsUnassessable() {
        PoseEstimation pose = PoseFixtures.pushupBuilder(175, true, 90, 5)
                .confidence(Joint.RIGHT_WRIST, 0.3)
                .confidence(Joint.LEFT_WRIST, 0.1)
                .build(1);

        PostureResult result = rule.evaluate(pose);

        assertEquals(AssessmentStatus.UNASSESSABLE, result.getStatus());
        assertEquals(PushupRule.REASON_NOT_VISIBLE, result.getReason());
        assertFalse(result.isAssessable());
    }

    @Test
    @DisplayName("무릎은 푸시업 판정에 필요하지 않다")
    void kneeIsNotRequired() {
        PoseEstimation pose = PoseFixtures.pushupBuilder(175, true, 90, 5)
                .confidence(Joint.RIGHT_KNEE, 0.0)
                .confidence(Joint.LEFT_KNEE, 0.0)
                .build(1);

        assertTrue(rule.evaluate(pose).isAssessable());
    }

    @Test
    @DisplayName("반대 방향을 보고 있어도 같은 결과가 나온다")
    void mirroredPoseGivesSameResult() {
        PostureResult headRight = rule.evaluate(PoseFixtures.pushup(140, true, 90, 5));
        PostureResult headLeft = rule.evaluate(PoseFixtures.pushupBuilder(140, true, 90, 5).mirror(1000).build(1));

        assertEquals(headRight.getStatus(), headLeft.getStatus());
        assertEquals(headRight.getScore(), headLeft.getScore());
        assertEquals(headRight.getFeedback(), headLeft.getFeedback());
    }
}
