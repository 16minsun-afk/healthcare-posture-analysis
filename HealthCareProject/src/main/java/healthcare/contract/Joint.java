package healthcare.contract;

/**
 * 관절: YOLO Pose가 추정하는 COCO 17개 키포인트.
 *
 * <p>선언 순서가 모델 출력의 키포인트 순서(0~16)와 같다.</p>
 */
public enum Joint {

    /** 코. */
    NOSE("코"),
    /** 왼쪽 눈. */
    LEFT_EYE("왼쪽 눈"),
    /** 오른쪽 눈. */
    RIGHT_EYE("오른쪽 눈"),
    /** 왼쪽 귀. */
    LEFT_EAR("왼쪽 귀"),
    /** 오른쪽 귀. */
    RIGHT_EAR("오른쪽 귀"),
    /** 왼쪽 어깨. */
    LEFT_SHOULDER("왼쪽 어깨"),
    /** 오른쪽 어깨. */
    RIGHT_SHOULDER("오른쪽 어깨"),
    /** 왼쪽 팔꿈치. */
    LEFT_ELBOW("왼쪽 팔꿈치"),
    /** 오른쪽 팔꿈치. */
    RIGHT_ELBOW("오른쪽 팔꿈치"),
    /** 왼쪽 손목. */
    LEFT_WRIST("왼쪽 손목"),
    /** 오른쪽 손목. */
    RIGHT_WRIST("오른쪽 손목"),
    /** 왼쪽 엉덩이. */
    LEFT_HIP("왼쪽 엉덩이"),
    /** 오른쪽 엉덩이. */
    RIGHT_HIP("오른쪽 엉덩이"),
    /** 왼쪽 무릎. */
    LEFT_KNEE("왼쪽 무릎"),
    /** 오른쪽 무릎. */
    RIGHT_KNEE("오른쪽 무릎"),
    /** 왼쪽 발목. */
    LEFT_ANKLE("왼쪽 발목"),
    /** 오른쪽 발목. */
    RIGHT_ANKLE("오른쪽 발목");

    /** 키포인트 개수(17). */
    public static final int COUNT = 17;

    private final String label;

    Joint(String label) {
        this.label = label;
    }

    /**
     * 모델 출력에서의 키포인트 번호를 돌려준다.
     *
     * @return 0~16
     */
    public int index() {
        return ordinal();
    }

    /**
     * 화면 표시용 이름을 돌려준다.
     *
     * @return 한글 부위명
     */
    public String getLabel() {
        return label;
    }
}
