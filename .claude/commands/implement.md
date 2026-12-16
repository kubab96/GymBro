---
description: Krok 3 - implementacja SPEC-NNN krok po kroku według sekcji 4
argument-hint: [SPEC-NNN]
allowed-tools: Read, Grep, Glob, Write, Edit, Bash, PowerShell, Task, Agent, SendUserFile
---

# /implement

Spec: $ARGUMENTS

## Kroki

1. **Znajdź spec** `.ai/specs/$ARGUMENTS-*.md` i przeczytaj go w całości. Nie ma → zaproponuj `/spec` i stop. Status inny niż `accepted` albo `in-progress` → stop i zapytaj.
2. **Przeczytaj konwencje** projektów z pola Obszar: `CLAUDE.md` (rozdziały o dotykanej okolicy), `.ai/lessons.md`.
3. **Gałąź** z nagłówka speca. `master` - pracuj na nim. Inna, której nie ma → poproś o zgodę na utworzenie, bez zgody stop.
4. **Status `in-progress`**, wiersz w dzienniku.
5. **Realizuj krok po kroku według sekcji 4.** Po każdym kroku krótko: co zrobione, jakie pliki. Cząstki można zlecić subagentowi, ale całość prowadzisz sam. Testy JVM po polsku w odwrotnych apostrofach; komentarze po polsku, o tym dlaczego.
6. **Na bieżąco** aktualizuj sekcję 9 (pliki) i 13 (dziennik).

## Migracja na telefonie: zmiana w bazie (sekcja 6 = TAK)

1. Napisz migrację według konwencji `GymBro/app/src/main/java/pl/gymbro/data/Schema.kt`: podbij `VERSION`, dopisz `Vn_STATEMENTS`, gałąź w `onUpgrade`, a gdy tabela ma powstać też na świeżej instalacji - wywołanie w `onCreate` i nazwę listy w `LISTY` w `GymBro/tools/schemat.sh`. Ciężary przez `roundKg` (`data/Kg.kt`).
2. **Załóż migrację na telefonie sam**, bez pytania - użytkownik podłącza telefon, resztę robisz ty. Telefonu nie ma w `adb devices` → powiedz to wprost, poproś o podłączenie i stop. `adb` i `sqlite3` leżą w `$LOCALAPPDATA/Android/Sdk/platform-tools/`, nie ma ich w PATH. Po kolei:
   - próba migracji na duplikacie najświeższej kopii z `GymBro/kopie/`, testy, `GymBro/tools/gr.sh :app:assembleDebug`
   - czy nie trwa trening (`session.ended_at IS NULL`) - trwa → stop i powiedz
   - `adb shell am force-stop pl.gymbro`, kopia bazy razem z `-journal` do `GymBro/kopie/gymbro-<data>-przed-<co>.db`; `PRAGMA integrity_check` i liczba wierszy. Bez sprawdzonej kopii nie instaluj
   - `adb install -r GymBro/app/build/outputs/apk/debug/app-debug.apk`, otwarcie aplikacji (migracja nakłada się przy pierwszym otwarciu bazy), `files/awarie.txt`
   - kopia `...-po-<co>.db`: wersja, te same liczby wierszy, `GymBro/tools/schemat.sh` na niej
3. Coś się nie zgadza → stop i opis. Nie naprawiaj danych na telefonie i nie wgrywaj kopii z powrotem bez zgody.
4. Zgadza się → wiersz w dzienniku i dalej według sekcji 4. Nie pisz kodu na nowych kolumnach wcześniej. Nie zgaduj nazw kolumn. `git diff` - czy w zmianach bazy nie ma nic spoza migracji.
5. Nigdy nie doklejaj zmian do migracji już nałożonej na telefonie (wersja ≤ `VERSION` z telefonu) - poprawka to nowa wersja.

## Zegarek: kod QR (każda zmiana w `gymbro-watch/`)

Po ostatnim kroku, gdy zmienił się cokolwiek w `gymbro-watch/`:

```powershell
cd gymbro-watch
node tools/check.js
node tools/fuzz.js        # gdy zmiana dotyka kolejki, wysyłki albo apply
zeus.cmd build
zeus.cmd preview -t "Amazfit Balance" *> qr/podglad.txt
node tools/qr.js qr/podglad.txt qr/zegarek-qr.png
```

Obrazek `gymbro-watch/qr/zegarek-qr.png` wyślij do rozmowy (`SendUserFile`), nie pytając. Nie da się (testy padają, `zeus` nie działa) → napisz to wprost na końcu odpowiedzi jako niezałatwione. Kod jest ważny tydzień.

## Pokaz zmian (każda zmiana, na koniec)

Użytkownik ogląda zmianę z obrazka, nie z opisu. Po ostatnim kroku, nie pytając, wyślij do rozmowy (`SendUserFile`, `display: render`) obrazek „było / jest" albo prosty gif, gdy chodzi o ruch lub przejście:

- **Zmiana na ekranie telefonu:** prawdziwe zrzuty (`adb exec-out screencap -p`). Najpierw sprawdź, co jest na wierzchu - nie przejmuj telefonu, gdy użytkownik używa innej aplikacji, i nie rób zrzutów cudzych ekranów. Niczego nie zapisuj w danych tylko po to, żeby zrobić zrzut.
- **Stanu nie da się wywołać bez prawdziwych danych albo telefon jest zajęty:** rysunek z HTML-a z tekstami i kolorami z kodu, podpisany na obrazku, że to rysunek, a nie zrzut.
- **Zegarek:** zrzuty z `gymbro-watch/tools/zrzuty.js` obok kodu QR.
- **Reguła bez ekranu:** 2-4 przykłady z liczbami, było i jest.

Pliki do `build/pokaz/SPEC-NNN.*` (poza repozytorium). Obejrzyj obrazek, zanim go wyślesz. Nie pytaj pod nim o akceptację i nie czekaj - ciąg idzie dalej. Uwagi po fakcie → poprawka jak każda zmiana, z nowym obrazkiem.

## Twarde zasady

- Zakres = spec. Inny problem po drodze → zgłoś albo nowy spec, nie naprawiaj przy okazji.
- Bez nowych zależności w `GymBro/gradle/libs.versions.toml` ani `app/build.gradle.kts` bez zgody.
- Ten sam błąd 3 razy → stop i opis, co próbowałeś.
- Rzeczywistość rozjeżdża się ze specem → najpierw aktualizuj spec (sekcja i dziennik), potem kod.
- Gradle tylko przez `GymBro/tools/gr.sh`, nigdy `gradle` ani `gradlew`.
- Krótkie myślniki (`-`), nigdy długie.
- Ten krok sam niczego nie commituje - robi to `/commit`.

Po pokazie zmian od razu przejdź do `/runcheck` w tej samej turze, bez pytania. Kiedy się zatrzymać: `.ai/README.md`, „Kiedy ciąg staje".
