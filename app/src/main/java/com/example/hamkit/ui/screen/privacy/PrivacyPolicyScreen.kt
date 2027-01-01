package com.example.hamkit.ui.screen.privacy

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.hamkit.R
import com.example.hamkit.ui.LocalUiMode
import com.example.hamkit.ui.UiMode
import com.example.hamkit.ui.theme.MiuixMaterialColorBridgeTheme
import com.example.hamkit.ui.theme.isInDarkTheme

/**
 * 离线隐私政策页。
 *
 * 不依赖网络、不启用 JavaScript；内容随 APK 一起发布，保证首启同意时也能阅读全文。
 */
/** 支持的协议文档（离线 assets）。 */
enum class PrivacyDocument(val zhAsset: String, val enAsset: String) {
    PRIVACY_POLICY("privacy_policy_zh.html", "privacy_policy_en.html"),
    USER_AGREEMENT("user_agreement_zh.html", "user_agreement_en.html"),
}

@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit,
    document: PrivacyDocument = PrivacyDocument.PRIVACY_POLICY,
) {
    BackHandler(onBack = onBack)
    var current by remember(document) { mutableStateOf(document) }
    val context = LocalContext.current
    val isDark = isInDarkTheme()
    val html = remember(context, current, isDark) {
        val raw = PrivacyPolicyAssets.load(context, current)
        // WebView 的 prefers-color-scheme 跟随系统而非 App 内主题设置，
        // 这里按 App 当前深色状态显式点亮文档里的深色 CSS 规则。
        if (isDark) raw.replace("@media (prefers-color-scheme: dark)", "@media all") else raw
    }

    val body: @Composable () -> Unit = {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
        Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                    )
                }
                Text(
                    text = stringResource(
                        when (current) {
                            PrivacyDocument.PRIVACY_POLICY -> R.string.privacy_policy_title
                            else -> R.string.user_agreement_title
                        },
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(48.dp))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PolicyTab(
                    text = stringResource(R.string.privacy_policy_title),
                    selected = current == PrivacyDocument.PRIVACY_POLICY,
                    onClick = { current = PrivacyDocument.PRIVACY_POLICY },
                    modifier = Modifier.weight(1f),
                )
                PolicyTab(
                    text = stringResource(R.string.user_agreement_title),
                    selected = current == PrivacyDocument.USER_AGREEMENT,
                    onClick = { current = PrivacyDocument.USER_AGREEMENT },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))

            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.domStorageEnabled = false
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView,
                                request: WebResourceRequest,
                            ): Boolean {
                                val target = request.url.toString()
                                if (target.startsWith("http://") ||
                                    target.startsWith("https://") ||
                                    target.startsWith("mailto:")
                                ) {
                                    runCatching {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                                    }
                                    return true
                                }
                                return false
                            }
                        }
                    }
                },
                update = { view ->
                    view.setBackgroundColor(
                        if (isDark) Color.rgb(13, 17, 23) else Color.rgb(255, 255, 255),
                    )
                    if (view.tag != html) {
                        view.tag = html
                        view.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
                    }
                },
            )
        }
        }
    }

    // Miuix UI 模式下 MiuixTheme 不提供 MaterialTheme.colorScheme，本页用的
    // Material3 组件（Surface/TextButton/排版）会回落到默认浅色方案。桥接一层
    // 与 App 主题一致的 Material 配色（动态取色/暗色/AMOLED 均跟随设置）。
    if (LocalUiMode.current == UiMode.Miuix) {
        MiuixMaterialColorBridgeTheme { body() }
    } else {
        body()
    }
}

@Composable
private fun PolicyTab(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.height(36.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) colorScheme.primary else colorScheme.surfaceVariant,
        contentColor = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            )
        }
    }
}

private object PrivacyPolicyAssets {

    fun load(context: android.content.Context, document: PrivacyDocument): String {
        val language = context.resources.configuration.locales[0].language
        val preferred = if (language.startsWith("zh")) document.zhAsset else document.enAsset
        return runCatching {
            context.assets.open(preferred).bufferedReader().use { it.readText() }
        }.getOrElse {
            context.assets.open(document.zhAsset).bufferedReader().use { it.readText() }
        }
    }
}
