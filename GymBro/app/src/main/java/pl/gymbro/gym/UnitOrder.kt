package pl.gymbro.gym

/**
 * Co następne w kolejności treningów planu -
 * `.ai/specs/SPEC-003-2026-12-15-kolejnosc-treningow.md`.
 *
 * Miejsca w kolejności nigdzie nie zapisujemy - liczymy je z historii od
 * punktu startu. Zapisany wskaźnik kłamał po każdym usuniętym treningu
 * i po każdym, który zegarek dosłał po czasie.
 *
 * Tę samą regułę ma zegarek (`przeliczKolejna` w `gymbro-watch/page/index.js`),
 * bo bez łączności liczy następną sam. Zmieniając ją tu, zmień i tam.
 */
object UnitOrder {

    /** Skończony trening z co najmniej jedną serią. */
    data class Done(val planId: Long, val startedAt: Long)

    enum class Mark { DONE, SKIPPED, NEXT, AHEAD }

    /** [next] to pozycja w kolejności; -1, gdy kolejność jest pusta. */
    data class Place(val next: Int, val marks: List<Mark>)

    /**
     * Powtórki pod rząd w jednym wierszu: A, A, B to dwa wiersze.
     *
     * [first] - pozycja, od której wiersz się zaczyna, [count] - ile razy
     * z rzędu, [done] - ile z nich już zrobiono w tym obiegu.
     */
    data class Row(val planId: Long, val first: Int, val count: Int, val done: Int, val mark: Mark)

    /**
     * Miejsce w kolejności po treningach z historii.
     *
     * Jednostki skończonego treningu szukamy od bieżącego miejsca w przód,
     * z przejściem przez koniec listy. To, co po drodze, przepada - tak
     * zdecydował użytkownik: po A i C w kolejności A, B, C następne jest A,
     * a nie zaległe B. Trening spoza kolejności niczego nie rusza.
     *
     * Oznaczenia znikają dopiero z pierwszym treningiem nowego obiegu.
     * Kasowane od razu po ostatniej pozycji zabierały z ekranu kreskę przy
     * jednostce, którą właśnie się pominęło.
     *
     * @param start pozycja, od której liczymy
     * @param from od kiedy liczymy treningi
     */
    fun place(order: List<Long>, start: Int, from: Long, done: List<Done>): Place {
        if (order.isEmpty()) return Place(-1, emptyList())
        val n = order.size
        var at = start.coerceIn(0, n - 1)
        val marks = MutableList(n) { Mark.AHEAD }
        // Obieg domknięty, ale nowego jeszcze nikt nie zaczął.
        var closed = false
        done.filter { it.startedAt >= from }.sortedBy { it.startedAt }.forEach { d ->
            val steps = (0 until n).firstOrNull { order[(at + it) % n] == d.planId } ?: return@forEach
            for (s in 0..steps) {
                val i = (at + s) % n
                if (closed || (i == 0 && s > 0)) marks.fill(Mark.AHEAD)
                closed = false
                marks[i] = if (s == steps) Mark.DONE else Mark.SKIPPED
            }
            at = (at + steps + 1) % n
            closed = at == 0
        }
        marks[at] = Mark.NEXT
        return Place(at, marks)
    }

    fun rows(order: List<Long>, marks: List<Mark>): List<Row> {
        val rows = mutableListOf<Row>()
        var i = 0
        while (i < order.size) {
            var end = i
            while (end + 1 < order.size && order[end + 1] == order[i]) end++
            val here = marks.subList(i, end + 1)
            rows += Row(
                planId = order[i], first = i, count = here.size,
                done = here.count { it == Mark.DONE },
                // Wiersz w połowie drogi jest „następny", nie „zrobiony".
                mark = when {
                    Mark.NEXT in here -> Mark.NEXT
                    Mark.AHEAD in here -> Mark.AHEAD
                    Mark.DONE in here -> Mark.DONE
                    else -> Mark.SKIPPED
                }
            )
            i = end + 1
        }
        return rows
    }

    /** Najbliższe [limit] treningów po następnym, z powtórkami, bez drugiego obiegu. */
    fun after(order: List<Long>, next: Int, limit: Int): List<Long> =
        if (next !in order.indices) emptyList()
        else (1 until order.size).take(limit).map { order[(next + it) % order.size] }

    /** Jednostki od następnej, każda raz - tak układa je zegarek. */
    fun distinctFrom(order: List<Long>, next: Int): List<Long> =
        if (next !in order.indices) emptyList()
        else order.indices.map { order[(next + it) % order.size] }.distinct()

    /**
     * Od której pozycji liczyć po zmianie kolejności.
     *
     * Zostaje dotychczasowa następna, a gdy ją usunięto - najbliższa za nią,
     * która została. [before] i [after] to numery pozycji, nie jednostek:
     * przy A, A, B dwie pierwsze są tą samą jednostką, ale nie tym samym
     * miejscem.
     */
    fun startAfterEdit(before: List<Long>, next: Int, after: List<Long>): Int {
        if (next !in before.indices) return 0
        return before.indices.asSequence()
            .map { after.indexOf(before[(next + it) % before.size]) }
            .firstOrNull { it >= 0 } ?: 0
    }

    /**
     * Od kiedy liczyć treningi po zmianie kolejności.
     *
     * Trwający trening ma się jeszcze policzyć, stąd jego początek zamiast
     * „teraz". Chyba że w jego trakcie ustawiono następny ręcznie ([from]
     * późniejsze niż początek) - wtedy dalej się nie liczy.
     */
    fun fromAfterEdit(from: Long, runningSince: Long?, now: Long): Long =
        if (runningSince == null) now else maxOf(from, runningSince)
}
