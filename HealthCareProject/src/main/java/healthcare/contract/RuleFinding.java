package healthcare.contract;

import java.util.List;
import java.util.Objects;

/**
 * 판정항목: 운동별 기준 한 항목에 대한 측정값과 판정.
 *
 * <p>예) 무릎 각도 88.0° / 허용 70°~110° / 적합.</p>
 */
public final class RuleFinding {

    private final String item;
    private final double measured;
    private final double min;
    private final double max;
    private final boolean satisfied;
    private final String message;
    private final List<Joint> joints;

    /**
     * 판정항목을 생성한다.
     *
     * @param item      항목 이름(예: 무릎 각도)
     * @param measured  측정값(도)
     * @param min       허용 범위 최솟값(도)
     * @param max       허용 범위 최댓값(도)
     * @param satisfied 허용 범위 안이면 true
     * @param message   교정 안내 문구(적합이면 "적합")
     * @param joints    이 항목의 계산에 사용한 관절
     */
    public RuleFinding(String item, double measured, double min, double max, boolean satisfied, String message,
                       List<Joint> joints) {
        this.item = Objects.requireNonNull(item, "item");
        this.measured = measured;
        this.min = min;
        this.max = max;
        this.satisfied = satisfied;
        this.message = Objects.requireNonNull(message, "message");
        this.joints = List.copyOf(joints);
    }

    /**
     * 항목 이름을 돌려준다.
     *
     * @return 항목 이름
     */
    public String getItem() {
        return item;
    }

    /**
     * 측정값을 돌려준다.
     *
     * @return 측정한 각도(도)
     */
    public double getMeasured() {
        return measured;
    }

    /**
     * 허용 범위의 최솟값을 돌려준다.
     *
     * @return 최솟값(도)
     */
    public double getMin() {
        return min;
    }

    /**
     * 허용 범위의 최댓값을 돌려준다.
     *
     * @return 최댓값(도)
     */
    public double getMax() {
        return max;
    }

    /**
     * 기준 만족 여부를 돌려준다.
     *
     * @return 허용 범위 안이면 true
     */
    public boolean isSatisfied() {
        return satisfied;
    }

    /**
     * 교정 안내 문구를 돌려준다.
     *
     * @return 안내 문구
     */
    public String getMessage() {
        return message;
    }

    /**
     * 계산에 사용한 관절 목록을 돌려준다.
     *
     * @return 변경할 수 없는 관절 목록
     */
    public List<Joint> getJoints() {
        return joints;
    }

    /**
     * 허용 범위를 벗어난 정도를 돌려준다.
     *
     * @return 범위 안이면 0, 밖이면 가장 가까운 경계와의 차이(도)
     */
    public double deviation() {
        if (measured < min) {
            return min - measured;
        }
        if (measured > max) {
            return measured - max;
        }
        return 0.0;
    }
}
