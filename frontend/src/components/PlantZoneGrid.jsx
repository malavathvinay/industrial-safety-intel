import { useMemo } from 'react';

const ZONE_META = {
  Z1: { name: 'Coke Oven Battery', hazard: 'Confined space / gas' },
  Z2: { name: 'Blast Furnace Area', hazard: 'High temp / gas' },
  Z3: { name: 'Rolling Mill', hazard: 'Mechanical' },
  Z4: { name: 'Raw Material Yard', hazard: 'Dust / particulate' },
  Z5: { name: 'Maintenance Bay', hazard: 'Hot work' },
  Z6: { name: 'Control Room', hazard: 'Low risk' },
};

const GRID_POSITIONS = {
  Z1: { x: 1, y: 1 }, Z2: { x: 2, y: 1 }, Z3: { x: 3, y: 1 },
  Z4: { x: 1, y: 2 }, Z5: { x: 2, y: 2 }, Z6: { x: 3, y: 2 },
};

function riskLevel(score) {
  if (score == null) return 'safe';
  if (score >= 75) return 'critical';
  if (score >= 40) return 'elevated';
  return 'safe';
}

export default function PlantZoneGrid({ riskEvents = [], selectedZone, onSelectZone }) {
  // For each zone, find the highest unacknowledged risk score currently active
  const zoneRiskMap = useMemo(() => {
    const map = {};
    for (const event of riskEvents) {
      const current = map[event.zoneId];
      if (!current || event.riskScore > current.riskScore) {
        map[event.zoneId] = event;
      }
    }
    return map;
  }, [riskEvents]);

  return (
    <div className="plant-grid">
      <div className="plant-grid__header">
        <span className="plant-grid__eyebrow">PLANT LAYOUT</span>
        <span className="plant-grid__title">Live Risk by Zone</span>
      </div>
      <div className="plant-grid__canvas">
        {Object.entries(GRID_POSITIONS).map(([zoneId, pos]) => {
          const meta = ZONE_META[zoneId];
          const event = zoneRiskMap[zoneId];
          const level = riskLevel(event?.riskScore);
          const isSelected = selectedZone === zoneId;

          return (
            <button
              key={zoneId}
              className={`zone-tile zone-tile--${level} ${isSelected ? 'zone-tile--selected' : ''}`}
              style={{ gridColumn: pos.x, gridRow: pos.y }}
              onClick={() => onSelectZone(zoneId)}
            >
              <div className="zone-tile__id mono">{zoneId}</div>
              <div className="zone-tile__name">{meta.name}</div>
              <div className="zone-tile__hazard mono">{meta.hazard}</div>
              {event && (
                <div className="zone-tile__score mono">
                  risk {event.riskScore}
                </div>
              )}
              <div className={`zone-tile__pulse zone-tile__pulse--${level}`} />
            </button>
          );
        })}
      </div>
      <div className="plant-grid__legend">
        <span className="legend-item"><span className="legend-dot legend-dot--safe" /> Safe</span>
        <span className="legend-item"><span className="legend-dot legend-dot--elevated" /> Elevated</span>
        <span className="legend-item"><span className="legend-dot legend-dot--critical" /> Critical</span>
      </div>
    </div>
  );
}
