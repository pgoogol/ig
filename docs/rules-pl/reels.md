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
- Klasa domeny nie może nosić `@Component`, bo na jej classpathie nie ma Springa.
  Żeby była beanem, dopisz ją do `@Import` w `DomainConfig`.

## Świat zewnętrzny tylko przez porty

| System | Port w `reels-domain` | Pakiet adaptera w `reels-service` |
|---|---|---|
| Instagram (yt-dlp) | `VideoDownloader` | `download/ytdlp` |
| Gemini | `ContentAnalyzer` | `analysis` |
| Telegram | `ResultSender` | `telegram` |

- Typy z SDK dostawcy nie wychodzą poza pakiet swojego adaptera.
- Zewnętrzny proces może uruchomić tylko pakiet `download/ytdlp`.
- Testy nie łączą się z Instagramem, Gemini ani Telegramem. Używaj fake'ów,
  WireMocka albo skryptu, który udaje yt-dlp.

## Pakiety w reels-service

| Pakiet | Zawartość |
|---|---|
| `api/<zasób>` | kontroler, mapper i DTO jednego zasobu, np. `api/reel` |
| `api` | tylko to, co wspólne dla wszystkich zasobów, np. `PageResponse` |
| `download` | worker pobierania, zapis wyniku |
| `download/ytdlp` | wszystko, co wie o yt-dlp; zależy tylko od domeny |
| `shared/exception` | `AppException`, kody błędów, `GlobalExceptionHandler`, `ErrorResponse` |
| `shared/tracing` | identyfikator żądania do logów i odpowiedzi z błędem |
| `security` | filtry uwierzytelniania i ich właściwości |
| `config` | klasy `@Configuration` i nic więcej |

Obok `shared` nie ma pakietu `common`: przy dwóch nazwach na to samo miejsce każdej
nowej klasy jest kwestią przypadku. `shared` nie zależy od żadnego innego pakietu
serwisu.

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

Typy leżą w tabeli `content_type`. W Javie i w kontrakcie typ to zwykły tekst z kodem
z tej tabeli, nigdy enum. Nowy typ to nowy wiersz w migracji Flyway. Kod dopisujesz
tylko wtedy, gdy typ ma własne pola, tak jak przepis. Pozostałe korzystają ze
wspólnego wyniku i wspólnego formattera.

## Które testy potrzebują bazy

| Co sprawdzasz | Test |
|---|---|
| token, walidacja, format błędu | `@WebMvcTest`, bez Dockera |
| czysta logika | zwykły test jednostkowy, bez Springa |
| SQL, blokady, ograniczenia, transakcje, cała ścieżka przez REST | `@IntegrationTest` |

## Uruchamianie yt-dlp

- Składaj komendę jako listę argumentów. Nigdy przez powłokę.
- Adres na Instagramie buduj ze sprawdzonego shortcode. Nigdy nie przekazuj
  tekstu od użytkownika.
- yt-dlp i jego zależności mają przypięte wersje z sumami kontrolnymi w
  `deploy/ytdlp/requirements.txt`. Zmieniaj `requirements.in`, potem wygeneruj plik.
- Proces potomny dostaje tylko zmienne wypisane w `ProcessRunner`. Nasz token i hasło
  bazy nigdy do niego nie trafiają.
- yt-dlp podaje przyczynę tylko w tekście. Po każdej zmianie wersji porównaj jego
  komunikaty z `YtDlpErrorClassifierTest`.
- CI uruchamia aplikację z `REELS_SCHEDULING_ENABLED=false`.
- Nie commituj ciasteczek, pobranych filmów ani eksportu Meta.

## Workery

- Worker ma trzy kroki i żadnych własnych reguł: bierze rolkę, woła port, zapisuje
  wynik. O tym, co dzieje się po niepowodzeniu, decyduje serwis zapisujący wynik.
- **Jeden typ wyniku na jedną reakcję.** Przyczyny, które kończą się tak samo, mają
  wspólny typ i różnią się tylko polem `reason`.
- Jeden harmonogram ponowień i jedna długość przerwy na worker. Następne dodaj dopiero
  wtedy, gdy pierwsze zawiodą na prawdziwych rolkach.
- Żadne niepowodzenie nie może trzymać jednej rolki na początku kolejki bez końca. Rolka
  wraca bez straty próby tylko wtedy, gdy przyczyna leży poza nią: sieć, proxy, dysk,
  ustawienia.
- Zanim zaczniesz pamiętać listę w aplikacji, zapytaj tabelę. Trzy ostatnie pobrania
  pokazują, czy Instagram nas blokuje, także po restarcie.
- Wszystkie metody `@Scheduled` korzystają z `taskScheduler`. Jego pula musi być większa
  niż liczba zadań, inaczej długie pobieranie zatrzyma pozostałe.

## Co wymusza którą regułę

| Reguła | Narzędzie |
|---|---|
| brak Springa, Jacksona i SDK w domenie | `bannedDependencies` w `reels-domain`, `ArchitectureTest` |
| SDK i procesy tylko w swoim adapterze | `ArchitectureTest` |
| `download/ytdlp` zależy tylko od domeny | `ArchitectureTest` |
| zawartość `config`, `shared` i `shared/exception` | `ArchitectureTest` |
| jedna klasa wyjątku | `ArchitectureTest` |
| typ materiału tylko ze słownika | klucz obcy w `reel` |
| przypięty yt-dlp | `pip --require-hashes` przy budowie obrazu |
| brak ciasteczek, filmów i eksportów | `.gitignore` |

To jest polska kopia reguł. Wersja obowiązująca, ładowana automatycznie, leży
w `.claude/rules/`. Zmieniasz regułę — zmieniasz w obu miejscach.
