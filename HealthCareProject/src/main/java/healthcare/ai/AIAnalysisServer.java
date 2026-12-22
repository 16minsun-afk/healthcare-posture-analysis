package healthcare.ai;

import healthcare.contract.AnalysisException;
import healthcare.contract.AuthCredential;
import healthcare.contract.AuthRejectedException;
import healthcare.contract.CredentialVerifier;
import healthcare.contract.ExercisePhoto;
import healthcare.contract.ExerciseType;
import healthcare.contract.PoseEstimation;
import healthcare.contract.PostureResult;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Objects;

/**
 * AI 분석 서버(외부 시스템): YOLO Pose와 운동별 판정 기준을 실행한다.
 *
 * <p>설계 모델에서는 앱 외부의 지원 액터이며, 이 프로토타입에서는 같은 프로세스 안의 모듈로
 * 시뮬레이션한다. 앱은 {@code AIAnalysisClient}를 통해서만 이 서버에 접근한다.
 * 서버는 분석이 끝나면 임시 사진을 폐기하며 사진이나 분석 이력을 저장하지 않는다.</p>
 */
public final class AIAnalysisServer {

    /** 사진에서 사람을 찾지 못했을 때의 판정 불가 사유. */
    public static final String REASON_NO_PERSON = "사진에서 사람을 찾지 못했습니다. 전신이 보이도록 다시 촬영해 주세요.";
    /** 여러 사람이 감지되었을 때의 판정 불가 사유. */
    public static final String REASON_MULTIPLE_PEOPLE = "여러 사람이 감지되었습니다. 한 명만 나오도록 촬영해 주세요.";

    private final PoseEstimator poseEstimator;
    private final CredentialVerifier credentialVerifier;
    private BufferedImage temporaryPhoto;

    /**
     * 분석 서버를 생성한다.
     *
     * @param poseEstimator      자세 추정기(YOLO Pose)
     * @param credentialVerifier 인증 정보 검증기(회원 서비스)
     */
    public AIAnalysisServer(PoseEstimator poseEstimator, CredentialVerifier credentialVerifier) {
        this.poseEstimator = Objects.requireNonNull(poseEstimator, "poseEstimator");
        this.credentialVerifier = Objects.requireNonNull(credentialVerifier, "credentialVerifier");
    }

    /**
     * 사진의 운동 자세를 분석해 판정 결과를 돌려준다.
     *
     * <p>일처리 순서: ① 인증 정보를 검증한다(무효이면 인증 거부) ② 사진을 임시 이미지로 읽는다
     * ③ {@link #estimatePose(ExercisePhoto)}로 사람과 관절을 추정한다
     * ④ {@link #compareExerciseRules(PoseEstimation, ExerciseType)}로 기준과 비교한다
     * ⑤ 성공·실패와 관계없이 {@link #disposeTemporaryPhoto()}로 임시 사진을 폐기한다.</p>
     *
     * @param photo        분석할 사진
     * @param exerciseType 운동 종류
     * @param credential   로그인 시 발급된 인증 정보
     * @return 기준 적합 / 교정 필요 / 판정 불가 결과
     * @throws AuthRejectedException 인증 정보가 없거나 만료된 경우
     * @throws AnalysisException     사진을 읽을 수 없거나 분석 중 오류가 난 경우
     */
    public synchronized PostureResult analyze(ExercisePhoto photo, ExerciseType exerciseType,
                                              AuthCredential credential) throws AnalysisException {
        if (credential == null || !credentialVerifier.isValidCredential(credential)) {
            throw new AuthRejectedException("인증 정보가 유효하지 않습니다. 다시 로그인해 주세요.");
        }
        if (photo == null || exerciseType == null) {
            throw new AnalysisException("분석할 사진과 운동 종류가 필요합니다.");
        }
        try {
            PoseEstimation pose = estimatePose(photo);
            return compareExerciseRules(pose, exerciseType);
        } catch (RuntimeException e) {
            throw new AnalysisException("자세 분석 중 오류가 발생했습니다: " + e.getMessage(), e);
        } finally {
            disposeTemporaryPhoto();
        }
    }

    /**
     * YOLO Pose로 사진에서 사람·관절·신뢰도를 추출한다.
     *
     * @param photo 분석할 사진
     * @return 관절 추정 정보
     * @throws AnalysisException 사진을 읽을 수 없거나 지원하지 않는 형식인 경우
     */
    public synchronized PoseEstimation estimatePose(ExercisePhoto photo) throws AnalysisException {
        Objects.requireNonNull(photo, "photo");
        if (temporaryPhoto == null) {
            temporaryPhoto = readTemporaryPhoto(photo);
        }
        return poseEstimator.estimate(temporaryPhoto);
    }

    /**
     * 관절 추정 정보를 운동별 기준과 비교한다.
     *
     * <p>사람이 없거나 두 명 이상이면 판정 불가를 돌려주고, 한 명이면 운동 종류에 맞는
     * {@link ExerciseRule}로 판정한다.</p>
     *
     * @param pose         관절 추정 정보
     * @param exerciseType 운동 종류
     * @return 판정 결과
     */
    public PostureResult compareExerciseRules(PoseEstimation pose, ExerciseType exerciseType) {
        Objects.requireNonNull(pose, "pose");
        Objects.requireNonNull(exerciseType, "exerciseType");
        if (pose.getPersonCount() == 0) {
            return PostureResult.unassessable(exerciseType, REASON_NO_PERSON, pose);
        }
        if (pose.getPersonCount() >= 2) {
            return PostureResult.unassessable(exerciseType, REASON_MULTIPLE_PEOPLE, pose);
        }
        return ExerciseRules.forType(exerciseType).evaluate(pose);
    }

    /**
     * 분석에 사용한 임시 사진을 폐기한다. 서버는 사진을 보관하지 않는다.
     */
    public synchronized void disposeTemporaryPhoto() {
        if (temporaryPhoto != null) {
            temporaryPhoto.flush();
            temporaryPhoto = null;
        }
    }

    /**
     * 임시 사진을 보관 중인지 돌려준다(시험·점검용).
     *
     * @return 폐기되지 않은 임시 사진이 있으면 true
     */
    public synchronized boolean hasTemporaryPhoto() {
        return temporaryPhoto != null;
    }

    private static BufferedImage readTemporaryPhoto(ExercisePhoto photo) throws AnalysisException {
        if (!photo.isReadable() || !photo.isSupported()) {
            throw new AnalysisException("사진을 읽을 수 없거나 지원하지 않는 형식입니다.");
        }
        try {
            BufferedImage image = ImageIO.read(photo.getLocalRef().toFile());
            if (image == null) {
                throw new AnalysisException("사진을 해석할 수 없습니다. 다른 사진을 선택해 주세요.");
            }
            return image;
        } catch (IOException e) {
            throw new AnalysisException("사진을 읽는 중 오류가 발생했습니다.", e);
        }
    }
}
