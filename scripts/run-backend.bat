@echo off
REM Requires Java 17+, Maven, MySQL 8, DB_PASSWORD, JWT_SECRET, OTP_SECRET and AI_INTERNAL_API_KEY.
cd /d "%~dp0\..\backend"
if "%SEED_ENABLED%"=="" set SEED_ENABLED=false
if "%DEV_OTP_ENDPOINT_ENABLED%"=="" set DEV_OTP_ENDPOINT_ENABLED=false
mvn -q spring-boot:run
