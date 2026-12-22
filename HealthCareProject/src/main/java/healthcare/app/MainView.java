package healthcare.app;

import healthcare.auth.ViewStyle;
import healthcare.photo.PhotoRegistrationView;
import healthcare.posture.PostureView;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.util.Objects;

/**
 * 메인 화면: 로그인 후 사용하는 화면. 사진 등록 화면과 자세 판정 화면을 나란히 보여 준다.
 */
public final class MainView extends JFrame {

    private static final long serialVersionUID = 1L;

    private final transient AppContext context;
    private final transient Runnable onLogout;
    private final PhotoRegistrationView photoView;
    private final PostureView postureView;

    /**
     * 메인 화면을 만든다.
     *
     * @param context  앱 구성
     * @param onLogout 로그아웃하거나 세션이 끝났을 때 로그인 화면으로 돌아가는 동작(안내 문구 전달)
     */
    public MainView(AppContext context, java.util.function.Consumer<String> onLogout) {
        super("헬스 케어 - AI 운동 자세 분석");
        this.context = Objects.requireNonNull(context, "context");
        Objects.requireNonNull(onLogout, "onLogout");
        this.onLogout = () -> onLogout.accept(null);
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);

        photoView = new PhotoRegistrationView(context.getPhotoController());
        postureView = new PostureView(context.getPostureController(), context.getPhotoSelection(),
                () -> leave(() -> onLogout.accept("세션이 만료되었습니다. 다시 로그인해 주세요.")));
        context.getPhotoController().setListener(photoView);
        context.getPostureController().setListener(postureView);
        context.getPhotoAdapter().setParent(this);
        photoView.setOnPhotoChanged(postureView::clearResult);

        JLabel title = ViewStyle.label("헬스 케어", null, ViewStyle.FONT_TITLE, ViewStyle.PRIMARY);
        JLabel subtitle = ViewStyle.label("AI 운동 자세 분석", null, ViewStyle.FONT_BODY, ViewStyle.TEXT_MUTED);
        JLabel lblUserInfo = ViewStyle.label(context.getSession().getUserId() + " 님", "lblUserInfo",
                ViewStyle.FONT_BOLD, ViewStyle.TEXT);
        JButton btnLogout = ViewStyle.secondaryButton("로그아웃", "btnLogout");
        btnLogout.addActionListener(e -> leave(this.onLogout));

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.X_AXIS));
        header.add(title);
        header.add(Box.createHorizontalStrut(12));
        header.add(subtitle);
        header.add(Box.createHorizontalGlue());
        header.add(lblUserInfo);
        header.add(Box.createHorizontalStrut(12));
        header.add(btnLogout);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.X_AXIS));
        body.add(photoView);
        body.add(Box.createHorizontalStrut(16));
        body.add(postureView);

        JPanel root = new JPanel(new BorderLayout(0, 16));
        root.setBackground(ViewStyle.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(18, 22, 22, 22));
        root.add(header, BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);
        setContentPane(root);
        pack();
        setLocationRelativeTo(null);

        photoView.openRegistration();
        postureView.openAssessment();
    }

    /**
     * 사진 등록 화면을 돌려준다.
     *
     * @return 사진 등록 화면
     */
    public PhotoRegistrationView getPhotoView() {
        return photoView;
    }

    /**
     * 자세 판정 화면을 돌려준다.
     *
     * @return 자세 판정 화면
     */
    public PostureView getPostureView() {
        return postureView;
    }

    private void leave(Runnable next) {
        context.getAuthController().clearSession();
        context.getPhotoSelection().clear();
        context.getPostureController().clearResult();
        context.getPhotoController().setListener(null);
        context.getPostureController().setListener(null);
        setVisible(false);
        dispose();
        next.run();
    }
}
