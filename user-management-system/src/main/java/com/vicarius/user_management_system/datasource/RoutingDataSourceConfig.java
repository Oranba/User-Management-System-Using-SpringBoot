package com.vicarius.user_management_system.datasource;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import javax.sql.DataSource;
import java.util.Map;

@Configuration
public class RoutingDataSourceConfig {

    @Bean
    @Primary
    public DataSource dataSource(DataSource mysqlDataSource, DataSource h2DataSource) {
        TimeBasedRoutingDataSource routingDataSource = new TimeBasedRoutingDataSource();
        routingDataSource.setTargetDataSources(Map.of(
                "MYSQL", mysqlDataSource,
                "H2", h2DataSource
        ));
        routingDataSource.setDefaultTargetDataSource(mysqlDataSource);
        return routingDataSource;
    }
}
