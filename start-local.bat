@echo off
REM Starts the full TrustGraph AI stack with Docker Compose (Windows).
REM Generates .env with random local-demo secrets on first run.
cd /d "%~dp0"
if not exist .env (
  echo Creating .env with freshly generated demo secrets...
  powershell -NoProfile -Command ^
    "$r={param($n) -join ((48..57+65..90+97..122) | Get-Random -Count $n | ForEach-Object {[char]$_})};" ^
    "$c=Get-Content .env.example -Raw;" ^
    "$pw='Td'+(& $r 12)+'x7';" ^
    "$c=$c.Replace('CHANGE_ME_root_password',(& $r 24)).Replace('CHANGE_ME_db_password',(& $r 24)).Replace('CHANGE_ME_at_least_32_bytes_random_string_0000',(& $r 48)).Replace('CHANGE_ME_otp_hmac_secret',(& $r 32)).Replace('CHANGE_ME_internal_service_key',(& $r 32));" ^
    "$c=$c.Replace('COOKIE_SECURE=true','COOKIE_SECURE=false').Replace('SEED_ENABLED=false','SEED_ENABLED=true').Replace('SEED_DEMO_PASSWORD=','SEED_DEMO_PASSWORD='+$pw).Replace('DEV_OTP_ENDPOINT_ENABLED=false','DEV_OTP_ENDPOINT_ENABLED=true').Replace('SWAGGER_ENABLED=false','SWAGGER_ENABLED=true');" ^
    "Set-Content -Path .env -Value $c -NoNewline; Write-Host ('Demo account password (development only): '+$pw)"
)
where docker >nul 2>nul || (echo Docker Desktop is required. See README for the non-Docker setup. & exit /b 1)
docker compose up --build -d
echo.
echo Frontend    : http://localhost:5173
echo Spring Boot : http://localhost:8080
findstr /b /c:"SWAGGER_ENABLED=true" .env >nul && (echo Swagger UI  : http://localhost:8080/swagger-ui/index.html) || (echo Swagger UI  : disabled; set SWAGGER_ENABLED=true for local development)
echo AI service  : http://localhost:8000
findstr /b /c:"SWAGGER_ENABLED=true" .env >nul && (echo AI docs     : http://localhost:8000/docs) || (echo AI docs     : disabled; set SWAGGER_ENABLED=true for local development)
for /f "tokens=2 delims==" %%P in ('findstr /b "MYSQL_HOST_PORT=" .env') do echo MySQL       : localhost:%%P
echo Demo password is the SEED_DEMO_PASSWORD value in .env
