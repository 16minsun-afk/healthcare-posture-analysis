package healthcare.testutil;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * 시험에서 시간을 마음대로 흐르게 하는 시계(세션 만료 시험용).
 */
public final class MutableClock extends Clock {

    private final ZoneId zone;
    private Instant now;

    /**
     * 2026-12-22 10:00(서울)에 맞춰진 시계를 만든다.
     */
    public MutableClock() {
        this(Instant.parse("2026-12-22T01:00:00Z"), ZoneId.of("Asia/Seoul"));
    }

    private MutableClock(Instant now, ZoneId zone) {
        this.now = now;
        this.zone = zone;
    }

    /**
     * 시간을 앞으로 돌린다.
     *
     * @param duration 흐르게 할 시간
     */
    public void advance(Duration duration) {
        now = now.plus(duration);
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId newZone) {
        return new MutableClock(now, newZone);
    }

    @Override
    public Instant instant() {
        return now;
    }
}
