package com.example.hamkit.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.hamkit.data.ft8.Ft8Band
import com.example.hamkit.data.ft8.Ft8QsoRecord
import com.example.hamkit.data.qso.QsoDatabase
import com.example.hamkit.data.qso.QsoExportFormat
import com.example.hamkit.data.qso.QsoStore
import com.example.hamkit.ui.util.QsoLogEventTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.shadows.ShadowLog

/**
 * [QsoLogViewModel] 多选 / 批量删除撤销 / 所选范围导出 测试（Robolectric + 真实 Room 内存库）。
 */
@RunWith(RobolectricTestRunner::class)
class QsoLogViewModelSelectionTest {

    private lateinit var viewModel: QsoLogViewModel
    private lateinit var db: QsoDatabase

    private suspend fun seed(): List<Ft8QsoRecord> {
        val store = QsoStore(ApplicationProvider.getApplicationContext())
        listOf(
            Ft8QsoRecord(id = 0, callsign = "BG7SJU", grid = null, band = Ft8Band.BAND_20M),
            Ft8QsoRecord(id = 0, callsign = "BG3JJG", grid = null, band = Ft8Band.BAND_20M),
            Ft8QsoRecord(id = 0, callsign = "BH7X", grid = null, band = Ft8Band.BAND_20M),
        ).forEach { store.insert(it) }
        return awaitState { it.records.size == 3 }.records
    }

    private fun awaitState(
        timeoutMs: Long = 5_000,
        predicate: (QsoLogUiState) -> Boolean,
    ): QsoLogUiState {
        val scope = CoroutineScope(Job())
        val job = viewModel.uiState.launchIn(scope)
        try {
            val deadline = System.currentTimeMillis() + timeoutMs
            val looper = android.os.Looper.getMainLooper()
            while (!predicate(viewModel.uiState.value)) {
                Shadows.shadowOf(looper).idle()
                if (System.currentTimeMillis() > deadline) {
                    org.junit.Assert.fail(
                        "uiState 未在 ${timeoutMs}ms 内满足条件: ${viewModel.uiState.value}"
                    )
                }
                Thread.sleep(20)
            }
            return viewModel.uiState.value
        } finally {
            job.cancel()
            scope.cancel()
        }
    }

    private fun awaitPendingCount(expected: Int, timeoutMs: Long = 5_000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        val looper = android.os.Looper.getMainLooper()
        while (viewModel.pendingDelete.value?.items?.size != expected) {
            Shadows.shadowOf(looper).idle()
            if (System.currentTimeMillis() > deadline) {
                org.junit.Assert.fail(
                    "pendingDelete 未在 ${timeoutMs}ms 内变为 $expected 项: ${viewModel.pendingDelete.value}"
                )
            }
            Thread.sleep(20)
        }
    }

    @Before
    fun setUp() {
        ShadowLog.reset()
        val context = ApplicationProvider.getApplicationContext<Application>()
        context.getSharedPreferences("qso_log_events", Context.MODE_PRIVATE)
            .edit().clear().commit()
        QsoLogEventTracker.now = { System.currentTimeMillis() }
        QsoLogEventTracker.init(context)
        db = androidx.room.Room.inMemoryDatabaseBuilder(context, QsoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        QsoDatabaseSwap.replace(QsoDatabase::class.java, db)
        viewModel = QsoLogViewModel(context)
    }

    @After
    fun tearDown() {
        db.close()
        QsoDatabaseSwap.replace(QsoDatabase::class.java, null)
        ShadowLog.reset()
    }

    private object QsoDatabaseSwap {
        fun replace(clazz: Class<*>, instance: Any?) {
            clazz.getDeclaredField("INSTANCE").apply { isAccessible = true }.set(null, instance)
        }
    }

    @Test
    fun `start and toggle selection follows card taps`() = runBlocking {
        val records = seed()
        val first = records[0].id
        val second = records[1].id

        viewModel.startSelection(first)
        awaitState { it.selectedIds == setOf(first) }

        viewModel.toggleSelection(second)
        awaitState { it.selectedIds == setOf(first, second) }

        viewModel.toggleSelection(first)
        awaitState { it.selectedIds == setOf(second) }

        viewModel.toggleSelection(second)
        awaitState { it.selectedIds.isEmpty() }
        Unit
    }

    @Test
    fun `selectAll selects visible records and deselecting all exits selection`() = runBlocking {
        val records = seed()
        val allIds = records.map { it.id }.toSet()

        viewModel.selectAll(allIds)
        awaitState { it.selectedIds == allIds }

        allIds.forEach { viewModel.toggleSelection(it) }
        awaitState { it.selectedIds.isEmpty() }
        Unit
    }

    @Test
    fun `filter change clears selection`() = runBlocking {
        val records = seed()
        viewModel.startSelection(records[0].id)
        awaitState { it.selectedIds.isNotEmpty() }

        viewModel.setFilterCallsign("BG")
        awaitState { it.filterCallsign == "BG" && it.selectedIds.isEmpty() }
        Unit
    }

    @Test
    fun `deleteSelected removes only selected records and undo restores them`() = runBlocking {
        val records = seed()
        val selected = records.take(2).map { it.id }.toSet()
        val kept = records.last()

        viewModel.selectAll(selected)
        awaitState { it.selectedIds == selected }

        viewModel.deleteSelected()
        val remaining = awaitState { it.totalCount == 1 }
        assertEquals(listOf(kept.id), remaining.records.map { it.id })
        assertTrue(remaining.selectedIds.isEmpty())
        awaitPendingCount(2)
        assertNotNull(viewModel.pendingDelete.value)

        viewModel.undoDelete()
        val restored = awaitState { it.totalCount == 3 }
        assertEquals(3, restored.records.size)
        assertNull(viewModel.pendingDelete.value)
    }

    @Test
    fun `single delete still creates one pending item and undo restores record`() = runBlocking {
        val records = seed()
        val target = records.first()

        viewModel.deleteRecord(target)
        awaitState { it.totalCount == 2 }
        awaitPendingCount(1)

        viewModel.undoDelete()
        awaitState { it.totalCount == 3 }
        assertNull(viewModel.pendingDelete.value)
    }

    @Test
    fun `selected scope exports only selected records`() = runBlocking {
        val records = seed()
        val target = records.first()
        viewModel.startSelection(target.id)
        awaitState { it.selectedIds == setOf(target.id) }

        val adif = viewModel.buildExport(QsoExportFormat.ADIF, QsoExportScope.SELECTED)
        assertTrue(adif.contains(target.callsign))
        val others = records.drop(1)
        others.forEach { assertFalse(adif.contains(it.callsign)) }
        assertEquals(1, viewModel.exportCount(QsoExportScope.SELECTED))
        assertEquals(3, viewModel.exportCount(QsoExportScope.ALL))

        // 旧 Boolean 重载保持可用
        val allAdif = viewModel.buildExport(QsoExportFormat.ADIF, useFiltered = false)
        records.forEach { assertTrue(allAdif.contains(it.callsign)) }
    }
}
