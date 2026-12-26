package com.example.hamkit.ui.screen.ft8

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * 返回一个「清焦点 + 收输入法」回调。
 *
 * 焦点/输入法控制器属于当前组合所在的窗口：在页面组合里拿到的是主窗口的，
 * 在 Dialog 的 content 里拿到的才是弹窗窗口自己的。需要操作弹窗窗口时必须把
 * 使用点放到弹窗 content 内部，否则页面层的 hide 管不到独立 Dialog 窗口。
 */
@Composable
internal fun rememberImeDismisser(): () -> Unit {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    return remember(focusManager, keyboard) {
        {
            // 必须先清焦点：只 hide 时，部分 ROM 会因仍有焦点输入框在下一次布局重新弹起键盘
            focusManager.clearFocus(force = true)
            keyboard?.hide()
        }
    }
}

/**
 * QSO 日志页面与弹窗的输入法生命周期兜底：
 * 1. 进入时清掉继承来的焦点/键盘（例如上一页 FT8 消息编辑框的残留焦点）；
 * 2. 离场时收起键盘，覆盖「条件组合的弹窗被直接移除」这类不走库内 show=false 的关闭路径。
 *
 * 在 QsoLogScreen 入口调用时作用于主窗口，在弹窗 content/text 内调用时作用于该弹窗窗口。
 */
@Composable
internal fun QsoLogImeGuard() {
    val dismissInput = rememberImeDismisser()
    LaunchedEffect(Unit) { dismissInput() }
    DisposableEffect(Unit) {
        onDispose { dismissInput() }
    }
}
