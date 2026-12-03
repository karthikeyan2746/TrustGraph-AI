#!/usr/bin/env bash
# Starts the full TrustGraph AI stack with Docker Compose.
# Generates a .env with random local-demo secrets on first run (never committed).
set -euo pipefail
cd "$(dirname "$0")"

rand() { openssl rand -base64 "$1" 2>/dev/null | tr -dc 'A-Za-z0-9' | head -c "$2"; }

if [ ! -f .env ]; then
  echo "Creating .env with freshly generated demo secrets..."
  DEMO_PW="Td$(rand 24 12)x7"
  sed -e "s|CHANGE_ME_root_password|$(rand 32 24)|" \
      -e "s|CHANGE_ME_db_password|$(rand 32 24)|" \
      -e "s|CHANGE_ME_at_least_32_bytes_random_string_0000|$(rand 64 48)|" \
      -e "s|CHANGE_ME_otp_hmac_secret|$(rand 48 32)|" \
      -e "s|CHANGE_ME_internal_service_key|$(rand 48 32)|" \
      -e "s|COOKIE_SECURE=true|COOKIE_SECURE=false|" \
      -e "s|SEED_ENABLED=false|SEED_ENABLED=true|" \
      -e "s|SEED_DEMO_PASSWORD=|SEED_DEMO_PASSWORD=${DEMO_PW}|" \
      -e "s|DEV_OTP_ENDPOINT_ENABLED=false|DEV_OTP_ENDPOINT_ENABLED=true|" \
      -e "s|SWAGGER_ENABLED=false|SWAGGER_ENABLED=true|" .env.example > .env
  echo "Demo account password (development only): ${DEMO_PW}"
fi

command -v docker >/dev/null || { echo "Docker is required. See README for the non-Docker setup."; exit 1; }
docker compose up --build -d
echo
echo "Frontend      : http://localhost:5173"
echo "Spring Boot   : http://localhost:8080"
if grep -q '^SWAGGER_ENABLED=true$' .env; then
  echo "Swagger UI    : http://localhost:8080/swagger-ui/index.html"
else
  echo "Swagger UI    : disabled (set SWAGGER_ENABLED=true for local development)"
fi
echo "AI service    : http://localhost:8000"
if grep -q '^SWAGGER_ENABLED=true$' .env; then
  echo "AI docs       : http://localhost:8000/docs"
else
  echo "AI docs       : disabled (set SWAGGER_ENABLED=true for local development)"
fi
echo "MySQL         : localhost:$(grep '^MYSQL_HOST_PORT=' .env | cut -d= -f2)"
echo "Demo password : $(grep '^SEED_DEMO_PASSWORD=' .env | cut -d= -f2)  (accounts: admin@ analyst@ alice@ bob@ ... trustgraph.demo)"
echo "Logs          : docker compose logs -f backend"
