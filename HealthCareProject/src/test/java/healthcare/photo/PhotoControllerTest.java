package healthcare.photo;

import healthcare.auth.AuthSession;
import healthcare.contract.AuthCredential;
import healthcare.contract.AuthInfo;
import healthcare.contract.ExercisePhoto;
import healthcare.contract.PhotoSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link PhotoController} 시험: 운동 사진 등록(UC-03)과 갤러리 선택(UC-06)·촬영(UC-05) 흐름.
 *
 * <p>기기 기능과 화면은 대역으로 바꿔 화면 없이 시험한다.</p>
 */
@DisplayName("사진등록제어")
class PhotoControllerTest {

    /** 정해 둔 결과를 돌려주는 기기 대역. */
    private static final class FakeAdapter implements DevicePhotoAdapter {
        private AccessResult galleryAccess = AccessResult.GRANTED;
        private AccessResult cameraAccess = AccessResult.UNAVAILABLE;
        private PhotoAcquisitionResult nextPick;
        private PhotoAcquisitionResult nextCapture;
        private int pickCalls;
        private int captureCalls;

        @Override
        public AccessResult requestAccess(PermissionTarget target) {
            return target == PermissionTarget.CAMERA ? cameraAccess : galleryAccess;
        }

        @Override
        public PhotoAcquisitionResult capture() {
            captureCalls++;
            return nextCapture;
        }

        @Override
        public PhotoAcquisitionResult pickSingle() {
            pickCalls++;
            return nextPick;
        }
    }

    /** 화면 통지를 기록하는 대역. */
    private static final class RecordingListener implements PhotoController.Listener {
        private final List<ExercisePhoto> previews = new ArrayList<>();
        private final List<PhotoAcquisitionResult> outcomes = new ArrayList<>();

        @Override
        public void showPreview(ExercisePhoto photo) {
            previews.add(photo);
        }

        @Override
        public void showRegistrationOutcome(PhotoAcquisitionResult outcome) {
            outcomes.add(outcome);
        }

        private PhotoAcquisitionResult lastOutcome() {
            return outcomes.get(outcomes.size() - 1);
        }
    }

    @TempDir
    Path tempDir;

    private AuthSession session;
    private FakeAdapter adapter;
    private PhotoSelection selection;
    private RecordingListener view;
    private PhotoController controller;

    @BeforeEach
    void setUp() {
        session = new AuthSession();
        session.activate(new AuthInfo("daehee01", new AuthCredential("token"), null));
        adapter = new FakeAdapter();
        selection = new PhotoSelection();
        view = new RecordingListener();
        controller = new PhotoController(session, adapter, selection);
        controller.setListener(view);
    }

    private ExercisePhoto photoFile(String name) throws IOException {
        Path file = tempDir.resolve(name);
        ImageIO.write(new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB), "png", file.toFile());
        return ExercisePhoto.of(file, PhotoSource.GALLERY);
    }

    @Test
    @DisplayName("TC-28 갤러리에서 고른 사진은 먼저 후보로 미리보기에 보여 준다")
    void pickedPhotoBecomesCandidate() throws IOException {
        ExercisePhoto photo = photoFile("squat.png");
        adapter.nextPick = PhotoAcquisitionResult.success(photo, "");

        controller.registerPhoto(PhotoSource.GALLERY);

        assertEquals(List.of(photo), view.previews);
        assertSame(photo, controller.getPendingCandidate());
        assertNull(selection.current());
        assertTrue(view.outcomes.isEmpty());
    }

    @Test
    @DisplayName("TC-29 후보를 확정하면 현재 분석 사진으로 등록된다")
    void confirmCommitsCandidate() throws IOException {
        ExercisePhoto photo = photoFile("squat.png");
        adapter.nextPick = PhotoAcquisitionResult.success(photo, "");
        controller.registerPhoto(PhotoSource.GALLERY);

        controller.confirmCandidate(photo, PhotoDecision.CONFIRM);

        assertSame(photo, selection.current());
        assertSame(photo, controller.getCurrentPhoto());
        assertNull(controller.getPendingCandidate());
        assertEquals(PhotoAcquisitionStatus.SUCCESS, view.lastOutcome().getStatus());
        assertEquals(PhotoController.MSG_REGISTERED, view.lastOutcome().getMessage());
    }

    @Test
    @DisplayName("새 사진을 확정하면 기존 사진을 대체한다")
    void confirmReplacesPreviousPhoto() throws IOException {
        ExercisePhoto first = photoFile("first.png");
        ExercisePhoto second = photoFile("second.png");
        selection.replace(first);
        adapter.nextPick = PhotoAcquisitionResult.success(second, "");
        controller.registerPhoto(PhotoSource.GALLERY);

        controller.confirmCandidate(second, PhotoDecision.CONFIRM);

        assertSame(second, selection.current());
    }

    @Test
    @DisplayName("TC-30 후보를 취소하면 기존 사진이 유지된다")
    void cancelKeepsPreviousPhoto() throws IOException {
        ExercisePhoto first = photoFile("first.png");
        ExercisePhoto second = photoFile("second.png");
        selection.replace(first);
        adapter.nextPick = PhotoAcquisitionResult.success(second, "");
        controller.registerPhoto(PhotoSource.GALLERY);

        controller.confirmCandidate(second, PhotoDecision.CANCEL);

        assertSame(first, selection.current());
        assertNull(controller.getPendingCandidate());
        assertEquals(PhotoAcquisitionStatus.CANCELLED, view.lastOutcome().getStatus());
    }

    @Test
    @DisplayName("'다시 선택'을 고르면 같은 방법으로 다시 사진을 고른다")
    void retakePicksAgain() throws IOException {
        ExercisePhoto first = photoFile("first.png");
        ExercisePhoto second = photoFile("second.png");
        adapter.nextPick = PhotoAcquisitionResult.success(first, "");
        controller.registerPhoto(PhotoSource.GALLERY);
        adapter.nextPick = PhotoAcquisitionResult.success(second, "");

        controller.confirmCandidate(first, PhotoDecision.RETAKE);

        assertEquals(2, adapter.pickCalls);
        assertSame(second, controller.getPendingCandidate());
        assertEquals(List.of(first, second), view.previews);
        assertNull(selection.current());
    }

    @Test
    @DisplayName("사진 선택을 취소하면 아무것도 바뀌지 않는다")
    void cancelledPickChangesNothing() {
        adapter.nextPick = PhotoAcquisitionResult.cancelled(DesktopPhotoAdapter.MSG_PICK_CANCELLED);

        controller.registerPhoto(PhotoSource.GALLERY);

        assertNull(selection.current());
        assertNull(controller.getPendingCandidate());
        assertTrue(view.previews.isEmpty());
        assertEquals(PhotoAcquisitionStatus.CANCELLED, view.lastOutcome().getStatus());
    }

    @Test
    @DisplayName("TC-31 지원하지 않는 형식의 파일은 후보가 될 수 없다")
    void unsupportedFileIsRejected() throws IOException {
        Path text = tempDir.resolve("memo.txt");
        Files.writeString(text, "memo");
        adapter.nextPick = PhotoAcquisitionResult.success(ExercisePhoto.of(text, PhotoSource.GALLERY), "");

        controller.registerPhoto(PhotoSource.GALLERY);

        assertNull(controller.getPendingCandidate());
        assertTrue(view.previews.isEmpty());
        assertEquals(PhotoAcquisitionStatus.FAILED, view.lastOutcome().getStatus());
        assertEquals(PhotoController.MSG_INVALID_PHOTO, view.lastOutcome().getMessage());
    }

    @Test
    @DisplayName("없는 파일은 후보가 될 수 없다")
    void missingFileIsRejected() {
        adapter.nextPick = PhotoAcquisitionResult.success(
                ExercisePhoto.of(tempDir.resolve("missing.png"), PhotoSource.GALLERY), "");

        controller.registerPhoto(PhotoSource.GALLERY);

        assertNull(controller.getPendingCandidate());
        assertEquals(PhotoAcquisitionStatus.FAILED, view.lastOutcome().getStatus());
    }

    @Test
    @DisplayName("확정 직전에 파일이 사라졌으면 등록하지 않는다")
    void candidateIsRevalidatedOnConfirm() throws IOException {
        ExercisePhoto photo = photoFile("squat.png");
        adapter.nextPick = PhotoAcquisitionResult.success(photo, "");
        controller.registerPhoto(PhotoSource.GALLERY);
        Files.delete(photo.getLocalRef());

        controller.confirmCandidate(photo, PhotoDecision.CONFIRM);

        assertNull(selection.current());
        assertEquals(PhotoAcquisitionStatus.FAILED, view.lastOutcome().getStatus());
    }

    @Test
    @DisplayName("TC-32 로그인하지 않았으면 사진을 등록할 수 없다")
    void registrationRequiresSession() {
        session.clear();

        controller.registerPhoto(PhotoSource.GALLERY);

        assertFalse(controller.hasValidSession());
        assertEquals(0, adapter.pickCalls);
        assertEquals(PhotoAcquisitionStatus.FAILED, view.lastOutcome().getStatus());
        assertEquals(PhotoController.MSG_LOGIN_REQUIRED, view.lastOutcome().getMessage());
    }

    @Test
    @DisplayName("갤러리 접근 권한이 거부되면 사진을 고르지 않는다")
    void deniedGalleryAccess() {
        adapter.galleryAccess = AccessResult.DENIED;

        controller.registerPhoto(PhotoSource.GALLERY);

        assertEquals(0, adapter.pickCalls);
        assertEquals(PhotoController.MSG_ACCESS_DENIED, view.lastOutcome().getMessage());
    }

    @Test
    @DisplayName("TC-33 카메라를 사용할 수 없는 기기에서는 촬영 대신 안내한다")
    void cameraUnavailable() {
        controller.registerPhoto(PhotoSource.CAMERA);

        assertEquals(0, adapter.captureCalls);
        assertEquals(PhotoAcquisitionStatus.FAILED, view.lastOutcome().getStatus());
        assertEquals(DesktopPhotoAdapter.MSG_CAMERA_UNAVAILABLE, view.lastOutcome().getMessage());
    }

    @Test
    @DisplayName("카메라를 쓸 수 있는 기기에서는 촬영한 사진이 후보가 된다")
    void capturedPhotoBecomesCandidate() throws IOException {
        Path file = tempDir.resolve("shot.png");
        ImageIO.write(new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB), "png", file.toFile());
        ExercisePhoto shot = ExercisePhoto.of(file, PhotoSource.CAMERA);
        adapter.cameraAccess = AccessResult.GRANTED;
        adapter.nextCapture = PhotoAcquisitionResult.success(shot, "");

        controller.registerPhoto(PhotoSource.CAMERA);

        assertEquals(1, adapter.captureCalls);
        assertSame(shot, controller.getPendingCandidate());
    }

    @Test
    @DisplayName("화면을 열면 이미 등록된 사진의 미리보기를 보여 준다")
    void openRegistrationShowsCurrentPhoto() throws IOException {
        ExercisePhoto photo = photoFile("squat.png");
        selection.replace(photo);

        controller.openRegistration();

        assertEquals(List.of(photo), view.previews);
    }

    @Test
    @DisplayName("데스크톱 어댑터는 카메라를 '사용 불가'로 알린다")
    void desktopAdapterReportsCameraUnavailable() {
        DesktopPhotoAdapter desktop = new DesktopPhotoAdapter();

        assertEquals(AccessResult.UNAVAILABLE, desktop.requestAccess(PermissionTarget.CAMERA));
        assertEquals(PhotoAcquisitionStatus.FAILED, desktop.capture().getStatus());
    }

    @Test
    @DisplayName("사진 형식은 확장자로 판단한다")
    void mediaTypeFromExtension() {
        assertTrue(ExercisePhoto.of(Path.of("a.JPG"), PhotoSource.GALLERY).isSupported());
        assertTrue(ExercisePhoto.of(Path.of("a.jpeg"), PhotoSource.GALLERY).isSupported());
        assertTrue(ExercisePhoto.of(Path.of("a.png"), PhotoSource.GALLERY).isSupported());
        assertTrue(ExercisePhoto.of(Path.of("a.bmp"), PhotoSource.GALLERY).isSupported());
        assertFalse(ExercisePhoto.of(Path.of("a.gif"), PhotoSource.GALLERY).isSupported());
        assertEquals("image/png", ExercisePhoto.of(Path.of("a.png"), PhotoSource.GALLERY).getMediaType());
    }
}
