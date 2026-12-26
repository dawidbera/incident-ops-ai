package com.incidentops.server.incident;

import com.incidentops.ai.classification.IncidentSeverity;
import com.incidentops.server.incident.dto.CreateIncidentRequest;
import com.incidentops.server.incident.dto.CreateIncidentResponse;
import com.incidentops.server.incident.dto.IncidentResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * REST endpoints for submitting and inspecting incidents.
 */
@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final IncidentService incidentService;

    /**
     * Creates the incident REST controller backed by {@link IncidentService}.
     */
    public IncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    /**
     * Accepts a raw incident report and queues it for asynchronous classification.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CreateIncidentResponse submitIncident(@Valid @RequestBody CreateIncidentRequest request) {
        return incidentService.submitIncident(request);
    }

    /**
     * Returns full details and classification for a single incident UUID.
     */
    @GetMapping("/{id}")
    public IncidentResponse getIncident(@PathVariable UUID id) {
        return incidentService.getIncident(id);
    }

    /**
     * Lists incidents optionally filtered by status, severity, and affected service.
     */
    @GetMapping
    public List<IncidentResponse> listIncidents(
            @RequestParam(required = false) IncidentStatus status,
            @RequestParam(required = false) IncidentSeverity severity,
            @RequestParam(required = false) String service
    ) {
        return incidentService.listIncidents(status, severity, service);
    }
}
