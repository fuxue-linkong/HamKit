package com.example.hamkit.ui.screen.ft8

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.hamkit.R
import com.example.hamkit.data.ft8.Ft8Band
import com.example.hamkit.data.ft8.Ft8QsoRecord
import com.example.hamkit.data.qso.AdifExporter
import com.example.hamkit.data.qso.QsoExportFormat
import com.example.hamkit.data.qso.QsoExporter
import com.example.hamkit.ui.applicationScopedViewModel
import com.example.hamkit.ui.theme.LocalMotionScale
import com.example.hamkit.ui.theme.Motions
import com.example.hamkit.ui.theme.Radii
import com.example.hamkit.ui.theme.withMotionScale
import com.example.hamkit.ui.util.QsoLogEvent
import com.example.hamkit.ui.util.QsoLogEventTracker
import com.example.hamkit.ui.viewmodel.QsoCallsignMatchMode
import com.example.hamkit.ui.viewmodel.QsoExportScope
import com.example.hamkit.ui.viewmodel.QsoLogUiState
import com.example.hamkit.ui.viewmodel.QsoLogViewModel
import com.example.hamkit.ui.viewmodel.QsoTimeRange
import kotlinx.coroutines.launch

/**
 * QSO 通联日志（Material 3 风格）。
 *
 * 与 [QsoLogScreenMiuix] 结构与行为完全等价：筛选（呼号 / 频段 / 时间范围）、记录列表与
 * 三态空态、新增 / 编辑 / 删除（可撤销）、长按多选 / 批量删除与导出所选、
 * ADIF-XML 的保存到文件与分享。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QsoLogScreenMaterial(
    onNavigateBack: () -> Unit = {},
) {
    val viewModel = applicationScopedViewModel<QsoLogViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingDelete by viewModel.pendingDelete.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val motion = LocalMotionScale.current
    val dismissInput = rememberImeDismisser()
    val haptics = LocalHapticFeedback.current

    // null = 关闭；record.id == 0 → 新增
    var editingRecord by remember { mutableStateOf<Ft8QsoRecord?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    // true = 从「导出所选」进入，导出范围锁定为多选集合
    var exportSelectedOnly by remember { mutableStateOf(false) }
    // 筛选面板展开态（窄屏生效；宽屏侧栏常驻展开）
    var filterExpanded by remember { mutableStateOf(false) }
    var showCustomRangeDialog by remember { mutableStateOf(false) }
    // 编辑弹窗的二级弹窗：修改通联时间 / 放弃未保存修改
    var showTimeEditor by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    // 多选提示只展示到用户第一次用多选为止
    var multiselectHintShown by remember { mutableStateOf(false) }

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
    BackHandler(enabled = filterExpanded && !selectionActive) {
        filterExpanded = false
        dismissInput()
    }

    LaunchedEffect(selectionActive) {
        if (selectionActive) {
            multiselectHintShown = true
            filterExpanded = false
            dismissInput()
        }
    }

    fun enterSelection(record: Ft8QsoRecord) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        dismissInput()
        viewModel.startSelection(record.id)
    }

    /** 打开新增记录弹窗（埋点 + 空记录） */
    val startAddRecord = {
        dismissInput()
        QsoLogEventTracker.log(QsoLogEvent.RecordAddStarted)
        editingRecord = Ft8QsoRecord(id = 0, callsign = "", grid = null)
    }

    // 删除即生效 + Snackbar 撤销：缓冲超时由 ViewModel 管理（DeletedRecordBuffer 10 秒）
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    val undoText = stringResource(R.string.qso_log_undo)
    LaunchedEffect(pendingDelete) {
        val pending = pendingDelete
        snackbarHostState.currentSnackbarData?.dismiss()
        if (pending == null) return@LaunchedEffect
        val message = buildDeletedSnackbarMessage(context, pending)
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = undoText,
            duration = SnackbarDuration.Long,
        )
        when (result) {
            SnackbarResult.ActionPerformed -> {
                if (viewModel.pendingDelete.value === pending) viewModel.undoDelete()
            }
            SnackbarResult.Dismissed -> {
                if (viewModel.pendingDelete.value === pending) viewModel.dismissPendingDelete()
            }
        }
    }

    // CreateDocument 往返期间记住导出参数（mimeType 在 launcher 构造时已固定）
    var pendingFormat by remember { mutableStateOf(QsoExportFormat.ADIF) }
    var pendingScope by remember { mutableStateOf(QsoExportScope.FILTERED) }
    val exportSavedText = stringResource(R.string.qso_export_saved)
    val exportFailedText = stringResource(R.string.qso_log_export_failed)
    val shareFailedText = stringResource(R.string.qso_log_export_share_failed)

    val writeSavedExport: (Uri) -> Unit = { uri ->
        val format = pendingFormat
        val exportScope = pendingScope
        scope.launch {
            val written = writeQsoExport(
                context = context,
                uri = uri,
                viewModel = viewModel,
                format = format,
                scope = exportScope,
            )
            if (!written) {
                Toast.makeText(context, exportFailedText, Toast.LENGTH_SHORT).show()
                return@launch
            }
            // 埋点：文件写入成功
            QsoLogEventTracker.log(
                QsoLogEvent.ExportSaved(
                    format.name,
                    exportScope.name.lowercase(),
                    viewModel.exportCount(exportScope),
                )
            )
            Toast.makeText(context, exportSavedText, Toast.LENGTH_SHORT).show()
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
            val shared = shareQsoExport(
                context = context,
                viewModel = viewModel,
                format = format,
                scope = exportScope,
                chooserTitle = shareText,
            )
            if (!shared) {
                Toast.makeText(context, shareFailedText, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())
    val gridState = rememberLazyGridState()
    // 兜底：列表开始滚动时收掉任何残留的焦点/键盘
    LaunchedEffect(gridState.isScrollInProgress) {
        if (gridState.isScrollInProgress) dismissInput()
    }

    // 埋点：进入页面记录 screen_enter，离开时记录 screen_duration（停留时长 + 操作计数）
    DisposableEffect(Unit) {
        QsoLogEventTracker.logScreenEnter()
        onDispose { QsoLogEventTracker.endSession() }
    }

    val countText = if (uiState.records.size == uiState.totalCount) {
        stringResource(R.string.qso_log_count, uiState.totalCount)
    } else {
        stringResource(R.string.qso_log_count_filtered, uiState.records.size, uiState.totalCount)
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
                        title = {
                            Column {
                                Text(stringResource(R.string.qso_log_title))
                                Text(
                                    text = countText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = onNavigateBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.back),
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = {
                                QsoLogEventTracker.log(QsoLogEvent.ExportOpened)
                                exportSelectedOnly = false
                                showExportDialog = true
                            }) {
                                Icon(
                                    Icons.Rounded.Download,
                                    contentDescription = stringResource(R.string.qso_log_export),
                                )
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
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            val isWide = maxWidth >= QsoBreakpoints.wide
            val listContentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = innerPadding.calculateBottomPadding() +
                    if (selectionActive) 16.dp else 96.dp,
            )

            if (isWide) {
                // 宽屏：左侧常驻筛选侧栏 + 右侧自适应多列记录列表
                Row(Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visible = !selectionActive,
                        enter = expandHorizontally(
                            animationSpec = Motions.standard<IntSize>().withMotionScale(motion),
                        ) + fadeIn(animationSpec = Motions.standard<Float>().withMotionScale(motion)),
                        exit = shrinkHorizontally(
                            animationSpec = Motions.standard<IntSize>().withMotionScale(motion),
                        ) + fadeOut(animationSpec = Motions.exit<Float>().withMotionScale(motion)),
                    ) {
                        Row(Modifier.fillMaxHeight()) {
                            Box(
                                modifier = Modifier
                                    .width(280.dp)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.surface),
                            ) {
                                QsoFilterSidebarMaterial(
                                    uiState = uiState,
                                    onCallsignChange = viewModel::setFilterCallsign,
                                    onMatchModeChange = viewModel::setCallsignMatchMode,
                                    onBandChange = viewModel::setFilterBand,
                                    onTimeRangeChange = viewModel::setTimeRange,
                                    onCustomRangeRequest = { showCustomRangeDialog = true },
                                    onClearFilters = viewModel::clearFilters,
                                    onSearchDone = dismissInput,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            VerticalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            )
                        }
                    }
                    QsoRecordGridMaterial(
                        uiState = uiState,
                        gridState = gridState,
                        contentPadding = listContentPadding,
                        selectionActive = selectionActive,
                        showMultiselectHint = !multiselectHintShown,
                        showFab = pendingDelete == null,
                        itemFadeIn = itemFadeIn,
                        itemFadeOut = itemFadeOut,
                        itemPlacement = itemPlacement,
                        gridCells = GridCells.Adaptive(minSize = 260.dp),
                        onRecordClick = { record ->
                            QsoLogEventTracker.log(
                                QsoLogEvent.RecordEditOpened(record.id, isAdd = false)
                            )
                            editingRecord = record
                        },
                        onRecordLongClick = { record -> enterSelection(record) },
                        onToggleSelection = viewModel::toggleSelection,
                        onAddClick = { startAddRecord() },
                        onClearFilters = viewModel::clearFilters,
                        onClearCallsign = { viewModel.setFilterCallsign("") },
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                // 窄屏：列表上方的可折叠筛选栏 + 单列记录列表
                Column(Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visible = !selectionActive,
                        enter = expandVertically(
                            animationSpec = Motions.standard<IntSize>().withMotionScale(motion),
                        ) + fadeIn(animationSpec = Motions.standard<Float>().withMotionScale(motion)),
                        exit = shrinkVertically(
                            animationSpec = Motions.standard<IntSize>().withMotionScale(motion),
                        ) + fadeOut(animationSpec = Motions.exit<Float>().withMotionScale(motion)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                        ) {
                            QsoFilterBarMaterial(
                                uiState = uiState,
                                expanded = filterExpanded,
                                onExpandedChange = { expanded ->
                                    if (!expanded) dismissInput()
                                    filterExpanded = expanded
                                },
                                onCallsignChange = viewModel::setFilterCallsign,
                                onMatchModeChange = viewModel::setCallsignMatchMode,
                                onBandChange = viewModel::setFilterBand,
                                onTimeRangeChange = viewModel::setTimeRange,
                                onCustomRangeRequest = { showCustomRangeDialog = true },
                                onClearFilters = viewModel::clearFilters,
                                onClearCallsign = { viewModel.setFilterCallsign("") },
                                onSearchDone = dismissInput,
                            )
                        }
                    }
                    QsoRecordGridMaterial(
                        uiState = uiState,
                        gridState = gridState,
                        contentPadding = listContentPadding,
                        selectionActive = selectionActive,
                        showMultiselectHint = !multiselectHintShown,
                        showFab = pendingDelete == null,
                        itemFadeIn = itemFadeIn,
                        itemFadeOut = itemFadeOut,
                        itemPlacement = itemPlacement,
                        gridCells = GridCells.Fixed(1),
                        onRecordClick = { record ->
                            QsoLogEventTracker.log(
                                QsoLogEvent.RecordEditOpened(record.id, isAdd = false)
                            )
                            editingRecord = record
                        },
                        onRecordLongClick = { record -> enterSelection(record) },
                        onToggleSelection = viewModel::toggleSelection,
                        onAddClick = { startAddRecord() },
                        onClearFilters = viewModel::clearFilters,
                        onClearCallsign = { viewModel.setFilterCallsign("") },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    // ── 添加 / 编辑弹窗 ──
    // 表单状态提到页面级：时间编辑与"放弃修改"确认作为同级弹窗叠加，避免嵌套窗口。
    editingRecord?.let { record ->
        val formState = remember(record.id) {
            QsoLogFormState(record) { field ->
                QsoLogEventTracker.log(
                    QsoLogEvent.RecordFieldChanged(
                        field,
                        QsoLogEventTracker.nextChangeCount(field),
                    )
                )
            }
        }
        QsoEditDialogMaterial(
            state = formState,
            onOpened = {
                QsoLogEventTracker.log(
                    QsoLogEvent.RecordEditOpened(record.id, isAdd = record.id == 0L)
                )
            },
            onRequestClose = {
                if (formState.isDirty) showDiscardConfirm = true else editingRecord = null
            },
            onRequestTimeEdit = { showTimeEditor = true },
            onSave = { updated ->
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

        // ── 修改通联时间 ──
        if (showTimeEditor) {
            QsoTimeEditDialogMaterial(
                initialMs = formState.qsoTime,
                onDismiss = { showTimeEditor = false },
                onConfirm = { newMs ->
                    formState.onQsoTimeChange(newMs)
                    showTimeEditor = false
                },
            )
        }

        // ── 放弃未保存修改确认 ──
        if (showDiscardConfirm) {
            QsoDiscardConfirmMaterial(
                onDismiss = { showDiscardConfirm = false },
                onConfirm = {
                    showDiscardConfirm = false
                    editingRecord = null
                },
            )
        }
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
            callsignMatchMode = uiState.callsignMatchMode,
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
 * 记录列表：窄屏单列 / 宽屏自适应多列；顶部可带一条多选提示；底部带悬浮「记一笔」按钮。
 */
@Composable
private fun QsoRecordGridMaterial(
    uiState: QsoLogUiState,
    gridState: LazyGridState,
    contentPadding: PaddingValues,
    selectionActive: Boolean,
    showMultiselectHint: Boolean,
    showFab: Boolean,
    itemFadeIn: FiniteAnimationSpec<Float>,
    itemFadeOut: FiniteAnimationSpec<Float>,
    itemPlacement: FiniteAnimationSpec<IntOffset>,
    gridCells: GridCells,
    onRecordClick: (Ft8QsoRecord) -> Unit,
    onRecordLongClick: (Ft8QsoRecord) -> Unit,
    onToggleSelection: (Long) -> Unit,
    onAddClick: () -> Unit,
    onClearFilters: () -> Unit,
    onClearCallsign: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = gridCells,
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                // 边到边下 IME inset 需在 Compose 层消费：这里只做底部避让。
                // 不用 imeNestedScroll：IME 隐藏时它会响应「显示方向」的滑动主动拉起键盘。
                .imePadding(),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (showMultiselectHint && !selectionActive && uiState.records.isNotEmpty()) {
                item(key = "multiselectHint", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(R.string.qso_log_multiselect_tip),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
            }

            if (uiState.records.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    QsoEmptyStateMaterial(
                        uiState = uiState,
                        onAddClick = onAddClick,
                        onClearFilters = onClearFilters,
                        onClearCallsign = onClearCallsign,
                    )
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
                            .fillMaxWidth(),
                    ) {
                        QsoRecordCardMaterial(
                            record = record,
                            isSelected = record.id in uiState.selectedIds,
                            selectionMode = selectionActive,
                            onClick = {
                                if (selectionActive) {
                                    onToggleSelection(record.id)
                                } else {
                                    onRecordClick(record)
                                }
                            },
                            onLongClick = {
                                if (selectionActive) {
                                    onToggleSelection(record.id)
                                } else {
                                    onRecordLongClick(record)
                                }
                            },
                        )
                    }
                }
            }
        }

        if (!selectionActive && showFab) {
            ExtendedFloatingActionButton(
                onClick = onAddClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    // 键盘弹出时上移，避免悬浮按钮被输入法挡住
                    .imePadding()
                    .padding(end = 20.dp, bottom = 24.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.qso_log_fab_add))
            }
        }
    }
}

/**
 * 空态：区分「一条记录都没有」「仅呼号搜不到」「筛选组合无结果」三种，各自给出明确的下一步动作。
 */
@Composable
private fun QsoEmptyStateMaterial(
    uiState: QsoLogUiState,
    onAddClick: () -> Unit,
    onClearFilters: () -> Unit,
    onClearCallsign: () -> Unit,
) {
    val title: String
    val subtitle: String
    val actionText: String
    val action: () -> Unit

    when (qsoEmptyStateKind(uiState)) {
        QsoEmptyKind.NoRecords -> {
            title = stringResource(R.string.qso_log_empty_title)
            subtitle = stringResource(R.string.qso_log_empty_subtitle)
            actionText = stringResource(R.string.qso_log_empty_action)
            action = onAddClick
        }

        QsoEmptyKind.CallsignOnlyNoMatch -> {
            val callsign = uiState.filterCallsign.trim().uppercase()
            title = stringResource(R.string.qso_log_search_empty_title)
            subtitle = if (uiState.callsignMatchMode == QsoCallsignMatchMode.EXACT) {
                stringResource(R.string.qso_log_search_empty_subtitle_exact, callsign)
            } else {
                stringResource(R.string.qso_log_search_empty_subtitle_prefix, callsign)
            }
            actionText = stringResource(R.string.qso_log_search_empty_action)
            action = onClearCallsign
        }

        QsoEmptyKind.NoMatch -> {
            title = stringResource(R.string.qso_log_no_match_title)
            subtitle = stringResource(R.string.qso_log_no_match_subtitle)
            actionText = stringResource(R.string.qso_log_no_match_action)
            action = onClearFilters
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = action) {
                Text(actionText)
            }
        }
    }
}

/**
 * 窄屏筛选栏：呼号搜索框常驻（位于滚动列表之外，滑动不会唤起键盘），
 * 其余条件收在可展开区域；折叠时用 chip 摊开已生效的条件。
 */
@Composable
private fun QsoFilterBarMaterial(
    uiState: QsoLogUiState,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onCallsignChange: (String) -> Unit,
    onMatchModeChange: (QsoCallsignMatchMode) -> Unit,
    onBandChange: (Ft8Band?) -> Unit,
    onTimeRangeChange: (QsoTimeRange) -> Unit,
    onCustomRangeRequest: () -> Unit,
    onClearFilters: () -> Unit,
    onClearCallsign: () -> Unit,
    onSearchDone: () -> Unit,
) {
    val chips = buildQsoFilterChips(
        uiState = uiState,
        onClearCallsign = onClearCallsign,
        onClearBand = { onBandChange(null) },
        onClearTime = { onTimeRangeChange(QsoTimeRange.ALL) },
    )
    val activeCount = qsoActiveFilterCount(uiState)
    val toggleLabel = if (expanded) {
        stringResource(R.string.qso_log_filter_collapse)
    } else {
        stringResource(R.string.qso_log_filter_expand)
    }
    val toggleDescription = if (activeCount > 0) {
        "$toggleLabel，${stringResource(R.string.qso_log_filter_active_count, activeCount)}"
    } else {
        toggleLabel
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                QsoCallsignSearchFieldMaterial(
                    value = uiState.filterCallsign,
                    onValueChange = onCallsignChange,
                    onSearchDone = onSearchDone,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Box {
                    IconButton(onClick = { onExpandedChange(!expanded) }) {
                        Icon(
                            Icons.Rounded.FilterList,
                            contentDescription = toggleDescription,
                            tint = if (expanded || activeCount > 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    if (activeCount > 0) {
                        QsoCountBadgeMaterial(
                            count = activeCount,
                            modifier = Modifier.align(Alignment.TopEnd),
                        )
                    }
                }
            }

            if (!expanded && chips.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                QsoFilterChipRowMaterial(chips = chips)
            }

            AnimatedVisibility(visible = expanded) {
                Column {
                    Spacer(Modifier.height(10.dp))
                    QsoFilterControlsMaterial(
                        uiState = uiState,
                        onMatchModeChange = onMatchModeChange,
                        onBandChange = onBandChange,
                        onTimeRangeChange = onTimeRangeChange,
                        onCustomRangeRequest = onCustomRangeRequest,
                        onClearFilters = onClearFilters,
                    )
                }
            }
        }
    }
}

/** 宽屏筛选侧栏：条件常驻展开，便于反复调参。 */
@Composable
private fun QsoFilterSidebarMaterial(
    uiState: QsoLogUiState,
    onCallsignChange: (String) -> Unit,
    onMatchModeChange: (QsoCallsignMatchMode) -> Unit,
    onBandChange: (Ft8Band?) -> Unit,
    onTimeRangeChange: (QsoTimeRange) -> Unit,
    onCustomRangeRequest: () -> Unit,
    onClearFilters: () -> Unit,
    onSearchDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Text(
            text = stringResource(R.string.qso_log_filter_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(10.dp))
        QsoCallsignSearchFieldMaterial(
            value = uiState.filterCallsign,
            onValueChange = onCallsignChange,
            onSearchDone = onSearchDone,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        QsoFilterControlsMaterial(
            uiState = uiState,
            onMatchModeChange = onMatchModeChange,
            onBandChange = onBandChange,
            onTimeRangeChange = onTimeRangeChange,
            onCustomRangeRequest = onCustomRangeRequest,
            onClearFilters = onClearFilters,
        )
    }
}

/** 呼号搜索框（筛选与搜索共用，含内联清除按钮与键盘搜索动作） */
@Composable
private fun QsoCallsignSearchFieldMaterial(
    value: String,
    onValueChange: (String) -> Unit,
    onSearchDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clearLabel = stringResource(R.string.qso_log_search_clear)
    OutlinedTextField(
        value = value,
        onValueChange = { newValue -> onValueChange(sanitizeCallsignInput(newValue)) },
        label = { Text(stringResource(R.string.qso_log_filter_callsign)) },
        placeholder = { Text(stringResource(R.string.qso_log_filter_callsign_hint)) },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = clearLabel,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            null
        },
        modifier = modifier,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Search,
        ),
        keyboardActions = KeyboardActions(onSearch = { onSearchDone() }),
    )
}

/**
 * 筛选条件控件（匹配方式 / 频段 / 时间范围）。
 * 匹配方式从独立下拉改为并排二选一，减少一次展开-选择往返。
 */
@Composable
private fun QsoFilterControlsMaterial(
    uiState: QsoLogUiState,
    onMatchModeChange: (QsoCallsignMatchMode) -> Unit,
    onBandChange: (Ft8Band?) -> Unit,
    onTimeRangeChange: (QsoTimeRange) -> Unit,
    onCustomRangeRequest: () -> Unit,
    onClearFilters: () -> Unit,
) {
    Column {
        Text(
            text = stringResource(R.string.qso_log_filter_match_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = uiState.callsignMatchMode == QsoCallsignMatchMode.PREFIX,
                onClick = { onMatchModeChange(QsoCallsignMatchMode.PREFIX) },
                label = { Text(stringResource(R.string.qso_log_match_mode_prefix_short)) },
                modifier = Modifier.weight(1f),
            )
            FilterChip(
                selected = uiState.callsignMatchMode == QsoCallsignMatchMode.EXACT,
                onClick = { onMatchModeChange(QsoCallsignMatchMode.EXACT) },
                label = { Text(stringResource(R.string.qso_log_match_mode_exact_short)) },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        QsoDropdownFieldMaterial(
            label = stringResource(R.string.qso_log_filter_band_label),
            items = listOf(stringResource(R.string.qso_log_filter_all_band)) +
                Ft8Band.entries.map { it.displayName },
            selectedIndex = uiState.filterBand?.let { Ft8Band.entries.indexOf(it) + 1 } ?: 0,
            onMenuOpened = { QsoLogEventTracker.log(QsoLogEvent.FilterOpened) },
            onItemSelected = { index ->
                onBandChange(if (index == 0) null else Ft8Band.entries[index - 1])
            },
        )
        QsoDropdownFieldMaterial(
            label = stringResource(R.string.qso_log_filter_time_label),
            items = listOf(
                stringResource(R.string.qso_log_time_all),
                stringResource(R.string.qso_log_time_today),
                stringResource(R.string.qso_log_time_7d),
                stringResource(R.string.qso_log_time_30d),
                stringResource(R.string.qso_log_time_custom),
            ),
            selectedIndex = uiState.timeRange.ordinal,
            summary = if (uiState.timeRange == QsoTimeRange.CUSTOM) {
                uiState.customRange?.let { (start, end) ->
                    stringResource(
                        R.string.qso_log_time_custom_summary,
                        QsoTimeText.formatDate(start),
                        QsoTimeText.formatDate(end),
                    )
                } ?: stringResource(R.string.qso_log_time_custom)
            } else {
                null
            },
            onMenuOpened = { QsoLogEventTracker.log(QsoLogEvent.FilterOpened) },
            onItemSelected = { index ->
                if (index == QsoTimeRange.CUSTOM.ordinal) {
                    onCustomRangeRequest()
                } else {
                    onTimeRangeChange(QsoTimeRange.entries[index])
                }
            },
        )
        if (qsoActiveFilterCount(uiState) > 0) {
            TextButton(
                onClick = onClearFilters,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.qso_log_filter_clear_all))
            }
        }
    }
}

/** 已生效筛选条件的 chip 行（每个 chip 可单独清除） */
@Composable
private fun QsoFilterChipRowMaterial(chips: List<QsoFilterChip>) {
    val clearLabel = stringResource(R.string.qso_log_filter_clear_chip)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        chips.forEach { chip ->
            QsoFilterChipMaterial(chip = chip, clearLabel = clearLabel)
        }
    }
}

@Composable
private fun QsoFilterChipMaterial(chip: QsoFilterChip, clearLabel: String) {
    Row(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(RoundedCornerShape(Radii.Badge))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
            .clickable(onClickLabel = clearLabel, onClick = chip.onClear)
            .padding(start = 10.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = chip.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(3.dp))
        Icon(
            Icons.Rounded.Close,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp),
        )
    }
}

/** 筛选按钮右上角的生效条件数量角标 */
@Composable
private fun QsoCountBadgeMaterial(count: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary,
            maxLines = 1,
        )
    }
}

/**
 * 记录卡片：第一行呼号 + 完成状态；第二行频段 / 频率 / 模式 + 时间；
 * 第三行网格与报告标签；第四行备注。宽屏多列下也不会因呼号过长与时间相互挤压。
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
        colors = CardDefaults.cardColors(containerColor = cardColor),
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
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
                    maxLines = 1,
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
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = record.band.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "· ${AdifExporter.formatMhz(record.freqHz)} MHz · ${record.mode}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = QsoTimeText.formatDateTime(record.qsoTime),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            val hasTags = record.grid != null ||
                record.reportSent != QSO_REPORT_SENTINEL ||
                record.reportReceived != QSO_REPORT_SENTINEL
            if (hasTags) {
                Spacer(Modifier.height(8.dp))
                QsoRecordTagsMaterial(record = record)
            }
            record.comment?.takeIf { it.isNotBlank() }?.let { comment ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = comment,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 卡片上的网格 / 报告标签行 */
@Composable
private fun QsoRecordTagsMaterial(record: Ft8QsoRecord) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        record.grid?.takeIf { it.isNotBlank() }?.let { grid ->
            QsoTagMaterial(text = grid)
        }
        if (record.reportSent != QSO_REPORT_SENTINEL) {
            QsoTagMaterial(
                text = stringResource(R.string.qso_log_rst_sent) + " " + record.reportSent,
            )
        }
        if (record.reportReceived != QSO_REPORT_SENTINEL) {
            QsoTagMaterial(
                text = stringResource(R.string.qso_log_rst_rcvd) + " " + record.reportReceived,
            )
        }
    }
}

@Composable
private fun QsoTagMaterial(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier
            .background(
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.08f),
                shape = RoundedCornerShape(Radii.Badge),
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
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
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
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
 * 下拉选择行（Material 版）：用于筛选区的频段 / 时间范围。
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
