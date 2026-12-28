package pl.gymbro.data

import android.database.sqlite.SQLiteDatabase

/**
 * Wiersze bazy sprzętu: katalog i przypisanie ćwiczeń.
 *
 * Samym SQL-em, bez wartości z Kotlina wstawianych w locie. Te same
 * instrukcje idą wtedy w świeżej instalacji, w migracji i w próbie na kopii
 * z telefonu (`sqlite3 kopia.db < plik`) - a próba na innym kodzie niż ten,
 * który pójdzie na telefon, niczego nie sprawdza.
 */
object GearCatalog {

    fun populate(db: SQLiteDatabase) = statements().forEach { db.execSQL(it) }

    internal fun statements(): List<String> = catalog() + assignment() + ownSteps()

    private fun q(s: String) = "'" + s.replace("'", "''") + "'"

    /**
     * Cały katalog, ze znacznikiem „mam" i gryfem z dotychczasowych ustawień.
     *
     * Brak listy sprzętu zostawia „mam" puste wszędzie - dotąd też znaczył
     * „niczego nie ograniczam", a nie „mam wszystko".
     */
    private fun catalog(): List<String> = Gear.entries.map { g ->
        val gryf = if (g.equipment == Equipment.BARBELL) "(SELECT bar_kg FROM gym_profile WHERE id = 1)" else "NULL"
        val zakres = if (g.load == GearLoad.RANGES) {
            q(WeightRange.join(listOf(GearItem.openRange(GearItem.startStep(g.equipment)))))
        } else "NULL"
        val mam = if (!g.selectable) "1" else {
            val warunki = g.legacy.sorted().joinToString(" OR ") {
                "instr(',' || replace(owned_equipment, ' ', '') || ',', ',$it,') > 0"
            }
            "coalesce((SELECT $warunki FROM user_profile WHERE id = 1), 0)"
        }
        "INSERT INTO gear_item (name, kind, equipment, load, bar_kg, ranges, owned, is_custom, position) " +
            "VALUES (${q(g.label)}, ${q(g.name)}, ${g.equipment?.let { q(it.name) } ?: "NULL"}, " +
            "${q(g.load.name)}, $gryf, $zakres, $mam, 0, ${g.ordinal})"
    }

    private fun idOf(g: Gear) = "(SELECT id FROM gear_item WHERE kind = ${q(g.name)} AND is_custom = 0)"

    /**
     * Każde ćwiczenie bez pozycji dostaje swoją: z listy po nazwie, a reszta
     * główną swojego rodzaju. Rodzaj sprawdzamy, bo „Suwnicę" ktoś mógł sam
     * przestawić na sztangę - i to jego wersja się liczy.
     */
    private fun assignment(): List<String> =
        Seed.GEAR_OF.entries.groupBy({ it.value }, { it.key }).map { (g, names) ->
            "UPDATE exercise SET gear_id = ${idOf(g)} WHERE gear_id IS NULL " +
                "AND equipment = ${q(g.equipment!!.name)} AND name IN (${names.joinToString(", ") { q(it) }})"
        } + Equipment.entries.map { e ->
            "UPDATE exercise SET gear_id = ${idOf(Gear.mainOf(e))} WHERE gear_id IS NULL AND equipment = ${q(e.name)}"
        } + ("UPDATE exercise SET gear_id = ${idOf(Gear.OTHER_MACHINE)} WHERE gear_id IS NULL")

    // Krok, którym ćwiczenie chodziło przed migracją: własny albo 2,5 kg.
    private const val STEP = "(CASE WHEN e.weight_step > 0 THEN e.weight_step ELSE $DEFAULT_STEP_KG END)"
    private const val START =
        "(CASE WHEN g.equipment = 'KETTLEBELL' THEN ${GearItem.KETTLEBELL_STEP_KG} ELSE $DEFAULT_STEP_KG END)"

    /**
     * Ćwiczenia z własnym krokiem ciężaru dostają osobną pozycję.
     *
     * Bez tego ich progi zmieniłyby się po cichu na te z katalogu. Nazwa mówi,
     * czym się różni („Wyciąg regulowany co 5 kg"), bo na liście staną obok siebie.
     */
    private fun ownSteps(): List<String> {
        val inne = "g.is_custom = 0 AND e.equipment NOT IN ('BARBELL', 'DUMBBELL_PAIR', 'DUMBBELL_SINGLE') " +
            "AND $STEP <> $START"
        val nazwa = "g.name || ' co ' || replace(rtrim(rtrim(printf('%.2f', $STEP), '0'), '.'), '.', ',') || ' kg'"
        return listOf(
            "INSERT INTO gear_item (name, kind, equipment, load, ranges, owned, is_custom, position) " +
                "SELECT DISTINCT $nazwa, g.kind, g.equipment, 'RANGES', $STEP || '::' || $STEP, g.owned, 1, g.position " +
                "FROM exercise e JOIN gear_item g ON g.id = e.gear_id WHERE $inne",
            "UPDATE exercise SET gear_id = (SELECT n.id FROM exercise e JOIN gear_item g ON g.id = e.gear_id " +
                "JOIN gear_item n ON n.is_custom = 1 AND n.name = $nazwa WHERE e.id = exercise.id) " +
                "WHERE id IN (SELECT e.id FROM exercise e JOIN gear_item g ON g.id = e.gear_id WHERE $inne)"
        )
    }
}
