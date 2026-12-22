package healthcare.auth;

import healthcare.contract.RegistrationOutcome;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.WindowConstants;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.GridLayout;
import java.util.Objects;

/**
 * 회원가입화면: 아이디·비밀번호·비밀번호 확인을 입력받아 가입을 요청하는 화면(UC-01).
 *
 * <p>입력 규칙 검증과 계정 생성은 {@link AuthController}가 맡는다. 가입에 성공해도
 * 자동으로 로그인하지 않고 로그인 화면으로 돌아간다.</p>
 */
public final class RegistrationView extends JDialog {

    private static final long serialVersionUID = 1L;

    private final transient AuthController controller;
    private final JTextField txtRegId = new JTextField(18);
    private final JPasswordField txtRegPassword = new JPasswordField(18);
    private final JPasswordField txtRegConfirmation = new JPasswordField(18);
    private final JLabel lblRegMessage = ViewStyle.messageLabel(" ", "lblRegMessage", ViewStyle.ERROR);
    private String registeredId;

    /**
     * 회원가입 화면을 만든다.
     *
     * @param owner      이 화면을 연 로그인 화면(없으면 null)
     * @param controller 인증제어
     */
    public RegistrationView(Frame owner, AuthController controller) {
        super(owner, "헬스 케어 - 회원가입", true);
        this.controller = Objects.requireNonNull(controller, "controller");
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setContentPane(buildContent());
        setResizable(false);
        pack();
        setLocationRelativeTo(owner);
    }

    private JPanel buildContent() {
        JPanel root = new JPanel();
        root.setBackground(ViewStyle.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(24, 36, 28, 36));
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));

        JLabel title = ViewStyle.label("회원가입", null, ViewStyle.FONT_TITLE, ViewStyle.TEXT);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        JPanel card = new JPanel();
        card.setBackground(ViewStyle.SURFACE);
        card.setBorder(ViewStyle.cardBorder(22));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setAlignmentX(Component.CENTER_ALIGNMENT);
        ViewStyle.styleField(txtRegId, "txtRegId");
        ViewStyle.styleField(txtRegPassword, "txtRegPassword");
        ViewStyle.styleField(txtRegConfirmation, "txtRegConfirmation");

        card.add(left(ViewStyle.label("아이디", null, ViewStyle.FONT_BOLD, ViewStyle.TEXT)));
        card.add(Box.createVerticalStrut(6));
        card.add(left(txtRegId));
        card.add(Box.createVerticalStrut(4));
        card.add(left(ViewStyle.label("영문자로 시작하는 4~15자의 영문자·숫자", null, ViewStyle.FONT_BODY,
                ViewStyle.TEXT_MUTED)));
        card.add(Box.createVerticalStrut(14));
        card.add(left(ViewStyle.label("비밀번호", null, ViewStyle.FONT_BOLD, ViewStyle.TEXT)));
        card.add(Box.createVerticalStrut(6));
        card.add(left(txtRegPassword));
        card.add(Box.createVerticalStrut(4));
        card.add(left(ViewStyle.label("8~20자, 영문자와 숫자를 각각 1자 이상 포함", null, ViewStyle.FONT_BODY,
                ViewStyle.TEXT_MUTED)));
        card.add(Box.createVerticalStrut(14));
        card.add(left(ViewStyle.label("비밀번호 확인", null, ViewStyle.FONT_BOLD, ViewStyle.TEXT)));
        card.add(Box.createVerticalStrut(6));
        card.add(left(txtRegConfirmation));
        card.add(Box.createVerticalStrut(12));
        card.add(left(lblRegMessage));
        card.add(Box.createVerticalStrut(12));

        JButton btnRegister = ViewStyle.primaryButton("가입하기", "btnRegister");
        JButton btnOpenLogin = ViewStyle.secondaryButton("로그인 화면으로", "btnOpenLogin");
        JPanel buttons = new JPanel(new GridLayout(1, 2, 10, 0));
        buttons.setOpaque(false);
        buttons.add(btnRegister);
        buttons.add(btnOpenLogin);
        card.add(left(buttons));

        btnRegister.addActionListener(e -> submitRegistration(txtRegId.getText(),
                new String(txtRegPassword.getPassword()), new String(txtRegConfirmation.getPassword())));
        txtRegConfirmation.addActionListener(e -> btnRegister.doClick());
        btnOpenLogin.addActionListener(e -> openLogin());

        root.add(title);
        root.add(Box.createVerticalStrut(18));
        root.add(card);
        root.setPreferredSize(new Dimension(480, root.getPreferredSize().height));
        return root;
    }

    private static <T extends javax.swing.JComponent> T left(T component) {
        component.setAlignmentX(Component.LEFT_ALIGNMENT);
        component.setMaximumSize(new Dimension(Integer.MAX_VALUE, component.getPreferredSize().height));
        return component;
    }

    /**
     * 입력한 값으로 회원가입을 요청한다.
     *
     * @param id           아이디
     * @param password     비밀번호
     * @param confirmation 비밀번호 확인
     */
    public void submitRegistration(String id, String password, String confirmation) {
        RegistrationOutcome outcome = controller.register(id, password, confirmation);
        if (!outcome.isSuccess() && !controller.getLastValidationMessage().isEmpty()) {
            showValidationError(controller.getLastValidationMessage());
            return;
        }
        if (outcome.isSuccess()) {
            registeredId = id == null ? null : id.trim();
        }
        showRegistrationOutcome(outcome);
    }

    /**
     * 입력 규칙에 맞지 않는 사유를 보여 준다(회원 서비스에는 요청하지 않은 상태).
     *
     * @param message 검증 실패 사유
     */
    public void showValidationError(String message) {
        lblRegMessage.setForeground(ViewStyle.ERROR);
        lblRegMessage.setText(message);
    }

    /**
     * 회원 서비스의 가입 처리 결과를 보여 준다.
     *
     * @param outcome 가입 처리 결과
     */
    public void showRegistrationOutcome(RegistrationOutcome outcome) {
        lblRegMessage.setForeground(outcome.isSuccess() ? ViewStyle.SUCCESS : ViewStyle.ERROR);
        lblRegMessage.setText(outcome.getMessage());
        if (outcome.isSuccess()) {
            txtRegPassword.setText("");
            txtRegConfirmation.setText("");
        }
    }

    /**
     * 회원가입 화면을 닫고 로그인 화면으로 돌아간다.
     */
    public void openLogin() {
        setVisible(false);
        dispose();
    }

    /**
     * 이 화면에서 가입에 성공한 아이디를 돌려준다.
     *
     * @return 가입한 아이디, 가입하지 않았으면 null
     */
    public String getRegisteredId() {
        return registeredId;
    }
}
