package healthcare.posture;

import healthcare.auth.ViewStyle;
import healthcare.contract.AssessmentStatus;
import healthcare.contract.ExercisePhoto;
import healthcare.contract.ExerciseType;
import healthcare.contract.PostureResult;
import healthcare.contract.RuleFinding;
import healthcare.photo.PhotoSelection;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Locale;
import java.util.Objects;

/**
 * 자세판정화면: 운동 종류를 골라 자세 분석을 요청하고 판정 결과를 보여 주는 화면(UC-04).
 *
 * <p>판정 상태·점수·항목별 측정값·교정 피드백과 함께, 사진 위에 YOLO Pose가 추정한 골격을 겹쳐 보여 준다.
 * 분석은 시간이 걸리므로 화면이 멈추지 않도록 백그라운드에서 실행한다.</p>
 */
public final class PostureView extends JPanel implements PostureController.Listener {

    private static final long serialVersionUID = 1L;

    /** 골격 그림 영역의 너비(px). */
    public static final int SKELETON_WIDTH = 400;
    /** 골격 그림 영역의 높이(px). */
    public static final int SKELETON_HEIGHT = 300;

    private static final String[] COLUMNS = {"판정 항목", "측정값", "허용 범위", "판정"};
    private static final String SKELETON_PLACEHOLDER = "분석 결과가 여기에 표시됩니다";

    private final transient PostureController controller;
    private final transient PhotoSelection selection;
    private final transient Runnable onLoginRequired;
    private final transient SkeletonRenderer renderer = new SkeletonRenderer();
    private final JComboBox<Object> cmbExerciseType = new JComboBox<>();
    private final JButton btnAssess = ViewStyle.primaryButton("자세 분석", "btnAssess");
    private final JLabel lblStatus = ViewStyle.label("분석 전", "lblStatus", ViewStyle.FONT_STATUS, ViewStyle.NEUTRAL);
    private final JLabel lblScore = ViewStyle.label("점수 -", "lblScore", ViewStyle.FONT_SECTION, ViewStyle.TEXT);
    private final JLabel lblSkeleton = new JLabel(SKELETON_PLACEHOLDER, SwingConstants.CENTER);
    private final DefaultTableModel findingsModel = new DefaultTableModel(COLUMNS, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tblFindings = new JTable(findingsModel);
    private final JTextArea txtFeedback = new JTextArea(3, 20);

    /**
     * 자세 판정 화면을 만든다.
     *
     * @param controller      자세판정제어
     * @param selection       사진 선택 상태(골격을 겹쳐 그릴 사진을 읽는 데 쓴다)
     * @param onLoginRequired 로그인이 필요할 때 로그인 화면으로 돌아가는 동작
     */
    public PostureView(PostureController controller, PhotoSelection selection, Runnable onLoginRequired) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.selection = Objects.requireNonNull(selection, "selection");
        this.onLoginRequired = Objects.requireNonNull(onLoginRequired, "onLoginRequired");
        setBackground(ViewStyle.SURFACE);
        setBorder(ViewStyle.cardBorder(18));
        setLayout(new BorderLayout(0, 12));
        add(buildHeader(), BorderLayout.NORTH);
        add(buildResult(), BorderLayout.CENTER);
    }

    private JPanel buildHeader() {
        DefaultComboBoxModel<Object> model = new DefaultComboBoxModel<>();
        model.addElement("운동 종류 선택");
        for (ExerciseType type : ExerciseType.values()) {
            model.addElement(type);
        }
        cmbExerciseType.setModel(model);
        cmbExerciseType.setName("cmbExerciseType");
        cmbExerciseType.setFont(ViewStyle.FONT_BODY);
        cmbExerciseType.setPreferredSize(new Dimension(170, 38));
        btnAssess.addActionListener(e -> requestAssessment(getSelectedExerciseType()));

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        controls.setOpaque(false);
        controls.add(cmbExerciseType);
        controls.add(Box.createHorizontalStrut(8));
        controls.add(btnAssess);

        JPanel header = new JPanel(new BorderLayout(0, 10));
        header.setOpaque(false);
        header.add(ViewStyle.label("② 운동 자세 분석", null, ViewStyle.FONT_SECTION, ViewStyle.TEXT), BorderLayout.NORTH);
        header.add(controls, BorderLayout.CENTER);
        return header;
    }

    private JPanel buildResult() {
        lblSkeleton.setName("lblSkeleton");
        lblSkeleton.setFont(ViewStyle.FONT_BODY);
        lblSkeleton.setForeground(ViewStyle.TEXT_MUTED);
        lblSkeleton.setOpaque(true);
        lblSkeleton.setBackground(ViewStyle.BACKGROUND);
        lblSkeleton.setBorder(BorderFactory.createLineBorder(ViewStyle.BORDER));
        lblSkeleton.setPreferredSize(new Dimension(SKELETON_WIDTH, SKELETON_HEIGHT));
        lblSkeleton.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel summary = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        summary.setOpaque(false);
        summary.add(lblStatus);
        summary.add(Box.createHorizontalStrut(18));
        summary.add(lblScore);
        summary.setAlignmentX(Component.LEFT_ALIGNMENT);

        tblFindings.setName("tblFindings");
        tblFindings.setFont(ViewStyle.FONT_BODY);
        tblFindings.setRowHeight(28);
        tblFindings.getTableHeader().setFont(ViewStyle.FONT_BOLD);
        tblFindings.getTableHeader().setReorderingAllowed(false);
        tblFindings.setFillsViewportHeight(true);
        tblFindings.setGridColor(ViewStyle.BORDER);
        JScrollPane tableScroll = new JScrollPane(tblFindings);
        tableScroll.setPreferredSize(new Dimension(SKELETON_WIDTH, 122));
        tableScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        tableScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        tableScroll.setBorder(BorderFactory.createLineBorder(ViewStyle.BORDER));
        tableScroll.setAlignmentX(Component.LEFT_ALIGNMENT);

        txtFeedback.setName("txtFeedback");
        txtFeedback.setFont(ViewStyle.FONT_BODY);
        txtFeedback.setForeground(ViewStyle.TEXT);
        txtFeedback.setEditable(false);
        txtFeedback.setLineWrap(true);
        txtFeedback.setWrapStyleWord(true);
        txtFeedback.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        txtFeedback.setText("사진을 등록하고 운동 종류를 선택한 뒤 [자세 분석]을 누르세요.");
        JScrollPane feedbackScroll = new JScrollPane(txtFeedback);
        feedbackScroll.setPreferredSize(new Dimension(SKELETON_WIDTH, 96));
        feedbackScroll.setBorder(BorderFactory.createLineBorder(ViewStyle.BORDER));
        feedbackScroll.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel feedbackTitle = ViewStyle.label("교정 피드백", null, ViewStyle.FONT_BOLD, ViewStyle.TEXT);
        feedbackTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel result = new JPanel();
        result.setOpaque(false);
        result.setLayout(new BoxLayout(result, BoxLayout.Y_AXIS));
        result.add(lblSkeleton);
        result.add(Box.createVerticalStrut(10));
        result.add(summary);
        result.add(Box.createVerticalStrut(8));
        result.add(tableScroll);
        result.add(Box.createVerticalStrut(10));
        result.add(feedbackTitle);
        result.add(Box.createVerticalStrut(4));
        result.add(feedbackScroll);
        return result;
    }

    /**
     * 콤보 상자에서 고른 운동 종류를 돌려준다.
     *
     * @return 운동 종류, 고르지 않았으면 null
     */
    public ExerciseType getSelectedExerciseType() {
        Object selected = cmbExerciseType.getSelectedItem();
        return selected instanceof ExerciseType ? (ExerciseType) selected : null;
    }

    /**
     * 자세 판정 화면을 연다(로그인 상태를 확인한다).
     */
    public void openAssessment() {
        controller.openAssessment();
    }

    /**
     * 선택한 운동 종류로 자세 분석을 요청한다. 분석은 백그라운드에서 실행된다.
     *
     * @param exerciseType 운동 종류(고르지 않았으면 null)
     */
    public void requestAssessment(ExerciseType exerciseType) {
        btnAssess.setEnabled(false);
        setStatus("분석 중…", ViewStyle.PRIMARY);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                controller.assess(exerciseType);
                return null;
            }

            @Override
            protected void done() {
                btnAssess.setEnabled(true);
            }
        }.execute();
    }

    /**
     * 판정 결과(기준 적합 / 교정 필요 / 판정 불가)를 보여 준다.
     *
     * @param result 판정 결과
     */
    @Override
    public void showResult(PostureResult result) {
        runOnEventThread(() -> {
            setStatus(result.getStatus().getLabel(), colorOf(result.getStatus()));
            lblScore.setText(result.isAssessable() ? "점수 " + result.getScore() + "점" : "점수 -");
            findingsModel.setRowCount(0);
            for (RuleFinding finding : result.getFindings()) {
                findingsModel.addRow(new Object[] {
                    finding.getItem(),
                    String.format(Locale.ROOT, "%.1f°", finding.getMeasured()),
                    String.format(Locale.ROOT, "%.0f°~%.0f°", finding.getMin(), finding.getMax()),
                    finding.isSatisfied() ? "적합" : "교정 필요"});
            }
            if (result.isAssessable()) {
                txtFeedback.setText(result.getFeedback());
            } else {
                txtFeedback.setText(result.getFeedback() + "\n" + result.getReason());
            }
            txtFeedback.setCaretPosition(0);
            showSkeleton(result);
        });
    }

    /**
     * 판정을 수행하지 못한 사유를 보여 준다(이전 결과 표는 비운다).
     *
     * @param reason 실패 사유
     */
    @Override
    public void showFailure(String reason) {
        runOnEventThread(() -> {
            setStatus("분석 실패", ViewStyle.ERROR);
            lblScore.setText("점수 -");
            findingsModel.setRowCount(0);
            txtFeedback.setText(reason);
        });
    }

    /**
     * 로그인이 필요함을 알리고 로그인 화면으로 돌아가게 한다.
     */
    @Override
    public void requestLogin() {
        runOnEventThread(() -> {
            clearResult();
            onLoginRequired.run();
        });
    }

    /**
     * 화면의 판정 결과를 지운다(사진을 바꿨을 때).
     */
    public void clearResult() {
        controller.clearResult();
        setStatus("분석 전", ViewStyle.NEUTRAL);
        lblScore.setText("점수 -");
        findingsModel.setRowCount(0);
        txtFeedback.setText("사진을 등록하고 운동 종류를 선택한 뒤 [자세 분석]을 누르세요.");
        lblSkeleton.setIcon(null);
        lblSkeleton.setText(SKELETON_PLACEHOLDER);
    }

    private void setStatus(String text, Color color) {
        lblStatus.setText(text);
        lblStatus.setForeground(color);
    }

    private static Color colorOf(AssessmentStatus status) {
        switch (status) {
            case ACCEPTABLE:
                return ViewStyle.SUCCESS;
            case NEEDS_CORRECTION:
                return ViewStyle.WARNING;
            default:
                return ViewStyle.NEUTRAL;
        }
    }

    private void showSkeleton(PostureResult result) {
        ExercisePhoto photo = selection.current();
        BufferedImage image = null;
        if (photo != null) {
            try {
                image = ImageIO.read(photo.getLocalRef().toFile());
            } catch (IOException e) {
                image = null;
            }
        }
        if (image == null) {
            lblSkeleton.setIcon(null);
            lblSkeleton.setText(SKELETON_PLACEHOLDER);
            return;
        }
        BufferedImage overlay = renderer.render(image, result);
        double scale = Math.min((SKELETON_WIDTH - 2.0) / overlay.getWidth(),
                (SKELETON_HEIGHT - 2.0) / overlay.getHeight());
        int width = Math.max(1, (int) Math.round(overlay.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(overlay.getHeight() * scale));
        lblSkeleton.setText(null);
        lblSkeleton.setIcon(new ImageIcon(overlay.getScaledInstance(width, height, Image.SCALE_SMOOTH)));
    }

    private static void runOnEventThread(Runnable action) {
        if (SwingUtilities.isEventDispatchThread()) {
            action.run();
        } else {
            SwingUtilities.invokeLater(action);
        }
    }
}
