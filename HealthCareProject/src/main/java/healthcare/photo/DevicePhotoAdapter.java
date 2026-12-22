package healthcare.photo;

/**
 * 기기사진어댑터: 기기의 카메라·갤러리 기능과의 경계.
 *
 * <p>플랫폼마다 다른 사진 취득 방법을 이 계약 뒤에 숨긴다. 데스크톱 프로토타입의 구현은
 * {@link DesktopPhotoAdapter}다.</p>
 */
public interface DevicePhotoAdapter {

    /**
     * 카메라 또는 갤러리 접근 권한을 요청한다.
     *
     * @param target 접근 대상
     * @return 허용 / 거부 / 사용 불가
     */
    AccessResult requestAccess(PermissionTarget target);

    /**
     * 카메라로 사진을 촬영한다(UC-05).
     *
     * @return 촬영 결과
     */
    PhotoAcquisitionResult capture();

    /**
     * 갤러리에서 사진 한 장을 선택한다(UC-06).
     *
     * @return 선택 결과
     */
    PhotoAcquisitionResult pickSingle();
}
