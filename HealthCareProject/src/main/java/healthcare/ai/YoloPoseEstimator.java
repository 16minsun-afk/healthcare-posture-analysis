package healthcare.ai;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import healthcare.contract.Joint;
import healthcare.contract.PoseEstimation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * YOLO자세추정기: YOLO11n-pose(ONNX) 모델로 사진에서 사람과 17개 관절을 추정한다.
 *
 * <p>처리 흐름은 ① 레터박스 전처리 → ② ONNX Runtime 추론 → ③ 출력 디코딩 →
 * ④ NMS(겹치는 검출 제거) → ⑤ 대표 인물 선택이다. 모델은 클래스패스의
 * {@code /models/yolo11n-pose.onnx}에서 처음 사용할 때 한 번만 읽는다.</p>
 *
 * <p>모델 입력은 {@code images[1,3,640,640]}(RGB, 0~1), 출력은
 * {@code output0[1,56,8400]}이며 한 후보는 {@code cx, cy, w, h, conf}와
 * 17 × ({@code x, y, 신뢰도})로 이루어진다.</p>
 */
public final class YoloPoseEstimator implements PoseEstimator, AutoCloseable {

    /** 모델 입력 한 변의 길이(픽셀). */
    public static final int INPUT_SIZE = 640;

    /** 사람으로 인정하는 최소 점수. */
    public static final float CONF_THRESHOLD = 0.25f;

    /** NMS에서 같은 사람으로 보는 IoU 기준. */
    public static final double IOU_THRESHOLD = 0.5;

    /** 클래스패스에서의 모델 위치. */
    public static final String MODEL_RESOURCE = "/models/yolo11n-pose.onnx";

    /** 후보 하나의 값 개수: 상자 4 + 점수 1 + 키포인트 17×3. */
    static final int CHANNELS = 5 + Joint.COUNT * 3;

    private static final int PAD_GRAY = 114;

    private OrtEnvironment environment;
    private OrtSession session;
    private String inputName;

    /**
     * 추정기를 생성한다. 모델은 첫 추정 때 불러온다.
     */
    public YoloPoseEstimator() {
        // 모델 로딩은 ensureSession()에서 지연 수행한다.
    }

    /**
     * 사진에서 사람 수와 대표 인물(점수가 가장 높은 사람)의 관절을 추정한다.
     *
     * @param image 분석할 사진
     * @return 관절 추정 정보(사람이 없으면 사람 수 0)
     * @throws IllegalStateException 모델을 불러오지 못했거나 추론에 실패한 경우
     */
    @Override
    public synchronized PoseEstimation estimate(BufferedImage image) {
        return toPoseEstimation(detect(image));
    }

    /**
     * 사진에서 사람을 모두 찾는다.
     *
     * @param image 분석할 사진
     * @return NMS를 거친 검출결과(점수 내림차순). 사람이 없으면 빈 목록
     * @throws IllegalStateException 모델을 불러오지 못했거나 추론에 실패한 경우
     */
    public synchronized List<Detection> detect(BufferedImage image) {
        Objects.requireNonNull(image, "image");
        ensureSession();
        Letterbox letterbox = Letterbox.of(image.getWidth(), image.getHeight(), INPUT_SIZE);
        float[] input = preprocess(image, letterbox);
        float[][] output;
        try (OnnxTensor tensor = OnnxTensor.createTensor(environment, FloatBuffer.wrap(input),
                new long[] {1, 3, INPUT_SIZE, INPUT_SIZE});
             OrtSession.Result result = session.run(Collections.singletonMap(inputName, tensor))) {
            float[][][] raw = (float[][][]) result.get(0).getValue();
            output = raw[0];
        } catch (OrtException e) {
            throw new IllegalStateException("YOLO Pose 추론에 실패했습니다.", e);
        }
        return nonMaxSuppression(decode(output, letterbox));
    }

    /**
     * 사진을 모델 입력 텐서로 바꾼다.
     *
     * <p>비율을 유지해 640×640 회색(114) 바탕의 가운데에 그리고, RGB 값을 0~1로 정규화하여
     * 채널 우선(CHW) 순서의 배열로 만든다.</p>
     *
     * @param image     원본 사진
     * @param letterbox 레터박스 변환
     * @return 길이 3·640·640의 입력 배열
     */
    float[] preprocess(BufferedImage image, Letterbox letterbox) {
        BufferedImage canvas = new BufferedImage(INPUT_SIZE, INPUT_SIZE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = canvas.createGraphics();
        try {
            g.setColor(new Color(PAD_GRAY, PAD_GRAY, PAD_GRAY));
            g.fillRect(0, 0, INPUT_SIZE, INPUT_SIZE);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(image, (int) letterbox.getPadX(), (int) letterbox.getPadY(),
                    letterbox.getScaledWidth(), letterbox.getScaledHeight(), null);
        } finally {
            g.dispose();
        }
        int plane = INPUT_SIZE * INPUT_SIZE;
        int[] rgb = canvas.getRGB(0, 0, INPUT_SIZE, INPUT_SIZE, null, 0, INPUT_SIZE);
        float[] data = new float[3 * plane];
        for (int i = 0; i < plane; i++) {
            int pixel = rgb[i];
            data[i] = ((pixel >> 16) & 0xFF) / 255.0f;
            data[plane + i] = ((pixel >> 8) & 0xFF) / 255.0f;
            data[2 * plane + i] = (pixel & 0xFF) / 255.0f;
        }
        return data;
    }

    /**
     * 모델 출력을 검출결과 목록으로 바꾼다.
     *
     * <p>후보마다 점수가 {@link #CONF_THRESHOLD} 이상이면 중심·크기 형식의 상자를
     * 꼭짓점 형식으로 바꾸고, 상자와 키포인트 좌표를 원본 사진 좌표로 되돌린다.</p>
     *
     * @param output    {@code [56][후보 수]} 형태의 모델 출력
     * @param letterbox 전처리에 사용한 레터박스 변환
     * @return 점수 기준을 넘는 검출결과(정렬되지 않음)
     * @throws IllegalArgumentException 출력 형태가 예상과 다른 경우
     */
    List<Detection> decode(float[][] output, Letterbox letterbox) {
        if (output == null || output.length != CHANNELS) {
            throw new IllegalArgumentException("모델 출력 형태가 올바르지 않습니다. 채널 수는 " + CHANNELS + "이어야 합니다.");
        }
        int candidates = output[0].length;
        List<Detection> detections = new ArrayList<>();
        for (int i = 0; i < candidates; i++) {
            float score = output[4][i];
            if (score < CONF_THRESHOLD) {
                continue;
            }
            double cx = output[0][i];
            double cy = output[1][i];
            double halfWidth = output[2][i] / 2.0;
            double halfHeight = output[3][i] / 2.0;
            double[] keypoints = new double[Joint.COUNT * 3];
            for (int k = 0; k < Joint.COUNT; k++) {
                keypoints[k * 3] = letterbox.toSourceX(output[5 + k * 3][i]);
                keypoints[k * 3 + 1] = letterbox.toSourceY(output[6 + k * 3][i]);
                keypoints[k * 3 + 2] = output[7 + k * 3][i];
            }
            detections.add(new Detection(
                    letterbox.toSourceX(cx - halfWidth), letterbox.toSourceY(cy - halfHeight),
                    letterbox.toSourceX(cx + halfWidth), letterbox.toSourceY(cy + halfHeight),
                    score, keypoints));
        }
        return detections;
    }

    /**
     * NMS(Non-Maximum Suppression)로 같은 사람을 가리키는 중복 검출을 제거한다.
     *
     * <p>일처리 순서: ① 점수 내림차순으로 정렬한다 ② 가장 점수가 높은 검출을 채택한다
     * ③ 이미 채택한 검출과 IoU가 {@link #IOU_THRESHOLD}를 넘는 검출은 버린다
     * ④ 남은 검출이 없을 때까지 반복한다.</p>
     *
     * @param detections 디코딩된 검출결과
     * @return 점수 내림차순으로 정렬된, 서로 다른 사람의 검출결과
     */
    List<Detection> nonMaxSuppression(List<Detection> detections) {
        List<Detection> sorted = new ArrayList<>(detections);
        sorted.sort(Comparator.comparingDouble(Detection::getScore).reversed());
        List<Detection> kept = new ArrayList<>();
        for (Detection candidate : sorted) {
            boolean duplicate = false;
            for (Detection chosen : kept) {
                if (candidate.iou(chosen) > IOU_THRESHOLD) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                kept.add(candidate);
            }
        }
        return kept;
    }

    /**
     * 검출결과 목록을 관절 추정 정보로 바꾼다.
     *
     * @param people NMS를 거친 검출결과(점수 내림차순)
     * @return 사람 수와 대표 인물의 관절 정보
     */
    PoseEstimation toPoseEstimation(List<Detection> people) {
        if (people.isEmpty()) {
            return PoseEstimation.empty();
        }
        double[] raw = people.get(0).getKeypoints();
        double[] keypoints = new double[Joint.COUNT * 2];
        double[] confidence = new double[Joint.COUNT];
        for (int k = 0; k < Joint.COUNT; k++) {
            keypoints[k * 2] = raw[k * 3];
            keypoints[k * 2 + 1] = raw[k * 3 + 1];
            confidence[k] = raw[k * 3 + 2];
        }
        return new PoseEstimation(people.size(), keypoints, confidence);
    }

    private void ensureSession() {
        if (session != null) {
            return;
        }
        try (InputStream in = YoloPoseEstimator.class.getResourceAsStream(MODEL_RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("YOLO Pose 모델 파일을 찾을 수 없습니다: " + MODEL_RESOURCE);
            }
            byte[] model = in.readAllBytes();
            environment = OrtEnvironment.getEnvironment();
            try (OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
                session = environment.createSession(model, options);
            }
            inputName = session.getInputNames().iterator().next();
        } catch (IOException | OrtException e) {
            throw new IllegalStateException("YOLO Pose 모델을 불러오지 못했습니다.", e);
        }
    }

    /**
     * 추론 세션을 닫아 네이티브 자원을 해제한다.
     */
    @Override
    public synchronized void close() {
        if (session != null) {
            try {
                session.close();
            } catch (OrtException e) {
                // 종료 중 오류는 무시한다(자원은 프로세스 종료 시 회수된다).
            }
            session = null;
        }
    }
}
