package com.example.hamkit.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 模型级覆盖的优先级：条目 > profile > 全局 config。
 *
 * 这是「模型行里填的最大输出 / 推理等级是否真的生效」的回归测试。
 */
class AiModelEntryOverridesTest {

    private fun profileWith(entry: AiModelEntry, profileMaxOutput: Int = 4096) = AiModelProfile(
        id = "p1",
        name = "测试",
        preset = AiPreset.DEEPSEEK,
        protocol = AiProtocol.OPENAI_CHAT,
        baseUrl = "https://api.deepseek.com/v1",
        models = listOf(entry),
        selectedModelId = entry.id,
        maxOutputTokens = profileMaxOutput,
    )

    @Test
    fun `entry max output overrides profile`() {
        val profile = profileWith(
            AiModelEntry(id = "m1", modelId = "deepseek-chat", maxOutputTokens = 128_000),
        )
        val config = profile.applyTo(AiConfig())
        assertEquals(128_000, config.maxOutputTokens)
        assertEquals("deepseek-chat", config.model)
    }

    @Test
    fun `null entry max output falls back to profile`() {
        val profile = profileWith(AiModelEntry(id = "m1", modelId = "deepseek-chat"))
        val config = profile.applyTo(AiConfig())
        assertEquals(4096, config.maxOutputTokens)
    }

    @Test
    fun `entry reasoning overrides global config`() {
        val profile = profileWith(
            AiModelEntry(
                id = "m1",
                modelId = "deepseek-reasoner",
                reasoningEffort = AiReasoningEffort.HIGH,
            ),
        )
        val config = profile.applyTo(AiConfig(reasoningEffort = AiReasoningEffort.LOW))
        assertEquals(AiReasoningEffort.HIGH, config.reasoningEffort)
    }

    @Test
    fun `null entry reasoning keeps global config`() {
        val profile = profileWith(AiModelEntry(id = "m1", modelId = "deepseek-chat"))
        val config = profile.applyTo(AiConfig(reasoningEffort = AiReasoningEffort.LOW))
        assertEquals(AiReasoningEffort.LOW, config.reasoningEffort)
    }

    @Test
    fun `normalized clamps entry values and drops blank ids`() {
        val cleaned = AiModelProfile(
            id = "p1",
            name = "  ",
            models = listOf(
                AiModelEntry(
                    id = "m1",
                    modelId = "  deepseek-chat ",
                    contextWindow = 0,
                    maxOutputTokens = 1,
                ),
                AiModelEntry(id = "m2", modelId = "   "),
                AiModelEntry(id = "m3", modelId = "qwen", maxOutputTokens = 999_999),
            ),
            selectedModelId = "m2",
        ).normalized()

        assertEquals("未命名", cleaned.name)
        assertEquals(2, cleaned.models.size)
        assertEquals("deepseek-chat", cleaned.models[0].modelId)
        assertEquals(AiModelProfile.MIN_CONTEXT_WINDOW, cleaned.models[0].contextWindow ?: -1)
        assertEquals(64, cleaned.models[0].maxOutputTokens ?: -1)
        assertEquals(AiModelProfile.MAX_OUTPUT_TOKENS, cleaned.models[1].maxOutputTokens ?: -1)
        // 选中的条目被过滤后回落到第一条
        assertEquals("m1", cleaned.selectedModelId)
    }

    @Test
    fun `vision stays null unless explicitly set`() {
        val entry = AiModelEntry(id = "m1", modelId = "deepseek-chat")
        assertNull(entry.vision)
        assertNull(entry.copy(vision = true).copy(vision = null).vision)
        assertEquals(false, entry.copy(vision = false).vision)
    }
}
