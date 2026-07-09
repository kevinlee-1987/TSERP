package com.tserp.pda.ui.acquisition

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.tserp.pda.scanner.CameraScannerView
import com.tserp.pda.ui.components.PdaScaffold
import com.tserp.pda.ui.components.ScanPrompt
import com.tserp.pda.ui.components.SectionCard
import com.tserp.pda.ui.components.StatusBanner
import com.tserp.pda.ui.components.StatusPill
import com.tserp.pda.ui.theme.Spacing
import com.tserp.pda.ui.theme.StatusLevel

private val GRADES = listOf(
    "NEW" to "全新", "P10" to "十品", "P9" to "九品", "P8" to "八品", "P7" to "七品", "P6" to "六品",
)

/**
 * 收书现场评估（A4）：待机扫码 → 本地查+算价(建议横幅/震动) → 选品相/改实际价 → 收/不收 → 循环。
 * 全程离线（本地索引+规则），台账入离线队列网络恢复自动上传。套用统一设计系统与一级页保持一致。
 */
@Composable
fun AcquisitionScreen(
    onBack: () -> Unit,
    viewModel: AcquisitionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val lastResult by viewModel.lastResult.collectAsState()
    val error by viewModel.error.collectAsState()
    val syncMessage by viewModel.syncMessage.collectAsState()
    val localCount by viewModel.localCount.collectAsState()
    val pendingCount by viewModel.pendingCount.collectAsState()
    val vibrateSignal by viewModel.vibrate.collectAsState()
    val context = LocalContext.current

    var showCamera by remember { mutableStateOf(false) }

    // 进页在线即自动增量同步一次（离线静默），保证本地书库/价格与服务端一致
    LaunchedEffect(Unit) { viewModel.autoSync() }

    LaunchedEffect(vibrateSignal) {
        if (vibrateSignal > 0) {
            val vibrator = context.getSystemService(Vibrator::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(400)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        PdaScaffold(
            title = "收书",
            onBack = onBack,
            actions = {
                if (pendingCount > 0) {
                    StatusPill(
                        "待同步 $pendingCount",
                        StatusLevel.WARNING,
                        modifier = Modifier.padding(end = Spacing.sm),
                    )
                }
                IconButton(onClick = { viewModel.syncLibrary() }) {
                    Icon(Icons.Filled.Sync, contentDescription = "同步书库")
                }
            },
        ) {
            when (val s = state) {
                is AcqState.Idle -> IdlePane(
                    localCount, lastResult, syncMessage, error,
                    onCamera = { showCamera = true },
                )

                is AcqState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                is AcqState.Result -> ResultPane(
                    s,
                    onGrade = viewModel::selectGrade,
                    onActualPrice = viewModel::updateActualPrice,
                    onRecord = viewModel::record,
                    onCancel = viewModel::cancel,
                )
            }
        }

        if (showCamera) {
            CameraScannerView(
                onResult = { code ->
                    showCamera = false
                    viewModel.onScan(code)
                },
                onClose = { showCamera = false },
            )
        }
    }
}

@Composable
private fun IdlePane(
    localCount: Int,
    lastResult: String,
    syncMessage: String,
    error: String,
    onCamera: () -> Unit,
) {
    ScanPrompt(
        title = "请扫描 ISBN 条码",
        hint = "离线可用：本地书库查价 → 收/不收",
    ) {
        Spacer(Modifier.height(Spacing.lg))
        Button(onClick = onCamera, modifier = Modifier.height(56.dp)) {
            Icon(Icons.Filled.CameraAlt, contentDescription = null)
            Spacer(Modifier.width(Spacing.sm))
            Text("手机摄像头扫码")
        }
        Spacer(Modifier.height(Spacing.sm))
        Text(
            "本地书库 $localCount 本 · PDA 扫描头/蓝牙枪直接扫",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center,
        )
        if (lastResult.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.lg))
            Text(
                "上一本: $lastResult",
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
        if (syncMessage.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.sm))
            Text(
                syncMessage,
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
        if (error.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.sm))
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
    state: AcqState.Result,
    onGrade: (String) -> Unit,
    onActualPrice: (String) -> Unit,
    onRecord: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val v = state.lookup?.verdict
    val row = state.lookup?.row

    val (bannerText, level) = when {
        state.lookup == null -> "本地书库无此书，人工判断" to StatusLevel.NEUTRAL
        v?.suggestion == "BUY" -> "建议收购 ¥${v.buyPrice ?: "-"}" to StatusLevel.SUCCESS
        v?.suggestion == "REJECT" -> "不收！" to StatusLevel.DANGER
        v?.suggestion == "RARE" -> "高价书！转人工定价" to StatusLevel.WARNING
        else -> "无价格数据，人工判断" to StatusLevel.NEUTRAL
    }

    Column(Modifier.fillMaxSize()) {
        StatusBanner(bannerText, level)

        Spacer(Modifier.height(Spacing.md))
        SectionCard {
            Text(row?.title ?: state.isbn13, style = MaterialTheme.typography.titleLarge)
            val priceLine = if (row?.medianPrice != null) {
                "孔网中位 ¥${row.medianPrice} · 在售 ${row.onSaleCount ?: "-"}家 · 在库 ${row.inStock ?: 0}本"
            } else {
                "暂无孔网价格"
            }
            Text(priceLine, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.outline)
            if ((row?.inStock ?: 0) > 0) {
                Text(
                    "⚠ 已有库存 ${row?.inStock} 本，注意重复囤货",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFFF6A81C),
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

        OutlinedTextField(
            value = state.actualPrice,
            onValueChange = onActualPrice,
            label = { Text("实际收购价（收时可改）") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.md),
        )

        Row(
            Modifier.weight(1f).fillMaxWidth().padding(top = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.Bottom,
        ) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).height(64.dp)) {
                Text("取消")
            }
            OutlinedButton(
                onClick = { onRecord("SKIPPED") },
                enabled = !state.submitting,
                modifier = Modifier.weight(1f).height(64.dp),
            ) { Text("不收") }
            Button(
                onClick = { onRecord("TAKEN") },
                enabled = !state.submitting,
                modifier = Modifier.weight(1f).height(64.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E9E5B)),
            ) { Text(if (state.submitting) "…" else "收") }
        }
    }
}
