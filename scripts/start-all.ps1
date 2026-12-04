# IntelliSchedule Local Launcher for Windows
$RootDir = Split-Path -Parent $PSScriptRoot
$EnvFile = Join-Path $RootDir ".env"

if (Test-Path $EnvFile) {
    Get-Content $EnvFile | ForEach-Object {
        $line = $_.Trim()
        if ($line -and -not $line.StartsWith("#") -and $line.Contains("=")) {
            $parts = $line -split "=", 2
            $key = $parts[0].Trim()
            $val = $parts[1].Trim().Trim('"')
            [Environment]::SetEnvironmentVariable($key, $val, "Process")
        }
    }
    Write-Host "Loaded environment from .env" -ForegroundColor DarkGray
}

Write-Host "Starting IntelliSchedule-AI Microservices..." -ForegroundColor Cyan

# 1. AI Services
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$RootDir\ai-services\document-intelligence'; uvicorn main:app --port 8000 --reload"
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$RootDir\ai-services\ai-assistant'; uvicorn main:app --port 8001 --reload"

# 2. Backend Services
$services = @("auth-service", "timetable-service", "report-service", "api-gateway")
foreach ($s in $services) {
    Write-Host "Starting $s..." -ForegroundColor Green
    Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$RootDir\backend\services\$s'; .\mvnw.cmd spring-boot:run"
}

# 3. Frontend Static Server
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$RootDir\frontend'; python -m http.server 5500"

Write-Host "All services initiated! Frontend: http://localhost:5500 | Gateway: http://localhost:8080" -ForegroundColor Yellow
