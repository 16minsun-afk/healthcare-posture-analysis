package healthcare.photo;

import healthcare.auth.ViewStyle;
import healthcare.contract.ExercisePhoto;
import healthcare.contract.PhotoSource;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Objects;

/**
 * 사진등록화면: 분석할 운동 사진을 고르고 미리보기로 확인해 등록하는 화면(UC-03, UC-05, UC-06).
 *
 * <p>사진 취득과 검증은 {@link PhotoController}가 맡고, 이 화면은 선택 전달과 미리보기·결과 표시만 한다.</p>
 */
public final class PhotoRegistrationView extends JPanel implements PhotoController.Listener {

    private static final long serialVersionUID = 1L;

    /** 미리보기 영역의 너비(px). */
    public static final int PREVIEW_WIDTH = 440;
    /** 미리보기 영역의 높이(px). */
    public static final int PREVIEW_HEIGHT = 330;

    private static final String PLACEHOLDER = "등록된 사진이 없습니다";

    private final transient PhotoController controller;
    private final JLabel lblPhotoPreview = new JLabel(PLACEHOLDER, SwingConstants.CENTER);
    private final JLabel lblPhotoMessage = ViewStyle.messageLabel("측면에서 전신이 보이도록 찍은 사진을 선택해 주세요.",
            "lblPhotoMessage", ViewStyle.TEXT_MUTED);
    private final JButton btnConfirmPhoto = ViewStyle.primaryButton("이 사진 사용", "btnConfirmPhoto");
    private final JButton btnRetakePhoto = ViewStyle.secondaryButton("다시 선택", "btnRetakePhoto");
    private final JButton btnCancelPhoto = ViewStyle.secondaryButton("취소", "btnCancelPhoto");
    private final JPanel confirmBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    private transient Runnable onPhotoChanged = () -> { };
    private transient ExercisePhoto shownCandidate;

    /**
     * 사진 등록 화면을 만든다.
     *
     * @param controller 사진등록제어
     */
    public PhotoRegistrationView(PhotoController controller) {
        this.controller = Objects.requireNonNull(controller, "controller");
        setBackground(ViewStyle.SURFACE);
        setBorder(ViewStyle.cardBorder(18));
        setLayout(new BorderLayout(0, 12));

        JButton btnSelectGallery = ViewStyle.primaryButton("갤러리에서 선택", "btnSelectGallery");
        JButton btnCapturePhoto = ViewStyle.secondaryButton("사진 촬영", "btnCapturePhoto");
        btnSelectGallery.addActionListener(e -> selectMethod(PhotoSource.GALLERY));
        btnCapturePhoto.addActionListener(e -> selectMethod(PhotoSource.CAMERA));
        JPanel methods = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        methods.setOpaque(false);
        methods.add(btnSelectGallery);
        methods.add(javax.swing.Box.createHorizontalStrut(8));
        methods.add(btnCapturePhoto);

        JPanel header = new JPanel(new BorderLayout(0, 10));
        header.setOpaque(false);
        header.add(ViewStyle.label("① 운동 사진 등록", null, ViewStyle.FONT_SECTION, ViewStyle.TEXT), BorderLayout.NORTH);
        header.add(methods, BorderLayout.CENTER);

        lblPhotoPreview.setName("lblPhotoPreview");
        lblPhotoPreview.setFont(ViewStyle.FONT_BODY);
        lblPhotoPreview.setForeground(ViewStyle.TEXT_MUTED);
        lblPhotoPreview.setOpaque(true);
        lblPhotoPreview.setBackground(ViewStyle.BACKGROUND);
        lblPhotoPreview.setBorder(BorderFactory.createLineBorder(ViewStyle.BORDER));
        lblPhotoPreview.setPreferredSize(new Dimension(PREVIEW_WIDTH, PREVIEW_HEIGHT));

        btnConfirmPhoto.addActionListener(e -> confirmCandidate(shownCandidate, PhotoDecision.CONFIRM));
        btnRetakePhoto.addActionListener(e -> confirmCandidate(shownCandidate, PhotoDecision.RETAKE));
        btnCancelPhoto.addActionListener(e -> confirmCandidate(shownCandidate, PhotoDecision.CANCEL));
        confirmBar.setOpaque(false);
        confirmBar.add(btnConfirmPhoto);
        confirmBar.add(javax.swing.Box.createHorizontalStrut(8));
        confirmBar.add(btnRetakePhoto);
        confirmBar.add(javax.swing.Box.createHorizontalStrut(8));
        confirmBar.add(btnCancelPhoto);
        confirmBar.setVisible(false);

        JPanel footer = new JPanel(new BorderLayout(0, 10));
        footer.setOpaque(false);
        footer.add(lblPhotoMessage, BorderLayout.NORTH);
        footer.add(confirmBar, BorderLayout.CENTER);
        footer.setPreferredSize(new Dimension(PREVIEW_WIDTH, 96));

        add(header, BorderLayout.NORTH);
        add(lblPhotoPreview, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);
    }

    /**
     * 사진이 새로 등록되었을 때 실행할 동작을 지정한다(이전 판정 결과를 지우는 데 쓴다).
     *
     * @param onPhotoChanged 실행할 동작
     */
    public void setOnPhotoChanged(Runnable onPhotoChanged) {
        this.onPhotoChanged = Objects.requireNonNull(onPhotoChanged, "onPhotoChanged");
    }

    /**
     * 사진 등록 화면을 연다(등록된 사진이 있으면 미리보기를 보여 준다).
     */
    public void openRegistration() {
        controller.openRegistration();
    }

    /**
     * 사용자가 고른 등록 방법으로 사진 등록을 시작한다.
     *
     * @param source 사진 촬영 또는 갤러리 선택
     */
    public void selectMethod(PhotoSource source) {
        controller.registerPhoto(source);
    }

    /**
     * 미리보기의 후보 사진에 대한 사용자의 결정을 전달한다.
     *
     * @param candidate 후보 사진
     * @param decision  사용 / 다시 선택 / 취소
     */
    public void confirmCandidate(ExercisePhoto candidate, PhotoDecision decision) {
        confirmBar.setVisible(false);
        controller.confirmCandidate(candidate, decision);
    }

    /**
     * 사진의 미리보기를 보여 준다. 확정 전의 후보이면 사용 여부를 묻는 버튼을 함께 보여 준다.
     *
     * @param photo 후보 사진 또는 현재 등록된 사진
     */
    @Override
    public void showPreview(ExercisePhoto photo) {
        renderPreview(photo);
        boolean pending = photo != null && photo == controller.getPendingCandidate();
        shownCandidate = pending ? photo : null;
        confirmBar.setVisible(pending);
        if (pending) {
            lblPhotoMessage.setForeground(ViewStyle.TEXT);
            lblPhotoMessage.setText(PhotoController.MSG_CONFIRM_REQUEST);
        }
        revalidate();
        repaint();
    }

    /**
     * 사진 등록 처리 결과를 보여 준다.
     *
     * @param outcome 처리 결과(성공 / 취소 / 실패)
     */
    @Override
    public void showRegistrationOutcome(PhotoAcquisitionResult outcome) {
        confirmBar.setVisible(false);
        shownCandidate = null;
        switch (outcome.getStatus()) {
            case SUCCESS:
                lblPhotoMessage.setForeground(ViewStyle.SUCCESS);
                renderPreview(outcome.getPhoto());
                onPhotoChanged.run();
                break;
            case FAILED:
                lblPhotoMessage.setForeground(ViewStyle.ERROR);
                renderPreview(controller.getCurrentPhoto());
                break;
            default:
                lblPhotoMessage.setForeground(ViewStyle.TEXT_MUTED);
                renderPreview(controller.getCurrentPhoto());
                break;
        }
        lblPhotoMessage.setText(outcome.getMessage().isEmpty() ? " " : outcome.getMessage());
        revalidate();
        repaint();
    }

    private void renderPreview(ExercisePhoto photo) {
        BufferedImage image = null;
        if (photo != null) {
            try {
                image = ImageIO.read(photo.getLocalRef().toFile());
            } catch (IOException e) {
                image = null;
            }
        }
        if (image == null) {
            lblPhotoPreview.setIcon(null);
            lblPhotoPreview.setText(PLACEHOLDER);
            return;
        }
        double scale = Math.min((PREVIEW_WIDTH - 2.0) / image.getWidth(), (PREVIEW_HEIGHT - 2.0) / image.getHeight());
        int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
        lblPhotoPreview.setText(null);
        lblPhotoPreview.setIcon(new ImageIcon(image.getScaledInstance(width, height, Image.SCALE_SMOOTH)));
    }
}
