package com.example.hamkit.ui.screen.privacy

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.hamkit.R
import com.example.hamkit.ui.LocalUiMode
import com.example.hamkit.ui.UiMode
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Checkbox as MiuixCheckbox
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Surface as MiuixSurface
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 首次启动的隐私同意页。
 *
 * 设计要点：
 * - 在用户点击“同意并继续”之前，不初始化高德 SDK、不请求定位/麦克风权限；
 * - 精确位置作为敏感个人信息单独勾选，不与隐私政策捆绑；
 * - APRS 位置公开是可选勾选，默认关闭；
 * - 不同意时退出应用，不写入任何同意状态。
 *
 * 样式与主页面保持一致：本页运行在 HamKitTheme 内（由 MainActivity 首启闸门提供），
 * 并按 [UiMode] 分为 Miuix / Material 两个实现（与 AboutScreen 等页面的分流模式相同）。
 */
@Composable
fun PrivacyConsentScreen(
    onAgree: (aprsPublic: Boolean) -> Unit,
    onDecline: () -> Unit,
    onBack: () -> Unit = onDecline,
    stepLabel: String? = null,
) {
    BackHandler(onBack = onBack)

    val state = remember { ConsentState() }
    var showPolicy by remember { mutableStateOf(false) }
    var showUserAgreement by remember { mutableStateOf(false) }

    if (showPolicy || showUserAgreement) {
        PrivacyPolicyScreen(
            onBack = {
                showPolicy = false
                showUserAgreement = false
            },
            document = if (showUserAgreement) {
                PrivacyDocument.USER_AGREEMENT
            } else {
                PrivacyDocument.PRIVACY_POLICY
            },
        )
        return
    }

    when (LocalUiMode.current) {
        UiMode.Miuix -> PrivacyConsentScreenMiuix(
            state = state,
            onViewPolicy = { showPolicy = true },
            onViewUserAgreement = { showUserAgreement = true },
            onAgree = onAgree,
            onDecline = onDecline,
            onBack = onBack,
            stepLabel = stepLabel,
        )
        UiMode.Material -> PrivacyConsentScreenMaterial(
            state = state,
            onViewPolicy = { showPolicy = true },
            onViewUserAgreement = { showUserAgreement = true },
            onAgree = onAgree,
            onDecline = onDecline,
            onBack = onBack,
            stepLabel = stepLabel,
        )
    }
}

/** 隐私同意页的勾选状态：Miuix 与 Material 两种实现共享同一份状态。 */
private class ConsentState {
    var policyAccepted by mutableStateOf(false)
    var userAgreementAccepted by mutableStateOf(false)
    var locationAccepted by mutableStateOf(false)
    var aprsPublicAccepted by mutableStateOf(false)

    val canAgree: Boolean
        get() = policyAccepted && userAgreementAccepted && locationAccepted
}

// ───────────────────────────── Miuix 实现 ─────────────────────────────

@Composable
private fun PrivacyConsentScreenMiuix(
    state: ConsentState,
    onViewPolicy: () -> Unit,
    onViewUserAgreement: () -> Unit,
    onAgree: (aprsPublic: Boolean) -> Unit,
    onDecline: () -> Unit,
    onBack: () -> Unit,
    stepLabel: String?,
) {
    val colorScheme = MiuixTheme.colorScheme
    // 页面底色与主页面一致：主页面（MainScreen）用的就是 colorScheme.surface，
    // miuix 亮色下 surface 是浅灰、卡片为白色；用 background 会导致卡片无层次。
    MiuixSurface(
        modifier = Modifier.fillMaxSize(),
        color = colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiuixIconButton(onClick = onBack) {
                    MiuixIcon(
                        imageVector = MiuixIcons.Back,
                        contentDescription = stringResource(R.string.back),
                        tint = colorScheme.onBackground,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (stepLabel != null) {
                    MiuixText(
                        text = stepLabel,
                        style = MiuixTheme.textStyles.footnote1,
                        color = colorScheme.onSurfaceSecondary,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = 24.dp),
            ) {
                MiuixText(
                    text = stringResource(R.string.privacy_consent_title),
                    style = MiuixTheme.textStyles.headline1,
                    color = colorScheme.onBackground,
                )
                Spacer(Modifier.height(12.dp))
                MiuixText(
                    text = stringResource(R.string.privacy_consent_intro),
                    style = MiuixTheme.textStyles.body2,
                    color = colorScheme.onSurfaceSecondary,
                )

                Spacer(Modifier.height(20.dp))
                MiuixCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(16.dp),
                ) {
                    MiuixConsentSection(
                        title = stringResource(R.string.privacy_consent_location_title),
                        body = stringResource(R.string.privacy_consent_location_desc),
                    )
                    Spacer(Modifier.height(16.dp))
                    MiuixConsentSection(
                        title = stringResource(R.string.privacy_consent_aprs_title),
                        body = stringResource(R.string.privacy_consent_aprs_desc),
                    )
                    Spacer(Modifier.height(16.dp))
                    MiuixConsentSection(
                        title = stringResource(R.string.privacy_consent_ai_title),
                        body = stringResource(R.string.privacy_consent_ai_desc),
                    )
                }

                Spacer(Modifier.height(16.dp))
                MiuixCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    MiuixConsentRow(
                        checked = state.policyAccepted,
                        onCheckedChange = { state.policyAccepted = it },
                        text = stringResource(R.string.privacy_consent_policy_checkbox),
                    )
                    MiuixConsentRow(
                        checked = state.userAgreementAccepted,
                        onCheckedChange = { state.userAgreementAccepted = it },
                        text = stringResource(R.string.privacy_consent_user_checkbox),
                    )
                    MiuixConsentRow(
                        checked = state.locationAccepted,
                        onCheckedChange = { state.locationAccepted = it },
                        text = stringResource(R.string.privacy_consent_location_checkbox),
                    )
                    MiuixConsentRow(
                        checked = state.aprsPublicAccepted,
                        onCheckedChange = { state.aprsPublicAccepted = it },
                        text = stringResource(R.string.privacy_consent_aprs_checkbox),
                    )
                }

                Spacer(Modifier.height(12.dp))
                MiuixTextButton(
                    text = stringResource(R.string.privacy_consent_view_policy),
                    onClick = onViewPolicy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                MiuixTextButton(
                    text = stringResource(R.string.privacy_consent_view_user_agreement),
                    onClick = onViewUserAgreement,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                MiuixButton(
                    onClick = { onAgree(state.aprsPublicAccepted) },
                    enabled = state.canAgree,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    MiuixText(stringResource(R.string.privacy_consent_agree))
                }
                Spacer(Modifier.height(8.dp))
                MiuixTextButton(
                    text = stringResource(R.string.privacy_consent_decline),
                    onClick = onDecline,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(12.dp))
                MiuixText(
                    text = stringResource(R.string.privacy_consent_footer),
                    style = MiuixTheme.textStyles.footnote2,
                    color = colorScheme.onSurfaceSecondary,
                )
            }
        }
    }
}

@Composable
private fun MiuixConsentSection(title: String, body: String) {
    Column {
        MiuixText(
            text = title,
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        MiuixText(
            text = body,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceSecondary,
        )
    }
}

@Composable
private fun MiuixConsentRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    text: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixCheckbox(
            state = if (checked) ToggleableState.On else ToggleableState.Off,
            onClick = null, // 语义上移到行级 toggleable
        )
        Spacer(Modifier.width(10.dp))
        MiuixText(
            text = text,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

// ──────────────────────────── Material 实现 ────────────────────────────

@Composable
private fun PrivacyConsentScreenMaterial(
    state: ConsentState,
    onViewPolicy: () -> Unit,
    onViewUserAgreement: () -> Unit,
    onAgree: (aprsPublic: Boolean) -> Unit,
    onDecline: () -> Unit,
    onBack: () -> Unit,
    stepLabel: String?,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
        ) {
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
                Spacer(Modifier.weight(1f))
                if (stepLabel != null) {
                    Text(
                        text = stepLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 16.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 8.dp, bottom = 28.dp),
            ) {
                Text(
                    text = stringResource(R.string.privacy_consent_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.privacy_consent_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(20.dp))
                ConsentSection(
                    title = stringResource(R.string.privacy_consent_location_title),
                    body = stringResource(R.string.privacy_consent_location_desc),
                )
                Spacer(Modifier.height(12.dp))
                ConsentSection(
                    title = stringResource(R.string.privacy_consent_aprs_title),
                    body = stringResource(R.string.privacy_consent_aprs_desc),
                )
                Spacer(Modifier.height(12.dp))
                ConsentSection(
                    title = stringResource(R.string.privacy_consent_ai_title),
                    body = stringResource(R.string.privacy_consent_ai_desc),
                )

                Spacer(Modifier.height(20.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))

                ConsentCheckbox(
                    checked = state.policyAccepted,
                    onCheckedChange = { state.policyAccepted = it },
                    text = stringResource(R.string.privacy_consent_policy_checkbox),
                )
                ConsentCheckbox(
                    checked = state.userAgreementAccepted,
                    onCheckedChange = { state.userAgreementAccepted = it },
                    text = stringResource(R.string.privacy_consent_user_checkbox),
                )
                ConsentCheckbox(
                    checked = state.locationAccepted,
                    onCheckedChange = { state.locationAccepted = it },
                    text = stringResource(R.string.privacy_consent_location_checkbox),
                )
                ConsentCheckbox(
                    checked = state.aprsPublicAccepted,
                    onCheckedChange = { state.aprsPublicAccepted = it },
                    text = stringResource(R.string.privacy_consent_aprs_checkbox),
                )

                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onViewPolicy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.privacy_consent_view_policy))
                }
                TextButton(
                    onClick = onViewUserAgreement,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.privacy_consent_view_user_agreement))
                }

                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { onAgree(state.aprsPublicAccepted) },
                    enabled = state.canAgree,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.privacy_consent_agree))
                }
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = onDecline,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.privacy_consent_decline))
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.privacy_consent_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Start,
                )
            }
        }
    }
}

@Composable
private fun ConsentSection(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ConsentCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    text: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null, // 语义上移到行级 toggleable
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}
