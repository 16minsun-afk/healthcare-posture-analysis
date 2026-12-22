package healthcare.member;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;

/**
 * 회원 DB 연결 관리.
 *
 * <p>H2 임베디드 데이터베이스를 MySQL 호환 모드로 사용한다. 실행 시에는 파일 DB
 * ({@value #DEFAULT_URL}), 시험에서는 메모리 DB({@code jdbc:h2:mem:})를 쓴다.
 * 연결은 하나만 열어 두고 재사용한다.</p>
 */
public final class DatabaseConnection implements AutoCloseable {

    /** 실행 시 사용하는 기본 JDBC 주소. */
    public static final String DEFAULT_URL = "jdbc:h2:file:./data/healthcare;MODE=MySQL";

    /** member 테이블 생성문(DB 설계의 테이블 정의서와 같다). */
    public static final String CREATE_MEMBER_TABLE =
            "CREATE TABLE IF NOT EXISTS member ("
            + "member_id VARCHAR(15) NOT NULL, "
            + "password_hash VARCHAR(64) NOT NULL, "
            + "salt VARCHAR(32) NOT NULL, "
            + "created_at TIMESTAMP NOT NULL, "
            + "PRIMARY KEY (member_id))";

    private static final String USER = "sa";
    private static final String PASSWORD = "";

    private final String url;
    private Connection connection;
    private boolean closed;

    /**
     * 기본 파일 DB에 연결하는 객체를 생성한다.
     */
    public DatabaseConnection() {
        this(DEFAULT_URL);
    }

    /**
     * 지정한 JDBC 주소에 연결하는 객체를 생성한다.
     *
     * @param url JDBC 주소(예: {@code jdbc:h2:mem:test;MODE=MySQL})
     */
    public DatabaseConnection(String url) {
        this.url = Objects.requireNonNull(url, "url");
    }

    /**
     * DB 연결을 돌려준다. 아직 열리지 않았으면 연다.
     *
     * @return 열려 있는 연결
     * @throws SQLException 연결할 수 없거나 이미 {@link #close()}된 경우
     */
    public synchronized Connection getConnection() throws SQLException {
        if (closed) {
            throw new SQLException("회원 DB 연결이 종료되었습니다.");
        }
        if (connection == null || connection.isClosed()) {
            connection = DriverManager.getConnection(url, USER, PASSWORD);
        }
        return connection;
    }

    /**
     * member 테이블이 없으면 만든다.
     *
     * @throws SQLException 테이블을 만들 수 없는 경우
     */
    public synchronized void initSchema() throws SQLException {
        try (Statement statement = getConnection().createStatement()) {
            statement.execute(CREATE_MEMBER_TABLE);
        }
    }

    /**
     * 연결을 닫는다. 닫은 뒤에는 다시 연결할 수 없다.
     */
    @Override
    public synchronized void close() {
        closed = true;
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                // 종료 중 오류는 무시한다.
            }
            connection = null;
        }
    }
}
