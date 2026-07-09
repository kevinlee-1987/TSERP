package com.tserp.pda.ui.photo

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tserp.pda.data.photo.PhotoRepository
import com.tserp.pda.scanner.ScannerManager
import com.tserp.pda.ui.components.PdaScaffold
import com.tserp.pda.ui.components.ScanPrompt
import com.tserp.pda.ui.components.SectionCard
import com.tserp.pda.ui.components.StatusBanner
import com.tserp.pda.ui.theme.Spacing
import com.tserp.pda.ui.theme.StatusLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class PhotoViewModel @Inject constructor(
    private val scannerManager: ScannerManager,
    private val repository: PhotoRepository,
) : ViewModel() {

    data class UiState(
        /** null=等扫图书码；非null=已锁定图书码、进入拍照 */
        val itemCode: String? = null,
        val photos: List<File> = emptyList(),
        val uploading: Boolean = false,
        val message: String = "",
        val isError: Boolean = false,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { scannerManager.scanResults.collect(::onScan) }
    }

    fun onScan(code: String) {
        if (_state.value.itemCode == null) {
            _state.update { it.copy(itemCode = code.trim(), message = "") }
        }
    }

    fun setItemCode(code: String) {
        if (code.isNotBlank()) _state.update { it.copy(itemCode = code.trim(), message = "") }
    }

    fun addPhoto(file: File) = _state.update { it.copy(photos = it.photos + file) }

    fun removePhoto(file: File) {
        file.delete()
        _state.update { it.copy(photos = it.photos - file) }
    }

    fun upload() {
        val current = _state.value
        val code = current.itemCode ?: return
        if (current.photos.isEmpty()) {
            _state.update { it.copy(message = "至少拍一张实拍图", isError = true) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(uploading = true, message = "") }
            try {
                repository.upload(code, current.photos)
                current.photos.forEach { it.delete() }
                _state.value = UiState(message = "$code 上传成功 ${current.photos.size} 张，可扫下一本")
            } catch (e: Exception) {
                _state.update { it.copy(uploading = false, message = e.message ?: "上传失败", isError = true) }
            }
        }
    }

    fun reset() {
        _state.value.photos.forEach { it.delete() }
        _state.value = UiState()
    }

    override fun onCleared() {
        _state.value.photos.forEach { it.delete() }
        super.onCleared()
    }
}

/** 实拍上传（一书一拍）：扫图书码 → 拍照(可多张) → 上传 → 循环下一本。 */
@Composable
fun PhotoScreen(
    onBack: () -> Unit,
    viewModel: PhotoViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    PdaScaffold(title = "实拍上传", onBack = onBack) {
        if (state.message.isNotEmpty()) {
            StatusBanner(
                state.message,
                if (state.isError) StatusLevel.DANGER else StatusLevel.SUCCESS,
            )
            Spacer(Modifier.height(Spacing.lg))
        }

        if (state.itemCode == null) {
            ScanPrompt(title = "扫图书码", hint = "扫一书一码的图书条码，再拍实拍图") {
                Spacer(Modifier.height(Spacing.lg))
                var manual by remember { mutableStateOf("") }
                OutlinedTextField(
                    value = manual,
                    onValueChange = { manual = it },
                    label = { Text("或手动输入图书码") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Spacing.sm))
                Button(
                    onClick = { viewModel.setItemCode(manual) },
                    enabled = manual.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("确定") }
            }
        } else {
            SectionCard(title = "图书码") {
                Text(state.itemCode!!, style = MaterialTheme.typography.headlineMedium)
            }
            Spacer(Modifier.height(Spacing.md))

            PhotoCaptureView(
                onCaptured = viewModel::addPhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
            Spacer(Modifier.height(Spacing.md))

            if (state.photos.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    items(state.photos) { file ->
                        Thumb(file) { viewModel.removePhoto(file) }
                    }
                }
                Spacer(Modifier.height(Spacing.md))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                OutlinedButton(
                    onClick = viewModel::reset,
                    enabled = !state.uploading,
                    modifier = Modifier.weight(1f),
                ) { Text("重扫") }
                Button(
                    onClick = viewModel::upload,
                    enabled = !state.uploading && state.photos.isNotEmpty(),
                    modifier = Modifier.weight(2f),
                ) { Text(if (state.uploading) "上传中…" else "上传 ${state.photos.size} 张") }
            }
        }
    }
}

/** 已拍缩略图，点击移除。 */
@Composable
private fun Thumb(file: File, onRemove: () -> Unit) {
    val bitmap = remember(file.path) {
        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
        BitmapFactory.decodeFile(file.path, opts)?.asImageBitmap()
    }
    Box(
        Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onRemove),
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(72.dp),
            )
        }
        Icon(
            Icons.Filled.Close,
            contentDescription = "移除",
            tint = Color.White,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(2.dp)
                .size(18.dp),
        )
    }
}
