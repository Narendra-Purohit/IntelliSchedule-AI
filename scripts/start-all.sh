#!/usr/bin/env bash
set -euo pipefail

echo "Starting IntelliSchedule-AI Microservices..."

(cd ai-services/document-intelligence && uvicorn main:app --port 8000 --reload) &
(cd ai-services/ai-assistant && uvicorn main:app --port 8001 --reload) &

for s in api-gateway auth-service timetable-service report-service; do
  echo "Starting $s..."
  (cd "backend/services/$s" && ./mvnw spring-boot:run) &
done

(cd frontend && python3 -m http.server 5500) &

echo "All services initiated! Frontend: http://localhost:5500 | Gateway: http://localhost:8080"
wait
