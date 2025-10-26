package com.vicarius.user_management_system.datasource;

import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;

import java.time.Clock;
import java.time.LocalTime;
import java.util.Objects;

public class TimeBasedRoutingDataSource extends AbstractRoutingDataSource {

    private final Clock clock;

    public TimeBasedRoutingDataSource() {
        this(Clock.systemDefaultZone());
    }

    // constructor for tests
    public TimeBasedRoutingDataSource(Clock clock) {
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    protected Object determineCurrentLookupKey() {
        LocalTime now = LocalTime.now(clock);
        return resolveFor(now);
    }

    // public helper for unit tests
    public Object resolveFor(LocalTime time) {
        LocalTime startMySql = LocalTime.of(0, 0);
        LocalTime endMySql = LocalTime.of(18, 0);

        // inclusive start, exclusive end
        if (!time.isBefore(startMySql) && time.isBefore(endMySql)) {
            return "MYSQL";
        } else {
            return "H2";
        }
    }
}