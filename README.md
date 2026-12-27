# TradeIQ — AI-Powered Universal Trading Journal

Trade journal to record trades and learn from mistakes throughout a trader's journey.

Modular monolith trading journal built with Spring Boot, React + TypeScript, and PostgreSQL (`pgvector`).

## Repository Structure

```text
TradeIQ/
├── backend/         # Spring Boot 3.5.x REST API (com.tradeiq)
├── frontend/        # React + TypeScript + Vite + Tailwind CSS UI
├── mt5-connector/   # MetaTrader 5 EA / Python connector (Phase 2)
├── infrastructure/  # Deployment & CI/CD configs (Phase 6)
├── docs/            # Architecture & API docs
├── docker-compose.yml
└── README.md
```

## Local Setup (Phase 1)

1. Copy `.env.example` to `.env` and update credentials if needed.
2. Start PostgreSQL via Docker Compose (or use your local PostgreSQL 17/18 instance with database `tradeiq` and user `tradeiq_user`):
   ```bash
   docker compose up -d
   ```
3. Run the backend:
   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```
   To use the persistent local H2 database instead of PostgreSQL, set `SPRING_PROFILES_ACTIVE=local` in the root `.env`; the backend loads that setting and listens on port 8081.
4. Run the frontend:
   ```bash
   cd frontend
   npm install
   npm run dev
   ```

Trade analytics use realized net P&L (`profit - commission + swap`). Win rate is wins divided by wins plus losses; breakeven trades are excluded from that denominator.

## Google Sign-In

1. In Firebase Console, enable **Authentication → Sign-in method → Google** and register a Firebase Web App.
2. Copy `frontend/.env.example` to `frontend/.env` and fill in the Web App's API key, auth domain, project ID, and app ID.
3. Keep the Firebase Admin service-account JSON outside the repository. Set `FIREBASE_ADMIN_ENABLED=true` in the root `.env`. In the PowerShell window used to start the backend, set the credential path as an environment variable:
   ```powershell
   $env:GOOGLE_APPLICATION_CREDENTIALS = "C:\path\to\serviceAccountKey.json"
   Set-Location backend
   .\mvnw.cmd spring-boot:run
   ```
4. Restart the frontend and backend. Google sign-in creates a TradeIQ account on first use or signs into the matching account, then uses the existing TradeIQ access-token and refresh-cookie flow for protected features.

The service-account key is backend-only; never put it in `frontend/.env`, source control, or the browser bundle. The Firebase Web App settings are separate from the Admin service-account JSON.
