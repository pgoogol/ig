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
- A domain class cannot carry `@Component`, because Spring is not on its classpath.
  To make it a bean, add it to `@Import` in `DomainConfig`.

## Outside world only through ports

| System | Port in `reels-domain` | Adapter package in `reels-service` |
|---|---|---|
| Instagram (yt-dlp) | `VideoDownloader` | `download/ytdlp` |
| Gemini | `ContentAnalyzer` | `analysis` |
| Telegram | `ResultSender` | `telegram` |

- Provider SDK types never leave their adapter package.
- Only the `download/ytdlp` package may start an external process.
- Tests never reach Instagram, Gemini or Telegram. Use fakes, WireMock or a stub
  script that pretends to be yt-dlp.

## Packages of reels-service

| Package | Contents |
|---|---|
| `api/<resource>` | controller, mapper and DTOs of one resource, e.g. `api/reel` |
| `api` | only what every resource shares, e.g. `PageResponse` |
| `download` | download worker, saving the outcome |
| `download/ytdlp` | everything that knows about yt-dlp; depends only on the domain |
| `shared/exception` | `AppException`, error codes, `GlobalExceptionHandler`, `ErrorResponse` |
| `shared/tracing` | request identifier for logs and error responses |
| `security` | authentication filters and their properties |
| `config` | `@Configuration` classes and nothing else |

There is no `common` next to `shared`: two names for the same thing leave every new
class with a coin toss. `shared` depends on no other package of the service.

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

Types live in the `content_type` table. In Java and in the contract a type is a plain
string holding a code from that table, never an enum. A new type is a new row in a
Flyway migration. Write code for it only when it has fields of its own, as a recipe
does; every other type uses the common result and the common formatter.

## Which tests need the database

| What you check | Test |
|---|---|
| token, validation, error format | `@WebMvcTest`, no Docker |
| pure logic | plain unit test, no Spring |
| SQL, locks, constraints, transactions, the whole path through REST | `@IntegrationTest` |

## Running yt-dlp

- Build the command as a list of arguments. Never go through a shell.
- Build the Instagram address from a validated shortcode. Never pass user text.
- Pin yt-dlp and its dependencies with hashes in `deploy/ytdlp/requirements.txt`.
  Edit `requirements.in`, then regenerate the file.
- A child process gets only the variables listed in `ProcessRunner`. Our token and
  database password never reach it.
- yt-dlp reports the cause only as text. After every version bump compare its
  messages with `YtDlpErrorClassifierTest`.
- CI runs the application with `REELS_SCHEDULING_ENABLED=false`.
- Never commit cookies, downloaded videos or the Meta export.

## Workers

- A worker has three steps and no rules of its own: claim a reel, call the port, save
  the outcome. The outcome service decides what happens after a failure.
- **One result type per reaction.** Causes that end the same way share a type and
  differ only in `reason`.
- One retry schedule and one pause length per worker. Add another only after the first
  one has failed on real reels.
- No failure may keep one reel at the head of the queue forever. A reel returns without
  using an attempt only when the cause lies outside it: network, proxy, disk, settings.
- Ask the table before you keep a list in memory. The three latest downloads show
  whether Instagram blocks us, also after a restart.
- All `@Scheduled` methods share `taskScheduler`. Keep its pool larger than the number
  of tasks, or a long download stops the rest.

## What enforces what

| Rule | Tool |
|---|---|
| no Spring, Jackson or SDK in the domain | `bannedDependencies` in `reels-domain`, `ArchitectureTest` |
| SDKs and processes only in their adapter | `ArchitectureTest` |
| `download/ytdlp` depends only on the domain | `ArchitectureTest` |
| content of `config`, `shared` and `shared/exception` | `ArchitectureTest` |
| one exception class | `ArchitectureTest` |
| content type only from the dictionary | foreign key in `reel` |
| pinned yt-dlp | `pip --require-hashes` in the image build |
| no cookies, videos or exports | `.gitignore` |
