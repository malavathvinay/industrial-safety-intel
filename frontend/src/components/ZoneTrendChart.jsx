import { LineChart, Line, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, ReferenceLine } from 'recharts';

function formatTick(ts) {
  return new Date(ts).toLocaleString('en-IN', { day: '2-digit', hour: '2-digit', minute: '2-digit' });
}

export default function ZoneTrendChart({ readings = [], zoneId }) {
  const data = [...readings].reverse().map((r) => ({
    ts: r.readingTimestamp,
    gas: parseFloat(r.gasPctLel),
    temp: parseFloat(r.temperatureC),
  }));

  return (
    <div className="trend-chart">
      <div className="trend-chart__header">
        <span className="trend-chart__eyebrow mono">SENSOR TREND</span>
        <span className="trend-chart__title">{zoneId} — Gas % LEL (last 50 readings)</span>
      </div>
      {data.length === 0 ? (
        <div className="trend-chart__empty">No sensor data loaded for this zone yet.</div>
      ) : (
        <ResponsiveContainer width="100%" height={220}>
          <LineChart data={data} margin={{ top: 10, right: 16, left: 0, bottom: 0 }}>
            <CartesianGrid stroke="var(--border-hairline)" strokeDasharray="2 4" vertical={false} />
            <XAxis
              dataKey="ts"
              tickFormatter={formatTick}
              stroke="var(--text-tertiary)"
              fontSize={10}
              fontFamily="var(--font-mono)"
              minTickGap={40}
            />
            <YAxis
              stroke="var(--text-tertiary)"
              fontSize={10}
              fontFamily="var(--font-mono)"
              domain={[0, 100]}
              unit="%"
            />
            <Tooltip
              contentStyle={{
                background: 'var(--bg-panel-raised)',
                border: '1px solid var(--border-hairline-bright)',
                fontFamily: 'var(--font-mono)',
                fontSize: 12,
              }}
              labelFormatter={formatTick}
            />
            <ReferenceLine y={60} stroke="var(--status-elevated)" strokeDasharray="4 4" label={{ value: 'elevated', fill: 'var(--status-elevated)', fontSize: 10 }} />
            <ReferenceLine y={85} stroke="var(--status-critical)" strokeDasharray="4 4" label={{ value: 'alarm', fill: 'var(--status-critical)', fontSize: 10 }} />
            <Line type="monotone" dataKey="gas" stroke="var(--accent-data)" strokeWidth={2} dot={false} name="Gas % LEL" />
          </LineChart>
        </ResponsiveContainer>
      )}
    </div>
  );
}
