"""
Synthetic data generator for the Industrial Safety Intelligence prototype.

Generates four datasets:
  1. sensor_readings  - gas/temp time series per zone, 5-min intervals, 30 days
  2. permits          - permit-to-work records (hot work, confined space entry, etc.)
  3. maintenance_logs - maintenance activity windows per zone
  4. shift_logs        - shift changeover records

Design principle: the baseline data is "boring" (normal operating noise).
A small number of SEEDED SCENARIOS are injected where:
  - A single sensor reading alone stays just under its own alarm threshold
    (so a naive single-sensor system would NOT fire an alarm)
  - But a permit + maintenance + sensor combination exists in the same
    zone/window that, together, represents real compound risk.

This gives the risk engine something true to detect, and gives us a
ground-truth label set to measure detection accuracy / lead time against.
"""

import random
import uuid
from datetime import timedelta

import pandas as pd
from faker import Faker

from plant_config import (
    ZONES, ZONE_IDS, SIMULATION_START, SIMULATION_END,
    READING_INTERVAL_MINUTES, GAS_NORMAL_MAX, GAS_ALARM_THRESHOLD,
    GAS_MONITORED_ZONES, TEMP_NORMAL_MAX, TEMP_ALARM_THRESHOLD,
    PERMIT_TYPES, SHIFTS,
)

fake = Faker("en_IN")
random.seed(42)  # reproducible runs


def _zone_name(zone_id):
    return next(z["name"] for z in ZONES if z["zone_id"] == zone_id)


def _time_range():
    """All timestamps in the simulation window at READING_INTERVAL_MINUTES steps."""
    t = SIMULATION_START
    times = []
    while t <= SIMULATION_END:
        times.append(t)
        t += timedelta(minutes=READING_INTERVAL_MINUTES)
    return times


# ---------------------------------------------------------------------------
# SEEDED SCENARIOS
# ---------------------------------------------------------------------------
# Each scenario defines a window where we inject a sub-alarm gas reading,
# an overlapping permit, and a nearby maintenance event. We record the
# "ground truth" so we can later score the engine's detection lead time
# against the moment the gas reading WOULD have crossed full alarm
# threshold had the trend continued (the counterfactual incident point).

SEEDED_SCENARIOS = [
    {
        "scenario_id": "SC-01",
        "zone_id": "Z1",
        "description": "Coke oven gas creep during confined space entry + recent valve maintenance",
        "start_offset_days": 24,   # days before SIMULATION_END
        "duration_hours": 6,
        "permit_type": "confined_space_entry",
        "gas_peak_pct": 78.0,      # stays below 85% alarm threshold
        "maintenance_lead_hours": 3,  # maintenance happened 3h before permit window
    },
    {
        "scenario_id": "SC-02",
        "zone_id": "Z2",
        "description": "Blast furnace area hot work permit during elevated temp + gas trend",
        "start_offset_days": 16,
        "duration_hours": 4,
        "permit_type": "hot_work",
        "gas_peak_pct": 72.0,
        "maintenance_lead_hours": 2,
    },
    {
        "scenario_id": "SC-03",
        "zone_id": "Z1",
        "description": "Repeat coke oven pattern: hot work near sub-alarm gas + maintenance overlap",
        "start_offset_days": 9,
        "duration_hours": 5,
        "permit_type": "hot_work",
        "gas_peak_pct": 81.0,
        "maintenance_lead_hours": 1.5,
    },
    {
        "scenario_id": "SC-04",
        "zone_id": "Z2",
        "description": "Confined space entry during simultaneous temp + gas creep, no maintenance flag",
        "start_offset_days": 4,
        "duration_hours": 3,
        "permit_type": "confined_space_entry",
        "gas_peak_pct": 75.0,
        "maintenance_lead_hours": None,  # no maintenance correlation in this one (control case)
    },
    {
        "scenario_id": "SC-05",
        "zone_id": "Z1",
        "description": "Near-miss replay: hot work + sub-alarm gas + maintenance, very close to end of window",
        "start_offset_days": 1,
        "duration_hours": 6,
        "permit_type": "hot_work",
        "gas_peak_pct": 83.5,
        "maintenance_lead_hours": 2.5,
    },
]


def generate_sensor_readings():
    """Generate gas (% LEL) and temperature (C) readings for all zones."""
    rows = []
    times = _time_range()

    # Precompute seeded windows per zone for quick lookup
    scenario_windows = []
    for sc in SEEDED_SCENARIOS:
        start = SIMULATION_END - timedelta(days=sc["start_offset_days"])
        end = start + timedelta(hours=sc["duration_hours"])
        scenario_windows.append({**sc, "window_start": start, "window_end": end})

    for zone in ZONES:
        zid = zone["zone_id"]
        gas_monitored = zid in GAS_MONITORED_ZONES
        base_temp = 38.0 if zone["hazard_class"] in ("high_temp_gas", "confined_space_gas") else 28.0
        base_gas = 15.0 if gas_monitored else 2.0

        for t in times:
            # baseline noise
            temp = base_temp + random.gauss(0, 2.5)
            gas = base_gas + abs(random.gauss(0, 4.0)) if gas_monitored else max(0, random.gauss(1, 0.5))

            # diurnal heat pattern (afternoon shift slightly hotter)
            if 13 <= t.hour <= 18:
                temp += 3.0

            # check if this timestamp falls inside any seeded scenario window for this zone
            for sw in scenario_windows:
                if sw["zone_id"] == zid and sw["window_start"] <= t <= sw["window_end"]:
                    # ramp gas up toward the seeded peak over the first half of the window,
                    # then hold, simulating a real accumulation trend.
                    # Noise is intentionally small and capped so the reading NEVER crosses
                    # the alarm threshold - this is the entire point of "compound risk":
                    # a single-sensor system sees this as sub-alarm and stays silent.
                    window_progress = (t - sw["window_start"]) / (sw["window_end"] - sw["window_start"])
                    ramp = min(1.0, window_progress * 2)
                    noise = max(-2.0, min(2.0, random.gauss(0, 1.0)))
                    gas = min(sw["gas_peak_pct"] * ramp + noise, GAS_ALARM_THRESHOLD - 1.5)
                    temp += 4.0  # mild associated temp rise, still under alarm

            rows.append({
                "reading_id": str(uuid.uuid4()),
                "zone_id": zid,
                "timestamp": t,
                "gas_pct_lel": round(max(0.0, gas), 2),
                "temperature_c": round(temp, 2),
                "gas_alarm_fired": gas >= GAS_ALARM_THRESHOLD,
                "temp_alarm_fired": temp >= TEMP_ALARM_THRESHOLD,
            })

    return pd.DataFrame(rows)


def generate_permits():
    """Generate permit-to-work records, including seeded scenario permits."""
    rows = []

    # Seeded scenario permits (the ones that matter for compound risk)
    for sc in SEEDED_SCENARIOS:
        start = SIMULATION_END - timedelta(days=sc["start_offset_days"])
        end = start + timedelta(hours=sc["duration_hours"])
        rows.append({
            "permit_id": f"PTW-{sc['scenario_id']}",
            "zone_id": sc["zone_id"],
            "permit_type": sc["permit_type"],
            "issued_at": start,
            "valid_until": end,
            "issued_by": fake.name(),
            "status": "closed",
            "is_seeded_scenario": True,
            "scenario_id": sc["scenario_id"],
        })

    # Background "normal" permits scattered through the month, low-risk overlaps
    n_background = 60
    for i in range(n_background):
        zone = random.choice(ZONES)
        start = SIMULATION_START + timedelta(
            minutes=random.randint(0, int((SIMULATION_END - SIMULATION_START).total_seconds() / 60))
        )
        duration = timedelta(hours=random.choice([1, 2, 3, 4]))
        rows.append({
            "permit_id": f"PTW-BG-{i:04d}",
            "zone_id": zone["zone_id"],
            "permit_type": random.choice(PERMIT_TYPES),
            "issued_at": start,
            "valid_until": start + duration,
            "issued_by": fake.name(),
            "status": "closed",
            "is_seeded_scenario": False,
            "scenario_id": None,
        })

    return pd.DataFrame(rows)


def generate_maintenance_logs():
    """Generate maintenance activity logs, including seeded scenario maintenance events."""
    rows = []

    for sc in SEEDED_SCENARIOS:
        if sc["maintenance_lead_hours"] is None:
            continue
        permit_start = SIMULATION_END - timedelta(days=sc["start_offset_days"])
        maint_start = permit_start - timedelta(hours=sc["maintenance_lead_hours"])
        rows.append({
            "maintenance_id": f"MNT-{sc['scenario_id']}",
            "zone_id": sc["zone_id"],
            "activity": random.choice([
                "Valve seal inspection", "Pipeline flange tightening",
                "Sensor recalibration", "Pressure relief valve service",
            ]),
            "started_at": maint_start,
            "completed_at": maint_start + timedelta(minutes=random.randint(30, 90)),
            "technician": fake.name(),
            "is_seeded_scenario": True,
            "scenario_id": sc["scenario_id"],
        })

    n_background = 40
    for i in range(n_background):
        zone = random.choice(ZONES)
        start = SIMULATION_START + timedelta(
            minutes=random.randint(0, int((SIMULATION_END - SIMULATION_START).total_seconds() / 60))
        )
        rows.append({
            "maintenance_id": f"MNT-BG-{i:04d}",
            "zone_id": zone["zone_id"],
            "activity": random.choice([
                "Routine lubrication", "Belt inspection", "Electrical panel check",
                "Conveyor alignment", "Filter replacement",
            ]),
            "started_at": start,
            "completed_at": start + timedelta(minutes=random.randint(20, 60)),
            "technician": fake.name(),
            "is_seeded_scenario": False,
            "scenario_id": None,
        })

    return pd.DataFrame(rows)


def generate_shift_logs():
    """Generate shift changeover records for each day/shift."""
    rows = []
    day = SIMULATION_START.date()
    end_date = SIMULATION_END.date()
    shift_idx = 0
    while day <= end_date:
        for shift in SHIFTS:
            rows.append({
                "shift_log_id": f"SHIFT-{day}-{shift['shift_id']}",
                "shift_id": shift["shift_id"],
                "date": day,
                "supervisor": fake.name(),
                "headcount": random.randint(8, 22),
                "handover_notes": random.choice([
                    "Normal operations, no issues reported.",
                    "Minor equipment noise reported in mill area, logged for inspection.",
                    "Routine permit closures, no outstanding items.",
                    "Weather advisory noted, no operational impact.",
                ]),
            })
        day += timedelta(days=1)
        shift_idx += 1
    return pd.DataFrame(rows)


def main():
    print("Generating sensor readings...")
    sensors_df = generate_sensor_readings()
    print(f"  -> {len(sensors_df):,} readings")

    print("Generating permits...")
    permits_df = generate_permits()
    print(f"  -> {len(permits_df):,} permits ({len(SEEDED_SCENARIOS)} seeded)")

    print("Generating maintenance logs...")
    maintenance_df = generate_maintenance_logs()
    print(f"  -> {len(maintenance_df):,} maintenance records")

    print("Generating shift logs...")
    shifts_df = generate_shift_logs()
    print(f"  -> {len(shifts_df):,} shift logs")

    sensors_df.to_csv("../output/sensor_readings.csv", index=False)
    permits_df.to_csv("../output/permits.csv", index=False)
    maintenance_df.to_csv("../output/maintenance_logs.csv", index=False)
    shifts_df.to_csv("../output/shift_logs.csv", index=False)

    # Save ground-truth scenario list separately for scoring later
    pd.DataFrame(SEEDED_SCENARIOS).to_csv("../output/seeded_scenarios_ground_truth.csv", index=False)

    print("\nAll datasets written to risk-engine/output/")


if __name__ == "__main__":
    main()
