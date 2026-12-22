package healthcare.ai;

/**
 * 관절 좌표로부터 각도를 계산하는 유틸리티.
 *
 * <p>좌표계는 이미지 좌표계(x는 오른쪽, y는 아래쪽이 +)이며 결과는 모두 도(°) 단위다.</p>
 */
public final class AngleCalculator {

    private AngleCalculator() {
    }

    /**
     * 세 점 A-B-C가 이루는 각도(꼭짓점 B)를 계산한다.
     *
     * <p>일처리 순서: ① 벡터 BA, BC를 구한다 ② 내적과 두 벡터의 길이로 cos θ를 구한다
     * ③ 부동소수 오차를 막기 위해 [-1, 1]로 자른 뒤 acos로 각도를 구한다.</p>
     *
     * @param ax 점 A의 x
     * @param ay 점 A의 y
     * @param bx 꼭짓점 B의 x
     * @param by 꼭짓점 B의 y
     * @param cx 점 C의 x
     * @param cy 점 C의 y
     * @return 0~180° 사이의 각도. A 또는 C가 B와 같은 점이면 {@link Double#NaN}
     */
    public static double angle(double ax, double ay, double bx, double by, double cx, double cy) {
        double v1x = ax - bx;
        double v1y = ay - by;
        double v2x = cx - bx;
        double v2y = cy - by;
        double length1 = Math.hypot(v1x, v1y);
        double length2 = Math.hypot(v2x, v2y);
        if (length1 == 0.0 || length2 == 0.0) {
            return Double.NaN;
        }
        double cos = (v1x * v2x + v1y * v2y) / (length1 * length2);
        cos = Math.max(-1.0, Math.min(1.0, cos));
        return Math.toDegrees(Math.acos(cos));
    }

    /**
     * 두 점을 잇는 선분이 수직선과 이루는 기울기를 계산한다.
     *
     * @param x1 첫 번째 점의 x
     * @param y1 첫 번째 점의 y
     * @param x2 두 번째 점의 x
     * @param y2 두 번째 점의 y
     * @return 0°(완전히 수직)~90°(완전히 수평). 두 점이 같으면 {@link Double#NaN}
     */
    public static double inclinationFromVertical(double x1, double y1, double x2, double y2) {
        double dx = Math.abs(x2 - x1);
        double dy = Math.abs(y2 - y1);
        if (dx == 0.0 && dy == 0.0) {
            return Double.NaN;
        }
        return Math.toDegrees(Math.atan2(dx, dy));
    }

    /**
     * 두 점을 잇는 선분이 수평선과 이루는 기울기를 계산한다.
     *
     * @param x1 첫 번째 점의 x
     * @param y1 첫 번째 점의 y
     * @param x2 두 번째 점의 x
     * @param y2 두 번째 점의 y
     * @return 0°(완전히 수평)~90°(완전히 수직). 두 점이 같으면 {@link Double#NaN}
     */
    public static double inclinationFromHorizontal(double x1, double y1, double x2, double y2) {
        double dx = Math.abs(x2 - x1);
        double dy = Math.abs(y2 - y1);
        if (dx == 0.0 && dy == 0.0) {
            return Double.NaN;
        }
        return Math.toDegrees(Math.atan2(dy, dx));
    }
}
