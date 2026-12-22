package healthcare.contract;

/**
 * 판정상태: 자세 판정의 세 가지 정상 도메인 상태.
 *
 * <p>통신·서버 오류는 판정 상태가 아니라 {@link AnalysisException}으로 구분한다.</p>
 */
public enum AssessmentStatus {

    /** 모든 판정 항목이 기준 범위 안에 있다. */
    ACCEPTABLE("기준 적합"),

    /** 하나 이상의 판정 항목이 기준 범위를 벗어났다. */
    NEEDS_CORRECTION("교정 필요"),

    /** 사람 없음·여러 사람·관절 가림 등으로 판정할 수 없다. */
    UNASSESSABLE("판정 불가");

    private final String label;

    AssessmentStatus(String label) {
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
