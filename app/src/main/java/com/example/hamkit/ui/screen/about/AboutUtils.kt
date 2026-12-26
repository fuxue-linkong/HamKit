package com.example.hamkit.ui.screen.about

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

@Immutable
data class LinkInfo(
    val fullText: String,
    val url: String
)

/**
 * 贡献者圆形头像：GitHub 头像加载成功前/失败时露出首字母兜底，
 * 避免网络不可达时行内留一块空白。兜底配色由调用方按本主题语义色传入。
 */
@Composable
fun ContributorAvatar(
    githubId: String,
    name: String,
    modifier: Modifier = Modifier,
    fallbackBackground: Color,
    fallbackTextColor: Color,
) {
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(fallbackBackground),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = (name.firstOrNull() ?: githubId.firstOrNull() ?: '?').uppercase(),
            color = fallbackTextColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
        AsyncImage(
            model = "https://github.com/$githubId.png",
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
