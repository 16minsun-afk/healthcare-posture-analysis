package healthcare.ai;

import healthcare.contract.AnalysisException;
import healthcare.contract.AssessmentStatus;
import healthcare.contract.AuthCredential;
import healthcare.contract.AuthRejectedException;
import healthcare.contract.ExercisePhoto;
import healthcare.contract.ExerciseType;
import healthcare.contract.PhotoSource;
import healthcare.contract.PoseEstimation;
import healthcare.contract.PostureResult;
import healthcare.testutil.PoseFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link AIAnalysisServer} 단위 시험: 인증 확인, 사람 수에 따른 판정 불가, 임시 사진 폐기.
 *
 * <p>YOLO 모델 대신 고정된 관절 좌표를 돌려주는 대역 추정기를 사용한다.</p>
 */
@DisplayName("AI 분석 서버")
class AIAnalysisServerTest {

    private static final AuthCredential VALID = new AuthCredential("valid-token");

    @TempDir
    Path tempDir;

    private ExercisePhoto photo;
    private PoseEstimation nextPose;
    private boolean estimatorFails;
    private int estimateCalls;
    private BufferedImage lastImage;
    private AIAnalysisServer server;

    @BeforeEach
    void setUp() throws IOException {
        Path file = tempDir.resolve("photo.png");
        ImageIO.write(new BufferedImage(64, 48, BufferedImage.TYPE_INT_RGB), "png", file.toFile());
        photo = ExercisePhoto.of(file, PhotoSource.GALLERY);
        nextPose = PoseFixtures.squat(90, 30, 20);
        PoseEstimator estimator = image -> {
            estimateCalls++;
            lastImage = image;
            if (estimatorFails) {
                throw new IllegalStateException("추론 실패");
            }
            return nextPose;
        };
        server = new AIAnalysisServer(estimator, VALID::equals);
    }

    @Test
    @DisplayName("유효한 인증 정보와 사진으로 요청하면 판정 결과를 돌려준다")
    void analyzeReturnsResult() throws AnalysisException {
        PostureResult result = server.analyze(photo, ExerciseType.SQUAT, VALID);

        assertEquals(AssessmentStatus.ACCEPTABLE, result.getStatus());
        assertEquals(1, estimateCalls);
        assertNotNull(lastImage);
        assertEquals(64, lastImage.getWidth());
        assertEquals(48, lastImage.getHeight());
    }

    @Test
    @DisplayName("TC-18 인증 정보가 유효하지 않으면 분석하지 않고 인증을 거부한다")
    void invalidCredentialIsRejected() {
        assertThrows(AuthRejectedException.class,
                () -> server.analyze(photo, ExerciseType.SQUAT, new AuthCredential("expired-token")));
        assertThrows(AuthRejectedException.class, () -> server.analyze(photo, ExerciseType.SQUAT, null));
        assertEquals(0, estimateCalls);
    }

    @Test
    @DisplayName("TC-19 사진에 사람이 없으면 '판정 불가'이다")
    void noPersonIsUnassessable() throws AnalysisException {
        nextPose = PoseEstimation.empty();

        PostureResult result = server.analyze(photo, ExerciseType.SQUAT, VALID);

        assertEquals(AssessmentStatus.UNASSESSABLE, result.getStatus());
        assertEquals(AIAnalysisServer.REASON_NO_PERSON, result.getReason());
        assertEquals(PostureResult.UNASSESSABLE_FEEDBACK, result.getFeedback());
        assertEquals(0, result.getScore());
    }

    @Test
    @DisplayName("TC-20 여러 사람이 감지되면 '판정 불가'이다")
    void multiplePeopleIsUnassessable() throws AnalysisException {
        nextPose = PoseFixtures.squatBuilder(90, 30, 20).build(2);

        PostureResult result = server.analyze(photo, ExerciseType.SQUAT, VALID);

        assertEquals(AssessmentStatus.UNASSESSABLE, result.getStatus());
        assertEquals(AIAnalysisServer.REASON_MULTIPLE_PEOPLE, result.getReason());
    }

    @Test
    @DisplayName("운동 종류에 맞는 기준으로 판정한다")
    void usesRuleForExerciseType() throws AnalysisException {
        nextPose = PoseFixtures.pushup(175, true, 90, 5);

        PostureResult pushup = server.analyze(photo, ExerciseType.PUSHUP, VALID);
        assertEquals(ExerciseType.PUSHUP, pushup.getExerciseType());
        assertEquals(AssessmentStatus.ACCEPTABLE, pushup.getStatus());

        nextPose = PoseFixtures.squat(140, 20, 15);
        PostureResult squat = server.analyze(photo, ExerciseType.SQUAT, VALID);
        assertEquals(ExerciseType.SQUAT, squat.getExerciseType());
        assertEquals(AssessmentStatus.NEEDS_CORRECTION, squat.getStatus());
    }

    @Test
    @DisplayName("사진 파일이 없으면 분석 오류로 알린다")
    void missingPhotoIsAnalysisError() {
        ExercisePhoto missing = ExercisePhoto.of(tempDir.resolve("missing.png"), PhotoSource.GALLERY);

        AnalysisException error = assertThrows(AnalysisException.class,
                () -> server.analyze(missing, ExerciseType.SQUAT, VALID));

        assertFalse(error instanceof AuthRejectedException);
        assertEquals(0, estimateCalls);
    }

    @Test
    @DisplayName("사진이 아닌 파일은 분석 오류로 알린다")
    void corruptPhotoIsAnalysisError() throws IOException {
        Path broken = tempDir.resolve("broken.png");
        Files.writeString(broken, "이것은 사진이 아닙니다");

        assertThrows(AnalysisException.class,
                () -> server.analyze(ExercisePhoto.of(broken, PhotoSource.GALLERY), ExerciseType.SQUAT, VALID));
    }

    @Test
    @DisplayName("지원하지 않는 형식의 파일은 분석 오류로 알린다")
    void unsupportedFormatIsAnalysisError() throws IOException {
        Path text = tempDir.resolve("memo.txt");
        Files.writeString(text, "memo");

        assertThrows(AnalysisException.class,
                () -> server.analyze(ExercisePhoto.of(text, PhotoSource.GALLERY), ExerciseType.SQUAT, VALID));
    }

    @Test
    @DisplayName("추론 중 오류가 나면 분석 오류로 바꿔 알린다")
    void estimatorFailureIsAnalysisError() {
        estimatorFails = true;

        AnalysisException error = assertThrows(AnalysisException.class,
                () -> server.analyze(photo, ExerciseType.SQUAT, VALID));

        assertTrue(error.getMessage().contains("추론 실패"));
    }

    @Test
    @DisplayName("TC-21 분석이 끝나면 성공·실패와 관계없이 임시 사진을 폐기한다")
    void temporaryPhotoIsDisposed() throws AnalysisException {
        server.analyze(photo, ExerciseType.SQUAT, VALID);
        assertFalse(server.hasTemporaryPhoto());

        estimatorFails = true;
        assertThrows(AnalysisException.class, () -> server.analyze(photo, ExerciseType.SQUAT, VALID));
        assertFalse(server.hasTemporaryPhoto());
    }

    @Test
    @DisplayName("관절 추정만 따로 요청할 수 있고, 폐기 전까지 임시 사진을 보관한다")
    void estimatePoseKeepsTemporaryPhotoUntilDisposed() throws AnalysisException {
        PoseEstimation pose = server.estimatePose(photo);

        assertEquals(1, pose.getPersonCount());
        assertTrue(server.hasTemporaryPhoto());

        server.disposeTemporaryPhoto();
        assertFalse(server.hasTemporaryPhoto());
    }
}
