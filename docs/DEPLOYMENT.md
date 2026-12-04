# Deploying IntelliSchedule-AI (Vercel + Render)

## 1. External MySQL Database
Provision a managed MySQL 8 instance (e.g. Aiven, Railway, or PlanetScale/RDS) and create the two schemas from `docker/mysql/init.sql`:
- `intelligent_timetable`
- `intellischedule_auth`

## 2. Backend & AI Services on Render
This repository includes a `render.yaml` Blueprint covering all 6 services:
1. `intellischedule-auth-service`
2. `intellischedule-timetable-service`
3. `intellischedule-report-service`
4. `intellischedule-document-intelligence`
5. `intellischedule-ai-assistant`
6. `intellischedule-api-gateway`

### Steps:
1. Connect the GitHub repository in Render → **New Blueprint Instance** (uses `render.yaml`).
2. Set `SPRING_DATASOURCE_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` (same 32+ char secret on `auth-service` and `api-gateway`), `ADMIN_PASSWORD`, and `GEMINI_API_KEY`.
3. Once the downstream services are live, set their `https://*.onrender.com` URLs on:
   - `intellischedule-api-gateway`: `SERVICES_AUTH_URL`, `SERVICES_TIMETABLE_URL`, `SERVICES_REPORT_URL`, `SERVICES_DOCINTEL_URL`, `SERVICES_ASSISTANT_URL`, and `CORS_ALLOWED_ORIGINS` (your Vercel URL).
   - `intellischedule-report-service`: `SERVICES_TIMETABLE_URL`.
   - `intellischedule-ai-assistant`: `TIMETABLE_SERVICE_URL`.
4. *(Optional)* Set `GOOGLE_CLIENT_ID` and `SMTP_HOST` / `SMTP_PORT` / `SMTP_USERNAME` / `SMTP_PASSWORD` / `SMTP_FROM` on `intellischedule-auth-service`.

## 3. Frontend on Vercel
1. In Vercel, import the GitHub repo and set **Root Directory** to `frontend` (uses `frontend/vercel.json`).
2. Before deploying (or in `frontend/index.html`), set `<meta name="api-base" content="https://<your-gateway>.onrender.com/api/v1">`.
3. Deploy — Vercel serves the static ES modules and connects to Render's `api-gateway`.
