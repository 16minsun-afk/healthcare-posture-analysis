package healthcare.contract;

/**
 * 사진출처: 운동 사진을 취득한 경로.
 */
public enum PhotoSource {

    /** 사진 촬영(UC-05). */
    CAMERA("사진 촬영"),

    /** 갤러리에서 사진 선택(UC-06). */
    GALLERY("갤러리 선택");

    private final String label;

    PhotoSource(String label) {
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
}
