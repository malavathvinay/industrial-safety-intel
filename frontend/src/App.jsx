import { useEffect, useState, useCallback } from 'react';
import PlantZoneGrid from './components/PlantZoneGrid';
import RiskEventFeed from './components/RiskEventFeed';
import PermitIntelligencePanel from './components/PermitIntelligencePanel';
import ImpactMetricsBar from './components/ImpactMetricsBar';
import ZoneTrendChart from './components/ZoneTrendChart';
import { useLiveAlerts } from './api/useLiveAlerts';
import {
  getAllRiskEvents,
  getImpactMetrics,
  getLatestReadingsForZone,
  acknowledgeRiskEvent,
} from './api/client';

export default function App() {
  const [riskEvents, setRiskEvents] = useState([]);
  const [metrics, setMetrics] = useState(null);
  const [selectedZone, setSelectedZone] = useState('Z1');
  const [zoneReadings, setZoneReadings] = useState([]);
  const [loadError, setLoadError] = useState(null);

  const { connected, latestRiskEvent } = useLiveAlerts();

  const loadRiskEvents = useCallback(async () => {
    try {
      const res = await getAllRiskEvents();
      setRiskEvents(res.data);
      setLoadError(null);
    } catch (e) {
      setLoadError(
        'Could not reach the backend API. Start the Spring Boot app on port 8080 ' +
        '(see backend/README) — the dashboard will populate automatically once it is running.'
      );
    }
  }, []);

  const loadMetrics = useCallback(async () => {
    try {
      const res = await getImpactMetrics();
      setMetrics(res.data);
    } catch (e) {
      // silent - impact bar just won't render
    }
  }, []);

  const loadZoneReadings = useCallback(async (zoneId) => {
    try {
      const res = await getLatestReadingsForZone(zoneId);
      setZoneReadings(res.data);
    } catch (e) {
      setZoneReadings([]);
    }
  }, []);

  useEffect(() => {
    loadRiskEvents();
    loadMetrics();
  }, [loadRiskEvents, loadMetrics]);

  useEffect(() => {
    loadZoneReadings(selectedZone);
  }, [selectedZone, loadZoneReadings]);

  // Re-fetch the feed whenever a new event arrives over WebSocket
  useEffect(() => {
    if (latestRiskEvent) {
      loadRiskEvents();
    }
  }, [latestRiskEvent, loadRiskEvents]);

  const handleAcknowledge = async (riskEventId) => {
    try {
      await acknowledgeRiskEvent(riskEventId, 1);
      loadRiskEvents();
    } catch (e) {
      // no-op for hackathon prototype
    }
  };

  return (
    <div className="app">
      <header className="app-header">
        <div className="app-header__brand">
          <span className="app-header__title">Industrial Safety Intelligence</span>
          <span className="app-header__subtitle mono">Zero-Harm Operations Platform</span>
        </div>
        <div className={`app-header__status mono ${connected ? 'app-header__status--live' : ''}`}>
          <span className="status-dot" /> {connected ? 'LIVE' : 'OFFLINE'}
        </div>
      </header>

      {loadError && <div className="app-banner app-banner--error">{loadError}</div>}

      <ImpactMetricsBar metrics={metrics} />

      <main className="app-main">
        <section className="app-main__left">
          <PlantZoneGrid
            riskEvents={riskEvents.filter((e) => !e.acknowledged)}
            selectedZone={selectedZone}
            onSelectZone={setSelectedZone}
          />
          <ZoneTrendChart readings={zoneReadings} zoneId={selectedZone} />
        </section>

        <section className="app-main__center">
          <RiskEventFeed
            events={riskEvents}
            selectedZone={selectedZone}
            onAcknowledge={handleAcknowledge}
          />
        </section>

        <section className="app-main__right">
          <PermitIntelligencePanel />
        </section>
      </main>

      <footer className="app-footer mono">
        ET AI Hackathon 2026 · PS 1 · Compound Risk Detection + Digital Permit Intelligence Agent
      </footer>
    </div>
  );
}
