package healthcare.ai;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * {@link Letterbox} 단위 시험: 비율 유지 리사이즈와 좌표 역변환.
 */
@DisplayName("레터박스 변환")
class LetterboxTest {

    private static final double EPS = 1e-9;

    @Test
    @DisplayName("가로로 긴 사진은 위아래에 여백이 생긴다")
    void landscapePhoto() {
        Letterbox letterbox = Letterbox.of(960, 720, 640);

        assertEquals(640.0 / 960.0, letterbox.getScale(), EPS);
        assertEquals(640, letterbox.getScaledWidth());
        assertEquals(480, letterbox.getScaledHeight());
        assertEquals(0.0, letterbox.getPadX(), EPS);
        assertEquals(80.0, letterbox.getPadY(), EPS);
    }

    @Test
    @DisplayName("세로로 긴 사진은 좌우에 여백이 생긴다")
    void portraitPhoto() {
        Letterbox letterbox = Letterbox.of(720, 960, 640);

        assertEquals(480, letterbox.getScaledWidth());
        assertEquals(640, letterbox.getScaledHeight());
        assertEquals(80.0, letterbox.getPadX(), EPS);
        assertEquals(0.0, letterbox.getPadY(), EPS);
    }

    @Test
    @DisplayName("입력 크기와 같은 정사각형 사진은 그대로 둔다")
    void squarePhoto() {
        Letterbox letterbox = Letterbox.of(640, 640, 640);

        assertEquals(1.0, letterbox.getScale(), EPS);
        assertEquals(0.0, letterbox.getPadX(), EPS);
        assertEquals(0.0, letterbox.getPadY(), EPS);
    }

    @Test
    @DisplayName("작은 사진은 확대된다")
    void smallPhotoIsEnlarged() {
        Letterbox letterbox = Letterbox.of(320, 160, 640);

        assertEquals(2.0, letterbox.getScale(), EPS);
        assertEquals(640, letterbox.getScaledWidth());
        assertEquals(320, letterbox.getScaledHeight());
        assertEquals(160.0, letterbox.getPadY(), EPS);
    }

    @Test
    @DisplayName("모델 좌표를 원본 사진 좌표로 되돌린다")
    void toSourceCoordinates() {
        Letterbox letterbox = Letterbox.of(960, 720, 640);

        assertEquals(480.0, letterbox.toSourceX(320), 1e-6);
        assertEquals(360.0, letterbox.toSourceY(320), 1e-6);
        assertEquals(0.0, letterbox.toSourceY(80), 1e-6);
        assertEquals(720.0, letterbox.toSourceY(560), 1e-6);
    }

    @Test
    @DisplayName("원본 → 모델 → 원본 변환은 원래 좌표로 돌아온다")
    void roundTrip() {
        Letterbox letterbox = Letterbox.of(1000, 333, 640);
        double sourceX = 777.0;
        double sourceY = 123.0;

        double modelX = sourceX * letterbox.getScale() + letterbox.getPadX();
        double modelY = sourceY * letterbox.getScale() + letterbox.getPadY();

        assertEquals(sourceX, letterbox.toSourceX(modelX), 1e-6);
        assertEquals(sourceY, letterbox.toSourceY(modelY), 1e-6);
    }

    @Test
    @DisplayName("여백이 홀수 픽셀이면 왼쪽·위쪽 여백을 내림한다")
    void oddPadding() {
        Letterbox letterbox = Letterbox.of(1000, 333, 640);

        assertEquals(213, letterbox.getScaledHeight());
        assertEquals(213.0, letterbox.getPadY(), EPS);
    }

    @Test
    @DisplayName("크기가 1보다 작으면 예외를 던진다")
    void rejectsInvalidSize() {
        assertThrows(IllegalArgumentException.class, () -> Letterbox.of(0, 10, 640));
        assertThrows(IllegalArgumentException.class, () -> Letterbox.of(10, -1, 640));
        assertThrows(IllegalArgumentException.class, () -> Letterbox.of(10, 10, 0));
    }
}
