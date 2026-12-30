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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hamkit.R
import com.example.hamkit.data.cw.CharacterSet
import com.example.hamkit.data.cw.CWSettings
import com.example.hamkit.data.cw.PlayMode
import com.example.hamkit.ui.theme.LocalCardAlpha
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

/** 字符集的中文显示名；Miuix / Material 两套实现共用，避免再出现 `LETTERS` 这类枚举名。 */
@Composable
internal fun characterSetLabel(set: CharacterSet): String = stringResource(
    when (set) {
        CharacterSet.LETTERS -> R.string.letters
        CharacterSet.NUMBERS -> R.string.numbers
        CharacterSet.SYMBOLS -> R.string.symbols
        CharacterSet.CUSTOM -> R.string.custom
    }
)

/** 字符集选项顺序（与枚举声明一致）。 */
internal val characterSetOptions: List<CharacterSet> = CharacterSet.values().toList()

/**
 * 自由练习设置页的 Miuix（MIUI）风格实现。
 *
 * 每个设置项一张卡片：标题 + 当前值在顶行左右对齐，控件在下方；
 * 字符集 / 播放模式改为可点选的分段按钮（原版字符集只显示枚举名、无法修改）。
 * Material 模式走同包的 FreePracticeSettingsScreenMaterial，参数与行为等价。
 */
@Composable
fun FreePracticeSettingsScreenMiuix(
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
            CwSettingCardMiuix(
                title = stringResource(R.string.wpm),
                value = "${settings.wpm} WPM"
            ) {
                Slider(
                    value = settings.wpm.toFloat(),
                    onValueChange = { onSettingsChange(settings.copy(wpm = it.roundToInt())) },
                    valueRange = 5f..50f,
                    steps = 44
                )
            }
        }

        item {
            CwSettingCardMiuix(
                title = stringResource(R.string.frequency),
                value = "${settings.frequency} Hz"
            ) {
                Slider(
                    value = settings.frequency.toFloat(),
                    onValueChange = { onSettingsChange(settings.copy(frequency = it.roundToInt())) },
                    valueRange = 400f..800f,
                    steps = 399
                )
            }
        }

        item {
            CwSettingCardMiuix(
                title = stringResource(R.string.character_set),
                value = characterSetLabel(settings.characterSet)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    characterSetOptions.forEach { option ->
                        val selected = settings.characterSet == option
                        Button(
                            onClick = {
                                if (!selected) onSettingsChange(settings.copy(characterSet = option))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            colors = if (selected) {
                                ButtonDefaults.buttonColorsPrimary()
                            } else {
                                ButtonDefaults.buttonColors(
                                    color = MiuixTheme.colorScheme.surfaceVariant,
                                    contentColor = MiuixTheme.colorScheme.onSurfaceSecondary
                                )
                            }
                        ) {
                            Text(
                                text = characterSetLabel(option),
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        item {
            CwSettingCardMiuix(
                title = stringResource(R.string.practice_length),
                value = "${settings.practiceLength} ${stringResource(R.string.char_count)}"
            ) {
                Slider(
                    value = settings.practiceLength.toFloat(),
                    onValueChange = { onSettingsChange(settings.copy(practiceLength = it.roundToInt())) },
                    valueRange = 10f..500f,
                    steps = 48
                )
            }
        }

        item {
            CwSettingCardMiuix(
                title = stringResource(R.string.practice_duration),
                value = "${settings.practiceDuration} ${stringResource(R.string.minutes)}"
            ) {
                Slider(
                    value = settings.practiceDuration.toFloat(),
                    onValueChange = { onSettingsChange(settings.copy(practiceDuration = it.roundToInt())) },
                    valueRange = 1f..30f,
                    steps = 28
                )
            }
        }

        item {
            CwSettingCardMiuix(
                title = stringResource(R.string.play_mode),
                value = stringResource(
                    if (settings.playMode == PlayMode.CONTINUOUS) R.string.continuous else R.string.interval
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlayModeOptionMiuix(
                        label = stringResource(R.string.continuous),
                        selected = settings.playMode == PlayMode.CONTINUOUS,
                        onClick = { onSettingsChange(settings.copy(playMode = PlayMode.CONTINUOUS)) },
                        modifier = Modifier.weight(1f)
                    )
                    PlayModeOptionMiuix(
                        label = stringResource(R.string.interval),
                        selected = settings.playMode == PlayMode.INTERVAL,
                        onClick = { onSettingsChange(settings.copy(playMode = PlayMode.INTERVAL)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onStartPractice,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColorsPrimary()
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

@Composable
private fun CwSettingCardMiuix(
    title: String,
    value: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surface.copy(alpha = LocalCardAlpha.current),
            contentColor = MiuixTheme.colorScheme.onSurface
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MiuixTheme.textStyles.title4,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = value,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun PlayModeOptionMiuix(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = { if (!selected) onClick() },
        modifier = modifier.height(40.dp),
        colors = if (selected) {
            ButtonDefaults.buttonColorsPrimary()
        } else {
            ButtonDefaults.buttonColors(
                color = MiuixTheme.colorScheme.surfaceVariant,
                contentColor = MiuixTheme.colorScheme.onSurfaceSecondary
            )
        }
    ) {
        Text(label, fontSize = 12.sp, maxLines = 1)
    }
}
