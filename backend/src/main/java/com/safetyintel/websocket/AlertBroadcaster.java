package com.safetyintel.websocket;

import com.safetyintel.entity.PermitVerdict;
import com.safetyintel.entity.RiskEvent;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
public class AlertBroadcaster {

    private final SimpMessagingTemplate messagingTemplate;

    public AlertBroadcaster(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void broadcastRiskEvent(RiskEvent event) {
        messagingTemplate.convertAndSend("/topic/risk-events", event);
    }

    public void broadcastPermitVerdict(PermitVerdict verdict) {
        messagingTemplate.convertAndSend("/topic/permit-verdicts", verdict);
    }
}
