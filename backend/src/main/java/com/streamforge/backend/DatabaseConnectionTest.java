package com.streamforge.backend;

import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class DatabaseConnectionTest implements CommandLineRunner {

    private final JdbcTemplate jdbcTemplate;

    public DatabaseConnectionTest(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {

        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        System.out.println("================================");
        System.out.println("STREAMFORGE DATABASE CHECK");
        System.out.println("Database connected: " + database);
        System.out.println("================================");
    }
}

