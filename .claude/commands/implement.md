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

## Postój: zmiana w bazie (sekcja 6 = TAK)

1. Napisz migrację według konwencji `GymBro/app/src/main/java/pl/gymbro/data/Schema.kt`: podbij `VERSION`, dopisz `Vn_STATEMENTS`, gałąź w `onUpgrade`, a gdy tabela ma powstać też na świeżej instalacji - wywołanie w `onCreate` i nazwę listy w `LISTY` w `GymBro/tools/schemat.sh`. Ciężary przez `roundKg` (`data/Kg.kt`).
2. **Zatrzymaj się.** Wypisz człowiekowi:
   - co przejrzeć: diff `Schema.kt` (listy, gałąź w `onUpgrade`, `onCreate`) i `schemat.sh`
   - co zrobić: kopia bazy z telefonu do `GymBro/kopie/` **przed** instalacją; `GymBro/tools/gr.sh :app:assembleDebug`; `adb install -r GymBro/app/build/outputs/apk/debug/app-debug.apk` i otwarcie aplikacji (migracja nakłada się przy pierwszym otwarciu bazy); kopia **po** migracji do `GymBro/kopie/`; `GymBro/tools/schemat.sh GymBro/kopie/<kopia-po-migracji>.db`
3. Nie pisz kodu na nowych kolumnach przed potwierdzeniem. Nie zgaduj nazw kolumn. Nie instaluj APK na telefonie sam.
4. Po potwierdzeniu: `git diff` - czy w zmianach nie ma nic spoza migracji.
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

## Twarde zasady

- Zakres = spec. Inny problem po drodze → zgłoś albo nowy spec, nie naprawiaj przy okazji.
- Bez nowych zależności w `GymBro/gradle/libs.versions.toml` ani `app/build.gradle.kts` bez zgody.
- Ten sam błąd 3 razy → stop i opis, co próbowałeś.
- Rzeczywistość rozjeżdża się ze specem → najpierw aktualizuj spec (sekcja i dziennik), potem kod.
- Gradle tylko przez `GymBro/tools/gr.sh`, nigdy `gradle` ani `gradlew`.
- Krótkie myślniki (`-`), nigdy długie.
- Bez commitów i pushy.
- Nie uruchamiaj `/runcheck` w tej samej turze.

Kończ zdaniem: „Gotowe do `/runcheck`."
