package com.incidentops.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the IncidentOps AI backend server.
 */
@SpringBootApplication
public class IncidentOpsApplication {

    /**
     * Boots the Spring Boot application.
     */
    public static void main(String[] args) {
        SpringApplication.run(IncidentOpsApplication.class, args);
    }
}
