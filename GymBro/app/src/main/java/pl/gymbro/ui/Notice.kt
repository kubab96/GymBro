package pl.gymbro.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

/**
 * Krótkie potwierdzenie u góry ekranu: „Dodano do śniadania", „Wpis usunięty".
 *
 * [id] rozróżnia dwa takie same napisy pod rząd - drugie „Dodano do obiadu"
 * ma odliczać od nowa, a nie zniknąć razem z pierwszym.
 */
internal data class Notice(val text: String, val id: Long = System.nanoTime())

/** Ile potwierdzenie wisi na ekranie. */
private const val NOTICE_MS = 2200

/**
 * Karta potwierdzenia z kreską odliczania, która znika sama.
 *
 * Zastępuje zielony napis pod podsumowaniem dnia, który stał tam aż do
 * następnej zmiany - po godzinie dalej mówił „Dodano: Banan". Napis mówi,
 * że się udało i gdzie, bez nazwy produktu: nazwę widać przecież zaraz pod
 * spodem, w posiłku.
 *
 * W osobnym okienku (`Popup`), bo musi stać nad wszystkim, także nad
 * ekranem szukania, z którego się właśnie wychodzi. Okienko ma rozmiar
 * karty i nie bierze ostrości, więc dotyk obok idzie do ekranu pod spodem.
 */
@Composable
internal fun TopNotice(notice: Notice?, onDone: () -> Unit) {
    val widac = remember { MutableTransitionState(false) }
    widac.targetState = notice != null
    // Ostatni napis zostaje na czas chowania - inaczej karta zjeżdżałaby pusta.
    var ostatni by remember { mutableStateOf(notice) }
    if (notice != null) ostatni = notice

    val zostalo = remember { Animatable(1f) }
    LaunchedEffect(notice?.id) {
        if (notice == null) return@LaunchedEffect
        zostalo.snapTo(1f)
        zostalo.animateTo(0f, tween(NOTICE_MS, easing = LinearEasing))
        onDone()
    }

    val tekst = ostatni?.text ?: return
    if (!widac.currentState && !widac.targetState) return

    Popup(
        alignment = Alignment.TopCenter,
        offset = IntOffset(0, 0),
        properties = PopupProperties(focusable = false)
    ) {
        AnimatedVisibility(
            visibleState = widac,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut()
        ) {
            val shape = RoundedCornerShape(12.dp)
            val zielony = MaterialTheme.colorScheme.secondary
            Column(
                Modifier
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).background(zielony.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = zielony, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        tekst,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
                // Kreska odliczania: ile jeszcze karta postoi. Tło kreski
                // `surfaceVariant`, bo na `surface` znikałaby razem z kartą.
                Box(
                    Modifier.fillMaxWidth().height(3.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        Modifier.fillMaxWidth(zostalo.value).fillMaxHeight().background(zielony)
                    )
                }
            }
        }
    }
}
