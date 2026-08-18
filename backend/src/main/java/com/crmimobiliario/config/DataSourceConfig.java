package com.crmimobiliario.config;

import com.crmimobiliario.infrastructure.security.TenantAwareDataSource;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import javax.sql.DataSource;

/**
 * Substitui o DataSource autoconfigurado pelo Boot por um que propaga o
 * tenant atual ao Postgres (ver {@link TenantAwareDataSource}), necessário
 * para as políticas de Row-Level Security funcionarem. Reaproveita o bean
 * {@link DataSourceProperties} que o próprio Boot já registra a partir de
 * spring.datasource.* — declarar outro aqui causaria ambiguidade.
 */
@Configuration
public class DataSourceConfig {

    @Primary
    @Bean
    public DataSource dataSource(DataSourceProperties properties) {
        HikariDataSource hikariDataSource = properties.initializeDataSourceBuilder()
                .type(HikariDataSource.class)
                .build();
        return new TenantAwareDataSource(hikariDataSource);
    }
}
