package pl.gymbro.ui

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/**
 * Przestawianie na liście: przytrzymaj i przesuń albo strzałki.
 *
 * Jedno dla kolejności treningów i ćwiczeń jednostki - dwa rozjechałyby się
 * przy pierwszej poprawce. Obie drogi naraz celowo: przesunięcie jest szybkie
 * przy kilku miejscach, a strzałka pewna przy jednym.
 */

/** Lista z pozycją [from] przestawioną na [to]; poza zakresem - bez zmian. */
internal fun <T> List<T>.moved(from: Int, to: Int): List<T> =
    if (from == to || from !in indices || to !in indices) this
    else toMutableList().apply { add(to, removeAt(from)) }

/**
 * Stan przesuwania w [LazyListState]. Pozycje rozpoznaje po kluczu [Long],
 * więc nagłówki i przyciski listy (klucze tekstowe) nigdy nie są celem.
 */
internal class ReorderState(
    val list: LazyListState,
    private val onStart: () -> Unit,
    private val onMove: (from: Long, to: Long) -> Unit
) {
    var dragged by mutableStateOf<Long?>(null)
        private set

    /** Górna krawędź przesuwanej karty na ekranie - idzie za palcem, nie za listą. */
    private var top by mutableFloatStateOf(0f)

    // Indeks sprzed ostatniej zamiany. Dopóki lista nie ułoży się od nowa,
    // pokazuje stare miejsca i ten sam ruch zamieniłby karty z powrotem.
    private var waitingFor: Int? = null

    private fun info(key: Long): LazyListItemInfo? =
        list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    fun offsetOf(key: Long): Float {
        if (key != dragged) return 0f
        return info(key)?.let { top - it.offset } ?: 0f
    }

    fun start(key: Long) {
        val i = info(key) ?: return
        top = i.offset.toFloat()
        waitingFor = null
        dragged = key
        onStart()
    }

    fun drag(dy: Float) {
        if (dragged == null) return
        top += dy
        settle()
    }

    fun stop() {
        dragged = null
    }

    /** Zamiana, gdy krawędź przesuwanej karty minie środek sąsiada. */
    private fun settle() {
        val key = dragged ?: return
        val me = info(key) ?: return
        if (waitingFor == me.index) return
        waitingFor = null
        val bottom = top + me.size
        val others = list.layoutInfo.visibleItemsInfo.filter { it.key is Long && it.key != key }
        val target = others.lastOrNull { it.index > me.index && bottom > it.offset + it.size / 2f }
            ?: others.firstOrNull { it.index < me.index && top < it.offset + it.size / 2f }
            ?: return
        // Lista trzyma się pierwszej widocznej pozycji. Gdy to ona się rusza,
        // cały ekran przewijał się za nią spod palca.
        if (me.index == list.firstVisibleItemIndex || target.index == list.firstVisibleItemIndex) {
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
        waitingFor = me.index
        onMove(key, target.key as Long)
    }

    /** Przewijanie przy krawędzi ekranu, dopóki karta tam stoi. */
    suspend fun autoScroll(edge: Float, step: Float) {
        while (dragged != null) {
            withFrameNanos { }
            val me = dragged?.let(::info) ?: continue
            val over = when {
                top < list.layoutInfo.viewportStartOffset + edge -> -step
                top + me.size > list.layoutInfo.viewportEndOffset - edge -> step
                else -> continue
            }
            if (list.scrollBy(over) != 0f) settle()
        }
    }
}

/** [onMove] dostaje klucze: przesuwanej pozycji i tej, której miejsce zajmuje. */
@Composable
internal fun rememberReorder(
    list: LazyListState,
    onStart: () -> Unit = {},
    onMove: (from: Long, to: Long) -> Unit
): ReorderState {
    val context = LocalContext.current
    val density = LocalDensity.current
    val start by rememberUpdatedState(onStart)
    val move by rememberUpdatedState(onMove)
    val state = remember(list) {
        ReorderState(
            list,
            // Drgnięcie mówi, że karta puściła i można ją nieść.
            onStart = { Haptics.tick(context); start() },
            onMove = { from, to -> move(from, to) }
        )
    }
    LaunchedEffect(state.dragged != null) {
        if (state.dragged != null) with(density) {
            state.autoScroll(edge = 24.dp.toPx(), step = 7.dp.toPx())
        }
    }
    return state
}

/** Uchwyt: przytrzymanie tego elementu podnosi pozycję [key]. */
internal fun Modifier.reorderHandle(state: ReorderState, key: Long): Modifier =
    pointerInput(state, key) {
        detectDragGesturesAfterLongPress(
            onDragStart = { state.start(key) },
            onDragEnd = { state.stop() },
            onDragCancel = { state.stop() },
            onDrag = { change, amount ->
                change.consume()
                state.drag(amount.y)
            }
        )
    }

/** Cała pozycja listy: niesiona idzie za palcem na wierzchu, reszta się rozsuwa. */
@Composable
internal fun LazyItemScope.ReorderItem(
    state: ReorderState,
    key: Long,
    content: @Composable () -> Unit
) {
    Box(
        if (state.dragged == key) Modifier
            .zIndex(1f)
            .graphicsLayer {
                translationY = state.offsetOf(key)
                scaleX = 1.02f
                scaleY = 1.02f
                alpha = 0.95f
            }
        else Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
    ) { content() }
}

/**
 * Strzałki wyżej i niżej, jedna nad drugą. Z trzonkiem, nie same groty:
 * obok „rozwiń" na karcie ćwiczenia grot w dół znaczyłby dwie różne rzeczy.
 */
@Composable
internal fun MoveArrows(first: Boolean, last: Boolean, onMove: (up: Boolean) -> Unit) {
    Column {
        Arrow(Icons.Filled.ArrowUpward, "Wyżej", !first) { onMove(true) }
        Arrow(Icons.Filled.ArrowDownward, "Niżej", !last) { onMove(false) }
    }
}

@Composable
private fun Arrow(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(width = 44.dp, height = 36.dp).tap(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon, contentDescription = label, modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.3f)
        )
    }
}
