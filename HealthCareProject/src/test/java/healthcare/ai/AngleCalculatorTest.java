package healthcare.ai;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link AngleCalculator} 단위 시험: 관절 각도·기울기 계산.
 */
@DisplayName("각도 계산")
class AngleCalculatorTest {

    private static final double EPS = 1e-9;

    @Test
    @DisplayName("직각을 이루는 세 점의 각도는 90°이다")
    void rightAngle() {
        assertEquals(90.0, AngleCalculator.angle(1, 0, 0, 0, 0, 1), EPS);
    }

    @Test
    @DisplayName("일직선 위의 세 점의 각도는 180°이다")
    void straightLine() {
        assertEquals(180.0, AngleCalculator.angle(-1, 0, 0, 0, 1, 0), EPS);
    }

    @Test
    @DisplayName("같은 방향의 두 벡터가 이루는 각도는 0°이다")
    void zeroAngle() {
        assertEquals(0.0, AngleCalculator.angle(1, 0, 0, 0, 3, 0), EPS);
    }

    @Test
    @DisplayName("정삼각형의 꼭짓점 각도는 60°이다")
    void equilateralTriangle() {
        assertEquals(60.0, AngleCalculator.angle(1, 0, 0, 0, 0.5, Math.sqrt(3) / 2), 1e-6);
    }

    @Test
    @DisplayName("각도는 점의 순서(A, C)를 바꿔도 같다")
    void symmetric() {
        double first = AngleCalculator.angle(120, 40, 80, 200, 300, 260);
        double second = AngleCalculator.angle(300, 260, 80, 200, 120, 40);
        assertEquals(first, second, EPS);
    }

    @Test
    @DisplayName("꼭짓점과 같은 점이 있으면 각도를 구할 수 없다(NaN)")
    void degenerateAngle() {
        assertTrue(Double.isNaN(AngleCalculator.angle(0, 0, 0, 0, 1, 1)));
        assertTrue(Double.isNaN(AngleCalculator.angle(1, 1, 0, 0, 0, 0)));
    }

    @Test
    @DisplayName("수직 대비 기울기: 수직 0°, 대각선 45°, 수평 90°")
    void inclinationFromVertical() {
        assertEquals(0.0, AngleCalculator.inclinationFromVertical(0, 0, 0, -10), EPS);
        assertEquals(45.0, AngleCalculator.inclinationFromVertical(0, 0, 10, -10), EPS);
        assertEquals(90.0, AngleCalculator.inclinationFromVertical(0, 0, 10, 0), EPS);
    }

    @Test
    @DisplayName("수직 대비 기울기는 선분의 방향과 무관하다")
    void inclinationFromVerticalIgnoresDirection() {
        assertEquals(45.0, AngleCalculator.inclinationFromVertical(0, 0, -10, 10), EPS);
        assertEquals(AngleCalculator.inclinationFromVertical(3, 7, 11, 2),
                AngleCalculator.inclinationFromVertical(11, 2, 3, 7), EPS);
    }

    @Test
    @DisplayName("수평 대비 기울기: 수평 0°, 대각선 45°, 수직 90°")
    void inclinationFromHorizontal() {
        assertEquals(0.0, AngleCalculator.inclinationFromHorizontal(0, 0, 10, 0), EPS);
        assertEquals(45.0, AngleCalculator.inclinationFromHorizontal(0, 0, 10, 10), EPS);
        assertEquals(90.0, AngleCalculator.inclinationFromHorizontal(0, 0, 0, 5), EPS);
    }

    @Test
    @DisplayName("수직·수평 대비 기울기의 합은 90°이다")
    void inclinationsAreComplementary() {
        double vertical = AngleCalculator.inclinationFromVertical(10, 20, 70, 55);
        double horizontal = AngleCalculator.inclinationFromHorizontal(10, 20, 70, 55);
        assertEquals(90.0, vertical + horizontal, EPS);
    }

    @Test
    @DisplayName("두 점이 같으면 기울기를 구할 수 없다(NaN)")
    void degenerateInclination() {
        assertTrue(Double.isNaN(AngleCalculator.inclinationFromVertical(5, 5, 5, 5)));
        assertTrue(Double.isNaN(AngleCalculator.inclinationFromHorizontal(5, 5, 5, 5)));
    }
}
