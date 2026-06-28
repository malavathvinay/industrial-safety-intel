-- =====================================================================
-- Industrial Safety Intelligence Platform - Database Schema
-- ET AI Hackathon 2026 - Problem Statement 1
-- =====================================================================

CREATE DATABASE IF NOT EXISTS industrial_safety_intel;
USE industrial_safety_intel;

-- ---------------------------------------------------------------------
-- Users (auth) - JWT-based, same pattern as VoteSecure
-- ---------------------------------------------------------------------
CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    role ENUM('SAFETY_OFFICER', 'SUPERVISOR', 'ADMIN') NOT NULL DEFAULT 'SUPERVISOR',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- ---------------------------------------------------------------------
-- Plant zones
-- ---------------------------------------------------------------------
CREATE TABLE zones (
    zone_id VARCHAR(10) PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    hazard_class VARCHAR(50) NOT NULL,
    grid_x INT NOT NULL,
    grid_y INT NOT NULL
);

-- ---------------------------------------------------------------------
-- Sensor readings (gas + temperature time series)
-- ---------------------------------------------------------------------
CREATE TABLE sensor_readings (
    reading_id VARCHAR(40) PRIMARY KEY,
    zone_id VARCHAR(10) NOT NULL,
    reading_timestamp DATETIME NOT NULL,
    gas_pct_lel DECIMAL(5,2) NOT NULL,
    temperature_c DECIMAL(5,2) NOT NULL,
    gas_alarm_fired BOOLEAN NOT NULL DEFAULT FALSE,
    temp_alarm_fired BOOLEAN NOT NULL DEFAULT FALSE,
    FOREIGN KEY (zone_id) REFERENCES zones(zone_id),
    INDEX idx_zone_time (zone_id, reading_timestamp)
);

-- ---------------------------------------------------------------------
-- Permits (permit-to-work records)
-- ---------------------------------------------------------------------
CREATE TABLE permits (
    permit_id VARCHAR(40) PRIMARY KEY,
    zone_id VARCHAR(10) NOT NULL,
    permit_type ENUM('hot_work', 'confined_space_entry', 'electrical_isolation', 'general_maintenance') NOT NULL,
    issued_at DATETIME NOT NULL,
    valid_until DATETIME NOT NULL,
    issued_by VARCHAR(150),
    status ENUM('pending', 'approved', 'flagged', 'blocked', 'closed', 'revoked') NOT NULL DEFAULT 'pending',
    is_seeded_scenario BOOLEAN DEFAULT FALSE,
    scenario_id VARCHAR(20),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (zone_id) REFERENCES zones(zone_id),
    INDEX idx_zone_window (zone_id, issued_at, valid_until)
);

-- ---------------------------------------------------------------------
-- Maintenance logs
-- ---------------------------------------------------------------------
CREATE TABLE maintenance_logs (
    maintenance_id VARCHAR(40) PRIMARY KEY,
    zone_id VARCHAR(10) NOT NULL,
    activity VARCHAR(255) NOT NULL,
    started_at DATETIME NOT NULL,
    completed_at DATETIME NOT NULL,
    technician VARCHAR(150),
    is_seeded_scenario BOOLEAN DEFAULT FALSE,
    scenario_id VARCHAR(20),
    FOREIGN KEY (zone_id) REFERENCES zones(zone_id),
    INDEX idx_zone_time (zone_id, started_at)
);

-- ---------------------------------------------------------------------
-- Shift logs
-- ---------------------------------------------------------------------
CREATE TABLE shift_logs (
    shift_log_id VARCHAR(40) PRIMARY KEY,
    shift_id VARCHAR(5) NOT NULL,
    log_date DATE NOT NULL,
    supervisor VARCHAR(150),
    headcount INT,
    handover_notes TEXT
);

-- ---------------------------------------------------------------------
-- Risk events - output of the Compound Risk Detection Engine
-- ---------------------------------------------------------------------
CREATE TABLE risk_events (
    risk_event_id VARCHAR(40) PRIMARY KEY,
    rule_code VARCHAR(60) NOT NULL,
    zone_id VARCHAR(10) NOT NULL,
    permit_id VARCHAR(80),
    scenario_id VARCHAR(20),
    detected_at DATETIME NOT NULL,
    incident_window_start DATETIME,
    incident_window_end DATETIME,
    max_gas_pct DECIMAL(5,2),
    maintenance_correlated BOOLEAN DEFAULT FALSE,
    risk_score INT NOT NULL,
    explanation TEXT NOT NULL,
    acknowledged BOOLEAN DEFAULT FALSE,
    acknowledged_by BIGINT,
    acknowledged_at TIMESTAMP NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (zone_id) REFERENCES zones(zone_id),
    FOREIGN KEY (acknowledged_by) REFERENCES users(id),
    INDEX idx_zone_detected (zone_id, detected_at),
    INDEX idx_risk_score (risk_score)
);

-- ---------------------------------------------------------------------
-- Permit verdicts - output of the Digital Permit Intelligence Agent
-- ---------------------------------------------------------------------
CREATE TABLE permit_verdicts (
    verdict_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    permit_id VARCHAR(40),
    evaluation_mode ENUM('pre_issuance_gate_check', 'continuous_monitoring') NOT NULL,
    zone_id VARCHAR(10) NOT NULL,
    permit_type VARCHAR(50) NOT NULL,
    evaluated_at DATETIME NOT NULL,
    verdict ENUM('APPROVE', 'FLAG', 'BLOCK') NOT NULL,
    risk_score INT NOT NULL,
    explanation TEXT NOT NULL,
    recommended_controls TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (permit_id) REFERENCES permits(permit_id),
    FOREIGN KEY (zone_id) REFERENCES zones(zone_id),
    INDEX idx_permit (permit_id)
);

-- ---------------------------------------------------------------------
-- Detection scoring - ground truth vs detected (for the "impact model" slide)
-- ---------------------------------------------------------------------
CREATE TABLE detection_scoring (
    scenario_id VARCHAR(20) PRIMARY KEY,
    zone_id VARCHAR(10) NOT NULL,
    description TEXT,
    detected_by_compound_engine BOOLEAN,
    detected_by_single_sensor_baseline BOOLEAN,
    first_detection_at DATETIME,
    lead_time_minutes DECIMAL(8,2),
    FOREIGN KEY (zone_id) REFERENCES zones(zone_id)
);
