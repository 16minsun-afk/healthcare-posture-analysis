package healthcare.ai;

import healthcare.contract.PoseEstimation;
import healthcare.contract.PostureResult;

/**
 * 운동판정규칙: 관절 추정 정보를 운동별 기준과 비교하는 계약.
 */
public interface ExerciseRule {

    /**
     * 한 사람의 관절 추정 정보를 기준과 비교해 판정한다.
     *
     * @param pose 대표 인물의 관절 추정 정보
     * @return 기준 적합 / 교정 필요 / 판정 불가 중 하나의 결과
     */
    PostureResult evaluate(PoseEstimation pose);
}
