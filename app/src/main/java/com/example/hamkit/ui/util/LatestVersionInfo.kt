package com.example.hamkit.ui.util

/** 更新信息来自官网还是 GitHub Releases（用于决定是否强制要求 SHA-256）。 */
enum class UpdateSource {
    WEBSITE,
    GITHUB,
}

data class LatestVersionInfo(
    val versionCode: Int = 0,
    val versionName: String = "",
    val downloadUrl: String = "",
    val changelog: String = "",
    /** 官网 update.json / Release 正文提供的 SHA-256（可为空，下载后仍会校验签名）。 */
    val sha256: String = "",
    val source: UpdateSource = UpdateSource.WEBSITE,
    /** 是否为 CI 自动构建版（4 段版本号）；仅在开启“接收构建版”时使用。 */
    val isBuildVersion: Boolean = false,
)

/**
 * 语义化版本号比较。
 *
 * 支持 `major.minor.patch`、可选第 4 位构建号及可选预发布后缀
 * （如 `2.1.3-beta.1`、构建版 `4.1.0.21`）。
 * 遵循 SemVer：预发布版本低于同号正式版，但高于更低的正式版。
 * 第 4 位是构建版小版本号，优先级高于预发布后缀、低于前三位正式版本号。
 *
 * @return latest 严格更新于 current 时返回 true
 */
fun isNewerVersion(latest: String, current: String): Boolean =
    compareVersionNames(latest, current)?.let { it > 0 } ?: false

/**
 * 比较两个应用版本号，支持第 4 位构建号。
 *
 * @return 正数表示 latest 更新，0 表示相同，负数表示 latest 更旧；任一方无法解析时返回 null
 */
internal fun compareVersionNames(latest: String, current: String): Int? {
    val l = parseSemVer(latest) ?: return null
    val c = parseSemVer(current) ?: return null
    for (i in 0 until 3) {
        if (l.core[i] != c.core[i]) return l.core[i].compareTo(c.core[i])
    }
    // 正式版本号相同：先比较构建号，再按 SemVer 处理预发布后缀
    if (l.buildNumber != c.buildNumber) return l.buildNumber.compareTo(c.buildNumber)
    val lPre = l.prerelease
    val cPre = c.prerelease
    return when {
        lPre.isEmpty() && cPre.isEmpty() -> 0
        lPre.isEmpty() -> 1
        cPre.isEmpty() -> -1
        else -> comparePrerelease(lPre, cPre)
    }
}

private data class SemVer(
    val core: IntArray, // [major, minor, patch]
    val buildNumber: Int, // 第 4 位构建版小版本号，非构建版为 0
    val prerelease: List<String>,
)

private fun parseSemVer(raw: String): SemVer? {
    val s = raw.trim().removePrefix("v").removePrefix("V")
    val coreStr = s.substringBefore('-')
    val preStr = s.substringAfter('-', "")
    val parts = coreStr.split(".")
    if (parts.isEmpty() || parts.all { it.isEmpty() }) return null
    // 非数字段（如 "abc"、"version1"）视为非法版本号，交由调用方回退 versionCode
    if (parts.any { it.isNotEmpty() && it.toIntOrNull() == null }) return null
    val core = IntArray(3)
    for (i in 0 until 3) {
        core[i] = parts.getOrNull(i)?.toIntOrNull() ?: 0
    }
    val buildNumber = parts.getOrNull(3)?.toIntOrNull()?.takeIf { it >= 0 } ?: 0
    val prerelease = if (preStr.isEmpty()) emptyList() else preStr.split(".")
    return SemVer(core, buildNumber, prerelease)
}

private fun comparePrerelease(a: List<String>, b: List<String>): Int {
    val max = maxOf(a.size, b.size)
    for (i in 0 until max) {
        val x = a.getOrNull(i)
        val y = b.getOrNull(i)
        if (x == null) return -1
        if (y == null) return 1
        val xn = x.toIntOrNull()
        val yn = y.toIntOrNull()
        val cmp = when {
            xn != null && yn != null -> xn.compareTo(yn)
            xn != null -> -1 // 数字 < 字母
            yn != null -> 1
            else -> x.compareTo(y)
        }
        if (cmp != 0) return cmp
    }
    return 0
}
