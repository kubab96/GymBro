package pl.gymbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pl.gymbro.data.Nutrients

/**
 * Klocki wyglądu jedzenia - wspólne dla dań, szukania i arkusza ilości.
 *
 * Kolory makro są te same co w podsumowaniu dnia: białko w kolorze akcji,
 * węgle bursztynowe, tłuszcz turkusowy. Inne kolory w daniu i w dniu
 * znaczyłyby dwa słowniki do nauczenia.
 */

@Composable
internal fun proteinColor(): Color = MaterialTheme.colorScheme.primary

@Composable
internal fun carbsColor(): Color = MaterialTheme.colorScheme.tertiary

@Composable
internal fun fatColor(): Color = MaterialTheme.colorScheme.secondary

/**
 * Pasek makro: udział białka, węgli i tłuszczu **w energii**, nie w gramach.
 *
 * Gram tłuszczu to 9 kcal, a gram białka 4 - pasek z gramów pokazywałby
 * masło orzechowe jako produkt węglowodanowy. Pusty (same zera, np. woda)
 * rysuje się jako szara kreska, zamiast zniknąć i przesunąć układ.
 */
@Composable
internal fun MacroBar(n: Nutrients, modifier: Modifier = Modifier, height: Int = 6) {
    val b = (n.proteinG * 4).coerceAtLeast(0.0)
    val w = (n.carbsG * 4).coerceAtLeast(0.0)
    val t = (n.fatG * 9).coerceAtLeast(0.0)
    val suma = b + w + t
    val opis = Modifier.semantics {
        contentDescription = "Białko %.0f g, węgle %.0f g, tłuszcz %.0f g".format(n.proteinG, n.carbsG, n.fatG)
    }
    if (suma <= 0.0) {
        Box(
            modifier.then(opis).fillMaxWidth().height(height.dp)
                .clip(RoundedCornerShape(height.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        return
    }
    Row(
        modifier.then(opis).fillMaxWidth().height(height.dp).clip(RoundedCornerShape(height.dp)),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        listOf(b to proteinColor(), w to carbsColor(), t to fatColor()).forEach { (v, c) ->
            if (v > 0.0) Box(Modifier.weight((v / suma).toFloat()).height(height.dp).background(c))
        }
    }
}

/** „● B 18 g  ● W 60 g  ● T 11 g" - gramy, z kropką w kolorze paska. */
@Composable
internal fun MacroLegend(n: Nutrients, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        MacroItem("B", n.proteinG, proteinColor())
        Spacer(Modifier.width(12.dp))
        MacroItem("W", n.carbsG, carbsColor())
        Spacer(Modifier.width(12.dp))
        MacroItem("T", n.fatG, fatColor())
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            Text(
                trailing,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MacroItem(label: String, g: Double, color: Color) {
    Box(Modifier.size(7.dp).clip(CircleShape).background(color))
    Text(
        " $label ${macroG(g)} g",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface
    )
}

/** Gramy makro: do 10 g z jednym miejscem po przecinku, wyżej całe. */
internal fun macroG(g: Double): String =
    if (g < 10.0 && kotlin.math.abs(g - Math.round(g)) > 0.05) "%.1f".format(g) else "%.0f".format(g)

/**
 * Okrągły przycisk z ikoną - minus i plus przy liczbach, plus przy produkcie.
 *
 * [filled] - pełne koło w kolorze akcji (zaznaczony produkt). Pole dotyku
 * 48 dp nawet przy mniejszym kole: palec trafia w obszar, nie w rysunek.
 */
@Composable
internal fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Int = 36,
    filled: Boolean = false,
    outlined: Boolean = false,
    enabled: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .size(maxOf(48, size).dp)
            .clip(CircleShape)
            .tap(CircleShape, enabled = enabled, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(size.dp)
                .clip(CircleShape)
                .then(
                    when {
                        filled -> Modifier.background(scheme.primary)
                        outlined -> Modifier.border(1.5.dp, scheme.outline, CircleShape)
                        else -> Modifier.background(scheme.surfaceVariant)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = when {
                    !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.38f)
                    filled -> scheme.onPrimary
                    outlined -> scheme.primary
                    else -> scheme.onSurface
                },
                modifier = Modifier.size((size * 0.55f).dp)
            )
        }
    }
}
