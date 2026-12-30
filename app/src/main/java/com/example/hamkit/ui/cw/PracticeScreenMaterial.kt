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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hamkit.R

/**
 * CW 练习页的 Material（Material 3）风格实现。
 *
 * 与 Miuix 版 [PracticeScreenMiuix] 逐项对应：教程信息、原文、摩斯电码、生成文本、
 * 听抄输入、播放控制、检查结果、成绩卡片（点击检查后才显示；教程末课不再显示「下一课」）。
 * 全部状态来自调用方，本函数自身不持有状态，回调原样透传。
 */
@Composable
fun PracticeScreenMaterial(
    currentText: String,
    morseCode: String,
    userInput: String,
    isPlaying: Boolean,
    isPaused: Boolean,
    accuracy: Float,
    courseTitle: String = "",
    lessonInfo: String = "",
    isTutorialMode: Boolean = false,
    hasResult: Boolean = false,
    isLastLesson: Boolean = false,
    onUserInputChange: (String) -> Unit,
    onGenerateText: () -> Unit,
    onStartPractice: () -> Unit,
    onPausePractice: () -> Unit,
    onResumePractice: () -> Unit,
    onStopPractice: () -> Unit,
    onCheckResults: () -> Unit,
    onNextLesson: () -> Unit = {},
    contentPadding: PaddingValues
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 教程模式：课程标题 + 当前课时信息；自由练习由顶栏标题承担
        if (isTutorialMode && (courseTitle.isNotEmpty() || lessonInfo.isNotEmpty())) {
            item {
                Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                    if (courseTitle.isNotEmpty()) {
                        Text(
                            text = courseTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (lessonInfo.isNotEmpty()) {
                        Text(
                            text = lessonInfo,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }

        // ── 原文 ──
        item {
            PracticeCardMaterial {
                Text(
                    text = stringResource(R.string.original_text),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isTutorialMode && currentText.isEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.cw_loading),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Text(
                        text = currentText.ifEmpty {
                            stringResource(if (isTutorialMode) R.string.cw_loading else R.string.cw_free_empty_hint)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 26.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }

        // ── 摩斯电码（等宽字体）──
        item {
            PracticeCardMaterial {
                Text(
                    text = stringResource(R.string.morse_code),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isTutorialMode && morseCode.isEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.cw_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Text(
                        text = morseCode.ifEmpty {
                            stringResource(if (isTutorialMode) R.string.cw_loading else R.string.cw_morse_empty_hint)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.5.sp,
                        lineHeight = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }

        // ── 生成文本：教程模式不提供手动生成 ──
        if (!isTutorialMode) {
            item {
                OutlinedButton(
                    onClick = onGenerateText,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isPlaying
                ) {
                    Text(
                        stringResource(
                            if (currentText.isEmpty()) R.string.generate_text else R.string.cw_generate_again
                        )
                    )
                }
            }
        }

        // ── 听抄输入 ──
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = userInput,
                    onValueChange = onUserInputChange,
                    label = { Text(stringResource(R.string.input_what_you_hear)) },
                    enabled = !isPlaying,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                if (currentText.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.cw_input_progress, userInput.length, currentText.length),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 12.dp, top = 6.dp)
                    )
                }
            }
        }

        // ── 播放控制 ──
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (isPlaying) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(if (isPaused) R.string.cw_paused else R.string.cw_playing),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isPlaying) {
                        Button(
                            onClick = onStartPractice,
                            modifier = Modifier.weight(1f),
                            enabled = currentText.isNotEmpty()
                        ) {
                            Text(stringResource(R.string.start_practice))
                        }
                    } else {
                        Button(
                            onClick = if (isPaused) onResumePractice else onPausePractice,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                stringResource(
                                    if (isPaused) R.string.resume_practice else R.string.pause_practice
                                )
                            )
                        }
                        OutlinedButton(
                            onClick = onStopPractice,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.stop_practice))
                        }
                    }
                }
            }
        }

        // ── 检查结果 ──
        item {
            OutlinedButton(
                onClick = onCheckResults,
                modifier = Modifier.fillMaxWidth(),
                enabled = userInput.isNotEmpty() && !isPlaying && currentText.isNotEmpty()
            ) {
                Text(stringResource(R.string.check_results))
            }
        }

        // ── 成绩卡片：点击「检查结果」后才显示 ──
        if (hasResult) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.cw_result_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${accuracy.toInt()}%",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        LinearProgressIndicator(
                            // accuracy 为 0~100 的百分数，进度条需要 0~1
                            progress = { accuracy / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        if (isTutorialMode) {
                            val passed = accuracy >= 80f
                            Text(
                                text = stringResource(
                                    if (passed) R.string.cw_result_pass else R.string.cw_result_keep_going
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                            if (passed) {
                                if (isLastLesson) {
                                    Text(
                                        text = stringResource(R.string.cw_course_all_done),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 10.dp)
                                    )
                                } else {
                                    Button(
                                        onClick = onNextLesson,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp)
                                    ) {
                                        Text(stringResource(R.string.next_lesson))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun PracticeCardMaterial(
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}
