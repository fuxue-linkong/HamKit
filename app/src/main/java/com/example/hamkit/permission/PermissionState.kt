package com.example.hamkit.permission

data class PermissionState(
    val location: Boolean = false,
    val notification: Boolean = false,
    /** Android 16+ 实时动态通知（Live Updates）发布权限/用户开关状态；旧系统恒为 true */
    val promotedNotifications: Boolean = true,
    val exactAlarm: Boolean = true,
    /** 是否已忽略电池优化（加入白名单）：后台提醒更可靠，非强制 */
    val batteryUnrestricted: Boolean = false,
    val microphone: Boolean = false,
) {
    val requiredGranted: Boolean
        get() = location
}
