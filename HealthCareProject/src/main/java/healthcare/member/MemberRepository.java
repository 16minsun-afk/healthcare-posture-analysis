package healthcare.member;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Objects;

/**
 * 회원 저장소: member 테이블에 대한 DB 접근.
 *
 * <p>모든 질의는 SQL 주입을 막기 위해 {@link PreparedStatement}로 실행한다.
 * DB 오류는 {@link IllegalStateException}으로 바꿔 던진다.</p>
 */
public final class MemberRepository {

    private static final String SQL_EXISTS = "SELECT 1 FROM member WHERE member_id = ?";
    private static final String SQL_INSERT =
            "INSERT INTO member (member_id, password_hash, salt, created_at) VALUES (?, ?, ?, ?)";
    private static final String SQL_FIND =
            "SELECT member_id, password_hash, salt, created_at FROM member WHERE member_id = ?";

    private final DatabaseConnection database;

    /**
     * 저장소를 생성한다.
     *
     * @param database DB 연결 관리 객체
     */
    public MemberRepository(DatabaseConnection database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    /**
     * 아이디가 이미 등록되어 있는지 확인한다.
     *
     * @param id 회원 아이디
     * @return 등록되어 있으면 true
     * @throws IllegalStateException DB 처리에 실패한 경우
     */
    public boolean existsById(String id) {
        try (PreparedStatement statement = database.getConnection().prepareStatement(SQL_EXISTS)) {
            statement.setString(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("회원 조회에 실패했습니다.", e);
        }
    }

    /**
     * 회원을 등록한다.
     *
     * @param member 등록할 회원
     * @throws IllegalStateException 아이디가 중복되었거나 DB 처리에 실패한 경우
     */
    public void insert(Member member) {
        try (PreparedStatement statement = database.getConnection().prepareStatement(SQL_INSERT)) {
            statement.setString(1, member.getMemberId());
            statement.setString(2, member.getPasswordHash());
            statement.setString(3, member.getSalt());
            statement.setTimestamp(4, Timestamp.valueOf(member.getCreatedAt()));
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("회원 등록에 실패했습니다.", e);
        }
    }

    /**
     * 아이디로 회원을 찾는다.
     *
     * @param id 회원 아이디
     * @return 찾은 회원, 없으면 null
     * @throws IllegalStateException DB 처리에 실패한 경우
     */
    public Member findById(String id) {
        try (PreparedStatement statement = database.getConnection().prepareStatement(SQL_FIND)) {
            statement.setString(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return null;
                }
                return new Member(rows.getString("member_id"), rows.getString("password_hash"),
                        rows.getString("salt"), rows.getTimestamp("created_at").toLocalDateTime());
            }
        } catch (SQLException e) {
            throw new IllegalStateException("회원 조회에 실패했습니다.", e);
        }
    }
}
