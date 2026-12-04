package et.ekashir.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BrandNavy = Color(0xFF0F172A)
val BrandTeal = Color(0xFF0D9488)
val BrandEmerald = Color(0xFF10B981)
val BrandAmber = Color(0xFFF59E0B)
val BrandRed = Color(0xFFEF4444)
val BrandSurface = Color(0xFFF8FAFC)

private val LightColorScheme = lightColorScheme(
    primary = BrandNavy,
    secondary = BrandTeal,
    tertiary = BrandEmerald,
    background = BrandSurface,
    surface = Color.White,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = BrandNavy,
    onSurface = BrandNavy
)

@Composable
fun RideLedgerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        content = content
    )
}
