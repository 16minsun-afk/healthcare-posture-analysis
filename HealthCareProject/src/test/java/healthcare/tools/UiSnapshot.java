package healthcare.tools;

import healthcare.app.AppContext;
import healthcare.app.MainView;
import healthcare.auth.AuthController;
import healthcare.auth.LoginView;
import healthcare.auth.RegistrationView;
import healthcare.auth.ViewStyle;
import healthcare.contract.ExercisePhoto;
import healthcare.contract.ExerciseType;
import healthcare.contract.PhotoSource;
import healthcare.photo.PhotoAcquisitionResult;
import healthcare.photo.PhotoController;

import javax.imageio.ImageIO;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 개발 보조 도구: 각 화면을 그림 파일로 저장하고, 이름이 붙은 구성요소의 위치를 JSON으로 남긴다.
 *
 * <p>보고서의 화면 설계·실행 결과에 쓰는 그림을 항상 같은 상태로 다시 만들 수 있게 한다.
 * 창을 화면에 띄우지 않고 메모리 DB와 샘플 사진으로 실제 분석을 수행한 결과를 그린다.</p>
 *
 * <pre>사용법: UiSnapshot [출력 폴더(기본 docs/screenshots)] [샘플 폴더(기본 samples)]</pre>
 */
public final class UiSnapshot {

    private static final Pattern NAMED = Pattern.compile("(txt|btn|lbl|cmb|tbl)[A-Z].*");
    private static final String DEMO_ID = "health01";
    private static final String DEMO_PASSWORD = "password1";

    private UiSnapshot() {
    }

    /**
     * 화면 그림과 구성요소 좌표 파일을 만든다.
     *
     * @param args [출력 폴더] [샘플 폴더]
     * @throws Exception 화면을 만들거나 파일을 쓰지 못한 경우
     */
    public static void main(String[] args) throws Exception {
        Path out = Paths.get(args.length > 0 ? args[0] : "docs/screenshots");
        Path samples = Paths.get(args.length > 1 ? args[1] : "samples");
        Files.createDirectories(out);
        SwingUtilities.invokeAndWait(() -> {
            try {
                run(out, samples);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        System.exit(0);
    }

    private static void run(Path out, Path samples) throws Exception {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // 시스템 모양을 쓸 수 없으면 기본 모양으로 그린다.
        }
        ViewStyle.applyDefaults();
        try (AppContext context = new AppContext("jdbc:h2:mem:snapshot;MODE=MySQL;DB_CLOSE_DELAY=-1")) {
            AuthController auth = context.getAuthController();

            LoginView login = new LoginView(auth, () -> { });
            save(login.getContentPane(), out, "login");
            RegistrationView registration = new RegistrationView(login, auth);
            save(registration.getContentPane(), out, "registration");
            registration.dispose();
            login.dispose();

            auth.register(DEMO_ID, DEMO_PASSWORD, DEMO_PASSWORD);
            auth.login(DEMO_ID, DEMO_PASSWORD);
            MainView main = new MainView(context, message -> { });
            save(main.getContentPane(), out, "main_empty");
            assess(main, context, samples.resolve("squat_good.png"), ExerciseType.SQUAT, out, "posture_acceptable");
            assess(main, context, samples.resolve("squat_shallow.png"), ExerciseType.SQUAT, out,
                    "posture_needs_correction");
            assess(main, context, samples.resolve("squat_lean.png"), ExerciseType.SQUAT, out,
                    "posture_needs_correction_lean");
            assess(main, context, samples.resolve("pushup_shallow.png"), ExerciseType.PUSHUP, out,
                    "posture_pushup_needs_correction");
            assess(main, context, samples.resolve("two_people.png"), ExerciseType.SQUAT, out,
                    "posture_unassessable");
            main.dispose();
        }
    }

    private static void assess(MainView main, AppContext context, Path photoPath, ExerciseType type, Path out,
                               String name) throws IOException {
        ExercisePhoto photo = ExercisePhoto.of(photoPath.toAbsolutePath(), PhotoSource.GALLERY);
        context.getPhotoSelection().replace(photo);
        main.getPhotoView().showRegistrationOutcome(
                PhotoAcquisitionResult.success(photo, PhotoController.MSG_REGISTERED));
        ((JComboBox<?>) find(main.getContentPane(), "cmbExerciseType")).setSelectedItem(type);
        context.getPostureController().assess(type);
        save(main.getContentPane(), out, name);
        System.out.println(name + ": " + context.getPostureController().getLastResult().getStatus());
    }

    private static Component find(Container parent, String name) {
        for (Component child : parent.getComponents()) {
            if (name.equals(child.getName())) {
                return child;
            }
            if (child instanceof Container) {
                Component found = find((Container) child, name);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static void save(Container pane, Path out, String name) throws IOException {
        Window window = SwingUtilities.getWindowAncestor(pane);
        if (window != null) {
            window.validate();
        }
        BufferedImage image = new BufferedImage(pane.getWidth(), pane.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        pane.print(g);
        g.dispose();
        ImageIO.write(image, "png", out.resolve(name + ".png").toFile());

        List<String> rows = new ArrayList<>();
        collect(pane, pane, rows);
        String json = String.format(Locale.ROOT, "{\"image\":\"%s.png\",\"width\":%d,\"height\":%d,\"components\":[%n  %s%n]}%n",
                name, image.getWidth(), image.getHeight(), String.join(String.format(",%n  "), rows));
        Files.write(out.resolve(name + ".json"), json.getBytes(StandardCharsets.UTF_8));
    }

    private static void collect(Container origin, Component component, List<String> rows) {
        if (!component.isVisible()) {
            return;
        }
        String name = component.getName();
        if (name != null && NAMED.matcher(name).matches()) {
            Point p = SwingUtilities.convertPoint(component, 0, 0, origin);
            rows.add(String.format(Locale.ROOT, "{\"name\":\"%s\",\"x\":%d,\"y\":%d,\"width\":%d,\"height\":%d}",
                    name, p.x, p.y, component.getWidth(), component.getHeight()));
            return;
        }
        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) {
                collect(origin, child, rows);
            }
        }
    }
}
