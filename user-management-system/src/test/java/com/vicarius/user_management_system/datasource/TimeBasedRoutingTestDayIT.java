package com.vicarius.user_management_system.datasource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

import static java.time.ZoneOffset.UTC;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringJUnitConfig(classes = TimeBasedRoutingTestDayIT.TestConfig.class)
public class TimeBasedRoutingTestDayIT {

    @TestConfiguration
    static class TestConfig {

        @Bean("testMysqlDataSource")
        public DataSource mysqlDataSource() {
            DriverManagerDataSource ds = new DriverManagerDataSource();
            ds.setDriverClassName("org.h2.Driver");
            ds.setUrl("jdbc:h2:mem:test_mysql;DB_CLOSE_DELAY=-1");
            ds.setUsername("sa");
            ds.setPassword("");
            return ds;
        }

        @Bean("testH2DataSource")
        public DataSource h2DataSource(){
            DriverManagerDataSource ds = new DriverManagerDataSource();
            ds.setDriverClassName("org.h2.Driver");
            ds.setUrl("jdbc:h2:mem:test_h2;DB_CLOSE_DELAY=-1");
            ds.setUsername("sa");
            ds.setPassword("");
            return ds;
        }

        @Bean
        public Clock clock(){
            //fixed to 10:00 -> inside MYSQL time window(00:00 - 18:00)
            return Clock.fixed(LocalDateTime.of(2025,1,1,10,0).toInstant(UTC), ZoneId.of("UTC"));
        }

        @Bean
        @Primary
        public DataSource routingDataSource(@Qualifier("testMysqlDataSource") DataSource mysqlDataSource, @Qualifier("testH2DataSource") DataSource h2DataSource, Clock clock) {
            TimeBasedRoutingDataSource routing = new TimeBasedRoutingDataSource(clock);
            Map<Object, Object> targets = Map.of("MYSQL", mysqlDataSource, "H2", h2DataSource);
            routing.setTargetDataSources(targets);
            routing.setDefaultTargetDataSource(mysqlDataSource);
            routing.afterPropertiesSet();
            return routing;
        }
    }

    @Autowired
    DataSource dataSource;


    @Test
    void usesMySqlInsideDayWindow() throws Exception {
        try (Connection conn = dataSource.getConnection()) {
            String url = conn.getMetaData().getURL();
            assertTrue(url.contains("test_mysql"), "Expected connection from test_mysql datasource");
        }
    }
}
