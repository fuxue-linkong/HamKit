package com.example.hamkit.ui.cw

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hamkit.R
import com.example.hamkit.ui.theme.LocalCardAlpha
import com.example.hamkit.ui.theme.Radii
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Miuix（MIUI）风格实现：CW 练习主菜单。 */
@Composable
fun CWPracticeScreenMiuix(
    onFreePracticeClick: () -> Unit,
    onTutorialClick: () -> Unit,
    onMorseCodeClick: () -> Unit,
    contentPadding: PaddingValues,
    totalPracticeMinutes: Int = 0,
    averageAccuracy: Float = 0f
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CwStatsCard(
                totalPracticeMinutes = totalPracticeMinutes,
                averageAccuracy = averageAccuracy
            )
        }
        item {
            Text(
                text = stringResource(R.string.cw_section_practice),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceSecondary,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
        }
        item {
            CWPracticeListItem(
                icon = Icons.Rounded.Keyboard,
                title = stringResource(R.string.free_practice),
                description = stringResource(R.string.free_practice_desc),
                onClick = onFreePracticeClick
            )
        }
        item {
            CWPracticeListItem(
                icon = Icons.Rounded.School,
                title = stringResource(R.string.tutorial_practice),
                description = stringResource(R.string.tutorial_practice_desc),
                onClick = onTutorialClick
            )
        }
        item {
            CWPracticeListItem(
                icon = Icons.Rounded.Translate,
                title = stringResource(R.string.morsecode_codec),
                description = stringResource(R.string.morsecode_codec_desc),
                onClick = onMorseCodeClick
            )
        }
    }
}

/** 顶部练习统计卡：复用 ViewModel 已有的累计时长与平均准确率。 */
@Composable
private fun CwStatsCard(
    totalPracticeMinutes: Int,
    averageAccuracy: Float
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.primaryContainer.copy(alpha = LocalCardAlpha.current),
            contentColor = MiuixTheme.colorScheme.onPrimaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatColumn(
                value = stringResource(R.string.cw_minutes_value, totalPracticeMinutes),
                label = stringResource(R.string.total_practice_time),
                modifier = Modifier.weight(1f)
            )
            StatColumn(
                value = "${averageAccuracy.toInt()}%",
                label = stringResource(R.string.cw_average_accuracy),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatColumn(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MiuixTheme.textStyles.title2,
            fontWeight = FontWeight.Bold,
            color = MiuixTheme.colorScheme.onPrimaryContainer
        )
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun CWPracticeListItem(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surface.copy(alpha = LocalCardAlpha.current),
            contentColor = MiuixTheme.colorScheme.onSurface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(Radii.Control))
                    .background(MiuixTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MiuixTheme.textStyles.title4,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
