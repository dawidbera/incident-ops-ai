package com.incidentops.server;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringBootConfiguration;

import static org.assertj.core.api.Assertions.assertThat;

class IncidentOpsApplicationSmokeTest {

    @Test
    void applicationClassIsPresent() {
        assertThat(IncidentOpsApplication.class).isNotNull();
        assertThat(SpringBootConfiguration.class).isNotNull();
    }
}
