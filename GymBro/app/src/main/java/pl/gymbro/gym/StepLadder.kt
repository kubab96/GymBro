package pl.gymbro.gym

import pl.gymbro.data.roundKg
import kotlin.math.roundToInt

/**
 * Plus, minus i zejście z ciężaru - jedyne miejsce, które to liczy.
 *
 * Wszystko idzie o jedną liczbę: skok ustawiony przy ćwiczeniu w planie
 * („Zwiększaj ciężar o"). Dotąd progi wynikały z maszyn, stosów i talerzy
 * wpisanych w Profilu i nikt nie umiał powiedzieć, skąd wziął się plus o 2,5
 * zamiast o 1,15. Telefon i propozycja po treningu czytają stąd, a zegarek
 * dostaje sam skok - inaczej rozjechałyby się przy pierwszej zmianie reguły.
 */
object StepLadder {

    /**
     * Następny ciężar w górę albo w dół, liczony od bieżącego.
     *
     * Od bieżącego, nie od siatki od zera: z 73,6 przy skoku 2,5 plus daje
     * 76,1. Dociągnięcie do okrągłych liczb gubiłoby ciężar, który naprawdę
     * leży na sztandze.
     *
     * Minus staje, zanim dojdzie do zera. Zero znaczy „bez ciężaru" i jest
     * osobną decyzją, a nie najlżejszym ciężarem.
     */
    fun next(from: Double, step: Double, up: Boolean): Double {
        val to = roundKg(if (up) from + step else from - step)
        return if (to > 0.0) to else from
    }

    /**
     * Zejście do około [factor] ciężaru: najbliższa wielokrotność skoku,
     * ale co najmniej jeden cały.
     *
     * null, gdy lżej się nie da - wtedy nie ma czego proponować.
     */
    fun backOff(from: Double, step: Double, factor: Double): Double? {
        val ile = (from * (1.0 - factor) / step).roundToInt().coerceAtLeast(1)
        return roundKg(from - ile * step).takeIf { it > 0.0 }
    }
}
