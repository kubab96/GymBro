# Lekcje

Dodawaj wpisy, gdy odkryjesz nieoczywiste zachowanie. Zapytaj użytkownika przed dopisaniem.

Format: `### [Tag] Tytuł` i 2-3 linie. Tagi: `[GymBro]`, `[gymbro-watch]`, `[CI]`, `[All]`.
Pułapki opisane szerzej siedzą w `CLAUDE.md` („Rzeczy, które łatwo zepsuć") - tu trafia to, co wyszło w pracy według specu.

### [GymBro] Nie ma gradlew - Gradle tylko przez tools/gr.sh

README wspomina `gradlew`, ale go nie ma. `GymBro/tools/gr.sh` ustawia JDK 21 (domyślne jest za nowe dla Gradle 8.9) i woła dystrybucję z cache Android Studio.
Demon zostaje w tle i trzyma katalog projektu - przed zmianą nazwy albo usunięciem folderu `GymBro/tools/gr.sh --stop`.

### [GymBro] Nowe ćwiczenie albo produkt w zestawie wymaga migracji

`Seed.LIBRARY` i `FoodSeed.populate` wstawiają się tylko z `onCreate` i z gałęzi w `onUpgrade`.
Bez nowej gałęzi zmiana zostaje w kodzie, nigdy nie dociera na telefon, a migracja wygląda na udaną. Sekcja 6 speca = TAK.

### [gymbro-watch] zeus build przepuszcza przez rollup także tools/*.js

Dosłowne `require('./check.js')` w skrypcie narzędziowym wywraca build („Could not resolve").
Sąsiedni plik ładuj przez `require(path.join(__dirname, ...))` - tak paczka nie budowała się od 24.11 do 30.11.

### [gymbro-watch] Zaślepka telefonu omija shared/message.js

W `check.js` i `fuzz.js` strona dostaje gotowy `messageBuilder`, więc błąd w powitaniu z Zepp i w limitach żądań przechodzi przez zielone testy - tak 16.12 utknęło 26 poleceń z treningu.
Zmiany w łączności sprawdzaj przez `loadMessage()` (prawdziwy `message.js` na zaślepce Bluetooth), a całą drogę przez `phone.most`.
