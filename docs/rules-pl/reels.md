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
| przypięty yt-dlp | `pip --require-hashes` przy budowie obrazu |
| brak ciasteczek, filmów i eksportów | `.gitignore` |

To jest polska kopia reguł. Wersja obowiązująca, ładowana automatycznie, leży
w `.claude/rules/`. Zmieniasz regułę — zmieniasz w obu miejscach.
