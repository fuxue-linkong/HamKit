package com.example.hamkit.data.ai

/**
 * token 数量的展示/解析工具。
 *
 * 设置页允许用户按「1M」「128K」「8192」这种人类写法填写上下文窗口与输出上限，
 * 持久化时统一成整数 tokens，展示时再压回简短写法。
 */
object AiTokenFormat {

    /** 131072 -> "128K"、1000000 -> "1M"、8192 -> "8192"、null -> ""。 */
    fun format(tokens: Int?): String {
        if (tokens == null || tokens <= 0) return ""
        val millions = tokens / 1_000_000
        if (millions > 0 && tokens % 1_000_000 == 0) return "${millions}M"
        val thousands = tokens / 1_000
        if (thousands > 0 && tokens % 1_000 == 0) return "${thousands}K"
        return tokens.toString()
    }

    /**
     * 解析用户输入：支持 `8192`、`128K`/`128k`、`1M`、`1.5M`，容忍空格与逗号。
     *
     * 非法输入返回 null（由调用方决定提示或忽略），合法值取整为正整数。
     */
    fun parse(raw: String): Int? {
        val text = raw.trim().replace(",", "").replace(" ", "").uppercase()
        if (text.isEmpty()) return null

        val multiplier = when {
            text.endsWith("M") -> 1_000_000
            text.endsWith("K") -> 1_000
            else -> 1
        }
        val numberPart = if (multiplier == 1) text else text.dropLast(1)
        if (numberPart.isEmpty()) return null

        // 先按小数解析再取整，避免 "1.5M" 这种写法直接被 toInt 拒绝
        val value = numberPart.toDoubleOrNull() ?: return null
        if (value <= 0 || value.isInfinite() || value.isNaN()) return null
        val tokens = (value * multiplier).toLong()
        if (tokens <= 0 || tokens > Int.MAX_VALUE) return null
        return tokens.toInt()
    }
}
