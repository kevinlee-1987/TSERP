package com.tserp.pda.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 设计令牌：语义状态色 + 间距栅格。集中管理，各页统一取用，杜绝硬编码 hex。
 * 暗色高对比（仓库弱光 + 戴手套），配合 [TserpPdaTheme] 深蓝底。
 */

/** 状态语义级别 */
enum class StatusLevel { SUCCESS, WARNING, DANGER, INFO, NEUTRAL }

/** 状态色（容器色 + 其上文字色） */
data class StatusColor(val container: Color, val content: Color)

object PdaStatus {
    val Success = StatusColor(Color(0xFF2E9E5B), Color.White)
    val Warning = StatusColor(Color(0xFFF6A81C), Color(0xFF15202B)) // 亮琥珀上用深字更清晰
    val Danger = StatusColor(Color(0xFFD64545), Color.White)
    val Info = StatusColor(Color(0xFF3E7CB1), Color.White)
    val Neutral = StatusColor(Color(0xFF3A4A5A), Color(0xFFE6EDF3))

    fun of(level: StatusLevel): StatusColor = when (level) {
        StatusLevel.SUCCESS -> Success
        StatusLevel.WARNING -> Warning
        StatusLevel.DANGER -> Danger
        StatusLevel.INFO -> Info
        StatusLevel.NEUTRAL -> Neutral
    }
}

/** 8dp 间距栅格 */
object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
}
