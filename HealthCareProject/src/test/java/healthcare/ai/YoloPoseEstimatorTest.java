package healthcare.ai;

import healthcare.contract.Joint;
import healthcare.contract.PoseEstimation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link YoloPoseEstimator} 단위 시험: 전처리, 모델 출력 디코딩, NMS.
 *
 * <p>모델 파일 없이 직접 만든 출력 텐서로 알고리즘을 확인한다.
 * 실제 모델을 쓰는 시험은 {@code YoloPoseIntegrationTest}에 있다.</p>
 */
@DisplayName("YOLO Pose 전처리·디코딩·NMS")
class YoloPoseEstimatorTest {

    private final YoloPoseEstimator estimator = new YoloPoseEstimator();

    /** 후보 n개짜리 빈 출력 텐서([56][n])를 만든다. */
    private static float[][] emptyOutput(int candidates) {
        return new float[YoloPoseEstimator.CHANNELS][candidates];
    }

    /** 후보 하나를 채운다. 모든 키포인트는 상자 중심에 신뢰도 0.9로 둔다. */
    private static void put(float[][] output, int index, float cx, float cy, float w, float h, float score) {
        output[0][index] = cx;
        output[1][index] = cy;
        output[2][index] = w;
        output[3][index] = h;
        output[4][index] = score;
        for (int k = 0; k < Joint.COUNT; k++) {
            output[5 + k * 3][index] = cx;
            output[6 + k * 3][index] = cy;
            output[7 + k * 3][index] = 0.9f;
        }
    }

    @Test
    @DisplayName("전처리 결과는 3×640×640 크기이며 여백은 회색(114)이다")
    void preprocessProducesNormalizedChwTensor() {
        BufferedImage image = new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(255, 0, 0));
        g.fillRect(0, 0, 200, 100);
        g.dispose();
        Letterbox letterbox = Letterbox.of(200, 100, YoloPoseEstimator.INPUT_SIZE);

        float[] tensor = estimator.preprocess(image, letterbox);

        int plane = YoloPoseEstimator.INPUT_SIZE * YoloPoseEstimator.INPUT_SIZE;
        assertEquals(3 * plane, tensor.length);
        // 맨 위 줄은 여백(회색 114/255)
        assertEquals(114 / 255f, tensor[0], 1e-6);
        assertEquals(114 / 255f, tensor[plane], 1e-6);
        assertEquals(114 / 255f, tensor[2 * plane], 1e-6);
        // 한가운데는 사진(빨강): R=1, G=0, B=0
        int center = 320 * YoloPoseEstimator.INPUT_SIZE + 320;
        assertEquals(1f, tensor[center], 1e-6);
        assertEquals(0f, tensor[plane + center], 1e-6);
        assertEquals(0f, tensor[2 * plane + center], 1e-6);
    }

    @Test
    @DisplayName("점수가 0.25 미만인 후보는 버린다")
    void decodeFiltersByConfidence() {
        float[][] output = emptyOutput(3);
        put(output, 0, 320, 320, 100, 200, 0.90f);
        put(output, 1, 100, 100, 50, 50, 0.24f);
        put(output, 2, 500, 400, 80, 160, 0.25f);

        List<Detection> detections = estimator.decode(output, Letterbox.of(640, 640, 640));

        assertEquals(2, detections.size());
        assertEquals(0.90, detections.get(0).getScore(), 1e-6);
        assertEquals(0.25, detections.get(1).getScore(), 1e-6);
    }

    @Test
    @DisplayName("중심·크기 형식의 상자를 꼭짓점 형식으로 바꾸고 원본 좌표로 되돌린다")
    void decodeRestoresSourceCoordinates() {
        float[][] output = emptyOutput(1);
        put(output, 0, 320, 320, 100, 200, 0.9f);
        // 1280×720 사진: scale 0.5, 위아래 여백 140
        Letterbox letterbox = Letterbox.of(1280, 720, 640);

        Detection detection = estimator.decode(output, letterbox).get(0);

        assertEquals(540.0, detection.getX1(), 1e-6);
        assertEquals(160.0, detection.getY1(), 1e-6);
        assertEquals(740.0, detection.getX2(), 1e-6);
        assertEquals(560.0, detection.getY2(), 1e-6);
        double[] keypoints = detection.getKeypoints();
        assertEquals(51, keypoints.length);
        assertEquals(640.0, keypoints[0], 1e-6);
        assertEquals(360.0, keypoints[1], 1e-6);
        assertEquals(0.9, keypoints[2], 1e-6);
    }

    @Test
    @DisplayName("채널 수가 56이 아닌 출력은 거부한다")
    void decodeRejectsUnexpectedShape() {
        assertThrows(IllegalArgumentException.class,
                () -> estimator.decode(new float[10][8400], Letterbox.of(640, 640, 640)));
    }

    @Test
    @DisplayName("겹침 비율(IoU)을 계산한다")
    void intersectionOverUnion() {
        double[] keypoints = new double[51];
        Detection a = new Detection(0, 0, 100, 100, 0.9, keypoints);
        Detection half = new Detection(50, 0, 150, 100, 0.8, keypoints);
        Detection apart = new Detection(200, 200, 300, 300, 0.7, keypoints);

        assertEquals(10_000.0, a.area(), 1e-9);
        assertEquals(1.0, a.iou(a), 1e-9);
        assertEquals(5_000.0 / 15_000.0, a.iou(half), 1e-9);
        assertEquals(0.0, a.iou(apart), 1e-9);
        assertEquals(a.iou(half), half.iou(a), 1e-9);
    }

    @Test
    @DisplayName("TC-34 같은 사람을 가리키는 겹친 검출은 점수가 가장 높은 것만 남긴다")
    void nonMaxSuppressionRemovesDuplicates() {
        float[][] output = emptyOutput(4);
        put(output, 0, 300, 300, 100, 200, 0.60f);   // 사람 A의 중복 검출
        put(output, 1, 304, 302, 100, 200, 0.90f);   // 사람 A
        put(output, 2, 520, 300, 100, 200, 0.80f);   // 사람 B
        put(output, 3, 100, 100, 60, 60, 0.10f);     // 점수 미달

        List<Detection> people = estimator.nonMaxSuppression(
                estimator.decode(output, Letterbox.of(640, 640, 640)));

        assertEquals(2, people.size());
        assertEquals(0.90, people.get(0).getScore(), 1e-6);
        assertEquals(0.80, people.get(1).getScore(), 1e-6);
    }

    @Test
    @DisplayName("조금만 겹친 검출(IoU 0.5 이하)은 서로 다른 사람으로 본다")
    void nonMaxSuppressionKeepsSlightOverlap() {
        double[] keypoints = new double[51];
        Detection a = new Detection(0, 0, 100, 100, 0.9, keypoints);
        Detection b = new Detection(50, 0, 150, 100, 0.8, keypoints);

        assertEquals(2, estimator.nonMaxSuppression(List.of(b, a)).size());
        assertEquals(0.9, estimator.nonMaxSuppression(List.of(b, a)).get(0).getScore(), 1e-9);
    }

    @Test
    @DisplayName("검출이 없으면 사람 수 0인 추정 결과가 된다")
    void noDetectionGivesEmptyPose() {
        PoseEstimation pose = estimator.toPoseEstimation(List.of());

        assertEquals(0, pose.getPersonCount());
        assertEquals(0.0, pose.confidenceOf(Joint.LEFT_KNEE), 1e-9);
    }

    @Test
    @DisplayName("대표 인물은 점수가 가장 높은 검출이며 사람 수는 NMS 후 검출 수이다")
    void representativeIsHighestScore() {
        float[][] output = emptyOutput(2);
        put(output, 0, 520, 300, 100, 200, 0.80f);
        put(output, 1, 300, 310, 100, 200, 0.90f);

        PoseEstimation pose = estimator.toPoseEstimation(estimator.nonMaxSuppression(
                estimator.decode(output, Letterbox.of(640, 640, 640))));

        assertEquals(2, pose.getPersonCount());
        assertEquals(300.0, pose.x(Joint.NOSE), 1e-6);
        assertEquals(310.0, pose.y(Joint.RIGHT_ANKLE), 1e-6);
        assertEquals(0.9, pose.confidenceOf(Joint.LEFT_HIP), 1e-6);
        assertTrue(pose.isVisible(Joint.LEFT_HIP, 0.5));
    }
}
