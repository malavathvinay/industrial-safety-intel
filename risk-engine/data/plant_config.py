"""
Plant configuration: zones, sensor types, and thresholds.

This models a composite heavy-industrial facility (steel-plant-like),
echoing the coke-oven-battery scenario referenced in the problem brief.
"""

from datetime import datetime, timedelta

# Simulation window: 30 days of historical data leading up to "now"
SIMULATION_DAYS = 30
SIMULATION_END = datetime(2026, 6, 26, 8, 0, 0)
SIMULATION_START = SIMULATION_END - timedelta(days=SIMULATION_DAYS)

# Sensor reading frequency
READING_INTERVAL_MINUTES = 5

ZONES = [
    {
        "zone_id": "Z1",
        "name": "Coke Oven Battery",
        "hazard_class": "confined_space_gas",
        "x": 1, "y": 1,  # grid position for heatmap layout
    },
    {
        "zone_id": "Z2",
        "name": "Blast Furnace Area",
        "hazard_class": "high_temp_gas",
        "x": 2, "y": 1,
    },
    {
        "zone_id": "Z3",
        "name": "Rolling Mill",
        "hazard_class": "mechanical",
        "x": 3, "y": 1,
    },
    {
        "zone_id": "Z4",
        "name": "Raw Material Yard",
        "hazard_class": "dust_particulate",
        "x": 1, "y": 2,
    },
    {
        "zone_id": "Z5",
        "name": "Maintenance Bay",
        "hazard_class": "hot_work",
        "x": 2, "y": 2,
    },
    {
        "zone_id": "Z6",
        "name": "Control Room",
        "hazard_class": "low_risk",
        "x": 3, "y": 2,
    },
]

ZONE_IDS = [z["zone_id"] for z in ZONES]

# Gas sensor alarm thresholds (in % LEL - Lower Explosive Limit, a real industrial unit)
# Below 60% LEL = normal, 60-85% = elevated (sub-alarm), 85%+ = SCADA alarm fires
GAS_NORMAL_MAX = 60.0
GAS_ELEVATED_MAX = 85.0
GAS_ALARM_THRESHOLD = 85.0

# Temperature thresholds (Celsius) - relevant for Blast Furnace / Coke Oven zones
TEMP_NORMAL_MAX = 45.0
TEMP_ALARM_THRESHOLD = 65.0

# Zones where gas accumulation is physically plausible
GAS_MONITORED_ZONES = ["Z1", "Z2"]

# Permit types
PERMIT_TYPES = ["hot_work", "confined_space_entry", "electrical_isolation", "general_maintenance"]

# Shift definitions
SHIFTS = [
    {"shift_id": "A", "start_hour": 6, "end_hour": 14},
    {"shift_id": "B", "start_hour": 14, "end_hour": 22},
    {"shift_id": "C", "start_hour": 22, "end_hour": 6},
]
