package com.tserp.pda.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
    // on* 系列显式定为浅色：darkColorScheme 默认 on* 偏深，
    // 会导致按钮/文字深色字压深色底看不清（仓库环境要高对比）
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFFE6EDF3),
    onSurface = Color(0xFFE6EDF3),
    onError = Color.White,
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
    ) {
        // 不透明背景铺满：MaterialTheme 本身不绘制背景，缺 Surface 会导致键盘弹出时
        // 居中内容位移残留成重影（真机可见）。Surface 逐帧清屏并上色。
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            content = content,
        )
    }
}
