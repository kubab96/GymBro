package pl.gymbro.data

/** Jak zmienia się ciężar na pozycji z bazy sprzętu. Nazwy to format zapisu. */
enum class GearLoad {
    /** Gryf albo uchwyt i talerze - progi liczy [pl.gymbro.gym.PlateCalculator]. */
    PLATES,

    /** Jeden albo kilka zakresów „od - do - co ile" ([WeightRange]). */
    RANGES,

    /** Nic się nie ustawia: masa ciała, gumy, ławka. */
    NONE
}

// Poza enumem, bo argumenty jego stałych nie widzą jeszcze companion object.
private val GYM = setOf("MACHINE")

/** Dział listy sprzętu - żeby pięćdziesiąt pozycji dało się przejrzeć. */
enum class GearGroup(val label: String) {
    FREE_WEIGHTS("Wolne ciężary"),
    BENCHES("Ławki i stojaki"),
    CABLES("Wyciągi"),
    // Osiemnaście maszyn w jednym dziale trzeba było przewijać w całości.
    LEGS("Maszyny na nogi"),
    CHEST("Maszyny na klatkę i barki"),
    BACK("Maszyny na plecy"),
    ARMS("Maszyny na ręce i brzuch"),
    MACHINES("Inne maszyny"),
    BODYWEIGHT("Drążki, poręcze, taśmy"),
    BANDS("Gumy"),
    OTHER("Inne")
}

/**
 * Sprzęt, który można mieć - lista do wyboru w Profilu.
 *
 * Osobno od [Equipment] i celowo. Tamten wylicza osiem **sposobów liczenia
 * ciężaru** i wisi na nim załadunek talerzy, krok plusa i minusa oraz to, co
 * dostaje zegarek. Tutaj jest odpowiedź na pytanie „co stoi na Twojej
 * siłowni" - tak szczegółowo, jak w Fitbodzie: stojaki, ławka regulowana,
 * suwnica, drążek, a nie „maszyny" w ogóle.
 *
 * Działa to na dwóch poziomach:
 * - [covers] mówi, jakie rodzaje ćwiczeń pozycja odblokowuje (sztanga →
 *   ćwiczenia ze sztangą),
 * - wymagania pojedynczych ćwiczeń ([Seed.needsOf]) mówią, czego jeszcze
 *   trzeba: przysiad ze sztangą bez stojaków nie jest do zrobienia, choć
 *   sztanga jest, a podciąganie bez drążka - choć masa ciała jest zawsze.
 *
 * Bez drugiego poziomu dłuższa lista byłaby ozdobą: zaznaczenie drążka
 * niczego by nie zmieniało, a ktoś z samymi hantlami dostawał plany
 * z podciąganiem.
 *
 * Każda pozycja jest też wierszem w bazie sprzętu ([GearItem], tabela
 * `gear_item`): tam leży jej ciężar i to, czy ją masz. [equipment] mówi, do
 * ćwiczeń jakiego rodzaju się ją przypisuje - null to rzecz pomocnicza (ławka,
 * stojaki), na której samej nie robi się serii. Pozycja nazywa się jak sprzęt,
 * nigdy jak ćwiczenie: „maszyna do wiosłowania", nie „wiosłowanie".
 *
 * **Nazwy stałych to format zapisu**, więc nie
 * wolno ich zmieniać (kolumna `gear_item.kind`). Nazwy, które leżały
 * w dawnej kolumnie `owned_equipment`, zna [legacy].
 *
 * Kilka pozycji z działu „Inne" (skakanka, liny) jeszcze niczego nie
 * odblokowuje - nie ma do nich ćwiczeń liczonych w powtórzeniach. Zostają,
 * bo opisują siłownię, a wpisane teraz nie przepadną, gdy ćwiczenia dojdą.
 */
enum class Gear(
    val label: String,
    val group: GearGroup,
    val covers: Set<Equipment>,
    val equipment: Equipment? = null,
    val load: GearLoad = GearLoad.NONE,
    /** Nazwy z dawnej kolumny `owned_equipment`, które znaczą też tę pozycję. */
    private val formerly: Set<String> = emptySet(),
    /** Inne słowa, po których się tego szuka - w nazwie bywa odmienione („łydek"). */
    val also: String = ""
) {
    BARBELL("Sztanga prosta", GearGroup.FREE_WEIGHTS, setOf(Equipment.BARBELL), Equipment.BARBELL, GearLoad.PLATES),
    EZ_BAR("Gryf łamany", GearGroup.FREE_WEIGHTS, setOf(Equipment.BARBELL), Equipment.BARBELL, GearLoad.PLATES),
    TRAP_BAR("Trap bar", GearGroup.FREE_WEIGHTS, setOf(Equipment.BARBELL), Equipment.BARBELL, GearLoad.PLATES),
    // Kto ma parę, ten ma i jeden - odwrotnie już nie.
    DUMBBELL_PAIR(
        "Hantle (para)", GearGroup.FREE_WEIGHTS,
        setOf(Equipment.DUMBBELL_PAIR, Equipment.DUMBBELL_SINGLE), Equipment.DUMBBELL_PAIR, GearLoad.PLATES
    ),
    DUMBBELL_SINGLE(
        "Hantel (jeden)", GearGroup.FREE_WEIGHTS,
        setOf(Equipment.DUMBBELL_SINGLE), Equipment.DUMBBELL_SINGLE, GearLoad.PLATES
    ),
    KETTLEBELL("Kettlebell", GearGroup.FREE_WEIGHTS, setOf(Equipment.KETTLEBELL), Equipment.KETTLEBELL, GearLoad.RANGES),
    LANDMINE("Landmine (uchwyt na sztangę)", GearGroup.FREE_WEIGHTS, emptySet()),

    BENCH("Ławka płaska", GearGroup.BENCHES, emptySet(), formerly = GYM),
    ADJ_BENCH("Ławka regulowana (skos)", GearGroup.BENCHES, emptySet(), formerly = GYM),
    RACK("Stojaki lub klatka", GearGroup.BENCHES, emptySet(), formerly = GYM),
    BOX("Skrzynia do skoków", GearGroup.BENCHES, emptySet(), formerly = GYM),
    // Modlitewnik i ławka rzymska odblokowują rodzaj „maszyna", bo ćwiczenia
    // na nich są tak opisane - a to wymaganie decyduje, czy da się je zrobić.
    PREACHER("Modlitewnik", GearGroup.BENCHES, setOf(Equipment.MACHINE), formerly = GYM),
    ROMAN_CHAIR(
        "Ławka rzymska", GearGroup.BENCHES,
        setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM
    ),

    LAT_PULLDOWN("Wyciąg górny", GearGroup.CABLES, setOf(Equipment.CABLE), Equipment.CABLE, GearLoad.RANGES, setOf("CABLE")),
    CABLE_ROW("Wyciąg do wiosłowania", GearGroup.CABLES, setOf(Equipment.CABLE), Equipment.CABLE, GearLoad.RANGES, setOf("CABLE")),
    CABLE("Wyciąg regulowany", GearGroup.CABLES, setOf(Equipment.CABLE), Equipment.CABLE, GearLoad.RANGES),
    CABLE_CROSSOVER("Brama (dwa wyciągi)", GearGroup.CABLES, setOf(Equipment.CABLE), Equipment.CABLE, GearLoad.RANGES, setOf("CABLE")),

    LEG_PRESS("Suwnica", GearGroup.LEGS, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM, also = "leg press wypychanie"),
    HACK_SQUAT("Maszyna do hack przysiadu", GearGroup.LEGS, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM),
    LEG_EXTENSION("Maszyna do prostowania nóg", GearGroup.LEGS, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM + "LEG_EXT_CURL", also = "uda czworogłowe nogi"),
    LEG_CURL("Maszyna do uginania nóg", GearGroup.LEGS, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM + "LEG_EXT_CURL", also = "uda dwugłowe nogi"),
    ABDUCTOR("Maszyna do odwodzenia i przywodzenia nóg", GearGroup.LEGS, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM, also = "odwodziciele przywodziciele uda"),
    CALF_MACHINE("Maszyna do łydek", GearGroup.LEGS, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM, also = "łydki"),
    CHEST_PRESS("Maszyna do wyciskania na klatkę", GearGroup.CHEST, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM, also = "klatka"),
    PEC_DECK("Maszyna butterfly", GearGroup.CHEST, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM),
    SHOULDER_MACHINE("Maszyna do wyciskania nad głowę", GearGroup.CHEST, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM, also = "barki"),
    ROW_MACHINE("Maszyna do wiosłowania", GearGroup.BACK, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM, also = "plecy"),
    PULLDOWN_MACHINE("Maszyna do ściągania z góry", GearGroup.BACK, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM + "ROW_MACHINE", also = "plecy ściąganie"),
    ASSISTED("Maszyna do podciągania i dipów z asystą", GearGroup.BACK, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM),
    BICEPS_MACHINE("Maszyna na biceps", GearGroup.ARMS, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM + "ARM_MACHINE"),
    TRICEPS_MACHINE("Maszyna na triceps", GearGroup.ARMS, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM + "ARM_MACHINE"),
    AB_MACHINE("Maszyna na brzuch", GearGroup.ARMS, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM, also = "mięśnie brzucha"),
    SMITH("Maszyna Smitha", GearGroup.MACHINES, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES, GYM),
    MULTI_GYM(
        "Atlas", GearGroup.MACHINES,
        setOf(Equipment.MACHINE, Equipment.CABLE), Equipment.MACHINE, GearLoad.RANGES, GYM
    ),
    // Na wszystko, czego nie ma wyżej: hip thrust, przysiad z pasem, własne.
    OTHER_MACHINE(
        "Inna maszyna", GearGroup.MACHINES, setOf(Equipment.MACHINE), Equipment.MACHINE, GearLoad.RANGES,
        GYM + setOf("BELT_SQUAT", "GLUTE_MACHINE")
    ),

    // Masę ciała ma każdy, więc na liście do zaznaczania jej nie ma - jest
    // po to, żeby każde ćwiczenie wskazywało jakąś pozycję, pompki też.
    BODYWEIGHT("Masa ciała", GearGroup.BODYWEIGHT, setOf(Equipment.BODYWEIGHT), Equipment.BODYWEIGHT),
    PULL_UP_BAR("Drążek do podciągania", GearGroup.BODYWEIGHT, setOf(Equipment.BODYWEIGHT), formerly = GYM),
    DIP_BARS("Poręcze", GearGroup.BODYWEIGHT, setOf(Equipment.BODYWEIGHT), formerly = GYM),
    POWER_TOWER("Stacja: drążek i poręcze", GearGroup.BODYWEIGHT, setOf(Equipment.BODYWEIGHT)),
    SUSPENSION("Taśmy TRX lub kółka", GearGroup.BODYWEIGHT, setOf(Equipment.BODYWEIGHT)),
    PARALLETTES("Paralletki", GearGroup.BODYWEIGHT, setOf(Equipment.BODYWEIGHT)),
    AB_WHEEL("Kółko do brzucha", GearGroup.BODYWEIGHT, setOf(Equipment.BODYWEIGHT)),

    BANDS("Gumy oporowe", GearGroup.BANDS, setOf(Equipment.BAND), Equipment.BAND),
    MINI_BANDS("Minibandy", GearGroup.BANDS, setOf(Equipment.BAND), Equipment.BAND),

    WEIGHTED_VEST("Kamizelka obciążeniowa", GearGroup.OTHER, setOf(Equipment.BODYWEIGHT)),
    DIP_BELT("Pas do obciążania", GearGroup.OTHER, setOf(Equipment.BODYWEIGHT)),
    MEDICINE_BALL("Piłka lekarska", GearGroup.OTHER, setOf(Equipment.BODYWEIGHT)),
    SLAM_BALL("Slam ball", GearGroup.OTHER, setOf(Equipment.BODYWEIGHT)),
    SLED("Sanki", GearGroup.OTHER, setOf(Equipment.BODYWEIGHT)),
    JUMP_ROPE("Skakanka", GearGroup.OTHER, emptySet()),
    BATTLE_ROPES("Liny treningowe", GearGroup.OTHER, emptySet());

    /**
     * Wszystkie nazwy z `owned_equipment`, przy których tę pozycję się miało.
     *
     * Dawna lista miała pozycje zbiorcze: „komplet maszyn" (z ławkami, stojakami
     * i drążkiem, bo to pełna siłownia), „maszyny na plecy", jeden „wyciąg".
     */
    val legacy: Set<String> get() = formerly + name

    /** Czy pozycję zaznacza się na liście - masa ciała jest zawsze. */
    val selectable: Boolean get() = this != BODYWEIGHT

    companion object {
        /** Główna pozycja rodzaju - dla własnych ćwiczeń i tych spoza listy przypisań. */
        fun mainOf(equipment: Equipment): Gear = when (equipment) {
            Equipment.BARBELL -> BARBELL
            Equipment.DUMBBELL_PAIR -> DUMBBELL_PAIR
            Equipment.DUMBBELL_SINGLE -> DUMBBELL_SINGLE
            Equipment.CABLE -> CABLE
            Equipment.MACHINE -> OTHER_MACHINE
            Equipment.BODYWEIGHT -> BODYWEIGHT
            Equipment.KETTLEBELL -> KETTLEBELL
            Equipment.BAND -> BANDS
        }

        /**
         * Gotowe zestawy na start - jak „lokalizacje" w Fitbodzie.
         *
         * Zaznaczanie pięćdziesięciu pozycji po jednej zniechęca, zanim ktoś
         * dojdzie do końca listy. Zestaw zaznacza typowy komplet, a resztę
         * się dopina albo odznacza.
         */
        val PRESETS: List<Pair<String, Set<Gear>>> = listOf(
            "Domowa siłownia" to setOf(
                BARBELL, DUMBBELL_PAIR, BENCH, ADJ_BENCH, RACK, PULL_UP_BAR, DIP_BARS
            ),
            "Hantle i ławka" to setOf(DUMBBELL_PAIR, BENCH, ADJ_BENCH),
            "Drążek i poręcze" to setOf(PULL_UP_BAR, DIP_BARS, SUSPENSION, BANDS),
            "Kettlebell i gumy" to setOf(KETTLEBELL, BANDS, MINI_BANDS, PULL_UP_BAR),
            "Siłownia osiedlowa" to setOf(
                BARBELL, DUMBBELL_PAIR, BENCH, ADJ_BENCH, RACK, CABLE, MULTI_GYM,
                LEG_PRESS, PULL_UP_BAR, DIP_BARS
            )
        )
    }
}
