export default function ImpactMetricsBar({ metrics }) {
  if (!metrics) return null;

  const items = [
    {
      label: 'COMPOUND ENGINE RECALL',
      value: `${metrics.detectedByCompoundEngine}/${metrics.totalSeededScenarios}`,
      sub: `${metrics.recallPct}% of seeded incidents detected`,
      tone: 'safe',
    },
    {
      label: 'SINGLE-SENSOR BASELINE',
      value: `${metrics.detectedBySingleSensorBaseline}/${metrics.totalSeededScenarios}`,
      sub: 'detected with point-in-time checks alone',
      tone: 'critical',
    },
    {
      label: 'AVG LEAD TIME',
      value: metrics.averageLeadTimeMinutes != null
        ? `${Math.round(metrics.averageLeadTimeMinutes)}m`
        : '—',
      sub: 'before incident window closed',
      tone: 'elevated',
    },
    {
      label: 'RISK EVENTS LOGGED',
      value: metrics.totalRiskEventsLogged,
      sub: `${metrics.totalCompoundRiskRulesActive} correlation rules active`,
      tone: 'neutral',
    },
  ];

  return (
    <div className="impact-bar">
      {items.map((item) => (
        <div key={item.label} className={`impact-tile impact-tile--${item.tone}`}>
          <div className="impact-tile__label mono">{item.label}</div>
          <div className="impact-tile__value mono">{item.value}</div>
          <div className="impact-tile__sub">{item.sub}</div>
        </div>
      ))}
    </div>
  );
}
