package com.perfecta.badiya.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.perfecta.badiya.android.R

/** "ليل البادية": the night palette from the approved v2 design. */
object Badiya {
    val Night = Color(0xFF121B33)
    val Night2 = Color(0xFF1C2744)
    val Bar = Color(0xFF172039)
    val Hairline = Color(0xFF25304F)
    val Track = Color(0xFF2C3958)
    val Outline = Color(0xFF3A476A)
    val Selected = Color(0xFF2A3656)
    val Star = Color(0xFFEEF0F5)
    val Ash = Color(0xFF9AA3BA)
    val AshLight = Color(0xFFC9CEDC)
    val Sadu = Color(0xFFC4402A)
    val SaduLight = Color(0xFFF0A08F)
    val Turquoise = Color(0xFF4CC2B0)
    val TurquoiseLight = Color(0xFF7FD8CA)
    val TurquoiseInk = Color(0xFF0E2A27)
    val Sand = Color(0xFFD9C29A)
    val SandInk = Color(0xFF1A1408)
    val SandLight = Color(0xFFE6D4B0)
    val Rain = Color(0xFF8FD0F2)
    val RainLight = Color(0xFFCDEBFA)
    val Land = Color(0xFF1A2440)
    val Sky = Color(0xFF0F1730)
    val Wadi = Color(0xFF24486A)
    val WadiLabel = Color(0xFF7FA6C2)
    val Dirt = Color(0xFFA8916A)
    val DirtLabel = Color(0xFFC9B48E)
}

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, weight: Int) = Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val ReemKufi = FontFamily(variable(R.font.reem_kufi, 500), variable(R.font.reem_kufi, 600), variable(R.font.reem_kufi, 700))
val ReadexPro = FontFamily(
    variable(R.font.readex_pro, 300), variable(R.font.readex_pro, 400), variable(R.font.readex_pro, 500),
    variable(R.font.readex_pro, 600), variable(R.font.readex_pro, 700),
)

object Type {
    val screenTitle = TextStyle(fontFamily = ReemKufi, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 36.sp, color = Badiya.Star)
    val sheetTitle = TextStyle(fontFamily = ReemKufi, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp, color = Badiya.Star)
    val name = TextStyle(fontFamily = ReemKufi, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, color = Badiya.Star)
    val nameLarge = TextStyle(fontFamily = ReemKufi, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp, color = Badiya.Star)
    val body = TextStyle(fontFamily = ReadexPro, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp, color = Badiya.Star)
    val bodyLarge = TextStyle(fontFamily = ReadexPro, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp, color = Badiya.Star)
    val label = TextStyle(fontFamily = ReadexPro, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp, color = Badiya.Ash)
    val caption = TextStyle(fontFamily = ReadexPro, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp, color = Badiya.Ash)
    val button = TextStyle(fontFamily = ReadexPro, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp)
    val number = TextStyle(fontFamily = ReadexPro, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp, color = Badiya.Star)
    val numberLarge = TextStyle(fontFamily = ReadexPro, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 40.sp, color = Badiya.Star)
}

@Composable
fun BadiyaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Badiya.Turquoise, onPrimary = Badiya.TurquoiseInk,
            secondary = Badiya.Sand, onSecondary = Badiya.SandInk,
            tertiary = Badiya.Sadu, onTertiary = Color.White,
            background = Badiya.Night, onBackground = Badiya.Star,
            surface = Badiya.Night, onSurface = Badiya.Star,
            surfaceVariant = Badiya.Night2, onSurfaceVariant = Badiya.AshLight,
            surfaceContainer = Badiya.Night2, surfaceContainerHigh = Badiya.Night2, surfaceContainerHighest = Badiya.Selected,
            outline = Badiya.Outline, outlineVariant = Badiya.Hairline,
            error = Badiya.SaduLight, onError = Badiya.Night,
        ),
        typography = MaterialTheme.typography.let { t ->
            t.copy(
                bodyLarge = Type.bodyLarge, bodyMedium = Type.body, bodySmall = Type.caption,
                labelLarge = Type.button, labelMedium = Type.label, labelSmall = Type.caption,
                titleLarge = Type.name, titleMedium = Type.body.copy(fontWeight = FontWeight.Medium),
                headlineSmall = Type.nameLarge, headlineMedium = Type.screenTitle,
            )
        },
        content = content,
    )
}
