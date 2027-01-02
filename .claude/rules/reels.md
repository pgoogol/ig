---
paths:
  - "services/**"
  - "deploy/**"
  - "e2e/**"
  - "extension/**"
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
| Instagram (share links) | `ShareLinkResolver` | `ingest/instagram` |
| Gemini | `ContentAnalyzer` | `analysis/gemini` |
| Telegram | `NotificationSender` | `telegram` |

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
| `analysis` | analysis worker, saving the outcome |
| `analysis/gemini` | everything that knows about Gemini; depends only on the domain |
| `notification` | notification worker and what the chat has not heard yet |
| `telegram` | the bot: its replies, notes in HTML, calls to the Bot API |
| `ingest` | the only way into the queue, shared by the bot, REST and imports |
| `ingest/instagram` | asks Instagram where a share link leads; depends only on the domain |
| `reel` | the reel, its queue and repositories |
| `shared/exception` | `AppException`, error codes, `GlobalExceptionHandler`, `ErrorResponse` |
| `shared/tracing` | request identifier for logs and error responses |
| `security` | how a request proves who sent it: the token, the password and their settings |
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

## Any topic, one note

A reel can be about anything, and a recipe is only one of the topics. Every note has the
same shape: title, summary, sections, missing information, tags. The model picks the
sections, so a workout gets exercises and a trip gets places and costs.

- No class, field, schema property or layout may serve a single topic. When notes on one
  topic come out poor, improve the prompt in words that fit the others too.
- `type` is plain text named by the model. It sees the types of earlier reels and reuses
  one that fits. No list of types exists in the code, the contract or the database.
- Take examples in tests, in the contract and in the prompt from different topics.

## Which tests need the database

| What you check | Test |
|---|---|
| token, validation, error format | `@WebMvcTest`, no Docker |
| pure logic | plain unit test, no Spring |
| SQL, locks, constraints, transactions, the whole path through REST | `@IntegrationTest` |
| a screen and its requests | Vitest with MSW, next to the component |
| the Chrome extension | Vitest with MSW and a made-up Instagram page, in `extension/` |
| whether the browser, Caddy, the service and the database fit together | Playwright in `e2e/` |

Playwright starts its own Compose project and removes it afterwards, volumes included. Never
point it at the everyday project, because that one holds real notes.

## Two ways in

- The `Authorization` header chooses the way. A request with it is checked by its token and
  never reaches a session. A request without it needs the session cookie and, when it changes
  something, the CSRF token too. A new endpoint works both ways at once.
- Only logging in creates a session. A refused request must not leave one behind, so the
  request cache stays off.
- There is one password, and the application knows only its BCrypt hash. The hash contains
  `$`, so Compose reads `.env` with `format: raw`. Write values there without quotes and
  without a comment on the same line.
- Tomcat saves sessions in `/data/sessions` at the very end of closing, so a restart logs nobody
  out. Two phases of `timeout-per-shutdown-phase` come before that, and everything has to fit in
  `stop_grace_period` from Compose, because a killed process saves nothing.
- Caddy is the only thing visible in the home network. Actuator stays behind it.

## Links

- Copying a link in the Instagram app gives `/share/<code>`, and that code is not the code of the
  reel. Instagram answers such an address with a redirect to the reel, also without a login.
- `ShareLinkResolver` swaps these links in the text before `ShortcodeParser` reads it. The parser
  stays pure and never asks anyone. A link that Instagram says nothing about stays as it was, so
  it ends like any text without a reel.
- Only the bot and `POST /reels` need it. An export and the extension give plain addresses.
- The code of a reel has to be known before its row is created, because it tells whether the
  service already has that reel.

## Search

- The database computes `reel.search_text` from the note, the caption and the author. A new
  field of the note becomes searchable only through a migration.
- The text and the query both go through `plain_text`. Replacing that function does not
  recompute the rows that exist, so the same migration has to add the column again.

## Import

- The browser reads the Instagram export and sends only the chosen links to `POST /imports`.
  The archive weighs hundreds of megabytes and holds private messages, so it never leaves the
  device.
- Labels in the export are in the language of the account, so the reader goes by structure:
  only a link to a post has `href`, and a collection starts with its name. Text is UTF-8
  written as one character per byte.
- An import adds only reels the service does not know. It leaves the others alone, failed ones
  too, or every import would bring back all the deleted reels.
- `source` says where a reel came from and never changes. `backlog` says that nobody waits for it,
  so it goes last and counts towards the daily limit. Sending its link clears that.
- `daily-import-limit` is checked at the download, and through it covers the analysis. New
  links share the Gemini quota, so keep the limit below it.

## Chrome extension

- One click on its icon does everything: it sends the open reel or syncs the open list of
  saved posts. Nothing reaches Instagram's page before the click, so the extension asks for no
  standing access to that site.
- Its token, `REELS_EXTENSION_TOKEN`, may add reels and check itself. Whatever reads anything
  stays closed to it.
- Functions from `page.ts` run on Instagram's page, and the browser moves only their text
  there. None may use an import or a constant from outside its own body.
- On a list of saved posts only the icon on a tile tells a reel from a photo. Its label is in
  the language of the page, and the address of a reel may say `/p/` as well.
- Instagram keeps only the tiles near the screen, so scroll one screen at a time and read after
  every step. `role="progressbar"` at the bottom means that there is more to load.
- A sync stops at twenty reels in a row that the service knows, counted with `dryRun`, and then
  sends everything in one request. Long scrolling looks like a bot and puts the account at risk.
- When Instagram changes its page, check these facts on the real one. Read only the structure
  and never copy names, codes or pictures from it into the repository.

## Running yt-dlp

- Build the command as a list of arguments. Never go through a shell.
- Build the Instagram address from a validated shortcode. Never pass user text.
- Pin yt-dlp and its dependencies with hashes in `deploy/ytdlp/requirements.txt`.
  Edit `requirements.in`, then regenerate the file.
- A child process gets only the variables listed in `ProcessRunner`. Our token and
  database password never reach it.
- Kill only a process that is still running. On Linux `destroyForcibly()` closes the
  streams of a finished one too, and a loaded machine may still be reading them.
- yt-dlp reports the cause only as text. After every version bump compare its
  messages with `YtDlpErrorClassifierTest`.
- CI runs the application with `REELS_SCHEDULING_ENABLED=false`.
- Never commit cookies, downloaded videos or the Meta export.

## Asking Gemini

- The prompt and the response schema live in `llm/reel-analysis/<version>/`. The version
  is saved with every note. Once users have notes made with it, change the prompt by
  adding a new directory.
- The instruction and the schema are constant. What differs between reels, the caption, the
  collection and the types used so far, goes next to the video as JSON, and the
  instruction calls it data. Never paste a caption into the instruction.
- In the schema every field is required. A missing value is `null`, never a missing
  field. Field names match the records in `reels-domain`.
- A field removed from `Note` or renamed has to change in the saved notes as well, in a migration.
  Hibernate refuses a note with a field it does not know, and the tests start with an empty
  database, so they stay green. Try the upgrade on a database with old notes.
- Every question deletes its video from Google, also after an error, and sets
  `store=false`.
- The SDK makes one attempt and only the queue retries. A refused request counts towards
  the daily limit too, and on the free tier that was 20 a day for `gemini-helium`.
- Do not trust the documented error codes. The daily and the per-minute limit share one
  code and differ only in the message. Check a new case against the real API.
- Set no `temperature` or `top_p`. Current models ignore them.
- Tests check the code, not the answers. After changing the model, the prompt or the
  schema, try them on real reels from several topics, including one where nobody speaks.
- `.dockerignore` leaves out every `.md` file, so nothing the application reads may have
  that extension.

## Talking to Telegram

- The bot talks to one chat, `TELEGRAM_CHAT_ID`. Everyone else is dropped without a reply.
- Run one copy at a time. With two, Telegram refuses them in turn with `409` and each takes the
  reels the other is working on. Stop the application in Compose before you start it on the host.
- Call the Bot API directly through `RestClient` and read only the fields we use. The
  `telegrambots` library parses whole messages, and one new kind of content stops it.
- A message refused with `400` or `403` is finished, because the next attempt would end the
  same way. After any other error the client stays silent for half a minute.
- Send a note as escaped HTML in parts of up to 4096 characters, and everything else as plain
  text, because error reasons contain any characters. Not `sendRichMessage`: Telegram Web
  shows such messages as unsupported.
- The application closes only after the current wait for messages, up to 5 seconds. Docker
  Desktop kills a container after 3, so keep `stop_grace_period` in Compose. A killed send
  means the same note twice.
- The address of every request contains the token. Never log it, also as a part of an
  exception.
- `reel.chat_id` is the chat that waits for the result. It disappears after sending, and the
  same link sent again brings it back.
- One outage, one alarm. A pause renewed for the same reason stays silent, and the first
  successful step ends the outage. The reason has to read the same every time, so it carries no
  durations and no counters.
- When the next attempt is a day away, the chat hears about it once. The same link sent again
  tries at once, and a reel whose video is already on the disk starts from the analysis.

## Workers

- A worker has three steps and no rules of its own: claim a reel, call the port, save
  the outcome. The outcome service decides what happens after a failure.
- **One outcome type per reaction.** Causes that end the same way share a type and
  differ only in `reason`. The same reaction has the same name in both steps.
- One retry schedule per step, in `WorkerStep`, and one pause length for all of them.
  `ReelQueue` applies both, so an outcome service only chooses the reaction. Add another
  only after the first one has failed on real reels.
- No failure may keep one reel at the head of the queue forever. A reel returns without
  using an attempt only when the cause lies outside it: network, proxy, disk, settings,
  a daily limit, an overloaded service.
- **A step that left no outcome is a failed attempt too**, whether a restart, the database or a
  refused note cut it short. A step has one worker, which saves one reel before it claims the
  next, so a reel still in progress at that moment was interrupted. Do not add a second way to
  handle this.
- Ask the table before you keep a list in memory. The three latest downloads show
  whether Instagram blocks us, also after a restart. Look at the status of a reel and not at
  the time of its next attempt, because the analysis sets that one as well.
- All `@Scheduled` methods share `taskScheduler`. Keep its pool larger than the number
  of tasks, or a long download stops the rest.

## What enforces what

| Rule | Tool |
|---|---|
| no Spring, Jackson or SDK in the domain | `bannedDependencies` in `reels-domain`, `ArchitectureTest` |
| SDKs, HTTP calls and processes only in their adapter | `ArchitectureTest` |
| `download/ytdlp`, `analysis/gemini` and `ingest/instagram` depend only on the domain | `ArchitectureTest` |
| the response schema has the fields of the domain records | `AnalysisPromptTest` |
| content of `config`, `shared` and `shared/exception` | `ArchitectureTest` |
| one exception class | `ArchitectureTest` |
| pinned yt-dlp | `pip --require-hashes` in the image build |
| no cookies, videos or exports | `.gitignore` |
