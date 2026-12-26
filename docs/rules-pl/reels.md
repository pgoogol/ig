---
paths:
  - "services/**"
  - "deploy/**"
---

# Reguły tylko dla reels

## Moduły

- `services/reels-domain` to czysta Java: modele, parsowanie, formatowanie,
  polityka ponowień i porty. Na classpathie nie ma Springa, Jacksona ani SDK
  żadnego dostawcy.
- `services/reels-service` to aplikacja Spring Boot i tu mieszkają wszystkie adaptery.

## Świat zewnętrzny tylko przez porty

| System | Port w `reels-domain` | Pakiet adaptera w `reels-service` |
|---|---|---|
| Instagram (yt-dlp) | `VideoDownloader` | `download` |
| Gemini | `ContentAnalyzer` | `analysis` |
| Telegram | `ResultSender` | `telegram` |

- Typy z SDK dostawcy nie wychodzą poza pakiet swojego adaptera.
- Zewnętrzny proces może uruchomić tylko pakiet `download`.
- Testy nie łączą się z Instagramem, Gemini ani Telegramem. Używaj fake'ów,
  WireMocka albo skryptu, który udaje yt-dlp.

## Pakiety w reels-service

| Pakiet | Zawartość |
|---|---|
| `api/<zasób>` | kontroler, mapper i DTO jednego zasobu, np. `api/reel` |
| `api` | tylko to, co wspólne dla wszystkich zasobów, np. `PageResponse` |
| `shared/exception` | wyjątki, kody błędów, `GlobalExceptionHandler`, `ErrorResponse` |
| `security` | filtry uwierzytelniania i ich właściwości |
| `common/<temat>` | kod techniczny wspólny dla serwisu, np. `common/tracing` |
| `config` | klasy `@Configuration` i nic więcej |

## Styl kodu z przeglądów

- **Żadnego złożonego warunku, streamu ani długiego wywołania w `if`.** Najpierw
  nadaj mu nazwę, jako zmiennej albo metodzie: `if (tooShort)`, `if (paused)`.
- **Nie zagnieżdżaj streamu w streamie.** Wewnętrzny przenieś do metody, której
  nazwa mówi, co powstaje.
- **Żadnego komentarza, który powtarza nazwę tego, co opisuje.** Pisz tylko o tym,
  czego kod nie powie: o powodzie, ograniczeniu, pułapce.
- W kontrakcie API każda odpowiedź z błędem ma własny przykład z kodem, który
  naprawdę zwraca.

## Dodawanie typu materiału

Lista typów będzie rosła. Nowy typ to: wartość w `ContentType` i w kontrakcie, jego
pola w schemacie analizy i w prompcie oraz formatter. Nie wymaga migracji bazy,
więc nie wpisuj listy typów do ograniczenia w tabeli.

## Uruchamianie yt-dlp

- Składaj komendę jako listę argumentów. Nigdy przez powłokę.
- Adres na Instagramie buduj ze sprawdzonego shortcode. Nigdy nie przekazuj
  tekstu od użytkownika.
- yt-dlp i jego zależności mają przypięte wersje z sumami kontrolnymi w
  `deploy/ytdlp/requirements.txt`. Zmieniaj `requirements.in`, potem wygeneruj plik.
- Nie commituj ciasteczek, pobranych filmów ani eksportu Meta.

## Co wymusza którą regułę

| Reguła | Narzędzie |
|---|---|
| brak Springa, Jacksona i SDK w domenie | `bannedDependencies` w `reels-domain`, `ArchitectureTest` |
| SDK i procesy tylko w swoim adapterze | `ArchitectureTest` |
| zawartość `config` i `shared/exception` | `ArchitectureTest` |
| przypięty yt-dlp | `pip --require-hashes` przy budowie obrazu |
| brak ciasteczek, filmów i eksportów | `.gitignore` |

To jest polska kopia reguł. Wersja obowiązująca, ładowana automatycznie, leży
w `.claude/rules/`. Zmieniasz regułę — zmieniasz w obu miejscach.
