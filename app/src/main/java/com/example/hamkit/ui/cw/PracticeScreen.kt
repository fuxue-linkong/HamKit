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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hamkit.R
import com.example.hamkit.ui.theme.LocalCardAlpha
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * CW 练习页的 Miuix（MIUI）风格实现。
 *
 * 由 [CWPracticeRouteScreen] 按界面风格分发调用；Material 模式下走同包的
 * PracticeScreenMaterial（参数列表与本函数完全一致，行为等价）。
 *
 * 页面结构：教程信息（仅教程模式）→ 原文卡片 → 摩斯电码卡片 → 生成文本 → 听抄输入 →
 * 播放控制 → 检查结果 → 成绩卡片（点击检查后且输入未被修改时才显示）。
 */
@Composable
fun PracticeScreenMiuix(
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
        // 教程模式：课程标题 + 当前课时信息（自由练习由顶栏标题承担，不再重复大标题）
        if (isTutorialMode && (courseTitle.isNotEmpty() || lessonInfo.isNotEmpty())) {
            item {
                Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                    if (courseTitle.isNotEmpty()) {
                        Text(
                            text = courseTitle,
                            style = MiuixTheme.textStyles.title1,
                            fontWeight = FontWeight.Bold,
                            color = MiuixTheme.colorScheme.onSurface
                        )
                    }
                    if (lessonInfo.isNotEmpty()) {
                        Text(
                            text = lessonInfo,
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        // ── 原文 ──
        item {
            PracticeCardMiuix {
                Text(
                    text = stringResource(R.string.original_text),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary
                )
                if (isTutorialMode && currentText.isEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        InfiniteProgressIndicator(modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(R.string.cw_loading),
                            style = MiuixTheme.textStyles.body1,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Text(
                        text = currentText.ifEmpty {
                            stringResource(if (isTutorialMode) R.string.cw_loading else R.string.cw_free_empty_hint)
                        },
                        style = MiuixTheme.textStyles.body1,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 22.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }

        // ── 摩斯电码 ──
        item {
            PracticeCardMiuix {
                Text(
                    text = stringResource(R.string.morse_code),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary
                )
                if (isTutorialMode && morseCode.isEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        InfiniteProgressIndicator(modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(R.string.cw_loading),
                            style = MiuixTheme.textStyles.body2,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                } else {
                    Text(
                        text = morseCode.ifEmpty {
                            stringResource(if (isTutorialMode) R.string.cw_loading else R.string.cw_morse_empty_hint)
                        },
                        style = MiuixTheme.textStyles.body2,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.5.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }

        // ── 生成文本：教程模式内容由课程决定，不提供手动生成 ──
        if (!isTutorialMode) {
            item {
                Button(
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
                TextField(
                    value = userInput,
                    onValueChange = onUserInputChange,
                    label = stringResource(R.string.input_what_you_hear),
                    enabled = !isPlaying,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4
                )
                if (currentText.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.cw_input_progress, userInput.length, currentText.length),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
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
                        InfiniteProgressIndicator(modifier = Modifier.size(14.dp))
                        Text(
                            text = stringResource(if (isPaused) R.string.cw_paused else R.string.cw_playing),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceSecondary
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
                            enabled = currentText.isNotEmpty(),
                            colors = ButtonDefaults.buttonColorsPrimary()
                        ) {
                            Text(stringResource(R.string.start_practice))
                        }
                    } else {
                        Button(
                            onClick = if (isPaused) onResumePractice else onPausePractice,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColorsPrimary()
                        ) {
                            Text(
                                stringResource(
                                    if (isPaused) R.string.resume_practice else R.string.pause_practice
                                )
                            )
                        }
                        Button(
                            onClick = onStopPractice,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.stop_practice))
                        }
                    }
                }
            }
        }

        // ── 检查结果：必须有输入、有原文且未在播放 ──
        item {
            Button(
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
                    colors = CardDefaults.defaultColors(
                        color = MiuixTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.cw_result_title),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${accuracy.toInt()}%",
                            style = MiuixTheme.textStyles.title1,
                            fontWeight = FontWeight.Bold,
                            color = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        LinearProgressIndicator(
                            progress = accuracy / 100f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            colors = ProgressIndicatorDefaults.progressIndicatorColors(
                                foregroundColor = MiuixTheme.colorScheme.primary,
                                backgroundColor = MiuixTheme.colorScheme.surfaceVariant
                            )
                        )
                        if (isTutorialMode) {
                            val passed = accuracy >= 80f
                            Text(
                                text = stringResource(
                                    if (passed) R.string.cw_result_pass else R.string.cw_result_keep_going
                                ),
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                            if (passed) {
                                if (isLastLesson) {
                                    Text(
                                        text = stringResource(R.string.cw_course_all_done),
                                        style = MiuixTheme.textStyles.body1,
                                        fontWeight = FontWeight.Bold,
                                        color = MiuixTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 10.dp)
                                    )
                                } else {
                                    Button(
                                        onClick = onNextLesson,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp),
                                        colors = ButtonDefaults.buttonColorsPrimary()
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
private fun PracticeCardMiuix(
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surface.copy(alpha = LocalCardAlpha.current),
            contentColor = MiuixTheme.colorScheme.onSurface
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            content()
        }
    }
}
