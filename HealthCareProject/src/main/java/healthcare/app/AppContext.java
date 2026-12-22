package healthcare.app;

import healthcare.ai.AIAnalysisServer;
import healthcare.ai.YoloPoseEstimator;
import healthcare.auth.AuthController;
import healthcare.auth.AuthSession;
import healthcare.auth.MemberApiClient;
import healthcare.member.DatabaseConnection;
import healthcare.member.MemberRepository;
import healthcare.member.MemberService;
import healthcare.member.PasswordHasher;
import healthcare.photo.DesktopPhotoAdapter;
import healthcare.photo.PhotoController;
import healthcare.photo.PhotoSelection;
import healthcare.posture.AIAnalysisClient;
import healthcare.posture.PostureController;

import java.sql.SQLException;

/**
 * 앱 구성: 프로그램의 구성요소를 만들고 서로 연결한다.
 *
 * <p>회원 DB 서비스와 AI 분석 서버는 설계상 외부 시스템이지만, 이 프로토타입에서는
 * 같은 프로세스 안에서 만들어 클라이언트(경계 클래스)를 통해서만 접근하게 한다.</p>
 */
public final class AppContext implements AutoCloseable {

    private final DatabaseConnection database;
    private final MemberService memberService;
    private final AuthSession session;
    private final AuthController authController;
    private final DesktopPhotoAdapter photoAdapter;
    private final PhotoSelection photoSelection;
    private final PhotoController photoController;
    private final YoloPoseEstimator poseEstimator;
    private final AIAnalysisServer analysisServer;
    private final PostureController postureController;

    /**
     * 기본 파일 DB({@code ./data/healthcare})를 사용하는 구성을 만든다.
     *
     * @throws SQLException 회원 DB를 열 수 없는 경우
     */
    public AppContext() throws SQLException {
        this(DatabaseConnection.DEFAULT_URL);
    }

    /**
     * 지정한 JDBC 주소의 회원 DB를 사용하는 구성을 만든다.
     *
     * @param jdbcUrl 회원 DB의 JDBC 주소
     * @throws SQLException 회원 DB를 열 수 없는 경우
     */
    public AppContext(String jdbcUrl) throws SQLException {
        database = new DatabaseConnection(jdbcUrl);
        database.initSchema();
        memberService = new MemberService(new MemberRepository(database), new PasswordHasher());
        session = new AuthSession();
        authController = new AuthController(new MemberApiClient(memberService), session);
        photoAdapter = new DesktopPhotoAdapter();
        photoSelection = new PhotoSelection();
        photoController = new PhotoController(session, photoAdapter, photoSelection);
        poseEstimator = new YoloPoseEstimator();
        analysisServer = new AIAnalysisServer(poseEstimator, memberService);
        postureController = new PostureController(session, photoSelection, new AIAnalysisClient(analysisServer));
    }

    /**
     * 인증제어를 돌려준다.
     *
     * @return 인증제어
     */
    public AuthController getAuthController() {
        return authController;
    }

    /**
     * 인증 세션을 돌려준다.
     *
     * @return 인증 세션
     */
    public AuthSession getSession() {
        return session;
    }

    /**
     * 데스크톱 사진 어댑터를 돌려준다.
     *
     * @return 사진 어댑터
     */
    public DesktopPhotoAdapter getPhotoAdapter() {
        return photoAdapter;
    }

    /**
     * 사진 선택 상태를 돌려준다.
     *
     * @return 사진 선택 상태
     */
    public PhotoSelection getPhotoSelection() {
        return photoSelection;
    }

    /**
     * 사진등록제어를 돌려준다.
     *
     * @return 사진등록제어
     */
    public PhotoController getPhotoController() {
        return photoController;
    }

    /**
     * 자세판정제어를 돌려준다.
     *
     * @return 자세판정제어
     */
    public PostureController getPostureController() {
        return postureController;
    }

    /**
     * YOLO 추론 세션과 DB 연결을 닫는다.
     */
    @Override
    public void close() {
        poseEstimator.close();
        database.close();
    }
}
