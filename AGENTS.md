# MusicMatch Working Notes

This file is local-only and must not be committed. It applies to the entire monorepo.

## Current State

- Stages 1 through 8 of the development plan are implemented.
- The backend and frontend contracts are aligned for authentication, onboarding, matching, chat, profile and safety flows.
- The project supports local development and production builds. Images use configurable local filesystem storage; this is not a multi-instance storage solution.
- The database uses the JPA model with `ddl-auto=update`. Do not introduce Flyway unless explicitly requested.

## Repository

- `BackMusicMatch` is the Spring Boot backend.
- `FrontMusicMatch` is the Angular frontend.
- Backend: Java 25 and Spring Boot 4.1.1.
- Frontend: Angular 21 with npm.
- Secrets stay in the ignored backend `.env`; variable names belong in `.env.example`.
- The public product name is MusicMatch.

## Functional State

- Spotify OAuth creates or recovers a MusicMatch user and synchronizes up to 50 long-term top artists plus the genres returned by those artists.
- Local registration creates the account without a token. The user logs in separately and then links Spotify from onboarding.
- Matching is unavailable until the account has a linked Spotify profile and active preferences.
- Matching uses the symmetric Jaccard percentage of distinct artists. Artist rank is not used.
- Match generation is a `POST` operation and avoids existing pairs in either direction.
- Chat has a paginated REST history, authenticated STOMP messaging, reconnection, optimistic sending, reports and blocking.
- Profile supports editing, Spotify linking, external image URLs, local image uploads, preferences, blocked users, unblocking, account deactivation and email reactivation.
- Account reactivation uses a single-use expiring token sent through the configured Gmail SMTP transport.

## Backend Contracts

- `POST /users/register` returns `201` with `{ "userId": number }` and does not authenticate.
- `POST /users/login` returns the MusicMatch JWT and user ID.
- `POST /users/spotify/link` starts authenticated Spotify linking for a local account.
- `GET /chats/users/{userId}` returns the paginated conversation inbox.
- `GET /chats/{chatId}/messages?page=0&size=30` returns the latest history page in chronological display order.
- STOMP clients send the JWT in the `CONNECT` `Authorization` header.
- STOMP clients send `{ "content": "..." }` to `/app/send/{chatId}` and receive message DTOs at `/topic/chat/{chatId}`.
- STOMP history requests use `/app/history/{chatId}` and receive pages at `/user/queue/history`.
- `POST /reported-messages` receives `{ "messageId": number, "reason": string }`; the backend derives the reporter, author and chat.
- Local photos are uploaded as multipart data to `POST /users/{userId}/photo` and exposed as controlled `/media/profile-images/{uuid}.ext` URLs.
- Remote photos are stored as validated `http` or `https` references.
- API and security errors use the common error DTO when they are returned through HTTP.

## Angular Structure

- `core`: authentication, session, route guards, HTTP interceptor, typed API clients, runtime configuration and STOMP client.
- `shared`: reusable branding and common visual pieces.
- `features/auth`: landing, local registration/login and Spotify callback.
- `features/onboarding`: Spotify linking, profile bootstrap and match preferences.
- `features/matching`: discovery, match details and match actions.
- `features/chat`: conversation inbox, paginated history, STOMP conversation view, reports and blocking.
- `features/profile`: profile editing, preferences, avatar, Spotify, blocked users and deactivation.

## Integration Rules

- Angular consumes MusicMatch endpoints, never Spotify directly.
- Never expose Spotify client secrets, SMTP credentials or backend secrets to the browser.
- Spotify authenticates the account; MusicMatch owns the local profile and JWT.
- Authorize chat destinations by membership and require the JWT in the STOMP `CONNECT` frame.
- Keep API models typed and aligned with backend DTOs.
- Treat loading, empty, validation, authorization, connection-error and reauthentication states as first-class UI states.
- Backend changes required by a frontend view must remain minimal and directly tied to that view.

## Spotify Decisions

- The backend uses Spotify profile data and `/v1/me/top/artists?limit=50&time_range=long_term`.
- The requested scopes are `user-read-private`, `user-read-email` and `user-top-read`.
- Artist genres are synchronized for profile display but are not part of the initial compatibility formula.
- Do not request `user-follow-read` in the current scope.
- Never link a Spotify account to a local account only because email addresses match.

## Matching Decisions

- The initial score uses artists only.
- Artist order and rank are not used.
- Compatibility is the symmetric percentage of shared artists over the distinct combined artists.
- Exclude the current user from generated candidates.
- A generated match creates the listing and its chat.
- Closing a match disables its chat. Blocking also records the blocked user and disables the match and chat.

## Quality Workflow

- Backend verification: `mvnw.cmd verify` on Windows or `./mvnw verify` on Unix-like systems.
- Frontend unit/component verification: `npm test`.
- Frontend production build: `npm run build`.
- Browser E2E verification: `npm run e2e`; Playwright uses simulated API responses and does not require Spotify, SMTP or MySQL.
- Tests and documentation are allowed in the final quality stage or when explicitly requested.
- Do not commit secrets, generated build output, Playwright reports or temporary manual-test artifacts.
- Prefer small, explicit changes and do not implement future-scope behavior preemptively.

## Out Of Scope / Maybe Later

- Spotify followed artists and the `user-follow-read` scope.
- Spotify recommendation genre seeds.
- Multiple Spotify periods beyond the current long-term source.
- Ranking or positional weights in compatibility.
- Genres as a compatibility signal.
- Capture date and source period in the user-artist relation.
- A richer matching formula and advanced candidate exclusions.
- Durable object storage for images when the application needs multiple instances.
