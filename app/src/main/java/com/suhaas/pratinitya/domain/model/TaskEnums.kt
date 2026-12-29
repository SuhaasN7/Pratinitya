package com.suhaas.pratinitya.domain.model

enum class TaskStatus {
    OPEN,
    COMPLETED,
    CANCELED
}

enum class ScheduleBucket {
    INBOX,
    TODAY,
    EVENING,
    SCHEDULED,
    ANYTIME,
    SOMEDAY
}

enum class RecurrenceMode {
    NONE,
    FIXED_SCHEDULE,
    AFTER_COMPLETION
}

enum class RecurrenceFrequency {
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY
}

enum class AttachmentType {
    IMAGE,
    FILE,
    AUDIO,
    LINK
}

enum class TimeTrackingMode {
    FOCUS_TIMER,
    STOPWATCH
}

enum class FocusPhase {
    FOCUS,
    SHORT_BREAK,
    LONG_BREAK,
    FREE_TRACK
}

enum class TimeSessionStatus {
    RUNNING,
    PAUSED,
    COMPLETED,
    CANCELED
}
