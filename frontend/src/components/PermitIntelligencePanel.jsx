import { useState } from 'react';
import { evaluateNewPermit } from '../api/client';

const ZONES = ['Z1', 'Z2', 'Z3', 'Z4', 'Z5', 'Z6'];
const PERMIT_TYPES = [
  { value: 'hot_work', label: 'Hot Work' },
  { value: 'confined_space_entry', label: 'Confined Space Entry' },
  { value: 'electrical_isolation', label: 'Electrical Isolation' },
  { value: 'general_maintenance', label: 'General Maintenance' },
];

function toLocalInputValue(date) {
  const pad = (n) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

export default function PermitIntelligencePanel() {
  const now = new Date();
  const later = new Date(now.getTime() + 4 * 60 * 60 * 1000);

  const [form, setForm] = useState({
    zoneId: 'Z1',
    permitType: 'confined_space_entry',
    requestedStart: toLocalInputValue(now),
    requestedEnd: toLocalInputValue(later),
    requestedBy: '',
  });
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  const handleChange = (field) => (e) => {
    setForm({ ...form, [field]: e.target.value });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    setResult(null);
    try {
      const response = await evaluateNewPermit(form);
      setResult(response.data);
    } catch (err) {
      setError(
        err.response?.data?.message ||
        'Could not reach the permit intelligence agent. Confirm the backend is running on the expected port.'
      );
    } finally {
      setLoading(false);
    }
  };

  const verdictLevel = result
    ? { APPROVE: 'safe', FLAG: 'elevated', BLOCK: 'critical' }[result.verdict]
    : null;

  return (
    <div className="permit-panel">
      <div className="permit-panel__header">
        <span className="permit-panel__eyebrow">PREEMPTIVE INTERVENTION</span>
        <span className="permit-panel__title">Digital Permit Intelligence Agent</span>
      </div>
      <p className="permit-panel__subtitle">
        Submit a permit-to-work request. The agent checks it against live gas trends, recent
        maintenance activity, and overlapping permits in the same zone before issuance.
      </p>

      <form className="permit-form" onSubmit={handleSubmit}>
        <div className="permit-form__row">
          <label className="permit-form__field">
            <span className="mono">ZONE</span>
            <select value={form.zoneId} onChange={handleChange('zoneId')}>
              {ZONES.map((z) => <option key={z} value={z}>{z}</option>)}
            </select>
          </label>
          <label className="permit-form__field">
            <span className="mono">PERMIT TYPE</span>
            <select value={form.permitType} onChange={handleChange('permitType')}>
              {PERMIT_TYPES.map((t) => <option key={t.value} value={t.value}>{t.label}</option>)}
            </select>
          </label>
        </div>
        <div className="permit-form__row">
          <label className="permit-form__field">
            <span className="mono">START</span>
            <input type="datetime-local" value={form.requestedStart} onChange={handleChange('requestedStart')} />
          </label>
          <label className="permit-form__field">
            <span className="mono">END</span>
            <input type="datetime-local" value={form.requestedEnd} onChange={handleChange('requestedEnd')} />
          </label>
        </div>
        <label className="permit-form__field permit-form__field--full">
          <span className="mono">REQUESTED BY</span>
          <input
            type="text"
            placeholder="Supervisor name"
            value={form.requestedBy}
            onChange={handleChange('requestedBy')}
          />
        </label>

        <button type="submit" className="permit-form__submit" disabled={loading}>
          {loading ? 'Evaluating…' : 'Evaluate Permit'}
        </button>
      </form>

      {error && <div className="permit-panel__error">{error}</div>}

      {result && (
        <div className={`verdict-card verdict-card--${verdictLevel}`}>
          <div className="verdict-card__top">
            <span className="verdict-card__verdict mono">{result.verdict}</span>
            <span className="verdict-card__score mono">{result.riskScore}/100</span>
          </div>
          <ul className="verdict-card__reasons">
            {result.reasons?.map((r, i) => <li key={i}>{r}</li>)}
          </ul>
          {result.recommendedControls?.length > 0 && (
            <div className="verdict-card__controls">
              <span className="mono">RECOMMENDED CONTROLS</span>
              <ul>
                {result.recommendedControls.map((c, i) => <li key={i}>{c}</li>)}
              </ul>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
