package healthcare.app;

import healthcare.auth.LoginView;
import healthcare.auth.ViewStyle;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * 프로그램 시작점: 구성요소를 조립하고 로그인 화면을 띄운다.
 */
public final class Main {

    private Main() {
    }

    /**
     * 프로그램을 시작한다.
     *
     * @param args 사용하지 않는다
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception e) {
                // 시스템 모양을 쓸 수 없으면 기본 모양으로 실행한다.
            }
            ViewStyle.applyDefaults();
            try {
                AppContext context = new AppContext();
                Runtime.getRuntime().addShutdownHook(new Thread(context::close));
                showLogin(context, null);
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, "프로그램을 시작할 수 없습니다.\n" + e.getMessage(),
                        "헬스 케어", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    /**
     * 로그인 화면을 띄운다. 로그인에 성공하면 메인 화면으로, 로그아웃하면 다시 로그인 화면으로 이동한다.
     *
     * @param context 앱 구성
     * @param notice  로그인 화면에 보여 줄 안내 문구(없으면 null)
     */
    static void showLogin(AppContext context, String notice) {
        LoginView login = new LoginView(context.getAuthController(),
                () -> new MainView(context, message -> showLogin(context, message)).setVisible(true));
        if (notice != null) {
            login.showNotice(notice);
        }
        login.setVisible(true);
    }
}
