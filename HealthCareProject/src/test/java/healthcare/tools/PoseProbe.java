package healthcare.tools;

import healthcare.ai.AIAnalysisServer;
import healthcare.ai.Detection;
import healthcare.ai.YoloPoseEstimator;
import healthcare.contract.ExerciseType;
import healthcare.contract.Joint;
import healthcare.contract.PoseEstimation;
import healthcare.contract.PostureResult;
import healthcare.contract.RuleFinding;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import java.util.Locale;

/**
 * 개발 보조 도구: 사진에 YOLO Pose를 실행해 사람 수·관절·판정 결과를 콘솔에 출력한다.
 *
 * <p>샘플 그림이 의도한 판정을 받는지 확인하거나, 관절 좌표를 다른 구현과 비교할 때 쓴다.</p>
 *
 * <pre>사용법: PoseProbe [--keypoints] 사진파일...</pre>
 */
public final class PoseProbe {

    private PoseProbe() {
    }

    /**
     * 도구를 실행한다.
     *
     * @param args {@code --keypoints}(관절 좌표도 출력)와 사진 파일 경로들
     * @throws Exception 사진을 읽을 수 없는 경우
     */
    public static void main(String[] args) throws Exception {
        boolean printKeypoints = false;
        try (YoloPoseEstimator estimator = new YoloPoseEstimator()) {
            AIAnalysisServer server = new AIAnalysisServer(estimator, credential -> true);
            for (String arg : args) {
                if ("--keypoints".equals(arg)) {
                    printKeypoints = true;
                    continue;
                }
                File file = new File(arg);
                BufferedImage image = ImageIO.read(file);
                if (image == null) {
                    System.out.println(file.getName() + " : 읽을 수 없음");
                    continue;
                }
                List<Detection> people = estimator.detect(image);
                PoseEstimation pose = estimator.estimate(image);
                StringBuilder line = new StringBuilder(file.getName())
                        .append(" persons=").append(pose.getPersonCount());
                for (Detection person : people) {
                    line.append(String.format(Locale.ROOT, " [%.2f %.0f,%.0f,%.0f,%.0f]", person.getScore(),
                            person.getX1(), person.getY1(), person.getX2(), person.getY2()));
                }
                for (ExerciseType type : ExerciseType.values()) {
                    PostureResult result = server.compareExerciseRules(pose, type);
                    line.append(" | ").append(type.name()).append(' ').append(result.getStatus())
                            .append(' ').append(result.getScore());
                    for (RuleFinding finding : result.getFindings()) {
                        line.append(String.format(Locale.ROOT, " %s=%.1f%s", finding.getItem().replace(" ", ""),
                                finding.getMeasured(), finding.isSatisfied() ? "" : "(X)"));
                    }
                }
                System.out.println(line);
                if (printKeypoints) {
                    StringBuilder keypoints = new StringBuilder("  KP");
                    for (Joint joint : Joint.values()) {
                        keypoints.append(String.format(Locale.ROOT, " %.1f,%.1f,%.2f",
                                pose.x(joint), pose.y(joint), pose.confidenceOf(joint)));
                    }
                    System.out.println(keypoints);
                }
            }
        }
    }
}
