package pl.gymbro.data

/**
 * Baza sprzętu na ekranie Profilu, przed zapisem.
 *
 * Profil ma jeden przycisk Zapisz, więc dodanie, zmiana ciężarów i usunięcie
 * czekają tu razem z talerzami. Czysta wartość, bez bazy: dzięki temu Profil
 * poznaje niezapisane zmiany zwykłym porównaniem, a reguły usuwania da się
 * sprawdzić bez telefonu.
 *
 * Nowa pozycja ma numer ujemny, jak nowe talerze - bez numeru dwie nowe byłyby
 * nie do odróżnienia.
 */
data class GearDraft(
    val items: List<GearItem> = emptyList(),
    /** Skąd dokąd przenieść ćwiczenia po usuniętych pozycjach. */
    val moved: Map<Long, Long> = emptyMap()
) {
    /** To, co masz - bez masy ciała, bo tę ma każdy i nie ma czego zaznaczać. */
    val owned: List<GearItem> get() = items.filter { it.owned && it.kind.selectable }

    /**
     * Lista w Profilu: to, na czym ustawia się ciężar.
     *
     * Ławka, stojaki i drążek nie mają żadnych ustawień i stały tam jak puste
     * wiersze. Zaznacza się je w katalogu, bo dalej decydują, które ćwiczenia
     * da się zrobić. Własna pozycja zostaje zawsze - usuwa się ją tylko stąd.
     */
    val withWeights: List<GearItem> get() = owned.filter { it.load != GearLoad.NONE || it.isCustom }

    /**
     * Na czym można robić ćwiczenie: mój sprzęt z ciężarem i masa ciała.
     *
     * Pusta lista w Profilu znaczy „mam wszystko", więc wtedy cały katalog -
     * inaczej do wyboru zostawałaby sama masa ciała.
     */
    val choices: List<GearItem>
        get() = items.filter { it.equipment != null }.let { z ->
            if (owned.isEmpty()) z else z.filter { it.owned || !it.kind.selectable }
        }

    val ownedKinds: Set<Gear> get() = owned.mapTo(mutableSetOf()) { it.kind }

    fun byId(id: Long?): GearItem? = items.firstOrNull { it.id == id }

    /** Zmieniona pozycja na swoim miejscu, a nowa (numer zero) na końcu. */
    fun put(item: GearItem): GearDraft =
        if (item.id == 0L) copy(items = items + item.copy(id = minOf(0L, items.minOfOrNull { it.id } ?: 0L) - 1))
        else copy(items = items.map { if (it.id == item.id) item else it })

    fun mark(ids: Set<Long>, on: Boolean): GearDraft =
        copy(items = items.map { if (it.id in ids) it.copy(owned = on) else it })

    /**
     * Ćwiczenia, które po tym szkicu stoją na pozycji [id].
     *
     * @param usage nazwy ćwiczeń po numerze pozycji, tak jak leżą w bazie
     */
    fun usersOf(id: Long, usage: Map<Long, List<String>>): List<String> =
        usage.filterKeys { (moved[it] ?: it) == id }.values.flatten()

    /**
     * Usunięcie własnej pozycji. null, gdy nie wolno: pozycji z katalogu się
     * nie usuwa (można ją odznaczyć), a używana wymaga zamiennika [to] -
     * ćwiczenie bez sprzętu nie miałoby skąd wziąć ciężarów.
     */
    fun remove(id: Long, to: Long?, usage: Map<Long, List<String>>): GearDraft? {
        val item = byId(id)?.takeIf { it.isCustom } ?: return null
        val zamiennik = byId(to)?.takeIf { it.id != id && it.equipment != null }
        if (zamiennik == null && usersOf(id, usage).isNotEmpty()) return null
        // Ćwiczenia przeniesione tu wcześniej w tym samym szkicu idą dalej,
        // inaczej po zapisie wskazywałyby pozycję, której już nie ma.
        val dalej = if (zamiennik == null) moved.filterValues { it != id }
        else moved.mapValues { (_, cel) -> if (cel == id) zamiennik.id else cel } +
            (if (id > 0) mapOf(id to zamiennik.id) else emptyMap())
        return copy(items = items - item, moved = dalej)
    }
}

/**
 * Tekst, po którym szuka się pozycji w katalogu.
 *
 * Sama nazwa nie wystarcza: szukanie idzie od początku wyrazu, więc „lydki" nie
 * trafiało w „Maszynę do łydek". Nazwy ćwiczeń robionych na pozycji łapią i to,
 * i szukanie po ćwiczeniu, gdy ktoś nie wie, jak się maszyna nazywa.
 */
fun gearSearchText(item: GearItem): String =
    (listOf(item.name, item.kind.group.label, item.kind.also) +
        // Własna pozycja dzieli rodzaj z „Inną maszyną", ale ćwiczeń z jej listy na niej nie ma.
        (if (item.isCustom) emptyList() else Seed.GEAR_OF.filterValues { it == item.kind }.keys))
        .joinToString(" ")
