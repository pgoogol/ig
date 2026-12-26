---
paths:
  - "services/**"
  - "deploy/**"
---

# Rules specific to reels

## Modules

- `services/reels-domain` is plain Java: models, parsing, formatting, retry policy
  and ports. No Spring, no Jackson, no SDK of any provider on its classpath.
- `services/reels-service` is the Spring Boot application and holds every adapter.

## Outside world only through ports

| System | Port in `reels-domain` | Adapter package in `reels-service` |
|---|---|---|
| Instagram (yt-dlp) | `VideoDownloader` | `download` |
| Gemini | `ContentAnalyzer` | `analysis` |
| Telegram | `ResultSender` | `telegram` |

- Provider SDK types never leave their adapter package.
- Only the `download` package may start an external process.
- Tests never reach Instagram, Gemini or Telegram. Use fakes, WireMock or a stub
  script that pretends to be yt-dlp.

## Packages of reels-service

| Package | Contents |
|---|---|
| `api/<resource>` | controller, mapper and DTOs of one resource, e.g. `api/reel` |
| `api` | only what every resource shares, e.g. `PageResponse` |
| `shared/exception` | exceptions, error codes, `GlobalExceptionHandler`, `ErrorResponse` |
| `security` | authentication filters and their properties |
| `common/<topic>` | technical code shared by the service, e.g. `common/tracing` |
| `config` | `@Configuration` classes and nothing else |

## Code style from reviews

- **No compound condition, stream or long call inside `if`.** Give it a name first,
  as a variable or a method: `if (tooShort)`, `if (paused)`.
- **Never nest a stream in a stream.** Move the inner one to a method that says what
  it produces.
- **No comment that repeats the name of what it describes.** Write one only for what
  the code cannot say: a reason, a limit, a trap.
- In the API contract every error response has its own example with the code it
  really returns.

## Adding a content type

The list of types will grow. A new one means: a value in `ContentType` and in the
contract, its fields in the analysis schema and prompt, and a formatter. It needs no
database migration, so do not put the list of types into a constraint.

## Running yt-dlp

- Build the command as a list of arguments. Never go through a shell.
- Build the Instagram address from a validated shortcode. Never pass user text.
- Pin yt-dlp and its dependencies with hashes in `deploy/ytdlp/requirements.txt`.
  Edit `requirements.in`, then regenerate the file.
- Never commit cookies, downloaded videos or the Meta export.

## What enforces what

| Rule | Tool |
|---|---|
| no Spring, Jackson or SDK in the domain | `bannedDependencies` in `reels-domain`, `ArchitectureTest` |
| SDKs and processes only in their adapter | `ArchitectureTest` |
| content of `config` and `shared/exception` | `ArchitectureTest` |
| pinned yt-dlp | `pip --require-hashes` in the image build |
| no cookies, videos or exports | `.gitignore` |
