package healthcare.posture;

import healthcare.ai.AIAnalysisServer;
import healthcare.ai.PoseEstimator;
import healthcare.auth.AuthSession;
import healthcare.contract.AssessmentStatus;
import healthcare.contract.AuthCredential;
import healthcare.contract.AuthInfo;
import healthcare.contract.ExercisePhoto;
import healthcare.contract.ExerciseType;
import healthcare.contract.PhotoSource;
import healthcare.contract.PoseEstimation;
import healthcare.contract.PostureResult;
import healthcare.photo.PhotoSelection;
import healthcare.testutil.MutableClock;
import healthcare.testutil.PoseFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link PostureController} 시험: 운동 자세 판정(UC-04)의 사전조건과 기본·대안·예외 흐름.
 *
 * <p>화면은 통지를 기록하는 대역으로, YOLO 모델은 고정 좌표를 돌려주는 대역으로 바꿨다.</p>
 */
@DisplayName("자세판정제어")
class PostureControllerTest {

    /** 화면 통지를 기록하는 대역. */
    private static final class RecordingListener implements PostureController.Listener {
        private final List<PostureResult> results = new ArrayList<>();
        private final List<String> failures = new ArrayList<>();
        private int loginRequests;

        @Override
        public void showResult(PostureResult result) {
            results.add(result);
        }

        @Override
        public void showFailure(String reason) {
            failures.add(reason);
        }

        @Override
        public void requestLogin() {
            loginRequests++;
        }
    }

    @TempDir
    Path tempDir;

    private final AuthCredential credential = new AuthCredential("issued-token");
    private MutableClock clock;
    private AuthSession session;
    private PhotoSelection selection;
    private RecordingListener view;
    private PostureController controller;
    private PoseEstimation nextPose;
    private boolean serverAcceptsCredential;
    private boolean estimatorFails;
    private int estimateCalls;

    @BeforeEach
    void setUp() throws IOException {
        clock = new MutableClock();
        session = new AuthSession(clock);
        selection = new PhotoSelection();
        view = new RecordingListener();
        nextPose = PoseFixtures.squat(90, 30, 20);
        serverAcceptsCredential = true;
        PoseEstimator estimator = image -> {
            estimateCalls++;
            if (estimatorFails) {
                throw new IllegalStateException("모델 오류");
            }
            return nextPose;
        };
        AIAnalysisServer server = new AIAnalysisServer(estimator,
                candidate -> serverAcceptsCredential && credential.equals(candidate));
        controller = new PostureController(session, selection, new AIAnalysisClient(server));
        controller.setListener(view);
    }

    private void login() {
        session.activate(new AuthInfo("daehee01", credential, LocalDateTime.now(clock).plusMinutes(30)));
    }

    private void registerPhoto() throws IOException {
        Path file = tempDir.resolve("squat.png");
        ImageIO.write(new BufferedImage(96, 72, BufferedImage.TYPE_INT_RGB), "png", file.toFile());
        selection.replace(ExercisePhoto.of(file, PhotoSource.GALLERY));
    }

    @Test
    @DisplayName("TC-22 로그인·사진·운동 종류가 모두 있으면 판정 결과를 화면에 보여 준다")
    void assessShowsResult() throws IOException {
        login();
        registerPhoto();

        controller.assess(ExerciseType.SQUAT);

        assertEquals(1, view.results.size());
        assertEquals(AssessmentStatus.ACCEPTABLE, view.results.get(0).getStatus());
        assertSame(view.results.get(0), controller.getLastResult());
        assertTrue(view.failures.isEmpty());
        assertEquals(0, view.loginRequests);
    }

    @Test
    @DisplayName("교정이 필요한 자세도 정상 결과로 보여 준다")
    void assessShowsNeedsCorrection() throws IOException {
        login();
        registerPhoto();
        nextPose = PoseFixtures.squat(140, 20, 15);

        controller.assess(ExerciseType.SQUAT);

        assertEquals(AssessmentStatus.NEEDS_CORRECTION, view.results.get(0).getStatus());
        assertEquals(75, view.results.get(0).getScore());
    }

    @Test
    @DisplayName("'판정 불가'는 오류가 아니라 정상 결과로 보여 준다")
    void unassessableIsNormalResult() throws IOException {
        login();
        registerPhoto();
        nextPose = PoseEstimation.empty();

        controller.assess(ExerciseType.PUSHUP);

        assertEquals(1, view.results.size());
        assertEquals(AssessmentStatus.UNASSESSABLE, view.results.get(0).getStatus());
        assertEquals(AIAnalysisServer.REASON_NO_PERSON, view.results.get(0).getReason());
        assertTrue(view.failures.isEmpty());
    }

    @Test
    @DisplayName("TC-23 로그인하지 않았으면 분석하지 않고 로그인을 요청한다")
    void assessRequiresLogin() throws IOException {
        registerPhoto();

        controller.assess(ExerciseType.SQUAT);

        assertEquals(1, view.loginRequests);
        assertEquals(0, estimateCalls);
        assertTrue(view.results.isEmpty());
        assertNull(controller.getLastResult());
    }

    @Test
    @DisplayName("세션이 만료되었으면 분석하지 않고 로그인을 요청한다")
    void assessRequiresUnexpiredSession() throws IOException {
        login();
        registerPhoto();
        clock.advance(Duration.ofMinutes(31));

        controller.assess(ExerciseType.SQUAT);

        assertEquals(1, view.loginRequests);
        assertEquals(0, estimateCalls);
        assertFalse(session.isValid());
    }

    @Test
    @DisplayName("TC-24 사진을 등록하지 않았으면 분석하지 않고 사유를 알린다")
    void assessRequiresPhoto() {
        login();

        controller.assess(ExerciseType.SQUAT);

        assertEquals(List.of(PostureController.MSG_PHOTO_REQUIRED), view.failures);
        assertEquals(0, estimateCalls);
        assertTrue(view.results.isEmpty());
    }

    @Test
    @DisplayName("TC-25 운동 종류를 선택하지 않았으면 분석하지 않고 사유를 알린다")
    void assessRequiresExerciseType() throws IOException {
        login();
        registerPhoto();

        controller.assess(null);

        assertEquals(List.of(PostureController.MSG_EXERCISE_REQUIRED), view.failures);
        assertEquals(0, estimateCalls);
    }

    @Test
    @DisplayName("TC-26 서버가 인증을 거부하면 세션을 정리하고 로그인을 요청한다")
    void authRejectionClearsSession() throws IOException {
        login();
        registerPhoto();
        serverAcceptsCredential = false;

        controller.assess(ExerciseType.SQUAT);

        assertEquals(1, view.loginRequests);
        assertFalse(session.isValid());
        assertTrue(view.results.isEmpty());
        assertNull(controller.getLastResult());
        assertEquals(0, estimateCalls);
    }

    @Test
    @DisplayName("TC-27 분석 중 오류가 나면 새 결과를 만들지 않고 사유를 알린다")
    void analysisFailureDoesNotCreateResult() throws IOException {
        login();
        registerPhoto();
        controller.assess(ExerciseType.SQUAT);
        PostureResult previous = controller.getLastResult();
        estimatorFails = true;

        controller.assess(ExerciseType.SQUAT);

        assertEquals(1, view.results.size());
        assertEquals(1, view.failures.size());
        assertTrue(view.failures.get(0).contains("모델 오류"));
        assertSame(previous, controller.getLastResult());
        assertTrue(session.isValid());
    }

    @Test
    @DisplayName("등록한 사진 파일이 사라졌으면 사유를 알린다")
    void missingPhotoFileIsFailure() {
        login();
        selection.replace(ExercisePhoto.of(tempDir.resolve("deleted.png"), PhotoSource.GALLERY));

        controller.assess(ExerciseType.SQUAT);

        assertEquals(1, view.failures.size());
        assertTrue(view.results.isEmpty());
    }

    @Test
    @DisplayName("화면을 열 때 로그인 상태가 아니면 로그인을 요청한다")
    void openAssessmentChecksSession() {
        controller.openAssessment();
        assertEquals(1, view.loginRequests);

        login();
        controller.openAssessment();
        assertEquals(1, view.loginRequests);
    }

    @Test
    @DisplayName("보관 중인 결과를 지울 수 있다")
    void clearResult() throws IOException {
        login();
        registerPhoto();
        controller.assess(ExerciseType.SQUAT);

        controller.clearResult();

        assertNull(controller.getLastResult());
    }
}
