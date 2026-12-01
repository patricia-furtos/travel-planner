# 🌍 TravelPlanner — Collaborative Group Trip & Budget Manager

A full-stack web application designed for planning group vacations, building day-by-day itineraries, and splitting shared expenses effortlessly.

## ✨ Key Features

- **Trip Collaboration & Invites:** Create trips and invite friends via unique invite codes or links (Airbnb-style access).
- **Day-by-Day Itinerary:** Organize activities, locations, and schedules with interactive map integration.
- **Group Budget Sharing (Splitwise-like):** Track shared expenses, automatically convert foreign currencies, and calculate simplified debt settlements ("who owes whom").
- **Group Decision Polls:** Vote on accommodations, restaurants, and activities.
- **Shared Checklist & Documents:** Collaborative packing lists and storage for flight/accommodation tickets.

## 🛠️ Tech Stack

- **Frontend:** Next.js (App Router), TypeScript, Tailwind CSS, shadcn/ui
- **Backend:** Java 21, Spring Boot, Spring Data JPA (Hibernate)
- **Database & Auth:** PostgreSQL (Supabase), Supabase Auth & Storage
## 🚀 Local Setup Instructions

### Prerequisites
- **Java 21** (JDK 21)
- **Node.js 18+**
- A **Supabase** project (for PostgreSQL database & authentication)

## 📂 Project Structure
```text
travel-planner/
├── backend/    # Java Spring Boot REST API
└── frontend/   # Next.js TypeScript Web Application

### 1. Clone the repository
```bash
git clone [https://github.com/USERNAME/travel-planner.git](https://github.com/USERNAME/travel-planner.git)
cd travel-planner
```

### 2. Backend Setup (Spring Boot)
1. Navigate to the backend resources folder:
   ```bash
   cd backend/src/main/resources
   ```
2. Copy `application.properties.example` to `application.properties`:
   ```bash
   cp application.properties.example application.properties
   ```
3. Open `application.properties` and replace `PAROLA_TA_AICI` with your Supabase database password.
4. Configure the Supabase project URL in `application.properties`:
   ```properties
   supabase.url=https://your-project.supabase.co
   ```
   The backend uses this URL to validate Supabase access tokens and resolve the project's signing keys.
   If the Supabase project still uses legacy HS256 tokens, configure `SUPABASE_JWT_SECRET` as a backend-only environment variable; do not expose it to the frontend.
5. Run the Spring Boot application (`BackendApplication.java`) — the API will start on `http://localhost:8080`.

### 3. Frontend Setup (Next.js)
1. Navigate to the frontend folder and install dependencies:
   ```bash
   cd frontend
   npm install
   ```
2. Create a `.env.local` file in the `frontend/` directory and add your Supabase credentials:
   ```env
   NEXT_PUBLIC_SUPABASE_URL=your_supabase_project_url
   NEXT_PUBLIC_SUPABASE_ANON_KEY=your_supabase_publishable_key
   NEXT_PUBLIC_BACKEND_URL=http://localhost:8080
   ```
3. Start the development server:
   ```bash
   npm run dev
   ```
4. Open `http://localhost:3000` in your browser.

## Trips & Invites API

The dashboard uses the signed-in Supabase session to call the backend. Requests to trip endpoints must include the Supabase access token as a bearer token; the backend derives the user ID from the verified token rather than trusting a client-supplied ID.

- `GET /api/trips` — list trips for the signed-in user.
- `POST /api/trips` — create a trip with `name` and optional `destination`, `startDate`, `endDate`, and ISO 4217 `baseCurrency` (defaults to `EUR`). The response includes its generated `inviteCode`.
- `POST /api/trips/join` — join a trip with `{ "inviteCode": "..." }`.
- `GET /api/trips/{tripId}` — return trip details and members (trip members only).
- `GET /api/trips/{tripId}/itinerary` — list itinerary items by date and start time.
- `POST /api/trips/{tripId}/itinerary` — add an item with `title`, ISO `dayDate`, optional `startTime`, `description`, `location`, and `category`.
- `PATCH /api/trips/{tripId}/itinerary/{itemId}/toggle` — toggle an item's completion state.
- `DELETE /api/trips/{tripId}/itinerary/{itemId}` — delete an item.
- `GET /api/trips/{tripId}/budget` — get member balances, recorded expenses, and a simplified settlement plan.
- `POST /api/trips/{tripId}/expenses` — add `{ "description": "...", "amount": 42.50, "currency": "USD" }`. The signed-in member is recorded as payer; the expense is split equally among trip members when it is added.

The trip owner is automatically added as a member. Invite codes are case-insensitive, and joining a trip the user already belongs to is safe to repeat.
Expense totals are converted to the trip's base currency using the latest available Frankfurter exchange rate. The original amount, conversion rate, and rate date are stored with each expense so historical totals remain stable. Settlement suggestions net all recorded shared expenses and do not record actual repayments.

---

## 👥 Authors

- **Patricia Fürtös** — Full-Stack Development
- **Alexandru-Florin Dipșan** — Full-Stack Development
