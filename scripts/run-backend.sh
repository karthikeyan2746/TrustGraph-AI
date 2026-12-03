#!/usr/bin/env bash
# Run Spring Boot without Docker. Requires Java 17+, Maven 3.9+ and a running MySQL 8 (database "trustgraph").
# Set DB_PASSWORD, JWT_SECRET, OTP_SECRET and AI_INTERNAL_API_KEY first.
set -euo pipefail
cd "$(dirname "$0")/../backend"
export SEED_ENABLED="${SEED_ENABLED:-false}" SEED_DEMO_PASSWORD="${SEED_DEMO_PASSWORD:-}" DEV_OTP_ENDPOINT_ENABLED="${DEV_OTP_ENDPOINT_ENABLED:-false}"
exec mvn -q spring-boot:run
