# Pipeline rolek z IG: aplikacja na Oracle z yt-dlp i widokiem webowym

## Context

Wysyłasz botowi link do rolki i po kilku minutach dostajesz notatkę po polsku. Rolka może być o czymkolwiek, a przepis to tylko jeden z tematów. Budujemy część 1 z dokumentu (Spring Boot, PostgreSQL, Gemini, Telegram) i dokładamy widok webowy. Docelowo aplikacja działa na Oracle Cloud za 0 zł. Część 2 (AWS) zostaje odłożona.

Ten plan zastępuje twój plan z 6 grudnia. Jeden etap to jedna gałąź i jeden PR, a po każdym PR czekam na twój merge.

## Decyzje

| Temat | Decyzja | Powód |
|---|---|---|
| Pobieranie | yt-dlp z dodatkiem `curl-cffi`, bez konta na Instagramie | Bez opłat. Publiczne rolki działają bez logowania od poprawki z 28.06.2026 |
| Kolejka | PostgreSQL, bez Kafki | Potrzebujesz ponowień po 2 h i pierwszeństwa bota przed importem, a Kafka nie ma ani jednego, ani drugiego. Status i tak leży w tabeli. Broker domyślnie bierze 1 GB pamięci |
| Kiedy Kafka | Gdy wynik ma odbierać kilka serwisów, np. `kitchen-service` z archona | Wtedy dokładamy jedno zdarzenie „rolka przeanalizowana", kolejka zostaje w bazie |
| Reguły | Kopia z `D:\projects\archon` | `CLAUDE.md`, `.claude/rules/` i `docs/rules-pl/` bez plików o Kafce i WebFlux |
| Układ katalogów | Jak w archonie: `services/`, `apps/web`, `contracts/`, `deploy/` | Reguły działają na te ścieżki bez zmian, a serwis da się później przenieść do archona |
| Widok | React i Vite według reguł frontu archona | Poprzednio proponowałem Thymeleaf, ale to się z nimi kłóci |
| Wersje | Najnowsze stabilne, bez wersji beta | Szczegóły niżej |

## Wersje

Stan z 22.12.2026. Na początku każdego etapu sprawdzam je ponownie, a Dependabot co tydzień otwiera PR-y z nowymi (Maven, npm, Docker, GitHub Actions, yt-dlp).

| Obszar | Wersje |
|---|---|
| Java i build | Java 25 LTS, Maven 3.10.3, Spring Boot 4.2.1, springdoc 3.3.1, Lombok 1.18.48, MapStruct 1.7.0, Resilience4j 2.4.0 |
| Dane i integracje | PostgreSQL 19, yt-dlp 2026.12.12, `google-genai` 2.12.0 |
| Testy | Testcontainers 2.0.5, WireMock 3.13.3, ArchUnit 1.5.1, JaCoCo 0.8.16, Spotless 3.12.0 |
| Front | Node 26 LTS, pnpm 12, React 19.3, Vite 8.4, TypeScript 7.1, TanStack Query 5, Zod 4, Vitest 5, Playwright 1.66 |

- Dla Javy i Node biorę najnowszy LTS. Java 27 jest nowsza, ale nie jest wydaniem LTS i szybko straci poprawki.
- Gdy dwie najnowsze wersje nie działają razem, biorę najwyższą zgodną i piszę o tym w PR.
- W skopiowanych regułach zmieniam „Java 21" na 25 i obraz `postgres:16-alpine` na 19.

## Główne ryzyko: Instagram i adresy Oracle

Instagram zwykle odsyła do logowania anonimowy ruch z centrów danych, więc yt-dlp wprost z Oracle prawdopodobnie nie zadziała. Do etapu 7 aplikacja działa u ciebie w domu, więc to ryzyko nie wstrzymuje etapów 1–6. Skrypt do sprawdzenia Oracle dostajesz już w etapie 0. Uruchom go wcześnie, bo zły wynik zmienia decyzję o yt-dlp. Kolejność prób:

1. **Wprost z Oracle.** Jeśli działa, nic nie dokładamy.
2. **Przez domowe łącze.** Na Oracle dochodzi kontener Tailscale z proxy SOCKS5, a urządzenie w domu działa jako exit node. Tylko yt-dlp używa tego wyjścia (`--proxy`). Gdy urządzenie jest wyłączone, rolki czekają w kolejce, a bot, analiza i widok działają dalej.
3. **Jeśli zawiodą obie drogi,** wracam do ciebie z decyzją. Zapasowe wyjście to aktor Apify `instagram-data-api/instagram-video-downloader` za ok. 0,0066 $ od rolki.

Drugi koszt tej drogi: Instagram może na jakiś czas ograniczyć niezalogowany ruch z twojego domowego IP. Dlatego pobieramy najwyżej jedną rolkę na minutę i robimy przerwę, gdy Instagram nie odda trzech różnych rolek z rzędu.

## Struktura

```
CLAUDE.md, pom.xml, mvnw, lombok.config, .env.example
.claude/rules/, docs/rules-pl/, docs/plans/PLAN.md
contracts/openapi/reels.yaml
services/reels-domain/    com.pgoogol.reels.domain   czysta Java
  model  ingest  download  analysis  notification  render  retry  port
services/reels-service/   com.pgoogol.reels          Spring Boot
  reel  ingest  download  analysis  notification  telegram  security  config
  api/<zasób>  shared/<temat>
apps/web/                 React, src/features/reels (etap 5)
libs/ts/api-client/       typy z kontraktu (etap 5)
e2e/                      testy w przeglądarce (etap 5)
deploy/compose/           środowisko lokalne
deploy/oracle/            serwer (etap 7)
deploy/ytdlp/             requirements.txt, probe.sh
extension/                rozszerzenie Chrome (etap 8)
```

Porty w domenie: `ShareLinkResolver`, `VideoDownloader`, `ContentAnalyzer`, `NotificationSender`. Wyniki kroków to typy `sealed`, zgodnie z regułami archona.

**Do przeniesienia z archona** (`D:\projects\archon`):
- `pom.xml`: wtyczki, Surefire i Failsafe po tagu `integration`, JaCoCo 80% dla `*Service`, Spotless, enforcer
- `.github/workflows/ci.yml`: JDK 25, kontrola wersji w POM-ach, gitleaks
- z `services/music-service`: `ApiCallGuard`, `AppException`, `ErrorCodes`, `GlobalExceptionHandler`, `TestcontainersConfiguration`, `ArchitectureTest`, `OpenApiContractTest`, `Dockerfile`
- z `apps/web`: `shell/`, `shared/`, `eslint.config.js`, `vite.config.ts`

## Droga rolki

Tak działa serwis dzisiaj. Etapy niżej mówią, skąd się to wzięło.

`NEW` (czeka na pobranie) → `DOWNLOADING` → `DOWNLOADED` (czeka na analizę) → `ANALYZING` → `ANALYZED` (notatka gotowa)

Pobieranie i analiza to dwa kroki, każdy z jednym workerem. Worker bierze z kolejki jedną rolkę, woła port i zapisuje wynik:

| Wynik kroku | Co dalej |
|---|---|
| udany | rolka idzie dalej, a trwająca awaria się kończy |
| `Transient` | nieudana próba. Następna jest po 5 min, 1 h i 24 h, a w analizie po 1 min, 10 min i 1 h. Czwarta nieudana daje `FAILED` |
| żaden, bo krok przerwał np. restart | to samo co `Transient` |
| `Unavailable` | od razu `FAILED` |
| `Outage` | rolka nie traci próby, a cały krok staje na 30 min |

Trzy różne rolki z rzędu, których nie udało się pobrać, wyglądają na blokadę Instagrama i też zatrzymują pobieranie.

- **Link skopiowany w aplikacji Instagrama** (`/share/…`) ma inny kod niż rolka. Serwis pyta Instagram, dokąd prowadzi, i dalej używa zwykłego adresu.
- **Kolejność:** najpierw rolki, na które ktoś czeka, potem zaległe z importu, najwyżej `REELS_DAILY_IMPORT_LIMIT` na dobę, domyślnie 15. W obu grupach od najstarszej.
- **Ten sam link jeszcze raz:** rolka przestaje być zaległa i nie czeka na następną próbę. Nieudana zaczyna od zera, a gdy jej film jest już na dysku, od analizy. Notatkę z gotowej bot odsyła od razu.
- **Wiadomości na czacie:** notatka, koniec prób z powodem, próba przełożona na następny dzień i krok, który stanął.

## Etap 0: szkielet i próba yt-dlp

**Gałąź:** `etap-0-szkielet`

1. Zmieniam `master` na `main`, robię pierwszy commit z `.gitignore` i `.gitattributes`.
2. Kopiuję reguły. W `CLAUDE.md` opisuję ten serwis. Dodaję `.claude/rules/reels.md`: domena bez Springa, Instagram, Gemini i Telegram tylko przez porty, testy bez sieci.
3. Root POM i dwa moduły, `ReelsApplication`, Actuator (`health,info`), Flyway bez tabel.
4. `ArchitectureTest`: zakaz zależności `reels-domain` od Springa, Jacksona i SDK.
5. `Dockerfile` na `eclipse-temurin:25-jre-alpine` z Pythonem, `ffmpeg` i yt-dlp w osobnym venv. Wersje z sumami kontrolnymi stoją w `deploy/ytdlp/requirements.txt`. Dodaję `dependabot.yml` dla wszystkich ekosystemów, bez automatycznego merge'a.
6. `deploy/compose/docker-compose.yml`: baza i aplikacja, wolumen `/data`. Obraz PostgreSQL od wersji 18 trzyma dane w innym katalogu niż ten z archona, więc wolumen montuję w `/var/lib/postgresql`.
7. `deploy/ytdlp/probe.sh`: bierze listę linków, pobiera każdy i wypisuje wynik, czas, rozmiar, obecność dźwięku oraz treść błędu. Opcjonalnie przez proxy.
8. Przeglądam cztery diagramy z dokumentu, których jeszcze nie widziałem.

**Testy:** start kontekstu na Testcontainers, `ArchitectureTest`, build obrazu na amd64 i arm64 w CI.

**Sprawdzasz:**
- `/actuator/health` zwraca UP, CI jest zielone
- `probe.sh` u ciebie w domu pobiera 3–5 rolek z dźwiękiem
- ten sam skrypt na instancji Oracle: wprost, a potem przez Tailscale. Wystarczy darmowa `VM.Standard.E2.1.Micro`. Ten punkt możesz zrobić później, najpóźniej przed etapem 7

## Etap 1: kolejka i REST

**Gałąź:** `etap-1-kolejka`

1. Kontrakt `contracts/openapi/reels.yaml`: `POST` i `GET /reels/api/v1/reels`, `GET /reels/api/v1/reels/{shortcode}`.
2. `V1__schemat_bazowy.sql`:
   - tabela `reel` z kolumnami z dokumentu, a do tego `version`, `analysis_model`, `prompt_version` i `claimed_at`, które znika w V7
   - indeks `(status, next_attempt_at)`, unikalny `shortcode`
   - słownik `content_type` (`code`, `name`), do którego odwołuje się rolka. Etap 3 go usuwa, bo typ nazywa model
   - tabela `worker_pause` (`worker`, `paused_until`, `reason`), żeby przerwa po blokadzie przetrwała restart
3. Domena: `ReelStatus`, `ReelSource`, `RetryPolicy` (odstępy i liczba prób), `ShortcodeParser` dla `/reel/`, `/reels/`, `/p/`, `/tv/`, linków z nazwą użytkownika i z parametrami.
4. Encja `Reel` i `ReelRepository` (JPA). Natywny SQL tylko dla `FOR UPDATE SKIP LOCKED` i `ON CONFLICT DO NOTHING`.
5. `ReelQueue.claimNext(step)`: krótka transakcja, zaległe z importu na końcu, pomija wstrzymany krok.
6. Rolka, którą krok wziął i nie zapisał jej wyniku, np. przez restart, wraca do kolejki jako nieudana próba.
7. `ReelIngestService.submit`:

   | Stan rolki | Wynik |
   |---|---|
   | nowa albo czeka na pobranie | `Queued` z miejscem w kolejce |
   | pobrana albo w trakcie kroku | `InProgress` |
   | gotowa | `AlreadyAnalyzed`, a bot odsyła notatkę |
   | FAILED | zaczyna od zera: `Queued`, a z filmem na dysku `InProgress` |

   Rolka z importu dostaje przy tym `chat_id` i pierwszeństwo.

8. `ReelController`, `GlobalExceptionHandler`, `SecurityFilterChain` z tokenem Bearer. Strony po 20, najwyżej 100.

**Testy:** kolejność bot przed importem, każdy wiersz tabeli wyżej, przerwany krok, kontrakt, 401 bez tokenu.

**Sprawdzasz:** wysyłasz link przez `curl` i widzisz rekord NEW. Drugi raz nie powstaje duplikat.

## Etap 2: pobieranie przez yt-dlp

**Gałąź:** `etap-2-pobieranie`

1. Port `VideoDownloader.download(shortcode)` zwraca `DownloadOutcome`: `Downloaded`, `Unavailable`, `Transient` albo `Outage`. Jeden typ to jedna reakcja.
2. `YtDlpCommandFactory`: składa listę argumentów bez powłoki. Adres buduje ze sprawdzonego shortcode, nigdy z tekstu użytkownika. Opcje: `--ignore-config`, pierwszy element karuzeli, do 720p, limit 300 MB, opcjonalnie `--proxy` i `--cookies`.
3. `ProcessRunner`: limit 180 s, odczyt obu strumieni na wątkach wirtualnych, zabicie procesu razem z potomnymi.
4. `YtDlpMetadata`: autor z `channel`, opis z `description`. Długość podaje `ffprobe`, który przy okazji sprawdza plik.
5. `YtDlpErrorClassifier` zamienia komunikat yt-dlp na wynik, a `DownloadOutcomeService` go zapisuje:

   | Wynik | Kiedy | Co się dzieje |
   |---|---|---|
   | `Downloaded` | film jest na dysku | rolka czeka na analizę |
   | `Unavailable` | brak filmu w poście, treść tylko dla wybranych, film ponad 300 MB | FAILED |
   | `Transient` | pusta odpowiedź Instagrama, odesłanie do logowania, limit zapytań, timeout, 5xx, nieznany błąd | ponowienie po 5 min, 1 h i 24 h, potem FAILED. Trzy różne rolki z rzędu zatrzymują worker na 30 min |
   | `Outage` | brak sieci albo proxy, pełny dysk, zła konfiguracja | worker staje na 30 min, rolka nie traci próby |

6. Plik powstaje w `/data/reels/tmp`, a po sprawdzeniu trafia do `/data/reels/{shortcode}.mp4`.
7. `DownloadWorker`: weź rolkę z kolejki, pobierz, zapisz wynik. Jedna rolka na raz, 60 s odstępu. Limit importu `reels.queue.daily-import-limit` na 24 godziny, od etapu 6 równy 15.
8. `/actuator/health` pokazuje wersję yt-dlp i to, czy worker jest wstrzymany.

**Testy:** klasyfikator na zapisanych komunikatach, `ProcessRunner` na skrypcie udającym yt-dlp (sukces, zawieszenie, duży stderr), worker na fake'u portu, limit dzienny, przerwa po restarcie.

**Sprawdzasz:** pięć rolek ląduje na dysku z dźwiękiem, opisem i autorem. Usunięta rolka kończy w FAILED z czytelnym powodem.

## Etap 3: analiza w Gemini

**Gałąź:** `etap-3-analiza`

1. Domena: notatka (`Note`) ma jeden kształt dla każdego tematu: tytuł, podsumowanie, sekcje, braki, tagi i typ. Sekcję (`NoteSection`) tworzą nagłówek i lista punktów albo kroków, a dobiera je model: przepis dostaje składniki i przygotowanie, trening ćwiczenia, podróż miejsca i koszty. Żaden temat nie ma własnej klasy ani układu.
2. Port `ContentAnalyzer` zwraca `AnalysisOutcome`: `Analyzed`, `Transient` albo `Outage`. Jeden typ to jedna reakcja.
3. `GeminiAnalyzer` na SDK `google-genai` i Interactions API: wysyła film przez Files API, czeka, aż Google go przetworzy, prosi o JSON według schematu, sprawdza odpowiedź i kasuje film, także po błędzie. Jedno zapytanie trwa najwyżej 5 minut.
4. Prompt w `resources/llm/reel-analysis/v1/`, wersja w konfiguracji. Instrukcja i schemat są stałe. Opis rolki, kolekcja i dotychczasowe typy idą obok filmu jako JSON, więc to dane, nie instrukcje.
5. `AnalysisWorker` w tych samych trzech krokach co `DownloadWorker`, a `AnalysisOutcomeService` zapisuje wynik:

   | Wynik | Kiedy | Co się dzieje |
   |---|---|---|
   | `Analyzed` | odpowiedź pasuje do schematu | notatka w bazie, ANALYZED |
   | `Transient` | limit na minutę, timeout, zły JSON, odmowa z powodu treści | ponowienie po 1 min, 10 min i 1 h, potem FAILED |
   | `Outage` | dzienny limit, przeciążenie, zły klucz albo model, brak sieci | analiza staje na 30 min, rolka nie traci próby |

6. Typ materiału to zwykły tekst, który nadaje model, np. Przepis albo Podróże. Najpierw nazywa temat, a potem sprawdza, czy mają go już wcześniejsze rolki. `V3__typ_nadaje_model.sql` usuwa słownik, więc nowy temat nie wymaga migracji.
7. `MarkdownFormatter`: jeden układ dla wszystkich notatek. Endpoint `GET /reels/api/v1/reels/{shortcode}/markdown`.

**Testy:** WireMock dla każdego błędu, zgodność schematu z klasami, formatter na przykładowych wynikach, kasowanie filmu po błędzie.

**Sprawdzasz:** rolki z kilku różnych tematów dają notatki, z których da się skorzystać bez oglądania filmu, a `missingInfo` mówi, czego w nich brakuje. Porównuję te same rolki w `gemini-helium` i `gemini-3.5-flash-lite`, a ty wybierasz domyślny model. Oba mają darmowy tier.

## Etap 4: bot Telegram (MVP)

**Gałąź:** `etap-4-telegram`

1. `TelegramBot`: long polling w tym samym harmonogramie co workery. Odpowiada tylko na twój `chat_id`, resztę pomija. Trzy metody Bot API woła wprost `TelegramClient`, bez biblioteki.
2. `BotReplies`: „Przyjęte, w kolejce: N", „Ta rolka już się przetwarza", „Nie widzę tu rolki", a dla gotowej rolki od razu notatka. Kilka linków w jednej wiadomości też działa.
3. `TelegramNotificationSender`: notatka w HTML z ucieczką znaków, dzielona po sekcjach powyżej 4096 znaków, i plik `{shortcode}.md`.
4. `NotificationWorker` w trzech krokach, jak pozostałe: weź wiadomość, wyślij, zapisz, że czat ją ma. `chat_id` w rolce to czat, który czeka na wynik. Znika po wysłaniu, a ten sam link wysłany drugi raz ustawia go z powrotem. Import nie ma czatu, więc milczy. Nieudaną wysyłkę worker ponawia bez nowej analizy.
5. Alarm o każdej przerwie workera: blokada Instagrama, zła konfiguracja, brak sieci, limit albo przeciążenie Gemini. Przerwa odnawiana co pół godziny z tego samego powodu to jedna awaria i jeden alarm. Awarię kończy pierwszy udany krok.
6. Komenda `/status`: długość kolejki, pobrania z ostatniej doby i powody przerw.
7. Przeciążenie Gemini (503) wstrzymuje całą analizę na 30 minut, tak jak dzienny limit, zamiast ponawiać każdą rolkę osobno. W próbie z etapu 3 pięć czekających rolek zużyło w cztery minuty 9 z 20 dziennych zapytań i nie dostało żadnej notatki. Dodatkowe ponowienie po dobie znika, bo było tylko na przeciążenie.

**Testy:** obcy czat, podział długiej wiadomości, znaki specjalne w notatce, brak podwójnej wysyłki po restarcie, jeden alarm na awarię, token poza logiem.

**Sprawdzasz:** link z telefonu wraca jako notatka i plik. Potem przepuszczasz 10–20 rolek z różnych tematów i poprawiamy prompt.

## Etap 5: widok webowy

**Gałąź:** `etap-5-web`

1. Backend:
   - migracja `wyszukiwanie`: kolumna `search_text`, którą liczy sama baza, bez wielkich liter oraz polskich i obcych znaków (`unaccent`), więc „zurek" znajdzie „Żurek", a „creme" „Crème". Notatka zostaje bez zmian. Kolumna zawiera tytuł, podsumowanie, treść sekcji, tagi, typ, opis i autora. Każde wpisane słowo musi gdzieś wystąpić, choćby jako część dłuższego
   - notatka w `GET …/{shortcode}`, a na liście jej tytuł i podsumowanie, powód błędu i termin następnej próby
   - parametr `q` i kilka stanów naraz na liście, `GET …/{shortcode}/video` z przewijaniem (Range), `GET /reels/api/v1/queue` i `GET /reels/api/v1/filters` z typami i kolekcjami, które mają już swoje rolki
   - logowanie jednym hasłem: skrót BCrypt w zmiennej środowiskowej, sesja, która kończy się po miesiącu bez wizyty, CSRF, blokada adresu na 15 minut po pięciu błędnych hasłach. Token Bearer zostaje dla konsoli i rozszerzenia
2. Front, `apps/web/src/features/reels`: typy z kontraktu, TanStack Query, `react-hook-form` z `zod`. Na telefonie nawigacja leży na dole, a jasny albo ciemny motyw wybiera system.

   | Ekran | Zawartość |
   |---|---|
   | Lista | gotowe notatki, wyszukiwarka, filtry po typie, kolekcji, stanie i źródle, stronicowanie, stan w adresie |
   | Rolka | notatka z sekcjami, braki, odtwarzacz wideo, link do IG, pobranie `.md` |
   | Kolejka | co czeka i dlaczego, błędy z przyciskiem „Ponów", przerwy workerów |
   | Dodaj | pole na jeden albo wiele linków |

   „Ponów" wysyła ten sam link jeszcze raz, bo tak samo działa bot. Osobnego `POST …/retry` nie ma.
3. Obraz frontu z Caddy: pliki statyczne i proxy do `/reels/api/v1`. W domu działa po HTTP na porcie 8093, także na telefonie. Na Oracle ten sam obraz dostanie domenę w `REELS_SITE_ADDRESS` i sam włączy HTTPS.
4. `e2e/`: Playwright na osobnym zestawie z Compose, z własną bazą i bez sekretów. Testy same go stawiają i usuwają.

**Testy:** Vitest i MSW, logowanie i CSRF, Range, wyszukiwanie z polskimi znakami, Playwright na szerokości komputera i telefonu: logowanie, wyszukanie, notatka, film, ponowienie, dodanie.

**Sprawdzasz:** znajdujesz notatkę po słowie z jej treści, np. składniku albo nazwie miasta, na komputerze i na telefonie w tej samej sieci. Bez logowania nic nie widać.

## Etap 6: import eksportu Meta

**Gałąź:** `etap-6-import`

1. Budowę plików biorę z twojego prawdziwego ZIP-a. Do repo trafia tylko mała, zmyślona próbka.
2. ZIP czyta przeglądarka, na ekranie „Dodaj". Archiwum waży setki megabajtów i są w nim rozmowy, a serwis potrzebuje z niego samych linków. Czytnik nie patrzy na etykiety pól, bo te są w języku konta.
3. Wybierasz kolekcje i widzisz, ile w nich rolek i ile potrwa import. Zwykłe posty (`/p/`) są pominięte.
4. `POST /reels/api/v1/imports` przyjmuje linki z nazwami kolekcji, od ostatnio zapisanej, i zwraca liczbę dodanych i pominiętych. Rolki, które serwis już zna, zostają bez zmian, także nieudane.
5. Jeden dzienny limit na cały import, `REELS_DAILY_IMPORT_LIMIT`, domyślnie 15. Obejmuje pobranie, a przez nie i analizę, więc z 20 darmowych zapytań Gemini zostaje część dla nowych linków. `GET /reels/api/v1/queue` podaje ten limit widokowi.

**Testy:** zmyślona próbka z budową prawdziwego eksportu, polskie znaki w nazwach, rolka w kilku kolekcjach, zły plik, znane rolki w każdym stanie, kolejność, cała droga w przeglądarce.

**Sprawdzasz:** zaległe rolki są w kolejce z nazwami kolekcji, a nowy link z bota je wyprzedza.

## Etap 7: wdrożenie na Oracle

**Gałąź:** `etap-7-oracle`

**Robisz sam:** konto Pay As You Go z alertem budżetu, instancja `VM.Standard.A1.Flex` (2 OCPU, 12 GB, limit darmowy potwierdzony w dokumentacji Oracle), klucz SSH, subdomena DuckDNS, otwarcie portu 443 w VCN. Jeśli wymaga tego wynik `probe.sh`, także exit node Tailscale w domu. Bez PAYG Oracle może odebrać bezczynną maszynę.

1. `release.yml`: po merge do `main` buduje obrazy arm64 aplikacji i frontu i wysyła je do GitHub Container Registry.
2. `deploy/oracle/compose.yaml`: aplikacja, PostgreSQL, Caddy, opcjonalnie Tailscale, limity pamięci, restart po awarii.
3. Caddy z HTTPS i Let's Encrypt. Po HTTP nie odpowiada nic poza przekierowaniem, bo token w nagłówku byłby widoczny po drodze. Publiczny jest tylko front i `/reels/api/v1`, a baza i Actuator zostają w sieci kontenerów.
4. Przeniesienie danych z domu: zatrzymuję aplikację lokalną, przenoszę zrzut bazy i katalog `/data/reels`, porównuję liczbę rekordów i plików. Dwie kopie bota nie mogą działać naraz, bo Telegram odrzuca drugie połączenie.
5. Codzienny `pg_dump`, 14 kopii na dysku i kopia poza serwerem w Object Storage.
6. `deploy/oracle/URUCHAMIANIE.md`: instalacja, aktualizacja, powrót do poprzedniej wersji, odtworzenie bazy.
7. Zamiana linków `/share/…` idzie poza yt-dlp i jego proxy. Sprawdzam ją z serwera, a gdy Instagram odmówi, kieruję ją tym samym wyjściem.

**Testy:** start całego zestawu z `compose.yaml` w CI, Caddy nie przepuszcza `/actuator`, odtworzenie bazy z kopii.

**Sprawdzasz:** bot i widok działają przy wyłączonym komputerze (pobieranie też, o ile nie idzie przez exit node na tym komputerze). Stare notatki są na miejscu, a serwer wstaje sam po restarcie.

## Etap 8: rozszerzenie Chrome

**Gałąź:** `etap-8-rozszerzenie`

1. TypeScript i Manifest V3 w katalogu `extension/`. Dostęp do karty daje dopiero kliknięcie ikony, a na adres serwera przeglądarka pyta o zgodę w opcjach. Stałego dostępu do Instagrama nie ma.
2. Kliknięcie ikony na stronie rolki wysyła ją do kolejki, przed rolki z importu.
3. Kliknięcie na liście zapisanych, czyli w kolekcji albo we „Wszystkich postach", przewija ją od góry, zbiera rolki z nazwą kolekcji i wysyła je do `POST /reels/api/v1/imports`. Kończy na dwudziestu rolkach z rzędu, które serwis zna. Liczy je `?dryRun=true`, bez zapisu.
4. Opcje: adres serwera i osobny token, `REELS_EXTENSION_TOKEN`. Pozwala tylko dodawać rolki, więc po wycieku nikt nie przeczyta notatek, a wymiana nie rusza głównego tokenu.

**Testy:** zbieranie linków na zmyślonej stronie, która jak prawdziwa trzyma tylko kafelki z okolicy, koniec na znanych rolkach, przerwana synchronizacja, zły token, uprawnienia tokenu w serwisie.

**Sprawdzasz:** wysyłasz rolkę jednym kliknięciem, a synchronizacja podaje liczbę nowych.

## Czego potrzebuję od ciebie

| Przed etapem | Co |
|---|---|
| 0 | Włączony Docker Desktop. Repo `pgoogol/ig` jest publiczne, więc jeśli wolisz prywatne, zmień to teraz |
| 2 | 3–5 linków do publicznych rolek |
| 3 | Klucz Gemini z AI Studio |
| 4 | Token od BotFather i twój `chat_id` |
| 5 | Hasło do widoku: jego skrót w `.env`, w `REELS_WEB_PASSWORD_HASH` |
| 6 | Eksport z Instagrama w JSON. Zamów go wcześniej, bo czeka się do kilku dni |
| 7 | Wynik `probe.sh` z Oracle, konto i instancja, ewentualnie Tailscale w domu |
| 8 | Token rozszerzenia w `.env`, w `REELS_EXTENSION_TOKEN` |

Sekrety wpisujesz sam do `.env`. Nie wklejaj ich do czatu.

## Weryfikacja

- **Każdy etap:** `./mvnw -T 1C verify` lokalnie i w CI na JDK 25. Od etapu 5 także `pnpm lint`, `pnpm typecheck`, `pnpm test` i `pnpm build`, uruchamiane równolegle z testami Javy.
- **Etapy 2–4:** próba na prawdziwych rolkach w Docker Compose. W opisie PR piszę, co sprawdziłem na żywo, a czego nie.
- **Restart:** zatrzymuję aplikację w trakcie pobierania i analizy, po czym sprawdzam, że rolka kończy ścieżkę i wynik przychodzi raz.
- **Etap 5:** przechodzę cały widok w przeglądarce, na szerokości komputera i telefonu.

## Poza zakresem

Wariant AWS, Kafka, wielu użytkowników oraz przekazywanie przepisów do `kitchen-service` w archonie. To ostatnie ma sens jako osobne zadanie, gdy oba serwisy będą gotowe. Składnik jest w notatce linią tekstu, więc ilości i jednostki trzeba będzie z niej wyjąć.

## Wyniki etapu 0 (22.12.2026)

- yt-dlp z domowego łącza pobrał 3 z 3 publicznych rolek z dźwiękiem, bez logowania, po 3–8 sekund każda.
- Gotowy plik (`-f b`) ma H.264, 720p i dźwięk AAC. Osobne ścieżki mają VP9 i wymagają sklejania, więc są tylko zapasem.
- Nieistniejąca rolka daje ten sam komunikat co blokada: „Instagram sent an empty media response". Etap 2 musi je rozróżniać po tym, czy zawodzą kolejne rolki, nie po treści.
- yt-dlp działa przez SOCKS5 wystawione przez `tailscaled`. Samego exit node w domu jeszcze nie sprawdzaliśmy, tak samo jak pobierania z Oracle.
- Flyway 12.11 ostrzega, że PostgreSQL 19 jest nowszy niż sprawdzona wersja 18. Start i walidacja działają.

## Wyniki etapu 1 (22.12.2026)

- Rolki dodane przez REST bez rozszerzenia mają źródło `API`. Dokument go nie przewidywał, a potrzebuje go konsola i widok webowy.
- Kolejka przyjmuje krok (`WorkerStep.DOWNLOAD`, `ANALYSIS`), a nie parę stanów, więc nie da się pominąć kroku.
- Polityka „5 min, 30 min, 2 h" oznacza pierwszą próbę i trzy ponowienia. Czwarta porażka daje FAILED.
- Rolka bez odbiorcy przejmuje czat także wtedy, gdy już się przetwarza, więc wynik wróci do bota.
- Rolka w FAILED wysłana jeszcze raz wraca do kolejki. Przy imporcie wróciłyby wszystkie usunięte, więc od etapu 6 import nie rusza rolek, które serwis zna.
- Typ materiału jest kodem ze słownika w bazie, a nie enumem. Nowy typ nie wymaga zmiany w kodzie ani w kontrakcie. Etap 3 poszedł dalej i usunął także słownik.
- Zostajemy przy tokenie Bearer: jest jeden użytkownik, więc OAuth2 wymagałby serwera tożsamości bez żadnej korzyści. Token zna tylko konsola i rozszerzenie. Przeglądarka w etapie 5 dostanie sesję w ciasteczku `HttpOnly`.

## Wyniki etapu 2 (27.12.2026)

- Pięć publicznych rolek pobrało się w Compose z domowego łącza, każda w 4–11 sekund. Jedna nie ma dźwięku, bo nie ma go na samym Instagramie. Post ze zdjęciem trafił do FAILED, a nieistniejąca rolka czeka na ponowienie.
- W trakcie próby komputer usnął na kilka godzin. Po wybudzeniu bez sieci worker zrobił 15 minut przerwy i żadna rolka nie straciła próby.
- Zabicie aplikacji w trakcie pobierania nie gubi rolki: wraca do kolejki i pobiera się od nowa. Przerwa przetrwała restart.
- Po przeglądzie proces jest prostszy: cztery wyniki zamiast siedmiu, jeden harmonogram ponowień i jedna długość przerwy. Blokadę widać po trzech ostatnich rolkach w tabeli. Pojedyncze odesłanie do logowania jest zwykłym błędem, bo yt-dlp nie odróżnia limitu zapytań od rolki ukrytej przed niezalogowanymi.
- Za duży film yt-dlp kończy kodem 0 i bez komunikatu. Rozpoznajemy go po braku pliku.
- `curl-cffi` z domowego łącza nie jest konieczne. Zostaje, bo podstawowe zapytanie bez logowania yt-dlp wysyła tylko z nim.
- Z karuzeli bierzemy tylko pierwszy element. Gdy jest nim zdjęcie, rolka trafia do FAILED, nawet jeśli dalej jest film.
- Proxy, które przyjmuje połączenie i milczy, daje zwykły timeout, więc rolka traci próbę. W etapie 7 trzeba sprawdzić, czy tak samo zachowuje się wyłączony exit node.
- Nadal nie sprawdziliśmy pobierania z Oracle ani przez exit node w domu.

## Wyniki etapu 3 (27.12.2026)

- Pierwsza wersja była skrojona pod przepisy: miały własne klasy i układ, a reszta tematów dostawała ogólny. Po przeglądzie notatka ma jeden kształt, sekcje dobiera model i on też nazywa typ. Składnik jest teraz linią tekstu, np. „mąka pszenna: 400 g".
- Nowy układ sprawdziliśmy na dwunastu publicznych rolkach: cztery z kuchni, trening bez słów, zestaw ćwiczeń, lawenda, sprzątanie cytryną, porządki, pranie w hotelu, zapowiedź filmu o wilkach i pływanie na desce SUP. Siedem z nich przeszło w Compose całą drogę od linku do notatki.
- W rolkach bez słów treść widać tylko w obrazie. Dopóki prompt tego nie mówił, trening wracał bez nazw ćwiczeń. `gemini-3.8-flash` opisuje je teraz zgodnie z filmem, a `gemini-3.5-flash-lite` nadal je gubi.
- Model najpierw nazywa temat, a dopiero potem szuka go wśród znanych typów. W odwrotnej kolejności naciągał pierwsze typy i lawenda trafiała do „Dom" zamiast do „Ogród".
- Domyślny model to na razie `gemini-helium`, najnowszy z darmowym tierem. Google wydał Gemini 4 już po ułożeniu planu, więc zastąpił w porównaniu `gemini-3.8-flash`. `gemini-3.5-flash-lite` odpowiada w 3–9 sekund, ale zgubił też całe nadzienie ciastek i nie zgłosił braków.
- Helium pracuje na poziomie myślenia `low`. Domyślny poziom dał prawie taką samą notatkę po 203 sekundach zamiast 27.
- Rozmawiamy z Gemini przez Interactions API, bo Google uznaje już `generateContent` za starszą drogę.
- Darmowy tier daje 20 zapytań dziennie, osobno dla Helium, 3.8 Flash i 3.6 Flash, a odmowy też się liczą. Pula wraca o 9:00. Prawdziwy dzienny limit ma ten sam kod co limit na minutę, inaczej niż podaje dokumentacja, więc rozpoznajemy go po treści.
- Darmowe modele bywają przeciążone. Po południu Helium odrzucił 4 z 16 zapytań, a wieczorem 3.8 Flash odrzucił 15 z 18. Stąd dodatkowe ponowienie po dobie i zmiana zapisana w etapie 4.
- Po dziennym limicie analiza próbuje co 30 minut, zamiast czekać do północy czasu pacyficznego. Kosztuje to jedną próbną wysyłkę filmu na pół godziny, ale po zmianie modelu albo klucza praca rusza sama.
- Zabicie aplikacji w trakcie analizy nie gubi rolki. Film zostaje wtedy na serwerach Google i znika po 48 godzinach.
- Próba na obciążonym komputerze znalazła błąd z etapu 2: wyjście yt-dlp było zamykane, zanim je doczytaliśmy, i pobieranie stawało na 30 minut. Poprawione, z testem.
- `.dockerignore` pomija pliki `.md`, więc prompt leży w `prompt.txt`.

## Wyniki etapu 4 (28.12.2026)

- Próba w Compose na prawdziwym Telegramie: dwa linki w jednej wiadomości wróciły jako notatki z plikami, post bez filmu jako wyjaśnienie, a `/status` podał kolejkę. Bot odpowiedział też na prawdziwą wiadomość, która czekała na niego w Telegramie. Linki dopisywał pośrednik na komputerze, a nie telefon.
- Notatka gotowa w czasie udawanej awarii Telegrama doszła po jej końcu dokładnie raz, mimo zabicia aplikacji po drodze.
- Wyczerpany limit Helium dał jeden alarm. Odnowiona przerwa milczała, a po zmianie modelu notatka przyszła sama.
- Biblioteka `telegrambots` 10.4.0 odpadła po przeczytaniu jej kodu i próbie. Bez sieci przy starcie nie uruchamia bota, wyjątek przy obsłudze wiadomości po cichu kończy odbieranie, a wiadomość z treścią z Bot API 10.5 blokuje wszystkie następne. Trzy wywołania przez `RestClient` nie mają tych wad i nie dokładają zależności.
- Nowe wiadomości z nagłówkami i listami (`sendRichMessage`) mieszczą 32 tysiące znaków, ale Telegram Web latem ich nie pokazywał. Zostaje HTML.
- `notified_at` z pierwszego schematu nie był potrzebny. `chat_id` mówi, że ktoś czeka na wynik, i znika po wysłaniu.
- Docker Desktop 29.8 zabija kontener po niecałych 4 sekundach, a nie po 10. Bot czeka na wiadomości do 5, więc w Compose stoi `stop_grace_period`, od przeglądu całego kodu 30 s. W etapie 7 to samo trzeba ustawić na serwerze.
- Do sprawdzenia z telefonu: wygląd notatki w twojej aplikacji i link udostępniony prosto z Instagrama.

## Wyniki etapu 5 (29.12.2026)

- Próba na całym zestawie w Compose, na szerokości komputera i telefonu: „kielbasa zakwas" znajduje żurek, notatka się otwiera, film daje się przewijać, a `.md` pobrać. Bez logowania widok i REST nie pokazują nic.
- Silnik Safari sprawdziłem osobno i wyszedł błąd, którego Chrome nie miał: po „wstecz" lista wracała na samą górę. Teraz aplikacja sama pamięta miejsce przy wpisie w historii.
- Sesja przetrwała restart serwisu. Po pięciu błędnych hasłach nie przechodzi nawet dobre, a podrobiony nagłówek z adresem tego nie omija. Pod Docker Desktop wszystkie urządzenia mają dla serwisu jeden adres, więc w domu blokada obejmuje je razem.
- TypeScript 7 nie ma już biblioteki dla innych narzędzi. Kod sprawdza wersja 7, a ESLint i generator typów dostają 6.0.3.
- pnpm 12 odrzuca paczki młodsze niż doba, dlatego `@hookform/resolvers` stoi na 7.0.37, a nie na wydanej tego dnia 7.1.0.
- Na porcie 8090 słucha na tym komputerze inny program, więc widok stoi na 8093.
- Do sprawdzenia na telefonie: cały widok na prawdziwym urządzeniu, a na iPhonie także film. Silnik Safari na Windowsie odtwarza filmy bez ciasteczka sesji, więc tego jednego tu nie potwierdziłem.

## Wyniki etapu 6 (31.12.2026)

- Prawdziwy eksport ma 385 MB i ponad 1800 rolek w kilkudziesięciu kolekcjach, a plan zakładał 300. Potrzebne są z niego dwa pliki, razem 15 MB.
- Dlatego ZIP czyta przeglądarka, a nie serwis. Kolekcje widać po około sekundzie, w Edge i w silniku Safari, a rozmowy i filmy z eksportu nie opuszczają urządzenia. Parser w Javie i limity rozmiaru archiwum przestały być potrzebne.
- Etykiety pól są w języku konta, a tekst jest zapisany po jednym znaku na bajt UTF-8. Pewna jest tylko budowa: `href` ma wyłącznie link do posta.
- Zwykły post to nie zawsze zdjęcie: z ośmiu sprawdzonych film miały trzy. Import i tak je pomija, bo pozostałe skończyłyby w FAILED i zajęły dzienny limit. Pojedynczy post da się dodać linkiem.
- Przy 15 rolkach na dobę cały eksport zająłby cztery miesiące. Ekran mówi to przed importem, więc można zacząć od wybranych kolekcji. Na płatnym kluczu rolka kosztuje ok. 0,035 $ w Helium i 0,007 $ we Flash-Lite, a limit podnosi się w `.env`.
- Próba z prawdziwym pobieraniem i limitem ustawionym na 2: dwie rolki z importu się pobrały, trzecia czekała, a link ze strony ją wyprzedził.
- Bot nie wysyła osobnej wiadomości o imporcie. Liczby pokazuje ekran, na którym się go robi, a długość kolejki podaje `/status`.
- Generator typów `openapi-typescript` nie dostaje już poprawek. Zastąpił go `json-schema-to-typescript`, który działa bez TypeScriptu, więc wersja 6 zostaje tylko dla ESLint.

## Wyniki etapu 8 (31.12.2026)

- Zrobiony przed etapem 7, bo nie potrzebuje Oracle.
- Zamiast przycisków na stronie Instagrama jest jedna ikona rozszerzenia. Nie psuje się przy zmianach strony i nie wymaga stałego dostępu do niej.
- Na liście zapisanych rolkę od zdjęcia odróżnia tylko ikona „Klip" na kafelku. Adres nie wystarcza: na liście wszystkich postów rolki też mają `/p/`.
- Instagram trzyma na stronie około 50 kafelków i dokłada po 21, co 2–7 sekund. Przejście 2000 pozycji trwałoby ponad 6 minut i wyglądało na automat, dlatego synchronizacja kończy się na znanych rolkach.
- Czytanie i przewijanie sprawdziłem na prawdziwej stronie, na jednej kolekcji: 32 rolki z eksportu w tej samej kolejności i jedna zapisana później.
- W Edge 159, na stronie, która udaje Instagram: ze 130 kafelków weszło 117 rolek bez zdjęć, ponowna synchronizacja trwała 6 sekund, a token rozszerzenia dostał 403 przy czytaniu notatek.

## Wyniki przeglądu całego kodu (01.01.2027)

- Notatka albo opis, których baza nie przyjęła, nie liczyły się jako próba. Rolka wracałaby co 10 minut i po około trzech i pół godziny zużyłaby cały darmowy limit Gemini. Wystarczy znak `\u0000`, który modele wstawiają czasem zamiast litery z ogonkiem. Teraz taki zapis zużywa próbę.
- Restart w trakcie pobierania kończył się zabiciem procesu po 15 sekundach i wylogowaniem z widoku. Serwis czeka teraz na trwającą pracę najwyżej 10 sekund, a Docker daje mu na zamknięcie 30.
- Powód przerwy nie zawiera już czasu z komunikatu yt-dlp, bo ta sama awaria budziła przez niego kolejne alarmy.
- O próbie przełożonej na następny dzień czat dowiaduje się od razu. Ten sam link wysłany jeszcze raz nie czeka, a „Ponów" nie pobiera drugi raz filmu, który już jest na dysku.
- Kontenery wstają same po restarcie komputera.
- Import będzie wolniejszy niż 15 rolek na dobę, jeśli część z nich zniknęła z Instagrama, bo one też zajmują miejsca w limicie. Symulacja według reguł kolejki daje 11–12 notatek na dobę przy 10% takich rolek i około 9 przy 20%. Liczenie do limitu samych pobranych oddaje 15, ale przy prawdziwej blokadzie podnosi liczbę prób z 27 do 123 na dobę. Limit zostaje więc bez zmian, dopóki prawdziwy import nie pokaże, ilu rolek brakuje.

## Wyniki drugiej weryfikacji (02.01.2027)

- Testy uruchomione od zera przeszły w całości, a czytanie procesów krok po kroku znalazło dwa błędy. Dwie rolki czekające na ponowną analizę i jedna nieudana w pobieraniu wyglądały na blokadę Instagrama. Miejsce w kolejce liczyło rolki odłożone na następny dzień.
- Przerwany krok obsługiwały trzy osobne mechanizmy, a jeden z nich dołożył poprzedni przegląd. Został jeden: krok bez wyniku to nieudana próba. Rolka przerwana restartem wraca po 5 minutach zamiast po 10, a ponowny link rusza ją od razu. Ceną jest jedna z czterech prób.
- Ta reguła zakłada jedną kopię serwisu na bazie, bo dwie zabierałyby sobie rolki. Telegram i tak dopuszcza tylko jedną.
- `source` mówi już tylko, skąd rolka przyszła. Pierwszeństwo ma własną kolumnę, `backlog`, więc kolejność jest wszędzie zapisana tak samo.
- Z odpowiedzi API zniknęło pole `queued`, a z notatki `confidence`, bo nikt ich nie czytał. Usunięcie pola łamie kontrakt, ale jedyni jego klienci są w tym repo, więc wersja w adresie zostaje.
- Migracja usuwa `confidence` także z zapisanych notatek. Próba aktualizacji na bazie ze starymi notatkami pokazała, że bez tego żadna by się nie otworzyła, chociaż wszystkie testy były zielone.
- Dwa kroki zostają osobno: blokada Instagrama nie może zatrzymać analizy, a limit Gemini pobierania.

## Wyniki pierwszego użycia (02.01.2027)

- Pierwsza rolka na zwykłym zestawie przeszła całą drogę w 50 sekund: pobieranie zajęło 7, a analiza 21. Ilości i czasy w notatce zgadzają się z opisem autora.
- Link miał postać `/share/…`, której serwis nie znał, chociaż właśnie taki daje aplikacja Instagrama. Etap 4 odłożył sprawdzenie go z telefonu na później.
- Instagram odpowiada na taki link przekierowaniem `302`, bez logowania, także zwykłemu klientowi HTTP z Javy, po 0,1–1 s. Na nieznany kod odsyła stronę bez przekierowania.
- Zamiana dzieje się przy przyjmowaniu linku, a nie w kolejce, bo po kodzie rolki serwis poznaje, że już ją ma.
