package healthcare.posture;

import healthcare.ai.ExerciseRules;
import healthcare.contract.Joint;
import healthcare.contract.PoseEstimation;
import healthcare.contract.PostureResult;
import healthcare.contract.RuleFinding;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * 골격 오버레이: 사진 위에 YOLO Pose가 추정한 관절과 뼈대를 그린다.
 *
 * <p>기준에 적합한 부위는 초록, 교정이 필요한 부위는 주황, 신뢰도가 낮아 확인하지 못한 부위는
 * 회색으로 표시한다. 원본 사진은 바꾸지 않고 새 이미지를 만든다.</p>
 */
public final class SkeletonRenderer {

    /** 기준 적합 부위 색. */
    public static final Color COLOR_OK = new Color(0x2E, 0xA0, 0x43);
    /** 교정 필요 부위 색. */
    public static final Color COLOR_WARN = new Color(0xF0, 0x8C, 0x00);
    /** 미확인 부위 색. */
    public static final Color COLOR_UNKNOWN = new Color(0x9A, 0xA0, 0xA6);

    private static final Joint[][] BONES = {
        {Joint.LEFT_SHOULDER, Joint.RIGHT_SHOULDER},
        {Joint.LEFT_SHOULDER, Joint.LEFT_ELBOW}, {Joint.LEFT_ELBOW, Joint.LEFT_WRIST},
        {Joint.RIGHT_SHOULDER, Joint.RIGHT_ELBOW}, {Joint.RIGHT_ELBOW, Joint.RIGHT_WRIST},
        {Joint.LEFT_SHOULDER, Joint.LEFT_HIP}, {Joint.RIGHT_SHOULDER, Joint.RIGHT_HIP},
        {Joint.LEFT_HIP, Joint.RIGHT_HIP},
        {Joint.LEFT_HIP, Joint.LEFT_KNEE}, {Joint.LEFT_KNEE, Joint.LEFT_ANKLE},
        {Joint.RIGHT_HIP, Joint.RIGHT_KNEE}, {Joint.RIGHT_KNEE, Joint.RIGHT_ANKLE},
    };

    private static final Joint[] BODY_JOINTS = {
        Joint.LEFT_SHOULDER, Joint.RIGHT_SHOULDER, Joint.LEFT_ELBOW, Joint.RIGHT_ELBOW,
        Joint.LEFT_WRIST, Joint.RIGHT_WRIST, Joint.LEFT_HIP, Joint.RIGHT_HIP,
        Joint.LEFT_KNEE, Joint.RIGHT_KNEE, Joint.LEFT_ANKLE, Joint.RIGHT_ANKLE,
    };

    /**
     * 사진에 골격을 덧그린 새 이미지를 만든다.
     *
     * @param image  원본 사진
     * @param result 판정 결과(관절 추정 정보 포함)
     * @return 골격이 그려진 새 이미지. 사람이 검출되지 않았으면 사진의 복사본
     */
    public BufferedImage render(BufferedImage image, PostureResult result) {
        Objects.requireNonNull(image, "image");
        Objects.requireNonNull(result, "result");
        BufferedImage output = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = output.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, output.getWidth(), output.getHeight());
            g.drawImage(image, 0, 0, null);
            PoseEstimation pose = result.getPose();
            if (pose.getPersonCount() == 0) {
                return output;
            }
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            Set<Joint> warned = EnumSet.noneOf(Joint.class);
            Set<Joint> checked = EnumSet.noneOf(Joint.class);
            for (RuleFinding finding : result.getFindings()) {
                checked.addAll(finding.getJoints());
                if (!finding.isSatisfied()) {
                    warned.addAll(finding.getJoints());
                }
            }
            float unit = Math.max(2f, Math.max(image.getWidth(), image.getHeight()) / 220f);
            for (Joint[] bone : BONES) {
                drawBone(g, pose, bone[0], bone[1], warned, checked, unit);
            }
            for (Joint joint : BODY_JOINTS) {
                drawJoint(g, pose, joint, warned, checked, unit);
            }
            return output;
        } finally {
            g.dispose();
        }
    }

    private static void drawBone(Graphics2D g, PoseEstimation pose, Joint a, Joint b, Set<Joint> warned,
                                 Set<Joint> checked, float unit) {
        boolean visible = pose.isVisible(a, ExerciseRules.VISIBILITY_THRESHOLD)
                && pose.isVisible(b, ExerciseRules.VISIBILITY_THRESHOLD);
        Color color;
        if (!visible) {
            if (pose.confidenceOf(a) < 0.2 || pose.confidenceOf(b) < 0.2) {
                return;
            }
            color = COLOR_UNKNOWN;
        } else if (warned.contains(a) && warned.contains(b)) {
            color = COLOR_WARN;
        } else if (checked.contains(a) && checked.contains(b)) {
            color = COLOR_OK;
        } else {
            color = COLOR_UNKNOWN;
        }
        Line2D line = new Line2D.Double(pose.x(a), pose.y(a), pose.x(b), pose.y(b));
        g.setStroke(new BasicStroke(unit * 2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(255, 255, 255, 210));
        g.draw(line);
        g.setStroke(new BasicStroke(unit * 1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(color);
        g.draw(line);
    }

    private static void drawJoint(Graphics2D g, PoseEstimation pose, Joint joint, Set<Joint> warned,
                                  Set<Joint> checked, float unit) {
        if (pose.confidenceOf(joint) < 0.2) {
            return;
        }
        Color color;
        if (!pose.isVisible(joint, ExerciseRules.VISIBILITY_THRESHOLD)) {
            color = COLOR_UNKNOWN;
        } else if (warned.contains(joint)) {
            color = COLOR_WARN;
        } else if (checked.contains(joint)) {
            color = COLOR_OK;
        } else {
            color = COLOR_UNKNOWN;
        }
        double radius = unit * 1.8;
        Ellipse2D outer = new Ellipse2D.Double(pose.x(joint) - radius, pose.y(joint) - radius, radius * 2, radius * 2);
        g.setColor(Color.WHITE);
        g.fill(outer);
        double inner = radius * 0.68;
        g.setColor(color);
        g.fill(new Ellipse2D.Double(pose.x(joint) - inner, pose.y(joint) - inner, inner * 2, inner * 2));
    }
}
