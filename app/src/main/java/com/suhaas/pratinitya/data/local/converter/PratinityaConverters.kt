package com.suhaas.pratinitya.data.local.converter

import androidx.room.TypeConverter
import com.suhaas.pratinitya.domain.model.AttachmentType
import com.suhaas.pratinitya.domain.model.FocusPhase
import com.suhaas.pratinitya.domain.model.RecurrenceFrequency
import com.suhaas.pratinitya.domain.model.RecurrenceMode
import com.suhaas.pratinitya.domain.model.ScheduleBucket
import com.suhaas.pratinitya.domain.model.TaskStatus
import com.suhaas.pratinitya.domain.model.TimeSessionStatus
import com.suhaas.pratinitya.domain.model.TimeTrackingMode

class PratinityaConverters {

    @TypeConverter
    fun fromTaskStatus(value: TaskStatus): String = value.name

    @TypeConverter
    fun toTaskStatus(value: String): TaskStatus =
        enumValueOrDefault(value, TaskStatus.OPEN)

    @TypeConverter
    fun fromScheduleBucket(value: ScheduleBucket): String = value.name

    @TypeConverter
    fun toScheduleBucket(value: String): ScheduleBucket =
        enumValueOrDefault(value, ScheduleBucket.INBOX)

    @TypeConverter
    fun fromRecurrenceMode(value: RecurrenceMode): String = value.name

    @TypeConverter
    fun toRecurrenceMode(value: String): RecurrenceMode =
        enumValueOrDefault(value, RecurrenceMode.NONE)

    @TypeConverter
    fun fromRecurrenceFrequency(value: RecurrenceFrequency?): String? = value?.name

    @TypeConverter
    fun toRecurrenceFrequency(value: String?): RecurrenceFrequency? =
        value?.let { enumValueOrNull<RecurrenceFrequency>(it) }

    @TypeConverter
    fun fromAttachmentType(value: AttachmentType): String = value.name

    @TypeConverter
    fun toAttachmentType(value: String): AttachmentType =
        enumValueOrDefault(value, AttachmentType.FILE)

    @TypeConverter
    fun fromTimeTrackingMode(value: TimeTrackingMode): String = value.name

    @TypeConverter
    fun toTimeTrackingMode(value: String): TimeTrackingMode =
        enumValueOrDefault(value, TimeTrackingMode.FOCUS_TIMER)

    @TypeConverter
    fun fromFocusPhase(value: FocusPhase): String = value.name

    @TypeConverter
    fun toFocusPhase(value: String): FocusPhase =
        enumValueOrDefault(value, FocusPhase.FOCUS)

    @TypeConverter
    fun fromTimeSessionStatus(value: TimeSessionStatus): String = value.name

    @TypeConverter
    fun toTimeSessionStatus(value: String): TimeSessionStatus =
        enumValueOrDefault(value, TimeSessionStatus.CANCELED)

    private inline fun <reified T : Enum<T>> enumValueOrDefault(name: String, default: T): T =
        enumValueOrNull<T>(name) ?: default

    private inline fun <reified T : Enum<T>> enumValueOrNull(name: String): T? =
        enumValues<T>().firstOrNull { it.name == name }
}
