package com.tserp.pda.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * PDA 暗色主题：大字号大按钮（04 文档 B1 交互原则），仓库环境看得清、戴手套点得中
 */
private val DarkColors = darkColorScheme(
    primary = Color(0xFF4C9EEB),
    secondary = Color(0xFF52B788),
    background = Color(0xFF0D1B2A),
    surface = Color(0xFF1B2A3A),
    error = Color(0xFFE5484D),
)

private val PdaTypography = Typography(
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 18.sp),
    labelLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium),
)

@Suppress("UNUSED_PARAMETER")
@Composable
fun TserpPdaTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = PdaTypography,
        content = content,
    )
}
