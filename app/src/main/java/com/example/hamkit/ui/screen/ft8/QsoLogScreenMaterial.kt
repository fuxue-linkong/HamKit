package com.example.hamkit.ui.screen.ft8

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.hamkit.R
import com.example.hamkit.data.ft8.Ft8Band
import com.example.hamkit.data.ft8.Ft8QsoRecord
import com.example.hamkit.data.ft8.QsoRecordValidator
import com.example.hamkit.data.qso.AdifExporter
import com.example.hamkit.data.qso.QsoExportFormat
import com.example.hamkit.data.qso.QsoExporter
import com.example.hamkit.ui.applicationScopedViewModel
import com.example.hamkit.ui.util.QsoLogEvent
import com.example.hamkit.ui.util.QsoLogEventTracker
import com.example.hamkit.ui.viewmodel.DeletedRecordBuffer
import com.example.hamkit.ui.viewmodel.QsoCallsignMatchMode
import com.example.hamkit.ui.viewmodel.QsoExportScope
import com.example.hamkit.ui.viewmodel.QsoLogViewModel
import com.example.hamkit.ui.viewmodel.QsoTimeRange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.example.hamkit.ui.theme.LocalMotionScale
import com.example.hamkit.ui.theme.Motions
import com.example.hamkit.ui.theme.Radii
import com.example.hamkit.ui.theme.withMotionScale

/**
 * QSO 通联日志（Material 3 风格）。
 *
 * 与 [QsoLogScreenMiuix] 行为完全等价：筛选（呼号前缀 / 频段 / 时间范围）、
 * 记录列表与空态、新增 / 编辑 / 删除（可撤销）、长按多选 / 批量删除与导出所选、
 * ADIF-XML 的保存到文件与分享。
 * 文件导出链路（CreateDocument 往返时记住格式与范围、FileProvider 分享）逐字保持原逻辑。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QsoLogScreenMaterial(
    onNavigateBack: () -> Unit = {},
) {
    val viewModel = applicationScopedViewModel<QsoLogViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val motion = LocalMotionScale.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val haptics = LocalHapticFeedback.current

    // null = 关闭；record.id == 0 → 新增
    var editingRecord by remember { mutableStateOf<Ft8QsoRecord?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    // true = 从「导出所选」进入，导出范围锁定为多选集合
    var exportSelectedOnly by remember { mutableStateOf(false) }

    val selectionActive = uiState.selectedIds.isNotEmpty()
    val selectedCount = uiState.selectedIds.size
    val allVisibleSelected = uiState.records.isNotEmpty() &&
        uiState.records.all { it.id in uiState.selectedIds }
    val itemFadeIn = Motions.standard<Float>().withMotionScale(motion)
    val itemFadeOut = Motions.exit<Float>().withMotionScale(motion)
    val itemPlacement = Motions.standard<IntOffset>().withMotionScale(motion)

    BackHandler(enabled = selectionActive) {
        viewModel.clearSelection()
    }

    fun enterSelection(record: Ft8QsoRecord) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        focusManager.clearFocus()
        keyboard?.hide()
        viewModel.startSelection(record.id)
    }

    // 删除即生效 + Snackbar 撤销：缓冲超时由 ViewModel 管理（DeletedRecordBuffer 10 秒）
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    val undoText = stringResource(R.string.qso_log_undo)
    LaunchedEffect(Unit) {
        viewModel.pendingDelete.collect { pending ->
            if (pending == null) return@collect
            val message = if (pending.items.size == 1) {
                context.getString(
                    R.string.qso_log_deleted_snackbar,
                    pending.items.first().callsign,
                )
            } else {
                context.getString(R.string.qso_log_deleted_many_snackbar, pending.items.size)
            }
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = undoText,
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    viewModel.undoDelete()
                } else if (result == SnackbarResult.Dismissed) {
                    viewModel.dismissPendingDelete()
                }
            }
        }
    }
    var showCustomRangeDialog by remember { mutableStateOf(false) }
    var showCallsignFilterDialog by remember { mutableStateOf(false) }

    // CreateDocument 往返期间记住导出参数（mimeType 在 launcher 构造时已固定）
    var pendingFormat by remember { mutableStateOf(QsoExportFormat.ADIF) }
    var pendingScope by remember { mutableStateOf(QsoExportScope.FILTERED) }
    val exportSavedText = stringResource(R.string.qso_export_saved)

    val writeSavedExport: (Uri) -> Unit = { uri ->
        val format = pendingFormat
        val exportScope = pendingScope
        scope.launch(Dispatchers.IO) {
            val content = viewModel.buildExport(format, exportScope)
            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(content.toByteArray(Charsets.UTF_8))
            }
            // 埋点：文件写入成功（失败由 openOutputStream 返回 null 表示，不记录）
            QsoLogEventTracker.log(
                QsoLogEvent.ExportSaved(
                    format.name,
                    exportScope.name.lowercase(),
                    viewModel.exportCount(exportScope),
                )
            )
            withContext(Dispatchers.Main) {
                Toast.makeText(context, exportSavedText, Toast.LENGTH_SHORT).show()
            }
        }
    }
    val saveAdifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? -> if (uri != null) writeSavedExport(uri) }
    val saveXmlLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/xml")
    ) { uri: Uri? -> if (uri != null) writeSavedExport(uri) }

    val shareText = stringResource(R.string.qso_export_share)
    val shareExport: (QsoExportFormat, QsoExportScope) -> Unit = { format, exportScope ->
        scope.launch {
            val content = viewModel.buildExport(format, exportScope)
            // 分享走 FileProvider：缓存目录文件不能直接以 file:// 暴露给外部应用
            val file = File(context.cacheDir, QsoExporter.suggestFilename(format))
            withContext(Dispatchers.IO) { file.writeText(content, Charsets.UTF_8) }
            val uri = FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_STREAM, uri)
                setDataAndType(uri, format.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, shareText))
        }
    }

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())
    val listState = rememberLazyListState()
    // 兜底：列表开始滚动时收掉任何残留的焦点/键盘（筛选输入已移出滚动区）
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }

    // 埋点：进入页面记录 screen_enter，离开时记录 screen_duration（停留时长 + 操作计数）
    DisposableEffect(Unit) {
        QsoLogEventTracker.logScreenEnter()
        onDispose { QsoLogEventTracker.endSession() }
    }

    Scaffold(
        topBar = {
            AnimatedContent(
                targetState = selectionActive,
                transitionSpec = {
                    (fadeIn(animationSpec = Motions.standard<Float>().withMotionScale(motion)) +
                        slideInVertically(
                            animationSpec = Motions.standard<IntOffset>().withMotionScale(motion),
                        ) { it / 12 }) togetherWith
                        (fadeOut(animationSpec = Motions.exit<Float>().withMotionScale(motion)) +
                            slideOutVertically(
                                animationSpec = Motions.exit<IntOffset>().withMotionScale(motion),
                            ) { -it / 12 })
                },
                label = "qsoTopBarModeMaterial",
            ) { selecting ->
                if (selecting) {
                    TopAppBar(
                        title = {
                            Text(stringResource(R.string.qso_log_selected_count, selectedCount))
                        },
                        navigationIcon = {
                            IconButton(onClick = { viewModel.clearSelection() }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.qso_log_exit_selection),
                                )
                            }
                        },
                        actions = {
                            TextButton(onClick = {
                                if (allVisibleSelected) {
                                    viewModel.clearSelection()
                                } else {
                                    viewModel.selectAll(uiState.records.map { it.id }.toSet())
                                }
                            }) {
                                Text(
                                    stringResource(
                                        if (allVisibleSelected) {
                                            R.string.qso_log_deselect_all
                                        } else {
                                            R.string.qso_log_select_all
                                        },
                                    )
                                )
                            }
                        },
                        scrollBehavior = scrollBehavior,
                    )
                } else {
                    TopAppBar(
                        title = { Text(stringResource(R.string.qso_log_title)) },
                        navigationIcon = {
                            IconButton(onClick = onNavigateBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = null
                                )
                            }
                        },
                        actions = {
                            // 「添加」直接打开一张空白记录的编辑弹窗（id = 0 表示新增）
                            TextButton(
                                onClick = {
                                    QsoLogEventTracker.log(QsoLogEvent.RecordAddStarted)
                                    editingRecord = Ft8QsoRecord(
                                        id = 0,
                                        callsign = "",
                                        grid = null,
                                    )
                                }
                            ) {
                                Text(stringResource(R.string.qso_log_add))
                            }
                            TextButton(onClick = {
                                QsoLogEventTracker.log(QsoLogEvent.ExportOpened)
                                exportSelectedOnly = false
                                showExportDialog = true
                            }) {
                                Text(stringResource(R.string.qso_log_export))
                            }
                        },
                        scrollBehavior = scrollBehavior,
                    )
                }
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = selectionActive,
                enter = slideInVertically(
                    animationSpec = Motions.standard<IntOffset>().withMotionScale(motion),
                ) { it } + fadeIn(animationSpec = Motions.standard<Float>().withMotionScale(motion)),
                exit = slideOutVertically(
                    animationSpec = Motions.exit<IntOffset>().withMotionScale(motion),
                ) { it } + fadeOut(animationSpec = Motions.exit<Float>().withMotionScale(motion)),
            ) {
                QsoSelectionBarMaterial(
                    onExport = {
                        QsoLogEventTracker.log(QsoLogEvent.ExportOpened)
                        exportSelectedOnly = true
                        showExportDialog = true
                    },
                    onDelete = viewModel::deleteSelected,
                )
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        ),
        snackbarHost = {
            com.example.hamkit.ui.component.material.SnackBarHost(hostState = snackbarHostState)
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                // 边到边下 IME inset 需在 Compose 层消费：
                // 呼号输入已移到独立弹窗；这里保留 IME 适配，避免后续在列表内加输入时重复踩坑
                .imePadding()
                .imeNestedScroll()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 32.dp,
            )
        ) {
            // ── 筛选卡（多选模式下移出列表，由 Lazy 项动画淡出/补位） ──
            if (!selectionActive) {
                item(key = "filter") {
                    Card(
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = itemFadeIn,
                                placementSpec = itemPlacement,
                                fadeOutSpec = itemFadeOut,
                            )
                            .fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                ) {
                    Column(Modifier.padding(12.dp)) {
                        QsoCallsignFilterRowMaterial(
                            value = uiState.filterCallsign,
                            onClick = { showCallsignFilterDialog = true },
                        )
                        Spacer(Modifier.height(4.dp))
                        QsoDropdownFieldMaterial(
                            label = stringResource(R.string.qso_log_match_mode_title),
                            items = listOf(
                                stringResource(R.string.qso_log_match_mode_prefix),
                                stringResource(R.string.qso_log_match_mode_exact),
                            ),
                            selectedIndex = uiState.callsignMatchMode.ordinal,
                            onMenuOpened = { QsoLogEventTracker.log(QsoLogEvent.FilterOpened) },
                            onItemSelected = { index ->
                                viewModel.setCallsignMatchMode(QsoCallsignMatchMode.entries[index])
                            },
                        )
                        QsoDropdownFieldMaterial(
                            label = stringResource(R.string.qso_log_filter_band),
                            items = listOf(stringResource(R.string.qso_log_filter_all_band)) +
                                    Ft8Band.entries.map { it.displayName },
                            // 索引 0 表示「全部频段」，其余索引对应 Ft8Band.entries[index - 1]
                            selectedIndex = uiState.filterBand?.let { Ft8Band.entries.indexOf(it) + 1 } ?: 0,
                            onMenuOpened = { QsoLogEventTracker.log(QsoLogEvent.FilterOpened) },
                            onItemSelected = { index ->
                                viewModel.setFilterBand(if (index == 0) null else Ft8Band.entries[index - 1])
                            },
                        )
                        QsoDropdownFieldMaterial(
                            label = stringResource(R.string.qso_log_filter_time),
                            items = listOf(
                                stringResource(R.string.qso_log_time_all),
                                stringResource(R.string.qso_log_time_today),
                                stringResource(R.string.qso_log_time_7d),
                                stringResource(R.string.qso_log_time_30d),
                                stringResource(R.string.qso_log_time_custom),
                            ),
                            selectedIndex = uiState.timeRange.ordinal,
                            // 选中"自定义范围"时摘要显示具体日期区间
                            summary = if (uiState.timeRange == QsoTimeRange.CUSTOM) {
                                uiState.customRange?.let { (start, end) ->
                                    stringResource(
                                        R.string.qso_log_time_custom_summary,
                                        formatLocalDateMaterial(start),
                                        formatLocalDateMaterial(end),
                                    )
                                } ?: stringResource(R.string.qso_log_time_custom)
                            } else {
                                null
                            },
                            onMenuOpened = { QsoLogEventTracker.log(QsoLogEvent.FilterOpened) },
                            onItemSelected = { index ->
                                if (index == QsoTimeRange.CUSTOM.ordinal) {
                                    showCustomRangeDialog = true
                                } else {
                                    viewModel.setTimeRange(QsoTimeRange.entries[index])
                                }
                            },
                        )
                        TextButton(
                            onClick = { viewModel.clearFilters() },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.qso_log_filter_clear))
                        }
                    }
                    }
                }
            }

            // ── 计数 ──
            item(key = "count") {
                val countText = if (uiState.records.size == uiState.totalCount) {
                    stringResource(R.string.qso_log_count, uiState.totalCount)
                } else {
                    stringResource(
                        R.string.qso_log_count_filtered,
                        uiState.records.size, uiState.totalCount,
                    )
                }
                Text(
                    text = if (!selectionActive && uiState.records.isNotEmpty()) {
                        "$countText · ${stringResource(R.string.qso_log_multiselect_hint)}"
                    } else {
                        countText
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = itemFadeIn,
                            placementSpec = itemPlacement,
                            fadeOutSpec = itemFadeOut,
                        )
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }

            // ── 记录列表 / 空态 ──
            if (uiState.records.isEmpty()) {
                item(key = "empty") {
                    Card(
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = itemFadeIn,
                                placementSpec = itemPlacement,
                                fadeOutSpec = itemFadeOut,
                            )
                            .fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(R.string.qso_log_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(uiState.records, key = { it.id }) { record ->
                    Box(
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = itemFadeIn,
                                placementSpec = itemPlacement,
                                fadeOutSpec = itemFadeOut,
                            )
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                    ) {
                        QsoRecordCardMaterial(
                            record = record,
                            isSelected = record.id in uiState.selectedIds,
                            selectionMode = selectionActive,
                            onClick = {
                                if (selectionActive) {
                                    viewModel.toggleSelection(record.id)
                                } else {
                                    QsoLogEventTracker.log(
                                        QsoLogEvent.RecordEditOpened(record.id, isAdd = false)
                                    )
                                    editingRecord = record
                                }
                            },
                            onLongClick = {
                                if (selectionActive) {
                                    viewModel.toggleSelection(record.id)
                                } else {
                                    enterSelection(record)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    // ── 添加 / 编辑弹窗 ──
    editingRecord?.let { record ->
        QsoEditDialogMaterial(
            record = record,
            onOpened = {
                QsoLogEventTracker.log(QsoLogEvent.RecordEditOpened(record.id, isAdd = record.id == 0L))
            },
            onDismiss = { editingRecord = null },
            onSave = { updated ->
                // record_saved 由 ViewModel 的 addRecord/updateRecord 记录
                if (updated.id == 0L) viewModel.addRecord(updated) else viewModel.updateRecord(updated)
                editingRecord = null
            },
            onDelete = if (record.id == 0L) null else { {
                // 删除即生效（无二次确认）：记录进缓冲，Snackbar 提供 10 秒撤销窗口
                QsoLogEventTracker.log(QsoLogEvent.RecordDeleteOpened(record.id))
                viewModel.deleteRecord(record)
                editingRecord = null
            } },
        )
    }

    // ── 呼号筛选弹窗 ──
    if (showCallsignFilterDialog) {
        QsoCallsignFilterDialogMaterial(
            initialValue = uiState.filterCallsign,
            onDismiss = {
                showCallsignFilterDialog = false
                focusManager.clearFocus()
                keyboard?.hide()
            },
            onConfirm = { value ->
                if (value != uiState.filterCallsign) {
                    viewModel.setFilterCallsign(value)
                }
                showCallsignFilterDialog = false
                focusManager.clearFocus()
                keyboard?.hide()
            },
        )
    }

    // ── 自定义日期范围弹窗 ──
    if (showCustomRangeDialog) {
        QsoCustomRangeDialogMaterial(
            initialRange = if (uiState.timeRange == QsoTimeRange.CUSTOM) uiState.customRange else null,
            onDismiss = { showCustomRangeDialog = false },
            onConfirm = { startMs, endMs ->
                viewModel.setCustomDateRange(startMs, endMs)
                showCustomRangeDialog = false
            },
        )
    }

    // ── 导出弹窗 ──
    if (showExportDialog) {
        QsoExportDialogMaterial(
            onDismiss = { showExportDialog = false },
            filteredCount = uiState.records.size,
            totalCount = uiState.totalCount,
            selectedCount = selectedCount,
            selectedOnly = exportSelectedOnly,
            filterCallsign = uiState.filterCallsign,
            filterBand = uiState.filterBand,
            timeRange = uiState.timeRange,
            customRange = uiState.customRange,
            onSaveToFile = { format, exportScope ->
                pendingFormat = format
                pendingScope = exportScope
                showExportDialog = false
                val filename = QsoExporter.suggestFilename(format)
                val launcher = if (format == QsoExportFormat.ADIF) saveAdifLauncher else saveXmlLauncher
                launcher.launch(filename)
            },
            onShare = { format, exportScope ->
                showExportDialog = false
                QsoLogEventTracker.log(
                    QsoLogEvent.ExportShared(
                        format.name,
                        exportScope.name.lowercase(),
                        viewModel.exportCount(exportScope),
                    )
                )
                shareExport(format, exportScope)
            },
        )
    }
}

/**
 * 记录卡片：呼号 + 完成标记 + 本地时间 + 频段/模式/频率 + 网格与 RST + 备注。
 * 正常态整卡点击进入编辑；多选态点击切换选中。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QsoRecordCardMaterial(
    record: Ft8QsoRecord,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val motion = LocalMotionScale.current
    val cardColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = Motions.micro<Color>().withMotionScale(motion),
        label = "qsoCardSelectedMaterial",
    )
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                if (selectionMode) this.selected = isSelected
            }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = CardDefaults.cardColors(
            containerColor = cardColor
        )
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedVisibility(
                    visible = selectionMode,
                    enter = expandHorizontally(
                        animationSpec = Motions.standard<IntSize>().withMotionScale(motion),
                    ) + fadeIn(animationSpec = Motions.standard<Float>().withMotionScale(motion)),
                    exit = shrinkHorizontally(
                        animationSpec = Motions.standard<IntSize>().withMotionScale(motion),
                    ) + fadeOut(animationSpec = Motions.exit<Float>().withMotionScale(motion)),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        QsoSelectionIndicatorMaterial(selected = isSelected)
                        Spacer(Modifier.width(8.dp))
                    }
                }
                Text(
                    text = record.callsign,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (record.isComplete) {
                        stringResource(R.string.qso_log_complete)
                    } else {
                        stringResource(R.string.qso_log_incomplete)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    // 完成状态用底色胶囊区分：完成=主色，未完成=中性色
                    color = if (record.isComplete) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .background(
                            color = if (record.isComplete) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.10f)
                            },
                            shape = RoundedCornerShape(Radii.Badge),
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = formatLocalTimeMaterial(record.qsoTime),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${record.band.displayName} · ${record.mode} · " +
                        "${AdifExporter.formatMhz(record.freqHz)} MHz",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // 有网格、或任一 RST 不是缺省值 -99 时才输出这一行
            if (record.grid != null || record.reportSent != "-99" || record.reportReceived != "-99") {
                Spacer(Modifier.height(2.dp))
                val parts = buildList {
                    record.grid?.let { add(it) }
                    if (record.reportSent != "-99") {
                        add(stringResource(R.string.qso_log_rst_sent) + " ${record.reportSent}")
                    }
                    if (record.reportReceived != "-99") {
                        add(stringResource(R.string.qso_log_rst_rcvd) + " ${record.reportReceived}")
                    }
                }
                Text(
                    text = parts.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            record.comment?.takeIf { it.isNotBlank() }?.let { comment ->
                Spacer(Modifier.height(2.dp))
                Text(
                    text = comment,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
        }
    }
}

/** 多选卡片左侧的圆形勾选标记（Material 配色）。 */
@Composable
private fun QsoSelectionIndicatorMaterial(selected: Boolean) {
    val motion = LocalMotionScale.current
    val background by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = Motions.micro<Color>().withMotionScale(motion),
        label = "qsoSelectBackgroundMaterial",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        },
        animationSpec = Motions.micro<Color>().withMotionScale(motion),
        label = "qsoSelectBorderMaterial",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.4f,
        animationSpec = Motions.press<Float>().withMotionScale(motion),
        label = "qsoSelectCheckScaleMaterial",
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = Motions.micro<Float>().withMotionScale(motion),
        label = "qsoSelectCheckAlphaMaterial",
    )
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(background)
            .border(1.5.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .size(14.dp)
                .graphicsLayer {
                    scaleX = checkScale
                    scaleY = checkScale
                    alpha = checkAlpha
                },
        )
    }
}

/** 多选模式底部操作栏（Material 版）。 */
@Composable
private fun QsoSelectionBarMaterial(
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = onExport,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
            ) {
                Text(stringResource(R.string.qso_log_export_selected))
            }
            Button(
                onClick = onDelete,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
            ) {
                Text(stringResource(R.string.qso_log_delete_selected))
            }
        }
    }
}

/**
 * 必填字段 label：文本后追加红色 `*` 标记（Material 版）。
 *
 * Material3 OutlinedTextField 的 label 接受 @Composable，可直接给星号套 error 色。
 */
@Composable
private fun requiredLabelMaterial(label: String): AnnotatedString = buildAnnotatedString {
    append(label)
    withStyle(SpanStyle(color = MaterialTheme.colorScheme.error)) { append(" *") }
}

/**
 * 新增 / 编辑弹窗。
 *
 * 所有输入校验、默认值推导（切换频段时按 id==0 才回填频率）与 [QsoLogScreenMiuix] 内部实现一致。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QsoEditDialogMaterial(
    record: Ft8QsoRecord,
    onOpened: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (Ft8QsoRecord) -> Unit,
    onDelete: (() -> Unit)?,
) {
    // 以 record.id 为 key：切换到另一条记录时重置表单草稿
    var callsign by remember(record.id) { mutableStateOf(record.callsign) }
    var grid by remember(record.id) { mutableStateOf(record.grid ?: "") }
    var reportSent by remember(record.id) { mutableStateOf(record.reportSent) }
    var reportReceived by remember(record.id) { mutableStateOf(record.reportReceived) }
    var band by remember(record.id) { mutableStateOf(record.band) }
    var freqMhz by remember(record.id) { mutableStateOf(AdifExporter.formatMhz(record.freqHz)) }
    var comment by remember(record.id) { mutableStateOf(record.comment ?: "") }
    var isComplete by remember(record.id) { mutableStateOf(record.isComplete) }
    // 校验失败信息（null = 无错误）；保存被拦截时置位，修改对应字段后立即清除
    var callsignError by remember(record.id) { mutableStateOf<String?>(null) }
    var freqError by remember(record.id) { mutableStateOf<String?>(null) }

    // 埋点：对话框组合即视为打开（record_edit_opened），仅触发一次
    DisposableEffect(record.id) {
        onOpened()
        onDispose { }
    }

    // 埋点：记录字段修改（field 为语义化字段名，change_count 由追踪器自增）
    fun logFieldChange(field: String) {
        QsoLogEventTracker.log(QsoLogEvent.RecordFieldChanged(field, QsoLogEventTracker.nextChangeCount(field)))
    }

    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (record.id == 0L) R.string.qso_log_add_title else R.string.qso_log_edit_title
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .imeNestedScroll()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = callsign,
                        onValueChange = { value ->
                            callsign = value.uppercase()
                                .filter { it in 'A'..'Z' || it in '0'..'9' }
                                .take(QsoRecordValidator.CALLSIGN_MAX_LENGTH)
                            if (callsignError != null) callsignError = null
                            logFieldChange("callsign")
                        },
                        label = { requiredLabelMaterial(stringResource(R.string.qso_log_field_callsign)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    )
                    OutlinedTextField(
                        value = grid,
                        onValueChange = { value ->
                            grid = value.uppercase().filter { it.isLetterOrDigit() }.take(8)
                            logFieldChange("grid")
                        },
                        label = { Text(stringResource(R.string.qso_log_field_grid)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = reportSent,
                        onValueChange = { value ->
                            reportSent = value.uppercase()
                                .filter { it.isDigit() || it == '+' || it == '-' || it == 'R' }
                                .take(4)
                            logFieldChange("report_sent")
                        },
                        label = { Text(stringResource(R.string.qso_log_field_rst_sent)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    )
                    OutlinedTextField(
                        value = reportReceived,
                        onValueChange = { value ->
                            reportReceived = value.uppercase()
                                .filter { it.isDigit() || it == '+' || it == '-' || it == 'R' }
                                .take(4)
                            logFieldChange("report_received")
                        },
                        label = { Text(stringResource(R.string.qso_log_field_rst_rcvd)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = freqMhz,
                        onValueChange = { value ->
                            freqMhz = value.filter { it.isDigit() || it == '.' }.take(10)
                            if (freqError != null) freqError = null
                            logFieldChange("freq")
                        },
                        label = { requiredLabelMaterial(stringResource(R.string.qso_log_field_freq)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.qso_log_field_complete),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.weight(1f))
                        androidx.compose.material3.Switch(
                            checked = isComplete,
                            onCheckedChange = {
                                isComplete = it
                                logFieldChange("is_complete")
                            }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                // 频段：6 列 × 2 行紧凑选择（与 Miuix 版排布一致）
                Ft8Band.entries.chunked(6).forEach { rowBands ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        rowBands.forEach { b ->
                            QsoBandChipMaterial(
                                label = b.displayName,
                                selected = b == band,
                                onClick = {
                                    band = b
                                    // 无论新增还是编辑，选择频段后回填该频段中心频率；用户仍可手动修改频率
                                    freqMhz = AdifExporter.formatMhz(b.freqHz)
                                    logFieldChange("band")
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { value ->
                        if (value.length <= 60) comment = value
                        logFieldChange("comment")
                    },
                    label = { Text(stringResource(R.string.qso_log_field_comment)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    // 保存前硬校验：呼号 + 频率；失败时标记错误并保持对话框打开（与 Miuix 版一致）
                    val trimmedCallsign = callsign.trim().uppercase()
                    val callsignProblem = QsoRecordValidator.validateCallsign(trimmedCallsign)
                    val (freqMhzValue, freqProblem) = QsoRecordValidator.validateFreqMhz(freqMhz)
                    callsignError = callsignProblem
                    freqError = freqProblem
                    if (callsignProblem != null || freqProblem != null) {
                        Toast.makeText(
                            context,
                            callsignProblem ?: freqProblem.orEmpty(),
                            Toast.LENGTH_SHORT,
                        ).show()
                        QsoLogEventTracker.log(QsoLogEvent.RecordSaveBlocked)
                        return@TextButton
                    }
                    val freqMhzChecked = freqMhzValue ?: 0.0
                    val freqHz = (freqMhzChecked * 1_000_000).toLong()
                    QsoLogEventTracker.log(QsoLogEvent.RecordSavedFromDialog)
                    onSave(
                        record.copy(
                            callsign = trimmedCallsign,
                            grid = grid.trim().uppercase().ifEmpty { null },
                            reportSent = reportSent.ifBlank { "-99" },
                            reportReceived = reportReceived.ifBlank { "-99" },
                            band = band,
                            freqHz = freqHz,
                            comment = comment.trim().ifEmpty { null },
                            isComplete = isComplete,
                        )
                    )
                    // 软提示：保存成功后如果频率远离所选频段，仅 Toast 提醒
                    if (QsoRecordValidator.isFreqFarFromBand(freqMhzChecked, band)) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.qso_log_freq_band_mismatch),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            ) {
                Text(stringResource(R.string.qso_log_save))
            }
        },
        dismissButton = {
            Row {
                // 编辑已有记录才提供删除入口；点删除先关掉编辑态再弹确认框
                onDelete?.let { delete ->
                    TextButton(onClick = delete) {
                        Text(
                            text = stringResource(R.string.qso_log_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        },
    )
}

/** 呼号筛选摘要行：列表内不再放可编辑输入框，点按进入独立弹窗编辑。 */
@Composable
private fun QsoCallsignFilterRowMaterial(
    value: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { role = Role.Button }
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.qso_log_filter_callsign),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                value.ifBlank { stringResource(R.string.qso_log_filter_unset) },
                style = MaterialTheme.typography.bodyMedium,
                color = if (value.isBlank()) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
        Icon(
            Icons.Rounded.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** 呼号筛选编辑弹窗：草稿确认后才应用，不自动弹键盘。 */
@Composable
private fun QsoCallsignFilterDialogMaterial(
    initialValue: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var draft by remember { mutableStateOf(initialValue) }
    fun sanitize(raw: String): String =
        raw.uppercase().filter { it.isLetterOrDigit() }.take(12)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.qso_log_filter_callsign)) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = sanitize(it) },
                label = { Text(stringResource(R.string.qso_log_field_callsign)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onConfirm(draft) },
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(draft) }) {
                Text(stringResource(R.string.qso_log_time_custom_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

/**
 * 导出弹窗：格式（ADIF / XML）+ 范围（当前筛选 / 全部记录），可保存到文件或分享。
 * 没有任何可导出记录时两个动作都禁用。
 */
@Composable
private fun QsoExportDialogMaterial(
    onDismiss: () -> Unit,
    filteredCount: Int,
    totalCount: Int,
    selectedCount: Int,
    selectedOnly: Boolean,
    filterCallsign: String,
    filterBand: Ft8Band?,
    timeRange: QsoTimeRange,
    customRange: Pair<Long, Long>?,
    onSaveToFile: (QsoExportFormat, QsoExportScope) -> Unit,
    onShare: (QsoExportFormat, QsoExportScope) -> Unit,
) {
    var format by remember { mutableStateOf(QsoExportFormat.ADIF) }
    var scope by remember {
        mutableStateOf(
            if (selectedOnly) QsoExportScope.SELECTED else QsoExportScope.FILTERED
        )
    }
    fun countFor(target: QsoExportScope): Int = when (target) {
        QsoExportScope.FILTERED -> filteredCount
        QsoExportScope.ALL -> totalCount
        QsoExportScope.SELECTED -> selectedCount
    }
    val count = countFor(scope)

    val summary = buildFilterSummary(filterCallsign, filterBand, timeRange, customRange)
    val hasActiveFilters = filteredCount < totalCount

    // 埋点：导出格式 / 范围切换（仅在用户主动切换时记录）
    fun logFormatChange(f: QsoExportFormat) {
        QsoLogEventTracker.log(QsoLogEvent.ExportFormatChanged(f.name))
    }
    fun logScopeChange(target: QsoExportScope) {
        QsoLogEventTracker.log(
            QsoLogEvent.ExportScopeChanged(target.name.lowercase(), countFor(target))
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.qso_log_export)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.qso_export_format),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QsoExportFormat.entries.forEach { f ->
                        QsoChoiceChipMaterial(
                            label = if (f == QsoExportFormat.ADIF) "ADIF (.adi)" else "XML (.xml)",
                            selected = format == f,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                format = f
                                logFormatChange(f)
                            },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.qso_export_scope),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                if (selectedOnly) {
                    // 从「导出所选」进入：范围固定为多选集合
                    Text(
                        text = stringResource(
                            R.string.qso_export_chip_count,
                            stringResource(R.string.qso_export_scope_selected),
                            selectedCount,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QsoChoiceChipMaterial(
                            label = stringResource(
                                R.string.qso_export_chip_count,
                                stringResource(R.string.qso_export_scope_filtered),
                                filteredCount,
                            ),
                            selected = scope == QsoExportScope.FILTERED,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                scope = QsoExportScope.FILTERED
                                logScopeChange(QsoExportScope.FILTERED)
                            },
                        )
                        QsoChoiceChipMaterial(
                            label = stringResource(
                                R.string.qso_export_chip_count,
                                stringResource(R.string.qso_export_scope_all),
                                totalCount,
                            ),
                            selected = scope == QsoExportScope.ALL,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                scope = QsoExportScope.ALL
                                logScopeChange(QsoExportScope.ALL)
                            },
                        )
                    }
                }
                // 两个范围条数不同 → 用强调色提示差异，避免"子集冒充全量"
                if (hasActiveFilters && !selectedOnly) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.qso_export_diff_warning, totalCount - filteredCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.qso_export_filter_summary, summary),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    // 最后确认文案：空 → 提示无可导出；筛选结果 → 明示匹配条数；
                    // 全部 + 有活跃筛选 → 警告不受筛选限制；所选 → 明示选中条数
                    text = when {
                        count == 0 -> stringResource(R.string.qso_export_empty)
                        scope == QsoExportScope.FILTERED ->
                            stringResource(R.string.qso_export_confirm_filtered, filteredCount)
                        scope == QsoExportScope.SELECTED ->
                            stringResource(R.string.qso_export_confirm_selected, selectedCount)
                        hasActiveFilters ->
                            stringResource(R.string.qso_export_confirm_all_warning, totalCount)
                        else -> stringResource(R.string.qso_log_count, totalCount)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        count == 0 -> MaterialTheme.colorScheme.error
                        scope == QsoExportScope.ALL && hasActiveFilters ->
                            MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSaveToFile(format, scope) },
                enabled = count > 0,
            ) {
                Text(stringResource(R.string.qso_export_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onShare(format, scope) },
                enabled = count > 0,
            ) {
                Text(stringResource(R.string.qso_export_share))
            }
        },
    )
}

/** 频段选择胶囊：选中态用 primary 实心，未选中用 surfaceVariant 保持可见性 */
@Composable
private fun QsoBandChipMaterial(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
        colors = if (selected) {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        } else {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall)
    }
}

/** 导出弹窗里的二选一胶囊（格式 / 范围），语义上是单选，故用 FilterChip */
@Composable
private fun QsoChoiceChipMaterial(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label, style = MaterialTheme.typography.labelSmall) },
        modifier = modifier,
    )
}

/**
 * 下拉选择行（Material 版）：用于筛选卡的频段 / 时间范围。
 *
 * 用 ExposedDropdownMenuBox 托管展开态与锚点定位，避免自绘 Box 锚点在弹窗内错位。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QsoDropdownFieldMaterial(
    label: String,
    items: List<String>,
    selectedIndex: Int,
    summary: String? = null,
    onMenuOpened: () -> Unit = {},
    onItemSelected: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val safeIndex = if (items.isEmpty()) -1 else selectedIndex.coerceIn(0, items.lastIndex)

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = {
            expanded = it
            // 埋点：仅展开时记录（收起不算一次"打开筛选菜单"）
            if (it) onMenuOpened()
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .clickable { expanded = true }
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                summary?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = if (safeIndex >= 0) items[safeIndex] else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            items.forEachIndexed { index, text ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        // 防御 items 与外部索引不同步导致的越界
                        if (index in items.indices) {
                            onItemSelected(index)
                        }
                        expanded = false
                    },
                )
            }
        }
    }
}

private fun formatLocalTimeMaterial(epochMs: Long): String =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(epochMs))

private fun formatLocalDateMaterial(epochMs: Long): String =
    DateTimeFormatter.ofPattern("yyyy-MM-dd")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(epochMs))

/**
 * 自定义日期范围弹窗（Material 版）：开始/结束日期各一个 yyyy-MM-dd 文本输入。
 * 校验：格式合法、开始 <= 结束；不合法时禁用确定按钮。
 */
@Composable
private fun QsoCustomRangeDialogMaterial(
    initialRange: Pair<Long, Long>?,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long) -> Unit,
) {
    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    val zone = ZoneId.systemDefault()

    fun toText(epochMs: Long?): String =
        epochMs?.let { formatter.format(Instant.ofEpochMilli(it).atZone(zone)) } ?: ""

    var startText by remember { mutableStateOf(toText(initialRange?.first)) }
    var endText by remember { mutableStateOf(toText(initialRange?.second)) }

    fun parse(text: String): LocalDate? = try {
        LocalDate.parse(text.trim(), formatter)
    } catch (_: Exception) {
        null
    }

    val start = parse(startText)
    val end = parse(endText)
    val valid = start != null && end != null && !start.isAfter(end)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.qso_log_time_custom_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = startText,
                    onValueChange = { startText = it },
                    label = { Text(stringResource(R.string.qso_log_time_custom_start)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = endText,
                    onValueChange = { endText = it },
                    label = { Text(stringResource(R.string.qso_log_time_custom_end)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (valid) {
                        onConfirm(
                            start!!.atStartOfDay(zone).toInstant().toEpochMilli(),
                            end!!.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1,
                        )
                    }
                },
                enabled = valid,
            ) {
                Text(stringResource(R.string.qso_log_time_custom_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}
