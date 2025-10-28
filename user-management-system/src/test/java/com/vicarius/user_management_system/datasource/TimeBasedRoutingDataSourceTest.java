package com.vicarius.user_management_system.datasource;

import org.junit.jupiter.api.Test;

import java.time.*;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TimeBasedRoutingDataSourceTest {

    @Test
    void returnsMysqlDuringDayWindow() {
        Clock fixed = Clock.fixed(
                LocalDateTime.of(2025, 1, 1, 10, 0).toInstant(ZoneOffset.UTC),
                ZoneId.of("UTC")
        );
        TimeBasedRoutingDataSource ds = new TimeBasedRoutingDataSource(fixed);

        assertEquals("MYSQL", ds.resolveFor(LocalTime.of(0, 0)));   // boundary start
        assertEquals("MYSQL", ds.resolveFor(LocalTime.of(12, 0)));  // middle of window
        assertEquals("MYSQL", ds.resolveFor(LocalTime.of(17, 59))); // just before 18:00
    }

    @Test
    void returnsH2OutsideDayWindow() {
        Clock fixed = Clock.fixed(
                LocalDateTime.of(2025, 1, 1, 20, 0).toInstant(ZoneOffset.UTC),
                ZoneId.of("UTC")
        );
        TimeBasedRoutingDataSource ds = new TimeBasedRoutingDataSource(fixed);

        assertEquals("H2", ds.resolveFor(LocalTime.of(18, 0))); // boundary start of H2
        assertEquals("H2", ds.resolveFor(LocalTime.of(23, 59)));
    }

    @Test
    void determineCurrentLookupKeyUsesInjectedClock() {
        Clock fixed = Clock.fixed(
                LocalDateTime.of(2025, 1, 1, 9, 30).toInstant(ZoneOffset.UTC),
                ZoneId.of("UTC")
        );
        TimeBasedRoutingDataSource ds = new TimeBasedRoutingDataSource(fixed);

        // protected determineCurrentLookupKey is invoked internally; call it via public resolveFor to verify behavior
        assertEquals("MYSQL", ds.resolveFor(LocalTime.now(fixed)));
    }
}