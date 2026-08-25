# MusicMatch Working Notes

This file is local-only and must not be committed. It applies to the entire monorepo.

## Repository

- `BackMusicMatch` is the Spring Boot backend.
- `FrontMusicMatch` is the Angular frontend.
- Use Java 25 and Spring Boot 4.1.1 for the backend.
- Use the latest stable Angular version with npm for the frontend.
- Keep secrets in the ignored backend `.env`; use `.env.example` for variable names.
- The database follows the JPA model with `ddl-auto=update`; do not introduce Flyway unless explicitly requested.
- This program is entirely local until explicitly stated otherwise. Do not insist on production hosting, multi-instance deployment, or cloud-storage migration while that remains true.
- For local image uploads, the backend will store files in a configurable directory such as `uploads/profile-images`, while the database stores only a URL such as `/media/profile-images/{uuid}.webp`. This is suitable for development and an initial installation, but must be migrated to Cloudinary or S3-compatible storage before deploying multiple instances.

## Product

- The public product name is MusicMatch.
- The application matches people primarily through musical interests.
- Spotify is the primary authentication method; local registration and login are also supported.
- Spotify catalog data are mandatory before a user can access matching. Local accounts must link Spotify first.
- MVP scope: registration, musical profile, match preferences, matches, and chat.

## Visual Direction

- Use a soft red as the warm accent.
- Use a more intense violet for emphasis and active states.
- Use dark blue for structure and bright blue for interactive highlights.
- Keep the interface responsive and accessible on mobile and desktop.

## Angular Structure

- `core`: authentication, route guards, HTTP interceptor, error handling, runtime configuration, and API services.
- `shared`: reusable UI primitives, form controls, feedback states, and layout pieces.
- `features/auth`: Spotify login, local authentication, and account bootstrap.
- `features/onboarding`: personal profile, artists, genres, and match preferences.
- `features/matching`: discovery, match details, and match actions.
- `features/chat`: chat list, conversation view, and STOMP connection.
- `features/profile`: profile editing and account settings.
- `features/safety`: report, block, and unblock flows.

## Integration Rules

- Angular consumes MusicMatch endpoints, not Spotify directly.
- Never expose Spotify client secrets or backend secrets to the browser.
- Spotify authenticates the account; MusicMatch owns the local profile and issues its own JWT.
- Send the MusicMatch JWT in the STOMP `CONNECT` frame; authorize chat destinations by membership.
- Keep API models typed and aligned with backend DTOs.
- Treat loading, empty, validation, authorization, and connection-error states as first-class UI states.
- Backend changes required by a frontend view must remain minimal and directly tied to that view.

## Spotify Decisions

- Use `/v1/me` and `/v1/me/top/artists?limit=50&time_range=long_term` through the backend.
- Do not request `user-follow-read` in the MVP.
- Do not use `/v1/me/following` or recommendation genre seeds in the MVP.
- Never link a Spotify account to a local account only because email addresses match.

## Matching Decisions

- The initial score uses artists only.
- Artist order and rank are not used in the initial score.
- Compatibility is the symmetric percentage of shared artists over the distinct combined artists.
- Exclude the current user from generated candidates in the backend.
- A generated match creates the listing; the user may initiate the conversation or block the match.

## Plan De Trabajo

- Stages 1 through 3 are complete.
- Current iteration: stages 4 and 5, plus only necessary fixes discovered while implementing them.
- Stage 4: complete onboarding, synchronize the profile, create preferences, and select the initial avatar/photo source.
- Stage 5: generate and list matches, show complete match profiles, and provide conversation/block actions.
- Later: rebuild chat with a real message model, profile/safety completion, and final quality pass.

## Workflow Rules

- Do not add tests until the final stage or explicit instruction.
- All existing tests remain commented out and paused until explicit instruction.
- Do not add test runners, test helpers, test scripts, or persistent manual-test utilities.
- Validate current work manually and remove any temporary manual-test artifacts before finishing.
- Do not add or update documentation until the final stage or explicit instruction, except this monorepo `AGENTS.md` when workflow instructions require it.
- Prefer small, explicit changes. Do not implement later-stage backend work preemptively.
