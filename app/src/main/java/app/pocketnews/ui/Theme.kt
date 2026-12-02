package app.pocketnews.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pocketnews.data.Category
import app.pocketnews.data.Leaning
import app.pocketnews.data.Region

private val Teal = Color(0xFF2EC4B6)
private val Dark = darkColorScheme(
    primary = Teal, onPrimary = Color(0xFF00201D), secondary = Color(0xFFF4A261),
    background = Color(0xFF0E1116), surface = Color(0xFF0E1116), surfaceVariant = Color(0xFF1A1F27),
    surfaceContainer = Color(0xFF161B22), surfaceContainerHigh = Color(0xFF1C222B),
    onBackground = Color(0xFFE8EDF2), onSurface = Color(0xFFE8EDF2), onSurfaceVariant = Color(0xFFA9B4C0),
    outline = Color(0xFF3A4350), outlineVariant = Color(0xFF2A313B),
)
private val Light = lightColorScheme(
    primary = Color(0xFF00897B), onPrimary = Color.White, secondary = Color(0xFFD9822B),
    background = Color(0xFFF7F8FA), surface = Color(0xFFF7F8FA), surfaceVariant = Color(0xFFE9EDF1),
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFF0F2F5),
    onSurfaceVariant = Color(0xFF55606C), outline = Color(0xFFB8C0C8), outlineVariant = Color(0xFFDDE2E7),
)

@Composable
fun AppTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light) {
        Surface(color = MaterialTheme.colorScheme.background, content = content)
    }
}

fun categoryColor(c: Category): Color = when (c) {
    Category.POLITICS -> Color(0xFF5B8DEF)
    Category.ECONOMY -> Color(0xFF2EA66F)
    Category.SCIENCE -> Color(0xFF9B6CF0)
    Category.TECH -> Color(0xFF26A6C9)
    Category.HEALTH -> Color(0xFFE0607E)
    Category.CLIMATE -> Color(0xFF5DAE3A)
    Category.SOCIETY -> Color(0xFFD9822B)
    Category.CRIME -> Color(0xFF8D99A6)
    Category.CULTURE -> Color(0xFFC86DD7)
    Category.SPORT -> Color(0xFFE8B030)
    Category.PANORAMA -> Color(0xFF7F8C99)
}

/** Left = red, centre = grey, right = blue (common convention in Swiss/German media maps). */
fun leaningColor(l: Leaning): Color = when (l) {
    Leaning.LEFT -> Color(0xFFE5534B)
    Leaning.CENTER_LEFT -> Color(0xFFE88B84)
    Leaning.CENTER -> Color(0xFF9AA5B1)
    Leaning.CENTER_RIGHT -> Color(0xFF7FA7E8)
    Leaning.RIGHT -> Color(0xFF3D7BE0)
}

val BlindspotColor = Color(0xFFF4A261)

fun regionColor(r: Region): Color = if (r == Region.HOME) Color(0xFFE5484D) else Color(0xFF3FA2C9)

/** "Schweiz" / "Deutschland" … for home stories, "International" for the rest. */
fun regionLabel(r: Region, home: app.pocketnews.data.Country): String = if (r == Region.HOME) app.pocketnews.tr(home.label) else app.pocketnews.tr("International")

/** Small coloured tag ("Politik", "Schweiz", "Mitte-links"). */
@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false,
    )
}
