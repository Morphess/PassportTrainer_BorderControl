package ua.passporttrainer.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/** A deterministic clock shared by runtime and JavaFX timeout scenarios; never sleeps. */
public final class MutableClock extends Clock {
    private final AtomicReference<Instant> time;
    private final ZoneId zone;

    public MutableClock(Instant initial) {
        this(new AtomicReference<>(Objects.requireNonNull(initial, "initial")), ZoneOffset.UTC);
    }

    private MutableClock(AtomicReference<Instant> time, ZoneId zone) {
        this.time = time;
        this.zone = Objects.requireNonNull(zone, "zone");
    }

    public void advance(Duration duration) {
        time.updateAndGet(current -> current.plus(duration));
    }

    public void set(Instant instant) {
        time.set(Objects.requireNonNull(instant, "instant"));
    }

    @Override public ZoneId getZone() { return zone; }
    @Override public Clock withZone(ZoneId zone) { return new MutableClock(time, zone); }
    @Override public Instant instant() { return time.get(); }
}
