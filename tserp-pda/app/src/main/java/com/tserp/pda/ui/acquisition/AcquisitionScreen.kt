package com.tserp.pda.ui.acquisition

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.tserp.pda.scanner.CameraScannerView
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

private val GRADES = listOf(
    "NEW" to "全新", "P10" to "十品", "P9" to "九品", "P8" to "八品", "P7" to "七品", "P6" to "六品",
)

/**
 * 收书现场评估（A4）：待机扫码 → 本地查+算价(建议横幅/震动) → 选品相/改实际价 → 记 收/不收 → 循环。
 * 全程离线（本地索引+规则），台账入离线队列网络恢复自动上传。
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

    var showCamera by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text("收书", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (pendingCount > 0) {
                Badge(modifier = Modifier.padding(end = 8.dp)) { Text("待同步 $pendingCount") }
            }
            TextButton(onClick = { viewModel.syncLibrary() }) { Text("同步书库($localCount)") }
        }

        when (val s = state) {
            is AcqState.Idle -> IdlePane(lastResult, error, syncMessage, onCamera = { showCamera = true })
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
private fun IdlePane(lastResult: String, error: String, syncMessage: String, onCamera: () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("请扫描 ISBN 条码", style = MaterialTheme.typography.headlineMedium)
        Text(
            "离线可用：本地书库查价 → 收/不收",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 8.dp),
        )
        Button(
            onClick = onCamera,
            modifier = Modifier.padding(top = 24.dp).height(56.dp),
        ) { Text("📷 手机摄像头扫码") }
        Text(
            "（PDA 扫描头/蓝牙扫码枪 直接扫，无需点此）",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (lastResult.isNotEmpty()) {
            Text(
                "上一本: $lastResult",
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 24.dp),
            )
        }
        if (syncMessage.isNotEmpty()) {
            Text(
                syncMessage,
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        if (error.isNotEmpty()) {
            Text(
                error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 16.dp),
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

    // 建议横幅：绿=收 红=不收 金=高价书 灰=人工/本地无
    val (bannerText, bannerColor) = when {
        state.lookup == null -> "本地书库无此书，人工判断" to Color(0xFF616161)
        v?.suggestion == "BUY" -> "建议收购 ¥${v.buyPrice ?: "-"}" to Color(0xFF2E7D32)
        v?.suggestion == "REJECT" -> "不收！" to Color(0xFFC62828)
        v?.suggestion == "RARE" -> "高价书！转人工定价" to Color(0xFFF9A825)
        else -> "无价格数据，人工判断" to Color(0xFF616161)
    }

    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxWidth().background(bannerColor, RoundedCornerShape(8.dp)).padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(bannerText, style = MaterialTheme.typography.titleLarge, color = Color.White)
        }

        Text(
            row?.title ?: state.isbn13,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(top = 10.dp),
        )
        val priceLine = if (row?.medianPrice != null) {
            "孔网中位 ¥${row.medianPrice} · 在售 ${row.onSaleCount ?: "-"}家 · 在库 ${row.inStock ?: 0}本" +
                if (row.blacklist == true) " · ⚠黑名单" else ""
        } else {
            "暂无孔网价格"
        }
        Text(priceLine, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.outline)
        if ((row?.inStock ?: 0) > 0) {
            Text(
                "⚠ 已有库存 ${row?.inStock} 本，注意是否重复囤货",
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFF9A825),
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        Text("选择品相", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 6.dp),
        ) {
            items(GRADES) { (code, label) ->
                val selected = state.selectedGrade == code
                Button(
                    onClick = { onGrade(code) },
                    modifier = Modifier.height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.surface,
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
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )

        Row(
            Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).height(64.dp)) {
                Text("取消")
            }
            OutlinedButton(
                onClick = { onRecord("SKIPPED") },
                enabled = !state.submitting,
                modifier = Modifier.weight(1.5f).height(64.dp),
            ) { Text("不收") }
            Button(
                onClick = { onRecord("TAKEN") },
                enabled = !state.submitting,
                modifier = Modifier.weight(1.5f).height(64.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
            ) { Text(if (state.submitting) "记录中…" else "收") }
        }
    }
}
