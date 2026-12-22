package healthcare.contract;

/**
 * 운동종류: 초기 지원 운동 두 종류.
 */
public enum ExerciseType {

    /** 맨몸 스쿼트. */
    SQUAT("스쿼트"),

    /** 푸시업. */
    PUSHUP("푸시업");

    private final String label;

    ExerciseType(String label) {
        this.label = label;
    }

    /**
     * 화면 표시용 이름을 돌려준다.
     *
     * @return 한글 이름
     */
    public String getLabel() {
        return label;
    }

    /**
     * 콤보 상자 등에서 한글 이름으로 보이도록 표시용 이름을 돌려준다.
     *
     * @return 한글 이름
     */
    @Override
    public String toString() {
        return label;
    }
}
