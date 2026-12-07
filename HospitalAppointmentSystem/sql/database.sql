-- HAMS 2.0 MySQL 8 Database Creation Script
CREATE DATABASE IF NOT EXISTS hams_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE hams_db;
-- Execute schema.sql (or src/main/resources/db/schema.sql) after selecting hams_db.
-- Initial demo data is seeded automatically by DataSeeder on first application launch.
