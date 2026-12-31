package com.example.hamkit.ui.screen.ft8

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.hamkit.R
import com.example.hamkit.data.ft8.Ft8Band
import com.example.hamkit.data.ft8.Ft8QsoRecord
import com.example.hamkit.data.qso.AdifExporter
import com.example.hamkit.data.qso.QsoExportFormat
import com.example.hamkit.data.qso.QsoExporter
import com.example.hamkit.ui.LocalUiMode
import com.example.hamkit.ui.UiMode
import com.example.hamkit.ui.applicationScopedViewModel
import com.example.hamkit.ui.util.QsoLogEvent
import com.example.hamkit.ui.util.QsoLogEventTracker
import com.example.hamkit.ui.viewmodel.DeletedRecordBuffer
import com.example.hamkit.ui.viewmodel.QsoCallsignMatchMode
import com.example.hamkit.ui.viewmodel.QsoExportScope
import com.example.hamkit.ui.viewmodel.QsoLogUiState
import com.example.hamkit.ui.viewmodel.QsoLogViewModel
import com.example.hamkit.ui.viewmodel.QsoTimeRange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.SnackbarResult
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.window.WindowDialog
import java.io.File
import com.example.hamkit.ui.theme.LocalMotionScale
import com.example.hamkit.ui.theme.Motions
import com.example.hamkit.ui.theme.Radii
import com.example.hamkit.ui.theme.SafeColors
import com.example.hamkit.ui.theme.withMotionScale

/**
 * QSO 通联日志分发入口：按当前 UI 风格选择 Miuix / Material 实现。
 *
 * 两者共用同一个 application 级 [QsoLogViewModel] 实例，切换风格不会丢状态。
 */
@Composable
fun QsoLogScreen(
    onNavigateBack: () -> Unit = {},
) {
    // 进入页面统一清掉上一页遗留的焦点/输入法（如 FT8 消息编辑框），
    // 覆盖 Miuix / Material 两种实现
    QsoLogImeGuard()
    when (LocalUiMode.current) {
        UiMode.Miuix -> QsoLogScreenMiuix(onNavigateBack = onNavigateBack)
        UiMode.Material -> QsoLogScreenMaterial(onNavigateBack = onNavigateBack)
    }
}

/**
 * QSO 通联日志（MIUI 风格）。
 *
 * 页面结构（自上而下）：
 * 1. 顶栏：标题 + 记录数副标题 + 筛选 / 导出图标按钮；
 * 2. 筛选区：窄屏为列表上方的可折叠筛选栏，宽屏为左侧常驻侧栏；
 * 3. 记录列表：窄屏单列、宽屏双列；多选时底部出现批量操作栏；
 * 4. 右下角悬浮「记一笔」按钮（新增记录的主动入口）。
 *
 * 交互要点：
 * - 呼号输入框始终位于**滚动列表之外**，滑动列表不会唤起输入法；
 * - 折叠态用 chip 显式摊开"当前生效的筛选条件"，每个 chip 可单独清除；
 * - 空态区分「一条记录都没有」「筛选后为空」「呼号搜不到」三种并给出对应操作。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QsoLogScreenMiuix(
    onNavigateBack: () -> Unit = {},
) {
    val viewModel = applicationScopedViewModel<QsoLogViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val motion = LocalMotionScale.current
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
    // 多选提示只展示到用户第一次用多选为止，避免长期占用视觉层级
    var multiselectHintShown by remember { mutableStateOf(false) }

    val selectionActive = uiState.selectedIds.isNotEmpty()
    val selectedCount = uiState.selectedIds.size
    val allVisibleSelected = uiState.records.isNotEmpty() &&
        uiState.records.all { it.id in uiState.selectedIds }
    val itemFadeIn = Motions.standard<Float>().withMotionScale(motion)
    val itemFadeOut = Motions.exit<Float>().withMotionScale(motion)
    val itemPlacement = Motions.standard<IntOffset>().withMotionScale(motion)

    // 多选模式下返回键先退出多选；筛选面板展开时返回键先收起面板
    BackHandler(enabled = selectionActive) {
        viewModel.clearSelection()
    }
    BackHandler(enabled = filterExpanded && !selectionActive) {
        filterExpanded = false
    }

    LaunchedEffect(selectionActive) {
        if (selectionActive) multiselectHintShown = true
    }

    fun enterSelection(record: Ft8QsoRecord) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        viewModel.startSelection(record.id)
    }

    /** 打开新增记录弹窗（埋点 + 空记录） */
    val startAddRecord = {
        QsoLogEventTracker.log(QsoLogEvent.RecordAddStarted)
        editingRecord = Ft8QsoRecord(id = 0, callsign = "", grid = null)
    }

    // 删除即生效 + Snackbar 撤销：缓冲超时由 ViewModel 管理（DeletedRecordBuffer 10 秒）
    val snackbarHostState = remember { SnackbarHostState() }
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
                    withDismissAction = false,
                    duration = SnackbarDuration.Custom(DeletedRecordBuffer.DEFAULT_TIMEOUT_MILLIS),
                )
                if (result == SnackbarResult.ActionPerformed) {
                    viewModel.undoDelete()
                } else if (result == SnackbarResult.Dismissed) {
                    viewModel.dismissPendingDelete()
                }
            }
        }
    }

    // CreateDocument 往返期间记住导出参数（mimeType 在 launcher 构造时已固定）
    var pendingFormat by remember { mutableStateOf(QsoExportFormat.ADIF) }
    var pendingScope by remember { mutableStateOf(QsoExportScope.FILTERED) }
    val exportSavedText = stringResource(R.string.qso_export_saved)
    val exportFailedText = stringResource(R.string.qso_log_export_failed)

    val writeSavedExport: (Uri) -> Unit = { uri ->
        val format = pendingFormat
        val exportScope = pendingScope
        scope.launch(Dispatchers.IO) {
            val content = viewModel.buildExport(format, exportScope)
            val written = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    output.write(content.toByteArray(Charsets.UTF_8))
                }
            }.getOrNull() != null
            if (!written) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, exportFailedText, Toast.LENGTH_SHORT).show()
                }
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

    val scrollBehavior = MiuixScrollBehavior()
    val gridState = rememberLazyGridState()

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
                label = "qsoTopBarMode",
            ) { selecting ->
                if (selecting) {
                    TopAppBar(
                        title = stringResource(R.string.qso_log_selected_count, selectedCount),
                        navigationIcon = {
                            IconButton(onClick = { viewModel.clearSelection() }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.qso_log_exit_selection),
                                    tint = colorScheme.onBackground,
                                )
                            }
                        },
                        actions = {
                            Text(
                                stringResource(
                                    if (allVisibleSelected) {
                                        R.string.qso_log_deselect_all
                                    } else {
                                        R.string.qso_log_select_all
                                    },
                                ),
                                style = MiuixTheme.textStyles.body1,
                                color = colorScheme.primary,
                                modifier = Modifier
                                    .clickable {
                                        if (allVisibleSelected) {
                                            viewModel.clearSelection()
                                        } else {
                                            viewModel.selectAll(uiState.records.map { it.id }.toSet())
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        },
                        scrollBehavior = scrollBehavior,
                    )
                } else {
                    TopAppBar(
                        title = stringResource(R.string.qso_log_title),
                        subtitle = countText,
                        navigationIcon = {
                            IconButton(onClick = onNavigateBack) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = null,
                                    tint = colorScheme.onBackground,
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = {
                                filterExpanded = !filterExpanded
                            }) {
                                Icon(
                                    Icons.Rounded.FilterList,
                                    contentDescription = stringResource(
                                        R.string.qso_log_filter_title
                                    ),
                                    tint = if (filterExpanded) {
                                        colorScheme.primary
                                    } else {
                                        colorScheme.onBackground
                                    },
                                )
                            }
                            IconButton(onClick = {
                                QsoLogEventTracker.log(QsoLogEvent.ExportOpened)
                                exportSelectedOnly = false
                                showExportDialog = true
                            }) {
                                Icon(
                                    Icons.Rounded.Download,
                                    contentDescription = stringResource(R.string.qso_log_export),
                                    tint = colorScheme.onBackground,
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
                QsoSelectionBarMiuix(
                    onExport = {
                        QsoLogEventTracker.log(QsoLogEvent.ExportOpened)
                        exportSelectedOnly = true
                        showExportDialog = true
                    },
                    onDelete = viewModel::deleteSelected,
                )
            }
        },
        popupHost = { },
        snackbarHost = {
            top.yukonga.miuix.kmp.basic.SnackbarHost(state = snackbarHostState)
        },
        contentWindowInsets =
            WindowInsets.systemBars.add(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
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
                // 底部留出悬浮按钮与多选栏的空间，避免最后一条记录被遮住
                bottom = innerPadding.calculateBottomPadding() + 96.dp,
            )

            if (isWide) {
                // 宽屏：左侧常驻筛选侧栏 + 右侧双列记录列表
                Row(Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .width(300.dp)
                            .fillMaxSize()
                            .background(colorScheme.background),
                    ) {
                        QsoFilterSidebarMiuix(
                            uiState = uiState,
                            onCallsignChange = viewModel::setFilterCallsign,
                            onMatchModeChange = viewModel::setCallsignMatchMode,
                            onBandChange = viewModel::setFilterBand,
                            onTimeRangeChange = viewModel::setTimeRange,
                            onCustomRangeRequest = { showCustomRangeDialog = true },
                            onClearFilters = viewModel::clearFilters,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    // 侧栏与列表之间的分隔线，明确两栏边界
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxSize()
                            .background(colorScheme.onSurface.copy(alpha = 0.08f)),
                    )
                    QsoRecordGridMiuix(
                        uiState = uiState,
                        gridState = gridState,
                        contentPadding = listContentPadding,
                        selectionActive = selectionActive,
                        showMultiselectHint = !multiselectHintShown,
                        itemFadeIn = itemFadeIn,
                        itemFadeOut = itemFadeOut,
                        itemPlacement = itemPlacement,
                        columns = 2,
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
                    QsoFilterBarMiuix(
                        uiState = uiState,
                        expanded = filterExpanded,
                        onExpandedChange = { filterExpanded = it },
                        onCallsignChange = viewModel::setFilterCallsign,
                        onMatchModeChange = viewModel::setCallsignMatchMode,
                        onBandChange = viewModel::setFilterBand,
                        onTimeRangeChange = viewModel::setTimeRange,
                        onCustomRangeRequest = { showCustomRangeDialog = true },
                        onClearFilters = viewModel::clearFilters,
                        onClearCallsign = { viewModel.setFilterCallsign("") },
                    )
                    QsoRecordGridMiuix(
                        uiState = uiState,
                        gridState = gridState,
                        contentPadding = listContentPadding,
                        selectionActive = selectionActive,
                        showMultiselectHint = !multiselectHintShown,
                        itemFadeIn = itemFadeIn,
                        itemFadeOut = itemFadeOut,
                        itemPlacement = itemPlacement,
                        columns = 1,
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
    // 表单状态提到页面级：时间编辑与"放弃修改"确认作为同级弹窗叠加，
    // 避免在弹窗内部再开弹窗（嵌套窗口在部分 ROM 上会出现层级异常）。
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
        QsoEditDialogMiuix(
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

        // ── 修改通联时间 ──
        if (showTimeEditor) {
            QsoTimeEditDialogMiuix(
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
            QsoDiscardConfirmMiuix(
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
        QsoCustomRangeDialogMiuix(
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
        QsoExportDialogMiuix(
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
 * 记录列表：窄屏单列 / 宽屏双列；顶部可带一条多选提示；底部带悬浮「记一笔」按钮。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QsoRecordGridMiuix(
    uiState: QsoLogUiState,
    gridState: LazyGridState,
    contentPadding: PaddingValues,
    selectionActive: Boolean,
    showMultiselectHint: Boolean,
    itemFadeIn: FiniteAnimationSpec<Float>,
    itemFadeOut: FiniteAnimationSpec<Float>,
    itemPlacement: FiniteAnimationSpec<IntOffset>,
    columns: Int,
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
            columns = GridCells.Fixed(columns),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                // 边到边下 IME inset 需在 Compose 层消费：这里只做底部避让。
                // 不用 imeNestedScroll：IME 隐藏时它会响应「显示方向」的滑动主动拉起键盘，
                // 导致纯滑动列表就弹出输入法（与列表里有没有输入框无关）。
                .imePadding()
                .overScrollVertical()
                .scrollEndHaptic(),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            overscrollEffect = null,
        ) {
            if (showMultiselectHint && !selectionActive && uiState.records.isNotEmpty()) {
                item(key = "multiselectHint", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(R.string.qso_log_multiselect_tip),
                        style = MiuixTheme.textStyles.footnote2,
                        color = colorScheme.onSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
            }

            if (uiState.records.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    QsoEmptyStateMiuix(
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
                        QsoRecordCardMiuix(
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

        if (!selectionActive) {
            QsoFabMiuix(
                onClick = onAddClick,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    // 键盘弹出时上移，避免悬浮按钮被输入法挡住
                    .imePadding()
                    .padding(end = 20.dp, bottom = 24.dp),
            )
        }
    }
}

/**
 * 空态：区分「一条记录都没有」「筛选后为空」「呼号搜不到」三种，
 * 各自给出明确的下一步动作，避免用户面对一句干巴巴的"暂无记录"。
 */
@Composable
private fun QsoEmptyStateMiuix(
    uiState: QsoLogUiState,
    onAddClick: () -> Unit,
    onClearFilters: () -> Unit,
    onClearCallsign: () -> Unit,
) {
    val hasAnyRecord = uiState.totalCount > 0
    val searching = uiState.filterCallsign.isNotBlank()

    val title: String
    val subtitle: String
    val actionText: String
    val action: () -> Unit

    when {
        !hasAnyRecord -> {
            title = stringResource(R.string.qso_log_empty_title)
            subtitle = stringResource(R.string.qso_log_empty_subtitle)
            actionText = stringResource(R.string.qso_log_empty_action)
            action = onAddClick
        }

        searching -> {
            title = stringResource(R.string.qso_log_search_empty_title)
            subtitle = stringResource(
                R.string.qso_log_search_empty_subtitle,
                uiState.filterCallsign.trim().uppercase(),
            )
            actionText = stringResource(R.string.qso_log_search_empty_action)
            action = onClearCallsign
        }

        else -> {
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
                style = MiuixTheme.textStyles.title3,
                color = colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MiuixTheme.textStyles.footnote2,
                color = colorScheme.onSurfaceSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = action,
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(actionText, style = MiuixTheme.textStyles.body1)
            }
        }
    }
}

/**
 * 窄屏筛选栏：呼号搜索框常驻（位于滚动列表之外，滑动不会唤起键盘），
 * 其余条件收在可展开区域；折叠时用 chip 摊开已生效的条件。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QsoFilterBarMiuix(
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
) {
    val chips = buildQsoFilterChips(
        uiState = uiState,
        onClearCallsign = onClearCallsign,
        onClearBand = { onBandChange(null) },
        onClearTime = { onTimeRangeChange(QsoTimeRange.ALL) },
    )
    val activeCount = qsoActiveFilterCount(uiState)

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                QsoCallsignSearchFieldMiuix(
                    value = uiState.filterCallsign,
                    onValueChange = onCallsignChange,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Box {
                    IconButton(onClick = { onExpandedChange(!expanded) }) {
                        Icon(
                            Icons.Rounded.FilterList,
                            contentDescription = stringResource(
                                if (expanded) {
                                    R.string.qso_log_filter_collapse
                                } else {
                                    R.string.qso_log_filter_expand
                                }
                            ),
                            tint = if (expanded || activeCount > 0) {
                                colorScheme.primary
                            } else {
                                colorScheme.onSurfaceSecondary
                            },
                        )
                    }
                    if (activeCount > 0) {
                        QsoCountBadgeMiuix(
                            count = activeCount,
                            modifier = Modifier.align(Alignment.TopEnd),
                        )
                    }
                }
            }

            if (!expanded && chips.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                QsoFilterChipRowMiuix(chips = chips)
            }

            AnimatedVisibility(visible = expanded) {
                Column {
                    Spacer(Modifier.height(10.dp))
                    QsoFilterControlsMiuix(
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

/**
 * 宽屏筛选侧栏：条件常驻展开，便于反复调参。
 */
@Composable
private fun QsoFilterSidebarMiuix(
    uiState: QsoLogUiState,
    onCallsignChange: (String) -> Unit,
    onMatchModeChange: (QsoCallsignMatchMode) -> Unit,
    onBandChange: (Ft8Band?) -> Unit,
    onTimeRangeChange: (QsoTimeRange) -> Unit,
    onCustomRangeRequest: () -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chips = buildQsoFilterChips(
        uiState = uiState,
        onClearCallsign = { onCallsignChange("") },
        onClearBand = { onBandChange(null) },
        onClearTime = { onTimeRangeChange(QsoTimeRange.ALL) },
    )

    Column(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.qso_log_filter_title),
                style = MiuixTheme.textStyles.title3,
                color = colorScheme.onSurface,
            )
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        QsoCallsignSearchFieldMiuix(
            value = uiState.filterCallsign,
            onValueChange = onCallsignChange,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        QsoFilterControlsMiuix(
            uiState = uiState,
            onMatchModeChange = onMatchModeChange,
            onBandChange = onBandChange,
            onTimeRangeChange = onTimeRangeChange,
            onCustomRangeRequest = onCustomRangeRequest,
            onClearFilters = onClearFilters,
        )
        if (chips.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            QsoFilterChipRowMiuix(chips = chips)
        }
    }
}

/** 呼号搜索框（筛选与搜索共用） */
@Composable
private fun QsoCallsignSearchFieldMiuix(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    TextField(
        value = value,
        onValueChange = { newValue ->
            onValueChange(newValue.uppercase().filter { it.isLetterOrDigit() }.take(12))
        },
        label = stringResource(R.string.qso_log_filter_callsign_hint),
        useLabelAsPlaceholder = true,
        singleLine = true,
        modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
    )
}

/**
 * 筛选条件控件（匹配方式 / 频段 / 时间范围）。
 * 匹配方式从独立下拉改为并排二选一，减少一次展开-选择往返。
 */
@Composable
private fun QsoFilterControlsMiuix(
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
            style = MiuixTheme.textStyles.footnote1,
            color = colorScheme.onSurfaceSecondary,
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QsoSegmentButtonMiuix(
                label = stringResource(R.string.qso_log_match_mode_prefix_short),
                selected = uiState.callsignMatchMode == QsoCallsignMatchMode.PREFIX,
                modifier = Modifier.weight(1f),
                onClick = { onMatchModeChange(QsoCallsignMatchMode.PREFIX) },
            )
            QsoSegmentButtonMiuix(
                label = stringResource(R.string.qso_log_match_mode_exact_short),
                selected = uiState.callsignMatchMode == QsoCallsignMatchMode.EXACT,
                modifier = Modifier.weight(1f),
                onClick = { onMatchModeChange(QsoCallsignMatchMode.EXACT) },
            )
        }
        Spacer(Modifier.height(8.dp))
        OverlayDropdownPreference(
            title = stringResource(R.string.qso_log_filter_band_label),
            items = listOf(stringResource(R.string.qso_log_filter_all_band)) +
                Ft8Band.entries.map { it.displayName },
            selectedIndex = uiState.filterBand?.let { Ft8Band.entries.indexOf(it) + 1 } ?: 0,
            onExpandedChange = { expanded ->
                if (expanded) QsoLogEventTracker.log(QsoLogEvent.FilterOpened)
            },
            onSelectedIndexChange = { index ->
                onBandChange(if (index == 0) null else Ft8Band.entries[index - 1])
            },
        )
        OverlayDropdownPreference(
            title = stringResource(R.string.qso_log_filter_time_label),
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
            onExpandedChange = { expanded ->
                if (expanded) QsoLogEventTracker.log(QsoLogEvent.FilterOpened)
            },
            onSelectedIndexChange = { index ->
                if (index == QsoTimeRange.CUSTOM.ordinal) {
                    onCustomRangeRequest()
                } else {
                    onTimeRangeChange(QsoTimeRange.entries[index])
                }
            },
        )
        if (qsoActiveFilterCount(uiState) > 0) {
            TextButton(
                text = stringResource(R.string.qso_log_filter_clear_all),
                onClick = onClearFilters,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** 已生效筛选条件的 chip 行（每个 chip 可单独清除） */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QsoFilterChipRowMiuix(chips: List<QsoFilterChip>) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        chips.forEach { chip ->
            QsoFilterChipMiuix(chip = chip)
        }
    }
}

@Composable
private fun QsoFilterChipMiuix(chip: QsoFilterChip) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(Radii.Badge))
            .background(colorScheme.primary.copy(alpha = 0.10f))
            .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = chip.label,
            style = MiuixTheme.textStyles.footnote2,
            color = colorScheme.primary,
        )
        Spacer(Modifier.width(2.dp))
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .clickable(onClick = chip.onClear),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(12.dp),
            )
        }
    }
}

/** 二选一分段按钮（匹配方式） */
@Composable
private fun QsoSegmentButtonMiuix(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        colors = if (selected) {
            ButtonDefaults.buttonColorsPrimary()
        } else {
            ButtonDefaults.buttonColors(
                color = Color.Transparent,
                contentColor = colorScheme.onSurfaceSecondary,
            )
        },
    ) {
        Text(label, style = MiuixTheme.textStyles.footnote2)
    }
}

/** 筛选按钮右上角的生效条件数量角标 */
@Composable
private fun QsoCountBadgeMiuix(count: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = count.toString(),
            style = MiuixTheme.textStyles.footnote2,
            color = colorScheme.onPrimary,
        )
    }
}

/**
 * 记录卡片：呼号 + 完成状态 + 时间 → 频段/频率 → 网格与报告标签 → 备注。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QsoRecordCardMiuix(
    record: Ft8QsoRecord,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val motion = LocalMotionScale.current
    val baseColors = CardDefaults.defaultColors()
    val cardColor by animateColorAsState(
        targetValue = if (isSelected) colorScheme.primary.copy(alpha = 0.10f) else baseColors.color,
        animationSpec = Motions.micro<Color>().withMotionScale(motion),
        label = "qsoCardSelected",
    )
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                if (selectionMode) this.selected = isSelected
            }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = CardDefaults.defaultColors(color = cardColor),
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
                        QsoSelectionIndicatorMiuix(selected = isSelected)
                        Spacer(Modifier.width(8.dp))
                    }
                }
                Text(
                    record.callsign,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (record.isComplete) {
                        stringResource(R.string.qso_log_complete)
                    } else {
                        stringResource(R.string.qso_log_incomplete)
                    },
                    style = MiuixTheme.textStyles.footnote2,
                    color = if (record.isComplete) colorScheme.primary else colorScheme.onSurfaceSecondary,
                    modifier = Modifier
                        .background(
                            color = if (record.isComplete) {
                                colorScheme.primary.copy(alpha = 0.12f)
                            } else {
                                colorScheme.onSurfaceSecondary.copy(alpha = 0.10f)
                            },
                            shape = RoundedCornerShape(Radii.Badge),
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    QsoTimeText.formatDateTime(record.qsoTime),
                    style = MiuixTheme.textStyles.footnote2,
                    color = colorScheme.onSurfaceSecondary,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    record.band.displayName,
                    style = MiuixTheme.textStyles.footnote2,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.primary,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "${AdifExporter.formatMhz(record.freqHz)} MHz",
                    style = MiuixTheme.textStyles.footnote2,
                    color = colorScheme.onSurfaceSecondary,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    record.mode,
                    style = MiuixTheme.textStyles.footnote2,
                    color = colorScheme.onSurfaceSecondary,
                )
            }
            val hasTags = record.grid != null ||
                record.reportSent != QSO_REPORT_SENTINEL ||
                record.reportReceived != QSO_REPORT_SENTINEL
            if (hasTags) {
                Spacer(Modifier.height(8.dp))
                QsoRecordTagsMiuix(record = record)
            }
            record.comment?.takeIf { it.isNotBlank() }?.let { comment ->
                Spacer(Modifier.height(6.dp))
                Text(
                    comment,
                    style = MiuixTheme.textStyles.footnote2,
                    color = colorScheme.onSurfaceSecondary,
                    maxLines = 2,
                )
            }
        }
    }
}

/** 卡片上的网格 / 报告标签行 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QsoRecordTagsMiuix(record: Ft8QsoRecord) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        record.grid?.takeIf { it.isNotBlank() }?.let { grid ->
            QsoTagMiuix(text = grid)
        }
        if (record.reportSent != QSO_REPORT_SENTINEL) {
            QsoTagMiuix(
                text = stringResource(R.string.qso_log_rst_sent) + " " + record.reportSent,
            )
        }
        if (record.reportReceived != QSO_REPORT_SENTINEL) {
            QsoTagMiuix(
                text = stringResource(R.string.qso_log_rst_rcvd) + " " + record.reportReceived,
            )
        }
    }
}

@Composable
private fun QsoTagMiuix(text: String) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote2,
        color = colorScheme.onSurfaceSecondary,
        modifier = Modifier
            .background(
                color = colorScheme.onSurfaceSecondary.copy(alpha = 0.08f),
                shape = RoundedCornerShape(Radii.Badge),
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** 多选卡片左侧的圆形勾选标记。 */
@Composable
private fun QsoSelectionIndicatorMiuix(selected: Boolean) {
    val motion = LocalMotionScale.current
    val background by animateColorAsState(
        targetValue = if (selected) colorScheme.primary else Color.Transparent,
        animationSpec = Motions.micro<Color>().withMotionScale(motion),
        label = "qsoSelectBackground",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            colorScheme.primary
        } else {
            colorScheme.onSurfaceSecondary.copy(alpha = 0.4f)
        },
        animationSpec = Motions.micro<Color>().withMotionScale(motion),
        label = "qsoSelectBorder",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.4f,
        animationSpec = Motions.press<Float>().withMotionScale(motion),
        label = "qsoSelectCheckScale",
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = Motions.micro<Float>().withMotionScale(motion),
        label = "qsoSelectCheckAlpha",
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
            tint = colorScheme.onPrimary,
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

/** 右下角悬浮「记一笔」按钮：新增记录的主动入口，比顶栏文字按钮更易发现 */
@Composable
private fun QsoFabMiuix(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .shadow(10.dp, CircleShape)
            .clip(CircleShape)
            .background(colorScheme.primary)
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.Add,
            contentDescription = null,
            tint = colorScheme.onPrimary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.qso_log_fab_add),
            style = MiuixTheme.textStyles.body1,
            color = colorScheme.onPrimary,
        )
    }
}

/** 多选模式底部操作栏：导出所选 / 删除所选。 */
@Composable
private fun QsoSelectionBarMiuix(
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    val errorColors = SafeColors.statusColors(SafeColors.StatusTone.ERROR)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colorScheme.surface)
            .navigationBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colorScheme.onSurface.copy(alpha = 0.08f)),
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
                    color = errorColors.container,
                    contentColor = errorColors.foreground,
                ),
            ) {
                Text(stringResource(R.string.qso_log_delete_selected))
            }
        }
    }
}

/**
 * 新增 / 编辑弹窗。
 *
 * 表单按语义分三段（基本信息 / 通联信息 / 补充信息），必填项集中在第一段；
 * 字段错误就地显示在输入框下方；保存按钮固定在弹窗底部不随内容滚动。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QsoEditDialogMiuix(
    state: QsoLogFormState,
    onOpened: () -> Unit = {},
    onRequestClose: () -> Unit,
    onRequestTimeEdit: () -> Unit,
    onSave: (Ft8QsoRecord) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val record = state.original
    val context = LocalContext.current

    // 埋点：对话框组合即视为打开（record_edit_opened），仅触发一次
    DisposableEffect(record.id) {
        onOpened()
        onDispose { }
    }

    WindowDialog(
        show = true,
        title = stringResource(
            if (record.id == 0L) R.string.qso_log_add_title else R.string.qso_log_edit_title
        ),
        modifier = Modifier.widthIn(max = 560.dp),
        onDismissRequest = { onRequestClose() },
        content = {
            QsoLogImeGuard()
            Column {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .imeNestedScroll(),
                ) {
                    // ── 基本信息（必填） ──
                    QsoSectionHeaderMiuix(
                        title = stringResource(R.string.qso_log_section_basic),
                        badge = stringResource(R.string.qso_log_badge_required),
                    )
                    TextField(
                        value = state.callsign,
                        onValueChange = state::onCallsignChange,
                        label = stringResource(R.string.qso_log_field_callsign_hint),
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    )
                    QsoFieldErrorMiuix(state.callsignError)

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.qso_log_field_band_label),
                        style = MiuixTheme.textStyles.footnote1,
                        color = colorScheme.onSurfaceSecondary,
                    )
                    Spacer(Modifier.height(6.dp))
                    QsoBandSelectorMiuix(
                        selected = state.band,
                        onSelect = state::onBandChange,
                    )

                    Spacer(Modifier.height(10.dp))
                    TextField(
                        value = state.freqMhz,
                        onValueChange = state::onFreqChange,
                        label = stringResource(R.string.qso_log_field_freq_hint),
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    QsoFieldErrorMiuix(state.freqError)
                    if (state.bandFreqMismatch) {
                        QsoFieldHintMiuix(
                            text = stringResource(R.string.qso_log_freq_band_mismatch_inline),
                            color = colorScheme.error,
                        )
                    }

                    QsoDividerMiuix()

                    // ── 通联信息（可选） ──
                    QsoSectionHeaderMiuix(
                        title = stringResource(R.string.qso_log_section_qso),
                        badge = stringResource(R.string.qso_log_badge_optional),
                    )
                    TextField(
                        value = state.grid,
                        onValueChange = state::onGridChange,
                        label = stringResource(R.string.qso_log_field_grid_hint),
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextField(
                            value = state.reportSent,
                            onValueChange = state::onReportSentChange,
                            label = stringResource(R.string.qso_log_field_rst_hint),
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        )
                        TextField(
                            value = state.reportReceived,
                            onValueChange = state::onReportReceivedChange,
                            label = stringResource(R.string.qso_log_field_rst_hint),
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        )
                    }

                    QsoDividerMiuix()

                    // ── 补充信息 ──
                    QsoSectionHeaderMiuix(
                        title = stringResource(R.string.qso_log_section_extra),
                        badge = stringResource(R.string.qso_log_badge_optional),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.qso_log_field_time_label),
                                style = MiuixTheme.textStyles.body2,
                                color = colorScheme.onSurface,
                            )
                            Text(
                                text = QsoTimeText.formatDateTime(state.qsoTime),
                                style = MiuixTheme.textStyles.footnote2,
                                color = colorScheme.onSurfaceSecondary,
                            )
                        }
                        TextButton(
                            text = stringResource(R.string.qso_log_time_now),
                            onClick = { state.onQsoTimeChange(System.currentTimeMillis()) },
                        )
                        TextButton(
                            text = stringResource(R.string.qso_log_time_edit),
                            onClick = { onRequestTimeEdit() },
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.qso_log_field_complete),
                            style = MiuixTheme.textStyles.body2,
                            color = colorScheme.onSurface,
                        )
                        Spacer(Modifier.weight(1f))
                        Switch(checked = state.isComplete, onCheckedChange = state::onCompleteChange)
                    }
                    Spacer(Modifier.height(10.dp))
                    TextField(
                        value = state.comment,
                        onValueChange = state::onCommentChange,
                        label = stringResource(R.string.qso_log_field_comment_hint),
                        useLabelAsPlaceholder = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.qso_log_comment_counter,
                                state.comment.length,
                                QSO_COMMENT_MAX_LENGTH,
                            ),
                            style = MiuixTheme.textStyles.footnote2,
                            color = colorScheme.onSurfaceSecondary,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                QsoDividerMiuix()

                // ── 固定底部操作区：保存按钮始终可见 ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    onDelete?.let {
                        TextButton(
                            text = stringResource(R.string.qso_log_delete),
                            onClick = it,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        text = stringResource(android.R.string.cancel),
                        onClick = { onRequestClose() },
                    )
                    Spacer(Modifier.width(12.dp))
                    TextButton(
                        text = stringResource(R.string.qso_log_save),
                        onClick = {
                            if (!state.validate()) {
                                QsoLogEventTracker.log(QsoLogEvent.RecordSaveBlocked)
                                Toast.makeText(
                                    context,
                                    state.callsignError ?: state.freqError.orEmpty(),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                return@TextButton
                            }
                            QsoLogEventTracker.log(QsoLogEvent.RecordSavedFromDialog)
                            onSave(state.buildRecord())
                        },
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}

/** 表单分区标题（带「必填 / 可选」角标） */
@Composable
private fun QsoSectionHeaderMiuix(title: String, badge: String) {
    Row(
        modifier = Modifier.padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.title3,
            color = colorScheme.onSurface,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = badge,
            style = MiuixTheme.textStyles.footnote2,
            color = colorScheme.onSurfaceSecondary,
            modifier = Modifier
                .background(
                    color = colorScheme.onSurfaceSecondary.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(Radii.Badge),
                )
                .padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}

/** 字段级错误提示（就地显示，不用 Toast 代替） */
@Composable
private fun QsoFieldErrorMiuix(message: String?) {
    if (message == null) return
    Text(
        text = message,
        style = MiuixTheme.textStyles.footnote2,
        color = colorScheme.error,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

/** 字段级软提示 */
@Composable
private fun QsoFieldHintMiuix(text: String, color: Color) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote2,
        color = color,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

@Composable
private fun QsoDividerMiuix() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp)
            .height(1.dp)
            .background(colorScheme.onSurface.copy(alpha = 0.08f)),
    )
}

/** 频段选择：胶囊按行平铺，宽度自适应 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QsoBandSelectorMiuix(
    selected: Ft8Band,
    onSelect: (Ft8Band) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        maxItemsInEachRow = 4,
    ) {
        Ft8Band.entries.forEach { band ->
            val isSelected = band == selected
            Button(
                onClick = { onSelect(band) },
                modifier = Modifier.weight(1f),
                colors = if (isSelected) {
                    ButtonDefaults.buttonColorsPrimary()
                } else {
                    ButtonDefaults.buttonColors(
                        color = Color.Transparent,
                        contentColor = colorScheme.onSurfaceSecondary,
                    )
                },
            ) {
                Text(band.displayName, style = MiuixTheme.textStyles.footnote2)
            }
        }
    }
}

/** 放弃未保存修改确认框 */
@Composable
private fun QsoDiscardConfirmMiuix(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    WindowDialog(
        show = true,
        title = stringResource(R.string.qso_log_discard_title),
        onDismissRequest = onDismiss,
        content = {
            Column {
                Text(
                    text = stringResource(R.string.qso_log_discard_message),
                    style = MiuixTheme.textStyles.body2,
                    color = colorScheme.onSurface,
                )
                Spacer(Modifier.height(16.dp))
                Row {
                    TextButton(
                        text = stringResource(R.string.qso_log_discard_keep_editing),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(16.dp))
                    TextButton(
                        text = stringResource(R.string.qso_log_discard_confirm),
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}

/**
 * 通联时间修改弹窗：文本输入 yyyy-MM-dd HH:mm，可一键设为现在。
 * 允许补录历史通联（此前新增记录的时间被强制为"现在"）。
 */
@Composable
private fun QsoTimeEditDialogMiuix(
    initialMs: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    var text by remember { mutableStateOf(QsoTimeText.formatDateTime(initialMs)) }
    val parsed = QsoTimeText.parseDateTime(text)

    WindowDialog(
        show = true,
        title = stringResource(R.string.qso_log_time_edit_title),
        onDismissRequest = onDismiss,
        content = {
            QsoLogImeGuard()
            Column {
                TextField(
                    value = text,
                    onValueChange = { text = it.take(16) },
                    label = stringResource(R.string.qso_log_time_edit_hint),
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
                Spacer(Modifier.height(12.dp))
                Row {
                    TextButton(
                        text = stringResource(R.string.qso_log_time_now),
                        onClick = {
                            val now = System.currentTimeMillis()
                            text = QsoTimeText.formatDateTime(now)
                            onConfirm(now)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(16.dp))
                    TextButton(
                        text = stringResource(R.string.qso_log_time_custom_confirm),
                        onClick = { parsed?.let(onConfirm) },
                        enabled = parsed != null,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}

/**
 * 自定义日期范围弹窗（Miuix 版）：开始/结束日期各一个 yyyy-MM-dd 文本输入。
 * 校验：格式合法、开始 &lt;= 结束；不合法时禁用确定按钮。
 */
@Composable
private fun QsoCustomRangeDialogMiuix(
    initialRange: Pair<Long, Long>?,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long) -> Unit,
) {
    var startText by remember {
        mutableStateOf(initialRange?.first?.let { QsoTimeText.formatDate(it) } ?: "")
    }
    var endText by remember {
        mutableStateOf(initialRange?.second?.let { QsoTimeText.formatDate(it) } ?: "")
    }

    val start = QsoTimeText.parseDateStart(startText)
    val end = QsoTimeText.parseDateStart(endText)
    val valid = start != null && end != null && start <= end

    WindowDialog(
        show = true,
        title = stringResource(R.string.qso_log_time_custom_title),
        onDismissRequest = onDismiss,
        content = {
            QsoLogImeGuard()
            Column {
                TextField(
                    value = startText,
                    onValueChange = { startText = it.take(10) },
                    label = stringResource(R.string.qso_log_time_custom_start),
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
                Spacer(Modifier.height(8.dp))
                TextField(
                    value = endText,
                    onValueChange = { endText = it.take(10) },
                    label = stringResource(R.string.qso_log_time_custom_end),
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
                Spacer(Modifier.height(12.dp))
                Row {
                    TextButton(
                        text = stringResource(android.R.string.cancel),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(20.dp))
                    TextButton(
                        text = stringResource(R.string.qso_log_time_custom_confirm),
                        onClick = {
                            if (valid) {
                                onConfirm(
                                    start!!,
                                    end!!.plus(24L * 60 * 60 * 1000) - 1,
                                )
                            }
                        },
                        enabled = valid,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        },
    )
}

/**
 * 汇总当前生效的筛选条件为一句可读摘要，供导出对话框展示。
 *
 * 与 ViewModel 的过滤语义保持一致：呼号空 / 频段 null / 时间 ALL 视为未启用。
 * 无任何生效条件时返回"无筛选"文案。
 */
@Composable
fun buildFilterSummary(
    callsign: String,
    band: Ft8Band?,
    timeRange: QsoTimeRange,
    customRange: Pair<Long, Long>? = null,
): String {
    val parts = buildList {
        if (callsign.isNotBlank()) {
            add(stringResource(R.string.qso_export_filter_callsign_part, callsign.trim().uppercase()))
        }
        band?.let { add(it.displayName) }
        qsoTimeRangeLabel(timeRange, customRange)?.let { add(it) }
    }.filter { it.isNotBlank() }
    return if (parts.isEmpty()) {
        stringResource(R.string.qso_export_filter_none)
    } else {
        parts.joinToString("，")
    }
}

/**
 * 导出弹窗：格式（ADIF / XML）+ 范围（当前筛选 / 全部记录 / 所选），可保存到文件或分享。
 * 弹窗摘要直接说明"将导出多少条"，避免"子集冒充全量"。
 */
@Composable
private fun QsoExportDialogMiuix(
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

    // 摘要文案：空 → 提示无可导出；筛选结果 → 明示匹配条数；
    // 全部 + 有活跃筛选 → 警告不受筛选限制；所选 → 明示选中条数
    val summaryText = when {
        count == 0 -> stringResource(R.string.qso_export_empty)
        scope == QsoExportScope.FILTERED ->
            stringResource(R.string.qso_export_confirm_filtered, filteredCount)
        scope == QsoExportScope.SELECTED ->
            stringResource(R.string.qso_export_confirm_selected, selectedCount)
        hasActiveFilters ->
            stringResource(R.string.qso_export_confirm_all_warning, totalCount)
        else -> stringResource(R.string.qso_log_count, totalCount)
    }
    val summaryColor = when {
        count == 0 -> colorScheme.error
        scope == QsoExportScope.ALL && hasActiveFilters -> colorScheme.error
        else -> colorScheme.onSurfaceSecondary
    }

    WindowDialog(
        show = true,
        title = stringResource(R.string.qso_log_export),
        summary = summaryText,
        summaryColor = summaryColor,
        modifier = Modifier.widthIn(max = 560.dp),
        onDismissRequest = onDismiss,
        content = {
            QsoLogImeGuard()
            Column {
                Text(
                    stringResource(R.string.qso_export_format),
                    style = MiuixTheme.textStyles.footnote1,
                    color = colorScheme.onSurfaceSecondary,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QsoExportFormat.entries.forEach { f ->
                        ChoiceChipButton(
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
                    stringResource(R.string.qso_export_scope),
                    style = MiuixTheme.textStyles.footnote1,
                    color = colorScheme.onSurfaceSecondary,
                )
                Spacer(Modifier.height(6.dp))
                if (selectedOnly) {
                    // 从「导出所选」进入：范围固定为多选集合，不再提供筛选/全量切换
                    Text(
                        text = stringResource(
                            R.string.qso_export_chip_count,
                            stringResource(R.string.qso_export_scope_selected),
                            selectedCount,
                        ),
                        style = MiuixTheme.textStyles.footnote2,
                        color = colorScheme.onSurfaceSecondary,
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoiceChipButton(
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
                        ChoiceChipButton(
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
                        style = MiuixTheme.textStyles.footnote2,
                        color = colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.qso_export_filter_summary, summary),
                    style = MiuixTheme.textStyles.footnote2,
                    color = colorScheme.onSurfaceSecondary,
                )
                Spacer(Modifier.height(12.dp))
                Row {
                    TextButton(
                        text = stringResource(R.string.qso_export_save),
                        onClick = { onSaveToFile(format, scope) },
                        enabled = count > 0,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                    Spacer(Modifier.width(20.dp))
                    TextButton(
                        text = stringResource(R.string.qso_export_share),
                        onClick = { onShare(format, scope) },
                        enabled = count > 0,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
    )
}

@Composable
private fun ChoiceChipButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        colors = if (selected) {
            ButtonDefaults.buttonColorsPrimary()
        } else {
            ButtonDefaults.buttonColors(
                color = Color.Transparent,
                contentColor = colorScheme.onSurfaceSecondary,
            )
        },
    ) {
        Text(label, style = MiuixTheme.textStyles.footnote1)
    }
}
