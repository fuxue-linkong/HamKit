package com.example.hamkit.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiTokenFormatTest {

    @Test
    fun `format human readable`() {
        assertEquals("1M", AiTokenFormat.format(1_000_000))
        assertEquals("128K", AiTokenFormat.format(128_000))
        assertEquals("8K", AiTokenFormat.format(8_000))
        assertEquals("8192", AiTokenFormat.format(8_192))
        assertEquals("8193", AiTokenFormat.format(8_193))
        assertEquals("", AiTokenFormat.format(null))
        assertEquals("", AiTokenFormat.format(0))
    }

    @Test
    fun `parse suffixes`() {
        assertEquals(128_000, AiTokenFormat.parse("128K"))
        assertEquals(128_000, AiTokenFormat.parse("128k"))
        assertEquals(1_000_000, AiTokenFormat.parse("1M"))
        assertEquals(1_500_000, AiTokenFormat.parse("1.5M"))
        assertEquals(8_192, AiTokenFormat.parse("8192"))
        assertEquals(8_192, AiTokenFormat.parse(" 8,192 "))
    }

    @Test
    fun `parse rejects invalid input`() {
        assertNull(AiTokenFormat.parse(""))
        assertNull(AiTokenFormat.parse("   "))
        assertNull(AiTokenFormat.parse("abc"))
        assertNull(AiTokenFormat.parse("0"))
        assertNull(AiTokenFormat.parse("-5"))
        assertNull(AiTokenFormat.parse("K"))
    }

    @Test
    fun `format and parse round trip`() {
        listOf(1_000_000, 128_000, 65_536, 8_192).forEach { tokens ->
            assertEquals(tokens, AiTokenFormat.parse(AiTokenFormat.format(tokens)))
        }
    }
}
