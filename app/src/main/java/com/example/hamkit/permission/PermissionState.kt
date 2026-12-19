package com.example.hamkit.permission

data class PermissionState(
    val location: Boolean = false,
    val notification: Boolean = false,
    val exactAlarm: Boolean = true,
    /** 是否已忽略电池优化（加入白名单）：后台提醒更可靠，非强制 */
    val batteryUnrestricted: Boolean = false,
    val microphone: Boolean = false,
) {
    val requiredGranted: Boolean
        get() = location
}
