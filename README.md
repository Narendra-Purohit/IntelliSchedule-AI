# 📅 IntelliSchedule-AI

> **An AI-powered academic scheduling and automated timetable generation platform.**

IntelliSchedule-AI transforms unstructured academic syllabi, classroom capacities, and faculty availability into conflict-free weekly schedules (Monday–Saturday) using constraint-based scheduling and Google Gemini document intelligence.

---

## 🏛️ System Architecture

```mermaid
flowchart TD
    Client["Web UI (Port 5500)"] --> Gateway["API Gateway (Port 8080)"]
    Gateway --> Auth["Auth Service (Port 8081)"]
    Gateway --> Timetable["Timetable Service (Port 8083)"]
    Gateway --> Report["Report Service (Port 8084)"]
    Gateway --> DocIntel["Document Intelligence (Port 8000 / 8002)"]
    Gateway --> Assistant["AI Assistant (Port 8001)"]
    DocIntel --> Gemini["Google Gemini"]
    Assistant --> Gemini
    Assistant --> Timetable
    Report --> Timetable
    Auth --> AuthDB[("MySQL: intellischedule_auth")]
    Timetable --> MainDB[("MySQL: intelligent_timetable")]
```

---

## 🚀 Microservices Overview

| Service | Technology | Port | Purpose |
| :--- | :--- | :--- | :--- |
| **Frontend** | Vanilla ES Modules, HTML/CSS (or Nginx) | `5500` | Role-based SPA (Dashboard, Master Timetable, Academic Setup, Document Intel, Reports, AI Chat) |
| **API Gateway** | Spring Cloud Gateway, Spring Security | `8080` | Unified routing, JWT verification, and CORS management |
| **Auth Service** | Spring Boot, Spring Security, JWT, JavaMail | `8081` | Registration, login, Google OAuth2 Sign-In, DB-persisted password reset (with optional SMTP) |
| **Timetable Service** | Spring Boot, Spring Data JPA | `8083` | Academic CRUD, cascade program deletion, document ingestion, constraint scorer & schedule generator |
| **Report Service** | Spring Boot, OpenPDF, Apache POI | `8084` | Export timetables, faculty workload, and room utilization to PDF/Excel + conflict audits |
| **Document Intelligence** | FastAPI, PyMuPDF, Tesseract, Google GenAI | `8000` | Extract programs, sections, rooms, time slots, subjects, and faculty from PDFs (up to 50 pages) |
| **AI Assistant** | FastAPI, Google GenAI | `8001` | Conversational schedule queries grounded in live timetable data |

---

## ✨ Key Features

- **One-Click PDF-to-Timetable Pipeline:** Upload a syllabus or timetable PDF in **Document Intel** → extract entities via PyMuPDF/OCR + Gemini → **Confirm & Save** persists programs, semesters, sections, rooms, 24h-normalized time slots, subjects, faculty, and section-specific allocations, then automatically runs the schedule generator.
- **Constraint-Aware Timetable Generator:**
  - Respects faculty availability, room capacity, and `THEORY` ↔ `CLASSROOM`/`LECTURE` & `LAB` ↔ `LAB` room types.
  - Schedules 2-hour `LAB` blocks in consecutive periods on the same day.
  - Balances classes evenly across **Monday–Saturday** and reserves **1:00–2:00** as a Lunch Break.
  - Supports atomic drag-and-drop slot swapping in **Master Timetable**.
- **Authentication & Recovery:**
  - JWT-based RBAC (`ADMIN`, `FACULTY`, `STUDENT`).
  - **Forgot / Reset Password** with DB-persisted expiring tokens and optional SMTP email delivery.
  - **Google Sign-In** (`GOOGLE_CLIENT_ID`).
- **Exports & Audits:** Styled PDF and Excel downloads for Master Timetable, Faculty Workload, and Room Utilization, plus real-time hard/soft constraint scoring.

---

## ⚙️ Configuration (`.env`)

Copy `.env.example` to `.env` and configure:

| Variable | Description | Default |
| :--- | :--- | :--- |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` | MySQL connection settings | `localhost:3306`, `intelligent_timetable` |
| `JWT_SECRET` | HMAC-SHA secret (32+ chars) shared by Auth & Gateway | — |
| `ADMIN_USERNAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Initial admin account bootstrapped on startup | `admin` / `Admin@12345` |
| `GEMINI_API_KEY`, `GEMINI_MODEL`, `GEMINI_FALLBACK_MODEL` | Google Gemini credentials and models | `gemini-2.5-flash` / `gemini-3.5-flash-lite` |
| `GOOGLE_CLIENT_ID` | *(Optional)* Google Cloud OAuth Client ID for Google Sign-In | *(disabled if blank)* |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_FROM` | *(Optional)* SMTP settings for password reset emails | *(dev token mode if blank)* |

---

## 🛠️ Running the Project

### Option 1: Docker Compose
```bash
cp .env.example .env
docker compose up -d --build
```

### Option 2: Local Development (Windows PowerShell / Linux/macOS)
Ensure MySQL is running with databases `intelligent_timetable` and `intellischedule_auth` (see `docker/mysql/init.sql`), Java 17+, and Python 3.11+ with `uvicorn`:

- **Windows:** `.\scripts\start-all.ps1`
- **Linux / macOS:** `./scripts/start-all.sh`

Open the web UI at **http://localhost:5500** (API Gateway at **http://localhost:8080**).

---

## ☁️ Cloud Deployment (Vercel + Render)

- **Frontend (Vercel):** Set Root Directory to `frontend` (configured via [vercel.json](frontend/vercel.json)) and point `<meta name="api-base">` in [index.html](frontend/index.html) to your Render API Gateway URL.
- **Backend & AI Services (Render):** Deploy all 6 services using [render.yaml](render.yaml).
- Full step-by-step instructions: [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).
