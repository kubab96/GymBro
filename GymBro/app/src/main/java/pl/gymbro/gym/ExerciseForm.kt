package pl.gymbro.gym

import pl.gymbro.data.Equipment

/**
 * Czego brakuje formularzowi ćwiczenia, żeby dało się go zapisać; null - niczego.
 *
 * Skoku tu nie ma celowo: nie każde ćwiczenie go potrzebuje, a puste pole znaczy
 * po prostu „nie proponuj większego ciężaru".
 */
fun exerciseMissing(name: String, equipment: Equipment?, taken: Set<String> = emptySet()): String? = when {
    name.isBlank() -> "Wpisz nazwę, żeby zapisać"
    name.trim() in taken -> "Masz już ćwiczenie o tej nazwie"
    equipment == null -> "Wybierz rodzaj, żeby zapisać"
    else -> null
}
