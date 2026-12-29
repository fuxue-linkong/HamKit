package com.example.hamkit.ui.util

import com.example.hamkit.radioApp
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/** 官网更新清单（优先源）；服务器不可达时回退 GitHub Releases。 */
private const val UPDATE_JSON_URL = "https://hamkit.click/update.json"

/** GitHub Releases：正式版回退源（/releases/latest 会跳过预发布） */
private const val RELEASES_LATEST_URL =
    "https://api.github.com/repos/fuxue-linkong/HamKit/releases/latest"

/** GitHub Releases 列表：用于查找 CI 自动构建版（含 prerelease） */
private const val RELEASES_URL =
    "https://api.github.com/repos/fuxue-linkong/HamKit/releases?per_page=50"

/** CI 构建版 prerelease 的 tag 前缀（tag 形如 build-4.1.0.21） */
private const val BUILD_RELEASE_TAG_PREFIX = "build-"

/** 官网使用的 CloudFront APK 分发域名，源站为 S3。 */
private const val APK_CDN_HOST = "apk.hamkit.click"

/** 构建版 APK 直接走 GitHub Release 资产下载，仅允许本仓库的 build-* tag。 */
private const val GITHUB_HOST = "github.com"
private const val GITHUB_BUILD_DOWNLOAD_PATH_PREFIX = "/fuxue-linkong/HamKit/releases/download/build-"

/** GitHub Release 资产下载重定向后的官方主机 */
private val GITHUB_ASSET_REDIRECT_HOSTS = setOf(
    "release-assets.githubusercontent.com",
    "objects.githubusercontent.com",
)

/** 允许下载更新包的域名。新增分发域名时必须同步更新这里，不接受任意 URL。 */
private val ALLOWED_UPDATE_HOSTS = setOf(APK_CDN_HOST)

/**
 * 更新地址白名单校验。
 *
 * 只接受 HTTPS + 官方 APK CDN，以及本仓库 build-* Release 的 APK 资产；
 * 官网后台即使被接管，也无法把用户引到任意域名。
 */
internal fun isAllowedUpdateUrl(url: String): Boolean = runCatching {
    val parsed = url.toHttpUrl()
    parsed.scheme == "https" &&
        parsed.port == 443 &&
        (
            parsed.host in ALLOWED_UPDATE_HOSTS ||
                (parsed.host == GITHUB_HOST &&
                    parsed.encodedPath.startsWith(GITHUB_BUILD_DOWNLOAD_PATH_PREFIX) &&
                    parsed.encodedPath.endsWith(".apk", ignoreCase = true))
            )
}.getOrDefault(false)

/**
 * 校验实际下载响应（跟随重定向后）的主机。
 *
 * GitHub Release 资产会重定向到 release-assets.githubusercontent.com / objects.githubusercontent.com；
 * 初始 URL 已由 [isAllowedUpdateUrl] 校验，这里再限制重定向终态，避免被引到任意主机。
 */
internal fun isAllowedUpdateResponseUrl(url: HttpUrl): Boolean = runCatching {
    url.scheme == "https" &&
        url.port == 443 &&
        (isAllowedUpdateUrl(url.toString()) || url.host in GITHUB_ASSET_REDIRECT_HOSTS)
}.getOrDefault(false)

/**
 * 查询最新版本信息。
 *
 * 优先从官网 `hamkit.click/update.json` 拉取更新日志（字段与 [LatestVersionInfo] 一一对应）；
 * 任何失败（连接超时 / DNS 失败 / 非 2xx / JSON 解析失败 / `versionCode <= 0` /
 * `downloadUrl` 为空）均视为服务器不可达，回退到 GitHub Releases API。
 *
 * GitHub 正式版回退使用 /releases/latest（只返回正式版，避免构建版抢走更新位置），
 * versionCode 提取优先级：
 * 1. release body 中的 `Version: <name> (<code>)`（release.yml 自动发布时写入）；
 * 2. 手工上传的 APK 文件名 `HamKit_<name>_<code>(-release).apk`。
 * GitHub 路径下 APK 文件名来自 GitHub asset，但下载流量走 `apk.hamkit.click` 对应的
 * CloudFront 分配；官网 JSON 路径下 `downloadUrl` 由 JSON 直接给出。
 *
 * @param allowBuild 为 true 时额外查询 GitHub 上的 CI 构建版（build-* prerelease），
 * 并在正式版与构建版之间取更新者；为 false 时完全不查询/返回构建版。
 * @return 最新版本信息；网络失败或两源均无可用数据时返回默认空值
 */
fun checkNewVersion(allowBuild: Boolean = false): LatestVersionInfo {
    if (!isNetworkAvailable(radioApp)) return LatestVersionInfo()

    // 官网请求用短超时客户端，避免 hamkit.click 不可达时用户长时间等待才回退 GitHub。
    // newBuilder() 复用 radioApp.okhttpClient 的连接池与缓存，开销可忽略。
    val quickClient = radioApp.okhttpClient.newBuilder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    val fromWebsite = runCatching {
        quickClient.newCall(Request.Builder().url(UPDATE_JSON_URL).build()).execute()
            .use { response ->
                if (!response.isSuccessful) return@runCatching null
                parseUpdateJson(response.body.string())
            }
    }.getOrNull()
    val stable = if (fromWebsite != null &&
        fromWebsite.versionCode > 0 &&
        fromWebsite.downloadUrl.isNotEmpty()
    ) {
        fromWebsite
    } else {
        // 回退到 GitHub Releases（只取正式版）。
        checkNewVersionFromGitHub()
    }

    if (!allowBuild) return stable

    // 开关打开时再查构建版，并与正式版比较版本号取较新者。
    return pickNewerVersion(stable, checkBuildVersionFromGitHub())
}

/**
 * 从 GitHub Releases API 拉取最新正式版信息，并将 APK asset 映射到官网 CDN。
 *
 * @return 最新版本信息；网络失败或无 release 时返回默认空值
 */
private fun checkNewVersionFromGitHub(): LatestVersionInfo {
    val defaultValue = LatestVersionInfo()
    runCatching {
        radioApp.okhttpClient.newCall(Request.Builder().url(RELEASES_LATEST_URL).build()).execute()
            .use { response ->
                if (!response.isSuccessful) return defaultValue
                return parseLatestVersion(response.body.string())
            }
    }
    return defaultValue
}

/**
 * 从 GitHub Releases 列表拉取最新构建版（build-* prerelease）。
 * 构建版 APK 不在官网 CDN 上，下载地址直接使用 GitHub Release asset 的 browser_download_url。
 */
private fun checkBuildVersionFromGitHub(): LatestVersionInfo {
    val defaultValue = LatestVersionInfo()
    runCatching {
        radioApp.okhttpClient.newCall(Request.Builder().url(RELEASES_URL).build()).execute()
            .use { response ->
                if (!response.isSuccessful) return defaultValue
                return parseLatestBuildVersion(response.body.string())
            }
    }
    return defaultValue
}

/**
 * 在两个更新信息中取版本号更新者（版本号无法比较时退回 versionCode）。
 * 任一方没有下载地址时，返回另一方。
 */
internal fun pickNewerVersion(a: LatestVersionInfo, b: LatestVersionInfo): LatestVersionInfo {
    if (a.downloadUrl.isEmpty()) return b
    if (b.downloadUrl.isEmpty()) return a
    val compared = compareVersionNames(b.versionName, a.versionName)
    return when {
        compared != null -> if (compared > 0) b else a
        b.versionCode > a.versionCode -> b
        else -> a
    }
}

/**
 * 解析官网 update.json（单个 JSON 对象，字段与 [LatestVersionInfo] 一一对应）。
 *
 * 字段缺失或非法 JSON 时返回空 [LatestVersionInfo]，由调用方据此触发 GitHub 回退。
 */
internal fun parseUpdateJson(body: String): LatestVersionInfo = runCatching {
    val obj = org.json.JSONObject(body)
    LatestVersionInfo(
        versionCode = obj.optInt("versionCode", 0),
        versionName = obj.optString("versionName"),
        downloadUrl = obj.optString("downloadUrl"),
        changelog = obj.optString("changelog"),
        sha256 = obj.optString("sha256"),
        source = UpdateSource.WEBSITE,
    )
}.getOrDefault(LatestVersionInfo())

/**
 * 将 GitHub Releases API 响应转换为正式版更新信息。
 *
 * 同时兼容 release 列表与单个 release 对象（/releases/latest）。
 * draft、build-* 构建版一律跳过，避免构建版出现在正式版更新中。
 */
internal fun parseLatestVersion(body: String): LatestVersionInfo {
    return runCatching {
        val trimmed = body.trim()
        if (trimmed.startsWith("[")) {
            val releases = org.json.JSONArray(trimmed)
            for (i in 0 until releases.length()) {
                val candidate = releases.getJSONObject(i)
                if (candidate.optBoolean("draft", false)) continue
                if (candidate.optString("tag_name").startsWith(BUILD_RELEASE_TAG_PREFIX)) continue
                return@runCatching parseLatestRelease(candidate, isBuild = false)
            }
            LatestVersionInfo()
        } else {
            val release = org.json.JSONObject(trimmed)
            if (release.optBoolean("draft", false) ||
                release.optString("tag_name").startsWith(BUILD_RELEASE_TAG_PREFIX)
            ) {
                LatestVersionInfo()
            } else {
                parseLatestRelease(release, isBuild = false)
            }
        }
    }.getOrDefault(LatestVersionInfo())
}

/**
 * 将 GitHub Releases 列表转换为最新构建版更新信息。
 *
 * 只接受 prerelease 且 tag 为 `build-<4 段数字版本号>` 的 Release，
 * 多个候选时按版本号取最高（基础版本号变化后旧构建版不会压过新版本）。
 */
internal fun parseLatestBuildVersion(body: String): LatestVersionInfo = runCatching {
    val releases = org.json.JSONArray(body)
    var best = LatestVersionInfo()
    for (i in 0 until releases.length()) {
        val candidate = releases.getJSONObject(i)
        if (candidate.optBoolean("draft", false)) continue
        if (!candidate.optBoolean("prerelease", false)) continue
        val tag = candidate.optString("tag_name")
        if (!tag.startsWith(BUILD_RELEASE_TAG_PREFIX)) continue
        val versionName = tag.removePrefix(BUILD_RELEASE_TAG_PREFIX)
        if (!isBuildVersionName(versionName)) continue
        val info = parseLatestRelease(candidate, isBuild = true)
        if (info.downloadUrl.isEmpty()) continue
        if (best.versionName.isEmpty() || isNewerVersion(info.versionName, best.versionName)) {
            best = info
        }
    }
    best
}.getOrDefault(LatestVersionInfo())

/** 构建版版本号必须是 4 段纯数字（major.minor.patch.build）。 */
private fun isBuildVersionName(name: String): Boolean {
    val parts = name.split(".")
    return parts.size == 4 && parts.all { part ->
        part.isNotEmpty() && part.all { it.isDigit() } && part.toIntOrNull() != null
    }
}

/**
 * 从单个 GitHub release 对象提取更新信息。
 *
 * @param isBuild 构建版使用 build-* tag 去掉前缀作为 versionName，并直接使用 GitHub asset 下载地址；
 *        正式版保持原行为，把 asset 文件映射到官网 CDN。
 */
private fun parseLatestRelease(
    release: org.json.JSONObject,
    isBuild: Boolean,
): LatestVersionInfo {
    val tag = release.optString("tag_name")
    val versionName = if (isBuild) tag.removePrefix(BUILD_RELEASE_TAG_PREFIX) else tag.removePrefix("v")
    val changelog = release.optString("body")
    val assets = release.optJSONArray("assets") ?: return LatestVersionInfo()
    var apkFileName = ""
    var assetDownloadUrl = ""
    for (i in 0 until assets.length()) {
        val name = assets.getJSONObject(i).optString("name")
        if (name.endsWith(".apk", ignoreCase = true)) {
            apkFileName = name
            assetDownloadUrl = assets.getJSONObject(i).optString("browser_download_url")
            break
        }
    }

    val downloadUrl = when {
        isBuild -> assetDownloadUrl.takeIf { isAllowedUpdateUrl(it) }.orEmpty()
        apkFileName.isEmpty() -> ""
        else -> buildCdnApkUrl(apkFileName)
    }
    var versionCode = Regex("Version:\\s*\\S+\\s*\\((\\d+)\\)")
        .find(changelog)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    if (versionCode == 0 && apkFileName.isNotEmpty()) {
        versionCode = Regex("_(\\d+)(?:-release)?\\.apk$", RegexOption.IGNORE_CASE)
            .find(apkFileName)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }

    // GitHub Release 正文里若写了 SHA256，就拿来用；没有则只做签名/包名校验。
    val sha256 = Regex("(?i)SHA-?256\\s*[:=]?\\s*([0-9a-f]{64})")
        .find(changelog)
        ?.groupValues
        ?.get(1)
        .orEmpty()

    return LatestVersionInfo(
        versionCode = versionCode,
        versionName = versionName,
        downloadUrl = downloadUrl,
        changelog = changelog,
        sha256 = sha256,
        source = UpdateSource.GITHUB,
        isBuildVersion = isBuild,
    )
}

internal fun buildCdnApkUrl(apkFileName: String): String = HttpUrl.Builder()
    .scheme("https")
    .host(APK_CDN_HOST)
    .addPathSegment("release")
    .addPathSegment(apkFileName)
    .build()
    .toString()

/**
 * 下载 APK 到指定文件，回调下载进度。
 *
 * @param url 下载地址（官网 CloudFront 分发地址）
 * @param destFile 目标文件（通常位于 cacheDir，由 FileProvider 共享）
 * @param onProgress 进度回调，参数为 0-100 的整数；在 IO 线程触发
 * @return 下载成功返回 true，失败返回 false
 */
fun downloadApk(url: String, destFile: File, onProgress: (Int) -> Unit): Boolean {
    if (!isAllowedUpdateUrl(url)) return false
    val partialFile = File(destFile.parentFile, "${destFile.name}.part")
    val success = runCatching {
        radioApp.okhttpClient.newCall(Request.Builder().url(url).build()).execute()
            .use { response ->
                val body = response.body
                if (!response.isSuccessful || body == null || !isAllowedUpdateResponseUrl(response.request.url)) {
                    false
                } else {
                    val totalBytes = body.contentLength()
                    destFile.parentFile?.mkdirs()
                    partialFile.delete()
                    var lastReported = -1
                    body.byteStream().use { input ->
                        partialFile.outputStream().use { output ->
                            val buffer = ByteArray(8 * 1024)
                            var readBytes = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                readBytes += read
                                if (totalBytes > 0) {
                                    val progress = (readBytes * 100 / totalBytes).toInt().coerceIn(0, 100)
                                    if (progress != lastReported) {
                                        lastReported = progress
                                        onProgress(progress)
                                    }
                                }
                            }
                        }
                    }
                    partialFile.length() > 0L &&
                        (!destFile.exists() || destFile.delete()) &&
                        partialFile.renameTo(destFile)
                }
            }
    }.getOrDefault(false)
    if (!success) partialFile.delete()
    return success
}
