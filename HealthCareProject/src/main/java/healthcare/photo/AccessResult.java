package healthcare.photo;

/**
 * 접근결과: 기기 기능 접근 권한 요청의 결과.
 */
public enum AccessResult {

    /** 접근이 허용되었다. */
    GRANTED,

    /** 사용자가 접근을 거부했다. */
    DENIED,

    /** 이 기기에서는 해당 기능을 사용할 수 없다. */
    UNAVAILABLE
}
