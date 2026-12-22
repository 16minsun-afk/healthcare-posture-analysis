package healthcare.contract;

import java.util.Arrays;

/**
 * 관절추정정보: YOLO Pose가 사진에서 추정한 대표 인물의 관절 좌표와 신뢰도.
 *
 * <p>{@code keypoints}는 관절별 x, y 좌표를 순서대로(x0, y0, …, x16, y16) 원본 사진의
 * 픽셀 단위로 담고, {@code confidence}는 관절별 신뢰도(0~1)를 담는다.
 * {@code personCount}는 사진에서 검출된 사람 수다.</p>
 */
public final class PoseEstimation {

    private final int personCount;
    private final double[] keypoints;
    private final double[] confidence;

    /**
     * 관절추정정보를 생성한다.
     *
     * @param personCount 검출된 사람 수(0 이상)
     * @param keypoints   길이 34의 좌표 배열(x0, y0, …, x16, y16)
     * @param confidence  길이 17의 신뢰도 배열
     * @throws IllegalArgumentException 배열 길이가 맞지 않거나 사람 수가 음수인 경우
     */
    public PoseEstimation(int personCount, double[] keypoints, double[] confidence) {
        if (personCount < 0) {
            throw new IllegalArgumentException("personCount는 0 이상이어야 합니다.");
        }
        if (keypoints == null || keypoints.length != Joint.COUNT * 2) {
            throw new IllegalArgumentException("keypoints 길이는 34여야 합니다.");
        }
        if (confidence == null || confidence.length != Joint.COUNT) {
            throw new IllegalArgumentException("confidence 길이는 17이어야 합니다.");
        }
        this.personCount = personCount;
        this.keypoints = keypoints.clone();
        this.confidence = confidence.clone();
    }

    /**
     * 사람이 검출되지 않은 빈 추정 결과를 만든다.
     *
     * @return 사람 수 0, 모든 좌표·신뢰도 0인 추정 결과
     */
    public static PoseEstimation empty() {
        return new PoseEstimation(0, new double[Joint.COUNT * 2], new double[Joint.COUNT]);
    }

    /**
     * 검출된 사람 수를 돌려준다.
     *
     * @return 사람 수
     */
    public int getPersonCount() {
        return personCount;
    }

    /**
     * 관절의 x 좌표를 돌려준다.
     *
     * @param joint 관절
     * @return 원본 사진 기준 x 좌표(픽셀)
     */
    public double x(Joint joint) {
        return keypoints[joint.index() * 2];
    }

    /**
     * 관절의 y 좌표를 돌려준다.
     *
     * @param joint 관절
     * @return 원본 사진 기준 y 좌표(픽셀, 아래 방향이 +)
     */
    public double y(Joint joint) {
        return keypoints[joint.index() * 2 + 1];
    }

    /**
     * 관절의 신뢰도를 돌려준다.
     *
     * @param joint 관절
     * @return 0~1 사이 신뢰도
     */
    public double confidenceOf(Joint joint) {
        return confidence[joint.index()];
    }

    /**
     * 관절이 판정에 사용할 수 있을 만큼 관측되었는지 확인한다.
     *
     * @param joint     관절
     * @param threshold 신뢰도 임계값
     * @return 신뢰도가 임계값 이상이면 true
     */
    public boolean isVisible(Joint joint, double threshold) {
        return confidence[joint.index()] >= threshold;
    }

    /**
     * 좌표 배열의 복사본을 돌려준다.
     *
     * @return 길이 34의 좌표 배열
     */
    public double[] getKeypoints() {
        return keypoints.clone();
    }

    /**
     * 신뢰도 배열의 복사본을 돌려준다.
     *
     * @return 길이 17의 신뢰도 배열
     */
    public double[] getConfidence() {
        return confidence.clone();
    }

    @Override
    public String toString() {
        return "PoseEstimation[personCount=" + personCount + ", confidence=" + Arrays.toString(confidence) + "]";
    }
}
