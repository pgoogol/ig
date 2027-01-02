---
paths:
  - "services/**"
  - "deploy/**"
  - "e2e/**"
  - "extension/**"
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
| Instagram (linki `/share/`) | `ShareLinkResolver` | `ingest/instagram` |
| Gemini | `ContentAnalyzer` | `analysis/gemini` |
| Telegram | `NotificationSender` | `telegram` |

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
| `analysis` | worker analizy, zapis wyniku |
| `analysis/gemini` | wszystko, co wie o Gemini; zależy tylko od domeny |
| `notification` | worker powiadomień i to, czego czat jeszcze nie wie |
| `telegram` | bot: jego odpowiedzi, notatki w HTML, wywołania Bot API |
| `ingest` | jedyne wejście do kolejki, wspólne dla bota, REST i importów |
| `ingest/instagram` | pyta Instagram, dokąd prowadzi link `/share/`; zależy tylko od domeny |
| `reel` | rolka, jej kolejka i repozytoria |
| `shared/exception` | `AppException`, kody błędów, `GlobalExceptionHandler`, `ErrorResponse` |
| `shared/tracing` | identyfikator żądania do logów i odpowiedzi z błędem |
| `security` | czym żądanie udowadnia, kto je wysłał: token, hasło i ich ustawienia |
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

## Każdy temat, jedna notatka

Rolka może być o czymkolwiek, a przepis to tylko jeden z tematów. Każda notatka ma ten sam
kształt: tytuł, podsumowanie, sekcje, braki, tagi. Sekcje wybiera model, więc trening
dostaje ćwiczenia, a podróż miejsca i koszty.

- Żadna klasa, pole, właściwość schematu ani układ nie może służyć jednemu tematowi. Gdy
  notatki na któryś temat wychodzą słabo, popraw prompt słowami, które pasują też do
  pozostałych.
- `type` to zwykły tekst, który nadaje model. Widzi typy wcześniejszych rolek i bierze
  pasujący. Listy typów nie ma ani w kodzie, ani w kontrakcie, ani w bazie.
- Przykłady w testach, w kontrakcie i w prompcie bierz z różnych tematów.

## Które testy potrzebują bazy

| Co sprawdzasz | Test |
|---|---|
| token, walidacja, format błędu | `@WebMvcTest`, bez Dockera |
| czysta logika | zwykły test jednostkowy, bez Springa |
| SQL, blokady, ograniczenia, transakcje, cała ścieżka przez REST | `@IntegrationTest` |
| ekran i jego zapytania | Vitest z MSW, obok komponentu |
| rozszerzenie Chrome | Vitest z MSW i zmyśloną stroną Instagrama, w `extension/` |
| czy przeglądarka, Caddy, serwis i baza do siebie pasują | Playwright w `e2e/` |

Playwright stawia własny projekt Compose, a potem usuwa go razem z wolumenami. Nigdy nie
kieruj go na zwykły projekt, bo tam leżą prawdziwe notatki.

## Dwie drogi do środka

- Drogę wybiera nagłówek `Authorization`. Żądanie z nim sprawdza token i nigdy nie sięga do
  sesji. Żądanie bez niego potrzebuje ciasteczka sesji, a gdy coś zmienia, także tokenu CSRF.
  Nowy endpoint działa od razu na obu drogach.
- Sesję zakłada tylko logowanie. Odrzucone żądanie nie może jej po sobie zostawić, dlatego
  pamięć żądań jest wyłączona.
- Hasło jest jedno, a aplikacja zna tylko jego skrót BCrypt. Skrót zawiera `$`, więc Compose
  czyta `.env` z `format: raw`. Wartości wpisuj tam bez cudzysłowów i bez komentarza w tym
  samym wierszu.
- Tomcat zapisuje sesje w `/data/sessions` na samym końcu zamykania, więc restart nikogo nie
  wylogowuje. Wcześniej mijają dwie fazy po `timeout-per-shutdown-phase`, a całość musi zmieścić
  się w `stop_grace_period` z Compose, bo zabity proces niczego nie zapisze.
- W domowej sieci widać tylko Caddy. Actuator zostaje za nim.

## Linki

- Link skopiowany w aplikacji Instagrama ma postać `/share/<kod>`, a ten kod nie jest kodem
  rolki. Instagram odpowiada na taki adres przekierowaniem na rolkę, także bez logowania.
- `ShareLinkResolver` podmienia takie linki w tekście, zanim przeczyta go `ShortcodeParser`.
  Parser zostaje czysty i nikogo o nic nie pyta. Link, o którym Instagram nic nie powie, zostaje
  bez zmian, więc kończy jak tekst bez rolki.
- Potrzebują tego tylko bot i `POST /reels`. Eksport i rozszerzenie dają zwykłe adresy.
- Kod rolki musi być znany, zanim powstanie jej wiersz, bo po nim serwis poznaje, że rolkę
  już ma.

## Szukanie

- Baza liczy `reel.search_text` z notatki, opisu i autora. Nowe pole notatki da się znaleźć
  dopiero po migracji.
- Treść i zapytanie przechodzą przez `plain_text`. Podmiana tej funkcji nie przelicza
  istniejących wierszy, więc ta sama migracja musi dodać kolumnę od nowa.

## Import

- Eksport z Instagrama czyta przeglądarka i wysyła do `POST /imports` tylko wybrane linki.
  Archiwum waży setki megabajtów i są w nim prywatne rozmowy, więc nie opuszcza urządzenia.
- Etykiety w eksporcie są w języku konta, więc czytnik kieruje się budową: `href` ma tylko link
  do posta, a kolekcja zaczyna się od swojej nazwy. Tekst to UTF-8 zapisany po jednym znaku na
  bajt.
- Import dodaje tylko rolki, których serwis nie zna. Pozostałych nie rusza, także nieudanych,
  bo inaczej każdy import przywracałby wszystkie usunięte.
- `source` mówi, skąd rolka przyszła, i nigdy się nie zmienia. `backlog` mówi, że nikt na nią nie
  czeka, więc idzie ostatnia i liczy się do dziennego limitu. Przestaje, gdy ktoś wyśle jej link.
- `daily-import-limit` działa przy pobieraniu, a przez nie obejmuje też analizę. Nowe linki
  korzystają z tej samej puli Gemini, więc trzymaj limit poniżej niej.

## Rozszerzenie Chrome

- Wszystko robi jedno kliknięcie ikony: wysyła otwartą rolkę albo synchronizuje otwartą listę
  zapisanych. Przed kliknięciem nic nie trafia na stronę Instagrama, więc rozszerzenie nie
  prosi o stały dostęp do niej.
- Jego token, `REELS_EXTENSION_TOKEN`, pozwala dodawać rolki i sprawdzić sam siebie. Wszystko,
  co cokolwiek czyta, zostaje dla niego zamknięte.
- Funkcje z `page.ts` działają na stronie Instagrama, a przeglądarka przenosi tam sam ich tekst.
  Żadna nie może użyć importu ani stałej spoza własnego ciała.
- Na liście zapisanych rolkę od zdjęcia odróżnia tylko ikona na kafelku. Jej nazwa jest w języku
  strony, a adres rolki też może mieć postać `/p/`.
- Instagram trzyma tylko kafelki z okolicy ekranu, więc przewijaj po jednym ekranie i czytaj po
  każdym kroku. `role="progressbar"` na dole oznacza, że jest co wczytywać.
- Synchronizacja kończy się na dwudziestu rolkach z rzędu, które serwis zna. Liczy je `dryRun`,
  a potem wszystko idzie jednym żądaniem. Długie przewijanie wygląda jak bot i naraża konto.
- Gdy Instagram zmieni stronę, sprawdź te fakty na prawdziwej. Czytaj samą budowę i nigdy nie
  kopiuj z niej do repozytorium nazw, kodów ani obrazków.

## Uruchamianie yt-dlp

- Składaj komendę jako listę argumentów. Nigdy przez powłokę.
- Adres na Instagramie buduj ze sprawdzonego shortcode. Nigdy nie przekazuj
  tekstu od użytkownika.
- yt-dlp i jego zależności mają przypięte wersje z sumami kontrolnymi w
  `deploy/ytdlp/requirements.txt`. Zmieniaj `requirements.in`, potem wygeneruj plik.
- Proces potomny dostaje tylko zmienne wypisane w `ProcessRunner`. Nasz token i hasło
  bazy nigdy do niego nie trafiają.
- Zabijaj tylko proces, który jeszcze działa. Na Linuksie `destroyForcibly()` zamyka
  strumienie także zakończonemu, a obciążony komputer może je jeszcze czytać.
- yt-dlp podaje przyczynę tylko w tekście. Po każdej zmianie wersji porównaj jego
  komunikaty z `YtDlpErrorClassifierTest`.
- CI uruchamia aplikację z `REELS_SCHEDULING_ENABLED=false`.
- Nie commituj ciasteczek, pobranych filmów ani eksportu Meta.

## Pytanie Gemini

- Prompt i schemat odpowiedzi leżą w `llm/reel-analysis/<wersja>/`. Wersja zapisuje się
  przy każdej notatce. Gdy użytkownik ma już notatki z danej wersji, zmieniaj prompt
  przez dodanie nowego katalogu.
- Instrukcja i schemat są stałe. To, co różni rolki, czyli opis, kolekcja i dotychczasowe
  typy, idzie obok filmu jako JSON, a instrukcja nazywa to danymi. Nigdy nie wklejaj opisu
  do instrukcji.
- W schemacie każde pole jest wymagane. Brak wartości to `null`, a nie brak pola. Nazwy
  pól są takie jak w rekordach z `reels-domain`.
- Pole usunięte z `Note` albo przemianowane musi się zmienić także w zapisanych notatkach,
  w migracji. Hibernate nie odczyta notatki z polem, którego nie zna, a testy zaczynają od
  pustej bazy, więc zostają zielone. Wypróbuj aktualizację na bazie ze starymi notatkami.
- Każde pytanie kasuje swój film z serwerów Google, także po błędzie, i ustawia
  `store=false`.
- SDK robi jedną próbę, a ponawia tylko kolejka. Odrzucone zapytanie też zużywa dzienny
  limit, a na darmowym tierze było to 20 dziennie dla `gemini-helium`.
- Nie ufaj kodom błędów z dokumentacji. Limit dzienny i na minutę mają ten sam kod, a
  różnią się tylko treścią. Nowy przypadek sprawdź na prawdziwym API.
- Nie ustawiaj `temperature` ani `top_p`. Obecne modele je ignorują.
- Testy sprawdzają kod, a nie odpowiedzi. Po zmianie modelu, promptu albo schematu
  sprawdź je na prawdziwych rolkach z kilku tematów, w tym na takiej, w której nikt nie
  mówi.
- `.dockerignore` pomija wszystkie pliki `.md`, więc nic, co czyta aplikacja, nie może
  mieć tego rozszerzenia.

## Rozmowa z Telegramem

- Bot rozmawia z jednym czatem, `TELEGRAM_CHAT_ID`. Pozostałych pomija bez odpowiedzi.
- Naraz może działać jedna kopia. Przy dwóch Telegram odmawia im na zmianę kodem `409`, a one
  zabierają sobie rolki. Zatrzymaj aplikację w Compose, zanim uruchomisz ją na hoście.
- Bot API wołaj wprost przez `RestClient` i czytaj tylko te pola, których używamy.
  Biblioteka `telegrambots` czyta całe wiadomości i zatrzymuje ją jeden nowy rodzaj treści.
- Wiadomość odrzucona kodem `400` albo `403` jest załatwiona, bo następna próba skończyłaby
  się tak samo. Po każdym innym błędzie klient milczy przez pół minuty.
- Notatkę wysyłaj jako HTML z ucieczką znaków, w częściach do 4096 znaków, a resztę jako
  zwykły tekst, bo w powodach błędów trafia się każdy znak. Nie używaj `sendRichMessage`:
  Telegram Web pokazuje takie wiadomości jako nieobsługiwane.
- Aplikacja zamyka się dopiero po trwającym czekaniu na wiadomości, czyli do 5 sekund. Docker
  Desktop zabija kontener po 3, więc `stop_grace_period` w Compose musi zostać. Zabita w
  trakcie wysyłka to ta sama notatka dwa razy.
- W adresie każdego zapytania jest token. Nie loguj go, także jako części wyjątku.
- `reel.chat_id` to czat, który czeka na wynik. Znika po wysłaniu, a ten sam link wysłany
  drugi raz ustawia go z powrotem.
- Jedna awaria to jeden alarm. Przerwa odnowiona z tego samego powodu milczy, a awarię
  kończy pierwszy udany krok. Powód musi za każdym razem brzmieć tak samo, więc nie ma w nim
  czasu trwania ani liczników.
- Gdy następna próba jest dopiero za dobę, czat dowiaduje się o tym raz. Ten sam link wysłany
  jeszcze raz próbuje od razu, a rolka, której film już jest na dysku, zaczyna od analizy.

## Workery

- Worker ma trzy kroki i żadnych własnych reguł: bierze rolkę, woła port, zapisuje
  wynik. O tym, co dzieje się po niepowodzeniu, decyduje serwis zapisujący wynik.
- **Jeden typ wyniku na jedną reakcję.** Przyczyny, które kończą się tak samo, mają
  wspólny typ i różnią się tylko polem `reason`. Ta sama reakcja nazywa się w obu krokach
  tak samo.
- Jeden harmonogram ponowień na krok, w `WorkerStep`, i jedna długość przerwy dla wszystkich.
  Stosuje je `ReelQueue`, więc serwis zapisujący wynik wybiera tylko reakcję. Następne dodaj
  dopiero wtedy, gdy pierwsze zawiodą na prawdziwych rolkach.
- Żadne niepowodzenie nie może trzymać jednej rolki na początku kolejki bez końca. Rolka
  wraca bez straty próby tylko wtedy, gdy przyczyna leży poza nią: sieć, proxy, dysk,
  ustawienia, dzienny limit, przeciążenie usługi.
- **Krok, który nie zostawił wyniku, to też nieudana próba**, wszystko jedno, czy przerwał go
  restart, awaria bazy czy notatka, której baza nie przyjęła. Krok ma jednego workera, a ten
  zapisuje jedną rolkę, zanim weźmie następną. Rolka, która jest wtedy nadal w toku, została
  więc przerwana. Nie dokładaj drugiego sposobu na to samo.
- Zanim zaczniesz pamiętać listę w aplikacji, zapytaj tabelę. Trzy ostatnie pobrania
  pokazują, czy Instagram nas blokuje, także po restarcie. Patrz na stan rolki, a nie na porę
  następnej próby, bo tę ustawia też analiza.
- Wszystkie metody `@Scheduled` korzystają z `taskScheduler`. Jego pula musi być większa
  niż liczba zadań, inaczej długie pobieranie zatrzyma pozostałe.

## Co wymusza którą regułę

| Reguła | Narzędzie |
|---|---|
| brak Springa, Jacksona i SDK w domenie | `bannedDependencies` w `reels-domain`, `ArchitectureTest` |
| SDK, zapytania HTTP i procesy tylko w swoim adapterze | `ArchitectureTest` |
| `download/ytdlp`, `analysis/gemini` i `ingest/instagram` zależą tylko od domeny | `ArchitectureTest` |
| schemat odpowiedzi ma pola rekordów z domeny | `AnalysisPromptTest` |
| zawartość `config`, `shared` i `shared/exception` | `ArchitectureTest` |
| jedna klasa wyjątku | `ArchitectureTest` |
| przypięty yt-dlp | `pip --require-hashes` przy budowie obrazu |
| brak ciasteczek, filmów i eksportów | `.gitignore` |

To jest polska kopia reguł. Wersja obowiązująca, ładowana automatycznie, leży
w `.claude/rules/`. Zmieniasz regułę — zmieniasz w obu miejscach.
