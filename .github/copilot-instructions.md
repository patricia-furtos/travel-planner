# TravelPlanner — Project Architecture & Coding Rules

## General
- This is a university full-stack project that we must be able to explain clearly and represent in UML class diagrams.
- Keep code simple, readable, and consistent. Do NOT over-engineer, introduce unnecessary abstractions, or refactor unrelated files.
- Keep all UI text and error messages in Romanian.

## Backend (Java 21, Spring Boot, PostgreSQL/Supabase)
- Strictly follow the layered architecture: `controller -> service -> repository -> model`.
- Controllers only handle HTTP requests/responses and extract the authenticated user ID from the verified Supabase `Jwt` token (never trust a client-supplied user ID).
- All business logic and validation belong in `@Service` classes.
- Always use DTOs (`record` types in `dto/`) for API request/response payloads; never expose JPA `@Entity` classes directly.
- Every trip-scoped endpoint must verify that the authenticated user is a member of the trip (`tripMemberRepository.existsByTrip_IdAndUser_Id`).
- Follow the existing `ItineraryItem` feature as the reference pattern for new CRUD features (e.g., Checklist, Polls).
- Write focused JUnit + Mockito unit tests in `src/test/java/.../service/` for new service logic.

## Frontend (Next.js App Router, TypeScript, Tailwind CSS)
- Keep all API calls and shared TypeScript types in `frontend/lib/backend-api.ts`. Do not duplicate type definitions.
- Put feature-level UI sections (like `trip-budget.tsx`) in `frontend/components/` instead of bloating `app/trips/[id]/trip-details-page.tsx`.
- Reuse the existing styling conventions (slate palette, rounded-2xl cards, clear error/status banners).
- Do not modify unrelated tabs or pages when implementing a new feature.