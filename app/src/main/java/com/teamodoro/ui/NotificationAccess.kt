package com.teamodoro.ui

internal enum class NotificationAccess {
    Allowed, FirstRequest, Retry, RetryOrSettings, SettingsOnly;

    fun showBlocked(isTracking: Boolean): Boolean =
        this != Allowed && (this != FirstRequest || isTracking)

    companion object {
        // No runtime permission before Android 13; no history before the first request.
        fun resolve(granted: Boolean?, showRationale: Boolean, hadDecision: Boolean?): NotificationAccess =
            when {
                granted != false -> Allowed
                showRationale -> Retry
                hadDecision == null -> FirstRequest
                hadDecision -> SettingsOnly
                // Dismissing the first prompt leaves rationale false, just like a fixed denial.
                else -> RetryOrSettings
            }
    }
}
