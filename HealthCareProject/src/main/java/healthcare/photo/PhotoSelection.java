package healthcare.photo;

import healthcare.contract.ExercisePhoto;

import java.util.Objects;

/**
 * 사진선택상태: 현재 분석 대상으로 등록된 사진 한 장.
 *
 * <p>영속 DB 엔티티가 아니라 앱 실행 중에만 유지되는 상태다. 새 사진을 확정하면
 * 기존 사진을 대체한다.</p>
 */
public final class PhotoSelection {

    private ExercisePhoto current;

    /**
     * 현재 등록된 사진을 돌려준다.
     *
     * @return 등록된 사진, 없으면 null
     */
    public synchronized ExercisePhoto current() {
        return current;
    }

    /**
     * 확정한 후보 사진으로 현재 사진을 대체한다.
     *
     * @param candidate 확정한 사진
     */
    public synchronized void replace(ExercisePhoto candidate) {
        this.current = Objects.requireNonNull(candidate, "candidate");
    }

    /**
     * 등록된 사진을 비운다(로그아웃 시).
     */
    public synchronized void clear() {
        this.current = null;
    }
}
