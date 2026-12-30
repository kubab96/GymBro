package pl.gymbro.gym

import pl.gymbro.data.Phase
import pl.gymbro.data.PlanItem
import pl.gymbro.data.ProgressMode
import pl.gymbro.data.roundKg
import pl.gymbro.data.SetEntry
import pl.gymbro.data.TrainingGoal
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Propozycje zmian w planie, wyliczane po zakończonym treningu.
 *
 * Projekt i uzasadnienie liczb: `docs/progresja.md`.
 *
 * Zasada naczelna: **koszt milczenia jest wyższy niż koszt zbędnej
 * propozycji**. Propozycja, którą się ignoruje, kosztuje jedno spojrzenie;
 * propozycja, której nie było, kosztuje tygodnie stania w miejscu. Przy
 * wątpliwościach mówimy. Wyjątkiem są propozycje zejścia z ciężaru - te
 * kosztują więcej niż spojrzenie, więc przychodzą odznaczone.
 *
 * Z tej samej zasady wynika stosunek do zapasu powtórzeń: **zapas nigdy nie
 * blokuje propozycji, którą uzasadniają same powtórzenia.** Może ją
 * tylko przyspieszyć. Część osób nie wypełni go wcale, część trenuje zawsze
 * do upadku i ma stałe zero - obie muszą dostać sensowne podpowiedzi.
 */
object ProgressionAdvisor {

    /**
     * [REPS_GOAL] i [HOLD] niczego w planie nie zmieniają - to informacja,
     * nie decyzja. Bez nich podwójna progresja działała po cichu: powtórzenia
     * miały rosnąć, ale nikt o tym nie mówił, a karta milczała przez kilka
     * treningów z rzędu i wyglądała jak brak progresji.
     */
    enum class Kind { WEIGHT_UP, REPS_UP, SET_UP, WEIGHT_DOWN, SET_DOWN, HOLD, REPS_GOAL }

    data class Advice(
        val item: PlanItem,
        val kind: Kind,
        /** Nowy cel ciężaru, gdy [kind] go dotyczy. */
        val weightKg: Double? = null,
        /** Nowa górna granica zakresu powtórzeń. */
        val repsTo: Int? = null,
        /** Nowa liczba serii. */
        val sets: Int? = null,
        val reason: String,
        /** Czy zaznaczyć domyślnie. Zejścia i cięcia - nie. */
        val preselected: Boolean
    )

    /** Jedna sesja z punktu widzenia jednego ćwiczenia. */
    data class Outing(val sets: List<SetEntry>) {
        val working: List<SetEntry> = sets.filter { !it.isWarmup }
        val topWeight: Double = working.maxOfOrNull { it.weightKg } ?: 0.0
        val topSets: List<SetEntry> =
            working.filter { abs(it.weightKg - topWeight) < 0.01 }
        val minRir: Int? = if (topSets.isNotEmpty() && topSets.all { it.rir != null }) {
            topSets.minOf { it.rir!! }
        } else null

        /** Powtórzenia na ciężarze roboczym, razem. */
        val totalReps: Int = topSets.sumOf { it.reps }
        val avgReps: Double = if (topSets.isEmpty()) 0.0 else totalReps.toDouble() / topSets.size

        /** Tonaż serii roboczych: suma ciężar x powtórzenia. */
        val tonnage: Double = working.sumOf { it.weightKg * it.reps }

        /** Kiedy była ta sesja - godzina ostatniej serii. Zastój liczy się w tygodniach. */
        val at: Long = sets.maxOfOrNull { it.doneAt } ?: 0L
    }

    /**
     * @param history sesje z tym ćwiczeniem, od najnowszej, wraz z bieżącą.
     * @param rirUseless zapas bez zmienności nic nie niesie - patrz [rirIsUseless].
     * @param weightFlat masa ciała wiarygodnie stoi albo spada - patrz
     *   [ProgressionReview]. false także wtedy, gdy nikt się nie waży: brak
     *   danych to zachowanie domyślne, nie podejrzenie.
     */
    fun advise(
        item: PlanItem,
        history: List<Outing>,
        goal: TrainingGoal,
        phase: Phase,
        rirUseless: Boolean = false,
        daysSincePrevious: Int? = null,
        weightFlat: Boolean = false
    ): Advice? {
        val mode = item.progress
        if (mode == ProgressMode.OFF) return null
        val now = history.firstOrNull() ?: return null

        // ---- Krok 0: czy w ogóle się wypowiadamy ----
        if (now.working.size < 2) return null
        if (now.working.size < item.sets) return null
        if (item.hasTargetWeight && now.topWeight < item.targetKg - 0.01) return null
        if (daysSincePrevious != null && daysSincePrevious > STALE_DAYS) return null

        val previous = history.getOrNull(1)
        val rir = if (rirUseless) null else now.minRir
        val step = stepPercent(item, now.topWeight)

        // Seria odjęta po spadku wyników: najpierw sprawdzamy, czy już wracać.
        // Przed wszystkim innym - inaczej po odbiciu poszedłby ciężar w górę,
        // a odjęta seria zostałaby w planie na zawsze.
        afterSetDown(item, history, phase, rirUseless)?.let { return it }

        // ---- Krok 1 i 2: co podnosić ----
        // Zakres wyczerpany liczymy z sumy powtórzeń, nie z najsłabszej serii.
        // Najsłabsza seria trzymała ciężar w miejscu przy 18/13/11 na zakresie
        // 10-12: dwie serie ponad górę zakresu nic nie znaczyły, bo trzecia
        // wyszła jedenaście.
        val atTop = rangeDone(now.topSets, item.repsTo, item.sets)
        val plenty = rir != null && rir >= RIR_TOO_LIGHT

        // Przepaść: skok duży w stosunku do ciężaru, jak 1 kg przy unoszeniu
        // bokiem z ósemką. Skok sprawdzamy, gdy tylko zwykły zakres do dwunastu jest
        // zrobiony - także wtedy, gdy plan ma już zakres wydłużony na czas
        // przechodzenia przez przepaść. Inaczej przy 8-14 czekalibyśmy na
        // 3 x 14, choć 3 x 13 już wystarcza, żeby udźwignąć wyższy próg.
        val coarse = step != null && step > COARSE_STEP_PERCENT
        if (coarse && goal != TrainingGoal.STRENGTH && item.raisesWeight) {
            val zwyklyZakres = minOf(item.repsTo, LONG_RANGE_REPS)
            if (rangeDone(now.topSets, zwyklyZakres, item.sets)) {
                coarseByTonnage(item, now, rir)?.let { return it }
            }
        }

        // Zakres niedobity i zapasu brak - zostaje zastój, podciągnięcie planu
        // do tego, co faktycznie robisz, a w pozostałych przypadkach cel
        // powtórzeń na następny raz. Nigdy cisza: milczenie przez kilka
        // treningów wyglądało jak zepsuta progresja.
        if (!atTop && !plenty) {
            return stallAdvice(item, history, now, phase, goal, rirUseless, weightFlat)
                ?: catchUp(item, now)
                ?: repsAdvice(item, now, previous)
        }

        // Ciężar ma stać, bo tak wybrano albo ćwiczenie nie ma skoku i nie
        // wiadomo, o ile podnieść - cała progresja idzie w objętość, bez względu na
        // to, jak drobny jest próg. Tylko ze szczytu zakresu: sam zapas przy
        // niedobitym zakresie znaczy "dołóż powtórzeń", a na to jest jeszcze
        // miejsce bez ruszania planu.
        if (!item.raisesWeight) {
            // Brak skoku to nie decyzja „ciężar ma stać", tylko brak drogi
            // w górę - więc zakres może wyjść ponad dwanaście, a zapas przy
            // niedobitym celu daje cel powtórzeń zamiast ciszy.
            if (mode.weight) {
                if (!atTop) return repsAdvice(item, now, previous)
                val bezSkoku = "Zrobiłeś wszystkie powtórzenia, a ćwiczenie nie ma ustawionego skoku"
                return gapAdvice(
                    item, phase, goal,
                    repsReason = "$bezSkoku - dokładamy powtórzeń.",
                    setReason = "$bezSkoku - dokładamy serię."
                )
            }
            return if (atTop) volumeAdvice(
                item, phase, goal,
                "Zrobiłeś wszystkie powtórzenia, a ciężar ma tu stać - dokładamy powtórzeń."
            ) else null
        }

        // Powtórzenia i serie dokładamy do planu, który stoi na ciężarze,
        // na którym faktycznie trenujesz. Bez tego karta mówiła o skoku
        // 30 → 32,5 i wydłużała zakres, a w planie dalej stało 27,5 - po
        // przyjęciu plan miał 8-14 na ciężarze, którego nikt już nie bierze.
        // Najpierw dogonienie, zakres rusza dopiero przy następnym treningu.
        if (coarse && goal != TrainingGoal.STRENGTH && atTop && mode.reps) {
            catchUp(item, now)?.let { return it }
        }

        // Przepaść, której jeszcze nie da się przeskoczyć (sprawdzone wyżej):
        // powtórzenia ponad dwanaście, potem seria - aż równoważność powie, że
        // wyższy ciężar jest w zasięgu.
        // Dotąd zakres stawał na dwunastu i od razu szła seria, a powtórzenia,
        // które jako jedyne przybliżają do skoku, nie rosły wcale.
        if (coarse && goal != TrainingGoal.STRENGTH && atTop && mode.reps) {
            val next = heavier(item, now)
            val naWyzszym = repsAt(now.topSets, now.topWeight, next, rir)
            val przepasc = "Do ${fmt(next)} kg to duży skok - wyszłoby ci tam tylko około " +
                "${powtorzen(naWyzszym)}."
            return gapAdvice(
                item, phase, goal,
                repsReason = "$przepasc Najpierw dołóż powtórzeń na ${fmt(now.topWeight)} kg.",
                setReason = "$przepasc Powtórzeń jest już dużo, więc dokładamy serię."
            )
        }

        // Regula 2-for-2 mowi o dobiciu GORY zakresu, czyli o sytuacji na styk:
        // zrobiles 12 przy zakresie 8-12, wiec poczekajmy, czy to nie byl dobry
        // dzien. Przy przekroczeniu o kilka powtorzen nie ma czego potwierdzac -
        // dwadziescia powtorzen przy gornej granicy dwanascie to nie jest
        // przypadek graniczny, a czekanie wyglada jak brak reakcji.
        val ponad = if (item.repsTo > 0) now.avgReps - item.repsTo else 0.0
        if (ponad < BIG_OVERSHOOT && !confirmedEnough(item, history, step)) {
            return catchUp(item, now) ?: Advice(
                item = item,
                kind = Kind.HOLD,
                repsTo = item.repsTo,
                reason = "Pierwszy raz zrobiłeś wszystkie powtórzenia. Powtórz to jeszcze raz, " +
                    "a potem podniesiemy ciężar.",
                preselected = false
            )
        }

        // Bez ciężaru nie ma czego podnieść.
        if (step == null) return null

        // Gruby skok bez potwierdzenia z równoważności. Przy dużym przekroczeniu
        // celu ciężar jest wyraźnie za lekki i do dziesięciu procent wolno.
        if (coarse && (ponad < BIG_OVERSHOOT || step > BIG_STEP_PERCENT)) {
            return if (mode.reps) volumeAdvice(item, phase, goal)
            else coarseJump(item, now)
        }

        return Advice(
            item = item,
            kind = Kind.WEIGHT_UP,
            weightKg = heavier(item, now),
            reason = weightReason(rir, atTop, bigJump = ponad >= BIG_OVERSHOOT),
            preselected = true
        )
    }

    /**
     * Pozycja planu po przyjeciu czekajacej propozycji.
     *
     * Czysta funkcja, bez bazy, bo to miejsce latwo pomylic: rodzaj jest
     * tekstem, wiec literowka nie wywala kompilacji - po prostu po cichu
     * zmienia nie to pole, co trzeba.
     */
    fun applyTo(item: PlanItem): PlanItem {
        val a = item.advice ?: return item
        return when (a.kind) {
            // Skok przez przepaść niesie też powrót zakresu do dwunastu.
            Kind.WEIGHT_UP.name, Kind.WEIGHT_DOWN.name -> item.copy(
                targetKg = a.weightKg ?: item.targetKg,
                repsTo = a.repsTo ?: item.repsTo
            )
            Kind.REPS_UP.name -> item.copy(repsTo = a.repsTo ?: item.repsTo)
            Kind.SET_UP.name, Kind.SET_DOWN.name -> item.copy(sets = a.sets ?: item.sets)
            else -> item
        }
    }

    /**
     * Czy czekająca propozycja mieści się jeszcze w trybie progresji pozycji.
     *
     * Propozycje czekają przy planie do decyzji, a tryb da się zmienić
     * w międzyczasie. Zejście z ciężaru i dołożenie serii zostają we
     * wszystkich trybach poza wyłączonym - blokady dotyczą tylko dokładania
     * ciężaru i powtórzeń.
     */
    fun stillFits(item: PlanItem): Boolean {
        val a = item.advice ?: return true
        return when (a.kind) {
            Kind.WEIGHT_UP.name -> item.raisesWeight
            Kind.REPS_UP.name, Kind.REPS_GOAL.name -> item.progress.reps
            else -> item.progress != ProgressMode.OFF
        }
    }

    // ---- Ciężar -----------------------------------------------------------

    /**
     * Następny ciężar: zawsze dokładnie jeden skok z planu.
     *
     * Były tu dwa i trzy progi naraz przy zapasie albo dużym przekroczeniu
     * celu, z limitem w procentach. Propozycja, której nie dało się przewidzieć
     * z tego, co ustawiono przy ćwiczeniu, wyglądała jak błąd - a za lekki
     * ciężar i tak ruszy znowu po następnym treningu.
     */
    private fun heavier(item: PlanItem, now: Outing): Double =
        StepLadder.next(now.topWeight, item.plusStep, up = true)

    /**
     * Gruby skok ciężaru, gdy innej drogi nie zostawiono.
     *
     * Zwykle skok ponad pięć procent zamieniamy na dłuższy zakres powtórzeń.
     * Przy wyłączonym dokładaniu powtórzeń tej wymiany nie ma, a milczenie
     * oznaczałoby stanie w miejscu bez końca - więc mówimy o następnym ciężarze
     * wprost, z ostrzeżeniem w powodzie. Odznaczona, jak wszystko, co kosztuje
     * więcej niż spojrzenie.
     */
    private fun coarseJump(item: PlanItem, now: Outing): Advice {
        val next = heavier(item, now)
        return Advice(
            item = item,
            kind = Kind.WEIGHT_UP,
            weightKg = next,
            reason = "Zrobiłeś wszystkie powtórzenia. Do ${fmt(next)} kg to duży skok, " +
                "ale w tym ćwiczeniu nie dokładasz powtórzeń - spróbuj.",
            preselected = false
        )
    }

    /** Skok jako procent obecnego ciężaru. null - nie ma czego podnosić. */
    private fun stepPercent(item: PlanItem, from: Double): Double? =
        if (!item.hasTargetWeight || from <= 0.0) null else item.plusStep / from * 100.0

    /**
     * Ile sesji pod rząd na szczycie zakresu, zanim ruszymy ciężar.
     *
     * Peterson 2010 wymagał dwóch kolejnych treningów. Przy mikroładowaniu
     * (poniżej trzech procent) to zbyt ostrożne - koszt pomyłki to jedna
     * słabsza sesja. Przy grubszym progu wracamy do jego reguły.
     */
    /**
     * Plan ma dogonic to, co naprawde robisz.
     *
     * Ciezar z planu to punkt wyjscia, a nie obowiazek - na silowni zdarza sie
     * wziac wiecej, bo tak wyszlo albo bo akurat stal inny hantel. Dotad plan
     * zostawal wtedy w tyle w nieskonczonosc: trenujesz 39,1 kg, a w planie
     * dalej stoi 36,8 i nic z tego nie wynika.
     *
     * Wystarczy srednio [startReps] powtorzen na serie, liczone z sumy. Warunek
     * „kazda seria od dolu zakresu" trzymal plan na 26,8 kg po 11/9/8/7 na 30:
     * trzydziesci piec powtorzen przepadalo przez jedna siodemke.
     *
     * Za to na ciezszym musi byc komplet serii z planu. Jedna proba na 30 kg
     * i trzy serie na 26,8 to jeszcze nie jest trenowanie na 30.
     */
    private fun catchUp(item: PlanItem, now: Outing): Advice? {
        // Podciągnięcie planu to też dołożenie ciężaru - a ten ma stać.
        if (!item.raisesWeight) return null
        if (!item.hasTargetWeight) return null
        if (now.topWeight <= item.targetKg + 0.01) return null
        if (now.topSets.size < item.sets) return null
        if (!averages(now.topSets.take(item.sets), startReps(item.repsFrom))) return null
        return Advice(
            item = item,
            kind = Kind.WEIGHT_UP,
            weightKg = roundKg(now.topWeight),
            reason = "Na ${fmt(now.topWeight)} kg poszło dobrze - wpisujemy ten ciężar do planu.",
            preselected = true
        )
    }

    // ---- Tonaż ------------------------------------------------------------

    /**
     * Od ilu powtórzeń na serię wolno zacząć na większym ciężarze: dwa poniżej
     * dołu zakresu, czyli sześć przy 8-12.
     *
     * Jedna liczba na trzy pytania: czy ciężar z treningu wpisać do planu, czy
     * skok na następny próg jest w zasięgu i czy ciężar jest już za duży.
     * Przy dwóch różnych granicach ekran treningu kazałby schodzić z ciężaru,
     * który karta właśnie zaproponowała. Konwencja, decyzja użytkownika -
     * patrz `docs/progresja.md`.
     */
    fun startReps(repsFrom: Int): Int =
        if (repsFrom <= 0) 0 else (repsFrom - START_BELOW_RANGE).coerceAtLeast(1)

    /**
     * Czy serie mają średnio co najmniej [perSet] powtórzeń.
     *
     * Z sumy, nigdy z najsłabszej serii: 9/8/7/5 to dobry trening i jedna
     * piątka na końcu nie może przekreślać całości.
     */
    fun averages(sets: List<SetEntry>, perSet: Int): Boolean =
        sets.sumOf { it.reps } >= sets.size * perSet

    /**
     * Czy zakres powtórzeń jest wyczerpany na tym ciężarze.
     *
     * Suma powtórzeń co najmniej taka, jakby każda seria dobiła górę zakresu.
     * Przy stałym ciężarze suma powtórzeń to tonaż podzielony przez ciężar,
     * więc to jest warunek tonażowy: zrobiłeś tyle pracy, ile daje pełny zakres.
     *
     * Słaba seria niczego nie blokuje, także przy 20/16/7/5: liczy się całość.
     * Dolna granica na pojedynczą serię była tu do grudnia 2026 i trzymała
     * ciężar w miejscu po treningach, w których pracy było dosyć.
     *
     * Liczą się tylko serie z planu, pierwsze w kolejności - seria ponad plan
     * nie dobija zakresu. 13/12/10/8 przy planie 3 x 8-12 dawało sumę 43 na
     * wymagane 36 i zakres wychodził wyczerpany, choć dwie z trzech serii
     * z planu nie doszły do dwunastu. Karta mówiła wtedy o przepaści do
     * następnego progu zamiast podciągnąć plan do ciężaru, na którym poszło.
     *
     * Wspólne z [ProgressionEngine] - inaczej zegarek proponowałby ten sam
     * ciężar, a karta po treningu wyższy.
     */
    fun rangeDone(sets: List<SetEntry>, repsTo: Int, plannedSets: Int = sets.size): Boolean {
        if (repsTo <= 0 || sets.isEmpty()) return false
        if (sets.size < plannedSets) return false
        val zPlanu = if (plannedSets > 0) sets.take(plannedSets) else sets
        return averages(zPlanu, repsTo)
    }

    /**
     * Cel powtórzeń na serię na następny trening: średnia plus jedno, nie
     * wyżej niż góra zakresu.
     *
     * Średnia, bo jedna słaba seria nie może cofać celu całego ćwiczenia.
     * Ta sama liczba idzie na zegarek jako propozycja pierwszej serii.
     */
    fun repsGoal(sets: List<SetEntry>, repsFrom: Int, repsTo: Int): Int {
        if (sets.isEmpty()) return repsFrom
        val avg = sets.sumOf { it.reps } / sets.size
        return (avg + 1).coerceAtLeast(repsFrom).coerceAtMost(repsTo)
    }

    /**
     * Zakres jeszcze niewyczerpany: cel powtórzeń albo „bez zmian" z powodem.
     *
     * Porównanie z poprzednim razem idzie po tonażu - przy stałym ciężarze to
     * suma powtórzeń, przy zmienionym uwzględnia też ciężar. Gdy tonaż rośnie,
     * mówimy, ile powtórzeń celować następnym razem. Gdy spadł, mówimy to
     * wprost z liczbami: bez tego wydawało się, że zrobiłeś więcej, a karta
     * milczała bez powodu.
     */
    private fun repsAdvice(item: PlanItem, now: Outing, previous: Outing?): Advice? {
        if (item.repsTo <= 0) return null
        if (!item.progress.reps) return null
        val goal = repsGoal(now.topSets, item.repsFrom, item.repsTo)
        val przy = if (item.hasTargetWeight) " na ${fmt(now.topWeight)} kg" else ""
        val zmiana = previous?.takeIf { it.tonnage > 0.0 }?.let {
            (now.tonnage - it.tonnage) / it.tonnage * 100.0
        }
        // Tonaż to słowo z podręcznika, nie z siłowni. Na karcie zostaje sam
        // kierunek i procent - kilogramy razy powtórzenia nikomu nic nie mówiły.
        val porownanie = zmiana?.roundToInt()?.let { pct ->
            when {
                pct > 0 -> "Łącznie zrobiłeś o $pct% więcej niż poprzednio."
                pct < 0 -> "Łącznie zrobiłeś o ${-pct}% mniej niż poprzednio."
                else -> "Łącznie zrobiłeś tyle samo co poprzednio."
            }
        }

        if (zmiana != null && zmiana < 0.0) {
            return Advice(
                item = item,
                kind = Kind.HOLD,
                repsTo = goal,
                reason = "$porownanie Zostań$przy i celuj w ${powtorzen(goal)} w serii.",
                preselected = false
            )
        }
        return Advice(
            item = item,
            kind = Kind.REPS_GOAL,
            // Cel liczy się z serii na ciężarze z treningu, nie z planu. Bez
            // tego karta po 30 kg mówiła „9 powtórzeń przy 26,8 kg".
            weightKg = if (item.hasTargetWeight) roundKg(now.topWeight) else null,
            repsTo = goal,
            reason = listOfNotNull(porownanie, kiedyWyzej(item, now)).joinToString(" "),
            preselected = true
        )
    }

    /**
     * Co trzeba zrobić, żeby ciężar ruszył. Gdy trenujesz ciężej niż w planie,
     * bliższy jest inny cel: wpisanie tego ciężaru do planu, nie pełny zakres.
     */
    private fun kiedyWyzej(item: PlanItem, now: Outing): String {
        // Bez skoku ciężar nie ruszy nigdy - obiecywanie go byłoby nieprawdą.
        if (!item.raisesWeight) return "Gdy zrobisz ${item.sets} x ${item.repsTo}, dołożymy powtórzeń."
        val start = startReps(item.repsFrom)
        val ponadPlan = item.hasTargetWeight &&
            now.topWeight > item.targetKg + 0.01
        if (!ponadPlan || start == 0) {
            return "Ciężar pójdzie w górę, gdy zrobisz ${item.sets} x ${item.repsTo}."
        }
        val serie = if (item.sets == 1) "1 serii" else "${item.sets} seriach"
        return "${fmt(now.topWeight)} kg wejdzie do planu, gdy w $serie zrobisz razem " +
            "co najmniej ${powtorzen(item.sets * start)}."
    }

    /**
     * Gruby próg, ale sprawdzony tonażem: czy na następnym progu zrobisz
     * co najmniej [startReps] powtórzeń.
     *
     * Powtórzenia na wyższym ciężarze szacujemy z równoważności (Epley), od
     * średniej z tego treningu. Przy parze hantli skok to dziewięć-jedenaście
     * procent i dotąd zawsze przegrywał z wydłużaniem zakresu. Przy 3 x 12
     * na 16,8 kg wychodzi siedem powtórzeń na 18,6, czyli dosyć, żeby tam
     * zacząć - a na 20,4 cztery, więc przy takim progu rosną powtórzenia.
     */
    private fun coarseByTonnage(item: PlanItem, now: Outing, rir: Int?): Advice? {
        val next = heavier(item, now)
        val reps = repsAt(now.topSets, now.topWeight, next, rir)
        if (reps < startReps(item.repsFrom)) return null
        // Zakres wydłużony na czas przepaści wraca do dwunastu razem ze skokiem:
        // był mostem, nie celem. Bez tego po skoku na 18 kg plan dalej kazałby
        // dobijać czternastu, a ciężar stałby kolejne tygodnie. Zakres z dołem
        // od dwunastu wzwyż (łydki 15-20) jest wyborem, nie mostem - zostaje.
        val zakres = if (item.repsTo > LONG_RANGE_REPS && item.repsFrom < LONG_RANGE_REPS) {
            LONG_RANGE_REPS
        } else null
        return Advice(
            item = item,
            kind = Kind.WEIGHT_UP,
            weightKg = next,
            repsTo = zakres,
            reason = "Zrobiłeś wszystkie powtórzenia, więc czas na ${fmt(next)} kg - " +
                "powinno wyjść około ${powtorzen(reps)} w serii.",
            preselected = true
        )
    }

    // Dwa miejsca, nie jedno: 36,15 to 35 z talerzykiem, a „36,2" to ciężar,
    // którego nikt nie ustawi.
    private fun fmt(v: Double): String = Loading.fmt(v)

    private fun confirmedEnough(item: PlanItem, history: List<Outing>, step: Double?): Boolean {
        if (step == null || step <= FINE_STEP_PERCENT) return true
        val now = history.firstOrNull() ?: return false
        val previous = history.getOrNull(1) ?: return false
        val sameWeight = abs(previous.topWeight - now.topWeight) < 0.01
        return sameWeight && rangeDone(previous.topSets, item.repsTo, item.sets)
    }

    private fun weightReason(rir: Int?, atTop: Boolean, bigJump: Boolean = false): String {
        if (bigJump) {
            return "Zrobiłeś dużo więcej powtórzeń, niż zakłada plan - czas na większy ciężar."
        }
        return when {
            rir != null && rir >= RIR_TOO_LIGHT -> "Każda seria skończyła się z dużym zapasem - ciężar jest za lekki."
            atTop -> "Zrobiłeś wszystkie powtórzenia - czas na większy ciężar."
            else -> "Zostało ci sporo zapasu - ciężar może pójść w górę."
        }
    }

    /** „1 powtórzenie", „3 powtórzenia", „8 powtórzeń" - karta mówi pełnym słowem. */
    private fun powtorzen(n: Int): String {
        val slowo = when {
            n == 1 -> "powtórzenie"
            n % 10 in 2..4 && n % 100 !in 12..14 -> "powtórzenia"
            else -> "powtórzeń"
        }
        return "$n $slowo"
    }

    // ---- Objętość ---------------------------------------------------------

    /**
     * Gdy ciężaru nie da się ruszyć drobno - rosną powtórzenia, potem serie.
     *
     * Najpierw zakres, bo to tańsze niż dokładanie serii i nie wydłuża
     * treningu. Serie dopiero, gdy zakres zrobił się na tyle długi, że dalsze
     * wydłużanie zmieniłoby charakter ćwiczenia.
     */
    private fun volumeAdvice(
        item: PlanItem,
        phase: Phase,
        goal: TrainingGoal,
        repsReason: String = "Zrobiłeś wszystkie powtórzenia, ale do następnego ciężaru jest duży skok - najpierw dołóż powtórzeń."
    ): Advice? {
        if (item.repsTo in 1 until LONG_RANGE_REPS) {
            // Krótki zakres, ale powtórzeń nie wolno dokładać. Seria nie jest
            // tu zamiennikiem: dokładamy ją dopiero po wyczerpaniu zakresu,
            // a ten wyczerpany nie jest - po prostu ma stać.
            if (!item.progress.reps) return null
            return Advice(
                item = item,
                kind = Kind.REPS_UP,
                repsTo = minOf(item.repsTo + REPS_BUMP, LONG_RANGE_REPS),
                reason = repsReason,
                preselected = true
            )
        }

        // Na redukcji nie dokładamy objętości - regeneracja jest ograniczona.
        if (phase == Phase.CUT) return null
        // Dla samej siły dokładanie serii ma słabe uzasadnienie: Schoenfeld
        // 2018 nie znalazł różnicy w sile miedzy jedna a pieciu seriami.
        if (goal == TrainingGoal.STRENGTH) return null
        if (item.sets >= MAX_SETS) return null

        return Advice(
            item = item,
            kind = Kind.SET_UP,
            sets = item.sets + 1,
            reason = "Zrobiłeś wszystkie powtórzenia - dokładamy serię.",
            preselected = true
        )
    }

    /**
     * Zakres wyczerpany, a następny ciężar jeszcze poza zasięgiem.
     *
     * Najpierw powtórzenia, potem seria, z wyższą granicą zakresu niż zwykle.
     * Dwanaście to granica wtedy, gdy ciężar może rosnąć; tutaj nie może,
     * a Schoenfeld 2021 nie widzi różnicy w masie między kilkoma a kilkunastoma powtórzeniami przy podobnym wysiłku.
     * Piętnaście to stara granica z tego dokumentu, konwencja.
     */
    private fun gapAdvice(
        item: PlanItem,
        phase: Phase,
        goal: TrainingGoal,
        repsReason: String,
        setReason: String
    ): Advice? {
        if (item.progress.reps && item.repsTo in 1 until GAP_RANGE_REPS) {
            return Advice(
                item = item,
                kind = Kind.REPS_UP,
                repsTo = minOf(item.repsTo + REPS_BUMP, GAP_RANGE_REPS),
                reason = repsReason,
                preselected = true
            )
        }
        if (phase == Phase.CUT) return null
        if (goal == TrainingGoal.STRENGTH) return null
        if (item.sets >= MAX_SETS) return null
        return Advice(
            item = item,
            kind = Kind.SET_UP,
            sets = item.sets + 1,
            reason = setReason,
            preselected = true
        )
    }

    /**
     * Ile powtórzeń wyjdzie na ciężarze [to], sądząc po seriach na [from].
     *
     * Równoważność Epleya od średniej. Celowo nie sam tonaż: 3 x 12 na 10 kg
     * to tyle co 3 x 8 na 14 kg, a z równoważności na 14 kg wychodzi jedno
     * powtórzenie. Serie też tu nie wchodzą - czwarta seria nie sprawia, że
     * pojedyncza staje się cięższa.
     *
     * Wspólne z [ProgressionEngine], żeby zegarek i karta zgadzały się, czy
     * skok jest już w zasięgu.
     *
     * [rir] to zapas, który dolicza się do powtórzeń: 9 z zapasem 4 to
     * w praktyce 13. Bez tego seria z dużym zapasem uznawała skok za
     * niemożliwy, choć sam zapas mówi, że ciężar jest za lekki. null, gdy
     * zapasu nie ma albo nie jest wiarygodny ([rirIsUseless]).
     */
    fun repsAt(sets: List<SetEntry>, from: Double, to: Double, rir: Int? = null): Int {
        if (sets.isEmpty() || from <= 0.0 || to <= 0.0) return 0
        val avg = sets.sumOf { it.reps }.toDouble() / sets.size + (rir ?: 0).coerceAtLeast(0)
        val oneRm = from * (1.0 + avg / EPLEY_DIVISOR)
        return (EPLEY_DIVISOR * (oneRm / to - 1.0)).toInt().coerceAtLeast(0)
    }

    // ---- Zastój -----------------------------------------------------------

    /*
     * Reguły z tej części to praktyka trenera (A. Czerw), nie wynik badań -
     * patrz `docs/progresja.md`, krok 6. Dotąd zastój liczył się w sesjach
     * (trzy, na redukcji sześć) i zawsze kończył się propozycją zejścia
     * z ciężaru o dziesięć procent. Na masie to odpowiedź na odwrót: wyniki
     * stoją, bo bodźca jest za mało, a zejście go jeszcze zmniejsza.
     */

    /**
     * Wynik jednej sesji jako jedna liczba: szacowany ciężar maksymalny ze
     * średniej serii na ciężarze roboczym. Dzięki temu „więcej powtórzeń",
     * „większy ciężar" i - przy wiarygodnym zapasie - „lżej poszło" dają się
     * porównać ze sobą.
     *
     * Ćwiczenie bez ciężaru (podciąganie z masą ciała) porównuje same
     * powtórzenia.
     */
    private fun score(o: Outing, withRir: Boolean): Double {
        val reps = o.avgReps + if (withRir) (o.minRir ?: 0).coerceAtLeast(0) else 0
        if (o.topWeight <= 0.0) return reps
        return o.topWeight * (1.0 + reps / EPLEY_DIVISOR)
    }

    /** Zapas liczy się do wyniku tylko wtedy, gdy podano go wszędzie, gdzie porównujemy. */
    private fun rirComparable(outings: List<Outing>, rirUseless: Boolean): Boolean =
        !rirUseless && outings.all { it.minRir != null }

    /**
     * Wyniki stoją: od [STALL_WEEKS] tygodni żadna sesja nie pobiła najlepszej
     * sprzed tego okresu - ani ciężarem, ani wynikiem.
     *
     * W tygodniach, nie w sesjach: ćwiczenie robione raz w tygodniu po trzech
     * sesjach miało za sobą trzy tygodnie, a robione trzy razy w tygodniu -
     * jeden, i oba dostawały tę samą diagnozę. Porównanie idzie do sesji
     * z poprzednich czterech tygodni, nie z całej historii - rekord sprzed
     * pół roku, przed przerwą, nie jest punktem odniesienia.
     */
    private fun stalled(history: List<Outing>, rirUseless: Boolean): Boolean {
        val now = history.firstOrNull() ?: return false
        if (now.at <= 0L) return false
        val windowStart = now.at - STALL_WEEKS * WEEK_MS
        val window = history.filter { it.at > windowStart }
        val before = history.filter { it.at <= windowStart && it.at > windowStart - STALL_WEEKS * WEEK_MS }
        if (window.size < STALL_MIN_OUTINGS || before.isEmpty()) return false

        val withRir = rirComparable(window + before, rirUseless)
        val best = before.maxOf { score(it, withRir) }
        val heaviest = before.maxOf { it.topWeight }
        return window.none { it.topWeight > heaviest + 0.01 || score(it, withRir) > best + 1e-6 }
    }

    /**
     * Wyniki spadają: dwie ostatnie sesje wyraźnie słabsze od najlepszej
     * z czterech tygodni przed nimi.
     *
     * Dwie, bo jeden słaby dzień to niewyspanie, nie trend. I tylko na tym
     * samym albo lżejszym ciężarze: po podbiciu ciężaru powtórzeń jest mniej
     * z definicji, a równoważność Epleya tego nie wyrównuje - 12 na 80 kg
     * i 9 na 81,4 wychodziło jako spadek o pięć procent.
     */
    private fun falling(history: List<Outing>, rirUseless: Boolean): Boolean {
        val now = history.getOrNull(0) ?: return false
        val prev = history.getOrNull(1) ?: return false
        val earlier = history.drop(2).filter { it.at >= prev.at - STALL_WEEKS * WEEK_MS }
        if (earlier.isEmpty()) return false

        val withRir = rirComparable(earlier + now + prev, rirUseless)
        val best = earlier.maxBy { score(it, withRir) }
        val limit = score(best, withRir) * (1.0 - DROP_PERCENT / 100.0)
        return listOf(now, prev).all {
            it.topWeight <= best.topWeight + 0.01 && score(it, withRir) < limit
        }
    }

    private fun stallAdvice(
        item: PlanItem,
        history: List<Outing>,
        now: Outing,
        phase: Phase,
        goal: TrainingGoal,
        rirUseless: Boolean,
        weightFlat: Boolean
    ): Advice? {
        if (item.repsTo <= 0) return null

        if (falling(history, rirUseless)) return fallingAdvice(item, now, phase)
        if (!stalled(history, rirUseless)) return null

        // Cztery tygodnie poniżej dołu zakresu to nie brak bodźca, tylko za
        // duży ciężar - seria więcej nic tu nie da, w żadnej fazie. Z sumy,
        // bo 11/9/8/7 to trening w zakresie, choć ostatnia seria ma siedem.
        if (!averages(now.topSets.take(item.sets), item.repsFrom)) {
            return weightDown(
                item, now,
                "Od $STALL_WEEKS tygodni nie dochodzisz do ${powtorzen(item.repsFrom)} w serii. " +
                    "Lżejszy ciężar pozwoli znowu ruszyć."
            )
        }

        // Na redukcji utrzymanie ciężaru jest sukcesem, nie zastojem.
        if (phase == Phase.CUT) {
            val przy = if (item.hasTargetWeight) " ${fmt(now.topWeight)} kg" else " wynik"
            return Advice(
                item = item,
                kind = Kind.HOLD,
                reason = "Na redukcji utrzymujesz$przy od $STALL_WEEKS tygodni - to sukces, nie zastój.",
                preselected = false
            )
        }

        // Dla samej siły serie mają słabe uzasadnienie (krok 5), a przy
        // komplecie serii nie ma już czego dokładać - zostaje stare zejście.
        if (goal == TrainingGoal.STRENGTH || item.sets >= MAX_SETS) {
            return weightDown(
                item, now,
                "Od $STALL_WEEKS tygodni wyniki stoją w miejscu. Lżejszy ciężar pozwoli znowu ruszyć."
            )
        }

        // Na masie wyniki bez ruchu przy wadze bez ruchu znaczą zwykle za mało
        // jedzenia, nie za mało serii. Tylko przy wiarygodnym ważeniu - kto
        // się nie waży, dostaje serię jak wszyscy.
        if (phase == Phase.BULK && weightFlat) {
            return Advice(
                item = item,
                kind = Kind.HOLD,
                reason = "Od $STALL_WEEKS tygodni wyniki stoją, a waga nie rośnie - na masie to zwykle " +
                    "za mało jedzenia. Dołóż około 250 kcal dziennie, zanim dołożysz serię.",
                preselected = false
            )
        }

        return Advice(
            item = item,
            kind = Kind.SET_UP,
            sets = item.sets + 1,
            reason = "Od $STALL_WEEKS tygodni wyniki stoją w miejscu - dokładamy jedną serię.",
            preselected = true
        )
    }

    /**
     * Wyniki spadają: mniej serii, nie mniej ciężaru.
     *
     * Na masie i przy utrzymaniu to odpoczynek na jeden-dwa treningi, po
     * którym seria wraca ([afterSetDown]). Na redukcji - stała zmiana, bo
     * w deficycie regeneracja jest ograniczona na dłużej. Poniżej dwóch serii
     * nie schodzimy: doradca milczy przy jednej serii (krok 0), więc ostatnia
     * odjęta seria wyłączałaby mu ćwiczenie.
     */
    private fun fallingAdvice(item: PlanItem, now: Outing, phase: Phase): Advice? {
        if (item.sets <= MIN_SETS) {
            return weightDown(
                item, now,
                "Od dwóch treningów wyniki spadają, a serii mniej już nie ma. Lżejszy ciężar pozwoli znowu ruszyć."
            )
        }
        return Advice(
            item = item,
            kind = Kind.SET_DOWN,
            sets = item.sets - 1,
            reason = if (phase == Phase.CUT) {
                "Od dwóch treningów wyniki spadają. Na redukcji odejmujemy serię, ciężar zostaje."
            } else {
                "Od dwóch treningów wyniki spadają. Zrób jeden-dwa treningi o serię mniej, " +
                    "potem wrócimy do ${item.sets}."
            },
            preselected = false
        )
    }

    /**
     * Co dalej po serii odjętej przy spadku wyników.
     *
     * Bez osobnego zapisu w bazie: odjęcie widać w historii - ostatnie jeden
     * albo dwa treningi mają serię mniej niż te przed nimi, a te przed nimi
     * spadały. Serię zmniejszoną ręcznie w edytorze odróżnia właśnie ten
     * spadek - bez niego nic tu nie wraca.
     *
     * Masa i utrzymanie: seria wraca, gdy wynik się odbił, a najpóźniej po
     * dwóch treningach. Redukcja: tylko po odbiciu - inaczej dalej działa
     * zwykła reguła spadku i może odjąć kolejną.
     */
    private fun afterSetDown(
        item: PlanItem,
        history: List<Outing>,
        phase: Phase,
        rirUseless: Boolean
    ): Advice? {
        val j = history.indexOfFirst { it.working.size > item.sets }
        if (j !in 1..2) return null
        if (history.take(j).any { it.working.size != item.sets }) return null
        val before = history.drop(j)
        if (!falling(before, rirUseless)) return null

        val withRir = rirComparable(listOf(history[0], history[j]), rirUseless)
        val recovered = score(history[0], withRir) > score(history[j], withRir) + 1e-6
        if (recovered || (j == 2 && phase != Phase.CUT)) {
            return Advice(
                item = item,
                kind = Kind.SET_UP,
                sets = item.sets + 1,
                reason = if (recovered) {
                    "Wyniki się odbiły - wracamy do ${item.sets + 1} serii."
                } else {
                    "Dwa treningi z serią mniej za tobą - wracamy do ${item.sets + 1} serii."
                },
                preselected = true
            )
        }
        if (j == 1) {
            return Advice(
                item = item,
                kind = Kind.HOLD,
                reason = "Wyniki jeszcze nie wróciły - zostań przy ${item.sets} seriach jeszcze jeden trening.",
                preselected = false
            )
        }
        return null
    }

    /**
     * Zejście o około [DELOAD_PERCENT]%, liczone całymi skokami.
     *
     * null, gdy lżejszego nie ma (jeden skok od zera, sama masa ciała) - wtedy
     * dalsze kroki dają cel powtórzeń, zamiast zejścia donikąd.
     */
    private fun weightDown(item: PlanItem, now: Outing, reason: String): Advice? {
        val target = StepLadder.backOff(now.topWeight, item.plusStep, 1.0 - DELOAD_PERCENT / 100.0)
            ?: return null
        return Advice(
            item = item,
            kind = Kind.WEIGHT_DOWN,
            weightKg = target,
            reason = reason,
            preselected = false
        )
    }

    // ---- Wiarygodność zapasu ----------------------------------------------

    /**
     * Czy zapas powtórzeń niesie jakąkolwiek informację.
     *
     * Jeśli ktoś wpisuje wszędzie zero albo wszędzie 3+, to nie jest pomiar,
     * tylko sposób wypełniania pola. Sygnał bez zmienności jest gorszy niż
     * jego brak, bo udaje wiedzę - wracamy wtedy do samych powtórzeń.
     */
    fun rirIsUseless(all: List<SetEntry>): Boolean {
        val values = all.filter { !it.isWarmup }.mapNotNull { it.rir }
        if (values.size < MIN_RIR_SAMPLE) return true
        return values.distinct().size <= 1
    }

    // ---- Liczby -----------------------------------------------------------

    /** Zapas, od którego ciężar uznajemy za zdecydowanie za lekki. */
    private const val RIR_TOO_LIGHT = 3

    /** O ile powtórzeń poniżej dołu zakresu wolno zacząć - patrz [startReps]. */
    private const val START_BELOW_RANGE = 2

    /** Powyżej tego procentu skok ciężaru jest za gruby - patrz docs. */
    private const val COARSE_STEP_PERCENT = 5.0

    /** Poniżej tego procentu nie wymagamy potwierdzenia z drugiej sesji. */
    private const val FINE_STEP_PERCENT = 3.0

    /** Do tego procentu gruby skok wolno zrobić po dużym przekroczeniu celu. */
    private const val BIG_STEP_PERCENT = 10.0

    /** Od ilu powtórzeń ponad cel nie czekamy na potwierdzenie z drugiego treningu. */
    private const val BIG_OVERSHOOT = 3

    private const val EPLEY_DIVISOR = 30.0

    /**
     * Górna granica zakresu, do której wolno go wydłużać - potem seria.
     *
     * Było 15. Schoenfeld 2021 nie znajduje strefy hipertrofii: przy podobnym
     * wysiłku masa rośnie od około 30% 1RM w górę. Ale ten sam przegląd
     * nazywa umiarkowany ciężar najbardziej efektywną drogą, a lekki -
     * bardziej męczącym i dłuższym. Dwanaście to więc wybór użytkownika
     * w granicach, które literatura dopuszcza, nie jej wynik.
     */
    private const val LONG_RANGE_REPS = 12

    private const val REPS_BUMP = 2

    /** Granica zakresu, gdy do następnego ciężaru jest przepaść. */
    private const val GAP_RANGE_REPS = 15

    /** Górna granica objętości: Baz-Valle podaje 12-20 serii na partię. */
    private const val MAX_SETS = 6

    /** Ile tygodni bez poprawy to zastój. Praktyka trenera, nie badanie. */
    const val STALL_WEEKS = 4

    /** Ile sesji w tym okresie, żeby mówić o zastoju, a nie o rzadkim treningu. */
    private const val STALL_MIN_OUTINGS = 3

    /**
     * Od ilu procent gorszego wyniku mówimy o spadku. Dwa i pół procent
     * szacowanego maksimum to mniej więcej jedno powtórzenie mniej w każdej
     * serii przy dziesięciu. Konwencja.
     */
    private const val DROP_PERCENT = 2.5

    /** Poniżej tylu serii nie odejmujemy - patrz [fallingAdvice]. */
    private const val MIN_SETS = 2

    private const val WEEK_MS = 7L * 24 * 60 * 60 * 1000

    private const val DELOAD_PERCENT = 10.0

    /** Po tylu dniach przerwy to powrót, nie progresja. */
    private const val STALE_DAYS = 21

    private const val MIN_RIR_SAMPLE = 6
}
