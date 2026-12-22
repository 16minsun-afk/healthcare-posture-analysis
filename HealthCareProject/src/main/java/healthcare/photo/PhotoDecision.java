package healthcare.photo;

/**
 * 사진결정: 후보 사진 미리보기에서 사용자가 내리는 결정.
 */
public enum PhotoDecision {

    /** 이 사진을 사용한다. */
    CONFIRM,

    /** 다시 촬영하거나 다시 선택한다. */
    RETAKE,

    /** 등록을 취소한다(기존 사진 유지). */
    CANCEL
}
