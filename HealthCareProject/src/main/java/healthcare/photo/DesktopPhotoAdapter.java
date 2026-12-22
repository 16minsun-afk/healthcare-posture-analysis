package healthcare.photo;

import healthcare.contract.ExercisePhoto;
import healthcare.contract.PhotoSource;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.io.File;

/**
 * 데스크톱사진어댑터: PC에서의 {@link DevicePhotoAdapter} 구현.
 *
 * <p>갤러리 선택은 파일 선택 대화상자({@link JFileChooser})로 대신하고,
 * 카메라 촬영은 데스크톱 프로토타입에서 지원하지 않으므로 "사용 불가"로 안내한다.</p>
 */
public final class DesktopPhotoAdapter implements DevicePhotoAdapter {

    /** 카메라를 사용할 수 없을 때의 안내 문구. */
    public static final String MSG_CAMERA_UNAVAILABLE =
            "이 기기에서는 카메라 촬영을 사용할 수 없습니다. 갤러리에서 사진을 선택해 주세요.";
    /** 파일 선택을 취소했을 때의 안내 문구. */
    public static final String MSG_PICK_CANCELLED = "사진 선택을 취소했습니다.";

    private Component parent;
    private File startDirectory;

    /**
     * 어댑터를 생성한다. 파일 선택 대화상자는 {@code samples} 폴더(있으면)에서 시작한다.
     */
    public DesktopPhotoAdapter() {
        File samples = new File("samples");
        this.startDirectory = samples.isDirectory() ? samples : new File(".");
    }

    /**
     * 파일 선택 대화상자의 부모 화면을 지정한다.
     *
     * @param parent 부모 컴포넌트(없으면 null)
     */
    public void setParent(Component parent) {
        this.parent = parent;
    }

    /**
     * 접근 권한을 요청한다. 데스크톱에서는 파일 선택에 별도 권한이 필요 없다.
     *
     * @param target 접근 대상
     * @return 갤러리는 GRANTED, 카메라와 화면이 없는 환경은 UNAVAILABLE
     */
    @Override
    public AccessResult requestAccess(PermissionTarget target) {
        if (target == PermissionTarget.CAMERA || GraphicsEnvironment.isHeadless()) {
            return AccessResult.UNAVAILABLE;
        }
        return AccessResult.GRANTED;
    }

    /**
     * 카메라 촬영을 시도한다. 데스크톱 프로토타입에서는 항상 실패 결과를 돌려준다.
     *
     * @return 사용 불가 안내가 담긴 실패 결과
     */
    @Override
    public PhotoAcquisitionResult capture() {
        return PhotoAcquisitionResult.failed(MSG_CAMERA_UNAVAILABLE);
    }

    /**
     * 파일 선택 대화상자로 사진 한 장을 고른다.
     *
     * @return 선택한 사진이 담긴 성공 결과, 또는 취소 결과
     */
    @Override
    public PhotoAcquisitionResult pickSingle() {
        JFileChooser chooser = new JFileChooser(startDirectory);
        chooser.setDialogTitle("운동 사진 선택");
        chooser.setMultiSelectionEnabled(false);
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter("사진 파일 (*.jpg, *.jpeg, *.png, *.bmp)",
                "jpg", "jpeg", "png", "bmp"));
        int answer = chooser.showOpenDialog(parent);
        if (answer != JFileChooser.APPROVE_OPTION || chooser.getSelectedFile() == null) {
            return PhotoAcquisitionResult.cancelled(MSG_PICK_CANCELLED);
        }
        File file = chooser.getSelectedFile();
        if (file.getParentFile() != null) {
            startDirectory = file.getParentFile();
        }
        return PhotoAcquisitionResult.success(ExercisePhoto.of(file.toPath(), PhotoSource.GALLERY), "");
    }
}
