package com.incidentops.server.config;

import com.incidentops.server.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class HardeningIntegrationTest extends AbstractIntegrationTest {

    @Test
    void returnsProblemDetailOnMissingIncidentAndInvalidPayload() {
        ResponseEntity<String> notFound = restTemplate.getForEntity(
                "/api/incidents/" + UUID.randomUUID(),
                String.class
        );
        assertThat(notFound.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(notFound.getBody()).contains("Resource Not Found");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> malformed = restTemplate.postForEntity(
                "/api/incidents",
                new HttpEntity<>("{\"reporter\":\"a\",\"source\":\"UNKNOWN\"}", headers),
                String.class
        );
        assertThat(malformed.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(malformed.getBody()).contains("Malformed Request");
    }

    @Test
    void exposesActuatorHealthAndMetrics() {
        ResponseEntity<String> health = restTemplate.getForEntity("/actuator/health", String.class);
        assertThat(health.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(health.getBody()).contains("UP");

        ResponseEntity<String> metrics = restTemplate.getForEntity("/actuator/metrics", String.class);
        assertThat(metrics.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(metrics.getBody()).contains("incidentops.incidents.classified");
    }
}
