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
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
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
import com.example.hamkit.ui.LocalUiMode
import com.example.hamkit.ui.UiMode
import com.example.hamkit.ui.applicationScopedViewModel
import com.example.hamkit.ui.theme.LocalMotionScale
import com.example.hamkit.ui.theme.Motions
import com.example.hamkit.ui.theme.Radii
import com.example.hamkit.ui.theme.SafeColors
import com.example.hamkit.ui.theme.withMotionScale
import com.example.hamkit.ui.util.QsoLogEvent
import com.example.hamkit.ui.util.QsoLogEventTracker
import com.example.hamkit.ui.viewmodel.DeletedRecordBuffer
import com.example.hamkit.ui.viewmodel.QsoCallsignMatchMode
import com.example.hamkit.ui.viewmodel.QsoExportScope
import com.example.hamkit.ui.viewmodel.QsoLogUiState
import com.example.hamkit.ui.viewmodel.QsoLogViewModel
import com.example.hamkit.ui.viewmodel.QsoTimeRange
import kotlinx.coroutines.launch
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
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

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
 * 1. 顶栏：标题 + 记录数副标题 + 导出图标按钮；
 * 2. 筛选区：窄屏为列表上方的可折叠筛选栏，宽屏为左侧常驻侧栏；
 * 3. 记录列表：窄屏单列、宽屏自适应双列；多选时底部出现批量操作栏；
 * 4. 右下角悬浮「记一笔」按钮（新增记录的主动入口）。
 *
 * 交互要点：
 * - 呼号输入框始终位于**滚动列表之外**，滑动列表不会唤起输入法；
 * - 折叠态用 chip 显式摊开"当前生效的筛选条件"，每个 chip 可单独清除；
 * - 空态区分「一条记录都没有」「仅呼号搜不到」「筛选组合无结果」三种并给出对应动作；
 * - 多选时隐藏筛选区与悬浮按钮，避免误触筛选导致选区被清空。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QsoLogScreenMiuix(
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
    // 每次待撤销状态变化都换一个新的 SnackbarHostState，旧提示立即消失、不会排队重播。
    val snackbarHostState = remember(pendingDelete) { SnackbarHostState() }
    val undoText = stringResource(R.string.qso_log_undo)
    val snackbarTimeout = DeletedRecordBuffer.DEFAULT_TIMEOUT_MILLIS
    LaunchedEffect(pendingDelete) {
        val pending = pendingDelete ?: return@LaunchedEffect
        val message = buildDeletedSnackbarMessage(context, pending)
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = undoText,
            withDismissAction = false,
            duration = SnackbarDuration.Custom(snackbarTimeout),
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

    val scrollBehavior = MiuixScrollBehavior()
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
                                    contentDescription = stringResource(R.string.back),
                                    tint = colorScheme.onBackground,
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
                                    onSearchDone = dismissInput,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            // 侧栏与列表之间的分隔线，明确两栏边界
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(colorScheme.onSurface.copy(alpha = 0.08f)),
                            )
                        }
                    }
                    QsoRecordGridMiuix(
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
                            QsoFilterBarMiuix(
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
                    QsoRecordGridMiuix(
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
private fun QsoRecordGridMiuix(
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

        if (!selectionActive && showFab) {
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
 * 空态：区分「一条记录都没有」「仅呼号搜不到」「筛选组合无结果」三种，
 * 各自给出明确的下一步动作，避免用户面对一句干巴巴的"暂无记录"。
 */
@Composable
private fun QsoEmptyStateMiuix(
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

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                QsoCallsignSearchFieldMiuix(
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
 * 宽屏筛选侧栏：条件常驻展开，便于反复调参；当前生效条件已由各控件自身回显，
 * 不再重复展示 chip 行，避免占满侧栏高度。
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
            style = MiuixTheme.textStyles.title3,
            color = colorScheme.onSurface,
        )
        Spacer(Modifier.height(10.dp))
        QsoCallsignSearchFieldMiuix(
            value = uiState.filterCallsign,
            onValueChange = onCallsignChange,
            onSearchDone = onSearchDone,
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
    }
}

/** 呼号搜索框（筛选与搜索共用，含内联清除按钮与键盘搜索动作） */
@Composable
private fun QsoCallsignSearchFieldMiuix(
    value: String,
    onValueChange: (String) -> Unit,
    onSearchDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clearLabel = stringResource(R.string.qso_log_search_clear)
    TextField(
        value = value,
        onValueChange = { newValue -> onValueChange(sanitizeCallsignInput(newValue)) },
        label = stringResource(R.string.qso_log_filter_callsign_hint),
        useLabelAsPlaceholder = true,
        singleLine = true,
        trailingIcon = if (value.isNotEmpty()) {
            {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClickLabel = clearLabel) { onValueChange("") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = clearLabel,
                        tint = colorScheme.onSurfaceSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        } else {
            null
        },
        modifier = modifier,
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
@Composable
private fun QsoFilterChipRowMiuix(chips: List<QsoFilterChip>) {
    val clearLabel = stringResource(R.string.qso_log_filter_clear_chip)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        chips.forEach { chip ->
            QsoFilterChipMiuix(chip = chip, clearLabel = clearLabel)
        }
    }
}

@Composable
private fun QsoFilterChipMiuix(chip: QsoFilterChip, clearLabel: String) {
    Row(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(RoundedCornerShape(Radii.Badge))
            .background(colorScheme.primary.copy(alpha = 0.10f))
            .clickable(onClickLabel = clearLabel, onClick = chip.onClear)
            .padding(start = 10.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = chip.label,
            style = MiuixTheme.textStyles.footnote2,
            color = colorScheme.primary,
        )
        Spacer(Modifier.width(3.dp))
        Icon(
            Icons.Rounded.Close,
            contentDescription = null,
            tint = colorScheme.primary,
            modifier = Modifier.size(14.dp),
        )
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
                color = colorScheme.onSurface.copy(alpha = 0.06f),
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
            .size(18.dp)
            .clip(CircleShape)
            .background(colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = count.toString(),
            style = MiuixTheme.textStyles.footnote2,
            color = colorScheme.onPrimary,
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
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
                    maxLines = 1,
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
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    record.band.displayName,
                    style = MiuixTheme.textStyles.footnote2,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.primary,
                    maxLines = 1,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "· ${AdifExporter.formatMhz(record.freqHz)} MHz · ${record.mode}",
                    style = MiuixTheme.textStyles.footnote2,
                    color = colorScheme.onSurfaceSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    QsoTimeText.formatDateTime(record.qsoTime),
                    style = MiuixTheme.textStyles.footnote2,
                    color = colorScheme.onSurfaceSecondary,
                    maxLines = 1,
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
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 卡片上的网格 / 报告标签行 */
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
        maxLines = 1,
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
            .semantics { role = Role.Button }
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
