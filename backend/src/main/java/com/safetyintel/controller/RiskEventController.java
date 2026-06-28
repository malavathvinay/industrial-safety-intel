package com.safetyintel.controller;

import com.safetyintel.entity.RiskEvent;
import com.safetyintel.repository.RiskEventRepository;
import com.safetyintel.websocket.AlertBroadcaster;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/risk-events")
public class RiskEventController {

    private final RiskEventRepository riskEventRepository;
    private final AlertBroadcaster alertBroadcaster;

    public RiskEventController(RiskEventRepository riskEventRepository, AlertBroadcaster alertBroadcaster) {
        this.riskEventRepository = riskEventRepository;
        this.alertBroadcaster = alertBroadcaster;
    }

    @GetMapping
    public List<RiskEvent> getAll() {
        return riskEventRepository.findAllByOrderByDetectedAtDesc();
    }

    @GetMapping("/zone/{zoneId}")
    public List<RiskEvent> getByZone(@PathVariable String zoneId) {
        return riskEventRepository.findByZoneIdOrderByDetectedAtDesc(zoneId);
    }

    @GetMapping("/unacknowledged")
    public List<RiskEvent> getUnacknowledged() {
        return riskEventRepository.findByAcknowledgedFalseOrderByRiskScoreDesc();
    }

    @GetMapping("/high-risk")
    public List<RiskEvent> getHighRisk(@RequestParam(defaultValue = "75") Integer minScore) {
        return riskEventRepository.findByRiskScoreGreaterThanEqualOrderByRiskScoreDesc(minScore);
    }

    @PutMapping("/{riskEventId}/acknowledge")
    public RiskEvent acknowledge(@PathVariable String riskEventId, @RequestParam Long userId) {
        RiskEvent event = riskEventRepository.findById(riskEventId)
                .orElseThrow(() -> new RuntimeException("Risk event not found: " + riskEventId));
        event.setAcknowledged(true);
        event.setAcknowledgedBy(userId);
        event.setAcknowledgedAt(LocalDateTime.now());
        return riskEventRepository.save(event);
    }

    /** Manually trigger a broadcast - useful for demoing the live WebSocket push on stage. */
    @PostMapping("/{riskEventId}/replay-broadcast")
    public void replayBroadcast(@PathVariable String riskEventId) {
        riskEventRepository.findById(riskEventId).ifPresent(alertBroadcaster::broadcastRiskEvent);
    }
}
