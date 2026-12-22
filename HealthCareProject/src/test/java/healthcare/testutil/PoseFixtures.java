package healthcare.testutil;

import healthcare.contract.Joint;
import healthcare.contract.PoseEstimation;

/**
 * 시험용 관절 좌표 생성기.
 *
 * <p>원하는 각도를 정확히 갖는 측면 자세를 기하학적으로 만들어, YOLO 모델 없이도
 * 판정 규칙을 시험할 수 있게 한다. 각도는 "위쪽에서 화면 오른쪽으로" 잰다.</p>
 */
public final class PoseFixtures {

    /** 카메라에 가까운 쪽(오른쪽) 관절의 신뢰도. */
    public static final double NEAR = 0.9;
    /** 카메라에서 먼 쪽(왼쪽) 관절의 신뢰도. */
    public static final double FAR = 0.6;

    private PoseFixtures() {
    }

    /**
     * 한 점에서 지정한 방향·거리만큼 떨어진 점을 구한다.
     *
     * @param x        시작 x
     * @param y        시작 y
     * @param length   거리
     * @param thetaDeg 위쪽(0°)에서 화면 오른쪽(90°)으로 잰 방향
     * @return {x, y}
     */
    public static double[] polar(double x, double y, double length, double thetaDeg) {
        double theta = Math.toRadians(thetaDeg);
        return new double[] {x + length * Math.sin(theta), y - length * Math.cos(theta)};
    }

    /**
     * 화면 오른쪽을 보는 측면 스쿼트 자세를 만든다.
     *
     * @param kneeAngle 엉덩이-무릎-발목 각도
     * @param torsoLean 상체의 수직 대비 기울기
     * @param shinLean  정강이의 수직 대비 기울기
     * @return 한 사람이 검출된 관절 추정 정보
     */
    public static PoseEstimation squat(double kneeAngle, double torsoLean, double shinLean) {
        return squatBuilder(kneeAngle, torsoLean, shinLean).build(1);
    }

    /**
     * 스쿼트 자세의 빌더를 돌려준다(일부 관절을 바꿔 시험할 때 사용).
     *
     * @param kneeAngle 엉덩이-무릎-발목 각도
     * @param torsoLean 상체의 수직 대비 기울기
     * @param shinLean  정강이의 수직 대비 기울기
     * @return 빌더
     */
    public static Builder squatBuilder(double kneeAngle, double torsoLean, double shinLean) {
        double[] ankle = {500, 900};
        double[] knee = polar(ankle[0], ankle[1], 200, shinLean);
        double[] hip = polar(knee[0], knee[1], 220, shinLean + 180 + kneeAngle);
        double[] shoulder = polar(hip[0], hip[1], 260, torsoLean);
        double[] elbow = polar(shoulder[0], shoulder[1], 130, 100);
        double[] wrist = polar(elbow[0], elbow[1], 120, 80);
        return new Builder()
                .both(Joint.LEFT_ANKLE, Joint.RIGHT_ANKLE, ankle)
                .both(Joint.LEFT_KNEE, Joint.RIGHT_KNEE, knee)
                .both(Joint.LEFT_HIP, Joint.RIGHT_HIP, hip)
                .both(Joint.LEFT_SHOULDER, Joint.RIGHT_SHOULDER, shoulder)
                .both(Joint.LEFT_ELBOW, Joint.RIGHT_ELBOW, elbow)
                .both(Joint.LEFT_WRIST, Joint.RIGHT_WRIST, wrist);
    }

    /**
     * 머리가 화면 오른쪽을 향한 측면 푸시업 자세를 만든다.
     *
     * @param bodyLineAngle 어깨-엉덩이-발목 각도
     * @param hipBelow      엉덩이가 어깨-발목 선보다 아래(처짐)이면 true, 위(들림)이면 false
     * @param elbowAngle    어깨-팔꿈치-손목 각도
     * @param inclination   어깨-발목 선의 수평 대비 기울기
     * @return 한 사람이 검출된 관절 추정 정보
     */
    public static PoseEstimation pushup(double bodyLineAngle, boolean hipBelow, double elbowAngle,
                                        double inclination) {
        return pushupBuilder(bodyLineAngle, hipBelow, elbowAngle, inclination).build(1);
    }

    /**
     * 푸시업 자세의 빌더를 돌려준다.
     *
     * @param bodyLineAngle 어깨-엉덩이-발목 각도
     * @param hipBelow      엉덩이가 어깨-발목 선보다 아래이면 true
     * @param elbowAngle    어깨-팔꿈치-손목 각도
     * @param inclination   어깨-발목 선의 수평 대비 기울기
     * @return 빌더
     */
    public static Builder pushupBuilder(double bodyLineAngle, boolean hipBelow, double elbowAngle,
                                        double inclination) {
        double bodyLength = 600;
        double incl = Math.toRadians(inclination);
        double[] ankle = {200, 800};
        double[] shoulder = {ankle[0] + bodyLength * Math.cos(incl), ankle[1] - bodyLength * Math.sin(incl)};
        double midX = (ankle[0] + shoulder[0]) / 2;
        double midY = (ankle[1] + shoulder[1]) / 2;
        double offset = bodyLineAngle >= 180 ? 0
                : (bodyLength / 2) / Math.tan(Math.toRadians(bodyLineAngle) / 2);
        double sign = hipBelow ? 1 : -1;
        double[] hip = {midX + sign * offset * Math.sin(incl), midY + sign * offset * Math.cos(incl)};
        double armLength = 150;
        double half = Math.toRadians(elbowAngle) / 2;
        double[] wrist = {shoulder[0], shoulder[1] + 2 * armLength * Math.sin(half)};
        double[] elbow = {shoulder[0] - armLength * Math.cos(half), (shoulder[1] + wrist[1]) / 2};
        double[] knee = {(ankle[0] + hip[0]) / 2, (ankle[1] + hip[1]) / 2};
        return new Builder()
                .both(Joint.LEFT_ANKLE, Joint.RIGHT_ANKLE, ankle)
                .both(Joint.LEFT_KNEE, Joint.RIGHT_KNEE, knee)
                .both(Joint.LEFT_HIP, Joint.RIGHT_HIP, hip)
                .both(Joint.LEFT_SHOULDER, Joint.RIGHT_SHOULDER, shoulder)
                .both(Joint.LEFT_ELBOW, Joint.RIGHT_ELBOW, elbow)
                .both(Joint.LEFT_WRIST, Joint.RIGHT_WRIST, wrist);
    }

    /**
     * 관절 추정 정보를 조립하는 빌더.
     */
    public static final class Builder {

        private final double[] keypoints = new double[Joint.COUNT * 2];
        private final double[] confidence = new double[Joint.COUNT];

        /**
         * 관절 하나의 좌표와 신뢰도를 지정한다.
         *
         * @param joint 관절
         * @param x     x 좌표
         * @param y     y 좌표
         * @param conf  신뢰도
         * @return 이 빌더
         */
        public Builder set(Joint joint, double x, double y, double conf) {
            keypoints[joint.index() * 2] = x;
            keypoints[joint.index() * 2 + 1] = y;
            confidence[joint.index()] = conf;
            return this;
        }

        /**
         * 좌·우 관절을 같은 위치에 둔다. 오른쪽이 카메라에 가까운 쪽이다.
         *
         * @param left  왼쪽 관절
         * @param right 오른쪽 관절
         * @param point {x, y}
         * @return 이 빌더
         */
        public Builder both(Joint left, Joint right, double[] point) {
            set(left, point[0], point[1], FAR);
            set(right, point[0], point[1], NEAR);
            return this;
        }

        /**
         * 관절 하나의 신뢰도만 바꾼다.
         *
         * @param joint 관절
         * @param conf  신뢰도
         * @return 이 빌더
         */
        public Builder confidence(Joint joint, double conf) {
            confidence[joint.index()] = conf;
            return this;
        }

        /**
         * 모든 x 좌표를 좌우로 뒤집는다(반대 방향을 보는 자세).
         *
         * @param width 사진 너비
         * @return 이 빌더
         */
        public Builder mirror(double width) {
            for (int i = 0; i < Joint.COUNT; i++) {
                keypoints[i * 2] = width - keypoints[i * 2];
            }
            return this;
        }

        /**
         * 관절 추정 정보를 만든다.
         *
         * @param personCount 검출된 사람 수
         * @return 관절 추정 정보
         */
        public PoseEstimation build(int personCount) {
            return new PoseEstimation(personCount, keypoints, confidence);
        }
    }
}
