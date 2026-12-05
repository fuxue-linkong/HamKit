package com.example.hamkit.ui.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [MainPagerConfig] 单元测试。
 *
 * 页签顺序：首页 → 卫星 →（AI，仅在开关打开时）→ 设置。
 */
class MainPagerConfigTest {

    @Test
    fun `pages without ai assistant`() {
        assertEquals(
            listOf(MainPage.HOME, MainPage.SATELLITE, MainPage.SETTINGS),
            MainPagerConfig.pages(aiEnabled = false),
        )
        assertEquals(3, MainPagerConfig.pages(aiEnabled = false).size)
        assertEquals(2, MainPagerConfig.settingsIndex(aiEnabled = false))
    }

    @Test
    fun `pages with ai assistant`() {
        assertEquals(
            listOf(MainPage.HOME, MainPage.SATELLITE, MainPage.AI, MainPage.SETTINGS),
            MainPagerConfig.pages(aiEnabled = true),
        )
        assertEquals(4, MainPagerConfig.pages(aiEnabled = true).size)
        assertEquals(3, MainPagerConfig.settingsIndex(aiEnabled = true))
    }

    @Test
    fun `coercePage clamps negative to 0`() {
        assertEquals(0, MainPagerConfig.coercePage(-1, aiEnabled = false))
        assertEquals(0, MainPagerConfig.coercePage(-100, aiEnabled = true))
    }

    @Test
    fun `coercePage clamps above max to last index`() {
        assertEquals(2, MainPagerConfig.coercePage(3, aiEnabled = false))
        assertEquals(2, MainPagerConfig.coercePage(100, aiEnabled = false))
        assertEquals(3, MainPagerConfig.coercePage(5, aiEnabled = true))
    }

    @Test
    fun `coercePage keeps valid pages unchanged`() {
        assertEquals(0, MainPagerConfig.coercePage(0, aiEnabled = false))
        assertEquals(1, MainPagerConfig.coercePage(1, aiEnabled = false))
        assertEquals(2, MainPagerConfig.coercePage(2, aiEnabled = false))
        assertEquals(1, MainPagerConfig.coercePage(1, aiEnabled = true))
        assertEquals(2, MainPagerConfig.coercePage(2, aiEnabled = true))
        assertEquals(3, MainPagerConfig.coercePage(3, aiEnabled = true))
    }
}
