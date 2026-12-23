package com.breakthrough.app.domain

enum class FocusMode(
    val displayName: String,
    val defaultDurationMinutes: Int,
    val description: String
) {
    NORMAL("Normal", 0, "All calls & notifications ring normally"),
    FOCUS("Focus", 60, "Silences noise; VIPs, repeat calls & OTPs break through"),
    SLEEP("Sleep", 480, "Quiet overnight; emergency repeat calls & VIPs ring"),
    MEETING("Meeting", 45, "Silences pings during meetings; urgent calls ring");

    val isQuietActive: Boolean
        get() = this != NORMAL
}

enum class BreakthroughReason(val label: String) {
    NORMAL_MODE("Normal mode"),
    VIP_CONTACT("VIP contact"),
    REPEAT_CALL("Repeat caller"),
    URGENT_KEYWORD("Urgent keyword"),
    SILENCED_BY_FOCUS("Silenced in Focus")
}
