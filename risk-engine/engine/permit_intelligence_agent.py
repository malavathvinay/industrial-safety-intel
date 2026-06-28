"""
Digital Permit Intelligence Agent
===================================

This is the PREEMPTIVE half of the platform. Where compound_risk_engine.py
detects risk patterns that already exist in historical/live data, this agent
evaluates a NEW permit request BEFORE it is issued - exactly the
"Digital Permit Intelligence Agent" described in the brief:

    "AI that analyses active permits against real-time plant conditions and
    flags dangerous simultaneous operations - for example, hot work permits
    issued in proximity to areas with elevated gas readings."

Given a permit request (zone, permit_type, requested start/end time), the
agent checks:

  1. Current/recent gas trend in the zone - is it elevated, even if sub-alarm?
  2. Any maintenance activity in the zone within the lookback window?
  3. Any other active/overlapping permits in the same zone, and do they
     conflict with the requested permit type?

It returns a verdict: APPROVE / FLAG / BLOCK, a risk_score, and a
human-readable justification - the same explainability pattern as the
detection engine, so the dashboard can render both consistently.

Verdict thresholds:
  - BLOCK   : risk_score >= 75  (hard stop, requires safety officer override)
  - FLAG    : 40 <= risk_score < 75  (proceed only with additional controls /
              sign-off; the agent states what would reduce the risk)
  - APPROVE : risk_score < 40  (no compound risk signal found)
"""

import sys
from dataclasses import dataclass, field
from datetime import datetime, timedelta
from typing import Optional

import pandas as pd

sys.path.append("../data")
from plant_config import GAS_ALARM_THRESHOLD  # noqa: E402

GAS_ELEVATED_THRESHOLD = 60.0
MAINTENANCE_LOOKBACK_HOURS = 6
RECENT_GAS_LOOKBACK_HOURS = 2  # how far back we look for "current" gas trend
HAZARDOUS_PERMIT_TYPES = {"hot_work", "confined_space_entry"}
PERMIT_CONFLICT_PAIRS = {frozenset({"hot_work", "confined_space_entry"})}

BLOCK_THRESHOLD = 75
FLAG_THRESHOLD = 40


@dataclass
class PermitRequest:
    zone_id: str
    permit_type: str
    requested_start: datetime
    requested_end: datetime
    requested_by: str = "unknown"


@dataclass
class PermitVerdict:
    verdict: str  # APPROVE / FLAG / BLOCK
    risk_score: int
    reasons: list = field(default_factory=list)
    recommended_controls: list = field(default_factory=list)

    def explanation(self) -> str:
        text = f"[{self.verdict}] Risk score: {self.risk_score}/100. "
        if self.reasons:
            text += " ".join(self.reasons)
        if self.recommended_controls:
            text += " Recommended controls: " + "; ".join(self.recommended_controls) + "."
        return text


def evaluate_active_permit(
    permit_row: pd.Series,
    as_of: datetime,
    sensors: pd.DataFrame,
    permits: pd.DataFrame,
    maintenance: pd.DataFrame,
) -> PermitVerdict:
    """
    Continuous monitoring mode: re-evaluate an ALREADY-ISSUED, currently
    active permit using only data available up to `as_of` (not the full
    permit window). This is what lets the agent catch a gas creep that
    develops AFTER a permit was approved - a pre-issuance check alone
    cannot see the future, but a continuously-monitored permit can be
    revoked or escalated mid-window when conditions change.

    This mirrors real safety practice: a permit-to-work is not a one-time
    gate check, it is a live document that should be revoked if conditions
    deteriorate during the work.
    """
    if as_of <= permit_row["issued_at"] or as_of > permit_row["valid_until"]:
        raise ValueError("as_of must fall within the permit's active window")

    request = PermitRequest(
        zone_id=permit_row["zone_id"],
        permit_type=permit_row["permit_type"],
        requested_start=as_of,
        requested_end=permit_row["valid_until"],
        requested_by=permit_row.get("issued_by", "unknown"),
    )
    other_permits = permits[permits["permit_id"] != permit_row["permit_id"]]
    return evaluate_permit_request(request, sensors, other_permits, maintenance)


def _load_context(output_dir="../output"):
    sensors = pd.read_csv(f"{output_dir}/sensor_readings.csv", parse_dates=["timestamp"])
    permits = pd.read_csv(f"{output_dir}/permits.csv", parse_dates=["issued_at", "valid_until"])
    maintenance = pd.read_csv(f"{output_dir}/maintenance_logs.csv", parse_dates=["started_at", "completed_at"])
    return sensors, permits, maintenance


def evaluate_permit_request(
    request: PermitRequest,
    sensors: pd.DataFrame,
    permits: pd.DataFrame,
    maintenance: pd.DataFrame,
) -> PermitVerdict:
    """Core decision function: evaluate a single new permit request."""
    risk_score = 0
    reasons = []
    controls = []

    is_hazardous_type = request.permit_type in HAZARDOUS_PERMIT_TYPES

    # --- Signal 1: recent/current gas trend in the requested zone ---
    lookback_start = request.requested_start - timedelta(hours=RECENT_GAS_LOOKBACK_HOURS)
    recent_readings = sensors[
        (sensors["zone_id"] == request.zone_id)
        & (sensors["timestamp"] >= lookback_start)
        & (sensors["timestamp"] <= request.requested_start)
    ]
    max_recent_gas = recent_readings["gas_pct_lel"].max() if not recent_readings.empty else 0.0

    if is_hazardous_type and max_recent_gas >= GAS_ELEVATED_THRESHOLD:
        proximity_score = (max_recent_gas / GAS_ALARM_THRESHOLD) * 60
        risk_score += proximity_score
        reasons.append(
            f"Gas readings in {request.zone_id} were at {max_recent_gas:.1f}% LEL "
            f"in the {RECENT_GAS_LOOKBACK_HOURS}h before this {request.permit_type.replace('_',' ')} "
            f"request - elevated, though below the {GAS_ALARM_THRESHOLD:.0f}% SCADA alarm threshold."
        )
        controls.append("Continuous gas monitoring with a dedicated standby observer for the permit duration")

    # --- Signal 2: recent maintenance activity in the zone ---
    maint_lookback_start = request.requested_start - timedelta(hours=MAINTENANCE_LOOKBACK_HOURS)
    recent_maintenance = maintenance[
        (maintenance["zone_id"] == request.zone_id)
        & (maintenance["started_at"] >= maint_lookback_start)
        & (maintenance["started_at"] <= request.requested_start)
    ]
    if is_hazardous_type and not recent_maintenance.empty:
        risk_score += 25
        activities = ", ".join(recent_maintenance["activity"].tolist())
        reasons.append(
            f"Maintenance activity ({activities}) occurred in {request.zone_id} within the last "
            f"{MAINTENANCE_LOOKBACK_HOURS}h - equipment may not have returned to fully stable state."
        )
        controls.append("Post-maintenance verification check-off before permit activation")

    # --- Signal 3: conflicting overlapping permits already active ---
    overlapping = permits[
        (permits["zone_id"] == request.zone_id)
        & (permits["issued_at"] < request.requested_end)
        & (permits["valid_until"] > request.requested_start)
    ]
    for _, other in overlapping.iterrows():
        pair = frozenset({request.permit_type, other["permit_type"]})
        if pair in PERMIT_CONFLICT_PAIRS:
            risk_score += 35
            reasons.append(
                f"Conflicts with active permit {other['permit_id']} "
                f"({other['permit_type'].replace('_',' ')}) in the same zone, "
                f"overlapping from {max(request.requested_start, other['issued_at'])} "
                f"to {min(request.requested_end, other['valid_until'])}."
            )
            controls.append(f"Sequence with permit {other['permit_id']} instead of running concurrently")

    risk_score = min(99, round(risk_score))

    if risk_score >= BLOCK_THRESHOLD:
        verdict = "BLOCK"
    elif risk_score >= FLAG_THRESHOLD:
        verdict = "FLAG"
    else:
        verdict = "APPROVE"
        reasons.append(
            f"No compound risk signal found for this {request.permit_type.replace('_',' ')} "
            f"request in {request.zone_id}."
        )

    return PermitVerdict(
        verdict=verdict,
        risk_score=risk_score,
        reasons=reasons,
        recommended_controls=controls if verdict != "APPROVE" else [],
    )


def demo():
    """
    Two-part demonstration:

    PART A - Pre-issuance gate check: evaluate requests at the moment they
    are submitted, using only information available at that time. This
    correctly APPROVES requests where no risk signal exists yet (which is
    the honest, realistic outcome - a gate check cannot see the future).

    PART B - Continuous monitoring: re-evaluate the SAME permits partway
    through their active window, once the gas trend has actually developed.
    This is where the agent earns its value - catching deteriorating
    conditions in-flight and recommending escalation/revocation, which a
    one-time gate check structurally cannot do.
    """
    sensors, permits, maintenance = _load_context()

    print("=" * 100)
    print("PART A: PRE-ISSUANCE GATE CHECK (evaluated at permit request time)")
    print("=" * 100)

    gate_requests = [
        PermitRequest(
            zone_id="Z1", permit_type="confined_space_entry",
            requested_start=datetime(2026, 6, 2, 8, 0, 0),
            requested_end=datetime(2026, 6, 2, 14, 0, 0),
            requested_by="Demo Supervisor",
        ),
        PermitRequest(
            zone_id="Z6", permit_type="general_maintenance",
            requested_start=datetime(2026, 6, 5, 9, 0, 0),
            requested_end=datetime(2026, 6, 5, 11, 0, 0),
            requested_by="Demo Supervisor",
        ),
        PermitRequest(
            zone_id="Z2", permit_type="hot_work",
            requested_start=datetime(2026, 6, 22, 9, 0, 0),
            requested_end=datetime(2026, 6, 22, 10, 0, 0),
            requested_by="Demo Supervisor",
        ),
    ]

    gate_results = []
    for i, req in enumerate(gate_requests, 1):
        verdict = evaluate_permit_request(req, sensors, permits, maintenance)
        print(f"\nRequest {i}: {req.permit_type} in {req.zone_id}, "
              f"{req.requested_start} -> {req.requested_end}")
        print(f"  Verdict: {verdict.verdict} (risk score: {verdict.risk_score}/100)")
        print(f"  {verdict.explanation()}")
        gate_results.append({
            "mode": "pre_issuance_gate_check", "request_num": i, "zone_id": req.zone_id,
            "permit_type": req.permit_type, "evaluated_at": req.requested_start,
            "verdict": verdict.verdict, "risk_score": verdict.risk_score,
            "explanation": verdict.explanation(),
        })

    print("\n" + "=" * 100)
    print("PART B: CONTINUOUS MONITORING (same permits, re-checked mid-window)")
    print("=" * 100)

    # Check each permit at 75% through its own active window - late enough that
    # the gas ramp (which matures by the 50% mark per the data generator) has
    # fully developed, so all three scenarios are evaluated at a fair,
    # consistent point rather than an arbitrary fixed absolute time.
    monitoring_targets = ["PTW-SC-01", "PTW-SC-03", "PTW-SC-05"]
    monitoring_checks = []
    for pid in monitoring_targets:
        row = permits[permits["permit_id"] == pid].iloc[0]
        window_duration = row["valid_until"] - row["issued_at"]
        as_of = row["issued_at"] + window_duration * 0.75
        monitoring_checks.append({"permit_id": pid, "as_of": as_of})

    monitor_results = []
    for check in monitoring_checks:
        permit_row = permits[permits["permit_id"] == check["permit_id"]].iloc[0]
        verdict = evaluate_active_permit(permit_row, check["as_of"], sensors, permits, maintenance)
        print(f"\nMonitoring check: {permit_row['permit_id']} ({permit_row['permit_type']}, "
              f"{permit_row['zone_id']}), as of {check['as_of']}")
        print(f"  Verdict: {verdict.verdict} (risk score: {verdict.risk_score}/100)")
        print(f"  {verdict.explanation()}")
        monitor_results.append({
            "mode": "continuous_monitoring", "permit_id": permit_row["permit_id"],
            "zone_id": permit_row["zone_id"], "permit_type": permit_row["permit_type"],
            "evaluated_at": check["as_of"], "verdict": verdict.verdict,
            "risk_score": verdict.risk_score, "explanation": verdict.explanation(),
        })

    all_results = pd.DataFrame(gate_results + monitor_results)
    all_results.to_csv("../output/permit_agent_demo_results.csv", index=False)
    print("\nSaved permit_agent_demo_results.csv to output/")
    print("\nKey takeaway: pre-issuance gate checks correctly approve when no signal exists yet")
    print("(honest behaviour, not a bug) - continuous monitoring is what catches the deterioration")
    print("that develops AFTER issuance, recommending escalation before the incident window closes.")


if __name__ == "__main__":
    demo()
