package healthcare.ai;

import healthcare.contract.Joint;

/**
 * 검출결과: YOLO Pose가 찾은 사람 한 명의 경계 상자, 점수, 키포인트.
 *
 * <p>좌표는 모두 원본 사진의 픽셀 단위다.</p>
 */
public final class Detection {

    private final double x1;
    private final double y1;
    private final double x2;
    private final double y2;
    private final double score;
    private final double[] keypoints;

    /**
     * 검출결과를 생성한다.
     *
     * @param x1        경계 상자 왼쪽 위 x
     * @param y1        경계 상자 왼쪽 위 y
     * @param x2        경계 상자 오른쪽 아래 x
     * @param y2        경계 상자 오른쪽 아래 y
     * @param score     사람일 확률(0~1)
     * @param keypoints 길이 51의 배열(관절마다 x, y, 신뢰도)
     * @throws IllegalArgumentException 키포인트 배열 길이가 51이 아닌 경우
     */
    public Detection(double x1, double y1, double x2, double y2, double score, double[] keypoints) {
        if (keypoints == null || keypoints.length != Joint.COUNT * 3) {
            throw new IllegalArgumentException("keypoints 길이는 51이어야 합니다.");
        }
        this.x1 = x1;
        this.y1 = y1;
        this.x2 = x2;
        this.y2 = y2;
        this.score = score;
        this.keypoints = keypoints.clone();
    }

    /**
     * 경계 상자의 넓이를 계산한다.
     *
     * @return 넓이(픽셀²), 뒤집힌 상자는 0
     */
    public double area() {
        return Math.max(0.0, x2 - x1) * Math.max(0.0, y2 - y1);
    }

    /**
     * 다른 검출결과와의 IoU(교집합 넓이 / 합집합 넓이)를 계산한다.
     *
     * @param other 비교할 검출결과
     * @return 0~1 사이의 겹침 비율
     */
    public double iou(Detection other) {
        double interWidth = Math.min(x2, other.x2) - Math.max(x1, other.x1);
        double interHeight = Math.min(y2, other.y2) - Math.max(y1, other.y1);
        if (interWidth <= 0.0 || interHeight <= 0.0) {
            return 0.0;
        }
        double intersection = interWidth * interHeight;
        double union = area() + other.area() - intersection;
        return union <= 0.0 ? 0.0 : intersection / union;
    }

    /**
     * 경계 상자 왼쪽 위 x를 돌려준다.
     *
     * @return x1
     */
    public double getX1() {
        return x1;
    }

    /**
     * 경계 상자 왼쪽 위 y를 돌려준다.
     *
     * @return y1
     */
    public double getY1() {
        return y1;
    }

    /**
     * 경계 상자 오른쪽 아래 x를 돌려준다.
     *
     * @return x2
     */
    public double getX2() {
        return x2;
    }

    /**
     * 경계 상자 오른쪽 아래 y를 돌려준다.
     *
     * @return y2
     */
    public double getY2() {
        return y2;
    }

    /**
     * 사람일 확률을 돌려준다.
     *
     * @return 0~1 사이의 점수
     */
    public double getScore() {
        return score;
    }

    /**
     * 키포인트 배열의 복사본을 돌려준다.
     *
     * @return 길이 51의 배열(관절마다 x, y, 신뢰도)
     */
    public double[] getKeypoints() {
        return keypoints.clone();
    }
}
