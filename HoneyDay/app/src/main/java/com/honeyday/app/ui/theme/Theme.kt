package com.honeyday.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object HoneyColors {
    val Background = Color(0xFFFFF8EA)
    val Honey = Color(0xFFF3D58A)
    val HoneyDeep = Color(0xFFE9AE3C)
    val HoneyLight = Color(0xFFFBEBC2)
    val Brown = Color(0xFFB88A5A)
    val BrownDark = Color(0xFF8E6640)
    val Beige = Color(0xFFF3E6CF)
    val Positive = Color(0xFFA8C69A)
    val PositiveDark = Color(0xFF5E8A4E)
    val Negative = Color(0xFFE7A69A)
    val NegativeDark = Color(0xFFC0614F)
    val Card = Color(0xFFFFFFFF)
    val Text = Color(0xFF594735)
    val TextSoft = Color(0xFF8C7A66)
    val Outline = Color(0xFFEADBC0)
    val Sky = Color(0xFFB9D7E6)
    val Lavender = Color(0xFFCBB8E0)

    /** Grafiklerde ve kartlarda kullanılan pastel palet. */
    val chart = listOf(
        Color(0xFFE9AE3C), Color(0xFFB88A5A), Color(0xFFA8C69A), Color(0xFFE7A69A),
        Color(0xFF9CC3D5), Color(0xFFCBB8E0), Color(0xFFF3D58A), Color(0xFF8E6640),
        Color(0xFFD9C2A0), Color(0xFF7FA77A), Color(0xFFD48F80),
    )
    val cards = listOf(
        listOf(Color(0xFFE9AE3C), Color(0xFFB88A5A)),
        listOf(Color(0xFF9CC3A0), Color(0xFF5E8A4E)),
        listOf(Color(0xFFE7A69A), Color(0xFFB86E5F)),
        listOf(Color(0xFF9CC3D5), Color(0xFF5A8AA0)),
        listOf(Color(0xFFCBB8E0), Color(0xFF8A72A8)),
        listOf(Color(0xFF8E6640), Color(0xFF594735)),
    )
}

private val colors = lightColorScheme(
    primary = HoneyColors.Brown,
    onPrimary = Color.White,
    primaryContainer = HoneyColors.Honey,
    onPrimaryContainer = HoneyColors.Text,
    secondary = HoneyColors.HoneyDeep,
    onSecondary = HoneyColors.Text,
    secondaryContainer = HoneyColors.HoneyLight,
    onSecondaryContainer = HoneyColors.Text,
    tertiary = HoneyColors.PositiveDark,
    tertiaryContainer = HoneyColors.Positive,
    background = HoneyColors.Background,
    onBackground = HoneyColors.Text,
    surface = HoneyColors.Background,
    onSurface = HoneyColors.Text,
    surfaceVariant = HoneyColors.Beige,
    onSurfaceVariant = HoneyColors.TextSoft,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFFCF5),
    surfaceContainer = Color(0xFFFFF4DE),
    surfaceContainerHigh = Color(0xFFFBEFD6),
    surfaceContainerHighest = Color(0xFFF6E8CB),
    outline = HoneyColors.Outline,
    outlineVariant = HoneyColors.Outline,
    error = HoneyColors.NegativeDark,
    errorContainer = HoneyColors.Negative,
)

private val base = Typography()
// Renk bilinçli olarak verilmez: metin rengi LocalContentColor'dan gelir (yüzeylerde onSurface =
// koyu kahve, renkli butonlarda beyaz). Sabit renk vermek buton içerik rengini ezerdi.
private fun TextStyle.honey(weight: FontWeight? = null) = copy(
    fontFamily = FontFamily.SansSerif,
    fontWeight = weight ?: fontWeight,
)

private val typography = Typography(
    displaySmall = base.displaySmall.honey(FontWeight.Bold),
    headlineLarge = base.headlineLarge.honey(FontWeight.Bold),
    headlineMedium = base.headlineMedium.honey(FontWeight.Bold),
    headlineSmall = base.headlineSmall.honey(FontWeight.SemiBold),
    titleLarge = base.titleLarge.honey(FontWeight.SemiBold),
    titleMedium = base.titleMedium.honey(FontWeight.SemiBold),
    titleSmall = base.titleSmall.honey(FontWeight.Medium),
    bodyLarge = base.bodyLarge.honey(),
    bodyMedium = base.bodyMedium.honey(),
    bodySmall = base.bodySmall.honey().copy(color = HoneyColors.TextSoft),
    labelLarge = base.labelLarge.honey(FontWeight.SemiBold),
    labelMedium = base.labelMedium.honey(FontWeight.Medium),
    labelSmall = base.labelSmall.honey().copy(fontSize = 11.sp, color = HoneyColors.TextSoft),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun HoneyDayTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes, content = content)
}
