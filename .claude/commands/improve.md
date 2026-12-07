---
description: Krok 5 - celowane poprawki czerwonych bramek albo uwag z review
argument-hint: [SPEC-NNN]
allowed-tools: Read, Grep, Glob, Write, Edit, Bash, PowerShell, Task, Agent, SendUserFile
---

# /improve

Spec: $ARGUMENTS

Krok opcjonalny - tylko gdy `/runcheck` dał `❌` albo `reviewer` zwrócił REJECTED.

## Kroki

1. **Lista do poprawy**, w kolejności: błędy > ostrzeżenia > kosmetyka. Domyślnie czerwone bramki z ostatniego `/runcheck` albo uwagi blokujące z ostatniego review. Pokaż ją przed pierwszą zmianą.
2. **Dla każdej pozycji:**
   - nazwij przyczynę (co i dlaczego pada), zanim cokolwiek zmienisz
   - minimalna, celowana poprawka - tylko w plikach, których dotyczy przyczyna
   - poprawka błędu znalezionego przez `fuzz.js` → nowy scenariusz w `gymbro-watch/tools/check.js`
3. **Zmienił się `gymbro-watch/`** → nowy kod QR jak w `/implement` (sekcja „Zegarek: kod QR") i obrazek do rozmowy.
4. **Dziennik speca:** co poprawione i dlaczego.
5. Pętla `/improve` → `/runcheck` aż do zieleni - każde przejście uruchamia człowiek.

## Twarde zasady

- Nigdy nie osłabiaj kryterium ani testu, żeby przejść bramkę. Test był błędny → popraw go i napisz w dzienniku, dlaczego. Zachowanie zmieniło się celowo → przepisz test pod nową regułę, nie omijaj jej.
- Żadnego `@Ignore`, `@Suppress`, usuwania asercji ani sprawdzeń z `check.js`.
- Zakres = lista z punktu 1. Inny problem → zgłoś, nie naprawiaj przy okazji.
- Trzecie podejście do tej samej pozycji bez postępu → stop: hipotezy, co próbowałeś, decyzja człowieka.
- Powtarzalna pułapka → zaproponuj wpis do `.ai/lessons.md`; dopisz dopiero po zgodzie.
- Nie uruchamiaj `/runcheck` w tej samej turze.

Kończ zdaniem: „Gotowe do `/runcheck`."
