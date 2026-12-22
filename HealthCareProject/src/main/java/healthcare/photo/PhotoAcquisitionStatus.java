package healthcare.photo;

/**
 * 사진취득상태: 촬영 또는 갤러리 선택의 결과 상태.
 */
public enum PhotoAcquisitionStatus {

    /** 사진을 얻었다. */
    SUCCESS,

    /** 사용자가 취소했다. */
    CANCELLED,

    /** 선택할 사진이 없다. */
    EMPTY,

    /** 권한 거부, 기능 사용 불가, 읽기 오류 등으로 실패했다. */
    FAILED
}
