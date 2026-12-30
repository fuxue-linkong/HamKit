package com.example.hamkit.ui.cw

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hamkit.R
import com.example.hamkit.ui.theme.LocalCardAlpha
import com.example.hamkit.ui.theme.Radii
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 编码表与编解码函数改为 internal：Material 版（MorseCodeScreenMaterial.kt）复用同一份，
// 避免把 Unicode 转码逻辑抄成两份而产生行为分叉。仅放宽可见性，实现一字未改。
internal val morseMap = mapOf(
    'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".",
    'F' to "..-.", 'G' to "--.", 'H' to "....", 'I' to "..", 'J' to ".---",
    'K' to "-.-", 'L' to ".-..", 'M' to "--", 'N' to "-.", 'O' to "---",
    'P' to ".--.", 'Q' to "--.-", 'R' to ".-.", 'S' to "...", 'T' to "-",
    'U' to "..-", 'V' to "...-", 'W' to ".--", 'X' to "-..-", 'Y' to "-.--",
    'Z' to "--..",
    '0' to "-----", '1' to ".----", '2' to "..---", '3' to "...--", '4' to "....-",
    '5' to ".....", '6' to "-....", '7' to "--...", '8' to "---..", '9' to "----."
)

internal val reverseMorseMap = morseMap.entries.associate { (k, v) -> v to k }

// 十六进制字符集：用于 Unicode 转码（中文等非摩斯字符走此路径）
internal val hexChars = "0123456789ABCDEF"

internal fun encode(text: String): String {
    return text.uppercase()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .joinToString(" / ") { word ->
            word.flatMap { ch ->
                if (ch in morseMap) {
                    // ASCII 字符直接编码
                    listOf(morseMap[ch]!!)
                } else if (ch.code <= 0x10FFFF) {
                    // 非摩斯字符（如中文）才走转义：转为 Unicode 十六进制后逐位编码，
                    // 用 U 前缀标识。表内字符（含 U 自身）已在上面直接编码，避免歧义。
                    val hex = Integer.toHexString(ch.code).uppercase()
                    listOf(morseMap['U']!!) + hex.map { morseMap[it]!! }
                } else {
                    // 超出 Unicode 范围的非法 Char，跳过
                    emptyList()
                }
            }.joinToString(" ")
        }
}

internal fun decode(morse: String): String {
    return morse.trim()
        .split("/")
        .joinToString(" ") { word ->
            val codes = word.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            val sb = StringBuilder()
            var i = 0
            while (i < codes.size) {
                if (codes[i] == morseMap['U'] && i + 1 < codes.size) {
                    // U 前缀：后续连续 hex 字符组成一个 Unicode 码点。
                    // 校验 hex 长度（≤6 位）与码点合法性，非法则按普通字符处理，不抛异常。
                    val hexBuilder = StringBuilder()
                    var j = i + 1
                    while (j < codes.size) {
                        val ch = reverseMorseMap[codes[j]]
                        if (ch != null && ch in hexChars) {
                            hexBuilder.append(ch)
                            j++
                        } else break
                    }
                    // hex 位数需为 UTF-16 码元/码点的合法范围（Char.code 最大 6 位十六进制）
                    val hexStr = hexBuilder.toString()
                    val codePoint = hexStr.toIntOrNull(16)
                    if (hexStr.isNotEmpty() && hexStr.length <= 6 &&
                        codePoint != null && Character.isValidCodePoint(codePoint) &&
                        codePoint <= 0x10FFFF && !(codePoint in 0xD800..0xDFFF)
                    ) {
                        sb.appendCodePoint(codePoint)
                        i = j
                    } else {
                        // 非法或无 hex：把 U 按普通字符还原，后续 hex 组照常逐个解码
                        sb.append('U')
                        i++
                    }
                } else {
                    reverseMorseMap[codes[i]]?.let { sb.append(it) }
                    i++
                }
            }
            sb.toString()
        }
        .trim()
}

/**
 * 摩斯电码编解码页的 Miuix（MIUI）风格实现。
 *
 * 顶部一张卡片承载「方向切换 → 输入 → 执行 → 结果（带复制）」，
 * 下方对照表按字母 / 数字分组用胶囊标签展示。Material 版在 MorseCodeScreenMaterial.kt。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MorseCodeScreenMiuix(
    bgPage: Color,
    bgCard: Color,
    primaryColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    contentPadding: PaddingValues
) {
    // mode = true 表示「文本 → 电码」编码方向
    var mode by remember { mutableStateOf(true) }
    var input by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── 编解码卡片 ──
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.defaultColors(
                    color = MiuixTheme.colorScheme.surface.copy(alpha = LocalCardAlpha.current),
                    contentColor = textPrimary
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 方向切换：选中项主色填充，另一项用次级底色
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MorseModeButtonMiuix(
                            label = stringResource(R.string.morsecode_encode),
                            selected = mode,
                            onClick = { mode = true; input = ""; output = "" },
                            modifier = Modifier.weight(1f)
                        )
                        MorseModeButtonMiuix(
                            label = stringResource(R.string.morsecode_decode),
                            selected = !mode,
                            onClick = { mode = false; input = ""; output = "" },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    TextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = if (mode) {
                            stringResource(R.string.morsecode_input_hint_text)
                        } else {
                            stringResource(R.string.morsecode_input_hint_morse)
                        },
                        trailingIcon = {
                            if (input.isNotEmpty()) {
                                IconButton(onClick = { input = ""; output = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = stringResource(R.string.cw_codec_clear),
                                        tint = textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (mode) KeyboardType.Text else KeyboardType.Ascii
                        ),
                        singleLine = false,
                        maxLines = 5
                    )

                    Text(
                        text = stringResource(R.string.morsecode_support_hint),
                        color = textSecondary,
                        fontSize = 12.sp
                    )

                    Button(
                        onClick = {
                            if (input.isBlank()) {
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.morsecode_empty_input)
                                    )
                                }
                            } else {
                                output = if (mode) encode(input) else decode(input)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        colors = ButtonDefaults.buttonColorsPrimary()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (mode) {
                                stringResource(R.string.morsecode_encode)
                            } else {
                                stringResource(R.string.morsecode_decode)
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // 转换结果：有结果才展示复制按钮，空态给出占位提示
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.cw_codec_result),
                            style = MiuixTheme.textStyles.footnote2,
                            color = textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        if (output.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    val clipboard =
                                        context.getSystemService(Context.CLIPBOARD_SERVICE)
                                            as ClipboardManager
                                    val clip = ClipData.newPlainText("morse_code", output)
                                    clipboard.setPrimaryClip(clip)
                                    Toast
                                        .makeText(
                                            context,
                                            context.getString(R.string.morsecode_copied),
                                            Toast.LENGTH_SHORT
                                        )
                                        .show()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = stringResource(R.string.morsecode_copy),
                                    tint = primaryColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(Radii.Control),
                        color = MiuixTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = output.ifEmpty { stringResource(R.string.cw_codec_result_empty) },
                            color = if (output.isEmpty()) textSecondary else textPrimary,
                            fontFamily = if (output.isEmpty()) FontFamily.Default else FontFamily.Monospace,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // ── 对照表：字母 / 数字分组 ──
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.defaultColors(
                    color = MiuixTheme.colorScheme.surface.copy(alpha = LocalCardAlpha.current),
                    contentColor = textPrimary
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.morsecode_reference_table),
                        color = textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = stringResource(R.string.letters),
                        style = MiuixTheme.textStyles.footnote2,
                        color = textSecondary
                    )
                    MorseReferenceFlow(
                        entries = morseMap.filterKeys { it in 'A'..'Z' }.entries.toList(),
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        chipColor = MiuixTheme.colorScheme.surfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.numbers),
                        style = MiuixTheme.textStyles.footnote2,
                        color = textSecondary
                    )
                    MorseReferenceFlow(
                        entries = morseMap.filterKeys { it in '0'..'9' }.entries.toList(),
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        chipColor = MiuixTheme.colorScheme.surfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
        SnackbarHost(
            state = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(contentPadding)
        )
    }
}

@Composable
private fun MorseModeButtonMiuix(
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
        Text(label, fontSize = 13.sp, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MorseReferenceFlow(
    entries: List<Map.Entry<Char, String>>,
    textPrimary: Color,
    textSecondary: Color,
    chipColor: Color
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        entries.forEach { (char, code) ->
            Surface(
                shape = RoundedCornerShape(Radii.Badge),
                color = chipColor
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = char.toString(),
                        color = textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = code,
                        color = textSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
