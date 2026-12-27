# CLAUDE.md — reels

Serwis zamienia rolki z Instagrama w notatki po polsku, na każdy temat: od przepisu
i treningu po podróże i remont. Link wchodzi botem Telegram, importem eksportu Meta albo
rozszerzeniem Chrome. yt-dlp pobiera wideo, Gemini je analizuje, wynik wraca do czatu
i do widoku webowego.

Plan z podziałem na etapy: [`docs/plans/PLAN.md`](docs/plans/PLAN.md). Jeden etap
to jedna gałąź i jeden PR.

## Struktura

| Katalog | Zawartość |
|---|---|
| `services/reels-domain/` | logika domenowa i porty, czysta Java, pakiet `com.pgoogol.reels.domain` |
| `services/reels-service/` | aplikacja Spring Boot z adapterami, pakiet `com.pgoogol.reels` |
| `contracts/openapi/` | kontrakt REST, źródło prawdy dla API |
| `deploy/compose/` | środowisko lokalne |
| `deploy/ytdlp/` | przypięte wersje yt-dlp i skrypt próbny |

## Komendy

| Cel | Komenda |
|---|---|
| Pełny build | `./mvnw -T 1C verify` (bez integracyjnych: `-DskipITs`) |
| Testy bez Dockera | `./mvnw test` |
| Aplikacja i baza | `docker compose -f deploy/compose/docker-compose.yml up -d --build` (`down -v` czyści dane) |
| Sama baza | `docker compose -f deploy/compose/docker-compose.yml up -d postgres` |
| Serwis na hoście | `./mvnw -pl services/reels-domain -am -DskipTests install`, potem `./mvnw -pl services/reels-service spring-boot:run -Dspring-boot.run.profiles=local` |
| Stan pobierania | `curl -H "Authorization: Bearer $REELS_API_TOKEN" http://localhost:8083/actuator/health` |
| Notatka z rolki | `curl -H "Authorization: Bearer $REELS_API_TOKEN" http://localhost:8083/reels/api/v1/reels/<kod>/markdown` |
| Obraz z samym yt-dlp | `docker build --target ytdlp -t reels-ytdlp -f services/reels-service/Dockerfile .` |
| Próba pobrania | `docker run --rm -v "$PWD/links.txt:/links.txt:ro" reels-ytdlp probe /links.txt` |

REST wymaga nagłówka `Authorization: Bearer` z wartością `REELS_API_TOKEN` z pliku
`.env`. Bez tej zmiennej aplikacja startuje, ale odrzuca każde żądanie.

Aplikacja słucha na `http://localhost:8083`, baza na `localhost:5433`. Porty nie
kolidują z archonem.

## Nienegocjowalne

- Logika domenowa nie zależy od Springa. `reels-domain` nie ma go na classpathie.
- Instagram, Gemini i Telegram są dostępne tylko przez porty z `reels-domain`.
- Każdy pakiet Javy zaczyna się od `com.pgoogol.reels`.
- Build Javy wyłącznie Mavenem, przez `./mvnw`.
- **Zero `<version>` w POM-ach modułów.** Wersje stoją w root `pom.xml`, a Spring
  wchodzi tam jako importowany BOM.
- Wersje zawsze najnowsze stabilne, dla Javy i Node najnowszy LTS.
- Zmiany schematu bazy wyłącznie przez migracje Flyway.
- Żadnych sekretów w repo, tylko zmienne środowiskowe i `.env.example` z pustymi
  wartościami. Repo jest publiczne: klucz, który wyciekł, trzeba unieważnić.
- `contracts/openapi/` jest źródłem prawdy dla API.
- Nie twórz README ani ADR-ów bez wyraźnej prośby.
- Komunikaty commitów po polsku, w trybie rozkazującym.

## Reguły szczegółowe

Pochodzą z archona i ładują się same przy pracy nad katalogiem:
[`backend.md`](.claude/rules/backend.md), [`frontend.md`](.claude/rules/frontend.md)
i [`reels.md`](.claude/rules/reels.md), czyli to, czego w archonie nie ma.

Polska kopia: [`docs/rules-pl/`](docs/rules-pl/). Zmiana reguły idzie do obu
miejsc naraz.
