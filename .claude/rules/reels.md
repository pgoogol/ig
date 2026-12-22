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
| pinned yt-dlp | `pip --require-hashes` in the image build |
| no cookies, videos or exports | `.gitignore` |
