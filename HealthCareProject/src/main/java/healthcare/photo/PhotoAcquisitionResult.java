package healthcare.photo;

import healthcare.contract.ExercisePhoto;

import java.util.Objects;

/**
 * 사진취득결과: 촬영·갤러리 선택·등록 처리의 결과.
 *
 * <p>{@code status}가 SUCCESS일 때만 {@code photo}가 존재한다.</p>
 */
public final class PhotoAcquisitionResult {

    private final PhotoAcquisitionStatus status;
    private final ExercisePhoto photo;
    private final String message;

    /**
     * 사진취득결과를 생성한다.
     *
     * @param status  취득 상태
     * @param photo   얻은 사진(성공이 아니면 null)
     * @param message 사용자에게 보여 줄 안내 문구
     */
    public PhotoAcquisitionResult(PhotoAcquisitionStatus status, ExercisePhoto photo, String message) {
        this.status = Objects.requireNonNull(status, "status");
        this.photo = photo;
        this.message = message == null ? "" : message;
    }

    /**
     * 성공 결과를 만든다.
     *
     * @param photo   얻은 사진
     * @param message 안내 문구
     * @return 성공 결과
     */
    public static PhotoAcquisitionResult success(ExercisePhoto photo, String message) {
        return new PhotoAcquisitionResult(PhotoAcquisitionStatus.SUCCESS, Objects.requireNonNull(photo, "photo"),
                message);
    }

    /**
     * 취소 결과를 만든다.
     *
     * @param message 안내 문구
     * @return 취소 결과
     */
    public static PhotoAcquisitionResult cancelled(String message) {
        return new PhotoAcquisitionResult(PhotoAcquisitionStatus.CANCELLED, null, message);
    }

    /**
     * 선택할 사진이 없는 결과를 만든다.
     *
     * @param message 안내 문구
     * @return 빈 결과
     */
    public static PhotoAcquisitionResult empty(String message) {
        return new PhotoAcquisitionResult(PhotoAcquisitionStatus.EMPTY, null, message);
    }

    /**
     * 실패 결과를 만든다.
     *
     * @param message 실패 사유
     * @return 실패 결과
     */
    public static PhotoAcquisitionResult failed(String message) {
        return new PhotoAcquisitionResult(PhotoAcquisitionStatus.FAILED, null, message);
    }

    /**
     * 취득 상태를 돌려준다.
     *
     * @return 취득 상태
     */
    public PhotoAcquisitionStatus getStatus() {
        return status;
    }

    /**
     * 얻은 사진을 돌려준다.
     *
     * @return 사진, 성공이 아니면 null
     */
    public ExercisePhoto getPhoto() {
        return photo;
    }

    /**
     * 안내 문구를 돌려준다.
     *
     * @return 안내 문구
     */
    public String getMessage() {
        return message;
    }

    /**
     * 성공 여부를 돌려준다.
     *
     * @return 상태가 SUCCESS이면 true
     */
    public boolean isSuccess() {
        return status == PhotoAcquisitionStatus.SUCCESS;
    }
}
