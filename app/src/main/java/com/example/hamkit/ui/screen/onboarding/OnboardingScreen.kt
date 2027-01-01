package com.example.hamkit.ui.screen.onboarding

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.hamkit.R
import com.example.hamkit.data.onboarding.OnboardingStore
import com.example.hamkit.data.privacy.AmapPrivacyInitializer
import com.example.hamkit.data.privacy.PrivacyConsentStore
import com.example.hamkit.ui.LocalUiMode
import com.example.hamkit.ui.UiMode
import com.example.hamkit.ui.screen.privacy.PrivacyConsentScreen
import com.example.hamkit.ui.util.rememberAppIconPainter
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Surface as MiuixSurface
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val STEP_WELCOME = 0
private const val STEP_FEATURES = 1
private const val STEP_PERMISSIONS = 2
private const val STEP_PRIVACY = 3
private const val ONBOARDING_STEP_COUNT = 3

private data class OnboardingFeature(
    val icon: ImageVector,
    val titleRes: Int,
    val descRes: Int,
)

private val OnboardingFeatures = listOf(
    OnboardingFeature(
        icon = Icons.Rounded.SatelliteAlt,
        titleRes = R.string.onboarding_feature_satellite_title,
        descRes = R.string.onboarding_feature_satellite_desc,
    ),
    OnboardingFeature(
        icon = Icons.Rounded.Sensors,
        titleRes = R.string.onboarding_feature_digital_title,
        descRes = R.string.onboarding_feature_digital_desc,
    ),
    OnboardingFeature(
        icon = Icons.Rounded.EditNote,
        titleRes = R.string.onboarding_feature_qso_title,
        descRes = R.string.onboarding_feature_qso_desc,
    ),
    OnboardingFeature(
        icon = Icons.Rounded.AutoAwesome,
        titleRes = R.string.onboarding_feature_ai_title,
        descRes = R.string.onboarding_feature_ai_desc,
    ),
)

/**
 * 首次使用引导：欢迎 → 功能 → 权限 → 协议。
 *
 * 权限步骤可跳过；协议步骤复用 [PrivacyConsentScreen]（必须勾选才能进入）。
 * 返回键在功能/权限步骤回到上一步，在协议步骤回到权限步骤（「不同意，退出」
 * 仍然退出应用）。
 *
 * 本页运行在 HamKitTheme 内（由 MainActivity 首启闸门提供），按 [UiMode]
 * 分流为 Miuix / Material 两套原生实现，共用同一份引导状态与权限状态。
 */
@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    onDecline: () -> Unit,
) {
    var step by rememberSaveable { mutableIntStateOf(STEP_WELCOME) }
    val context = LocalContext.current
    val activity = context as? Activity

    val permissions = remember(context) { OnboardingPermissionsState(context) }
    LifecycleResumeEffect(permissions) {
        // 从系统权限弹窗或系统设置返回时重新读取授权状态
        permissions.refresh()
        onPauseOrDispose { }
    }

    val appDetailsIntent = remember(context) {
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        )
    }
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        permissions.refresh()
    }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        permissions.refresh()
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        permissions.onLocationPermissionResult(
            granted = granted,
            hasRationale = activity != null && activity.hasRationaleFor(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
        )
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissions.refresh()
        permissions.onNotificationPermissionResult(
            granted = granted,
            hasRationale = activity != null && ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.POST_NOTIFICATIONS,
            ),
        )
    }

    val onRequestLocation: () -> Unit = {
        if (permissions.locationNeedsSettings) {
            settingsLauncher.launch(appDetailsIntent)
        } else {
            locationLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }
    val onRequestNotification: () -> Unit = {
        if (permissions.notificationNeedsSettings) {
            settingsLauncher.launch(appDetailsIntent)
        } else {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler(enabled = step == STEP_FEATURES || step == STEP_PERMISSIONS) {
        step = (step - 1).coerceAtLeast(STEP_WELCOME)
    }

    if (step == STEP_PRIVACY) {
        PrivacyConsentScreen(
            onAgree = { aprsPublic ->
                PrivacyConsentStore.accept(context, location = true, aprsPublic = aprsPublic)
                OnboardingStore.markDone(context)
                AmapPrivacyInitializer.initialize(context)
                onFinish()
            },
            onDecline = onDecline,
            onBack = { step = STEP_PERMISSIONS },
            stepLabel = stringResource(
                R.string.onboarding_step_indicator,
                STEP_PRIVACY,
                ONBOARDING_STEP_COUNT,
            ),
        )
        return
    }

    val onBack: () -> Unit = { step = (step - 1).coerceAtLeast(STEP_WELCOME) }
    val onNext: () -> Unit = { if (step < STEP_PRIVACY) step += 1 }
    val onSkipPermissions: () -> Unit = { step = STEP_PRIVACY }

    when (LocalUiMode.current) {
        UiMode.Miuix -> OnboardingScreenMiuix(
            step = step,
            permissions = permissions,
            onBack = onBack,
            onNext = onNext,
            onSkipPermissions = onSkipPermissions,
            onRequestLocation = onRequestLocation,
            onRequestNotification = onRequestNotification,
        )
        UiMode.Material -> OnboardingScreenMaterial(
            step = step,
            permissions = permissions,
            onBack = onBack,
            onNext = onNext,
            onSkipPermissions = onSkipPermissions,
            onRequestLocation = onRequestLocation,
            onRequestNotification = onRequestNotification,
        )
    }
}

// ─────────────────────────── 权限状态 ───────────────────────────

@Stable
private class OnboardingPermissionsState(context: Context) {
    private val appContext = context.applicationContext

    var locationGranted by mutableStateOf(hasLocationPermission(appContext))
        private set
    var notificationGranted by mutableStateOf(hasNotificationPermission(appContext))
        private set
    var locationNeedsSettings by mutableStateOf(false)
        private set
    var notificationNeedsSettings by mutableStateOf(false)
        private set

    /** 是否发生过一次带 rationale 的明确拒绝（用于区分首次弹窗被返回键取消）。 */
    private var locationExplicitlyDenied = false

    /** 是否发生过一次明确的拒绝（含“不再询问”前的首次拒绝）。 */
    private var notificationExplicitlyDenied = false

    val notificationSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val allGranted: Boolean
        get() = locationGranted && (!notificationSupported || notificationGranted)

    fun refresh() {
        locationGranted = hasLocationPermission(appContext)
        if (locationGranted) {
            locationNeedsSettings = false
            locationExplicitlyDenied = false
        }
        notificationGranted = hasNotificationPermission(appContext)
        if (notificationGranted) {
            notificationNeedsSettings = false
            notificationExplicitlyDenied = false
        }
    }

    fun onLocationPermissionResult(granted: Boolean, hasRationale: Boolean) {
        if (granted) {
            locationExplicitlyDenied = false
            locationNeedsSettings = false
            return
        }
        if (locationGranted) return
        if (hasRationale) {
            locationExplicitlyDenied = true
        } else if (locationExplicitlyDenied) {
            locationNeedsSettings = true
        }
    }

    fun onNotificationPermissionResult(granted: Boolean, hasRationale: Boolean) {
        if (granted) {
            notificationExplicitlyDenied = false
            notificationNeedsSettings = false
            return
        }
        if (notificationGranted) return
        if (hasRationale) {
            notificationExplicitlyDenied = true
        } else if (notificationExplicitlyDenied) {
            // 首次请求被返回键取消时 hasRationale 同样为 false，
            // 只有此前明确拒绝过、再次被拒（无 rationale）才切换到“前往设置”。
            notificationNeedsSettings = true
        }
    }
}

private fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

private fun hasNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED

private fun Activity.hasRationaleFor(vararg permissions: String): Boolean =
    permissions.any { ActivityCompat.shouldShowRequestPermissionRationale(this, it) }

private val onboardingStepTransition:
    AnimatedContentTransitionScope<Int>.() -> ContentTransform = {
    val forward = targetState > initialState
    val enter = slideInHorizontally(tween(220)) { width -> if (forward) width / 8 else -width / 8 } +
        fadeIn(tween(220))
    val exit = slideOutHorizontally(tween(180)) { width -> if (forward) -width / 8 else width / 8 } +
        fadeOut(tween(180))
    enter togetherWith exit
}

@Composable
private fun onboardingPrimaryLabel(step: Int): String = stringResource(
    when (step) {
        STEP_WELCOME -> R.string.onboarding_start
        STEP_FEATURES -> R.string.onboarding_next
        else -> R.string.onboarding_continue
    },
)

// ───────────────────────────── Miuix 实现 ─────────────────────────────

@Composable
private fun OnboardingScreenMiuix(
    step: Int,
    permissions: OnboardingPermissionsState,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onSkipPermissions: () -> Unit,
    onRequestLocation: () -> Unit,
    onRequestNotification: () -> Unit,
) {
    // 页面底色与主页面一致：亮色下 surface 是浅灰、卡片为白色，保证层次感。
    MiuixSurface(
        modifier = Modifier.fillMaxSize(),
        color = MiuixTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
            MiuixOnboardingHeader(step = step, onBack = onBack)
            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = onboardingStepTransition,
                label = "onboardingStepMiuix",
            ) { current ->
                when (current) {
                    STEP_WELCOME -> MiuixWelcomeStep()
                    STEP_FEATURES -> MiuixFeaturesStep()
                    else -> MiuixPermissionsStep(
                        permissions = permissions,
                        onRequestLocation = onRequestLocation,
                        onRequestNotification = onRequestNotification,
                    )
                }
            }
            MiuixOnboardingActions(
                step = step,
                permissions = permissions,
                onNext = onNext,
                onSkipPermissions = onSkipPermissions,
            )
        }
    }
}

@Composable
private fun MiuixOnboardingHeader(step: Int, onBack: () -> Unit) {
    val colorScheme = MiuixTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (step > STEP_WELCOME) {
                MiuixIconButton(onClick = onBack) {
                    MiuixIcon(
                        imageVector = MiuixIcons.Back,
                        contentDescription = stringResource(R.string.back),
                        tint = colorScheme.onBackground,
                    )
                }
            } else {
                Spacer(Modifier.width(48.dp))
            }
            Spacer(Modifier.weight(1f))
            MiuixText(
                text = stringResource(R.string.onboarding_step_indicator, step + 1, ONBOARDING_STEP_COUNT),
                style = MiuixTheme.textStyles.footnote1,
                color = colorScheme.onSurfaceSecondary,
                modifier = Modifier.padding(end = 12.dp),
            )
        }
        MiuixStepProgress(step = step)
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun MiuixStepProgress(step: Int) {
    val colorScheme = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(ONBOARDING_STEP_COUNT) { index ->
            val color by animateColorAsState(
                targetValue = if (index <= step) {
                    colorScheme.primary
                } else {
                    colorScheme.onSurfaceSecondary.copy(alpha = 0.18f)
                },
                label = "onboardingProgressColor",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun MiuixWelcomeStep() {
    val colorScheme = MiuixTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            Image(
                painter = rememberAppIconPainter(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(112.dp)
                    .clip(RoundedCornerShape(28.dp)),
            )
            Spacer(Modifier.height(20.dp))
            MiuixText(
                text = stringResource(R.string.app_name),
                color = colorScheme.onBackground,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            MiuixText(
                text = stringResource(R.string.onboarding_welcome_title),
                style = MiuixTheme.textStyles.headline2,
                color = colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            MiuixText(
                text = stringResource(R.string.onboarding_welcome_desc),
                style = MiuixTheme.textStyles.body2,
                color = colorScheme.onSurfaceSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            MiuixCard(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    MiuixIcon(
                        imageVector = Icons.Rounded.PrivacyTip,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        MiuixText(
                            text = stringResource(R.string.onboarding_welcome_note_title),
                            style = MiuixTheme.textStyles.body1,
                            color = colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        MiuixText(
                            text = stringResource(R.string.onboarding_welcome_note_desc),
                            style = MiuixTheme.textStyles.footnote1,
                            color = colorScheme.onSurfaceSecondary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MiuixFeaturesStep() {
    val colorScheme = MiuixTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        MiuixText(
            text = stringResource(R.string.onboarding_features_title),
            style = MiuixTheme.textStyles.headline1,
            color = colorScheme.onBackground,
        )
        Spacer(Modifier.height(8.dp))
        MiuixText(
            text = stringResource(R.string.onboarding_features_desc),
            style = MiuixTheme.textStyles.body2,
            color = colorScheme.onSurfaceSecondary,
        )
        Spacer(Modifier.height(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OnboardingFeatures.forEach { feature ->
                MiuixFeatureCard(feature)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MiuixFeatureCard(feature: OnboardingFeature) {
    val colorScheme = MiuixTheme.colorScheme
    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiuixFeatureBadge(icon = feature.icon)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                MiuixText(
                    text = stringResource(feature.titleRes),
                    style = MiuixTheme.textStyles.title3,
                    color = colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                MiuixText(
                    text = stringResource(feature.descRes),
                    style = MiuixTheme.textStyles.footnote1,
                    color = colorScheme.onSurfaceSecondary,
                )
            }
        }
    }
}

@Composable
private fun MiuixFeatureBadge(icon: ImageVector) {
    val colorScheme = MiuixTheme.colorScheme
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        MiuixIcon(
            imageVector = icon,
            contentDescription = null,
            tint = colorScheme.onPrimaryContainer,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun MiuixPermissionsStep(
    permissions: OnboardingPermissionsState,
    onRequestLocation: () -> Unit,
    onRequestNotification: () -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        MiuixText(
            text = stringResource(R.string.onboarding_permission_title),
            style = MiuixTheme.textStyles.headline1,
            color = colorScheme.onBackground,
        )
        Spacer(Modifier.height(8.dp))
        MiuixText(
            text = stringResource(R.string.onboarding_permission_desc),
            style = MiuixTheme.textStyles.body2,
            color = colorScheme.onSurfaceSecondary,
        )
        Spacer(Modifier.height(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MiuixPermissionCard(
                icon = Icons.Rounded.LocationOn,
                title = stringResource(R.string.onboarding_location),
                desc = stringResource(R.string.onboarding_location_desc),
                granted = permissions.locationGranted,
                needsSettings = permissions.locationNeedsSettings,
                onRequest = onRequestLocation,
            )
            if (permissions.notificationSupported) {
                MiuixPermissionCard(
                    icon = Icons.Rounded.Notifications,
                    title = stringResource(R.string.onboarding_notification),
                    desc = stringResource(R.string.onboarding_notification_desc),
                    granted = permissions.notificationGranted,
                    needsSettings = permissions.notificationNeedsSettings,
                    onRequest = onRequestNotification,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MiuixPermissionCard(
    icon: ImageVector,
    title: String,
    desc: String,
    granted: Boolean,
    needsSettings: Boolean,
    onRequest: () -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    MiuixCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiuixFeatureBadge(icon = icon)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                MiuixText(
                    text = title,
                    style = MiuixTheme.textStyles.title3,
                    color = colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                MiuixText(
                    text = desc,
                    style = MiuixTheme.textStyles.footnote1,
                    color = colorScheme.onSurfaceSecondary,
                )
            }
            Spacer(Modifier.width(10.dp))
            if (granted) {
                MiuixGrantedBadge()
            } else {
                MiuixButton(
                    onClick = onRequest,
                    modifier = Modifier.height(40.dp),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    MiuixText(
                        text = stringResource(
                            if (needsSettings) {
                                R.string.onboarding_open_settings
                            } else {
                                R.string.onboarding_allow
                            },
                        ),
                        style = MiuixTheme.textStyles.footnote1,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiuixGrantedBadge() {
    val colorScheme = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(colorScheme.primary.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixIcon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = colorScheme.primary,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        MiuixText(
            text = stringResource(R.string.onboarding_granted),
            style = MiuixTheme.textStyles.footnote1,
            color = colorScheme.primary,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun MiuixOnboardingActions(
    step: Int,
    permissions: OnboardingPermissionsState,
    onNext: () -> Unit,
    onSkipPermissions: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 12.dp),
    ) {
        MiuixButton(
            onClick = onNext,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColorsPrimary(),
        ) {
            MiuixText(text = onboardingPrimaryLabel(step))
        }
        if (step == STEP_PERMISSIONS && !permissions.allGranted) {
            Spacer(Modifier.height(8.dp))
            MiuixTextButton(
                text = stringResource(R.string.onboarding_later),
                onClick = onSkipPermissions,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ──────────────────────────── Material 实现 ────────────────────────────

@Composable
private fun OnboardingScreenMaterial(
    step: Int,
    permissions: OnboardingPermissionsState,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onSkipPermissions: () -> Unit,
    onRequestLocation: () -> Unit,
    onRequestNotification: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
            MaterialOnboardingHeader(step = step, onBack = onBack)
            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = onboardingStepTransition,
                label = "onboardingStepMaterial",
            ) { current ->
                when (current) {
                    STEP_WELCOME -> MaterialWelcomeStep()
                    STEP_FEATURES -> MaterialFeaturesStep()
                    else -> MaterialPermissionsStep(
                        permissions = permissions,
                        onRequestLocation = onRequestLocation,
                        onRequestNotification = onRequestNotification,
                    )
                }
            }
            MaterialOnboardingActions(
                step = step,
                permissions = permissions,
                onNext = onNext,
                onSkipPermissions = onSkipPermissions,
            )
        }
    }
}

@Composable
private fun MaterialOnboardingHeader(step: Int, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (step > STEP_WELCOME) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                    )
                }
            } else {
                Spacer(Modifier.width(48.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.onboarding_step_indicator, step + 1, ONBOARDING_STEP_COUNT),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 16.dp),
            )
        }
        MaterialStepProgress(step = step)
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun MaterialStepProgress(step: Int) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(ONBOARDING_STEP_COUNT) { index ->
            val color by animateColorAsState(
                targetValue = if (index <= step) {
                    colorScheme.primary
                } else {
                    colorScheme.surfaceVariant
                },
                label = "onboardingProgressColor",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun MaterialWelcomeStep() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            Image(
                painter = rememberAppIconPainter(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(112.dp)
                    .clip(RoundedCornerShape(28.dp)),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.onboarding_welcome_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.onboarding_welcome_desc),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PrivacyTip,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.onboarding_welcome_note_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.onboarding_welcome_note_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MaterialFeaturesStep() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.onboarding_features_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.onboarding_features_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OnboardingFeatures.forEach { feature ->
                MaterialFeatureCard(feature)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MaterialFeatureCard(feature: OnboardingFeature) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaterialFeatureBadge(icon = feature.icon)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(feature.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(feature.descRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MaterialFeatureBadge(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun MaterialPermissionsStep(
    permissions: OnboardingPermissionsState,
    onRequestLocation: () -> Unit,
    onRequestNotification: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.onboarding_permission_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.onboarding_permission_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MaterialPermissionCard(
                icon = Icons.Rounded.LocationOn,
                title = stringResource(R.string.onboarding_location),
                desc = stringResource(R.string.onboarding_location_desc),
                granted = permissions.locationGranted,
                needsSettings = permissions.locationNeedsSettings,
                onRequest = onRequestLocation,
            )
            if (permissions.notificationSupported) {
                MaterialPermissionCard(
                    icon = Icons.Rounded.Notifications,
                    title = stringResource(R.string.onboarding_notification),
                    desc = stringResource(R.string.onboarding_notification_desc),
                    granted = permissions.notificationGranted,
                    needsSettings = permissions.notificationNeedsSettings,
                    onRequest = onRequestNotification,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MaterialPermissionCard(
    icon: ImageVector,
    title: String,
    desc: String,
    granted: Boolean,
    needsSettings: Boolean,
    onRequest: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaterialFeatureBadge(icon = icon)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(10.dp))
            if (granted) {
                MaterialGrantedBadge()
            } else {
                FilledTonalButton(onClick = onRequest) {
                    Text(
                        text = stringResource(
                            if (needsSettings) {
                                R.string.onboarding_open_settings
                            } else {
                                R.string.onboarding_allow
                            },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun MaterialGrantedBadge() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.onboarding_granted),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun MaterialOnboardingActions(
    step: Int,
    permissions: OnboardingPermissionsState,
    onNext: () -> Unit,
    onSkipPermissions: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 8.dp, bottom = 12.dp),
    ) {
        Button(
            onClick = onNext,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = onboardingPrimaryLabel(step))
        }
        if (step == STEP_PERMISSIONS && !permissions.allGranted) {
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onSkipPermissions,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.onboarding_later))
            }
        }
    }
}
