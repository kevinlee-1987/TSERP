package com.tserp.pda.ui.sorting

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.tserp.pda.ui.components.PdaScaffold
import com.tserp.pda.ui.components.ScanPrompt
import com.tserp.pda.ui.components.SectionCard
import com.tserp.pda.ui.components.StatusBanner
import com.tserp.pda.ui.components.StatusPill
import com.tserp.pda.ui.theme.Spacing
import com.tserp.pda.ui.theme.StatusLevel

private val GRADES = listOf("NEW" to "全新", "P10" to "十品", "P9" to "九品", "P8" to "八品", "P7" to "七品", "P6" to "六品")

/**
 * 分拣入库（04 文档 B2）：待机扫码 → 结果页(价格/建议横幅/震动) → 品相/缺陷 → 确认打印 → 循环
 */
@Composable
fun SortingScreen(
    onBack: () -> Unit,
    viewModel: SortingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val lastResult by viewModel.lastResult.collectAsState()
    val error by viewModel.error.collectAsState()
    val vibrateSignal by viewModel.vibrate.collectAsState()
    val pendingCount by viewModel.pendingCount.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(vibrateSignal) {
        if (vibrateSignal > 0) {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Vibrator::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(400)
            }
        }
    }

    PdaScaffold(
        title = "分拣入库",
        onBack = onBack,
        actions = {
            if (pendingCount > 0) {
                StatusPill(
                    "待同步 $pendingCount",
                    StatusLevel.WARNING,
                    modifier = Modifier.padding(end = Spacing.sm),
                )
            }
        },
    ) {
        when (val s = state) {
            is SortingState.Idle -> IdlePane(lastResult, error)
            is SortingState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            is SortingState.Result -> ResultPane(
                s,
                onGrade = viewModel::selectGrade,
                onDefect = viewModel::toggleDefect,
                onConfirm = viewModel::confirm,
                onCancel = viewModel::cancel,
            )
        }
    }
}

@Composable
private fun IdlePane(lastResult: String, error: String) {
    ScanPrompt(title = "请扫描 ISBN 条码", hint = "键盘模式：直接输入 + 回车") {
        if (lastResult.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.xl))
            Text(
                "上一册: $lastResult",
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
        if (error.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.lg))
            Text(
                error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ResultPane(
    state: SortingState.Result,
    onGrade: (String) -> Unit,
    onDefect: (String) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val scan = state.scan
    Column(Modifier.fillMaxSize()) {
        // 建议横幅：绿=收 红=不收 琥珀=高价书 灰=人工/离线
        val (bannerText, level) = when {
            state.offline -> "离线盲收（仅记录 ISBN+品相）" to StatusLevel.NEUTRAL
            scan?.suggestion == "BUY" -> "建议收购 ¥${scan.buyPrice ?: "-"}" to StatusLevel.SUCCESS
            scan?.suggestion == "REJECT" -> "不收！" to StatusLevel.DANGER
            scan?.suggestion == "RARE" -> "高价书！转人工定价" to StatusLevel.WARNING
            else -> "无价格数据，人工判断" to StatusLevel.NEUTRAL
        }
        StatusBanner(bannerText, level)

        Spacer(Modifier.height(Spacing.md))
        SectionCard {
            Text(
                scan?.catalog?.title ?: state.isbn13,
                style = MaterialTheme.typography.titleLarge,
            )
            val priceLine = scan?.priceInfo?.let {
                "孔网 最低¥${it.minPrice ?: "-"} 中位¥${it.medianPrice ?: "-"} 在售${it.onSaleCount ?: "-"}家" +
                    if (it.stale == true) "（价格可能过期）" else ""
            } ?: "暂无孔网价格"
            Text(priceLine, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.outline)
            scan?.refPrice?.let {
                Text(
                    "参考价 ¥$it   收购价 ¥${scan.buyPrice ?: "-"}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }

        Text("选择品相", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = Spacing.md))
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier.padding(top = Spacing.xs),
        ) {
            items(GRADES) { (code, label) ->
                val selected = state.selectedGrade == code
                Button(
                    onClick = { onGrade(code) },
                    modifier = Modifier.height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.surface,
                        contentColor = Color.White,
                    ),
                ) { Text(label) }
            }
        }

        Text("缺陷(可跳过)", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = Spacing.md))
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            modifier = Modifier.padding(top = Spacing.xs),
        ) {
            items(DEFECT_TAGS) { tag ->
                FilterChip(
                    selected = tag in state.defects,
                    onClick = { onDefect(tag) },
                    label = { Text(tag, textAlign = TextAlign.Center) },
                )
            }
        }

        Row(
            Modifier.weight(1f).fillMaxWidth().padding(top = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.Bottom,
        ) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).height(64.dp)) {
                Text("取消")
            }
            Button(
                onClick = onConfirm,
                enabled = state.selectedGrade != null && !state.submitting,
                modifier = Modifier.weight(2f).height(64.dp),
            ) {
                Text(if (state.submitting) "提交中…" else "确认入库并打印")
            }
        }
    }
}
