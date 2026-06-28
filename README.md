# Industrial Safety Intelligence Platform

**ET AI Hackathon 2026 — Problem Statement 1: AI-Powered Industrial Safety Intelligence for Zero-Harm Operations**

Scope: **Compound Risk Detection Engine** + **Digital Permit Intelligence Agent**

---

## The problem

India recorded over 6,500 fatal workplace accidents in FY2023 (DGFASLI). In January 2025, eight
workers died at Visakhapatnam Steel Plant when entrapped gases exploded in a coke oven battery —
despite functioning gas detectors, permit-to-work controls, and SCADA. The data existed. No
intelligence layer connected it to a decision in time.

This platform addresses that gap: it correlates signals across gas sensors, permit-to-work logs,
and maintenance records to detect **compound risk** — conditions that no single sensor would flag
alone — and evaluates permits before and during issuance to intervene before risk escalates.

## Validated results

Computed against a 30-day synthetic plant dataset (51,846 sensor readings, 65 permits including
5 seeded ground-truth compound-risk scenarios):

| Metric | Result |
|---|---|
| Compound engine recall | **5 / 5 (100%)** |
| Single-sensor baseline detection | **0 / 5 (0%)** |
| False positives | **0** |
| Average lead time before incident window closed | **177 minutes (~3 hours)** |

See [`docs/detailed_document.pdf`](docs/detailed_document.pdf) for the full methodology and results.

## Architecture

```
Python intelligence layer  →  MySQL  →  Spring Boot API + WebSocket  →  React dashboard
(data generation, rule       (zones,     (REST, JWT auth, live           (control-room UI,
 engine, permit agent)        events,     permit evaluation)              live risk feed,
                               verdicts)                                   permit panel)
```

See [`docs/architecture_diagram.png`](docs/architecture_diagram.png) for the full diagram.

## Project structure

```
risk-engine/        Python core: synthetic data generator, compound risk engine,
                     permit intelligence agent. Run this first — it produces the
                     validated dataset everything else builds on.
backend/             Spring Boot API (Java 21, Spring Boot 3.3, MySQL, JWT, WebSocket)
frontend/            React + Vite control-room dashboard
docs/                Architecture diagram, detailed technical document (PDF)
```

## Running it

### 1. Generate the validated dataset (Python)

```bash
cd risk-engine/data
pip install pandas faker --break-system-packages
python3 generate_synthetic_data.py

cd ../engine
python3 compound_risk_engine.py
python3 permit_intelligence_agent.py
```

This produces all CSVs in `risk-engine/output/`, including `risk_events.csv` and
`detection_scoring.csv` — the ground-truth validated results.

### 2. Backend (Spring Boot)

Requires Java 21 and Maven, and a running MySQL instance.

```bash
cd backend
mysql -u root -p < schema.sql          # create the database and tables
mvn spring-boot:run
```

Set environment variables (or edit `application.properties` directly) for your DB credentials:
`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`. On first run, the app
auto-seeds the database from the CSVs in `risk-engine/output/` (see `app.seed.data-dir`).

API runs on `http://localhost:8080`.

### 3. Frontend (React)

```bash
cd frontend
npm install
cp .env.example .env     # adjust if your backend runs elsewhere
npm run dev
```

Dashboard runs on `http://localhost:5173`.

## What the dashboard shows

- **Plant zone grid** — live risk status across the 6-zone plant layout, color-coded by current
  highest unacknowledged risk score per zone.
- **Risk event feed** — every compound risk event detected, with a plain-language explanation of
  which signals combined to trigger it.
- **Sensor trend chart** — gas % LEL over time for the selected zone, with elevated/alarm reference
  lines, so you can see a sub-alarm trend visually.
- **Permit Intelligence panel** — submit a new permit request and get a live APPROVE / FLAG / BLOCK
  verdict with reasoning and recommended controls.
- **Impact metrics bar** — the headline recall / lead-time numbers, computed live from the
  database rather than hardcoded.

## Technology stack

| Layer | Technology |
|---|---|
| Intelligence / data generation | Python 3.12, pandas, Faker |
| Backend | Spring Boot 3.3, Spring Security (JWT), Spring Data JPA, WebSocket (STOMP) |
| Database | MySQL 8 |
| Frontend | React 19 (Vite), Recharts, STOMP.js / SockJS |

## License

Built for ET AI Hackathon 2026. Not licensed for production industrial deployment without further
safety validation and integration testing against real plant systems.
