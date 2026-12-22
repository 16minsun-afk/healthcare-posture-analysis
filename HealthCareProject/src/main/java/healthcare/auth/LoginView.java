package healthcare.auth;

import healthcare.contract.LoginOutcome;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.WindowConstants;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.Objects;

/**
 * 로그인화면: 아이디와 비밀번호를 입력받아 로그인을 요청하는 화면(UC-02).
 *
 * <p>입력 검증과 인증은 {@link AuthController}가 맡고, 이 화면은 입력 전달과 결과 표시만 한다.</p>
 */
public final class LoginView extends JFrame {

    private static final long serialVersionUID = 1L;

    private final transient AuthController controller;
    private final transient Runnable onLoginSuccess;
    private final JTextField txtLoginId = new JTextField(18);
    private final JPasswordField txtLoginPassword = new JPasswordField(18);
    private final JLabel lblLoginMessage = ViewStyle.messageLabel(" ", "lblLoginMessage", ViewStyle.ERROR);

    /**
     * 로그인 화면을 만든다.
     *
     * @param controller     인증제어
     * @param onLoginSuccess 로그인에 성공했을 때 메인 화면을 여는 동작
     */
    public LoginView(AuthController controller, Runnable onLoginSuccess) {
        super("헬스 케어 - 로그인");
        this.controller = Objects.requireNonNull(controller, "controller");
        this.onLoginSuccess = Objects.requireNonNull(onLoginSuccess, "onLoginSuccess");
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setContentPane(buildContent());
        setResizable(false);
        pack();
        setLocationRelativeTo(null);
    }

    private JPanel buildContent() {
        JPanel root = new JPanel();
        root.setBackground(ViewStyle.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(28, 36, 28, 36));
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));

        JLabel title = ViewStyle.label("헬스 케어", null, ViewStyle.FONT_TITLE, ViewStyle.PRIMARY);
        JLabel subtitle = ViewStyle.label("AI 운동 자세 분석 · YOLO Pose", null, ViewStyle.FONT_BODY,
                ViewStyle.TEXT_MUTED);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        subtitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        JPanel card = new JPanel();
        card.setBackground(ViewStyle.SURFACE);
        card.setBorder(ViewStyle.cardBorder(22));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setAlignmentX(Component.CENTER_ALIGNMENT);
        ViewStyle.styleField(txtLoginId, "txtLoginId");
        ViewStyle.styleField(txtLoginPassword, "txtLoginPassword");
        card.add(left(ViewStyle.label("아이디", null, ViewStyle.FONT_BOLD, ViewStyle.TEXT)));
        card.add(Box.createVerticalStrut(6));
        card.add(left(txtLoginId));
        card.add(Box.createVerticalStrut(14));
        card.add(left(ViewStyle.label("비밀번호", null, ViewStyle.FONT_BOLD, ViewStyle.TEXT)));
        card.add(Box.createVerticalStrut(6));
        card.add(left(txtLoginPassword));
        card.add(Box.createVerticalStrut(12));
        card.add(left(lblLoginMessage));
        card.add(Box.createVerticalStrut(12));

        JButton btnLogin = ViewStyle.primaryButton("로그인", "btnLogin");
        JButton btnOpenRegistration = ViewStyle.secondaryButton("회원가입", "btnOpenRegistration");
        JPanel buttons = new JPanel(new GridLayout(1, 2, 10, 0));
        buttons.setOpaque(false);
        buttons.add(btnLogin);
        buttons.add(btnOpenRegistration);
        card.add(left(buttons));

        btnLogin.addActionListener(e -> submitLogin(txtLoginId.getText(), new String(txtLoginPassword.getPassword())));
        txtLoginPassword.addActionListener(e -> btnLogin.doClick());
        txtLoginId.addActionListener(e -> txtLoginPassword.requestFocusInWindow());
        btnOpenRegistration.addActionListener(e -> openRegistration());

        root.add(title);
        root.add(Box.createVerticalStrut(4));
        root.add(subtitle);
        root.add(Box.createVerticalStrut(20));
        root.add(card);
        root.setPreferredSize(new Dimension(440, root.getPreferredSize().height));
        return root;
    }

    private static <T extends javax.swing.JComponent> T left(T component) {
        component.setAlignmentX(Component.LEFT_ALIGNMENT);
        component.setMaximumSize(new Dimension(Integer.MAX_VALUE, component.getPreferredSize().height));
        return component;
    }

    /**
     * 입력한 아이디와 비밀번호로 로그인을 요청한다.
     *
     * @param id       아이디
     * @param password 비밀번호
     */
    public void submitLogin(String id, String password) {
        showLoginOutcome(controller.login(id, password));
    }

    /**
     * 로그인 처리 결과를 보여 준다. 성공하면 메인 화면으로 이동하고, 실패하면 사유를 표시한다.
     *
     * @param outcome 로그인 처리 결과
     */
    public void showLoginOutcome(LoginOutcome outcome) {
        txtLoginPassword.setText("");
        if (outcome.isSuccess()) {
            lblLoginMessage.setText(" ");
            openMain();
        } else {
            lblLoginMessage.setForeground(ViewStyle.ERROR);
            lblLoginMessage.setText(outcome.getMessage());
            txtLoginPassword.requestFocusInWindow();
        }
    }

    /**
     * 회원가입 화면을 연다.
     */
    public void openRegistration() {
        lblLoginMessage.setText(" ");
        RegistrationView registration = new RegistrationView(this, controller);
        registration.setVisible(true);
        String registeredId = registration.getRegisteredId();
        if (registeredId != null) {
            txtLoginId.setText(registeredId);
            lblLoginMessage.setForeground(ViewStyle.SUCCESS);
            lblLoginMessage.setText("회원가입이 완료되었습니다. 로그인해 주세요.");
            txtLoginPassword.requestFocusInWindow();
        }
    }

    /**
     * 로그인 화면을 닫고 메인 화면을 연다.
     */
    public void openMain() {
        setVisible(false);
        dispose();
        onLoginSuccess.run();
    }

    /**
     * 화면에 안내 문구를 표시한다(세션 만료로 돌아왔을 때 등).
     *
     * @param message 안내 문구
     */
    public void showNotice(String message) {
        lblLoginMessage.setForeground(ViewStyle.ERROR);
        lblLoginMessage.setText(message);
    }
}
