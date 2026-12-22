package healthcare.photo;

import healthcare.auth.AuthSession;
import healthcare.contract.ExercisePhoto;
import healthcare.contract.PhotoSource;

import java.util.Objects;

/**
 * 사진등록제어: 운동 사진 등록(UC-03)과 그 포함 유스케이스(UC-05 촬영, UC-06 갤러리 선택)를 제어한다.
 *
 * <p>사진은 "후보 → 미리보기 → 확정"의 순서로 등록된다. 확정하기 전에는 기존 사진이 유지되고,
 * 확정하면 {@link PhotoSelection}의 현재 사진을 대체한다. 화면에는 {@link Listener}로 통지한다.</p>
 */
public final class PhotoController {

    /** 로그인이 필요할 때의 안내 문구. */
    public static final String MSG_LOGIN_REQUIRED = "로그인이 필요합니다. 다시 로그인해 주세요.";
    /** 접근 권한이 거부되었을 때의 안내 문구. */
    public static final String MSG_ACCESS_DENIED = "사진 접근 권한이 거부되었습니다. 권한을 허용한 뒤 다시 시도해 주세요.";
    /** 갤러리를 사용할 수 없을 때의 안내 문구. */
    public static final String MSG_GALLERY_UNAVAILABLE = "이 기기에서는 갤러리를 사용할 수 없습니다.";
    /** 후보 사진이 유효하지 않을 때의 안내 문구. */
    public static final String MSG_INVALID_PHOTO = "읽을 수 없거나 지원하지 않는 형식의 사진입니다. JPG, PNG, BMP 사진을 선택해 주세요.";
    /** 등록 완료 안내 문구. */
    public static final String MSG_REGISTERED = "사진이 등록되었습니다. 운동 종류를 선택하고 자세 분석을 시작하세요.";
    /** 등록 취소 안내 문구. */
    public static final String MSG_CANCELLED = "사진 등록을 취소했습니다.";
    /** 미리보기 확인 요청 문구. */
    public static final String MSG_CONFIRM_REQUEST = "이 사진을 분석에 사용할까요?";

    /**
     * 사진 등록 화면이 구현하는 통지 계약.
     */
    public interface Listener {

        /**
         * 사진(후보 또는 현재 등록된 사진)의 미리보기를 보여 준다.
         *
         * @param photo 보여 줄 사진
         */
        void showPreview(ExercisePhoto photo);

        /**
         * 등록 처리 결과를 보여 준다.
         *
         * @param outcome 처리 결과
         */
        void showRegistrationOutcome(PhotoAcquisitionResult outcome);
    }

    private final AuthSession session;
    private final DevicePhotoAdapter adapter;
    private final PhotoSelection selection;
    private Listener listener;
    private ExercisePhoto pendingCandidate;

    /**
     * 사진등록제어를 생성한다.
     *
     * @param session   인증 세션
     * @param adapter   기기 사진 어댑터
     * @param selection 사진 선택 상태
     */
    public PhotoController(AuthSession session, DevicePhotoAdapter adapter, PhotoSelection selection) {
        this.session = Objects.requireNonNull(session, "session");
        this.adapter = Objects.requireNonNull(adapter, "adapter");
        this.selection = Objects.requireNonNull(selection, "selection");
    }

    /**
     * 통지를 받을 화면을 지정한다.
     *
     * @param listener 사진 등록 화면
     */
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * 사진 등록 화면을 연다. 이미 등록된 사진이 있으면 미리보기를 보여 준다.
     */
    public void openRegistration() {
        pendingCandidate = null;
        if (!hasValidSession()) {
            notifyOutcome(PhotoAcquisitionResult.failed(MSG_LOGIN_REQUIRED));
            return;
        }
        ExercisePhoto current = selection.current();
        if (current != null && listener != null) {
            listener.showPreview(current);
        }
    }

    /**
     * 선택한 방법으로 사진 등록을 시작한다.
     *
     * @param source 사진 출처(촬영 또는 갤러리)
     */
    public void registerPhoto(PhotoSource source) {
        Objects.requireNonNull(source, "source");
        if (!hasValidSession()) {
            pendingCandidate = null;
            notifyOutcome(PhotoAcquisitionResult.failed(MSG_LOGIN_REQUIRED));
            return;
        }
        if (source == PhotoSource.CAMERA) {
            capturePhoto();
        } else {
            selectFromGallery();
        }
    }

    /**
     * 카메라로 사진을 촬영해 후보로 삼는다(UC-05).
     */
    public void capturePhoto() {
        AccessResult access = adapter.requestAccess(PermissionTarget.CAMERA);
        if (access == AccessResult.DENIED) {
            notifyOutcome(PhotoAcquisitionResult.failed(MSG_ACCESS_DENIED));
            return;
        }
        if (access == AccessResult.UNAVAILABLE) {
            notifyOutcome(PhotoAcquisitionResult.failed(DesktopPhotoAdapter.MSG_CAMERA_UNAVAILABLE));
            return;
        }
        handleAcquisition(adapter.capture());
    }

    /**
     * 갤러리에서 사진 한 장을 골라 후보로 삼는다(UC-06).
     */
    public void selectFromGallery() {
        AccessResult access = adapter.requestAccess(PermissionTarget.GALLERY);
        if (access == AccessResult.DENIED) {
            notifyOutcome(PhotoAcquisitionResult.failed(MSG_ACCESS_DENIED));
            return;
        }
        if (access == AccessResult.UNAVAILABLE) {
            notifyOutcome(PhotoAcquisitionResult.failed(MSG_GALLERY_UNAVAILABLE));
            return;
        }
        handleAcquisition(adapter.pickSingle());
    }

    /**
     * 후보 사진에 대한 사용자의 결정을 처리한다.
     *
     * <p>CONFIRM이면 후보를 현재 사진으로 확정하고, RETAKE이면 같은 방법으로 다시 취득하며,
     * CANCEL이면 후보를 버리고 기존 사진을 유지한다.</p>
     *
     * @param candidate 미리보기로 보여 준 후보 사진
     * @param decision  사용자의 결정
     */
    public void confirmCandidate(ExercisePhoto candidate, PhotoDecision decision) {
        Objects.requireNonNull(decision, "decision");
        if (candidate == null) {
            return;
        }
        pendingCandidate = null;
        switch (decision) {
            case CONFIRM:
                if (!hasValidSession()) {
                    notifyOutcome(PhotoAcquisitionResult.failed(MSG_LOGIN_REQUIRED));
                } else if (!validateCandidate(candidate)) {
                    notifyOutcome(PhotoAcquisitionResult.failed(MSG_INVALID_PHOTO));
                } else {
                    commitCandidate(candidate);
                    notifyOutcome(PhotoAcquisitionResult.success(candidate, MSG_REGISTERED));
                }
                break;
            case RETAKE:
                registerPhoto(candidate.getSource());
                break;
            case CANCEL:
            default:
                notifyOutcome(PhotoAcquisitionResult.cancelled(MSG_CANCELLED));
                break;
        }
    }

    /**
     * 인증 세션이 유효한지 확인한다.
     *
     * @return 로그인 상태이면 true
     */
    public boolean hasValidSession() {
        return session.isValid();
    }

    /**
     * 확정을 기다리는 후보 사진을 돌려준다.
     *
     * @return 후보 사진, 없으면 null
     */
    public ExercisePhoto getPendingCandidate() {
        return pendingCandidate;
    }

    /**
     * 현재 등록된 사진을 돌려준다.
     *
     * @return 등록된 사진, 없으면 null
     */
    public ExercisePhoto getCurrentPhoto() {
        return selection.current();
    }

    private void handleAcquisition(PhotoAcquisitionResult acquired) {
        if (!acquired.isSuccess()) {
            notifyOutcome(acquired);
            return;
        }
        ExercisePhoto candidate = acquired.getPhoto();
        if (!validateCandidate(candidate)) {
            notifyOutcome(PhotoAcquisitionResult.failed(MSG_INVALID_PHOTO));
            return;
        }
        pendingCandidate = candidate;
        if (listener != null) {
            listener.showPreview(candidate);
        }
    }

    /**
     * 후보 사진을 검증한다.
     *
     * @param candidate 후보 사진
     * @return 읽을 수 있고 지원하는 형식이면 true
     */
    private boolean validateCandidate(ExercisePhoto candidate) {
        return candidate != null && candidate.isReadable() && candidate.isSupported();
    }

    /**
     * 후보 사진을 현재 분석 사진으로 확정한다(기존 사진 대체).
     *
     * @param candidate 확정할 사진
     */
    private void commitCandidate(ExercisePhoto candidate) {
        selection.replace(candidate);
    }

    private void notifyOutcome(PhotoAcquisitionResult outcome) {
        if (listener != null) {
            listener.showRegistrationOutcome(outcome);
        }
    }
}
