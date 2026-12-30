package com.example.hamkit.ui.cw

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hamkit.R
import com.example.hamkit.ui.component.material.SnackBarHost
import com.example.hamkit.ui.theme.Radii
import kotlinx.coroutines.launch

/**
 * 摩斯电码编解码页的 Material（Material 3）风格实现。
 *
 * 与 Miuix 版 [MorseCodeScreenMiuix] 逐项对应：方向切换、输入框（带清空）、执行按钮、
 * 结果区（空态占位 / 有结果时可复制）、按字母与数字分组的对照表；编解码逻辑直接复用
 * Miuix 文件里的 [encode] / [decode] 与 [morseMap]，不另抄一份。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MorseCodeScreenMaterial(
    bgPage: Color,
    bgCard: Color,
    primaryColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    contentPadding: PaddingValues
) {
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
                colors = CardDefaults.cardColors(containerColor = bgCard)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 方向切换：选中项填充按钮，另一项描边按钮
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (mode) {
                            Button(onClick = {}, modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.morsecode_encode))
                            }
                        } else {
                            OutlinedButton(
                                onClick = { mode = true; input = ""; output = "" },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.morsecode_encode))
                            }
                        }
                        if (!mode) {
                            Button(onClick = {}, modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.morsecode_decode))
                            }
                        } else {
                            OutlinedButton(
                                onClick = { mode = false; input = ""; output = "" },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.morsecode_decode))
                            }
                        }
                    }

                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(
                                if (mode) {
                                    stringResource(R.string.morsecode_input_hint_text)
                                } else {
                                    stringResource(R.string.morsecode_input_hint_morse)
                                }
                            )
                        },
                        trailingIcon = {
                            if (input.isNotEmpty()) {
                                IconButton(onClick = { input = ""; output = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = stringResource(R.string.cw_codec_clear),
                                        tint = textSecondary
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
                            .height(52.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = null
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
                            style = MaterialTheme.typography.labelMedium,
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
                                    tint = primaryColor
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Radii.Control))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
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
                colors = CardDefaults.cardColors(containerColor = bgCard)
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
                        style = MaterialTheme.typography.labelSmall,
                        color = textSecondary
                    )
                    MorseReferenceFlowMaterial(
                        entries = morseMap.filterKeys { it in 'A'..'Z' }.entries.toList(),
                        textPrimary = textPrimary,
                        textSecondary = textSecondary
                    )
                    Text(
                        text = stringResource(R.string.numbers),
                        style = MaterialTheme.typography.labelSmall,
                        color = textSecondary
                    )
                    MorseReferenceFlowMaterial(
                        entries = morseMap.filterKeys { it in '0'..'9' }.entries.toList(),
                        textPrimary = textPrimary,
                        textSecondary = textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        // 空输入提示：贴内容区底部
        SnackBarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(contentPadding)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MorseReferenceFlowMaterial(
    entries: List<Map.Entry<Char, String>>,
    textPrimary: Color,
    textSecondary: Color
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        entries.forEach { (char, code) ->
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(Radii.Badge))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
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
