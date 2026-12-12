# AI Resume Analyzer

A privacy-first, 100% locally running **AI Resume Analyzer** built with **React + Vite + Tailwind CSS**, **Java 17 + Spring Boot 3.5**, **PostgreSQL 16**, and **Ollama (`qwen3:4b`)**.

Upload PDF or DOCX resumes, extract structured text, evaluate candidate fit against an optional job description using a **deterministic, explainable 100-point ATS scoring engine**, and receive qualitative AI feedback locally—with zero cloud AI APIs and zero login barriers.

---

## Key Features

- **Direct Workspace Access** — Opens directly on the SaaS dashboard with no login, registration, or cloud account required.
- **PDF & DOCX Extraction** — Parses `.pdf` (Apache PDFBox) and `.docx` (Apache POI) resumes with MIME, extension, magic-byte, and 10 MB size validation.
- **Deterministic & Explainable ATS Score (0–100)** — Weighted scoring computed transparently in Java:
  - Skills Matching (`30%`)
  - Job Requirement Matching (`25%`)
  - Project Quality (`15%`)
  - Experience & Education (`10%`)
  - ATS Formatting (`10%`)
  - Content Quality (`10%`)
- **Local AI Feedback via Ollama (`qwen3:4b`)** — Generates executive summaries, strengths, weaknesses, projects/education/experience evaluations, and prioritized improvement suggestions locally at `http://localhost:11434`.
- **Graceful Fallback & Reliability** — Falls back cleanly to grounded deterministic feedback if Ollama is offline, times out, or returns invalid JSON, and prevents duplicate concurrent submissions (`409 Conflict`).
- **Analysis History & Dashboard** — Persists resumes, job descriptions, analyses, and recommendations in PostgreSQL via Flyway migrations (`V1`, `V2`).

---

## Architecture

```text
+----------------------------------+       HTTP / JSON       +--------------------------------------+
|   React + Vite + Tailwind CSS    | <---------------------> |   Spring Boot 3.5 (Java 17, :8081)   |
|   Dashboard / Analyze / History  |                         |   - PDFBox & POI Text Extraction     |
|   Port: 5173                     |                         |   - Deterministic ATS Scoring Engine |
+----------------------------------+                         |   - Global Exception & CORS Config   |
                                                             +------------------+-------------------+
                                                                                |
                                                        +-----------------------+-----------------------+
                                                        |                                               |
                                                        v                                               v
                                      +----------------------------------+            +----------------------------------+
                                      |   PostgreSQL 16 + Flyway         |            |   Local Ollama (:11434)          |
                                      |   resumes, job_descriptions,     |            |   Model: qwen3:4b                |
                                      |   resume_analysis,               |            |   100% Local Qualitative Review  |
                                      |   recommendations                |            +----------------------------------+
                                      +----------------------------------+
```

---

## Technology Stack

| Layer | Technologies |
| :--- | :--- |
| **Frontend** | React 19, Vite, Tailwind CSS, React Router, Lucide React |
| **Backend** | Java 17, Spring Boot 3.5.0, Spring Web, Spring Data JPA, Bean Validation |
| **Document Processing** | Apache PDFBox 3.0.4, Apache POI 5.4.0 |
| **Database & Migrations** | PostgreSQL 16, Flyway |
| **Local AI** | Ollama (`qwen3:4b`) |
| **Testing** | JUnit 5, Spring Boot Test (`MockMvc`), H2 (`MODE=PostgreSQL`) |

---

## Project Structure

```text
.
├── backend/
│   ├── .env.example
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   └── src/
│       ├── main/java/com/resumeanalyzer/
│       │   ├── analysis/        # ATS scoring, Ollama client, analysis service & API
│       │   ├── config/          # CORS & Ollama configuration properties
│       │   ├── dashboard/       # Dashboard summary API
│       │   ├── entity/          # JPA entities (Resume, JobDescription, ResumeAnalysis, Recommendation)
│       │   ├── exception/       # Global exception handler & API error responses
│       │   ├── health/          # /api/health connectivity checks (App, DB, Ollama)
│       │   ├── repository/      # Spring Data JPA repositories
│       │   └── resume/          # Multipart upload validation, PDFBox/POI extraction & API
│       ├── main/resources/
│       │   ├── application.yml
│       │   └── db/migration/    # Flyway SQL migrations (V1, V2)
│       └── test/                # Unit & MockMvc integration tests
└── frontend/
    ├── .env.example
    ├── package.json
    ├── vite.config.js
    └── src/
        ├── api/client.js        # REST API & upload progress client
        ├── components/          # Layout shell & shared AnalysisReport view
        └── pages/               # Dashboard, AnalyzeResume, AnalysisHistory
```

---

## API Overview

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/health` | Reports application, PostgreSQL, and Ollama (`qwen3:4b`) status |
| `GET` | `/api/dashboard/summary` | Returns total resumes, total analyses, and 5 most recent analyses |
| `POST` | `/api/resumes/upload` | Uploads a `.pdf` or `.docx` resume, extracts text, and persists metadata |
| `GET` | `/api/resumes` | Lists uploaded resumes |
| `GET` | `/api/resumes/{id}` | Retrieves a resume and its extracted text |
| `POST` | `/api/analyses` | Runs deterministic ATS scoring + local Ollama analysis and saves results |
| `GET` | `/api/analyses` | Lists all saved analysis reports |
| `GET` | `/api/analyses/{id}` | Retrieves a single analysis report with breakdown and recommendations |

---

## Local Setup Instructions

### Prerequisites

- **Java 17+**
- **Node.js 18+** & **npm**
- **PostgreSQL 16** (local installation or Docker)
- **Ollama** (optional for starting the app; required for local LLM feedback)

### 1. Configure PostgreSQL 16

Option A — **Using Docker**:

```bash
docker run --name resume-analyzer-db \
  -e POSTGRES_DB=resume_analyzer \
  -e POSTGRES_USER=postgres \
  -e POSTGRES_PASSWORD=your_postgres_password \
  -p 5432:5432 -d postgres:16
```

Option B — **Using a local PostgreSQL 16 installation**:

Create a database named `resume_analyzer` listening on `localhost:5432`. Flyway automatically runs `V1__create_initial_schema.sql` and `V2__add_analysis_details.sql` on backend startup.

### 2. Configure Ollama & Qwen 3 4B

1. Install Ollama from [ollama.com](https://ollama.com/download).
2. Pull the local model:

```bash
ollama pull qwen3:4b
```

3. Ensure Ollama is running on `http://localhost:11434` (`ollama serve`).

### 3. Configure Environment Variables

Copy the example environment files and fill in your local credentials (never commit `.env` files):

- `backend/.env.example` → configure `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `OLLAMA_BASE_URL`, `OLLAMA_MODEL`
- `frontend/.env.example` → configure `VITE_API_BASE_URL=http://localhost:8081`

### 4. Run the Backend (`:8081`)

**Windows (PowerShell):**

```powershell
cd backend
$env:DB_URL="jdbc:postgresql://localhost:5432/resume_analyzer"
$env:DB_USERNAME="postgres"
$env:DB_PASSWORD="your_postgres_password"
.\mvnw.cmd spring-boot:run
```

**macOS / Linux:**

```bash
cd backend
export DB_URL=jdbc:postgresql://localhost:5432/resume_analyzer
export DB_USERNAME=postgres
export DB_PASSWORD=your_postgres_password
./mvnw spring-boot:run
```

Verify backend health at `http://localhost:8081/api/health`.

### 5. Run the Frontend (`:5173`)

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173` in your browser.

---

## Testing & Verification

Run the backend unit & integration test suite (uses H2 in `PostgreSQL` mode with Flyway):

```bash
cd backend
.\mvnw.cmd test   # or ./mvnw test on macOS/Linux
```

Build the frontend for production:

```bash
cd frontend
npm run build
```

---

## Screenshots

> Add screenshots of your local deployment to `docs/screenshots/` before pushing to GitHub:

| View | Preview |
| :--- | :--- |
| **Dashboard Overview** | `![Dashboard](docs/screenshots/dashboard.png)` |
| **Analyze Resume & ATS Report** | `![Analyze Resume](docs/screenshots/analyze-resume.png)` |
| **Analysis History** | `![Analysis History](docs/screenshots/analysis-history.png)` |
