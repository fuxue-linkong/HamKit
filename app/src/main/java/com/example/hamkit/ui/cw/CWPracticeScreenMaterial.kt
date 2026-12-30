package com.example.hamkit.ui.cw

import androidx.compose.foundation.background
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hamkit.R
import com.example.hamkit.ui.component.material.SegmentedColumn
import com.example.hamkit.ui.component.material.SegmentedListItem
import com.example.hamkit.ui.theme.Radii

/**
 * CW 练习主菜单的 Material（Material 3）风格实现。
 *
 * 顶部练习统计卡 + 三个入口（自由练习 / 教程练习 / 摩斯电码编解码），
 * 与 Miuix 版数据、顺序、回调一一对应；入口用分段列表承载，带前导图标与箭头。
 */
@Composable
fun CWPracticeScreenMaterial(
    onFreePracticeClick: () -> Unit,
    onTutorialClick: () -> Unit,
    onMorseCodeClick: () -> Unit,
    contentPadding: PaddingValues,
    totalPracticeMinutes: Int = 0,
    averageAccuracy: Float = 0f,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CwStatsCardMaterial(
                totalPracticeMinutes = totalPracticeMinutes,
                averageAccuracy = averageAccuracy
            )
        }
        item {
            Text(
                text = stringResource(R.string.cw_section_practice),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
        }
        item {
            SegmentedColumn(
                content = listOf(
                    {
                        CwEntryItem(
                            icon = Icons.Rounded.Keyboard,
                            title = stringResource(R.string.free_practice),
                            description = stringResource(R.string.free_practice_desc),
                            onClick = onFreePracticeClick,
                        )
                    },
                    {
                        CwEntryItem(
                            icon = Icons.Rounded.School,
                            title = stringResource(R.string.tutorial_practice),
                            description = stringResource(R.string.tutorial_practice_desc),
                            onClick = onTutorialClick,
                        )
                    },
                    {
                        CwEntryItem(
                            icon = Icons.Rounded.Translate,
                            title = stringResource(R.string.morsecode_codec),
                            description = stringResource(R.string.morsecode_codec_desc),
                            onClick = onMorseCodeClick,
                        )
                    },
                ),
            )
        }
    }
}

@Composable
private fun CwStatsCardMaterial(
    totalPracticeMinutes: Int,
    averageAccuracy: Float
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatColumnMaterial(
                value = stringResource(R.string.cw_minutes_value, totalPracticeMinutes),
                label = stringResource(R.string.total_practice_time),
                modifier = Modifier.weight(1f)
            )
            StatColumnMaterial(
                value = "${averageAccuracy.toInt()}%",
                label = stringResource(R.string.cw_average_accuracy),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatColumnMaterial(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

/** 一个入口项：前导图标 + 粗体标题 + 描述 + 箭头。 */
@Composable
private fun CwEntryItem(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(Radii.Control))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
        },
        trailingContent = {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        headlineContent = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        supportingContent = {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    )
}
