package pl.gymbro.data

import kotlin.math.roundToInt

/**
 * Model dziedzinowy aplikacji.
 *
 * Te typy nie wiedzą nic o SQLite ani o Compose - są czystym Kotlinem. Dzięki temu
 * warstwę przechowywania (dziś SQLite, kiedyś równie dobrze Room albo backend)
 * da się wymienić bez dotykania logiki i interfejsu.
 */

enum class Equipment {
    BARBELL,
    DUMBBELL_PAIR,
    DUMBBELL_SINGLE,
    CABLE,
    MACHINE,
    BODYWEIGHT,

    /**
     * Kettlebell - gotowy ciężar w jednej ręce, nie składany z talerzy.
     *
     * Osobno od hantla, bo hantel przy ograniczonych obciążeniach liczy się
     * z talerzy na uchwycie - a kettlebella nikt nie skręca z krążków.
     * Liczony jak maszyna: stały krok (4 kg, patrz [Seed.kettlebellSteps]).
     */
    KETTLEBELL,

    /** Gumy oporowe. Bez ciężaru w kilogramach - opór idzie z koloru gumy. */
    BAND;

    /** Czy ciężar tego sprzętu składamy z talerzy, czy bierzemy jako gotową liczbę. */
    val isPlateLoaded: Boolean
        get() = this == BARBELL || this == DUMBBELL_PAIR || this == DUMBBELL_SINGLE

    /** Jak opisać ciężar w interfejsie. */
    val weightUnitLabel: String
        get() = when (this) {
            DUMBBELL_PAIR, DUMBBELL_SINGLE -> "kg / hantel"
            BODYWEIGHT -> "masa ciała"
            else -> "kg"
        }

    companion object {
        fun fromName(s: String?): Equipment =
            entries.firstOrNull { it.name == s } ?: MACHINE
    }
}

data class Exercise(
    val id: Long = 0,
    val name: String,
    val equipment: Equipment,
    val muscleGroup: String,
    val isCustom: Boolean = false,

    /** Na czym robisz to ćwiczenie - stąd biorą się jego ciężary i krok plusa. */
    val gear: GearItem = GearItem.of(equipment)
)

/**
 * Program treningowy - zbiór jednostek tworzących całość.
 *
 * Ten poziom istnieje, bo plan to nie pojedynczy trening, tylko schemat:
 * FBW składa się z A, B i C, PPL z Push, Pull i Legs. Bez tego rozróżnienia
 * jednostki z różnych schematów leżałyby w jednym worku, a przełączenie się
 * na inny program wymagałoby kasowania poprzedniego.
 *
 * Aktywny jest dokładnie jeden - jego jednostki dostaje zegarek i od niego
 * zaczyna ekran treningu, na którym da się wybrać też inny.
 *
 * W interfejsie nazywa się „plan treningowy"; patrz `ui/ProgramListScreen.kt`.
 */
data class Program(
    val id: Long = 0,
    val name: String,
    val note: String? = null,
    val position: Int = 0,
    val isActive: Boolean = false
)

/**
 * Pozycja w kolejności treningów planu (`program_slot`).
 *
 * Ta sama jednostka może stać w niej kilka razy i może pochodzić z innego
 * planu - wtedy [fromProgram] niesie jego nazwę. Numer zero ma pozycja
 * jeszcze niezapisana, a w szkicu na ekranie - ujemny.
 */
data class OrderSlot(
    val id: Long = 0,
    val plan: Plan,
    val fromProgram: String? = null
)

/** Jednostka treningowa w rotacji - np. A, B, C albo Push, Pull, Legs. */
data class Plan(
    val id: Long = 0,
    val name: String,
    val position: Int,
    val programId: Long? = null,
    /** Dzień tygodnia 1-7; null, gdy jednostka nie ma stałego dnia. */
    val day: Int? = null
)

/** Ćwiczenie wewnątrz planu, razem z zadanymi seriami i ciężarem. */
/**
 * Propozycja progresji czekajaca przy pozycji planu.
 *
 * Trzymana w bazie, a nie liczona w locie: ma przetrwac zamkniecie aplikacji
 * i czekac na decyzje. Kolejny trening nadpisuje poprzednia, wiec zawsze jest
 * najwyzej jedna i zawsze dotyczy ostatniej sesji.
 */
data class StoredAdvice(
    /** Nazwa wariantu z ProgressionAdvisor.Kind. */
    val kind: String,
    val weightKg: Double? = null,
    val repsTo: Int? = null,
    val sets: Int? = null,
    val reason: String = "",
    /** Co zrobiles ostatnio, zeby bylo z czym porownac. */
    val last: String = "",
    val sessionId: Long = 0,
    /** Czy plakietka przy zakladce zostala juz zobaczona. */
    val seen: Boolean = false
)

/** Cel powtórzeń, od którego zaczyna nowe ćwiczenie. */
const val DEFAULT_REP_GOAL = 12

/** Koniec skali przy wybieraniu celu powtórzeń. */
const val MAX_REP_GOAL = 50

data class PlanItem(
    val id: Long = 0,
    val planId: Long,
    val exerciseId: Long,
    val position: Int,
    val targetKg: Double,
    val sets: Int,
    val repsFrom: Int,
    val repsTo: Int,
    val restSec: Int,
    // Denormalizowane dla wygody wyświetlania - wypełniane przy odczycie.
    val exerciseName: String = "",
    val equipment: Equipment = Equipment.MACHINE,
    /**
     * Partia ćwiczenia - do licznika serii na partię w planie
     * (`gym/PlanVolume.kt`). Leży w `exercise`, nie w `plan_item`: zapis
     * pozycji jej nie dotyka.
     */
    val muscleGroup: String = "",

    /** null = dziedziczy z profilu. */
    val goal: TrainingGoal? = null,

    /** Co w tym ćwiczeniu wolno aplikacji podnosić - patrz [ProgressMode]. */
    val progress: ProgressMode = ProgressMode.ALL,

    /** Pozycja z bazy sprzętu, na której robisz to ćwiczenie - patrz [Exercise.gear]. */
    val gear: GearItem = GearItem.of(equipment),

    /** Czekajaca propozycja zmiany. null = nie ma zadnej. */
    val advice: StoredAdvice? = null
) {
    /**
     * Ustawienia są opcjonalne. Zero oznacza „nieustawione", bo żadna z tych
     * wartości nie ma sensu jako zalecenie: nie ma ćwiczenia z zerowym ciężarem
     * ani zalecenia zerowej przerwy. Dzięki temu pola są opcjonalne bez zmiany
     * schematu bazy i bez ryzykownej migracji kolumn NOT NULL.
     */
    val hasTargetWeight: Boolean get() = targetKg > 0.0
    val hasRepRange: Boolean get() = repsFrom > 0 && repsTo > 0
    val hasRest: Boolean get() = restSec > 0

    /**
     * Cel powtórzeń w serii - jedyna liczba, którą widać.
     *
     * Zakres „8-12" na telefonie i jedna liczba na zegarku mówiły o tym samym
     * inaczej. [repsFrom] została w bazie, bo bez niej progresja nie wie, od
     * ilu powtórzeń zacząć na nowym ciężarze, ale na ekran już nie wychodzi.
     */
    val repGoal: String get() = "$repsTo"

    /**
     * Cel ustawiony ręcznie, razem z punktem startu: dwie trzecie celu.
     *
     * Dla dwunastu daje osiem, czyli to, co było w planach dotąd. Stałe
     * „minus cztery" przy celu pięć schodziło do jednego powtórzenia.
     *
     * Ten sam cel niczego nie rusza: zatwierdzenie pokrętła bez zmiany
     * przestawiałoby po cichu start ćwiczenia 12-15 na dziesięć.
     */
    fun withRepGoal(goal: Int): PlanItem {
        val cel = goal.coerceIn(1, MAX_REP_GOAL)
        if (hasRepRange && cel == repsTo) return this
        return copy(repsFrom = (cel * 2 / 3.0).roundToInt().coerceAtLeast(1), repsTo = cel)
    }

    /** Krótki opis zadania - pomija to, czego nie ustawiono. */
    val prescription: String
        get() = buildList {
            add("$sets ${if (sets == 1) "seria" else "serii"}")
            if (hasRepRange) add("$repGoal powt.")
            if (hasRest) add("przerwa ${restSec / 60}:%02d".format(restSec % 60))
        }.joinToString(" · ")
}

/** Jedna odbyta sesja treningowa. */
data class Session(
    val id: Long = 0,
    val planId: Long?,
    val startedAt: Long,
    val endedAt: Long? = null,
    val note: String? = null,
    /** Chwila wstrzymania; null, gdy trening idzie. */
    val pausedAt: Long? = null,
    /** Suma już odstanych przerw. */
    val pausedMs: Long = 0,
    /**
     * Znacznik nadany przez zegarek, gdy trening zaczął się bez telefonu.
     * null dla sesji założonych tutaj.
     */
    val localId: String? = null,
    /** Czy policzono już dla tej sesji propozycje progresji. */
    val advised: Boolean = false
) {
    val isActive: Boolean get() = endedAt == null
    val isPaused: Boolean get() = pausedAt != null

    /**
     * Czas treningu bez przerw.
     *
     * Liczony od startu, pomniejszony o to, co już odstane, i o trwającą
     * przerwę. Bez tego wyjście z sali na kwadrans zawyżało każdy czas
     * i każde podsumowanie.
     */
    fun elapsedMs(now: Long = System.currentTimeMillis()): Long {
        val end = endedAt ?: now
        val running = pausedAt?.let { now - it } ?: 0L
        return (end - startedAt - pausedMs - running).coerceAtLeast(0L)
    }
}

/** Pojedyncza seria. To jest najczęściej zapisywany rekord w całej aplikacji. */
data class SetEntry(
    val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long,
    val setIndex: Int,
    val weightKg: Double,
    val reps: Int,
    /** Zapas powtórzeń w rezerwie. null = nie podano. */
    val rir: Int? = null,
    val isWarmup: Boolean = false,
    val doneAt: Long
) {
    /**
     * Szacowany ciężar maksymalny, wzór Epleya.
     * Przy jednym powtórzeniu zwraca sam ciężar, co jest zgodne z definicją.
     */
    val estimated1RM: Double
        get() = if (reps <= 1) weightKg else weightKg * (1.0 + reps / 30.0)

    val tonnage: Double get() = weightKg * reps
}

/**
 * Skład ciała. Każda wartość osobno opcjonalna, bo źródła bywają niekompletne.
 *
 * Nie liczymy tych wartości sami: wymagałoby to prawdziwej bioimpedancji, a waga
 * podaje ją jako stałą wartość zastępczą. To są liczby przepisane z aplikacji
 * producenta albo pobrane z Health Connect.
 */
data class BodyComposition(
    /** Tkanka tłuszczowa w procentach masy ciała. */
    val bodyFatPct: Double? = null,
    /** Zawartość wody w procentach. */
    val waterPct: Double? = null,
    val muscleMassKg: Double? = null,
    val boneMassKg: Double? = null,
    /** Tłuszcz trzewny - zwykle poziom w skali 1-30, nie jednostka fizyczna. */
    val visceralFat: Double? = null,
    /** Podstawowa przemiana materii w kcal. */
    val bmrKcal: Double? = null,
    val proteinPct: Double? = null,
    /** Wiek metaboliczny w latach. */
    val metabolicAge: Double? = null
) {
    val isEmpty: Boolean
        get() = bodyFatPct == null && waterPct == null && muscleMassKg == null &&
            boneMassKg == null && visceralFat == null && bmrKcal == null &&
            proteinPct == null && metabolicAge == null

    companion object {
        val EMPTY = BodyComposition()
    }
}

/** Pomiar masy ciała - z wagi po BLE, wpisany ręcznie albo z Health Connect. */
data class BodyMeasurement(
    val id: Long = 0,
    val measuredAt: Long,
    val weightKg: Double,
    val source: String,
    /** Wartości policzone przez wagę lub aplikację producenta, przepisane bez zmian. */
    val composition: BodyComposition = BodyComposition.EMPTY,
    /** Surowe opory, z których skład ciała liczy [Bia]. Pusta lista: waga oporu nie podała. */
    val bia: List<BiaValue> = emptyList()
)

/**
 * Miejsce pomiaru obwodu.
 *
 * Instrukcje nie są ozdobnikiem: przy obwodach cała wartość pomiaru leży
 * w powtarzalności. Dwa centymetry różnicy biorą się częściej ze zmiany
 * miejsca przyłożenia taśmy niż ze zmiany ciała.
 *
 * Szyja, talia i biodra idą do wzoru US Navy ([BodyFat.navy]), więc mierzy się
 * je tak, jak opisuje procedura Marynarki (Navy Guide 4, Body Composition
 * Assessment, 2016): **talię u mężczyzn przez pępek, u kobiet w najwęższym
 * miejscu**, biodra tylko u kobiet. Wcześniejsze instrukcje były pisane
 * z pamięci i dla obu płci kazały mierzyć „tuż nad pępkiem" - u mężczyzny za
 * wysoko, u kobiety za nisko, a wzór był kalibrowany na tamtych miejscach.
 * Klatka, ramię i udo do wzoru nie wchodzą - ich instrukcje to konwencja,
 * której jedynym celem jest powtarzalność.
 */
enum class MeasurementSite(val label: String) {
    NECK("Szyja"),
    CHEST("Klatka"),
    WAIST("Talia"),
    HIPS("Biodra"),
    ARM("Ramię"),
    THIGH("Udo");

    /**
     * Gdzie przyłożyć taśmę. Celowo jedno-dwa krótkie zdania: czyta się je
     * z taśmą w ręku, a dłuższych wersji nikt nie czytał.
     */
    fun howTo(sex: Sex): String = when (this) {
        // Procedura: tuż pod krtanią, nie na niej, taśma możliwie poziomo.
        NECK -> "Tuż pod krtanią, nie na jabłku Adama. Patrz przed siebie."
        CHEST -> "Na wysokości sutków, po spokojnym wydechu."
        WAIST -> when (sex) {
            Sex.MALE -> "Przez pępek, po spokojnym wydechu. Nie wciągaj brzucha."
            Sex.FEMALE -> "W najwęższym miejscu, zwykle w połowie między pępkiem " +
                "a mostkiem. Po spokojnym wydechu."
        }
        HIPS -> "Tam, gdzie pośladki najbardziej wystają, patrząc z boku."
        ARM -> "W połowie między barkiem a łokciem, ręka luźno. Zawsze ta sama."
        THIGH -> "Tuż pod pośladkiem. Zawsze ta sama noga."
    }

    /** Czy wartość wchodzi do oszacowania tkanki tłuszczowej - zgodnie z [BodyFat.navy]. */
    fun usedForBodyFat(sex: Sex): Boolean = when (this) {
        NECK, WAIST -> true
        HIPS -> sex == Sex.FEMALE
        else -> false
    }
}

/** Pojedynczy pomiar obwodu. */
data class BodyMetric(
    val id: Long = 0,
    val measuredAt: Long,
    val site: MeasurementSite,
    val valueCm: Double
)

enum class Sex { MALE, FEMALE }

/**
 * Co ma rosnac - decyduje o wyborze miedzy ciezarem a objetoscia.
 *
 * Rozdzial jest dobrze udokumentowany: przy zrownanych seriach ciezkie
 * obciazenia daja wieksza sile, a umiarkowane wieksza hipertrofie
 * (Schoenfeld 2016). Dokladanie serii dziala mocno na mase, a na sile
 * praktycznie wcale - brak roznicy miedzy jedna a pieciu seriami
 * (Schoenfeld 2018).
 */
enum class TrainingGoal { STRENGTH, HYPERTROPHY, MIXED }

/**
 * Co aplikacji wolno podnosić w jednym ćwiczeniu.
 *
 * Najpierw był tu przełącznik „proponuj progresję", wszystko albo nic. Nie
 * starczał: przy hantlach, których w domu jest jedna para, ciężar nie ma
 * dokąd rosnąć, ale powtórzenia mają; przy schemacie ze stałą liczbą
 * powtórzeń jest odwrotnie. Wyłączenie całości zabierało wtedy także tę
 * połowę podpowiedzi, która miała sens.
 *
 * Blokada dotyczy **dokładania**. Propozycja zejścia z ciężaru po zastoju
 * zostaje przy trybach częściowych - to nie progresja, tylko wyjście z dołka.
 *
 * [code] jest formatem zapisu w kolumnie `no_progress` (zero i jedynka
 * znaczą to samo, co przed tą zmianą, więc migracji nie trzeba) - nie
 * zmieniać istniejących wartości.
 */
enum class ProgressMode(val code: Int, val label: String) {
    /** Ciężar i powtórzenia. Stan wyjściowy: milczenie kosztuje więcej. */
    ALL(0, "pełna"),

    /** Nic nie rośnie - rozgrzewkowe, rehabilitacyjne. */
    OFF(1, "wyłączona"),

    /** Ciężar stoi, rosną powtórzenia. */
    NO_WEIGHT(2, "bez ciężaru"),

    /** Powtórzenia stoją, rośnie ciężar. */
    NO_REPS(3, "bez powtórzeń");

    /** Czy wolno proponować większy ciężar. */
    val weight: Boolean get() = this == ALL || this == NO_REPS

    /** Czy wolno proponować więcej powtórzeń. */
    val reps: Boolean get() = this == ALL || this == NO_WEIGHT

    companion object {
        /** Nieznana wartość to pełna progresja: lepsza zbędna propozycja niż cisza. */
        fun fromCode(code: Int): ProgressMode = entries.firstOrNull { it.code == code } ?: ALL
    }
}

/**
 * Faza sylwetkowa - nie zmienia tego, co podnosic, tylko jak czytac zastoj.
 *
 * Na redukcji utrzymanie ciezaru jest sukcesem, wiec nie wolno go zglaszac
 * jako problemu ani dokladac objetosci. Zadne ze zrodel nie badalo progresji
 * w deficycie; to wniosek z ograniczonej regeneracji, nie cytat.
 */
enum class Phase { CUT, MAINTAIN, BULK }

/**
 * Profil użytkownika: dane do wzorów oraz to, czym dysponuje.
 *
 * Domyślnie **nic nie jest ograniczone** - zakładamy pełną siłownię i dowolne
 * obciążenia. Ograniczenia są świadomą decyzją, a nie stanem wyjściowym:
 * aplikacja nie ma prawa zakładać, że czegoś nie masz.
 */
data class UserProfile(
    val heightCm: Double? = null,
    val sex: Sex = Sex.MALE,
    val birthYear: Int? = null,

    /**
     * Czy sprzęt i obciążenia są dostosowane do tego, co faktycznie masz.
     *
     * false = pełna siłownia i dowolny ciężar. Jeden przełącznik zamiast
     * dwóch osobnych („mam wszystko" i „dowolny ciężar"): oba pytały o to
     * samo - czy trenujesz tam, gdzie jest wszystko - i dawało się ustawić
     * je sprzecznie. W bazie siedzi w kolumnie `limited_weights`, bo to ona
     * do tej pory decydowała o liczeniu z talerzy.
     */
    val customGear: Boolean = false,

    /**
     * Wybrany sprzęt. Liczy się tylko przy [customGear].
     *
     * Pusty zbiór znaczy „bez ograniczeń", nie „nic nie mam": inaczej
     * włączenie dostosowania, zanim cokolwiek się doda, chowałoby wszystkie
     * ćwiczenia. Zbiór zostaje w bazie także przy wyłączonym przełączniku,
     * żeby wyłączenie na próbę nie kasowało listy.
     */
    val ownedGear: Set<Gear> = emptySet(),

    /** Domyslny cel treningowy; pozycja planu moze go nadpisac. */
    val trainingGoal: TrainingGoal = TrainingGoal.MIXED,

    val phase: Phase = Phase.MAINTAIN,

    /**
     * Tempo zmiany masy ciała w procentach na tydzień.
     *
     * Procent, nie kilogramy: ten sam ubytek 0.5 kg na tydzień jest
     * umiarkowany przy 100 kg i agresywny przy 55 kg. null oznacza wartość
     * domyślną dla fazy - patrz `docs/kalorie.md`.
     */
    val dietRatePct: Double? = null,

    /**
     * Dzień, od którego liczymy oszacowanie wydatku od nowa.
     *
     * Pierwszy tydzień deficytu to ubytek wody, nie tłuszczu, i bez
     * odcięcia zawyżałby nachylenie trendu na osiem tygodni w przód.
     */
    val tdeeResetDay: Long? = null
) {
    val age: Int?
        get() = birthYear?.let { java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) - it }

    /**
     * Rodzaje ćwiczeń, które da się wykonać. null oznacza „wszystko dostępne".
     *
     * Masa ciała wchodzi zawsze - pompki nie wymagają niczego z listy.
     */
    val ownedEquipment: Set<Equipment>?
        get() = if (!customGear || ownedGear.isEmpty()) null
        else ownedGear.flatMapTo(mutableSetOf(Equipment.BODYWEIGHT)) { it.covers }

    /** Czy ten rodzaj sprzętu jest w zasięgu. */
    fun canDo(equipment: Equipment): Boolean =
        ownedEquipment?.contains(equipment) ?: true

    /**
     * Czy to konkretne ćwiczenie da się zrobić - rodzaj sprzętu plus to, czego
     * wymaga samo ćwiczenie ([Seed.needsOf]): stojaki przy przysiadzie, drążek
     * przy podciąganiu.
     *
     * Bez listy sprzętu zawsze tak - to ścieżka „mam dostęp do wszystkiego".
     */
    fun canDoExercise(name: String, equipment: Equipment): Boolean =
        ownedEquipment == null || (canDo(equipment) && Seed.needsMet(name, ownedGear))

    /**
     * To samo dla ćwiczenia z bazy, które mogło zostać przepięte na inny sprzęt.
     *
     * „Suwnica" przestawiona na własną maszynę dalej nazywa się „Suwnica", więc
     * lista wymagań po nazwie chowałaby ją przez brak suwnicy z katalogu. Grupa
     * wymagań, w której siedzi podmieniony sprzęt, odpada, a reszta zostaje:
     * przysiad na własnej sztandze dalej potrzebuje stojaków.
     */
    fun canDo(e: Exercise): Boolean {
        if (ownedEquipment == null) return true
        // Własne ćwiczenie stoi na głównej pozycji rodzaju, dopóki nikt nie wskazał
        // innej - i wtedy, jak dotąd, wystarcza dowolny sprzęt tego rodzaju.
        val zwykle = Seed.libraryEntry(e.name)?.let { Seed.gearOf(it.first, it.second) } ?: Gear.mainOf(e.equipment)
        if (!e.gear.isCustom && e.gear.kind == zwykle) return canDoExercise(e.name, e.equipment)
        val mam = e.gear.owned || !e.gear.kind.selectable ||
            // Kto ma parę hantli, ten ma i jeden.
            (e.gear.kind == Gear.DUMBBELL_SINGLE && Gear.DUMBBELL_PAIR in ownedGear)
        return mam && Seed.needsOf(e.name).filter { zwykle !in it }.all { grupa -> grupa.any { it in ownedGear } }
    }
}

/**
 * Trening zarejestrowany poza aplikacją - z zegarka, przez Health Connect.
 *
 * [externalId] pochodzi ze źródła i jest unikalny, dzięki czemu synchronizację
 * można powtarzać dowolnie często bez tworzenia duplikatów.
 */
data class ExternalSession(
    val id: Long = 0,
    val externalId: String,
    val source: String,
    val type: String,
    val title: String? = null,
    val startedAt: Long,
    val endedAt: Long,
    val distanceM: Double? = null,
    val energyKcal: Double? = null,
    val hrAvg: Double? = null,
    val hrMax: Double? = null
) {
    val durationMin: Long get() = (endedAt - startedAt) / 60_000

    /** Nagrana telefonem w GymBro, a nie przyniesiona z zegarka. */
    val fromPhone: Boolean get() = source == PHONE_SOURCE

    companion object {
        /**
         * Źródło aktywności nagranej telefonem. Nazwa pakietu, bo tak samo
         * Health Connect podpisuje źródło treningów z zegarka.
         */
        const val PHONE_SOURCE = "pl.gymbro"
    }

    /**
     * Czy sesja ma już dane z agregacji (dystans, kalorie, tętno).
     *
     * Decyduje o tym, czy przy kolejnej synchronizacji trzeba ją jeszcze raz
     * odpytywać - a każde takie pytanie zużywa przydział Health Connect.
     */
    val isEnriched: Boolean
        get() = distanceM != null || energyKcal != null || hrAvg != null

    /** Tempo w minutach na kilometr. Null, gdy nie ma dystansu. */
    val paceMinPerKm: Double?
        get() {
            val km = (distanceM ?: return null) / 1000.0
            if (km < 0.1) return null
            return durationMin / km
        }
}

/**
 * Zakończony trening w skrócie, razem z tym, co o nim wie zegarek.
 *
 * Łączy dwie połowy tego samego treningu: Twój zapis mówi, co i ile dźwignąłeś,
 * zegarek - jak długo to trwało i przy jakim tętnie. [watch] bywa puste, bo nie
 * każdy trening odbywa się z zegarkiem na ręce.
 */
data class SessionSummary(
    val sessionId: Long,
    val planName: String?,
    val startedAt: Long,
    val endedAt: Long,
    val workingSets: Int,
    val tonnage: Double,
    val watch: ExternalSession? = null,
    /**
     * Plan (FBW, PPL), do którego należy jednostka tego treningu.
     *
     * null, gdy jednostkę albo cały plan skasowano - trening zostaje wtedy
     * bez przynależności i historia pokazuje go przy każdym planie, bo
     * inaczej nie byłoby skąd go otworzyć.
     */
    val programId: Long? = null
) {
    /** Czas trwania wg zegarka, a w jego braku wg zapisu w aplikacji. */
    val durationMin: Long
        get() = watch?.durationMin ?: ((endedAt - startedAt) / 60_000)
}

/** Rodzaj metryki dziennej z zegarka. */
enum class MetricKind(val label: String, val unit: String) {
    HRV_RMSSD("HRV", "ms"),
    RESTING_HR("Tętno spoczynkowe", "bpm"),
    SLEEP_MINUTES("Sen", "min"),
    STEPS("Kroki", ""),
    VO2MAX("VO2max", "")
}

/** Jedna wartość dzienna. [day] to numer dnia od epoki, nie znacznik czasu. */
data class DailyMetric(
    val day: Long,
    val kind: MetricKind,
    val value: Double
)

data class Plate(
    val id: Long = 0,
    val kg: Double,
    val count: Int,
    val fitsBarbell: Boolean = true
)

/**
 * Sprzęt, jakim dysponujesz. Wszystko edytowalne, nic zaszyte w kodzie.
 *
 * [unlimited] oznacza, że obciążenie nie jest ograniczone talerzami - tak jest
 * domyślnie i tak działa siłownia komercyjna. Kalkulator załadunku jest wtedy
 * wyłączony, a ciężar zmienia się stałym krokiem. Tak samo jest przy
 * dostosowanym sprzęcie bez ani jednego talerza na liście: pusta lista to
 * „nie podałem", a nie „mam sam gryf".
 */
data class Inventory(
    val barKg: Double,
    val plates: List<Plate>,
    val unlimited: Boolean = false
)

/**
 * Jedna pozycja w historii aktywności.
 *
 * Siła i bieganie to dwie połowy tego samego treningu w skali tygodnia, więc
 * w historii nie ma powodu ich rozdzielać - dzielenie na dwie listy wymuszało
 * składanie kolejności w głowie. Źródła są jednak różne: siłę zapisujesz sam,
 * bieg przychodzi z zegarka, i tylko dlatego te dwa warianty w ogóle istnieją.
 */
sealed interface Activity {
    val at: Long

    /** Trening zapisany w aplikacji; [SessionSummary.watch] może dołożyć tętno. */
    data class Strength(val summary: SessionSummary) : Activity {
        override val at: Long get() = summary.startedAt
    }

    /**
     * Aktywność znana wyłącznie z zegarka.
     *
     * Bieg, marsz, rower, trening dowolny - wszystko, czego nie zapisujesz
     * ręcznie, bo zegarek zrobił to za Ciebie. Trafia tu także trening siłowy
     * z zegarka, jeśli nie udało się go skleić z żadnym Twoim zapisem: to
     * znaczy, że ćwiczyłeś, ale nie zalogowałeś serii.
     */
    data class Watch(val session: ExternalSession) : Activity {
        override val at: Long get() = session.startedAt
    }
}
