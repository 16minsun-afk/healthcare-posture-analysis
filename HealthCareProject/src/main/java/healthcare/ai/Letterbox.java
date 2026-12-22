package healthcare.ai;

/**
 * 레터박스 변환: 원본 사진을 비율을 유지한 채 정사각형 모델 입력에 맞추는 변환.
 *
 * <p>원본을 {@code scale}배로 줄여 가운데에 놓고 남는 부분은 여백(padding)으로 채운다.
 * 모델이 출력한 좌표는 {@link #toSourceX(double)}, {@link #toSourceY(double)}로
 * 원본 사진 좌표로 되돌린다.</p>
 */
public final class Letterbox {

    private final double scale;
    private final double padX;
    private final double padY;
    private final int scaledWidth;
    private final int scaledHeight;

    private Letterbox(double scale, double padX, double padY, int scaledWidth, int scaledHeight) {
        this.scale = scale;
        this.padX = padX;
        this.padY = padY;
        this.scaledWidth = scaledWidth;
        this.scaledHeight = scaledHeight;
    }

    /**
     * 원본 크기와 모델 입력 크기로 레터박스 변환을 계산한다.
     *
     * <p>일처리 순서: ① {@code scale = min(size/너비, size/높이)}
     * ② 축소된 크기 = round(너비·scale), round(높이·scale)
     * ③ 좌우·상하 여백 = (size - 축소된 크기) / 2 (정수 픽셀로 내림 반올림)</p>
     *
     * @param srcWidth  원본 너비(픽셀, 1 이상)
     * @param srcHeight 원본 높이(픽셀, 1 이상)
     * @param size      모델 입력 한 변의 길이(픽셀, 1 이상)
     * @return 계산된 변환
     * @throws IllegalArgumentException 크기가 1보다 작은 경우
     */
    public static Letterbox of(int srcWidth, int srcHeight, int size) {
        if (srcWidth < 1 || srcHeight < 1 || size < 1) {
            throw new IllegalArgumentException("크기는 1 이상이어야 합니다.");
        }
        double scale = Math.min((double) size / srcWidth, (double) size / srcHeight);
        int scaledWidth = Math.max(1, Math.min(size, (int) Math.round(srcWidth * scale)));
        int scaledHeight = Math.max(1, Math.min(size, (int) Math.round(srcHeight * scale)));
        double padX = Math.round((size - scaledWidth) / 2.0 - 0.1);
        double padY = Math.round((size - scaledHeight) / 2.0 - 0.1);
        return new Letterbox(scale, padX, padY, scaledWidth, scaledHeight);
    }

    /**
     * 모델 입력 좌표계의 x를 원본 사진의 x로 되돌린다.
     *
     * @param x 모델 입력 좌표계의 x
     * @return 원본 사진의 x(픽셀)
     */
    public double toSourceX(double x) {
        return (x - padX) / scale;
    }

    /**
     * 모델 입력 좌표계의 y를 원본 사진의 y로 되돌린다.
     *
     * @param y 모델 입력 좌표계의 y
     * @return 원본 사진의 y(픽셀)
     */
    public double toSourceY(double y) {
        return (y - padY) / scale;
    }

    /**
     * 축소 배율을 돌려준다.
     *
     * @return 원본 대비 배율
     */
    public double getScale() {
        return scale;
    }

    /**
     * 왼쪽 여백을 돌려준다.
     *
     * @return 여백(픽셀)
     */
    public double getPadX() {
        return padX;
    }

    /**
     * 위쪽 여백을 돌려준다.
     *
     * @return 여백(픽셀)
     */
    public double getPadY() {
        return padY;
    }

    /**
     * 축소된 사진의 너비를 돌려준다.
     *
     * @return 너비(픽셀)
     */
    public int getScaledWidth() {
        return scaledWidth;
    }

    /**
     * 축소된 사진의 높이를 돌려준다.
     *
     * @return 높이(픽셀)
     */
    public int getScaledHeight() {
        return scaledHeight;
    }
}
