package healthcare.ai;

import healthcare.contract.PoseEstimation;

import java.awt.image.BufferedImage;

/**
 * 자세 추정기: 사진에서 사람과 관절을 찾는 계약.
 *
 * <p>실제 구현은 {@link YoloPoseEstimator}이며, 시험에서는 고정된 값을 돌려주는
 * 대역(stub)으로 바꿔 끼울 수 있다.</p>
 */
public interface PoseEstimator {

    /**
     * 사진에서 사람 수와 대표 인물의 관절을 추정한다.
     *
     * @param image 분석할 사진
     * @return 관절 추정 정보(사람이 없으면 사람 수 0)
     */
    PoseEstimation estimate(BufferedImage image);
}
