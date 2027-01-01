package com.example.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ColorAlertAmber
import com.example.ui.theme.ColorBrandGreen
import com.example.ui.theme.ColorBrandGreenTranslucent
import com.example.ui.theme.ColorCardBackground
import com.example.ui.theme.ColorCardBorder
import com.example.ui.theme.ColorDangerRed
import com.example.ui.theme.ColorDangerRedTranslucent
import com.example.ui.theme.ColorScreenBackground
import com.example.ui.theme.ColorTextPrimary
import com.example.ui.theme.ColorTextSecondary

internal class LoginPalette(val light: Boolean) {
    val background = if (light) Color(0xFFF7FAF8) else ColorScreenBackground
    val surface = if (light) Color.White else ColorCardBackground
    val ink = if (light) Color(0xFF17251E) else ColorTextPrimary
    val secondary = if (light) Color(0xFF64736B) else ColorTextSecondary
    val muted = if (light) Color(0xFF64736B) else Color(0xFF7A8580)
    val green = if (light) Color(0xFF147D45) else ColorBrandGreen
    val field = if (light) Color.White else Color(0xFF0E100E)
    val border = if (light) Color(0xFFB8C9BF) else ColorCardBorder
    val fieldBorder = if (light) Color(0xFFB8C9BF) else Color(0xFF1F271F)
    val focus = if (light) green else Color(0xFF2EE671)
    val disabled = if (light) Color(0xFFE0EAE4) else Color(0xFF1F271F)
    val actionText = if (light) Color.White else Color(0xFF06130A)
    val actionColors = if (light) listOf(green, green)
        else listOf(Color(0xFF2EE671), Color(0xFF16A34A))
    val checkmark = if (light) Color.White else Color(0xFF0C1512)
    val amber = if (light) Color(0xFF986117) else ColorAlertAmber
    val error = if (light) Color(0xFFB6333D) else ColorDangerRed
    val errorBg = if (light) Color(0xFFFFF0F1) else ColorDangerRedTranslucent
    val successBg = if (light) Color(0xFFE7F6EC) else ColorBrandGreenTranslucent
}

@Composable
internal fun FlutterLoginAppearance(content: @Composable () -> Unit) {
    val palette = LoginPalette(true)
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = palette.green, onPrimary = palette.actionText,
            background = palette.background, onBackground = palette.ink,
            surface = palette.surface, onSurface = palette.ink,
            onSurfaceVariant = palette.secondary, outline = palette.border,
            error = palette.error
        ),
        content = content
    )
}

enum class LoginMethod {
    PHONE,
    EMAIL
}
