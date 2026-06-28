function riskLevel(score) {
  if (score >= 75) return 'critical';
  if (score >= 40) return 'elevated';
  return 'safe';
}

function ruleLabel(ruleCode) {
  const labels = {
    R1_gas_permit_maintenance_overlap: 'Gas + Permit + Maintenance Overlap',
    R2_permit_permit_conflict: 'Conflicting Permit Pair',
    R3_sustained_subalarm_trend: 'Sustained Sub-Alarm Trend',
  };
  return labels[ruleCode] || ruleCode;
}

function formatTime(ts) {
  if (!ts) return '—';
  return new Date(ts).toLocaleString('en-IN', {
    day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit',
  });
}

export default function RiskEventFeed({ events = [], onAcknowledge, selectedZone }) {
  const filtered = selectedZone ? events.filter((e) => e.zoneId === selectedZone) : events;

  return (
    <div className="risk-feed">
      <div className="risk-feed__header">
        <span className="risk-feed__eyebrow">EXPLAINABILITY</span>
        <span className="risk-feed__title">
          Compound Risk Events {selectedZone ? `— ${selectedZone}` : ''}
        </span>
        <span className="risk-feed__count mono">{filtered.length}</span>
      </div>

      <div className="risk-feed__list scrollbar-thin">
        {filtered.length === 0 && (
          <div className="risk-feed__empty">
            No compound risk events for this view. Single-sensor systems would show the same —
            that's the point.
          </div>
        )}

        {filtered.map((event) => {
          const level = riskLevel(event.riskScore);
          return (
            <div key={event.riskEventId} className={`risk-card risk-card--${level}`}>
              <div className="risk-card__top">
                <span className="risk-card__rule mono">{ruleLabel(event.ruleCode)}</span>
                <span className={`risk-card__score mono risk-card__score--${level}`}>
                  {event.riskScore}
                </span>
              </div>
              <div className="risk-card__meta mono">
                {event.zoneId} · detected {formatTime(event.detectedAt)}
                {event.maxGasPct != null && ` · peak ${event.maxGasPct}% LEL`}
              </div>
              <p className="risk-card__explanation">{event.explanation}</p>
              {!event.acknowledged && onAcknowledge && (
                <button
                  className="risk-card__ack-btn"
                  onClick={() => onAcknowledge(event.riskEventId)}
                >
                  Acknowledge
                </button>
              )}
              {event.acknowledged && (
                <span className="risk-card__acked mono">✓ Acknowledged</span>
              )}
            </div>
          );
        })}
      </div>
    </div>
  );
}
