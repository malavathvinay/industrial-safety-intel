import { useEffect, useRef, useState, useCallback } from 'react';
import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';

const WS_BASE = import.meta.env.VITE_WS_BASE_URL || 'http://localhost:8080/ws';

/**
 * Subscribes to /topic/risk-events and /topic/permit-verdicts.
 * Falls back gracefully (connected=false) if the backend isn't reachable -
 * the dashboard still works off REST polling, WebSocket just adds the
 * "live" feel for the demo.
 */
export function useLiveAlerts() {
  const [connected, setConnected] = useState(false);
  const [latestRiskEvent, setLatestRiskEvent] = useState(null);
  const [latestVerdict, setLatestVerdict] = useState(null);
  const clientRef = useRef(null);

  useEffect(() => {
    const client = new Client({
      webSocketFactory: () => new SockJS(WS_BASE),
      reconnectDelay: 4000,
      onConnect: () => {
        setConnected(true);
        client.subscribe('/topic/risk-events', (message) => {
          setLatestRiskEvent(JSON.parse(message.body));
        });
        client.subscribe('/topic/permit-verdicts', (message) => {
          setLatestVerdict(JSON.parse(message.body));
        });
      },
      onDisconnect: () => setConnected(false),
      onWebSocketError: () => setConnected(false),
      onStompError: () => setConnected(false),
    });

    client.activate();
    clientRef.current = client;

    return () => {
      client.deactivate();
    };
  }, []);

  return { connected, latestRiskEvent, latestVerdict };
}
