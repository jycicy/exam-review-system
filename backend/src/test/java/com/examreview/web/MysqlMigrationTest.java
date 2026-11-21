package com.examreview.web;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.assertTrue;

class MysqlMigrationTest {
    @Test
    void migrationsApplyOnMysqlWhenConfigured() throws Exception {
        String password = System.getenv("DB_PASSWORD");
        Assumptions.assumeTrue(password != null && !password.isBlank(), "DB_PASSWORD 未设置，跳过 MySQL 迁移");
        String url = System.getenv().getOrDefault("DB_URL",
                "jdbc:mysql://127.0.0.1:3306/exam_review?useSSL=false&allowPublicKeyRetrieval=true&characterEncoding=utf8&serverTimezone=UTC");
        String user = System.getenv().getOrDefault("DB_USER", "exam");
        Flyway.configure().dataSource(url, user, password).locations("classpath:db/migration").load().migrate();
        try (Connection connection = DriverManager.getConnection(url, user, password);
             ResultSet rows = connection.createStatement().executeQuery("select count(*) from learning_scenes")) {
            assertTrue(rows.next());
            assertTrue(rows.getInt(1) >= 4);
        }
    }
}
