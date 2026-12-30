package com.example.hamkit.ui.cw

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hamkit.R
import com.example.hamkit.data.cw.CWSettings
import com.example.hamkit.data.cw.PlayMode
import kotlin.math.roundToInt

/**
 * 自由练习设置页的 Material（Material 3）风格实现。
 *
 * 与 Miuix 版 [FreePracticeSettingsScreenMiuix] 逐项对应：
 * 每个设置项一张卡片（标题 + 当前值在顶行左右对齐，控件在下方）；
 * 字符集改为四选一按钮（字母 / 数字 / 符号 / 自定义），修复原版只读显示枚举名的问题。
 * 取值区间、步进与回写逻辑和 Miuix 版完全一致，两套风格共享同一份设置。
 */
@Composable
fun FreePracticeSettingsScreenMaterial(
    settings: CWSettings,
    onSettingsChange: (CWSettings) -> Unit,
    onStartPractice: () -> Unit,
    contentPadding: PaddingValues
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CwSettingsCard(
                title = stringResource(R.string.wpm),
                value = "${settings.wpm} WPM"
            ) {
                Slider(
                    value = settings.wpm.toFloat(),
                    onValueChange = { onSettingsChange(settings.copy(wpm = it.roundToInt())) },
                    valueRange = 5f..50f,
                    steps = 44,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            CwSettingsCard(
                title = stringResource(R.string.frequency),
                value = "${settings.frequency} Hz"
            ) {
                Slider(
                    value = settings.frequency.toFloat(),
                    onValueChange = { onSettingsChange(settings.copy(frequency = it.roundToInt())) },
                    valueRange = 400f..800f,
                    steps = 399,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            CwSettingsCard(
                title = stringResource(R.string.character_set),
                value = characterSetLabel(settings.characterSet)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    characterSetOptions.forEach { option ->
                        val selected = settings.characterSet == option
                        val label: @Composable () -> Unit = {
                            Text(
                                text = characterSetLabel(option),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (selected) {
                            Button(
                                onClick = {},
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 2.dp)
                            ) { label() }
                        } else {
                            OutlinedButton(
                                onClick = { onSettingsChange(settings.copy(characterSet = option)) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 2.dp)
                            ) { label() }
                        }
                    }
                }
            }
        }

        item {
            CwSettingsCard(
                title = stringResource(R.string.practice_length),
                value = "${settings.practiceLength} ${stringResource(R.string.char_count)}"
            ) {
                Slider(
                    value = settings.practiceLength.toFloat(),
                    onValueChange = { onSettingsChange(settings.copy(practiceLength = it.roundToInt())) },
                    valueRange = 10f..500f,
                    steps = 48,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            CwSettingsCard(
                title = stringResource(R.string.practice_duration),
                value = "${settings.practiceDuration} ${stringResource(R.string.minutes)}"
            ) {
                Slider(
                    value = settings.practiceDuration.toFloat(),
                    onValueChange = { onSettingsChange(settings.copy(practiceDuration = it.roundToInt())) },
                    valueRange = 1f..30f,
                    steps = 28,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            CwSettingsCard(
                title = stringResource(R.string.play_mode),
                value = stringResource(
                    if (settings.playMode == PlayMode.CONTINUOUS) R.string.continuous else R.string.interval
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (settings.playMode == PlayMode.CONTINUOUS) {
                        Button(
                            onClick = {},
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.continuous))
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onSettingsChange(settings.copy(playMode = PlayMode.CONTINUOUS)) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.continuous))
                        }
                    }
                    if (settings.playMode == PlayMode.INTERVAL) {
                        Button(
                            onClick = {},
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.interval))
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onSettingsChange(settings.copy(playMode = PlayMode.INTERVAL)) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.interval))
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onStartPractice,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = stringResource(R.string.start_practice),
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/** 设置分区卡片：顶行标题 + 当前值左右对齐，下方承载控件。 */
@Composable
private fun CwSettingsCard(
    title: String,
    value: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}
