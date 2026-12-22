package healthcare.ai;

import healthcare.contract.AnalysisException;
import healthcare.contract.AssessmentStatus;
import healthcare.contract.AuthCredential;
import healthcare.contract.ExercisePhoto;
import healthcare.contract.ExerciseType;
import healthcare.contract.PhotoSource;
import healthcare.contract.PostureResult;
import healthcare.contract.RuleFinding;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 실제 YOLO11n-pose 모델과 합성 샘플 사진({@code samples/})으로 분석 흐름 전체를 확인하는 통합 시험.
 *
 * <p>모델의 추정값은 실행 환경에 따라 소수점 아래에서 달라질 수 있으므로, 각도의 정확한 값이 아니라
 * 판정 상태와 위반 항목만 확인한다. 샘플은 허용 범위에서 10° 이상 여유가 있는 자세로 만들었다.</p>
 */
@DisplayName("YOLO Pose 통합 시험 (실제 모델 + 샘플 사진)")
class YoloPoseIntegrationTest {

    private static final AuthCredential CREDENTIAL = new AuthCredential("integration-test-token");

    private static YoloPoseEstimator estimator;
    private static AIAnalysisServer server;

    @BeforeAll
    static void loadModel() {
        estimator = new YoloPoseEstimator();
        server = new AIAnalysisServer(estimator, credential -> true);
    }

    @AfterAll
    static void closeModel() {
        estimator.close();
    }

    private static PostureResult analyze(String fileName, ExerciseType type) throws AnalysisException {
        Path path = Paths.get(System.getProperty("basedir", "."), "samples", fileName);
        assertTrue(Files.isRegularFile(path), "샘플 사진이 없습니다: " + path);
        return server.analyze(ExercisePhoto.of(path, PhotoSource.GALLERY), type, CREDENTIAL);
    }

    private static RuleFinding finding(PostureResult result, String item) {
        return result.getFindings().stream().filter(f -> f.getItem().equals(item)).findFirst()
                .orElseThrow(() -> new AssertionError("판정 항목이 없습니다: " + item));
    }

    @Test
    @DisplayName("TC-35 기준에 맞는 스쿼트 사진은 '기준 적합'으로 판정한다")
    void goodSquatIsAcceptable() throws AnalysisException {
        PostureResult result = analyze("squat_good.png", ExerciseType.SQUAT);

        assertEquals(1, result.getPose().getPersonCount());
        assertEquals(AssessmentStatus.ACCEPTABLE, result.getStatus());
        assertTrue(result.getFindings().stream().allMatch(RuleFinding::isSatisfied));
        assertEquals(100, result.getScore());
    }

    @Test
    @DisplayName("TC-36 덜 앉은 스쿼트 사진은 무릎 각도 때문에 '교정 필요'로 판정한다")
    void shallowSquatNeedsCorrection() throws AnalysisException {
        PostureResult result = analyze("squat_shallow.png", ExerciseType.SQUAT);

        assertEquals(AssessmentStatus.NEEDS_CORRECTION, result.getStatus());
        assertFalse(finding(result, SquatRule.ITEM_KNEE).isSatisfied());
        assertTrue(finding(result, SquatRule.ITEM_TORSO).isSatisfied());
        assertTrue(result.getScore() < 100);
    }

    @Test
    @DisplayName("TC-37 상체를 과도하게 숙인 스쿼트 사진은 상체 기울기 때문에 '교정 필요'로 판정한다")
    void leaningSquatNeedsCorrection() throws AnalysisException {
        PostureResult result = analyze("squat_lean.png", ExerciseType.SQUAT);

        assertEquals(AssessmentStatus.NEEDS_CORRECTION, result.getStatus());
        assertFalse(finding(result, SquatRule.ITEM_TORSO).isSatisfied());
        assertTrue(finding(result, SquatRule.ITEM_KNEE).isSatisfied());
    }

    @Test
    @DisplayName("TC-38 팔을 덜 굽힌 푸시업 사진은 팔꿈치 각도 때문에 '교정 필요'로 판정한다")
    void shallowPushupNeedsCorrection() throws AnalysisException {
        PostureResult result = analyze("pushup_shallow.png", ExerciseType.PUSHUP);

        assertEquals(AssessmentStatus.NEEDS_CORRECTION, result.getStatus());
        assertFalse(finding(result, PushupRule.ITEM_ELBOW).isSatisfied());
        assertTrue(finding(result, PushupRule.ITEM_BODY_LINE).isSatisfied());
    }

    @Test
    @DisplayName("TC-39 두 사람이 찍힌 사진은 '판정 불가'로 판정한다")
    void twoPeopleIsUnassessable() throws AnalysisException {
        PostureResult result = analyze("two_people.png", ExerciseType.SQUAT);

        assertEquals(2, result.getPose().getPersonCount());
        assertEquals(AssessmentStatus.UNASSESSABLE, result.getStatus());
        assertEquals(AIAnalysisServer.REASON_MULTIPLE_PEOPLE, result.getReason());
    }

    @Test
    @DisplayName("TC-40 사람이 없는 사진은 '판정 불가'로 판정한다")
    void emptyRoomIsUnassessable() throws AnalysisException {
        PostureResult result = analyze("empty_room.png", ExerciseType.SQUAT);

        assertEquals(0, result.getPose().getPersonCount());
        assertEquals(AssessmentStatus.UNASSESSABLE, result.getStatus());
        assertEquals(AIAnalysisServer.REASON_NO_PERSON, result.getReason());
    }

    @Test
    @DisplayName("TC-41 스쿼트 사진을 푸시업으로 분석하면 '판정 불가'로 판정한다")
    void squatPhotoAssessedAsPushupIsUnassessable() throws AnalysisException {
        PostureResult result = analyze("squat_good.png", ExerciseType.PUSHUP);

        assertEquals(AssessmentStatus.UNASSESSABLE, result.getStatus());
        assertFalse(server.hasTemporaryPhoto(), "분석이 끝나면 임시 사진을 폐기해야 한다");
    }
}
