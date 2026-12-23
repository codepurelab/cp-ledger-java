package com.codepure.ledger;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import javax.sql.DataSource;
import org.postgresql.ds.PGSimpleDataSource;

/**
 * Entry point for the cp-ledger service.
 *
 * The service owns the double-entry account/journal tables and exposes a small
 * internal REST surface consumed by the billing worker and the ops console.
 */
@SpringBootApplication
public class LedgerApplication {

    public static void main(String[] args) {
        SpringApplication.run(LedgerApplication.class, args);
    }

    @Bean
    public DataSource dataSource(
            @org.springframework.beans.factory.annotation.Value("${ledger.db.host}") String host,
            @org.springframework.beans.factory.annotation.Value("${ledger.db.name}") String db,
            @org.springframework.beans.factory.annotation.Value("${ledger.db.user}") String user,
            @org.springframework.beans.factory.annotation.Value("${ledger.db.password}") String password) {

        PGSimpleDataSource ds = new PGSimpleDataSource();
        ds.setServerNames(new String[]{host});
        ds.setDatabaseName(db);
        ds.setUser(user);
        ds.setPassword(password);
        ds.setSsl(false);
        return ds;
    }
}
