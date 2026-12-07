---
description: Krok 4 - bramki jakościowe na zmienionych projektach, tylko pomiar
argument-hint: [SPEC-NNN]
allowed-tools: Read, Grep, Glob, Bash
---

# /runcheck

Spec: $ARGUMENTS (brak → najnowszy spec ze statusem `in-progress`).

## 1. Co się zmieniło

```sh
git diff --name-only HEAD
git ls-files --others --exclude-standard
```

Mapowanie ścieżka → projekt:

| Ścieżka | Projekt |
|---|---|
| `GymBro/**` | `GymBro` |
| `gymbro-watch/**` | `gymbro-watch` |
| `.ai/**`, `.claude/**`, `CLAUDE.md`, `README.md`, `GymBro/docs/**` | dokumentacja - bez bramek |

Wypisz tabelę `Plik | Projekt`.

## 2. Bramki

| Projekt | Bramka | Komenda | Rodzaj | Kiedy |
|---|---|---|---|---|
| `GymBro` | testy JVM (kompiluje też kod aplikacji) | `GymBro/tools/gr.sh :app:testDebugUnitTest` | szybka | zawsze |
| `GymBro` | build APK | `GymBro/tools/gr.sh :app:assembleDebug` | ciężka | zmiana w zasobach, manifeście, Gradle'u albo przed testem na telefonie |
| `GymBro` | schemat bazy | `GymBro/tools/schemat.sh GymBro/kopie/<kopia-po-migracji>.db` | ciężka - wymaga kopii z telefonu po migracji | sekcja 6 speca = TAK |
| `gymbro-watch` | zachowanie | `cd gymbro-watch && node tools/check.js` | szybka | zawsze |
| `gymbro-watch` | losowe scenariusze (ok. 1 min) | `cd gymbro-watch && node tools/fuzz.js` | szybka | zmiana kolejki, wysyłki, `apply` albo sekcja 7 = TAK |
| `gymbro-watch` | paczka (ok. 50 s) | `cd gymbro-watch && zeus build` | ciężka | zawsze - ale zwykle zrobiona już w `/implement` przy kodzie QR; wtedy wpisz wynik stamtąd, jeśli od tego czasu nic się nie zmieniło |

- **Szybkie** uruchamiasz sam, na pierwszym planie.
- **Ciężkie: najpierw zapytaj.** Developer sprawdza sam → `⏳ dev` + komenda do uruchomienia. Ty masz uruchomić → na pierwszym planie, nigdy w tle.
- Zmiana protokołu (sekcja 7) → bramki **obu** projektów, nawet gdy diff dotyka jednego.
- Formatter: w repozytorium nie ma żadnego (ktlint, detekt, spotless, prettier). Nie uruchamiaj niczego zastępczego.

## 3. Wynik

| Bramka | Projekt | Wynik | Uwagi |
|---|---|---|---|

Stany: `✅` przeszła, `❌` padła (z fragmentem błędu), `⏳ dev` czeka na developera, `⚠️ nieuruchomiona` (komenda nie ruszyła - z powodem).

## 4. Werdykt

- Brak `❌` → można do `/commit`. Wypisz kroki weryfikacji ręcznej kryteriów z sekcji 10 speca, których nie pokrywa test.
- Jakikolwiek `❌` → `/improve`.
- Zmiana bez logiki (sam wygląd, napis) → „werdykt końcowy czeka na weryfikację wizualną" (telefon albo zegarek).

Dopisz wynik do dziennika speca (sekcja 13) - jedyna zmiana w plikach, jaką robi ten krok.

## Twarde zasady

- Nic nie naprawiasz. Tylko mierzysz.
- Tylko komendy kanoniczne z tabeli. Żadnego `@Suppress`, `@Ignore`, `// eslint-disable`, wyłączania sprawdzeń w `check.js`, `-x test`, `--offline` ani filtra `--tests` zawężającego pełny przebieg.
- Gradle tylko przez `GymBro/tools/gr.sh`.
- Komenda nie ruszyła (JDK, `zeus` niedostępny, brak kopii bazy) → `⚠️ nieuruchomiona`, nigdy `✅`.
- Nie przechodź do `/improve` ani `/commit` w tej samej turze.

Kończ werdyktem i zdaniem: „Gotowe do `/commit`." albo „Gotowe do `/improve`."
