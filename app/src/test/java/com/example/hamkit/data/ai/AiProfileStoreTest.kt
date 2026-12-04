package com.example.hamkit.data.ai

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * profile 持久化：新增的模型级字段要能完整 round-trip，旧数据（没有这些字段）解码后应为 null。
 */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class AiProfileStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `round trip keeps model entry overrides`() {
        val entry = AiModelEntry(
            id = "m1",
            modelId = "deepseek-chat",
            displayName = "DeepSeek Chat",
            contextWindow = 131_072,
            maxOutputTokens = 4_096,
            vision = false,
            reasoningEffort = AiReasoningEffort.HIGH,
        )
        val profile = AiModelProfile(
            id = "p1",
            name = "测试提供商",
            preset = AiPreset.DEEPSEEK,
            protocol = AiProtocol.OPENAI_CHAT,
            baseUrl = "https://api.deepseek.com/v1",
            models = listOf(entry),
            selectedModelId = "m1",
        )
        val store = AiProfileStore(context)
        store.saveAll(listOf(profile), "p1")

        val loaded = store.list().single()
        assertEquals("p1", loaded.id)
        val restored = loaded.models.single()
        assertEquals("deepseek-chat", restored.modelId)
        assertEquals("DeepSeek Chat", restored.displayName)
        assertEquals(131_072, restored.contextWindow ?: -1)
        assertEquals(4_096, restored.maxOutputTokens ?: -1)
        assertEquals(false, restored.vision ?: true)
        assertEquals(AiReasoningEffort.HIGH, restored.reasoningEffort)
    }

    @Test
    fun `legacy json without overrides decodes to null`() {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val legacy = """
            [{"id":"p1","name":"旧配置","preset":"DEEPSEEK","protocol":"OPENAI_CHAT",
              "baseUrl":"https://api.deepseek.com/v1",
              "models":[{"id":"m1","modelId":"deepseek-chat","displayName":"旧模型"}]}]
        """.trimIndent()
        prefs.edit().putString(KEY_PROFILES, legacy).putString(KEY_ACTIVE, "p1").commit()

        val loaded = AiProfileStore(context).list().single()
        val entry = loaded.models.single()
        assertEquals("deepseek-chat", entry.modelId)
        assertNull(entry.contextWindow)
        assertNull(entry.maxOutputTokens)
        assertNull(entry.vision)
        assertNull(entry.reasoningEffort)
    }

    @Test
    fun `unknown reasoning name falls back to null`() {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = """
            [{"id":"p1","name":"x","preset":"DEEPSEEK","protocol":"OPENAI_CHAT",
              "baseUrl":"https://api.deepseek.com/v1",
              "models":[{"id":"m1","modelId":"deepseek-chat","reasoningEffort":"ULTRA"}]}]
        """.trimIndent()
        prefs.edit().putString(KEY_PROFILES, raw).commit()

        val entry = AiProfileStore(context).list().single().models.single()
        assertNull(entry.reasoningEffort)
    }

    private companion object {
        const val PREFS_NAME = "ai_profiles"
        const val KEY_PROFILES = "profiles"
        const val KEY_ACTIVE = "active_id"
    }
}
